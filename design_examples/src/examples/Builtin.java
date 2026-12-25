package examples;

import static java.util.Map.entry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

///The computed relations of the common preface.
final class Builtin{
  private static final Set<String> forbidden= Set.of("≝", "≡", "holds");
  ///The relations with computed answers, and the arguments that must be known: the Notations of the preface are not used.
  private static final Map<String,Pattern> computed= Map.ofEntries(
    entry("succ ( ℤ , ℤ ) holds", Pattern.compile("k.|.k")), entry("ℤ < ℤ holds", Pattern.compile("kk")),
    entry("ℤ + ℤ ≝ ℤ", Pattern.compile("kk.|k.k|.kk")), entry("ℤ * ℤ ≝ ℤ", Pattern.compile("kk.")), entry("ℤ / ℤ ≝ ℤ", Pattern.compile("kk.")),
    entry("Set ⊆ Set holds", Pattern.compile("kk")), entry("interchangeable ( Symbol , Symbol ) holds", Pattern.compile("kk")),
    entry("Set ∖ Set ≝ Set", Pattern.compile("kk.")), entry("@ Symbol ≝ Set", Pattern.compile("k.")),
    entry("Character .chars ≝ [ TypedStr ]", Pattern.compile("k.")), entry("[ TypedStr ] .str ≝ Str", Pattern.compile("k.|.k")), entry("[ TypedStr ] .ℤ ≝ ℤ", Pattern.compile("k.|.k")));
  ///The design can choose the spelling of its characters.
  static final String spelling= "Character .chars ≝ [ TypedStr ]";
  static boolean isComputed(Relation r){ return computed.containsKey(r.name); }
  private static final Pattern integer= Pattern.compile("0|-?[1-9][0-9]*");
  static boolean isInteger(Txt t){ return t.size() == 1 && integer.matcher(t.get(0)).matches(); }
  static boolean isString(Txt t){ return t.size() == 1 && t.get(0).startsWith("\""); }
  static int depth(String c){
    if (c.length() > 1){ return 0; }
    return switch(c.charAt(0)){
      case '(', '[', '{' -> 1;
      case ')', ']', '}' -> -1;
      default -> 0;
    };
  }
  static boolean isBalanced(Txt t, int from, int to){
    var depth= 0;
    for (int i= from; i < to; i += 1){
      depth += depth(t.get(i));
      if (depth < 0){ return false; }
    }
    return depth == 0;
  }
  static boolean isSymbol(Txt t){ return t.size() > 0 && isBalanced(t, 0, t.size()) && split(t, ",;").size() == 1 && t.characters.stream().noneMatch(forbidden::contains); }
  ///The parts of the text between the separators that are outside of the brackets.
  private static List<Txt> split(Txt t, String separators){
    var res= new ArrayList<Txt>();
    var depth= 0;
    var start= 0;
    for (int i= 0; i < t.size(); i += 1){
      depth += depth(t.get(i));
      if (depth == 0 && separators.contains(t.get(i))){ res.add(t.sub(start, i)); start = i + 1; }
    }
    res.add(t.sub(start, t.size()));
    return res;
  }
  static boolean isSet(Txt t){ return t.size() > 1 && t.get(0).equals("{") && t.get(t.size() - 1).equals("}") && isBalanced(t, 1, t.size() - 1) && elements(t).stream().allMatch(Builtin::isSymbol); }
  ///The same text for all the sets with the same elements.
  static Txt sorted(Txt t){ return isSet(t) ? set(elements(t).stream().sorted(Comparator.comparing(Txt::toString))) : t; }
  ///The same text for all the texts that differ only in the order and in the repetitions inside their sets.
  static Txt normal(Txt t){
    var res= new ArrayList<String>();
    for (int i= 0; i < t.size();){
      var start= i;
      var end= IntStream.rangeClosed(i + 1, t.size()).filter(j -> isBalanced(t, start, j)).findFirst().getAsInt();
      res.addAll(end == i + 1 ? List.of(t.get(i)) : sorted(t.sub(i, end).with(1, end - i - 1, normal(t.sub(i + 1, end - 1)))).characters);
      i = end;
    }
    return new Txt(List.copyOf(res));
  }
  static List<Txt> elements(Txt set){ return set.size() < 3 ? List.of() : split(set.sub(1, set.size() - 1), ","); }
  static Txt set(Stream<Txt> elements){
    var res= elements.distinct().flatMap(e -> Stream.concat(Stream.of(","), e.characters.stream())).skip(1);
    return new Txt(Stream.of(Stream.of("{"), res, Stream.of("}")).flatMap(s -> s).toList());
  }
  ///The search can start with these arguments.
  static boolean isReady(Relation r, List<Txt> as){ return !isComputed(r) || computed.get(r.name).matcher(as.stream().map(a -> a == Txt.unknown ? "?" : "k").collect(Collectors.joining())).matches(); }
  ///The answers for some known arguments. The answers with other arguments are ignored.
  static List<List<Txt>> answers(Engine engine, Relation r, List<Txt> as){
    var x= as.get(0);
    var y= as.get(1);
    var z= as.getLast();
    return switch(r.name){
      case "succ ( ℤ , ℤ ) holds" -> List.of(x == Txt.unknown ? List.of(Txt.of(Math.decrementExact(y.number())), y) : List.of(x, Txt.of(Math.incrementExact(x.number()))));
      case "ℤ < ℤ holds" -> as(x.number() < y.number(), as);
      case "ℤ + ℤ ≝ ℤ" -> List.of(x == Txt.unknown ? List.of(Txt.of(Math.subtractExact(z.number(), y.number())), y, z) : y == Txt.unknown ? List.of(x, Txt.of(Math.subtractExact(z.number(), x.number())), z) : List.of(x, y, Txt.of(Math.addExact(x.number(), y.number()))));
      case "ℤ * ℤ ≝ ℤ" -> List.of(List.of(x, y, Txt.of(Math.multiplyExact(x.number(), y.number()))));
      case "ℤ / ℤ ≝ ℤ" -> y.number() != 0 && x.number() % y.number() == 0 ? List.of(List.of(x, y, Txt.of(Math.divideExact(x.number(), y.number())))) : List.of();
      case "Set ⊆ Set holds" -> as(elements(y).containsAll(elements(x)), as);
      case "interchangeable ( Symbol , Symbol ) holds" -> as(engine.interchange.holds(x, y), as);
      case "Set ∖ Set ≝ Set" -> List.of(List.of(x, y, sameSet(z, set(elements(x).stream().filter(e -> !elements(y).contains(e))))));
      case "@ Symbol ≝ Set" -> engine.membersOf(x).stream().map(all -> List.of(x, sameSet(y, set(all.stream())))).toList();
      case "Character .chars ≝ [ TypedStr ]" -> {
        if (engine.values.isUnnamed(x.get(0))){ engine.doubt(Engine.blind); yield List.of(); }
        yield List.of(List.of(x, characters(x)));
      }
      case "[ TypedStr ] .str ≝ Str" -> read(x, y, "\"");
      case "[ TypedStr ] .ℤ ≝ ℤ" -> read(x, y, "");
      default -> throw new AssertionError();
    };
  }
  private static List<List<Txt>> as(boolean isTrue, List<Txt> as){ return isTrue ? List.of(as) : List.of(); }
  ///Two sets are equal when they have the same elements, in any order.
  private static Txt sameSet(Txt expected, Txt set){ return sorted(expected).equals(sorted(set)) ? expected : set; }
  ///The inverse of the characters of a Str, or of a number.
  private static List<List<Txt>> read(Txt x, Txt y, String quote){
    if (x == Txt.unknown){ return List.of(List.of(characters(y).sub(1, characters(y).size() - 1), y)); }
    var res= Txt.of(quote+x.characters.stream().map(c -> c.substring(1, c.length() - 1)).collect(Collectors.joining())+quote);
    return as(isString(res) || isInteger(res), List.of(x, res));
  }
  private static Txt characters(Txt c){
    var text= isString(c) ? c.get(0).substring(1, c.get(0).length() - 1) : c.get(0);
    return new Txt(Stream.of(Stream.of("["), text.codePoints().mapToObj(p -> "\""+Character.toString(p)+"\""), Stream.of("]")).flatMap(s -> s).toList());
  }
}
