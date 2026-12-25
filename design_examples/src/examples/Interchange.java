package examples;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

///Two texts are interchangeable when some steps go from one to the other: a step replaces a part with an interchangeable one.
final class Interchange{
  private static final int few= 200;
  ///Only the Notations of the design: the ones of the common preface are computed.
  private record Rule(Relation relation, int comma){
    static Stream<Rule> of(Relation r){
      var ends= r.left.size() > 2 && r.left.subList(0, 2).equals(literals("interchangeable", "(")) && r.left.subList(r.left.size() - 2, r.left.size()).equals(literals(")", "holds"));
      var commas= IntStream.range(0, r.left.size()).filter(i -> r.left.get(i).equals(new Pat.Lit(",")) && depth(r, i) == 1).boxed().toList();
      if (!ends || commas.size() != 1 || r.rules.isEmpty()){ return Stream.of(); }
      var own= new Relation(r.section, "", r.left, List.of());
      own.rules.addAll(r.rules);
      own.isCut = r.isCut;
      return Stream.of(new Rule(own, commas.getFirst()));
    }
    private static List<Pat> literals(String... all){ return Stream.of(all).<Pat>map(Pat.Lit::new).toList(); }
    private static int depth(Relation r, int end){ return r.left.stream().limit(end).mapToInt(p -> p instanceof Pat.Lit l ? Builtin.depth(l.text()) : 0).sum(); }
    List<Pat> first(){ return relation.left.subList(2, comma); }
    List<Pat> second(){ return relation.left.subList(comma + 1, relation.left.size() - 2); }
  }
  private final Engine engine;
  ///The Notations of the design about "interchangeable".
  private final List<Rule> rules;
  Interchange(Engine engine){
    this.engine = engine;
    rules = engine.design.relations.stream().flatMap(Rule::of).toList();
  }
  ///Sets are compared with no order: a Notation of the design can need another order.
  boolean holds(Txt a, Txt b){
    var end= Builtin.normal(b);
    var all= new ArrayList<>(List.of(Builtin.normal(a)));
    for (int i= 0; i < all.size() && !all.contains(end) && !rules.isEmpty(); i += 1){
      if (i == few || all.get(i).characters.contains("{")){ engine.doubt(Engine.blind); }
      if (i == few){ return false; }
      steps(all.get(i)).map(Builtin::normal).distinct().filter(t -> !all.contains(t)).forEach(all::add);
    }
    return all.contains(end);
  }
  private Stream<Txt> steps(Txt t){
    return IntStream.range(0, t.size()).boxed().flatMap(i -> IntStream.rangeClosed(i + 1, t.size()).boxed()
      .filter(j -> Builtin.isSymbol(t.sub(i, j)))
      .flatMap(j -> rules.stream().flatMap(r -> others(r, t.sub(i, j))).map(o -> t.with(i, j, o))));
  }
  ///The other argument of "interchangeable", when the part is one of the two arguments.
  private Stream<Txt> others(Rule r, Txt part){
    var res= new LinkedHashSet<Txt>();
    var holes= (int)r.first().stream().filter(p -> !(p instanceof Pat.Lit)).count();
    engine.others(r.relation, 2, r.comma, part, a -> res.add(Relation.with(r.second(), a.subList(holes, a.size()))));
    engine.others(r.relation, r.comma + 1, r.relation.left.size() - 2, part, a -> res.add(Relation.with(r.first(), a)));
    return res.stream();
  }
}
