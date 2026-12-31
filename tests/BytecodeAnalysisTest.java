package dev.modguard;
import java.io.*;
import java.util.*;

public final class BytecodeAnalysisTest {
    static final class HarmlessFixture {
        static int f(int n){
            switch(n){
                case 0:return Math.abs(n);
                case 1:return Integer.bitCount(n);
                case 2:return Integer.reverse(n);
                default:return Math.max(n,1);
            }
        }
        static int g(int n){
            switch(n){
                case 7:return Math.abs(n);
                case 123456:return Integer.bitCount(n);
                default:return f(n);
            }
        }
    }
    private static void require(boolean value,String what){if(!value)throw new AssertionError(what);}
    private static boolean contains(List<Rules.Signal> signals,String label){
        for(Rules.Signal s:signals)if(s.category.equals(label))return true;return false;
    }
    private static ClassFile.Ref ref(String owner,String name,String desc){return new ClassFile.Ref(owner,name,desc);}
    private static ClassFile.Method method(String name,ClassFile.Call... calls){return new ClassFile.Method(name,"()V",Arrays.asList(calls));}
    private static ClassFile clazz(String name,ClassFile.Method... methods){return new ClassFile(name,Collections.<ClassFile.Ref>emptyList(),Collections.<String>emptyList(),Collections.<String>emptyList(),61,Arrays.asList(methods),false);}
    private static byte[] read(InputStream in)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[4096];int n;
        while((n=in.read(b))!=-1)if(n>0)out.write(b,0,n);
        return out.toByteArray();
    }
    public static void main(String[] args)throws Exception{
        ClassFile harmless;
        try(InputStream in=BytecodeAnalysisTest.class.getResourceAsStream("BytecodeAnalysisTest$HarmlessFixture.class")){
            harmless=ClassFile.parse(read(in));
        }
        require(!harmless.bytecodeIncomplete,"Harmless switch class decode incomplete");
        int callsites=0;boolean mathCall=false,fixtureCall=false;
        for(ClassFile.Method m:harmless.methods)for(ClassFile.Call c:m.calls){
            callsites++;mathCall|=c.target.owner.equals("java/lang/Math");fixtureCall|=c.target.owner.equals(harmless.name)&&c.target.name.equals("f");
        }
        require(callsites>=7&&mathCall&&fixtureCall,"Actual invoke instructions not found");
        BytecodeAnalysis.Accumulator normal=new BytecodeAnalysis.Accumulator();normal.add(harmless);
        require(normal.matches().isEmpty(),"Ordinary math operations alerted");
        ClassFile.Ref http=ref("java/net/URL","openConnection","()Ljava/net/URLConnection;");
        ClassFile.Ref define=ref("java/lang/ClassLoader","defineClass","([BII)Ljava/lang/Class;");
        // Structural model only: no potentially unsafe API is actually invoked by the test.
        ClassFile cpOnly=new ClassFile("fixture/Unused",Arrays.asList(http,define),Collections.<String>emptyList(),Collections.<String>emptyList(),61);
        BytecodeAnalysis.Accumulator unused=new BytecodeAnalysis.Accumulator();unused.add(cpOnly);
        require(unused.matches().isEmpty(),"Unused constant-pool references were treated as invocations");
        BytecodeAnalysis.Accumulator separate=new BytecodeAnalysis.Accumulator();
        separate.add(clazz("fixture/A",method("a",new ClassFile.Call(http,182))));
        separate.add(clazz("fixture/B",method("b",new ClassFile.Call(define,182))));
        require(!contains(separate.matches(),"Bytecode correlation: HTTP + class definition"),"Unrelated methods correlated");
        BytecodeAnalysis.Accumulator connected=new BytecodeAnalysis.Accumulator();
        connected.add(clazz("fixture/A",method("a",new ClassFile.Call(http,182),new ClassFile.Call(ref("fixture/B","b","()V"),184))));
        connected.add(clazz("fixture/B",method("b",new ClassFile.Call(define,182))));
        require(contains(connected.matches(),"Bytecode correlation: HTTP + class definition"),"Direct intra-archive call link missed");
        BytecodeAnalysis.Accumulator virtual=new BytecodeAnalysis.Accumulator();
        virtual.add(clazz("fixture/A",method("a",new ClassFile.Call(http,182),new ClassFile.Call(ref("fixture/B","b","()V"),182))));
        virtual.add(clazz("fixture/B",method("b",new ClassFile.Call(define,182))));
        require(!contains(virtual.matches(),"Bytecode correlation: HTTP + class definition"),"Speculative virtual dispatch treated as exact");
        BytecodeAnalysis.Accumulator twoHop=new BytecodeAnalysis.Accumulator();
        twoHop.add(clazz("fixture/A",method("a",new ClassFile.Call(http,182),new ClassFile.Call(ref("fixture/B","b","()V"),184))));
        twoHop.add(clazz("fixture/B",method("b",new ClassFile.Call(ref("fixture/C","c","()V"),184))));
        twoHop.add(clazz("fixture/C",method("c",new ClassFile.Call(define,182))));
        require(contains(twoHop.matches(),"Bytecode correlation: HTTP + class definition"),"Two-edge link missed");
        byte[] malformed={0,0,0,0,0,0,0,1,(byte)196,0,0,0,0};
        try{
            BytecodeAnalysis.decode(malformed,new int[1],new int[1],new int[1],new String[1],new ArrayList<ClassFile.Call>(),1);
            throw new AssertionError("Truncated wide instruction accepted");
        }catch(IOException expected){}
        System.out.println("BytecodeAnalysisTest passed: "+callsites+" decoded harmless callsites, unused refs, separate/related methods, unresolved virtual calls");
    }
}
