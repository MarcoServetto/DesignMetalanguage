package forms;

import static message.Message.disp;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import message.Code;
import message.DesignError;
import model.Kind;
import model.Slice;
import model.Token;

final class FormErr{
  record Fits(Fit sure, Fit maybe){}
  ///The number k is the length of the longest start of the form that is the form of a start of the text.
  private record Near(Shape shape, int k, int i){}
  static DesignError ambiguous(List<Token> ts, Text text, Shape shape, Ways ways){
    var shared= ways.sets().stream().reduce((a, b) -> a.stream().filter(b::contains).collect(Collectors.toSet())).get();
    var options= ways.sets().stream().map(w -> "- replacing "+w.stream().filter(r -> !shared.contains(r)).sorted(Comparator.comparing(Ways.Replaced::from).thenComparing(Ways.Replaced::to)).map(r -> part(ts, text, r)).collect(Collectors.joining(" and "))).sorted();
    var size= ways.sets().size() < Ways.most ? ""+ways.sets().size() : "at least "+Ways.most;
    return new DesignError(Code.AmbiguousReplacement, whole(ts), "This text has the form of the "+shape.where()+" in "+size+" different ways:\n"+options.collect(Collectors.joining("\n"))
      +"\nWrite the replacement explicitly: use a new metavariable in this text, and define it with a premise containing \"≡\".");
  }
  private static String part(List<Token> ts, Text text, Ways.Replaced r){
    var part= text.source(ts, r.from(), r.to());
    var isUnique= whole(ts).text().indexOf(part) == whole(ts).text().lastIndexOf(part);
    return disp(part)+(isUnique || r.from() == 0 ? "" : " after "+disp(text.source(ts, 0, r.from())));
  }
  static DesignError noForm(List<Token> ts, Text text, List<Shape> shapes, Fits fits){
    var what= noForm(shapes);
    if (isOwn(shapes)){ return noForm(ts, text, what+".\n", near(shapes.getFirst(), fits, text)); }
    return closest(text, shapes, fits).map(n -> noForm(ts, text, what+".\nThe closest is the "+n.shape.where()+".\n", n)).orElseGet(() -> new DesignError(Code.NoForm, whole(ts), what+"."));
  }
  private static DesignError noForm(List<Token> ts, Text text, String what, Near n){ return new DesignError(Code.NoForm, at(ts, text, n), whole(ts), what+why(ts, text, n)); }
  private static Optional<Near> closest(Text text, List<Shape> shapes, Fits fits){
    var close= shapes.stream().filter(s -> words(s).anyMatch(w -> text.items().contains(w) && !common.contains(w.text()))).toList();
    var most= close.stream().mapToLong(s -> similar(s, text)).max().orElse(0);
    return close.stream().filter(s -> similar(s, text) == most).map(s -> near(s, fits, text)).max(Comparator.comparing(Near::i));
  }
  static DesignError neverSet(List<Token> ts){
    return new DesignError(Code.NoForm, whole(ts), "This text can not be a \"Set\".\nA \"forall\" lists the elements of a set, as in \"forall X ∈ {X1 ,.., Xn}, condition\".");
  }
  static DesignError neverSame(List<Token> left, List<Token> right, String result){
    return new DesignError(Code.NeverEqual, whole(left).upTo(whole(right)), "This condition is always "+result+".\nNo text can be both "+disp(whole(left).text())+" and "+disp(whole(right).text())+".");
  }
  static DesignError neverEqual(List<Token> left, List<Token> right, List<Shape> shapes, Fits fits){
    return new DesignError(Code.NeverEqual, whole(left).upTo(whole(right)), "This equality never holds.\nNo text can be both "+disp(whole(left).text())+" and "+disp(whole(right).text())
      +", and no \"Signature:\" containing \"≝\" can make them equal."+(isDefined(shapes, fits) ? Optional.<Near>empty() : closest(Text.withTwo(left), shapes, fits)).map(n -> "\nThe closest is the "+n.shape.where()+".\n"+why(left, Text.withTwo(left), n)).orElse(""));
  }
  private static boolean isDefined(List<Shape> shapes, Fits fits){ return shapes.stream().anyMatch(s -> fits.maybe.has(s.form())); }
  static DesignError otherForm(List<Token> ts, List<Shape> shapes, Shape other){
    var isPremise= shapes.stream().allMatch(s -> s.block().kind() == Kind.Signature);
    var why= isOwn(shapes) ? "A \"Notation:\" defines the last \"Signature:\" before it." : isPremise ? "A premise must have the form of a \"Signature\"." : "The text of an \"action\" must have the form of a \"Todo\" or of the head of a \"Define\".";
    return new DesignError(Code.NoForm, whole(ts), noForm(shapes)+".\nIt has the form of the "+other.where()+".\n"+why);
  }
  ///The conclusion of a Notation has the form of the only Signature that it can define.
  private static boolean isOwn(List<Shape> shapes){ return shapes.size() == 1 && shapes.getFirst().block().kind() == Kind.Signature; }
  private static String noForm(List<Shape> shapes){
    if (isOwn(shapes)){ return "This text does not have the form of its "+shapes.getFirst().where(); }
    var kinds= shapes.stream().map(s -> s.block().kind()).distinct().sorted().map(k -> disp(k.keyword)).toList();
    return "This text does not have the form of any "+(kinds.size() == 1 ? "" : String.join(", ", kinds.subList(0, kinds.size() - 1))+" or ")+kinds.getLast();
  }
  private static final Set<String> common= Set.of("holds", "returns", "throws", "≝", "≡", "done");
  private static Stream<Item.Lit> words(Shape s){ return s.form().stream().filter(i -> i instanceof Item.Lit l && !"()[]{},".contains(l.text())).map(Item.Lit.class::cast); }
  ///Characters of the form that are in the text, minus the ones that are not.
  static long similar(Shape s, Text text){ return words(s).mapToInt(w -> text.items().contains(w) ? 1 : -1).sum(); }
  private static Near near(Shape s, Fits fits, Text text){
    var k= IntStream.iterate(s.form().size(), n -> n - 1).filter(n -> n == 0 || end(s, n, fits.maybe(), text) >= 0).findFirst().getAsInt();
    var i= end(s, k, fits.sure(), text);
    return new Near(s, k, i >= 0 ? i : end(s, k, fits.maybe(), text));
  }
  private static int end(Shape s, int k, Fit fit, Text text){
    return IntStream.iterate(text.items().size(), i -> i >= 0, i -> i - 1).filter(i -> !fit.match(s.form().subList(0, k), 0, 0, i).isNone()).findFirst().orElse(-1);
  }
  private static Slice at(List<Token> ts, Text text, Near n){
    if (n.i == text.items().size()){ return ts.getLast().at().sub(ts.getLast().at().size()); }
    var to= n.k < n.shape.form().size() && !(n.shape.form().get(n.k) instanceof Item.Lit) ? partEnd(text, n) : n.i + 1;
    return ts.get(text.at().get(n.i)).at().upTo(ts.get(text.at().get(to - 1)).at());
  }
  private static String why(List<Token> ts, Text text, Near n){
    var before= n.i == 0 ? "At the start" : "After "+disp(text.source(ts, 0, n.i));
    var found= n.i == text.items().size() ? "the text ends" : "there is "+disp(at(ts, text, n).text());
    if (n.k == n.shape.form().size()){ return before+" the text should end, but "+found+"."; }
    var expected= switch(n.shape.form().get(n.k)){
      case Item.Lit l -> disp(l.text());
      case Item.Form f -> "a text of form "+disp(f.nonTerminal());
      case Item.Repeat r -> "a sequence with elements of form "+disp(Text.show(r.element()));
    };
    return before+" that form needs "+expected+", but "+found+"."+(n.shape.form().get(n.k) instanceof Item.Form f ? n.shape.language().alternatives(f.nonTerminal()) : "");
  }
  ///The end of the balanced part that starts at the item n.i.
  private static int partEnd(Text text, Near n){
    var next= n.k + 1 < n.shape.form().size() ? n.shape.form().get(n.k + 1) : new Item.Lit(")");
    var depth= 0;
    for (int i= n.i; i < text.items().size(); i += 1){
      var isEnd= text.items().get(i).equals(next) || text.items().get(i) instanceof Item.Lit l && ",)]}".contains(l.text());
      if (depth == 0 && isEnd){ return Math.max(i, n.i + 1); }
      depth += Reach.depth(text.items().get(i));
    }
    return text.items().size();
  }
  private static Slice whole(List<Token> ts){ return ts.getFirst().at().upTo(ts.getLast().at()); }
}
