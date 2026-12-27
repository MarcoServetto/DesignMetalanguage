package examples;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import model.Section;

final class Relation{
  record Rule(Section section, List<List<Pat>> arguments, List<Premise> premises, Indexes indexes){}
  final Section section;
  final String name;
  final List<Pat> left;
  final Set<String> characters;
  final boolean isEquality;
  final boolean isDirect;
  final List<List<Pat>> holes;
  final List<Pat> open= new ArrayList<>();
  final List<List<Pat>> openHoles;
  final List<Rule> rules= new ArrayList<>();
  boolean isCut= false;
  Relation(Section section, String name, List<Pat> left, List<List<Pat>> right){
    this.section = section;
    this.name = name;
    this.left = left;
    characters = left.stream().flatMap(p -> p instanceof Pat.Lit l ? Stream.of(l.text()) : Stream.of()).collect(Collectors.toSet());
    isEquality = !right.isEmpty();
    isDirect = isEquality && name.contains(" ≝ ");
    holes = Stream.concat(left.stream().filter(p -> !(p instanceof Pat.Lit)).map(List::of), right.stream()).toList();
    openHoles = IntStream.range(0, holes.size()).mapToObj(i -> List.<Pat>of(new Pat.Var(Pat.isCharacter(holes.get(i)) ? "Character" : "", i, ""))).toList();
    var next= openHoles.iterator();
    left.forEach(p -> open.add(p instanceof Pat.Lit ? p : next.next().getFirst()));
  }
  boolean isPreface(){ return isPredefined() && rules.stream().allMatch(r -> r.section.block().head().code().predefined()); }
  boolean isPredefined(){ return section.block().head().code().predefined(); }
  boolean isNonTerminal(){ return left.size() == 1 && left.getFirst() instanceof Pat.Var; }
  Txt with(List<Txt> arguments){ return with(left, arguments); }
  static Txt with(List<Pat> text, List<Txt> arguments){
    var next= arguments.iterator();
    return new Txt(text.stream().flatMap(p -> p instanceof Pat.Lit l ? Stream.of(l.text()) : next.next().characters.stream()).toList());
  }
  @Override public String toString(){ return name; }
}
