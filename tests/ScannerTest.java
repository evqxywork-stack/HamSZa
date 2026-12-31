package dev.modguard;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.nio.file.*;

public final class ScannerTest {
 static int count=0;
 static void check(boolean value,String what){if(!value)throw new AssertionError(what);System.out.println("PASS "+(++count)+": "+what);}
 static Scanner.Result scan(File f)throws Exception{try(InputStream in=new FileInputStream(f)){return new Scanner().scan(in,f.getName(),new File(System.getProperty("java.io.tmpdir")));}}
 static void writeZip(File file,Map<String,byte[]> files)throws Exception{try(ZipOutputStream z=new ZipOutputStream(new FileOutputStream(file))){for(Map.Entry<String,byte[]> e:files.entrySet()){z.putNextEntry(new ZipEntry(e.getKey()));z.write(e.getValue());z.closeEntry();}}}
 static byte[] read(InputStream in)throws Exception{try(InputStream i=in;ByteArrayOutputStream o=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=i.read(b))>=0)o.write(b,0,n);return o.toByteArray();}}
 public static void main(String[] args)throws Exception{
  Path temp=Files.createTempDirectory("mg-test-");
  try{
   check(FolderPolicy.accepts("Sodium.jar","mods")&&FolderPolicy.accepts("latest.log","game")&&FolderPolicy.accepts("old.log.gz","logs"),"folder scan includes JAR/log/GZIP");
   check(FolderPolicy.accepts("latestlog.txt","launcher")&&FolderPolicy.accepts("debug.txt","launcher_log")&&FolderPolicy.accepts("1.txt","primary:Minecraft/launcher_log"),"launcher text logs selected");
   check(!FolderPolicy.accepts("passwords.txt","primary:Documents")&&!FolderPolicy.accepts("photo.jpg","primary:logs")&&!FolderPolicy.accepts("account.json","primary:Minecraft"),"automatic folder excludes unrelated files");
   check(FolderPolicy.accepts("client.json","game/config")&&FolderPolicy.accepts("client.toml","game/custom")&&FolderPolicy.accepts("options.txt","game"),"game config selection");
   check(!FolderPolicy.accepts("accounts.json","game/config")&&!FolderPolicy.accepts("refresh_token.json5","game/config")&&!FolderPolicy.accepts("data.zip","game/saves"),"private game files skipped");
   File cfg=temp.resolve("client.json").toFile();Files.write(cfg.toPath(),"{\"aimAssist\": true, \"triggerbot\":false, \"password\":\"PRIVATE_VALUE\"}".getBytes("UTF-8"));
   Scanner.Result config=scan(cfg);check(config.format.equals("TEXT CONFIG")&&config.findings.containsKey("Possible cheat-related config setting")&&!config.strong(),"enabled suspicious config is weak evidence");
   check(config.findings.get("Possible cheat-related config setting").count==1&&!config.report().contains("PRIVATE_VALUE"),"disabled flag ignored and values not exported");
   File normalCfg=temp.resolve("options.txt").toFile();Files.write(normalCfg.toPath(),"fov:90\nvsync:true\n".getBytes("UTF-8"));check(!scan(normalCfg).review(),"ordinary game options do not trigger config flag");
   File confidential=temp.resolve("accounts.json").toFile();Files.write(confidential.toPath(),"{\"aimAssist\":true}".getBytes("UTF-8"));Scanner.Result priv=scan(confidential);check(priv.bytes==0&&priv.incomplete&&!priv.review(),"credential file not read");
   File bigCfg=temp.resolve("large.cfg").toFile();Files.write(bigCfg.toPath(),new byte[ConfigScanner.MAX_BYTES+1]);check(scan(bigCfg).incomplete,"oversized config marked incomplete");
   File binCfg=temp.resolve("binary.cfg").toFile();Files.write(binCfg.toPath(),new byte[]{0,1,2});check(scan(binCfg).incomplete,"binary config marked incomplete");
   File yaml=temp.resolve("settings.yaml").toFile();Files.write(yaml.toPath(),"# triggerbot: true\nkill_aura: true\nautoClicker: false\n".getBytes("UTF-8"));Scanner.Result y=scan(yaml);check(y.review()&&y.findings.get("Possible cheat-related config setting").count==1,"simple YAML setting, comment and disabled flag ignored");
   File malformed=temp.resolve("bad.jar").toFile();Files.write(malformed.toPath(),new byte[]{1,2,3});
   check(scan(malformed).invalid,"malformed archive reported invalid");
   File empty=temp.resolve("empty.jar").toFile();writeZip(empty,new LinkedHashMap<>());
   check(scan(empty).incomplete,"empty archive not declared clean");
   Map<String,byte[]> unsafe=new LinkedHashMap<>();unsafe.put("../escape.class",new byte[]{1,2,3});File traversal=temp.resolve("traversal.jar").toFile();writeZip(traversal,unsafe);
   check(scan(traversal).incomplete&&!temp.resolve("escape.class").toFile().exists(),"unsafe path not extracted");
   File log=temp.resolve("latest.log").toFile();
   String contentsLog="[main/INFO] Loading 4 mods:\n  - orchard 1.9.3\n[main/INFO] JVMArg: -javaagent:/test/custom-agent.jar --accessToken NEVER_RETURN_ME\n[main/ERROR] checksum mismatch for library\n[Render thread/INFO] [CHAT] somebody said LiquidBounce\n";
   Files.write(log.toPath(),contentsLog.getBytes("UTF-8"));
   Scanner.Result report=scan(log);
   check(report.logLines==5&&report.findings.containsKey("Orchard — log trace")&&report.findings.containsKey("Java agent at startup")&&report.findings.containsKey("Integrity check error"),"technical log indicators");
   check(!report.report().contains("NEVER_RETURN_ME")&&!report.findings.containsKey("LiquidBounce — log trace"),"chat ignored; raw private token excluded");
   check(report.status().equals("REVIEW REQUIRED")&&report.report().contains("Format: TEXT LOG")&&report.report().contains("Line 2")&&!report.report().matches("(?s).*\\p{IsCyrillic}.*"),"English status and report labels");
   File gzip=temp.resolve("2026-12-31.log.gz").toFile();try(java.util.zip.GZIPOutputStream out=new java.util.zip.GZIPOutputStream(new FileOutputStream(gzip))){out.write(contentsLog.getBytes("UTF-8"));}
   check(scan(gzip).logLines==5&&scan(gzip).findings.containsKey("Orchard — log trace"),"compressed log parsed");
   File cleanLog=temp.resolve("launcher.txt").toFile();Files.write(cleanLog.toPath(),"JVMArg: -javaagent:/components/MioLibPatcher.jar\n[main/INFO] Loading 3 mods\n".getBytes("UTF-8"));
   Scanner.Result old=scan(cleanLog);check(!old.review(),"ordinary launcher Java agent informational");
   Scanner.Baseline baseline=new Scanner.Baseline(old.bytes,old.sha256);
   try(FileInputStream in=new FileInputStream(cleanLog)){check(new Scanner().scan(in,"launcher.txt",temp.toFile(),baseline).findings.containsKey("Baseline matches"),"same file baseline");}
   Files.write(cleanLog.toPath(),"[main/INFO] Started\n".getBytes("UTF-8"),StandardOpenOption.APPEND);
   try(FileInputStream in=new FileInputStream(cleanLog)){Scanner.Result newer=new Scanner().scan(in,"launcher.txt",temp.toFile(),baseline);check(newer.findings.containsKey("Log appended")&&!newer.review(),"append-only log baseline");}
   Files.write(cleanLog.toPath(),"[main/INFO] changed\n".getBytes("UTF-8"));
   try(FileInputStream in=new FileInputStream(cleanLog)){check(new Scanner().scan(in,"launcher.txt",temp.toFile(),baseline).findings.containsKey("Baseline changed"),"modified/truncated baseline");}
   if(args.length>=2){
    for(int k=0;k<2;k++){
     File source=new File(args[k]);Scanner.Result exact=scan(source);String label=k==0?"Doomsday":"Orchard";
     check(exact.strong()&&exact.findings.containsKey(label+" — reference sample match")&&exact.status().equals("KNOWN CLIENT / SAMPLE"),label+" sample exact hash and English verdict");
     check(exact.findings.containsKey("Possible obfuscation")&&exact.findings.containsKey("Hidden or packed code: review required")&&exact.incomplete,label+" structural and coverage indicators");
     File renamed=temp.resolve("renamed-"+k+".jar").toFile();Files.copy(source.toPath(),renamed.toPath());
     check(scan(renamed).findings.containsKey(label+" — reference sample match"),label+" renamed file still identified");
     Map<String,byte[]> contents=new LinkedHashMap<>();
     try(ZipFile zip=new ZipFile(source)){Enumeration<? extends ZipEntry> it=zip.entries();while(it.hasMoreElements()){ZipEntry e=it.nextElement();if(!e.isDirectory()&&!e.getName().endsWith("fabric.mod.json"))contents.put(e.getName(),read(zip.getInputStream(e)));}}
     contents.put("test-marker.txt","local QA only".getBytes("UTF-8"));
     File repacked=temp.resolve("repacked-"+k+".jar").toFile();writeZip(repacked,contents);
     Scanner.Result changed=scan(repacked);
     check(!changed.strong()&&changed.findings.containsKey(label+" — class-set match"),label+" repack detected without exact SHA");
     check(changed.findings.containsKey("Hidden or packed code: review required"),label+" repack retains independent heuristic");
     File container=temp.resolve("container-"+k+".zip").toFile();Map<String,byte[]> inner=new LinkedHashMap<>();inner.put("mods/sample.jar",Files.readAllBytes(source.toPath()));writeZip(container,inner);
     check(scan(container).strong(),label+" nested archive detected");
    }
   }
   for(int i=2;i<args.length;i++){
      File f=new File(args[i]);Scanner.Result r=scan(f);
      if(f.getName().startsWith("Wurst-Client")||f.getName().startsWith("meteor-client")||f.getName().startsWith("thunderhack")||f.getName().startsWith("NovaClient")||f.getName().startsWith("donut-client")){
       String name=f.getName().startsWith("Wurst")?"Wurst Client":f.getName().startsWith("meteor")?"Meteor Client":f.getName().startsWith("thunderhack")?"ThunderHack Recode":f.getName().startsWith("NovaClient")?"NovaClient":"Donut Client";
       check(r.strong()&&r.findings.containsKey(name+" — published build match"),"public client exact match: "+name);
       check(r.findings.containsKey(name)&&r.findings.containsKey("Auto attack / KillAura"),"independent family and feature evidence: "+name);
       check(r.findings.containsKey("Structural similarity — "+name),"structural catalog matches: "+name);
      }else check(!r.review()&&!r.invalid&&!r.incomplete&&r.classes>0,"normal mod: "+f.getName());
   }
  }finally{try(java.util.stream.Stream<Path> paths=Files.walk(temp)){paths.sorted(Comparator.reverseOrder()).forEach(p->{try{Files.delete(p);}catch(IOException ignored){}});}}
  System.out.println("TOTAL "+count+" PASS");
 }
}
