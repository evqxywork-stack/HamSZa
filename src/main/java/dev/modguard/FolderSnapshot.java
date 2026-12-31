package dev.modguard;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Local inventory of the selected supported game files in an exact folder scope.
 * Stores only opaque identifiers and complete-file hashes. Not a forensic proof or trust baseline.
 */
public final class FolderSnapshot {
    private static final String MAGIC="MGFS1";
    public static final int MAX_ENTRIES=1024, MAX_TREES=32, MAX_SERIALIZED=140000;
    private static final Pattern HEX=Pattern.compile("[0-9a-f]{64}");
    private final Map<String,String> entries;
    public final String scopeKey;
    /** Whether all supported paths in this exact scope were enumerated (even if some could not be hashed). */
    public final boolean complete;

    private FolderSnapshot(String scopeKey,boolean complete,Map<String,String> entries){
        this.scopeKey=scopeKey;this.complete=complete;this.entries=Collections.unmodifiableMap(new TreeMap<>(entries));
    }
    public int size(){return entries.size();}
    /** Counts full digests; content analysis may still have its own independent coverage limits. */
    public int hashedCount(){int n=0;for(String hash:entries.values())if(!hash.isEmpty())n++;return n;}
    /** A capture is suitable as a comparison reference only if every enumerated item was hashed. */
    public boolean fullyHashed(){return complete&&hashedCount()==entries.size();}
    public String inventoryCoverage(){return "Folder inventory: "+size()+" supported item(s); SHA-256 available for "+hashedCount()+"."+(!complete?" Enumeration incomplete.":hashedCount()!=size()?" Some digests unavailable.":" Complete enumeration and hashing.")+" Content inspection has separate coverage.\n";}
    /** A provider-supplied label must never become a stored path or URI. */
    static String safeDisplayName(String name){
        if(name==null||name.isEmpty()||name.indexOf('/')>=0||name.indexOf('\\')>=0||name.indexOf(':')>=0
                ||name.indexOf('?')>=0||name.indexOf('#')>=0)return "Unnamed selected file";
        StringBuilder b=new StringBuilder();int n=0;
        for(int i=0;i<name.length()&&n<140;){
            int c=name.codePointAt(i);i+=Character.charCount(c);
            if(Character.isISOControl(c)||Character.getType(c)==Character.FORMAT||Character.getType(c)==Character.LINE_SEPARATOR||Character.getType(c)==Character.PARAGRAPH_SEPARATOR)continue;
            b.appendCodePoint(c);n++;
        }
        String v=b.toString().trim();return v.isEmpty()?"Unnamed selected file":v;
    }
    /** Local persistent, random 32-byte secret keys make guessed path names difficult to recover from stored IDs. */
    public static String opaqueKey(byte[] localSecret,String rawIdentifier){
        if(localSecret==null||localSecret.length!=32||rawIdentifier==null||rawIdentifier.isEmpty()||rawIdentifier.length()>32768)
            throw new IllegalArgumentException("Invalid local identifier inputs");
        try{
            Mac hmac=Mac.getInstance("HmacSHA256");
            hmac.init(new SecretKeySpec(localSecret,"HmacSHA256"));
            hmac.update("modguard:local-folder-key:v1\0".getBytes(StandardCharsets.UTF_8));
            return hex(hmac.doFinal(rawIdentifier.getBytes(StandardCharsets.UTF_8)));
        }catch(GeneralSecurityException ex){throw new IllegalStateException("Local identifier unavailable");}
    }
    /** The exact same set of authorized roots is a comparable scope, independent of order. */
    public static String scopeKey(Collection<String> opaqueTreeKeys){
        if(opaqueTreeKeys==null||opaqueTreeKeys.isEmpty()||opaqueTreeKeys.size()>MAX_TREES)
            throw new IllegalArgumentException("Invalid folder scope");
        Set<String> keys=new TreeSet<>();
        for(String k:opaqueTreeKeys){requireHex(k);keys.add(k);}
        return hash("modguard:folder-scope:v1\n"+String.join("\n",keys));
    }
    public static final class Builder {
        private final String scope;
        private final Map<String,String> records=new TreeMap<>();
        private final Set<String> conflicts=new HashSet<>();
        private boolean limited;
        public Builder(String scopeKey){requireHex(scopeKey);scope=scopeKey;}
        /** Call for every enumerated supported path; null hash means the file was not fully readable. */
        public void record(String opaqueFileKey,String sha256){
            if(!isHex(opaqueFileKey)){limited=true;return;}
            String next=isHex(sha256)?sha256:"";
            if(records.containsKey(opaqueFileKey)){
                // A path may be enumerated first, then hashed. An observation without a hash is not a conflict.
                // Two different complete hashes in this scan are ambiguous; never restore a hash after a conflict.
                if(conflicts.contains(opaqueFileKey)||next.isEmpty())return;
                String old=records.get(opaqueFileKey);
                if(old.isEmpty())records.put(opaqueFileKey,next);
                else if(!old.equals(next)){records.put(opaqueFileKey,"");conflicts.add(opaqueFileKey);limited=true;}
                return;
            }
            if(records.size()>=MAX_ENTRIES){limited=true;return;}
            records.put(opaqueFileKey,next);
        }
        /** Enumeration must cover every selected authorized root, with no truncation, cancellation or inaccessible subtree. */
        public FolderSnapshot build(boolean enumerationComplete){return new FolderSnapshot(scope,enumerationComplete&&!limited,records);}
    }
    public static final class Comparison {
        public final boolean comparable,previousComplete,currentComplete;
        public final int added,removed,changed,unchanged,unknown;
        private Comparison(boolean comparable,boolean previousComplete,boolean currentComplete,int a,int r,int c,int s,int u){
            this.comparable=comparable;this.previousComplete=previousComplete;this.currentComplete=currentComplete;
            added=a;removed=r;changed=c;unchanged=s;unknown=u;
        }
        /** Only aggregate counts, no names or path/hash identifiers. */
        public String report(){
            if(!comparable)return "Folder snapshot: no comparable saved snapshot for this exact folder selection.\n";
            StringBuilder b=new StringBuilder("Folder snapshot comparison (selected supported game files)\n");
            b.append("Added: ").append(added).append(" | Removed from selection: ").append(removed)
              .append(" | Changed: ").append(changed).append(" | Unchanged: ").append(unchanged).append(" | Unknown: ").append(unknown).append('\n');
            if(!previousComplete)b.append("Previous folder coverage was incomplete; missing previous paths are unknown, not additions.\n");
            if(!currentComplete)b.append("Current folder coverage is incomplete; missing current paths are unknown, not removals.\n");
            return b.append("A changed or missing file is not proof of cheating or deletion from a device. Updates, log rotation, renames and permissions can change the selection.\n").toString();
        }
    }
    /** Compare only the same exact selected folder scope. Complete enumeration, not content analysis, determines path presence. */
    public static Comparison compare(FolderSnapshot previous,FolderSnapshot current){
        if(current==null||previous==null||!previous.scopeKey.equals(current.scopeKey))
            return new Comparison(false,previous!=null&&previous.complete,current!=null&&current.complete,0,0,0,0,current==null?0:current.size());
        int added=0,removed=0,changed=0,same=0,unknown=0;
        for(Map.Entry<String,String> e:current.entries.entrySet()){
            String old=previous.entries.get(e.getKey());
            if(old==null){
                if(previous.complete)added++;else unknown++;
            }else if(old.isEmpty()||e.getValue().isEmpty())unknown++;
            else if(old.equals(e.getValue()))same++;
            else changed++;
        }
        for(String k:previous.entries.keySet())if(!current.entries.containsKey(k)){
            if(current.complete)removed++;else unknown++;
        }
        return new Comparison(true,previous.complete,current.complete,added,removed,changed,same,unknown);
    }

