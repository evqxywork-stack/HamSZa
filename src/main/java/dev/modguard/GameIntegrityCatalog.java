package dev.modguard;

import java.util.*;

/** Version-pinned offline comparison against publisher metadata. No file execution or network use. */
public final class GameIntegrityCatalog {
    private GameIntegrityCatalog(){}
    public static final class Match {
        public final String key, evidence;
        public final int strength;
        private Match(String key,int strength,String evidence){this.key=key;this.strength=strength;this.evidence=evidence;}
    }
    static final class Ref {
        final String name,sha1,kind,source,sha256;
        final long size;
        Ref(String name,String sha1,long size,String kind,String source,String sha256){
            this.name=name;this.sha1=sha1;this.size=size;this.kind=kind;this.source=source;this.sha256=sha256;
        }
    }
    private static final class Holder {
        static final List<Ref> RECORDS=GameIntegrityData.records();
        static final Map<String,List<Ref>> BY_NAME=index(false),BY_SHA1=index(true);
        static Map<String,List<Ref>> index(boolean byHash){
            Map<String,List<Ref>> map=new HashMap<>();
            for(Ref r:RECORDS)map.computeIfAbsent(byHash?r.sha1:r.name,k->new ArrayList<>()).add(r);
            return map;
        }
    }
    public static int referenceCount(){return Holder.RECORDS.size();}
    /** SHA-1 is the legacy Mojang metadata digest and not collision-resistant. */
    public static List<Match> compare(String name,String sha1,long size){return compare(name,sha1,null,size);}
    public static List<Match> compare(String name,String sha1,String sha256,long size){
        if(name==null||name.length()>512||size<0)return Collections.emptyList();
        // Name-based comparisons accept exact artifact basenames. They do not prove installation path.
        int slash=Math.max(name.lastIndexOf('/'),name.lastIndexOf('\\'));
        String base=name.substring(slash+1);
        if(!base.endsWith(".jar"))return Collections.emptyList();
        List<Ref> named=Holder.BY_NAME.get(base);
        String h1=valid(sha1,40),h256=valid(sha256,64);
        if(h1==null)return named==null?Collections.emptyList():
            Collections.singletonList(new Match("Game integrity: unavailable",0,"No complete SHA-1 available for a catalogued filename."));
        List<Ref> hashed=Holder.BY_SHA1.get(h1);
        Ref exact=null;
        if(hashed!=null){
            for(Ref r:hashed){
                if(r.size!=size||(!r.sha256.isEmpty()&&h256!=null&&!r.sha256.equals(h256)))continue;
                // Prefer exact names, and independently published/verified SHA-256 where available.
                if(exact==null||(!exact.name.equals(base)&&r.name.equals(base))||
                    (exact.name.equals(r.name)&&exact.sha256.isEmpty()&&!r.sha256.isEmpty()))exact=r;
            }
        }
        if(exact!=null){
            String method=(!exact.sha256.isEmpty()&&h256!=null)?"SHA-256, SHA-1 and length":"SHA-1 and length";
            List<Match> out=new ArrayList<>(2);
            out.add(new Match("Game integrity: publisher metadata match",0,
                exact.kind+" ("+exact.name+"): "+method+" match published reference. Origin indicator, not proof of safety. "+exact.source));
            if(named!=null&&!exact.name.equals(base)){
                // A known artifact with another known name may be an innocent rename or a wrong file.
                out.add(new Match("Game integrity: filename differs",1,"Selected filename "+base+
                    " is catalogued for another artifact; observed bytes match "+exact.name+
                    ". A rename or custom installation may be legitimate."));
            }
            return Collections.unmodifiableList(out);
        }
        if(named==null)return Collections.emptyList(); // Uncatalogued archive, not verified or classified.
        String kind=named.get(0).kind;
        String suffix=named.size()==1?"the catalogued "+kind+" artifact":"any of "+named.size()+" catalogued artifacts with this name";
        return Collections.singletonList(new Match("Game integrity: digest or length differs",1,
            "Filename "+base+" does not match "+suffix+". Renaming, additional publisher builds, remapping, or custom builds can differ. This is not proof of tampering."));
    }
    private static String valid(String hash,int len){
        if(hash==null||hash.length()!=len)return null;
        for(int i=0;i<hash.length();i++){
            char c=hash.charAt(i);
            if(!(c>='0'&&c<='9'||c>='a'&&c<='f'||c>='A'&&c<='F'))return null;
        }
        return hash.toLowerCase(Locale.ROOT);
    }
}
