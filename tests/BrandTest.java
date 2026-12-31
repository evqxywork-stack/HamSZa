package dev.modguard;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.security.*;
public final class BrandTest{
 static int n;
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+": "+m);}
 static String read(String p)throws Exception{return new String(Files.readAllBytes(Paths.get(p)),StandardCharsets.UTF_8);}
 public static void main(String[] args)throws Exception{
    check("HamSZa".equals(Brand.NAME)&&"0.8.1 beta".equals(Brand.VERSION),"precise final branding");
    String manifest=read("src/main/AndroidManifest.xml");
    check(manifest.contains("package=\"dev.modguard\"")&&manifest.contains("android:versionCode=\"10\"")&&manifest.contains("@string/app_name"),"upgrade identity and label retained");
    check(read("src/main/res/values/strings.xml").contains(">HamSZa<")&&manifest.contains("@mipmap/ic_launcher")&&manifest.contains("@style/Theme.HamSZa"),"native theme and adaptive icon configured");
    check(read("src/main/res/mipmap-anydpi-v26/ic_launcher.xml").contains("adaptive-icon")&&read("src/main/res/mipmap-anydpi-v33/ic_launcher.xml").contains("monochrome"),"adaptive and themed icon resources");
    check(EvidenceReport.text(Collections.emptyList(),"r1").startsWith("HamSZa | EVIDENCE REPORT")&&EvidenceReport.json(Collections.emptyList(),"r1").contains("\"application\":\"HamSZa\""),"both report formats rebranded");
    String a=Scanner.hex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(Paths.get("packs/hamsza-1.mgpack"))));
    String b=Scanner.hex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(Paths.get("packs/hamsza-2.mgpack"))));
    check(a.equals("c7cd3bc720f027ea595470b36a1cd42d642ca51127c9e660944b133272984a30")&&b.equals("fed4bef17834774665c634c16a7b367083bdac15ac441a2b2d3a2418f9d5d184"),"signed pack bytes unchanged");
    check(!manifest.contains("uses-permission")&&manifest.contains("allowBackup=\"false\""),"no new permission and backup disabled");
    System.out.println("BrandTest: "+n+" checks passed");
 }
}
