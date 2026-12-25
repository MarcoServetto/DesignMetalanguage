package examples;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import examples.Unnoticed.Finding;
import model.Section.*;
import model.Source;
import model.Token;
import parser.Brackets;
import parser.Lexer;
import printer.Printer;

///The Stories that notice some changes of the Notations of one Signature.
final class Suggested{
  private final Set<String> names;
  private final World world;
  private final World.Run base;
  private final Lexer lexer;
  private final Printer printer;
  Suggested(Set<String> names, World world, World.Run base){
    this.names = names;
    this.world = world;
    this.base = base;
    lexer = new Lexer(world.plain.design().table());
    printer = new Printer(lexer);
  }
  static String story(List<String> facts, List<String> requires){ return Stream.of(Stream.of("Story:"), facts.stream(), requires.stream().map(r -> (facts.isEmpty() ? "A" : "B")+" require "+r)).flatMap(s -> s).collect(Collectors.joining("\n")); }
  static String kind(String unnamed){ return unnamed.replaceAll("[0-9]+$", ""); }
  static Optional<Txt> result(World.Run run, Relation r, List<Txt> a){
    var res= new ArrayList<Txt>();
    run.decide(100_000, () -> run.engine.solve(new Engine.Goal(r, Unnoticed.withLast(a, Txt.unknown))).answers.stream().map(List::getLast).allMatch(res::add));
    return res.stream().findFirst();
  }
  String text(Relation r, List<Txt> a){ return text(r.with(a))+(r.isEquality ? (r.isDirect ? " ≝ " : " ≡ ")+text(a.getLast()) : ""); }
  private String text(Txt t){ return t.size() == 0 ? "" : new Printer(lexer).text(lexer.of(Source.of("", t.toString()).line(0))); }
  List<String> of(Relation r, List<Finding> all){
    var isTotal= r.isDirect && all.stream().anyMatch(f -> f.change().isLoss()) && isTotal(r);
    var others= all.stream().filter(f -> !isTotal || !f.change().isLoss()).toList();
    return Stream.concat(isTotal ? Stream.of(total(r)) : Stream.of(), others.isEmpty() ? Stream.of() : Stream.of(examples(r, others))).toList();
  }
  ///Every random input of the operation has a result.
  private boolean isTotal(Relation r){
    base.engine.values.height = 3;
    var inputs= IntStream.range(0, 300).mapToObj(_ -> Stream.concat(r.holes.stream().limit(r.holes.size() - 1).map(h -> base.engine.values.random(h, Env.empty)), Stream.of(Txt.unknown)).toList()).distinct().filter(a -> base.decide(50_000, () -> base.engine.areHoles(r, a)).orElse(false)).toList();
    return inputs.size() >= 5 && inputs.stream().allMatch(a -> result(base, r, a).isPresent());
  }
  private String total(Relation r){
    var ts= ((Signature)r.section).text();
    var at= Brackets.outside(ts, "≝").getAsInt();
    var input= ts.subList(0, at);
    var word= input.stream().filter(t -> t instanceof Token.Char && t.text().matches("[a-z][a-zA-Z0-9]*")).map(Token::text).findFirst().orElse("text");
    var name= Stream.of("", "2", "3").map(e -> word+"HasResult"+e).filter(n -> !names.contains(n)).findFirst().get();
    var isCall= input.getFirst().is(word) && ts.get(1).is("(") && input.getLast().is(")") && Brackets.unmatched(ts.subList(2, at - 1)).isEmpty();
    var head= name+(isCall ? printer.text(ts.subList(1, at)) : "("+input.stream().filter(t -> t instanceof Token.Meta).map(Token::text).distinct().collect(Collectors.joining(","))+")");
    return "Characters: "+name+"\n\nTerminology "+head+":\nA fact "+printer.text(input)+" ≡ "+wild(ts.subList(at + 1, ts.size()))+"\n\nStory: //every input has a result\nA require "+head;
  }
  private String wild(List<Token> ts){ return printer.text(ts.stream().map(t -> t instanceof Token.Meta m ? new Token.Wild(m.nonTerminal(), m.at()) : t).toList()); }
  ///A character with no name is a metavariable, different from the other ones.
  private String examples(Relation r, List<Finding> all){
    var used= all.stream().flatMap(f -> f.example().stream()).flatMap(x -> x.characters.stream()).distinct().toList();
    var unnamed= used.stream().filter(base.engine.values::isUnnamed).toList();
    var facts= unnamed.stream().flatMap(u -> used.stream().filter(o -> unnamed.contains(o) ? kind(u).equals(kind(o)) && u.compareTo(o) < 0 : world.design.named.getOrDefault(kind(u), Set.of()).contains(o)).map(o -> "A fact "+u+" ≠ "+o)).toList();
    return story(facts, all.stream().map(f -> required(r, f)).distinct().toList());
  }
  private String required(Relation r, Finding f){
    var text= text(r, f.example()).replace(" ≝ ", " ≡ ");
    if (f.change().isLoss()){ return text; }
    var left= r.with(f.example());
    if (!r.isEquality || !base.engine.allResults(left).equals(Optional.of(List.of()))){ return "not("+text+")"; }
    var ts= ((Signature)r.section).text();
    return "not("+text(left)+" ≡ "+wild(ts.subList(Stream.of("≝", "≡").flatMapToInt(e -> Brackets.outside(ts, e).stream()).max().getAsInt() + 1, ts.size()))+")";
  }
}
