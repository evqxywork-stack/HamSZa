package dev.modguard;
import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Generates compact derived hashes only. Reference JARs are statically parsed, never loaded. */
public final class FuzzyCatalogGenerator {
    static Set<String> collect(File f,String prefix)throws IOException{
        Set<String> fingerprints=new TreeSet<>();
        try(ZipFile jar=new ZipFile(f)){
            Enumeration<? extends ZipEntry> it=jar.entries();
            while(it.hasMoreElements()){
                ZipEntry e=it.nextElement();
                if(!e.getName().endsWith(".class")||e.getSize()<0||e.getSize()>2*1024*1024||!e.getName().startsWith(prefix))continue;
                try(InputStream s=jar.getInputStream(e)){
                    byte[] data=readBounded(s);
                    if(data.length>2*1024*1024)continue;
                    ClassFile c=ClassFile.parse(data);String fp=FuzzyFingerprint.fingerprint(c);
                    if(fp!=null)fingerprints.add(fp);
                }catch(IOException ignored){}
            }
        }
        return fingerprints;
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
        if(args.length!=11)throw new IllegalArgumentException("Expected Doomsday Orchard Wurst Meteor ThunderHack NovaClient Donut then four benign JAR paths");
        String[] names={"Doomsday","Orchard","Wurst Client","Meteor Client","ThunderHack Recode","NovaClient","Donut Client"};
        String[] prefixes={"","","net/wurstclient/","meteordevelopment/meteorclient/","thunder/hack/","com/profps/client/","dev/donut/client/"};
        List<Set<String>> sets=new ArrayList<>();
        Set<String> benign=new HashSet<>();
        for(int i=7;i<args.length;i++)benign.addAll(collect(new File(args[i]),""));
        for(int i=0;i<7;i++)sets.add(collect(new File(args[i]),prefixes[i]));
        System.out.println("    static final Family[] FAMILIES={");
        for(int i=0;i<sets.size();i++){
            Set<String> unique=new TreeSet<>(sets.get(i));unique.removeAll(benign);
            for(int j=0;j<sets.size();j++)if(i!=j)unique.removeAll(sets.get(j));
            int threshold=Math.max(3,Math.min(12,(unique.size()+9)/10));
            System.err.println(names[i]+": "+unique.size()+" distinct / "+sets.get(i).size()+" total; threshold "+threshold);
            System.out.println("        new Family(\""+names[i]+"\", "+threshold+",");
            Iterator<String> iter=unique.iterator();
            while(iter.hasNext())System.out.println("            \""+iter.next()+"\""+(iter.hasNext()?",":"" ));
            System.out.println("        ),");
        }
        System.out.println("    };");
    }
}
