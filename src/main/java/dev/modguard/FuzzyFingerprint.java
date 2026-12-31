package dev.modguard;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

/** Static, name-independent family resemblance. Never loads or runs scanned classes. */
final class FuzzyFingerprint {
    private static final String[] EXTERNAL={"java/","javax/","jdk/","net/minecraft/","com/mojang/","net/fabricmc/","org/lwjgl/","org/joml/","org/spongepowered/","io/netty/"};
    static boolean external(String owner){for(String p:EXTERNAL)if(owner.startsWith(p))return true;return false;}
    static Set<String> features(ClassFile c){
        TreeSet<String> out=new TreeSet<>();
        for(ClassFile.Ref r:c.references){
            if(!external(r.owner)||r.owner.equals(c.name))continue;
            String descriptor=descriptorShape(r.descriptor);
            out.add(r.owner+"."+r.name+":"+descriptor);
        }
        return out;
    }
    private static String descriptorShape(String raw){
        StringBuilder out=new StringBuilder(Math.min(raw.length(),128));
        for(int i=0;i<raw.length();i++){
            char ch=raw.charAt(i);
            if(ch=='L'){
                out.append("L;");
                int end=raw.indexOf(';',i+1);if(end<0)break;i=end;
            }else out.append(ch);
        }
        return out.toString();
    }
    static String fingerprint(ClassFile c){
        Set<String> f=features(c);
        if(f.size()<4)return null;
        // Coarse member-count band preserves a little structure without relying on names.
        int members=c.ownMembers.size();
        f.add("~member-shape:"+Integer.highestOneBit(Math.max(1,members)));
        return digest(f);
    }
    private static String digest(Set<String> f){
        try{
            MessageDigest d=MessageDigest.getInstance("SHA-256");
            for(String s:f){d.update(s.getBytes(StandardCharsets.UTF_8));d.update((byte)0);}
            byte[] bytes=d.digest();StringBuilder b=new StringBuilder(32);
            for(int i=0;i<16;i++){int v=bytes[i]&255;b.append(Character.forDigit(v>>>4,16)).append(Character.forDigit(v&15,16));}
            return b.toString();
        }catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    static final class Match {
        public final String family,evidence;
        public final int matched,matchedCount,referenceCount;
        Match(String f,int m,int n){family=f;matched=matchedCount=m;referenceCount=n;
            evidence=m+" of "+n+" distinctive reference-class fingerprints overlap with "+f+". Derived from external references, normalized descriptors and coarse member counts; private class/member names are not used; this is structural resemblance, not proof of identity or use.";}
    }
    static final class Accumulator {
        private final Map<FuzzyCatalog.Family,Set<String>> seen=new LinkedHashMap<>();
        void add(ClassFile c){
            String fp=fingerprint(c);if(fp==null)return;
            for(FuzzyCatalog.Family family:FuzzyCatalog.FAMILIES)
                if(family.fingerprints.contains(fp))seen.computeIfAbsent(family,k->new HashSet<>()).add(fp);
        }
        List<Match> matches(){
            List<Match> out=new ArrayList<>();
            for(Map.Entry<FuzzyCatalog.Family,Set<String>> e:seen.entrySet()){
                FuzzyCatalog.Family f=e.getKey();int m=e.getValue().size(),n=f.fingerprints.size();
                if(m>=f.minimum)out.add(new Match(f.name,m,n));
            }
            return out;
        }
    }
}
