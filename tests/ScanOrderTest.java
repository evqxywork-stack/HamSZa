package dev.modguard;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.zip.*;
public final class ScanOrderTest {
    private static int n;
    private static void check(boolean b,String m){if(!b)throw new AssertionError(m);n++;}
    public static void main(String[] args)throws Exception{
        List<ScanOrder.Candidate<String>> files=new ArrayList<>();
        for(int i=0;i<650;i++)files.add(new ScanOrder.Candidate<>("cfg"+i,"config"+i+".json",i,false));
        for(int i=0;i<51;i++)files.add(new ScanOrder.Candidate<>("log"+i,"2026-12-"+i+".log.gz",i,false));
        for(int i=0;i<49;i++)files.add(new ScanOrder.Candidate<>("mod"+i,"mod"+i+".jar",i,false));
        files.add(new ScanOrder.Candidate<>("target","reference-test.jar",0,false));
        files.add(new ScanOrder.Candidate<>("latest","latest.log",0,false));
        List<ScanOrder.Candidate<String>> ordered=ScanOrder.ordered(files);
        check(ordered.subList(0,50).stream().allMatch(c->c.name.endsWith(".jar")),"all archives ahead of low priority files");
        check(ordered.stream().limit(FolderPolicy.MAX_FILES).anyMatch(c->c.item.equals("target")),"mod retained even after >500 configs");
        check(ordered.get(50).item.equals("latest"),"current log before configs and historical logs");
        check(FolderPolicy.MAX_FILES==500&&FolderPolicy.MAX_VISITED>=files.size(),"bounded expanded budget");
        CoverageAudit audit=new CoverageAudit(0,1);
        for(ScanOrder.Candidate<String> c:ordered)audit.candidate();
        for(int i=0;i<FolderPolicy.MAX_FILES;i++)audit.fileFinished(false,false,ordered.get(i).name);
        for(int i=FolderPolicy.MAX_FILES;i<ordered.size();i++)audit.skip(CoverageAudit.Reason.FILE_LIMIT,ordered.get(i).name);
        audit.finish(false);
        check(audit.unscanned()==ordered.size()-FolderPolicy.MAX_FILES&&audit.incomplete(),"unscanned discovered files counted");
        File tmp=Files.createTempDirectory("hamsza-test").toFile();
        try{
            String log="[21:54:44] [main/INFO]: Loading Minecraft 1.21.11 with Fabric Loader 0.20.1\n"+
                "[21:54:44] [main/INFO]: Loading 2 mods:\n"+
                " - creativecore 2.14.11\n - renamedexample 23.4+1.21.11\n";
            Scanner.Result r=new Scanner().scan(new ByteArrayInputStream(log.getBytes(StandardCharsets.UTF_8)),"latest.log",tmp);
            check(!r.review()&&!r.strong(),"unknown mod ID is not a cheat signature");
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try(ZipOutputStream z=new ZipOutputStream(bytes)){
                z.putNextEntry(new ZipEntry("fabric.mod.json"));
                z.write("{\"id\":\"renamedexample\",\"version\":\"23.4+1.21.11\"}".getBytes(StandardCharsets.UTF_8));z.closeEntry();
            }
            Scanner.Result jar=new Scanner().scan(new ByteArrayInputStream(bytes.toByteArray()),"[CreativeCore] CreativeCore_FABRIC_v2.14.11_mc1.21.11.jar",tmp);
            check(jar.findings.containsKey("Integrity catalog: publisher filename differs")&&!jar.strong(),"official filename mismatch review");
            Scanner.Result log2=new Scanner().scan(new ByteArrayInputStream(log.getBytes(StandardCharsets.UTF_8)),"other.log",tmp);
            check(EvidenceCorrelation.reviewArchiveLinks(Arrays.asList(jar,r,log2)).size()==1
                &&EvidenceCorrelation.reviewArchiveLinks(Arrays.asList(jar,r,log2)).get(0).contains("2 distinct log"),"group same declared identity across two logs");
            Scanner.Result mismatching=new Scanner().scan(new ByteArrayInputStream(log.replace("renamedexample","anotherexample").getBytes(StandardCharsets.UTF_8)),"other.log",tmp);
            check(EvidenceCorrelation.reviewArchiveLinks(Arrays.asList(jar,mismatching)).isEmpty(),"renamed ID is not silently attributed");
            List<Scanner.Result> all=new ArrayList<>();
            for(int i=0;i<499;i++)all.add(new Scanner.Result("ordinary-"+i+".json"));
            all.add(jar);
            String report=EvidenceReport.json(all,"test");
            check(report.contains("\"totalFileResults\":500")&&report.contains("\"reviewIndicatorFiles\":1"),"full summary beyond old 100-file limit");
            check(report.indexOf(jar.name)<report.indexOf("ordinary-0.json"),"review findings prioritized");
        }finally{tmp.delete();}
        System.out.println("ScanOrderTest: "+n+" checks passed");
    }
}
