package examples;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import model.Section;

///The texts of a Signature, or the texts of a nonterminal. The holes are the parts of the text that change.
final class Relation{
  ///Each argument of the conclusion is the part of the conclusion in a hole. The indexes are the ones that can be negative.
  record Rule(Section section, List<List<Pat>> arguments, List<Premise> premises, List<String> indexes){}
  final Section section;
  final String name;
  ///The text on the left of "≝" or "≡", or all the text.
  final List<Pat> left;
  final Set<String> characters;
  final boolean isEquality;
  ///The right side of an equality is the last hole.
  final List<List<Pat>> holes;
  ///The left side with any text in each hole, and the same holes.
  final List<Pat> open= new ArrayList<>();
  final List<List<Pat>> openHoles;
  final List<Rule> rules= new ArrayList<>();
  ///The rules do not have all the conclusions of the Notations.
  boolean isCut= false;
  Relation(Section section, String name, List<Pat> left, List<List<Pat>> right){
    this.section = section;
    this.name = name;
    this.left = left;
    characters = left.stream().flatMap(p -> p instanceof Pat.Lit l ? Stream.of(l.text()) : Stream.of()).collect(Collectors.toSet());
    isEquality = !right.isEmpty();
    holes = Stream.concat(left.stream().filter(p -> !(p instanceof Pat.Lit)).map(List::of), right.stream()).toList();
    openHoles = IntStream.range(0, holes.size()).mapToObj(i -> List.<Pat>of(new Pat.Var("", i, ""))).toList();
    var next= openHoles.iterator();
    left.forEach(p -> open.add(p instanceof Pat.Lit ? p : next.next().getFirst()));
  }
  boolean isPredefined(){ return section.block().head().code().predefined(); }
  boolean isNonTerminal(){ return left.size() == 1 && left.getFirst() instanceof Pat.Var; }
  ///The left side with these arguments.
  Txt with(List<Txt> arguments){ return with(left, arguments); }
  ///The start of the left side with these arguments.
  static Txt with(List<Pat> text, List<Txt> arguments){
    var next= arguments.iterator();
    return new Txt(text.stream().flatMap(p -> p instanceof Pat.Lit l ? Stream.of(l.text()) : next.next().characters.stream()).toList());
  }
  @Override public String toString(){ return name; }
}
