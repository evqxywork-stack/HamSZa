package dev.modguard;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Bounded, structured summary of selected launcher log lines, never a copy of the log. */
public final class LogTimeline {
    public enum Kind {
        LOADER, MOD_LIST, MOD_DISCOVERED, MOD_LOADED, MOD_FAILED,
        CLIENT_TRACE, FAMILY_NAMESPACE_TRACE, JAVA_AGENT, NATIVE_AGENT, JVM_MODIFICATION, INTEGRITY_ERROR,
        INSTRUMENTATION, FEATURE_MENTION, MIXIN_FAILURE
    }
    public enum TimeBasis { DATE_AND_TIME, CLOCK_ONLY, UNSPECIFIED }
    public enum Loader { FABRIC, QUILT, NEOFORGE, FORGE, UNKNOWN }

    public static final class ModIdentity {
        public final String id, version;
        private ModIdentity(String id,String version){this.id=id;this.version=version;}
        /** Only conventional identifiers and version tokens are retained; paths, URLs and free text are excluded. */
        public static ModIdentity create(String id,String version){
            if(id==null||!MOD_ID.matcher(id).matches())return null;
            return new ModIdentity(id.toLowerCase(Locale.ROOT),version!=null&&VERSION.matcher(version).matches()?version:"");
        }
        @Override public String toString(){return id+(version.isEmpty()?"":" "+version);}
        @Override public boolean equals(Object obj){if(!(obj instanceof ModIdentity))return false;ModIdentity m=(ModIdentity)obj;return id.equals(m.id)&&version.equals(m.version);}
        @Override public int hashCode(){return Objects.hash(id,version);}
    }
    public static final class Event {
        public final Kind kind;
        public final int line;
        public final String timestamp;
        public final TimeBasis timeBasis;
        public final Loader loader;
        public final ModIdentity mod;
        public final String detail;
        private Event(Kind kind,int line,Stamp stamp,Loader loader,ModIdentity mod,String detail){
            this.kind=kind;this.line=line;timestamp=stamp.text;timeBasis=stamp.basis;
            this.loader=loader;this.mod=mod;this.detail=detail;
        }
    }
    private static final class Stamp {
        final String text;final TimeBasis basis;
        Stamp(String text,TimeBasis basis){this.text=text;this.basis=basis;}
    }
    private static final String CLOCK="(?:[01][0-9]|2[0-3]):[0-5][0-9]:[0-5][0-9](?:[.,][0-9]{1,3})?";
    private static final Pattern FULL=Pattern.compile("^\\s*\\[?((?:19|20)[0-9]{2}-(?:0[1-9]|1[0-2])-(?:0[1-9]|[12][0-9]|3[01]))[T ]("+CLOCK+")(Z|[+-](?:0[0-9]|1[0-4]):[0-5][0-9])?(?=\\s|\\]|$)");
    private static final Pattern TIME=Pattern.compile("^\\s*\\[?("+CLOCK+")(?=\\s|\\]|$)");
    private static final Pattern PREFIX=Pattern.compile("^\\s*(?:\\[[^\\]\\r\\n]{1,160}\\]\\s*){1,4}:?\\s*");
    private static final Pattern CHAT=Pattern.compile("(?i)\\[chat\\]|\\[system chat\\]|chat message|\\[not secure\\]|\\[whisper\\]|chatcomponent|<chat>|\\[emote\\]|\\b(?:whispers to you|you whisper to|issued server command|private message)\\b");
    private static final Pattern PLAYER_CHAT=Pattern.compile("^\\s*(?:<[^>]{1,80}>|\\[[^\\]]{1,40}\\]\\s*<[^>]{1,80}>)\\s+");
    private static final Pattern MOD_ID=Pattern.compile("[a-z][a-z0-9_.-]{1,63}");
    private static final Pattern VERSION=Pattern.compile("[0-9][A-Za-z0-9.+_-]{0,47}");
    private static final Pattern LIST=Pattern.compile("(?i)^loading\\s+([0-9]{1,6})\\s+mods\\s*:\\s*$");
    private static final Pattern ENTRY=Pattern.compile("^\\s*(?:[| ]*(?:\\\\--|\\|--|[+*\\-]))\\s*([a-z][a-z0-9_.-]{1,63})\\s+([0-9][A-Za-z0-9.+_-]{0,47})\\s*$");
    private static final Pattern LOADED=Pattern.compile("(?i)^(?:successfully )?(?:loaded|initialized|activated) (?:mod|mod id) ['\"]?([a-z][a-z0-9_.-]{1,63})['\"]?(?:\\s+(?:version\\s+)?([0-9][A-Za-z0-9.+_-]{0,47}))?\\s*[.!]?\\s*$");
    private static final Pattern FAILED=Pattern.compile("(?i)^(?:failed to (?:load|initialize)|error (?:loading|initializing)) (?:mod|mod id) ['\"]?([a-z][a-z0-9_.-]{1,63})['\"]?(?:\\s+(?:version\\s+)?([0-9][A-Za-z0-9.+_-]{0,47}))?(?:[.:].*)?$");
    private static final Pattern DISCOVERED=Pattern.compile("(?i)^(?:discovered|found) mod ['\"]?([a-z][a-z0-9_.-]{1,63})['\"]?(?:\\s+(?:version\\s+)?([0-9][A-Za-z0-9.+_-]{0,47}))?\\s*[.!]?\\s*$");
    private static final int MAX_EVENTS=512, MAX_CORRELATION=100, MAX_LIST_LINES=4096;
    private final List<Event> events=new ArrayList<>();
    private Loader loader=Loader.UNKNOWN;
    private int omitted,remainingList,modEvents;

