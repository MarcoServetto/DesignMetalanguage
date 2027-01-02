package examples;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import model.Design;
import model.Section.Notation;
import model.Source;

public final class Unnoticed{
  static void main(String[] args){ main.Folder.run(args, Unnoticed::of); }
  public static String of(Design d){ return of(d, 6); }
  static String of(Design d, int rounds){ return CheckStories.deep(() -> new Unnoticed(d).check(rounds)); }
  private static final long steps= 3_000_000;
  private final long most;
  record Finding(Change change, Relation relation, List<Txt> example){}
  private final Design design;
  private final List<Change> changes;
  private final LostLines lost;
  private final World world;
  private final World.Run base;
  private final List<Search> own;
  private final Map<Relation,List<Search>> users;
  private final List<Finding> findings= new ArrayList<>();
  private Unnoticed(Design design){
    this.design = design;
    changes = Change.of(design);
    most = Math.min(8_000_000, 400_000_000 / Math.max(1, changes.size()));
    lost = new LostLines(design, changes);
    var joined= new ArrayList<>(LostLines.changed(design, changes, _ -> true).files());
    joined.add(new Design.File(Source.of("lost", ""), lost.stories.values().stream().flatMap(List::stream).distinct().toList()));
    world = new World(new Design(design.table(), design.preface(), joined), changes);
    base = world.new Run(Optional.empty());
    own = design.files().stream().flatMap(f -> f.sections().stream()).filter(world.stories::containsKey).map(base::search).filter(Search::isRead).toList();
    users = world.design.relations.stream().collect(Collectors.toMap(r -> r, r -> own.stream().filter(s -> world.uses(s).contains(r)).toList()));
  }
  private String check(int rounds){
    var stories= world.stories.keySet().stream().map(base::search).filter(Search::isRead).toList();
    for (int round= 1; round <= rounds; round += 1){
      base.sampler.grow(1 + (round - 1) * 6 / rounds);
      stories.forEach(s -> s.run(base.sampler, steps / stories.size()));
    }
    stories.forEach(Search::again);
    changes.stream().sorted(Comparator.comparing(c -> rank(world.of(c.old())))).forEach(this::check);
    base.on();
    var unknown= changes.size() - noticed - findings.size();
    var end= "The Stories notice "+(noticed == changes.size() ? "all " : noticed+" of the ")+changes.size()+" lines of the Notations."+(unknown == 0 ? "" : "\nNo text was found that depends on "+(unknown == 1 ? "one" : unknown)+" of the other lines.");
    var report= new Report(design, world, base, users);
    var alone= own.stream().filter(s -> !s.isUndecided()).flatMap(s -> alone(s).map(n -> report.alone(s, n))).collect(Collectors.joining());
    return (report.of(findings)+"\n\n"+alone+end).strip();
  }
  private Stream<Notation> alone(Search s){
    var facts= world.uses(s.facts.stream());
    return world.uses(s.afters.stream()).stream().filter(r -> facts.contains(r) && !r.isNonTerminal() && !r.isPredefined() && !holds(s, r, List.of())).flatMap(r -> changes.stream().filter(c -> c.isLoss() && world.of(c.old()) == r && world.rules(r, c.old()).size() < r.rules.size() && holds(s, r, world.rules(r, c.old()))).map(Change::old).limit(1));
  }
  private boolean holds(Search s, Relation r, List<Relation.Rule> rules){
    var all= List.copyOf(r.rules);
    r.rules.retainAll(rules);
    var engine= new Engine(world.design, new Random(0), false);
    engine.values.share(base.engine.values);
    var res= s.examples.stream().allMatch(e -> s.afters.stream().allMatch(p -> engine.decide(50_000, p, e).orElse(false)));
    r.rules.clear();
    r.rules.addAll(all);
    return res;
  }
  private int rank(Relation r){ return users.get(r).isEmpty() ? 0 : users.get(r).stream().allMatch(Search::isUndecided) ? 1 : 2; }
  private int noticed= 0;
  private void check(Change c){
    var r= world.of(c.old());
    var run= world.new Run(Optional.of(c));
    run.engine.values.share(base.engine.values);
    var found= new ArrayList<List<Txt>>();
    var isNoticed= new boolean[1];
    limited(run, () -> found.addAll(c.isLoss() ? lost(run, c, r) : news(c, r)));
    if (found.isEmpty()){ return; }
    limited(run, () -> isNoticed[0] = isNoticed(run, r, found));
    if (isNoticed[0]){ noticed += 1; return; }
    var old= findings.stream().filter(f -> f.relation == r).map(Finding::example).filter(a -> isDifferent(run, c, r, a)).findFirst();
    findings.add(new Finding(c, r, old.orElseGet(() -> simple(run, c, r, found.getFirst()))));
  }
  private void limited(World.Run run, Runnable search){ base.engine.within(most, () -> run.engine.within(most, search)); }
  private List<List<Txt>> news(Change c, Relation r){
    base.on();
    var broken= lost.stories.get(c).stream().map(base::search).filter(Search::isRead).flatMap(s -> s.all().stream()).flatMap(b -> arguments(r, b).stream()).distinct();
    return pick(broken.toList(), 300).stream().filter(a -> isFormed(r, a)).toList();
  }
  private List<List<Txt>> lost(World.Run run, Change c, Relation r){
    base.on();
    var rules= world.rules(r, c.old());
    var texts= base.sampler.samples(r).stream().sorted(smallest).filter(a -> base.engine.decide(50_000, () -> rules.stream().anyMatch(x -> !base.engine.matching(x, a).isEmpty())).orElse(false)).limit(600).toList();
    return texts.stream().filter(a -> run.holds(r, a).equals(Optional.of(false))).limit(200).toList();
  }
  private static Optional<List<Txt>> arguments(Relation r, Search.Broken b){
    return switch(b.after()){
      case Premise.Text t -> t.calls().stream().filter(c -> c.relation() == r).findFirst().map(c -> build(c.arguments(), b.env()));
      case Premise.Equal e -> e.left().calls().stream().filter(c -> c.relation() == r).findFirst().map(c -> build(c.with(e.right().text()).arguments(), b.env()));
      default -> Optional.empty();
    };
  }
  private static List<Txt> build(List<List<Pat>> arguments, Env env){ return arguments.stream().map(a -> Pat.build(a, env).get()).toList(); }
  private boolean isNoticed(World.Run run, Relation r, List<List<Txt>> found){
    if (users.get(r).stream().allMatch(Search::isUndecided)){ return false; }
    run.on();
    if (found.stream().anyMatch(a -> isAmbiguous(run, r, a))){ return true; }
    var stories= users.get(r).stream().map(s -> run.search(s.origin)).toList();
    if (stories.stream().anyMatch(s -> isBroken(run, base.search(s.origin), s))){ return true; }
    var all= Stream.concat(run.preface.stream().filter(_ -> r.isEquality), stories.stream()).toList();
    var used= all.stream().flatMap(s -> world.uses(s).stream()).collect(Collectors.toSet());
    var changed= world.design.relations.stream().filter(x -> used.contains(x) && world.uses(x).contains(r)).toList();
    world.design.relations.forEach(x -> run.sampler.samples(x).addAll(changed.contains(x) ? pick(base.sampler.samples(x), 30) : base.sampler.samples(x)));
    var news= new HashMap<Relation,Set<List<Txt>>>(Map.of(r, new LinkedHashSet<>(found)));
    var tried= new HashSet<Engine.Goal>();
    for (int round= 1; round <= 3; round += 1){
      run.sampler.grow(1 + round, 10_000, changed);
      changed.forEach(x -> propagate(run, x, news, tried));
      run.on();
      for (var s : stories){
        var calls= Stream.concat(s.facts.stream(), s.afters.stream()).flatMap(Unnoticed::calls).filter(c -> news.containsKey(c.relation())).toList();
        calls.stream().flatMap(c -> news.get(c.relation()).stream().flatMap(a -> run.engine.matching(c.arguments(), a, Env.empty).stream()).limit(200)).forEach(e -> s.run(run.sampler, e));
      }
      var each= (round == 3 ? 3_000_000 : 500_000) / stories.size();
      all.forEach(s -> s.run(run.sampler, s.isPredefined() ? 100_000 : each));
      if (all.stream().anyMatch(s -> s.broken().isPresent()) || stories.stream().anyMatch(s -> isEmpty(base.search(s.origin), s))){ return true; }
    }
    return false;
  }
  private static Stream<Premise.Call> calls(Premise p){ return p instanceof Premise.Not n ? calls(n.body()) : Sampler.calls(p).stream(); }
  private void propagate(World.Run run, Relation r, Map<Relation,Set<List<Txt>>> news, Set<Engine.Goal> tried){
    for (var from : List.of(run, base)){
      from.on();
      var texts= r.rules.stream().flatMap(rule -> rule.premises().stream().flatMap(Unnoticed::calls).flatMap(c -> List.copyOf(news.getOrDefault(c.relation(), Set.of())).stream().limit(20)
        .flatMap(a -> from.engine.matching(c.arguments(), a, Env.empty).stream().limit(3)).flatMap(e -> from.sampler.derived(rule, e).stream()))).filter(a -> !tried.contains(new Engine.Goal(r, a))).distinct().sorted(smallest).limit(30).toList();
      texts.forEach(a -> tried.add(new Engine.Goal(r, a)));
      var other= from == run ? base : run;
      texts.stream().filter(a -> isFormed(r, a) && other.holds(r, a).equals(Optional.of(false))).forEach(news.computeIfAbsent(r, _ -> new LinkedHashSet<>())::add);
    }
  }
  private static boolean isAmbiguous(World.Run run, Relation r, List<Txt> a){
    if (!r.isDirect){ return false; }
    var goal= new Engine.Goal(r, withLast(a, Txt.unknown));
    return run.decide(100_000, () -> run.engine.solve(goal).answers.stream().map(List::getLast).anyMatch(x -> run.engine.decide(50_000, () -> run.engine.interchange.holds(x, a.getLast())).equals(Optional.of(false)))).orElse(false);
  }
  private boolean isBroken(World.Run run, Search old, Search now){
    if (old.examples.size() != 1){ return known(old, now).anyMatch(e -> now.afters.stream().anyMatch(p -> now.engine().decide(50_000, p, e).equals(Optional.of(false)))); }
    var only= old.examples.iterator().next();
    base.on();
    var holding= IntStream.range(0, old.afters.size()).filter(i -> old.engine().decide(50_000, old.afters.get(i), only).orElse(false)).mapToObj(now.afters::get).toList();
    run.on();
    return known(old, now).findAny().isEmpty() || holding.stream().anyMatch(p -> !now.engine().decide(50_000, p, only).orElse(false));
  }
  private static boolean isEmpty(Search old, Search now){ return !old.examples.isEmpty() && now.examples.isEmpty() && known(old, now).findAny().isEmpty(); }
  private static Stream<Env> known(Search old, Search now){
    return old.examples.stream().sorted(Comparator.comparingInt(Env::size).thenComparing(e -> new TreeMap<>(e.values()).toString())).limit(200).filter(e -> now.facts.stream().allMatch(p -> now.engine().decide(50_000, p, e).orElse(false)));
  }
  private boolean isDifferent(World.Run run, Change c, Relation r, List<Txt> a){ return base.holds(r, a).equals(Optional.of(c.isLoss())) && run.holds(r, a).equals(Optional.of(!c.isLoss())); }
  private List<Txt> simple(World.Run run, Change c, Relation r, List<Txt> a){
    var isResult= r.isDirect && c.isLoss();
    var res= a;
    for (var x : a.stream().limit(a.size() - (isResult ? 1 : 0)).flatMap(t -> t.characters.stream()).distinct().toList()){
      var now= res;
      var used= now.stream().flatMap(t -> t.characters.stream()).toList();
      res = simpler(x).filter(y -> !used.contains(y)).flatMap(y -> renamed(r, now, x, y, isResult).stream()).filter(n -> isDifferent(run, c, r, n)).findFirst().orElse(now);
    }
    return res;
  }
  private Stream<String> simpler(String x){
    if (Builtin.isInteger(Txt.of(x))){ return Stream.of("1", "2", "3", "4", "0"); }
    if (!base.engine.values.isUnnamed(x)){ return Stream.of(); }
    var kind= Suggested.kind(x);
    return Stream.concat(world.design.named.getOrDefault(kind, Set.of()).stream().sorted(), IntStream.range(1, 5).mapToObj(i -> kind+i)).takeWhile(y -> !y.equals(x));
  }
  private boolean isFormed(Relation r, List<Txt> a){ return r.isNonTerminal() || base.decide(200_000, () -> base.engine.areHoles(r, a)).orElse(false); }
  private Optional<List<Txt>> renamed(Relation r, List<Txt> a, String from, String to, boolean isResult){
    var res= a.stream().map(t -> new Txt(t.characters.stream().map(y -> y.equals(from) ? to : y).toList())).toList();
    if (!isFormed(r, res)){ return Optional.empty(); }
    return isResult ? Suggested.result(base, r, res).map(x -> withLast(res, x)) : Optional.of(res);
  }
  static List<Txt> withLast(List<Txt> a, Txt last){ return Stream.concat(a.stream().limit(a.size() - 1), Stream.of(last)).toList(); }
  private static List<List<Txt>> pick(Collection<List<Txt>> all, int size){
    var sorted= all.stream().sorted(smallest).toList();
    if (sorted.size() <= size){ return sorted; }
    var half= size / 2;
    return Stream.concat(sorted.stream().limit(half), IntStream.range(0, half).mapToObj(i -> sorted.get(half + (int)((long)i * (sorted.size() - half) / half)))).toList();
  }
  private static final Comparator<List<Txt>> smallest= Comparator.<List<Txt>>comparingInt(a -> a.stream().mapToInt(Txt::size).sum()).thenComparing(a -> a.stream().mapToInt(t -> t.toString().length()).sum()).thenComparing(List::toString);
}
