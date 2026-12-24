package forms;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import model.Token;

///The smallest sets of replacements that give a form to a text. No set means that the text does not have the form.
record Ways(Set<Set<Replaced>> sets){
  ///The items between from and to are replaced by the right side of an equality, to get a form.
  record Replaced(int from, int to, List<Token> result, List<Item> form){
    @Override public boolean equals(Object o){ return o instanceof Replaced r && from == r.from && to == r.to; }
    @Override public int hashCode(){ return from * 1000 + to; }
  }
  ///With more sets than this only the ones that start last are kept: the hash of a set is the sum of the hashes of its elements.
  static final int most= 4;
  static final Ways none= new Ways(Set.of());
  static final Ways free= new Ways(Set.of(Set.of()));
  static Ways when(boolean condition){ return condition ? free : none; }
  static <T> Set<T> union(Set<T> a, Set<T> b){ return Stream.concat(a.stream(), b.stream()).collect(Collectors.toSet()); }
  boolean isNone(){ return sets.isEmpty(); }
  int cost(){ return isNone() ? Integer.MAX_VALUE : sets.iterator().next().size(); }
  Ways or(Ways other){
    if (cost() != other.cost()){ return cost() < other.cost() ? this : other; }
    if (sets.containsAll(other.sets)){ return this; }
    return new Ways(union(sets, other.sets).stream().sorted(Comparator.comparingInt(w -> -w.hashCode())).limit(most).collect(Collectors.toSet()));
  }
  Ways and(Ways other){ return cost() == 0 ? other : sets.stream().flatMap(a -> other.sets.stream().map(b -> new Ways(Set.of(union(a, b))))).reduce(none, Ways::or); }
  Ways replacing(int from, int to, List<Token> result, List<Item> form){ return and(new Ways(Set.of(Set.of(new Replaced(from, to, result, form))))); }
}
