package forms;

import static message.Message.disp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import model.Cond;
import model.Design;
import model.Section;
import model.Section.*;
import model.Table;
import model.Table.Role;
import model.Token;
import parser.Lexer;
import printer.Printer;

///What each nonterminal can be, and the equalities "left ≝ right" of the Signatures.
public final class Language{
  record Equality(Shape left, List<Token> result, List<Item> right){}
  private record Goal(List<Item> text, List<Item> form){}
  ///The spelling of the characters of the predefined families.
  private static final Map<String,String> characters= Map.of("Character", ".*", "ℤ", "-?[0-9]+", "ℕ", "[0-9]+", "Str", "\".*", "UnicodeC", "\"[^\"]\"");
  private static final Map<String,String> wider= Map.of("ℕ", "ℤ", "UnicodeC", "Str");
  private final Map<List<Item>,Chunk> chunks= new HashMap<>();
  final Chunk symbol= chunk(List.of(new Item.Form("Symbol")));
  private final Map<String,List<List<Item>>> productions= new HashMap<>();
  private final Map<String,Set<String>> named= new HashMap<>();
  private final Map<String,Set<String>> reached= new HashMap<>();
  private final Map<String,Set<String>> families= new HashMap<>();
  private final Map<List<Item>,Set<String>> fixed= new HashMap<>();
  private final List<Equality> equalities= new ArrayList<>();
  private final Map<Chunk,List<Equality>> replacing= new HashMap<>();
  private final Fixpoint<Goal,Boolean> all= new Fixpoint<>(true, this::all);
  private final Fixpoint<Goal,Boolean> some= new Fixpoint<>(false, this::some);
  private final Map<String,List<String>> shown= new HashMap<>();
  private final Set<String> predefined;
  private final Printer printer;
  public static Language of(Design design){ return of(design.table(), Stream.concat(Stream.of(design.preface()), design.files().stream()).flatMap(f -> f.sections().stream()).toList()); }
  static Language of(Table table, List<Section> sections){
    var written= new Language(table, sections, (_, _) -> true);
    return new Language(table, sections, (g, n) -> Text.of(written, n.conclusion(), false).maybe().has(Item.of(g.text())));
  }
  ///The conclusions that need a replacement can be any text of their Signature.
  private Language(Table table, List<Section> sections, BiPredicate<Signature,Notation> isWritten){
    predefined = table.with(Role.NonTerminal).stream().filter(n -> table.names().get(n).at().predefined()).collect(Collectors.toSet());
    printer = new Printer(new Lexer(table));
    Signature last= null;
    for (var s : sections){
      if (s instanceof Grammar g){ g.rules().forEach(this::rule); }
      if (s instanceof Signature g){ last = g; equality(g); }
      if (s instanceof Notation n && !last.block().name().isEmpty()){ production(last.block().name().text(), isWritten.test(last, n) ? n.conclusion() : last.text()); }
    }
    for (var s : sections){
      if (s instanceof WellFormedness w){ w.constraints().forEach(this::constraint); }
    }
  }
  private void rule(Rule r){
    switch(r){
      case Productions p -> p.alternatives().forEach(a -> production(p.nonTerminal(), a));
      case Naming n -> n.names().forEach(c -> named.computeIfAbsent(n.nonTerminal().text(), _ -> new HashSet<>()).add(c.text()));
    }
  }
  private void production(String nonTerminal, List<Token> text){
    productions.computeIfAbsent(nonTerminal, _ -> new ArrayList<>()).add(Item.of(text));
    shown.computeIfAbsent(nonTerminal, _ -> new ArrayList<>()).add(printer.text(text));
  }
  ///The left sides of the equalities that the design adds.
  List<Shape> operations(){ return equalities.stream().map(Equality::left).filter(s -> !s.block().head().code().predefined()).toList(); }
  String alternatives(String nonTerminal){
    if (predefined.contains(nonTerminal)){ return ""; }
    var ps= productions.getOrDefault(nonTerminal, List.of());
    var texts= IntStream.range(0, ps.size()).mapToObj(i -> shown.get(nonTerminal).get(i)+ps.get(i).stream().flatMap(p -> p instanceof Item.Form f ? f.except().stream() : Stream.of()).map(c -> ", except "+c.text()).sorted().collect(Collectors.joining()));
    var all= Stream.concat(texts, named.getOrDefault(nonTerminal, Set.of()).stream().sorted()).toList();
    if (all.isEmpty()){ return "\nNo \"Grammar:\" line defines "+disp(nonTerminal)+", so only its metavariables have that form."; }
    return "\nThe alternatives of "+disp(nonTerminal)+" are:"+all.stream().limit(6).map(a -> "\n- "+a).collect(Collectors.joining())+(all.size() > 6 ? "\n- .." : "");
  }
  ///The characters written in the grammar of a nonterminal, and in the grammar of the nonterminals that it uses.
  boolean isWritten(String nonTerminal, String character){ return reached(nonTerminal).stream().anyMatch(n -> named.getOrDefault(n, Set.of()).contains(character) || items(n).anyMatch(i -> i instanceof Item.Lit l && l.text().equals(character))); }
  private Stream<Item> items(String nonTerminal){ return productions.getOrDefault(nonTerminal, List.of()).stream().flatMap(List::stream).flatMap(Item::parts); }
  ///The nonterminal, and the ones that its grammar uses.
  private Set<String> reached(String nonTerminal){ return reached.computeIfAbsent(nonTerminal, this::allReached); }
  private Set<String> allReached(String nonTerminal){
    var next= new ArrayList<>(List.of(nonTerminal));
    for (int i= 0; i < next.size(); i += 1){
      items(next.get(i)).forEach(p -> { if (p instanceof Item.Form f && !next.contains(f.nonTerminal())){ next.add(f.nonTerminal()); } });
    }
    return Set.copyOf(next);
  }
  ///Some texts of the item have the character.
  boolean canWrite(Item item, String character){
    return item.parts().anyMatch(p -> p instanceof Item.Form f ? isWritten(f.nonTerminal(), character) || families(character).stream().anyMatch(reached(f.nonTerminal())::contains) : ((Item.Lit)p).text().equals(character));
  }
  ///The characters of the form that no replacement can give. A long form has too many parts to look at.
  Set<String> fixed(List<Item> form, boolean replace){ return replace ? fixed.computeIfAbsent(form, _ -> form.size() > 40 ? Set.of() : fixed(form, this::isReplaced)) : fixed(form, (_, _) -> false); }
  private Set<String> fixed(List<Item> form, BiPredicate<List<Item>,Integer> isReplaced){ return IntStream.range(0, form.size()).filter(i -> form.get(i) instanceof Item.Lit && !isReplaced.test(form, i)).mapToObj(i -> ((Item.Lit)form.get(i)).text()).collect(Collectors.toSet()); }
  private boolean isReplaced(List<Item> form, int at){ return IntStream.rangeClosed(0, at).anyMatch(i -> IntStream.rangeClosed(at + 1, form.size()).anyMatch(j -> !equalities(chunk(form.subList(i, j))).isEmpty())); }
  ///A line "in X ::= Y : Y ≠ c" excludes one character.
  private void constraint(Constraint c){
    if (!(c.condition() instanceof Cond.Different d) || c.production().size() != 1 || d.right().tokens().size() != 1){ return; }
    if (!(c.production().getFirst() instanceof Token.Meta m) || !(d.right().tokens().getFirst() instanceof Token.Char right)){ return; }
    productions.get(c.nonTerminal()).replaceAll(p -> p.size() == 1 && p.getFirst() instanceof Item.Form f && f.nonTerminal().equals(m.nonTerminal()) ? List.of(new Item.Form(f.nonTerminal(), Ways.union(f.except(), Set.of(new Item.Lit(right.text()))))) : p);
  }
  private void equality(Signature g){
    var ts= g.text();
    var at= IntStream.range(1, ts.size()).filter(i -> ts.get(i).is("≝") || ts.get(i).is("≡")).findFirst().orElse(0);
    var isAny= g.block().head().code().predefined() && at == 1;
    if (at == 0 || isAny){ return; }
    var right= ts.subList(at + 1, ts.size());
    equalities.add(new Equality(new Shape(g.block(), ts, Item.of(ts.subList(0, at)), CheckForms.name(ts)), right, Item.of(right)));
  }
  List<Equality> equalities(){ return equalities; }
  ///The equalities whose right side can have the form.
  List<Equality> equalities(Chunk form){ return replacing.computeIfAbsent(form, _ -> equalities.stream().filter(q -> canBe(q.right(), form.items) && canBe(q.right(), symbol.items) && canBe(form.items, symbol.items)).toList()); }
  Chunk chunk(List<Item> items){ return chunks.computeIfAbsent(items, _ -> new Chunk(items, this::chunk)); }
  ///Texts with some instances of the items: one item is replaced by each of its alternatives.
  Stream<List<Item>> instances(List<Item> text){
    return Stream.iterate(List.of(text), l -> l.stream().flatMap(this::oneMore).distinct().toList()).limit(3).flatMap(List::stream).distinct();
  }
  private Stream<List<Item>> oneMore(List<Item> text){
    var one= IntStream.range(0, text.size()).boxed().filter(i -> !(text.get(i) instanceof Item.Lit) && !isFamily(text.get(i)))
      .flatMap(i -> (text.get(i) instanceof Item.Repeat r ? r.productions(true) : productions(text.get(i))).stream().map(p -> Stream.of(text.subList(0, i), p, text.subList(i + 1, text.size())).<Item>flatMap(List::stream).toList()));
    return Stream.concat(Stream.of(text), one);
  }
  boolean isFamily(Item item){ return item instanceof Item.Form f && !productions.containsKey(f.nonTerminal()); }
  List<List<Item>> productions(Item item){ return item instanceof Item.Repeat r ? r.productions(false) : productions.get(((Item.Form)item).nonTerminal()); }
  ///The infinite families that contain all the characters of an item.
  Set<String> families(Item item){
    return switch(item){
      case Item.Lit l -> families(l.text());
      case Item.Form f when isFamily(f) -> Stream.of(f.nonTerminal(), wider.getOrDefault(f.nonTerminal(), "Character"), "Character").collect(Collectors.toSet());
      default -> Set.of();
    };
  }
  private Set<String> families(String character){ return families.computeIfAbsent(character, this::allFamilies); }
  private Set<String> allFamilies(String character){
    return Stream.concat(characters.keySet().stream().filter(f -> character.matches(characters.get(f))), named.keySet().stream().filter(f -> named.get(f).contains(character))).collect(Collectors.toSet());
  }
  ///Some texts are both.
  public boolean canBe(List<Token> text, String nonTerminal){ return canBe(Item.of(text), List.of(new Item.Form(nonTerminal))); }
  ///Some of the texts have the form.
  boolean canBe(List<Item> text, List<Item> form){ return some.get(new Goal(text, form)); }
  private Function<Goal,Boolean> some(){
    var fits= new HashMap<List<Item>,Fit>();
    return g -> fits.computeIfAbsent(g.form, _ -> new Fit(this, g.form, false, true)).has(g.text);
  }
  ///All the texts of the nonterminal or of the sequence, except the empty text, have the form.
  boolean isAlways(Item item, List<Item> form){ return !isFamily(item) && all.get(new Goal(List.of(item), form)); }
  private Function<Goal,Boolean> all(){
    var fits= new HashMap<List<Item>,Fit>();
    return g -> texts(g.text.getFirst()).allMatch(p -> fits.computeIfAbsent(p, _ -> new Fit(this, p, false, false)).has(g.form));
  }
  private Stream<List<Item>> texts(Item item){
    var all= item instanceof Item.Repeat r ? r.productions(true) : productions(item);
    return all.stream().flatMap(p -> Stream.of(p.stream().filter(i -> !canBe(List.of(i), List.of())).toList(), p)).filter(p -> !p.isEmpty()).distinct();
  }
}
