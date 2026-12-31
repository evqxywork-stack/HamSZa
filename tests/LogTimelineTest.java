package dev.modguard;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipOutputStream;
import java.util.zip.ZipEntry;

public final class LogTimelineTest {
    private static int passes;
    private static void check(boolean yes,String message){
        if(!yes)throw new AssertionError(message);
        System.out.println("PASS "+(++passes)+": "+message);
    }
    private static Scanner.Result scan(String text,boolean gzip)throws IOException{
        byte[] bytes=text.getBytes(StandardCharsets.UTF_8);
        if(gzip){ByteArrayOutputStream out=new ByteArrayOutputStream();try(GZIPOutputStream gz=new GZIPOutputStream(out)){gz.write(bytes);}bytes=out.toByteArray();}
        return new Scanner().scan(new ByteArrayInputStream(bytes),gzip?"synthetic.log.gz":"synthetic.log",new File(System.getProperty("java.io.tmpdir")));
    }
    private static LogTimeline.Event event(Scanner.Result r,LogTimeline.Kind kind,String id){
        for(LogTimeline.Event e:r.timeline.events())if(e.kind==kind&&(id==null||e.mod!=null&&e.mod.id.equals(id)))return e;
        return null;
    }
    public static void main(String[] args)throws Exception{
        String raw="[2026-12-31 18:00:00+05:00] [main/INFO]: Loading Minecraft 1.21.11 with Fabric Loader 0.16.10\n"+
            "[18:00:02] [main/INFO]: Loading 3 mods:\n"+
            "\t- orchard 1.9.3\n"+
            "\t   |-- fabric-api 0.123.4+1.21.11\n"+
            "\t   \\-- toolmod 1.2.3\n"+
            "[18:00:04] [main/INFO]: Loaded mod orchard version 1.9.3\n"+
            "[18:00:05] [main/ERROR]: Failed to load mod toolmod: private/path/DO_NOT_EXPORT\n"+
            "2026-12-31T18:00:06Z [main/INFO]: Discovered mod othermod 2.0\n"+
            "[18:00:08] [main/INFO]: JVMArg: -javaagent:/secret/file.jar --accessToken NEVER_RETURN_ME\n"+
            "[18:00:09] [main/INFO]: -agentpath:/private/agent.so\n"+
            "[18:00:10] [main/ERROR]: checksum mismatch /private/library TOKEN\n"+
            "[Render thread/INFO] [CHAT] Loaded mod liquidbounce version 1.2\n"+
            "[Render thread/INFO]: <alice> loaded LiquidBounce; checksum mismatch\n"+
            "[18:00:11] [main/INFO]: Class redefined private/CLASSNAME\n"+
            "[2026-02-31 18:00:12] [main/INFO]: instrumentation agent attached\n";
        Scanner.Result r=scan(raw,false);
        LogTimeline.Event loader=event(r,LogTimeline.Kind.LOADER,null);
        check(loader!=null&&loader.loader==LogTimeline.Loader.FABRIC&&loader.timeBasis==LogTimeline.TimeBasis.DATE_AND_TIME&&loader.timestamp.endsWith("+05:00"),"dated loader context with explicit timezone");
        LogTimeline.Event found=event(r,LogTimeline.Kind.MOD_DISCOVERED,"orchard");
        check(found!=null&&found.line==3&&found.mod.version.equals("1.9.3")&&found.timeBasis==LogTimeline.TimeBasis.UNSPECIFIED,"multiline mod list is discovery, no invented time");
        check(event(r,LogTimeline.Kind.MOD_DISCOVERED,"fabric-api")!=null&&event(r,LogTimeline.Kind.MOD_DISCOVERED,"toolmod")!=null,"nested mod list parsed");
        LogTimeline.Event loaded=event(r,LogTimeline.Kind.MOD_LOADED,"orchard");
        check(loaded!=null&&loaded.timeBasis==LogTimeline.TimeBasis.CLOCK_ONLY&&loaded.timestamp.equals("18:00:04"),"explicit load and clock-only time");
        check(event(r,LogTimeline.Kind.MOD_FAILED,"toolmod")!=null&&event(r,LogTimeline.Kind.MOD_LOADED,"toolmod")==null,"failure is not a successful load");
        check(event(r,LogTimeline.Kind.MOD_DISCOVERED,"othermod")!=null&&event(r,LogTimeline.Kind.MOD_DISCOVERED,"othermod").timestamp.endsWith("Z"),"unbracketed ISO timestamp and record");
        check(event(r,LogTimeline.Kind.JAVA_AGENT,null)!=null&&event(r,LogTimeline.Kind.NATIVE_AGENT,null)!=null&&event(r,LogTimeline.Kind.INTEGRITY_ERROR,null)!=null,"agent and integrity indicators");
        check(!r.findings.containsKey("LiquidBounce — log trace")&&event(r,LogTimeline.Kind.MOD_LOADED,"liquidbounce")==null,"structured and player chat ignored");
        String report=r.report()+r.timeline.report();
        check(!report.contains("NEVER_RETURN_ME")&&!report.contains("DO_NOT_EXPORT")&&!report.contains("private/")&&!report.contains("alice")&&!report.contains("secret/")&&!report.contains("CLASSNAME"),"raw log, paths and secrets excluded");
        check(!report.contains("2026-02-31")&&report.contains("date unknown")&&report.contains("does not prove execution"),"uncertain dates and limitations explicit");
        check(scan(raw,true).timeline.events().size()==r.timeline.events().size(),"same events for gzip");
        check(LogTimeline.ModIdentity.create("../../file","1.0")==null&&LogTimeline.ModIdentity.create("valid","https://secret").version.isEmpty(),"unsafe metadata excluded");
        Scanner.Result jr=new Scanner.Result("private-name.jar");
        jr.modIdentities.add(LogTimeline.ModIdentity.create("orchard","1.9.3"));
        jr.modIdentities.add(LogTimeline.ModIdentity.create("toolmod","8.0"));
        jr.modIdentities.add(LogTimeline.ModIdentity.create("othermod",null));
        String correlation=LogTimeline.correlate(Arrays.asList(r,jr));
        check(correlation.contains("ID and declared version match")&&correlation.contains("declared versions differ")&&correlation.contains("version unknown"),"version-aware cross-file correlation");
        check(correlation.contains("MOD FAILED")&&!correlation.contains("private-name.jar")&&correlation.contains("does not establish"),"correlation does not disclose file names or claim verified load");
        ByteArrayOutputStream jarBytes=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(jarBytes)){
            zip.putNextEntry(new ZipEntry("fabric.mod.json"));
            zip.write("{\"schemaVersion\":1,\"id\":\"orchard\",\"version\":\"1.9.3\",\"name\":\"Synthetic Test\"}".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        Scanner.Result realJar=new Scanner().scan(new ByteArrayInputStream(jarBytes.toByteArray()),"synthetic.jar",new File(System.getProperty("java.io.tmpdir")));
        check(realJar.modIdentities.contains(LogTimeline.ModIdentity.create("orchard","1.9.3")),"scanner extracts structured declared ID from synthetic JAR");
        check(LogTimeline.correlate(Arrays.asList(r,realJar)).contains("ID and declared version match"),"correlation works end-to-end for selected actual synthetic JAR and log bytes");
        StringBuilder many=new StringBuilder("[main/INFO] Loading 2000 mods:\n");
        for(int i=0;i<2000;i++)many.append("- mod").append(i).append(" 1.0\n");
        many.append("[main/ERROR] integrity check failed\n");
        Scanner.Result capped=scan(many.toString(),false);
        check(capped.timeline.events().size()<=512&&capped.timeline.omittedEvents()>0&&event(capped,LogTimeline.Kind.INTEGRITY_ERROR,null)!=null,"bounded events reserve space for integrity signals");
        Scanner.Result outside=scan("- orphan 1.0\n[main/INFO] Loading 2 mods:\n- realmod 1.0\n[main/INFO] unrelated\n- stranger 2.0\n",false);
        check(event(outside,LogTimeline.Kind.MOD_DISCOVERED,"realmod")!=null&&event(outside,LogTimeline.Kind.MOD_DISCOVERED,"stranger")==null&&event(outside,LogTimeline.Kind.MOD_DISCOVERED,"orphan")==null,"mod entries require active list context");
        System.out.println("TOTAL "+passes+" PASS");
    }
}
