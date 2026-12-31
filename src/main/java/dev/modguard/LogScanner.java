package dev.modguard;

import java.io.*;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import java.nio.charset.StandardCharsets;

/** Offline log indicators, no raw lines in reports. Edited/deleted logs cannot establish integrity. */
final class LogScanner {
    private static final long MAX_BYTES=16L*1024*1024;
    private static final int MAX_LINES=150000, MAX_LINE=8192;
    private static final Pattern TECH=Pattern.compile("(?i)(fabricloader|fabric loader|modlauncher|forge|neoforge|quilt loader|loading [0-9]+ mods|initializ|starting|loaded|classloader|javaagent|jvmarg|java arguments|launch arguments|exception|\\bat\\s+[a-z0-9_$]+\\.|mixin|hash mismatch|checksum mismatch|integrity check|classpath|signature verification|instrumentation)");
    private static final Pattern MOD_ENTRY=Pattern.compile("(?i)^\\s*(?:.*?\\]:\\s*)?[-+*]\\s*(?:meteor-client|wurst|liquidbounce|orchard|doomsday|thunderhack|profps|donut|dd)(?:\\s|$).*");
    private static final String[] CLIENT_NAME={"Meteor Client","Wurst Client","LiquidBounce","Doomsday","Orchard","ThunderHack Recode","NovaClient","Donut Client"};
    private static final String[][] MARKERS={
        {"meteordevelopment.meteorclient","meteordevelopment/meteorclient","meteor-client","meteor client"},
        {"net.wurstclient","net/wurstclient","wurst client","wurst-client"},
        {"net.ccbluex.liquidbounce","net/ccbluex/liquidbounce","liquidbounce"},
        {"doomsday client","doomsday","dd.jar"},
        {"orchard client","orchard-","orchard.jar","orchard"},
        {"thunderhack","thunder.hack","thunder/hack"},
        {"novaclient","nova client","com.profps.client","com/profps/client"},
        {"donut-client","donut client","dev.donut.client","dev/donut/client"}
    };
    void scan(File file,boolean gz,Scanner.Result r)throws IOException{
        r.format=gz?"GZIP LOG":"TEXT LOG";
        r.warnings.add("Logs may be edited, incomplete or deleted. Only the provided text is checked, not the device or player activity.");
        if(gz){
            try(InputStream raw=new FileInputStream(file);InputStream in=new GZIPInputStream(raw)){read(in,r);}
        }else try(InputStream in=new FileInputStream(file)){read(in,r);}
    }
    private void read(InputStream in,Scanner.Result r)throws IOException{
        byte[] chunk=new byte[16384];
        ByteArrayOutputStream line=new ByteArrayOutputStream(256);
        long total=0;boolean tooLong=false,pendingCR=false,cut=false;int n;long deadline=System.nanoTime()+45_000_000_000L;
        while((n=in.read(chunk))!=-1){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelled");
            if(System.nanoTime()>deadline){r.warn("Log scan time limit");cut=true;break;}
            if(total+n>MAX_BYTES){n=(int)(MAX_BYTES-total);r.warn("Log decompression limit: 16 MiB");cut=true;}
            for(int i=0;i<n;i++){
                int c=chunk[i]&255;
                if(c==10&&pendingCR){pendingCR=false;continue;}
                pendingCR=false;
                if(c==10||c==13){pendingCR=c==13;completeLine(line,tooLong,r);line.reset();tooLong=false;if(r.logLines>=MAX_LINES){r.warn("Line count limit");r.inspectedBytes=total+i+1;return;}}
                else{if(line.size()<MAX_LINE)line.write(c);else tooLong=true;}
            }
            total+=n;
            if(total>=MAX_BYTES){if(!cut&&in.read()!=-1){r.warn("Log decompression limit: 16 MiB");cut=true;}break;}
        }
        if(line.size()>0||tooLong){if(cut){r.skipped++;r.warn("Truncated final log line skipped");}else completeLine(line,tooLong,r);}
        r.inspectedBytes=total;
        if(r.logLines==0)r.warn("Empty or unreadable log");
    }
    private void completeLine(ByteArrayOutputStream bytes,boolean tooLong,Scanner.Result r){
        r.logLines++;
        if(tooLong){r.timeline.breakList();r.skipped++;r.warn("Overlong lines skipped (> 8192 bytes)");return;}
        String line;
        try{line=StandardCharsets.UTF_8.newDecoder().onMalformedInput(java.nio.charset.CodingErrorAction.REPORT).onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT).decode(java.nio.ByteBuffer.wrap(bytes.toByteArray())).toString().trim();}
        catch(java.nio.charset.CharacterCodingException ex){r.timeline.breakList();r.skipped++;r.warn("Malformed UTF-8 log line skipped");return;}
        if(line.indexOf(0)>=0){r.timeline.breakList();r.skipped++;r.warn("Binary data in text log");return;}
        if(line.isEmpty()){r.timeline.breakList();return;}
        inspect(line,r);
    }
    private void inspect(String line,Scanner.Result r){
        String lower=line.toLowerCase(Locale.ROOT);
        // Ignore common Minecraft chat paths; never disclose the raw text.
        boolean structured=r.timeline.observe(line,r.logLines);
        if(LogTimeline.isChat(line))return;
        boolean modEntry=MOD_ENTRY.matcher(line).matches();
        boolean technical=TECH.matcher(line).find()||modEntry||structured||has(lower,"-agentpath:","-agentlib:","--patch-module","-xbootclasspath","-djava.system.class.loader=","sha256 mismatch","sha-256 mismatch","invalid signature","digest mismatch","class redefined","redefineclasses","retransformclasses","agent attached","class transformer injected","bytecode tamper");
        if(!technical)return;
        String pos="Line "+r.logLines+" — ";
        for(int i=0;i<MARKERS.length;i++){
            boolean matched=has(lower,MARKERS[i]);
            if(!matched&&modEntry){
                if(i==1&&lower.matches(".*[-+*]\\s*wurst(?:\\s.*)?$"))matched=true;
                if(i==6&&lower.matches(".*[-+*]\\s*profps(?:\\s.*)?$"))matched=true;
                if(i==7&&lower.matches(".*[-+*]\\s*donut(?:\\s.*)?$"))matched=true;
                if(i==4&&lower.matches(".*[-+*]\\s*orchard(?:\\s.*)?$"))matched=true;
            }
            // 'dd' is a common short identifier, not sufficient to attribute the client.
            if(matched){r.finding(CLIENT_NAME[i]+" — log trace",LogTimeline.knownNamespace(line,CLIENT_NAME[i])?2:1,pos+"Client-related name or technical namespace mentioned in a log. This does not confirm cheat execution.");r.timeline.signal(LogTimeline.Kind.CLIENT_TRACE,r.logLines,line,CLIENT_NAME[i]);}
        }
        if(lower.contains("-javaagent:")){
            boolean expected=has(lower,"miolibpatcher.jar","mio-lib-patcher","mio_lib_patcher","mio_libpatcher","mio-patcher","jvm-crash-handler");
            r.timeline.signal(LogTimeline.Kind.JAVA_AGENT,r.logLines,line,expected?"Known utility-agent name; not authenticated":"Agent-loading argument");
            r.finding("Java agent at startup",expected?0:1,pos+(expected?"Known utility-agent name; authenticity not verified":"-javaagent argument; could be a legitimate or third-party agent"));
        }
        if(has(lower,"-agentpath:","-agentlib:")){r.timeline.signal(LogTimeline.Kind.NATIVE_AGENT,r.logLines,line,"");
            r.finding("Native Java agent",1,pos+"Agent-loading argument; not proof of tampering");}
        if(has(lower,"--patch-module","-xbootclasspath","-djava.system.class.loader=")){r.timeline.signal(LogTimeline.Kind.JVM_MODIFICATION,r.logLines,line,"");
            r.finding("JVM loading modification",1,pos+"Argument modifying modules, boot classpath or the system loader");}
        if(has(lower,"hash mismatch","checksum mismatch","sha256 mismatch","sha-256 mismatch","integrity check failed","signature verification failed","invalid signature","digest mismatch"))
            {r.timeline.signal(LogTimeline.Kind.INTEGRITY_ERROR,r.logLines,line,"");
            r.finding("Integrity check error",2,pos+"The log reports a hash, signature or integrity mismatch. Files were not independently verified.");}
        if(has(lower,"class redefined","redefineclasses","retransformclasses","instrumentation agent","agent attached","class transformer injected","bytecode tamper"))
            {r.timeline.signal(LogTimeline.Kind.INSTRUMENTATION,r.logLines,line,"");
            r.finding("Possible bytecode instrumentation",1,pos+"Technical instrumentation or transformation message; may be legitimate");}
        if(has(lower,"killaura","kill aura","aimassist","aim assist","autoclicker","auto clicker","packetfly","freecam","xray","auto crystal","autocrystal","autototem")
                &&has(lower,"enabled","initialized","loading module","module enabled","registered module","loaded module"))
            {r.timeline.signal(LogTimeline.Kind.FEATURE_MENTION,r.logLines,line,"");
            r.finding("Cheat feature mention",2,pos+"Feature name near a load/enable message; correlate with the mod");}
        if(lower.contains("mixin")&&has(lower,"injection failed","mixinapplyerror","failed injection"))
            {r.timeline.signal(LogTimeline.Kind.MIXIN_FAILURE,r.logLines,line,"");
            r.finding("Mixin / class transformation error",0,pos+"Informational error: legitimate mods use Mixin too");}
    }
    private static boolean has(String text,String... options){for(String s:options)if(text.contains(s))return true;return false;}
}
