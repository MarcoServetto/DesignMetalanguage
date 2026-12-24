package parser;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import message.Err;
import model.Token;

///Finds the template that each sequence notation repeats.
public final class Sequences{
  public record Match(int at, int size){}
  public static List<Match> of(List<Token> tokens){
    var res= dots(tokens).map(at -> match(tokens, at)).toList();
    IntStream.range(1, res.size()).filter(i -> overlap(res.get(i - 1), res.get(i))).findFirst()
      .ifPresent(i -> { throw Err.overlappingSequences(tokens, res.get(i - 1), res.get(i)); });
    return res;
  }
  private static boolean overlap(Match a, Match b){ return a.at + a.size >= b.at - b.size; }
  private static Stream<Integer> dots(List<Token> tokens){
    return IntStream.range(0, tokens.size()).filter(i -> tokens.get(i) instanceof Token.Seq).boxed();
  }
  private static Match match(List<Token> tokens, int at){
    var from= dots(tokens).filter(i -> i < at).reduce(-1, (_, b) -> b) + 1;
    var to= dots(tokens).filter(i -> i > at).findFirst().orElse(tokens.size());
    var max= Math.min(at - from, to - at - 1);
    return IntStream.iterate(max, i -> i > 0, i -> i - 1)
      .filter(i -> problem(tokens.subList(at - i, at), tokens.subList(at + 1, at + 1 + i)).isEmpty())
      .mapToObj(i -> new Match(at, i)).findFirst()
      .orElseThrow(() -> Err.noTemplate(tokens, at, explain(tokens, at, max)));
  }
  private static String explain(List<Token> tokens, int at, int max){
    if (halfSeparator(tokens, at)){ return Err.halfSeparator; }
    return IntStream.iterate(max, i -> i > 0, i -> i - 1)
      .mapToObj(i -> similar(tokens.subList(at - i, at), tokens.subList(at + 1, at + 1 + i)))
      .flatMap(Optional::stream).findFirst().orElse("");
  }
  private static boolean halfSeparator(List<Token> tokens, int at){
    if (at == 0 || at == tokens.size() - 1 || !tokens.get(at).is("..")){ return false; }
    var before= tokens.get(at - 1);
    var after= tokens.get(at + 1);
    return isSeparator(before) ? after.is(before.text()) || after instanceof Token.Meta : isSeparator(after) && before instanceof Token.Meta;
  }
  private static boolean isSeparator(Token t){ return t.is(",") || t.is(";"); }
  private static Optional<String> similar(List<Token> before, List<Token> after){
    var sameShape= IntStream.range(0, before.size()).allMatch(i -> sameShape(before.get(i), after.get(i)));
    return sameShape ? problem(before, after) : Optional.empty();
  }
  static boolean sameShape(Token a, Token b){
    return a instanceof Token.Meta x && b instanceof Token.Meta y ? x.sameButIndex(y) : a.is(b.text());
  }
  static Optional<String> problem(List<Token> before, List<Token> after){
    if (before.size() != after.size()){ return Optional.of(firstDifference(before, after)); }
    var different= IntStream.range(0, before.size()).filter(i -> !before.get(i).is(after.get(i).text())).boxed().toList();
    if (different.isEmpty()){ return Optional.of(Err.nothingChanges(before)); }
    var i= different.getFirst();
    var bad= different.stream().filter(j -> !sameShape(before.get(j), after.get(j))).findFirst();
    if (bad.isPresent()){ return Optional.of(Err.differentTokens(before.get(bad.get()), after.get(bad.get()))); }
    var first= (Token.Meta)before.get(i);
    var last= (Token.Meta)after.get(i);
    if (!first.index().matches("[01]")){ return Optional.of(Err.badStart(first)); }
    if (last.index().isEmpty()){ return Optional.of(Err.noBound(last)); }
    return different.stream().filter(j -> !sameIndexes(before, after, i, j)).findFirst()
      .map(j -> Err.differentIndexes(first, last, before.get(j), after.get(j)));
  }
  private static String firstDifference(List<Token> before, List<Token> after){
    return IntStream.range(0, Math.min(before.size(), after.size())).filter(i -> !sameShape(before.get(i), after.get(i))).boxed().findFirst()
      .map(i -> Err.differentTokens(before.get(i), after.get(i))).orElse(Err.differentLengths);
  }
  private static boolean sameIndexes(List<Token> before, List<Token> after, int i, int j){
    return index(before.get(i)).equals(index(before.get(j))) && index(after.get(i)).equals(index(after.get(j)));
  }
  private static String index(Token t){ return ((Token.Meta)t).index(); }
}
