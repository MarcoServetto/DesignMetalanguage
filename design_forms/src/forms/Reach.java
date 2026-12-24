package forms;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

///The characters that can be inside the texts of each nonterminal, ignoring their order.
final class Reach{
  ///One character, or a whole family except some characters.
  sealed interface Part{}
  record One(String character) implements Part{}
  record Family(String nonTerminal, Set<String> except) implements Part{}
  private record Cover(String nonTerminal, List<Item> items){}
  private final Fixpoint<Cover> overlaps= new Fixpoint<>(false, this::isOverlap);
  private final Fixpoint<Cover> covers= new Fixpoint<>(false, this::isCovered);
  private final Map<String,Boolean> shared= new HashMap<>();
  private final Language language;
  private final Map<String,Set<Part>> parts;
  private final Set<String> canBeEmpty;
  Reach(Language language){
    this.language = language;
    parts = new HashMap<>();
    language.nonTerminals().forEach(n -> parts.put(n, language.isFamily(n) ? Set.of(new Family(n, Set.of())) : Set.of()));
    while (language.productions().keySet().stream().filter(this::grow).count() > 0){}
    canBeEmpty = language.productions().keySet().stream().filter(n -> language.isEmpty(n)).collect(Collectors.toSet());
  }
  private boolean grow(String n){
    var all= Stream.concat(parts.get(n).stream(), language.productions().get(n).stream().flatMap(p -> parts(n, p))).collect(Collectors.toSet());
    return !parts.put(n, all).equals(all);
  }
  private Stream<Part> parts(String n, List<Item> production){
    var except= language.excluded(n, production);
    return production.stream().flatMap(this::parts).map(p -> p instanceof Family f && !except.isEmpty() ? new Family(f.nonTerminal, except) : p);
  }
  private Stream<Part> parts(Item item){
    return switch(item){
      case Item.Lit l -> Stream.of(new One(l.text()));
      case Item.Form f -> parts.get(f.nonTerminal()).stream();
      case Item.Repeat r -> Stream.concat(r.element().stream().flatMap(this::parts), r.separator().isEmpty() ? Stream.of() : Stream.of(new One(r.separator())));
    };
  }
  boolean canBeEmpty(String nonTerminal){ return canBeEmpty.contains(nonTerminal); }
  boolean share(String a, String b){
    var key= a+" "+b;
    var old= shared.get(key);
    if (old != null){ return old; }
    var res= computeShare(a, b);
    shared.put(key, res);
    return res;
  }
  private boolean computeShare(String a, String b){
    return (canBeEmpty(a) && canBeEmpty(b)) || parts.get(a).stream().anyMatch(x -> parts.get(b).stream().anyMatch(y -> share(x, y)));
  }
  private boolean share(Part a, Part b){
    if (a instanceof One x){ return b instanceof One y ? x.equals(y) : contains((Family)b, x); }
    if (b instanceof One y){ return contains((Family)a, y); }
    var x= ((Family)a).nonTerminal;
    var y= ((Family)b).nonTerminal;
    return language.widerFamilies(x).contains(y) || language.widerFamilies(y).contains(x);
  }
  private boolean contains(Family f, One c){ return !f.except.contains(c.character) && language.families(c.character).contains(f.nonTerminal); }
  ///Some text of the nonterminal may have the form of all the items together.
  boolean covers(String nonTerminal, List<Item> items){
    return isBalanced(items) && share(nonTerminal, items) && covers.get(new Cover(nonTerminal, items));
  }
  ///Some text has both forms.
  boolean overlap(String a, String b){ return share(a, b) && (language.texts(a).isEmpty() && language.texts(b).isEmpty() || overlaps.get(new Cover(a, List.of(new Item.Form(b))))); }
  private boolean isOverlap(Cover g, Map<List<Item>,Fit> fits){
    var other= ((Item.Form)g.items.getFirst()).nonTerminal();
    return hasOverlap(g.nonTerminal, other, fits) || hasOverlap(other, g.nonTerminal, fits);
  }
  private boolean hasOverlap(String a, String b, Map<List<Item>,Fit> fits){
    return language.texts(a).stream().anyMatch(t -> fits.computeIfAbsent(t, _ -> new Fit(language, t, false, true)).has(List.of(new Item.Form(b))));
  }
  private boolean isCovered(Cover g, Map<List<Item>,Fit> fits){
    return Text.all(g.items).stream().anyMatch(t -> fits.computeIfAbsent(t, _ -> new Fit(language, t, false, true)).has(List.of(new Item.Form(g.nonTerminal))));
  }
  private boolean has(String nonTerminal, String character){
    var key= nonTerminal+" \""+character;
    var old= shared.get(key);
    if (old != null){ return old; }
    var res= parts.get(nonTerminal).stream().anyMatch(p -> share(p, new One(character)));
    shared.put(key, res);
    return res;
  }
  private boolean share(String nonTerminal, List<Item> items){
    return items.stream().allMatch(i -> switch(i){
      case Item.Lit l -> has(nonTerminal, l.text());
      case Item.Form f -> canBeEmpty(f.nonTerminal()) || share(nonTerminal, f.nonTerminal());
      case Item.Repeat r -> r.canBeEmpty() || share(nonTerminal, r.element());
    });
  }
  private static boolean isBalanced(List<Item> items){
    var depth= 0;
    for (var i : items){
      depth += depth(i);
      if (depth < 0){ return false; }
    }
    return depth == 0;
  }
  static int depth(Item i){
    if (!(i instanceof Item.Lit l) || l.text().length() != 1){ return 0; }
    return "([{".contains(l.text()) ? 1 : ")]}".contains(l.text()) ? -1 : 0;
  }
}
