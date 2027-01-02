package examples;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import model.Section.*;

final class Search{
  record Broken(Search search, int line, Premise after, Env env){}
  private static final long steps= 50_000;
  private static final int few= 10;
  private final Engine engine;
  Engine engine(){ return engine; }
  final Story origin;
  final boolean usesState;
  final List<Premise> facts;
  final List<Premise> afters;
  final Indexes indexes;
  final Set<Env> examples= new HashSet<>();
  private final List<Broken> undecided= new ArrayList<>();
  final Set<Engine.Goal> why= new HashSet<>();
  private final Explorer explorer;
  private final List<Env> found= new ArrayList<>();
  private int known= 0;
  private final List<Broken> all= new ArrayList<>();
  int unknown(){ return (int)undecided.stream().map(Broken::env).distinct().count(); }
  List<Broken> all(){ return List.copyOf(all); }
  Optional<Broken> broken(){ return smallest(all).findFirst(); }
  Optional<Broken> undecided(){ return smallest(undecided).findFirst(); }
  private Stream<Broken> smallest(List<Broken> all){ return all.stream().sorted(Comparator.<Broken,Integer>comparing(x -> x.env.size()).thenComparing(x -> unnamed(x.env))); }
  Search(Engine engine, Story plain, Story origin){
    this.engine = engine;
    this.origin = origin;
    usesState = plain.steps().stream().anyMatch(p -> p.keyword().startsWith("action") && !p.tokens().getFirst().is("$none"));
    facts = lines(plain, "fact").stream().flatMap(l -> engine.design.steps(l).stream()).toList();
    afters = lines(plain, "require", "after").stream().flatMap(l -> engine.design.steps(l).stream()).toList();
    indexes = Indexes.of(plain.steps().stream().map(p -> p.tokens()).toList());
    explorer = new Explorer(engine);
    explorer.solutions(Env.empty, facts, afters, this::found);
  }
  static List<List<Step>> lines(Story s, String... keywords){
    var all= s.steps();
    var starts= IntStream.range(0, all.size()).filter(i -> List.of(keywords).contains(all.get(i).keyword()) && (i == 0 || !all.get(i - 1).keyword().equals("..")));
    return starts.mapToObj(i -> all.subList(i, i + 1 < all.size() && all.get(i + 1).keyword().equals("..") ? i + 3 : i + 1)).toList();
  }
  boolean isUndecided(){ return examples.size() == unknown(); }
  boolean isPredefined(){ return origin.block().head().code().predefined(); }
  boolean isComplete(){ return explorer.isComplete(); }
  boolean isRead(){ return !usesState && Sampler.isRead(facts); }
  void run(Sampler sampler, long steps){
    if (usesState || !isPredefined() && !all.isEmpty()){ return; }
    if (!isPredefined()){ steps /= 2; explorer.explore(steps, () -> { examples(); return all.isEmpty(); }); }
    if (isComplete()){ return; }
    known = 0;
    sampler.repeat(steps, () -> {
      if (known >= 100){ return; }
      sampler.solution(facts, afters).filter(indexes::hold).ifPresentOrElse(e -> example(e), () -> engine.why.ifPresent(why::add));
    });
  }
  void run(Sampler sampler, Env known){
    engine.within(100_000, () -> sampler.solution(known, facts, afters).ifPresent(this::found));
    examples();
  }
  private void found(Env env){ if (indexes.hold(env)){ found.add(env); } }
  private void examples(){
    found.forEach(this::example);
    found.clear();
  }
  void again(){
    var old= List.copyOf(all);
    var hard= smallest(undecided).limit(few).toList();
    all.clear();
    undecided.removeAll(hard);
    old.forEach(b -> decide(b.line, b.env, steps));
    hard.forEach(b -> decide(b.line, b.env, 20 * steps));
  }
  private void example(Env env){
    known += 1;
    if (!examples.add(env)){ return; }
    known = 0;
    IntStream.range(0, afters.size()).forEach(i -> decide(i, env, steps));
  }
  long unexplained(Broken b, Engine plain){ return facts.stream().filter(p -> !plain.decide(steps, p, b.env).orElse(false)).count(); }
  private long unnamed(Env env){ return env.values().values().stream().flatMap(t -> t.characters.stream()).filter(engine.values::isUnnamed).count(); }
  private void decide(int i, Env env, long steps){
    var simple= engine.decide(steps, afters.get(i), env);
    var hard= engine.why;
    var holds= simple.or(() -> new Explorer(engine).holds(steps, afters.get(i), env));
    if (holds.equals(Optional.of(true))){ return; }
    (holds.isEmpty() ? undecided : all).add(new Broken(this, i, afters.get(i), env));
    if (holds.isEmpty()){ hard.ifPresent(why::add); }
  }
}
