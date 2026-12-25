package examples;

import static message.Message.disp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import examples.World.*;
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
  ///The condition must hold in every example of the world, that comes from a run of the Story.
  private record Check(World run, World world, List<List<Token>> condition, List<Token> line, String unread){}
  private record Found(World world, Optional<Known> known){}
  ///The answer needs the result of this call in this state.
  private static final class Needs extends RuntimeException{
    private static final long serialVersionUID= 1L;
    final int state;
    final List<Token> call;
    Needs(int state, List<Token> call){ super(null, null, false, false); this.state = state; this.call = call; }
  }
  private static final class TooLong extends RuntimeException{
    private static final long serialVersionUID= 1L;
    TooLong(){ super(null, null, false, false); }
  }
  private int steps= 0;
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
  private final List<Productions> grammar;
  private final Set<String> names;
  private final Printer printer;
  private final Lexer lexer;
  private final Language language;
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
  private final List<Section> tests= new ArrayList<>();
  private final List<Check> checks= new ArrayList<>();
  private final Collector errors= new Collector();
  private Runs(Design d){
    names = d.table().names().keySet();
    grammar = d.files().stream().flatMap(f -> f.sections().stream()).<Productions>mapMulti((s, out) -> { if (s instanceof Grammar g){ g.rules().forEach(r -> { if (r instanceof Productions p){ out.accept(p); } }); } }).toList();
    var plain= Desugared.of(d);
    var design= plain.design();
    lexer = new Lexer(design.table());
    printer = new Printer(lexer);
    language = Language.of(design);
    plain.origin().forEach((s, old) -> outcome(s).forEach(o -> origin.put(o, old)));
    sections = List.copyOf(origin.keySet());
    todos = sections.stream().<List<Token>>mapMulti((s, out) -> { if (s instanceof Todo t){ out.accept(t.text()); } }).toList();
    defines = stories(Kind.Define);
    Stream.concat(todos.stream(), defines.stream().map(Story::head)).forEach(ts -> characters(call(ts)).forEach(imperative::add));
    imperative.addAll(design.table().with(Role.Module));
    var signatures= Stream.concat(Stream.of(design.preface()), design.files().stream()).flatMap(f -> f.sections().stream()).flatMap(s -> s instanceof Signature g ? characters(g.text()) : Stream.of());
    var formal= Stream.concat(signatures, grammar.stream().flatMap(p -> characters(p.tokens()))).collect(Collectors.toSet());
    imperative.removeAll(formal);
    var terminology= stories(Kind.Terminology);
    for (int size= -1; size < imperative.size();){
      size = imperative.size();
      terminology.stream().filter(t -> t.steps().stream().anyMatch(p -> isState(p.tokens()))).forEach(t -> characters(t.head()).filter(c -> !formal.contains(c)).forEach(imperative::add));
    }
    terms = terminology.stream().filter(t -> isState(t.head())).toList();
    var all= stories(Kind.Story).stream().map(this::law).flatMap(Optional::stream).toList();
    invariants = all.stream().filter(l -> isNone(l.action)).toList();
    laws = all.stream().filter(l -> !isNone(l.action)).toList();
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
  private List<Section> outcome(Section s){
    var all= tokens(s);
    var found= all.stream().<Token.Meta>mapMulti((t, out) -> { if (t instanceof Token.Meta m && !outcomes(m).isEmpty()){ out.accept(m); } }).findFirst();
    if (found.isEmpty()){ return List.of(s); }
    return outcomes(found.get()).stream().flatMap(o -> outcome(replaced(s, found.get().text(), o.stream().map(t -> later(t, all)).toList())).stream()).toList();
  }
  private static List<Token> tokens(Section s){
    return switch(s){ case Todo t -> t.text(); case Story t -> Stream.concat(t.head().stream(), t.steps().stream().flatMap(p -> p.tokens().stream())).toList(); default -> List.of(); };
  }
  private List<List<Token>> outcomes(Token.Meta m){
    var all= grammar.stream().filter(p -> p.nonTerminal().equals(m.nonTerminal())).flatMap(p -> p.alternatives().stream()).toList();
    return all.stream().allMatch(a -> outcomes.contains(a.getFirst().text())) ? all : List.of();
  }
  private static Token later(Token t, List<Token> all){
    if (!(t instanceof Token.Meta m)){ return t; }
    var last= all.stream().filter(o -> o instanceof Token.Meta x && x.nonTerminal().equals(m.nonTerminal())).mapToInt(o -> ((Token.Meta)o).primes() + 1).max().orElse(0);
    return new Token.Meta(m.nonTerminal(), m.primes() + last, m.index(), m.at());
  }
  private static Section replaced(Section s, String name, List<Token> with){
    return switch(s){
      case Todo t -> new Todo(t.block(), replaced(t.text(), name, with));
      case Story t -> new Story(t.block(), replaced(t.head(), name, with), t.rejected(), t.steps().stream().map(p -> new Step(p.line(), p.stage(), p.keyword(), p.undefinedError(), replaced(p.tokens(), name, with), p.condition())).toList());
      default -> throw new AssertionError();
    };
  }
  private static List<Token> replaced(List<Token> ts, String name, List<Token> with){ return ts.stream().flatMap(t -> t.is(name) ? with.stream() : Stream.of(t)).toList(); }
  private List<Story> stories(Kind k){ return sections.stream().<Story>mapMulti((s, out) -> { if (s instanceof Story t && t.block().kind() == k){ out.accept(t); } }).toList(); }
  private static Stream<String> characters(List<Token> ts){ return ts.stream().filter(t -> t instanceof Token.Char && !",()[]{}".contains(t.text())).map(Token::text); }
  private boolean isState(List<Token> ts){ return ts.stream().anyMatch(t -> imperative.contains(t.text())); }
  private static boolean isNone(List<Token> ts){ return ts.size() == 1 && ts.getFirst().is("$none"); }
  private String text(List<Token> ts){ return ts.isEmpty() ? "" : printer.text(ts); }
  private static int split(List<Token> ts){ return outcomes.stream().mapToInt(k -> Brackets.outside(ts, k).orElse(ts.size())).min().getAsInt(); }
  private static List<Token> call(List<Token> ts){ return ts.subList(0, split(ts)); }
  private static String kind(List<Token> ts){ return split(ts) == ts.size() ? "holds" : ts.get(split(ts)).text(); }
  private static List<Token> value(List<Token> ts){ return split(ts) == ts.size() ? List.of() : ts.subList(split(ts) + 1, ts.size()); }
  private static List<Token> text(Known k){ return k.kind().equals("holds") ? k.call() : World.join(k.call(), k.kind(), k.value()); }
  private static List<Token> not(List<Token> ts){ return Stream.of(List.of(World.character("not"), World.character("(")), ts, List.of(World.character(")"))).flatMap(List::stream).toList(); }
  private static boolean isNot(List<Token> ts){ return ts.getFirst().is("not"); }
  private static List<Token> body(List<Token> ts){ return ts.subList(2, ts.size() - 1); }
  private static final List<Token> no= Stream.of("1", "<", "0", "holds").map(World::character).toList();
  private static final List<Token> yes= Stream.of("0", "=", "0").map(World::character).toList();
  private static List<Token> negated(List<Token> ts){
    if (isNot(ts)){ return body(ts); }
    var isEqual= ts.stream().anyMatch(t -> t.is("="));
    var isOther= ts.stream().anyMatch(t -> t.is("≠"));
    if (!isEqual && !isOther){ return not(ts); }
    return ts.stream().map(t -> t.is("=") ? World.character("≠") : t.is("≠") ? World.character("=") : t).toList();
  }
  private static List<Line> lines(List<Step> steps){
    var res= new ArrayList<Line>();
    for (int i= 0; i < steps.size(); i += 1){
      var isSequence= i + 1 < steps.size() && steps.get(i + 1).tokens().isEmpty();
      res.add(new Line(steps.get(i).keyword(), steps.subList(i, isSequence ? i + 3 : i + 1).stream().map(Step::tokens).toList()));
      if (isSequence){ i += 2; }
    }
    return List.copyOf(res);
  }
  private static List<Line> renamed(World w, List<Line> ls, Map<String,Integer> names){ return ls.stream().map(l -> new Line(l.keyword, w.renamed(l.rows, names))).toList(); }
  private static List<Token> again(World w, List<Token> ts, Map<String,Integer> names){ return w.renamed(List.of(ts), names).getFirst(); }
  ///The first action of the Story, when it is about a Todo.
  private Optional<Law> law(Story s){
    var ls= lines(s.steps());
    var i= IntStream.range(0, ls.size()).filter(j -> ls.get(j).keyword.equals("action")).findFirst();
    if (i.isEmpty()){ return Optional.empty(); }
    var action= ls.get(i.getAsInt()).text();
    var facts= ls.subList(0, i.getAsInt());
    var afters= ls.stream().skip(i.getAsInt() + 1).takeWhile(Line::isAfter).toList();
    var isRead= Stream.concat(facts.stream(), afters.stream()).anyMatch(l -> isState(l.text()));
    return !isRead || !isNone(action) && isDefined(action) ? Optional.empty() : Optional.of(new Law(s, facts, action, afters));
  }
  private boolean isDefined(List<Token> ts){ return matching(world(List.of(ts)), defines, ts).findAny().isPresent(); }
  private boolean isPrimitive(List<Token> ts){
    var x= world(List.of(ts));
    return todos.stream().anyMatch(t -> canBe(x, t, ts));
  }
  private World world(List<List<Token>> rows){ var res= new World(language); res.declare(rows); res.own(); return res; }
  ///A quick answer: the characters of the head are in the text.
  private boolean hasNames(List<Token> head, List<Token> ts){
    return names(head).equals(names(ts));
  }
  private List<String> names(List<Token> ts){ return outside(call(ts)).stream().filter(imperative::contains).toList(); }
  private final Map<List<Token>,List<String>> heads= new IdentityHashMap<>();
  private List<Token> last= List.of();
  private List<String> lastNames= List.of();
  ///The same text is compared with many heads.
  private boolean isCall(List<Token> head, List<Token> ts){
    if (last != ts){ last = ts; lastNames = names(ts); }
    return heads.computeIfAbsent(head, this::names).equals(lastNames);
  }
  private static List<String> outside(List<Token> ts){ return World.outside(ts).stream().map(i -> ts.get(i).text()).toList(); }
  private boolean canBe(World w, List<Token> head, List<Token> ts){
    if (!isCall(head, ts)){ return false; }
    var x= w.copy();
    return equal(x, again(x, head, new HashMap<>()), ts);
  }
  private static boolean equal(World w, List<Token> a, List<Token> b){ return kind(a).equals(kind(b)) && w.equal(call(a), call(b)) && w.equal(value(a), value(b)); }
  private Stream<Story> matching(World w, List<Story> all, List<Token> ts){ return all.stream().filter(s -> canBe(w, s.head(), ts)); }
  ///Fewer runs can still have a broken one, while fewer ways to do a fact would say that it does not hold.
  private <T> List<T> first(Stream<T> ts, boolean isReal){
    var res= ts.limit(most + 1).toList();
    if (res.size() > most && !isReal){ throw new TooLong(); }
    isCut |= res.size() > most;
    return res.stream().limit(most).toList();
  }
  ///The Story has too many runs.
  private boolean isCut= false;
  ///All the ways to do the lines, starting from the last state of the world.
  private List<World> all(World w, List<Line> ls, int depth, boolean isReal){
    if (ls.isEmpty()){ return List.of(w); }
    return first(one(w, ls.getFirst(), depth, isReal).stream().flatMap(x -> all(x, ls.subList(1, ls.size()), depth, isReal).stream()), isReal);
  }
  private List<World> one(World w, Line l, int depth, boolean isReal){
    steps += 1;
    try{
      if (steps > longest){ throw new TooLong(); }
      if (l.isAfter()){ return isReal ? List.of(w) : fact(w, l, depth); }
      return l.isFact() ? fact(w, l, depth) : action(w, l.text(), depth, isReal);
    }
    catch (TooLong t){
      if (!isReal){ throw t; }
      isCut = true;
      return List.of();
    }
  }
  private List<World> action(World w, List<Token> line, int depth, boolean isReal){
    var ts= w.on(line);
    if (isNone(ts)){ return List.of(w); }
    if (depth > deepest){ return unread(w, ts); }
    var cases= matching(w, defines, ts).toList();
    if (!cases.isEmpty()){ return first(cases.stream().flatMap(c -> apply(w.copy(), c, ts, depth, isReal).stream()), isReal); }
    return todos.stream().filter(t -> canBe(w, t, ts)).flatMap(t -> {
      var x= w.copy();
      return equal(x, again(x, t, new HashMap<>()), ts) ? perform(x, x.on(ts), depth).stream() : Stream.of();
    }).toList();
  }
  private List<World> apply(World x, Story c, List<Token> ts, int depth, boolean isReal){
    var names= new HashMap<String,Integer>();
    var head= again(x, c.head(), names);
    if (!equal(x, head, ts)){ return List.of(); }
    x.trail.add(new Move(depth, c.block().kind() == Kind.Terminology ? "fact" : "action", ts, c));
    if (isReal){ x.used.add(c); }
    return all(x, renamed(x, lines(c.steps()), names), depth + 1, isReal);
  }
  ///An operation with a dot, or with a result that a fact or an after line observes, does not change the state.
  private boolean isObserver(List<Token> ts){ return isDotted(ts) || !value(ts).isEmpty() && !isDone(ts) && isReading(ts); }
  private static boolean isDone(List<Token> ts){ return value(ts).size() == 1 && value(ts).getFirst().is("done"); }
  private boolean isDotted(List<Token> ts){ return outside(call(ts)).stream().filter(imperative::contains).reduce((_, b) -> b).get().startsWith("."); }
  private boolean isReading(List<Token> ts){
    var all= Stream.concat(laws.stream(), invariants.stream()).flatMap(l -> Stream.concat(l.facts.stream(), l.afters.stream())).flatMap(l -> l.rows.stream());
    return Stream.concat(all, terms.stream().flatMap(t -> t.steps().stream()).filter(p -> p.keyword().endsWith("fact")).map(Step::tokens)).anyMatch(l -> isObserved(l, ts));
  }
  private boolean isObserved(List<Token> line, List<Token> ts){ return !line.isEmpty() && !isNot(line) && kind(line).equals("returns") && !isDone(line) && hasNames(line, ts); }
  private List<World> perform(World w, List<Token> ts, int depth){
    w.trail.add(new Move(depth, "action", ts, null));
    var now= kind(ts).equals("holds") ? List.of(w) : know(w, w.at, ts);
    for (var l : laws){ if (hasNames(l.action, ts)){ now = now.stream().flatMap(x -> conclude(x, x.at, l, Optional.of(ts)).stream()).toList(); } }
    if (!isObserver(ts)){ now.forEach(x -> x.move(ts)); }
    return now;
  }
  private List<World> fact(World w, Line l, int depth){
    if (l.rows.size() > 1){
      if (l.rows.stream().anyMatch(this::isState)){ return unread(w, l.text()); }
      w.facts.add(l.rows);
      return List.of(w);
    }
    return fact(w, l.text(), depth);
  }
  private List<World> fact(World w, List<Token> line, int depth){
    var ts= w.on(line);
    if (!isState(ts)){ w.fact(ts); return List.of(w); }
    if (isNot(ts)){ return isNot(body(ts)) ? unread(w, ts) : negative(w, body(ts), depth); }
    if (ts.stream().anyMatch(t -> t instanceof Token.Reserved)){ return unread(w, ts); }
    if (ts.getFirst().is("hasOutcome")){ return outcomes.stream().flatMap(k -> { var x= w.copy(); return fact(x, World.join(body(ts), k, List.of(x.fresh("Symbol"))), depth).stream(); }).toList(); }
    if (ts.getFirst().is("oneOf")){ return World.split(ts.subList(2, ts.size() - 1), ",").stream().flatMap(e -> fact(w.copy(), e, depth).stream()).toList(); }
    var here= w.at;
    var meanings= matching(w, terms, ts).toList();
    if (!meanings.isEmpty()){ return hypothetical(first(meanings.stream().flatMap(t -> apply(w.copy(), t, ts, depth, false).stream()), false), here); }
    if (matching(w, defines, ts).findAny().isPresent()){ return hypothetical(action(w, ts, depth, false), here); }
    return todos.stream().filter(t -> canBe(w, t, ts)).flatMap(t -> {
      var x= w.copy();
      if (!equal(x, again(x, t, new HashMap<>()), ts)){ return Stream.of(); }
      x.trail.add(new Move(depth, "fact", ts, null));
      return know(x, x.at, ts).stream();
    }).toList();
  }
  private static List<World> hypothetical(List<World> ws, int at){ ws.forEach(x -> x.at = at); return ws; }
  private List<World> unread(World w, List<Token> ts){ w.unread.add(unknown(w, w.at, ts)); return List.of(w); }
  private List<World> negative(World w, List<Token> body, int depth){
    var isOutcome= body.getFirst().is("hasOutcome");
    var inside= isOutcome ? body(body) : body;
    if (isPrimitive(isOutcome ? inside : body) || isOutcome && isPrimitiveCall(inside)){
      if (isOutcome && isDefined(World.join(inside, "returns", w.opened(List.of(new Token.Wild("Symbol", null)))))){ return coded(w, body, depth, true); }
      return look(w, w.at, isOutcome ? inside : call(body)).stream().flatMap(f -> absent(f.world, body, depth, isOutcome ? inside : call(body)).stream()).toList();
    }
    return coded(w, body, depth, true);
  }
  ///Nothing known about the call is not a reason to say that it does not hold.
  private List<World> absent(World x, List<Token> body, int depth, List<Token> call){
    var state= x.states.get(x.at);
    var isKnown= state.known().stream().anyMatch(k -> World.same(x.on(k.call()), x.on(call))) || state.negations().stream().anyMatch(n -> World.same(x.on(n), x.on(body)));
    if (!isKnown && x.isFixed){ return unread(x, not(body)); }
    var isOld= !isKnown && isInherited(x, call);
    if (isOld && state.parent() != -1){ guess(x, x.at, not(body)); }
    x.trail.add(new Move(depth, "fact", not(body), null));
    x.states.get(isOld ? root(x, x.at) : x.at).negations().add(body);
    return state.known().stream().allMatch(k -> isAllowed(x, k, body)) ? List.of(x) : List.of();
  }
  private String unknown(World w, int s, List<Token> ts){
    var state= w.states.get(s);
    var inside= isNot(ts) ? body(ts) : ts;
    var call= shown(w.on(call(inside.getFirst().is("hasOutcome") ? body(inside) : inside)));
    return state.parent() == -1 ? "Nothing is known about "+call : "No Story says what "+call+" is "+(state.action().isEmpty() ? "when the world has changed" : "after "+shown(w.on(state.action())));
  }
  private String shown(List<Token> ts){ return disp(text(ts).replaceAll("''+", "'")); }
  private boolean isPrimitiveCall(List<Token> call){ return outcomes.stream().anyMatch(k -> isPrimitive(World.join(call, k, List.of(new Token.Wild("Symbol", null))))); }
  ///Adds the conditions such that the known text is not the negated one.
  private boolean isAllowed(World w, Known k, List<Token> negated){
    var isOutcome= negated.getFirst().is("hasOutcome");
    var body= w.on(isOutcome ? body(negated) : negated);
    if (k.kind().equals("none") || k.kind().equals("holds") && isOutcome || !isOutcome && !k.kind().equals(kind(body))){ return true; }
    var mine= w.on(k.call());
    if (!World.same(mine, call(body))){
      if (hasNames(mine, body) && w.copy().equal(mine, call(body))){ w.fact(World.join(mine, "≠", call(body))); }
      return true;
    }
    if (isOutcome || k.value().isEmpty()){ return false; }
    var x= w.copy();
    x.freeze();
    var size= x.facts.size();
    if (!x.equal(k.value(), value(body))){ return true; }
    if (x.facts.size() == size){ return false; }
    w.fact(not(World.join(w.on(k.value()), "=", value(body))));
    return true;
  }
  ///The state knows that the text holds.
  private List<World> know(World w, int s, List<Token> ts){
    return look(w, s, call(ts)).stream().flatMap(f -> {
      var x= f.world;
      if (f.known.isPresent()){ return f.known.get().kind().equals(kind(ts)) && x.equal(f.known.get().value(), value(ts)) ? Stream.of(x) : Stream.of(); }
      if (!x.isFixed){
        return add(x, isInherited(x, ts) ? root(x, s) : s, new Known(call(ts), kind(ts), value(ts))) ? Stream.of(x) : Stream.of();
      }
      if (isAny && x.on(call(ts)).stream().anyMatch(t -> t instanceof Token.Meta m && !x.isFrozen(m))){ return known(x, s, ts); }
      var from= isInherited(x, ts) ? root(x, s) : s;
      var isWorld= from < x.frozenStates && x.states.get(from).parent() == -1 && x.on(call(ts)).stream().allMatch(t -> !(t instanceof Token.Meta m) || x.isFrozen(m) && x.isPlain(m));
      if (isWorld && !kind(ts).equals("holds")){ throw new Needs(from, x.on(call(ts))); }
      x.unread.add(unknown(x, s, ts));
      return Stream.of(x);
    }).toList();
  }
  ///A Story about each state is about all the calls that the state knows.
  private boolean isAny= false;
  private Stream<World> known(World w, int s, List<Token> ts){
    return w.states.get(s).known().stream().filter(k -> k.kind().equals(kind(ts)) && hasNames(k.call(), ts)).flatMap(k -> {
      var x= w.copy();
      return x.equal(k.call(), call(ts)) && x.equal(k.value(), value(ts)) && x.facts.size() == w.facts.size() ? Stream.of(x) : Stream.of();
    });
  }
  ///Two calls with the same text have the same result.
  private boolean add(World w, int s, Known k){
    var call= w.on(k.call());
    w.states.get(s).known().stream().filter(o -> hasNames(o.call(), call) && w.copy().equal(o.call(), call)).toList().forEach(o -> {
      var differ= World.join(w.on(o.call()), "≠", call);
      w.fact(o.kind().equals(k.kind()) ? World.same(w.on(o.value()), w.on(k.value())) ? yes : World.join(differ, "or", World.join(w.on(o.value()), "=", w.on(k.value()))) : differ);
    });
    w.states.get(s).known().add(k);
    return w.states.get(s).negations().stream().allMatch(n -> isAllowed(w, k, n));
  }
  ///What the call gives in the state: known, or given by a Story about the action before the state.
  private List<Found> look(World w, int s, List<Token> line){
    var call= w.on(line);
    var state= w.states.get(s);
    var old= state.known().stream().filter(k -> World.same(w.on(k.call()), call)).findFirst();
    if (old.isPresent()){ return List.of(new Found(w, old)); }
    if (state.negations().stream().anyMatch(n -> n.getFirst().is("hasOutcome") && World.same(w.on(body(n)), call))){ return List.of(new Found(w, Optional.of(new Known(call, "none", List.of())))); }
    if (state.parent() == -1){ return List.of(new Found(w, Optional.empty())); }
    var res= first(laws.stream().filter(l -> hasNames(l.action, state.action())).flatMap(l -> given(w, s, l, call).stream()), false);
    if (w.isFixed && res.stream().anyMatch(f -> f.world.facts.size() > w.facts.size() || f.world.unread.size() > w.unread.size())){ return List.of(new Found(w, Optional.empty())); }
    var all= !res.isEmpty() || !isInherited(w, call) ? res : look(w, state.parent(), call).stream().peek(f -> guess(f.world, s, call)).toList();
    all.forEach(f -> f.known.ifPresent(k -> f.world.states.get(s).known().add(k)));
    return all.isEmpty() ? List.of(new Found(w, Optional.empty())) : all;
  }
  ///What no Story says to change stays the same, but an error never uses it.
  private boolean isInherited(World w, List<Token> call){ return !w.isNew && (isDotted(call) || isReading(call)); }
  private static int root(World w, int s){ return w.states.get(s).parent() == -1 ? s : root(w, w.states.get(s).parent()); }
  private List<Found> given(World w, int s, Law law, List<Token> call){
    var names= new HashMap<String,Integer>();
    var x= w.copy();
    var action= x.states.get(s).action();
    if (!equal(x, again(x, law.action, names), x.on(action))){ return List.of(); }
    var afters= renamed(x, law.afters, names).stream().filter(l -> l.rows.size() == 1).toList();
    return afters.stream().flatMap(l -> meaning(x.copy(), l.text()).stream()).flatMap(m -> m.lines.stream().filter(l -> isState(l) && !isNot(l) && isPrimitive(l) && hasNames(l, call)).flatMap(l -> {
      var y= m.world.copy();
      if (!y.equal(call(l), call)){ return Stream.of(); }
      m.lines.stream().filter(o -> !isState(o)).forEach(y::fact);
      var here= y.at;
      y.at = y.states.get(s).parent();
      y.trail.add(new Move(0, "law", l, law.origin));
      var size= y.trail.size();
      return all(y, renamed(y, law.facts, names), deepest - 1, false).stream().peek(z -> z.at = here).peek(z -> z.trail.subList(size, z.trail.size()).clear()).map(z -> new Found(z, Optional.of(new Known(z.on(call), kind(l), value(l)))));
    })).toList();
  }
  private record Meaning(World world, List<List<Token>> lines){}
  ///The lines of a Terminology that has only facts and only one section.
  private List<Meaning> meaning(World w, List<Token> line){
    var ts= w.on(line);
    if (!isState(ts) || isNot(ts)){ return List.of(new Meaning(w, List.of(ts))); }
    var found= matching(w, terms, ts).toList();
    if (found.size() != 1){ return List.of(new Meaning(w, List.of(ts))); }
    var ls= lines(found.getFirst().steps());
    if (!ls.stream().allMatch(l -> l.isFact() && l.rows.size() == 1)){ return List.of(new Meaning(w, List.of(ts))); }
    var names= new HashMap<String,Integer>();
    if (!equal(w, again(w, found.getFirst().head(), names), ts)){ return List.of(); }
    return renamed(w, ls, names).stream().reduce(List.of(new Meaning(w, List.of())), (ms, l) -> ms.stream().flatMap(m -> meaning(m.world, l.text()).stream().map(o -> new Meaning(o.world, Stream.concat(m.lines.stream(), o.lines.stream()).toList()))).toList(), (_, b) -> b);
  }
  ///A result of the operation exists: any text of the form that the Todo declares.
  private boolean extend(World w, int s, List<Token> call){
    var isThrown= w.states.get(s).negations().stream().anyMatch(n -> kind(n).equals("returns") && World.same(w.on(call(n)), w.on(call)));
    for (var k : isThrown ? List.of("throws") : outcomes){
      for (var t : todos){
        var x= w.copy();
        if (!kind(t).equals(k) || !hasNames(t, call)){ continue; }
        var names= new HashMap<String,Integer>();
        if (!x.equal(call(again(x, t, names)), call)){ continue; }
        var value= value(again(w, t, names));
        return add(w, s, new Known(call, k, value));
      }
    }
    return false;
  }
  ///Chooses the result, unless the world is already fixed by who asked for it.
  private boolean serve(World w, Needs n){
    if (!w.isFixed){ return extend(w, n.state, n.call); }
    if (n.state < w.frozenStates && n.call.stream().allMatch(t -> !(t instanceof Token.Meta m) || w.isFrozen(m))){ throw n; }
    return false;
  }
  ///The text as a new Terminology about the known results. It is false when no way to do its lines has only conditions that hold.
  private Optional<Coded> code(World w, List<Token> line, int depth){
    for (int i= 0; i < 12; i += 1){
      try{ return Optional.of(tryCode(w, line, depth)); }
      catch (Needs n){ if (!serve(w, n)){ return Optional.empty(); } }
      catch (TooLong t){ return Optional.empty(); }
    }
    return Optional.empty();
  }
  ///The last guess of the text that is becoming a Terminology, also when no way to do its lines is left.
  private String guessed= "";
  private void guess(World w, int s, List<Token> ts){ guessed = unknown(w, s, ts); w.guess = guessed; }
  private record Coded(List<Token> line, Set<String> unread, String guess){ boolean isRead(){ return unread.isEmpty(); } }
  private Coded tryCode(World w, List<Token> line, int depth){
    var x= w.copy();
    x.freeze();
    x.unread.clear();
    var size= x.facts.size();
    x.kept.clear();
    var old= guessed;
    guessed = "";
    var res= code(fact(x, x.opened(x.on(line)), depth).stream().map(y -> new Way(y, size, w.formNames())).toList());
    guessed = guessed.isEmpty() ? old : guessed;
    return res;
  }
  private record Way(World world, int size, Set<String> forms){ List<List<List<Token>>> rows(){ return Stream.concat(world.forms(forms), world.facts.stream().skip(size).map(world::rows)).toList(); } }
  private Coded code(List<Way> ways){
    var unread= ways.stream().flatMap(y -> y.world.unread.stream()).collect(Collectors.toCollection(LinkedHashSet::new));
    if (ways.isEmpty()){ return new Coded(no, Set.of(), guessed); }
    if (ways.stream().anyMatch(y -> y.world.unread.isEmpty() && y.rows().isEmpty())){ return new Coded(yes, Set.of(), guessed); }
    var frozen= ways.stream().flatMap(y -> y.rows().stream().flatMap(List::stream).flatMap(List::stream).filter(t -> t instanceof Token.Meta m && y.world.isFrozen(m)).map(t -> (Token.Meta)t)).toList();
    if (frozen.stream().anyMatch(m -> !ways.getFirst().world.isPlain(m))){ return new Coded(List.of(World.character("?"), World.character("?")), Set.of("A line has a sequence"), guessed); }
    var arguments= frozen.stream().map(Token.Meta::text).distinct().map(n -> frozen.stream().filter(m -> m.is(n)).findFirst().get()).toList();
    var head= new ArrayList<Token>(List.of(World.character("run"+(count += 1)+"$"), World.character("(")));
    arguments.forEach(m -> { head.add(m); head.add(World.character(",")); });
    head.add(World.character(")"));
    ways.forEach(y -> tests.add(section(Kind.Terminology, head, Stream.concat(y.rows().stream(), y.world.unread.stream().map(_ -> List.of(List.of(World.character("?"), World.character("?"))))).toList(), List.of())));
    return new Coded(List.copyOf(head), unread, guessed);
  }
  private static Story section(Kind k, List<Token> head, List<List<List<Token>>> facts, List<List<Token>> afters){
    var line= new model.Line(List.of(), Source.of("run", "").line(0), "");
    var steps= new ArrayList<Step>();
    facts.forEach(rows -> rows.forEach(ts -> steps.add(step(line, "fact", ts))));
    afters.forEach(ts -> steps.add(step(line, "after", ts)));
    return new Story(new Block(k, line, line.code(), line.code(), List.of(), List.of()), head, List.of(), List.copyOf(steps));
  }
  private static Step step(model.Line line, String keyword, List<Token> ts){ return new Step(line, 'A', ts.isEmpty() ? ".." : keyword, Optional.empty(), ts, ts.isEmpty() ? new model.Cond.Dots() : Conditions.premise(ts)); }
  private List<World> coded(World w, List<Token> body, int depth, boolean isNegated){
    var c= code(w, body, depth).filter(Coded::isRead);
    if (c.isEmpty()){ return unread(w, isNegated ? not(body) : body); }
    if (!c.get().guess.isEmpty()){ w.guess = c.get().guess; }
    if (World.same(c.get().line, isNegated ? yes : no)){ return List.of(); }
    if (!World.same(c.get().line, isNegated ? no : yes)){ w.fact(isNegated ? not(c.get().line) : c.get().line); }
    w.trail.add(new Move(depth, "fact", isNegated ? not(body) : body, null));
    return List.of(w);
  }
  ///What a Story says about the state, or about the outcome of an action: its facts are not all true, or its formal lines hold.
  private List<World> conclude(World w, int s, Law law, Optional<List<Token>> action){
    for (int i= 0; i < 6; i += 1){
      try{ return tryConclude(w, s, law, action); }
      catch (Needs n){ if (action.isEmpty() || !serve(w, n)){ return List.of(w); } }
    }
    return List.of(w);
  }
  private List<World> tryConclude(World w, int s, Law law, Optional<List<Token>> action){
    var x= w.copy();
    x.freeze();
    x.kept.clear();
    x.unread.clear();
    var size= x.facts.size();
    var names= new HashMap<String,Integer>();
    if (action.isPresent() && !equal(x, again(x, law.action, names), action.get())){ return List.of(w); }
    x.at = s;
    isAny = action.isEmpty();
    var all= renamed(x, law.facts, names);
    var ways= List.<World>of();
    try{ ways = all(x, all, deepest - 1, false).stream().filter(y -> y.unread.isEmpty()).toList(); }
    finally{ isAny = false; }
    for (var y : ways){
      for (var l : renamed(y, law.afters, names)){
        if (l.rows.size() > 1){ continue; }
        var after= y.on(l.text());
        if (isState(after)){
          if (action.isPresent()){ continue; }
          for (var o : contradicting(y, s, after)){
            var c= code(List.of(new Way(o, size, w.formNames())));
            if (World.same(c.line, yes)){ return List.of(); }
            if (c.isRead()){ w.fact(not(c.line)); }
          }
          continue;
        }
        var z= y.copy();
        z.fact(negated(after));
        var isAlone= new Way(y, size, w.formNames()).rows().isEmpty() && after.stream().allMatch(t -> !(t instanceof Token.Meta m) || y.isFrozen(m));
        var c= isAlone ? new Coded(negated(after), Set.of(), guessed) : code(List.of(new Way(z, size, w.formNames())));
        if (c.isRead()){ w.fact(isAlone ? after : not(c.line)); }
      }
    }
    return List.of(w);
  }
  ///The state knows the opposite, for a call that the line can be about.
  private List<World> contradicting(World w, int s, List<Token> after){
    var isNot= isNot(after);
    var body= isNot ? body(after) : after;
    var isOutcome= body.getFirst().is("hasOutcome");
    var call= isOutcome ? body(body) : call(body);
    var isAny= !isOutcome && value(body).size() == 1 && value(body).getFirst() instanceof Token.Wild;
    return w.states.get(s).known().stream().filter(k -> hasNames(k.call(), call) && (isOutcome ? k.kind().equals("none") != isNot : isAny && k.kind().equals(kind(body)) == isNot)).flatMap(k -> {
      var x= w.copy();
      return x.equal(k.call(), call) && x.facts.size() == w.facts.size() ? Stream.of(x) : Stream.of();
    }).toList();
  }
  private void oblige(World run, World w, Line l){
    if (l.rows.size() > 1){
      if (l.rows.stream().anyMatch(this::isState)){ unsure(run, w, l.text()); return; }
      checks.add(new Check(run, w, w.rows(l.rows), l.text(), ""));
      return;
    }
    var ts= w.on(l.text());
    if (!isState(ts)){ if (!w.used.isEmpty()){ checks.add(new Check(run, w, List.of(ts), ts, "")); } return; }
    var isNot= isNot(ts);
    var body= isNot ? body(ts) : ts;
    var isOutcome= body.getFirst().is("hasOutcome");
    var call= isOutcome ? body(body) : call(body);
    var isDefined= isOutcome ? outcomes.stream().anyMatch(k -> isDefined(World.join(call, k, List.of(new Token.Wild("Symbol", null))))) : isDefined(body);
    if (w.used.isEmpty() && !isDefined){ return; }
    var x= w.copy();
    if (!isDefined && !body.getFirst().is("oneOf") && matching(w, terms, body).findAny().isEmpty()){ observe(run, x, ts, body, call, isNot, isOutcome); return; }
    var c= code(x, body, 1);
    if (c.isEmpty()){ unsure(run, w, ts); return; }
    if (!c.get().guess.isEmpty()){ x.guess = c.get().guess; }
    checks.add(new Check(run, x, List.of(isNot ? not(c.get().line) : c.get().line), ts, c.get().unread.stream().findFirst().orElse("")));
  }
  private void unsure(World run, World w, List<Token> ts){
    var x= w.copy();
    unread(x, ts);
    checks.add(new Check(run, x, List.of(yes), ts, ""));
  }
  private void observe(World run, World w, List<Token> ts, List<Token> body, List<Token> call, boolean isNot, boolean isOutcome){
    for (var f : look(w, w.at, call)){
      var x= f.world;
      if (f.known.isPresent()){ checks.add(new Check(run, x, List.of(x.on(condition(f.known.get(), body, isNot, isOutcome))), ts, "")); continue; }
      if ((x.states.get(x.at).parent() == -1 || isInherited(x, call)) && !kind(body).equals("holds") && extend(x, root(x, x.at), call)){ observe(run, x, ts, body, call, isNot, isOutcome); continue; }
      unsure(run, w, ts);
    }
  }
  private static List<Token> condition(Known k, List<Token> body, boolean isNot, boolean isOutcome){
    if (isOutcome){ return k.kind().equals("none") == isNot ? yes : no; }
    if (!k.kind().equals(kind(body))){ return isNot ? yes : no; }
    if (isNot){ return not(World.join(k.value(), "=", value(body))); }
    if (World.same(k.value(), value(body))){ return yes; }
    return Stream.of(List.of(World.character("interchangeable"), World.character("(")), k.value(), List.of(World.character(",")), value(body), List.of(World.character(")"), World.character("holds"))).flatMap(List::stream).toList();
  }
  ///The runs of the Story, up to its last action.
  private List<World> run(Story s){
    var now= List.of(world(s.steps().stream().map(Step::tokens).toList()));
    var invariant= new ArrayList<Line>();
    for (var l : lines(s.steps())){
      steps = 0;
      if (l.keyword.startsWith("invariant")){ invariant.add(l); }
      if (l.isAfter()){ now.forEach(x -> oblige(x, x, l)); continue; }
      if (l.isFact()){ now = first(now.stream().flatMap(x -> observed(x, l).stream()), true); continue; }
      now = first(now.stream().flatMap(x -> one(x.copy(), l, 0, true).stream()), true);
      now.forEach(x -> path(x).forEach(i -> invariant.forEach(v -> { var y= x.copy(); y.at = i; oblige(x, y, new Line("after", v.rows)); })));
    }
    now.forEach(x -> checks.add(new Check(x, x, List.of(yes), List.of(), "")));
    return now;
  }
  ///After an action the world can change before the next fact.
  private List<World> observed(World w, Line l){
    w.isNew = true;
    var res= new ArrayList<>(one(w.copy(), l, 0, true));
    var isSame= w.states.get(w.at).parent() == -1 || !isState(l.text()) || !res.isEmpty() && res.stream().allMatch(w::isSame);
    var other= w.copy();
    other.move(List.of());
    if (!isSame){ res.addAll(one(other, l, 0, true)); }
    res.forEach(x -> x.isNew = false);
    return res;
  }
  private static List<Integer> path(World w){
    var res= new ArrayList<Integer>();
    for (int i= w.at; w.states.get(i).parent() != -1; i = w.states.get(i).parent()){ res.add(i); }
    return res;
  }
  private List<World> assumed(World w, int s, Law law){
    var old= steps;
    steps = longest - longest / 10;
    try{ return conclude(w, s, law, Optional.empty()); }
    catch (TooLong t){ w.unread.add("The Story at "+where(law.origin)+" has too many runs"); return List.of(w); }
    finally{ steps = old; }
  }
  ///What the Stories about each state say holds in the states that come from nothing known.
  private List<World> assumed(World w){
    var now= List.of(w);
    for (int i= 0; i < w.states.size(); i += 1){
      var s= i;
      if (w.states.get(i).parent() != -1){ continue; }
      for (var law : invariants){ now = now.stream().flatMap(x -> assumed(x, s, law).stream()).toList(); }
    }
    return now;
  }
  private String where(Section s){ var head= origin.getOrDefault(s, s).block().head().code(); return head.source().name()+" line "+(head.line() + 1); }
  ///Then the Stories that follow say what is accepted when the aim is not possible.
  private boolean isRefused(Story s){ return s.block().kind() == Kind.AimStory && sections.stream().skip(sections.indexOf(s) + 1).filter(o -> o.block().kind() != Kind.AimStory && !isGenerated(o)).findFirst().filter(o -> o.block().kind() == Kind.AcceptStory).isPresent(); }
  ///Only the desugared design has it.
  private boolean isGenerated(Section s){ return origin.get(s).block().kind() != s.block().kind() || s instanceof Story t && characters(t.head()).anyMatch(c -> !names.contains(c) && c.matches("\\$?[a-z][a-zA-Z0-9]*")); }
  private String report(){
    var all= Stream.of(Kind.Story, Kind.AimStory, Kind.AcceptStory).flatMap(k -> stories(k).stream()).filter(s -> s.steps().stream().anyMatch(p -> isState(p.tokens())) && law(s).isEmpty() && !isRefused(s)).toList();
    var res= all.stream().map(s -> { var a= System.nanoTime(); var r= where(s)+": "+answer(s); if (Boolean.getBoolean("log")){ System.err.println((System.nanoTime() - a) / 1_000_000+" ms, "+steps+" steps, "+checks.size()+" checks, "+r); } return r; }).collect(Collectors.joining("\n"));
    errors.endRound(res);
    return res;
  }
  ///The checks of one Story that become an example of a world, with the Search of its examples.
  private record Case(Check check, World world, Search search){
    boolean isRead(){ return world.unread.isEmpty(); }
    boolean isDecided(){ return isRead() && !search.examples.isEmpty() && search.unknown == 0 && search.broken().isEmpty(); }
  }
  private String answer(Story s){
    isCut = false;
    checks.clear();
    tests.clear();
    engine.design.relations.removeIf(r -> r.name.startsWith("run"));
    engine.forget();
    var runs= run(s);
    var first= checks.stream().map(Check::run).distinct().sorted(Comparator.comparing(r -> r.trail.size())).limit(mostRuns).toList();
    var sorted= first.stream().flatMap(r -> checks.stream().filter(c -> c.run == r)).toList();
    isCut |= sorted.size() < checks.size();
    if (!isCut && checks.stream().allMatch(c -> c.run.used.isEmpty())){ return "not decided.\n  No Define is used."; }
    var cases= new LinkedHashMap<Check,List<Case>>();
    for (int round= 1; round <= rounds; round += 1){
      engine.values.height = round;
      for (var c : sorted){
        for (var k : cases.computeIfAbsent(c, _ -> assumed(c.world.copy()).stream().filter(World::isPossible).map(w -> new Case(c, w, search(s, w, c))).toList())){
          if (!k.isRead() || k.search.examples.size() >= enough){ continue; }
          k.search.run(sampler, Long.getLong("st", 100_000));
          if (Boolean.getBoolean("log")){ System.err.println("DBG "+k.search.examples.size()+" "+k.search.unknown); }
          if (k.search.broken().isEmpty()){ continue; }
          engine.forget();
          k.search.again();
          if (k.search.broken().isPresent() && k.world.guess.isEmpty()){ errors.attempt(origin.get(s).block(), () -> { throw broken(s, k); }); return "does not hold."; }
        }
      }
    }
    return result(runs, cases);
  }
  private String result(List<World> runs, Map<Check,List<Case>> cases){
    var all= cases.values().stream().flatMap(List::stream).toList();
    var possible= runs.stream().map(r -> all.stream().filter(k -> k.check.run == r).toList()).filter(ks -> !ks.isEmpty()).toList();
    var holds= possible.stream().filter(ks -> ks.stream().allMatch(Case::isDecided)).count();
    var others= possible.stream().filter(ks -> ks.stream().anyMatch(k -> k.isRead() && k.search.examples.isEmpty())).count();
    var unknown= possible.size() - holds - others;
    if (holds == 0){ return "not decided.\n  "+(all.isEmpty() && isCut ? "There are too many runs" : all.stream().filter(k -> !k.isDecided()).findFirst().map(this::why).orElse("No run is possible"))+"."; }
    return "holds in "+holds+(holds == 1 ? " run" : " runs")+(others == 0 ? "" : ", no example found of "+others)+(unknown == 0 ? "" : ", not decided in "+unknown)+(isCut ? ", and there are other runs." : ".")+(unknown == 0 ? "" : "\n  "+all.stream().filter(k -> !k.isDecided() && !(k.isRead() && k.search.examples.isEmpty())).findFirst().map(this::why).get()+".");
  }
  private String why(Case k){
    if (!k.isRead()){ return k.world.unread.iterator().next(); }
    if (k.search.broken().isPresent()){ return k.world.guess; }
    if (k.search.examples.isEmpty()){ return "No example of a run was found"; }
    return k.check.unread.isEmpty() ? "The search could not decide "+shown(k.check.line) : k.check.unread;
  }
  private Search search(Story s, World w, Check c){
    var all= used(Stream.of(w.all(), List.of(c.condition)));
    tests.removeAll(all);
    engine.design.add(all);
    if (Boolean.getBoolean("log")){ System.err.println("CASE "+w.unread+w.all().stream().map(r -> r.stream().map(this::text).toList()).toList()+" => "+c.condition.stream().map(this::text).toList()+" where "+all.stream().map(t -> text(((Story)t).head())+": "+((Story)t).steps().stream().map(p -> text(p.tokens())).toList()).toList()); }
    return new Search(engine, section(Kind.Story, List.of(), w.all(), c.condition), s);
  }
  ///The Terminology that these lines need, directly or not.
  private List<Section> used(Stream<List<List<List<Token>>>> all){
    var names= all.flatMap(List::stream).flatMap(List::stream).flatMap(List::stream).map(Token::text).collect(Collectors.toCollection(HashSet::new));
    for (int size= -1; size < names.size();){
      size = names.size();
      tests.stream().filter(t -> isUsed(t, names)).forEach(t -> ((Story)t).steps().forEach(p -> p.tokens().forEach(o -> names.add(o.text()))));
    }
    return tests.stream().filter(t -> isUsed(t, names)).toList();
  }
  private static boolean isUsed(Section t, Set<String> names){ return names.contains(((Story)t).head().getFirst().text()); }
  private DesignError broken(Story s, Case k){
    var env= k.search.broken().get().env();
    var lines= k.world.trail.stream().filter(m -> m.section() == null || !isGenerated(m.section())).map(m -> "  "+"  ".repeat(m.depth())+(m.keyword().equals("law") ? "(" : m.keyword()+" ")+concrete(k.world.on(m.text()), env)+(m.section() == null ? "" : m.keyword().equals("law") ? ", by the Story at "+where(m.section())+")" : "   //"+m.section().block().kind().keyword+" at "+where(m.section()))).toList();
    var trail= IntStream.range(0, lines.size()).filter(i -> lines.get(i).strip().startsWith("action ") || lines.indexOf(lines.get(i)) == i).mapToObj(lines::get).collect(Collectors.joining("\n"));
    return new DesignError(Code.BrokenRun, origin.get(s).block().head().code(), "This Story does not hold in this run:\n"+trail+"\n"+disp(concrete(k.check.line, env))+" does not hold.");
  }
  private String text(Txt t){ return t.size() == 0 ? "(empty)" : text(lexer.of(Source.of("", t.toString()).line(0))); }
  ///The metavariables with a value are replaced.
  private String concrete(List<Token> ts, Env env){
    if (ts.isEmpty()){ return ""; }
    var all= Pat.build(Pat.of(ts), env);
    if (all.isPresent()){ return text(all.get()); }
    return text(ts.stream().flatMap(t -> t instanceof Token.Meta m && m.index().matches("[0-9]*") ? env.name(new Pat.Var(m.nonTerminal(), m.primes(), m.index())).map(env::get).map(v -> v.characters.stream().map(World::character)).orElse(Stream.of(t)) : Stream.of(t)).toList());
  }
}
