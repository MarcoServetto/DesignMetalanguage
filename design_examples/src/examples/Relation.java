package examples;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import model.Section;

///The texts of a Signature, or the texts of a nonterminal. The holes are the parts of the text that change.
final class Relation{
  ///Each argument of the conclusion is the part of the conclusion in a hole.
  record Rule(Section section, List<List<Pat>> arguments, List<Premise> premises){}
  final Section section;
  final String name;
  final List<Pat> text;
  final List<List<Pat>> holes;
  final boolean isEquality;
  final List<Rule> rules= new ArrayList<>();
  ///Some conclusions are not read by the tool, so a missing answer means nothing.
  boolean isPartial= false;
  Relation(Section section, String name, List<Pat> text, boolean isEquality){
    this.section = section;
    this.name = name;
    this.text = text;
    this.isEquality = isEquality;
    var at= left().size();
    var all= new ArrayList<List<Pat>>();
    text.subList(0, at).stream().filter(p -> !(p instanceof Pat.Lit)).map(List::of).forEach(all::add);
    if (isEquality){ all.add(text.subList(at + 1, text.size())); }
    holes = List.copyOf(all);
  }
  List<Pat> left(){ return text.subList(0, isEquality ? IntStream.range(1, text.size()).filter(i -> text.get(i).equals(new Pat.Lit("≝")) || text.get(i).equals(new Pat.Lit("≡"))).findFirst().getAsInt() : text.size()); }
  boolean isNonTerminal(){ return text.size() == 1 && text.getFirst() instanceof Pat.Var; }
  ///The text with these arguments.
  Txt with(List<Txt> arguments){
    var holes= arguments.iterator();
    return new Txt((isEquality ? left() : text).stream().flatMap(p -> p instanceof Pat.Lit l ? Stream.of(l.text()) : holes.next().characters.stream()).toList());
  }
  @Override public String toString(){ return name; }
}
