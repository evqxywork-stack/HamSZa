package dev.modguard;

import java.util.*;

/** Offline version-specific publisher artifact catalogue; exact origin is not a safety verdict. */
public final class IntegrityCatalog {
    private IntegrityCatalog(){}
    public static final class Match {
        public final String key,evidence;
        public final int strength;
        private Match(String key,int strength,String evidence){this.key=key;this.strength=strength;this.evidence=evidence;}
    }
    static final class Reference {
        final String id,version,loader,sha256,sha512,source,filename;
        final long size;
        Reference(String id,String version,String sha256,String sha512,String project,String release,String filename,long size){
            this.id=id;this.version=version;this.loader="fabric";this.sha256=sha256;this.sha512=sha512;
            this.source="https://api.modrinth.com/v2/version/"+release;this.filename=filename;this.size=size;
        }
    }
    static final Reference[] REFERENCES={
        new Reference("fabric-api","0.141.7+1.21.11","63bcf20cf433fd6eade427be0303827b0b84c2bc48669a40037276c5e339c6be","23758d496268e905b228311dd61fe1c5409323f5ae703d618bce47f50553d1bd882aec218a831079ebf98702646a5f1e12a2c50746a6a1e04c0ddccd8f267487","P7dR8mSH","aBAd8A8F","fabric-api-0.141.7+1.21.11.jar",2426111L),
        new Reference("sodium","0.8.15+mc1.21.11","ebacdddfc49336bfceea2ce09b8993a4d35708b0d3a1acd409d2fc2d44070026","3b1b7f8616e65abeff433f7f104b58aa23ae8dc600452bbf44fc31fa384732a5d006df332dfb9784cf2a2eac220fc48ebc7547c023ad564f404a034b4b20fdb5","AANobbMI","YDluZZCl","sodium-fabric-0.8.15+mc1.21.11.jar",1915377L),
        new Reference("lithium","0.21.4+mc1.21.11","5135c41da5b43cbdcb29424bde65195143ac4084e23834c8eac065942201c78b","f14a5c3d2fad786347ca25083f902139694f618b7c103947f2fd067a7c5ee88a63e1ef8926f7d693ea79ed7d00f57317bae77ef9c2d630bf5ed01ac97a752b94","gvQqBUqZ","Ow7wA0kG","lithium-fabric-0.21.4+mc1.21.11.jar",900462L),
        new Reference("modmenu","17.0.1","2eb2d6db9964fcf2e44e2be1e4d172b8c4e829e385c8f31636de94a1708c2076","cb68cc39c8da66d05a1d2054a0e7b62144881e0cdb5fd681bc4f337b1313fafac394246f4e0aa0c4b6343db9e9750250a00c1bb72689b762da685ce1ccfee51f","mOgUt4GM","cLkYaVuL","modmenu-17.0.1.jar",960882L),
        new Reference("creativecore","2.14.11","a8e759b023b2de920022d32d1e09bd3c6c9ad32546ccc114f1951100c58984d8","f30d3ca11a53a74043010c9c8c2a470de708030c12d325a00b317d72357dc2c250eb0de6ca78bf7f5ba0257a13b61f4a79580b3b92a13ae1b6a8441c5adb76a5","OsZiaDHq","jyLHWJlj","CreativeCore_FABRIC_v2.14.11_mc1.21.11.jar",1392373L)
    };
    public static List<Match> compare(String sha256,List<ModIdentity> identities){
        return compare(sha256,identities,null);
    }
    public static List<Match> compare(String sha256,List<ModIdentity> identities,String filename){
        if(sha256==null||!sha256.matches("[0-9a-fA-F]{64}"))
            return Collections.singletonList(new Match("Integrity catalog: unavailable",0,"No complete SHA-256 digest available."));
        for(Reference ref:REFERENCES)if(ref.sha256.equalsIgnoreCase(sha256))
            return Collections.singletonList(new Match("Integrity catalog: exact reference",0,
                ref.filename+" SHA-256 matches publisher artifact. "+ref.source+" (origin only, not a safety verdict)."));
        List<Match> result=new ArrayList<>();
        if(identities!=null)for(Reference ref:REFERENCES){
            boolean match=false;
            for(ModIdentity identity:identities)
                if(identity!=null&&ref.id.equals(identity.id)&&ref.version.equals(identity.version)&&ref.loader.equals(identity.loader)){match=true;break;}
            boolean named=filename!=null&&filename.replaceFirst("^\\[[^\\]\\r\\n]{1,60}\\]\\s*","").equalsIgnoreCase(ref.filename);
            if(!match&&named)result.add(new Match("Integrity catalog: publisher filename differs",1,
                "Filename resembles catalogued "+ref.filename+" but SHA-256 differs; the file may be renamed or repacked. Reference: "+ref.source+"."));
            if(match)result.add(new Match("Integrity catalog: digest differs",1,
                ref.id+" "+ref.version+" (self-declared): SHA-256 differs from catalogued publisher artifact "+ref.source+
                ". Legitimate variants or forks can differ; this does not prove tampering."));
        }
        if(result.isEmpty())result.add(new Match("Integrity catalog: no reference",0,
            "No version-matched publisher artifact in the bundled catalog. Unknown origin, not verified safe."));
        return result;
    }
}
