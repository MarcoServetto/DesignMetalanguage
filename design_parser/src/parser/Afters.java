package parser;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import message.Err;
import model.Cond;
import model.Kind;
import model.Section.Step;
import model.Section.Story;
import model.Token;

///The metavariables of a Story are universal, but an operation has only one outcome.
record Afters(List<Story> terminologies){
  void check(Story s){
    if (s.block().kind().content == Kind.Content.Head){ return; }
    var known= s.steps().stream().filter(p -> !isAfter(p)).flatMap(p -> metas(p.tokens())).flatMap(m -> Stream.of(m.text(), m.index())).toList();
    for (var p : s.steps().stream().filter(Afters::isAfter).toList()){
      wildcards(p.condition()).findFirst().ifPresent(w -> { throw Err.everyInAfter(w, w.nonTerminal(), p.keyword()); });
      if (!(p.condition() instanceof Cond.Text)){ continue; }
      var outcome= outcome(p.tokens());
      var others= metas(p.tokens().stream().filter(t -> !outcome.contains(t)).toList()).map(Token::text).toList();
      metas(outcome).filter(m -> m.index().isEmpty() && !known.contains(m.text()) && !others.contains(m.text())).findFirst().ifPresent(m -> { throw Err.everyInAfter(m, m.nonTerminal(), p.keyword()); });
    }
  }
  private static boolean isAfter(Step p){ return p.keyword().equals("after") || p.keyword().equals("require"); }
  private static Stream<Token.Meta> metas(List<Token> ts){ return ts.stream().<Token.Meta>mapMulti((t, out) -> { if (t instanceof Token.Meta m){ out.accept(m); } }); }
  ///The wildcards outside of every "not(..)".
  private static Stream<Token.Wild> wildcards(Cond c){
    return switch(c){
      case Cond.Text t -> t.tokens().stream().<Token.Wild>mapMulti((x, out) -> { if (x instanceof Token.Wild w){ out.accept(w); } });
      case Cond.Same s -> Stream.of(s.left(), s.right()).flatMap(Afters::wildcards);
      case Cond.Different d -> Stream.of(d.left(), d.right()).flatMap(Afters::wildcards);
      case Cond.Or o -> o.alternatives().stream().flatMap(Afters::wildcards);
      case Cond.Forall f -> Stream.of(f.set(), f.body()).flatMap(Afters::wildcards);
      case Cond.Not _, Cond.Dots _ -> Stream.of();
    };
  }
  private static List<Token> written(List<Token> ts){ return ts.stream().skip(Stream.of("returns", "throws").mapToInt(o -> Brackets.outside(ts, o).orElse(ts.size())).min().getAsInt()).toList(); }
  ///The outcome of an operation, also when a Terminology hides it.
  private List<Token> outcome(List<Token> ts){
    if (!written(ts).isEmpty()){ return written(ts); }
    var all= terminologies.stream().flatMap(t -> fit(t.head(), ts).map(m -> hidden(t, m)).stream()).toList();
    return all.stream().limit(1).flatMap(List::stream).filter(t -> all.stream().allMatch(o -> o.contains(t))).toList();
  }
  private static List<Token> hidden(Story terminology, Map<String,List<Token>> values){
    var outcomes= terminology.steps().stream().filter(p -> p.keyword().equals("fact") && p.condition() instanceof Cond.Text).map(p -> written(p.tokens()));
    return outcomes.filter(ts -> ts.stream().allMatch(t -> t instanceof Token.Char || values.containsKey(t.text()))).flatMap(Afters::metas).flatMap(m -> values.get(m.text()).stream()).toList();
  }
  ///What each metavariable of a head is in a text.
  private static Optional<Map<String,List<Token>>> fit(List<Token> head, List<Token> ts){
    if (head.isEmpty() || ts.isEmpty()){ return head.isEmpty() && ts.isEmpty() ? Optional.of(Map.of()) : Optional.empty(); }
    var rest= head.subList(1, head.size());
    if (!(head.getFirst() instanceof Token.Meta m)){ return ts.getFirst().is(head.getFirst().text()) ? fit(rest, ts.subList(1, ts.size())) : Optional.empty(); }
    return IntStream.rangeClosed(1, ts.size()).filter(i -> Brackets.unmatched(ts.subList(0, i)).isEmpty()).boxed().flatMap(i -> fit(rest, ts.subList(i, ts.size())).stream().map(r -> {
      var res= new HashMap<>(r);
      res.put(m.text(), ts.subList(0, i));
      return Map.copyOf(res);
    })).findFirst();
  }
}
