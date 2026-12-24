package forms;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import model.Token;

///The smallest sets of replacements that give a form to a text. No set means that the text does not have the form.
record Ways(Set<Set<Replaced>> sets){
  ///The items between from and to are replaced by the right side of an equality, to get a form.
  record Replaced(int from, int to, List<Token> result, String form){
    @Override public boolean equals(Object o){ return o instanceof Replaced r && from == r.from && to == r.to; }
    @Override public int hashCode(){ return from * 1000 + to; }
  }
  ///With more sets than this the text is only known to be ambiguous.
  static final int most= 4;
  static final Ways none= new Ways(Set.of());
  static final Ways free= new Ways(Set.of(Set.of()));
  boolean isNone(){ return sets.isEmpty(); }
  int cost(){ return isNone() ? Integer.MAX_VALUE : sets.iterator().next().size(); }
  Ways or(Ways other){
    if (cost() != other.cost()){ return cost() < other.cost() ? this : other; }
    if (sets.size() >= most || sets.containsAll(other.sets)){ return this; }
    var res= new LinkedHashSet<>(sets);
    res.addAll(other.sets);
    return new Ways(res);
  }
  Ways and(Ways other){
    if (cost() == 0 || other.isNone()){ return other; }
    if (other.cost() == 0 || isNone()){ return this; }
    var res= none;
    for (var a : sets){
      for (var b : other.sets){
        var both= new HashSet<>(a);
        both.addAll(b);
        res = res.or(new Ways(Set.of(both)));
        if (res.sets.size() >= most){ return res; }
      }
    }
    return res;
  }
  Ways replacing(int from, int to, List<Token> result, String form){ return and(new Ways(Set.of(Set.of(new Replaced(from, to, result, form))))); }
}
