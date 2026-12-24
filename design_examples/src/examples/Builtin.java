package examples;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntBinaryOperator;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import model.Table;

///The relations and the nonterminals of the common preface.
final class Builtin{
  private static final Set<String> nonTerminals= Set.of("Symbol", "Symbols", "Character", "ℤ", "ℕ", "Str", "UnicodeC", "n", "m", "k", "i", "j");
  private static final Set<String> forbidden= Set.of("≝", "≡", "holds");
  private static final Set<String> computed= Set.of("succ ( ℤ , ℤ ) holds", "ℤ < ℤ holds", "ℤ > ℤ holds", "ℤ ≤ ℤ holds", "ℤ ≥ ℤ holds", "ℤ + ℤ ≝ ℤ", "ℤ - ℤ ≝ ℤ", "ℤ * ℤ ≝ ℤ", "ℤ / ℤ ≝ ℤ",
    "Symbol ∈ Set holds", "Symbol ∉ Set holds", "Set ⊆ Set holds", "Set ∖ Set ≝ Set", "@ Symbol ≝ Set", "Character .chars ≝ [ TypedStr ]", "[ TypedStr ] .str ≝ Str", "[ TypedStr ] .ℤ ≝ ℤ");
  ///The answers are computed, and the Notations of the preface are not used.
  static boolean isComputed(Relation r){ return computed.contains(r.name); }
  static boolean isKnown(String nonTerminal){ return nonTerminals.contains(nonTerminal); }
  static boolean isInteger(Txt t){ return t.size() == 1 && t.get(0).matches("0|-?[1-9][0-9]*"); }
  static boolean isString(Txt t){ return t.size() == 1 && t.get(0).startsWith("\""); }
  static boolean isMember(Compiler design, Values values, String nonTerminal, Txt t){
    return switch(nonTerminal){
      case "Symbol" -> isSymbol(t);
      case "Symbols" -> split(t).stream().allMatch(Builtin::isSymbol);
      case "Character" -> t.size() == 1;
      case "ℤ" -> isInteger(t);
      case "ℕ", "n", "m", "k", "i", "j" -> isInteger(t) && t.number() >= 0;
      case "Str" -> isString(t);
      case "UnicodeC" -> isString(t) && t.get(0).codePointCount(0, t.get(0).length()) == 3;
      default -> t.size() == 1 && (design.named.getOrDefault(nonTerminal, Set.of()).contains(t.get(0)) || (values.isUnnamed(t.get(0)) && t.get(0).startsWith(nonTerminal)));
    };
  }
  static int depth(String c){ return Table.brackets.containsKey(c) ? 1 : Table.brackets.containsValue(c) ? -1 : 0; }
  static boolean isBalanced(Txt t, int from, int to){
    var depth= 0;
    for (int i= from; i < to; i += 1){
      depth += depth(t.get(i));
      if (depth < 0){ return false; }
    }
    return depth == 0;
  }
  private static boolean isSymbol(Txt t){ return t.size() > 0 && isBalanced(t, 0, t.size()) && split(t).size() == 1 && t.characters.stream().noneMatch(forbidden::contains); }
  ///The parts of the text between the commas and semicolons that are outside of the brackets.
  static List<Txt> split(Txt t){
    var res= new ArrayList<Txt>();
    var depth= 0;
    var start= 0;
    for (int i= 0; i < t.size(); i += 1){
      depth += depth(t.get(i));
      if (depth == 0 && (t.get(i).equals(",") || t.get(i).equals(";"))){ res.add(t.sub(start, i)); start = i + 1; }
    }
    res.add(t.sub(start, t.size()));
    return res;
  }
  static List<Txt> elements(Txt set){ return set.size() < 3 ? List.of() : split(set.sub(1, set.size() - 1)); }
  static Txt set(Stream<Txt> elements){
    var res= new ArrayList<String>();
    elements.distinct().forEach(e -> { if (!res.isEmpty()){ res.add(","); } res.addAll(e.characters); });
    res.addFirst("{");
    res.addLast("}");
    return new Txt(List.copyOf(res));
  }
  ///The result is a set, and the order of its elements is not important.
  static boolean isSet(Relation r){ return r.name.equals("@ Symbol ≝ Set") || r.name.equals("Set ∖ Set ≝ Set"); }
  ///The search can start with these arguments.
  static boolean isReady(Relation r, List<Txt> as){
    var known= as.stream().filter(a -> a != Txt.unknown).count();
    return switch(r.name){
      case "succ ( ℤ , ℤ ) holds" -> known >= 1;
      case "ℤ < ℤ holds", "ℤ > ℤ holds", "ℤ ≤ ℤ holds", "ℤ ≥ ℤ holds", "ℤ + ℤ ≝ ℤ", "ℤ - ℤ ≝ ℤ", "ℤ * ℤ ≝ ℤ", "ℤ / ℤ ≝ ℤ", "Symbol ∉ Set holds", "Set ⊆ Set holds", "Set ∖ Set ≝ Set" -> known >= 2;
      case "Symbol ∈ Set holds" -> as.getLast() != Txt.unknown;
      case "@ Symbol ≝ Set", "Character .chars ≝ [ TypedStr ]" -> as.getFirst() != Txt.unknown;
      default -> true;
    };
  }
  ///Gives the answers, or false when the relation is defined only by its Notations.
  static boolean answer(Engine engine, Relation r, List<Txt> as, Consumer<List<Txt>> out){
    var x= as.isEmpty() ? Txt.unknown : as.getFirst();
    var y= as.size() < 2 ? Txt.unknown : as.get(1);
    switch(r.name){
      case "succ ( ℤ , ℤ ) holds" -> inverse(x, y, (a, _) -> a + 1, (b, _) -> b - 1, out);
      case "ℤ < ℤ holds" -> check(engine, as, x != Txt.unknown && y != Txt.unknown && x.number() < y.number(), out);
      case "ℤ > ℤ holds" -> check(engine, as, x != Txt.unknown && y != Txt.unknown && x.number() > y.number(), out);
      case "ℤ ≤ ℤ holds" -> check(engine, as, x != Txt.unknown && y != Txt.unknown && x.number() <= y.number(), out);
      case "ℤ ≥ ℤ holds" -> check(engine, as, x != Txt.unknown && y != Txt.unknown && x.number() >= y.number(), out);
      case "ℤ + ℤ ≝ ℤ" -> arithmetic(engine, as, (a, b) -> a + b, (c, b) -> c - b, (c, a) -> c - a, out);
      case "ℤ - ℤ ≝ ℤ" -> arithmetic(engine, as, (a, b) -> a - b, (c, b) -> c + b, (c, a) -> a - c, out);
      case "ℤ * ℤ ≝ ℤ" -> { if (x == Txt.unknown || y == Txt.unknown){ engine.incomplete(); } else{ out.accept(List.of(x, y, Txt.of(x.number() * y.number()))); } }
      case "ℤ / ℤ ≝ ℤ" -> divide(engine, x, y, out);
      case "Symbol ∈ Set holds" -> { if (y == Txt.unknown){ engine.incomplete(); } else{ elements(y).stream().distinct().filter(e -> x == Txt.unknown || x.equals(e)).forEach(e -> out.accept(List.of(e, y))); } }
      case "Symbol ∉ Set holds" -> check(engine, as, x != Txt.unknown && y != Txt.unknown && !elements(y).contains(x), out);
      case "Set ⊆ Set holds" -> check(engine, as, x != Txt.unknown && y != Txt.unknown && elements(y).containsAll(elements(x)), out);
      case "Set ∖ Set ≝ Set" -> { if (x == Txt.unknown || y == Txt.unknown){ engine.incomplete(); } else{ sets(as, set(elements(x).stream().filter(e -> !elements(y).contains(e))), out); } }
      case "@ Symbol ≝ Set" -> all(engine, as, out);
      case "Character .chars ≝ [ TypedStr ]" -> { if (x == Txt.unknown){ engine.incomplete(); } else if (!engine.values.isUnnamed(x.get(0))){ out.accept(List.of(x, characters(x))); } }
      case "[ TypedStr ] .str ≝ Str" -> read(engine, x, y, t -> "\""+t+"\"", out);
      case "[ TypedStr ] .ℤ ≝ ℤ" -> read(engine, x, y, t -> t, out);
      default -> { assert !isComputed(r); return false; }
    }
    return true;
  }
  private static void check(Engine engine, List<Txt> as, boolean isTrue, Consumer<List<Txt>> out){
    if (as.contains(Txt.unknown)){ engine.incomplete(); }
    if (isTrue){ out.accept(as); }
  }
  private static void inverse(Txt x, Txt y, IntBinaryOperator next, IntBinaryOperator before, Consumer<List<Txt>> out){
    var first= x == Txt.unknown ? Txt.of(before.applyAsInt(y.number(), 0)) : x;
    var res= List.of(first, Txt.of(next.applyAsInt(first.number(), 0)));
    if (y == Txt.unknown || y.equals(res.getLast())){ out.accept(res); }
  }
  ///Any two of the three integers give the other one.
  private static void arithmetic(Engine engine, List<Txt> as, IntBinaryOperator result, IntBinaryOperator left, IntBinaryOperator right, Consumer<List<Txt>> out){
    var known= as.stream().map(a -> a != Txt.unknown).toList();
    if (known.stream().filter(k -> k).count() < 2){ engine.incomplete(); return; }
    var x= known.get(0) ? as.get(0) : Txt.of(left.applyAsInt(as.get(2).number(), as.get(1).number()));
    var y= known.get(1) ? as.get(1) : Txt.of(right.applyAsInt(as.get(2).number(), as.get(0).number()));
    out.accept(List.of(x, y, Txt.of(result.applyAsInt(x.number(), y.number()))));
  }
  private static void divide(Engine engine, Txt x, Txt y, Consumer<List<Txt>> out){
    if (x == Txt.unknown || y == Txt.unknown){ engine.incomplete(); return; }
    if (y.number() != 0 && x.number() % y.number() == 0){ out.accept(List.of(x, y, Txt.of(x.number() / y.number()))); }
  }
  ///Two sets are equal when they have the same elements, in any order.
  private static void sets(List<Txt> as, Txt result, Consumer<List<Txt>> out){
    var given= as.getLast();
    var isSame= given != Txt.unknown && Set.copyOf(elements(given)).equals(Set.copyOf(elements(result)));
    if (given == Txt.unknown || isSame){ out.accept(Stream.concat(as.subList(0, as.size() - 1).stream(), Stream.of(isSame ? given : result)).toList()); }
  }
  private static void all(Engine engine, List<Txt> as, Consumer<List<Txt>> out){
    if (as.getFirst() == Txt.unknown){ engine.incomplete(); return; }
    var members= engine.membersOf(as.getFirst());
    if (members.isPresent()){ sets(as, set(members.get().stream()), out); }
    else{ engine.incomplete(); }
  }
  ///The inverse of the characters of a Str, or of a number.
  private static void read(Engine engine, Txt x, Txt y, UnaryOperator<String> spelling, Consumer<List<Txt>> out){
    if (y != Txt.unknown){ var ys= characters(y); out.accept(List.of(ys.sub(1, ys.size() - 1), y)); return; }
    if (x == Txt.unknown){ engine.incomplete(); return; }
    var res= Txt.of(spelling.apply(x.characters.stream().map(c -> c.substring(1, c.length() - 1)).collect(Collectors.joining())));
    if (isString(res) || isInteger(res)){ out.accept(List.of(x, res)); }
  }
  private static Txt characters(Txt c){
    var text= isString(c) ? c.get(0).substring(1, c.get(0).length() - 1) : c.get(0);
    return new Txt(Stream.of(Stream.of("["), text.codePoints().mapToObj(p -> "\""+Character.toString(p)+"\""), Stream.of("]")).flatMap(s -> s).toList());
  }
}
