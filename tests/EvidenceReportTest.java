package dev.modguard;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class EvidenceReportTest {
    private static int checks;
    private static void check(boolean value, String test) {
        if (!value) throw new AssertionError(test);
        System.out.println("PASS " + (++checks) + ": " + test);
    }

    public static void main(String[] args) throws Exception {
        Scanner.Result r = new Scanner.Result("example\"<>&\\.jar");
        r.sha256 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
        r.classes = 5; r.entries = 7; r.bytes = 4000; r.inspectedBytes = 2500;
        r.sourceKey = "NEVER_EXPORT_SOURCE_URI"; r.packVersion = "earlier-scan-revision";
        r.modIdentities.add(LogTimeline.ModIdentity.create("orchard", "1.0"));
        r.finding("Baseline matches", 0, "SHA-256 unchanged");
        r.finding("Possible obfuscation", 1, "Weak indication");
        r.finding("Orchard — class-set match", 2, "Resources may differ");
        r.finding("Known family", 3, "Family anchor found");
        r.finding("Doomsday — reference sample match", 3, "Exact SHA-256");
        r.finding("Signed pack match: Meteor", 3, "Reference pack SHA-256");
        r.warn("Native code not analyzed");
        String logContent = "[main/INFO] JVMArg: -javaagent:custom.jar --accessToken NEVER_RETURN_PRIVATE_TOKEN\n"
            + "[main/INFO] Loading 1 mods:\n - orchard 1.0\n"
            + "[Render thread/INFO] [CHAT] PRIVATE_MESSAGE_CONTENT\n";
        Scanner.Result log;
        try (ByteArrayInputStream in = new ByteArrayInputStream(logContent.getBytes(StandardCharsets.UTF_8))) {
            log = new Scanner().scan(in, "latest.log", new File(System.getProperty("java.io.tmpdir")));
        }
        log.metadata.add("NEVER_EXPORT_LOG_METADATA");
        List<Scanner.Result> results = Arrays.asList(r, log);
        String text = EvidenceReport.text(results, "test-revision-7");
        String json = EvidenceReport.json(results, "test-revision-7");
        check(text.contains(r.sha256) && json.contains(r.sha256), "SHA-256 and pack revision");
        check(text.contains("test-revision-7") && json.contains("test-revision-7") && text.contains("earlier-scan-revision") && json.contains("earlier-scan-revision"), "Rule pack revision at export and time of scan");
        check(text.indexOf("EXACT REFERENCE MATCH") < text.indexOf("STRONG FAMILY INDICATOR") &&
            text.indexOf("STRONG FAMILY INDICATOR") < text.indexOf("COMBINED INDICATORS"), "Evidence sorted strongest first");
        check(json.contains("\"label\":\"Doomsday — reference sample match\",\"level\":\"EXACT_REFERENCE_MATCH\"") &&
            json.contains("\"label\":\"Signed pack match: Meteor\",\"level\":\"EXACT_REFERENCE_MATCH\""), "Exact matches distinguished from other findings");
        check(json.contains("\"label\":\"Known family\",\"level\":\"STRONG_FAMILY_INDICATOR\"") &&
            json.contains("\"label\":\"Baseline matches\",\"level\":\"INFORMATIONAL\""), "Family indicator and baseline informational");
        check(text.contains("Coverage: Incomplete") && json.contains("\"incomplete\":true"), "Incomplete coverage independent of positive finding");
        check(text.contains("Never use these findings alone as grounds for a ban.") && json.contains("Never use these findings alone as grounds for a ban."), "No automatic sanctions; limitations explicit");
        check(!text.contains("NEVER_RETURN_PRIVATE_TOKEN") && !json.contains("NEVER_RETURN_PRIVATE_TOKEN") &&
            !text.contains("PRIVATE_MESSAGE_CONTENT") && !json.contains("PRIVATE_MESSAGE_CONTENT") &&
            !text.contains("NEVER_EXPORT_LOG_METADATA") && !json.contains("NEVER_EXPORT_LOG_METADATA") &&
            !text.contains("NEVER_EXPORT_SOURCE_URI") && !json.contains("NEVER_EXPORT_SOURCE_URI"), "Raw log lines, private tokens, source identifiers and log metadata excluded");
        check(text.contains("Log timeline") && json.contains("\"logTimeline\":[") &&
            text.contains("Cross-file log / JAR correlation") && json.contains("ID and declared version match"), "Sanitized timeline and cross-file correlation exported");
        check(json.contains("example\\\"\\u003c\\u003e\\u0026\\\\.jar"), "JSON escaping for untrusted names");
        Scanner.Result invalid = new Scanner.Result("bad.jar"); invalid.invalid = true;
        check(EvidenceReport.json(Collections.singletonList(invalid),"v").contains("\"sha256\":null") &&
            EvidenceReport.text(Collections.singletonList(invalid),"v").contains("Invalid input"), "Invalid file and unavailable hash");
        List<Scanner.Result> large = new ArrayList<>();
        for (int i=0; i<510; i++) large.add(new Scanner.Result("file" + i + ".jar"));
        check(EvidenceReport.text(large,"v").contains("500 / 510") && EvidenceReport.json(large,"v").contains("\"reportTruncated\":true") &&
            !EvidenceReport.json(large,"v").contains("file509.jar"), "Bounded report and disclosed truncation");
        check(EvidenceReport.json(Collections.<Scanner.Result>emptyList(),"v").contains("\"files\":[]"), "Empty export");
        check(json.contains("\"evidenceTier\":\"EXACT_REFERENCE_ARTIFACT\"")&&json.contains("\"coverageStatus\":\"Partial coverage\"")
                &&json.contains("\"evidenceTierCounts\""),"structured evidence tier independent from coverage");
        List<Scanner.Result> repeated=new ArrayList<>();
        for(int i=0;i<51;i++){
            Scanner.Result item=new Scanner.Result("private-log-name-"+i+".log");
            item.format=i%2==0?"TEXT LOG":"GZIP LOG";
            item.finding("Integrity check error",1,"raw log private fixture");
            item.finding("Integrity check error",1,"raw log private fixture");
            if(i%2==0)item.warn("limit");
            repeated.add(item);
        }
        Scanner.Result informative=new Scanner.Result("normal.log");informative.format="TEXT LOG";informative.finding("Java agent at startup",0,"utility");
        repeated.add(informative);
        Scanner.Result invalidLog=new Scanner.Result("invalid.log");invalidLog.format="GZIP LOG";invalidLog.invalid=true;
        invalidLog.finding("Integrity check error",2,"not reliably parsed");repeated.add(invalidLog);
        Scanner.Result archive=new Scanner.Result("archive.jar");archive.finding("Integrity check error",2,"other source");repeated.add(archive);
        LogFindingGroups.Summary grouped=LogFindingGroups.summarize(repeated);
        check(grouped.logFiles==53&&grouped.reviewFiles==51&&grouped.reviewGroups==1&&grouped.partialFiles==26&&grouped.invalidFiles==1,
                "51 repeated warnings grouped with accurate coverage, excludes archive findings");
        LogFindingGroups.Group group=grouped.groups.get(0);
        check(group.label.equals("Integrity check error")&&group.occurrences==102&&group.logFiles==51&&group.reviewFiles==51
                &&group.tier().equals("LIMITED_SIGNAL"),"occurrence and log counts exact; repetition never raises level");
        String groupedReport=LogFindingGroups.report(repeated),groupedJson=EvidenceReport.json(repeated,"v");
        check(groupedReport.contains("not distinct events, sessions, cheats or players")&&!groupedReport.contains("private-log-name")
                &&!groupedReport.contains("raw log private fixture"),"group report uses rule names and aggregate counts only");
        check(groupedJson.contains("\"logFindingGroups\":{\"logFiles\":53,\"reviewLogFiles\":51")
                &&groupedJson.contains("\"recordedOccurrences\":102,\"logFileResults\":51"),"structured grouped report preserves counts");
        List<Scanner.Result> manyGroups=new ArrayList<>();
        for(int i=0;i<75;i++){
            Scanner.Result result=new Scanner.Result("fixture.log");result.format="TEXT LOG";result.finding("Rule "+i,1,"fixture");
            manyGroups.add(result);
        }
        check(LogFindingGroups.summarize(manyGroups).exported().size()==64
                &&EvidenceReport.json(manyGroups,"v").contains("\"ruleGroupsOmitted\":11"),"bounded export discloses omitted groups");
        if (args.length > 0) Files.write(Paths.get(args[0]), json.getBytes(StandardCharsets.UTF_8));
    }
}
