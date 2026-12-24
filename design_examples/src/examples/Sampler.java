package examples;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import examples.Premise.*;

///Finds random solutions of a list of premises. The known conclusions of the Notations are grown from the smaller ones.
final class Sampler{
  private static final int width= 3;
  private static final int steps= 5000;
  private final Engine engine;
  private final Random random;
  private final Map<Relation,LinkedHashSet<List<Txt>>> samples= new HashMap<>();
  private final Set<Relation.Rule> applied= Collections.newSetFromMap(new IdentityHashMap<>());
  private boolean isUndecided= false;
  private final Map<Relation,Integer> rounds= new HashMap<>();
  Sampler(Engine engine, Random random){
    this.engine = engine;
    this.random = random;
  }
  ///Grows the samples of all the relations that the premises need.
  void grow(List<Premise> premises, int round){
    grow(needed(premises), round);
  }
  void grow(Set<Relation> needed, int round){
    engine.values.height = round;
    needed.stream().filter(r -> rounds.getOrDefault(r, 0) < round).toList().forEach(r -> {
      rounds.put(r, round);
      r.rules.forEach(rule -> repeat(60, 40000, () -> derive(r, rule, 10 + round * 10)));
      if (r.isEquality){ repeat(60, 100000, () -> compute(r)); }
    });
  }
  ///Stops early when the attempts are long.
  void repeat(int times, long total, Runnable attempt){
    for (int i= 0; i < times && total > 0; i += 1){
      attempt.run();
      total -= steps - engine.fuel();
    }
  }
  ///All the relations that the premises use.
  static Set<Relation> needed(List<Premise> premises){
    var res= new LinkedHashSet<Relation>();
    needed(premises.stream(), res);
    return res;
  }
  private static void needed(Stream<Premise> premises, Set<Relation> out){
    premises.flatMap(Premise::allCalls).map(Call::relation).filter(r -> !Builtin.isComputed(r) && out.add(r)).forEach(r -> needed(r.rules.stream().flatMap(x -> x.premises().stream()), out));
  }
  ///No premise uses the state, or a Signature with no Notation.
  static boolean isRead(List<Premise> premises){
    var all= needed(premises);
    var used= Stream.concat(premises.stream(), all.stream().flatMap(r -> r.rules.stream()).flatMap(r -> r.premises().stream()));
    return all.stream().noneMatch(r -> r.rules.isEmpty()) && used.flatMap(Premise::parts).noneMatch(p -> p instanceof Unread);
  }
  private void derive(Relation r, Relation.Rule rule, int size){
    engine.within(steps, () -> find(rule.premises(), Env.empty).flatMap(env -> filled(e -> rule.arguments().stream().flatMap(a -> Pat.unknown(a, e)).toList(), env)).ifPresent(env -> {
      var arguments= rule.arguments().stream().map(a -> Pat.build(a, env).get()).toList();
      var isGood= arguments.stream().mapToInt(Txt::size).sum() <= size && isTrue(() -> engine.areHoles(r, arguments));
      if (!isGood){ return; }
      samples(r).add(arguments);
      applied.add(rule);
    }));
  }
  ///Searches longer when no known sample has the text of the conclusion. An undecided premise can be an example.
  boolean hasExample(Relation r, Relation.Rule rule){
    if (applied.contains(rule)){ return true; }
    var isMatching= new boolean[1];
    engine.within(100 * steps, () -> isMatching[0] = samples(r).stream().anyMatch(a -> !engine.matching(rule.arguments(), a, Env.empty).isEmpty()));
    isUndecided = false;
    if (!isMatching[0]){ repeat(1000, 600000, () -> derive(r, rule, 100)); }
    return isMatching[0] || applied.contains(rule) || isUndecided;
  }
  Set<List<Txt>> samples(Relation r){ return samples.computeIfAbsent(r, _ -> new LinkedHashSet<>()); }
  ///The results of an equality for random arguments.
  private void compute(Relation r){
    engine.within(steps, () -> {
      var arguments= Stream.concat(r.holes.stream().limit(r.holes.size() - 1).map(engine.values::random), Stream.of(Txt.unknown)).toList();
      if (isTrue(() -> engine.areHoles(r, arguments))){ samples(r).addAll(engine.solve(new Engine.Goal(r, arguments)).answers); }
    });
  }
  private boolean isTrue(BooleanSupplier question){
    var res= engine.decide(question);
    isUndecided |= res.isEmpty();
    return res.orElse(false);
  }
  ///One random solution of the facts, with random values for the other metavariables.
  Optional<Env> solution(List<Premise> facts, List<Premise> afters){
    var res= new ArrayList<Env>();
    engine.within(steps, () -> find(facts, Env.empty).map(env -> filled(e -> afters.stream().flatMap(p -> p.unknown(e).stream()).toList(), env).orElse(env)).ifPresent(res::add));
    return res.stream().findFirst();
  }
  ///Gives a random small value to each metavariable with no value.
  private Optional<Env> filled(Function<Env,List<Pat.Var>> unknown, Env env){
    engine.step();
    var all= unknown.apply(env);
    if (all.isEmpty()){ return Optional.of(env); }
    var name= env.name(all.getFirst());
    return name.isEmpty() ? Optional.empty() : value(all.getFirst()).flatMap(t -> filled(unknown, env.with(name.get(), t)));
  }
  ///A small text of the nonterminal: some texts of its grammar are not well formed.
  private Optional<Txt> value(Pat.Var v){ return Stream.generate(() -> engine.values.random(v.nonTerminal())).limit(5).filter(t -> isTrue(() -> engine.isMember(v.nonTerminal(), t))).findFirst(); }
  private <T> List<T> some(List<T> all, int most){
    var res= new ArrayList<>(all);
    Collections.shuffle(res, random);
    return List.copyOf(res.subList(0, Math.min(most, res.size())));
  }
  private Optional<Env> first(Stream<Optional<Env>> all){ return all.flatMap(Optional::stream).findFirst(); }
  private static <T> List<T> without(List<T> all, int i){ return Stream.concat(all.subList(0, i).stream(), all.subList(i + 1, all.size()).stream()).toList(); }
  private static <T> List<T> with(T first, List<T> rest){ return Stream.concat(Stream.of(first), rest.stream()).toList(); }
  private Optional<Env> find(List<Premise> todo, Env env){
    engine.step();
    if (todo.isEmpty()){ return Optional.of(env); }
    var best= engine.best(todo, env);
    var p= todo.get(best);
    var rest= without(todo, best);
    var isReady= engine.isReady(p, env);
    if (!isReady || (!p.unknown(env).isEmpty() && random.nextInt(4) == 0)){ return guess(todo, env); }
    if (p instanceof Each e){ return find(Stream.concat(e.positions(env).stream(), rest.stream()).toList(), env); }
    if (p instanceof Or o){ return first(some(o.all(), width).stream().map(a -> find(with(a, rest), env))); }
    var found= engine.within(500, p, env);
    if (found.isEmpty() && engine.isIncomplete()){
      isUndecided |= p.unknown(env).isEmpty();
      return p.unknown(env).isEmpty() ? Optional.empty() : guess(todo, env);
    }
    return first(some(found, width).stream().map(e -> find(rest, e)));
  }
  ///A premise that is a known sample, or else a value for a metavariable.
  private Optional<Env> guess(List<Premise> todo, Env env){
    for (int i : some(IntStream.range(0, todo.size()).boxed().toList(), todo.size())){
      var rest= without(todo, i);
      var known= some(calls(todo.get(i)), 1).stream().flatMap(c -> some(List.copyOf(samples.getOrDefault(c.relation(), new LinkedHashSet<>())), 200).stream().flatMap(a -> engine.matching(c.arguments(), a, env).stream())).toList();
      var containing= known.isEmpty() ? calls(todo.get(i)).stream().flatMap(c -> containing(c, env).stream()).toList() : known;
      if (!containing.isEmpty()){ return first(containing.stream().limit(width).map(e -> find(rest, e))); }
    }
    var unknown= some(todo.stream().flatMap(p -> p.unknown(env).stream()).distinct().toList(), 1);
    if (unknown.isEmpty() || env.name(unknown.getFirst()).isEmpty()){ return Optional.empty(); }
    return first(IntStream.range(0, width).boxed().flatMap(_ -> value(unknown.getFirst()).stream()).distinct().map(t -> find(todo, env.with(env.name(unknown.getFirst()).get(), t))));
  }
  ///Random sets with a known element.
  private List<Env> containing(Call c, Env env){
    if (!c.relation().name.equals("Symbol ∈ Set holds")){ return List.of(); }
    var element= Pat.build(c.arguments().getFirst(), env);
    var isUnknown= c.arguments().getLast().size() == 1 && Pat.build(c.arguments().getLast(), env).isEmpty();
    if (element.isEmpty() || !isUnknown || !(c.arguments().getLast().getFirst() instanceof Pat.Var set) || env.name(set).isEmpty()){ return List.of(); }
    var some= IntStream.range(0, width).boxed().flatMap(_ -> value(set).stream()).map(t -> withElement(t, element.get()));
    return some.filter(t -> isTrue(() -> engine.isMember(set.nonTerminal(), t))).map(t -> env.with(env.name(set).get(), t)).toList();
  }
  private Txt withElement(Txt set, Txt element){
    var all= new ArrayList<>(Builtin.elements(set));
    if (all.isEmpty()){ all.add(element); }
    all.set(random.nextInt(all.size()), element);
    return Builtin.set(all.stream());
  }
  ///The other side of an equality is the last argument.
  private static List<Call> calls(Premise p){
    return switch(p){
      case Holds h -> h.calls();
      case Equal e -> Stream.concat(e.calls().stream().map(c -> c.with(e.right())), e.rightCalls().stream().map(c -> c.with(e.left()))).toList();
      case Same _, Unread _, Not _, Or _, Each _ -> List.of();
    };
  }
}
