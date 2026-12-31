package dev.modguard;

import java.io.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;
import java.nio.charset.StandardCharsets;

public final class Scanner {
    private final DetectionPack pack;
    private static final class DefaultPack {
        static final DetectionPack INSTANCE=load();
        private static DetectionPack load(){try{return DetectionPack.builtin();}catch(Exception e){throw new IllegalStateException("Bundled detection pack failed verification",e);}}
    }
    public Scanner(){this(DefaultPack.INSTANCE);}
    public Scanner(DetectionPack pack){this.pack=Objects.requireNonNull(pack);}
    public static DetectionPack builtinPack(){return DefaultPack.INSTANCE;}
    public static final long FILE_LIMIT=256L*1024*1024, TOTAL_LIMIT=256L*1024*1024;
    private static final int CLASS_LIMIT=2*1024*1024, NESTED_LIMIT=32*1024*1024, META_LIMIT=256*1024, ENTRY_LIMIT=40000;
    private static final int MAX_DEPTH=2, MAX_SAMPLES=4;
    public static final class Finding {
        public final String label; public int strength,count; public final List<String> evidence=new ArrayList<>();
        Finding(String label,int strength){this.label=label;this.strength=strength;}
        void add(int s,String e){strength=Math.max(strength,s);count++;if(evidence.size()<MAX_SAMPLES&&!evidence.contains(e))evidence.add(e);}
    }
    public static final class Baseline {
        public final long bytes; public final String sha256;
        public Baseline(long bytes,String sha256){this.bytes=bytes;this.sha256=sha256;}
    }
    public static final class Result {
        public final String name; public String sha256="",format="JAR / ZIP",sourceKey="";
        public long bytes, inspectedBytes; public int entries,classes,archives,skipped,shortNames,hashedNames,opaquePayloads,logLines;
        public boolean incomplete, invalid;
        private boolean topLevelOpaqueCombatReview;
        public final List<String> metadata=new ArrayList<>(), warnings=new ArrayList<>();
        public final List<ModIdentity> identities=new ArrayList<>();
        public final List<LogTimeline.ModIdentity> modIdentities=new ArrayList<>();
        public final LogTimeline timeline=new LogTimeline();
        public String packVersion="bundled";
        public final Map<String,Finding> findings=new LinkedHashMap<>();
        Result(String n){name=clean(n,240);}
        public boolean strong(){for(Finding f:findings.values())if(f.strength>=3)return true;return false;}
        public boolean review(){for(Finding f:findings.values())if(f.strength>=1)return true;return false;}
        public String status(){if(invalid)return "INVALID FILE";if(strong())return "KNOWN CLIENT / SAMPLE";if(review())return "REVIEW REQUIRED";if(incomplete)return "INCOMPLETE SCAN";return "NO INDICATORS FOUND";}
        void warn(String s){incomplete=true;if(warnings.size()<12&&!warnings.contains(s))warnings.add(clean(s,300));}
        void finding(String key,int strength,String evidence){if(!findings.containsKey(key)&&findings.size()>=80)return;findings.computeIfAbsent(key,k->new Finding(k,strength)).add(strength,clean(evidence,350));}
        public String report(){
            StringBuilder b=new StringBuilder(name+"\n"+status()+"\n");
            b.append("SHA-256: ").append(sha256.isEmpty()?"unavailable":sha256).append("\nFormat: ").append(format).append("\nSize: ").append(bytes).append(" bytes\n");
            if(format.contains("LOG"))b.append("Lines: ").append(logLines).append(" | Skipped: ").append(skipped).append("\n");
            else b.append("Classes: ").append(classes).append(" | Archives: ").append(archives).append(" | Entries: ").append(entries).append(" | Skipped: ").append(skipped).append("\n");
            if(incomplete)b.append("Scan coverage is incomplete.\n");
            for(String s:metadata)b.append("Metadata: ").append(s).append("\n");
            for(Finding f:findings.values()){b.append("\n").append(f.label).append(" · ").append(f.strength>=3?"known family / sample":f.strength==2?"combined indicators":f.strength==1?"weak indicator":"informational").append(" (").append(f.count).append(")\n");for(String e:f.evidence)b.append("  • ").append(e).append("\n");}
            for(String w:warnings)b.append("\n! ").append(w);
            if(format.contains("LOG")&&!timeline.events().isEmpty())b.append("\n\n").append(timeline.report());
            b.append("\n\nThis analysis does not prove that cheats were used or that a file is safe. Never use these findings as the sole basis for a ban.\n");
            return b.toString();
        }
    }
    private static final class Budget {
        long left=TOTAL_LIMIT,deadline=System.nanoTime()+60_000_000_000L;
        void check()throws IOException{if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelled");if(System.nanoTime()>deadline)throw new IOException("Scan time limit");}
    }
    public Result scan(InputStream input,String name,File cache) throws IOException {return scan(input,name,cache,null);}
    public Result scan(InputStream input,String name,File cache,Baseline baseline) throws IOException {
        Result r=new Result(name);r.packVersion="Revision "+pack.revision+" — "+pack.source;File temp=null;
        if(FolderPolicy.privateName(name)){r.format="SKIPPED";r.warn("Potential account or credential file: not inspected.");return r;}
        try{
            temp=File.createTempFile("mg-input-", ".zip",cache);
            MessageDigest digest=MessageDigest.getInstance("SHA-256");MessageDigest sha1Digest=MessageDigest.getInstance("SHA-1");MessageDigest prefixDigest=baseline!=null?MessageDigest.getInstance("SHA-256"):null;
            try(OutputStream out=new BufferedOutputStream(new FileOutputStream(temp))){
                byte[] buf=new byte[32768];int n;long copyDeadline=System.nanoTime()+60_000_000_000L;
                while((n=input.read(buf))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelled");if(System.nanoTime()>copyDeadline){r.warn("Input read time limit");return r;}if(n==0)continue;long previous=r.bytes;r.bytes+=n;if(r.bytes>FILE_LIMIT){r.warn("File exceeds the 256 MiB limit");return r;}digest.update(buf,0,n);sha1Digest.update(buf,0,n);if(prefixDigest!=null&&previous<baseline.bytes)prefixDigest.update(buf,0,(int)Math.min(n,baseline.bytes-previous));out.write(buf,0,n);}
            }
            StringBuilder h=new StringBuilder();for(byte v:digest.digest())h.append(String.format(Locale.ROOT,"%02x",v&255));r.sha256=h.toString();
            String lower=name.toLowerCase(Locale.ROOT);
            int first=-1,second=-1;try(InputStream probe=new FileInputStream(temp)){first=probe.read();second=probe.read();}
            boolean zipMagic=first==0x50&&second==0x4b;
            boolean gzip=first==0x1f&&second==0x8b;
            boolean configName=FolderPolicy.configName(name);
            boolean logName=!configName&&(lower.endsWith(".log")||lower.endsWith(".txt")||lower.endsWith(".log.gz")||lower.endsWith(".txt.gz")||lower.endsWith(".gz"));
            if(baseline!=null){
                if(baseline.sha256.equals(r.sha256))r.finding("Baseline matches",0,"File SHA-256 is unchanged since the local baseline was saved.");
                else if(!zipMagic&&!gzip&&logName&&r.bytes>baseline.bytes&&baseline.sha256.equals(hex(prefixDigest.digest())))
                    r.finding("Log appended",0,"The previously saved prefix matches; new data was appended.");
                else r.finding("Baseline changed",1,"The file changed or was truncated since its SHA-256 was saved. Legitimate updates and log rotation can also cause this.");
            }
            if(!zipMagic&&configName){
                try{ConfigScanner.scan(temp,r);}catch(InterruptedIOException e){throw e;}catch(IOException|RuntimeException e){r.warn("Cannot inspect config");}return r;
            }
            if(!zipMagic&&(logName||gzip)){
                try{new LogScanner().scan(temp,gzip,r);}catch(InterruptedIOException e){throw e;}catch(IOException|RuntimeException e){r.invalid=true;r.warn("Cannot read log: "+e.getMessage());}return r;
            }
            matchSample(r,r.sha256,r.name);matchPack(r,r.sha256,r.name);
            if(zipMagic||lower.endsWith(".jar"))for(GameIntegrityCatalog.Match m:GameIntegrityCatalog.compare(name,hex(sha1Digest.digest()),r.sha256,r.bytes))r.finding(m.key,m.strength,m.evidence);
            Budget budget=new Budget();
            try{archive(temp,"",0,budget,r,cache);}catch(InterruptedIOException e){throw e;}catch(IOException|RuntimeException e){if(r.archives==0)r.invalid=true;r.warn("Cannot read archive: "+e.getMessage());}
            r.inspectedBytes=TOTAL_LIMIT-budget.left;
            for(IntegrityCatalog.Match m:IntegrityCatalog.compare(r.sha256,r.identities,r.name))
                r.finding(m.key,m.strength,m.evidence);
            for(ModIdentity id:r.identities){

                LogTimeline.ModIdentity logId=LogTimeline.ModIdentity.create(id.id,id.version);
                if(logId!=null)r.modIdentities.add(logId);
            }
            if(r.classes==0){r.warn("No readable JVM classes were found. This may not be a Java mod, or may use an opaque format.");}
            if(r.classes>=8&&(r.shortNames+r.hashedNames)*100L/r.classes>=55){r.finding("Possible obfuscation",1,(r.shortNames+r.hashedNames)+" of "+r.classes+" classes have short or hash-like names. This is not proof of cheating.");r.warn("Class naming suggests possible obfuscation.");}
            if(r.opaquePayloads>0&&(r.findings.containsKey("Dynamic code loading")||r.findings.containsKey("Reflection and class-loader access")||r.findings.containsKey("Possible obfuscation"))){
                r.finding("Hidden or packed code: review required",2,"Opaque resources coexist with code-loading or obfuscation indicators.");
                r.warn("Opaque resources were not decoded or executed.");
            }
            if(r.topLevelOpaqueCombatReview&&r.findings.containsKey("Integrity catalog: publisher filename differs")
                    &&!r.findings.containsKey("Multiple independent archive review indicators")){
                r.finding("Multiple independent archive review indicators",2,
                    "Top-level combat API invokes, opaque resource indicators and a publisher-artifact discrepancy coexist. Review origin and behavior; no family or execution verdict.");
            }
            return r;
        }catch(NoSuchAlgorithmException e){throw new AssertionError(e);}finally{if(temp!=null)temp.delete();}
    }
    private void archive(File f,String prefix,int depth,Budget budget,Result r,File cache)throws IOException{
        budget.check();validateCentralDirectory(f);try(ZipFile zip=new ZipFile(f)){
            r.archives++;
            Set<String> seen=new HashSet<>(); List<String> classHashes=new ArrayList<>(); FuzzyFingerprint.Accumulator fuzzy=new FuzzyFingerprint.Accumulator();BytecodeAnalysis.Accumulator calls=new BytecodeAnalysis.Accumulator();
            int[] clients=new int[Rules.CLIENTS.length];boolean[] anchor=new boolean[clients.length];String[] examples=new String[clients.length];
            int localClasses=0,localObfuscated=0,localOpaque=0;
            boolean combatRefAndInvoke=false;
            Enumeration<? extends ZipEntry> it=zip.entries();
            while(it.hasMoreElements()){
                budget.check();ZipEntry e=it.nextElement();if(++r.entries>ENTRY_LIMIT){r.warn("Archive entry limit reached");return;}
                if(e.isDirectory())continue;
                String name=e.getName(), lower=name.toLowerCase(Locale.ROOT), path=prefix+clean(name,220);
                if(!seen.add(name)){r.warn("Duplicate entry: "+path);r.skipped++;continue;}
                if(name.startsWith("/")||name.contains("../")||name.contains("\\")||name.equals("..")||name.endsWith("/..")||name.indexOf(0)>=0){r.warn("Unsafe or unusual path: "+path);r.skipped++;continue;}
                boolean clazz=lower.endsWith(".class");
                boolean nested=lower.endsWith(".jar")||lower.endsWith(".zip");
                boolean meta=lower.equals("fabric.mod.json")||lower.equals("quilt.mod.json")||lower.equals("meta-inf/mods.toml")||lower.equals("meta-inf/neoforge.mods.toml")||lower.equals("mcmod.info")||lower.equals("meta-inf/manifest.mf");
                if(lower.endsWith(".dex")||lower.endsWith(".so")||lower.endsWith(".dll")||lower.endsWith(".exe")||lower.endsWith(".dylib")){r.finding("Uninspectable executable component",1,path);r.warn("Native code or DEX is not analyzed");r.skipped++;continue;}
                boolean opaqueCandidate=!clazz&&!nested&&!meta&&e.getSize()>=16384&&isOpaqueCandidate(lower);
                if(!clazz&&!nested&&!meta&&!opaqueCandidate)continue;
                if(nested&&depth>=MAX_DEPTH){r.warn("Nested archive depth limit reached: "+path);r.skipped++;continue;}
                try{
                    if(opaqueCandidate){
                        int before=r.opaquePayloads;
                        inspectOpaque(zip,e,path,budget,r);
                        localOpaque+=r.opaquePayloads-before;
                        continue;
                    }
                    int max=clazz?CLASS_LIMIT:nested?NESTED_LIMIT:META_LIMIT;
                    byte[] data=readEntry(zip,e,max,budget);
                    if(clazz){
                        ClassFile c=ClassFile.parse(data);r.classes++;classHashes.add(sha(data));fuzzy.add(c);
                        String actual=c.name, expected=name.replaceFirst("^META-INF/versions/[0-9]+/","");
                        if(!expected.equals(actual+".class")){r.warn("Declared class name differs from entry path: "+path);r.skipped++;continue;}
                        String shortName=actual.substring(actual.lastIndexOf('/')+1);if(shortName.matches("[a-zA-Z]{1,2}([\\$][a-zA-Z0-9]{1,2})?"))r.shortNames++;else if(shortName.matches("(?i)[a-z]?[a-f0-9]{8,40}[a-z0-9]{0,4}"))r.hashedNames++;
                        localClasses++;
                        if(shortName.matches("[a-zA-Z]{1,2}([\\$][a-zA-Z0-9]{1,2})?")||shortName.matches("(?i)[a-z]?[a-f0-9]{8,40}[a-z0-9]{0,4}"))
                            localObfuscated++;
                        calls.add(c);
                        for(int i=0;i<clients.length;i++)if(actual.startsWith(Rules.PREFIX[i])){clients[i]++;if(shortName.equals(Rules.ANCHOR[i])){anchor[i]=true;examples[i]=path;}else if(examples[i]==null)examples[i]=path;}
                        for(Rules.Signal s:Rules.inspect(c)){
                            r.finding(s.category,s.strength,path+" — "+s.reason);
                            // A review-grade structural combat clue plus an actual attack invoke in that class.
                            // Names alone and unrelated nested libraries cannot satisfy this leg.
                            if(s.strength>=2&&(s.category.equals(Rules.CATEGORIES[0])||s.category.equals(Rules.CATEGORIES[2]))
                                    &&BytecodeAnalysis.hasGameAttack(c))combatRefAndInvoke=true;
                        }
                        for(Rules.Signal s:Capabilities.inspect(c))r.finding(s.category,s.strength,path+" — "+s.reason);
                    }else if(nested){
                        String nestedHash=sha(data);matchSample(r,nestedHash,path);matchPack(r,nestedHash,path);
                        File tmp=File.createTempFile("mg-nested-", ".zip",cache);
                        try{try(OutputStream out=new FileOutputStream(tmp)){out.write(data);}archive(tmp,path+"!/",depth+1,budget,r,cache);}finally{tmp.delete();}
                    }else {
                        metadata(r,path,name,data,depth);
                    }
                }catch(InterruptedIOException ex){throw ex;}catch(IOException|RuntimeException ex){r.skipped++;r.warn(path+": "+ex.getMessage());}
                if(budget.left<=0){r.warn("Total decompression limit reached");break;}
            }
            matchClassSet(r,classHashes,prefix);
            List<Rules.Signal> callFindings=calls.matches();
            for(Rules.Signal sig:callFindings){
                // Keep the concrete caller and called API first so long nested paths cannot truncate them.
                r.finding(sig.category,sig.strength,sig.reason+" ["+(prefix.isEmpty()?"Top-level archive":clean(prefix,90))+"]");
            }
            boolean combat=combinationReview(localClasses,localObfuscated,localOpaque,combatRefAndInvoke||calls.combatRelated());
            if(depth==0)r.topLevelOpaqueCombatReview=localOpaque>0&&(combatRefAndInvoke||calls.combatRelated());
            if(combat)r.finding("Multiple independent archive review indicators",2,
                    (prefix.isEmpty()?"Top-level archive":clean(prefix,90))+" — Combat API invocation/related references, high-entropy resources and widespread obfuscated class names coexist in this archive. Review independently; no family or runtime verdict.");
            if(calls.incomplete())r.warn("Bytecode call graph coverage incomplete (bounded or unsupported instructions).");
            for(FuzzyFingerprint.Match m:fuzzy.matches())
                r.finding("Structural similarity — "+m.family,2,(prefix.isEmpty()?"Top-level archive":prefix)+" · "+m.evidence);
            for(int i=0;i<clients.length;i++)if(clients[i]>0)r.finding(Rules.CLIENTS[i],anchor[i]&&clients[i]>=2?3:2,examples[i]+" — definitions in namespace: "+clients[i]+(anchor[i]?"; main class found":"; main class not confirmed"));
        }
    }
    static boolean combinationReview(int classes,int obfuscated,int opaque,boolean combat){
        return combat&&opaque>0&&classes>=8&&obfuscated*100L/classes>=55;
    }
    private static void validateCentralDirectory(File archive)throws IOException{
        // Reject unusually large/ZIP64 directories before ZipFile builds its index.
        try(RandomAccessFile f=new RandomAccessFile(archive,"r")){
            int n=(int)Math.min(f.length(),65557L);byte[] tail=new byte[n];f.seek(f.length()-n);f.readFully(tail);
            for(int i=n-22;i>=0;i--){
                if((tail[i]&255)!=0x50||(tail[i+1]&255)!=0x4b||(tail[i+2]&255)!=5||(tail[i+3]&255)!=6)continue;
                if(i+22+le16(tail,i+20)!=n)continue;
                long size=le32(tail,i+12),offset=le32(tail,i+16);int entries=le16(tail,i+10);
                if(le16(tail,i+4)!=0||le16(tail,i+6)!=0||le16(tail,i+8)!=entries||entries==65535||entries>ENTRY_LIMIT||size>16*1024*1024L||offset+size>f.length()-n+i)throw new IOException("Oversized or nonstandard ZIP directory");
                long end=f.length()-n+i;
                if(offset+size!=end)throw new IOException("Nonstandard ZIP directory size");
                f.seek(offset);byte[] header=new byte[46];long pos=offset;int actual=0;
                while(pos<end){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelled");
                    if(++actual>ENTRY_LIMIT||end-pos<46)throw new IOException("ZIP directory entry limit or truncated header");
                    f.readFully(header);if(le32(header,0)!=0x02014b50L)throw new IOException("Invalid ZIP directory record");
                    long step=46L+le16(header,28)+le16(header,30)+le16(header,32);
                    if(step>end-pos||le16(header,34)!=0||le32(header,42)>=offset)throw new IOException("Invalid ZIP directory record");
                    pos+=step;f.seek(pos);
                }
                if(actual!=entries)throw new IOException("ZIP directory entry count mismatch");
                return;
            }
        }
        throw new IOException("No valid ZIP directory found");
    }
    private static int le16(byte[] b,int i){return (b[i]&255)|((b[i+1]&255)<<8);}
    private static long le32(byte[] b,int i){return (long)le16(b,i)|((long)le16(b,i+2)<<16);}
    private static void matchClassSet(Result r,List<String> hashes,String prefix){
        if(hashes.isEmpty())return;
        Collections.sort(hashes);String hash=sha(String.join("\n",hashes).getBytes(StandardCharsets.UTF_8));
        String label=null;
        if(hash.equals("a4091d3a560c5b9ba1daad3ae58574c4ab4dac8282483dbdbfe7d2cffab3fa36"))label="Doomsday";
        if(hash.equals("da453117ccb7d93c648eb7db169cd210c8fb11486cb333f91032a06bf2506ae7"))label="Orchard";
        if(hash.equals("7dd50e336aee6a9d5f1efbb651c8c48cb434c2a789f857277cb37b2bc3263853"))label="Wurst Client";
        if(hash.equals("5022ee0f177b241163bbc8d273cb2ecd2537d16051913dee6540e3f8caa02edb"))label="Meteor Client";
        if(hash.equals("0142b6ccc66c6d2ba57ff68e3df7cad9fc7783c00ab12b9e9135eb5040979350"))label="ThunderHack Recode";
        if(hash.equals("18b467bf075d44824cf8850940dedf53b8683b1e2d9fbcdf97d7783d8e2fcd33"))label="NovaClient";
        if(hash.equals("74c2eae066d9f284adc7c9860e147c0a5135f9fb1006d8faf0e0d0c60f61149f"))label="Donut Client";
        if(label!=null)r.finding(label+" — class-set match",2,(prefix.isEmpty()?"Top-level archive":prefix)+" · Readable classes match the reference by content; resources may differ");
    }
    // Reference samples are exact SHA-256 matches supplied and labelled by the owner.
    // They are independent of filename; catalog matching never executes the archive.
    private static void matchSample(Result r,String hash,String path){
        if(hash.equals("dc18be43681601d6f72c6c0809a65e2bf7b4289a1adc2fc2b05d126f673775a2"))r.finding("NovaClient — published build match",3,path+" · Verified SHA-256 of a public build");
        if(hash.equals("e17b4611fdb4f067b60ea4bd7344aff8dae34c57cabdfecc9f64c984a4418bfa"))r.finding("Donut Client — published build match",3,path+" · Verified SHA-256 of a public build");
        if(hash.equals("7ffb501c4cf1b16619e11a1f8582c77f4195397d6cc785c7d442cde044716e7f"))r.finding("Wurst Client — published build match",3,path+" · Verified SHA-256 of a public build");
        if(hash.equals("93390cfdb1030e47f116357ba421c90a9b1ca4832b6551c2dec1ade5eeb42e71"))r.finding("Meteor Client — published build match",3,path+" · Verified SHA-256 of a public build");
        if(hash.equals("027e6416484838a69da359714ba6e99ade5c06153cc4e5b55901ce7fa20c6e11"))r.finding("ThunderHack Recode — published build match",3,path+" · Verified SHA-256 of a public build");
        if(hash.equals("ea0a1bc408bb50f38975a07004661438f0dbc1f52a0845549174b8b87d106aa4"))
            r.finding("Doomsday — reference sample match",3,path+" · Exact SHA-256 match with the supplied reference");
        if(hash.equals("6f176539c97948ea31dcb528625edeb55c653cabbaa26151b54d2ef6122f68bb"))
            r.finding("Orchard — reference sample match",3,path+" · Exact SHA-256 match with the supplied reference");
    }
    private void matchPack(Result r,String hash,String path){
        DetectionPack.Entry e=pack.lookup(hash);
        if(e==null)return;
        String evidence=path+" · Signed SHA-256 reference, revision "+pack.revision+"; "+e.name+"; source: "+e.provenance;
        if(e.kind==DetectionPack.Kind.CLIENT)r.finding("Signed pack match: "+e.family,3,evidence);
        else r.finding("Signed pack original: "+e.family,0,evidence+"; exact reference only, not a safety certification.");
    }
    private static String sha(byte[] bytes){
        try{return hex(MessageDigest.getInstance("SHA-256").digest(bytes));}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    static String hex(byte[] bytes){
        char[] result=new char[bytes.length*2],digits="0123456789abcdef".toCharArray();
        for(int i=0;i<bytes.length;i++){int b=bytes[i]&255;result[2*i]=digits[b>>>4];result[2*i+1]=digits[b&15];}
        return new String(result);
    }
    private static boolean isOpaqueCandidate(String lower){
        String base=lower.substring(lower.lastIndexOf('/')+1);
        // Only inspect nonstandard binary/extensionless resources. Images/audio and common
        // compressed textures are excluded to avoid noisy flags on ordinary resource packs.
        return !base.contains(".")||base.endsWith(".bin")||base.endsWith(".dat")||base.endsWith(".enc")||base.endsWith(".blob")||base.endsWith(".payload");
    }
    private void inspectOpaque(ZipFile zip,ZipEntry e,String path,Budget b,Result r)throws IOException{
        int wanted=(int)Math.min(65536,Math.min(e.getSize(),b.left));if(wanted<16384){r.warn("Resource inspection budget exceeded");return;}
        byte[] sample=new byte[wanted];int size=0;try(InputStream in=zip.getInputStream(e)){while(size<wanted){b.check();int n=in.read(sample,size,wanted-size);if(n<0)break;if(n>0){size+=n;b.left-=n;}}}
        if(size<16384){r.warn("Resource ended before declared sample size");return;}
        // A resource may be compressed or encrypted. High entropy is not evidence of cheating.
        int[] counts=new int[256];for(int i=0;i<size;i++)counts[sample[i]&255]++;
        double entropy=0;for(int n:counts)if(n>0){double p=n/(double)size;entropy-=p*(Math.log(p)/Math.log(2));}
        if(entropy>=7.8){
            r.opaquePayloads++;r.finding("Opaque binary resource",1,path+" · High-entropy resource, not decoded");
            r.warn("Opaque binary resource not inspected: "+path);
        }
    }
    private byte[] readEntry(ZipFile z,ZipEntry e,int max,Budget b)throws IOException{
        long size=e.getSize();
        if(size<0||size>max||size>b.left)throw new IOException("Entry size limit");
        ByteArrayOutputStream out=new ByteArrayOutputStream((int)Math.min(size,65536));CRC32 crc=new CRC32();
        try(InputStream in=z.getInputStream(e)){byte[] buf=new byte[16384];int n;while((n=in.read(buf))!=-1){b.check();if(n==0)continue;long remaining=b.left;b.left=Math.max(0,b.left-n);if(out.size()+n>max||n>remaining)throw new IOException("Decompression limit");out.write(buf,0,n);crc.update(buf,0,n);}}
        if(out.size()!=size||e.getCrc()!=crc.getValue())throw new IOException("Checksum or size mismatch");
        return out.toByteArray();
    }
    private static void metadata(Result r,String path,String name,byte[] data,int depth){
        // Report only validated identity tokens; never copy free-form metadata/credential text.
        List<ModIdentity> ids=ModIdentity.parse(name,data);
        if(depth==0)for(ModIdentity id:ids)if(r.identities.size()<128)r.identities.add(id);
        if(r.metadata.size()<12){
            List<String> values=new ArrayList<>();
            for(ModIdentity id:ids){if(values.size()>=4)break;values.add("id="+id.id+" · version="+id.version+" · loader="+id.loader);}
            r.metadata.add(path+(values.isEmpty()?"":" — "+String.join(" · ",values)));
        }
        for(ModIdentity id:ids)if(name.equals("fabric.mod.json")&&id.id.equals("orchard"))
            r.finding("Orchard — declared name",1,path+" · Self-declared mod ID, not proof by itself");
    }
    static String clean(String s,int max){if(s==null)return "";s=s.replaceAll("[\\p{Cntrl}\\p{Cf}]"," ");return s.length()>max?s.substring(0,max)+"…":s;}
}
