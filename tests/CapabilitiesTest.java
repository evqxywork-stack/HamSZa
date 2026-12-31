package dev.modguard;
import java.util.*;
public final class CapabilitiesTest {
 static int count;
 static void check(boolean yes,String description){if(!yes)throw new AssertionError(description);System.out.println("PASS "+(++count)+": "+description);}
 static ClassFile clazz(List<ClassFile.Ref> refs,String... strings){return new ClassFile("test/Example",refs,Collections.emptyList(),Arrays.asList(strings),65);}
 static ClassFile.Ref ref(String owner,String name){return new ClassFile.Ref(owner,name,"()V");}
 static boolean strength(List<Rules.Signal> list,int n){for(Rules.Signal s:list)if(s.strength>=n)return true;return false;}
 static boolean has(List<Rules.Signal> list,String label){for(Rules.Signal s:list)if(s.category.equals(label))return true;return false;}
 public static void main(String[] args){
  List<Rules.Signal> network=Capabilities.inspect(clazz(Arrays.asList(ref("java/net/URL","openConnection"))));
  check(has(network,"Capability: Network API")&&!strength(network,1),"network alone is informational");
  List<Rules.Signal> combined=Capabilities.inspect(clazz(Arrays.asList(ref("java/net/URL","openConnection"),ref("java/lang/ClassLoader","defineClass"))));
  check(has(combined,"Capability combination: network + class definition")&&strength(combined,2),"co-occurring HTTP and class definition references require review");
  List<Rules.Signal> secret=Capabilities.inspect(clazz(Arrays.asList(ref("java/net/http/HttpClient","send"),ref("net/minecraft/client/session/Session","getAccessToken")),"accessToken","private-value-NEVER_EXPORT"));
  check(has(secret,"Capability combination: network + session identifiers"),"network and session token indicators combined");
  check(secret.stream().noneMatch(s->s.reason.contains("private-value")),"no original credential values exported");
  List<Rules.Signal> process=Capabilities.inspect(clazz(Arrays.asList(ref("java/lang/ProcessBuilder","start"))));
  check(has(process,"Capability: external process launch")&&!strength(process,1),"process launch alone is informational");
  List<Rules.Signal> plain=Capabilities.inspect(clazz(Arrays.asList(ref("java/nio/file/Files","readAllBytes"),ref("java/net/URL","openConnection"),ref("java/lang/reflect/Method","invoke"))));
  check(!strength(plain,1),"ordinary file/network/reflection not sufficient");
  System.out.println("CapabilitiesTest: "+count+" checks passed");
 }
}
