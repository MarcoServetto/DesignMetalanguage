package forms;

import static message.Message.disp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import model.Cond;
import model.Section;
import model.Section.*;
import model.Table;
import model.Table.Role;
import model.Token;
import parser.Lexer;
import printer.Printer;

///What each nonterminal can be, and the equalities "left ≝ right" of the Signatures.
final class Language{
  ///The name is a nonterminal for the texts replaced by the right side, which can be many items.
  static final class Equality{
    final Shape left;
    final List<Item> right;
    final List<Token> result;
    final String name;
    private final Map<List<Item>,Boolean> canBe= new HashMap<>();
    private List<Fit> fits;
    Equality(Shape left, List<Item> right, List<Token> result){
      this.left = left;
      this.right = right;
      this.result = result;
      name = "≝ "+Text.show(right);
    }
  }
  ///The items of a form between from and to can be the right side of the equality.
  record Cover(Equality equality, int from, int to){}
  private record Goal(String nonTerminal, List<Item> form){}
  private static final Map<String,List<String>> wider= Map.of("ℕ", List.of("ℤ"), "UnicodeC", List.of("Str"));
  private final Map<String,List<List<Item>>> productions= new LinkedHashMap<>();
  private final Map<String,Set<String>> named= new HashMap<>();
  private final Map<Goal,Set<String>> excluded= new HashMap<>();
  private final List<Equality> equalities= new ArrayList<>();
  private final Fixpoint<Goal> always= new Fixpoint<>(true, this::holds);
  private final Set<String> canBeEmpty= new HashSet<>();
  private final List<String> sequences;
  private final Map<String,List<String>> shown= new HashMap<>();
  private final Set<String> nonTerminals;
  private final Set<String> predefined;
  private final Printer printer;
  static Language of(Table table, List<Section> sections){
    var written= new Language(table, sections, Set.of());
    var replaced= new HashSet<Notation>();
    Signature last= null;
    for (var s : sections){
      if (s instanceof Signature g){ last = g; }
      if (s instanceof Notation n && !last.block().name().isEmpty() && !new Fit(written, Text.withTwo(n.conclusion()).items(), false, true).has(Item.of(last.text()))){ replaced.add(n); }
    }
    return replaced.isEmpty() ? written : new Language(table, sections, replaced);
  }
  ///The conclusions that need a replacement can be any text of their Signature.
  private Language(Table table, List<Section> sections, Set<Notation> replaced){
    nonTerminals = table.with(Role.NonTerminal);
    predefined = nonTerminals.stream().filter(n -> table.names().get(n).at().predefined()).collect(Collectors.toSet());
    printer = new Printer(new Lexer(table));
    Signature last= null;
    for (var s : sections){
      if (s instanceof Grammar g){ g.rules().forEach(this::rule); }
      if (s instanceof WellFormedness w){ w.constraints().forEach(this::constraint); }
      if (s instanceof Signature g){ last = g; equality(g); }
      if (s instanceof Notation n && !last.block().name().isEmpty()){ production(last.block().name().text(), replaced.contains(n) ? last.text() : n.conclusion()); }
    }
    var symbols= new Item.Form("Symbols"); //A sequence of Symbols is always one Symbols, also with commas inside.
    productions.get("Symbols").add(List.of(symbols, symbols));
    sequences = productions.keySet().stream().filter(n -> productions.get(n).stream().anyMatch(p -> p.size() == 1 && !(p.getFirst() instanceof Item.Lit))).toList();
    while (canBeEmpty.addAll(productions.keySet().stream().filter(n -> productions.get(n).stream().anyMatch(p -> Text.with(0, p).stream().allMatch(this::isEmpty))).toList())){}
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
  String alternatives(String nonTerminal){
    if (predefined.contains(nonTerminal)){ return ""; }
    var ps= productions.getOrDefault(nonTerminal, List.of());
    var texts= IntStream.range(0, ps.size()).mapToObj(i -> shown.get(nonTerminal).get(i)+excluded(nonTerminal, ps.get(i)).stream().sorted().map(c -> ", except "+c).collect(Collectors.joining()));
    var all= Stream.concat(texts, named.getOrDefault(nonTerminal, Set.of()).stream().sorted()).toList();
    if (all.isEmpty()){ return "\nNo \"Grammar:\" line defines "+disp(nonTerminal)+", so only its metavariables have that form."; }
    return "\nThe alternatives of "+disp(nonTerminal)+" are:"+all.stream().limit(6).map(a -> "\n- "+a).collect(Collectors.joining())+(all.size() > 6 ? "\n- .." : "");
  }
  ///A line "in X ::= Y : Y ≠ c" excludes one character.
  private void constraint(Constraint c){
    if (!(c.condition() instanceof Cond.Different d) || c.production().size() != 1 || d.right().tokens().size() != 1){ return; }
    if (!(d.right().tokens().getFirst() instanceof Token.Char right)){ return; }
    excluded.computeIfAbsent(new Goal(c.nonTerminal(), Item.of(c.production())), _ -> new HashSet<>()).add(right.text());
  }
  private void equality(Signature g){
    var ts= g.text();
    var at= IntStream.range(1, ts.size()).filter(i -> ts.get(i).is("≝") || ts.get(i).is("≡")).findFirst().orElse(0);
    var isAny= g.block().head().code().predefined() && at == 1;
    if (at > 0 && !isAny){ equalities.add(new Equality(new Shape(this, g.block(), ts, Item.of(ts.subList(0, at))), Item.of(ts.subList(at + 1, ts.size())), ts.subList(at + 1, ts.size()))); }
  }
  Set<String> nonTerminals(){ return nonTerminals; }
  List<Equality> equalities(){ return equalities; }
  Map<String,List<List<Item>>> productions(){ return productions; }
  Set<String> excluded(String nonTerminal, List<Item> production){ return excluded.getOrDefault(new Goal(nonTerminal, production), Set.of()); }
  ///The nonterminals of the infinite families that contain a character.
  Set<String> families(String character){
    var res= new HashSet<>(Set.of("Character"));
    if (character.matches("-?[0-9]+")){ res.add("ℤ"); }
    if (character.matches("[0-9]+")){ res.add("ℕ"); }
    if (character.startsWith("\"")){ res.add("Str"); }
    if (character.matches("\"[^\"]\"")){ res.add("UnicodeC"); }
    named.forEach((n, cs) -> { if (cs.contains(character)){ res.add(n); } });
    return res;
  }
  ///The texts written by the productions, with sequences of at most two elements.
  List<List<Item>> texts(String nonTerminal){
    var characters= named.getOrDefault(nonTerminal, Set.of()).stream().map(c -> List.<Item>of(new Item.Lit(c)));
    return Stream.concat(characters, productions.getOrDefault(nonTerminal, List.of()).stream().flatMap(p -> Text.all(p).stream())).toList();
  }
  boolean isFamily(String nonTerminal){ return !productions.containsKey(nonTerminal); }
  ///The families that contain all the characters of a family.
  Set<String> widerFamilies(String family){
    var res= new HashSet<>(List.of(family, "Character"));
    res.addAll(wider.getOrDefault(family, List.of()));
    return res;
  }
  ///All the texts of a nonterminal, except the empty text, have a form.
  boolean isAlways(String nonTerminal, List<Item> form){ return always.get(new Goal(nonTerminal, form)); }
  private Reach reach;
  Reach reach(){
    if (reach == null){ reach = new Reach(this); }
    return reach;
  }
  private final Map<Equality,Set<String>> resultForms= new HashMap<>();
  ///The nonterminals that the right side of an equality can have: a replacement has the form that its position needs.
  Set<String> resultForms(Equality q){
    var res= resultForms.get(q);
    if (res != null){ return res; }
    res = nonTerminals.stream().filter(n -> canBe(q, List.of(new Item.Form(n)))).collect(Collectors.toSet());
    resultForms.put(q, res);
    return res;
  }
  ///Some text on the right side of the equality has the form.
  boolean canBe(Equality q, List<Item> form){
    if (q.fits == null){ q.fits = Text.all(q.right).stream().map(t -> new Fit(this, t, false, true)).toList(); }
    var old= q.canBe.get(form);
    if (old != null){ return old; }
    var res= q.fits.stream().anyMatch(f -> f.has(form));
    q.canBe.put(form, res);
    return res;
  }
  private final Map<List<Item>,List<Cover>> covers= new HashMap<>();
  ///The parts of a form, with two or more items, that can be the right side of an equality.
  List<Cover> covers(List<Item> form){
    var old= covers.get(form);
    if (old != null){ return old; }
    var res= IntStream.range(0, form.size()).boxed().flatMap(k -> IntStream.rangeClosed(k + 2, form.size()).boxed().flatMap(e -> equalities.stream().filter(q -> canBe(q, form.subList(k, e))).map(q -> new Cover(q, k, e)))).toList();
    covers.put(form, res);
    return res;
  }
  ///Texts with some instances of the metavariables: the sequences have up to three elements, and one metavariable is replaced by each of its alternatives.
  Stream<List<Item>> instances(List<Item> pattern){
    return IntStream.of(1, 3, 0, 2).boxed().flatMap(size -> {
      var text= Text.with(size, pattern);
      var one= IntStream.range(0, text.size()).boxed().flatMap(i -> text.get(i) instanceof Item.Form f ? texts(f.nonTerminal()).stream().map(t -> Text.replace(text, i, t)) : Stream.of());
      return Stream.concat(Stream.of(text), one);
    }).limit(300);
  }
  private boolean holds(Goal g, Map<List<Item>,Fit> fits){
    return productions.get(g.nonTerminal).stream().flatMap(p -> Text.all(p).stream()).flatMap(t -> withoutEmpty(t).stream()).filter(t -> !t.isEmpty())
      .allMatch(t -> fits.computeIfAbsent(t, _ -> new Fit(this, t, false, false)).has(g.form));
  }
  ///The nonterminals whose texts can be sequences.
  List<String> sequences(){ return sequences; }
  boolean canBeEmpty(String nonTerminal){ return canBeEmpty.contains(nonTerminal); }
  ///Every metavariable that can be empty is either omitted or not empty.
  private List<List<Item>> withoutEmpty(List<Item> text){
    if (text.isEmpty()){ return List.of(text); }
    var res= new ArrayList<List<Item>>();
    for (var rest : withoutEmpty(text.subList(1, text.size()))){
      res.add(Stream.concat(Stream.of(text.getFirst()), rest.stream()).toList());
      if (text.getFirst() instanceof Item.Form f && canBeEmpty(f.nonTerminal())){ res.add(rest); }
    }
    return res;
  }
  private boolean isEmpty(Item i){ return i instanceof Item.Form f && canBeEmpty.contains(f.nonTerminal()); }
}
