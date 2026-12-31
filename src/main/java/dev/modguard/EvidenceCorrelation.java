package dev.modguard;
import java.util.*;
import java.util.regex.*;

/** Cross-source review summary; independent observations are not proof of execution. */
public final class EvidenceCorrelation {
    private static final int MAX_RESULTS=FolderPolicy.MAX_FILES, MAX_FAMILIES=64;
    private static final String[] FAMILIES={"Meteor Client","Wurst Client","LiquidBounce","ThunderHack Recode","NovaClient","Donut Client","Doomsday","Orchard"};
    private static final Map<String,String> IDS=new HashMap<>();
    private static final Map<String,Integer> CONFIG_MODULES=new HashMap<>();
    static {
        IDS.put("meteor-client","Meteor Client"); IDS.put("wurst","Wurst Client");
        IDS.put("liquidbounce","LiquidBounce"); IDS.put("thunderhack","ThunderHack Recode");
        IDS.put("profps","NovaClient"); IDS.put("donut","Donut Client"); IDS.put("orchard","Orchard");
        CONFIG_MODULES.put("killaura",0);CONFIG_MODULES.put("triggerbot",0);CONFIG_MODULES.put("aimassist",1);CONFIG_MODULES.put("silentaim",1);
        CONFIG_MODULES.put("autoclicker",2);CONFIG_MODULES.put("autototem",9);CONFIG_MODULES.put("xray",6);CONFIG_MODULES.put("freecam",8);CONFIG_MODULES.put("reachhack",3);CONFIG_MODULES.put("velocityhack",4);
    }
    private static final Pattern CONFIG_KEY=Pattern.compile("^Line [0-9]+: explicit enabled setting for ([a-z0-9]+)[.]");
    public enum Source { EXACT_REFERENCE_ARTIFACT, REFERENCE_CLASS_SET, NAMESPACE_CLASSES, STRUCTURAL_FINGERPRINT, DECLARED_ARCHIVE_ID,
        LOG_NAMESPACE_TRACE, LOG_DISCOVERED_ID, LOG_REPORTED_LOAD, LOG_REPORTED_FAILURE }
    public enum Tier { EXACT_REFERENCE_ARTIFACT, RELATED_ARCHIVE_EVIDENCE, TECHNICAL_LOG_TRACE, DECLARED_ID_ONLY }
    public static final class FamilyEvidence {
        public final String family;public final Set<Source> sources;public final Tier tier;public final boolean corroborated;
        private FamilyEvidence(String family,EnumSet<Source> s){
            this.family=family;this.sources=Collections.unmodifiableSet(EnumSet.copyOf(s));
            boolean artifact=s.contains(Source.EXACT_REFERENCE_ARTIFACT)||s.contains(Source.REFERENCE_CLASS_SET)||s.contains(Source.NAMESPACE_CLASSES);
            boolean trace=s.contains(Source.LOG_NAMESPACE_TRACE)||s.contains(Source.LOG_DISCOVERED_ID)||s.contains(Source.LOG_REPORTED_LOAD);
            corroborated=artifact&&trace;
            tier=s.contains(Source.EXACT_REFERENCE_ARTIFACT)?Tier.EXACT_REFERENCE_ARTIFACT:artifact||s.contains(Source.STRUCTURAL_FINGERPRINT)?Tier.RELATED_ARCHIVE_EVIDENCE:
                trace||s.contains(Source.LOG_REPORTED_FAILURE)?Tier.TECHNICAL_LOG_TRACE:Tier.DECLARED_ID_ONLY;
        }
    }
    private static boolean named(String name){for(String f:FAMILIES)if(f.equals(name))return true;return false;}
    private static void add(Map<String,EnumSet<Source>> all,String family,Source source){
        if(family==null||!family.matches("[A-Za-z0-9][A-Za-z0-9 ._-]{0,63}"))return;
        if(all.size()>=MAX_FAMILIES&&!all.containsKey(family))return;
        all.computeIfAbsent(family,k->EnumSet.noneOf(Source.class)).add(source);
    }
    public static List<FamilyEvidence> analyze(List<Scanner.Result> results){
        Map<String,EnumSet<Source>> all=new LinkedHashMap<>();
        for(int i=0;i<Math.min(MAX_RESULTS,results.size());i++){
            Scanner.Result r=results.get(i);if(r==null||r.invalid)continue;
            if(r.format.contains("LOG")){
                for(LogTimeline.Event e:r.timeline.events()){
                    if(e.kind==LogTimeline.Kind.FAMILY_NAMESPACE_TRACE&&named(e.detail))add(all,e.detail,Source.LOG_NAMESPACE_TRACE);
                    if(e.mod==null)continue;String family=IDS.get(e.mod.id);
                    if(e.kind==LogTimeline.Kind.MOD_DISCOVERED)add(all,family,Source.LOG_DISCOVERED_ID);
                    else if(e.kind==LogTimeline.Kind.MOD_LOADED)add(all,family,Source.LOG_REPORTED_LOAD);
                    else if(e.kind==LogTimeline.Kind.MOD_FAILED)add(all,family,Source.LOG_REPORTED_FAILURE);
                }
                continue;
            }
            if(!"JAR / ZIP".equals(r.format))continue;
            for(Scanner.Finding f:r.findings.values()){
                if(f==null)continue;
                for(String family:FAMILIES){
                    if(f.strength>=3&&(f.label.equals(family+" — reference sample match")||f.label.equals(family+" — published build match")))add(all,family,Source.EXACT_REFERENCE_ARTIFACT);
                    else if(f.strength>=2&&f.label.equals(family+" — class-set match"))add(all,family,Source.REFERENCE_CLASS_SET);
                    else if(f.strength>=2&&f.label.equals(family)&&Arrays.asList(Rules.CLIENTS).contains(family))add(all,family,Source.NAMESPACE_CLASSES);
                    else if(f.strength>=2&&f.label.equals("Structural similarity — "+family))add(all,family,Source.STRUCTURAL_FINGERPRINT);
                }
                if(f.strength>=3&&f.label.startsWith("Signed pack match: "))add(all,f.label.substring("Signed pack match: ".length()),Source.EXACT_REFERENCE_ARTIFACT);
            }
            for(LogTimeline.ModIdentity id:r.modIdentities)if(id!=null)add(all,IDS.get(id.id),Source.DECLARED_ARCHIVE_ID);
        }
        List<FamilyEvidence> out=new ArrayList<>();
        for(Map.Entry<String,EnumSet<Source>> e:all.entrySet())out.add(new FamilyEvidence(e.getKey(),e.getValue()));
        out.sort(Comparator.comparing((FamilyEvidence e)->e.tier).thenComparing(e->!e.corroborated).thenComparing(e->e.family));
        return Collections.unmodifiableList(out);
    }
    private static String tierLabel(Tier t){
        switch(t){
            case EXACT_REFERENCE_ARTIFACT:return "exact known artifact";
            case RELATED_ARCHIVE_EVIDENCE:return "related archive indicators";
            case TECHNICAL_LOG_TRACE:return "technical log trace";
            default:return "declared identity only";
        }
    }
    public static String overview(List<Scanner.Result> results){
        List<FamilyEvidence> all=analyze(results);
        if(all.isEmpty())return "No named family identified by the cross-source review. Generic indicators may still need review.";
        StringBuilder text=new StringBuilder();int n=Math.min(4,all.size());
        for(int i=0;i<n;i++){FamilyEvidence e=all.get(i);if(i>0)text.append('\n');text.append(e.family).append(" · ").append(tierLabel(e.tier));if(e.corroborated)text.append(" + log context");}
        if(all.size()>n)text.append("\nMore in the evidence overview…");
        return text.toString();
    }
    /** Group exact declared identity/version observations across logs, not file identity or use. */
    static List<String> reviewArchiveLinks(List<Scanner.Result> results){
        Map<LogTimeline.ModIdentity,Integer> logCounts=new LinkedHashMap<>();
        for(Scanner.Result r:results){
            if(r==null||r.invalid||!r.format.contains("LOG"))continue;
            Set<LogTimeline.ModIdentity> found=new HashSet<>();
            for(LogTimeline.Event e:r.timeline.events()){
                if(e.mod!=null&&!e.mod.version.isEmpty()&&(e.kind==LogTimeline.Kind.MOD_DISCOVERED||e.kind==LogTimeline.Kind.MOD_LOADED))found.add(e.mod);
            }
            for(LogTimeline.ModIdentity id:found)logCounts.merge(id,1,Integer::sum);
        }
        Set<LogTimeline.ModIdentity> reviewed=new HashSet<>();
        List<String> links=new ArrayList<>();
        for(Scanner.Result r:ResultPresentation.prioritized(results)){
            if(r==null||r.invalid||!r.review()||!"JAR / ZIP".equals(r.format))continue;
            for(LogTimeline.ModIdentity id:r.modIdentities){
                if(id!=null&&logCounts.containsKey(id)&&reviewed.add(id)){
                    links.add("Review archive ID/version "+id+" also reported in "+logCounts.get(id)+" distinct log file(s). Declared metadata only; not verified load or use.");
                    if(links.size()>=16)return links;
                }
            }
        }
        return links;
    }
    public static String report(List<Scanner.Result> results){
        List<FamilyEvidence> evidence=analyze(results);
        int configFiles=0,genericModuleFiles=0,weakLogFiles=0;
        Set<Integer> configCategories=new TreeSet<>(),archiveCategories=new TreeSet<>();
        for(int i=0;i<Math.min(MAX_RESULTS,results.size());i++){
            Scanner.Result r=results.get(i);if(r==null||r.invalid)continue;
            if("TEXT CONFIG".equals(r.format)){
                Scanner.Finding f=r.findings.get("Possible cheat-related config setting");
                if(f!=null){configFiles++;for(String sample:f.evidence){Matcher m=CONFIG_KEY.matcher(sample);if(m.find()){Integer category=CONFIG_MODULES.get(m.group(1));if(category!=null)configCategories.add(category);}}}
            }
            if("JAR / ZIP".equals(r.format)){
                boolean has=false;for(int k=0;k<Rules.CATEGORIES.length;k++)if(r.findings.containsKey(Rules.CATEGORIES[k])){has=true;archiveCategories.add(k);}
                if(has)genericModuleFiles++;
            }
            if(r.format.contains("LOG"))for(LogTimeline.Event e:r.timeline.events())if(e.kind==LogTimeline.Kind.CLIENT_TRACE){weakLogFiles++;break;}
        }
        List<String> reviewLinks=reviewArchiveLinks(results);
        if(evidence.isEmpty()&&configFiles==0&&genericModuleFiles==0&&weakLogFiles==0&&reviewLinks.isEmpty())return "";
        StringBuilder b=new StringBuilder("Cross-source observations (review only)\n");
        for(FamilyEvidence f:evidence){
            b.append(f.family).append(" — ").append(tierLabel(f.tier)).append('\n');
            for(Source s:f.sources)b.append("  • ").append(s.name().replace('_',' ').toLowerCase(Locale.ROOT)).append('\n');
            if(f.corroborated)b.append("  Archive and log source types corroborate the reported family identity only; not the same binary or actual use.\n");
        }
        for(String link:reviewLinks)b.append(link).append('\n');
        if(configFiles>0)b.append("Config files with explicit enabled settings: ").append(configFiles).append(" (not attributed to a client family).\n");
        if(genericModuleFiles>0)b.append("Archive files with generic module indicators: ").append(genericModuleFiles).append(" (not attributed by module name alone).\n");
        if(weakLogFiles>0)b.append("Log files with client-name mentions: ").append(weakLogFiles).append(" (name mentions alone do not corroborate a family).\n");
        configCategories.retainAll(archiveCategories);
        if(!configCategories.isEmpty()){
            b.append("Shared generic categories in selected archive and config files (not linked to the same mod or family):\n");
            for(int i:configCategories)b.append("  • ").append(Rules.CATEGORIES[i]).append('\n');
        }
        if(results.size()>MAX_RESULTS)b.append("Additional files omitted.\n");
        return b.append("Exact reference bytes establish presence in the selected artifact, not player activity. Declared IDs, reported load/discovery/failure and config settings are not authenticated. Never use these observations alone as grounds for a ban.\n").toString();
    }
}
