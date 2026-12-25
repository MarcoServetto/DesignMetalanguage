package examples;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import forms.Desugared;
import model.Design;
import model.Kind;
import model.Section;
import model.Section.*;

///All the changes in one design, compiled only once. Only the rules of one of them are active at a time.
final class World{
  final Compiler design;
  final Map<Section,Section> origin;
  final Desugared plain;
  private final List<Change> changes;
  private final Map<Relation,List<Relation.Rule>> all;
  private Run active;
  World(Design d, List<Change> changes){
    this.changes = changes;
    plain = Desugared.of(d);
    origin = plain.origin();
    design = new Compiler(plain.design());
    all = Stream.concat(design.relations.stream(), design.nonTerminals.values().stream()).collect(Collectors.toMap(r -> r, r -> List.copyOf(r.rules), (a, _) -> a, LinkedHashMap::new));
  }
  List<Relation.Rule> rules(Relation r, Notation n){ return all.get(r).stream().filter(x -> origin.get(x.section()) == n).toList(); }
  Relation of(Notation n){ return all.keySet().stream().filter(r -> !rules(r, n).isEmpty()).findFirst().orElseThrow(); }
  ///The design with one change, or with none.
  final class Run{
    private final Set<Section> off;
    private final Optional<Section> lost;
    final Engine engine;
    final Sampler sampler;
    final List<Search> preface;
    final Map<Section,Search> stories= new LinkedHashMap<>();
    Run(Optional<Change> change){
      off = changes.stream().filter(c -> !c.isLoss()).map(Change::now).collect(Collectors.toSet());
      change.ifPresent(c -> { off.remove(c.now()); if (!c.isLoss()){ off.add(c.old()); } });
      lost = change.filter(Change::isLoss).map(Change::old);
      on();
      var random= new Random(0);
      engine = new Engine(design, random, false);
      sampler = new Sampler(engine, random);
      preface = plain.design().preface().sections().stream().filter(s -> s.block().kind() == Kind.Story).map(s -> new Search(engine, (Story)s, (Story)s)).toList();
      origin.forEach((s, o) -> { if (s.block().kind() == Kind.Story){ stories.putIfAbsent(o, new Search(engine, (Story)s, (Story)o)); } });
    }
    ///The rules with no section are the ones of Symbol.
    void on(){
      if (active == this){ return; }
      active = this;
      all.forEach((r, rules) -> { r.rules.clear(); rules.stream().filter(x -> !off.contains(origin.get(x.section()))).map(this::rule).forEach(r.rules::add); });
    }
    ///Nothing is known about a relation with no rules, so a lost one never applies.
    private Relation.Rule rule(Relation.Rule r){
      var isLost= lost.filter(n -> n == origin.get(r.section())).isPresent();
      return isLost ? new Relation.Rule(r.section(), r.arguments(), List.of(new examples.Premise.Same(List.of(new Pat.Lit("0")), List.of(new Pat.Lit("1")))), r.indexes()) : r;
    }
    Optional<Boolean> decide(long steps, BooleanSupplier question){
      on();
      return engine.decide(steps, question);
    }
    Optional<Boolean> holds(Relation r, List<Txt> arguments){ return decide(200_000, () -> !engine.solve(new Engine.Goal(r, arguments)).answers.isEmpty()); }
  }
  ///All the relations that the Story depends on.
  Set<Relation> uses(Search s){
    var res= new LinkedHashSet<Relation>();
    if (s.isPredefined()){ design.relations.stream().filter(r -> r.isEquality).forEach(r -> uses(r, res)); }
    Stream.concat(s.facts.stream(), s.afters.stream()).forEach(p -> uses(p, res));
    return res;
  }
  Set<Relation> uses(Relation r){
    var res= new LinkedHashSet<Relation>();
    uses(r, res);
    return res;
  }
  private void uses(Relation r, Set<Relation> res){
    if (!res.add(r)){ return; }
    r.holes.forEach(h -> uses(h, res));
    all.get(r).forEach(rule -> { rule.arguments().forEach(a -> uses(a, res)); rule.premises().forEach(p -> uses(p, res)); });
  }
  private void uses(examples.Premise p, Set<Relation> res){
    p.parts().forEach(x -> { switch(x){
      case examples.Premise.Text t -> { uses(t.text(), res); t.calls().forEach(c -> uses(c.relation(), res)); }
      case examples.Premise.Same s -> { uses(s.left(), res); uses(s.right(), res); }
      default -> {}
    } });
  }
  ///An "@" collects the texts of a relation with "∈".
  private void uses(List<Pat> ps, Set<Relation> res){
    if (ps.contains(new Pat.Lit("@"))){ design.relations.stream().filter(r -> r.characters.contains("∈")).forEach(r -> uses(r, res)); }
    ps.forEach(p -> { switch(p){
      case Pat.Var v -> uses(v.nonTerminal(), res);
      case Pat.Wild w -> uses(w.nonTerminal(), res);
      case Pat.Seq s -> uses(s.element(), res);
      case Pat.Lit _ -> {}
    } });
  }
  private void uses(String nonTerminal, Set<Relation> res){ if (design.nonTerminals.containsKey(nonTerminal) && !Set.of("Symbol", "Symbols").contains(nonTerminal)){ uses(design.nonTerminals.get(nonTerminal), res); } }
}
