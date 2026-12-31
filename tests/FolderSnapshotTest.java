package dev.modguard;
import java.util.*;

public final class FolderSnapshotTest {
    private static int passes;
    private static final byte[] SECRET=new byte[32];
    private static final String A=String.join("",Collections.nCopies(64,"a")),B=String.join("",Collections.nCopies(64,"b"));
    private static final String ROOT1="content://example/private/game?token=DO_NOT_EXPORT";
    private static final String ROOT2="content://example/private/second";
    private static String key(String raw){return FolderSnapshot.opaqueKey(SECRET,raw);}
    private static final String SCOPE=FolderSnapshot.scopeKey(Arrays.asList(key(ROOT1),key(ROOT2)));
    private static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);System.out.println("PASS "+(++passes)+": "+message);}
    private static FolderSnapshot.Builder b(){return new FolderSnapshot.Builder(SCOPE);}
    private static FolderSnapshot build(boolean complete,String... pairs){
        FolderSnapshot.Builder b=b();for(int i=0;i<pairs.length;i+=2)b.record(key(pairs[i]),pairs[i+1]);return b.build(complete);
    }
    public static void main(String[] args){
        check(SCOPE.equals(FolderSnapshot.scopeKey(Arrays.asList(key(ROOT2),key(ROOT1)))),"scope independent of selection order");
        check(!SCOPE.equals(FolderSnapshot.scopeKey(Collections.singletonList(key(ROOT1)))),"different selected folder sets are different scopes");
        byte[] otherSecret=new byte[32];otherSecret[0]=1;
        check(!key(ROOT1).equals(FolderSnapshot.opaqueKey(otherSecret,ROOT1))&&key(ROOT1).matches("[a-f0-9]{64}"),"keyed path identifiers are local and opaque");
        FolderSnapshot old=build(true,"one/mod.jar",A,"two/mod.jar",A,"removed",A,"unreadable",null);
        FolderSnapshot now=build(true,"one/mod.jar",B,"two/mod.jar",A,"added",A,"unreadable",A);
        FolderSnapshot.Comparison c=FolderSnapshot.compare(old,now);
        check(c.comparable&&c.added==1&&c.removed==1&&c.changed==1&&c.unchanged==1&&c.unknown==1,"same-name files distinguished and all five outcomes counted");
        FolderSnapshot.Comparison currentPartial=FolderSnapshot.compare(old,build(false,"one/mod.jar",B));
        check(currentPartial.removed==0&&currentPartial.changed==1&&currentPartial.unknown==3,"incomplete current scope never claims removal");
        FolderSnapshot.Comparison priorPartial=FolderSnapshot.compare(build(false,"one/mod.jar",A),now);
        check(priorPartial.added==0&&priorPartial.unknown==3&&priorPartial.changed==1,"incomplete previous scope never claims addition");
        check(!FolderSnapshot.compare(null,now).comparable&&!FolderSnapshot.compare(old,new FolderSnapshot.Builder(FolderSnapshot.scopeKey(Arrays.asList(key(ROOT1)))).build(true)).comparable,"no baseline or changed scope cannot compare");
        FolderSnapshot.Builder discovery=b();
        discovery.record(key("separate"),null);discovery.record(key("separate"),A);discovery.record(key("separate"),null);discovery.record(key("separate"),A);
        FolderSnapshot.Comparison discovered=FolderSnapshot.compare(build(true,"separate",A),discovery.build(true));
        check(discovered.unchanged==1&&discovered.currentComplete,"enumerated path can later receive full digest and identical observations deduplicate");
        discovery.record(key("separate"),B);discovery.record(key("separate"),A);
        FolderSnapshot.Comparison conflict=FolderSnapshot.compare(build(true,"separate",A),discovery.build(true));
        check(conflict.unknown==1&&conflict.unchanged==0&&!conflict.currentComplete,"conflicting observations stay unknown");
        String serialized=old.serialize();
        FolderSnapshot restored=FolderSnapshot.parse(serialized);
        check(restored!=null&&restored.complete&&restored.size()==4&&restored.serialize().equals(serialized),"canonical persistence round trip");
        check(FolderSnapshot.parse(serialized.substring(0,serialized.length()-1))==null&&FolderSnapshot.parse(serialized.replace("MGFS1","MGFS0"))==null&&FolderSnapshot.parse(serialized.replaceFirst(":a",":b"))==null,"truncation, unsupported schema and corrupt content safely rejected");
        check(FolderSnapshot.parse(String.join("",Collections.nCopies(FolderSnapshot.MAX_SERIALIZED+1,"x")))==null,"oversized persisted string rejected");
        FolderSnapshot empty=b().build(true);
        check(FolderSnapshot.parse(empty.serialize())!=null&&FolderSnapshot.compare(old,empty).removed==4,"complete empty scope distinct from absent or incomplete scope");
        check(FolderSnapshot.compare(old,b().build(false)).removed==0&&FolderSnapshot.compare(old,b().build(false)).unknown==4,"unavailable empty scope does not imply removal");
        FolderSnapshot.Builder overflow=b();
        for(int i=0;i<FolderSnapshot.MAX_ENTRIES+2;i++)overflow.record(key("game/mods/"+i),A);
        FolderSnapshot cap=overflow.build(true);
        check(cap.size()==FolderSnapshot.MAX_ENTRIES&&!cap.complete&&FolderSnapshot.parse(cap.serialize())!=null,"entry cap forces incomplete coverage; largest snapshot safely persists");
        FolderSnapshot.Builder bad=b();bad.record(ROOT1,A);
        check(!bad.build(true).complete&&bad.build(true).size()==0,"raw identifiers cannot be persisted");
        check(!serialized.contains("DO_NOT_EXPORT")&&!serialized.contains("mod.jar")&&!c.report().contains(A)&&!c.report().contains(key("added"))&&c.report().contains("Unknown: 1"),"persistence and report exclude raw identifiers or paths; report excludes all hashes");
        check(!FolderSnapshot.compare(old,now).report().contains("deleted")&&currentPartial.report().contains("unknown, not removals"),"report conservatively describes coverage and scope changes");
        Map<String,String> changes=FolderSnapshot.changedItems(old,now);
        check(changes.size()==c.added+c.removed+c.changed+c.unknown&&changes.containsValue("Changed")&&changes.containsValue("Added"),"local item details match aggregate counts");
        check(!FolderSnapshot.changedItems(old,build(false,"one/mod.jar",B)).containsValue("Removed from selection"),"local details do not claim removals on incomplete coverage");
        System.out.println("TOTAL "+passes+" PASS");
    }
}
