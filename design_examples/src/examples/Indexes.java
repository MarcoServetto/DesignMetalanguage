package examples;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import model.Token;
import parser.Sequences;

///The conditions on the indexes of one section.
record Indexes(List<String> subtractions, List<Selection> selections){
  ///The first and the last index of a sequence.
  record Range(String from, String to){
    boolean isKnown(Env env){ return env.index(from).isPresent() && env.index(to).isPresent(); }
    IntStream positions(Env env){ return IntStream.rangeClosed(env.index(from).getAsInt(), env.index(to).getAsInt()); }
  }
  ///An index outside of the sequences selects one of the metavariables in the ranges.
  record Selection(String index, List<Range> ranges){
    boolean isKnown(Env env){ return ranges.stream().allMatch(r -> r.isKnown(env)); }
    IntStream positions(Env env){ return ranges.stream().flatMapToInt(r -> r.positions(env)).distinct(); }
  }
  static final Indexes none= new Indexes(List.of(), List.of());
  ///A line ".." has no tokens.
  static Indexes of(List<List<Token>> rows){
    var changes= Sequences.changes(rows);
    var all= rows.stream().flatMap(List::stream).<Token.Meta>flatMap(t -> t instanceof Token.Meta m && !m.index().isEmpty() ? Stream.of(m) : Stream.of()).toList();
    var alone= all.stream().filter(m -> changes.stream().noneMatch(c -> c.first() == m || c.last() == m)).toList();
    var ranges= Stream.concat(changes.stream(), alone.stream().filter(Indexes::isNumber).map(m -> new Sequences.Change(m, m))).toList();
    var selections= alone.stream().filter(m -> !isNumber(m)).map(m -> new Selection(m.index(), ranges.stream().filter(c -> isSame(c.first(), m)).map(c -> new Range(c.first().index(), c.last().index())).distinct().toList()));
    return new Indexes(all.stream().map(Token.Meta::index).filter(i -> i.contains("-")).distinct().toList(), selections.distinct().toList());
  }
  private static boolean isNumber(Token.Meta m){ return m.index().matches("[0-9]+"); }
  private static boolean isSame(Token.Meta a, Token.Meta b){ return a.nonTerminal().equals(b.nonTerminal()) && a.primes() == b.primes(); }
  ///Every index has a value, that is a position and selects an element.
  boolean hold(Env env){ return arePositions(env) && selections.stream().allMatch(s -> env.index(s.index).isPresent() && s.positions(env).anyMatch(i -> i == env.index(s.index).getAsInt())); }
  ///The metavariables that select an element, and are not the length of a sequence.
  Stream<String> selected(){
    var lengths= selections.stream().flatMap(s -> s.ranges.stream()).flatMap(r -> names(r.to)).toList();
    return selections.stream().flatMap(s -> names(s.index)).filter(n -> !lengths.contains(n));
  }
  private static Stream<String> names(String index){ return Stream.of(index.split("[+-]")).filter(n -> !n.matches("[0-9]*")); }
  boolean arePositions(Env env){ return subtractions.stream().allMatch(i -> env.index(i).orElse(0) >= 0); }
}
