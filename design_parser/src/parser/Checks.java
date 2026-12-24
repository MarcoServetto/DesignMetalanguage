package parser;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import message.DesignErrors.Collector;
import message.Err;
import model.Cond;
import model.Kind;
import model.Section;
import model.Section.*;
import model.Slice;
import model.Table;
import model.Table.Role;
import model.Token;

///The checks that need the texts of the whole design.
record Checks(Table table, List<Productions> grammar, List<Section> sections, Collector errors){
  private record Head(Kind kind, Slice at){}
  void all(){
    sections.forEach(s -> errors.attempt(s.block(), () -> lines(s)));
    var modules= table.with(Role.Module);
    var imperative= new HashMap<String,Head>();
    sections.stream().filter(Checks::isShell).forEach(s -> characters(head(s)).forEach(t -> imperative.putIfAbsent(t.text(), new Head(s.block().kind(), t.at()))));
    sections.stream().filter(s -> s instanceof Signature || s instanceof Grammar).flatMap(Checks::texts).flatMap(Checks::characters).forEach(t -> imperative.remove(t.text()));
    each(sections.stream().filter(s -> !isShell(s)), ts -> characters(ts).filter(t -> modules.contains(t.text()) || (imperative.containsKey(t.text()) && table.names().containsKey(t.text()))).findFirst()
      .ifPresent(t -> { throw modules.contains(t.text()) ? Err.moduleInFormal(t) : Err.imperativeInFormal(t, imperative.get(t.text()).at(), imperative.get(t.text()).kind(), table.names().get(t.text()).predefined()); }));
    var open= open();
    var free= sections.stream().map(Checks::head).filter(ts -> hasOpen(ts, open)).map(ts -> names(ts)).filter(ns -> !ns.isEmpty()).toList();
    each(sections.stream(), ts -> Brackets.unmatched(ts)
      .filter(_ -> ts.size() > 1 && free.stream().noneMatch(f -> isSubsequence(f, names(ts))))
      .ifPresent(u -> { throw Err.unbalanced(u.bracket(), u.opener()); }));
  }
  private static void lines(Section s){
    if (s instanceof Story t){ Stories.check(t); }
    if (s instanceof Notation n){ Sequences.lines(n.premises().stream().map(p -> new Sequences.Row(p.line().code(), "-", "", p.tokens())).toList()); }
  }
  private void each(Stream<Section> ss, Consumer<List<Token>> check){
    ss.forEach(s -> texts(s).forEach(ts -> errors.attempt(s.block(), () -> check.accept(ts))));
  }
  private static boolean isShell(Section s){ return s instanceof Todo || s instanceof Story; }
  private static List<Token> head(Section s){
    return switch(s){
      case Signature g -> g.text();
      case Todo t -> t.text();
      case Story t -> t.head();
      default -> List.of();
    };
  }
  private static Stream<List<Token>> texts(Section s){
    return Stream.concat(Stream.of(head(s)), switch(s){
      case Grammar g -> g.rules().stream().flatMap(Checks::texts);
      case WellFormedness w -> w.constraints().stream().flatMap(c -> texts(c.condition()));
      case Notation n -> Stream.concat(Stream.of(n.conclusion()), n.premises().stream().flatMap(p -> texts(p.condition())));
      case Story t -> t.steps().stream().flatMap(p -> texts(p.condition()));
      case Plain _, Declaration _, Signature _, Todo _ -> Stream.of();
    });
  }
  private static Stream<List<Token>> texts(Rule r){
    return switch(r){
      case Productions p -> p.alternatives().stream();
      case Naming n -> n.names().stream().map(a -> List.of(new Token.Char(a.text(), a)));
    };
  }
  private static Stream<List<Token>> texts(Cond c){
    return switch(c){
      case Cond.Text t -> Stream.of(t.tokens());
      case Cond.Same s -> Stream.of(s.left().tokens(), s.right().tokens());
      case Cond.Different d -> Stream.of(d.left().tokens(), d.right().tokens());
      case Cond.Not n -> Stream.of(n.text().tokens());
      case Cond.Or o -> o.alternatives().stream().flatMap(Checks::texts);
      case Cond.Forall f -> Stream.concat(Stream.of(f.set().tokens()), texts(f.body()));
      case Cond.Dots _ -> Stream.of();
    };
  }
  private static Stream<Token> characters(List<Token> ts){ return ts.stream().filter(t -> t instanceof Token.Char); }
  private static List<String> names(List<Token> ts){ return characters(ts).map(Token::text).toList(); }
  ///The nonterminals of the design that can be a single bracket.
  private Set<String> open(){
    var res= new HashSet<>(Set.of("Character"));
    var user= grammar.stream().filter(p -> !table.names().get(p.nonTerminal()).predefined()).toList();
    while (res.addAll(user.stream().filter(p -> p.alternatives().stream().anyMatch(a -> hasOpen(a, res) || (a.size() == 1 && Brackets.unmatched(a).isPresent()))).map(Productions::nonTerminal).toList())){}
    return res;
  }
  private static boolean hasOpen(List<Token> ts, Set<String> open){ return ts.stream().anyMatch(t -> t instanceof Token.Meta m && open.contains(m.nonTerminal())); }
  private static boolean isSubsequence(List<String> small, List<String> big){
    if (small.isEmpty()){ return true; }
    var i= big.indexOf(small.getFirst());
    return i != -1 && isSubsequence(small.subList(1, small.size()), big.subList(i + 1, big.size()));
  }
}
