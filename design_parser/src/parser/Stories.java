package parser;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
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
  private static final String rejected= "Rejected because";
  private static final Pattern during= Pattern.compile("[A-Z] +during(?![\\p{L}\\p{Nd}_]).*");
  static boolean isEnglish(Kind kind, String line){ return kind != Kind.Grammar && (line.startsWith(rejected) || during.matcher(line).matches()); }
  private static boolean isDuring(Line line){ return during.matcher(line.code().text()).matches(); }
  private static List<String> keywords(Kind kind){
    var sugar= kind == Kind.Define ? "action propagate" : "action require";
    return Stream.of("fact", "invariant fact", "action", "during:", "after", "require", sugar).filter(k -> kind != Kind.Terminology || !k.equals(sugar)).toList();
  }
  private static final Pattern keywordStart= Pattern.compile("(invariant +fact|fact|action +require|action +propagate|action|after|require)(?![\\p{L}\\p{Nd}_]).*");
  Story story(Block b, Collector errors){
    var head= errors.each(b, List.of(b.name()), n -> Conditions.checkedText(lexer.of(n))).stream().findFirst().orElse(List.of());
    var rejectedLines= b.lines().stream().takeWhile(l -> l.code().text().startsWith(rejected)).toList();
    rejectedLines.forEach(l -> checkRejected(b.kind(), l.code()));
    var lines= b.lines().subList(rejectedLines.size(), b.lines().size());
    lines.stream().filter(Stories::isDuring).forEach(l -> errors.attempt(b, () -> checkDuring(l.code())));
    var starts= IntStream.range(0, lines.size()).filter(i -> i == 0 || !isDuring(lines.get(i))).boxed().toList();
    var steps= errors.each(b, starts, i -> step(b.kind(), head, lines.get(i), lines.stream().skip(i + 1).takeWhile(Stories::isDuring).toList()));
    return new Story(b, head, rejectedLines, steps);
  }
  static void check(Story s){
    var steps= s.steps();
    if (steps.isEmpty()){ throw Err.noSteps(s.block().lines().getLast().code()); }
    steps.forEach(p -> p.during().forEach(l -> checkAction(p, l.code())));
    Sequences.lines(steps.stream().map(p -> new Sequences.Row(p.line().code(), ""+p.stage(), p.keyword(), p.tokens())).toList());
    checkStages(steps.stream().filter(p -> !p.tokens().isEmpty()).toList());
  }
  private static void checkRejected(Kind kind, Slice line){
    if (kind != Kind.AimStory){ throw Err.rejectedOutsideAim(line, kind); }
    if (!line.text().matches(rejected+"(?! *: ).*: .*")){ throw Err.badRejected(line); }
  }
  private static void checkDuring(Slice line){
    var rest= line.sub(1).strip();
    if (!rest.text().startsWith("during:")){ throw Err.duringWithoutColon(line, rest.sub(0, 6)); }
    if (rest.text().equals("during:")){ throw Err.emptyStep(rest); }
  }
  private static void checkAction(Step step, Slice during){
    if (!group(step.keyword()).equals("action") || during.text().charAt(0) != step.stage()){ throw Err.duringWithoutAction(during); }
  }
  private Step step(Kind kind, List<Token> head, Line line, List<Line> during){
    var code= line.code();
    if (isDuring(line)){ throw Err.duringWithoutAction(code); }
    if (code.text().startsWith(rejected)){ throw Err.rejectedAfterSteps(code); }
    if (!code.text().matches("[A-Z] .*")){ throw Err.noStage(code); }
    var stage= code.text().charAt(0);
    var rest= code.sub(1).strip();
    if (rest.text().equals("..")){ return new Step(line, stage, "..", Optional.empty(), List.of(), new Cond.Dots(), during); }
    var match= keywordStart.matcher(rest.text());
    if (!match.matches()){ throw Err.unknownKeyword(code, rest, keywords(kind)); }
    var at= rest.sub(0, match.end(1));
    var keyword= at.text().replaceAll(" +", " ");
    if (!keywords(kind).contains(keyword)){ throw Err.keywordOnlyIn(at, keyword.equals("action propagate") ? "a \"Define\" section" : "\"Story\", \"Aim Story\" and \"Accept Story\" sections"); }
    var after= rest.sub(at.size());
    var all= lexer.of(after);
    var hasError= keyword.equals("action propagate") && after.text().startsWith("[");
    var close= hasError ? Brackets.end(all, 0) : -1;
    if (hasError && close == -1){ throw Err.unclosedPropagate(after.sub(0, 1)); }
    if (close == 1){ throw Err.emptyText(after.sub(0, 2)); }
    var error= hasError ? Optional.of(Conditions.checkedText(all.subList(1, close))) : Optional.<List<Token>>empty();
    var tokens= all.subList(close + 1, all.size());
    if (tokens.isEmpty()){ throw Err.emptyStep(at); }
    var condition= group(keyword).equals("action") ? Conditions.text(tokens) : Conditions.condition(tokens);
    Sequences.check(tokens);
    var returns= has(tokens, "returns");
    if (keyword.equals("action propagate") && !(returns && (head.isEmpty() || has(head, "returns")))){ throw Err.propagateWithoutReturns(at, tokens, head, returns, has(head, "returns")); }
    if (keyword.equals("action require") && !returns && !has(tokens, "throws")){ throw Err.requireWithoutOutcome(at, tokens); }
    return new Step(line, stage, keyword, error, tokens, condition, during);
  }
  private static boolean has(List<Token> ts, String outcome){ return Brackets.outside(ts, outcome).isPresent(); }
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
