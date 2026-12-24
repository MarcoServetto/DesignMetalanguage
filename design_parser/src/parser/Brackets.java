package parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import message.Err;
import model.Token;

final class Brackets{
  private static final String open= "([{";
  private static final String close= ")]}";
  record Unmatched(Token bracket, Optional<Token> opener){}
  private static boolean isOpen(Token t){ return t.text().length() == 1 && open.contains(t.text()); }
  private static boolean isClose(Token t){ return t.text().length() == 1 && close.contains(t.text()); }
  private static boolean closes(Token opener, Token t){ return isClose(t) && open.indexOf(opener.text()) == close.indexOf(t.text()); }
  static Optional<Unmatched> unmatched(List<Token> ts){
    var stack= new ArrayList<Token>();
    for (var t : ts){
      if (isOpen(t)){ stack.add(t); }
      if (!isClose(t)){ continue; }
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
  ///The positions outside every balanced group.
  static List<Integer> outside(List<Token> ts, Predicate<Token> p){
    return IntStream.range(0, ts.size()).filter(i -> p.test(ts.get(i)) && IntStream.range(0, i).noneMatch(j -> isOpen(ts.get(j)) && end(ts, j) > i)).boxed().toList();
  }
  static boolean isSeparator(Token t){ return t.is("|") || t.is("or") || t.is("or..or") || t.is("=") || t.is("≠"); }
  ///The separators split a line at any depth, but every text between them is balanced or a single token.
  static void checkSeparators(List<Token> ts){
    var outside= outside(ts, Brackets::isSeparator);
    var inside= IntStream.range(0, ts.size()).filter(i -> isSeparator(ts.get(i)) && !outside.contains(i)).findFirst();
    var broken= split(ts, Brackets::isSeparator).stream().anyMatch(t -> t.size() > 1 && unmatched(t).isPresent());
    if (broken && inside.isPresent()){ throw Err.insideBrackets(ts.get(inside.getAsInt())); }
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