    /** Local UI only. Opaque keys must not be included in exported summaries. */
    static Map<String,String> changedItems(FolderSnapshot previous,FolderSnapshot current){
        Map<String,String> changes=new TreeMap<>();
        if(previous==null||current==null||!previous.scopeKey.equals(current.scopeKey))return changes;
        for(Map.Entry<String,String> e:current.entries.entrySet()){
            String old=previous.entries.get(e.getKey());
            if(old==null)changes.put(e.getKey(),previous.complete?"Added":"Unknown");
            else if(old.isEmpty()||e.getValue().isEmpty())changes.put(e.getKey(),"Unknown");
            else if(!old.equals(e.getValue()))changes.put(e.getKey(),"Changed");
        }
        for(String key:previous.entries.keySet())if(!current.entries.containsKey(key))changes.put(key,current.complete?"Removed from selection":"Unknown");
        return changes;
    }

    /** Local names and opaque suffixes are deliberately excluded from exported reports. */
    static String localChangeDetails(FolderSnapshot previous,FolderSnapshot current,Map<String,String> oldNames,Map<String,String> currentNames){
        Map<String,String> changed=changedItems(previous,current);
        if(changed.isEmpty())return "No changed items recorded.\n";
        String[] statuses={"Changed","Added","Removed from selection","Unknown"};
        StringBuilder out=new StringBuilder();int shown=0;
        for(String status:statuses){
            List<String> keys=new ArrayList<>();
            for(Map.Entry<String,String> e:changed.entrySet())if(status.equals(e.getValue()))keys.add(e.getKey());
            if(keys.isEmpty())continue;
            Map<String,String> labels=new HashMap<>();
            Map<String,Integer> labelCounts=new HashMap<>();
            for(String key:keys){
                String v=currentNames.get(key);if(v==null)v=oldNames.get(key);
                String label=safeDisplayName(v);labels.put(key,label);labelCounts.merge(label,1,Integer::sum);
            }
            Collections.sort(keys,Comparator.comparing((String k)->labels.get(k),String.CASE_INSENSITIVE_ORDER).thenComparing(k->k));
            out.append(status).append(" (").append(keys.size()).append(")\n");
            for(String key:keys){
                if(shown>=200)break;
                String label=labels.get(key);out.append(" • ").append(label);
                if(labelCounts.get(label)>1)out.append(" · ").append(key,0,6);
                out.append('\n');shown++;
            }
        }
        if(shown<changed.size())out.append(changed.size()-shown).append(" additional local change details omitted.\n");
        return out.toString();
    }

