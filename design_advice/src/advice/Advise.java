package advice;

import static message.Message.disp;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import forms.Desugared;
import model.Design;
import model.Kind;
import model.Section;
import model.Section.*;
import model.Token;
import parser.Brackets;
import parser.Lexer;
import printer.Printer;

///Reads the shape of a design with no errors: what the Stories do not say, and where the design reads like an implementation plan.
public final class Advise{
  static void main(String[] args){ main.Folder.run(args, Advise::of); }
  public static String of(Design d){
    var self= new Advise(d);
    self.shape();
    self.stories();
    self.defines();
    return String.join("\n", self.report).strip();
  }
  private static final int most= 8;
  ///A third level is rare in a good design, so a fourth one is reported.
  private static final int deep= 4;
  private final Design design;
  private final List<Section> sections;
  private final Printer printer;
  private final Uses uses;
  private final Levels levels;
  private final List<String> report= new ArrayList<>();
  private Advise(Design d){
    design = d;
    sections = d.files().stream().flatMap(f -> f.sections().stream()).toList();
    var plain= Desugared.of(d);
    printer = new Printer(new Lexer(plain.design().table()));
    uses = new Uses(plain, printer);
    levels = new Levels(uses);
  }
  private static boolean isStory(Section s){ return s instanceof Story t && t.head().isEmpty(); }
  private static String count(long n, String one, String many){ return n+" "+(n == 1 ? one : many); }
  private Stream<String> operations(){ return uses.names.keySet().stream().filter(levels.chains::containsKey); }
  private void shape(){
    var kinds= Stream.of(Kind.Signature, Kind.Notation, Kind.Terminology, Kind.Todo, Kind.Define).map(k -> count(sections.stream().filter(s -> s.block().kind() == k).count(), k.keyword, k == Kind.Terminology ? "Terminologies" : k.keyword+"s"));
    report.add(count(sections.stream().filter(Advise::isStory).count(), "Story", "Stories")+", "+kinds.collect(Collectors.joining(", "))+".");
    var depth= levels.chains.values().stream().mapToInt(List::size).max().orElse(0);
    IntStream.rangeClosed(1, depth).forEach(l -> report.add("Defines of level "+l+": "+operations().filter(n -> levels.chains.get(n).size() == l).collect(Collectors.joining(", "))));
  }
  private void warn(String code, String problem, List<String> all, String advice){
    if (all.isEmpty()){ return; }
    report.add("\n"+problem);
    all.stream().limit(most).forEach(l -> report.add("- "+l));
    if (all.size() > most){ report.add("- and "+(all.size() - most)+" more."); }
    report.add(advice+"\nWarning "+code);
  }
  private static String at(Section s){ return ", at "+disp(s.block().head().code().source().name())+" line "+(s.block().head().code().line() + 1); }
  private String named(String name){ return disp(name)+at(uses.names.get(name).getFirst()); }
  ///The parts of an outcome that a Signature would compute.
  private Stream<String> computed(Section s){
    var ts= Uses.tokens(s);
    var at= Brackets.outcome(ts) + 1;
    var spans= IntStream.range(at, ts.size()).boxed().flatMap(i -> IntStream.iterate(ts.size(), j -> j > i, j -> j - 1).mapToObj(j -> ts.subList(i, j))).filter(p -> Brackets.unmatched(p).isEmpty());
    return spans.filter(uses.forms::hasResult).findFirst().map(p -> disp(printer.text(p))+" in "+disp(uses.head(s))+at(s)).stream();
  }
  private void stories(){
    warn("TextOutcome", "These outcomes contain a text that is not computed:", sections.stream().filter(s -> s instanceof Todo || s.block().kind() == Kind.Define).flatMap(this::computed).toList(), "To compute it, write a new metavariable in the outcome, and a line \"fact\" with \"≡\".");
    var reached= uses.reachedByStories();
    var untold= uses.names.keySet().stream().filter(n -> !reached.contains(n)).toList();
    var tops= new ArrayList<>(untold.stream().filter(n -> untold.stream().noneMatch(m -> uses.of(m).contains(n))).toList());
    untold.stream().filter(n -> !uses.reached(tops.stream()).contains(n)).forEach(tops::add);
    warn("NoStory", "No Story uses these, directly or through other sections:", tops.stream().map(this::named).toList(), "Write a Story showing what each of them is for, or remove it.");
    warn("UntoldOutcome", "No Story shows these outcomes:", uses.untold.stream().map(s -> disp(uses.head(s))+at(s)).toList(), "Write a Story where the operation ends in that way.");
    var empty= sections.stream().filter(s -> isStory(s) && uses.requirements((Story)s).isEmpty());
    warn("NoRequirement", "These Stories require nothing:", empty.map(s -> disp(s.block().kind().keyword)+at(s)).toList(), "The lines \"fact\" and \"action\" only say when a Story applies.\nAdd a line \"after\", \"require\" or \"action require\", about something that the design defines.");
    warn("UntoldAlternative", "Only the grammar mentions these alternatives, but other alternatives of the same nonterminal are used:", sections.stream().flatMap(s -> s instanceof Grammar g ? alternatives(g) : Stream.of()).toList(), "Write a Story about each of them, or remove it.");
  }
  private Stream<String> alternatives(Grammar g){
    var used= sections.stream().flatMap(Advise::texts).flatMap(List::stream).map(Token::text).collect(Collectors.toSet());
    return g.rules().stream().<Productions>flatMap(r -> r instanceof Productions p ? Stream.of(p) : Stream.of()).flatMap(p -> {
      var named= p.alternatives().stream().filter(a -> !own(a).isEmpty()).toList();
      var alone= named.stream().filter(a -> own(a).stream().noneMatch(used::contains)).toList();
      return alone.size() == named.size() ? Stream.of() : alone.stream().map(a -> disp(printer.text(a))+" of "+disp(p.nonTerminal())+at(g));
    });
  }
  private List<String> own(List<Token> ts){ return ts.stream().filter(t -> t instanceof Token.Char && design.table().isOwn(t.text())).map(Token::text).toList(); }
  private static Stream<List<Token>> texts(Section s){
    return switch(s){
      case Signature g -> Stream.of(g.text());
      case Notation n -> Stream.concat(Stream.of(n.conclusion()), n.premises().stream().map(Premise::tokens));
      case Todo t -> Stream.of(t.text());
      case Story t -> Stream.concat(Stream.of(t.head()), t.steps().stream().map(Step::tokens));
      case Plain _, Declaration _, Grammar _, WellFormedness _ -> Stream.of();
    };
  }
  private void defines(){
    var chains= operations().map(levels.chains::get).filter(c -> c.size() >= deep).sorted(Comparator.comparing(c -> -c.size())).toList();
    var longest= chains.stream().filter(c -> chains.stream().filter(o -> o.getFirst().equals(c.getFirst())).findFirst().get() == c);
    warn("DeepDefines", "These chains of Defines are long, and no Story uses the operations after the first one:", longest.map(c -> c.size()+" levels: "+c.stream().map(n -> disp(n)).collect(Collectors.joining(" > "))).toList(), "This is how an implementation plan is written. A design says what happens with Stories, and computes with Notations.");
    var computing= operations().filter(n -> uses.names.get(n).stream().noneMatch(s -> uses.head(s).contains(" throws ")) && uses.reached(Stream.of(n)).stream().noneMatch(m -> uses.is(m, Kind.Todo)));
    warn("OnlyComputes", "These Defines do not use the state, directly or through other Defines:", computing.map(this::named).toList(), "They can be Signatures and Notations.");
    var single= operations().filter(n -> levels.chains.get(n).size() > 2 && uses.names.get(n).size() == 1 && levels.callers(n).size() == 1);
    warn("OneCaller", "These Defines have only one case, and only one other operation uses them:", single.map(n -> named(n)+", used by "+disp(levels.callers(n).getFirst())).toList(), "Their lines can be written in the Define using them.");
  }
}
