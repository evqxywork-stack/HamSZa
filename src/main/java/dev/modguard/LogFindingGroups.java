package dev.modguard;

import java.util.*;

/** Groups the same detection rule across scanned log results, without exporting source text or names. */
final class LogFindingGroups {
    static final int EXPORT_GROUP_LIMIT=64;
    static final String LIMITATION="Counts refer to recorded rule occurrences and inspected log file results, not distinct events, sessions, cheats or players. Repetition never raises the evidence tier. Logs can be copied, edited or incomplete.";
    static final class Group {
        final String label;
        int logFiles,reviewFiles,partialFiles,highestStrength;
        long occurrences;
        Group(String label){this.label=label;}
        void add(Scanner.Finding f,Scanner.Result r){
            logFiles++;
            if(f.strength>0)reviewFiles++;
            if(r.incomplete)partialFiles++;
            highestStrength=Math.max(highestStrength,f.strength);
            occurrences+=Math.max(0,f.count);
        }
        String tier(){
            // A log statement cannot independently establish binary identity.
            if(highestStrength>=2)return ResultPresentation.Confidence.CONTEXTUAL_REVIEW.name();
            if(highestStrength>=1)return ResultPresentation.Confidence.LIMITED_SIGNAL.name();
            return "INFORMATIONAL";
        }
    }
    static final class Summary {
        final List<Group> groups;
        final int logFiles,reviewFiles,partialFiles,invalidFiles,reviewGroups;
        Summary(List<Group> groups,int logFiles,int reviewFiles,int partialFiles,int invalidFiles){
            this.groups=Collections.unmodifiableList(groups);
            this.logFiles=logFiles;this.reviewFiles=reviewFiles;this.partialFiles=partialFiles;this.invalidFiles=invalidFiles;
            int n=0;for(Group g:groups)if(g.reviewFiles>0)n++;reviewGroups=n;
        }
        int groupCount(){return groups.size();}
        List<Group> exported(){return groups.subList(0,Math.min(groups.size(),EXPORT_GROUP_LIMIT));}
    }
    static Summary summarize(List<Scanner.Result> results){
        Map<String,Group> found=new LinkedHashMap<>();
        int logFiles=0,reviewFiles=0,partialFiles=0,invalidFiles=0;
        for(Scanner.Result r:results){
            if(!ResultPresentation.isLog(r))continue;
            logFiles++;
            if(r.invalid){invalidFiles++;continue;}
            if(r.incomplete)partialFiles++;
            boolean review=false;
            Set<String> seen=new HashSet<>();
            for(Scanner.Finding f:r.findings.values()){
                if(f==null||!seen.add(f.label))continue;
                found.computeIfAbsent(f.label,Group::new).add(f,r);
                if(f.strength>0)review=true;
            }
            if(review)reviewFiles++;
        }
        List<Group> groups=new ArrayList<>(found.values());
        groups.sort(Comparator.comparingInt((Group g)->-g.highestStrength)
                .thenComparingInt(g->-g.reviewFiles).thenComparing(g->g.label));
        return new Summary(groups,logFiles,reviewFiles,partialFiles,invalidFiles);
    }
    static String overview(List<Scanner.Result> results){
        Summary s=summarize(results);
        if(s.logFiles==0)return "No log files inspected.";
        return s.reviewGroups+" review rule type(s) in "+s.reviewFiles+" of "+s.logFiles+
                " log file result(s). Repeated warnings are grouped, not separate cheats.";
    }
    static String report(List<Scanner.Result> results){
        Summary s=summarize(results);
        if(s.logFiles==0)return "No log files inspected.";
        StringBuilder b=new StringBuilder("Grouped log findings\n").append(s.reviewGroups)
            .append(" review rule type(s) in ").append(s.reviewFiles).append(" of ").append(s.logFiles)
            .append(" log file result(s); ").append(s.partialFiles).append(" partial, ").append(s.invalidFiles).append(" invalid.\n");
        for(Group g:s.exported())b.append("  • ").append(Scanner.clean(g.label,150)).append(" — ").append(g.tier().replace('_',' ').toLowerCase(Locale.ROOT))
            .append("; ").append(g.occurrences).append(" recorded occurrence(s), ").append(g.logFiles)
            .append(" log file result(s), ").append(g.reviewFiles).append(" with review evidence, ").append(g.partialFiles).append(" partial.\n");
        if(s.groupCount()>EXPORT_GROUP_LIMIT)b.append("Additional rule groups omitted: ").append(s.groupCount()-EXPORT_GROUP_LIMIT).append(".\n");
        return b.append(LIMITATION).toString();
    }
}
