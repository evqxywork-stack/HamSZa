package dev.modguard;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;

public final class GameIntegrityTest {
    private static int checks;
    private static void check(boolean b,String description){checks++;if(!b)throw new AssertionError(description);}
    private static String hash(String algorithm,byte[] b)throws Exception{
        StringBuilder s=new StringBuilder();for(byte v:MessageDigest.getInstance(algorithm).digest(b))s.append(String.format(Locale.ROOT,"%02x",v&255));return s.toString();
    }
    private static boolean category(List<GameIntegrityCatalog.Match> m,String category,int strength){
        for(GameIntegrityCatalog.Match e:m)if(e.key.equals(category)&&e.strength==strength)return true;return false;
    }
    private static final String MATCH="Game integrity: publisher metadata match", DIFF="Game integrity: digest or length differs";
    private static final String FABRIC_SHA1="b823a25197a42c7f32bb904f187cd05730e8873c",FABRIC_SHA256="2bc15285dde1d5b9ea3c8444d7063c60184c7e21883785e180f7a26e93772e41";
    public static void main(String[] args)throws Exception{
        check(GameIntegrityCatalog.referenceCount()==810,"bounded snapshot size");
        int sha256Count=0;
        for(GameIntegrityCatalog.Ref r:GameIntegrityData.records()){
            check(r.sha1.matches("[0-9a-f]{40}")&&r.size>0&&r.name.endsWith(".jar"),"catalog fields "+r.name);
            if(!r.sha256.isEmpty()){check(r.sha256.matches("[0-9a-f]{64}"),"strong digest format");sha256Count++;}
            check(r.source.startsWith("https://"),"source provenance");
            check(category(GameIntegrityCatalog.compare(r.name,r.sha1,r.sha256,r.size),MATCH,0),"all entries indexed: "+r.name);
        }
        check(sha256Count==38,"stronger digest inventory");
        check(category(GameIntegrityCatalog.compare("1.21.11.jar","ba2df812c2d12e0219c489c4cd9a5e1f0760f5bd",31152600),MATCH,0),"Mojang record");
        check(category(GameIntegrityCatalog.compare("versions/1.21.11/1.21.11.jar","ba2df812c2d12e0219c489c4cd9a5e1f0760f5bd",31152599),DIFF,1),"altered length");
        check(category(GameIntegrityCatalog.compare("fabric-loader-0.18.6.jar",FABRIC_SHA1,FABRIC_SHA256,1959227),MATCH,0),"verified loader record");
        check(category(GameIntegrityCatalog.compare("fabric-loader-0.18.6.jar",FABRIC_SHA1,String.join("",Collections.nCopies(64,"0")),1959227),DIFF,1),"must not accept different SHA256");
        check(category(GameIntegrityCatalog.compare("1.21.11.jar",FABRIC_SHA1,FABRIC_SHA256,1959227),"Game integrity: filename differs",1),"known artifact under another known name");
        check(category(GameIntegrityCatalog.compare("renamed.jar",FABRIC_SHA1,FABRIC_SHA256,1959227),MATCH,0),"known bytes under unknown name");
        check(GameIntegrityCatalog.compare("sodium-unknown-release.jar",String.join("",Collections.nCopies(40,"0")),42).isEmpty(),"unknown file no extra finding");
        check(GameIntegrityCatalog.compare("fabric-loader-99.0.0.jar",String.join("",Collections.nCopies(40,"0")),126).isEmpty(),"unknown loader version");
        check(GameIntegrityCatalog.compare("notes.txt",FABRIC_SHA1,FABRIC_SHA256,1959227).isEmpty(),"non-JAR ignored");
        check(category(GameIntegrityCatalog.compare("1.21.11.jar","invalid",12),"Game integrity: unavailable",0),"incomplete digest not classified");
        if(args.length>0){
            File f=new File(args[0]);byte[] b=Files.readAllBytes(f.toPath());check(hash("SHA-1",b).equals(FABRIC_SHA1)&&hash("SHA-256",b).equals(FABRIC_SHA256),"actual fixture digests");
            Scanner scanner=new Scanner();
            Scanner.Result exact=scanner.scan(new ByteArrayInputStream(b),f.getName(),new File(System.getProperty("java.io.tmpdir")));
            check(exact.findings.containsKey(MATCH)&&exact.findings.get(MATCH).strength==0,"actual scanner entry point");
            byte[] altered=Arrays.copyOf(b,b.length+1);altered[altered.length-1]='A';
            Scanner.Result changed=scanner.scan(new ByteArrayInputStream(altered),f.getName(),new File(System.getProperty("java.io.tmpdir")));
            check(changed.findings.containsKey(DIFF)&&!changed.findings.containsKey(MATCH),"changed real loader not exact");
        }
        System.out.println("GameIntegrityTest: "+checks+" checks passed");
    }
}
