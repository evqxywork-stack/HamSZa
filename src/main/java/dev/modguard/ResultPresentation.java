package dev.modguard;
import java.util.*;
/** Evidence-oriented, non-probabilistic result presentation shared with UI. */
final class ResultPresentation {
    enum Level { REFERENCE, FAMILY, REVIEW, PARTIAL, NO_INDICATORS, UNREADABLE }
    /** Strength of the recorded evidence only, deliberately independent of inspection coverage. */
    enum Confidence {
        EXACT_REFERENCE_ARTIFACT("Exact reference artifact"),
        STRONG_IDENTITY_EVIDENCE("Strong identity evidence"),
        CONTEXTUAL_REVIEW("Contextual review"),
        LIMITED_SIGNAL("Limited signal"),
        NO_RECORDED_EVIDENCE("No recorded evidence"),
        UNAVAILABLE("Unavailable");
        final String label;
        Confidence(String label){this.label=label;}
    }
    static boolean isLog(Scanner.Result r){return r!=null&&r.format!=null&&r.format.contains("LOG");}
    static boolean isReference(Scanner.Finding finding){
        String k=finding.label.toLowerCase(Locale.ROOT);
        return finding.strength>=3&&(k.endsWith("— reference sample match")||k.endsWith("— published build match")||k.startsWith("signed pack match:"));
    }
    static Confidence confidence(Scanner.Result r){
        if(r==null||r.invalid)return Confidence.UNAVAILABLE;
        int strength=0;
        for(Scanner.Finding f:r.findings.values()){
            if(f==null)continue;
            if(!isLog(r)&&isReference(f))return Confidence.EXACT_REFERENCE_ARTIFACT;
            strength=Math.max(strength,f.strength);
        }
        if(strength>=3&&!isLog(r))return Confidence.STRONG_IDENTITY_EVIDENCE;
        if(strength>=2)return Confidence.CONTEXTUAL_REVIEW;
        if(strength>=1)return Confidence.LIMITED_SIGNAL;
        return Confidence.NO_RECORDED_EVIDENCE;
    }
    static String confidenceLabel(Scanner.Result r){return confidence(r).label;}
    static String coverageLabel(Scanner.Result r){
        if(r==null||r.invalid)return "Unreadable / invalid";
        if(r.incomplete)return "Partial coverage";
        return "No recorded coverage gaps";
    }
    static String confidenceExplanation(Confidence c){
        switch(c){
            case EXACT_REFERENCE_ARTIFACT:return "Exact reference bytes were observed; this does not establish use.";
            case STRONG_IDENTITY_EVIDENCE:return "Strong identity indicators, not an exact artifact match or proof of use.";
            case CONTEXTUAL_REVIEW:return "Contextual rule evidence merits review; legitimate behavior may match.";
            case LIMITED_SIGNAL:return "A limited indicator needs independent corroboration.";
            case UNAVAILABLE:return "No reliable evidence assessment for invalid input.";
            default:return "No positive indicators were recorded in inspected content. Not a safety guarantee.";
        }
    }
    static Level level(Scanner.Result r){
        Confidence c=confidence(r);
        switch(c){
            case EXACT_REFERENCE_ARTIFACT:return Level.REFERENCE;
            case STRONG_IDENTITY_EVIDENCE:return Level.FAMILY;
            case CONTEXTUAL_REVIEW:case LIMITED_SIGNAL:return Level.REVIEW;
            case UNAVAILABLE:return Level.UNREADABLE;
            default:return r.incomplete?Level.PARTIAL:Level.NO_INDICATORS;
        }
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
        sorted.removeAll(Collections.singleton(null));
        sorted.sort(Comparator.comparingInt((Scanner.Result r)->level(r).ordinal())
            .thenComparingInt(r->-r.findings.values().stream().mapToInt(f->f.strength).max().orElse(0))
            .thenComparingInt(r->ScanOrder.priority(r.name)));
        return sorted;
    }
    static int[] totals(List<Scanner.Result> all){
        int[] n=new int[5];
        for(Scanner.Result r:all){if(r==null)continue;Level l=level(r);if(l==Level.REFERENCE)n[0]++;else if(l==Level.FAMILY)n[1]++;else if(l==Level.REVIEW)n[2]++;else if(l==Level.NO_INDICATORS)n[3]++;if(r.incomplete||r.invalid)n[4]++;}
        return n;
    }
}
