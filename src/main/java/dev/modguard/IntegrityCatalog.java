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
        new Reference("creativecore","2.14.11","a8e759b023b2de920022d32d1e09bd3c6c9ad32546ccc114f1951100c58984d8","f30d3ca11a53a74043010c9c8c2a470de708030c12d325a00b317d72357dc2c250eb0de6ca78bf7f5ba0257a13b61f4a79580b3b92a13ae1b6a8441c5adb76a5","OsZiaDHq","jyLHWJlj","CreativeCore_FABRIC_v2.14.11_mc1.21.11.jar",1392373L),
        new Reference("appleskin","3.0.8+mc1.21.11","04fe837be8f10bb5e6b999238594466c59bdb641a54512f19f1e67241d882ae3","d32206cb8d6fac7f0b579f7269203135777283e1639ccb68f8605e9f5469b5b54305fd36ba82c64b48b89ae4f1a38501bfb5827284520c3ec622d95edcfa34de","EsAfCjCV","59ti1rvg","appleskin-fabric-mc1.21.11-3.0.8.jar",180107L),
        new Reference("bobby","5.2.11.1+mc1.21.11","50603db67f7626f7ccdeafe8f6de294c3de88cb90981e5f88946b3ca4a055515","4a691e6601936baf0e1e6fdc7b041caba315e66c75b08424c500a1903cb225d822a633ac565337f2f14bccfee851eb0c5ad672a2277c205ea00ca187ae762835","M08ruV16","ZwOXWoVI","bobby-5.2.11.1+mc1.21.11.jar",872033L),
        new Reference("c2me","0.3.6.0.0+1.21.11","0f058d35605fcccdf197e5a90774034ae6ecdf273f34c315ddcd48f50631ddff","c9b11100572fb71c3080ff11b011467624e8013b9942aade09a5c77eb62b3289667bad70501ddea8f35deb0a5d26884b79f76d4ed112d32342471ca7384b788a","VSNURh3q","olrVZpJd","c2me-fabric-mc1.21.11-0.3.6.0.0.jar",4687147L),
        new Reference("chunky","1.4.55","33cbd9bce0e3366851c4b59861043334eb7c1892248f1ef11403bbedb476bd15","3be0e049e3dea6256b395ccb1f7dccc9c6b23cb7b1f6a717a7cd1ca55f9dbda489679df32868c72664ebb28ca05f2c366590d1e1a11f0dc5f69f947903bad833","fALzjamp","1CpEkmcD","Chunky-Fabric-1.4.55.jar",355288L),
        new Reference("cloth-config","21.11.153","8a40c84e5ecde525acfb6c4e13b8002dacfca3ef9534d7faf6e8049656f423c8","8f455489d4b71069e998568cf4e1450116f4360a4eb481cd89117f629c6883164886cf63ca08ac4fc929dd13d1112152755a6216d4a1498ee6406ef102093e51","9s6osm5g","xuX40TN5","cloth-config-21.11.153-fabric.jar",1148427L),
        new Reference("continuity","3.0.1-beta.1+1.21.11","1d4d4e86fb20bd0b078fcc518f4641d21985cc8bfaefa6dd49cfa1beff52ac83","b092e95668bf5e32d531842d920e99f865213eaf3e7c26759b51e5a95ef2702c2c0485bba6d8adf4543e8d71680d5a05fad68e94159e8e507033b516b736eb60","1IjD5062","mX1iknM1","continuity-3.0.1-beta.1+1.21.11.jar",997125L),
        new Reference("entityculling","1.10.1","ea8cb1bb11d9c752dfe0d4407f50c1ab64d67a48e67c2c013e08fa3da8a3b3a3","93fac75432afb97f286827190b3e0363775e013946e22bc62cd86b1d0e0c10c1e7dbd520ca22a9445acb1f50afca38c12d41a4f9a4d3685218287bb7cad237b8","NNAgCjsB","WORDhU8n","entityculling-fabric-1.10.1-mc1.21.11.jar",1585638L),
        new Reference("fabric-language-kotlin","1.14.2+kotlin.2.4.21","fbdbf5286ab9d65fedb49e6e01c15e338ae303eb7b9d8c7423d0a9bcfe526ef9","7fb475c4a7e7bdf8d0aca4b5798a58a354c51443d5b1fbde3e8cf34dfbf7191ef4238b5f07d08ec9490ec180b371624523326c3ad45d4ed2b2be541de9407e5d","Ha28R6CL","SKW1BTL3","fabric-language-kotlin-1.14.2+kotlin.2.4.21.jar",8142878L),
        new Reference("ferritecore","8.2.0","f76bd760cbf48280cc7c43180f5089a46235fa24d934a8acf3da04a664c2c715","3210926a82eb32efd9bcebabe2f6c053daf5c4337eebc6d5bacba96d283510afbde646e7e195751de795ec70a2ea44fef77cb54bf22c8e57bb832d6217418869","uXXizFIs","Ii0gP3D8","ferritecore-8.2.0-fabric.jar",80138L),
        new Reference("geckolib","5.4.5","9ce5452528a4934e561bc847bf655a05a1b2c6ba2f161963ba5cb884fe0a0c1a","e3fec3a07fd2a39af287cfa682f531913a6b82af5c23b60a231e8586ed1c5b1d2857f6714fa069315a1d7366c0d148d167178a9531b59629d488eb1cace6c97e","8BmcQJ2H","G1BvHQDL","geckolib-fabric-1.21.11-5.4.5.jar",822664L),
        new Reference("immediatelyfast","1.14.3+1.21.11","c6e939744ed80345a1a70c351c481b8832d33970d6574b8d444dfe750abc2a86","2564cb28259352c3aa5759aceca62667de08a7860a40910dad40a043af851a074b2d75cef50b9fa6f1971febb3a5ecebe4067cbd4b60e63ef711b85f4bc21407","5ZwdcRci","4EwhsTu7","ImmediatelyFast-Fabric-1.14.3+1.21.11.jar",302709L),
        new Reference("iris","1.10.8+mc1.21.11","5b6b5124c74407ffe4945f8da61491731cbf697f0bba4b14257e0ff977dac087","f0cad4b6af593b6fc25738c4ef5a2b346125f9693d25a0d486858e54798d2ea87b24d1497e1bb4391729d7d9e490f42771f7fb468d4e1420e372d8643f9e2055","YL57xq9U","ka9PDlsN","iris-fabric-1.10.8+mc1.21.11.jar",2807718L),
        new Reference("krypton","0.2.10","94291d5690a0ced7fe7da7f380fdbdcbe03cdac8ad4227a037866ba7455eff8b","4dcd7228d1890ddfc78c99ff284b45f9cf40aae77ef6359308e26d06fa0d938365255696af4cc12d524c46c4886cdcd19268c165a2bf0a2835202fe857da5cab","fQEb0iXm","O9LmWYR7","krypton-0.2.10.jar",270195L),
        new Reference("midnightlib","1.9.3","515dcc1602a3e560c2e8c7c5672af661a92bbddb1a6e2acaead3176773cf446f","07155319e25dbcf17cf0253382a7dc8882edea650cab770328fbad91bf55f21ce043fd6e2a6a1680e765b14b89173f960a880511c78942ad3bb2f0200ddd6969","codAaoxh","jkodor79","midnightlib-fabric-1.9.3+1.21.11.jar",59747L),
        new Reference("moreculling","1.6.2","45e5e32cd33d38662db9fe45d15dc777c1503ac186522c4397d98c54ed0dda43","58cec88e84835c543d8604411f89a0984abe51f0332860354355ede290d2442fc33a86ecda1766e0b1a82ba4edfab27f3c9f6855c0af3234e200218b892756f2","51shyZVL","wOzykoLV","moreculling-fabric-1.21.11-1.6.2.jar",340975L),
        new Reference("mousetweaks","2.30","e6718c6f35f6435294632b68ef8f251fe680bcd5324ffb4943daa41390c1c3c6","bc2202d067f997a191d6e435d326e12cc5756b72c076e0e342e9f3119dbeb29de7b77fac62d8b48a60e657c79e35bc7e248df969d43f9b5e53492f7890fc2b9c","aC3cM3Vq","i1duwnJl","MouseTweaks-fabric-mc1.21.11-2.30.jar",75618L),
        new Reference("particle_core","0.3.2+1.21.11","5b8aabe85226601736c65210c50ea1f45ab72b5d50a18133348a1ce1e6ee80ef","a31cfc8cdf8be7f4a7a6351b3c8e48c6576334436c7bcd07db998fd84ca8aa65c061bd4480884fa866d9c4705890a20d7d007cbdc034361fc8c0fd83a3ff944e","RSeLon5O","kIlv5noY","particle_core-0.3.2+1.21.11.jar",141221L),
        new Reference("reeses-sodium-options","2.0.3+mc1.21.11","ce9e2a07fb3d96dfa342a1f070b47c83d1df8cc437d18124cb1dd57674aba6dc","13b54698be3cbecdcf544ff92186423652c6b1e91544864c979f51297a3159137f794db4e3ee21e0bae3abcf651bb4ecc0e2a5b4aa1eab1f1a81d6529fe82e59","Bh37bMuy","yIgAFMna","reeses-sodium-options-fabric-2.0.3+mc1.21.11.jar",104577L),
        new Reference("sodium","0.8.14+mc1.21.11","fd2619eff5da6b9ba6304b8b72ac3fe132c30e0bd5d675e4581eda417a272f5d","04c43f9e8534b87a52c42ffd51b0e344d4ef92dc9cc52da33d13af6a18bf74b05380d2027f1e0db982698d0aff274c42741c1e21b313b0cd75ed3af005fc98d9","AANobbMI","rkdTcxoT","sodium-fabric-0.8.14+mc1.21.11.jar",1909150L),
        new Reference("sodium-extra","0.8.3+mc1.21.11","bd634e73fec7c84b47bf3d5701495c6b7d5d4104b81a75cb453346e9c2c92009","b268a22ec7d27a45142f839ecf9a902c4ead4a5ef01e480f9e042f700a75a12a0db6346914f5445be68136b849a068de88d54823444c5d13268cfc0661854465","PtjYWJkn","yqY1efrC","sodium-extra-fabric-0.8.3+mc1.21.11.jar",394219L),
        new Reference("ukulib","1.10.2+1.21.11","3af87dbb2b84f0cb5bc21da5fa3818d22780e30c8b6c02cce7afa37847b89aaf","b910faa547c636a73d800d1b9afb66fe92fdfd33caf81a535057db04b814370898b36dce784b2fed8237965cea8c1e2f75871b91bf3c205bfd3382b64878c5a3","Y8uFrUil","t9ZJ7RPT","ukulib-1.10.2+1.21.11.jar",464276L),
        new Reference("zoomify","2.15.2+1.21.11","642b498a6802ad3ed7f37e25556139f5f3cb6ee634927695cec70c7c3fa20312","de9d6097445175f6ef3e93475136fd67d29fc14fd26a6f19e63714efa6cf0961af5d270a95b65c4099a38517c3f91815fe4a1aa21b0acd84230398be2a6e3e24","w7ThoJFB","gI5KZI8V","zoomify-2.15.2+1.21.11.jar",873443L)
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
        for(Reference ref:REFERENCES){
            boolean match=false;
            if(identities!=null)for(ModIdentity identity:identities)
                if(identity!=null&&ref.id.equals(identity.id)&&ref.version.equals(identity.version)&&ref.loader.equals(identity.loader)){match=true;break;}
            boolean named=filename!=null&&filename.replaceFirst("^\\[[^\\]\\r\\n]{1,60}\\]\\s*","").equalsIgnoreCase(ref.filename);
            if(!match&&named)result.add(new Match("Integrity catalog: publisher filename differs",1,
                "Filename resembles catalogued "+ref.filename+" but SHA-256 differs; the file may be a legitimate variant, renamed or repacked. This does not prove tampering. Reference: "+ref.source+"."));
            if(match)result.add(new Match("Integrity catalog: digest differs",1,
                ref.id+" "+ref.version+" (self-declared): SHA-256 differs from catalogued publisher artifact "+ref.source+
                ". Legitimate variants or forks can differ; this does not prove tampering."));
        }
        if(result.isEmpty())result.add(new Match("Integrity catalog: no reference",0,
            "No version-matched publisher artifact in the bundled catalog. Unknown origin, not verified safe."));
        return result;
    }
}
