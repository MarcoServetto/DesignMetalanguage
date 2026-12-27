package examples;

import static message.Message.disp;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import examples.RunWorld.*;
import forms.CheckForms;
import forms.Desugared;
import forms.Language;
import message.Code;
import message.DesignError;
import message.DesignErrors.Collector;
import model.Block;
import model.Design;
import model.Kind;
import model.Section;
import model.Section.*;
import model.Source;
import model.Table.Role;
import model.Token;
import parser.Brackets;
import parser.Conditions;
import parser.Lexer;
import printer.Printer;

///Checks the Stories with actions: each action goes as one of the Defines of its operation, down to the operations of the Todos.
///Nothing is known about a Todo, except what the Stories about its action say.
public final class Runs{
  static void main(String[] args){ main.Folder.run(args, Runs::of); }
  public static String of(Design d){
    var res= new FutureTask<String>(() -> new Runs(d).report());
    new Thread(null, res, "runs", 1L << 29).start();
    try{ return res.get(); }
    catch (ExecutionException e){ if (e.getCause() instanceof RuntimeException r){ throw r; } throw new Error(e); }
    catch (InterruptedException e){ throw new Error(e); }
  }
  ///A line, or the three lines of a sequence.
  private record Line(String keyword, List<List<Token>> rows){
    List<Token> text(){ return rows.getFirst(); }
    boolean isFact(){ return keyword.endsWith("fact"); }
    boolean isAfter(){ return keyword.equals("after") || keyword.equals("require"); }
  }
  ///What a Story says about one action of a Todo, or about each state when the action is "$none".
  private record Law(Story origin, List<Line> facts, List<Token> action, List<Line> afters){}
  ///The condition must hold in every example of the world. There is no line when the run only needs an example.
  private record Check(RunWorld world, List<List<Token>> condition, List<Token> line, String unread){}
  private record Found(RunWorld world, Optional<Known> known){}
  ///The answer needs the result of this call in this state.
  private static final class Needs extends RuntimeException{
    private static final long serialVersionUID= 1L;
    final int state;
    final transient List<Token> call;
    Needs(int state, List<Token> call){ super(null, null, false, false); this.state = state; this.call = call; }
  }
  private int steps= 0;
  ///The searches of one Story without examples, a longer one counts more.
  private int lost= 0;
  private static final int mostLost= 16;
  private int count= 0;
  ///The steps to write the runs of one Story.
  private static final int longest= 3_000;
  private static final int mostRuns= 12;
  private static final int most= 40;
  private static final int rounds= 3;
  private static final int deepest= 8;
  ///A Search with more examples has decided.
  private static final int enough= 200;
  private static final List<String> outcomes= List.of("returns", "throws");
  private final Map<String,List<List<Token>>> ofOutcomes;
  private final Set<String> names;
  private final Printer printer;
  private final Lexer lexer;
  private final Language language;
  private final CheckForms forms;
  private final Map<Section,Section> origin= new LinkedHashMap<>();
  private final List<Section> sections;
  private final List<Story> defines;
  private final List<Story> terms;
  private final List<List<Token>> todos;
  ///The characters of the texts that depend on the state.
  private final Set<String> imperative= new HashSet<>();
  private final List<Law> laws;
  private final List<Law> invariants;
  private final Engine engine;
  private final Sampler sampler;
  private final List<Story> tests= new ArrayList<>();
  ///The Defines, and each Terminology with a line about one of these sections.
  private final List<Story> checked= new ArrayList<>();
  ///The runs of a Story, and what must hold in each one.
  private final Map<RunWorld,List<Check>> checks= new LinkedHashMap<>();
  ///The checks that can only find an error.
  private final Set<Check> others= new HashSet<>();
  private final Collector errors= new Collector();
  private Runs(Design d){
    names = d.table().names().keySet();
    var grammar= d.files().stream().flatMap(f -> f.sections().stream()).<Productions>mapMulti((s, out) -> { if (s instanceof Grammar g){ g.rules().forEach(r -> { if (r instanceof Productions p){ out.accept(p); } }); } }).toList();
    ofOutcomes = grammar.stream().filter(p -> p.alternatives().stream().allMatch(a -> outcomes.contains(a.getFirst().text()))).collect(Collectors.toMap(Productions::nonTerminal, Productions::alternatives, (a, b) -> Stream.concat(a.stream(), b.stream()).toList()));
    var named= d.files().stream().flatMap(f -> f.sections().stream()).<String>mapMulti((s, out) -> { if (s instanceof Grammar g){ g.rules().forEach(r -> { if (r instanceof Naming n){ n.names().forEach(x -> out.accept(x.text())); } }); } });
    var plain= Desugared.of(d);
    var design= plain.design();
    lexer = new Lexer(design.table());
    printer = new Printer(lexer);
    language = Language.of(design);
    forms = CheckForms.reading(design);
    plain.origin().forEach((s, old) -> outcome(s).forEach(o -> origin.put(o, old)));
    sections = List.copyOf(origin.keySet());
    todos = sections.stream().<List<Token>>mapMulti((s, out) -> { if (s instanceof Todo t){ out.accept(t.text()); } }).toList();
    defines = stories(Kind.Define);
    Stream.concat(todos.stream(), defines.stream().map(Story::head)).forEach(ts -> characters(call(ts)).forEach(imperative::add));
    imperative.addAll(design.table().with(Role.Module));
    var signatures= Stream.concat(Stream.of(design.preface()), design.files().stream()).flatMap(f -> f.sections().stream()).flatMap(s -> s instanceof Signature g ? characters(g.text()) : Stream.of());
    var formal= Stream.of(named, signatures, grammar.stream().flatMap(p -> characters(p.tokens()))).flatMap(x -> x).collect(Collectors.toSet());
    imperative.removeAll(formal);
    var terminology= stories(Kind.Terminology);
    for (int size= -1; size < imperative.size();){
      size = imperative.size();
      terminology.stream().filter(t -> t.steps().stream().anyMatch(p -> isState(p.tokens()))).forEach(t -> characters(t.head()).filter(c -> !formal.contains(c)).forEach(imperative::add));
    }
    terms = terminology.stream().filter(t -> isState(t.head())).toList();
    checked.addAll(defines);
    for (int size= -1; size < checked.size();){
      size = checked.size();
      checked.addAll(terms.stream().filter(t -> !checked.contains(t) && t.steps().stream().map(Step::tokens).filter(ts -> !ts.isEmpty()).anyMatch(this::isChecked)).toList());
    }
    var all= stories(Kind.Story).stream().map(this::law).flatMap(Optional::stream).collect(Collectors.partitioningBy(l -> isNone(l.action)));
    invariants = all.get(true);
    laws = all.get(false);
    var random= new Random(0);
    engine = new Engine(new Compiler(new Design(design.table(), design.preface(), List.of(new Design.File(Source.of("run", ""), sections.stream().flatMap(this::formal).toList())))), random, false);
    sampler = new Sampler(engine, random);
    IntStream.rangeClosed(1, rounds).forEach(sampler::grow);
  }
  ///What the search needs: the lines about the state are there only for their numbers and strings.
  private Stream<Section> formal(Section s){
    return switch(s){
      case Todo _ -> Stream.of();
      case Story t when defines.contains(t) || terms.contains(t) -> Stream.of(new Story(section(Kind.Story, List.of(), List.of(), List.of()).block(), List.of(), List.of(), t.steps()));
      default -> Stream.of(s);
    };
  }
  ///A NonTerminal of outcomes, like "returns [Bytes] | throws noFile", stands for one section for each of its outcomes.
  private Stream<Section> outcome(Section s){
    var all= tokens(s).stream().<Token.Meta>mapMulti((t, out) -> { if (t instanceof Token.Meta m){ out.accept(m); } }).toList();
    var found= all.stream().filter(m -> ofOutcomes.containsKey(m.nonTerminal())).findFirst();
    if (found.isEmpty()){ return Stream.of(s); }
    var last= 1 + all.stream().mapToInt(Token.Meta::primes).max().getAsInt();
    return ofOutcomes.get(found.get().nonTerminal()).stream().flatMap(o -> outcome(replaced(s, found.get().text(), o.stream().map(t -> t instanceof Token.Meta m ? new Token.Meta(m.nonTerminal(), m.primes() + last, m.index(), m.at()) : t).toList())));
  }
  private static List<Token> tokens(Section s){
    return switch(s){ case Todo t -> t.text(); case Story t -> Stream.concat(t.head().stream(), t.steps().stream().flatMap(p -> p.tokens().stream())).toList(); default -> List.of(); };
  }
  private static Section replaced(Section s, String name, List<Token> with){
    return switch(s){
      case Todo t -> new Todo(t.block(), replaced(t.text(), name, with));
      case Story t -> new Story(t.block(), replaced(t.head(), name, with), t.rejected(), t.steps().stream().map(p -> new Step(p.line(), p.stage(), p.keyword(), p.undefinedError(), replaced(p.tokens(), name, with), p.condition(), p.during())).toList());
      default -> throw new AssertionError();
    };
  }
  private static List<Token> replaced(List<Token> ts, String name, List<Token> with){ return ts.stream().flatMap(t -> t.is(name) ? with.stream() : Stream.of(t)).toList(); }
  private List<Story> stories(Kind k){ return sections.stream().<Story>mapMulti((s, out) -> { if (s instanceof Story t && t.block().kind() == k){ out.accept(t); } }).toList(); }
  private static Stream<String> characters(List<Token> ts){ return ts.stream().filter(t -> t instanceof Token.Char && !",()[]{}".contains(t.text())).map(Token::text); }
  private boolean isState(List<Token> ts){ return ts.stream().anyMatch(t -> imperative.contains(t.text())); }
  private static boolean isNone(List<Token> ts){ return ts.size() == 1 && ts.getFirst().is("$none"); }
  private String text(List<Token> ts){ return ts.isEmpty() ? "" : printer.text(ts); }
  private static List<Token> call(List<Token> ts){ return ts.subList(0, Brackets.outcome(ts)); }
  private static String kind(List<Token> ts){ return Brackets.outcome(ts) == ts.size() ? "holds" : ts.get(Brackets.outcome(ts)).text(); }
  private static List<Token> value(List<Token> ts){ return ts.subList(Math.min(Brackets.outcome(ts) + 1, ts.size()), ts.size()); }
  private static List<Token> not(List<Token> ts){ return Stream.of(List.of(RunWorld.character("not"), RunWorld.character("(")), ts, List.of(RunWorld.character(")"))).flatMap(List::stream).toList(); }
  private static boolean isNot(List<Token> ts){ return ts.getFirst().is("not"); }
  private static List<Token> body(List<Token> ts){ return ts.subList(2, ts.size() - 1); }
  ///A line about one call: "not(hasOutcome(f(X)))" is about "f(X)".
  private record About(boolean isNot, List<Token> body, boolean isOutcome, List<Token> call){
    static About of(List<Token> ts){
      var body= Runs.isNot(ts) ? Runs.body(ts) : ts;
      var isOutcome= body.getFirst().is("hasOutcome");
      return new About(Runs.isNot(ts), body, isOutcome, isOutcome ? Runs.body(body) : Runs.call(body));
    }
    ///The outcomes that the line is about.
    Stream<List<Token>> all(){ return isOutcome ? outcomes.stream().map(k -> RunWorld.join(call, k, List.of(new Token.Wild("Symbol", null)))) : Stream.of(body); }
  }
  private static final List<Token> no= Stream.of("1", "<", "0", "holds").map(RunWorld::character).toList();
  private static final List<Token> yes= Stream.of("0", "=", "0").map(RunWorld::character).toList();
  private static List<Line> lines(Story s){ return Search.lines(s, "fact", "invariant fact", "action", "after", "require").stream().map(ps -> new Line(ps.getFirst().keyword(), ps.stream().map(Step::tokens).toList())).toList(); }
  private static List<Line> renamed(RunWorld w, List<Line> ls, Map<String,Integer> names){ return ls.stream().map(l -> new Line(l.keyword, w.renamed(l.rows, names))).toList(); }
  private static List<Token> again(RunWorld w, List<Token> ts, Map<String,Integer> names){ return w.renamed(List.of(ts), names).getFirst(); }
  ///The first action of the Story, when it is about a Todo.
  private Optional<Law> law(Story s){
    var ls= lines(s);
    var i= IntStream.range(0, ls.size()).filter(j -> ls.get(j).keyword.equals("action")).findFirst();
    if (i.isEmpty()){ return Optional.empty(); }
    var action= ls.get(i.getAsInt()).text();
    var facts= ls.subList(0, i.getAsInt());
    var afters= ls.stream().skip(i.getAsInt() + 1).takeWhile(Line::isAfter).toList();
    var isRead= !isNone(action) && !afters.isEmpty() || Stream.concat(facts.stream(), afters.stream()).anyMatch(l -> isState(l.text()));
    var isChecked= isNone(action) ? afters.stream().anyMatch(l -> isChecked(l.text())) : isDefined(action);
    if (!isRead || isChecked){ return Optional.empty(); }
    var used= IntStream.iterate(1 + tokens(s).stream().mapToInt(t -> t instanceof Token.Meta m ? m.primes() : 0).max().orElse(0), n -> n + 1).iterator();
    Function<Token.Meta,Token> local= m -> isNone(action) ? new Token.Wild(m.nonTerminal(), m.at()) : new Token.Meta(m.nonTerminal(), used.next(), "", m.at());
    return Optional.of(new Law(s, facts, action, afters.stream().flatMap(l -> plain(l, local, 4)).toList()));
  }
  ///A Terminology with one meaning is the same as its lines, when each new metavariable is the whole result of one operation.
  private Stream<Line> plain(Line l, Function<Token.Meta,Token> local, int depth){
    var isLine= l.rows.size() == 1 && !isNot(l.text()) && depth > 0;
    var all= isLine ? matching(world(l.rows), terms, l.text()).toList() : List.<Story>of();
    if (all.size() != 1 || !all.getFirst().steps().stream().allMatch(p -> p.keyword().equals("fact"))){ return Stream.of(l); }
    if (isNarrower(all.getFirst(), l.text())){ return Stream.of(l); }
    var locals= new HashMap<Token,Token.Meta>();
    var rows= rows(world(l.rows), all.getFirst(), l.text(), m -> { var res= local.apply(m); locals.put(res, m); return res; });
    var results= rows.stream().filter(r -> value(r).size() == 1 && locals.containsKey(value(r).getFirst())).filter(r -> isAny(r, locals.get(value(r).getFirst()))).count();
    if (!locals.isEmpty() && locals.keySet().iterator().next() instanceof Token.Meta || results < locals.size() || locals.values().stream().map(Token::text).distinct().count() < locals.size()){ return Stream.of(l); }
    return rows.stream().flatMap(r -> plain(new Line(l.keyword, List.of(r)), local, depth - 1));
  }
  ///The Terminology is only about some values of the metavariables in the text.
  private boolean isNarrower(Story t, List<Token> ts){ return as(world(List.of(ts)), t.head(), ts).anyMatch(x -> !text(x.on(ts)).equals(text(ts))); }
  ///The metavariable can be every result that the Todo declares.
  private boolean isAny(List<Token> line, Token.Meta result){
    return todos.stream().filter(t -> hasNames(t, line) && kind(t).equals(kind(line))).allMatch(t -> forms.isAlways(value(t), List.of(result)));
  }
  ///The lines of a Terminology for the arguments in the text.
  private List<List<Token>> rows(RunWorld x, Story t, List<Token> text, Function<Token.Meta,Token> local){
    var names= new HashMap<String,Integer>();
    var isSame= x.equal(again(x, t.head(), names), text);
    assert isSame;
    return t.steps().stream().map(p -> p.tokens().stream().flatMap(m -> {
      var res= x.on(again(x, List.of(m), names));
      var isLocal= m instanceof Token.Meta && t.head().stream().noneMatch(h -> h.is(m.text())) && res.size() == 1 && res.getFirst() instanceof Token.Meta && text.stream().noneMatch(o -> o.is(res.getFirst().text()));
      return isLocal ? Stream.of(local.apply((Token.Meta)m)) : res.stream();
    }).toList()).toList();
  }
  ///The operations that the text is about, directly or through a Terminology.
  private void about(List<Token> ts, Set<List<String>> res){
    About.of(ts).all().filter(this::isState).filter(t -> res.add(names(t))).forEach(t -> matching(world(List.of(t)), terms, t).flatMap(s -> s.steps().stream()).map(Step::tokens).filter(p -> !p.isEmpty()).forEach(p -> about(p, res)));
  }
  private boolean isChecked(List<Token> line){ return About.of(line).all().anyMatch(ts -> matching(world(List.of(ts)), checked, ts).findAny().isPresent()); }
  private boolean isDefined(List<Token> ts){ return matching(world(List.of(ts)), defines, ts).findAny().isPresent(); }
  private boolean isPrimitive(List<Token> ts){ return todos.stream().flatMap(t -> as(world(List.of(ts)), t, ts)).findAny().isPresent(); }
  private RunWorld world(List<List<Token>> rows){ var res= new RunWorld(language); res.declare(rows); return res; }
  ///A quick answer: the characters of the head are in the text.
  private boolean hasNames(List<Token> head, List<Token> ts){ return names(head).equals(names(ts)); }
  private List<String> names(List<Token> ts){ return outside(call(ts)).stream().filter(imperative::contains).toList(); }
  private static List<String> outside(List<Token> ts){ return RunWorld.outside(ts).stream().map(i -> ts.get(i).text()).toList(); }
  ///The world where the text has the form of the head.
  private Stream<RunWorld> as(RunWorld w, List<Token> head, List<Token> ts){
    if (!hasNames(head, ts)){ return Stream.of(); }
    var x= w.copy();
    return equal(x, again(x, head, new HashMap<>()), ts) ? Stream.of(x) : Stream.of();
  }
  private static boolean equal(RunWorld w, List<Token> a, List<Token> b){ return kind(a).equals(kind(b)) && w.equal(call(a), call(b)) && w.equal(value(a), value(b)); }
  private Stream<Story> matching(RunWorld w, List<Story> all, List<Token> ts){ return all.stream().filter(s -> as(w, s.head(), ts).findAny().isPresent()); }
  ///Fewer runs can still have a broken one, while fewer ways to do a fact would say that it does not hold.
  private <T> List<T> first(Stream<T> ts, boolean isReal){
    var res= ts.limit(most + 1).toList();
    if (res.size() > most && !isReal){ throw new Engine.Tired(); }
    isCut |= res.size() > most;
    return res.stream().limit(most).toList();
  }
  ///The Story has too many runs.
  private boolean isCut= false;
  ///All the ways to do the lines, starting from the last state of the world.
  private List<RunWorld> all(RunWorld w, List<Line> ls, int depth, boolean isReal){
    if (ls.isEmpty()){ return List.of(w); }
    return first(one(w, ls.getFirst(), depth, isReal).stream().flatMap(x -> all(x, ls.subList(1, ls.size()), depth, isReal).stream()), isReal);
  }
  private List<RunWorld> one(RunWorld w, Line l, int depth, boolean isReal){
    steps += 1;
    try{
      if (steps > longest || depth > 2 * deepest){ throw new Engine.Tired(); }
      if (!l.isFact() && !l.isAfter()){ return action(w, l.text(), depth, isReal); }
      if (l.rows.size() == 1){ return fact(w, l.text(), depth); }
      if (l.rows.stream().anyMatch(this::isState)){ return unread(w, l.text()); }
      w.facts.add(l.rows);
      return List.of(w);
    }
    catch (Engine.Tired t){
      if (!isReal){ throw t; }
      isCut = true;
      return List.of();
    }
  }
  private List<RunWorld> action(RunWorld w, List<Token> line, int depth, boolean isReal){
    var ts= w.on(line);
    if (isNone(ts)){ return List.of(w); }
    if (depth > deepest){ throw new Engine.Tired(); }
    var cases= matching(w, defines, ts).toList();
    if (!cases.isEmpty()){ return first(cases.stream().flatMap(c -> apply(w.copy(), c, ts, depth, isReal).stream()), isReal); }
    return todos.stream().flatMap(t -> as(w, t, ts)).flatMap(x -> perform(x, x.on(ts), depth).stream()).toList();
  }
  private List<RunWorld> apply(RunWorld x, Story c, List<Token> ts, int depth, boolean isReal){
    var names= new HashMap<String,Integer>();
    if (!equal(x, again(x, c.head(), names), ts)){ return List.of(); }
    x.trail.add(new Move(depth, c.block().kind() == Kind.Terminology ? "fact" : "action", ts, c));
    x.isUsed |= isReal;
    var ls= lines(c).stream().filter(l -> c.block().kind() == Kind.Terminology || !l.isAfter()).toList();
    return all(x, renamed(x, ls, names), isGenerated(c) ? depth : depth + 1, isReal);
  }
  private static boolean isDone(List<Token> ts){ return value(ts).size() == 1 && value(ts).getFirst().is("done"); }
  private boolean isDotted(List<Token> ts){ return outside(call(ts)).stream().filter(imperative::contains).reduce((_, b) -> b).get().startsWith("."); }
  private boolean isReading(List<Token> ts){
    var all= Stream.concat(laws.stream(), invariants.stream()).flatMap(l -> Stream.concat(l.facts.stream(), l.afters.stream())).flatMap(l -> l.rows.stream());
    return Stream.concat(all, terms.stream().flatMap(t -> t.steps().stream()).filter(p -> p.keyword().endsWith("fact")).map(Step::tokens)).anyMatch(l -> isObserved(l, ts));
  }
  private boolean isObserved(List<Token> line, List<Token> ts){ return !line.isEmpty() && !isNot(line) && kind(line).equals("returns") && !isDone(line) && hasNames(line, ts); }
  private List<RunWorld> perform(RunWorld w, List<Token> ts, int depth){
    w.trail.add(new Move(depth, "action", ts, null));
    var now= kind(ts).equals("holds") ? List.of(w) : know(w, w.at, ts);
    for (var l : laws){ if (hasNames(l.action, ts)){ now = now.stream().flatMap(x -> conclude(x, x.at, l, Optional.of(ts)).stream()).toList(); } }
    if (!isDotted(ts)){ now.forEach(x -> x.move(ts)); }
    return now;
  }
  private List<RunWorld> fact(RunWorld w, List<Token> line, int depth){
    var ts= w.on(line);
    if (!isState(ts)){
      var sides= RunWorld.split(ts, "≠");
      if (sides.size() == 2 && RunWorld.same(sides.getFirst(), sides.getLast())){ return List.of(); }
      var isTrue= sides.size() == 2 && sides.stream().flatMap(List::stream).allMatch(t -> t instanceof Token.Char);
      if (!isTrue){ w.fact(ts); }
      return List.of(w);
    }
    if (isNot(ts)){ return isNot(body(ts)) ? unread(w, ts) : negative(w, ts, depth); }
    if (ts.stream().anyMatch(t -> t instanceof Token.Reserved)){ return unread(w, ts); }
    if (ts.getFirst().is("hasOutcome")){ return outcomes.stream().flatMap(k -> { var x= w.copy(); return fact(x, RunWorld.join(body(ts), k, List.of(x.fresh("Symbol"))), depth).stream(); }).toList(); }
    if (ts.getFirst().is("oneOf")){ return RunWorld.split(ts.subList(2, ts.size() - 1), ",").stream().flatMap(e -> fact(w.copy(), e, depth).stream()).toList(); }
    var here= w.at;
    var meanings= matching(w, terms, ts).toList();
    if (!meanings.isEmpty()){ return hypothetical(first(meanings.stream().flatMap(t -> apply(w.copy(), t, ts, depth, false).stream()), false), here); }
    if (matching(w, defines, ts).findAny().isPresent()){
      var size= w.trail.size();
      var res= hypothetical(action(w, ts, depth, false), here);
      res.forEach(x -> x.trail.set(size, new Move(depth, "fact", ts, x.trail.get(size).section())));
      return res;
    }
    return todos.stream().flatMap(t -> as(w, t, ts)).flatMap(x -> { x.trail.add(new Move(depth, "fact", ts, null)); return know(x, x.at, ts).stream(); }).toList();
  }
  private static List<RunWorld> hypothetical(List<RunWorld> ws, int at){ ws.forEach(x -> x.at = at); return ws; }
  private List<RunWorld> unread(RunWorld w, List<Token> ts){ w.unread(unknown(w, w.at, ts)); return List.of(w); }
  private List<RunWorld> negative(RunWorld w, List<Token> ts, int depth){
    var a= About.of(ts);
    if (a.all().noneMatch(this::isPrimitive) || a.isOutcome && a.all().anyMatch(this::isDefined)){ return coded(w, ts, depth); }
    return look(w, w.at, a.call).stream().flatMap(f -> absent(f.world, ts, a, depth).stream()).toList();
  }
  ///Nothing known about the call is not a reason to say that it does not hold.
  private List<RunWorld> absent(RunWorld x, List<Token> ts, About a, int depth){
    var state= x.states.get(x.at);
    var isKnown= state.known().stream().anyMatch(k -> RunWorld.same(x.on(k.call()), x.on(a.call))) || state.negations().stream().anyMatch(n -> RunWorld.same(x.on(n), x.on(a.body)));
    if (!isKnown && x.isFixed()){ return unread(x, ts); }
    var isOld= !isKnown && isInherited(x, x.at, a.call);
    if (isOld && state.parent() != -1){ guess(x, x.at, ts); }
    x.trail.add(new Move(depth, "fact", ts, null));
    x.states.get(isOld ? x.root(x.at) : x.at).negations().add(a.body);
    return state.known().stream().allMatch(k -> isAllowed(x, k, a.body)) ? List.of(x) : List.of();
  }
  private String unknown(RunWorld w, int s, List<Token> ts){
    var state= w.states.get(s);
    var call= shown(w.on(About.of(ts).call));
    return state.parent() == -1 ? "Nothing is known about "+call : "No Story says what "+call+" is "+(state.action().isEmpty() ? "when the world has changed" : "after "+shown(w.on(state.action())));
  }
  private String shown(List<Token> ts){ return disp(text(ts).replaceAll("''+", "'")); }
  ///Adds the conditions such that the known text is not the negated one.
  private boolean isAllowed(RunWorld w, Known k, List<Token> negated){
    var a= About.of(w.on(negated));
    if (k.kind().equals("none") || k.kind().equals("holds") && a.isOutcome || !a.isOutcome && !k.kind().equals(kind(a.body))){ return true; }
    var mine= w.on(k.call());
    if (!RunWorld.same(mine, a.call)){
      if (hasNames(mine, a.call) && w.copy().equal(mine, a.call)){ w.fact(RunWorld.join(mine, "≠", a.call)); }
      return true;
    }
    if (a.isOutcome || k.value().isEmpty()){ return false; }
    var x= w.frozen();
    if (!x.equal(k.value(), value(a.body))){ return true; }
    if (x.facts.size() == w.facts.size()){ return false; }
    w.fact(not(RunWorld.join(w.on(k.value()), "=", value(a.body))));
    return true;
  }
  ///The state knows that the text holds.
  private List<RunWorld> know(RunWorld w, int s, List<Token> ts){
    return look(w, s, call(ts)).stream().flatMap(f -> {
      var x= f.world;
      if (f.known.isPresent()){ return f.known.get().kind().equals(kind(ts)) && x.equal(f.known.get().value(), value(ts)) ? Stream.of(x) : Stream.of(); }
      var from= isInherited(x, s, ts) ? x.root(s) : s;
      if (!x.isFixed()){ return add(x, from, new Known(call(ts), kind(ts), value(ts))) ? Stream.of(x) : Stream.of(); }
      if (isAny){ return known(x, s, ts); }
      var isUnknown= x.states.get(from).known().stream().noneMatch(k -> RunWorld.same(x.on(k.call()), x.on(call(ts))));
      var isWorld= isUnknown && from < x.frozenStates && x.states.get(from).parent() == -1 && x.on(call(ts)).stream().allMatch(t -> !(t instanceof Token.Meta m) || x.isFrozen(m) && x.isPlain(m));
      if (isWorld && !kind(ts).equals("holds")){ throw new Needs(from, x.on(call(ts))); }
      return unread(x, x.on(ts)).stream();
    }).toList();
  }
  ///A Story about each state is about all the calls that the state knows.
  private boolean isAny= false;
  private Stream<RunWorld> known(RunWorld w, int s, List<Token> ts){
    return w.states.get(s).known().stream().filter(k -> k.kind().equals(kind(ts)) && hasNames(k.call(), ts)).flatMap(k -> {
      var x= w.copy();
      return x.equal(k.call(), call(ts)) && x.equal(k.value(), value(ts)) && x.facts.size() == w.facts.size() ? Stream.of(x) : Stream.of();
    });
  }
  ///Two calls with the same text have the same result.
  private boolean add(RunWorld w, int s, Known k){
    var call= w.on(k.call());
    w.states.get(s).known().stream().filter(o -> hasNames(o.call(), call) && w.copy().equal(o.call(), call)).toList().forEach(o -> {
      var differ= RunWorld.join(w.on(o.call()), "≠", call);
      w.fact(o.kind().equals(k.kind()) ? RunWorld.same(w.on(o.value()), w.on(k.value())) ? yes : RunWorld.join(differ, "or", RunWorld.join(w.on(o.value()), "=", w.on(k.value()))) : differ);
    });
    w.states.get(s).known().add(k);
    return w.states.get(s).negations().stream().allMatch(n -> isAllowed(w, k, n));
  }
  ///What the call gives in the state: known, or given by a Story about the action before the state.
  private List<Found> look(RunWorld w, int s, List<Token> line){
    var call= w.on(line);
    var state= w.states.get(s);
    var old= state.known().stream().filter(k -> RunWorld.same(w.on(k.call()), call)).findFirst();
    if (old.isPresent()){ return List.of(new Found(w, old)); }
    if (state.negations().stream().anyMatch(n -> n.getFirst().is("hasOutcome") && RunWorld.same(w.on(body(n)), call))){ return List.of(new Found(w, Optional.of(new Known(call, "none", List.of())))); }
    if (state.parent() == -1){ return List.of(new Found(w, Optional.empty())); }
    var res= first(laws.stream().filter(l -> hasNames(l.action, state.action())).flatMap(l -> given(w, s, l, call).stream()), false);
    if (w.isFixed() && res.stream().anyMatch(f -> f.world.facts.size() > w.facts.size() || !f.world.unread.equals(w.unread))){ return List.of(new Found(w, Optional.empty())); }
    var all= !res.isEmpty() || !isKept(w, s, call) ? res : look(w, state.parent(), call).stream().peek(f -> guess(f.world, s, call)).toList();
    all.forEach(f -> f.known.ifPresent(k -> f.world.states.get(s).known().add(k)));
    return all.isEmpty() ? List.of(new Found(w, Optional.empty())) : all;
  }
  ///What no Story says to change stays the same, but an error never uses it.
  private boolean isKept(RunWorld w, int s, List<Token> call){ return !w.isNew && (isDotted(call) || isReading(call)) && !isUnread(w.states.get(s).action(), call); }
  private boolean isInherited(RunWorld w, int s, List<Token> call){
    var parent= w.states.get(s).parent();
    return parent == -1 || isKept(w, s, call) && isInherited(w, parent, call);
  }
  ///A Story about the action says something of the call that is not its result.
  private boolean isUnread(List<Token> action, List<Token> call){
    return laws.stream().filter(l -> hasNames(l.action, action)).flatMap(l -> l.afters.stream()).filter(l -> isState(l.text())).anyMatch(l -> {
      var a= About.of(l.text());
      return a.all().noneMatch(this::isPrimitive) || (a.isNot || a.isOutcome || l.rows.size() > 1) && hasNames(a.call, call);
    });
  }
  private List<Found> given(RunWorld w, int s, Law law, List<Token> call){
    var names= new HashMap<String,Integer>();
    var x= w.copy();
    var action= x.states.get(s).action();
    if (!equal(x, again(x, law.action, names), x.on(action))){ return List.of(); }
    var afters= renamed(x, law.afters, names).stream().filter(l -> l.rows.size() == 1).toList();
    return afters.stream().map(l -> x.on(l.text())).filter(l -> isState(l) && !isNot(l) && isPrimitive(l) && hasNames(l, call)).flatMap(l -> {
      var y= x.copy();
      if (!y.equal(call(l), call)){ return Stream.of(); }
      var here= y.at;
      y.at = y.states.get(s).parent();
      y.trail.add(new Move(y.trail.getLast().depth(), "law", l, law.origin));
      var size= y.trail.size();
      return all(y, renamed(y, law.facts, names), deepest - 1, false).stream().peek(z -> z.at = here).peek(z -> z.trail.subList(size, z.trail.size()).clear()).map(z -> new Found(z, Optional.of(new Known(z.on(call), kind(l), value(l)))));
    }).toList();
  }
  ///A result of the operation exists: any text of the form that the Todo declares.
  private boolean extend(RunWorld w, int s, List<Token> call){
    var isThrown= w.states.get(s).negations().stream().anyMatch(n -> kind(n).equals("returns") && RunWorld.same(w.on(call(n)), w.on(call)));
    var all= todos.stream().filter(t -> kind(t).equals("throws") || kind(t).equals("returns") && !isThrown).filter(t -> hasNames(t, call) && as(w, call(t), call).findAny().isPresent()).toList();
    if (all.stream().map(Runs::kind).distinct().count() > 1){ w.choice = "No Story says if "+shown(w.on(call))+" returns or throws"; }
    var found= all.stream().min(Comparator.comparing(t -> !kind(t).equals(w.outcome)));
    return found.isPresent() && add(w, s, new Known(call, kind(found.get()), value(again(w, found.get(), new HashMap<>()))));
  }
  ///Tries again after choosing the results that the answer needs. There is no answer when it is too long.
  private <T> Optional<T> served(RunWorld w, Supplier<T> answer){
    try{ return Optional.of(answer.get()); }
    catch (Engine.Tired t){ return Optional.empty(); }
    catch (Needs n){
      steps += longest / 30;
      if (w.isFixed() && n.state < w.frozenStates && n.call.stream().allMatch(t -> !(t instanceof Token.Meta m) || w.isFrozen(m))){ throw n; }
      return !w.isFixed() && extend(w, n.state, n.call) ? served(w, answer) : Optional.empty();
    }
  }
  ///The last guess of the text that is becoming a Terminology, also when no way to do its lines is left.
  private String guessed= "";
  private void guess(RunWorld w, int s, List<Token> ts){ guessed = unknown(w, s, ts); w.guess = guessed; }
  ///A Terminology about the known results. The reason is there when it can hold also when it seems false.
  private record Coded(List<Token> line, String unread, String guess){}
  private Optional<Coded> code(RunWorld w, List<Token> line, int depth){ return served(w, () -> {
    guessed = "";
    var x= w.frozen();
    x.unread = "";
    return code(w, fact(x, x.opened(x.on(line)), depth));
  }); }
  ///It is false when no way has only conditions that hold.
  private Coded code(RunWorld w, List<RunWorld> ways){
    var old= Set.copyOf(w.all());
    var rows= ways.stream().map(y -> Stream.concat(y.all().stream().filter(r -> !old.contains(r)), y.unread.isEmpty() ? Stream.of() : Stream.of(List.of(unknown))).toList()).toList();
    var unread= ways.stream().map(y -> y.unread).filter(u -> !u.isEmpty()).findFirst().orElse("");
    if (rows.isEmpty()){ return new Coded(no, "", guessed); }
    if (rows.stream().anyMatch(List::isEmpty)){ return new Coded(yes, "", guessed); }
    var frozen= new LinkedHashMap<String,Token.Meta>();
    rows.stream().flatMap(List::stream).flatMap(List::stream).flatMap(List::stream).forEach(t -> { if (t instanceof Token.Meta m && ways.getFirst().isFrozen(m)){ frozen.putIfAbsent(m.text(), m); } });
    if (!frozen.values().stream().allMatch(ways.getFirst()::isPlain)){ return new Coded(unknown, "A line has a sequence", guessed); }
    count += 1;
    var head= Stream.of(Stream.of(RunWorld.character("run"+count+"$"), RunWorld.character("(")), frozen.values().stream().flatMap(m -> Stream.of(m, RunWorld.character(","))), Stream.of(RunWorld.character(")"))).flatMap(s -> s).toList();
    rows.forEach(r -> tests.add(section(Kind.Terminology, head, r, List.of())));
    return new Coded(head, unread, guessed);
  }
  private static final List<Token> unknown= Stream.of("?", "?").map(RunWorld::character).toList();
  ///The results first: a search that chooses a number smaller than 9 rarely finds the sum that it must be.
  private static Story section(Kind k, List<Token> head, List<List<List<Token>>> facts, List<List<Token>> afters){
    var line= new model.Line(List.of(), Source.of("run", "").line(0), "");
    var steps= new ArrayList<Step>();
    facts.stream().sorted(Comparator.comparing(rows -> rows.getFirst().stream().noneMatch(t -> t.is("≡")))).forEach(rows -> rows.forEach(ts -> steps.add(step(line, "fact", ts))));
    afters.forEach(ts -> steps.add(step(line, "after", ts)));
    return new Story(new Block(k, line, line.code(), line.code(), List.of(), List.of()), head, List.of(), List.copyOf(steps));
  }
  private static Step step(model.Line line, String keyword, List<Token> ts){ return new Step(line, 'A', ts.isEmpty() ? ".." : keyword, Optional.empty(), ts, ts.isEmpty() ? new model.Cond.Dots() : Conditions.premise(ts), List.of()); }
  ///The text of the "not(..)" is false.
  private List<RunWorld> coded(RunWorld w, List<Token> ts, int depth){
    var c= code(w, body(ts), depth).filter(x -> x.unread.isEmpty());
    if (c.isEmpty()){ return unread(w, ts); }
    if (!c.get().guess.isEmpty()){ w.guess = c.get().guess; }
    if (RunWorld.same(c.get().line, yes)){ return List.of(); }
    if (!RunWorld.same(c.get().line, no)){ w.fact(not(c.get().line)); }
    w.trail.add(new Move(depth, "fact", ts, null));
    return List.of(w);
  }
  ///What a Story says about the state, or about the outcome of an action: its facts are not all true, or its formal lines hold.
  private List<RunWorld> conclude(RunWorld w, int s, Law law, Optional<List<Token>> action){
    return served(w, () -> tryConclude(w, s, law, action)).orElseGet(() -> notUsed(w, law));
  }
  private List<RunWorld> notUsed(RunWorld w, Law law){ w.guess = "The Story at "+where(law.origin)+" is not used"; return List.of(w); }
  private List<RunWorld> tryConclude(RunWorld old, int s, Law law, Optional<List<Token>> action){
    var x= old.frozen();
    x.unread = "";
    var names= new HashMap<String,Integer>();
    if (action.isPresent() && !equal(x, again(x, law.action, names), action.get())){ return List.of(old); }
    x.at = s;
    var facts= renamed(x, law.facts, names);
    var ways= List.<RunWorld>of();
    isAny = action.isEmpty();
    try{ ways = all(x, facts, deepest - 1, false); }
    finally{ isAny = false; }
    var w= old.copy();
    for (var y : ways){
      if (action.isEmpty() && !y.guess.isEmpty()){ continue; }
      for (var l : renamed(y, law.afters, names)){
        var after= y.on(l.text());
        if (l.rows.size() > 1 || isState(after) && action.isPresent()){ continue; }
        if (!y.unread.isEmpty() || isHidden(y, s, after)){ notUsed(w, law); continue; }
        for (var o : opposite(y, s, after)){
          var c= code(old, List.of(o));
          if (RunWorld.same(c.line, yes)){ return List.of(); }
          w.fact(not(c.line));
        }
      }
    }
    return List.of(w);
  }
  ///The line is a Terminology about a known result, and it is not the same as its lines.
  private boolean isHidden(RunWorld w, int s, List<Token> after){
    if (!isState(after) || About.of(after).all().anyMatch(this::isPrimitive)){ return false; }
    if (terms.stream().anyMatch(t -> isNarrower(t, after))){ return true; }
    var all= new HashSet<List<String>>();
    about(after, all);
    return w.states.get(s).known().stream().anyMatch(k -> all.contains(names(k.call())));
  }
  ///The ways to know that the line does not hold.
  private List<RunWorld> opposite(RunWorld w, int s, List<Token> after){
    var a= About.of(after);
    if (!isState(after)){ var x= w.copy(); x.fact(a.isNot ? a.body : not(after)); return List.of(x); }
    return w.states.get(s).known().stream().filter(k -> hasNames(k.call(), a.call)).flatMap(k -> {
      var x= w.copy();
      var isAbout= x.equal(k.call(), a.call);
      var c= condition(k, a);
      if (!RunWorld.same(c, no)){ x.fact(not(c)); }
      return isAbout && !RunWorld.same(c, yes) ? Stream.of(x) : Stream.of();
    }).toList();
  }
  private List<Check> checks(RunWorld run){ return checks.computeIfAbsent(run, _ -> new ArrayList<>()); }
  ///A run with no way to do the line stops there: what it had to check is still to check.
  private List<RunWorld> next(List<RunWorld> now, Line l, List<RunWorld> stopped){
    var res= first(now.stream().flatMap(x -> next(x, l)), true);
    now.stream().filter(x -> !checks(x).isEmpty() && res.stream().noneMatch(y -> checks(y).containsAll(checks(x)))).forEach(stopped::add);
    return res;
  }
  private Stream<RunWorld> next(RunWorld run, Line l){
    var res= one(run.copy(), l, 0, true);
    res.forEach(x -> checks(x).addAll(checks(run)));
    return res.stream();
  }
  private void oblige(RunWorld run, RunWorld old, Line l){
    required(run, old, l);
    if (l.rows.size() > 1){ return; }
    var size= checks(run).size();
    other(written(old, old.on(l.text())).getFirst()).ifPresent(o -> required(run, old, new Line(l.keyword, List.of(not(o)))));
    others.addAll(checks(run).subList(size, checks(run).size()));
  }
  private void required(RunWorld run, RunWorld old, Line l){
    var w= old.copy();
    w.choice = "";
    try{
      tryOblige(run, w, l);
      if (w.choice.isEmpty()){ return; }
      var other= old.copy();
      other.outcome = "throws";
      tryOblige(run, other, l);
    }
    catch (Engine.Tired t){ unsure(run, old.copy(), l.text()); }
  }
  private void tryOblige(RunWorld run, RunWorld w, Line l){
    var ts= w.on(l.text());
    if (l.rows.stream().noneMatch(this::isState)){ if (w.isUsed){ checks(run).add(new Check(w, w.rows(l.rows), ts, "")); } return; }
    var a= About.of(ts);
    var isDefined= a.all().anyMatch(this::isDefined);
    run.isUsed |= isChecked(ts);
    if (!run.isUsed){ return; }
    if (l.rows.size() == 1 && !isDefined && !a.body.getFirst().is("oneOf") && matching(w, terms, a.body).findAny().isEmpty()){ observe(run, w, ts, a); return; }
    var c= l.rows.size() > 1 ? Optional.<Coded>empty() : code(w, a.body, 1);
    if (c.isEmpty()){ unsure(run, w, ts); return; }
    if (!c.get().guess.isEmpty()){ w.guess = c.get().guess; }
    checks(run).add(new Check(w, List.of(a.isNot ? not(c.get().line) : c.get().line), ts, c.get().unread));
  }
  ///The state decides the outcome, so an operation with the required outcome can not end in the other way too.
  private Optional<List<Token>> other(List<Token> line){
    if (isNot(line) || kind(line).equals("holds") || !isGiven(line)){ return Optional.empty(); }
    return Optional.of(RunWorld.join(call(line), kind(line).equals("returns") ? "throws" : "returns", List.of(new Token.Wild("Symbol", null)))).filter(this::isDefined);
  }
  private boolean isGiven(List<Token> line){
    return call(line).stream().noneMatch(t -> t instanceof Token.Char && isMetaName(t.text())) && isDefined(RunWorld.join(call(line), kind(line), List.of(new Token.Wild("Symbol", null))));
  }
  private boolean isMetaName(String c){ return lexer.of(Source.of("", c).line(0)).getFirst() instanceof Token.Meta; }
  private void unsure(RunWorld run, RunWorld w, List<Token> ts){
    unread(w, ts);
    checks(run).add(new Check(w, List.of(yes), ts, ""));
  }
  private void observe(RunWorld run, RunWorld w, List<Token> ts, About a){
    for (var f : look(w, w.at, a.call)){
      var x= f.world;
      if (f.known.isPresent()){ checks(run).add(new Check(x, List.of(x.on(condition(f.known.get(), a))), ts, "")); continue; }
      if (isInherited(x, x.at, a.call) && !kind(a.body).equals("holds") && extend(x, x.root(x.at), a.call)){ observe(run, x, ts, a); continue; }
      unsure(run, x, ts);
    }
    if (run.states.get(w.at).parent() == -1){ return; }
    steps = 0;
    otherwise(w, w.at, a.call).ifPresent(y -> {
      for (var f : isKept(y, y.at, a.call) ? look(y, y.states.get(y.at).parent(), a.call) : List.of(new Found(y, Optional.empty()))){
        guess(f.world, y.at, ts);
        checks(run).add(new Check(f.world, List.of(f.known.map(k -> condition(k, a)).orElse(no)), ts, ""));
      }
    });
  }
  ///The world where no Story about the last action says the result of the call.
  private Optional<RunWorld> otherwise(RunWorld old, int s, List<Token> call){
    var state= old.states.get(s);
    var w= old.copy();
    if (state.known().stream().anyMatch(k -> RunWorld.same(w.on(k.call()), w.on(call)))){ return Optional.empty(); }
    return served(w, () -> {
      var x= w.frozen();
      x.unread = "";
      var all= laws.stream().filter(l -> hasNames(l.action, state.action())).map(l -> code(w, given(x, s, l, w.on(call)).stream().map(Found::world).toList())).filter(c -> !RunWorld.same(c.line, no)).toList();
      all.forEach(c -> w.fact(not(c.line)));
      return !all.isEmpty() && all.stream().noneMatch(c -> RunWorld.same(c.line, yes) || !c.unread.isEmpty());
    }).filter(isOther -> isOther).map(_ -> w);
  }
  private static boolean isWild(About a){ return value(a.body).size() == 1 && value(a.body).getFirst() instanceof Token.Wild; }
  private static List<Token> condition(Known k, About a){
    if (a.isOutcome){ return k.kind().equals("none") == a.isNot ? yes : no; }
    if (!k.kind().equals(kind(a.body))){ return a.isNot ? yes : no; }
    if (RunWorld.same(k.value(), value(a.body)) || isWild(a)){ return a.isNot ? no : yes; }
    if (a.isNot){ return not(RunWorld.join(k.value(), "=", value(a.body))); }
    return Stream.of(Stream.of("interchangeable", "(").map(RunWorld::character), k.value().stream(), Stream.of(RunWorld.character(",")), value(a.body).stream(), Stream.of(")", "holds").map(RunWorld::character)).flatMap(s -> s).toList();
  }
  ///The runs of the Story, up to its last action. After an action the world can change before the next facts.
  private List<RunWorld> run(Story s){
    var now= List.of(world(s.steps().stream().map(Step::tokens).toList()));
    var stopped= new ArrayList<RunWorld>();
    var isMoved= false;
    var all= lines(s);
    for (var l : all){
      steps = 0;
      if (l.isAfter()){ now.forEach(x -> oblige(x, x, l)); continue; }
      if (l.isFact()){
        var isAbout= l.rows.stream().anyMatch(this::isState);
        if (isMoved && isAbout){ now = now.stream().flatMap(x -> { var other= x.copy(); checks(other).addAll(checks(x)); other.move(List.of()); return Stream.of(x, other); }).toList(); }
        isMoved &= !isAbout;
        now.forEach(x -> x.isNew = true);
        now = next(now, l, stopped);
        now.forEach(x -> x.isNew = false);
        continue;
      }
      isMoved = true;
      now = next(now, l, stopped);
    }
    var invariants= all.stream().filter(l -> l.keyword.startsWith("invariant")).toList();
    now.forEach(x -> IntStream.iterate(x.at, i -> x.states.get(i).parent() != -1, i -> x.states.get(i).parent()).forEach(i -> { var y= x.copy(); y.at = i; invariants.forEach(l -> oblige(x, y, l)); }));
    return Stream.concat(now.stream(), stopped.stream()).toList();
  }
  ///What the Stories about each state say holds in all the states, and each known result is one that the Stories about that action accept.
  private List<RunWorld> assumed(RunWorld w){
    var now= List.of(w);
    for (int i= 0; i < w.states.size(); i += 1){
      var s= i;
      for (var law : invariants){ steps = 0; now = now.stream().flatMap(x -> conclude(x, s, law, Optional.empty()).stream()).toList(); }
      for (var k : w.states.get(i).known()){ for (var law : laws){
        if (k.kind().equals("none") || !hasNames(law.action, k.call())){ continue; }
        steps = 0;
        now = now.stream().flatMap(x -> conclude(x, s, law, Optional.of(k.kind().equals("holds") ? k.call() : RunWorld.join(k.call(), k.kind(), k.value()))).stream()).toList();
      } }
    }
    var res= now.stream().filter(RunWorld::isPossible).toList();
    if (!res.isEmpty()){ return res; }
    var zero= List.of(RunWorld.character("0"));
    w.fact(RunWorld.join(zero, "≠", zero));
    return List.of(w);
  }
  private String where(Section s){ var head= origin.getOrDefault(s, s).block().head().code(); return head.source().name()+" line "+(head.line() + 1); }
  ///Then the Stories that follow say what is accepted when the aim is not possible.
  private boolean isRefused(Story s){ return s.block().kind() == Kind.AimStory && sections.stream().skip(sections.indexOf(s) + 1).filter(o -> o.block().kind() != Kind.AimStory && !isGenerated(o)).findFirst().filter(o -> o.block().kind() == Kind.AcceptStory).isPresent(); }
  ///Only the desugared design has it.
  private boolean isGenerated(Section s){ return origin.get(s).block().kind() != s.block().kind() || s instanceof Story t && characters(t.head()).anyMatch(c -> !names.contains(c) && c.matches("\\$?[a-z][a-zA-Z0-9]*")); }
  private String report(){
    var all= Stream.of(Kind.Story, Kind.AimStory, Kind.AcceptStory).flatMap(k -> stories(k).stream()).filter(s -> s.steps().stream().anyMatch(p -> isState(p.tokens())) && (law(s).isEmpty() || lines(s).stream().anyMatch(l -> l.keyword.equals("action") && !isNone(l.text()) && isDefined(l.text()))) && !isRefused(s)).toList();
    var res= all.stream().map(s -> where(s)+": "+answer(s)).collect(Collectors.joining("\n"));
    errors.endRound(res);
    return res;
  }
  ///The checks of one Story that become an example of a world, with the Search of its examples.
  private record Case(Check check, RunWorld world, Search search){
    boolean isRead(){ return world.unread.isEmpty(); }
    boolean isEmpty(){ return isRead() && search.examples.isEmpty(); }
    boolean isDecided(){ return isRead() && !search.examples.isEmpty() && search.unknown() == 0 && search.broken().isEmpty(); }
  }
  private String answer(Story s){
    isCut = false;
    lost = 0;
    checks.clear();
    others.clear();
    tests.clear();
    engine.design.relations.removeIf(r -> r.name.startsWith("run"));
    engine.forget();
    var runs= run(s);
    var first= runs.stream().sorted(Comparator.comparing(r -> r.trail.size())).limit(mostRuns).toList();
    first.forEach(r -> checks(r).addFirst(new Check(r, List.of(yes), List.of(), "")));
    isCut |= first.size() < runs.size();
    if (!isCut && first.stream().noneMatch(r -> r.isUsed)){ return "not decided.\n  No Define is used."; }
    var cases= new LinkedHashMap<Check,List<Case>>();
    for (int round= 1; round <= rounds; round += 1){
      var height= round;
      engine.values.height = height;
      for (var r : first){ for (var c : checks.get(r)){
        var ks= cases.computeIfAbsent(c, _ -> assumed(c.world.copy()).stream().map(w -> new Case(c, w, search(s, w, c))).toList());
        var broken= ks.stream().filter(k -> isBroken(k, height)).findFirst();
        if (broken.isPresent()){ var k= precise(s, broken.get()); errors.attempt(origin.get(s).block(), () -> { throw broken(s, k); }); return "does not hold."; }
        if (c.line.isEmpty() && ks.stream().allMatch(k -> k.search.examples.isEmpty())){ break; }
      } }
    }
    return result(first.stream().map(r -> cases(checks.get(r).stream().flatMap(c -> cases.getOrDefault(c, List.of()).stream().filter(k -> !others.contains(c) || !k.isDecided() && !k.isEmpty())).toList())).toList());
  }
  ///When an operation does not give the required outcome, the reason can be that no Define applies.
  private Case precise(Story s, Case k){
    var ts= written(k.world, k.check.line).getFirst();
    if (isNot(ts) || kind(ts).equals("holds") || !isGiven(ts)){ return k; }
    var env= k.search.broken().get().env();
    var line= Stream.of(List.of(RunWorld.character("hasOutcome"), RunWorld.character("(")), call(ts), List.of(RunWorld.character(")"))).flatMap(List::stream).toList();
    return code(k.check.world.copy(), line, 1).stream().map(c -> new Check(k.check.world, List.of(c.line), line, c.unread)).flatMap(c -> assumed(c.world.copy()).stream().map(w -> new Case(c, w, search(s, w, c)))).peek(c -> c.search.run(sampler, env)).filter(c -> c.isRead() && c.search.broken().isPresent() && c.world.doubt().isEmpty()).findFirst().orElse(k);
  }
  ///A line can be about many states, and not all of them exist.
  private static List<Case> cases(List<Case> ks){ return ks.stream().filter(k -> !k.isEmpty() || ks.stream().noneMatch(o -> RunWorld.same(o.check.line, k.check.line) && !o.search.examples.isEmpty())).toList(); }
  private boolean isBroken(Case k, int round){
    var isLost= k.isEmpty() && (round == rounds || lost > mostLost);
    if (!k.isRead() || isLost || !k.world.isPossible() || k.search.examples.size() >= enough){ return false; }
    k.search.run(sampler, 30_000 * round);
    if (k.isEmpty()){ lost += round; }
    if (k.search.broken().isEmpty()){ return false; }
    engine.forget();
    k.search.again();
    return k.search.broken().isPresent() && k.world.doubt().isEmpty();
  }
  private String result(List<List<Case>> runs){
    var holds= runs.stream().filter(ks -> ks.stream().allMatch(Case::isDecided)).count();
    var others= runs.stream().filter(ks -> ks.stream().anyMatch(Case::isEmpty)).count();
    var unknown= runs.size() - holds - others;
    var why= runs.stream().flatMap(List::stream).filter(k -> !k.isDecided()).sorted(Comparator.comparing(Case::isEmpty)).findFirst().map(this::why).orElse(isCut ? "There are too many runs" : "No run is possible");
    if (holds == 0){ return "not decided.\n  "+why+"."; }
    return "holds in "+holds+(holds == 1 ? " run" : " runs")+(others == 0 ? "" : ", "+others+(others == 1 ? " other run has" : " other runs have")+" no example")+(unknown == 0 ? "" : ", not decided in "+unknown)+(isCut ? ", and there are other runs." : ".")+(unknown == 0 ? "" : "\n  "+why+".");
  }
  private String why(Case k){
    if (!k.isRead()){ return k.world.unread; }
    if (k.isEmpty()){ return "No example of a run was found"; }
    if (k.search.broken().isPresent()){ return k.world.doubt(); }
    return k.check.unread.isEmpty() ? "The search could not decide "+shown(written(k.world, k.check.line).getFirst()) : k.check.unread;
  }
  ///Only the Terminology that these lines need, directly or not: each one comes after the ones that it uses.
  private Search search(Story s, RunWorld w, Check c){
    var story= section(Kind.Story, List.of(), w.all(), c.condition);
    var names= new HashSet<>(tokens(story).stream().map(Token::text).toList());
    var used= tests.reversed().stream().filter(t -> names.contains(t.head().getFirst().text())).peek(t -> tokens(t).forEach(o -> names.add(o.text()))).toList();
    tests.removeAll(used);
    engine.design.add(used);
    return new Search(engine, story, s);
  }
  ///A known text with a new metavariable that has no value says nothing.
  private DesignError broken(Story s, Case k){
    var env= k.search.broken().get().env();
    var known= k.world.states.getFirst().known().stream().filter(x -> !x.kind().equals("none")).map(x -> new Move(0, "fact", x.kind().equals("holds") ? x.call() : RunWorld.join(x.call(), x.kind(), x.value()), null)).filter(m -> k.world.trail.stream().noneMatch(o -> RunWorld.same(k.world.on(o.text()), k.world.on(m.text())))).filter(m -> !concrete(k.world.on(m.text()), env).contains("''"));
    var lines= new LinkedHashMap<String,String>();
    var moves= 0;
    for (var m : Stream.concat(k.world.trail.stream(), known).filter(m -> m.section() == null || !isGenerated(m.section())).toList()){
      var text= m.keyword()+" "+concrete(k.world.on(m.text()), env);
      var isAction= m.keyword().equals("action");
      var isLaw= m.keyword().equals("law");
      var why= m.section() == null ? "" : isLaw ? ", by the Story at "+where(m.section())+")" : "   //"+m.section().block().kind().keyword+" at "+where(m.section());
      lines.putIfAbsent(text+(isAction ? lines.size() : moves), "  "+"  ".repeat(m.depth())+(isLaw ? text.replaceFirst("law ", "(") : text)+why);
      if (isAction && m.section() == null){ moves += 1; }
    }
    var trail= String.join("\n", lines.values());
    return new DesignError(Code.BrokenRun, origin.get(s).block().head().code(), "This Story does not hold"+(trail.isEmpty() ? ".\n" : " in this run:\n"+trail+"\n")+lastly(k, env)+".");
  }
  ///The lines of a section that only the desugared design has, from the last one: the metavariables with no value keep their name.
  private List<List<Token>> written(RunWorld w, List<Token> line){ return written(w, line, terms); }
  private List<List<Token>> written(RunWorld w, List<Token> line, List<Story> from){
    var t= matching(w, from, line).filter(this::isGenerated).findFirst();
    if (t.isEmpty()){ return List.of(line); }
    return rows(w.copy(), t.get(), line, m -> RunWorld.character(m.text())).reversed();
  }
  private String lastly(Case k, Env env){
    var line= k.check.line;
    if (line.getFirst().is("hasOutcome")){ return "No Define applies to "+disp(concrete(body(line), env)); }
    var isNot= isNot(line);
    var rows= written(k.world, isNot ? body(line) : line, Stream.concat(terms.stream(), defines.stream()).toList());
    var all= Stream.concat(Stream.of(isNot ? not(rows.getFirst()) : rows.getFirst()), rows.stream().skip(1)).map(ts -> disp(concrete(ts, env))).toList();
    return all.getFirst()+(all.size() == 1 ? "" : " with "+String.join(" and ", all.subList(1, all.size())))+" does not hold";
  }
  private String text(Txt t){ return t.size() == 0 ? "(empty)" : text(lexer.of(Source.of("", t.toString()).line(0))); }
  ///The metavariables with a value are replaced.
  private String concrete(List<Token> ts, Env env){
    if (ts.isEmpty()){ return ""; }
    var all= Pat.build(Pat.of(ts), env);
    if (all.isPresent()){ return text(all.get()); }
    return text(ts.stream().flatMap(t -> t instanceof Token.Meta m && m.index().matches("[0-9]*") ? env.name(new Pat.Var(m.nonTerminal(), m.primes(), m.index())).map(env::get).map(v -> v.characters.stream().map(RunWorld::character)).orElse(Stream.of(t)) : Stream.of(t)).toList());
  }
}
