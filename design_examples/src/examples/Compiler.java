package examples;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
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
  final List<Relation> relations= new ArrayList<>();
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
      if (s instanceof Signature g && isJudgment(g) && !isAny(g)){ relations.add(relation(g, g.text())); }
      if (s instanceof Story t && t.block().kind() == Kind.Terminology && relations.stream().noneMatch(r -> r.name.equals(name(t.head())))){ relations.add(relation(t, t.head())); }
    }
    Signature last= null;
    for (var s : sections){
      if (s instanceof Signature g){ last = g; }
      if (s instanceof Grammar g){ g.rules().forEach(r -> rule(g, r)); }
      if (s instanceof Notation n){ notation(last, n); }
      if (s instanceof Story t && t.block().kind() == Kind.Terminology){ rule(t, named(t.head()), t.head(), steps(t.steps())); }
    }
  }
  private static Stream<List<Token>> texts(Section s){
    return switch(s){
      case Notation n -> Stream.concat(Stream.of(n.conclusion()), n.premises().stream().map(p -> p.tokens()));
      case Story t -> t.steps().stream().map(p -> p.tokens());
      default -> Stream.of();
    };
  }
  private static boolean isJudgment(Signature g){ return !(g.text().size() == 3 && g.text().get(1) instanceof Token.Seq); }
  ///The definitions of "≡" and "≝" for all the texts.
  private static boolean isAny(Signature g){ return g.block().head().code().predefined() && equality(g.text()) == 1; }
  private static String name(List<Token> ts){ return String.join(" ", ts.stream().map(t -> t instanceof Token.Meta m ? m.nonTerminal() : t.text()).toList()); }
  private Relation named(List<Token> ts){ return relations.stream().filter(r -> r.name.equals(name(ts))).findFirst().get(); }
  private static Relation relation(Section s, List<Token> ts){ return new Relation(s, name(ts), Pat.of(ts), equality(ts) > 0); }
  private static int equality(List<Token> ts){ return IntStream.range(1, ts.size()).filter(i -> (ts.get(i).is("≝") || ts.get(i).is("≡")) && depth(ts, i) == 0).findFirst().orElse(-1); }
  private static int depth(List<Token> ts, int end){ return depth(ts, 0, end); }
  ///The bracket of "(.chars" is only a character.
  private static int depth(List<Token> ts, int from, int to){ return IntStream.range(from, to).filter(i -> i + 1 == ts.size() || !ts.get(i + 1).is(".chars")).map(i -> Builtin.depth(ts.get(i).text())).sum(); }
  private void rule(Section section, Rule r){
    switch(r){
      case Naming n -> n.names().forEach(c -> named.computeIfAbsent(n.nonTerminal().text(), _ -> new HashSet<>()).add(c.text()));
      case Productions p -> p.alternatives().forEach(a -> production(section, p.nonTerminal(), a, List.of()));
    }
  }
  private void production(Section section, String nonTerminal, List<Token> text, List<Premise> premises){
    nonTerminals.computeIfAbsent(nonTerminal, n -> new Relation(section, n, List.of(new Pat.Var(n, 0, "")), false)).rules.add(new Relation.Rule(section, List.of(Pat.of(text)), premises));
  }
  private void notation(Signature g, Notation n){
    var premises= lines(n.premises().stream().map(p -> new Row(p.tokens(), p.condition())).toList());
    if (!g.block().name().isEmpty()){ production(n, g.block().name().text(), n.conclusion(), premises); }
    if (isJudgment(g) && !isAny(g)){ rule(n, named(g.text()), n.conclusion(), premises); }
  }
  private void rule(Section section, Relation r, List<Token> conclusion, List<Premise> premises){
    var calls= r.isEquality ? equalities(r, conclusion) : align(r, r.text, conclusion);
    calls.forEach(c -> r.rules.add(new Relation.Rule(section, c.arguments(), premises)));
    r.isPartial |= calls.isEmpty();
  }
  private List<Call> equalities(Relation r, List<Token> ts){
    var at= equality(ts);
    if (at == -1){ return List.of(); }
    return align(r, r.left(), ts.subList(0, at)).stream().map(c -> new Call(r, Stream.concat(c.arguments().stream(), Stream.of(Pat.of(ts.subList(at + 1, ts.size())))).toList())).toList();
  }
  ///Patterns for any Symbol: the texts inside the brackets of the Signatures, the texts of the grammars, and a few symbols.
  List<List<Pat>> parts(){
    if (parts.isEmpty()){
      parts.addAll(List.of(List.of(new Pat.Var("Character", 0, "")), List.of(new Pat.Lit("("), new Pat.Lit(")")), List.of(new Pat.Lit("["), new Pat.Var("Character", 0, ""), new Pat.Lit("]"))));
      relations.stream().filter(r -> !r.name.contains("Symbol")).flatMap(r -> inside(r.text)).forEach(parts::add);
      Stream.concat(nonTerminals.keySet().stream(), named.keySet().stream()).filter(n -> !Builtin.isKnown(n)).distinct().sorted().forEach(n -> parts.add(List.of(new Pat.Var(n, 0, ""))));
    }
    return parts;
  }
  private final List<List<Pat>> parts= new ArrayList<>();
  private static Stream<List<Pat>> inside(List<Pat> text){
    var opens= IntStream.range(0, text.size()).filter(i -> depth(text.get(i)) == 1);
    return opens.mapToObj(i -> text.subList(i + 1, IntStream.rangeClosed(i + 1, text.size()).filter(j -> text.subList(i, j).stream().mapToInt(Compiler::depth).sum() == 0).findFirst().getAsInt() - 1));
  }
  private static int depth(Pat p){ return p instanceof Pat.Lit l ? Builtin.depth(l.text()) : 0; }
  private record Row(List<Token> tokens, Cond condition){}
  List<Premise> steps(List<Step> steps){ return lines(steps.stream().map(s -> new Row(s.tokens(), s.condition())).toList()); }
  private List<Premise> lines(List<Row> rows){
    var res= new ArrayList<Premise>();
    for (int i= 0; i < rows.size(); i += 1){
      var isSequence= i + 1 < rows.size() && rows.get(i + 1).condition instanceof Cond.Dots;
      res.add(isSequence ? each(rows.get(i).tokens, rows.get(i + 2).tokens, false) : premise(rows.get(i).condition));
      if (isSequence){ i += 2; }
    }
    return List.copyOf(res);
  }
  private Premise each(List<Token> first, List<Token> last, boolean isAny){
    var s= Pat.sequence(first, "", last);
    return new Premise.Each(premise(Conditions.premise(Pat.running(first, last))), s.from(), s.to(), isAny);
  }
  private Premise premise(Cond c){
    return switch(c){
      case Cond.Text t -> text(t.tokens());
      case Cond.Not n -> new Premise.Not(text(n.text().tokens()));
      case Cond.Same s -> new Premise.Same(Pat.of(s.left().tokens()), Pat.of(s.right().tokens()), true);
      case Cond.Different d -> new Premise.Same(Pat.of(d.left().tokens()), Pat.of(d.right().tokens()), false);
      case Cond.Or o -> or(o);
      case Cond.Forall _ -> new Premise.Unread();
      case Cond.Dots _ -> throw new AssertionError();
    };
  }
  private Premise or(Cond.Or o){
    if (o.separators().stream().allMatch(t -> t.is("or"))){ return new Premise.Or(o.alternatives().stream().map(this::premise).toList()); }
    var isRead= o.alternatives().stream().allMatch(a -> a instanceof Cond.Text || a instanceof Cond.Same || a instanceof Cond.Different);
    return isRead ? each(tokens(o.alternatives().getFirst()), tokens(o.alternatives().getLast()), true) : new Premise.Unread();
  }
  private static List<Token> tokens(Cond c){
    return switch(c){
      case Cond.Text t -> t.tokens();
      case Cond.Same s -> Stream.of(s.left().tokens(), List.<Token>of(new Token.Reserved("=", s.left().tokens().getFirst().at())), s.right().tokens()).flatMap(List::stream).toList();
      case Cond.Different d -> Stream.of(d.left().tokens(), List.<Token>of(new Token.Reserved("≠", d.left().tokens().getFirst().at())), d.right().tokens()).flatMap(List::stream).toList();
      case Cond.Not _, Cond.Or _, Cond.Forall _, Cond.Dots _ -> throw new AssertionError();
    };
  }
  private Premise text(List<Token> ts){
    var at= equality(ts);
    if (at == -1){
      var calls= relations.stream().filter(r -> !r.isEquality).flatMap(r -> align(r, r.text, ts).stream()).toList();
      return calls.isEmpty() && ts.size() > 1 ? new Premise.Unread() : new Premise.Holds(Pat.of(ts), calls);
    }
    var left= ts.subList(0, at);
    var right= ts.subList(at + 1, ts.size());
    return new Premise.Equal(Pat.of(left), calls(left), Pat.of(right), calls(right));
  }
  private List<Call> calls(List<Token> side){ return relations.stream().filter(r -> r.isEquality && r.left().stream().anyMatch(p -> p instanceof Pat.Lit)).flatMap(r -> align(r, r.left(), side).stream()).toList(); }
  ///Each way to split the text so that every character of the pattern is in its place, and the holes are balanced.
  private List<Call> align(Relation r, List<Pat> pattern, List<Token> ts){
    var res= new ArrayList<Call>();
    align(pattern, 0, ts, 0, new ArrayList<>(), as -> res.add(new Call(r, as)));
    return List.copyOf(res);
  }
  ///The part can be a text of the hole, or it can be replaced by one.
  private boolean canBe(List<Token> part, Pat hole){ return !(hole instanceof Pat.Var v) || language.canBe(part, v.nonTerminal()); }
  private void align(List<Pat> pattern, int k, List<Token> ts, int i, List<List<Pat>> done, java.util.function.Consumer<List<List<Pat>>> out){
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
  private static boolean isPart(List<Token> ts, int from, int to){
    var isBalanced= IntStream.rangeClosed(from, to).allMatch(i -> depth(ts, from, i) >= 0) && depth(ts, from, to) == 0;
    return isBalanced && IntStream.range(0, ts.size()).filter(i -> ts.get(i) instanceof Token.Seq).allMatch(i -> {
      var size= Sequences.size(ts, i);
      return to <= i - size || i + size < from || (from <= i - size && i + size < to);
    });
  }
}
