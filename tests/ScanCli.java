package dev.modguard;
import java.io.*;
public final class ScanCli {
 public static void main(String[] args)throws Exception{
  for(String arg:args){File f=new File(arg);try(InputStream in=new FileInputStream(f)){System.out.println(new Scanner().scan(in,f.getName(),new File(System.getProperty("java.io.tmpdir"))).report());}}
 }
}
