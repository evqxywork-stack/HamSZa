package dev.modguard;
import java.util.*;
/** Evidence-oriented, non-probabilistic result presentation shared with UI. */
final class ResultPresentation {
    enum Level { REFERENCE, FAMILY, REVIEW, PARTIAL, NO_INDICATORS, UNREADABLE }
    static Level level(Scanner.Result r){
        if(r.invalid)return Level.UNREADABLE;
        for(Scanner.Finding f:r.findings.values()){
            String k=f.label.toLowerCase(Locale.ROOT);
            if(f.strength>=3&&(k.endsWith("— reference sample match")||k.endsWith("— published build match")||k.startsWith("signed pack match:")))return Level.REFERENCE;
        }
        if(r.strong())return Level.FAMILY;
        if(r.review())return Level.REVIEW;
        if(r.incomplete)return Level.PARTIAL;
        return Level.NO_INDICATORS;
    }
    static String label(Level l){
        switch(l){
            case REFERENCE:return "Known artifact match";
            case FAMILY:return "Strong family indicators";
            case REVIEW:return "Needs review";
            case PARTIAL:return "Incomplete analysis";
            case UNREADABLE:return "Unreadable file";
            default:return "No indicators found";
        }
    }
    static String explanation(Level l){
        switch(l){
            case REFERENCE:return "Bytes match a known reference (possibly nested). Does not establish use.";
            case FAMILY:return "Recognizable family signatures, not necessarily an exact file match.";
            case REVIEW:return "One or more indicators need manual review. Legitimate files may match.";
            case PARTIAL:return "Some content could not be inspected.";
            case UNREADABLE:return "This input could not be analyzed.";
            default:return "No recorded indicators in inspected content. Not a safety guarantee.";
        }
    }
    static boolean visible(Scanner.Result r,int filter){
        Level l=level(r);
        switch(filter){
            case 1:return l==Level.REFERENCE||l==Level.FAMILY;
            case 2:return l==Level.REVIEW;
            case 3:return r.incomplete||r.invalid;
            case 4:return l==Level.NO_INDICATORS;
            default:return true;
        }
    }
    static List<Scanner.Result> prioritized(List<Scanner.Result> all){
        List<Scanner.Result> sorted=new ArrayList<>(all);
        sorted.sort(Comparator.comparingInt((Scanner.Result r)->level(r).ordinal())
            .thenComparingInt(r->-r.findings.values().stream().mapToInt(f->f.strength).max().orElse(0))
            .thenComparingInt(r->ScanOrder.priority(r.name)));
        return sorted;
    }
    static int[] totals(List<Scanner.Result> all){
        int[] n=new int[5];
        for(Scanner.Result r:all){Level l=level(r);if(l==Level.REFERENCE)n[0]++;else if(l==Level.FAMILY)n[1]++;else if(l==Level.REVIEW)n[2]++;else if(l==Level.NO_INDICATORS)n[3]++;if(r.incomplete||r.invalid)n[4]++;}
        return n;
    }
}
