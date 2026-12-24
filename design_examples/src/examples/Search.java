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

///Tries the examples of one Story.
final class Search{
  record Broken(int line, Premise after, Env env){}
  final Story origin;
  private final boolean usesState;
  private final List<Premise> facts;
  private final List<Premise> afters;
  private final List<String> indexes;
  final Set<Env> examples= new HashSet<>();
  int unknown= 0;
  ///The texts that the search could not decide.
  final Set<Engine.Goal> why= new HashSet<>();
  private int known= 0;
  private final List<Broken> all= new ArrayList<>();
  Optional<Broken> broken(Engine engine){ return all.stream().min(Comparator.<Broken,Integer>comparing(x -> x.env.size()).thenComparing(x -> unnamed(engine, x.env))); }
  Search(Compiler design, Story plain, Story origin){
    this.origin = origin;
    usesState = plain.steps().stream().anyMatch(p -> p.keyword().startsWith("action") && !p.tokens().getFirst().is("$none"));
    facts = lines(plain, "fact").stream().flatMap(l -> design.steps(l).stream()).toList();
    afters = lines(plain, "require", "after").stream().flatMap(l -> design.steps(l).stream()).toList();
    indexes = Compiler.indexes(List.of(), plain.steps().stream().map(p -> p.tokens()).toList());
  }
  ///Each line with one of the keywords, or the three lines of a sequence.
  static List<List<Step>> lines(Story s, String... keywords){
    var all= s.steps();
    var starts= IntStream.range(0, all.size()).filter(i -> List.of(keywords).contains(all.get(i).keyword()) && (i == 0 || !all.get(i - 1).keyword().equals("..")));
    return starts.mapToObj(i -> all.subList(i, i + 1 < all.size() && all.get(i + 1).keyword().equals("..") ? i + 3 : i + 1)).toList();
  }
  boolean isPredefined(){ return origin.block().head().code().predefined(); }
  ///The facts are only about Notations.
  boolean isRead(){ return !usesState && Sampler.isRead(facts); }
  ///Stops early when the new solutions are all known examples.
  void run(Engine engine, Sampler sampler, long steps){
    if (usesState || !all.isEmpty()){ return; }
    known = 0;
    sampler.repeat(steps, () -> {
      if (known >= 100){ return; }
      sampler.solution(facts, afters).filter(e -> e.arePositions(indexes)).ifPresentOrElse(e -> example(engine, e), () -> sampler.why.ifPresent(why::add));
    });
  }
  ///Decides the broken examples again.
  void again(Engine engine){
    var old= List.copyOf(all);
    all.clear();
    unknown += (int)old.stream().filter(b -> !isDecided(engine, b.line, b.env)).map(Broken::env).distinct().count();
  }
  private void example(Engine engine, Env env){
    known += 1;
    if (!examples.add(env)){ return; }
    known = 0;
    if (IntStream.range(0, afters.size()).filter(i -> !isDecided(engine, i, env)).count() > 0){ unknown += 1; }
  }
  private static long unnamed(Engine engine, Env env){ return env.values().values().stream().flatMap(t -> t.characters.stream()).filter(engine.values::isUnnamed).count(); }
  private boolean isDecided(Engine engine, int i, Env env){
    var holds= new ArrayList<Boolean>();
    engine.within(50000, () -> engine.decide(afters.get(i), env).ifPresent(holds::add));
    if (holds.contains(false)){ all.add(new Broken(i, afters.get(i), env)); }
    if (holds.isEmpty()){ engine.why.ifPresent(why::add); }
    return !holds.isEmpty();
  }
}
