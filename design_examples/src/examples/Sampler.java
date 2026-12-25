package examples;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

import examples.Premise.*;

///Finds random solutions of a list of premises. The known conclusions of the Notations are grown from the smaller ones.
final class Sampler implements Guide{
  private static final int width= 3;
  ///The most steps of one attempt.
  private int steps= 0;
  private final Engine engine;
  private final Random random;
  private final Map<Relation,Set<List<Txt>>> samples= new HashMap<>();
  private boolean isUndecided= false;
  Sampler(Engine engine, Random random){
    this.engine = engine;
    this.random = random;
  }
  ///Grows the samples of all the relations, with texts of about this size. A few samples of the preface are enough.
  void grow(int size){ grow(size, 40000, engine.design.relations); }
  void grow(int size, long total, Collection<Relation> relations){
    size(size);
    relations.stream().filter(r -> !Cases.isNegated(r.section) && !(Builtin.isComputed(r) && r.isPreface()) && !(r.isPreface() && samples.containsKey(r))).forEach(r -> {
      r.rules.forEach(rule -> repeat(total, () -> derive(r, rule, 10 + size * 10)));
      if (r.isEquality){ repeat(total, () -> compute(r)); }
    });
  }
  void size(int size){
    engine.values.height = size;
    steps = 5000 * size;
  }
  void repeat(long total, Runnable attempt){
    for (var left= total; left > 0;){
      var before= engine.fuel;
      attempt.run();
      left -= Math.clamp(before - engine.fuel, 300, 5000);
    }
  }
  ///No premise uses the state, or a Signature with no Notation.
  static boolean isRead(List<Premise> premises){
    var all= new LinkedHashSet<Relation>();
    return isRead(premises.stream(), all) && all.stream().noneMatch(r -> r.rules.isEmpty());
  }
  static boolean usesState(List<Premise> premises){ return !isRead(premises.stream(), new LinkedHashSet<>()); }
  private static boolean isRead(Stream<Premise> premises, Set<Relation> done){
    return premises.flatMap(Premise::parts).allMatch(p -> !(p instanceof Unread) && calls(p).stream().map(Call::relation).filter(r -> !Builtin.isComputed(r) && done.add(r)).allMatch(r -> isRead(r.rules.stream().flatMap(x -> x.premises().stream()), done)));
  }
  private void derive(Relation r, Relation.Rule rule, int size){
    search(Env.empty, rule.premises(), e -> rule.arguments().stream().flatMap(a -> Pat.unknown(a, e)).toList(), env -> {
      if (!rule.indexes().hold(env)){ return; }
      var arguments= rule.arguments().stream().map(a -> Pat.build(a, env).get()).toList();
      if (arguments.stream().mapToInt(Txt::size).sum() <= size && isTrue(() -> engine.areHoles(r, arguments))){
        if (samples(r).add(arguments) && r.isEquality){ results(r, arguments.subList(0, arguments.size() - 1)); }
        if (r.isEquality){ engine.equal(r, samples(r).stream().filter(a -> a.subList(0, a.size() - 1).equals(arguments.subList(0, a.size() - 1))).toList()); }
        engine.learn(new Engine.Goal(r, arguments));
      }
    });
  }
  ///Searches longer when no known sample has the text of the conclusion, that can be long. An undecided premise can be an example.
  boolean hasExample(Relation r, Relation.Rule rule){
    if (engine.used.contains(rule) || isMatching(r, rule)){ return true; }
    isUndecided = false;
    var written= (int)rule.arguments().stream().flatMap(List::stream).filter(p -> p instanceof Pat.Lit).count();
    repeat(600000, () -> derive(r, rule, 100 + written));
    return isUndecided || isMatching(r, rule);
  }
  private boolean isMatching(Relation r, Relation.Rule rule){ return engine.decide(100 * steps, () -> samples(r).stream().anyMatch(a -> !engine.matching(rule, a).isEmpty())).orElse(false); }
  Set<List<Txt>> samples(Relation r){ return samples.computeIfAbsent(r, _ -> new LinkedHashSet<>()); }
  ///The results of an equality for random arguments.
  private void compute(Relation r){
    engine.within(steps, () -> {
      var input= r.holes.stream().limit(r.holes.size() - 1).map(h -> engine.values.random(h, Env.empty)).toList();
      if (isTrue(() -> engine.areHoles(r, Stream.concat(input.stream(), Stream.of(Txt.unknown)).toList()))){ results(r, input); }
    });
  }
  private void results(Relation r, List<Txt> input){ samples(r).addAll(engine.solve(new Engine.Goal(r, Stream.concat(input.stream(), Stream.of(Txt.unknown)).toList())).answers); }
  private boolean isTrue(BooleanSupplier question){
    var res= engine.decide(Long.MAX_VALUE, question);
    isUndecided |= res.isEmpty();
    return res.orElse(false);
  }
  ///One random solution of the facts, with random values for the other metavariables.
  Optional<Env> solution(List<Premise> facts, List<Premise> afters){ return solution(Env.empty, facts, afters); }
  ///A solution with some known values.
  Optional<Env> solution(Env known, List<Premise> facts, List<Premise> afters){
    var res= new ArrayList<Env>();
    search(known, facts, e -> afters.stream().flatMap(p -> p.unknown(e).stream()).toList(), res::add);
    return res.stream().findFirst();
  }
  ///The conclusion of the rule, for one random solution of its premises with some known values.
  Optional<List<Txt>> derived(Relation.Rule rule, Env known){
    var res= new ArrayList<List<Txt>>();
    engine.within(100_000, () -> search(known, rule.premises(), e -> rule.arguments().stream().flatMap(a -> Pat.unknown(a, e)).toList(), env -> {
      if (rule.indexes().hold(env)){ res.add(rule.arguments().stream().map(a -> Pat.build(a, env).get()).toList()); }
    }));
    return res.stream().findFirst();
  }
  ///One random solution, with random values for the unknown metavariables.
  private void search(Env known, List<Premise> premises, Function<Env,List<Pat.Var>> unknown, Consumer<Env> out){
    engine.within(steps, () -> engine.search(Engine.nothing, s -> engine.premises(premises, known, this, env -> filled(unknown, env).ifPresent(e -> {
      s.answers.add(List.of());
      out.accept(e);
    }))));
  }
  ///Gives a random small value to each metavariable with no value.
  private Optional<Env> filled(Function<Env,List<Pat.Var>> unknown, Env env){
    var all= unknown.apply(env);
    return all.isEmpty() ? Optional.of(env) : values(all.getFirst(), env, 1).stream().findFirst().flatMap(e -> filled(unknown, e));
  }
  ///Small texts of the nonterminal: some texts of its grammar are not well formed.
  private List<Env> values(Pat.Var v, Env env, int most){
    var texts= Stream.generate(() -> engine.values.random(List.of(v), env)).limit(5 * most).filter(t -> isTrue(() -> engine.isMember(v.nonTerminal(), t)));
    return texts.limit(most).distinct().map(t -> env.with(env.name(v).get(), t)).toList();
  }
  @Override public long steps(){ return steps / 10; }
  ///Sometimes a guess is better.
  @Override public List<Premise> ready(List<Premise> all, Env env){ return random.nextInt(4) == 0 && all.stream().anyMatch(p -> !p.unknown(env).isEmpty()) ? List.of() : all; }
  @Override public <T> List<T> some(List<T> all){ return some(all, width); }
  private <T> List<T> some(List<T> all, int most){
    var res= new ArrayList<>(all);
    Collections.shuffle(res, random);
    return List.copyOf(res.subList(0, Math.min(most, res.size())));
  }
  ///The values of a premise that is a known sample, or else some values for a metavariable.
  @Override public List<Env> guess(List<Premise> todo, Env env){
    var unknown= todo.stream().filter(p -> !p.unknown(env).isEmpty()).toList();
    isUndecided |= unknown.isEmpty();
    for (var p : random.nextInt(3) == 0 ? List.<Premise>of() : some(unknown, unknown.size())){
      var set= p instanceof Text t && random.nextBoolean() ? set(t.text(), env) : List.<Env>of();
      if (!set.isEmpty()){ return set; }
      var isResult= p instanceof Equal e && e.isDirect() && random.nextBoolean();
      var known= some(isResult ? List.<Call>of() : calls(p), 1).stream().flatMap(c -> some(List.copyOf(samples(c.relation())), 200).stream().flatMap(a -> engine.matching(c.arguments(), a, env).stream())).limit(20).toList();
      if (!known.isEmpty()){ return some(known); }
      var same= p instanceof Equal e ? e.isDirect() ? result(e, env) : same(e, env) : List.<Env>of();
      if (!same.isEmpty()){ return same; }
    }
    return some(unknown.stream().flatMap(p -> p.unknown(env).stream()).distinct().toList(), 1).stream().flatMap(v -> values(v, env, width).stream()).toList();
  }
  ///A set with elements like the one that must be in it.
  private List<Env> set(List<Pat> text, Env env){
    var k= text.indexOf(new Pat.Lit("∈"));
    if (k < 1 || text.size() != k + 3 || !(text.get(k + 1) instanceof Pat.Var v) || Pat.unknown(List.of(v), env).findAny().isEmpty()){ return List.of(); }
    var set= Builtin.set(Stream.generate(() -> engine.values.random(text.subList(0, k), env)).limit(1 + random.nextInt(3)));
    return isTrue(() -> engine.isMember(v.nonTerminal(), set)) ? List.of(env.with(env.name(v).get(), set)) : List.of();
  }
  ///An input and one of its results: often an input with many results.
  private List<Env> result(Equal e, Env env){
    var isMany= !engine.many.isEmpty() && random.nextBoolean();
    var isOwn= random.nextInt(4) != 0;
    var goals= engine.design.relations.stream().filter(r -> r.isDirect && !(isOwn && r.isPreface())).flatMap(r -> some(List.copyOf(isMany ? engine.many.getOrDefault(r, Set.of()) : samples(r)), 5).stream().map(a -> new Engine.Goal(r, a))).toList();
    return some(some(goals, goals.size()).stream().flatMap(g -> {
      var input= g.relation().with(g.arguments().subList(0, g.arguments().size() - 1));
      return engine.matching(List.of(e.left().text(), e.right().text()), List.of(input, g.arguments().getLast()), env).stream();
    }).limit(20).toList());
  }
  ///Two equal texts: an operation with known arguments, and its results.
  private List<Env> same(Equal e, Env env){
    var samples= some(some(engine.design.relations.stream().filter(r -> r.isEquality && !samples(r).isEmpty()).toList(), 1).stream().flatMap(r -> samples(r).stream().map(a -> new Engine.Goal(r, a))).toList(), 1);
    return samples.stream().flatMap(g -> {
      var arguments= g.arguments().subList(0, g.arguments().size() - 1);
      var results= samples(g.relation()).stream().filter(a -> a.subList(0, arguments.size()).equals(arguments)).map(List::getLast);
      var all= some(Stream.concat(Stream.of(g.relation().with(arguments)), results).toList(), 2);
      return engine.matching(List.of(e.left().text(), e.right().text()), all, env).stream();
    }).toList();
  }
  ///The other side of an equality is the last argument.
  static List<Call> calls(Premise p){
    return switch(p){
      case Text t -> t.calls();
      case Equal e -> Stream.concat(e.left().calls().stream().map(c -> c.with(e.right().text())), e.right().calls().stream().map(c -> c.with(e.left().text()))).toList();
      case Same _, Unread _, Not _, Or _, Each _ -> List.of();
    };
  }
}
