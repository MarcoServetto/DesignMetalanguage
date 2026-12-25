package examples;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

///Random texts of each nonterminal.
final class Values{
  private static final int never= 1000;
  private static final int few= 20;
  ///These numbers are often the length of a sequence.
  private static final Set<String> lengths= Set.of("n", "m", "k", "i", "j");
  private final Compiler design;
  private final Random random;
  ///The texts of the nonterminals with no grammar.
  private final Map<String,List<Txt>> characters= new HashMap<>();
  private final Map<String,Optional<List<Txt>>> all= new HashMap<>();
  private final Map<String,Integer> heights= new HashMap<>();
  ///The characters that the design does not name, and their nonterminal.
  private final Map<String,String> unnamed= new HashMap<>();
  private static final Set<String> computed= Set.of("ℤ", "ℕ", "Str", "UnicodeC", "Character");
  ///Any character of the nonterminal can be replaced by any other one that the design does not name.
  boolean isGeneric(String nonTerminal){ return !hasGrammar(nonTerminal) && !computed.contains(nonTerminal); }
  ///The named characters, the used ones, and a new one.
  List<Txt> generic(String nonTerminal, Set<String> used){
    var old= Stream.concat(design.named.getOrDefault(nonTerminal, Set.of()).stream().sorted(), used.stream().filter(c -> isMember(nonTerminal, Txt.of(c)))).distinct().toList();
    var next= IntStream.iterate(1, i -> i + 1).mapToObj(i -> nonTerminal+i).filter(c -> !used.contains(c)).findFirst().get();
    unnamed.put(next, nonTerminal);
    return Stream.concat(old.stream(), Stream.of(next)).map(Txt::of).toList();
  }
  ///The largest nesting of the grammars.
  int height= 1;
  private Env known= Env.empty;
  Values(Compiler design, Random random){
    this.design = design;
    this.random = random;
    for (int i= 0; i < design.nonTerminals.size(); i += 1){ design.nonTerminals.forEach((n, r) -> heights.put(n, r.rules.stream().mapToInt(this::height).min().orElse(never))); }
  }
  private int height(Relation.Rule r){ return r.arguments().getFirst().stream().mapToInt(this::height).max().orElse(0); }
  private int height(Pat p){
    return switch(p){
      case Pat.Lit _, Pat.Seq _ -> 0;
      case Pat.Var v -> height(v.nonTerminal());
      case Pat.Wild w -> height(w.nonTerminal());
    };
  }
  private int height(String nonTerminal){ return hasGrammar(nonTerminal) ? 1 + heights.getOrDefault(nonTerminal, never) : 0; }
  ///The same characters with no name.
  void share(Values other){ unnamed.putAll(other.unnamed); }
  boolean isUnnamed(String character){ return unnamed.containsKey(character); }
  boolean hasGrammar(String nonTerminal){ return design.nonTerminals.containsKey(nonTerminal); }
  ///All the texts of a nonterminal, when they are few. Some texts can be not well formed.
  Optional<List<Txt>> all(String nonTerminal){ return all.computeIfAbsent(nonTerminal, n -> all(n, List.of())); }
  private Optional<List<Txt>> all(String nonTerminal, List<String> open){
    if (!hasGrammar(nonTerminal) || design.named.containsKey(nonTerminal) || open.contains(nonTerminal)){ return Optional.empty(); }
    var res= new ArrayList<Txt>();
    for (var r : design.nonTerminals.get(nonTerminal).rules){
      var texts= texts(r.arguments().getFirst(), Stream.concat(open.stream(), Stream.of(nonTerminal)).toList());
      if (texts.isEmpty() || res.size() + texts.get().size() > few){ return Optional.empty(); }
      res.addAll(texts.get());
    }
    return Optional.of(res.stream().distinct().toList());
  }
  private Optional<List<Txt>> texts(List<Pat> ps, List<String> open){
    var res= List.of(new Txt(List.of()));
    for (var p : ps){
      var next= switch(p){
        case Pat.Lit l -> Optional.of(List.of(Txt.of(l.text())));
        case Pat.Var v -> all(v.nonTerminal(), open);
        case Pat.Wild w -> all(w.nonTerminal(), open);
        case Pat.Seq _ -> Optional.<List<Txt>>empty();
      };
      if (next.isEmpty() || res.size() * next.get().size() > few){ return Optional.empty(); }
      res = res.stream().flatMap(a -> next.get().stream().map(b -> new Txt(Stream.concat(a.characters.stream(), b.characters.stream()).toList()))).toList();
    }
    return Optional.of(res);
  }
  ///The texts of a nonterminal with no grammar, or of a Symbol. Any text is in "".
  boolean isMember(String nonTerminal, Txt t){
    return switch(nonTerminal){
      case "" -> true;
      case "Symbol" -> Builtin.isSymbol(t);
      case "Character" -> t.size() == 1;
      case "ℤ" -> Builtin.isInteger(t);
      case "ℕ" -> Builtin.isInteger(t) && !t.get(0).startsWith("-");
      case "Str" -> Builtin.isString(t);
      case "UnicodeC" -> Builtin.isString(t) && t.get(0).codePointCount(0, t.get(0).length()) == 3;
      default -> t.size() == 1 && (design.named.getOrDefault(nonTerminal, Set.of()).contains(t.get(0)) || nonTerminal.equals(unnamed.get(t.get(0))));
    };
  }
  List<Txt> characters(String nonTerminal){ return characters.computeIfAbsent(nonTerminal, this::someCharacters); }
  private List<Txt> someCharacters(String nonTerminal){
    var some= switch(nonTerminal){
      case "ℤ" -> literals(nonTerminal, "0", "1", "-1", "2", "3", "10");
      case "ℕ" -> literals(nonTerminal, "0", "1", "2", "3", "10");
      case "Str" -> literals(nonTerminal, "\"\"", "\"a\"", "\"b\"");
      case "UnicodeC" -> literals(nonTerminal, "\"a\"", "\"b\"");
      case "Character" -> List.of("0", "1", "\"a\"");
      default -> names(nonTerminal);
    };
    return some.stream().map(Txt::of).toList();
  }
  private List<String> literals(String nonTerminal, String... small){ return Stream.concat(Stream.of(small), design.literals.stream().flatMap(Values::near).filter(l -> isMember(nonTerminal, Txt.of(l)))).distinct().toList(); }
  ///A number of a design is often a limit.
  private static Stream<String> near(String literal){
    if (!Builtin.isInteger(Txt.of(literal))){ return Stream.of(literal); }
    var n= new BigInteger(literal);
    return Stream.of(n, n.add(BigInteger.ONE), n.subtract(BigInteger.ONE)).map(BigInteger::toString);
  }
  private List<String> names(String nonTerminal){
    var named= design.named.getOrDefault(nonTerminal, Set.of()).stream().sorted().toList();
    var others= IntStream.rangeClosed(1, Math.max(1, 4 - named.size())).mapToObj(i -> nonTerminal+i).toList();
    others.forEach(c -> unnamed.put(c, nonTerminal));
    return Stream.concat(named.stream(), others.stream()).toList();
  }
  ///One text for the pattern. It often uses again the texts of the environment.
  Txt random(List<Pat> text, Env env){
    known = env;
    return texts(text, random.nextInt(height + 1));
  }
  private <T> T one(List<T> all){ return all.get(random.nextInt(all.size())); }
  private Txt random(String nonTerminal, int height){
    if (lengths.contains(nonTerminal)){ return Txt.of(random.nextInt(4)); }
    var again= known.with(nonTerminal);
    if (!again.isEmpty() && random.nextInt(4) == 0){ return one(again); }
    if (!hasGrammar(nonTerminal)){ return one(characters(nonTerminal)); }
    var all= design.nonTerminals.get(nonTerminal).rules;
    if (heights.get(nonTerminal) >= never){ throw new Engine.Tired(); }
    var low= all.stream().filter(r -> height(r) <= height).toList();
    var lowest= all.stream().filter(r -> height(r) == heights.get(nonTerminal)).toList();
    return texts(one(low.isEmpty() ? lowest : low).arguments().getFirst(), height - 1);
  }
  private Txt texts(List<? extends Pat> ps, int height){ return new Txt(ps.stream().flatMap(p -> text(p, height).characters.stream()).toList()); }
  private Txt text(Pat p, int height){
    return switch(p){
      case Pat.Lit l -> Txt.of(l.text());
      case Pat.Var v -> random(v.nonTerminal(), height);
      case Pat.Wild w -> random(w.nonTerminal(), height);
      case Pat.Seq s -> texts(repeated(s, (s.from().equals("0") ? 1 : 0) + (height <= 0 ? random.nextInt(2) : random.nextInt(4))), height);
    };
  }
  private static List<Pat> repeated(Pat.Seq s, int times){ return times == 0 ? List.of() : Stream.concat(s.element().stream(), Collections.nCopies(times - 1, s.next()).stream().flatMap(List::stream)).toList(); }
}
