package examples;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import examples.Premise.Call;
import forms.Language;
import model.Cond;
import model.Design;
import model.Kind;
import model.Section;
import model.Section.*;
import model.Token;
import parser.Conditions;
import parser.Sequences;

///The relations of a design with no sugar.
final class Compiler{
  private final Map<String,Relation> signatures= new LinkedHashMap<>();
  final Collection<Relation> relations= signatures.values();
  final Map<String,Relation> nonTerminals= new HashMap<>();
  final Map<String,Set<String>> named= new HashMap<>();
  ///The numbers and the strings that the design uses.
  final Set<String> literals= new TreeSet<>();
  private final Language language;
  Compiler(Design design){
    language = Language.of(design);
    var sections= Stream.concat(Stream.of(design.preface()), design.files().stream()).flatMap(f -> f.sections().stream()).toList();
    sections.stream().filter(s -> !s.block().head().code().predefined()).flatMap(Compiler::texts).flatMap(List::stream).map(Token::text).filter(t -> Builtin.isInteger(Txt.of(t)) || Builtin.isString(Txt.of(t))).forEach(literals::add);
    for (var s : sections){
      if (s instanceof Signature g && isJudgment(g) && !isAny(g)){ relation(g, g.text()); }
      if (s instanceof Signature g && !g.block().name().isEmpty()){ nonTerminal(g, g.block().name().text()); }
      if (s instanceof Todo t){ relation(t, t.text()); }
      if (isDefinition(s)){ relation(s, ((Story)s).head()); }
    }
    Signature last= null;
    for (var s : sections){
      if (s instanceof Signature g){ last = g; }
      if (s instanceof Grammar g){ g.rules().forEach(r -> rule(g, r)); }
      if (s instanceof Notation n){ notation(last, n); }
      if (s instanceof Story t && isDefinition(t)){ definition(t); }
    }
    var symbols= nonTerminals.get("Symbol").rules;
    Stream.concat(nonTerminals.keySet().stream(), named.keySet().stream()).distinct().sorted().forEach(n -> symbols.add(new Relation.Rule(null, List.of(List.of(new Pat.Var(n, 0, ""))), List.of(), Indexes.none)));
  }
  void add(List<Story> definitions){
    definitions.forEach(s -> relation(s, s.head()));
    definitions.forEach(this::definition);
  }
  private void definition(Story t){ rule(t, relation(t, t.head()), t.head(), t.steps().stream().filter(p -> t.block().kind() == Kind.Terminology || !p.keyword().equals("after")).map(p -> p.tokens()).toList()); }
  private static Stream<List<Token>> texts(Section s){
    return switch(s){
      case Notation n -> Stream.concat(Stream.of(n.conclusion()), n.premises().stream().map(p -> p.tokens()));
      case Story t -> t.steps().stream().map(p -> p.tokens());
      default -> Stream.of();
    };
  }
  private static boolean isDefinition(Section s){ return s.block().kind() == Kind.Terminology || s.block().kind() == Kind.Define; }
  private static boolean isJudgment(Signature g){ return !(g.text().size() == 3 && g.text().get(1) instanceof Token.Seq); }
  ///The definitions of "≡" and "≝" for all the texts.
  private static boolean isAny(Signature g){ return g.block().head().code().predefined() && equality(g.text()) == 1; }
  private static String name(List<Token> ts){ return String.join(" ", ts.stream().map(t -> t instanceof Token.Meta m ? m.nonTerminal()+(m.index().matches("[1-9]?") ? "" : m.index()) : t.text()).toList()); }
  private Relation relation(Section s, List<Token> ts){ return signatures.computeIfAbsent(name(ts), n -> new Relation(s, n, Pat.of(left(ts)), right(ts))); }
  private static List<Token> left(List<Token> ts){ return equality(ts) == -1 ? ts : ts.subList(0, equality(ts)); }
  private static List<List<Pat>> right(List<Token> ts){ return equality(ts) == -1 ? List.of() : List.of(Pat.of(ts.subList(equality(ts) + 1, ts.size()))); }
  private static int equality(List<Token> ts){ return IntStream.range(1, ts.size()).filter(i -> (ts.get(i).is("≝") || ts.get(i).is("≡")) && depth(ts, 0, i) == 0).findFirst().orElse(-1); }
  ///The bracket of "(.chars" is only a character.
  private static int depth(List<Token> ts, int from, int to){ return IntStream.range(from, to).filter(i -> i + 1 == ts.size() || !ts.get(i + 1).is(".chars")).map(i -> Builtin.depth(ts.get(i).text())).sum(); }
  private void rule(Section section, Rule r){
    switch(r){
      case Naming n -> n.names().forEach(c -> named.computeIfAbsent(n.nonTerminal().text(), _ -> new HashSet<>()).add(c.text()));
      case Productions p -> p.alternatives().forEach(a -> production(section, p.nonTerminal(), a, List.of()));
    }
  }
  private Relation nonTerminal(Section s, String name){ return nonTerminals.computeIfAbsent(name, n -> new Relation(s, n, List.of(new Pat.Var(n, 0, "")), List.of())); }
  private void production(Section section, String nonTerminal, List<Token> text, List<List<Token>> premises){
    nonTerminal(section, nonTerminal).rules.add(new Relation.Rule(section, List.of(Pat.of(text)), lines(premises), indexes(text, premises)));
  }
  private static Indexes indexes(List<Token> text, List<List<Token>> premises){ return Indexes.of(Stream.concat(Stream.of(text), premises.stream()).toList()); }
  private void notation(Signature g, Notation n){
    var premises= n.premises().stream().map(p -> p.tokens()).toList();
    if (!g.block().name().isEmpty()){ production(n, g.block().name().text(), n.conclusion(), premises); }
    if (isJudgment(g) && !isAny(g)){ rule(n, relation(g, g.text()), n.conclusion(), premises); }
  }
  ///The computed relations do not use the Notations of the preface.
  private void rule(Section section, Relation r, List<Token> conclusion, List<List<Token>> premises){
    if (section.block().head().code().predefined() && Builtin.isComputed(r)){ return; }
    var calls= align(r, left(conclusion));
    r.isCut |= !section.block().head().code().predefined() && isCut(r, left(conclusion));
    calls.forEach(c -> r.rules.add(new Relation.Rule(section, Stream.concat(c.arguments().stream(), right(conclusion).stream()).toList(), lines(premises), indexes(conclusion, premises))));
  }
  List<Premise> steps(List<Step> steps){ return lines(steps.stream().map(s -> s.tokens()).toList()); }
  ///A line ".." has no tokens.
  private List<Premise> lines(List<List<Token>> rows){
    var res= new ArrayList<Premise>();
    for (int i= 0; i < rows.size(); i += 1){
      var isSequence= i + 1 < rows.size() && rows.get(i + 1).isEmpty();
      res.add(isSequence ? each(rows.get(i), rows.get(i + 2), false) : premise(rows.get(i)));
      if (isSequence){ i += 2; }
    }
    return List.copyOf(res);
  }
  private Premise each(List<Token> first, List<Token> last, boolean isAny){
    var s= Pat.sequence(first, "", last);
    return new Premise.Each(premise(Pat.running(first, last)), s.from(), s.to(), isAny);
  }
  private Premise premise(List<Token> ts){
    return switch(Conditions.premise(ts)){
      case Cond.Text _ -> text(ts);
      case Cond.Not _ -> new Premise.Not(premise(ts.subList(2, ts.size() - 1)));
      case Cond.Same s -> new Premise.Same(Pat.of(s.left().tokens()), Pat.of(s.right().tokens()));
      case Cond.Different d -> new Premise.Not(new Premise.Same(Pat.of(d.left().tokens()), Pat.of(d.right().tokens())));
      case Cond.Or _ -> new Premise.Or(split(ts, "or").stream().map(this::alternative).toList());
      case Cond.Forall _ -> new Premise.Unread();
      case Cond.Dots _ -> throw new AssertionError();
    };
  }
  private Premise alternative(List<Token> ts){
    var ends= split(ts, "or..or");
    return ends.size() == 1 ? premise(ts) : each(ends.getFirst(), ends.getLast(), true);
  }
  private static List<List<Token>> split(List<Token> ts, String separator){
    var ends= Stream.of(IntStream.of(-1), IntStream.range(0, ts.size()).filter(i -> ts.get(i).is(separator)), IntStream.of(ts.size())).flatMapToInt(i -> i).toArray();
    return IntStream.range(1, ends.length).mapToObj(i -> ts.subList(ends[i - 1] + 1, ends[i])).toList();
  }
  private Premise text(List<Token> ts){
    if (equality(ts) != -1){ return new Premise.Equal(side(left(ts)), side(ts.subList(equality(ts) + 1, ts.size())), ts.get(equality(ts)).is("≝")); }
    var calls= relations.stream().filter(r -> !r.isEquality).flatMap(r -> align(r, ts).stream()).toList();
    return calls.isEmpty() && ts.size() > 1 ? new Premise.Unread() : new Premise.Text(Pat.of(ts), calls, relations.stream().anyMatch(r -> !r.isEquality && isCut(r, ts)));
  }
  private Premise.Text side(List<Token> ts){
    var calls= relations.stream().filter(r -> r.isEquality).flatMap(r -> align(r, ts).stream()).toList();
    var isOperation= calls.stream().map(c -> c.relation().holes.getLast()).anyMatch(this::canBeOperation);
    return new Premise.Text(Pat.of(ts), calls, isOperation || relations.stream().anyMatch(r -> r.isEquality && isCut(r, ts)));
  }
  ///Each way to split the text so that every character of the pattern is in its place, and the holes are balanced.
  private List<Call> align(Relation r, List<Token> ts){
    var res= new ArrayList<Call>();
    align(r.left, 0, ts, 0, new ArrayList<>(), as -> res.add(new Call(r, as)));
    return List.copyOf(res);
  }
  ///The part can be a text of the hole, or it can be replaced by one.
  private boolean canBe(List<Token> part, Pat hole){ return !(hole instanceof Pat.Var v) || language.canBe(part, v.nonTerminal()); }
  private void align(List<Pat> pattern, int k, List<Token> ts, int i, List<List<Pat>> done, Consumer<List<List<Pat>>> out){
    if (k == pattern.size()){ if (i == ts.size()){ out.accept(List.copyOf(done)); } return; }
    if (pattern.get(k) instanceof Pat.Lit l){ if (i < ts.size() && ts.get(i).is(l.text())){ align(pattern, k + 1, ts, i + 1, done, out); } return; }
    for (int j= i; j <= ts.size(); j += 1){
      var part= ts.subList(i, j);
      if (!isPart(ts, i, j) || !canBe(part, pattern.get(k))){ continue; }
      done.add(Pat.of(part));
      align(pattern, k + 1, ts, j, done, out);
      done.removeLast();
    }
  }
  ///A text of the nonterminal can be the left side of an equality.
  private boolean canBeOperation(List<Pat> text){ return text.size() == 1 && text.getFirst() instanceof Pat.Var v && relations.stream().anyMatch(r -> r.isEquality && language.canBe(left(((Signature)r.section).text()), v.nonTerminal())); }
  private static final Token any= new Token.Meta("Symbols", 0, "", null);
  ///Maybe a metavariable has a part in two holes, or a character of the relation: align does not find these ways to read the text.
  private boolean isCut(Relation r, List<Token> ts){
    var size= r.left.size();
    return canMeet(r.left, 0, size, ts, 0, ts.size()) && IntStream.range(0, ts.size()).filter(i -> !(ts.get(i) instanceof Token.Char)).anyMatch(i -> IntStream.range(0, size).anyMatch(from -> IntStream.rangeClosed(from + 1, size).anyMatch(to -> isCut(r.left, from, to, ts, i))));
  }
  ///The metavariable is all this part of the pattern, that is not only a hole. A hole at an end can have more text than the metavariable.
  private boolean isCut(List<Pat> pattern, int from, int to, List<Token> ts, int i){
    var depth= depth(pattern, from);
    if (to == from + 1 && isHole(pattern.get(from)) || depth(pattern, to) != depth || depth(ts, 0, i) > depth){ return false; }
    return Stream.of(from, from + 1).filter(s -> s == from || isLong(pattern.get(from))).anyMatch(s -> Stream.of(to, to - 1).filter(e -> e == to || isLong(pattern.get(to - 1))).anyMatch(e -> {
      var part= Stream.of(Stream.of(any).limit(s - from), pattern.subList(s, e).stream().map(Compiler::token), Stream.of(any).limit(to - e)).flatMap(x -> x).toList();
      return (Stream.concat(part.stream(), Stream.of(ts.get(i))).anyMatch(t -> t instanceof Token.Seq) || canBe(ts.get(i), part)) && canMeet(pattern, 0, s, ts, 0, i) && canMeet(pattern, e, pattern.size(), ts, i + 1, ts.size());
    }));
  }
  ///The hole can have two parts.
  private boolean isLong(Pat p){ return isHole(p) && canBe(List.of(any, any), p); }
  private static Token token(Pat p){
    return switch(p){
      case Pat.Lit l -> new Token.Char(l.text(), null);
      case Pat.Var v -> new Token.Meta(v.nonTerminal(), 0, "", null);
      case Pat.Wild w -> new Token.Wild(w.nonTerminal(), null);
      case Pat.Seq s -> new Token.Seq(s.separator(), null);
    };
  }
  ///Each character of the text has a place in the pattern, and each character of the pattern has a place in the text, in the same order.
  private boolean canMeet(List<Pat> pattern, int from, int to, List<Token> ts, int start, int end){
    var res= new boolean[to - from + 1][end - start + 1];
    for (int k= 0; k < res.length; k += 1){
      for (int i= 0; i < res[k].length; i += 1){
        var isOpen= k > 0 && isHole(pattern.get(from + k - 1));
        var isMeta= i > 0 && !(ts.get(start + i - 1) instanceof Token.Char);
        var isMet= k > 0 && i > 0 && canMeet(pattern, from + k - 1, ts, start + i - 1);
        var before= isMeta ? i : i - 1;
        var isSkipped= isMeta && res[k][i - 1] || isOpen && res[k - 1][i] && (isMeta || canBe(List.of(), pattern.get(from + k - 1)));
        res[k][i] = k + i == 0 || isSkipped || isMet && (res[k - 1][before] || isOpen && res[k][before]);
      }
    }
    return res[to - from][end - start];
  }
  ///The character on one side can be the same character, or inside of a hole or of a metavariable, on the other side.
  private boolean canMeet(List<Pat> pattern, int k, List<Token> ts, int i){
    var p= pattern.get(k);
    var t= ts.get(i);
    var deeper= depth(pattern, k) - depth(ts, 0, i);
    if (t instanceof Token.Char c){ return p instanceof Pat.Lit l ? deeper == 0 && c.is(l.text()) : deeper < 0 || deeper == 0 && around(c.text()).anyMatch(a -> canBe(a, p)); }
    return p instanceof Pat.Lit l && (deeper > 0 || deeper == 0 && (t instanceof Token.Seq || around(l.text()).anyMatch(a -> canBe(t, a))));
  }
  ///The parts that have this character outside of brackets. An open bracket is together with its closed one, and no part starts inside of a bracket.
  static Stream<List<Token>> around(String character){
    var c= new Token.Char(character, null);
    if (Builtin.depth(character) == 0){ return around(List.of(c)); }
    if (Builtin.depth(character) < 0){ return Stream.of(); }
    var end= new Token.Char(")]}".charAt("([{".indexOf(character))+"", null);
    return Stream.concat(around(List.of(c, end)), around(List.of(c, any, end)));
  }
  private static Stream<List<Token>> around(List<Token> ts){ return Stream.of(List.<Token>of(), List.of(any)).flatMap(a -> Stream.of(List.<Token>of(), List.of(any)).map(b -> Stream.of(a, ts, b).flatMap(List::stream).toList())); }
  private boolean canBe(Token t, List<Token> part){ return (t instanceof Token.Meta || t instanceof Token.Wild) && language.canBe(part, nonTerminal(t)); }
  private static int depth(List<Pat> pattern, int end){ return pattern.stream().limit(end).mapToInt(p -> p instanceof Pat.Lit l ? Builtin.depth(l.text()) : 0).sum(); }
  private static boolean isHole(Pat p){ return !(p instanceof Pat.Lit); }
  static String nonTerminal(Token t){ return t instanceof Token.Meta m ? m.nonTerminal() : ((Token.Wild)t).nonTerminal(); }
  private static boolean isPart(List<Token> ts, int from, int to){
    var isBalanced= IntStream.rangeClosed(from, to).allMatch(i -> depth(ts, from, i) >= 0) && depth(ts, from, to) == 0;
    return isBalanced && IntStream.range(0, ts.size()).filter(i -> ts.get(i) instanceof Token.Seq).allMatch(i -> {
      var size= Sequences.size(ts, i);
      return to <= i - size || i + size < from || (from <= i - size && i + size < to);
    });
  }
}
