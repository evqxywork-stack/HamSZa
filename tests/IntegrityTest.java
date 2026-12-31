package dev.modguard;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;

public final class IntegrityTest {
    private static int checks=0;
    private static final String UNKNOWN=String.join("",Collections.nCopies(64,"0"));
    private static void check(boolean ok,String context){checks++;if(!ok)throw new AssertionError(context);}
    private static List<ModIdentity> parse(String name,String s){return ModIdentity.parse(name,s.getBytes(StandardCharsets.UTF_8));}
    private static IntegrityCatalog.Match match(String sha,List<ModIdentity> ids){List<IntegrityCatalog.Match> m=IntegrityCatalog.compare(sha,ids);check(!m.isEmpty(),"catalog result");return m.get(0);}
    private static String hash(String algorithm,byte[] b)throws Exception{
        StringBuilder s=new StringBuilder();for(byte v:MessageDigest.getInstance(algorithm).digest(b))s.append(String.format(Locale.ROOT,"%02x",v&255));return s.toString();
    }
    private static final String META="fabric.mod.json";
    private static byte[] zip(String[] names,byte[][] values)throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try(ZipOutputStream z=new ZipOutputStream(out)){
            for(int n=0;n<names.length;n++){z.putNextEntry(new ZipEntry(names[n]));z.write(values[n]);z.closeEntry();}
        }
        return out.toByteArray();
    }
    private static Scanner.Result scan(byte[] b)throws Exception{
        return new Scanner().scan(new ByteArrayInputStream(b),"integrity-test.jar",new File(System.getProperty("java.io.tmpdir")));
    }
    public static void main(String[] args)throws Exception{
        String known="{\"id\":\"sodium\",\"version\":\"0.8.15+mc1.21.11\"}";
        List<ModIdentity> i=parse(META,known);
        check(i.size()==1&&i.get(0).id.equals("sodium")&&i.get(0).loader.equals("fabric"),"root identity");
        check(match(IntegrityCatalog.REFERENCES[1].sha256,i).strength==0,"exact known original");
        check(match(UNKNOWN,i).strength==1,"same version different digest");
        check(match(UNKNOWN,parse(META,"{\"id\":\"sodium\",\"version\":\"0.8.99\"}")).key.contains("no reference"),"unknown version");
        check(match(UNKNOWN,parse(META,"{\"id\":\"other\",\"version\":\"0.8.15+mc1.21.11\"}")).strength==0,"unknown mod");
        check(match(UNKNOWN,parse("quilt.mod.json","{\"quilt_loader\":"+known+"}")).strength==0,"loader mismatch");
        check(parse(META,"{\"description\":\"sodium 0.8.15+mc1.21.11\",\"dependencies\":"+known+"}").isEmpty(),"nested dependency/description");
        check(parse(META,"{\"id\":\"fake\",\"id\":\"sodium\",\"version\":\"0.8.15+mc1.21.11\"}").isEmpty(),"duplicate JSON keys");
        check(parse(META,known+"x").isEmpty(),"malformed trailing data");
        check(parse("nested/fabric.mod.json",known).isEmpty(),"nested root path");
        check(parse("META-INF/jars/fabric.mod.json",known).isEmpty(),"nested archive metadata path");
        check(parse(META,"{\"id\":\"sodium\",\"version\":0.815}").isEmpty(),"non-string version");
        check(parse(META,"[" + String.join("",Collections.nCopies(40,"[")) + "0" + String.join("",Collections.nCopies(40,"]"))+"]").isEmpty(),"hostile depth");
        check(ModIdentity.parse(META,new byte[256*1024+1]).isEmpty(),"metadata size bound");
        check(parse("META-INF/mods.toml","[[mods]]\nmodId=\"example\"\nversion='1.0'\ndescription='''\n[[mods]]\nmodId='sodium'\nversion='0.8.15+mc1.21.11'\n'''\n[[dependencies.example]]\nmodId='sodium'\nversion='2'").size()==1,"TOML multiline and dependency isolation");
        check(parse("META-INF/mods.toml","modId='example'\nversion='1.0'").isEmpty(),"no table");
        check(parse("META-INF/mods.toml","[[mods]]\nmodId='example'\nversion='${file.jarVersion}'").isEmpty(),"unresolved TOML version");
        check(parse("META-INF/neoforge.mods.toml","[[mods]]\nmodId='example'\nversion='1.0'").get(0).loader.equals("neoforge"),"NeoForge identity");
        byte[] nested=zip(new String[]{META},new byte[][]{known.getBytes(StandardCharsets.UTF_8)});
        Scanner.Result inner=scan(nested);
        check(inner.findings.containsKey("Integrity catalog: digest differs"),"scanner entry point finds altered identity");
        Scanner.Result outer=scan(zip(new String[]{"META-INF/jars/nested.jar"},new byte[][]{nested}));
        check(outer.findings.containsKey("Integrity catalog: no reference")&&!outer.findings.containsKey("Integrity catalog: digest differs"),"scanner nested archive isolation");
        Scanner.Result forged=scan(zip(new String[]{META},new byte[][]{
            ("{\"id\":\"fake\",\"version\":\"1.0\",\"depends\":"+known+"}").getBytes(StandardCharsets.UTF_8)
        }));
        check(forged.findings.containsKey("Integrity catalog: no reference")&&!forged.findings.containsKey("Integrity catalog: digest differs"),"scanner ignores forged nested identity");
        check(IntegrityCatalog.REFERENCES.length>=20,"expanded catalog contains independently verified releases");
        Set<String> digests=new HashSet<>();
        for(IntegrityCatalog.Reference ref:IntegrityCatalog.REFERENCES){
            check(digests.add(ref.sha256)&&ref.sha256.matches("[0-9a-f]{64}")&&ref.sha512.matches("[0-9a-f]{128}")&&ref.size>0,"unique valid publisher digest "+ref.filename);
            List<ModIdentity> declared=parse(META,"{\"id\":\""+ref.id+"\",\"version\":\""+ref.version+"\"}");
            check(declared.size()==1,"catalog metadata supported by scanner "+ref.filename);
            check(match(ref.sha256,declared).strength==0,"exact known original "+ref.filename);
            check(match(UNKNOWN,declared).strength==1,"same version differing digest is review-only "+ref.filename);
            check(IntegrityCatalog.compare(UNKNOWN,null,"[Mod] "+ref.filename).get(0).key.contains("publisher filename differs"),"filename spoof is weak context "+ref.filename);
        }
        if(args.length>0){
            for(IntegrityCatalog.Reference ref:IntegrityCatalog.REFERENCES){
                File file=new File(args[0],ref.filename);byte[] bytes=Files.readAllBytes(file.toPath());
                check(bytes.length==ref.size,"control size "+ref.filename);
                check(hash("SHA-512",bytes).equals(ref.sha512),"control SHA-512 "+ref.filename);
                String actual=hash("SHA-256",bytes);
                check(actual.equals(ref.sha256),"control SHA-256 "+ref.filename);
                byte[] metadata;
                try(ZipFile zip=new ZipFile(file);InputStream in=zip.getInputStream(zip.getEntry(META))){
                    ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
                    while((n=in.read(buf))!=-1)out.write(buf,0,n);metadata=out.toByteArray();
                }
                List<ModIdentity> ids=ModIdentity.parse(META,metadata);
                check(ids.size()==1&&ids.get(0).id.equals(ref.id)&&ids.get(0).version.equals(ref.version),"actual control identity "+ref.filename);
                check(match(actual,ids).key.contains("exact reference"),"actual control exact comparison");
                // Keep exactly its metadata but rewrite ZIP structure and add an inert file.
                ByteArrayOutputStream packed=new ByteArrayOutputStream();
                try(ZipOutputStream zip=new ZipOutputStream(packed)){
                    zip.putNextEntry(new ZipEntry(META));zip.write(metadata);zip.closeEntry();
                    zip.putNextEntry(new ZipEntry("test-note.txt"));zip.write("inert synthetic test".getBytes(StandardCharsets.UTF_8));zip.closeEntry();
                }
                check(match(hash("SHA-256",packed.toByteArray()),ids).strength==1,"actual metadata repacked control");
            }
        }
        System.out.println("IntegrityTest: "+checks+" checks passed");
    }
}
