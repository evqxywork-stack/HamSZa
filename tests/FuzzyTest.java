package dev.modguard;

import java.io.*;
import java.util.*;
import java.util.zip.*;

public final class FuzzyTest {
    static void require(boolean value,String what){if(!value)throw new AssertionError(what);}
    private static List<ClassFile> read(File f)throws IOException{
        ArrayList<ClassFile> classes=new ArrayList<>();
        try(ZipFile jar=new ZipFile(f)){
            Enumeration<? extends ZipEntry> it=jar.entries();
            while(it.hasMoreElements()){
                ZipEntry e=it.nextElement();
                if(!e.getName().endsWith(".class")||e.getSize()<0||e.getSize()>2*1024*1024)continue;
                try(InputStream s=jar.getInputStream(e)){
                    byte[] data=readBounded(s);
                    if(data.length<=2*1024*1024)classes.add(ClassFile.parse(data));
                }catch(IOException ignored){}
            }
        }
        return classes;
    }
    private static ClassFile renamed(ClassFile c,int i){
        List<ClassFile.Ref> refs=new ArrayList<>();
        for(ClassFile.Ref r:c.references){
            if(FuzzyFingerprint.external(r.owner)&&!r.owner.equals(c.name)){
                // Rewrite descriptor class names to demonstrate that private/type name changes
                // do not influence this feature. This is a structure-only test, not a bytecode edit.
                refs.add(new ClassFile.Ref(r.owner,r.name,r.descriptor.replaceAll("L[^;]*;","Ltesting/Object;")));
            }else refs.add(new ClassFile.Ref("testing/owner"+i,"anonymous",r.descriptor.replaceAll("L[^;]*;","Ltesting/Object;")));
        }
        ArrayList<String> own=new ArrayList<>();
        for(int j=0;j<c.ownMembers.size();j++)own.add("member"+j);
        return new ClassFile("testing/renamed"+i,refs,own,Collections.emptyList(),c.major);
    }
    private static List<FuzzyFingerprint.Match> matches(List<ClassFile> classes,boolean mutate){
        FuzzyFingerprint.Accumulator acc=new FuzzyFingerprint.Accumulator();
        for(int i=0;i<classes.size();i++){
            ClassFile c=classes.get(mutate?classes.size()-1-i:i);
            if(mutate){
                // Simulate file reorder, changed private names/metadata, and partially removed classes.
                // Keep every fifth class excluded, no actual cheat binary is rewritten or created.
                if(i%5==1)continue;c=renamed(c,i);
            }
            acc.add(c);
        }
        return acc.matches();
    }
    private static FuzzyFingerprint.Match family(List<FuzzyFingerprint.Match> results,String name){
        for(FuzzyFingerprint.Match m:results)if(m.family.equals(name))return m;return null;
    }
    private static byte[] readBounded(InputStream s)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];
        int n,limit=2*1024*1024+1;
        while(b.size()<limit&&(n=s.read(buf,0,Math.min(buf.length,limit-b.size())))!=-1){
            if(n>0)b.write(buf,0,n);
        }
        return b.toByteArray();
    }
    public static void main(String[] args)throws Exception{
        if(args.length!=11)throw new IllegalArgumentException("Expected 7 reference JARs and 4 ordinary controls");
        String[] family={"Doomsday","Orchard","Wurst Client","Meteor Client","ThunderHack Recode","NovaClient","Donut Client"};
        for(int i=0;i<args.length;i++){
            List<ClassFile> c=read(new File(args[i]));require(!c.isEmpty()||i>=7,args[i]+" empty");
            List<FuzzyFingerprint.Match> raw=matches(c,false);
            if(i<7){
                List<FuzzyFingerprint.Match> changed=matches(c,true);
                FuzzyFingerprint.Match a=family(raw,family[i]),b=family(changed,family[i]);
                require(a!=null,"Missing family for "+args[i]);require(b!=null,"Missing after rename/removal "+args[i]);
                require(raw.size()==1&&changed.size()==1,"Unrelated family alert "+args[i]);
                System.out.printf("%s: %d / %d original; %d after renamed/repacked/partial simulation%n",family[i],a.matched,a.referenceCount,b.matched);
                FuzzyFingerprint.Accumulator duplicate=new FuzzyFingerprint.Accumulator();
                for(int n=0;n<100;n++)duplicate.add(c.get(0));
                require(duplicate.matches().isEmpty(),"Duplicate class must not manufacture a family match");
            }else{
                require(raw.isEmpty(),"Unexpected benign alert "+args[i]);
                System.out.println("No fuzzy family alert: "+new File(args[i]).getName());
            }
        }
        System.out.println("FuzzyTest passed");
    }
}
