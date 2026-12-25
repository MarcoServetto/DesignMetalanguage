package parser;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import message.Err;
import model.Slice;
import model.Token;

///Finds the template that each sequence notation repeats.
public final class Sequences{
  record Row(Slice at, String stage, String keyword, List<Token> tokens){}
  static void check(List<Token> tokens){
    var at= IntStream.range(0, tokens.size()).filter(i -> isDots(tokens.get(i))).boxed().toList();
    var sizes= at.stream().map(i -> size(tokens, i)).toList();
    for (int i= 1; i < at.size(); i += 1){
      var last= at.get(i - 1) + sizes.get(i - 1);
      var first= at.get(i) - sizes.get(i);
      if (last >= first){ throw Err.overlappingSequences(tokens.get(at.get(i)).at(), tokens.get(first).at(), tokens.get(last).at()); }
    }
  }
  ///A metavariable of the first element of a sequence, and the same one of the last element.
  public record Change(Token.Meta first, Token.Meta last){}
  ///The changes of all the sequences. A line ".." has no tokens.
  public static List<Change> changes(List<List<Token>> rows){
    var inLines= rows.stream().flatMap(ts -> IntStream.range(0, ts.size()).filter(i -> isDots(ts.get(i))).boxed().flatMap(i -> changes(ts.subList(i - size(ts, i), i), ts.subList(i + 1, ts.size()))));
    return Stream.concat(inLines, IntStream.range(1, rows.size() - 1).filter(i -> rows.get(i).isEmpty()).boxed().flatMap(i -> changes(rows.get(i - 1), rows.get(i + 1)))).toList();
  }
  private static Stream<Change> changes(List<Token> before, List<Token> after){
    return IntStream.range(0, before.size()).filter(i -> !before.get(i).is(after.get(i).text())).mapToObj(i -> new Change((Token.Meta)before.get(i), (Token.Meta)after.get(i)));
  }
  private static boolean isDots(Token t){ return t instanceof Token.Seq; }
  ///The number of tokens that the sequence notation at repeats.
  public static int size(List<Token> tokens, int at){
    var sameShape= IntStream.iterate(Math.min(at, tokens.size() - at - 1), i -> i > 0, i -> i - 1).filter(i -> sameShape(tokens, at, i)).boxed().toList();
    if (sameShape.isEmpty()){
      var separator= tokens.subList(Math.max(0, at - 1), Math.min(tokens.size(), at + 2)).stream().anyMatch(t -> t.is(",") || t.is(";"));
      throw Err.noTemplate(tokens, at, separator ? Err.separatorRule : Err.sequenceRule);
    }
    return sameShape.stream().filter(i -> problem(tokens, at, i).isEmpty()).findFirst()
      .orElseThrow(() -> Err.noTemplate(tokens, at, problem(tokens, at, sameShape.getFirst()).get()));
  }
  private static boolean sameShape(List<Token> tokens, int at, int size){
    return IntStream.range(at - size, at).allMatch(i -> !isDots(tokens.get(i)) && sameShape(tokens.get(i), tokens.get(i + size + 1)));
  }
  private static Optional<String> problem(List<Token> tokens, int at, int size){
    return problem(tokens.subList(at - size, at), tokens.subList(at + 1, at + 1 + size));
  }
  private static boolean sameShape(Token a, Token b){
    return a instanceof Token.Meta x && b instanceof Token.Meta y ? x.nonTerminal().equals(y.nonTerminal()) && x.primes() == y.primes() : a.is(b.text());
  }
  private static Optional<String> problem(List<Token> before, List<Token> after){
    var common= IntStream.range(0, Math.min(before.size(), after.size())).boxed().toList();
    var bad= common.stream().filter(i -> !sameShape(before.get(i), after.get(i))).findFirst();
    if (bad.isPresent()){ return Optional.of(Err.differentTokens(before.get(bad.get()), after.get(bad.get()))); }
    if (before.size() != after.size()){ return Optional.of(Err.sequenceRule); }
    var different= common.stream().filter(i -> !before.get(i).is(after.get(i).text())).toList();
    if (different.isEmpty()){ return Optional.of(Err.nothingChanges(before)); }
    var first= (Token.Meta)before.get(different.getFirst());
    var last= (Token.Meta)after.get(different.getFirst());
    if (!first.index().matches("[01]")){ return Optional.of(Err.badStart(first)); }
    if (last.index().isEmpty()){ return Optional.of(Err.noBound(last)); }
    return different.stream().filter(i -> !hasIndex(before.get(i), first) || !hasIndex(after.get(i), last)).findFirst()
      .map(i -> Err.differentIndexes(first, last, before.get(i), after.get(i)));
  }
  private static boolean hasIndex(Token t, Token.Meta other){ return ((Token.Meta)t).index().equals(other.index()); }
  ///A line ".." has no tokens, and repeats the line before up to the line after.
  static void lines(List<Row> rows){
    IntStream.range(0, rows.size()).filter(i -> rows.get(i).tokens.isEmpty()).forEach(i -> {
      var at= rows.get(i).at;
      if (i == 0){ throw Err.dotsLine(at, "No line of the section comes before this \"..\"."); }
      if (i == rows.size() - 1){ throw Err.dotsLine(at, "No line of the section comes after this \"..\"."); }
      var before= rows.get(i - 1);
      var after= rows.get(i + 1);
      if (after.tokens.isEmpty()){ throw Err.dotsLine(at, "The line after this \"..\" is another \"..\"."); }
      if (i > 1 && rows.get(i - 2).tokens.isEmpty()){ throw Err.dotsLine(at, "The line before this \"..\" is already the last element of another sequence."); }
      var stage= rows.get(i).stage;
      var sameStage= before.stage.equals(stage) && after.stage.equals(stage);
      if (!sameStage){ throw Err.dotsLine(at, "This \"..\" is in stage \""+stage+"\", but the lines before and after are in stages \""+before.stage+"\" and \""+after.stage+"\"."); }
      if (!before.keyword.equals(after.keyword)){ throw Err.dotsLine(at, "The line before this \"..\" is \""+before.keyword+"\", but the line after is \""+after.keyword+"\"."); }
      problem(before.tokens, after.tokens).ifPresent(p -> { throw Err.noLineTemplate(at, p); });
    });
  }
}
