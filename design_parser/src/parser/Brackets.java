package parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import model.Token;

final class Brackets{
  private static final String open= "([{";
  private static final String close= ")]}";
  record Unmatched(Token bracket, Optional<Token> opener){}
  static boolean isOpen(Token t){ return t.text().length() == 1 && open.contains(t.text()); }
  static boolean isClose(Token t){ return t.text().length() == 1 && close.contains(t.text()); }
  static boolean closes(Token opener, Token closer){ return open.indexOf(opener.text()) == close.indexOf(closer.text()); }
  static Optional<Unmatched> unmatched(List<Token> ts){
    var stack= new ArrayList<Token>();
    for (var t : ts){
      if (isOpen(t)){ stack.add(t); }
      if (!isClose(t)){ continue; }
      var good= !stack.isEmpty() && closes(stack.getLast(), t);
      if (!good){ return Optional.of(new Unmatched(t, stack.isEmpty() ? Optional.empty() : Optional.of(stack.getLast()))); }
      stack.removeLast();
    }
    return stack.isEmpty() ? Optional.empty() : Optional.of(new Unmatched(stack.getLast(), Optional.empty()));
  }
  static boolean inGroup(List<Token> ts, int i){
    var before= unclosed(ts.subList(0, i));
    return before.stream().anyMatch(b -> IntStream.range(i + 1, ts.size())
      .anyMatch(j -> isClose(ts.get(j)) && closes(b, ts.get(j)) && unmatched(ts.subList(i + 1, j)).isEmpty()));
  }
  private static List<Token> unclosed(List<Token> ts){
    var stack= new ArrayList<Token>();
    for (var t : ts){
      if (isOpen(t)){ stack.add(t); }
      if (isClose(t) && !stack.isEmpty() && closes(stack.getLast(), t)){ stack.removeLast(); }
    }
    return stack;
  }
}
