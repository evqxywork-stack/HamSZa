package dev.modguard;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Locally saved, user-requested moderator evidence dossiers. No accounts or raw input. */
final class CaseStore {
    static final int MAX_CASES=20, MAX_BYTES=2*1024*1024;
    static final String[] STEPS={
        "Consent and game-only scope confirmed",
        "Relevant mods, configs and logs selected",
        "Coverage, failures and skipped items reviewed",
        "Integrity and timeline evidence cross-checked",
        "Report reviewed for privacy; no automatic sanctions"
    };
    private static final String ID="[0-9]{13}-[a-f0-9]{32}";
    static final class Entry {
        final String id; final long created;
        Entry(String id){this.id=id;this.created=Long.parseLong(id.substring(0,13));}
    }
    private final File dir;
    CaseStore(File dir){this.dir=dir;}
    private File path(String id)throws IOException{
        if(id==null||!id.matches(ID))throw new IOException("Invalid case ID");
        return new File(dir,id+".txt");
    }
    List<Entry> list()throws IOException{
        if(!dir.exists())return Collections.emptyList();
        File[] files=dir.listFiles();if(files==null)throw new IOException("Case folder unavailable");
        List<Entry> result=new ArrayList<>();
        for(File f:files){String n=f.getName();if(f.isFile()&&n.matches(ID+"\\.txt"))result.add(new Entry(n.substring(0,n.length()-4)));}
        result.sort((a,b)->b.id.compareTo(a.id));
        return result;
    }
    static String checklist(boolean[] steps){
        StringBuilder s=new StringBuilder("MODERATOR CHECKLIST (self-reported)\n");
        for(int i=0;i<STEPS.length;i++)s.append(steps!=null&&i<steps.length&&steps[i]?"[x] ":"[ ] ").append(STEPS[i]).append('\n');
        return s.toString();
    }
    Entry save(boolean[] steps,String report)throws IOException{
        if(steps==null||steps.length!=STEPS.length||!steps[0])throw new IOException("Confirm consent and scope before saving");
        if(report==null||report.isEmpty())throw new IOException("No review report");
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Case folder unavailable");
        if(list().size()>=MAX_CASES)throw new IOException("Case limit reached; remove an old case first");
        String id=System.currentTimeMillis()+"-"+UUID.randomUUID().toString().replace("-","");
        File dest=path(id);
        if(dest.exists())throw new IOException("Case ID collision");
        String text=Brand.CASE+" "+id+"\nCreated (UTC): "+new Date(System.currentTimeMillis()).toInstant()+"\n\n"+checklist(steps)+"\n"+report;
        byte[] bytes=text.getBytes(StandardCharsets.UTF_8);
        if(bytes.length>MAX_BYTES)throw new IOException("Report exceeds case size limit; review/export a smaller scan");
        File tmp=File.createTempFile("pending-",".tmp",dir);
        try{
            try(FileOutputStream out=new FileOutputStream(tmp)){out.write(bytes);out.getFD().sync();}
            if(!tmp.renameTo(dest))throw new IOException("Could not save case");
            return new Entry(id);
        }finally{if(tmp.exists())tmp.delete();}
    }
    String read(String id)throws IOException{
        File file=path(id);if(!file.isFile())throw new IOException("Case not found");
        if(file.length()>MAX_BYTES)throw new IOException("Case too large");
        try(InputStream in=new FileInputStream(file);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;
            while((n=in.read(buf))!=-1){if(out.size()+n>MAX_BYTES)throw new IOException("Case too large");out.write(buf,0,n);}
            return new String(out.toByteArray(),StandardCharsets.UTF_8);
        }
    }
    boolean delete(String id)throws IOException{return path(id).delete();}
}
