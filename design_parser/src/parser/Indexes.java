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

///An index selects a metavariable that a sequence, or an index that is a number, already introduces.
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
  private static void check(List<List<Token>> rows){
    var all= metas(rows.stream().flatMap(List::stream));
    var introduced= Stream.concat(Sequences.changes(rows).stream().map(Sequences.Change::last), all.stream().filter(m -> m.index().matches("[0-9]+"))).map(Indexes::name).collect(Collectors.toSet());
    all.stream().filter(m -> !m.index().isEmpty() && !introduced.contains(name(m))).findFirst().ifPresent(m -> { throw Err.nothingToSelect(m); });
  }
  private static List<Token.Meta> metas(Stream<Token> ts){ return ts.<Token.Meta>flatMap(t -> t instanceof Token.Meta m ? Stream.of(m) : Stream.of()).toList(); }
  private static String name(Token.Meta m){ return m.nonTerminal()+"'".repeat(m.primes()); }
}
