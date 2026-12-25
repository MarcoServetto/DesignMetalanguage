package parser;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import message.DesignErrors.Collector;
import message.DesignError;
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
  void all(){
    var afters= new Afters(sections.stream().<Story>flatMap(s -> s instanceof Story t && t.block().kind() == Kind.Terminology ? Stream.of(t) : Stream.of()).toList());
    sections.forEach(s -> errors.attempt(s.block(), () -> {
      lines(s);
      if (s instanceof Story t){ afters.check(t); }
    }));
    sections.forEach(s -> defined(s).forEach(n -> errors.attempt(s.block(), () -> checkUndefined(n, s instanceof Grammar ? Err.namingRule : Err.signatureRule))));
    var formal= sections.stream().flatMap(this::defining).flatMap(ts -> names(ts).stream()).collect(Collectors.toSet());
    each(sections.stream().filter(s -> !isShell(s)), ts -> characters(ts).forEach(t -> checkFormal(t, formal)));
    var open= open();
    var free= sections.stream().map(Checks::head).filter(ts -> hasOpen(ts, open)).map(Checks::names).filter(ns -> !ns.isEmpty()).toList();
    sections.forEach(s -> texts(s)
      .filter(ts -> ts.size() > 1 && free.stream().noneMatch(names(ts)::containsAll) && !(s instanceof Notation n && ts == n.conclusion() && hasOpen(signature(n).text(), open)))
      .forEach(ts -> errors.attempt(s.block(), () -> Brackets.unmatched(ts).ifPresent(u -> { throw unbalanced(s, u); }))));
  }
  private static DesignError unbalanced(Section s, Brackets.Unmatched u){
    return tokenLines(s).filter(ts -> ts.contains(u.bracket())).findFirst().flatMap(Brackets::enclosed).map(Err::insideBrackets).orElseGet(() -> Err.unbalanced(u.bracket(), u.opener()));
  }
  private static Stream<List<Token>> tokenLines(Section s){
    return switch(s){
      case Grammar g -> g.rules().stream().flatMap(r -> r instanceof Productions p ? Stream.of(p.tokens()) : Stream.of());
      case WellFormedness w -> w.constraints().stream().map(Constraint::tokens);
      case Notation n -> n.premises().stream().map(Premise::tokens);
      case Story t -> t.steps().stream().map(Step::tokens);
      default -> Stream.of();
    };
  }
  private Signature signature(Notation n){
    return (Signature)sections.subList(0, sections.indexOf(n)).reversed().stream().filter(s -> s instanceof Signature).findFirst().get();
  }
  ///The texts that give a formal meaning to their characters.
  private Stream<List<Token>> defining(Section s){
    return switch(s){
      case Signature _, Grammar _ -> texts(s);
      case Notation n when !signature(n).block().name().isEmpty() -> Stream.of(n.conclusion());
      case Notation n when n.conclusion().size() > 2 && n.conclusion().get(1).is(".chars") -> Stream.of(n.conclusion().subList(0, 1));
      default -> Stream.of();
    };
  }
  private static void lines(Section s){
    if (s instanceof Story t){ Stories.check(t); }
    if (s instanceof Notation n){ Sequences.lines(n.premises().stream().map(p -> new Sequences.Row(p.line().code(), "-", "", p.tokens())).toList()); }
  }
  ///The nonterminals defined with no production.
  private static Stream<Slice> defined(Section s){
    return switch(s){
      case Signature _ -> Stream.of(s.block().name()).filter(n -> !n.isEmpty());
      case Grammar g -> g.rules().stream().flatMap(r -> r instanceof Naming n ? Stream.of(n.nonTerminal()) : Stream.of());
      default -> Stream.of();
    };
  }
  private void checkUndefined(Slice at, String rule){
    var name= Grammars.nonTerminal(table, at);
    if (table.names().get(name).at().predefined()){ throw Err.alreadyDefined(at, "in the common preface", rule); }
    if (grammar.stream().anyMatch(p -> p.nonTerminal().equals(name))){ throw Err.alreadyDefined(at, "by a \"Grammar:\" line", rule); }
    var signed= sections.stream().filter(s -> s instanceof Signature).map(s -> s.block().name());
    if (signed.anyMatch(s -> s.text().equals(name) && !s.equals(at))){ throw Err.alreadyDefined(at, "by a \"Signature "+name+":\"", rule); }
  }
  private void checkFormal(Token t, Set<String> formal){
    if (table.with(Role.Module).contains(t.text())){ throw Err.moduleInFormal(t); }
    if (formal.contains(t.text()) || !table.names().containsKey(t.text())){ return; }
    sections.stream().filter(s -> isShell(s) && names(head(s)).contains(t.text())).findFirst().ifPresent(s -> { throw Err.imperativeInFormal(t, s.block()); });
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
      case Cond.Not n -> texts(n.body());
      case Cond.Or o -> o.alternatives().stream().flatMap(Checks::texts);
      case Cond.Forall f -> Stream.concat(Stream.of(f.set().tokens()), texts(f.body()));
      case Cond.Dots _ -> Stream.of();
    };
  }
  private static Stream<Token> characters(List<Token> ts){ return ts.stream().filter(t -> t instanceof Token.Char); }
  private static List<String> names(List<Token> ts){ return characters(ts).map(Token::text).toList(); }
  ///The nonterminals of the design that can contain an unmatched bracket.
  private Set<String> open(){
    var res= new HashSet<>(Set.of("Character"));
    var user= grammar.stream().filter(p -> !table.names().get(p.nonTerminal()).at().predefined()).toList();
    var named= sections.stream().<Notation>flatMap(s -> s instanceof Notation n && !signature(n).block().name().isEmpty() ? Stream.of(n) : Stream.of()).toList();
    while (res.addAll(Stream.concat(user.stream().filter(p -> p.alternatives().stream().anyMatch(a -> canOpen(a, res))).map(Productions::nonTerminal),
      named.stream().filter(n -> canOpen(n.conclusion(), res)).map(n -> signature(n).block().name().text())).toList())){}
    return res;
  }
  private static boolean canOpen(List<Token> ts, Set<String> open){ return hasOpen(ts, open) || Brackets.unmatched(ts).isPresent(); }
  private static boolean hasOpen(List<Token> ts, Set<String> open){ return ts.stream().anyMatch(t -> t instanceof Token.Meta m && open.contains(m.nonTerminal())); }
}
