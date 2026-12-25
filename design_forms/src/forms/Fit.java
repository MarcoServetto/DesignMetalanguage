package forms;

import java.util.List;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

///All the forms of all the parts of one text. The metavariables of the text stand for any text of their nonterminal.
///With maybe, a form is given also when only some instances of the metavariables may have it.
final class Fit{
  private static final List<Item> symbol= List.of(new Item.Form("Symbol"));
  private final Language language;
  private final List<Item> text;
  private final boolean replace;
  private final boolean maybe;
  private final List<Fixpoint<List<Item>,Ways>> parts;
  Fit(Language language, List<Item> text, boolean replace, boolean maybe){
    this.language = language;
    this.text = text;
    this.replace = replace;
    this.maybe = maybe;
    var size= text.size() + 1;
    parts = IntStream.range(0, size * size).mapToObj(n -> new Fixpoint<List<Item>,Ways>(Ways.none, () -> f -> compute(f, n / size, n % size))).toList();
  }
  Ways ways(List<Item> form){ return ways(form, 0, text.size()); }
  boolean has(List<Item> form){ return !ways(form).isNone(); }
  Ways ways(List<Item> form, int i, int j){ return parts.get(i * (text.size() + 1) + j).get(form); }
  private Ways compute(List<Item> form, int i, int j){
    var res= Ways.when(form.isEmpty() && i == j);
    for (int e= 0; e <= form.size(); e += 1){
      var part= form.subList(0, e);
      if (i < j && is(text.get(i), part)){ res = res.or(ways(form.subList(e, form.size()), i + 1, j)); }
      if (replace && e > 0 && !language.equalities(part).isEmpty()){ res = res.or(join(i + 1, j, form, e, m -> replaced(part, i, m))); }
      if (e == 1 && !(part.getFirst() instanceof Item.Lit)){ res = res.or(join(i, j, form, 1, m -> form.size() == 1 && m == j ? one(part.getFirst(), i, j) : ways(part, i, m))); }
    }
    return res;
  }
  ///An item of the text is a text of the form.
  private boolean is(Item item, List<Item> form){
    if (form.equals(List.of(item))){ return true; }
    return !(item instanceof Item.Lit) && (maybe ? language.canBe(List.of(item), form) : language.isAlways(item, form));
  }
  private Ways join(int i, int j, List<Item> form, int e, IntFunction<Ways> start){
    var rest= form.subList(e, form.size());
    var res= Ways.none;
    for (int m= i; m <= j; m += 1){
      var end= ways(rest, m, j);
      if (!end.isNone()){ res = res.or(start.apply(m).and(end)); }
    }
    return res;
  }
  ///The text between i and j is a Symbol that can be replaced by the right side of an equality, and that side has the form.
  private Ways replaced(List<Item> form, int i, int j){
    var res= language.equalities(form).stream().map(q -> ways(q.left().form(), i, j).replacing(i, j, q.result(), form)).reduce(Ways.none, Ways::or);
    return res.isNone() || ways(symbol, i, j).isNone() ? Ways.none : res;
  }
  private Ways one(Item item, int i, int j){
    var isOne= j == i + 1;
    return switch(item){
      case Item.Form f when isOne && isExcluded(f.except(), text.get(i)) -> Ways.none;
      case Item.Form f when isOne && language.families(text.get(i)).contains(f.nonTerminal()) -> Ways.free;
      case Item.Form f when language.isFamily(f) -> Ways.none;
      default -> productions(item, i, j).stream().map(p -> ways(p, i, j)).reduce(Ways.none, Ways::or);
    };
  }
  ///A sequence of characters is read one element at a time, when no replacement gives many elements.
  private List<List<Item>> productions(Item item, int i, int j){
    if (!(item instanceof Item.Repeat r) || !text.subList(i, j).stream().allMatch(t -> t instanceof Item.Lit)){ return language.productions(item); }
    return replace && !language.equalities(r.productions(true).getLast()).isEmpty() ? r.productions(false) : r.productions(true);
  }
  private boolean isExcluded(Set<Item.Lit> except, Item item){
    return except.contains(item) || !maybe && item instanceof Item.Form f && except.stream().anyMatch(c -> language.families(c).contains(f.nonTerminal()));
  }
}
