package dev.modguard;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Offline, bounded, privacy-conscious evidence export. No verdict about player conduct. */
public final class EvidenceReport {
    private static final int MAX_RESULTS = FolderPolicy.MAX_FILES;
    private static final int MAX_REPORT_CHARS = 600_000;
    private static final int MAX_FINDINGS = 80;
    private static final int MAX_SAMPLES = 4;
    private static final int MAX_DETAILS = 12;
    private static final String LIMITATION = "Only selected files were analyzed, offline and without execution. A matching file does not establish that it was loaded or used by a player. Heuristics can be misleading; logs may be edited or deleted. Unreadable or skipped content is not verified. No indicators found does not establish safety. Never use these findings alone as grounds for a ban.";
    private static final String PRIVACY = "Raw log lines, original file contents and source location identifiers are not exported. Review display names, metadata and evidence before sharing.";
    private EvidenceReport() {}

    private enum Level {
        EXACT_REFERENCE_MATCH("Exact reference match"),
        STRONG_FAMILY_INDICATOR("Strong family indicator"),
        COMBINED_INDICATORS("Combined indicators"),
        WEAK_INDICATOR("Weak indicator"),
        INFORMATIONAL("Informational");
        final String title;
        Level(String title) { this.title = title; }
    }

    private static Level level(Scanner.Finding f) {
        if (f.strength >= 3) {
            if (ResultPresentation.isReference(f))
                return Level.EXACT_REFERENCE_MATCH;
            return Level.STRONG_FAMILY_INDICATOR;
        }
        if (f.strength == 2) return Level.COMBINED_INDICATORS;
        if (f.strength == 1) return Level.WEAK_INDICATOR;
        return Level.INFORMATIONAL;
    }

