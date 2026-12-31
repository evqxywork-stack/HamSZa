package dev.modguard;
import java.io.*;import java.util.*;import java.util.zip.*;import java.nio.charset.StandardCharsets;
public final class ParserSafetyTest {
 static int n;
 static void require(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+": "+m);}
 static Scanner.Result scan(byte[] b,String n)throws Exception{return new Scanner().scan(new ByteArrayInputStream(b),n,new File(System.getProperty("java.io.tmpdir")));}
 public static void main(String[] args)throws Exception{
  ByteArrayOutputStream o=new ByteArrayOutputStream();try(ZipOutputStream z=new ZipOutputStream(o)){for(String n:Arrays.asList("a.txt","b.txt")){z.putNextEntry(new ZipEntry(n));z.write(1);z.closeEntry();}}
  byte[] zip=o.toByteArray();int e=zip.length-22;zip[e+8]=zip[e+10]=1;zip[e+9]=zip[e+11]=0;require(scan(zip,"fixture.jar").invalid,"central directory count mismatch rejected");
  o.reset();try(DataOutputStream d=new DataOutputStream(o)){d.writeInt(0xcafebabe);d.writeShort(0);d.writeShort(61);d.writeShort(306);d.writeByte(1);d.writeUTF("fixture/Harmless");d.writeByte(7);d.writeShort(1);d.writeByte(1);d.writeUTF(String.join("",Collections.nCopies(4000,"a")));d.writeByte(1);d.writeUTF("()V");d.writeByte(12);d.writeShort(3);d.writeShort(4);for(int i=6;i<306;i++){d.writeByte(10);d.writeShort(2);d.writeShort(5);}d.writeShort(1);d.writeShort(2);d.writeShort(0);for(int i=0;i<4;i++)d.writeShort(0);}
  try{ClassFile.parse(o.toByteArray());throw new AssertionError("amplified ref text accepted");}catch(IOException expected){require(expected.getMessage().contains("limit"),"expanded symbolic references rejected");}
  Scanner.Result log=scan("ordinary\rplain\r\nnormal\n".getBytes(StandardCharsets.UTF_8),"test.log");require(log.logLines==3,"CR/CRLF handling");
  byte[] invalidUtf={(byte)0xc3,0x28,10};require(scan(invalidUtf,"test.log").incomplete,"malformed UTF8 marked incomplete");
  byte[] limit=new byte[16*1024*1024+1];Arrays.fill(limit,(byte)'a');for(int x=4095;x<limit.length;x+=4096)limit[x]='\n';Scanner.Result bounded=scan(limit,"oversized.log");require(bounded.incomplete&&bounded.inspectedBytes==16*1024*1024,"exact log cap plus one byte marked incomplete");
  o.reset();try(ZipOutputStream z=new ZipOutputStream(o)){z.putNextEntry(new ZipEntry("fabric.mod.json"));z.write("{\"id\":\"normal\",\"version\":\"1.0\",\"custom\":{\"id\":\"orchard\",\"name\":\"PRIVATE_DESCRIPTION\"}}".getBytes(StandardCharsets.UTF_8));z.closeEntry();}
  Scanner.Result ordinary=scan(o.toByteArray(),"ordinary.jar");require(!ordinary.findings.containsKey("Orchard — declared name")&&!ordinary.report().contains("PRIVATE_DESCRIPTION"),"nested metadata cannot impersonate declared client and free text is excluded");
  System.out.println("ParserSafetyTest: "+n+" checks passed");
 }
}
