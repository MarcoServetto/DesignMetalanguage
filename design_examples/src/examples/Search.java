package examples;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

import model.Section.*;

///Tries the examples of one Story.
final class Search{
  record Broken(Search search, int line, Premise after, Env env){}
  private final Engine engine;
  Engine engine(){ return engine; }
  final Story origin;
  final boolean usesState;
  final List<Premise> facts;
  final List<Premise> afters;
  final Indexes indexes;
  final Set<Env> examples= new HashSet<>();
  int unknown= 0;
  ///The texts that the search could not decide.
  final Set<Engine.Goal> why= new HashSet<>();
  private int known= 0;
  private final List<Broken> all= new ArrayList<>();
  List<Broken> all(){ return List.copyOf(all); }
  Optional<Broken> broken(){ return all.stream().min(Comparator.<Broken,Integer>comparing(x -> x.env.size()).thenComparing(x -> unnamed(x.env))); }
  Search(Engine engine, Story plain, Story origin){
    this.engine = engine;
    this.origin = origin;
    usesState = plain.steps().stream().anyMatch(p -> p.keyword().startsWith("action") && !p.tokens().getFirst().is("$none"));
    facts = lines(plain, "fact").stream().flatMap(l -> engine.design.steps(l).stream()).toList();
    afters = lines(plain, "require", "after").stream().flatMap(l -> engine.design.steps(l).stream()).toList();
    indexes = Indexes.of(plain.steps().stream().map(p -> p.tokens()).toList());
  }
  ///Each line with one of the keywords, or the three lines of a sequence.
  static List<List<Step>> lines(Story s, String... keywords){
    var all= s.steps();
    var starts= IntStream.range(0, all.size()).filter(i -> List.of(keywords).contains(all.get(i).keyword()) && (i == 0 || !all.get(i - 1).keyword().equals("..")));
    return starts.mapToObj(i -> all.subList(i, i + 1 < all.size() && all.get(i + 1).keyword().equals("..") ? i + 3 : i + 1)).toList();
  }
  boolean isUndecided(){ return examples.size() == unknown; }
  boolean isPredefined(){ return origin.block().head().code().predefined(); }
  ///The facts are only about Notations.
  boolean isRead(){ return !usesState && Sampler.isRead(facts); }
  ///Stops early when the new solutions are all known examples.
  void run(Sampler sampler, long steps){
    if (usesState || !isPredefined() && !all.isEmpty()){ return; }
    known = 0;
    sampler.repeat(steps, () -> {
      if (known >= 100){ return; }
      sampler.solution(facts, afters).filter(indexes::hold).ifPresentOrElse(e -> example(e), () -> engine.why.ifPresent(why::add));
    });
  }
  ///Tries the examples with these values.
  void run(Sampler sampler, Env known){
    engine.within(100_000, () -> sampler.solution(known, facts, afters).filter(indexes::hold).ifPresent(this::example));
  }
  ///Decides the broken examples again.
  void again(){
    var old= List.copyOf(all);
    all.clear();
    unknown += (int)old.stream().filter(b -> !isDecided(b.line, b.env)).map(Broken::env).distinct().count();
  }
  private void example(Env env){
    known += 1;
    if (!examples.add(env)){ return; }
    known = 0;
    if (IntStream.range(0, afters.size()).filter(i -> !isDecided(i, env)).count() > 0){ unknown += 1; }
  }
  ///The facts that hold only because of other broken examples.
  long unexplained(Broken b, Engine plain){ return facts.stream().filter(p -> !plain.decide(p, b.env).orElse(false)).count(); }
  private long unnamed(Env env){ return env.values().values().stream().flatMap(t -> t.characters.stream()).filter(engine.values::isUnnamed).count(); }
  private boolean isDecided(int i, Env env){
    var holds= engine.decide(afters.get(i), env);
    if (holds.equals(Optional.of(false))){ all.add(new Broken(this, i, afters.get(i), env)); }
    if (holds.isEmpty()){ engine.why.ifPresent(why::add); }
    return holds.isPresent();
  }
}
