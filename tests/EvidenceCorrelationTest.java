package dev.modguard;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public final class EvidenceCorrelationTest {
    private static int passes;
    private static void check(boolean yes,String label){if(!yes)throw new AssertionError(label);System.out.println("PASS "+(++passes)+": "+label);}
    private static Scanner.Result scan(String text,String name)throws Exception{return new Scanner().scan(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)),name,new File(System.getProperty("java.io.tmpdir")));}
    private static EvidenceCorrelation.FamilyEvidence family(List<Scanner.Result> all,String name){for(EvidenceCorrelation.FamilyEvidence e:EvidenceCorrelation.analyze(all))if(e.family.equals(name))return e;return null;}
    public static void main(String[] args)throws Exception{
        Scanner.Result exact=new Scanner.Result("renamed-private.jar");exact.finding("Meteor Client — published build match",3,"reference match");
        EvidenceCorrelation.FamilyEvidence e=family(Arrays.asList(exact),"Meteor Client");
        check(e!=null&&e.tier==EvidenceCorrelation.Tier.EXACT_REFERENCE_ARTIFACT&&!e.corroborated,"exact reference artifact alone not corroboration");
        Scanner.Result config=scan("{\"killaura\":true}","meteor-client.json");
        check(EvidenceCorrelation.analyze(Arrays.asList(config)).isEmpty()&&EvidenceCorrelation.report(Arrays.asList(config)).contains("not attributed to a client family"),"generic true config setting stays unattributed despite filename");
        Scanner.Result generic=new Scanner.Result("Meteor Client.jar");generic.finding("Auto attack / KillAura",2,"generic name");
        check(EvidenceCorrelation.analyze(Arrays.asList(generic)).isEmpty(),"filename and generic module alone do not attribute family");
        check(EvidenceCorrelation.report(Arrays.asList(generic,config)).contains("Shared generic categories"),"generic config/bytecode category cross-reference only");
        generic.finding("Structural similarity — Meteor Client",2,"fuzzy only");
        check(family(Arrays.asList(generic),"Meteor Client").tier==EvidenceCorrelation.Tier.RELATED_ARCHIVE_EVIDENCE&&!family(Arrays.asList(generic),"Meteor Client").corroborated,"structural fingerprints distinguished from exact match");
        Scanner.Result weak=scan("[main/INFO] Starting orchard maintenance service\n[Render thread/INFO] [CHAT] Loaded mod meteor-client 1.0\n","synthetic.log");
        check(EvidenceCorrelation.analyze(Arrays.asList(weak)).isEmpty(),"generic name mention and player chat do not corroborate a family");
        Scanner.Result log=scan("[main/INFO] Loading 2 mods:\n- meteor-client 1.0\n- dd 1.2\n[main/ERROR] Failed to load mod meteor-client: hidden-context\n","synthetic.log");
        e=family(Arrays.asList(log),"Meteor Client");
        check(e!=null&&e.tier==EvidenceCorrelation.Tier.TECHNICAL_LOG_TRACE&&e.sources.contains(EvidenceCorrelation.Source.LOG_DISCOVERED_ID)&&e.sources.contains(EvidenceCorrelation.Source.LOG_REPORTED_FAILURE)&&!e.sources.contains(EvidenceCorrelation.Source.LOG_REPORTED_LOAD),"structured discovery/failure distinct from successful load");
        check(family(Arrays.asList(log),"Doomsday")==null,"ambiguous dd ID remains unattributed");
        e=family(Arrays.asList(exact,log,config),"Meteor Client");
        check(e!=null&&e.corroborated&&e.tier==EvidenceCorrelation.Tier.EXACT_REFERENCE_ARTIFACT,"artifact and typed log identity corroborate reported family only");
        check(!family(Arrays.asList(generic,log),"Meteor Client").corroborated,"fuzzy similarity does not promote to corroborated identity");
        Scanner.Result namespace=scan("[main/ERROR] Exception at meteordevelopment.meteorclient.SomeClass.method\n","synthetic.log");
        e=family(Arrays.asList(namespace),"Meteor Client");
        check(e!=null&&e.sources.contains(EvidenceCorrelation.Source.LOG_NAMESPACE_TRACE),"exact technical namespace observation");
        Scanner.Result spoof=scan("[main/ERROR] Exception at notreallymeteordevelopment.meteorclient.SomeClass\n","synthetic.log");
        check(EvidenceCorrelation.analyze(Arrays.asList(spoof)).isEmpty(),"namespace substring without exact boundary does not corroborate");
        Scanner.Result declared=new Scanner.Result("something.jar");declared.modIdentities.add(LogTimeline.ModIdentity.create("meteor-client","1.0"));
        check(family(Arrays.asList(declared,log),"Meteor Client").tier==EvidenceCorrelation.Tier.TECHNICAL_LOG_TRACE&&!family(Arrays.asList(declared,log),"Meteor Client").corroborated,"self-declared ID alone cannot promote corroboration");
        Scanner.Result failed=scan("[main/ERROR] Failed to load mod meteor-client\n","synthetic.log");
        check(!family(Arrays.asList(exact,failed),"Meteor Client").corroborated,"failed-only log is not discovery corroboration");
        Scanner.Result bad=new Scanner.Result("bad.jar");bad.invalid=true;bad.finding("Meteor Client — published build match",3,"test");
        check(EvidenceCorrelation.analyze(Arrays.asList(bad)).isEmpty(),"invalid files do not add named corroboration");
        String report=EvidenceCorrelation.report(Arrays.asList(exact,log,config));
        check(report.contains("not the same binary or actual use")&&!report.contains("hidden-context")&&!report.contains("renamed-private.jar")&&!report.contains("%"),"no private paths, raw logs or speculative percentages");
        System.out.println("EvidenceCorrelationTest: "+passes+" checks passed");
    }
}
