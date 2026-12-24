package examples;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

///Random texts of each nonterminal.
final class Values{
  private static final int never= 1000;
  private final Compiler design;
  private final Random random;
  ///The texts of the nonterminals with no grammar.
  private final Map<String,List<Txt>> characters= new HashMap<>();
  private final Map<String,Integer> heights= new HashMap<>();
  private final Set<String> unnamed= new HashSet<>();
  ///The largest nesting of the grammars.
  int height= 1;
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
  ///A character that the design does not name.
  boolean isUnnamed(String character){ return unnamed.contains(character); }
  ///An infinite set of characters.
  boolean isName(String nonTerminal){ return !Builtin.isKnown(nonTerminal) && !hasGrammar(nonTerminal); }
  private boolean hasGrammar(String nonTerminal){ return !Builtin.isKnown(nonTerminal) && design.nonTerminals.containsKey(nonTerminal); }
  List<Txt> characters(String nonTerminal){ return characters.computeIfAbsent(nonTerminal, this::someCharacters); }
  private List<Txt> someCharacters(String nonTerminal){
    var some= switch(nonTerminal){
      case "ℤ" -> literals(nonTerminal, "0", "1", "-1", "2", "3", "10");
      case "ℕ" -> literals(nonTerminal, "0", "1", "2", "3", "10");
      case "n", "m", "k", "i", "j" -> List.of("0", "1", "2", "3");
      case "Str" -> literals(nonTerminal, "\"\"", "\"a\"", "\"b\"");
      case "UnicodeC" -> literals(nonTerminal, "\"a\"", "\"b\"");
      case "Character" -> List.of("0", "1", "\"a\"");
      default -> names(nonTerminal);
    };
    return some.stream().map(Txt::of).toList();
  }
  private List<String> literals(String nonTerminal, String... small){ return Stream.concat(Stream.of(small), design.literals.stream().filter(l -> Builtin.isMember(design, this, nonTerminal, Txt.of(l)))).distinct().toList(); }
  private List<String> names(String nonTerminal){
    var named= design.named.getOrDefault(nonTerminal, Set.of()).stream().sorted().limit(3).toList();
    var others= IntStream.rangeClosed(1, 4 - named.size()).mapToObj(i -> nonTerminal+i).toList();
    unnamed.addAll(others);
    return Stream.concat(named.stream(), others.stream()).toList();
  }
  Txt random(List<Pat> text){ return texts(text, random.nextInt(height + 1)); }
  Txt random(String nonTerminal){ return random(nonTerminal, random.nextInt(height + 1)); }
  private <T> T one(List<T> all){ return all.get(random.nextInt(all.size())); }
  private Txt random(String nonTerminal, int height){
    if (nonTerminal.equals("Symbols")){ return texts(IntStream.range(0, random.nextInt(3)).mapToObj(_ -> new Pat.Var("Symbol", 0, "")).toList(), height); }
    if (nonTerminal.equals("Symbol")){ return texts(one(design.parts()), height); }
    if (!hasGrammar(nonTerminal)){ return one(characters(nonTerminal)); }
    var all= design.nonTerminals.get(nonTerminal).rules;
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
  private static List<Pat> repeated(Pat.Seq s, int times){
    var res= new ArrayList<Pat>();
    for (int i= 0; i < times; i += 1){
      if (i > 0 && !s.separator().isEmpty()){ res.add(new Pat.Lit(s.separator())); }
      res.addAll(s.element());
    }
    return res;
  }
}
