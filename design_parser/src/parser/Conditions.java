package parser;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import message.Err;
import message.Slice;
import model.Cond;
import model.Token;

final class Conditions{
  static Cond premise(List<Token> ts, Slice at){
    if (ts.isEmpty()){ throw Err.emptyText(at); }
    if (ts.getFirst().is("forall")){ return forall(ts, at); }
    var ors= IntStream.range(0, ts.size()).filter(i -> isOr(ts.get(i)) && !Brackets.inGroup(ts, i)).boxed().toList();
    if (ors.isEmpty()){ return condition(ts, at); }
    var res= new ArrayList<Cond>();
    var from= 0;
    for (int or : ors){ res.add(alternative(ts, from, or, or)); from = or + 1; }
    res.add(alternative(ts, from, ts.size(), from - 1));
    return new Cond.Or(List.copyOf(res), ors.stream().map(ts::get).toList());
  }
  private static boolean isOr(Token t){ return t.is("or") || t.is("or..or"); }
  private static Cond alternative(List<Token> ts, int from, int to, int or){
    if (from == to){ throw Err.missingAlternative(ts.get(or)); }
    return condition(ts.subList(from, to), ts.get(or).at());
  }
  private static Cond forall(List<Token> ts, Slice at){
    if (ts.size() < 2 || !(ts.get(1) instanceof Token.Meta element)){ throw Err.badForall(ts, 1, "a metavariable"); }
    if (ts.size() < 3 || !ts.get(2).is("∈")){ throw Err.badForall(ts, 2, "\"∈\""); }
    var comma= IntStream.range(3, ts.size()).filter(i -> ts.get(i).is(",") && !Brackets.inGroup(ts, i)).findFirst()
      .orElseThrow(() -> Err.badForall(ts, ts.size(), "a comma outside brackets"));
    if (comma == 3){ throw Err.badForall(ts, 3, "a set"); }
    if (comma == ts.size() - 1){ throw Err.badForall(ts, ts.size(), "a condition"); }
    return new Cond.Forall(element, text(ts.subList(3, comma), at), premise(ts.subList(comma + 1, ts.size()), at));
  }
  static Cond condition(List<Token> ts, Slice at){
    if (ts.isEmpty()){ throw Err.emptyText(at); }
    var isNot= ts.getFirst().is("not");
    if (isNot && (ts.size() < 3 || !ts.get(1).is("(") || !ts.getLast().is(")"))){ throw Err.badNot(ts); }
    if (isNot){ return new Cond.Not(text(ts.subList(2, ts.size() - 1), ts.get(1).at())); }
    var i= IntStream.range(0, ts.size()).filter(j -> isEquality(ts.get(j)) && !Brackets.inGroup(ts, j)).findFirst().orElse(-1);
    if (i == -1){ return text(ts, at); }
    if (i == 0 || i == ts.size() - 1){ throw Err.missingSide(ts.get(i)); }
    var left= text(ts.subList(0, i), at);
    var right= text(ts.subList(i + 1, ts.size()), at);
    return ts.get(i).is("=") ? new Cond.Same(left, right) : new Cond.Different(left, right);
  }
  private static boolean isEquality(Token t){ return t.is("=") || t.is("≠"); }
  static Cond.Text text(List<Token> ts, Slice at){
    if (ts.isEmpty()){ throw Err.emptyText(at); }
    ts.stream().filter(t -> t instanceof Token.Reserved || t.is("or..or")).findFirst().ifPresent(t -> { throw Err.reservedInText(t); });
    return new Cond.Text(ts);
  }
}
