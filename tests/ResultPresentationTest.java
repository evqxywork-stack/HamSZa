package dev.modguard;
import java.util.*;
public final class ResultPresentationTest {
 static int count;static void check(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++count)+": "+m);}
 static Scanner.Result r(String name){return new Scanner.Result(name);}
 public static void main(String[] args){
  Scanner.Result exact=r("exact.jar");exact.finding("Orchard — reference sample match",3,"sample");exact.incomplete=true;
  Scanner.Result family=r("other.jar");family.finding("Orchard",3,"namespace");
  Scanner.Result weak=r("config.json");weak.finding("Possible cheat-related config setting",1,"setting");
  Scanner.Result clean=r("normal.jar");Scanner.Result partial=r("opaque.jar");partial.incomplete=true;
  Scanner.Result invalid=r("bad.jar");invalid.invalid=true;invalid.finding("Signed pack match: test",3,"sample");
  check(ResultPresentation.level(exact)==ResultPresentation.Level.REFERENCE&&ResultPresentation.visible(exact,3),"reference and incomplete coverage coexist");
  check(ResultPresentation.level(family)==ResultPresentation.Level.FAMILY,"family not confused with artifact match");
  check(ResultPresentation.level(weak)==ResultPresentation.Level.REVIEW,"weak trace not exact match");
  check(ResultPresentation.level(invalid)==ResultPresentation.Level.UNREADABLE,"invalid takes precedence");
  check(!ResultPresentation.visible(partial,4)&&ResultPresentation.visible(clean,4),"partial never shown as no indicators");
  int[] n=ResultPresentation.totals(Arrays.asList(exact,family,weak,partial,clean,invalid));
  check(Arrays.equals(n,new int[]{1,1,1,1,3}),"totals distinct evidence and independent incomplete count");
  check(ResultPresentation.explanation(ResultPresentation.Level.REFERENCE).contains("Does not establish use")&&ResultPresentation.explanation(ResultPresentation.Level.NO_INDICATORS).contains("Not a safety guarantee"),"explicit interpretation");
  Scanner.Result contextual=r("many.jar");contextual.finding("Multiple review signals",2,"sample");
  check(ResultPresentation.confidence(contextual)==ResultPresentation.Confidence.CONTEXTUAL_REVIEW,"combined indicators contextual rather than strong identity");
  for(int i=0;i<100;i++)weak.finding("Possible cheat-related config setting",1,"setting");
  check(ResultPresentation.confidence(weak)==ResultPresentation.Confidence.LIMITED_SIGNAL,"repeated findings never raise confidence tier");
  check(ResultPresentation.confidence(exact)==ResultPresentation.Confidence.EXACT_REFERENCE_ARTIFACT
      &&ResultPresentation.coverageLabel(exact).equals("Partial coverage"),"exact artifact evidence separate from coverage");
  check(ResultPresentation.confidence(partial)==ResultPresentation.Confidence.NO_RECORDED_EVIDENCE
      &&ResultPresentation.coverageLabel(partial).equals("Partial coverage"),"no evidence does not imply complete inspection");
  check(ResultPresentation.confidence(invalid)==ResultPresentation.Confidence.UNAVAILABLE,"invalid input cannot supply reliable tier");
  Scanner.Result log=r("repeated.log");log.format="TEXT LOG";log.finding("Orchard — reference sample match",3,"untrusted simulation");
  check(ResultPresentation.confidence(log)==ResultPresentation.Confidence.CONTEXTUAL_REVIEW,"log cannot be an exact artifact proof");
  System.out.println("ResultPresentationTest: "+count+" checks passed");
 }
}
