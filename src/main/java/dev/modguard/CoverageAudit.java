package dev.modguard;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Independent batch traversal and inspection accounting. No Android dependency.
 * Never retains file names, raw paths, document IDs, URIs or exception messages.
 */
public final class CoverageAudit {
    public enum Reason {
        PRIVATE_FOLDER("Private folder excluded by policy", false),
        PRIVATE_FILE("Private file excluded by policy", false),
        UNSUPPORTED("File type or location outside scan policy", false),
        DUPLICATE("Duplicate item or previously visited directory", false),
        DEPTH_LIMIT("Directory depth limit reached", true),
        FILE_LIMIT("Candidate file limit reached", true),
        VISIT_LIMIT("Traversal entry limit reached", true),
        FOLDER_UNAVAILABLE("Folder access/query failed", true),
        CANCELLED("Scan interrupted or cancelled", true),
        FILE_UNAVAILABLE("File access/read failed", true),
        OTHER_ERROR("Other scan/traversal error", true),
        SELECTION_LIMIT("Selection exceeded file limit", true);

        public final String description;
        public final boolean reducesCoverage;
        Reason(String description, boolean reducesCoverage) {
            this.description = description;
            this.reducesCoverage = reducesCoverage;
        }
    }

    private static final int IMPORTANT_NOTES = 48;
    private static final int ORDINARY_NOTES = 24;
    private static final String LIMITATION = "Counts describe only selected, accessible sources and supported files. Excluded files were not checked, and undiscovered or inaccessible files cannot be counted. A completed audit or absence of detected indicators does not establish that a device or player is clean.";
    private static final String PRIVACY = "Audit notes retain only generic location and file-type categories, never literal item names, directory paths, document IDs, URIs, exception details or file contents.";
    private final long selectedFiles, selectedFolders;
    private long candidates, visited, complete, partial, failed;
    private final Map<Reason, Long> reasons = new EnumMap<>(Reason.class);
    private final List<String> important = new ArrayList<>(), ordinary = new ArrayList<>();
    private long importantOmitted, ordinaryOmitted;
    private boolean finished, cancelled;

    /** Count distinct direct selections here; subsequent candidate() calls count newly discovered unique tree files. */
    public CoverageAudit(int selectedFileCount, int selectedFolderCount) {
        selectedFiles = Math.max(0, selectedFileCount);
        selectedFolders = Math.max(0, selectedFolderCount);
        candidates = selectedFiles;
    }

    public synchronized void visited() {
        if (!finished) visited++;
    }

    public synchronized void candidate() {
        if (!finished) candidates++;
    }

    /** Count a reason occurrence; directory exclusions are not counts of their unseen descendants. */
    public synchronized void skip(Reason reason, String logicalPath) {
        if (finished || reason == null) return;
        record(reason, logicalPath);
    }

    private void record(Reason reason, String logicalPath) {
        reasons.put(reason, reasons.getOrDefault(reason, 0L) + 1L);
        note(reason.reducesCoverage, reason.description + location(logicalPath));
    }

    /** Call once per scanner result. An invalid result is failed, even if it is also incomplete. */
    public synchronized void fileFinished(boolean invalid, boolean incomplete, String logicalPath) {
        if (finished) return;
        String status;
        if (invalid) { failed++; status = "Failed / invalid"; }
        else if (incomplete) { partial++; status = "Inspected partially"; }
        else { complete++; status = "Inspection completed"; }
        note(invalid || incomplete, "Scan result #" + (complete + partial + failed) + ": " + status + location(logicalPath));
        if (complete + partial + failed > candidates) record(Reason.OTHER_ERROR, null);
    }

    /** Call once after traversal and scanning stop; further writes are ignored. */
    public synchronized CoverageAudit finish(boolean wasCancelled) {
        if (finished) return this;
        cancelled = wasCancelled || reasons.containsKey(Reason.CANCELLED);
        if (cancelled && !reasons.containsKey(Reason.CANCELLED)) record(Reason.CANCELLED, null);
        finished = true;
        return this;
    }

    public synchronized long candidates() { return candidates; }
    public synchronized long completed() { return complete; }
    public synchronized long partiallyScanned() { return partial; }
    public synchronized long failed() { return failed; }
    public synchronized long unscanned() { return Math.max(0L, candidates - complete - partial - failed); }

    public synchronized boolean incomplete() {
        if (!finished || cancelled || partial > 0 || failed > 0 || unscanned() > 0) return true;
        for (Reason reason : reasons.keySet()) if (reason.reducesCoverage) return true;
        return false;
    }

    private long reasonOccurrences(boolean issues) {
        long count = 0;
        for (Map.Entry<Reason,Long> e : reasons.entrySet())
            if (e.getKey().reducesCoverage == issues) count += e.getValue();
        return count;
    }

    private void note(boolean high, String note) {
        List<String> target = high ? important : ordinary;
        int limit = high ? IMPORTANT_NOTES : ORDINARY_NOTES;
        if (target.size() < limit) target.add(note);
        else if (high) importantOmitted++;
        else ordinaryOmitted++;
    }

