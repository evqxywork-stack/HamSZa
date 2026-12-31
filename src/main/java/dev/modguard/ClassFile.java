package dev.modguard;

import java.io.*;
import java.util.*;

/** Reads JVM class structure and symbolic member references. Never defines or loads a class. */
final class ClassFile {
    static final class Ref {
        final String owner, name, descriptor;
        Ref(String o,String n,String d){owner=o;name=n;descriptor=d;}
        String text(){return (owner+"."+name+" "+descriptor).toLowerCase(Locale.ROOT);}
    }
    static final class Call {
        final Ref target; final int opcode,offset;
        Call(Ref target,int opcode){this(target,opcode,-1);}
        Call(Ref target,int opcode,int offset){this.target=target;this.opcode=opcode;this.offset=offset;}
    }
    static final class Method {
        final String name,descriptor; final List<Call> calls;
        Method(String name,String descriptor,List<Call> calls){this.name=name;this.descriptor=descriptor;this.calls=calls;}
    }
    final List<Method> methods;
    final boolean bytecodeIncomplete;
    final String name;
    final List<Ref> references;
    final List<String> ownMembers;
    final List<String> strings;
    final int major;
    ClassFile(String n,List<Ref> r,List<String> m,List<String>s,int v){this(n,r,m,s,v,Collections.<Method>emptyList(),false);}
    ClassFile(String n,List<Ref> r,List<String> m,List<String>s,int v,List<Method> methods,boolean incomplete){name=n;references=r;ownMembers=m;strings=s;major=v;this.methods=methods;this.bytecodeIncomplete=incomplete;}
    static ClassFile parse(byte[] bytes) throws IOException {
        if(bytes==null||bytes.length>2*1024*1024)throw new IOException("Class size limit");
        DataInputStream in=new DataInputStream(new ByteArrayInputStream(bytes));
        if(in.readInt()!=0xcafebabe)throw new IOException("Invalid class header");
        in.readUnsignedShort();int major=in.readUnsignedShort();
        int n=in.readUnsignedShort();if(n<1)throw new IOException("Invalid constant pool");
        int[] tag=new int[n], a=new int[n], b=new int[n];
        String[] utf=new String[n];
        List<String> strings=new ArrayList<>();
        for(int i=1;i<n;i++){
            int t=in.readUnsignedByte();tag[i]=t;
            switch(t){
                case 1:utf[i]=in.readUTF();break;
                case 3:case 4:in.readInt();break;
                case 5:case 6:in.readLong();if(++i>=n)throw new IOException("Invalid constant");break;
                case 7:case 8:case 16:case 19:case 20:a[i]=in.readUnsignedShort();break;
                case 9:case 10:case 11:case 12:case 17:case 18:a[i]=in.readUnsignedShort();b[i]=in.readUnsignedShort();break;
                case 15:a[i]=in.readUnsignedByte();b[i]=in.readUnsignedShort();break;
                default:throw new IOException("Unknown JVM tag "+t);
            }
        }
        in.readUnsignedShort();int self=in.readUnsignedShort();in.readUnsignedShort();
        String name=className(self,tag,a,utf);
        int interfaces=in.readUnsignedShort();for(int i=0;i<interfaces;i++)className(in.readUnsignedShort(),tag,a,utf);
        List<String> own=new ArrayList<>();
        List<Method> methods=new ArrayList<>();
        boolean incomplete=false;
        int remainingCalls=16384;
        for(int kind=0;kind<2;kind++){
            int count=in.readUnsignedShort();
            for(int j=0;j<count;j++){
                in.readUnsignedShort();String member=symbolUtf(in.readUnsignedShort(),utf), descriptor=symbolUtf(in.readUnsignedShort(),utf);own.add(member);
                if(kind==0){skipAttributes(in,utf);continue;}
                int attrs=in.readUnsignedShort(); List<Call> calls=new ArrayList<>();boolean codeSeen=false;
                for(int k=0;k<attrs;k++){
                    String attr=utf(in.readUnsignedShort(),utf);long len=Integer.toUnsignedLong(in.readInt());
                    if(len>in.available())throw new EOFException("Truncated method attribute");
                    if(!attr.equals("Code")){in.skipBytes((int)len);continue;}
                    if(codeSeen)throw new IOException("Duplicate Code attribute");codeSeen=true;
                    byte[] data=new byte[(int)len];in.readFully(data);
                    try {
                        if(!BytecodeAnalysis.decode(data,tag,a,b,utf,calls,remainingCalls)){incomplete=true;}
                    }catch(IOException ex){incomplete=true;calls.clear();}
                }
                remainingCalls-=calls.size();
                if(methods.size()<8192)methods.add(new Method(member,descriptor,calls));else incomplete=true;
            }
        }
        skipAttributes(in,utf);
        if(in.available()!=0)throw new IOException("Unexpected bytes after the class structure");
        List<Ref> refs=new ArrayList<>();Set<String> stringSeen=new HashSet<>();long symbolicChars=0;
        for(int i=1;i<n;i++){
            if(tag[i]==8){String str=utf(a[i],utf);if(stringSeen.add(str))strings.add(str);}
            if(tag[i]==9||tag[i]==10||tag[i]==11){
                int nt=b[i];if(nt<=0||nt>=n||tag[nt]!=12)throw new IOException("Invalid reference");
                Ref ref=new Ref(className(a[i],tag,a,utf),symbolUtf(a[nt],utf),symbolUtf(b[nt],utf));symbolicChars+=(long)ref.owner.length()+ref.name.length()+ref.descriptor.length();if(symbolicChars>1_000_000L)throw new IOException("Expanded symbolic references limit");refs.add(ref);
            }
        }
        return new ClassFile(name,refs,own,strings,major,methods,incomplete);
    }
    private static void skipAttributes(DataInputStream in,String[] utf)throws IOException{
        int attrs=in.readUnsignedShort();for(int i=0;i<attrs;i++){
            utf(in.readUnsignedShort(),utf);
            long len=Integer.toUnsignedLong(in.readInt());
            if(len>in.available())throw new EOFException("Truncated attribute");
            if(in.skipBytes((int)len)!=len)throw new EOFException();
        }
    }
    private static String className(int idx,int[] tag,int[] a,String[] utf)throws IOException{
        if(idx<=0||idx>=tag.length||tag[idx]!=7)throw new IOException("Invalid class reference");
        return symbolUtf(a[idx],utf);
    }
    private static String symbolUtf(int idx,String[] values)throws IOException{String s=utf(idx,values);if(s.length()>4096||s.indexOf(0)>=0)throw new IOException("Symbolic UTF limit");return s;}
    private static String utf(int idx,String[] values)throws IOException{
        if(idx<=0||idx>=values.length||values[idx]==null)throw new IOException("Invalid string reference");
        return values[idx];
    }
}
