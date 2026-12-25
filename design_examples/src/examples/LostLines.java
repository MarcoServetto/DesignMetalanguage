package examples;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import forms.CheckForms;
import forms.Desugared;
import model.Cond;
import model.Design;
import model.Section;
import model.Section.*;
import model.Source;
import model.Token;
import parser.Brackets;
import parser.Lexer;
import parser.Parser;
import printer.Printer;

///Writes a Story for each lost premise: with the other premises and without the lost one, the conclusion still holds.
///An example that breaks it is a text that holds only in the design without the premise.
final class LostLines{
  final Map<Change,List<Section>> stories= new HashMap<>();
  private final Printer printer;
  LostLines(Design design, List<Change> changes){
    printer = new Printer(new Lexer(design.table()));
    var origin= Desugared.of(changed(design, changes, s -> !(s instanceof Story))).origin();
    var texts= new LinkedHashMap<Change,List<List<String>>>();
    changes.stream().filter(c -> !c.isLoss()).forEach(c -> texts.put(c, origin.entrySet().stream().filter(e -> e.getValue() == c.now()).map(e -> texts(c, (Notation)e.getKey())).toList()));
    var written= texts.values().stream().flatMap(List::stream).flatMap(List::stream).distinct().toList();
    var sections= Parser.of(Stream.concat(design.files().stream().map(Design.File::source), Stream.of(Source.of("lost", String.join("\n\n", written)))).toList()).files().getLast().sections();
    var correct= Set.copyOf(CheckForms.correct(design, sections));
    texts.forEach((c, all) -> stories.put(c, all.stream().flatMap(ts -> ts.stream().map(t -> sections.get(written.indexOf(t))).filter(correct::contains).findFirst().stream()).toList()));
  }
  ///The design with some of its sections, and each changed Notation after its own.
  static Design changed(Design design, List<Change> changes, Predicate<Section> isUsed){
    var now= changes.stream().filter(c -> !c.isLoss()).collect(Collectors.groupingBy(Change::old, Collectors.mapping(c -> (Section)c.now(), Collectors.toList())));
    return new Design(design.table(), design.preface(), design.files().stream().map(f -> new Design.File(f.source(), f.sections().stream().filter(isUsed).flatMap(s -> Stream.concat(Stream.of(s), now.getOrDefault(s, List.of()).stream())).toList())).toList());
  }
  ///From the best one. A fact can not have an "or" outside of brackets.
  private List<String> texts(Change c, Notation plain){
    var facts= plain.premises().stream().map(p -> p.tokens().isEmpty() ? "A .." : "A fact "+printer.text(p.tokens())).toList();
    var ts= plain.conclusion();
    var at= Brackets.outside(ts, "≝");
    var conclusion= at.isEmpty() ? printer.text(ts) : printer.text(ts.subList(0, at.getAsInt()))+" ≡ "+printer.text(ts.subList(at.getAsInt() + 1, ts.size()));
    var not= Stream.concat(facts.stream(), not(c).stream().map(t -> "A fact "+t)).toList();
    return Stream.of(not, facts).distinct().map(fs -> Suggested.story(fs, List.of(conclusion))).filter(s -> !s.matches("(?s).* or(\\.\\.or)? .*")).toList();
  }
  ///Nothing when the negation is not a list of facts. A metavariable that is only in this premise means any text.
  private List<String> not(Change c){
    if (c.to() > c.from() + 1){ return List.of(); }
    var line= c.old().premises().get(c.from());
    var others= Stream.concat(c.now().premises().stream().flatMap(p -> p.tokens().stream()), c.old().conclusion().stream()).flatMap(CheckStories::names).collect(Collectors.toSet());
    var mine= line.tokens().stream().filter(t -> t instanceof Token.Meta m && !others.contains(m.text())).map(Token::text).toList();
    if (mine.stream().distinct().count() != mine.size()){ return List.of(); }
    return not(line.condition(), ts -> printer.text(ts.stream().map(t -> t instanceof Token.Meta m && mine.contains(m.text()) ? new Token.Wild(m.nonTerminal(), m.at()) : t).toList())).toList();
  }
  private static Stream<String> not(Cond c, Function<List<Token>,String> text){
    return switch(c){
      case Cond.Text t -> Stream.of("not("+text.apply(t.tokens())+")");
      case Cond.Same s -> Stream.of(text.apply(s.left().tokens())+" ≠ "+text.apply(s.right().tokens()));
      case Cond.Different d -> Stream.of(text.apply(d.left().tokens())+" = "+text.apply(d.right().tokens()));
      case Cond.Not(Cond.Text t) -> Stream.of(text.apply(t.tokens()));
      case Cond.Not(Cond.Same s) -> Stream.of(text.apply(s.left().tokens())+" = "+text.apply(s.right().tokens()));
      case Cond.Not(Cond.Different d) -> Stream.of(text.apply(d.left().tokens())+" ≠ "+text.apply(d.right().tokens()));
      case Cond.Or o -> o.alternatives().stream().flatMap(a -> not(a, text));
      case Cond.Not _, Cond.Forall _, Cond.Dots _ -> Stream.of();
    };
  }
}
