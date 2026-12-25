package examples;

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
import forms.Language;
import forms.PrintDesugared;
import model.Block;
import model.Design;
import model.Kind;
import model.Section;
import model.Section.*;
import model.Source;
import model.Table;
import model.Table.Role;
import model.Token;
import parser.Brackets;
import parser.Conditions;
import parser.Lexer;
import parser.Parser;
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
  private enum Level{ Broken, Invariant, Against, NoCause, Unsure }
  ///The world is an example of a mistake when the condition does not hold.
  private record Check(Level level, Story story, World world, List<List<Token>> condition, List<Token> line){}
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
  ///The steps to write the runs of one Story.
  private static final int longest= 3_000;
  private static final long longestSearch= 300_000_000_000L;
  private static final int most= 40;
  private static final int deepest= 8;
  ///A Search with more examples has decided.
  private static final int enough= 200;
  private static final List<String> outcomes= List.of("returns", "throws");
  private final Design design;
  private final Table table;
  private final List<Productions> grammar;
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
  private List<Law> laws= List.of();
  private List<Law> invariants= List.of();
  ///An action that is not replaced by its Defines.
  private Optional<List<Token>> opaque= Optional.empty();
  private boolean isNoisy= false;
  private final List<Section> tests= new ArrayList<>();
  private final List<Check> checks= new ArrayList<>();
  private final Set<String> undecided= new LinkedHashSet<>();
  private final List<String> report= new ArrayList<>();
  private Runs(Design d){
    table = d.table();
    grammar = d.files().stream().flatMap(f -> f.sections().stream()).<Productions>mapMulti((s, out) -> { if (s instanceof Grammar g){ g.rules().forEach(r -> { if (r instanceof Productions p){ out.accept(p); } }); } }).toList();
    var pieces= PrintDesugared.files(d);
    design = Parser.of(pieces.entrySet().stream().map(e -> Source.of(e.getKey().source().name(), e.getValue().stream().map(PrintDesugared.Piece::text).collect(Collectors.joining("\n\n")))).toList());
    lexer = new Lexer(design.table());
    printer = new Printer(lexer);
    language = Language.of(design);
    var read= design.files().stream().flatMap(f -> f.sections().stream()).toList();
    var origins= pieces.values().stream().flatMap(List::stream).map(PrintDesugared.Piece::origin).toList();
    IntStream.range(0, read.size()).forEach(i -> outcome(read.get(i)).forEach(s -> origin.put(s, origins.get(i))));
    sections = List.copyOf(origin.keySet());
    todos = sections.stream().<List<Token>>mapMulti((s, out) -> { if (s instanceof Todo t){ out.accept(t.text()); } }).toList();
    defines = stories(Kind.Define);
    Stream.concat(todos.stream(), defines.stream().map(Story::head)).forEach(ts -> characters(call(ts)).forEach(imperative::add));
    imperative.addAll(design.table().with(Role.Module));
    var signatures= Stream.concat(Stream.of(design.preface()), design.files().stream()).flatMap(f -> f.sections().stream()).flatMap(s -> s instanceof Signature g ? characters(g.text()) : Stream.of());
    var formal= Stream.concat(signatures, grammar.stream().flatMap(p -> characters(p.tokens()))).collect(Collectors.toSet());
    imperative.removeAll(formal);
    var all= stories(Kind.Terminology);
    for (int size= -1; size < imperative.size();){
      size = imperative.size();
      all.stream().filter(t -> t.steps().stream().anyMatch(p -> isState(p.tokens()))).forEach(t -> characters(t.head()).filter(c -> !formal.contains(c)).forEach(imperative::add));
    }
    terms = all.stream().filter(t -> isState(t.head())).toList();
    laws = stories(Kind.Story).stream().map(this::law).flatMap(Optional::stream).toList();
    invariants = laws.stream().filter(l -> isNone(l.action)).toList();
    laws = laws.stream().filter(l -> !isNone(l.action)).toList();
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
  private Stream<World> each(Stream<World> ws, Function<World,List<World>> f){ return first(ws.flatMap(w -> f.apply(w).stream())).stream(); }
  private <T> List<T> first(Stream<T> ts){
    var res= ts.limit(most + 1).toList();
    isCut |= res.size() > most;
    return res.stream().limit(most).toList();
  }
  ///Some Stories have too many runs.
  private boolean isCut= false;

  ///All the ways to do the lines, starting from the last state of the world.
  private List<World> all(World w, List<Line> ls, int depth, boolean isReal){
    var now= List.of(w);
    for (var l : ls){ now = each(now.stream(), x -> one(x, l, depth, isReal)).toList(); }
    return now;
  }
  private List<World> one(World w, Line l, int depth, boolean isReal){
    steps += 1;
    if (steps > longest){ throw new TooLong(); }
    if (l.isAfter()){ return isReal ? List.of(w) : fact(w, l, depth); }
    if (isNoisy && w.isMoved){ w.root(); w.isMoved = false; }
    return l.isFact() ? fact(w, l, depth) : action(w, l.text(), depth, isReal);
  }
  private List<World> action(World w, List<Token> line, int depth, boolean isReal){
    var ts= w.on(line);
    if (isNone(ts)){ return List.of(w); }
    if (depth > deepest){ w.unread.add(text(ts)); return List.of(w); }
    var cases= opaque.filter(o -> hasNames(o, ts)).isPresent() ? List.<Story>of() : matching(w, defines, ts).toList();
    if (!cases.isEmpty()){ return first(cases.stream().flatMap(c -> apply(w.copy(), c, ts, depth, isReal).stream())); }
    if (opaque.isPresent() && hasNames(opaque.get(), ts)){ return perform(w, ts, depth); }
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
      if (l.rows.stream().anyMatch(this::isState)){ w.unread.add(l.rows.stream().map(ts -> ts.isEmpty() ? ".." : text(ts)).collect(Collectors.joining(" "))); return List.of(w); }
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
    var isMoved= w.isMoved;
    var meanings= matching(w, terms, ts).toList();
    if (!meanings.isEmpty()){ return hypothetical(first(meanings.stream().flatMap(t -> apply(w.copy(), t, ts, depth, false).stream())), here, isMoved); }
    if (matching(w, defines, ts).findAny().isPresent()){ return hypothetical(action(w, ts, depth, false), here, isMoved); }
    return todos.stream().filter(t -> canBe(w, t, ts)).flatMap(t -> {
      var x= w.copy();
      if (!equal(x, again(x, t, new HashMap<>()), ts)){ return Stream.of(); }
      x.trail.add(new Move(depth, "fact", ts, null));
      return know(x, x.at, ts).stream();
    }).toList();
  }
  private static List<World> hypothetical(List<World> ws, int at, boolean isMoved){ ws.forEach(x -> { x.at = at; x.isMoved = isMoved; }); return ws; }
  private List<World> unread(World w, List<Token> ts){ w.unread.add(text(ts)); return List.of(w); }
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
    if (x.isFixed && !isKnown){ return unread(x, not(body)); }
    x.trail.add(new Move(depth, "fact", not(body), null));
    state.negations().add(body);
    return state.known().stream().allMatch(k -> isAllowed(x, k, body)) ? List.of(x) : List.of();
  }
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
        var isOld= x.isInertial && isReading(ts);
        x.isGuess |= x.states.get(s).parent() != -1 && !isOld;
        return add(x, isOld ? root(x, s) : s, new Known(call(ts), kind(ts), value(ts))) ? Stream.of(x) : Stream.of();
      }
      if (isAny && x.on(call(ts)).stream().anyMatch(t -> t instanceof Token.Meta m && !x.isFrozen(m))){ return known(x, s, ts); }
      var isWorld= s < x.frozenStates && x.states.get(s).parent() == -1 && x.on(call(ts)).stream().allMatch(t -> !(t instanceof Token.Meta m) || x.isFrozen(m) && x.isPlain(m));
      if (isWorld && !kind(ts).equals("holds")){ throw new Needs(s, x.on(call(ts))); }
      x.unread.add(text(x.on(ts)));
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
    var res= first(laws.stream().filter(l -> hasNames(l.action, state.action())).flatMap(l -> given(w, s, l, call).stream()));
    if (w.isFixed && res.stream().anyMatch(f -> f.world.facts.size() > w.facts.size() || f.world.unread.size() > w.unread.size())){ return List.of(new Found(w, Optional.empty())); }
    if (!res.isEmpty()){ res.forEach(f -> f.world.states.get(s).known().add(f.known.get())); return res; }
    if (!w.isInertial || !isReading(call)){ return List.of(new Found(w, Optional.empty())); }
    return look(w, state.parent(), call).stream().peek(f -> f.known.ifPresent(k -> f.world.states.get(s).known().add(k))).toList();
  }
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
      var isMoved= y.isMoved;
      y.at = y.states.get(s).parent();
      y.isMoved = false;
      y.trail.add(new Move(0, "law", l, law.origin));
      var size= y.trail.size();
      return all(y, renamed(y, law.facts, names), deepest - 1, false).stream().peek(z -> { z.at = here; z.isMoved = isMoved; }).peek(z -> z.trail.subList(size, z.trail.size()).clear()).map(z -> new Found(z, Optional.of(new Known(z.on(call), kind(l), value(l)))));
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
    }
    return Optional.empty();
  }
  private record Coded(List<Token> line, boolean isRead){}
  private Coded tryCode(World w, List<Token> line, int depth){
    var x= w.copy();
    x.freeze();
    x.unread.clear();
    var size= x.facts.size();
    x.kept.clear();
    return code(fact(x, x.opened(x.on(line)), depth).stream().map(y -> new Way(y, size, w.formNames())).toList());
  }
  private record Way(World world, int size, Set<String> forms){ List<List<List<Token>>> rows(){ return Stream.concat(world.forms(forms), world.facts.stream().skip(size).map(world::rows)).toList(); } }
  private Coded code(List<Way> ways){
    var isRead= ways.stream().allMatch(y -> y.world.unread.isEmpty());
    if (ways.isEmpty()){ return new Coded(no, true); }
    if (ways.stream().anyMatch(y -> y.world.unread.isEmpty() && y.rows().isEmpty())){ return new Coded(yes, true); }
    var frozen= ways.stream().flatMap(y -> y.rows().stream().flatMap(List::stream).flatMap(List::stream).filter(t -> t instanceof Token.Meta m && y.world.isFrozen(m)).map(t -> (Token.Meta)t)).toList();
    if (frozen.stream().anyMatch(m -> !ways.getFirst().world.isPlain(m))){ return new Coded(List.of(World.character("?"), World.character("?")), false); }
    var arguments= frozen.stream().map(Token.Meta::text).distinct().map(n -> frozen.stream().filter(m -> m.is(n)).findFirst().get()).toList();
    var head= new ArrayList<Token>(List.of(World.character("run"+tests.size()+"$"), World.character("(")));
    arguments.forEach(m -> { head.add(m); head.add(World.character(",")); });
    head.add(World.character(")"));
    ways.forEach(y -> tests.add(section(Kind.Terminology, head, Stream.concat(y.rows().stream(), y.world.unread.stream().map(_ -> List.of(List.of(World.character("?"), World.character("?"))))).toList(), List.of())));
    return new Coded(List.copyOf(head), isRead);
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
    x.isMoved = false;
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
            if (c.isRead){ w.fact(not(c.line)); }
          }
          continue;
        }
        var z= y.copy();
        z.fact(negated(after));
        var isAlone= new Way(y, size, w.formNames()).rows().isEmpty() && after.stream().allMatch(t -> !(t instanceof Token.Meta m) || y.isFrozen(m));
        var c= isAlone ? new Coded(negated(after), true) : code(List.of(new Way(z, size, w.formNames())));
        if (c.isRead){ w.fact(isAlone ? after : not(c.line)); }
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

  private void oblige(Level level, Story story, World w, Line l){
    if (l.rows.size() > 1){
      if (l.rows.stream().noneMatch(this::isState)){ checks.add(new Check(level, story, w, w.rows(l.rows), List.of())); return; }
      notDecided(level, story, l.text());
      return;
    }
    var ts= w.on(l.text());
    var isWorld= w.used.isEmpty() && level != Level.Invariant && level != Level.Against;
    if (!isState(ts)){ if (!isWorld){ checks.add(new Check(level, story, w, List.of(ts), ts)); } return; }
    var isNot= isNot(ts);
    var body= isNot ? body(ts) : ts;
    var isOutcome= body.getFirst().is("hasOutcome");
    var call= isOutcome ? body(body) : call(body);
    var isDefined= isOutcome ? outcomes.stream().anyMatch(k -> isDefined(World.join(call, k, List.of(new Token.Wild("Symbol", null))))) : isDefined(body);
    if (isWorld && !isDefined){ return; }
    var isTerm= matching(w, terms, body).findAny().isPresent();
    if (!isDefined && !isTerm && !body.getFirst().is("oneOf")){ observe(level, story, w, ts, body, call, isNot, isOutcome); return; }
    if (isNot){
      var ways= fact(w.copy(), w.opened(body), 1);
      ways.stream().filter(x -> !x.isGuess).forEach(x -> checks.add(new Check(level, story, x, List.of(no), ts)));
      ways.stream().filter(x -> x.isGuess).forEach(x -> checks.add(new Check(Level.Unsure, story, x, List.of(no), ts)));
      return;
    }
    var x= w.copy();
    var c= code(x, body, 1);
    if (c.isEmpty()){ unsure(level, story, w, l, ts); return; }
    checks.add(new Check(level, story, x, List.of(c.get().line), ts));
    if (!c.get().isRead && !w.isInertial){ unsure(level, story, w, l, ts); }
  }
  private void notDecided(Level level, Story story, List<Token> ts){ if (level != Level.Against){ undecided.add(where(story)+": "+original(ts)); } }
  ///Tries again in a world where nothing changes alone.
  private void unsure(Level level, Story story, World w, Line l, List<Token> ts){
    if (w.isInertial || level == Level.Against){ notDecided(level, story, ts); return; }
    var x= w.copy();
    x.isInertial = true;
    oblige(Level.NoCause, story, x, l);
  }
  private void observe(Level level, Story story, World w, List<Token> ts, List<Token> body, List<Token> call, boolean isNot, boolean isOutcome){
    var x= w.copy();
    observe(level, story, x, ts, body, call, isNot, isOutcome, look(x, x.at, call));
  }
  private void observe(Level level, Story story, World w, List<Token> ts, List<Token> body, List<Token> call, boolean isNot, boolean isOutcome, List<Found> found){
    for (var f : found){
      var x= f.world;
      if (f.known.isEmpty()){
        var root= root(x, x.at);
        if (x.states.get(x.at).parent() == -1 && !kind(body).equals("holds") && extend(x, root, call)){ observe(level, story, x, ts, body, call, isNot, isOutcome, look(x, x.at, call)); continue; }
        if (x.isInertial && isReading(call) && !isOutcome && !kind(body).equals("holds") && extend(x, root, call)){ observe(level, story, x, ts, body, call, isNot, isOutcome, look(x, x.at, call)); continue; }
        unsure(level, story, w, new Line("after", List.of(ts)), ts);
        continue;
      }
      var k= f.known.get();
      checks.add(new Check(level, story, x, List.of(x.on(condition(k, body, isNot, isOutcome))), ts));
    }
  }
  private static int root(World w, int s){
    var res= s;
    while (w.states.get(res).parent() != -1){ res = w.states.get(res).parent(); }
    return res;
  }
  private static List<Token> condition(Known k, List<Token> body, boolean isNot, boolean isOutcome){
    if (isOutcome){ return k.kind().equals("none") == isNot ? yes : no; }
    if (!k.kind().equals(kind(body))){ return isNot ? yes : no; }
    if (isNot){ return not(World.join(k.value(), "=", value(body))); }
    if (World.same(k.value(), value(body))){ return yes; }
    return Stream.of(List.of(World.character("interchangeable"), World.character("(")), k.value(), List.of(World.character(",")), value(body), List.of(World.character(")"), World.character("holds"))).flatMap(List::stream).toList();
  }

  private record Stage(Story story, List<World> quiet, List<World> noisy, List<Token> action){}
  private record End(Stage stage, int quiet, List<Check> checks){}
  private final List<Stage> stages= new ArrayList<>();
  private final Set<String> tooLong= new HashSet<>();
  ///Some runs of these Stories are not checked.
  private final Set<String> partial= new LinkedHashSet<>();
  private void limited(Story s, Runnable r){
    if (tooLong.contains(where(s))){ return; }
    var old= laws;
    steps = 0;
    isCut = false;
    try{ r.run(); }
    catch (TooLong t){ tooLong.add(where(s)); isCut = true; }
    if (isCut){ partial.add(where(s)); }
    checks.removeIf(c -> c.level == Level.Against && !other.containsKey(c));
    laws = old;
    opaque = Optional.empty();
    isNoisy = false;
  }
  private List<World> possible(Check c){
    var res= new ArrayList<World>();
    limited(c.story, () -> res.addAll(assumed(c.world.copy())));
    return res;
  }
  private void check(Story s){
    var quiet= run(s, false, Level.Broken);
    var noisy= run(s, true, Level.Broken);
    IntStream.range(0, quiet.size()).forEach(i -> stages.add(new Stage(s, quiet.get(i).worlds, noisy.get(i).worlds, quiet.get(i).action)));
  }
  private record Ends(List<World> worlds, List<Token> action){}
  private List<Ends> run(Story s, boolean isNoisy, Level level){
    this.isNoisy = isNoisy;
    var res= new ArrayList<Ends>();
    var w= world(s.steps().stream().map(Step::tokens).toList());
    var now= List.of(w);
    var invariant= new ArrayList<Line>();
    for (var l : lines(s.steps())){
      if (l.keyword.startsWith("invariant")){ invariant.add(l); }
      if (l.isAfter()){ if (!isNoisy){ now.forEach(x -> oblige(level, s, x, l)); } continue; }
      var before= now;
      now = each(before.stream().map(World::copy), x -> one(x, l, 0, true)).toList();
      if (l.isFact()){ continue; }
      if (!isNoisy){ now.forEach(x -> path(x).forEach(i -> invariant.forEach(v -> { var y= x.copy(); y.at = i; oblige(level, s, y, new Line("after", v.rows)); }))); }
      res.add(new Ends(now.stream().flatMap(x -> assumed(x.copy()).stream()).toList(), l.text()));
    }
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
    catch (TooLong t){ w.unread.add("the Story at "+where(law.origin)); return List.of(w); }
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
  private final Map<Story,List<World>> ran= new LinkedHashMap<>();
  private List<World> ran(Story define){
    var w= world(List.of());
    return action(w, again(w, define.head(), new HashMap<>()), 0, true).stream().filter(x -> x.trail.getFirst().section() == define).toList();
  }
  ///Every operation keeps what a Story says about each state.
  private void keep(Law law, List<World> ran){
    var observed= law.afters.stream().filter(l -> !isState(l.text()) || matching(ran.getFirst(), defines, l.text()).findAny().isPresent() || isReading(isNot(l.text()) ? body(l.text()) : l.text())).toList();
    if (observed.isEmpty()){ return; }
    for (var old : ran){
      var x= old.copy();
      if (x.states.get(x.at).parent() == -1){ continue; }
      var mine= new HashMap<String,Integer>();
      var facts= renamed(x, law.facts, mine);
      var afters= renamed(x, observed, mine);
      var inertial= x.copy();
      inertial.isInertial = true;
      var ways= all(x, facts, 0, false);
      var isGuess= ways.stream().anyMatch(y -> y.isGuess);
      ways.stream().filter(y -> !y.isGuess).forEach(y -> keep(Level.Invariant, law, y, observed, afters));
      if (isGuess){ all(inertial, facts, 0, false).stream().filter(y -> !y.isGuess).forEach(y -> keep(Level.NoCause, law, y, observed, afters)); }
    }
  }
  private void keep(Level level, Law law, World w, List<Line> old, List<Line> afters){
    IntStream.range(0, old.size()).forEach(i -> {
      var size= checks.size();
      oblige(level, law.origin, w, afters.get(i));
      checks.subList(size, checks.size()).forEach(c -> written.put(c, old.get(i).text()));
    });
  }
  ///Two Stories about the same action say different things about the same state.
  private void compare(Story first, Story second){
    var a= segment(first);
    var b= segment(second);
    if (a.isEmpty() || b.isEmpty() || !hasNames(a.get().action, b.get().action) || !kind(a.get().action).equals(kind(b.get().action))){ return; }
    laws = List.of(a.get());
    opaque = Optional.of(b.get().action);
    var w= world(second.steps().stream().map(Step::tokens).toList());
    var now= all(w, b.get().facts, 0, false);
    now = now.stream().flatMap(x -> action(x, b.get().action, 0, false).stream()).toList();
    now.forEach(x -> b.get().afters.forEach(l -> oblige(Level.Against, second, x, l)));
    checks.stream().filter(c -> c.level == Level.Against && !other.containsKey(c)).forEach(c -> other.put(c, first));
  }
  ///The line as the Story writes it.
  private final Map<Check,List<Token>> written= new IdentityHashMap<>();
  private final Map<Check,Story> other= new IdentityHashMap<>();
  private Optional<Law> segment(Story s){
    var ls= lines(s.steps());
    var i= IntStream.range(0, ls.size()).filter(j -> ls.get(j).keyword.equals("action")).findFirst();
    if (i.isEmpty() || isNone(ls.get(i.getAsInt()).text())){ return Optional.empty(); }
    return Optional.of(new Law(s, ls.subList(0, i.getAsInt()), ls.get(i.getAsInt()).text(), ls.stream().skip(i.getAsInt() + 1).takeWhile(Line::isAfter).toList()));
  }

  private String where(Section s){ var head= origin.getOrDefault(s, s).block().head().code(); return head.source().name()+" line "+(head.line() + 1); }
  private boolean isAim(Story s){ return s.block().kind() == Kind.AimStory; }
  ///Then the Stories that follow say what is accepted when the aim is not possible.
  private boolean hasAccept(Story s){ return sections.stream().skip(sections.indexOf(s) + 1).filter(o -> o.block().kind() != Kind.AimStory && !isGenerated(o)).findFirst().filter(o -> o.block().kind() == Kind.AcceptStory).isPresent(); }
  ///Only the desugared design has it.
  private boolean isGenerated(Section s){ return origin.get(s).block().kind() != s.block().kind() || s instanceof Story t && characters(t.head()).anyMatch(c -> !table.names().containsKey(c) && c.matches("\\$?[a-z][a-zA-Z0-9]*")); }
  private String report(){
    var start= System.nanoTime();
    var all= Stream.of(Kind.Story, Kind.AimStory, Kind.AcceptStory).flatMap(k -> stories(k).stream()).filter(s -> s.steps().stream().anyMatch(p -> isState(p.tokens()))).toList();
    var composed= all.stream().filter(s -> law(s).isEmpty()).toList();
    composed.forEach(s -> limited(s, () -> check(s)));
    var isLaw= invariants.stream().filter(l -> l.facts.stream().anyMatch(f -> isState(f.text()))).toList();
    defines.stream().filter(d -> !isGenerated(d) && !isLaw.isEmpty()).forEach(d -> limited(d, () -> ran.put(d, ran(d))));
    isLaw.forEach(l -> ran.values().stream().filter(ws -> !ws.isEmpty()).forEach(ws -> limited(l.origin, () -> keep(l, ws))));
    var plain= all.stream().filter(s -> s.block().kind() == Kind.Story).toList();
    IntStream.range(0, plain.size()).forEach(i -> plain.subList(i, plain.size()).forEach(s -> limited(s, () -> compare(plain.get(i), s))));
    var symbolic= System.nanoTime();
    var ready= checks.stream().flatMap(c -> possible(c).stream().map(w -> {
      var res= new Check(c.level, c.story, w, c.condition, c.line);
      if (other.containsKey(c)){ other.put(res, other.get(c)); }
      if (written.containsKey(c)){ written.put(res, written.get(c)); }
      return res;
    })).toList();
    var ends= stages.stream().map(s -> new End(s, s.quiet.size(), Stream.concat(s.quiet.stream(), s.noisy.stream()).map(w -> new Check(Level.Broken, s.story, w, List.of(yes), s.action)).toList())).toList();
    var file= new Design.File(Source.of("run", ""), used(Stream.concat(ready.stream(), ends.stream().flatMap(e -> e.checks.stream()))));
    var compiled= new Compiler(new Design(design.table(), design.preface(), Stream.concat(design.files().stream(), Stream.of(file)).toList()));
    var random= new Random(0);
    var engine= new Engine(compiled, random, false);
    var sampler= new Sampler(engine, random);
    var searches= new IdentityHashMap<Check,Search>();
    var bySearch= new HashMap<String,Search>();
    Stream.concat(ready.stream(), ends.stream().flatMap(e -> e.checks.stream())).forEach(c -> searches.put(c, bySearch.computeIfAbsent(c.world.all()+" "+c.condition, _ -> new Search(engine, section(Kind.Story, List.of(), c.world.all(), c.condition), c.story))));
    var rounds= 3;
    var needed= ready.stream().map(searches::get).collect(Collectors.toCollection(() -> Collections.newSetFromMap(new IdentityHashMap<>())));
    var growing= 0L;
    for (int round= 1; round <= rounds && System.nanoTime() - symbolic < longestSearch; round += 1){
      var before= System.nanoTime();
      sampler.grow(round);
      growing += System.nanoTime() - before;
      bySearch.values().stream().filter(s -> s.examples.size() < (needed.contains(s) ? enough : 1)).forEach(s -> s.run(sampler, Math.min(100_000, 2_000_000 / bySearch.size())));
    }
    engine.forget();
    bySearch.values().forEach(Search::again);
    var end= System.nanoTime();
    report.add(Stream.concat(composed.stream().map(s -> result(s, searches, ready, ends)), isLaw.stream().map(l -> where(l.origin)+": one state after each action, "+decided(l.origin, Level.Invariant, searches, ready))).collect(Collectors.joining("\n")));
    missing().forEach((setter, getter) -> report.add("WARNING NoStoryAfter. No Story says that \""+text(getter)+"\" gives what \""+text(setter)+"\" stores, so nothing is known about \""+text(call(getter))+"\" after this action. For example:\n  Story:\n  A action "+text(setter)+"\n  B after "+text(getter)));
    findings(searches, ready);
    impossible(searches, ends);
    if (partial.isEmpty()){ coverage(ends); }
    if (!partial.isEmpty()){ report.add("Not all checked, too many runs: "+String.join(", ", partial)); }
    if (!undecided.isEmpty()){ report.add("Not decided, nothing is known about some results ("+undecided.size()+"):\n"+undecided.stream().map(u -> "  "+u).collect(Collectors.joining("\n"))); }
    var laws= Stream.concat(this.laws.stream(), invariants.stream()).count();
    report.add(composed.size()+" Stories are checked, "+laws+" Stories say what the Todos do, "+bySearch.size()+" searches, "+file.sections().size()+" new Terminology, "+(symbolic - start) / 1_000_000+" ms to write the runs, "+(end - symbolic) / 1_000_000+" ms to search ("+growing / 1_000_000+" ms to grow the samples).");
    return String.join("\n\n", report);
  }
  ///The Terminology that the checks need, directly or not.
  private List<Section> used(Stream<Check> all){
    var names= all.flatMap(c -> Stream.concat(c.world.all().stream(), Stream.of(c.condition))).flatMap(List::stream).flatMap(List::stream).map(Token::text).collect(Collectors.toCollection(HashSet::new));
    for (int size= -1; size < names.size();){
      size = names.size();
      tests.stream().filter(t -> isUsed(t, names)).forEach(t -> ((Story)t).steps().forEach(p -> p.tokens().forEach(o -> names.add(o.text()))));
    }
    return tests.stream().filter(t -> isUsed(t, names)).toList();
  }
  private static boolean isUsed(Section t, Set<String> names){ return names.contains(((Story)t).head().getFirst().text()); }
  private String result(Story s, Map<Check,Search> searches, List<Check> ready, List<End> ends){
    var runs= ends.stream().filter(e -> e.stage.story == s).toList();
    var inertial= decided(s, Level.NoCause, searches, ready);
    return where(s)+": "+(runs.isEmpty() ? 0 : runs.getLast().quiet)+" runs, "+decided(s, Level.Broken, searches, ready)+(inertial.startsWith("0 checks") ? "" : ", and if nothing else changes "+inertial);
  }
  private String decided(Story s, Level level, Map<Check,Search> searches, List<Check> ready){
    var cs= ready.stream().filter(c -> c.story == s && c.level == level).map(searches::get).distinct().toList();
    var all= cs.stream().mapToInt(x -> x.examples.size()).sum();
    return cs.size()+" checks decided in "+(all - cs.stream().mapToInt(x -> x.unknown).sum())+" of "+all+" examples";
  }
  private void findings(Map<Check,Search> searches, List<Check> ready){
    var broken= new LinkedHashMap<String,List<Check>>();
    ready.stream().filter(c -> isUnsure(c) && searches.get(c).broken().isPresent()).forEach(c -> notDecided(c.level, c.story, c.line));
    ready.stream().filter(c -> !isUnsure(c) && !(isAim(c.story) && hasAccept(c.story)) && searches.get(c).broken().isPresent()).forEach(c -> broken.computeIfAbsent(c.level.ordinal()+where(c.story)+(c.line.isEmpty() ? "" : original(c.line)), _ -> new ArrayList<>()).add(c));
    broken.values().stream().sorted(Comparator.comparing(cs -> cs.getFirst().level)).forEach(cs -> {
      var best= cs.stream().min(Comparator.<Check,Integer>comparing(c -> c.world.trail.size()).thenComparing(c -> searches.get(c).broken().get().env().size())).get();
      var isError= broken.values().stream().anyMatch(o -> o.getFirst().level.compareTo(Level.Against) <= 0 && where(o.getFirst().story).equals(where(best.story)));
      var isOld= best.level.compareTo(Level.Against) > 0 && isError || best.level == Level.NoCause && silent(best).startsWith("No Story says what") && missing().keySet().stream().anyMatch(t -> silent(best).contains("\""+text(t)+"\""));
      if (!isOld){ report.add(message(best, searches.get(best).broken().get().env(), cs.size())); }
    });
  }
  ///The operations that store a state, with the ones that read it, when no Story connects them.
  private Map<List<Token>,List<Token>> missing(){
    var res= new LinkedHashMap<List<Token>,List<Token>>();
    todos.stream().filter(t -> laws.stream().noneMatch(l -> hasNames(l.action, t))).forEach(t -> {
      var names= String.join(" ", outside(t));
      if (names.contains(" ← ")){ todos.stream().filter(o -> kind(o).equals("returns") && String.join(" ", outside(o)).startsWith(names.replaceAll(" ← .*", " ").replace("$", ".")+"returns")).forEach(o -> res.put(t, o)); }
    });
    return res;
  }
  ///A fact that is not read could make the run impossible.
  private static boolean isUnsure(Check c){ return c.level == Level.Unsure || !c.world.unread.isEmpty(); }
  private String original(List<Token> ts){ return text(ts).replaceAll("''+", "'"); }
  private String message(Check c, Env env, int size){
    var kind= origin.get(c.story).block().kind().keyword;
    var what= switch(c.level){
      case Broken -> "ERROR BrokenRun. This "+kind+" does not hold in this run:";
      case NoCause -> "WARNING NoCause. "+silent(c)+" If nothing else changes, this "+kind+" does not hold in this run:";
      case Invariant -> "ERROR NotKept. This "+kind+" can become false with this action:";
      case Against -> "ERROR AgainstStory. This "+kind+" and the one at "+where(other.get(c))+" can not both hold:";
      case Unsure -> throw new AssertionError();
    };
    var lines= c.world.trail.stream().filter(m -> m.section() == null || !isGenerated(m.section())).map(m -> "  "+"  ".repeat(m.depth())+(m.keyword().equals("law") ? "(" : m.keyword()+" ")+concrete(c.world.on(m.text()), env)+(m.section() == null ? "" : m.keyword().equals("law") ? ", by the Story at "+where(m.section())+")" : "   //"+m.section().block().kind().keyword+" at "+where(m.section()))).toList();
    var mine= Stream.concat(c.story.steps().stream().flatMap(p -> p.tokens().stream()).filter(t -> t instanceof Token.Meta).map(t -> World.base((Token.Meta)t)), Stream.of("n", "m")).toList();
    var values= env.values().entrySet().stream().filter(e -> mine.contains(e.getKey().replaceAll("#.*", ""))).map(e -> e.getKey().replace("#", "")+" = "+text(e.getValue())).sorted().toList();
    return where(c.story)+": "+what+"\n"+IntStream.range(0, lines.size()).filter(i -> lines.get(i).strip().startsWith("action ") || lines.indexOf(lines.get(i)) == i).mapToObj(lines::get).collect(Collectors.joining("\n"))+"\nbut this line does not hold: "+text(written.getOrDefault(c, c.line))+"\nwhich is here: "+concrete(c.line, env)+(values.isEmpty() || written.containsKey(c) ? "" : "\nwith "+String.join(", ", values))+(size > 1 ? "\n("+(size - 1)+" more runs)" : "");
  }
  ///The actions that no Story talks about are the most likely reason.
  private String silent(Check c){
    var all= c.world.trail.stream().filter(m -> m.keyword().equals("action") && m.section() == null && !isObserver(m.text())).map(Move::text).toList();
    var found= todos.stream().filter(t -> all.stream().anyMatch(a -> hasNames(t, a)) && laws.stream().noneMatch(l -> hasNames(l.action, t))).map(this::text).distinct().toList();
    if (!found.isEmpty()){ return "No Story says what is true after "+found.stream().map(t -> "\""+t+"\"").collect(Collectors.joining(" and after "))+"."; }
    return "No Story says how "+all.stream().map(a -> todos.stream().filter(t -> hasNames(t, a)).findFirst().get()).map(this::text).distinct().map(t -> "\""+t+"\"").collect(Collectors.joining(" or "))+" changes what this line observes.";
  }
  private String text(Txt t){ return t.size() == 0 ? "(empty)" : text(lexer.of(Source.of("", t.toString()).line(0))); }
  ///The metavariables with a value are replaced.
  private String concrete(List<Token> ts, Env env){
    if (ts.isEmpty()){ return ""; }
    var all= Pat.build(Pat.of(ts), env);
    if (all.isPresent()){ return text(all.get()); }
    return text(ts.stream().flatMap(t -> t instanceof Token.Meta m && m.index().matches("[0-9]*") ? env.name(new Pat.Var(m.nonTerminal(), m.primes(), m.index())).map(env::get).map(v -> v.characters.stream().map(World::character)).orElse(Stream.of(t)) : Stream.of(t)).toList());
  }
  private void impossible(Map<Check,Search> searches, List<End> ends){
    var done= new HashSet<String>();
    ends.forEach(e -> {
      var s= e.stage;
      var cs= e.checks;
      if (isNone(s.action) || cs.stream().anyMatch(c -> !searches.get(c).examples.isEmpty()) || done.contains(where(s.story)) || !law(s.story).isEmpty()){ return; }
      done.add(where(s.story));
      var isSure= !partial.contains(where(s.story)) && (cs.isEmpty() || cs.stream().allMatch(c -> searches.get(c).why.isEmpty() && c.world.unread.isEmpty()));
      var kind= origin.get(s.story).block().kind().keyword;
      report.add(where(s.story)+": "+(isSure ? "ERROR NeverHappens. No Define lets "+text(s.action)+" go as this "+kind+" says." : "not decided. No example was found where "+text(s.action)+" goes as this "+kind+" says."));
    });
  }
  private void coverage(List<End> ends){
    var used= ends.stream().flatMap(e -> e.checks.stream()).flatMap(c -> c.world.used.stream()).collect(Collectors.toSet());
    var missing= defines.stream().filter(d -> !used.contains(d) && !isGenerated(d)).toList();
    var ran= new HashSet<>(used.stream().map(d -> shape((Story)d)).toList());
    var operations= new LinkedHashMap<String,List<Story>>();
    defines.stream().filter(d -> !isGenerated(d)).forEach(d -> operations.computeIfAbsent(text(call(d.head())).replaceAll("\\(.*", ""), _ -> new ArrayList<>()).add(d));
    var never= operations.entrySet().stream().filter(e -> missing.containsAll(e.getValue()) && !isDotted(e.getValue().getFirst().head())).map(Map.Entry::getKey).toList();
    if (!never.isEmpty()){ report.add("No Story runs these operations: "+String.join(", ", never)); }
    var cases= operations.entrySet().stream().filter(e -> !missing.containsAll(e.getValue())).flatMap(e -> e.getValue().stream()).filter(missing::contains).filter(d -> ran.add(shape(d))).map(d -> "  "+text(d.head())+", "+where(d)+last(d)).toList();
    if (!cases.isEmpty()){ report.add("No Story runs these cases ("+cases.size()+" of "+operations.values().stream().mapToInt(List::size).sum()+"):\n"+String.join("\n", cases)); }
  }
  ///Two Defines with the same actions can give the same error.
  private String shape(Story d){ return text(d.head())+last(d)+(last(d).isEmpty() ? where(d) : ""); }
  private String last(Story d){
    var l= d.steps().getLast();
    var generated= defines.stream().filter(o -> isGenerated(o) && hasNames(o.head(), l.tokens()) && kind(o.head()).equals(kind(l.tokens()))).findFirst();
    if (generated.isPresent()){ return ", when "+original(generated.get().steps().getLast().tokens()); }
    return origin.get(d).equals(d) || !kind(d.head()).equals("throws") ? "" : ", when "+text(l.tokens());
  }
}
