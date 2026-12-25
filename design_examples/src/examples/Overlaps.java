package examples;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import forms.CheckForms;
import model.Cond;
import model.Design;
import model.Kind;
import model.Section;
import model.Section.*;
import model.Source;
import model.Table.Role;
import model.Token;
import parser.Brackets;
import parser.Lexer;
import parser.Parser;
import printer.Printer;

///Writes a Story for each two cases of a Define: its facts are the facts of both, so an example is a call where both cases apply.
///Nothing is known about the texts of the Modules, but the same text has the same result in the same state.
final class Overlaps{
  ///The two cases can be the same one, with two different choices for its metavariables. Then the second choice has more apostrophes.
  ///With no more apostrophes it is only one case, alone.
  record Overlap(Story first, Story second, int shift){}
  ///The state is the number of the actions before the line.
  private record Line(int state, boolean isAction, boolean isText, boolean isFormal, List<Token> tokens){
    Line with(List<Token> tokens){ return new Line(state, isAction, isText, isFormal, tokens); }
  }
  private record Result(List<Token> call, String kind, List<Token> value){}
  private final Design design;
  private final Printer printer;
  private final Set<String> imperative;
  private final List<List<Token>> todos;
  ///Some Stories for each overlap, from the best one.
  private final Map<Overlap,List<String>> stories= new LinkedHashMap<>();
  private final Map<Overlap,Section> found= new LinkedHashMap<>();
  ///The design with the new Stories.
  final Design joined;
  Overlaps(Design design){
    this.design = design;
    printer = new Printer(new Lexer(design.table()));
    var all= Stream.concat(Stream.of(design.preface()), design.files().stream()).flatMap(f -> f.sections().stream()).toList();
    imperative = Stream.concat(design.table().with(Role.Module).stream(), all.stream().flatMap(s -> s instanceof Todo t ? characters(call(t.text())) : s instanceof Story t ? characters(call(t.head())) : Stream.of()).filter(design.table().names()::containsKey)).collect(Collectors.toSet());
    all.stream().flatMap(s -> s instanceof Signature g ? characters(g.text()) : s instanceof Grammar g ? g.rules().stream().flatMap(r -> r instanceof Productions p ? characters(p.tokens()) : ((Naming)r).names().stream().map(n -> n.text())) : Stream.of()).forEach(imperative::remove);
    todos = all.stream().<List<Token>>mapMulti((s, out) -> { if (s instanceof Todo t){ out.accept(t.text()); } }).toList();
    var cases= design.files().stream().flatMap(f -> f.sections().stream()).<Story>flatMap(s -> s instanceof Story t && t.block().kind() == Kind.Define ? Stream.of(t) : Stream.of()).toList();
    cases.forEach(c -> stories.put(new Overlap(c, c, 0), List.of(story(facts(lines(c))))));
    IntStream.range(0, cases.size()).forEach(i -> cases.subList(i, cases.size()).stream().filter(c -> canBeSame(c.head(), cases.get(i).head())).forEach(c -> join(cases.get(i), c)));
    var written= stories.values().stream().flatMap(List::stream).distinct().toList();
    var sections= last(with(written));
    var isCorrect= Set.copyOf(CheckForms.correct(design, sections));
    var correct= IntStream.range(0, written.size()).filter(i -> isCorrect.contains(sections.get(i))).mapToObj(written::get).toList();
    var chosen= new LinkedHashMap<Overlap,String>();
    stories.forEach((o, ss) -> ss.stream().filter(correct::contains).findFirst().ifPresent(s -> chosen.put(o, s)));
    joined = with(List.copyOf(chosen.values()));
    var overlaps= List.copyOf(chosen.keySet());
    IntStream.range(0, overlaps.size()).forEach(i -> found.put(overlaps.get(i), last(joined).get(i)));
  }
  Optional<Overlap> of(Section s){ return found.entrySet().stream().filter(e -> e.getValue().equals(s)).map(Map.Entry::getKey).findFirst(); }
  ///The Story of one case, if its facts can hold.
  Optional<Section> alone(Story c){ return Optional.ofNullable(found.get(new Overlap(c, c, 0))); }
  private Design with(List<String> stories){ return Parser.of(Stream.concat(design.files().stream().map(Design.File::source), Stream.of(Source.of("overlaps", String.join("\n\n", stories)))).toList()); }
  private static List<Section> last(Design d){ return d.files().getLast().sections(); }
  private static Stream<String> characters(List<Token> ts){ return ts.stream().filter(t -> t instanceof Token.Char).map(Token::text); }
  ///Two calls of the same operation: the first difference is a metavariable.
  private static boolean canBeSame(List<Token> a, List<Token> b){
    var x= call(a);
    var y= call(b);
    var at= IntStream.range(0, Math.min(x.size(), y.size())).filter(i -> !kind(x.get(i)).equals(kind(y.get(i)))).findFirst();
    return at.isEmpty() ? x.size() == y.size() : !(x.get(at.getAsInt()) instanceof Token.Char && y.get(at.getAsInt()) instanceof Token.Char);
  }
  private String text(List<Token> ts){ return printer.text(ts); }
  private static int split(List<Token> ts){ return Stream.of("returns", "throws").mapToInt(k -> Brackets.outside(ts, k).orElse(ts.size())).min().getAsInt(); }
  private static List<Token> call(List<Token> ts){ return ts.subList(0, split(ts)); }
  private static List<Token> outcome(List<Token> ts){ return ts.subList(split(ts), ts.size()); }
  private static int primes(Stream<List<Token>> ts){ return ts.flatMap(List::stream).mapToInt(t -> t instanceof Token.Meta m ? m.primes() : 0).max().orElse(0); }
  private static boolean usesIndex(Story s){ return s.steps().stream().flatMap(p -> p.tokens().stream()).anyMatch(t -> t instanceof Token.Seq || t instanceof Token.Meta m && !m.index().matches("[0-9]*")); }
  private void join(Story first, Story second){
    if (usesIndex(first) && usesIndex(second)){ return; }
    if (usesIndex(second)){ join(second, first); return; }
    var shift= 1 + primes(first.steps().stream().map(Step::tokens));
    var call= call(first.head());
    var other= call(second.head());
    var names= new LinkedHashMap<String,Token>();
    IntStream.range(0, Math.min(call.size(), other.size())).takeWhile(i -> kind(call.get(i)).equals(kind(other.get(i)))).forEach(i -> names.putIfAbsent(other.get(i).text(), call.get(i)));
    join(new Overlap(first, second, shift), lines(first), lines(second).stream().map(l -> l.with(renamed(l.tokens, names, shift))).toList(), renamed(second.head(), names, shift));
  }
  private void join(Overlap o, List<Line> a, List<Line> b, List<Token> head){
    var equal= new LinkedHashSet<String>();
    var call= text(call(o.first.head()));
    if (!call.equals(text(call(head)))){ equal.add(call+" = "+text(call(head))); }
    for (var x : a){ for (var y : b){
      if (!isSameState(x, y, a, b)){ continue; }
      if (excludes(x, y) || excludes(y, x)){ return; }
      for (var r : results(x)){ for (var q : results(y)){
        if (!text(r.call).equals(text(q.call))){ continue; }
        if (!r.kind.equals(q.kind)){ return; }
        if (text(r.value).equals(text(q.value))){ continue; }
        var at= sameForm(q.value, r.value).filter(i -> ((Token.Meta)q.value.get(i)).primes() >= o.shift);
        if (at.isPresent()){
          var name= Map.of(q.value.get(at.get()).text(), r.value.get(at.get()));
          join(o, a, b.stream().map(l -> l.with(renamed(l.tokens, name, 0))).toList(), renamed(head, name, 0));
          return;
        }
        equal.add(text(r.value)+(r.kind.equals("≡") ? " ≡ " : " = ")+text(q.value));
      } }
    } }
    add(o, a, b, head, equal);
  }
  private void add(Overlap o, List<Line> a, List<Line> b, List<Token> head, Set<String> equal){
    var mine= all(a, o.first.head());
    var other= all(b, head);
    if (mine.equals(other)){ return; }
    var facts= Stream.of(facts(Stream.concat(a.stream(), b.stream()).toList()), equal).flatMap(Collection::stream).toList();
    stories.put(o, List.of(story(Stream.concat(facts.stream(), Stream.of(mine+" ≠ "+other)).toList()), story(facts)));
  }
  private List<String> facts(List<Line> ls){
    var shift= 1 + primes(Stream.concat(ls.stream().map(Line::tokens), todos.stream()));
    var declared= IntStream.range(0, ls.size()).filter(i -> !ls.get(i).isFormal).mapToObj(i -> declared(ls.get(i), (i + 1) * shift)).flatMap(Optional::stream);
    return Stream.concat(ls.stream().filter(Line::isFormal).map(l -> text(l.tokens)), declared).toList();
  }
  ///The actions and the outcome of a case.
  private String all(List<Line> ls, List<Token> head){ return Stream.concat(actions(ls).stream(), Stream.of(text(outcome(head)))).collect(Collectors.joining(" ", "[", "]")); }
  private static String story(List<String> facts){ return "Story:\n"+facts.stream().map(f -> "A fact "+(f.isEmpty() ? ".." : f)+"\n").collect(Collectors.joining()).replace("A fact ..\n", "A ..\n")+(facts.isEmpty() ? "A" : "B")+" require 1 < 0 holds"; }
  private List<Line> lines(Story s){
    var res= new ArrayList<Line>();
    var isAfter= false;
    var state= 0;
    for (var p : s.steps()){
      var isDots= p.keyword().equals("..");
      isAfter = isDots ? isAfter : p.keyword().equals("after") || p.keyword().equals("require");
      if (isAfter || p.tokens().size() == 1 && p.tokens().getFirst().is("$none")){ continue; }
      var isAction= p.keyword().startsWith("action");
      res.add(new Line(state, isAction, p.condition() instanceof Cond.Text, isDots ? res.getLast().isFormal : characters(p.tokens()).noneMatch(imperative::contains), p.tokens()));
      if (isAction){ state += 1; }
    }
    return List.copyOf(res);
  }
  private List<String> actions(List<Line> ls){ return ls.stream().filter(Line::isAction).map(l -> text(call(l.tokens))).toList(); }
  ///The formal lines do not depend on the state. The states are the same after the same actions.
  private boolean isSameState(Line x, Line y, List<Line> a, List<Line> b){
    if (x.isFormal || y.isFormal){ return x.isFormal && y.isFormal; }
    return x.state == y.state && actions(a).stream().limit(x.state).toList().equals(actions(b).stream().limit(x.state).toList());
  }
  ///A result has the form that the Todo of its operation declares.
  private Optional<String> declared(Line l, int shift){
    if (!l.isText || Brackets.outside(l.tokens, "returns").isEmpty()){ return Optional.empty(); }
    var value= value(l.tokens);
    var forms= todos.stream().filter(t -> canBeSame(t, l.tokens) && Brackets.outside(t, "returns").isPresent()).map(Overlaps::value).toList();
    if (forms.size() != 1 || kinds(value).equals(kinds(forms.getFirst()))){ return Optional.empty(); }
    return Optional.of(text(renamed(forms.getFirst(), Map.of(), shift))+" = "+text(value));
  }
  private static List<Token> value(List<Token> ts){ return outcome(ts).subList(1, outcome(ts).size()); }
  private static List<String> kinds(List<Token> ts){ return ts.stream().map(Overlaps::kind).toList(); }
  private static String kind(Token t){ return t instanceof Token.Meta m ? m.nonTerminal() : t.text(); }
  private static List<Token> renamed(List<Token> ts, Map<String,Token> names, int shift){ return ts.stream().map(t -> t instanceof Token.Meta m ? names.getOrDefault(m.text(), new Token.Meta(m.nonTerminal(), m.primes() + shift, m.index(), m.at())) : t).toList(); }
  ///Two texts with the same form and one metavariable are equal only if their metavariables are equal.
  private static Optional<Integer> sameForm(List<Token> a, List<Token> b){
    var at= IntStream.range(0, a.size()).filter(i -> !(a.get(i) instanceof Token.Char)).boxed().toList();
    return kinds(a).equals(kinds(b)) && at.size() == 1 && a.get(at.getFirst()) instanceof Token.Meta ? Optional.of(at.getFirst()) : Optional.empty();
  }
  ///The sides of an equality are the results of each other.
  private static List<Result> results(Line l){
    if (!l.isText){ return List.of(); }
    var ts= l.tokens;
    var kind= Stream.of("returns", "throws", "≡").filter(k -> Brackets.outside(ts, k).isPresent()).findFirst();
    if (kind.isEmpty()){ return List.of(); }
    var at= Brackets.outside(ts, kind.get()).getAsInt();
    var res= new Result(ts.subList(0, at), kind.get(), ts.subList(at + 1, ts.size()));
    var all= kind.get().equals("≡") ? Stream.of(res, new Result(res.value, "≡", res.call)) : Stream.of(res);
    return all.filter(r -> !(r.call.size() == 1 && r.call.getFirst() instanceof Token.Meta)).toList();
  }
  ///The first line is the negation of the second one.
  private boolean excludes(Line not, Line l){
    if (not.isText || !l.isText || not.tokens.size() < 4 || !not.tokens.getFirst().is("not")){ return false; }
    var body= not.tokens.subList(2, not.tokens.size() - 1);
    if (matches(body, l.tokens)){ return true; }
    return body.getFirst().is("hasOutcome") && results(l).stream().anyMatch(r -> !r.kind.equals("≡") && text(r.call).equals(text(body.subList(2, body.size() - 1))));
  }
  ///A wildcard is any balanced text.
  private static boolean matches(List<Token> pattern, List<Token> ts){
    if (pattern.isEmpty() || ts.isEmpty()){ return pattern.isEmpty() && ts.isEmpty(); }
    var rest= pattern.subList(1, pattern.size());
    if (!(pattern.getFirst() instanceof Token.Wild)){ return pattern.getFirst().is(ts.getFirst().text()) && matches(rest, ts.subList(1, ts.size())); }
    return IntStream.rangeClosed(1, ts.size()).filter(i -> Brackets.unmatched(ts.subList(0, i)).isEmpty()).anyMatch(i -> matches(rest, ts.subList(i, ts.size())));
  }
}
