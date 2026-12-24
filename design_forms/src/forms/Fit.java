package forms;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import model.Token;

///All the forms of all the parts of one text. The metavariables of the text stand for any text of their nonterminal.
///With maybe, a form is given also when only some instances of the metavariables may have it.
final class Fit{
  private final Language language;
  private final List<Item> text;
  private final boolean replace;
  private final boolean maybe;
  private final Map<String,Ways[][]> table= new HashMap<>();
  private record Span(int from, int to){}
  private final Map<List<Item>,Map<Integer,Ways>> matches= new IdentityHashMap<>();
  private final Map<Item.Repeat,Ways[][]> sequences= new IdentityHashMap<>();
  private final Map<List<Item>,List<Language.Cover>> covers= new IdentityHashMap<>();
  private Span growing;
  Fit(Language language, List<Item> text, boolean replace, boolean maybe){
    this.language = language;
    this.text = text;
    this.replace = replace;
    this.maybe = maybe;
    for (int size= 0; size <= text.size(); size += 1){
      for (int i= 0; i + size <= text.size(); i += 1){ span(i, i + size); }
    }
    growing = new Span(-1, -1);
  }
  Ways ways(List<Item> form){ return match(form, 0, 0, text.size()); }
  boolean has(List<Item> form){ return !ways(form).isNone(); }
  Ways get(String nonTerminal, int i, int j){
    var t= table.get(nonTerminal);
    return t == null || t[i][j] == null ? Ways.none : t[i][j];
  }
  private boolean add(String nonTerminal, int i, int j, Ways ways){
    var old= get(nonTerminal, i, j);
    var res= old.or(ways);
    if (res == old || res.equals(old)){ return false; }
    table.computeIfAbsent(nonTerminal, _ -> new Ways[text.size() + 1][text.size() + 1])[i][j] = res;
    return true;
  }
  private void span(int i, int j){
    growing = new Span(i, j);
    if (j == i + 1){ single(i); }
    var changed= true;
    while (changed){
      changed = false;
      for (var e : language.productions().entrySet()){
        for (var p : e.getValue()){
          if (!isExcluded(e.getKey(), p, i, j)){ changed |= add(e.getKey(), i, j, match(p, 0, i, j)); }
        }
      }
      if (!replace || get("Symbol", i, j).isNone()){ continue; }
      for (var q : language.equalities()){
        var ways= match(q.left.form(), 0, i, j);
        if (ways.isNone()){ continue; }
        changed |= add(q.name, i, j, ways.replacing(i, j, q.result, q.name));
        for (var n : language.resultForms(q)){ changed |= add(n, i, j, ways.replacing(i, j, q.result, n)); }
      }
    }
  }
  private boolean isExcluded(String nonTerminal, List<Item> production, int i, int j){
    var excluded= language.excluded(nonTerminal, production);
    if (excluded.isEmpty() || j != i + 1){ return false; }
    return switch(text.get(i)){
      case Item.Lit l -> excluded.contains(l.text());
      case Item.Form f -> !maybe && f.nonTerminal().equals("Character");
      case Item.Repeat _ -> throw new AssertionError();
    };
  }
  private void single(int i){
    if (text.get(i) instanceof Item.Lit l){ language.families(l.text()).forEach(n -> add(n, i, i + 1, Ways.free)); return; }
    var m= ((Item.Form)text.get(i)).nonTerminal();
    add(m, i, i + 1, Ways.free);
    if (language.isFamily(m)){ language.widerFamilies(m).forEach(n -> add(n, i, i + 1, Ways.free)); }
    language.nonTerminals().stream().filter(n -> !n.equals(m)).filter(n -> maybe ? language.reach().overlap(m, n) : isAlways(m, List.of(new Item.Form(n))))
      .forEach(n -> add(n, i, i + 1, Ways.free));
  }
  private boolean isAlways(String nonTerminal, List<Item> form){ return !language.isFamily(nonTerminal) && language.isAlways(nonTerminal, form); }
  ///The ways the items of the form from k on have for the text between i and j. Only the forms of the growing span can still change.
  Ways match(List<Item> form, int k, int i, int j){
    if (growing.from == i && growing.to == j){ return compute(form, k, i, j); }
    var done= matches.computeIfAbsent(form, _ -> new HashMap<>());
    var key= (k * (text.size() + 1) + i) * (text.size() + 1) + j;
    var old= done.get(key);
    if (old != null){ return old; }
    var res= compute(form, k, i, j);
    done.put(key, res);
    return res;
  }
  private Ways compute(List<Item> form, int k, int i, int j){
    var res= k == form.size() ? (i == j ? Ways.free : Ways.none) : first(form, k, i, j);
    if (replace){ res = res.or(replaced(form, k, i, j)); }
    if (!maybe || i == j || !(text.get(i) instanceof Item.Form m)){ return res; }
    if (language.canBeEmpty(m.nonTerminal())){ res = res.or(match(form, k, i + 1, j)); }
    for (int e= k + 1; e <= form.size(); e += 1){
      if (language.reach().covers(m.nonTerminal(), form.subList(k, e))){ res = res.or(match(form, e, i + 1, j)); }
    }
    return res;
  }
  private Ways first(List<Item> form, int k, int i, int j){
    return switch(form.get(k)){
      case Item.Lit l -> i < j && text.get(i).equals(l) ? match(form, k + 1, i + 1, j) : Ways.none;
      case Item.Form f -> k == form.size() - 1 ? get(f.nonTerminal(), i, j) : splits(i, j).map(m -> next(get(f.nonTerminal(), i, m), form, k, m, j)).reduce(Ways.none, Ways::or);
      case Item.Repeat r -> splits(i, j).map(m -> next(elements(r, i, m), form, k, m, j)).reduce(Ways.none, Ways::or);
    };
  }
  private static java.util.stream.Stream<Integer> splits(int i, int j){ return IntStream.rangeClosed(i, j).boxed(); }
  private Ways next(Ways before, List<Item> form, int k, int m, int j){ return before.isNone() ? before : before.and(match(form, k + 1, m, j)); }
  ///Two or more items of the form can be the right side of an equality.
  private Ways replaced(List<Item> form, int k, int i, int j){
    return covers.computeIfAbsent(form, language::covers).stream().filter(c -> c.from() == k && table.containsKey(c.equality().name))
      .map(c -> splits(i, j).map(m -> next(get(c.equality().name, i, m), form, c.to() - 1, m, j)).reduce(Ways.none, Ways::or)).reduce(Ways.none, Ways::or);
  }
  private Ways elements(Item.Repeat r, int i, int j){
    return i == j && r.canBeEmpty() ? Ways.free : some(r, i, j);
  }
  private Ways some(Item.Repeat r, int i, int j){
    if (growing.from == i && growing.to == j){ return computeSome(r, i, j); }
    var done= sequences.computeIfAbsent(r, _ -> new Ways[text.size() + 1][text.size() + 1]);
    if (done[i][j] == null){ done[i][j] = computeSome(r, i, j); }
    return done[i][j];
  }
  private Ways computeSome(Item.Repeat r, int i, int j){
    var res= element(r, i, j);
    var hasSeparator= !r.separator().isEmpty();
    for (int m= hasSeparator ? i : i + 1; m < j; m += 1){
      if (hasSeparator && !text.get(m).equals(new Item.Lit(r.separator()))){ continue; }
      var one= element(r, i, m);
      if (!one.isNone()){ res = res.or(one.and(some(r, hasSeparator ? m + 1 : m, j))); }
    }
    return res;
  }
  ///A text whose instances are all sequences of the same elements is a part of a longer sequence.
  private Ways element(Item.Repeat r, int i, int j){
    var res= match(r.element(), 0, i, j);
    var isPart= j == i + 1 && text.get(i) instanceof Item.Form m && isAlways(m.nonTerminal(), List.of(r));
    if (isPart){ return Ways.free; }
    if (!replace || i == j){ return res; }
    for (var n : language.sequences()){
      var isReplaced= !get(n, i, j).isNone() && get(n, i, j).cost() > 0;
      if (isReplaced && isAlways(n, List.of(r))){ res = res.or(get(n, i, j)); }
    }
    for (var q : language.equalities()){
      if (!get(q.name, i, j).isNone() && language.canBe(q, List.of(r))){ res = res.or(get(q.name, i, j)); }
    }
    return res;
  }
}
