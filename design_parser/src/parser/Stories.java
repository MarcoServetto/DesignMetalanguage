package parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import message.Err;
import message.Slice;
import model.Block;
import model.Cond;
import model.Kind;
import model.Line;
import model.Section.Step;
import model.Section.Story;
import model.Token;

record Stories(Lexer lexer){
  static final String rejected= "Rejected because";
  static final List<String> keywords= List.of("invariant fact", "fact", "action require", "action propagate", "action", "after", "require");
  Story story(Block b){
    var head= b.kind().isStory() ? List.<Token>of() : lexer.of(b.content());
    if (!b.kind().isStory()){ Conditions.text(head, b.content()); Sequences.of(head); }
    var rejectedLines= b.lines().stream().map(Line::code).takeWhile(l -> l.text().startsWith(rejected)).toList();
    rejectedLines.forEach(l -> checkRejected(b, l));
    var steps= new ArrayList<Step>();
    b.lines().stream().skip(rejectedLines.size()).forEach(l -> add(b, head, steps, l));
    if (steps.isEmpty()){ throw Err.noSteps(b.lines().getLast().code()); }
    if (steps.getLast().condition() instanceof Cond.Dots){ throw Err.dotsNeedNeighbours(steps.getLast().line().code()); }
    return new Story(b, head, rejectedLines, List.copyOf(steps));
  }
  private static void checkRejected(Block b, Slice line){
    if (b.kind() != Kind.AimStory){ throw Err.rejectedOutsideAim(line, b.kind()); }
    var rest= line.text().substring(rejected.length());
    var colon= rest.indexOf(": ");
    if (colon == -1 || rest.substring(0, colon).isBlank() || rest.substring(colon + 2).isBlank()){ throw Err.badRejected(line); }
  }
  private void add(Block b, List<Token> head, ArrayList<Step> steps, Line line){
    var step= step(b, head, line);
    checkStage(steps, step);
    if (steps.size() > 1 && steps.getLast().condition() instanceof Cond.Dots){ checkTemplate(steps.get(steps.size() - 2), steps.getLast(), step); }
    steps.add(step);
  }
  private static void checkTemplate(Step before, Step dots, Step after){
    if (!before.keyword().equals(after.keyword())){ throw Err.dotsNeedNeighbours(dots.line().code()); }
    Premises.checkTemplate(before.tokens(), after.tokens(), dots.line().code());
  }
  private Step step(Block b, List<Token> head, Line line){
    var code= line.code();
    if (code.text().startsWith(rejected)){ throw Err.rejectedAfterSteps(code); }
    if (!code.text().matches("[A-Z]( .*)?")){ throw Err.noStage(code, keywords); }
    var stage= code.text().charAt(0);
    var rest= code.sub(1).strip();
    if (rest.text().equals("..")){ return new Step(line, stage, "..", Optional.empty(), List.of(), new Cond.Dots()); }
    var keyword= keywords.stream().filter(k -> startsWith(rest.text(), k)).findFirst().orElseThrow(() -> Err.unknownKeyword(code, rest, keywords));
    var at= rest.sub(0, keyword.length());
    var after= rest.sub(keyword.length());
    if (keyword.equals("action propagate") && b.kind() != Kind.Define){ throw Err.keywordOnlyIn(at, "a \"Define\" section"); }
    if (keyword.equals("action require") && !b.kind().isStory()){ throw Err.keywordOnlyIn(at, "\"Story\", \"Aim Story\" and \"Accept Story\" sections"); }
    var close= after.text().startsWith("[") ? after.text().indexOf(']') : -1;
    if (after.text().startsWith("[") && close == -1){ throw Err.unclosedPropagate(after.sub(0, 1)); }
    var error= close == -1 ? Optional.<List<Token>>empty() : Optional.of(plain(after.sub(1, close), after.sub(0, close + 1)));
    var text= after.sub(close + 1).strip();
    if (text.isEmpty()){ throw Err.emptyStep(at); }
    var tokens= lexer.of(text);
    var condition= keyword.startsWith("action") ? Conditions.text(tokens, text) : Conditions.condition(tokens, text);
    Sequences.of(tokens);
    if (keyword.equals("action propagate")){ checkOutcome(at, tokens, List.of("returns")); checkPropagateHead(at, head); }
    if (keyword.equals("action require")){ checkOutcome(at, tokens, List.of("returns", "throws")); }
    return new Step(line, stage, keyword, error, tokens, condition);
  }
  private static boolean startsWith(String line, String keyword){
    var rest= line.startsWith(keyword) ? line.substring(keyword.length()) : "-";
    return rest.isEmpty() || rest.startsWith(" ") || (keyword.equals("action propagate") && rest.startsWith("["));
  }
  private List<Token> plain(Slice text, Slice near){
    var res= lexer.of(text);
    Conditions.text(res, near);
    return res;
  }
  private static void checkOutcome(Slice keyword, List<Token> tokens, List<String> outcomes){
    if (tokens.stream().noneMatch(t -> outcomes.contains(t.text()))){ throw Err.noOutcome(keyword, tokens, outcomes); }
  }
  private static void checkPropagateHead(Slice keyword, List<Token> head){
    if (head.stream().noneMatch(t -> t.is("returns"))){ throw Err.propagateHead(keyword, head); }
  }
  private static String group(Step s){
    return s.keyword().endsWith("fact") ? "fact" : s.keyword().startsWith("action") ? "action" : s.keyword();
  }
  private static void checkStage(List<Step> steps, Step step){
    var at= step.line().code();
    if (steps.isEmpty()){
      if (step.stage() != 'A'){ throw Err.firstStage(at); }
      if (step.keyword().equals("after")){ throw Err.afterWithoutAction(at); }
      if (step.keyword().equals("..")){ throw Err.dotsNeedNeighbours(at); }
      return;
    }
    var last= steps.getLast();
    var same= step.stage() == last.stage();
    var dots= last.keyword().equals("..") || step.keyword().equals("..");
    if (dots && (!same || last.keyword().equals(step.keyword()))){ throw Err.dotsNeedNeighbours(last.keyword().equals("..") ? last.line().code() : at); }
    if (dots){ return; }
    if (same && !group(last).equals(group(step))){ throw Err.mixedStage(at, last, step); }
    if (same && group(step).equals("action")){ throw Err.twoActions(at); }
    if (same){ return; }
    if (step.stage() != last.stage() + 1){ throw Err.badStage(at, last.stage()); }
    if (group(last).equals(group(step)) && !group(step).equals("action")){ throw Err.sameStateTwice(at, last, step); }
    if (step.keyword().equals("after") && !group(last).equals("action")){ throw Err.afterWithoutAction(at); }
  }
}