    public List<Event> events(){return Collections.unmodifiableList(events);}
    public int omittedEvents(){return omitted;}
    public boolean empty(){return events.isEmpty();}
    static boolean isChat(String line){return CHAT.matcher(line).find()||PLAYER_CHAT.matcher(body(line)).find();}
    private static String body(String line){
        String s=line;Matcher dated=FULL.matcher(s),clock=TIME.matcher(s);
        if(!s.trim().startsWith("[")){if(dated.find())s=s.substring(dated.end());else if(clock.find())s=s.substring(clock.end());}
        return PREFIX.matcher(s).replaceFirst("").trim();
    }
    private static Stamp stamp(String line){
        Matcher m=FULL.matcher(line);
        if(m.find()){
            String date=m.group(1);int year=Integer.parseInt(date.substring(0,4)),month=Integer.parseInt(date.substring(5,7)),day=Integer.parseInt(date.substring(8));
            int[] days={31,year%4==0&&(year%100!=0||year%400==0)?29:28,31,30,31,30,31,31,30,31,30,31};
            if(day<=days[month-1])return new Stamp(date+" "+m.group(2)+(m.group(3)==null?"":m.group(3)),TimeBasis.DATE_AND_TIME);
        }
        m=TIME.matcher(line);if(m.find())return new Stamp(m.group(1),TimeBasis.CLOCK_ONLY);
        return new Stamp("",TimeBasis.UNSPECIFIED);
    }
    private void add(Kind kind,int line,Stamp stamp,ModIdentity mod,String detail){
        if(events.size()>=MAX_EVENTS||(mod!=null&&modEvents>=384)){omitted++;return;}
        if(mod!=null)modEvents++;
        events.add(new Event(kind,line,stamp,loader,mod,detail));
    }
    private boolean mod(Kind kind,Matcher m,int line,Stamp timestamp){
        if(!m.matches())return false;
        ModIdentity mod=ModIdentity.create(m.group(1).toLowerCase(Locale.ROOT),m.group(2));
        if(mod==null)return false;
        add(kind,line,timestamp,mod,"");return true;
    }
    void breakList(){remainingList=0;}
    /** Returns true when the line is a structured loader/mod record. */
    boolean observe(String raw,int line){
        if(isChat(raw)){remainingList=0;return false;}
        String b=body(raw), lower=b.toLowerCase(Locale.ROOT);
        Stamp ts=stamp(raw);
        if(remainingList>0&&mod(Kind.MOD_DISCOVERED,ENTRY.matcher(b),line,ts)){
            remainingList--;return true;
        }
        if(!b.isEmpty())remainingList=0;
        Loader announced=Loader.UNKNOWN;
        boolean startup=lower.contains("loading minecraft")||lower.startsWith("fabric loader")||lower.startsWith("fabricloader")
          ||lower.startsWith("quilt loader")||lower.startsWith("modlauncher running")||lower.startsWith("forge mod loader")
          ||lower.startsWith("neoforge mod loader")||lower.startsWith("neoforge version")||lower.startsWith("forge version");
        if(startup){
            if(lower.contains("quilt loader"))announced=Loader.QUILT;
            else if(lower.contains("fabric loader")||lower.contains("fabricloader"))announced=Loader.FABRIC;
            else if(lower.contains("neoforge"))announced=Loader.NEOFORGE;
            else if(lower.contains("forge mod loader")||lower.startsWith("forge version"))announced=Loader.FORGE;
            loader=announced;add(Kind.LOADER,line,ts,null,announced==Loader.UNKNOWN?"Startup reported; loader uncertain":"Loader named in startup log");return true;
        }
        Matcher listed=LIST.matcher(b);
        if(listed.matches()){
            remainingList=Math.min(MAX_LIST_LINES,Integer.parseInt(listed.group(1)));
            add(Kind.MOD_LIST,line,ts,null,"Loader announces a mod list");return true;
        }
        return mod(Kind.MOD_LOADED,LOADED.matcher(b),line,ts)||
          mod(Kind.MOD_FAILED,FAILED.matcher(b),line,ts)||
          mod(Kind.MOD_DISCOVERED,DISCOVERED.matcher(b),line,ts);
    }
    void signal(Kind kind,int line,String raw,String fixedDetail){
        Stamp ts=stamp(raw);
        if(kind==Kind.CLIENT_TRACE&&knownNamespace(raw,fixedDetail))add(Kind.FAMILY_NAMESPACE_TRACE,line,ts,null,fixedDetail);
        add(kind,line,ts,null,fixedDetail);
    }
    static boolean knownNamespace(String raw,String family){
        if(isChat(raw))return false;
        for(int i=0;i<Rules.CLIENTS.length;i++)if(Rules.CLIENTS[i].equals(family)){
            String p=Rules.PREFIX[i],slash=p.substring(0,p.length()-1),dot=slash.replace('/','.');
            return Pattern.compile("(?i)(?<![A-Za-z0-9_$./])(?:"+Pattern.quote(dot)+"[.]|"+Pattern.quote(slash)+"/)[A-Za-z_$][A-Za-z0-9_$]*").matcher(raw).find();
        }
        return false;
    }
    public String report(){
        if(empty())return "";
        StringBuilder b=new StringBuilder("Log timeline (source order; reported events only)\n");
        for(Event e:events){
            b.append("Line ").append(e.line);
            if(e.timeBasis!=TimeBasis.UNSPECIFIED){
                b.append(" | ").append(e.timestamp);
                if(e.timeBasis==TimeBasis.CLOCK_ONLY)b.append(" (date unknown)");
                else if(!e.timestamp.endsWith("Z")&&!e.timestamp.substring(10).matches(".*[+-][0-9]{2}:[0-9]{2}$"))b.append(" (timezone unknown)");
            }
            b.append(" | ").append(e.kind.name().replace('_',' '));
            if(e.loader!=Loader.UNKNOWN)b.append(" | ").append(e.loader);
            if(e.mod!=null)b.append(" | ").append(e.mod);
            if(!e.detail.isEmpty())b.append(" | ").append(e.detail);
            b.append('\n');
        }
        if(omitted>0)b.append("Additional events omitted: ").append(omitted).append('\n');
        return b.append("Discovered/listed does not mean loaded; a reported load does not prove execution. Timestamps and log text are not authenticated.\n").toString();
    }

