package parser;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import message.DesignError;
import message.Err;
import model.Slice;
import model.Token;

///Finds the template that each sequence notation repeats.
public final class Sequences{
  public record Match(int at, int size){}
  record Row(Slice at, String stage, String keyword, List<Token> tokens){}
  public static List<Match> of(List<Token> tokens){
    var res= dots(tokens).stream().map(at -> match(tokens, at)).toList();
    IntStream.range(1, res.size()).filter(i -> res.get(i - 1).at + res.get(i - 1).size >= res.get(i).at - res.get(i).size).findFirst()
      .ifPresent(i -> { throw overlapping(tokens, res.get(i - 1), res.get(i)); });
    return res;
  }
  private static DesignError overlapping(List<Token> tokens, Match a, Match b){
    return Err.overlappingSequences(tokens.get(b.at).at(), tokens.get(b.at - b.size).at(), tokens.get(a.at + a.size).at());
  }
  private static List<Integer> dots(List<Token> tokens){
    return IntStream.range(0, tokens.size()).filter(i -> tokens.get(i) instanceof Token.Seq).boxed().toList();
  }
  private static Match match(List<Token> tokens, int at){
    var from= dots(tokens.subList(0, at)).stream().reduce(-1, (_, b) -> b) + 1;
    var rest= tokens.subList(at + 1, tokens.size());
    var to= at + 1 + dots(rest).stream().findFirst().orElse(rest.size());
    var sizes= IntStream.iterate(Math.min(at - from, to - at - 1), i -> i > 0, i -> i - 1).boxed().toList();
    return sizes.stream().filter(i -> problem(tokens, at, i).isEmpty()).map(i -> new Match(at, i)).findFirst()
      .orElseThrow(() -> Err.noTemplate(tokens, at,
        sizes.stream().filter(i -> IntStream.range(0, i).allMatch(j -> sameShape(tokens.get(at - i + j), tokens.get(at + 1 + j))))
          .findFirst().flatMap(i -> problem(tokens, at, i)).orElse(isSeparator(tokens, at - 1) || isSeparator(tokens, at + 1) ? Err.separatorRule : Err.sequenceRule)));
  }
  private static Optional<String> problem(List<Token> tokens, int at, int size){
    return problem(tokens.subList(at - size, at), tokens.subList(at + 1, at + 1 + size));
  }
  private static boolean isSeparator(List<Token> tokens, int i){
    return i >= 0 && i < tokens.size() && (tokens.get(i).is(",") || tokens.get(i).is(";"));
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
      if (before.tokens.isEmpty()){ throw Err.dotsLine(at, "The line before this \"..\" is another \"..\"."); }
      if (after.tokens.isEmpty()){ throw Err.dotsLine(at, "The line after this \"..\" is another \"..\"."); }
      if (i > 1 && rows.get(i - 2).tokens.isEmpty()){ throw Err.dotsLine(at, "The line before this \"..\" is already the last element of another sequence."); }
      var stage= rows.get(i).stage;
      var sameStage= before.stage.equals(stage) && after.stage.equals(stage);
      if (!sameStage){ throw Err.dotsLine(at, "This \"..\" is in stage \""+stage+"\", but the lines before and after are in stages \""+before.stage+"\" and \""+after.stage+"\"."); }
      if (!before.keyword.equals(after.keyword)){ throw Err.dotsLine(at, "The line before this \"..\" is \""+before.keyword+"\", but the line after is \""+after.keyword+"\"."); }
      if (!dots(before.tokens).isEmpty()){ throw Err.nestedSequence(at); }
      problem(before.tokens, after.tokens).ifPresent(p -> { throw Err.noLineTemplate(at, p); });
    });
  }
}
