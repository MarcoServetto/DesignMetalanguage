package examples;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import examples.Premise.*;

final class Explorer{
  private static final int few= 4;
  private static final int longest= 3;
  private static final int deepest= 500;
  private static final int largest= 30_000;
  private static final long steps= 50_000;
  private record Ask(Engine.Goal goal, Set<Integer> ignored){
    Stream<Integer> needed(){ return IntStream.range(0, goal.arguments().size()).filter(i -> goal.arguments().get(i) == Txt.unknown && !ignored.contains(i)).boxed(); }
  }
  private record Answer(List<Txt> arguments, int depth, Supplier<List<Txt>> full){}
  private record Found(Env env, int depth, Supplier<Env> ignored){}
  private static final class Table{
    final Set<List<Txt>> visited= new HashSet<>();
    final Map<List<Txt>,Answer> answers= new HashMap<>();
    final List<Consumer<Answer>> users= new ArrayList<>();
  }
  private record Place(Ask root, Table table, List<Txt> given, int depth, UnaryOperator<List<Txt>> full){}
  private final Engine engine;
  private final Map<Ask,Table> tables= new HashMap<>();
  private final TreeMap<Integer,Deque<Runnable>> agenda= new TreeMap<>();
  private final Set<List<Object>> open= new HashSet<>();
  private boolean isCut= false;
  private int size= 0;
  Explorer(Engine engine){ this.engine = engine; }
  boolean isComplete(){ return agenda.isEmpty() && !isCut; }
  Optional<Boolean> holds(long steps, Premise p, Env env){
    var found= new boolean[1];
    solutions(env, List.of(p), List.of(), _ -> found[0] = true);
    explore(steps, () -> !found[0]);
    return found[0] ? Optional.of(true) : isComplete() ? Optional.of(false) : Optional.empty();
  }
  void explore(long steps, BooleanSupplier isOn){
    var end= engine.fuel - steps;
    while (isOn.getAsBoolean() && !agenda.isEmpty() && agenda.firstKey() < deepest && size < largest && engine.fuel > end){ step(); }
  }
  void solutions(Env known, List<Premise> facts, List<Premise> afters, Consumer<Env> out){
    var used= Stream.concat(facts.stream(), afters.stream()).flatMap(Explorer::names).toList();
    later(0, () -> run(facts, new Found(known, 0, () -> Env.empty), used, Optional.empty(), f -> filled(x -> afters.stream().flatMap(p -> p.unknown(x).stream()), f.env, e -> out.accept(f.ignored.get().and(e)))));
  }
  private void step(){
    engine.forget(200_000);
    var first= agenda.firstEntry();
    if (!isSure(20 * steps, first.getValue().getFirst())){ isCut = true; }
    first.getValue().removeFirst();
    size -= 1;
    if (first.getValue().isEmpty()){ agenda.remove(first.getKey()); }
  }
  private boolean isSure(long steps, Runnable search){
    var res= new boolean[1];
    engine.search(Engine.nothing, _ -> engine.within(steps, () -> res[0] = engine.search(Engine.nothing, _ -> search.run()).doubt == 0));
    return res[0];
  }
  private void later(int depth, Runnable task){
    if (size >= largest){ throw new Engine.Tired(); }
    size += 1;
    agenda.computeIfAbsent(depth, _ -> new ArrayDeque<>()).addLast(task);
  }
  private static Stream<String> names(List<Pat> ps){
    return ps.stream().flatMap(p -> switch(p){
      case Pat.Var v -> Stream.concat(Stream.of(name(v)), Stream.of(v.index().split("[+-]")));
      case Pat.Seq s -> Stream.of(names(s.element()), Stream.of(s.from().split("[+-]")), Stream.of(s.to().split("[+-]"))).flatMap(n -> n);
      case Pat.Lit _, Pat.Wild _ -> Stream.of();
    });
  }
  private static String name(Pat.Var v){ return v.nonTerminal()+"'".repeat(v.primes()); }
  private static Stream<String> names(Premise p){
    var bounds= p instanceof Each e ? Stream.of(e.from(), e.to()).flatMap(i -> Stream.of(i.split("[+-]"))) : Stream.<String>of();
    return Stream.concat(bounds, p.parts().flatMap(x -> switch(x){
      case Text t -> names(t.text());
      case Same s -> Stream.concat(names(s.left()), names(s.right()));
      default -> Stream.of();
    }));
  }
  private void run(List<Premise> todo, Found f, List<String> used, Optional<Tail> tail, Consumer<Found> out){
    engine.step();
    if (todo.isEmpty()){ out.accept(f); return; }
    var env= f.env;
    var hard= new ArrayList<Premise>();
    for (var p : Engine.ranked(todo, env)){
      var rest= todo.stream().filter(q -> q != p).toList();
      if (p instanceof Each e){ run(Stream.concat(e.positions(env).stream(), rest.stream()).toList(), f, used, tail, out); return; }
      if (p instanceof Or o){ o.all().forEach(a -> run(Stream.concat(Stream.of(a), rest.stream()).toList(), f, used, tail, out)); return; }
      var all= isOpen(p, env) ? Optional.<Set<Env>>empty() : solved(p, env);
      if (all.isPresent()){ all.get().forEach(e -> run(rest, new Found(e, f.depth, f.ignored), used, tail, out)); return; }
      hard.add(p);
    }
    var asked= Stream.concat(hard.stream(), todo.stream().filter(p -> p instanceof Text && !p.unknown(env).isEmpty())).filter(p -> !calls(p).isEmpty()).findFirst();
    if (asked.isPresent()){ ask(asked.get(), todo.stream().filter(q -> q != asked.get()).toList(), f, used, tail, out); return; }
    isCut |= !hard.isEmpty();
    var unknown= todo.stream().flatMap(p -> p.unknown(env).stream()).distinct().toList();
    if (unknown.isEmpty()){ return; }
    var v= unknown.stream().filter(u -> engine.values.all(u.nonTerminal()).isPresent()).findFirst().or(() -> unknown.stream().filter(u -> engine.values.isGeneric(u.nonTerminal())).findFirst()).orElse(unknown.getFirst());
    values(v, env).forEach(e -> run(todo, new Found(e, f.depth, f.ignored), used, tail, out));
  }
  private static List<Object> shape(Call c, Env env){ return List.of(c.relation(), Engine.arguments(c.arguments(), env).stream().map(a -> a == Txt.unknown).toList()); }
  private static List<Call> calls(Premise p){ return p instanceof Equal e && e.isDirect() ? e.left().calls().stream().filter(c -> c.relation().isDirect).map(c -> c.with(e.right().text())).toList() : Sampler.calls(p); }
  private boolean isOpen(Premise p, Env env){ return calls(p).stream().map(c -> shape(c, env)).anyMatch(open::contains); }
  private Optional<Set<Env>> solved(Premise p, Env env){
    var res= new LinkedHashSet<Env>();
    if (isSure(steps, () -> engine.premises(List.of(p), env, engine, res::add))){ return Optional.of(res); }
    if (!p.unknown(env).isEmpty()){ calls(p).forEach(c -> open.add(shape(c, env))); }
    return Optional.empty();
  }
  private record Tail(Place place, Relation.Rule rule){}
  private void ask(Premise p, List<Premise> rest, Found f, List<String> used, Optional<Tail> tail, Consumer<Found> out){
    isCut |= switch(p){ case Text t -> t.isCut(); case Equal e -> e.left().isCut() || e.right().isCut() || !engine.many.isEmpty(); default -> true; };
    for (var c : calls(p)){ for (var given : reached(p, Engine.arguments(c.arguments(), f.env)).toList()){
      if (!engine.isCall(c.relation(), given)){ continue; }
      var ignored= IntStream.range(0, given.size()).filter(i -> given.get(i) == Txt.unknown && isAny(c, i) && used.stream().filter(name((Pat.Var)c.arguments().get(i).getFirst())::equals).count() == 1).boxed().collect(Collectors.toSet());
      var ask= new Ask(new Engine.Goal(c.relation(), given), ignored);
      if (rest.isEmpty() && tail.isPresent() && isTail(tail.get(), c, ask)){
        var from= tail.get().place;
        var known= f.ignored.get().and(f.env);
        if (full(from, tail.get().rule, known, from.given).isEmpty()){ isCut = true; continue; }
        visit(new Place(from.root, from.table, given, f.depth + 1, a -> from.full.apply(full(from, tail.get().rule, known.and(ignored(c, ask, a)), a).get())));
        continue;
      }
      Consumer<Answer> use= a -> answered(c, ask, a, p, f, x -> run(rest, x, used, tail, out));
      var table= tables.get(ask);
      if (table == null){
        table = new Table();
        tables.put(ask, table);
        visit(new Place(ask, table, given, f.depth, a -> a));
      }
      table.users.add(use);
      List.copyOf(table.answers.values()).forEach(a -> later(Math.max(f.depth, a.depth + 1), () -> use.accept(a)));
    } }
  }
  private Stream<List<Txt>> reached(Premise p, List<Txt> all){ return p instanceof Equal e && !e.isDirect() && all.getLast() != Txt.unknown ? engine.reached(all.getLast()).map(t -> Unnoticed.withLast(all, t)) : Stream.of(all); }
  private static boolean isAny(Call c, int i){ return c.arguments().get(i).size() == 1 && c.arguments().get(i).getFirst() instanceof Pat.Var v && v.index().isEmpty() && c.relation().holes.get(i).size() == 1 && c.relation().holes.get(i).getFirst() instanceof Pat.Var h && h.nonTerminal().equals(v.nonTerminal()); }
  private boolean isTail(Tail t, Call c, Ask ask){
    var root= t.place.root;
    return c.relation() == root.goal.relation() && t.rule.indexes().equals(Indexes.none) && ask.ignored.equals(root.ignored) && ask.ignored.stream().allMatch(i -> isFree(c.relation().holes.get(i), new HashSet<>())) && ask.needed().toList().equals(root.needed().toList()) && ask.needed().allMatch(i -> isAny(c, i) && c.arguments().get(i).equals(t.rule.arguments().get(i))) && ask.needed().map(c.arguments()::get).distinct().count() == ask.needed().count();
  }
  private boolean isFree(List<Pat> text, Set<String> done){
    return text.stream().allMatch(p -> switch(p){
      case Pat.Lit _ -> true;
      case Pat.Var v -> isFree(v.nonTerminal(), done);
      case Pat.Wild w -> isFree(w.nonTerminal(), done);
      case Pat.Seq s -> isFree(s.element(), done);
    });
  }
  private boolean isFree(String nonTerminal, Set<String> done){ return !engine.values.hasGrammar(nonTerminal) || !done.add(nonTerminal) || engine.design.nonTerminals.get(nonTerminal).rules.stream().allMatch(r -> r.premises().isEmpty() && isFree(r.arguments().getFirst(), done)); }
  private void answered(Call c, Ask ask, Answer a, Premise p, Found f, Consumer<Found> out){
    var left= IntStream.range(0, a.arguments.size()).mapToObj(i -> ask.goal.arguments().get(i) == Txt.unknown ? a.arguments.get(i) : Txt.unknown).toList();
    var given= Engine.characters(ask.goal);
    var added= unnamed(left.stream()).filter(x -> !given.contains(x)).toList();
    var others= unnamed(f.env.values().values().stream()).filter(x -> !given.contains(x)).toList();
    renamed(added, others, Stream.of(given, added, others).flatMap(Collection::stream).collect(Collectors.toSet()), t -> t, r -> reached(p, left.stream().map(r).toList()).forEach(l -> engine.known(c.arguments(), l, List.of(), f.env, e -> out.accept(new Found(e, Math.max(f.depth, a.depth + 1), () -> f.ignored.get().and(ignored(c, ask, a.full.get().stream().map(r).toList())))))));
  }
  private Stream<String> unnamed(Stream<Txt> texts){ return texts.flatMap(t -> t.characters.stream()).filter(engine.values::isUnnamed).distinct(); }
  private void renamed(List<String> added, List<String> others, Set<String> used, UnaryOperator<Txt> done, Consumer<UnaryOperator<Txt>> out){
    if (added.isEmpty()){ out.accept(done); return; }
    var old= done.apply(Txt.of(added.getFirst())).get(0);
    engine.values.same(old, others, used).forEach(x -> renamed(added.subList(1, added.size()), others.stream().filter(o -> !o.equals(x)).toList(), Stream.concat(used.stream(), Stream.of(x)).collect(Collectors.toSet()), t -> swap(done.apply(t), old, x), out));
  }
  private static Txt swap(Txt t, String a, String b){ return t == Txt.unknown || a.equals(b) ? t : new Txt(t.characters.stream().map(c -> c.equals(a) ? b : c.equals(b) ? a : c).toList()); }
  private static Env ignored(Call c, Ask ask, List<Txt> full){ return ask.ignored.stream().map(i -> Env.empty.with(name((Pat.Var)c.arguments().get(i).getFirst()), full.get(i))).reduce(Env.empty, Env::and); }
  private Optional<List<Txt>> full(Place p, Relation.Rule rule, Env env, List<Txt> all){
    var full= some(p.root.ignored.stream().map(rule.arguments()::get).toList(), env);
    return full.map(e -> IntStream.range(0, all.size()).mapToObj(i -> p.root.ignored.contains(i) ? Pat.build(rule.arguments().get(i), e).get() : p.given.get(i) == Txt.unknown ? all.get(i) : p.given.get(i)).toList()).filter(t -> engine.areHoles(p.root.goal.relation(), t));
  }
  private void answer(Place p, Answer a){
    var key= p.root.needed().map(a.arguments::get).toList();
    if (p.table.answers.putIfAbsent(key, a) != null){ return; }
    size += 1;
    p.table.users.forEach(u -> later(a.depth + 1, () -> u.accept(a)));
  }
  private void visit(Place p){
    if (!p.table.visited.add(p.given)){ return; }
    var r= p.root.goal.relation();
    isCut |= r.isCut || r.rules.isEmpty() || Builtin.isComputed(r);
    r.rules.forEach(rule -> later(p.depth, () -> visit(p, rule)));
  }
  private static boolean isUsed(Place p, Relation.Rule rule, int i){ return !p.root.ignored.contains(i) || !rule.indexes().equals(Indexes.none); }
  private void visit(Place p, Relation.Rule rule){
    var used= Stream.concat(rule.premises().stream().flatMap(Explorer::names), IntStream.range(0, p.given.size()).filter(i -> isUsed(p, rule, i) || !isFree(p.root.goal.relation().holes.get(i), new HashSet<>())).mapToObj(rule.arguments()::get).flatMap(Explorer::names)).toList();
    engine.known(rule.arguments(), p.given, rule.indexes().selections(), Env.empty, env -> run(rule.premises(), new Found(env, p.depth, () -> Env.empty), used, Optional.of(new Tail(p, rule)), f -> conclude(p, rule, f)));
  }
  private void conclude(Place p, Relation.Rule rule, Found f){
    var needed= p.root.needed().toList();
    filled(x -> IntStream.range(0, p.given.size()).filter(i -> isUsed(p, rule, i)).boxed().flatMap(i -> Pat.unknown(rule.arguments().get(i), x)), f.env, env -> {
      if (!rule.indexes().hold(env)){ return; }
      var all= IntStream.range(0, p.given.size()).mapToObj(i -> p.given.get(i) != Txt.unknown || !needed.contains(i) ? p.given.get(i) : Pat.build(rule.arguments().get(i), env).get()).toList();
      var full= full(p, rule, f.ignored.get().and(env), all);
      if (full.isEmpty()){ isCut |= p.root.ignored.stream().anyMatch(i -> !Pat.isKnown(rule.arguments().get(i), env)); return; }
      engine.used.add(rule);
      answer(p, new Answer(all, f.depth, () -> p.full.apply(full.get())));
    });
  }
  private Optional<Env> some(List<List<Pat>> arguments, Env env){
    var unknown= arguments.stream().flatMap(a -> Pat.unknown(a, env)).findFirst();
    if (unknown.isEmpty()){ return Optional.of(env); }
    var before= isCut;
    var first= values(unknown.get(), env).stream().findFirst();
    isCut = before;
    return first.flatMap(e -> some(arguments, e));
  }
  private void filled(Function<Env,Stream<Pat.Var>> unknown, Env env, Consumer<Env> out){
    engine.step();
    unknown.apply(env).findFirst().ifPresentOrElse(v -> values(v, env).forEach(e -> filled(unknown, e, out)), () -> out.accept(env));
  }
  private List<Env> values(Pat.Var v, Env env){ return texts(v, env).filter(t -> engine.isMember(v.nonTerminal(), t)).map(t -> env.with(env.name(v).get(), t)).toList(); }
  private Stream<Txt> texts(Pat.Var v, Env env){
    var n= v.nonTerminal();
    var values= engine.values;
    var all= values.all(n).filter(a -> !a.isEmpty());
    if (all.isPresent()){ return all.get().stream(); }
    if (values.isGeneric(n)){ return values.generic(n, env.values().values().stream().flatMap(t -> t.characters.stream()).collect(Collectors.toSet())).stream(); }
    isCut = true;
    if (Values.lengths.contains(n)){ return IntStream.rangeClosed(0, longest).mapToObj(Txt::of); }
    if (!values.hasGrammar(n)){ return values.characters(n).stream(); }
    return Stream.generate(() -> values.random(List.of(v), env)).limit(5 * few).distinct().limit(few);
  }
}
