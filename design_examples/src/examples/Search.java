package examples;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

///Tries the examples of one Story.
final class Search{
  record Broken(int line, Premise after, Env env){}
  private final Engine engine;
  private final Sampler sampler;
  static final int rounds= 6;
  final List<Premise> facts;
  private final List<Premise> afters;
  final Set<Env> examples= new HashSet<>();
  final Set<Env> unknown= new HashSet<>();
  Optional<Broken> broken= Optional.empty();
  Search(Engine engine, Sampler sampler, List<Premise> facts, List<Premise> afters){
    this.engine = engine;
    this.sampler = sampler;
    this.facts = facts;
    this.afters = afters;
  }
  void run(){
    for (int round= 1; round <= rounds && broken.isEmpty(); round += 1){
      sampler.grow(facts, round);
      sampler.repeat(1000, 300000, () -> sampler.solution(facts, afters).filter(examples::add).ifPresent(this::check));
    }
  }
  private void check(Env env){ IntStream.range(0, afters.size()).forEach(i -> check(i, env)); }
  private void check(int i, Env env){
    var isUndecided= new boolean[]{true};
    var after= afters.get(i);
    engine.within(50000, () -> engine.decide(after, env).ifPresent(b -> {
      isUndecided[0] = false;
      if (!b){ broken = Stream.concat(broken.stream(), Stream.of(new Broken(i, after, env))).min(Comparator.comparing(x -> x.env.size())); }
    }));
    if (isUndecided[0]){ unknown.add(env); }
  }
}
