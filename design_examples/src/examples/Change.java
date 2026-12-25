package examples;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import model.Design;
import model.Kind;
import model.Section.Notation;
import printer.Printer;

///A design that loses one Notation, or one premise of it. The three lines of a sequence are one premise.
record Change(Notation old, Notation now, int from, int to){
  static List<Change> of(Design d){ return d.files().stream().flatMap(f -> f.sections().stream()).flatMap(s -> s instanceof Notation n && n.block().kind() == Kind.Notation ? of(n) : Stream.of()).toList(); }
  private static Stream<Change> of(Notation n){
    var starts= IntStream.range(0, n.premises().size()).filter(i -> !isDots(n, i) && !isDots(n, i - 1));
    return Stream.concat(Stream.of(new Change(n, n, 0, 0)), starts.mapToObj(i -> without(n, i, isDots(n, i + 1) ? i + 3 : i + 1)));
  }
  private static boolean isDots(Notation n, int i){ return 0 <= i && i < n.premises().size() && n.premises().get(i).tokens().isEmpty(); }
  private static Change without(Notation n, int from, int to){
    var all= n.premises();
    return new Change(n, new Notation(n.block(), n.conclusion(), Stream.concat(all.subList(0, from).stream(), all.subList(to, all.size()).stream()).toList()), from, to);
  }
  boolean isLoss(){ return from == to; }
  int line(){ return 1 + (isLoss() ? old.block().head() : old.premises().get(from).line()).code().line(); }
  String text(Printer printer){
    if (isLoss()){ return "Notation: "+printer.text(old.conclusion()); }
    return "- "+old.premises().subList(from, to).stream().map(p -> p.tokens().isEmpty() ? ".." : printer.text(p.tokens())).collect(Collectors.joining(" "));
  }
}