    /** Converts any caller-provided string to a generic location/type. No substring is returned. */
    private static String location(String logicalPath) {
        if (logicalPath == null || logicalPath.isEmpty()) return "";
        if (logicalPath.length() > 2048) return " [location hidden]";
        String p = logicalPath.toLowerCase(Locale.ROOT);
        if (p.contains("://") || p.startsWith("content:") || p.startsWith("file:")) return " [location hidden]";
        String[] parts = p.split("[/\\\\:]");
        String location = "selected location";
        for (int i = 0; i + 1 < parts.length; i++) {
            switch (parts[i]) {
                case "mods": location = "mods"; break;
                case "logs": case "launcher_log": case "crash-reports": location = "logs"; break;
                case "config": case "configs": location = "config"; break;
                default: break;
            }
        }
        String base = parts.length == 0 ? "" : parts[parts.length - 1];
        String type = "item";
        if (base.endsWith(".jar")) type = "JAR";
        else if (base.endsWith(".zip")) type = "ZIP";
        else if (base.endsWith(".log") || base.endsWith(".log.gz") || base.endsWith(".txt.gz")) type = "log";
        else if (base.endsWith(".json") || base.endsWith(".json5") || base.endsWith(".cfg") ||
                base.endsWith(".toml") || base.endsWith(".properties") || base.endsWith(".ini") ||
                base.endsWith(".yaml") || base.endsWith(".yml") || base.endsWith(".conf")) type = "config";
        else if (base.endsWith(".txt")) type = "text";
        return " [" + location + "; " + type + "]";
    }

    private String coverage() {
        return !finished ? "IN PROGRESS" : incomplete() ? "INCOMPLETE" :
            candidates == 0 ? "NO SUPPORTED CANDIDATES DISCOVERED" : "NO RECORDED COVERAGE GAPS";
    }

    public synchronized String text() {
        StringBuilder b = new StringBuilder("COVERAGE AUDIT\nCoverage: ").append(coverage())
            .append("\nSelected files: ").append(selectedFiles).append(" | Selected folders: ").append(selectedFolders)
            .append("\nDirectory entries visited: ").append(visited).append("\nUnique supported candidates: ").append(candidates)
            .append("\nInspected (complete or partial): ").append(complete + partial)
            .append(" | Attempted: ").append(complete + partial + failed)
            .append("\nInspection completed: ").append(complete).append(" | Partial: ").append(partial)
            .append(" | Failed: ").append(failed).append(" | Accepted but not scanned: ").append(unscanned())
            .append("\nPolicy exclusions / duplicate occurrences: ").append(reasonOccurrences(false))
            .append("\nCoverage issue occurrences: ").append(reasonOccurrences(true))
            .append("\nLimits: ").append(FolderPolicy.MAX_FOLDERS).append(" folders, ").append(FolderPolicy.MAX_FILES)
            .append(" files, ").append(FolderPolicy.MAX_VISITED).append(" visited entries, directory depth ")
            .append(FolderPolicy.MAX_DEPTH).append(" (root depth 0). Individual scanner limits also apply.\n");
        if (!reasons.isEmpty()) {
            b.append("\nReason counts (occurrences, not necessarily distinct files):\n");
            for (Map.Entry<Reason,Long> e : reasons.entrySet())
                b.append("- ").append(e.getKey().description).append(": ").append(e.getValue()).append('\n');
        }
        if (!important.isEmpty() || !ordinary.isEmpty()) {
            b.append("\nItem notes (generic locations only):\n");
            for (String note : important) b.append("- ").append(note).append('\n');
            for (String note : ordinary) b.append("- ").append(note).append('\n');
            long omitted = importantOmitted + ordinaryOmitted;
            if (omitted > 0) b.append("- ").append(omitted).append(" additional note(s) omitted by export limit.\n");
        }
        return b.append("\n").append(LIMITATION).append("\n").append(PRIVACY).append('\n').toString();
    }

    /** Valid, bounded structured object; callers may embed it in an evidence report. */
    public synchronized String json() {
        StringBuilder b = new StringBuilder("{\"schemaVersion\":1,\"coverage\":");
        quote(b, coverage());
        b.append(",\"finished\":").append(finished).append(",\"cancelled\":").append(cancelled)
            .append(",\"incomplete\":").append(incomplete()).append(",\"selectedFiles\":").append(selectedFiles)
            .append(",\"selectedFolders\":").append(selectedFolders).append(",\"visitedEntries\":").append(visited)
            .append(",\"candidates\":").append(candidates).append(",\"scanned\":").append(complete + partial)
            .append(",\"attempted\":").append(complete + partial + failed).append(",\"completed\":").append(complete)
            .append(",\"partial\":").append(partial).append(",\"failed\":").append(failed)
            .append(",\"unscanned\":").append(unscanned()).append(",\"policyOccurrences\":").append(reasonOccurrences(false))
            .append(",\"coverageIssueOccurrences\":").append(reasonOccurrences(true))
            .append(",\"limits\":{\"folders\":").append(FolderPolicy.MAX_FOLDERS)
            .append(",\"files\":").append(FolderPolicy.MAX_FILES).append(",\"visitedEntries\":").append(FolderPolicy.MAX_VISITED)
            .append(",\"directoryDepth\":").append(FolderPolicy.MAX_DEPTH).append("},\"reasons\":{");
        boolean first = true;
        for (Map.Entry<Reason,Long> e : reasons.entrySet()) {
            if (!first) b.append(',');
            first = false;
            quote(b,e.getKey().name()); b.append(':').append(e.getValue());
        }
        b.append("},\"notes\":["); first = true;
        for (String note : important) { if (!first) b.append(','); first = false; quote(b,note); }
        for (String note : ordinary) { if (!first) b.append(','); first = false; quote(b,note); }
        b.append("],\"notesOmitted\":").append(importantOmitted + ordinaryOmitted).append(",\"limitations\":");
        quote(b,LIMITATION); b.append(",\"privacy\":"); quote(b,PRIVACY);
        return b.append('}').toString();
    }

    private static void quote(StringBuilder b, String value) {
        b.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c < 32) b.append(String.format(Locale.ROOT, "\\u%04x", (int)c));
            else b.append(c);
        }
        b.append('"');
    }
}
