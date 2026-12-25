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
import model.Section.Constraint;
import model.Slice;
import model.Table;
import model.Token;

final class FormErr{
  ///The longest start of the form that is the form of a start of the text ends before the item i, and leaves the rest of the form.
  private record Near(Shape shape, List<Item> rest, int i){}
  static DesignError ambiguous(Text text, Shape shape, Ways ways){
    var shared= ways.sets().stream().reduce((a, b) -> a.stream().filter(b::contains).collect(Collectors.toSet())).get();
    var options= ways.sets().stream().map(w -> "- replacing "+w.stream().filter(r -> !shared.contains(r)).sorted(Comparator.comparing(Ways.Replaced::from).thenComparing(Ways.Replaced::to)).map(r -> replaced(text, r)).collect(Collectors.joining(" and "))).sorted();
    var size= (ways.sets().size() < Ways.most ? "" : "at least ")+ways.sets().size();
    return new DesignError(Code.AmbiguousReplacement, whole(text.tokens()), "This text has the form of the "+shape.where()+" in "+size+" different ways:\n"+options.collect(Collectors.joining("\n"))
      +"\nWrite the replacement explicitly: use a new metavariable in this text, and define it with a line containing \"≡\".");
  }
  private static String replaced(Text text, Ways.Replaced r){
    var part= part(text, r.from(), r.to()).text();
    var all= whole(text.tokens()).text();
    var isUnique= all.indexOf(part) == all.lastIndexOf(part);
    return disp(part)+(isUnique || r.from() == 0 ? "" : " after "+disp(part(text, 0, r.from()).text()));
  }
  static DesignError noForm(Text text, List<Shape> shapes){
    var what= noForm(shapes);
    if (isOwn(shapes)){ return noForm(text, what+".\n", near(text, shapes.getFirst())); }
    return closest(text, shapes).map(n -> noForm(text, what+".\nThe closest is the "+n.shape.where()+".\n", n)).orElseGet(() -> new DesignError(Code.NoForm, whole(text.tokens()), what+"."));
  }
  private static DesignError noForm(Text text, String what, Near n){ return new DesignError(Code.NoForm, at(text, n), whole(text.tokens()), what+why(text, n)); }
  private static Optional<Near> closest(Text text, List<Shape> shapes){
    if (shapes.stream().anyMatch(s -> text.maybe().has(s.form()))){ return Optional.empty(); }
    return shapes.stream().filter(s -> words(s).anyMatch(w -> has(text, w) && !common.contains(w))).map(s -> near(text, s)).max(Comparator.<Near>comparingInt(n -> similar(n.shape, text)).thenComparing(Near::i));
  }
  static DesignError neverSet(List<Token> ts){
    return new DesignError(Code.NoForm, whole(ts), "This text can not be a \"Set\".\nA \"forall\" lists the elements of a set, as in \"forall X ∈ {X1 ,.., Xn}, condition\".");
  }
  static DesignError neverSame(List<Token> left, List<Token> right, String result){ return never(left, right, "This condition is always "+result, "."); }
  static DesignError neverEqual(List<Token> left, List<Token> right, Text text, List<Shape> shapes){
    var closest= closest(text, shapes).map(n -> "\nThe closest is the "+n.shape.where()+".\n"+why(text, n)).orElse("");
    return never(left, right, "This equality never holds", ", and no \"Signature:\" containing \"≝\" can make them equal."+closest);
  }
  private static DesignError never(List<Token> left, List<Token> right, String what, String why){
    return new DesignError(Code.NeverEqual, whole(left).upTo(whole(right)), what+".\nNo text can be both "+disp(whole(left).text())+" and "+disp(whole(right).text())+why);
  }
  static DesignError otherForm(Text text, List<Shape> shapes, Shape other){
    var isPremise= shapes.stream().allMatch(s -> s.block().kind() == Kind.Signature);
    var why= isOwn(shapes) ? "A \"Notation:\" defines the last \"Signature:\" before it." : isPremise ? "A premise must have the form of a \"Signature\"." : "The text of an \"action\" must have the form of a \"Todo\" or of the head of a \"Define\".";
    return new DesignError(Code.NoForm, whole(text.tokens()), noForm(shapes)+".\nIt has the form of the "+other.where()+".\n"+why);
  }
  static DesignError circular(List<Token> ts, Shape shape, Constraint c){
    var production= disp(whole(c.production()).text());
    return new DesignError(Code.Circular, whole(ts), "This condition is circular.\nIt has the form of the "+shape.where()+" only when "+production+" has the form "+disp(c.nonTerminal())+", but this line decides when that text has the form "+disp(c.nonTerminal())+".\nWrite a \"Signature\" about the parts of "+production+", or about any \"Symbol\".");
  }
  ///The conclusion of a Notation has the form of the only Signature that it can define.
  private static boolean isOwn(List<Shape> shapes){ return shapes.size() == 1 && shapes.getFirst().block().kind() == Kind.Signature; }
  private static String noForm(List<Shape> shapes){
    if (isOwn(shapes)){ return "This text does not have the form of its "+shapes.getFirst().where(); }
    var kinds= shapes.stream().map(s -> s.block().kind()).distinct().sorted().map(k -> disp(k.keyword)).toList();
    return "This text does not have the form of any "+(kinds.size() == 1 ? "" : String.join(", ", kinds.subList(0, kinds.size() - 1))+" or ")+kinds.getLast();
  }
  private static final Set<String> common= Set.of("holds", "returns", "throws", "≝", "≡", "done");
  private static Stream<String> words(Shape s){ return s.form().stream().flatMap(i -> i instanceof Item.Lit l && !"()[]{},".contains(l.text()) ? Stream.of(l.text()) : Stream.of()); }
  private static boolean has(Text text, String word){ return text.tokens().stream().anyMatch(t -> t.is(word)); }
  ///Characters of the form that are in the text, minus the ones that are not.
  static int similar(Shape s, Text text){ return words(s).mapToInt(w -> has(text, w) ? 1 : -1).sum(); }
  private static Near near(Text text, Shape s){
    var all= IntStream.iterate(s.form().size(), n -> n - 1).filter(n -> ends(text, text.maybe(), s.form().subList(0, n)).findFirst().isPresent()).findFirst().getAsInt();
    var fit= Stream.of(text.sure(), text.maybe()).filter(f -> ends(text, f, s.form().subList(0, all)).findFirst().isPresent()).findFirst().get();
    var i= ends(text, fit, s.form().subList(0, all)).findFirst().get();
    var k= IntStream.rangeClosed(0, all).filter(n -> IntStream.range(n, all).allMatch(j -> s.form().get(j) instanceof Item.Form) && ends(text, fit, s.form().subList(0, n)).anyMatch(e -> e.equals(i))).findFirst().getAsInt();
    return new Near(s, s.form().subList(k, s.form().size()), i);
  }
  private static Stream<Integer> ends(Text text, Fit fit, List<Item> start){
    return IntStream.iterate(text.tokens().size(), i -> i >= 0, i -> i - 1).filter(i -> !fit.ways(start, 0, i).isNone()).boxed();
  }
  private static Slice at(Text text, Near n){
    var ts= text.tokens();
    if (n.i == ts.size()){ return ts.getLast().at().sub(ts.getLast().at().size()); }
    return part(text, n.i, n.rest.isEmpty() || n.rest.getFirst() instanceof Item.Lit ? n.i + 1 : partEnd(ts, n));
  }
  private static String why(Text text, Near n){
    var before= n.i == 0 ? "At the start" : "After "+disp(part(text, 0, n.i).text());
    var found= n.i == text.tokens().size() ? "the text ends." : "there is "+disp(at(text, n).text())+".";
    if (n.rest.isEmpty()){ return before+" the text should end, but "+found; }
    return before+" that form needs "+switch(n.rest.getFirst()){
      case Item.Lit l -> disp(l.text())+", but "+found;
      case Item.Form f -> "a text of form "+disp(f.nonTerminal())+", but "+found+inside(text, n, f.nonTerminal());
      case Item.Repeat r -> "a sequence with elements of form "+disp(Item.show(r.element()))+", but "+found;
    };
  }
  ///The part can be a wrong use of an operation.
  private static String inside(Text text, Near n, String nonTerminal){
    var ts= text.tokens().subList(n.i, n.i == text.tokens().size() ? n.i : partEnd(text.tokens(), n));
    if (ts.size() == text.tokens().size()){ return text.language().alternatives(nonTerminal); }
    var part= Text.of(text.language(), ts, true);
    return closest(part, text.language().operations()).map(o -> "\nThe closest operation is the "+o.shape.where()+".\n"+why(part, o)).orElseGet(() -> text.language().alternatives(nonTerminal));
  }
  ///The end of the balanced part that starts at the item n.i.
  private static int partEnd(List<Token> ts, Near n){
    var next= n.rest.size() > 1 ? n.rest.get(1) : new Item.Lit(")");
    var ends= Set.of(",", ")", "]", "}");
    return IntStream.range(n.i, ts.size()).filter(i -> depth(ts.subList(n.i, i)) == 0 && (Item.of(ts.get(i)).equals(next) || ends.contains(ts.get(i).text()))).map(i -> Math.max(i, n.i + 1)).findFirst().orElse(ts.size());
  }
  private static int depth(List<Token> ts){ return ts.stream().mapToInt(t -> Table.brackets.containsKey(t.text()) ? 1 : Table.brackets.containsValue(t.text()) ? -1 : 0).sum(); }
  private static Slice part(Text text, int from, int to){ return whole(text.tokens().subList(from, to)); }
  private static Slice whole(List<Token> ts){ return ts.getFirst().at().upTo(ts.getLast().at()); }
}
