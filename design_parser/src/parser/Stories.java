package parser;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import message.DesignErrors.Collector;
import message.Err;
import model.Block;
import model.Cond;
import model.Kind;
import model.Line;
import model.Section.Step;
import model.Section.Story;
import model.Slice;
import model.Token;

record Stories(Lexer lexer){
  static final String rejected= "Rejected because";
  private static List<String> keywords(Kind kind){
    var isStory= kind.content == Kind.Content.None;
    var sugar= isStory ? List.of("action require") : kind == Kind.Define ? List.of("action propagate") : List.<String>of();
    return Stream.concat(Stream.of("fact", "invariant fact", "action", "after", "require"), sugar.stream()).toList();
  }
  private static final Pattern keywordStart= Pattern.compile("(invariant +fact|fact|action +require|action +propagate|action|after|require)(?![^ \\[]).*");
  Story story(Block b, Collector errors){
    var head= Conditions.checkedText(lexer.of(b.name()));
    var rejectedLines= b.lines().stream().takeWhile(l -> l.code().text().startsWith(rejected)).toList();
    rejectedLines.forEach(l -> checkRejected(b.kind(), l.code()));
    var steps= errors.each(b, b.lines().subList(rejectedLines.size(), b.lines().size()), l -> step(b.kind(), head, l));
    return new Story(b, head, rejectedLines, steps);
  }
  static void check(Story s){
    var steps= s.steps();
    if (steps.isEmpty()){ throw Err.noSteps(s.block().lines().getLast().code()); }
    Sequences.lines(steps.stream().map(p -> new Sequences.Row(p.line().code(), ""+p.stage(), p.keyword(), p.tokens())).toList());
    checkStages(steps.stream().filter(p -> !p.tokens().isEmpty()).toList());
  }
  private static void checkRejected(Kind kind, Slice line){
    if (kind != Kind.AimStory){ throw Err.rejectedOutsideAim(line, kind); }
    if (!line.text().matches(rejected+"(?! *: ).*: .*")){ throw Err.badRejected(line); }
  }
  private Step step(Kind kind, List<Token> head, Line line){
    var code= line.code();
    if (code.text().startsWith(rejected)){ throw Err.rejectedAfterSteps(code); }
    if (!code.text().matches("[A-Z] .*")){ throw Err.noStage(code); }
    var stage= code.text().charAt(0);
    var rest= code.sub(1).strip();
    if (rest.text().equals("..")){ return new Step(line, stage, "..", Optional.empty(), List.of(), new Cond.Dots()); }
    var match= keywordStart.matcher(rest.text());
    if (!match.matches()){ throw Err.unknownKeyword(code, rest, keywords(kind)); }
    var at= rest.sub(0, match.end(1));
    var keyword= at.text().replaceAll(" +", " ");
    if (keyword.equals("action propagate") && kind != Kind.Define){ throw Err.keywordOnlyIn(at, "a \"Define\" section"); }
    if (keyword.equals("action require") && !head.isEmpty()){ throw Err.keywordOnlyIn(at, "\"Story\", \"Aim Story\" and \"Accept Story\" sections"); }
    var after= rest.sub(at.size()).strip();
    var all= lexer.of(after);
    var hasError= keyword.equals("action propagate") && after.text().startsWith("[");
    var close= hasError ? Brackets.end(all, 0) : -1;
    if (hasError && close == -1){ throw Err.unclosedPropagate(after.sub(0, 1)); }
    if (close == 1){ throw Err.emptyText(after.sub(0, 2)); }
    var error= hasError ? Optional.of(Conditions.checkedText(all.subList(1, close))) : Optional.<List<Token>>empty();
    var tokens= all.subList(close + 1, all.size());
    if (tokens.isEmpty()){ throw Err.emptyStep(at); }
    Brackets.checkSeparators(tokens);
    var condition= group(keyword).equals("action") ? Conditions.text(tokens) : Conditions.condition(tokens);
    Sequences.of(tokens);
    if (keyword.equals("action propagate")){
      checkOutcome(at, tokens, List.of("returns"));
      if (head.stream().noneMatch(t -> t.is("returns"))){ throw Err.propagateHead(at, head); }
    }
    if (keyword.equals("action require")){ checkOutcome(at, tokens, List.of("returns", "throws")); }
    return new Step(line, stage, keyword, error, tokens, condition);
  }
  private static void checkOutcome(Slice keyword, List<Token> tokens, List<String> outcomes){
    if (tokens.stream().noneMatch(t -> outcomes.contains(t.text()))){ throw Err.noOutcome(keyword, tokens, outcomes); }
  }
  private static String group(String keyword){
    return keyword.endsWith("fact") ? "fact" : keyword.startsWith("action") ? "action" : keyword;
  }
  private static void checkStages(List<Step> steps){
    var at= steps.getFirst().line().code();
    if (steps.getFirst().stage() != 'A'){ throw Err.firstStage(at); }
    if (steps.getFirst().keyword().equals("after")){ throw Err.afterWithoutAction(at); }
    for (int i= 1; i < steps.size(); i += 1){ checkStage(steps.get(i - 1), steps.get(i)); }
  }
  private static void checkStage(Step last, Step step){
    var at= step.line().code();
    var group= group(step.keyword());
    var sameGroup= group.equals(group(last.keyword()));
    var sameStage= step.stage() == last.stage();
    if (sameStage && !sameGroup){ throw Err.mixedStage(at, last, step); }
    if (sameStage && group.equals("action")){ throw Err.twoActions(at); }
    if (sameStage){ return; }
    if (step.stage() != last.stage() + 1){ throw Err.badStage(at, last.stage()); }
    if (sameGroup && !group.equals("action")){ throw Err.sameStateTwice(at, last, step); }
    if (group.equals("after") && !group(last.keyword()).equals("action")){ throw Err.afterWithoutAction(at); }
  }
}
