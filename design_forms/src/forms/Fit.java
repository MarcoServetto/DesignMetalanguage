package forms;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

///All the forms of all the parts of one text. The metavariables of the text stand for any text of their nonterminal.
///With maybe, a form is given also when only some instances of the metavariables may have it.
final class Fit{
  private final Language language;
  private final List<Item> text;
  private final List<Chunk> items;
  private final boolean replace;
  private final boolean maybe;
  private final List<Fixpoint<Chunk,Ways>> parts;
  private final Map<String,Boolean> canWrite= new HashMap<>();
  Fit(Language language, List<Item> text, boolean replace, boolean maybe){
    this.language = language;
    this.text = text;
    items = text.stream().map(i -> language.chunk(List.of(i))).toList();
    this.replace = replace;
    this.maybe = maybe;
    var size= text.size() + 1;
    parts = IntStream.range(0, size * size).mapToObj(n -> new Fixpoint<Chunk,Ways>(Ways.none, () -> f -> compute(f, n / size, n % size))).toList();
  }
  ///Most of the forms have a character that the text can not have: they are not compared with each part of the text.
  Ways ways(List<Item> form){ return ways(language.chunk(form)); }
  Ways ways(Chunk form){ return IntStream.range(0, form.size()).allMatch(i -> !(form.items.get(i) instanceof Item.Lit c) || canWrite(c.text()) || replace && language.isReplaced(form, i)) ? ways(form, 0, text.size()) : Ways.none; }
  private boolean canWrite(String character){ return canWrite.computeIfAbsent(character, _ -> text.stream().anyMatch(i -> language.canWrite(i, character))); }
  boolean has(List<Item> form){ return has(language.chunk(form)); }
  boolean has(Chunk form){ return !ways(form).isNone(); }
  Ways ways(List<Item> form, int i, int j){ return ways(language.chunk(form), i, j); }
  private Ways ways(Chunk form, int i, int j){ return parts.get(i * (text.size() + 1) + j).get(form); }
  private Ways compute(Chunk form, int i, int j){
    var res= Ways.when(form.size() == 0 && i == j);
    for (int e= 0; e <= form.size(); e += 1){
      var part= form.start(e);
      if (i < j && is(items.get(i), part)){ res = res.or(ways(form.end(e), i + 1, j)); }
      if (replace && e > 0 && !language.equalities(part).isEmpty()){ res = res.or(join(i + 1, j, form, e, m -> replaced(part, i, m))); }
      if (e == 1 && !(part.items.getFirst() instanceof Item.Lit)){ res = res.or(join(i, j, form, 1, m -> form.size() == 1 && m == j ? one(part.items.getFirst(), i, j) : ways(part, i, m))); }
    }
    return res;
  }
  ///An item of the text is a text of the form.
  private boolean is(Chunk item, Chunk form){ return item == form || !(item.items.getFirst() instanceof Item.Lit) && (maybe ? language.canBe(item, form) : language.isAlways(item, form)); }
  private Ways join(int i, int j, Chunk form, int e, IntFunction<Ways> start){
    var rest= form.end(e);
    var res= Ways.none;
    for (int m= i; m <= j; m += 1){
      var end= ways(rest, m, j);
      if (!end.isNone()){ res = res.or(start.apply(m).and(end)); }
    }
    return res;
  }
  ///The text between i and j is a Symbol that can be replaced by the right side of an equality, and that side has the form.
  private Ways replaced(Chunk form, int i, int j){
    var res= language.equalities(form).stream().map(q -> ways(q.left().form(), i, j).replacing(i, j, q.result(), form.items)).reduce(Ways.none, Ways::or);
    return res.isNone() || ways(language.symbol, i, j).isNone() ? Ways.none : res;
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
    return replace && !language.equalities(language.chunk(r.productions(true).getLast())).isEmpty() ? r.productions(false) : r.productions(true);
  }
  private boolean isExcluded(Set<Item.Lit> except, Item item){
    return except.contains(item) || !maybe && item instanceof Item.Form f && except.stream().anyMatch(c -> language.families(c).contains(f.nonTerminal()));
  }
}
