package parser;

import java.util.List;
import java.util.stream.IntStream;

import message.Err;
import model.Cond;
import model.Table;
import model.Token;

public final class Conditions{
  public static Cond premise(List<Token> ts){
    if (ts.getFirst().is("forall")){ return forall(ts); }
    var parts= Brackets.split(ts, Conditions::isOr);
    if (parts.size() == 1){ return condition(ts); }
    var ors= ts.stream().filter(Conditions::isOr).toList();
    if (parts.contains(List.<Token>of())){ throw Err.missingAlternative(ors.get(Math.max(0, parts.indexOf(List.<Token>of()) - 1))); }
    return new Cond.Or(parts.stream().map(Conditions::condition).toList(), ors);
  }
  private static boolean isOr(Token t){ return t.is("or") || t.is("or..or"); }
  private static boolean isComparison(Token t){ return t.is("=") || t.is("≠"); }
  private static Cond forall(List<Token> ts){
    if (ts.size() < 2 || !(ts.get(1) instanceof Token.Meta element)){ throw Err.badForall(ts, 1, "a metavariable"); }
    if (ts.size() < 3 || !ts.get(2).is("∈")){ throw Err.badForall(ts, 2, "\"∈\""); }
    var comma= IntStream.range(3, ts.size()).filter(i -> ts.get(i).is(",") && Brackets.unmatched(ts.subList(3, i)).isEmpty()).findFirst()
      .orElseThrow(() -> Err.badForall(ts, ts.size(), "a comma outside brackets"));
    if (comma == 3){ throw Err.badForall(ts, 3, "a set"); }
    if (comma == ts.size() - 1){ throw Err.badForall(ts, ts.size(), "a condition"); }
    return new Cond.Forall(element, text(ts.subList(3, comma)), premise(ts.subList(comma + 1, ts.size())));
  }
  static Cond condition(List<Token> ts){
    if (ts.getFirst().is("not")){
      if (ts.size() < 4 || !ts.get(1).is("(") || !ts.getLast().is(")")){ throw Err.badNot(ts); }
      var inner= ts.subList(2, ts.size() - 1);
      return inner.stream().anyMatch(t -> t.is("=")) && comparison(inner) instanceof Cond.Same s ? new Cond.NotSame(s.left(), s.right()) : new Cond.Not(text(inner));
    }
    return comparison(ts);
  }
  private static Cond comparison(List<Token> ts){
    var sides= Brackets.split(ts, Conditions::isComparison);
    var signs= ts.stream().filter(Conditions::isComparison).toList();
    if (signs.isEmpty()){ return text(ts); }
    var sign= signs.getFirst();
    if (signs.size() > 1){ throw Err.secondComparison(signs.get(1)); }
    if (sides.contains(List.<Token>of())){ throw Err.missingSide(sign); }
    var left= text(sides.getFirst());
    var right= text(sides.getLast());
    return sign.is("=") ? new Cond.Same(left, right) : new Cond.Different(left, right);
  }
  static Cond.Text text(List<Token> ts){
    ts.stream().filter(t -> t instanceof Token.Reserved || t instanceof Token.Seq s && Table.reserved.contains(s.separator())).findFirst().ifPresent(t -> { throw Err.reservedInText(t); });
    return new Cond.Text(ts);
  }
  static List<Token> checkedText(List<Token> ts){
    text(ts);
    Sequences.check(ts);
    return ts;
  }
}