    /** Versioned, bounded, canonical ASCII serialization. Checksum detects accidental corruption, not malicious tampering. */
    public String serialize(){
        StringBuilder b=new StringBuilder(MAGIC).append('\n').append(scopeKey).append('\n').append(complete?'1':'0').append('\n').append(size()).append('\n');
        for(Map.Entry<String,String> e:entries.entrySet())b.append(e.getKey()).append(':').append(e.getValue().isEmpty()?"-":e.getValue()).append('\n');
        String data=b.toString();
        return data+hash(data)+"\n";
    }
    /** Bad, truncated, too-large, duplicate, noncanonical or unsupported records are rejected. */
    public static FolderSnapshot parse(String raw){
        if(raw==null||raw.length()>MAX_SERIALIZED||raw.length()<72||!raw.endsWith("\n"))return null;
        String[] parts=raw.split("\n",-1);
        if(parts.length<6||!parts[0].equals(MAGIC)||!isHex(parts[1])||!(parts[2].equals("0")||parts[2].equals("1"))||parts[3].length()>4)return null;
        final int count;
        try{count=Integer.parseInt(parts[3]);}catch(NumberFormatException ex){return null;}
        if(count<0||count>MAX_ENTRIES||!Integer.toString(count).equals(parts[3])||parts.length!=count+6)return null;
        String checksum=parts[parts.length-2];
        if(!isHex(checksum)||!hash(raw.substring(0,raw.length()-65)).equals(checksum))return null;
        Map<String,String> entries=new TreeMap<>();
        String last="";
        for(int i=4;i<4+count;i++){
            String line=parts[i];if(line.length()!=66&&line.length()!=129||line.charAt(64)!=':')return null;
            String k=line.substring(0,64),v=line.substring(65);
            if(!isHex(k)||(!v.equals("-")&&!isHex(v))||k.compareTo(last)<=0)return null;
            last=k;entries.put(k,v.equals("-")?"":v);
        }
        return new FolderSnapshot(parts[1],parts[2].equals("1"),entries);
    }
    private static boolean isHex(String s){return s!=null&&HEX.matcher(s).matches();}
    private static void requireHex(String s){if(!isHex(s))throw new IllegalArgumentException("Invalid opaque identifier");}
    private static String hash(String data){
        try{return hex(MessageDigest.getInstance("SHA-256").digest(data.getBytes(StandardCharsets.UTF_8)));}
        catch(NoSuchAlgorithmException ex){throw new AssertionError(ex);}
    }
    private static String hex(byte[] data){
        final char[] chars="0123456789abcdef".toCharArray(),out=new char[data.length*2];
        for(int i=0;i<data.length;i++){int v=data[i]&255;out[2*i]=chars[v>>>4];out[2*i+1]=chars[v&15];}
        return new String(out);
    }
}
