package dev.modguard;
import java.io.*;
import java.nio.file.*;
import java.util.*;
public final class CaseStoreTest{
 static int n;
 static void check(boolean b,String t){if(!b)throw new AssertionError(t);System.out.println("PASS "+(++n)+": "+t);}
 static void reject(Run r)throws Exception{try{r.run();throw new AssertionError("Expected IOException");}catch(IOException expected){}}
 interface Run{void run()throws Exception;}
 public static void main(String[] args)throws Exception{
   Path dir=Files.createTempDirectory("mg-cases-");
   try{
    CaseStore s=new CaseStore(dir.toFile());boolean[] yes={true,true,false,true,false},no={false,true,true,true,true};
    check(s.list().isEmpty(),"empty case directory");
    reject(()->s.save(no,"report"));check(s.list().isEmpty(),"consent is required");
    CaseStore.Entry a=s.save(yes,"Review evidence only");
    check(s.list().size()==1,"case save");
    check(s.read(a.id).contains("[ ] Coverage")&&s.read(a.id).contains("[x] Consent")&&s.read(a.id).contains("Review evidence only"),"checklist and report retained");
    CaseStore reopened=new CaseStore(dir.toFile());check(reopened.read(a.id).equals(s.read(a.id)),"persists across reopen");
    reject(()->s.read("../private.txt"));reject(()->s.delete("../private.txt"));check(s.list().size()==1,"invalid path rejected");
    reject(()->s.save(new boolean[]{true},"report"));reject(()->s.save(yes,""));check(s.list().size()==1,"invalid checklist and empty report rejected");
    char[] huge=new char[CaseStore.MAX_BYTES];Arrays.fill(huge,'x');reject(()->s.save(yes,new String(huge)));check(s.list().size()==1,"bounded case size");
    for(int i=1;i<CaseStore.MAX_CASES;i++)s.save(yes,"report "+i);
    reject(()->s.save(yes,"overflow"));check(s.list().size()==CaseStore.MAX_CASES,"case count limit does not silently delete");
    check(s.delete(a.id)&&s.list().size()==CaseStore.MAX_CASES-1,"explicit case removal");
    CoverageAudit audit=new CoverageAudit(1,0);audit.fileFinished(false,false,"selected.jar");audit.finish(false);
    String summary=EvidenceReport.text(Collections.emptyList(),"r1",audit,"Added: 1");
    String json=EvidenceReport.json(Collections.emptyList(),"r1",audit,"Added: 1 \"review\"");
    check(summary.contains("COVERAGE AUDIT")&&summary.contains("Added: 1")&&json.contains("\"coverageAudit\":{")&&json.contains("\"folderSnapshotComparison\":"),"combined evidence export contains audit and snapshot comparison");
    if(args.length>0)Files.write(Paths.get(args[0]),json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
   }finally{try(java.util.stream.Stream<Path> paths=Files.walk(dir)){paths.sorted(Comparator.reverseOrder()).forEach(p->{try{Files.delete(p);}catch(IOException ignored){}});}}
   System.out.println("CaseStoreTest: "+n+" checks passed");
 }
}
