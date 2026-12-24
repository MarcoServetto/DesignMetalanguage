package parser;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import message.DesignErrors.Collector;
import message.Err;
import model.Block;
import model.Cond;
import model.Section;
import model.Section.*;
import model.Table;
import model.Token;

///The checks that need the texts of the whole design.
final class Checks{
  private record Text(Block block, Role role, List<Token> tokens){}
  private enum Role{ Shape, Formal, Head, Step }
  private final Table table;
  private final List<Text> texts;
  private final List<Section> sections;
  private Checks(Table table, List<Section> sections){
    this.table = table;
    this.sections = sections;
    this.texts = sections.stream().flatMap(Checks::texts).toList();
  }
  static void of(Table table, List<Section> sections, Collector errors){
    var self= new Checks(table, sections);
    self.each(errors, self.imperative());
    self.balance(errors);
  }
  private static Stream<Text> texts(Section s){
    return switch(s){
      case Grammar g -> g.rules().stream().flatMap(r -> r instanceof Productions p ? p.alternatives().stream() : Stream.of()).map(a -> new Text(s.block(), Role.Shape, a));
      case WellFormedness w -> w.constraints().stream().flatMap(c -> leaves(c.condition())).map(t -> new Text(s.block(), Role.Formal, t));
      case Signature g -> Stream.of(new Text(s.block(), Role.Shape, g.text()));
      case Notation n -> Stream.concat(Stream.of(n.conclusion()), n.premises().stream().flatMap(p -> leaves(p.condition()))).map(t -> new Text(s.block(), Role.Formal, t));
      case Todo t -> Stream.of(new Text(s.block(), Role.Head, t.text()));
      case Story t -> Stream.concat(
        t.head().isEmpty() ? Stream.of() : Stream.of(new Text(s.block(), Role.Head, t.head())),
        t.steps().stream().flatMap(p -> leaves(p.condition())).map(l -> new Text(s.block(), Role.Step, l)));
      case Plain _, Declaration _ -> Stream.of();
    };
  }
  private static Stream<List<Token>> leaves(Cond c){
    return switch(c){
      case Cond.Text t -> Stream.of(t.tokens());
      case Cond.Same s -> Stream.of(s.left().tokens(), s.right().tokens());
      case Cond.Different d -> Stream.of(d.left().tokens(), d.right().tokens());
      case Cond.Not n -> leaves(n.text());
      case Cond.Or o -> o.alternatives().stream().flatMap(Checks::leaves);
      case Cond.Forall f -> Stream.concat(leaves(f.set()), leaves(f.body()));
      case Cond.Dots _ -> Stream.of();
    };
  }
  private Stream<List<Token>> of(Role role){ return texts.stream().filter(t -> t.role == role).map(Text::tokens); }
  private static Stream<String> characters(List<Token> ts){ return ts.stream().filter(t -> t instanceof Token.Char).map(Token::text); }
  private Set<String> imperative(){
    var res= of(Role.Head).flatMap(Checks::characters).collect(Collectors.toCollection(HashSet::new));
    of(Role.Shape).flatMap(Checks::characters).forEach(res::remove);
    sections.stream().filter(s -> s instanceof Grammar).flatMap(s -> ((Grammar)s).rules().stream()).filter(r -> r instanceof Naming)
      .flatMap(r -> ((Naming)r).names().stream()).forEach(n -> res.remove(n.text()));
    res.removeIf(n -> !table.names().containsKey(n));
    res.addAll(table.modules());
    return res;
  }
  private void each(Collector errors, Set<String> imperative){
    texts.stream().filter(t -> t.role == Role.Formal || t.role == Role.Shape).forEach(t -> t.tokens.stream()
      .filter(c -> c instanceof Token.Char && imperative.contains(c.text())).findFirst()
      .ifPresent(c -> attempt(errors, t, () -> { throw Err.imperativeInFormal(c, table.modules().contains(c.text())); })));
  }
  private static void attempt(Collector errors, Text t, Runnable r){ errors.attempt(Blocks.header(t.block.kind()), t.block.head().code(), r); }
  private void balance(Collector errors){
    var open= open();
    var free= Stream.concat(sections.stream().filter(s -> s instanceof Signature).map(s -> ((Signature)s).text()), of(Role.Head)).filter(ts -> hasOpen(ts, open)).map(ts -> characters(ts).toList()).toList();
    texts.stream().filter(t -> t.tokens.size() > 1).forEach(t -> attempt(errors, t, () -> Brackets.unmatched(t.tokens)
      .filter(_ -> free.stream().noneMatch(f -> isSubsequence(f, characters(t.tokens).toList())))
      .ifPresent(u -> { throw Err.unbalanced(u.bracket(), u.opener()); })));
  }
  private Set<String> open(){
    var res= new HashSet<>(Set.of("Character"));
    var productions= sections.stream().filter(s -> s instanceof Grammar).flatMap(s -> ((Grammar)s).rules().stream())
      .filter(r -> r instanceof Productions p && !table.names().get(p.nonTerminal()).predefined()).map(r -> (Productions)r).toList();
    var size= 0;
    while (size != res.size()){
      size = res.size();
      productions.stream().filter(p -> p.alternatives().stream().anyMatch(a -> hasOpen(a, res))).forEach(p -> res.add(p.nonTerminal()));
    }
    return res;
  }
  private static boolean hasOpen(List<Token> ts, Set<String> open){ return ts.stream().anyMatch(t -> t instanceof Token.Meta m && open.contains(m.nonTerminal())); }
  private static boolean isSubsequence(List<String> small, List<String> big){
    var rest= new ArrayList<>(small);
    big.forEach(b -> { if (!rest.isEmpty() && rest.getFirst().equals(b)){ rest.removeFirst(); } });
    return rest.isEmpty();
  }
}
