package dev.modguard;
import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
public final class ReportSizeTest {
 public static void main(String[] args)throws Exception{
    List<Scanner.Result> all=new ArrayList<>();String longSample=String.join("",Collections.nCopies(340,"x"));
    for(int i=0;i<100;i++){Scanner.Result r=new Scanner.Result("fixture-"+i+".jar");for(int f=0;f<80;f++)for(int k=0;k<4;k++)r.finding("fixture evidence "+f,1,k+longSample);all.add(r);}
    String text=EvidenceReport.text(all,"revision 1"),json=EvidenceReport.json(all,"revision 1");
    if(text.length()>800000||!text.contains("Report size limit reached"))throw new AssertionError("bounded text report");
    if(json.length()>800000||!json.contains("\"reportTruncated\":true")||json.contains("\"fileDetailsOmittedBySize\":0"))throw new AssertionError("bounded JSON report");
    if(args.length>0)Files.write(Paths.get(args[0]),json.getBytes(StandardCharsets.UTF_8));
    System.out.println("ReportSizeTest: 2 checks passed");
 }
}
