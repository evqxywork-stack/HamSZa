package dev.modguard;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

public final class CoverageAuditTest {
    private static int checks;
    private static void check(boolean value, String test) {
        if (!value) throw new AssertionError(test);
        System.out.println("PASS "+(++checks)+": "+test);
    }
    public static void main(String[] args) throws Exception {
        CoverageAudit audit = new CoverageAudit(2, 1);
        check(audit.candidates()==2 && audit.incomplete(), "Direct selected candidates; audit still in progress");
        audit.visited(); audit.visited(); audit.visited();
        audit.candidate(); audit.candidate();
        audit.skip(CoverageAudit.Reason.PRIVATE_FOLDER,"/storage/accounts/DO_NOT_SHARE_CREDENTIALS");
        audit.skip(CoverageAudit.Reason.UNSUPPORTED,"/storage/minecraft/DO_NOT_SHARE_IMAGE.png");
        audit.skip(CoverageAudit.Reason.FOLDER_UNAVAILABLE,"content://private.provider/tree/SECRET_DOCUMENT_ID");
        audit.fileFinished(false,false,"root/mods/PRIVATE_MOD_NAME.jar");
        audit.fileFinished(false,true,"root/logs/PRIVATE_LOG_NAME.log");
        audit.fileFinished(true,true,"root/config/PRIVATE_CONFIG_NAME.json");
        audit.finish(true);
        String text = audit.text(), json = audit.json();
        check(audit.candidates()==4 && audit.completed()==1 && audit.partiallyScanned()==1 &&
            audit.failed()==1 && audit.unscanned()==1, "Distinct complete, partial, failed and unscanned counts");
        check(audit.incomplete() && text.contains("Coverage: INCOMPLETE") && json.contains("\"incomplete\":true"), "Coverage explicitly incomplete");
        check(text.contains("Private folder excluded by policy: 1") && text.contains("Folder access/query failed: 1") &&
            json.contains("\"FOLDER_UNAVAILABLE\":1") && json.contains("\"CANCELLED\":1"), "Policy exclusions separate from access and cancellation reasons");
        check(json.contains("\"candidates\":4") && json.contains("\"scanned\":2") &&
            json.contains("\"attempted\":3") && json.contains("\"visitedEntries\":3"), "Structured counters");
        for (String secret : new String[]{"DO_NOT_SHARE_CREDENTIALS","DO_NOT_SHARE_IMAGE","SECRET_DOCUMENT_ID","PRIVATE_MOD_NAME","PRIVATE_LOG_NAME","PRIVATE_CONFIG_NAME","content://","/storage/"})
            check(!text.contains(secret) && !json.contains(secret), "No literal private value: "+secret);
        check(text.contains("[mods; JAR]") && text.contains("[logs; log]") && text.contains("[config; config]"), "Generic category retained without names");
        check(text.contains("does not establish that a device or player is clean"), "No clean guarantee");
        audit.candidate(); audit.visited(); audit.skip(CoverageAudit.Reason.DUPLICATE,null); audit.finish(false);
        check(text.equals(audit.text()), "Finished audit immutable; duplicate finish ignored");
        CoverageAudit normal = new CoverageAudit(1,0);
        normal.skip(CoverageAudit.Reason.DUPLICATE,"some.jar");
        normal.skip(CoverageAudit.Reason.PRIVATE_FILE,"accounts.json");
        normal.fileFinished(false,false,"some.jar"); normal.finish(false);
        check(!normal.incomplete() && normal.text().contains("NO RECORDED COVERAGE GAPS") &&
            normal.text().contains("Excluded files were not checked"), "Intentional exclusions do not masquerade as incomplete inspection, but limits explicit");
        CoverageAudit empty = new CoverageAudit(0,1).finish(false);
        check(empty.text().contains("NO SUPPORTED CANDIDATES DISCOVERED"), "No candidates not confused with scan verdict");
        CoverageAudit limits = new CoverageAudit(0,1);
        limits.skip(CoverageAudit.Reason.DEPTH_LIMIT,"foo");
        limits.skip(CoverageAudit.Reason.VISIT_LIMIT,"foo");
        limits.skip(CoverageAudit.Reason.FILE_LIMIT,"foo"); limits.finish(false);
        check(limits.incomplete() && limits.json().contains("\"DEPTH_LIMIT\":1") &&
            limits.json().contains("\"FILE_LIMIT\":1") && limits.json().contains("\"VISIT_LIMIT\":1"), "Unknown descendants limited; no false completeness");
        CoverageAudit massive = new CoverageAudit(0,1);
        for(int i=0;i<1000;i++) massive.skip(CoverageAudit.Reason.UNSUPPORTED,"DO_NOT_SHARE"+i);
        massive.skip(CoverageAudit.Reason.FOLDER_UNAVAILABLE,"SECRET_AFTER_LIMIT"); massive.finish(false);
        check(massive.text().contains("976 additional note(s) omitted") &&
            massive.text().contains("Folder access/query failed [selected location; item]") &&
            massive.json().contains("\"UNSUPPORTED\":1000") && massive.json().length()<10000, "Bounded notes and full aggregate counts; important note retained");
        if(args.length>0)Files.write(Paths.get(args[0]),json.getBytes(StandardCharsets.UTF_8));
    }
}
