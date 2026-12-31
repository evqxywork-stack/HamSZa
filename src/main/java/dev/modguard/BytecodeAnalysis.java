package dev.modguard;

import java.io.*;
import java.util.*;

/** Static invoke-instruction inventory and limited direct-call relationships, not runtime or data flow. */
final class BytecodeAnalysis {
    private static int u(byte[] code,int i)throws IOException{if(i<0||i>=code.length)throw new EOFException("Truncated instruction");return code[i]&255;}
    private static int u2(byte[] code,int i)throws IOException{return (u(code,i)<<8)|u(code,i+1);}
    private static int i4(byte[] code,int i)throws IOException{return (u(code,i)<<24)|(u(code,i+1)<<16)|(u(code,i+2)<<8)|u(code,i+3);}
    private static String cpUtf(int idx,String[] utf)throws IOException{if(idx<=0||idx>=utf.length||utf[idx]==null)throw new IOException("Invalid bytecode operand");return utf[idx];}
    private static ClassFile.Ref ref(int index,int[] tag,int[] a,int[] b,String[] utf)throws IOException{
        if(index<=0||index>=tag.length||(tag[index]!=10&&tag[index]!=11))throw new IOException("Invalid invocation");
        int cls=a[index],nt=b[index];
        if(cls<=0||cls>=tag.length||tag[cls]!=7||nt<=0||nt>=tag.length||tag[nt]!=12)throw new IOException("Invalid invocation operand");
        String o=cpUtf(a[cls],utf),n=cpUtf(a[nt],utf),d=cpUtf(b[nt],utf);if((long)o.length()+n.length()+d.length()>4096||o.indexOf(0)>=0||n.indexOf(0)>=0||d.indexOf(0)>=0)throw new IOException("Invocation symbol limit");return new ClassFile.Ref(o,n,d);
    }
    static boolean decode(byte[] attr,int[] tag,int[] a,int[] b,String[] utf,List<ClassFile.Call> calls,int cap)throws IOException{
        DataInputStream in=new DataInputStream(new ByteArrayInputStream(attr));
        in.readUnsignedShort();in.readUnsignedShort();
        long length=Integer.toUnsignedLong(in.readInt());
        if(length==0||length>65535||length>in.available())throw new IOException("Invalid code size");
        byte[] code=new byte[(int)length];in.readFully(code);
        // Validate the trailing structure to avoid treating malformed Code as verified.
        int exceptions=in.readUnsignedShort();
        if(in.skipBytes(exceptions*8)!=exceptions*8)throw new EOFException("Truncated exception table");
        int attrs=in.readUnsignedShort();
        for(int i=0;i<attrs;i++){
            cpUtf(in.readUnsignedShort(),utf);long size=Integer.toUnsignedLong(in.readInt());
            if(size>in.available()||in.skipBytes((int)size)!=size)throw new IOException("Truncated code attributes");
        }
        if(in.available()!=0)throw new IOException("Trailing Code bytes");
        boolean complete=true;
        for(int p=0;p<code.length;){
            int op=u(code,p),size=1;
            if(op==170||op==171){
                int q=(p+4)&~3;
                i4(code,q); // default offset
                if(op==170){
                    long low=i4(code,q+4),high=i4(code,q+8),count=high-low+1;
                    if(count<=0||count>(code.length-q-12)/4)throw new IOException("Invalid tableswitch");
                    size=q-p+12+(int)count*4;
                }else{
                    int count=i4(code,q+4);
                    if(count<0||count>(code.length-q-8)/8)throw new IOException("Invalid lookupswitch");
                    size=q-p+8+count*8;
                }
            }else if(op==196){
                int next=u(code,p+1);
                if(next==132)size=6;
                else if((next>=21&&next<=25)||(next>=54&&next<=58)||next==169)size=4;
                else throw new IOException("Invalid wide instruction");
            }else if(op>=182&&op<=185){
                size=op==185?5:3;
                int index=u2(code,p+1);ClassFile.Ref target=ref(index,tag,a,b,utf);if(op==182&&tag[index]!=10||op==185&&tag[index]!=11)throw new IOException("Invalid invocation tag");
                if(op==185&&(u(code,p+3)==0||u(code,p+4)!=0))throw new IOException("Invalid invokeinterface");
                if(calls.size()<cap)calls.add(new ClassFile.Call(target,op,p));else complete=false;
            }else if(op==186){
                // Dynamic dispatch/bootstrap targets cannot be resolved by this analysis.
                int idx=u2(code,p+1);
                if(idx<=0||idx>=tag.length||tag[idx]!=18||u(code,p+3)!=0||u(code,p+4)!=0)throw new IOException("Invalid invokedynamic");
                size=5;
            }else if(op==16||op==18||op==188||(op>=21&&op<=25)||(op>=54&&op<=58)||op==169)size=2;
            else if(op==17||op==19||op==20||op==132||(op>=153&&op<=168)||(op>=178&&op<=181)||op==187||op==189||op==192||op==193||op==198||op==199)size=3;
            else if(op==197)size=4;
            else if(op==200||op==201)size=5;
            else if(op>201)throw new IOException("Unknown bytecode instruction");
            if(size<=0||p>code.length-size)throw new EOFException("Truncated bytecode");
            p+=size;
        }
        return complete;
    }
    private static final int HTTP=1,DEFINE=2,PROCESS=4,FILES=8,NATIVE=16,REFLECT=32,SESSION=64,INPUT=128,GAME_ATTACK=256,GAME_ROTATION=512,GAME_MOVEMENT=1024,GAME_NETWORK=2048;
    private static int flags(ClassFile.Ref r){
        String o=r.owner,n=r.name,lo=o.toLowerCase(Locale.ROOT);
        if(o.equals("java/net/URL")&&(n.equals("openConnection")||n.equals("openStream"))||o.startsWith("java/net/http/")||o.startsWith("okhttp3/")||o.startsWith("org/apache/http/")||o.equals("java/net/HttpURLConnection"))return HTTP;
        if((o.equals("java/lang/ClassLoader")||o.equals("java/lang/invoke/MethodHandles$Lookup")||o.equals("java/security/SecureClassLoader"))&&n.startsWith("defineClass"))return DEFINE;
        if(o.equals("java/lang/ProcessBuilder")&&n.equals("start")||o.equals("java/lang/Runtime")&&n.equals("exec"))return PROCESS;
        if(o.startsWith("java/nio/file/")||o.equals("java/io/FileInputStream")||o.equals("java/io/FileOutputStream")||o.equals("java/io/RandomAccessFile"))return FILES;
        if((o.equals("java/lang/System")||o.equals("java/lang/Runtime"))&&(n.equals("load")||n.equals("loadLibrary")))return NATIVE;
        if(o.startsWith("java/lang/reflect/")||o.equals("java/lang/Class")&&n.equals("forName"))return REFLECT;
        if(lo.startsWith("net/minecraft/")&&(lo.contains("session")||lo.endsWith("/user")||lo.contains("authservice")))return SESSION;
        if(o.equals("java/awt/Robot")||o.equals("org/lwjgl/glfw/GLFW")&&n.equals("glfwSetCursorPos"))return INPUT;
        if(lo.startsWith("net/minecraft/")){
            String method=n.toLowerCase(Locale.ROOT);
            if(method.equals("attackentity")||method.equals("method_2918")||lo.contains("gamemode")&&method.equals("attack"))return GAME_ATTACK;
            if(method.equals("setyaw")||method.equals("setpitch")||method.equals("setyrot")||method.equals("setxrot")||method.equals("method_36456")||method.equals("method_36457"))return GAME_ROTATION;
            if((lo.endsWith("/keybinding")||lo.endsWith("/keymapping"))&&(method.equals("setpressed")||method.equals("setdown")||method.equals("click"))||lo.equals("net/minecraft/class_304")&&method.equals("method_23481"))return INPUT;
            if(method.equals("setvelocity")||method.equals("setdeltamovement"))return GAME_MOVEMENT;
            if(method.equals("sendpacket")||lo.contains("connection")&&method.equals("send"))return GAME_NETWORK;
        }
        return 0;
    }
    static boolean hasGameAttack(ClassFile c){
        for(ClassFile.Method m:c.methods)for(ClassFile.Call call:m.calls)if(flags(call.target)==GAME_ATTACK)return true;
        return false;
    }
    private static final int[] MASKS={HTTP,DEFINE,PROCESS,FILES,NATIVE,REFLECT,SESSION,INPUT,GAME_ATTACK,GAME_ROTATION,GAME_MOVEMENT,GAME_NETWORK};
    private static final String[] NAMES={"HTTP API","Class definition","Process launch","File API","Native loading","Reflection","Game session API","Input control","Game attack API","Game rotation API","Game movement API","Game packet API"};
    private static final String[] WHY={"network request API","runtime class-definition API","process startup API","file operation API","native library loading API","reflection API","game session API","input-control API","game attack API","player rotation API","movement API","packet API"};
    private static final int[] COMBINATIONS={HTTP|DEFINE,HTTP|SESSION,HTTP|PROCESS|FILES,GAME_ATTACK|GAME_ROTATION,GAME_ATTACK|INPUT};
    private static final String[] COMBINATION_LABELS={"HTTP + class definition","HTTP + game session API","HTTP + files + processes","Game attack + rotation","Game attack + input"};
    /** Render only JVM symbols, not string constants or operand values, and visibly clip extreme lengths. */
    private static String symbol(String s,int limit){
        StringBuilder safe=new StringBuilder(Math.min(s.length(),limit));
        int n=Math.min(s.length(),limit);
        for(int i=0;i<n;i++){
            char ch=s.charAt(i);
            safe.append(ch>=33&&ch<=126?ch:'_');
        }
        if(s.length()>limit&&limit>=3){safe.setLength(limit-3);safe.append("...");}
        return safe.toString();
    }
    private static String methodSite(String owner,String name,String desc){
        return symbol(owner,106)+"."+symbol(name,28)+symbol(desc,24);
    }
    private static String callSite(ClassFile c,ClassFile.Method m,ClassFile.Call call,String why){
        return methodSite(c.name,m.name,m.descriptor)+(call.offset>=0?" @bytecode "+call.offset:"")+" -> "+
                symbol(call.target.owner,53)+"."+symbol(call.target.name,25)+symbol(call.target.descriptor,24)+
                " ("+why+"); static, not executed here.";
    }
    private static String methodSite(String key){
        int a=key.indexOf(0),b=key.indexOf(0,a+1);
        return methodSite(key.substring(0,a),key.substring(a+1,b),key.substring(b+1));
    }
    private static final class Node{
        int flags;
        final Set<String> targets=new HashSet<>();
    }
    private static String key(String owner,String name,String desc){return owner+"\0"+name+"\0"+desc;}
    static final class Accumulator{
        static final int MAX_NODES=20000,MAX_EDGES=100000;
        private final Map<String,Node> nodes=new HashMap<>();
        private int totalFlags,edges;
        private final List<SortedSet<String>> examples=new ArrayList<>();
        private boolean combatRelated;
        private long retainedKeyChars;
        private boolean incomplete;
        Accumulator(){for(int ignored:MASKS)examples.add(new TreeSet<String>());}
        void add(ClassFile c){
            incomplete|=c.bytecodeIncomplete;
            for(ClassFile.Method m:c.methods){
                if(nodes.size()>=MAX_NODES){incomplete=true;return;}
                if(c.name.length()+m.name.length()+m.descriptor.length()>1024||retainedKeyChars>4_000_000L){incomplete=true;continue;}
                String id=key(c.name,m.name,m.descriptor);
                Node node=new Node();
                if(nodes.containsKey(id)){incomplete=true;continue;}
                for(ClassFile.Call call:m.calls){
                    int f=flags(call.target);node.flags|=f;totalFlags|=f;
                    if(f!=0){
                        for(int i=0;i<MASKS.length;i++)if((f&MASKS[i])!=0){
                            SortedSet<String> sites=examples.get(i);
                            // A small deterministic sample of call sites per API, not an unbounded opcode log.
                            if(sites.size()<3)sites.add(callSite(c,m,call,WHY[i]));
                        }
                    }
                    // Exact direct call instructions only, no guesses about virtual dispatch.
                    if(f==0&&(call.opcode==184||call.opcode==183)){
                        if(edges>=MAX_EDGES||call.target.owner.length()+call.target.name.length()+call.target.descriptor.length()>1024||retainedKeyChars>4_000_000L){incomplete=true;continue;}
                        String target=key(call.target.owner,call.target.name,call.target.descriptor);
                        if(node.targets.add(target)){edges++;retainedKeyChars+=target.length();}
                    }
                }
                if(node.flags!=0||!node.targets.isEmpty()){nodes.put(id,node);retainedKeyChars+=id.length();}
            }
        }
        boolean incomplete(){return incomplete;}
        // Read after matches() has calculated the bounded graph correlation.
        boolean combatRelated(){return combatRelated;}
        List<Rules.Signal> matches(){
            List<Rules.Signal> result=new ArrayList<>();
            for(int i=0;i<MASKS.length;i++)if((totalFlags&MASKS[i])!=0)
                for(String site:examples.get(i))result.add(new Rules.Signal("Bytecode invocation: "+NAMES[i],site,0));
            // Synchronous rounds: independent, deterministic reachability up to two direct call edges.
            Map<String,Integer> one=new HashMap<>();
            for(Map.Entry<String,Node> e:nodes.entrySet()){
                int f=e.getValue().flags;
                for(String t:e.getValue().targets){Node n=nodes.get(t);if(n!=null)f|=n.flags;}
                one.put(e.getKey(),f);
            }
            String[] direct=new String[COMBINATIONS.length],related=new String[COMBINATIONS.length];
            combatRelated=false;
            for(Map.Entry<String,Node> e:nodes.entrySet()){
                int f=e.getValue().flags,reach=one.get(e.getKey());
                for(String t:e.getValue().targets){Integer n=one.get(t);if(n!=null)reach|=n;}
                for(int i=0;i<COMBINATIONS.length;i++){
                    int mask=COMBINATIONS[i];
                    String method=e.getKey();
                    if((f&mask)==mask&&(direct[i]==null||method.compareTo(direct[i])<0))direct[i]=method;
                    if((reach&mask)==mask&&(related[i]==null||method.compareTo(related[i])<0))related[i]=method;
                }
            }
            for(int i=0;i<related.length;i++)if(related[i]!=null){
                combatRelated|=i>=3;
                String at=direct[i]!=null?direct[i]:related[i];
                result.add(new Rules.Signal("Bytecode correlation: "+COMBINATION_LABELS[i],methodSite(at)+" — "+
                        (direct[i]!=null?"API invokes in this method.":"Related API invokes within two direct intra-archive calls.")+
                        " Static only; no data flow or execution established.",i>=3?1:2));
            }
            return result;
        }
    }
}
