package parser;

import java.util.List;

import message.Err;
import model.Cond;
import model.Table;
import model.Token;

final class Conditions{
  static Cond premise(List<Token> ts){
    if (ts.getFirst().is("forall")){ return forall(ts); }
    Brackets.checkSeparators(ts);
    var parts= Brackets.split(ts, Conditions::isOr);
    if (parts.size() == 1){ return condition(ts); }
    var ors= ts.stream().filter(Conditions::isOr).toList();
    if (parts.contains(List.<Token>of())){ throw Err.missingAlternative(ors.get(Math.max(0, parts.indexOf(List.<Token>of()) - 1))); }
    return new Cond.Or(parts.stream().map(Conditions::condition).toList(), ors);
  }
  private static boolean isOr(Token t){ return t.is("or") || t.is("or..or"); }
  private static Cond forall(List<Token> ts){
    if (ts.size() < 2 || !(ts.get(1) instanceof Token.Meta element)){ throw Err.badForall(ts, 1, "a metavariable"); }
    if (ts.size() < 3 || !ts.get(2).is("∈")){ throw Err.badForall(ts, 2, "\"∈\""); }
    var commas= Brackets.outside(ts, t -> t.is(","));
    if (commas.isEmpty()){ throw Err.badForall(ts, ts.size(), "a comma outside brackets"); }
    int comma= commas.getFirst();
    if (comma == 3){ throw Err.badForall(ts, 3, "a set"); }
    if (comma == ts.size() - 1){ throw Err.badForall(ts, ts.size(), "a condition"); }
    return new Cond.Forall(element, text(ts.subList(3, comma)), premise(ts.subList(comma + 1, ts.size())));
  }
  static Cond condition(List<Token> ts){
    if (ts.getFirst().is("not")){
      var inBrackets= ts.size() > 3 && ts.get(1).is("(") && ts.getLast().is(")");
      if (!inBrackets || Brackets.end(ts, 1) < ts.size() - 1 && Brackets.end(ts, 1) != -1){ throw Err.badNot(ts); }
      return new Cond.Not(text(ts.subList(2, ts.size() - 1)));
    }
    var sides= Brackets.split(ts, t -> t.is("=") || t.is("≠"));
    if (sides.size() == 1){ return text(ts); }
    var sign= ts.get(sides.getFirst().size());
    if (sides.size() > 2){ throw Err.secondComparison(ts.get(sides.get(0).size() + 1 + sides.get(1).size())); }
    if (sides.contains(List.<Token>of())){ throw Err.missingSide(sign); }
    var left= text(sides.getFirst());
    var right= text(sides.getLast());
    return sign.is("=") ? new Cond.Same(left, right) : new Cond.Different(left, right);
  }
  static Cond.Text text(List<Token> ts){
    for (var t : ts){
      var text= t instanceof Token.Seq s ? s.separator() : t.text();
      if (Table.reserved.contains(text)){ throw Err.reservedInText(t, text); }
    }
    return new Cond.Text(ts);
  }
  static List<Token> checkedText(List<Token> ts){
    text(ts);
    Sequences.of(ts);
    return ts;
  }
}
