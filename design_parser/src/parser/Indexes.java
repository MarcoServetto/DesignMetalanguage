package parser;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import message.DesignErrors.Collector;
import message.Err;
import model.Design;
import model.Section;
import model.Section.*;
import model.Token;

///Finds the indexes that mean nothing: the same metavariable with no index gives the same design.
final class Indexes{
  static void check(Design d){
    var errors= new Collector();
    d.files().stream().flatMap(f -> f.sections().stream()).forEach(s -> scopes(s).forEach(rows -> errors.attempt(s.block(), () -> check(rows))));
    errors.endRound();
  }
  ///The texts sharing their metavariables. A line ".." has no tokens.
  private static Stream<List<List<Token>>> scopes(Section s){
    return switch(s){
      case Grammar g -> g.rules().stream().flatMap(r -> r instanceof Productions p ? p.alternatives().stream() : Stream.of()).map(List::of);
      case WellFormedness w -> w.constraints().stream().map(c -> List.of(c.production(), c.tokens()));
      case Signature g -> Stream.of(List.of(g.text()));
      case Todo t -> Stream.of(List.of(t.text()));
      case Notation n -> Stream.of(Stream.concat(Stream.of(n.conclusion()), n.premises().stream().map(Premise::tokens)).toList());
      case Story t -> Stream.of(Stream.concat(Stream.of(t.head()), t.steps().stream().flatMap(p -> Stream.concat(p.undefinedError().stream(), Stream.of(p.tokens())))).toList());
      case Plain _, Declaration _ -> Stream.of();
    };
  }
  ///A subtraction is also a condition: X(n-1) needs a positive n.
  private static void check(List<List<Token>> rows){
    var all= rows.stream().flatMap(List::stream).<Token.Meta>flatMap(t -> t instanceof Token.Meta m ? Stream.of(m) : Stream.of()).toList();
    var used= Stream.of(all.stream().map(Token::text), Sequences.bounds(rows).flatMap(Indexes::names), all.stream().map(Token.Meta::index).filter(i -> i.contains("-")).flatMap(Indexes::names)).flatMap(s -> s).collect(Collectors.toSet());
    all.stream().filter(m -> !m.index().contains("-")).forEach(m -> {
      names(m.index()).filter(n -> !used.contains(n)).findFirst().ifPresent(n -> { throw Err.freeIndex(m, n); });
      var isAlone= names(m.index()).findAny().isPresent() && all.stream().filter(o -> o.nonTerminal().equals(m.nonTerminal()) && o.primes() == m.primes()).allMatch(o -> o.is(m.text()));
      if (isAlone){ throw Err.loneIndex(m); }
    });
  }
  private static Stream<String> names(String index){ return Stream.of(index.split("[+-]")).filter(n -> !n.matches("[0-9]*")); }
}
