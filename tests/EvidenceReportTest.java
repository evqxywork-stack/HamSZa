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
        if (args.length > 0) Files.write(Paths.get(args[0]), json.getBytes(StandardCharsets.UTF_8));
    }
}
