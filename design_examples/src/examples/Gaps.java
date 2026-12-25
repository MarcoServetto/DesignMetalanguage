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
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import forms.CheckForms;
import forms.CheckForms.Forms;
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

///Searches a call of a Define for which no case applies. It chooses the outcomes of the calls that the cases do, one at a time,
///and follows only the choices where every case stops. The conditions on the values become a Story, so an example is a call with no case.
final class Gaps{
  ///The metavariables of a case, before they get a value, have this many more apostrophes.
  private static final int unbound= 1000;
  private static final int most= 60;
  ///How many Defines are read inside of each other.
  private static final int deepest= 1;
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
  ///The formal conditions have no state.
  record Condition(Optional<String> state, String key, List<List<Token>> lines, List<Var> witness, boolean holds, int depth) implements Atom{
    Condition with(boolean holds){ return new Condition(state, key, lines, witness, holds, depth); }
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
  private record Goal(List<Token> call, List<Token> outcome, String state, List<Case> cases, boolean holds, int depth){}
  record Gap(Section section, List<Token> call, List<Atom> atoms, String story){}
  private final Forms forms;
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
  private final List<Gap> gaps= new ArrayList<>();
  ///Each gap that can have an example, with its Story. A gap with no Story does not depend on any value.
  final Map<Gap,Optional<Story>> found= new LinkedHashMap<>();
  ///The design with the new Stories.
  final Design joined;
  Gaps(Design plain, Set<String> known){
    forms = new Forms(plain);
    lexer = new Lexer(plain.table());
    printer = new Printer(lexer);
    names = plain.table().names().keySet();
    this.known = known;
    user = plain.files().stream().flatMap(f -> f.sections().stream()).toList();
    imperative = imperative(plain);
    var conclusions= user.stream().<List<Token>>mapMulti((s, out) -> { if (s instanceof Notation n){ out.accept(n.conclusion()); } }).toList();
    free = user.stream().<List<Token>>mapMulti((s, out) -> { if (s instanceof Signature g && isRelation(g.text()) && conclusions.stream().noneMatch(c -> canBeEqual(g.text(), c))){ out.accept(left(g.text())); } }).toList();
    heads = user.stream().<List<Token>>mapMulti((s, out) -> {
      if (s instanceof Todo t){ out.accept(t.text()); }
      if (s instanceof Story t && isDefine(t)){ errors(t, new HashSet<>()).forEach(out); }
    }).toList();
    cases = Stream.concat(user.stream().filter(s -> s instanceof Story t && isDefine(t)).map(s -> of((Story)s, ((Story)s).head())), user.stream().flatMap(s -> s instanceof Story t && t.head().isEmpty() ? undefined(t) : Stream.of())).toList();
    todos = user.stream().<List<Token>>mapMulti((s, out) -> { if (s instanceof Todo t){ out.accept(t.text()); } }).toList();
    terms = user.stream().filter(s -> s.block().kind() == Kind.Terminology).map(s -> of((Story)s, ((Story)s).head())).toList();
    var calls= cases.stream().filter(c -> isDefine((Story)c.section) && Overlaps.characters(c.call).allMatch(known::contains)).toList();
    var done= new HashSet<List<String>>();
    calls.forEach(c -> { if (done.add(Overlaps.kinds(c.call))){ search(c.section, c.call.stream().map(Gaps::closed).toList(), cases); } });
    var forms= cases.stream().map(c -> new Case(c.section, c.call, List.of(), List.of(), c.families)).toList();
    user.stream().flatMap(s -> s instanceof Story t ? anyValues(t) : Stream.of()).filter(this::isWide).forEach(c -> {
      var first= calls.stream().filter(k -> canBeEqual(k.call, c)).findFirst();
      if (first.isPresent() && done.add(Overlaps.kinds(c))){ search(first.get().section, c, forms); }
    });
    var stories= gaps.stream().map(Gap::story).filter(t -> !t.isEmpty()).distinct().toList();
    joined = with(plain, Stream.concat(terminologies.entrySet().stream().map(e -> "Characters: "+e.getValue()+"\n\nTerminology "+e.getValue()+e.getKey()), stories.stream()).toList());
    var sections= joined.files().getLast().sections();
    var correct= Set.copyOf(CheckForms.correct(joined, sections));
    var own= sections.subList(sections.size() - stories.size(), sections.size());
    gaps.forEach(g -> { if (g.story.isEmpty()){ found.put(g, Optional.empty()); } });
    gaps.stream().filter(g -> !g.story.isEmpty()).forEach(g -> Optional.of(own.get(stories.indexOf(g.story))).filter(correct::contains).ifPresent(t -> found.put(g, Optional.of((Story)t))));
  }
  private static Design with(Design d, List<String> sections){ return Parser.of(Stream.concat(d.files().stream().map(Design.File::source), Stream.of(Source.of(name, String.join("\n\n", sections)))).toList()); }
  private static boolean isDefine(Story t){ return t.block().kind() == Kind.Define; }
  private Set<String> imperative(Design plain){
    var res= new HashSet<>(plain.table().with(Role.Module));
    res.addAll(List.of("returns", "throws", "hasOutcome"));
    user.stream().flatMap(s -> s instanceof Todo t ? Overlaps.characters(Overlaps.call(t.text())) : s instanceof Story t && isDefine(t) ? Overlaps.characters(Overlaps.call(t.head())) : Stream.of()).forEach(res::add);
    var formal= Stream.concat(plain.preface().sections().stream(), user.stream()).flatMap(s -> s instanceof Signature g ? Overlaps.characters(g.text()) : s instanceof Notation n ? Overlaps.characters(n.conclusion()) : Stream.of()).collect(Collectors.toSet());
    res.removeAll(formal);
    user.stream().flatMap(s -> s instanceof Todo t ? Overlaps.characters(Overlaps.outcome(t.text())) : s instanceof Story t && isDefine(t) ? Overlaps.characters(Overlaps.outcome(t.head())) : Stream.of()).filter(c -> !c.equals("returns") && !c.equals("throws")).forEach(res::remove);
    res.removeAll(Set.of("(", ")", "[", "]", "{", "}", ",", ";"));
    res.removeIf(c -> Builtin.isString(Txt.of(c)) || Builtin.isInteger(Txt.of(c)));
    Predicate<Story> isOpen= t -> t.steps().stream().anyMatch(p -> p.keyword().startsWith("action") || Overlaps.characters(p.tokens()).anyMatch(res::contains));
    while (user.stream().anyMatch(s -> s instanceof Story t && t.block().kind() == Kind.Terminology && isOpen.test(t) && res.addAll(Overlaps.characters(t.head()).filter(c -> !formal.contains(c)).toList()))){}
    return res;
  }
  ///The heads of a Define: an outcome that comes from another call is one of the outcomes of that call.
  private List<List<Token>> errors(Story t, Set<Story> done){
    var error= Overlaps.outcome(t.head());
    if (!done.add(t)){ return List.of(); }
    if (error.size() != 2 || !(error.getLast() instanceof Token.Meta)){ return List.of(t.head()); }
    var from= t.steps().stream().map(Step::tokens).filter(ts -> !ts.isEmpty() && text(Overlaps.outcome(ts)).equals(text(error))).findFirst();
    if (from.isEmpty()){ return List.of(t.head()); }
    var all= user.stream().flatMap(s -> s instanceof Todo o ? Stream.of(o.text()) : s instanceof Story o && isDefine(o) ? Stream.of(o.head()).filter(h -> canBeEqual(Overlaps.call(h), Overlaps.call(from.get()))).flatMap(_ -> errors(o, done).stream()) : Stream.of());
    return all.filter(h -> canBeEqual(Overlaps.call(h), Overlaps.call(from.get())) && Overlaps.outcome(h).stream().findFirst().filter(o -> o.is(error.getFirst().text())).isPresent()).map(h -> Stream.concat(Overlaps.call(t.head()).stream(), Overlaps.outcome(h).stream().map(o -> o instanceof Token.Meta m ? new Token.Meta(m.nonTerminal(), m.primes() + unbound, m.index(), null) : o)).toList()).toList();
  }
  private boolean canBeEqual(List<Token> a, List<Token> b){
    if (a.isEmpty() || b.isEmpty() || !Overlaps.canBeSame(a, b)){ return a.isEmpty() && b.isEmpty(); }
    return Overlaps.kinds(a).equals(Overlaps.kinds(b)) || canBeEqual.computeIfAbsent(List.of(Overlaps.kinds(a), Overlaps.kinds(b)), _ -> forms.canBeEqual(a, b));
  }
  ///Two outcomes that can be the same: maybe one of them is an operation, and the other one its result.
  private boolean canMeet(List<Token> a, List<Token> b){
    if (a.isEmpty() || b.isEmpty() || !a.getFirst().is(b.getFirst().text())){ return a.isEmpty() && b.isEmpty(); }
    return canBeEqual(a, b) || canBeReplaced.computeIfAbsent(List.of(Overlaps.kinds(a), Overlaps.kinds(b)), _ -> forms.canBeReplaced(a.subList(1, a.size()), b.subList(1, b.size())));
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
  ///The operation that the desugaring adds for an action with replacements has the metavariables of that action.
  private Stream<Step> inlined(Step p){
    if (!p.keyword().startsWith("action") || Overlaps.characters(p.tokens()).allMatch(known::contains)){ return Stream.of(p); }
    var call= text(Overlaps.call(p.tokens()));
    var added= user.stream().filter(s -> s instanceof Story t && isDefine(t) && text(Overlaps.call(t.head())).equals(call)).map(s -> ((Story)s).steps()).findFirst();
    if (added.isEmpty()){ return Stream.of(p); }
    var last= added.get().getLast();
    return Stream.concat(added.get().stream().limit(added.get().size() - 1), Stream.of(new Step(p.line(), p.stage(), p.keyword(), p.undefinedError(), Stream.concat(Overlaps.call(last.tokens()).stream(), Overlaps.outcome(p.tokens()).stream()).toList(), last.condition())));
  }
  private Case of(Story t, List<Token> head){
    var rows= new ArrayList<Row>();
    var steps= t.steps().stream().flatMap(this::inlined).toList();
    for (int i= 0; i < steps.size(); i += 1){
      var p= steps.get(i);
      var isSequence= i + 1 < steps.size() && steps.get(i + 1).keyword().equals("..");
      var lines= steps.subList(i, isSequence ? i + 3 : i + 1).stream().map(s -> s.tokens().stream().map(Gaps::open).toList()).toList();
      if (isSequence){ i += 2; }
      if (p.keyword().equals("after") || p.tokens().getFirst().is("$none")){ continue; }
      rows.add(new Row(p.keyword().startsWith("action"), Overlaps.characters(p.tokens()).noneMatch(imperative::contains), lines));
    }
    var call= Overlaps.call(head).stream().map(Gaps::open).toList();
    var all= Stream.concat(call.stream(), rows.stream().flatMap(r -> r.lines.stream()).flatMap(List::stream));
    return new Case(t, call, Overlaps.outcome(head).stream().map(Gaps::open).toList(), sorted(call, rows), families(Stream.concat(all, Overlaps.outcome(head).stream().map(Gaps::open))));
  }
  ///The facts of one state have no order: the condition that gives a value to an argument of a call goes before that call.
  private static List<Row> sorted(List<Token> call, List<Row> rows){
    var res= new ArrayList<Row>();
    for (var r : rows){
      var from= IntStream.range(0, res.size()).filter(i -> res.get(i).isAction).map(i -> i + 1).max().orElse(0);
      var at= !r.isFormal ? res.size() : IntStream.range(from, res.size()).filter(i -> !res.get(i).isFormal && isFirst(call, res.subList(0, i), res.get(i), r)).findFirst().orElse(res.size());
      res.add(at, r);
    }
    return List.copyOf(res);
  }
  ///The condition computes, from what is known before the call, a metavariable of the call.
  private static boolean isFirst(List<Token> call, List<Row> before, Row r, Row condition){
    var known= Stream.concat(names(call.stream()), before.stream().flatMap(b -> names(b.lines.stream().flatMap(List::stream)))).toList();
    var needed= names(Overlaps.call(r.lines.getFirst()).stream()).filter(v -> !known.contains(v)).toList();
    var line= condition.lines.getFirst();
    var k= Brackets.outside(line, "≡");
    if (condition.lines.size() > 1 || k.isEmpty()){ return false; }
    var sides= List.of(line.subList(0, k.getAsInt()), line.subList(k.getAsInt() + 1, line.size()));
    return IntStream.range(0, 2).anyMatch(i -> sides.get(i).size() == 1 && names(sides.get(i).stream()).anyMatch(needed::contains) && names(sides.get(1 - i).stream()).allMatch(known::contains));
  }
  private static Stream<String> names(Stream<Token> ts){ return ts.filter(t -> t instanceof Token.Meta).map(Token::text); }
  private static Set<String> families(Stream<Token> ts){ return ts.filter(t -> t instanceof Token.Meta m && !m.index().matches("[0-9]*")).map(t -> new Var(((Token.Meta)t).nonTerminal(), ((Token.Meta)t).primes(), "").base()).collect(Collectors.toSet()); }
  private static Token open(Token t){ return t instanceof Token.Meta m ? new Token.Meta(m.nonTerminal(), m.primes() + unbound, variable.matcher(m.index()).replaceAll("?$0"), null) : t; }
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
    return IntStream.range(0, all.size()).filter(i -> names(Overlaps.call(all.get(i)).stream()).noneMatch(names(all.subList(0, i).stream().flatMap(List::stream)).toList()::contains)).mapToObj(i -> Overlaps.call(all.get(i)));
  }
  ///A call that a Define or a Story does can have a form that no Define has.
  private boolean isWide(List<Token> call){ return !isNot(call) && Overlaps.characters(call).anyMatch(imperative::contains) && call.stream().noneMatch(t -> t instanceof Token.Wild || t instanceof Token.Reserved) && todos.stream().noneMatch(t -> canBeEqual(Overlaps.call(t), call)) && cases.stream().noneMatch(c -> canBeEqual(c.call, call) && forms.isAlways(call, c.call)); }
  private void search(Section section, List<Token> call, List<Case> cases){
    var goal= new Goal(call, List.of(), "", cases.stream().filter(c -> canBeEqual(c.call, call)).toList(), false, 0);
    fuel = 3000;
    explore(section, call, List.of(goal), new World(List.of(), vars(call.stream(), families(call.stream())).map(Var::base).collect(Collectors.toSet())), gaps.size() + most);
  }
  ///What a world says stays true in the worlds that say more, so a case that stops is not read again.
  private void explore(Section section, List<Token> call, List<Goal> goals, World w, int most){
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
      open.add(new Goal(g.call, g.outcome, g.state, left.stream().map(g.cases::get).toList(), g.holds, g.depth));
      asks.add((Asks)all.get(left.getFirst()));
    }
    if (asks.isEmpty()){ story(w.atoms).ifPresent(s -> gaps.add(new Gap(section, call, w.atoms, s))); return; }
    asks.getFirst().worlds.forEach(x -> explore(section, call, Stream.concat(open.stream(), goal(x.atoms.getLast()).filter(_ -> x.atoms.getLast().depth() < deepest).stream()).toList(), x, most));
  }
  ///What the design says about one text: nothing is known about a Todo.
  private Optional<Goal> goal(Atom a){
    var goal= switch(a){
      case Outcome o -> new Goal(o.call, o.outcome, o.state, todos.stream().anyMatch(t -> canBeEqual(Overlaps.call(t), o.call)) ? List.of() : cases.stream().filter(c -> canBeEqual(c.call, o.call)).toList(), !o.outcome.isEmpty(), o.depth + 1);
      case Condition q when q.state.isPresent() -> new Goal(q.lines.getFirst(), List.of(), q.state.get(), terms.stream().filter(c -> canBeEqual(c.call, q.lines.getFirst())).toList(), q.holds, q.depth + 1);
      case Condition q -> new Goal(List.of(), List.of(), "", List.of(), false, 0);
    };
    return goal.cases.isEmpty() ? Optional.empty() : Optional.of(goal);
  }
  ///One case in one world: which line stops it, or what the world still has to say.
  private final class Run{
    private final Goal goal;
    private final Case c;
    private final World w;
    private final Map<Var,List<Token>> map= new HashMap<>();
    private final List<List<Token>> pending= new ArrayList<>();
    private String state;
    Run(Goal goal, Case c, World w){
      this.goal = goal;
      this.c = c;
      this.w = w;
      state = goal.state;
    }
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
      if (r.lines.size() > 1){ return Optional.of(new Applies()); }
      var line= r.lines.getFirst();
      var isNot= isNot(line);
      var isAny= isNot && line.get(2).is("hasOutcome") || line.getFirst().is("hasOutcome");
      var body= isAny ? body(isNot ? body(line) : line) : isNot ? body(line) : line;
      var call= renamed(Overlaps.call(body));
      var known= isOpen(call) ? Optional.<List<Token>>empty() : w.atoms.stream().flatMap(a -> a instanceof Outcome o && o.state.equals(state) && key(o.call).equals(key(call)) ? Stream.of(o.outcome) : Stream.of()).findFirst();
      if (known.isEmpty()){
        var outcomes= outcomes(call);
        if (!pending.isEmpty() && (outcomes.size() > 1 || isOpen(call))){
          var v= resolved();
          return v.isPresent() ? v : row(r);
        }
        if (!outcomes.isEmpty() && !isOpen(call)){ return Optional.of(outcomes.size() > 1 && isGuessed(call) ? new Applies() : asks(call, outcomes)); }
        var v= r.isAction && outcomes.isEmpty() ? Optional.<Verdict>empty() : condition(Optional.of(state), List.of(named(body)), isNot);
        if (r.isAction){ state += key(call)+"\n"; }
        return v;
      }
      if (r.isAction){ state += key(call)+"\n"; }
      var isStopped= isAny ? known.get().isEmpty() != isNot : isNot ? !excludes(Overlaps.outcome(body), known.get()) : known.get().isEmpty() || !isOutcome(Overlaps.outcome(body), known.get());
      return isStopped ? Optional.of(new Stops()) : Optional.empty();
    }
    ///The state gave this value, maybe between many ones: another one can have another outcome.
    private boolean isGuessed(List<Token> call){
      var guessed= w.atoms.stream().flatMap(a -> a instanceof Condition q && q.state.isPresent() ? q.witness.stream() : Stream.of()).toList();
      return vars(call.stream(), Set.of()).anyMatch(guessed::contains);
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
      if (Overlaps.kinds(pattern).equals(Overlaps.kinds(outcome)) && pattern.stream().allMatch(t -> t instanceof Token.Char)){ return false; }
      pending.add(Gaps.not(equality(outcome, pattern)));
      return true;
    }
    private List<Token> equality(List<Token> a, List<Token> b){
      var from= a.getFirst().is("returns") || a.getFirst().is("throws") ? 1 : 0;
      return Stream.of(a.subList(from, a.size()), List.of(new Token.Reserved("=", null)), b.subList(from, b.size())).<Token>flatMap(List::stream).toList();
    }
    private boolean isOutcome(List<Token> pattern, List<Token> outcome){
      if (canBeEqual(renamed(pattern), outcome)){ return bind(pattern, outcome); }
      if (!canMeet(renamed(pattern), outcome)){ return false; }
      pending.add(equality(outcome, pattern).stream().map(t -> t instanceof Token.Reserved ? new Token.Char("≡", null) : t).toList());
      return true;
    }
    ///The metavariables of the pattern are the ones of the text, or an equality has to hold.
    private boolean bind(List<Token> pattern, List<Token> ts){
      if (!canBeEqual(pattern, ts)){ return false; }
      if (Overlaps.kinds(pattern).equals(Overlaps.kinds(ts)) && IntStream.range(0, ts.size()).allMatch(i -> bind(pattern.get(i), ts.get(i)))){ return true; }
      var isOne= pattern.size() == 2 && pattern.getLast() instanceof Token.Meta m && isOpen(pattern) && forms.isAlways(ts.subList(1, ts.size()), List.of(m));
      if (isOne){ map.put(var((Token.Meta)pattern.getLast(), c.families), ts.subList(1, ts.size())); return true; }
      var value= renamed(pattern);
      if (!canBeEqual(value, ts)){ return false; }
      if (!key(value).equals(key(ts))){ pending.add(equality(ts, pattern)); }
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
    private boolean bind(Var v, Var to){ return List.of(to.token()).equals(map.computeIfAbsent(v, _ -> List.of(to.token()))); }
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
      var old= Map.copyOf(map);
      IntStream.range(0, open.size()).forEach(i -> map.put(open.get(i), List.of(new Var("?"+i, 0, fresh.get(i).index).token())));
      var key= lines.stream().map(l -> renamed(l).stream().map(t -> t instanceof Token.Wild q ? "?"+q.nonTerminal() : t.text()).collect(Collectors.joining(" "))).collect(Collectors.joining("\n"));
      map.clear();
      map.putAll(old);
      IntStream.range(0, open.size()).forEach(i -> map.put(open.get(i), List.of(fresh.get(i).token())));
      var known= w.atoms.stream().flatMap(a -> a instanceof Condition q && q.state.equals(at) && q.key.equals(key) ? Stream.of(q) : Stream.of()).findFirst();
      if (known.isEmpty()){
        var q= new Condition(at, key, lines.stream().map(this::renamed).toList(), fresh, true, goal.depth);
        return Optional.of(new Asks((isCertain ? Stream.of(true) : Stream.of(false, true)).map(b -> w.with(q.with(b), fresh.stream())).toList()));
      }
      if (known.get().holds == isNot){ return Optional.of(new Stops()); }
      IntStream.range(0, open.size()).forEach(i -> map.put(open.get(i), List.of(known.get().witness.get(i).token())));
      return Optional.empty();
    }
    private Verdict asks(List<Token> call, List<List<Token>> outcomes){
      return new Asks(outcomes.stream().map(o -> {
        var families= families(o.stream());
        var own= vars(o.stream(), families).filter(v -> v.primes >= unbound).toList();
        var fresh= fresh(own, w.used);
        var names= IntStream.range(0, own.size()).boxed().collect(Collectors.toMap(own::get, i -> List.of(fresh.get(i).token())));
        var value= new Run(goal, new Case(c.section, List.of(), List.of(), List.of(), families), w);
        value.map.putAll(names);
        return w.with(new Outcome(state, call, value.renamed(o), outcomes.size(), goal.depth), fresh.stream());
      }).toList());
    }
    ///The outcomes that the Todos and the Defines of the call declare.
    private List<List<Token>> outcomes(List<Token> call){
      var res= new LinkedHashMap<String,List<Token>>();
      for (var h : headsOf.computeIfAbsent(Overlaps.kinds(call), _ -> heads.stream().filter(h -> canBeEqual(Overlaps.call(h), call) && !Overlaps.outcome(h).isEmpty()).toList())){
        var ts= h.stream().map(Gaps::open).toList();
        var run= new Run(goal, new Case(c.section, List.of(), List.of(), List.of(), families(ts.stream())), w);
        var isBound= Overlaps.kinds(Overlaps.call(h)).equals(Overlaps.kinds(call)) && run.bind(Overlaps.call(ts), call);
        var o= isBound ? run.renamed(Overlaps.outcome(ts)) : Overlaps.outcome(ts);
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
      var primes= names.computeIfAbsent(v.base(), _ -> IntStream.iterate(v.primes % unbound, i -> i + 1).filter(i -> all.add(new Var(v.nonTerminal, i, "").base())).findFirst().getAsInt());
      return new Var(v.nonTerminal, primes, v.index);
    }).toList();
  }
  ///An empty text when nothing has to be searched. No text when a condition can not be written.
  private Optional<String> story(List<Atom> atoms){
    var facts= new LinkedHashSet<String>();
    for (int i= 0; i < atoms.size(); i += 1){
      if (atoms.get(i) instanceof Condition q && q.state.isEmpty() && !isFree(q)){
        var f= q.holds ? Optional.of(q.lines.stream().map(l -> l.isEmpty() ? "A .." : "A fact "+text(l)).collect(Collectors.joining("\n"))) : not(q.lines, q.witness);
        if (f.isEmpty()){ return Optional.empty(); }
        facts.add(f.get());
      }
      for (var b : atoms.subList(i + 1, atoms.size())){
        var f= different(atoms.get(i), b);
        if (f.isEmpty()){ return Optional.empty(); }
        facts.addAll(f.get().isEmpty() ? List.of() : List.of(f.get()));
      }
    }
    return Optional.of(facts.isEmpty() ? "" : "Story:\n"+String.join("\n", facts)+"\nB action $none\nC after 1 < 0 holds");
  }
  ///Two texts about the same state that say different things are different.
  private Optional<String> different(Atom a, Atom b){
    if (a instanceof Outcome o && b instanceof Outcome p && o.state.equals(p.state) && canBeEqual(o.call, p.call)){ return Optional.of("A fact "+text(o.call)+" ≠ "+text(p.call)); }
    if (a instanceof Condition o && b instanceof Condition p && o.state.isPresent() && o.state.equals(p.state) && o.holds != p.holds && canBeEqual(o.lines.getFirst(), p.lines.getFirst())){
      var no= o.holds ? p : o;
      var yes= o.holds ? o : p;
      return not(List.of(Stream.of(no.lines.getFirst(), List.of(new Token.Reserved("=", null)), yes.lines.getFirst()).<Token>flatMap(List::stream).toList()), no.witness);
    }
    return Optional.of("");
  }
  private Optional<String> not(List<List<Token>> lines, List<Var> witness){
    var all= lines.stream().flatMap(List::stream).toList();
    var arguments= vars(all.stream(), families(all.stream())).filter(v -> !witness.contains(v)).toList();
    if (arguments.stream().anyMatch(Var::isFamily)){ return Optional.empty(); }
    var list= arguments.isEmpty() ? "" : arguments.stream().map(v -> v.token().text()).collect(Collectors.joining(",", "(", ")"));
    var body= list+":\n"+lines.stream().map(l -> l.isEmpty() ? "A .." : "A fact "+text(l)).collect(Collectors.joining("\n"));
    var name= terminologies.computeIfAbsent(body, _ -> IntStream.iterate(terminologies.size() + 1, i -> i + 1).mapToObj(i -> "gap"+i).filter(n -> !names.contains(n)).findFirst().get());
    return Optional.of("A fact not("+name+list+")");
  }
  private static final String name= "gaps";
  ///The new sections are only inside of "not(..)", so no example of them is needed.
  static boolean isOwn(Section s){ return s.block().head().code().source().name().equals(name); }
  ///The metavariables in the conditions on the values: the other ones can have any value.
  private static Set<Var> chosen(Gap g){ return g.atoms.stream().filter(a -> a.depth() == 0).flatMap(a -> a instanceof Condition q && q.state.isEmpty() ? vars(q.lines.stream().flatMap(List::stream), Set.of()) : Stream.of()).collect(Collectors.toSet()); }
  String call(Gap g, Env env){ return text(value(g.call, chosen(g), env)); }
  ///The lines that a person needs to see the gap.
  List<String> lines(Gap g, Env env){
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
