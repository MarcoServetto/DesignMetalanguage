package examples;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Pattern;

///The texts of the metavariables found so far. The metavariable X'2 has the name "X'#2".
record Env(Map<String,Txt> values){
  static final Env empty= new Env(Map.of());
  private static final Pattern term= Pattern.compile("([+-]?)([0-9]+|[^+-]+)");
  private static final Pattern metavariable= Pattern.compile("(.+?)('*)([0-9]*|[nmkij])");
  private static final int longest= 1000;
  Env with(String name, Txt value){
    var res= new HashMap<>(values);
    res.put(name, value);
    return new Env(res);
  }
  int size(){ return values.values().stream().mapToInt(Txt::size).sum(); }
  Txt get(String name){ return values.get(name); }
  List<Txt> with(String nonTerminal){ return values.entrySet().stream().filter(e -> e.getKey().replaceAll("['#].*", "").equals(nonTerminal)).map(Map.Entry::getValue).toList(); }
  ///The name is unknown when the index is.
  Optional<String> name(Pat.Var v){
    var base= v.nonTerminal()+"'".repeat(v.primes());
    if (v.index().isEmpty()){ return Optional.of(base); }
    var i= index(v.index());
    return i.isPresent() ? Optional.of(base+"#"+i.getAsInt()) : Optional.empty();
  }
  OptionalInt index(String text){
    var res= 0;
    for (var m : term.matcher(text).results().toList()){
      var value= value(m.group(2));
      if (value.isEmpty()){ return value; }
      res += m.group(1).equals("-") ? -value.getAsInt() : value.getAsInt();
    }
    if (res > longest){ throw new Engine.Tired(); }
    return OptionalInt.of(res);
  }
  private OptionalInt value(String term){
    if (Character.isDigit(term.charAt(0))){ return OptionalInt.of(Math.toIntExact(Txt.of(term).number())); }
    return name(metavariable(term)).map(this::get).map(t -> OptionalInt.of(Math.toIntExact(t.number()))).orElse(OptionalInt.empty());
  }
  ///An index is a position, so it is not negative.
  boolean arePositions(List<String> indexes){ return indexes.stream().allMatch(i -> index(i).orElse(0) >= 0); }
  ///The metavariables of an index with no value.
  List<Pat.Var> unknown(String text){ return term.matcher(text).results().map(m -> m.group(2)).filter(t -> value(t).isEmpty()).flatMap(t -> Pat.unknown(List.of(metavariable(t)), this)).distinct().toList(); }
  private static Pat.Var metavariable(String term){
    var m= metavariable.matcher(term);
    if (!m.matches()){ throw new AssertionError(); }
    return new Pat.Var(m.group(1), m.group(2).length(), m.group(3));
  }
  ///Gives a value to an index that has at most one unknown metavariable.
  Optional<Env> withIndex(String text, int value){
    var unknown= unknown(text);
    if (unknown.isEmpty()){ return index(text).getAsInt() == value ? Optional.of(this) : Optional.empty(); }
    if (unknown.size() > 1){ return Optional.empty(); }
    var name= name(unknown.getFirst()).get();
    var zero= with(name, Txt.of(0)).index(text).getAsInt();
    var step= with(name, Txt.of(1)).index(text).getAsInt() - zero;
    if (step == 0){ return Optional.empty(); }
    var res= (value - zero) / step;
    return res < 0 || res * step != value - zero ? Optional.empty() : Optional.of(with(name, Txt.of(res)));
  }
}