    private static String safe(String s, int max) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(Math.min(max, s.length()));
        int i = 0;
        while (i < s.length() && b.length() < max) {
            int cp = s.codePointAt(i);
            int kind = Character.getType(cp);
            i += Character.charCount(cp);
            if (kind == Character.CONTROL || kind == Character.FORMAT ||
                    kind == Character.LINE_SEPARATOR || kind == Character.PARAGRAPH_SEPARATOR ||
                    kind == Character.SURROGATE) cp = ' ';
            if (b.length() + Character.charCount(cp) > max) { i -= Character.charCount(cp); break; }
            b.appendCodePoint(cp);
        }
        if (i < s.length()) b.append('…');
        return b.toString();
    }

    private static String hash(Scanner.Result r) {
        return r.sha256 != null && r.sha256.matches("(?i)[a-f0-9]{64}") ? r.sha256.toLowerCase(Locale.ROOT) : "";
    }

    private static List<Scanner.Finding> ordered(Scanner.Result r) {
        List<Scanner.Finding> list = new ArrayList<>();
        for (Level level : Level.values())
            for (Scanner.Finding f : r.findings.values())
                if (f != null && level(f) == level && list.size() < MAX_FINDINGS) list.add(f);
        return list;
    }

    private static String assessment(Scanner.Result r) {
        if (r.invalid) return "Invalid file";
        if (r.strong()) return "Known client / sample indicators";
        if (r.review()) return "Review required";
        if (r.incomplete) return "Incomplete scan";
        return "No indicators found";
    }

    private static int[] summary(List<Scanner.Result> results, int n) {
        int[] counts = new int[5];
        for (int i = 0; i < n; i++) {
            Scanner.Result r = results.get(i);
            if (r == null) continue;
            boolean exact = false, strong = false, review = false;
            if(!r.invalid)for (Scanner.Finding f : r.findings.values()) {
                if (f == null) continue;
                Level level = level(f);
                if (level == Level.EXACT_REFERENCE_MATCH) exact = true;
                else if (level == Level.STRONG_FAMILY_INDICATOR) strong = true;
                else if (level == Level.COMBINED_INDICATORS || level == Level.WEAK_INDICATOR) review = true;
            }
            if (exact) counts[0]++;
            if (strong) counts[1]++;
            if (review) counts[2]++;
            if (r.incomplete) counts[3]++;
            if (r.invalid) counts[4]++;
        }
        return counts;
    }

    private static int[] confidenceCounts(List<Scanner.Result> results){
        int[] counts=new int[ResultPresentation.Confidence.values().length];
        for(Scanner.Result r:results)if(r!=null)counts[ResultPresentation.confidence(r).ordinal()]++;
        return counts;
    }
    private static void appendLogGroups(StringBuilder b,List<Scanner.Result> results){
        LogFindingGroups.Summary g=LogFindingGroups.summarize(results);
        if(g.logFiles==0)return;
        b.append("\nGROUPED LOG FINDINGS\n").append(g.reviewGroups).append(" review rule type(s) in ")
            .append(g.reviewFiles).append(" of ").append(g.logFiles).append(" log file result(s); ")
            .append(g.partialFiles).append(" partial, ").append(g.invalidFiles).append(" invalid.\n");
        for(LogFindingGroups.Group group:g.exported())b.append("  · ").append(safe(group.label,150))
            .append(" — ").append(group.tier().replace('_',' ').toLowerCase(Locale.ROOT)).append("; ")
            .append(group.occurrences).append(" recorded occurrence(s), ").append(group.logFiles)
            .append(" log file result(s), ").append(group.reviewFiles).append(" with review evidence, ")
            .append(group.partialFiles).append(" partial.\n");
        if(g.groupCount()>LogFindingGroups.EXPORT_GROUP_LIMIT)b.append("Additional rule groups omitted: ")
            .append(g.groupCount()-LogFindingGroups.EXPORT_GROUP_LIMIT).append(".\n");
        b.append(LogFindingGroups.LIMITATION).append('\n');
    }
    private static void appendLogGroupsJson(StringBuilder b,List<Scanner.Result> results){
        LogFindingGroups.Summary g=LogFindingGroups.summarize(results);
        b.append("{\"logFiles\":").append(g.logFiles).append(",\"reviewLogFiles\":").append(g.reviewFiles)
            .append(",\"partialLogFiles\":").append(g.partialFiles).append(",\"invalidLogFiles\":").append(g.invalidFiles)
            .append(",\"totalRuleGroups\":").append(g.groupCount()).append(",\"reviewRuleGroups\":").append(g.reviewGroups)
            .append(",\"ruleGroupsOmitted\":").append(Math.max(0,g.groupCount()-LogFindingGroups.EXPORT_GROUP_LIMIT)).append(',');
        field(b,"limitations",LogFindingGroups.LIMITATION,1000);b.append(",\"groups\":[");
        boolean first=true;
        for(LogFindingGroups.Group group:g.exported()){
            if(!first)b.append(',');first=false;b.append('{');field(b,"label",group.label,150);b.append(',');
            field(b,"highestEvidenceTier",group.tier(),60);
            b.append(",\"recordedOccurrences\":").append(group.occurrences).append(",\"logFileResults\":").append(group.logFiles)
                .append(",\"reviewLogFileResults\":").append(group.reviewFiles)
                .append(",\"partialLogFileResults\":").append(group.partialFiles).append('}');
        }
        b.append("]}");
    }

    public static String text(List<Scanner.Result> results, String packVersion) {
        StringBuilder b = new StringBuilder();
        results=ResultPresentation.prioritized(results);
        int n = Math.min(results.size(), MAX_RESULTS);
        b.append(Brand.REPORT).append("\nRule pack at export: ").append(safe(packVersion, 80))
            .append("\nFiles included: ").append(n).append(" / ").append(results.size()).append("\n");
        if (results.size() > n) b.append("Report limit reached; additional file results omitted.\n");
        int[] counts = summary(results, results.size());
        b.append("Exact reference matches: ").append(counts[0]).append(" file(s)\n")
            .append("Other strong family indicators: ").append(counts[1]).append(" file(s)\n")
            .append("Combined or weak indicators: ").append(counts[2]).append(" file(s)\n")
            .append("Incomplete coverage: ").append(counts[3]).append(" | Invalid files: ").append(counts[4]).append("\n")
            .append("Categories may overlap.\n");
        b.append("\nEVIDENCE TIERS (not probabilities or player verdicts)\n");
        int[] tiers=confidenceCounts(results);
        for(ResultPresentation.Confidence c:ResultPresentation.Confidence.values())b.append("  · ").append(c.label)
            .append(": ").append(tiers[c.ordinal()]).append(" file result(s)\n");
        b.append("Coverage is independent of evidence tier. Repeated indicators do not increase the tier.\n");
        b.append("\nINTERPRETATION\n")
            .append("Exact reference match: bytes match a cataloged reference SHA-256; a nested match may identify only the embedded archive.\n")
            .append("Strong family indicator: recognizable family signatures, not an exact file match.\n")
            .append("Combined / weak indicators: review in context; legitimate mods can behave similarly.\n")
            .append("Informational: context, not suspicion by itself.\n")
            .append(LIMITATION).append("\n").append(PRIVACY).append("\n");
        appendLogGroups(b,results);
        String cross=EvidenceCorrelation.report(results);if(!cross.isEmpty()){b.append("\nCROSS-SOURCE EVIDENCE\n");appendLines(b,cross);}
        String correlation = correlation(results, results.size());
        if (!correlation.isEmpty()) { b.append("\nCROSS-FILE CORRELATION (CONTEXT ONLY)\n"); appendLines(b, correlation); }
        for (int i = 0; i < n; i++) {
            if(b.length()>MAX_REPORT_CHARS){b.append("\nReport size limit reached; remaining file details omitted (").append(n-i).append("). Review smaller batches.\n");break;}
            Scanner.Result r = results.get(i);
            if (r == null) continue;
            b.append("\n--- FILE ").append(i + 1).append(" ---\n")
                .append("Name: ").append(safe(r.name, 240)).append("\nAssessment: ").append(assessment(r))
                .append("\nEvidence tier: ").append(ResultPresentation.confidenceLabel(r))
                .append(" — ").append(ResultPresentation.confidenceExplanation(ResultPresentation.confidence(r)))
                .append("\nRule pack at scan: ").append(safe(r.packVersion,80))
                .append("\nCoverage: ").append(r.invalid ? "Invalid input" : r.incomplete ? "Incomplete" : "No recorded scan-limit warnings")
                .append("\nSHA-256: ").append(hash(r).isEmpty() ? "Unavailable" : hash(r))
                .append("\nFormat: ").append(safe(r.format, 60)).append("\nInput bytes: ").append(r.bytes)
                .append("\nInspected bytes: ").append(r.inspectedBytes)
                .append("\nEntries: ").append(r.entries).append(" | Classes: ").append(r.classes)
                .append(" | Archives: ").append(r.archives).append(" | Log lines: ").append(r.logLines)
                .append(" | Skipped: ").append(r.skipped).append("\n");
            List<Scanner.Finding> ordered = ordered(r);
            if (ordered.isEmpty()) b.append("\nNo indicators recorded.\n");
            for (Level level : Level.values()) {
                boolean heading = false;
                for (Scanner.Finding f : ordered) if (level(f) == level) {
                    if (!heading) { b.append("\n").append(level.title.toUpperCase(Locale.ROOT)).append("\n"); heading = true; }
                    b.append("- ").append(safe(f.label, 150)).append(" (").append(f.count).append(" occurrences)\n");
                    for (int j = 0; j < Math.min(f.evidence.size(), MAX_SAMPLES); j++)
                        b.append("  · ").append(safe(f.evidence.get(j), 350)).append("\n");
                }
            }
            if (r.findings.size() > ordered.size()) b.append("Additional finding categories omitted by export limit.\n");
            if (!safe(r.format, 60).contains("LOG")) appendTextDetails(b, "Declared metadata (unverified)", r.metadata);
            appendTextDetails(b, "Coverage notes / warnings", r.warnings);
            if (!r.timeline.events().isEmpty() || r.timeline.omittedEvents() > 0) {
                b.append("\nLog timeline (context only):\n"); appendLines(b, r.timeline.report());
            }
        }
        return b.toString();
    }

    private static void appendTextDetails(StringBuilder b, String title, List<String> list) {
        if (list.isEmpty()) return;
        b.append("\n").append(title).append(":\n");
        for (int j = 0; j < Math.min(list.size(), MAX_DETAILS); j++)
            b.append("- ").append(safe(list.get(j), 350)).append("\n");
        if (list.size() > MAX_DETAILS) b.append("- Additional notes omitted.\n");
    }

    private static String correlation(List<Scanner.Result> results, int n) {
        List<Scanner.Result> limited = new ArrayList<>();
        for (int i = 0; i < n; i++) if (results.get(i) != null) limited.add(results.get(i));
        if (limited.size() < 2) return "";
        return LogTimeline.correlate(limited);
    }

    private static List<String> reportLines(String report) {
        List<String> lines = new ArrayList<>();
        if (report == null || report.isEmpty()) return lines;
        String[] parts = report.substring(0, Math.min(16384, report.length())).split("\\r?\\n", -1);
        for (int i = 0; i < Math.min(48, parts.length); i++) lines.add(safe(parts[i], 350));
        if (parts.length > 48 || report.length() > 16384) lines.add("Additional timeline context omitted by export limit.");
        return lines;
    }

    private static void appendLines(StringBuilder b, String report) {
        for (String line : reportLines(report)) b.append("  ").append(line).append('\n');
    }

    private static void quote(StringBuilder b, String value, int max) {
        String s = safe(value, max);
        b.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c == '<') b.append("\\u003c");
            else if (c == '>') b.append("\\u003e");
            else if (c == '&') b.append("\\u0026");
            else b.append(c);
        }
        b.append('"');
    }

    private static void field(StringBuilder b, String key, String value, int max) {
        b.append('"').append(key).append("\":");
        quote(b, value, max);
    }

    private static void stringArray(StringBuilder b, List<String> list, int limit) {
        b.append('[');
        for (int i = 0; i < Math.min(list.size(), limit); i++) {
            if (i > 0) b.append(',');
            quote(b, list.get(i), 350);
        }
        b.append(']');
    }

    /** Batch report adds traversal audit and aggregate local snapshot comparison. */
    public static String text(List<Scanner.Result> results,String packVersion,CoverageAudit audit,String comparison){
        return text(results,packVersion)+(audit==null?"":"\n"+audit.text())+"\n"+(comparison==null?"":comparison);
    }
    public static String json(List<Scanner.Result> results,String packVersion,CoverageAudit audit,String comparison){
        String base=json(results,packVersion).trim();
        StringBuilder b=new StringBuilder(base.substring(0,base.length()-1));
        b.append(",\"coverageAudit\":").append(audit==null?"null":audit.json()).append(",\"folderSnapshotComparison\":");
        quote(b,comparison,4096);return b.append("}\n").toString();
    }

    public static String json(List<Scanner.Result> results, String packVersion) {
        results=ResultPresentation.prioritized(results);
        int n = Math.min(results.size(), MAX_RESULTS);
        StringBuilder b = new StringBuilder("{\"schemaVersion\":1,");
        field(b,"application",Brand.NAME,40);b.append(',');
        field(b, "rulePackVersion", packVersion, 80);
        b.append(",\"totalFileResults\":").append(results.size()).append(",\"includedResultsLimit\":").append(n)
            .append(",\"reportTruncated\":").append(results.size() > n).append(',');
        int[] counts = summary(results, results.size());
        b.append("\"summary\":{\"exactReferenceFiles\":").append(counts[0])
            .append(",\"strongFamilyFiles\":").append(counts[1]).append(",\"reviewIndicatorFiles\":").append(counts[2])
            .append(",\"incompleteFiles\":").append(counts[3]).append(",\"invalidFiles\":").append(counts[4]).append("},");
        b.append("\"evidenceTierCounts\":{");int[] tiers=confidenceCounts(results);boolean firstTier=true;
        for(ResultPresentation.Confidence c:ResultPresentation.Confidence.values()){
            if(!firstTier)b.append(',');firstTier=false;quote(b,c.name(),60);b.append(':').append(tiers[c.ordinal()]);
        }
        b.append("},");field(b,"evidenceTierLimitations","Evidence tiers describe recorded evidence only, not probabilities, inspection coverage or whether a player cheated.",350);
        b.append(",\"logFindingGroups\":");appendLogGroupsJson(b,results);b.append(',');
        field(b, "limitations", LIMITATION, 1000); b.append(',');
        field(b, "privacy", PRIVACY, 500); b.append(",\"crossFileCorrelation\":");
        stringArray(b, reportLines(correlation(results, results.size())), 49); b.append(",\"crossSourceEvidence\":");stringArray(b,reportLines(EvidenceCorrelation.report(results)),100); b.append(",\"files\":[");
        boolean first = true;int omittedBySize=0;
        for (int i = 0; i < n; i++) {
            if(b.length()>MAX_REPORT_CHARS){omittedBySize=n-i;break;}
            Scanner.Result r = results.get(i);
            if (r == null) continue;
            if (!first) b.append(',');
            first = false;
            b.append('{'); field(b, "name", r.name, 240); b.append(',');
            field(b, "assessment", assessment(r), 80); b.append(',');
            field(b, "evidenceTier", ResultPresentation.confidence(r).name(),60);b.append(',');
            field(b,"evidenceTierExplanation",ResultPresentation.confidenceExplanation(ResultPresentation.confidence(r)),350);b.append(',');
            field(b, "coverageStatus", ResultPresentation.coverageLabel(r),60);b.append(',');
            field(b, "rulePackVersionAtScan", r.packVersion, 80); b.append(',');
            field(b, "format", r.format, 60); b.append(",\"sha256\":");
            if (hash(r).isEmpty()) b.append("null"); else quote(b, hash(r), 64);
            b.append(",\"invalid\":").append(r.invalid).append(",\"incomplete\":").append(r.incomplete)
                .append(",\"bytes\":").append(r.bytes).append(",\"inspectedBytes\":").append(r.inspectedBytes)
                .append(",\"entries\":").append(r.entries).append(",\"classes\":").append(r.classes)
                .append(",\"archives\":").append(r.archives).append(",\"logLines\":").append(r.logLines)
                .append(",\"skipped\":").append(r.skipped);
            List<Scanner.Finding> ordered = ordered(r);
            b.append(",\"findingsOmitted\":").append(Math.max(0, r.findings.size()-ordered.size())).append(",\"findings\":[");
            for (int j = 0; j < ordered.size(); j++) {
                Scanner.Finding f = ordered.get(j);
                if (j > 0) b.append(',');
                b.append('{'); field(b, "label", f.label, 150); b.append(',');
                field(b, "level", level(f).name(), 40);
                b.append(",\"occurrences\":").append(f.count).append(",\"evidence\":");
                stringArray(b, f.evidence, MAX_SAMPLES);
                b.append('}');
            }
            b.append("],\"metadata\":");
            stringArray(b, safe(r.format, 60).contains("LOG") ? java.util.Collections.<String>emptyList() : r.metadata, MAX_DETAILS);
            b.append(",\"warnings\":");
            stringArray(b, r.warnings, MAX_DETAILS);
            b.append(",\"logTimeline\":");
            stringArray(b, reportLines(r.timeline.events().isEmpty() && r.timeline.omittedEvents() == 0 ? "" : r.timeline.report()), 49);
            b.append(",\"logTimelineOmittedEvents\":").append(r.timeline.omittedEvents());
            b.append('}');
        }
        String output=b.append("],\"fileDetailsOmittedBySize\":").append(omittedBySize).append("}\n").toString();return omittedBySize>0?output.replaceFirst("\"reportTruncated\":false","\"reportTruncated\":true"):output;
    }
}
