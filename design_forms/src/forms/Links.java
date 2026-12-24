package forms;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import forms.Language.Equality;

///The equalities that can share a side. Two different texts are equal only when a chain of equalities relates them.
final class Links{
  private final Language language;
  Links(Language language){ this.language = language; }
  ///Each side of the equality is given as the forms that it can have.
  boolean relate(Predicate<List<Item>> left, Predicate<List<Item>> right){
    var reached= new HashSet<Equality>();
    var next= near(left, Set.of());
    while (!next.isEmpty()){
      if (next.stream().anyMatch(q -> isNear(q, right))){ return true; }
      reached.addAll(next);
      next = next.stream().flatMap(q -> near(f -> isSide(q, f), reached).stream()).collect(Collectors.toSet());
    }
    return false;
  }
  private Set<Equality> near(Predicate<List<Item>> side, Set<Equality> except){ return language.equalities().stream().filter(q -> !except.contains(q) && isNear(q, side)).collect(Collectors.toSet()); }
  private static boolean isNear(Equality q, Predicate<List<Item>> side){ return side.test(q.left.form()) || side.test(q.right); }
  private boolean isSide(Equality q, List<Item> form){ return language.canBe(q, form) || Text.all(q.left.form()).stream().anyMatch(t -> new Fit(language, t, false, true).has(form)); }
}
