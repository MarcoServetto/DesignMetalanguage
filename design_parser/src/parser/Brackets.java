package parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import message.Err;
import model.Table;
import model.Token;

public final class Brackets{
  public record Unmatched(Token bracket, Optional<Token> opener){}
  private static boolean closes(Token opener, Token t){ return t.is(Table.brackets.get(opener.text())); }
  ///The first position of a character that is outside of all the brackets, with some text on both sides.
  public static OptionalInt outside(List<Token> ts, String character){
    return IntStream.range(1, ts.size() - 1).filter(i -> ts.get(i).is(character) && unmatched(ts.subList(0, i)).isEmpty()).findFirst();
  }
  ///The position of the "returns" or the "throws" of an operation, or the end of the text.
  public static int outcome(List<Token> ts){ return Stream.of("returns", "throws").mapToInt(o -> outside(ts, o).orElse(ts.size())).min().getAsInt(); }
  public static Optional<Unmatched> unmatched(List<Token> ts){
    var stack= new ArrayList<Token>();
    for (var t : ts){
      if (Table.brackets.containsKey(t.text())){ stack.add(t); }
      if (!Table.brackets.containsValue(t.text())){ continue; }
      if (stack.isEmpty()){ return Optional.of(new Unmatched(t, Optional.empty())); }
      var opener= stack.removeLast();
      if (!closes(opener, t)){ return Optional.of(new Unmatched(t, Optional.of(opener))); }
    }
    return stack.isEmpty() ? Optional.empty() : Optional.of(new Unmatched(stack.getLast(), Optional.empty()));
  }
  ///The end of the balanced group opened at i, or -1.
  static int end(List<Token> ts, int i){
    return IntStream.range(i + 1, ts.size()).filter(j -> closes(ts.get(i), ts.get(j)) && unmatched(ts.subList(i + 1, j)).isEmpty()).findFirst().orElse(-1);
  }
  private static boolean isSeparator(Token t){ return t.is("|") || t.is("or") || t.is("or..or") || t.is("=") || t.is("≠"); }
  ///The first separator inside the brackets of a balanced line.
  static Optional<Token> enclosed(List<Token> ts){
    if (unmatched(ts).isPresent()){ return Optional.empty(); }
    return IntStream.range(0, ts.size()).filter(i -> isSeparator(ts.get(i)) && unmatched(ts.subList(0, i)).isPresent()).mapToObj(ts::get).findFirst();
  }
  static List<List<Token>> split(List<Token> ts, Predicate<Token> separator){
    var res= new ArrayList<List<Token>>();
    var from= 0;
    for (int i= 0; i < ts.size(); i += 1){
      if (!separator.test(ts.get(i))){ continue; }
      res.add(ts.subList(from, i));
      from = i + 1;
    }
    res.add(ts.subList(from, ts.size()));
    return List.copyOf(res);
  }
}
