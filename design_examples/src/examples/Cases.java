package examples;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import forms.CheckForms;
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

///Searches a call of a Define for which no case applies, or two different ones. It chooses the outcomes of the calls that the cases do, one at a time,
///and follows only the choices that stop every case, or that let the two cases go on. The conditions on the values become a Story, so an example is such a call.
final class Cases{
  ///The metavariables of a case, before they get a value, have this many more apostrophes.
  private static final int unbound= 100;
  private static final int most= 60;
  ///How many Defines are read inside of each other.
  private static final int deepest= 1;
  ///How many Terminologies are read inside of each other.
  private static final int deepestTerm= 2;
  private int fuel;
  private static final Pattern variable= Pattern.compile("(\\??)([^+\\-0-9']+)('*)([0-9]*)");
  ///All the metavariables "X1 .. Xn" of a sequence are one, with index "#": "X" is another one.
  private record Var(String nonTerminal, int primes, String index){
    String base(){ return nonTerminal+"'".repeat(primes); }
    boolean isFamily(){ return index.equals("#"); }
    String name(){ return base()+(index.isEmpty() ? "" : "#"+index); }
    Token token(){ return new Token.Meta(nonTerminal, primes, index, null); }
  }
  ///A line ".." has no tokens. The formal lines do not depend on the state.
  private record Row(boolean isAction, boolean isFormal, List<List<Token>> lines){}
  private record Case(Section section, List<Token> call, List<Token> outcome, List<Row> rows, Set<String> families){}
  ///What is known about the state after some actions: an operation has an outcome, or a condition holds.
  sealed interface Atom{ int depth(); }
  ///No outcome means that the operation is undefined.
  record Outcome(String state, List<Token> call, List<Token> outcome, int choices, int depth) implements Atom{}
  ///The formal conditions have no state. When a case stops because of a witness, that witness has to be the only one.
  record Condition(Optional<String> state, String key, List<List<Token>> lines, List<Var> witness, boolean holds, boolean isOnly, int depth) implements Atom{
    Condition with(boolean holds){ return new Condition(state, key, lines, witness, holds, isOnly, depth); }
  }
  private record World(List<Atom> atoms, Set<String> used){
    World with(Atom a, Stream<Var> names){ return new World(Stream.concat(atoms.stream(), Stream.of(a)).toList(), Stream.concat(used.stream(), names.map(Var::base)).collect(Collectors.toSet())); }
  }
  ///Worlds is empty when the case applies.
  private sealed interface Verdict{}
  private record Stops() implements Verdict{}
  private record Applies() implements Verdict{}
  private record Asks(List<World> worlds) implements Verdict{}
  ///A call that has this outcome, or a term that holds, because of one of the cases. Or no case applies.
  ///Two cases of an overlap have their own name, because each one can choose other values.
  private record Goal(List<Token> call, List<Token> outcome, String state, List<Case> cases, boolean holds, int depth, String own){
    Goal with(List<Case> cases){ return new Goal(call, outcome, state, cases, holds, depth, own); }
  }
  ///A call with no case. With two sections, a call where both cases apply.
  record Found(Section section, Optional<Section> other, List<Token> call, List<Atom> atoms, String story){}
  ///An operation with no arguments and only one result: a condition on it is a condition on its result.
  private record Getter(List<Token> call, List<Token> result){}
  ///A Story about the results of the Getters that holds in every state. The lines never hold together.
  private record Invariant(List<Getter> getters, List<List<Token>> lines){}
  private final CheckForms forms;
  private final Map<List<List<String>>,Boolean> canBeEqual= new HashMap<>();
  private final Map<List<List<String>>,Boolean> canBeReplaced= new HashMap<>();
  private final Printer printer;
  private final Lexer lexer;
  ///The characters with no sugar, and the ones that a person wrote.
  private final Set<String> names;
  private final Set<String> known;
  private final List<Section> user;
  private final Set<String> imperative;
  ///The left sides of the Signatures with no Notation: the design does not say what holds.
  private final List<List<Token>> free;
  private final List<Case> cases;
  private final List<List<Token>> todos;
  private final List<Case> terms;
  private final List<List<Token>> heads;
  private final Map<List<String>,List<List<Token>>> headsOf= new HashMap<>();
  private final Map<String,String> terminologies= new LinkedHashMap<>();
  private final List<Getter> getters;
  private final List<Story> views;
  private final List<Invariant> invariants;
  private final String given;
  private final List<Found> gaps= new ArrayList<>();
  ///Each gap that can have an example, with its Story. A gap with no Story does not depend on any value.
  final Map<Found,Optional<Story>> found= new LinkedHashMap<>();
  ///The design with the new Stories.
  final Design joined;
  Cases(Design plain, Set<String> known){
    forms = CheckForms.reading(plain);
    lexer = new Lexer(plain.table());
    printer = new Printer(lexer);
    names = plain.table().names().keySet();
    this.known = known;
    user = plain.files().stream().flatMap(f -> f.sections().stream()).toList();
    imperative = imperative(plain);
    var conclusions= user.stream().<List<Token>>mapMulti((s, out) -> { if (s instanceof Notation n){ out.accept(n.conclusion()); } }).toList();
    var defined= conclusions.stream().flatMap(c -> forms.heads(c, "").stream()).collect(Collectors.toSet());
    free = user.stream().<List<Token>>mapMulti((s, out) -> { if (s instanceof Signature g && isRelation(g.text()) && !defined.contains(g.block())){ out.accept(left(g.text())); } }).toList();
    todos = user.stream().<List<Token>>mapMulti((s, out) -> { if (s instanceof Todo t){ outcomes(t.text(), conclusions).forEach(out); } }).toList();
    given = newName("given");
    getters = getters();
    views = views();
    invariants = user.stream().flatMap(s -> s instanceof Story t && t.head().isEmpty() ? invariants(t) : Stream.of()).toList();
    heads = Stream.concat(todos.stream(), user.stream().flatMap(s -> s instanceof Story t && isDefine(t) ? errors(t, new HashSet<>()).stream() : Stream.of())).toList();
    cases = Stream.concat(user.stream().filter(s -> s instanceof Story t && isDefine(t)).map(s -> of((Story)s, ((Story)s).head())), user.stream().flatMap(s -> s instanceof Story t && t.head().isEmpty() ? undefined(t) : Stream.of())).toList();
    terms = user.stream().filter(s -> s.block().kind() == Kind.Terminology).map(s -> of((Story)s, ((Story)s).head())).toList();
    var calls= cases.stream().filter(c -> isDefine((Story)c.section) && !isAdded(c.call)).toList();
    var done= new HashSet<List<String>>();
    calls.forEach(c -> { if (done.add(kinds(c.call))){ search(c.section, c.call.stream().map(Cases::closed).toList(), cases); } });
    var wide= cases.stream().map(c -> new Case(c.section, c.call, List.of(), List.of(), c.families)).toList();
    user.stream().flatMap(s -> s instanceof Story t ? anyValues(t) : Stream.of()).filter(this::isWide).forEach(c -> {
      var first= calls.stream().filter(k -> canBeEqual(k.call, c)).findFirst();
      if (first.isPresent() && done.add(kinds(c))){ search(first.get().section, c, wide); }
    });
    IntStream.range(0, calls.size()).forEach(i -> calls.subList(i, calls.size()).stream().filter(c -> canBeEqual(c.call, calls.get(i).call)).forEach(c -> overlap(calls.get(i), c)));
    var stories= gaps.stream().map(Found::story).filter(t -> !t.isEmpty()).distinct().toList();
    var viewed= views.stream().map(this::view).distinct().toList();
    joined = with(plain, Stream.of(viewed.isEmpty() ? Stream.<String>of() : Stream.concat(Stream.of("Characters: "+given), viewed.stream()), terminologies.entrySet().stream().map(e -> "Characters: "+e.getValue()+"\n\nTerminology "+e.getValue()+e.getKey()), stories.stream()).flatMap(x -> x).toList());
    var sections= joined.files().getLast().sections();
    var own= sections.subList(sections.size() - stories.size(), sections.size());
    var correct= Set.copyOf(CheckForms.correct(joined, own));
    gaps.forEach(g -> { if (g.story.isEmpty()){ found.put(g, Optional.empty()); } });
    gaps.stream().filter(g -> !g.story.isEmpty()).forEach(g -> Optional.of(own.get(stories.indexOf(g.story))).filter(correct::contains).ifPresent(t -> found.put(g, Optional.of((Story)t))));
  }
  ///The outcomes of a Todo can be the forms of a nonterminal.
  private Stream<List<Token>> outcomes(List<Token> todo, List<List<Token>> conclusions){
    var all= todo.getLast() instanceof Token.Meta m && outcome(todo).isEmpty() ? conclusions.stream().filter(a -> isOutcome(a) && forms.isAlways(a, List.of(m))).toList() : List.<List<Token>>of();
    return all.isEmpty() ? Stream.of(todo) : all.stream().map(a -> Stream.concat(todo.stream().limit(todo.size() - 1), a.stream()).toList());
  }
  private static Design with(Design d, List<String> sections){ return Parser.of(Stream.concat(d.files().stream().map(Design.File::source), Stream.of(Source.of(name, String.join("\n\n", sections)))).toList()); }
  static Stream<String> characters(List<Token> ts){ return ts.stream().filter(t -> t instanceof Token.Char).map(Token::text); }
  private static List<Token> call(List<Token> ts){ return ts.subList(0, Brackets.outcome(ts)); }
  private static List<Token> outcome(List<Token> ts){ return ts.subList(Brackets.outcome(ts), ts.size()); }
  private static boolean isOutcome(List<Token> ts){ return !ts.isEmpty() && (ts.getFirst().is("returns") || ts.getFirst().is("throws")); }
  private static List<String> kinds(List<Token> ts){ return ts.stream().map(t -> t instanceof Token.Meta m ? m.nonTerminal() : t.text()).toList(); }
  ///Two calls of the same operation: the first difference is a metavariable.
  private static boolean canBeSame(List<Token> a, List<Token> b){
    var x= kinds(call(a));
    var y= kinds(call(b));
    var at= IntStream.range(0, Math.min(x.size(), y.size())).filter(i -> !x.get(i).equals(y.get(i))).findFirst();
    return at.isEmpty() ? x.size() == y.size() : !(a.get(at.getAsInt()) instanceof Token.Char && b.get(at.getAsInt()) instanceof Token.Char);
  }
  private static List<Token> join(List<Token> left, Token center, List<Token> right){ return Stream.of(left, List.of(center), right).<Token>flatMap(List::stream).toList(); }
  private static boolean isDefine(Story t){ return t.block().kind() == Kind.Define; }
  private Set<String> imperative(Design plain){
    var res= new HashSet<>(plain.table().with(Role.Module));
    res.addAll(List.of("returns", "throws", "hasOutcome"));
    user.stream().flatMap(s -> s instanceof Todo t ? characters(call(t.text())) : s instanceof Story t && isDefine(t) ? characters(call(t.head())) : Stream.of()).forEach(res::add);
    var formal= Stream.concat(plain.preface().sections().stream(), user.stream()).flatMap(s -> s instanceof Signature g ? characters(g.text()) : s instanceof Notation n ? characters(n.conclusion()) : Stream.of()).collect(Collectors.toSet());
    res.removeAll(formal);
    user.stream().flatMap(s -> s instanceof Todo t ? characters(outcome(t.text())) : s instanceof Story t && isDefine(t) ? characters(outcome(t.head())) : Stream.of()).filter(c -> !c.equals("returns") && !c.equals("throws")).forEach(res::remove);
    res.removeAll(Set.of("(", ")", "[", "]", "{", "}", ",", ";"));
    res.removeIf(c -> Builtin.isString(Txt.of(c)) || Builtin.isInteger(Txt.of(c)));
    Predicate<Story> isOpen= t -> t.steps().stream().anyMatch(p -> p.keyword().startsWith("action") || characters(p.tokens()).anyMatch(res::contains));
    while (user.stream().anyMatch(s -> s instanceof Story t && t.block().kind() == Kind.Terminology && isOpen.test(t) && res.addAll(characters(t.head()).filter(c -> !formal.contains(c)).toList()))){}
    return res;
  }
  ///The heads of a Define: an outcome that comes from another call is one of the outcomes of that call.
  private List<List<Token>> errors(Story t, Set<Story> done){
    var error= outcome(t.head());
    if (!done.add(t)){ return List.of(); }
    if (error.size() != 2 || !(error.getLast() instanceof Token.Meta)){ return List.of(t.head()); }
    var from= t.steps().stream().map(Step::tokens).filter(ts -> !ts.isEmpty() && text(outcome(ts)).equals(text(error))).findFirst();
    if (from.isEmpty()){ return List.of(t.head()); }
    var all= user.stream().flatMap(s -> s instanceof Todo o ? Stream.of(o.text()) : s instanceof Story o && isDefine(o) ? Stream.of(o.head()).filter(h -> canBeEqual(call(h), call(from.get()))).flatMap(_ -> errors(o, done).stream()) : Stream.of());
    return all.filter(h -> canBeEqual(call(h), call(from.get())) && outcome(h).stream().findFirst().filter(o -> o.is(error.getFirst().text())).isPresent()).map(h -> Stream.concat(call(t.head()).stream(), outcome(h).stream().map(o -> o instanceof Token.Meta m ? new Token.Meta(m.nonTerminal(), m.primes() + unbound, m.index(), null) : o)).toList()).toList();
  }
  private boolean canBeEqual(List<Token> a, List<Token> b){
    if (a.isEmpty() || b.isEmpty() || !canBeSame(a, b)){ return a.isEmpty() && b.isEmpty(); }
    return kinds(a).equals(kinds(b)) || canBeEqual.computeIfAbsent(List.of(kinds(a), kinds(b)), _ -> forms.canBeEqual(a, b));
  }
  private static List<Token> equality(List<Token> a, String equal, List<Token> b){
    var from= isOutcome(a) ? 1 : 0;
    return join(a.subList(from, a.size()), equal.equals("≡") ? new Token.Char(equal, null) : new Token.Reserved(equal, null), b.subList(from, b.size()));
  }
  ///Two outcomes that can be the same: maybe one of them is an operation, and the other one its result.
  private boolean canMeet(List<Token> a, List<Token> b){
    if (a.isEmpty() || b.isEmpty() || !a.getFirst().is(b.getFirst().text())){ return a.isEmpty() && b.isEmpty(); }
    return canBeEqual(a, b) || canBeReplaced.computeIfAbsent(List.of(kinds(a), kinds(b)), _ -> forms.canBeReplaced(a.subList(1, a.size()), b.subList(1, b.size())));
  }
  private String newName(String start){ return Stream.concat(Stream.of(start), IntStream.iterate(1, i -> i + 1).mapToObj(i -> start+i)).filter(n -> !names.contains(n)).findFirst().get(); }
  private List<Getter> getters(){
    var all= todos.stream().filter(t -> outcome(t).size() > 1 && outcome(t).getFirst().is("returns") && call(t).stream().allMatch(x -> x instanceof Token.Char) && t.stream().noneMatch(x -> x instanceof Token.Seq)).toList();
    var undefined= user.stream().flatMap(s -> s instanceof Story t ? t.steps().stream() : Stream.of()).map(Step::tokens).filter(Cases::isUndefined).map(ts -> key(body(body(ts)))).toList();
    var one= all.stream().filter(t -> !undefined.contains(key(call(t))) && todos.stream().filter(o -> key(call(o)).equals(key(call(t)))).count() == 1).toList();
    return IntStream.range(0, one.size()).mapToObj(i -> new Getter(call(one.get(i)), outcome(one.get(i)).stream().skip(1).map(t -> t instanceof Token.Meta m ? new Token.Meta(m.nonTerminal(), m.primes() + unbound, ""+(i + 1), null) : t).toList())).toList();
  }
  ///The Terminologies that are only conditions on the results of the Getters.
  private List<Story> views(){
    var res= terminologies().filter(t -> !isFormal(t.head())).toList();
    while (true){
      var old= res;
      res = old.stream().filter(t -> isView(t, old)).toList();
      if (res.equals(old)){ return res; }
    }
  }
  private Stream<Story> terminologies(){ return user.stream().flatMap(s -> s instanceof Story t && t.block().kind() == Kind.Terminology ? Stream.of(t) : Stream.of()); }
  private boolean isView(Story t, List<Story> views){
    return t.steps().stream().noneMatch(Cases::isAction) && t.steps().stream().map(Step::tokens).allMatch(ts -> isFormal(ts) || getter(ts).isPresent() || !terms(ts).isEmpty() && views.containsAll(terms(ts)));
  }
  private static boolean isAction(Step p){ return p.keyword().startsWith("action") && !p.tokens().getFirst().is("$none"); }
  private boolean isFormal(List<Token> ts){ return characters(ts).noneMatch(imperative::contains); }
  ///The line with no negation.
  private static List<Token> inside(List<Token> line){ return isNot(line) ? body(line) : line; }
  private List<Story> terms(List<Token> line){
    var ts= inside(line);
    if (isFormal(ts) || ts.stream().anyMatch(t -> t instanceof Token.Reserved)){ return List.of(); }
    return terminologies().filter(t -> canBeEqual(t.head(), ts)).toList();
  }
  private Optional<Getter> getter(List<Token> line){
    var ts= inside(line);
    return getters.stream().filter(g -> key(g.call).equals(key(call(ts))) && outcome(ts).size() > 1).findFirst();
  }
  ///The Getters that these lines read, also inside of the Terminologies.
  private List<Getter> getters(List<List<Token>> lines){
    var all= new LinkedHashSet<>(lines);
    while (all.addAll(all.stream().flatMap(l -> terms(l).stream()).flatMap(t -> t.steps().stream()).map(Step::tokens).toList())){}
    return getters.stream().filter(g -> all.stream().anyMatch(l -> getter(l).filter(g::equals).isPresent())).toList();
  }
  ///A line about the state becomes a line about the results of the Getters.
  private List<Token> viewed(List<Token> line){
    if (isFormal(line)){ return line; }
    if (isNot(line)){ return not(viewed(body(line))); }
    var one= getter(line);
    return one.isPresent() ? join(one.get().result, new Token.Reserved("=", null), outcome(line).subList(1, outcome(line).size())) : given(line, line);
  }
  private List<Token> given(List<Token> head, List<Token> line){
    return around(given, Stream.concat(head.stream(), getters(List.of(line)).stream().flatMap(g -> Stream.concat(Stream.of(new Token.Char(",", null)), g.result.stream()))).toList());
  }
  private String view(Story t){ return "Terminology "+text(given(t.head(), t.head()))+":\n"+t.steps().stream().map(p -> p.tokens().isEmpty() ? "A .." : "A fact "+text(viewed(p.tokens()))).collect(Collectors.joining("\n")); }
  ///A Story with no action holds in every state. Each requirement gives an Invariant.
  private Stream<Invariant> invariants(Story t){
    var isRead= isView(t, views) && t.steps().stream().allMatch(p -> !p.tokens().isEmpty());
    var getters= isRead ? getters(t.steps().stream().map(Step::tokens).toList()) : List.<Getter>of();
    if (getters.isEmpty()){ return Stream.of(); }
    var lines= t.steps().stream().filter(p -> !p.tokens().getFirst().is("$none")).collect(Collectors.partitioningBy(p -> p.keyword().equals("fact"), Collectors.mapping(p -> viewed(p.tokens()), Collectors.toList())));
    return lines.get(false).stream().map(r -> new Invariant(getters, Stream.concat(lines.get(true).stream(), Stream.of(isNot(r) ? body(r) : not(r))).toList()));
  }
  ///The Invariants about the results that these atoms choose.
  private Stream<String> invariants(List<Atom> atoms){
    return atoms.stream().flatMap(a -> a instanceof Outcome o ? Stream.of(o.state) : Stream.of()).distinct().flatMap(state -> invariants.stream().flatMap(i -> {
      var values= new HashMap<String,Token>();
      for (var g : i.getters){
        var one= atoms.stream().flatMap(a -> a instanceof Outcome o && o.state.equals(state) && key(o.call).equals(key(g.call)) ? Stream.of(o.outcome.subList(1, o.outcome.size())) : Stream.of()).findFirst();
        if (one.isEmpty() || !kinds(one.get()).equals(kinds(g.result))){ return Stream.of(); }
        IntStream.range(0, g.result.size()).forEach(k -> values.put(g.result.get(k).text(), one.get().get(k)));
      }
      var shift= 1 + values.values().stream().mapToInt(t -> t instanceof Token.Meta m ? m.primes() : 0).max().orElse(0);
      var lines= i.lines.stream().map(l -> l.stream().map(t -> values.containsKey(t.text()) ? values.get(t.text()) : t instanceof Token.Meta m ? new Token.Meta(m.nonTerminal(), m.primes() + shift, variable.matcher(m.index()).replaceAll("$1$2$3"+"'".repeat(shift)+"$4"), null) : t).toList()).toList();
      var witness= vars(lines.stream().flatMap(List::stream), families(lines.stream().flatMap(List::stream))).filter(v -> !values.values().stream().anyMatch(t -> t.text().equals(v.token().text()))).toList();
      return not(lines, witness).stream();
    }));
  }
  ///A Story can require that a call has no outcome: this is a case too.
  private Stream<Case> undefined(Story t){
    if (t.steps().stream().anyMatch(p -> p.keyword().startsWith("action") && !p.tokens().getFirst().is("$none"))){ return Stream.of(); }
    return t.steps().stream().filter(p -> p.keyword().equals("after") && isUndefined(p.tokens())).map(p -> of(t, body(body(p.tokens()))));
  }
  private static boolean isRelation(List<Token> ts){ return left(ts).size() < ts.size() || ts.getLast().is("holds"); }
  private static List<Token> left(List<Token> ts){ return ts.subList(0, Stream.of("≝", "≡").mapToInt(k -> Brackets.outside(ts, k).orElse(ts.size())).min().getAsInt()); }
  private boolean isFree(List<Token> line){ return isRelation(line) && free.stream().anyMatch(f -> forms.isAlways(left(line), f)); }
  ///Any answer is good: nothing has to be searched.
  private boolean isFree(Condition q){ return q.lines.size() == 1 && isFree(q.lines.getFirst()) && (q.holds || q.witness.isEmpty()); }
  private static boolean isNot(List<Token> ts){ return ts.size() > 3 && ts.getFirst().is("not"); }
  private static boolean isUndefined(List<Token> ts){ return isNot(ts) && ts.get(2).is("hasOutcome"); }
  private static List<Token> body(List<Token> ts){ return ts.subList(2, ts.size() - 1); }
  private boolean isAdded(List<Token> ts){ return characters(ts).anyMatch(c -> imperative.contains(c) && !known.contains(c)); }
  ///The operation that the desugaring adds for an action with replacements has the metavariables of that action.
  private Stream<Step> inlined(Step p){
    if (!p.keyword().startsWith("action") || !isAdded(p.tokens())){ return Stream.of(p); }
    var call= text(call(p.tokens()));
    var added= user.stream().filter(s -> s instanceof Story t && isDefine(t) && text(call(t.head())).equals(call)).map(s -> ((Story)s).steps()).findFirst();
    if (added.isEmpty()){ return Stream.of(p); }
    var last= added.get().getLast();
    return Stream.concat(added.get().stream().limit(added.get().size() - 1), Stream.of(new Step(p.line(), p.stage(), p.keyword(), p.undefinedError(), Stream.concat(call(last.tokens()).stream(), outcome(p.tokens()).stream()).toList(), last.condition(), p.during())));
  }
  private Case of(Story t, List<Token> head){
    var rows= new ArrayList<Row>();
    var steps= t.steps().stream().flatMap(this::inlined).toList();
    for (int i= 0; i < steps.size(); i += 1){
      var p= steps.get(i);
      var isSequence= i + 1 < steps.size() && steps.get(i + 1).keyword().equals("..");
      var lines= steps.subList(i, isSequence ? i + 3 : i + 1).stream().map(s -> s.tokens().stream().map(Cases::open).toList()).toList();
      if (isSequence){ i += 2; }
      if (p.keyword().equals("after") && t.block().kind() != Kind.Terminology || p.tokens().getFirst().is("$none")){ continue; }
      var terms= isAction(p) || isSequence ? List.<Story>of() : terms(p.tokens());
      if (terms.isEmpty() || !views.containsAll(terms)){ rows.add(new Row(p.keyword().startsWith("action"), isFormal(p.tokens()), lines)); continue; }
      var state= rows.stream().filter(Row::isAction).count();
      UnaryOperator<List<Token>> now= ts -> ts.stream().map(k -> getters.stream().anyMatch(g -> g.result.stream().anyMatch(q -> q instanceof Token.Meta && q.text().equals(k.text()))) ? later((Token.Meta)k, state) : open(k)).toList();
      getters(List.of(p.tokens())).forEach(g -> rows.add(new Row(false, false, List.of(join(g.call, new Token.Char("returns", null), now.apply(g.result))))));
      rows.add(new Row(false, true, List.of(now.apply(viewed(p.tokens())))));
    }
    var call= call(head).stream().map(Cases::open).toList();
    var all= Stream.concat(call.stream(), rows.stream().flatMap(r -> r.lines.stream()).flatMap(List::stream));
    return new Case(t, call, outcome(head).stream().map(Cases::open).toList(), sorted(call, rows), families(Stream.concat(all, outcome(head).stream().map(Cases::open))));
  }
  ///The facts of one state have no order: a line that gives a value to a metavariable goes before the lines that need that value.
  private static List<Row> sorted(List<Token> call, List<Row> rows){
    var left= new ArrayList<>(rows);
    var res= new ArrayList<Row>();
    while (!left.isEmpty()){
      var known= Stream.concat(names(call.stream()), res.stream().flatMap(r -> names(r.lines.stream().flatMap(List::stream)))).toList();
      var state= left.stream().takeWhile(r -> !r.isAction).toList();
      var next= Stream.<Predicate<Row>>of(r -> isReady(known, r), r -> isComputed(known, r), r -> !isNot(r.lines.getFirst()), _ -> true).flatMap(p -> state.stream().filter(p)).findFirst().orElse(left.getFirst());
      left.remove(IntStream.range(0, left.size()).filter(i -> left.get(i) == next).findFirst().getAsInt());
      res.add(next);
    }
    return List.copyOf(res);
  }
  private static boolean isReady(List<String> known, Row r){
    var isAll= r.isFormal || isNot(r.lines.getFirst());
    return names(r.lines.stream().flatMap(l -> (isAll ? l : call(l)).stream())).allMatch(known::contains);
  }
  ///The condition computes a metavariable from what is known.
  private static boolean isComputed(List<String> known, Row r){
    var line= r.lines.getFirst();
    var k= Brackets.outside(line, "≡");
    if (!r.isFormal || r.lines.size() > 1 || k.isEmpty()){ return false; }
    var sides= List.of(line.subList(0, k.getAsInt()), line.subList(k.getAsInt() + 1, line.size()));
    return IntStream.range(0, 2).anyMatch(i -> sides.get(i).size() == 1 && names(sides.get(1 - i).stream()).allMatch(known::contains));
  }
  private static Stream<String> names(Stream<Token> ts){ return ts.filter(t -> t instanceof Token.Meta).map(Token::text); }
  private static Set<String> families(Stream<Token> ts){ return ts.filter(t -> t instanceof Token.Meta m && !m.index().matches("[0-9]*")).map(t -> new Var(((Token.Meta)t).nonTerminal(), ((Token.Meta)t).primes(), "").base()).collect(Collectors.toSet()); }
  private static Token open(Token t){ return t instanceof Token.Meta m ? new Token.Meta(m.nonTerminal(), m.primes() + unbound, variable.matcher(m.index()).replaceAll("?$0"), null) : t; }
  ///The result of a Getter after some actions.
  private static Token later(Token.Meta m, long state){ return new Token.Meta(m.nonTerminal(), m.primes() + unbound, state+"0"+m.index(), null); }
  private static Token closed(Token t){ return t instanceof Token.Meta m ? new Token.Meta(m.nonTerminal(), m.primes() - unbound, m.index().replace("?", ""), null) : t; }
  private static Var var(Token.Meta m, Set<String> families){
    var v= new Var(m.nonTerminal(), m.primes(), m.index());
    return !v.index.isEmpty() && families.contains(v.base()) ? new Var(v.nonTerminal, v.primes, "#") : v;
  }
  private static Stream<Var> indexes(Token.Meta m){ return variable.matcher(m.index()).results().map(r -> new Var(r.group(2), r.group(3).length() + (r.group(1).isEmpty() ? 0 : unbound), r.group(4))); }
  private static Stream<Var> vars(Stream<Token> ts, Set<String> families){ return ts.flatMap(t -> t instanceof Token.Meta m ? Stream.concat(Stream.of(var(m, families)), var(m, families).isFamily() ? indexes(m) : Stream.of()) : Stream.of()).distinct(); }
  private String text(List<Token> ts){ return printer.text(ts); }
  private static String key(List<Token> ts){ return ts.stream().map(Token::text).collect(Collectors.joining(" ")); }
  ///The calls with new metavariables: no other line says something about the arguments.
  private static Stream<List<Token>> anyValues(Story t){
    var all= t.steps().stream().map(Step::tokens).toList();
    return IntStream.range(0, all.size()).filter(i -> names(call(all.get(i)).stream()).noneMatch(names(all.subList(0, i).stream().flatMap(List::stream)).toList()::contains)).mapToObj(i -> call(all.get(i)));
  }
  ///A call that a Define or a Story does can have a form that no Define has.
  private boolean isWide(List<Token> call){ return !isNot(call) && characters(call).anyMatch(imperative::contains) && call.stream().noneMatch(t -> t instanceof Token.Wild || t instanceof Token.Reserved) && todos.stream().noneMatch(t -> canBeEqual(call(t), call)) && cases.stream().noneMatch(c -> canBeEqual(c.call, call) && forms.isAlways(call, c.call)); }
  private void search(Section section, List<Token> call, List<Case> cases){
    var goal= new Goal(call, List.of(), "", cases.stream().filter(c -> canBeEqual(c.call, call)).toList(), false, 0, "");
    fuel = 3000;
    explore(section, List.of(), call, List.of(goal), start(call), gaps.size() + most);
  }
  private static World start(List<Token> call){ return new World(List.of(), vars(call.stream(), families(call.stream())).map(Var::base).collect(Collectors.toSet())); }
  private void overlap(Case a, Case b){
    var call= a.call.stream().map(Cases::closed).toList();
    var both= List.of(new Goal(call, List.of(), "", List.of(a), true, 0, "1"), new Goal(call, List.of(), "", List.of(b), true, 0, "2"));
    fuel = 3000;
    explore(b.section, both, call, both, start(call), gaps.size() + most);
  }
  ///What a world says stays true in the worlds that say more, so a case that stops is not read again.
  private void explore(Section section, List<Goal> both, List<Token> call, List<Goal> goals, World w, int most){
    fuel -= 1;
    if (gaps.size() >= most || fuel < 0){ return; }
    var open= new ArrayList<Goal>();
    var asks= new ArrayList<Asks>();
    for (var g : goals){
      var all= g.cases.stream().map(c -> new Run(g, c, w).verdict()).toList();
      var isApplied= all.stream().anyMatch(v -> v instanceof Applies);
      if (isApplied && g.holds){ continue; }
      var left= IntStream.range(0, all.size()).filter(i -> all.get(i) instanceof Asks).boxed().toList();
      if (isApplied || g.holds && left.isEmpty()){ return; }
      if (left.isEmpty()){ continue; }
      open.add(g.with(left.stream().map(g.cases::get).toList()));
      asks.add((Asks)all.get(left.getFirst()));
    }
    if (asks.isEmpty()){
      var other= both.stream().map(g -> g.cases.getFirst().section).findFirst();
      (both.isEmpty() ? Stream.of(Optional.<String>empty()) : differences(both, w)).forEach(d -> story(w.atoms, d).ifPresent(s -> gaps.add(new Found(section, other, call, w.atoms, s))));
      return;
    }
    asks.getFirst().worlds.forEach(x -> explore(section, both, call, Stream.concat(open.stream(), goal(x.atoms.getLast()).filter(_ -> x.atoms.getLast().depth() < (x.atoms.getLast() instanceof Condition ? deepestTerm : deepest)).stream()).toList(), x, most));
  }
  ///How the actions or the outcomes of the two cases can be different. Nothing has to be searched when they always are.
  private Stream<Optional<String>> differences(List<Goal> both, World w){
    var all= both.stream().map(g -> new Run(g, g.cases.getFirst(), w).result()).toList();
    var size= all.getFirst().size() - (both.stream().anyMatch(g -> isAfter(g.cases.getFirst())) ? 1 : 0);
    var a= all.getFirst().subList(0, size);
    var b= all.getLast().subList(0, all.getLast().size() - all.getFirst().size() + size);
    if (a.size() != b.size() || IntStream.range(0, a.size()).anyMatch(i -> isAny(a.get(i)) || isAny(b.get(i)) || !canMeet(a.get(i), b.get(i)))){ return Stream.of(Optional.empty()); }
    return IntStream.range(0, a.size()).filter(i -> !key(a.get(i)).equals(key(b.get(i)))).mapToObj(i -> Optional.of("A fact "+text(equality(a.get(i), "≠", b.get(i)))));
  }
  ///The outcome is what the state is after the actions.
  private static boolean isAfter(Case c){
    var known= Stream.concat(names(c.call.stream()), c.rows.stream().flatMap(r -> names(r.lines.stream().flatMap(List::stream)))).toList();
    var after= ((Story)c.section).steps().stream().filter(p -> p.keyword().equals("after")).flatMap(p -> names(p.tokens().stream().map(Cases::open))).toList();
    return names(c.outcome.stream()).anyMatch(v -> !known.contains(v) && after.contains(v));
  }
  ///No line of the case gives a value to one of the metavariables.
  private static boolean isAny(List<Token> ts){ return ts.stream().anyMatch(t -> t instanceof Token.Meta m && m.primes() >= unbound); }
  ///What the design says about one text: nothing is known about a Todo.
  private Optional<Goal> goal(Atom a){
    var goal= switch(a){
      case Outcome o -> new Goal(o.call, o.outcome, o.state, todos.stream().anyMatch(t -> canBeEqual(call(t), o.call)) ? List.of() : cases.stream().filter(c -> canBeEqual(c.call, o.call)).toList(), !o.outcome.isEmpty(), o.depth + 1, "");
      case Condition q when q.state.isPresent() -> new Goal(q.holds ? q.lines.getFirst() : anyWitness(q), List.of(), q.state.get(), terms.stream().filter(c -> canBeEqual(c.call, q.lines.getFirst())).toList(), q.holds, q.depth + 1, "");
      case Condition q -> new Goal(List.of(), List.of(), "", List.of(), false, 0, "");
    };
    return goal.cases.isEmpty() ? Optional.empty() : Optional.of(goal);
  }
  ///A term that does not hold does not hold for any witness.
  private static List<Token> anyWitness(Condition q){ return q.lines.getFirst().stream().map(t -> t instanceof Token.Meta m && q.witness.contains(new Var(m.nonTerminal(), m.primes(), m.index())) ? new Token.Meta(m.nonTerminal(), m.primes() + 1000 * unbound, m.index(), null) : t).toList(); }
  ///One case in one world: which line stops it, or what the world still has to say.
  private final class Run{
    private final Goal goal;
    private final Case c;
    private final World w;
    private final Map<Var,List<Token>> map= new HashMap<>();
    private final List<List<Token>> pending= new ArrayList<>();
    private final List<List<Token>> actions= new ArrayList<>();
    private String state;
    Run(Goal goal, Case c, World w){
      this.goal = goal;
      this.c = c;
      this.w = w;
      state = goal.state;
    }
    ///The actions and the outcome of a case that applies.
    List<List<Token>> result(){
      verdict();
      return Stream.concat(actions.stream(), Stream.of(renamed(c.outcome))).toList();
    }
    ///The reading is not complete: the case must not be reported.
    private Verdict guess(){ return goal.holds ? new Stops() : new Applies(); }
    Verdict verdict(){
      var isOther= !goal.outcome.isEmpty() && !canMeet(c.outcome, goal.outcome);
      if (isOther || !bind(c.call, goal.call)){ return new Stops(); }
      for (var r : c.rows){
        var v= row(r);
        if (v.isPresent()){ return v.get(); }
      }
      if (!goal.outcome.isEmpty() && !isOutcome(c.outcome, goal.outcome)){ return new Stops(); }
      return resolved().orElse(new Applies());
    }
    private Optional<Verdict> row(Row r){
      if (r.isFormal){ pending.addAll(r.lines); return Optional.empty(); }
      var line= r.lines.getFirst();
      if (r.lines.size() > 1 || inside(line).getFirst().is("oneOf")){ return Optional.of(guess()); }
      var isNot= isNot(line);
      var isAny= isNot && line.get(2).is("hasOutcome") || line.getFirst().is("hasOutcome");
      var body= isAny ? body(isNot ? body(line) : line) : isNot ? body(line) : line;
      var call= renamed(call(body));
      var known= isOpen(call) ? Optional.<List<Token>>empty() : w.atoms.stream().flatMap(a -> a instanceof Outcome o && o.state.equals(state) && key(o.call).equals(key(call)) ? Stream.of(o.outcome) : Stream.of()).findFirst();
      if (known.isEmpty()){
        var outcomes= outcomes(call);
        if (!pending.isEmpty() && (outcomes.size() > 1 || isOpen(call))){
          var v= resolved();
          return v.isPresent() ? v : row(r);
        }
        if (!outcomes.isEmpty() && !isOpen(call)){ return Optional.of(asks(call, outcomes)); }
        if (isAny || r.isAction && outcomes.isEmpty() && !outcome(body).isEmpty()){ return Optional.of(guess()); }
        var v= r.isAction && outcomes.isEmpty() ? Optional.<Verdict>empty() : condition(Optional.of(state), List.of(named(body)), isNot);
        if (r.isAction){ act(call); }
        return v;
      }
      if (r.isAction){ act(call); }
      var isStopped= isAny ? known.get().isEmpty() != isNot : isNot ? !excludes(outcome(body), known.get()) : known.get().isEmpty() || !isOutcome(outcome(body), known.get());
      return isStopped ? Optional.of(new Stops()) : Optional.empty();
    }
    private void act(List<Token> call){
      actions.add(call);
      state += key(call)+"\n";
    }
    ///The conditions on the values, one at a time when they do not share an unknown metavariable.
    private Optional<Verdict> resolved(){
      while (!pending.isEmpty()){
        var alone= IntStream.range(0, pending.size()).filter(this::isAlone).findFirst();
        var lines= alone.isPresent() ? List.of(pending.get(alone.getAsInt())) : List.copyOf(pending);
        var isNot= alone.isPresent() && (isNot(lines.getFirst()) || at(lines.getFirst(), "≠").isPresent());
        var v= condition(Optional.empty(), alone.isPresent() ? List.of(named(positive(lines.getFirst()))) : lines, isNot);
        if (v.isPresent()){ return v; }
        if (alone.isPresent()){ pending.remove(alone.getAsInt()); } else { pending.clear(); }
      }
      return Optional.empty();
    }
    private boolean isAlone(int i){
      var line= pending.get(i);
      if (line.isEmpty() || i > 0 && pending.get(i - 1).isEmpty() || i + 1 < pending.size() && pending.get(i + 1).isEmpty()){ return false; }
      return !hasUnknown(line) || isCertain(line) || at(line, "≡").filter(k -> hasUnknown(line.subList(0, k)) != hasUnknown(line.subList(k + 1, line.size()))).isPresent();
    }
    ///Any text of the left side has the form of the right side, or the left side is an operation with no Notation.
    ///Nothing else is known about the right side.
    private boolean isCertain(List<Token> line){
      var isFree= at(line, "≡").isPresent();
      var k= at(line, isFree ? "≡" : "=");
      if (k.isEmpty() || hasUnknown(line.subList(0, k.get()))){ return false; }
      var right= line.subList(k.get() + 1, line.size());
      var all= right.stream().filter(t -> t instanceof Token.Meta).toList();
      var isNew= all.stream().map(Token::text).distinct().count() == all.size() && all.stream().allMatch(t -> hasUnknown(List.of(t)) && !var((Token.Meta)t, c.families).isFamily());
      var left= renamed(line.subList(0, k.get()));
      return isNew && (isFree ? free.stream().anyMatch(f -> forms.isAlways(left, f)) : forms.isAlways(left, right));
    }
    private static Optional<Integer> at(List<Token> line, String character){ return isNot(line) ? Optional.empty() : Brackets.outside(line, character).stream().boxed().findFirst(); }
    ///The line with no negation. The result of an operation is on the right.
    private List<Token> positive(List<Token> line){
      if (isNot(line)){ return body(line); }
      var different= at(line, "≠");
      if (different.isPresent()){ return line.stream().map(t -> t == line.get(different.get()) ? new Token.Reserved("=", null) : t).toList(); }
      var k= at(line, "≡").filter(j -> hasUnknown(line.subList(0, j)));
      return k.isEmpty() ? line : Stream.of(line.subList(k.get() + 1, line.size()), line.subList(k.get(), k.get() + 1), line.subList(0, k.get())).<Token>flatMap(List::stream).toList();
    }
    ///A wildcard is one more metavariable.
    private List<Token> named(List<Token> ts){ return IntStream.range(0, ts.size()).mapToObj(i -> ts.get(i) instanceof Token.Wild q ? new Token.Meta(q.nonTerminal(), unbound * (i + 2), "", null) : ts.get(i)).toList(); }
    private boolean hasUnknown(List<Token> ts){ return vars(ts.stream(), c.families).anyMatch(v -> v.primes >= unbound && !map.containsKey(v)); }
    private boolean isOpen(List<Token> ts){ return ts.stream().anyMatch(t -> t instanceof Token.Wild) || hasUnknown(ts); }
    ///The outcome is not of this form, maybe only for some values.
    private boolean excludes(List<Token> pattern, List<Token> outcome){
      if (outcome.isEmpty() || !canMeet(pattern, outcome)){ return true; }
      if (kinds(pattern).equals(kinds(outcome)) && pattern.stream().allMatch(t -> t instanceof Token.Char)){ return false; }
      pending.add(Cases.not(equality(outcome, "=", pattern)));
      return true;
    }
    private boolean isOutcome(List<Token> pattern, List<Token> outcome){
      if (canBeEqual(renamed(pattern), outcome)){ return bind(pattern, outcome); }
      if (!canMeet(renamed(pattern), outcome)){ return false; }
      pending.add(equality(outcome, "≡", pattern));
      return true;
    }
    ///The metavariables of the pattern are the ones of the text, or an equality has to hold.
    private boolean bind(List<Token> pattern, List<Token> ts){
      if (!canBeEqual(pattern, ts)){ return false; }
      if (kinds(pattern).equals(kinds(ts)) && IntStream.range(0, ts.size()).allMatch(i -> bind(pattern.get(i), ts.get(i)))){ return true; }
      var isOne= pattern.size() == 2 && pattern.getLast() instanceof Token.Meta m && isOpen(pattern) && forms.isAlways(ts.subList(1, ts.size()), List.of(m));
      if (isOne){ map.put(var((Token.Meta)pattern.getLast(), c.families), ts.subList(1, ts.size())); return true; }
      var value= renamed(pattern);
      if (!canBeEqual(value, ts)){ return false; }
      if (!key(value).equals(key(ts))){ pending.add(equality(ts, "=", pattern)); }
      return true;
    }
    private boolean bind(Token pattern, Token t){
      if (!(pattern instanceof Token.Meta p)){ return pattern.is(t.text()); }
      var m= (Token.Meta)t;
      var v= var(p, c.families);
      if (v.isFamily() != !m.index().matches("[0-9]*") && !v.isFamily()){ return false; }
      if (!v.isFamily()){ return bind(v, new Var(m.nonTerminal(), m.primes(), m.index())); }
      if (!p.index().replace("?", "").equals(m.index())){ return false; }
      var is= indexes(p).toList();
      var js= indexes(m).toList();
      return bind(v, new Var(m.nonTerminal(), m.primes(), "#")) && IntStream.range(0, is.size()).allMatch(i -> bind(is.get(i), js.get(i)));
    }
    private boolean bind(Var v, Var to){ return to.primes >= unbound || List.of(to.token()).equals(map.computeIfAbsent(v, _ -> List.of(to.token()))); }
    private List<Token> renamed(List<Token> ts){ return ts.stream().flatMap(t -> t instanceof Token.Meta m ? renamed(m).stream() : Stream.of(t)).toList(); }
    private List<Token> renamed(Token.Meta m){
      var v= var(m, c.families);
      if (!v.isFamily()){ return map.getOrDefault(v, List.of(v.token())); }
      var to= (Token.Meta)map.getOrDefault(v, List.of(v.token())).getFirst();
      return List.of(new Token.Meta(to.nonTerminal(), to.primes(), variable.matcher(m.index()).replaceAll(r -> index(new Var(r.group(2), r.group(3).length() + (r.group(1).isEmpty() ? 0 : unbound), r.group(4)))), null));
    }
    private String index(Var v){
      return map.getOrDefault(v, List.of(v.token())).getFirst().text();
    }
    private Optional<Verdict> condition(Optional<String> at, List<List<Token>> lines, boolean isNot){
      if (lines.isEmpty()){ return Optional.empty(); }
      var open= vars(lines.stream().flatMap(List::stream), c.families).filter(v -> v.primes >= unbound && !map.containsKey(v)).toList();
      var fresh= fresh(open, w.used);
      var isCertain= lines.size() == 1 && isCertain(lines.getFirst());
      var own= open.isEmpty() || isCertain && at(lines.getFirst(), "≡").isPresent() || isResult(lines) ? "" : goal.own;
      var old= Map.copyOf(map);
      IntStream.range(0, open.size()).forEach(i -> map.put(open.get(i), List.of(new Var("?"+i, 0, fresh.get(i).index).token())));
      var key= own+lines.stream().map(l -> renamed(l).stream().map(t -> t instanceof Token.Wild q ? "?"+q.nonTerminal() : t.text()).collect(Collectors.joining(" "))).collect(Collectors.joining("\n"));
      map.clear();
      map.putAll(old);
      IntStream.range(0, open.size()).forEach(i -> map.put(open.get(i), List.of(fresh.get(i).token())));
      var known= w.atoms.stream().flatMap(a -> a instanceof Condition q && q.state.equals(at) && q.key.equals(key) ? Stream.of(q) : Stream.of()).findFirst();
      if (known.isEmpty()){
        var q= new Condition(at, key, lines.stream().map(this::renamed).toList(), fresh, true, !goal.holds, goal.depth);
        return Optional.of(new Asks((isCertain ? Stream.of(true) : Stream.of(false, true)).map(b -> w.with(q.with(b), fresh.stream())).toList()));
      }
      if (known.get().holds == isNot){ return Optional.of(new Stops()); }
      IntStream.range(0, open.size()).forEach(i -> map.put(open.get(i), List.of(known.get().witness.get(i).token())));
      return Optional.empty();
    }
    ///Any reading of the line gives the same value.
    private boolean isResult(List<List<Token>> lines){
      var k= lines.size() > 1 ? Optional.<Integer>empty() : at(lines.getFirst(), "≡");
      return k.isPresent() && k.get() == lines.getFirst().size() - 2 && !hasUnknown(lines.getFirst().subList(0, k.get()));
    }
    private Verdict asks(List<Token> call, List<List<Token>> outcomes){
      return new Asks(outcomes.stream().flatMap(o -> declared(call, o).map(w -> {
        var families= families(o.stream());
        var own= vars(o.stream(), families).filter(v -> v.primes >= unbound).toList();
        var fresh= fresh(own, w.used);
        var names= IntStream.range(0, own.size()).boxed().collect(Collectors.toMap(own::get, i -> List.of(fresh.get(i).token())));
        var value= new Run(goal, new Case(c.section, List.of(), List.of(), List.of(), families), w);
        value.map.putAll(names);
        return w.with(new Outcome(state, call, value.renamed(o), outcomes.size(), goal.depth), fresh.stream());
      })).toList());
    }
    ///When only a more specific call declares the outcome, this call has to be that one.
    private Stream<World> declared(List<Token> call, List<Token> outcome){
      var from= headsOf.get(kinds(call)).stream().filter(h -> canMeet(outcome(h), outcome)).map(Cases::call).toList();
      if (from.stream().anyMatch(h -> kinds(h).equals(kinds(call)) || forms.isAlways(call, h))){ return Stream.of(w); }
      return outcome.isEmpty() ? Stream.of(w) : from.stream().map(h -> {
        var own= vars(h.stream(), families(h.stream())).toList();
        var fresh= fresh(own, w.used);
        var names= IntStream.range(0, own.size()).boxed().collect(Collectors.toMap(i -> own.get(i).token().text(), i -> fresh.get(i).token()));
        var line= equal(call, h.stream().map(t -> names.getOrDefault(t.text(), t)).toList());
        return w.with(new Condition(Optional.empty(), "", List.of(line), fresh, true, false, goal.depth), fresh.stream());
      });
    }
    ///The outcomes that the Todos and the Defines of the call declare.
    private List<List<Token>> outcomes(List<Token> call){
      var res= new LinkedHashMap<String,List<Token>>();
      for (var h : headsOf.computeIfAbsent(kinds(call), _ -> heads.stream().filter(h -> canBeEqual(call(h), call) && !outcome(h).isEmpty()).toList())){
        var ts= h.stream().map(Cases::open).toList();
        var run= new Run(goal, new Case(c.section, List.of(), List.of(), List.of(), families(ts.stream())), w);
        var isBound= kinds(call(h)).equals(kinds(call)) && run.bind(call(ts), call);
        var o= isBound ? run.renamed(outcome(ts)) : outcome(ts);
        res.putIfAbsent(o.stream().map(t -> t instanceof Token.Meta m && m.primes() >= unbound ? m.nonTerminal() : t.text()).collect(Collectors.joining(" ")), o);
      }
      var all= List.copyOf(res.values());
      res.values().removeIf(o -> all.stream().anyMatch(x -> isWider(x, o)));
      if (!res.isEmpty() && goal.cases.stream().flatMap(x -> x.rows.stream()).anyMatch(r -> isAboutUndefined(r, call))){ res.put("", List.of()); }
      return List.copyOf(res.values());
    }
    ///The first outcome is only one metavariable, and its nonterminal has the texts of the second one.
    private boolean isWider(List<Token> a, List<Token> b){
      if (a == b || a.size() != 2 || !(a.getLast() instanceof Token.Meta) || !canMeet(a, b)){ return false; }
      return b.size() != 2 || !(b.getLast() instanceof Token.Meta) || !forms.isAlways(a.subList(1, 2), b.subList(1, 2)) && forms.isAlways(b.subList(1, 2), a.subList(1, 2));
    }
    private boolean isAboutUndefined(Row r, List<Token> call){
      var line= r.lines.getFirst();
      if (r.isFormal || !isNot(line)){ return false; }
      var body= body(line);
      return canBeEqual(isUndefined(line) ? body(body) : body, call);
    }
  }
  private static List<Var> fresh(List<Var> open, Set<String> used){
    var names= new HashMap<String,Integer>();
    var all= new HashSet<>(used);
    return open.stream().map(v -> {
      var isResult= v.index.length() > 2;
      var primes= names.computeIfAbsent(isResult ? v.name() : v.base(), _ -> IntStream.iterate(v.primes % unbound, i -> i + 1).filter(i -> all.add(new Var(v.nonTerminal, i, "").base())).findFirst().getAsInt());
      return new Var(v.nonTerminal, primes, isResult ? "" : v.index);
    }).toList();
  }
  ///An empty text when nothing has to be searched. No text when a condition can not be written.
  private Optional<String> story(List<Atom> atoms, Optional<String> difference){
    var facts= new LinkedHashSet<String>();
    for (int i= 0; i < atoms.size(); i += 1){
      if (atoms.get(i) instanceof Condition q && q.state.isEmpty() && !isFree(q)){
        var f= q.holds ? Optional.of(q.lines.stream().map(l -> l.isEmpty() ? "A .." : "A fact "+text(l)).collect(Collectors.joining("\n"))) : not(q.lines, q.witness);
        if (f.isEmpty()){ return Optional.empty(); }
        facts.add(f.get());
      }
      var a= atoms.get(i);
      var others= a instanceof Condition q ? only(q, atoms) : Stream.<Optional<String>>of();
      for (var f : Stream.concat(others, atoms.subList(i + 1, atoms.size()).stream().map(b -> different(a, b))).toList()){
        if (f.isEmpty()){ return Optional.empty(); }
        facts.addAll(f.get().isEmpty() ? List.of() : List.of(f.get()));
      }
    }
    difference.ifPresent(facts::add);
    if (!facts.isEmpty()){ invariants(atoms).forEach(facts::add); }
    return Optional.of(facts.isEmpty() ? "" : "Story:\n"+String.join("\n", facts)+"\nB action $none\nC after 1 < 0 holds");
  }
  ///Two texts about the same state that say different things are different. The same call has only one outcome.
  private Optional<String> different(Atom a, Atom b){
    if (a instanceof Outcome o && b instanceof Outcome p){ return Optional.of(o.state.equals(p.state) && canBeEqual(o.call, p.call) ? "A fact "+text(o.call)+" ≠ "+text(p.call) : ""); }
    var o= fact(a);
    var p= fact(b);
    var x= o.lines.getFirst();
    var y= p.lines.getFirst();
    if (o.state.isEmpty() || !o.state.equals(p.state) || !o.holds && !p.holds){ return Optional.of(""); }
    if (o.holds != p.holds){ return canBeEqual(x, y) ? not(List.of(equal(o.holds ? y : x, o.holds ? x : y)), (o.holds ? p : o).witness) : Optional.of(""); }
    if (outcome(x).isEmpty() && outcome(y).isEmpty() || !canBeEqual(call(x), call(y))){ return Optional.of(""); }
    var canMeet= canMeet(outcome(x), outcome(y));
    if (key(call(x)).equals(key(call(y)))){ return canMeet ? Optional.of("A fact "+text(equality(outcome(x), "=", outcome(y)))) : Optional.empty(); }
    var calls= equal(call(x), call(y));
    return not(canMeet ? List.of(calls, equality(outcome(x), "≠", outcome(y))) : List.of(calls), List.of());
  }
  private static Condition fact(Atom a){ return switch(a){
    case Condition q -> q;
    case Outcome o -> new Condition(Optional.of(o.state), "", List.of(Stream.concat(o.call.stream(), o.outcome.stream()).toList()), List.of(), true, false, o.depth);
  }; }
  private static List<Token> equal(List<Token> a, List<Token> b){ return join(a, new Token.Reserved("=", null), b); }
  ///The other values that satisfy the condition, or that another fact about the same state gives.
  private Stream<Optional<String>> only(Condition q, List<Atom> atoms){
    var names= q.witness.stream().filter(v -> !v.isFamily()).map(v -> v.token().text()).toList();
    var later= atoms.subList(atoms.indexOf(q) + 1, atoms.size()).stream().map(Cases::fact);
    if (!q.isOnly || !q.holds || names.isEmpty() || later.noneMatch(o -> names(o.lines.stream().flatMap(List::stream)).anyMatch(names::contains))){ return Stream.of(); }
    if (q.state.isEmpty()){ return isResult(q) ? Stream.of() : Stream.of(noOther(q, q.lines)); }
    var line= q.lines.getFirst();
    var others= atoms.stream().map(Cases::fact).filter(o -> o.holds && o.state.equals(q.state) && !o.lines.equals(q.lines) && canBeEqual(line, o.lines.getFirst()));
    return others.map(o -> noOther(q, List.of(equal(line, o.lines.getFirst()))));
  }
  ///An operation has only one result.
  private static boolean isResult(Condition q){
    var line= q.lines.getFirst();
    return q.lines.size() == 1 && q.witness.size() == 1 && line.size() > 1 && line.get(line.size() - 2).is("≡") && line.getLast().text().equals(q.witness.getFirst().token().text());
  }
  private static List<Token> tuple(Stream<Var> vs){ return vs.<Token>flatMap(v -> Stream.of(new Token.Char("[", null), v.token(), new Token.Char("]", null))).toList(); }
  private Optional<String> noOther(Condition q, List<List<Token>> lines){
    var shift= 1 + lines.stream().flatMap(List::stream).mapToInt(t -> t instanceof Token.Meta m ? m.primes() : 0).max().getAsInt();
    var plain= q.witness.stream().filter(v -> !v.isFamily()).toList();
    var values= plain.stream().collect(Collectors.toMap(v -> new Var(v.nonTerminal, v.primes + shift, v.index), v -> v));
    var different= equality(tuple(plain.stream()), "≠", tuple(plain.stream().map(v -> new Var(v.nonTerminal, v.primes + shift, v.index))));
    return not(Stream.concat(lines.stream(), Stream.of(different)).toList(), q.witness, values);
  }
  private Optional<String> not(List<List<Token>> lines, List<Var> witness){ return not(lines, witness, Map.of()); }
  private Optional<String> not(List<List<Token>> lines, List<Var> witness, Map<Var,Var> values){
    var all= lines.stream().flatMap(List::stream).toList();
    var arguments= vars(all.stream(), families(all.stream())).filter(v -> !witness.contains(v)).toList();
    if (arguments.stream().anyMatch(Var::isFamily)){ return Optional.empty(); }
    var body= list(arguments)+":\n"+lines.stream().map(l -> l.isEmpty() ? "A .." : "A fact "+text(l)).collect(Collectors.joining("\n"));
    var name= terminologies.computeIfAbsent(body, _ -> IntStream.iterate(terminologies.size() + 1, i -> i + 1).mapToObj(i -> "gap"+i).filter(n -> !names.contains(n)).findFirst().get());
    return Optional.of("A fact not("+name+list(arguments.stream().map(v -> values.getOrDefault(v, v)).toList())+")");
  }
  private static String list(List<Var> arguments){ return arguments.isEmpty() ? "" : arguments.stream().map(v -> v.token().text()).collect(Collectors.joining(",", "(", ")")); }
  private static final String name= "gaps";
  static boolean isOwn(Section s){ return s.block().head().code().source().name().equals(name); }
  ///These sections are only inside of "not(..)", so no example of them is needed.
  static boolean isNegated(Section s){ return isOwn(s) && ((Story)s).head().getFirst().text().startsWith("gap"); }
  ///The metavariables in the conditions on the values: the other ones can have any value.
  private static Set<Var> chosen(Found g){ return g.atoms.stream().filter(a -> a.depth() == 0).flatMap(a -> a instanceof Condition q && q.state.isEmpty() ? vars(q.lines.stream().flatMap(List::stream), Set.of()) : Stream.of()).collect(Collectors.toSet()); }
  String call(Found g, Env env){ return text(value(g.call, chosen(g), env)); }
  ///The lines that a person needs to see the gap.
  List<String> lines(Found g, Env env){
    var chosen= chosen(g);
    return g.atoms.stream().filter(a -> a.depth() == 0).<List<Token>>mapMulti((a, out) -> {
      switch(a){
        case Outcome o when o.outcome.isEmpty() -> out.accept(not(around("hasOutcome", o.call)));
        case Outcome o when o.choices > 1 || vars(o.outcome.stream(), Set.of()).anyMatch(chosen::contains) -> out.accept(Stream.concat(o.call.stream(), o.outcome.stream()).toList());
        case Condition q when q.state.isPresent() && q.holds -> out.accept(q.lines.getFirst());
        case Condition q when q.state.isPresent() -> out.accept(not(q.lines.getFirst().stream().map(t -> t instanceof Token.Meta m && q.witness.contains(new Var(m.nonTerminal(), m.primes(), m.index())) ? new Token.Wild(m.nonTerminal(), null) : t).toList()));
        case Condition q when isFree(q) -> out.accept(q.holds ? q.lines.getFirst() : not(q.lines.getFirst()));
        default -> {}
      }
    }).map(ts -> text(value(ts, chosen, env))).distinct().toList();
  }
  private static List<Token> around(String character, List<Token> ts){ return Stream.of(List.of(new Token.Char(character, null), new Token.Char("(", null)), ts, List.of(new Token.Char(")", null))).<Token>flatMap(List::stream).toList(); }
  private static List<Token> not(List<Token> ts){ return around("not", ts); }
  private List<Token> value(List<Token> ts, Set<Var> chosen, Env env){
    var isAll= vars(ts.stream(), Set.of()).allMatch(v -> chosen.contains(v) || !v.index.matches("[0-9]*")) && ts.stream().noneMatch(t -> t instanceof Token.Wild);
    var all= isAll ? Pat.build(Pat.of(ts), env) : Optional.<Txt>empty();
    return all.map(this::tokens).orElseGet(() -> ts.stream().flatMap(t -> t instanceof Token.Meta m ? value(new Var(m.nonTerminal(), m.primes(), m.index()), t, chosen, env) : Stream.of(t)).toList());
  }
  private Stream<Token> value(Var v, Token t, Set<Var> chosen, Env env){ return chosen.contains(v) && env.get(v.name()) != null ? tokens(env.get(v.name())).stream() : Stream.of(t); }
  private List<Token> tokens(Txt t){ return lexer.of(Source.of("", t.toString()).line(0)); }
}