    /** Correlation uses declared IDs, not user-supplied filenames or raw log text. */
    public static String correlate(List<Scanner.Result> results){
        Map<String,Set<String>> versions=new LinkedHashMap<>();
        for(Scanner.Result r:results){
            if(r.invalid)continue;
            for(ModIdentity id:r.modIdentities){
                if(id!=null&&(versions.size()<4096||versions.containsKey(id.id))){Set<String> v=versions.computeIfAbsent(id.id,k->new LinkedHashSet<>());if(v.size()<100)v.add(id.version);}
            }
        }
        Set<String> findings=new LinkedHashSet<>();boolean capped=false;
        for(Scanner.Result r:results){
            if(r.invalid)continue;
            for(Event e:r.timeline.events()){
                if(e.mod==null)continue;
                Set<String> jarVersions=versions.get(e.mod.id);
                if(jarVersions==null)continue;
                String relation;
                if(e.mod.version.isEmpty()||jarVersions.size()==1&&jarVersions.contains(""))relation="ID matches; version unknown";
                else if(jarVersions.contains(e.mod.version))relation="ID and declared version match";
                else if(jarVersions.contains(""))relation="ID matches; one JAR version unknown";
                else relation="ID matches; declared versions differ";
                String s=e.mod+" | "+e.kind.name().replace('_',' ')+" | "+relation;
                if(findings.contains(s))continue;
                if(findings.size()==MAX_CORRELATION){capped=true;continue;}
                findings.add(s);
            }
        }
        if(findings.isEmpty())return "";
        StringBuilder b=new StringBuilder("Cross-file log / JAR correlation\n");
        for(String s:findings)b.append("• ").append(s).append('\n');
        if(capped)b.append("Additional matches omitted.\n");
        return b.append("Matching declared metadata does not establish that the scanned JAR was the file loaded by a player.\n").toString();
    }
}
