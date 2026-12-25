package examples;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.ConcurrentHashMap;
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
  List<Txt> with(String nonTerminal){ return values.entrySet().stream().filter(e -> isNamed(e.getKey(), nonTerminal)).map(Map.Entry::getValue).toList(); }
  private static boolean isNamed(String name, String nonTerminal){ return name.startsWith(nonTerminal) && (name.length() == nonTerminal.length() || "'#".indexOf(name.charAt(nonTerminal.length())) != -1); }
  ///The name is unknown when the index is.
  Optional<String> name(Pat.Var v){
    var base= v.nonTerminal()+"'".repeat(v.primes());
    if (v.index().isEmpty()){ return Optional.of(base); }
    var i= index(v.index());
    return i.isPresent() ? Optional.of(base+"#"+i.getAsInt()) : Optional.empty();
  }
  OptionalInt index(String text){
    var res= 0;
    for (var t : terms(text)){
      var value= value(t);
      if (value.isEmpty()){ return OptionalInt.empty(); }
      res += t.sign * value.get();
    }
    if (res > longest){ throw new Engine.Tired(); }
    return OptionalInt.of(res);
  }
  private Optional<Integer> value(Term t){ return t.number.or(() -> name(t.name).map(this::get).map(v -> Math.toIntExact(v.number()))); }
  ///The metavariables of an index with no value.
  List<Pat.Var> unknown(String text){ return text.isEmpty() ? List.of() : terms(text).stream().filter(t -> value(t).isEmpty()).flatMap(t -> Pat.unknown(List.of(t.name), this)).distinct().toList(); }
  ///A part of an index: a number, or a metavariable.
  private record Term(int sign, Optional<Integer> number, Pat.Var name){}
  private static final Map<String,List<Term>> terms= new ConcurrentHashMap<>();
  private static List<Term> terms(String text){ return terms.computeIfAbsent(text, _ -> term.matcher(text).results().map(m -> term(m.group(1).equals("-") ? -1 : 1, m.group(2))).toList()); }
  private static Term term(int sign, String text){ return Character.isDigit(text.charAt(0)) ? new Term(sign, Optional.of(Math.toIntExact(Txt.of(text).number())), null) : new Term(sign, Optional.empty(), metavariable(text)); }
  private static Pat.Var metavariable(String term){
    var m= metavariable.matcher(term);
    if (!m.matches()){ throw new AssertionError(); }
    return new Pat.Var(m.group(1), m.group(2).length(), m.group(3));
  }
  ///Gives a value to an index that has at most one unknown metavariable.
  Optional<Env> withIndex(String text, int value){
    var unknown= unknown(text);
    if (unknown.isEmpty()){ return index(text).getAsInt() == value ? Optional.of(this) : Optional.empty(); }
    var name= name(unknown.getFirst()).get();
    var zero= with(name, Txt.of(0)).index(text).getAsInt();
    var step= with(name, Txt.of(1)).index(text).getAsInt() - zero;
    if (step == 0){ return value == zero ? Optional.of(this) : Optional.empty(); }
    var res= (value - zero) / step;
    return res < 0 || res * step != value - zero ? Optional.empty() : Optional.of(with(name, Txt.of(res)));
  }
}
