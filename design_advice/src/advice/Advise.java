package advice;

import static message.Message.disp;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import forms.CheckForms;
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
    var kinds= Stream.of(Kind.Signature, Kind.Notation, Kind.Terminology, Kind.Todo, Kind.Define).map(k -> count(sections.stream().filter(s -> s.block().kind().keyword.startsWith(k.keyword)).count(), k.keyword, k == Kind.Terminology ? "Terminologies" : k.keyword+"s"));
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
  ///The largest part of a head that a Signature would compute. The whole head is not such a part.
  private Stream<String> computed(Section s){
    var ts= Uses.tokens(s);
    var spans= IntStream.range(1, ts.size()).boxed().flatMap(i -> IntStream.iterate(ts.size(), j -> j > i, j -> j - 1).mapToObj(j -> ts.subList(i, j))).filter(p -> Brackets.unmatched(p).isEmpty());
    return spans.filter(uses.forms::hasResult).findFirst().map(p -> disp(printer.text(p))+" in "+disp(uses.head(s))+at(s)).stream();
  }
  private void stories(){
    warn("TextHead", "These heads contain a text that is not computed:", sections.stream().flatMap(this::computed).toList(), "Write a new metavariable in its place. A Define or a Terminology computes it in a line \"fact\" with \"≡\"; for a Todo, a Story says its value.");
    var reached= uses.reachedByStories();
    var untold= uses.names.keySet().stream().filter(n -> !reached.contains(n)).toList();
    var tops= new ArrayList<>(untold.stream().filter(n -> untold.stream().noneMatch(m -> uses.of(m).contains(n))).toList());
    untold.stream().filter(n -> !uses.reached(tops.stream()).contains(n)).forEach(tops::add);
    if (sections.stream().noneMatch(Advise::isStory)){ report.add("\nThis design has no Story.\nWrite Stories saying what must be true when a person uses the program.\nWarning NoStory"); return; }
    warn("NoStory", "No Story uses these, directly or through other sections:", tops.stream().map(this::named).toList(), "Write a Story saying what must be true when each of them is used, or remove it.");
    warn("UntoldOutcome", "The Stories use these operations, but no Story shows these cases of them:", uses.untold.entrySet().stream().map(e -> disp(uses.head(uses.isPropagated(e) ? e.getKey() : e.getValue()))+at(e.getValue())).distinct().toList(), "Write a Story where the operation goes in that way, saying what must be true after it.");
    var silent= uses.names.keySet().stream().filter(n -> uses.is(n, Kind.Todo) && !uses.observed.contains(n) && canBeSeen(n) && uses.names.keySet().stream().anyMatch(m -> uses.is(m, Kind.Define) && uses.of(m).contains(n)));
    warn("UntoldEffect", "The Defines use these operations, but no Story says what is true after them:", silent.map(this::named).toList(), "Without it, nothing is known about the state after a Define using them.\nWrite a Story with the operation as its \"action\", and a line \"after\".");
    var loose= sections.stream().<String>mapMulti((s, out) -> { if (s instanceof Story t && t.head().isEmpty()){ loose(t).map(p -> disp(printer.text(p.tokens()))+at(s)).forEach(out); } });
    warn("LooseRequire", "These lines \"action require\" accept also other outcomes:", loose.toList(), "They only exclude the outcomes of the other kind: \"throws\" for \"returns\", and \"returns\" for \"throws\".\nWrite a new metavariable as the outcome, and say its value in a line \"after\".");
    var empty= sections.stream().filter(s -> isStory(s) && !uses.isRequiring((Story)s));
    warn("NoRequirement", "These Stories require nothing:", empty.map(s -> disp(s.block().kind().keyword)+at(s)).toList(), "The lines \"fact\" and the first \"action\" only say when a Story applies.\nAdd a line \"after\", \"require\" or \"action require\", about something that the design defines.");
    warn("UntoldAlternative", "Only the grammar mentions these alternatives, but other alternatives of the same nonterminal are used:", sections.stream().flatMap(s -> s instanceof Grammar g ? alternatives(g) : Stream.of()).toList(), "Write a Story about the ones that need a behaviour of their own, and remove the ones that nothing can give.");
  }
  ///The outcome has a known part, and the operation can also have another outcome of the same kind.
  private Stream<Step> loose(Story t){
    var written= CheckForms.reading(design);
    return t.steps().stream().filter(p -> p.keyword().equals("action require")).filter(p -> {
      var at= Brackets.outcome(p.tokens());
      var known= Stream.concat(t.steps().stream().takeWhile(q -> q != p).map(Step::tokens), Stream.of(p.tokens().subList(0, at))).flatMap(List::stream).flatMap(k -> k instanceof Token.Meta m ? Stream.of(m.text(), m.index()) : Stream.of()).collect(Collectors.toSet());
      var outcome= p.tokens().subList(at, p.tokens().size());
      var any= Stream.concat(p.tokens().subList(0, at + 1).stream(), Stream.of(new Token.Meta("Symbol", 0, "", null))).toList();
      var isKnown= outcome.stream().anyMatch(k -> k instanceof Token.Meta && known.contains(k.text()));
      var heads= written.operations(any).toList();
      var isGiven= heads.stream().map(printer::text).distinct().count() == 1 && isGiven(heads.getFirst());
      return !isGiven && (isKnown || heads.stream().anyMatch(h -> !uses.forms.isAlways(h.subList(Brackets.outcome(h), h.size()), outcome)));
    });
  }
  ///The arguments of the operation say its outcome.
  private static boolean isGiven(List<Token> head){
    var at= Brackets.outcome(head);
    var metas= head.subList(at, head.size()).stream().filter(t -> t instanceof Token.Meta).map(Token::text).toList();
    return !metas.isEmpty() && head.subList(0, at).stream().map(Token::text).toList().containsAll(metas);
  }
  ///An operation "os$x" with no value as a result, when some "os.y" tells something about the state.
  private boolean canBeSeen(String name){
    var hasValue= uses.names.get(name).stream().map(Uses::tokens).anyMatch(ts -> Brackets.outside(ts, "returns").stream().anyMatch(i -> ts.subList(i, ts.size()).stream().anyMatch(t -> t instanceof Token.Meta)));
    return name.contains("$") && !hasValue && uses.names.keySet().stream().anyMatch(n -> uses.is(n, Kind.Todo) && n.startsWith(name.substring(0, name.indexOf("$"))+"."));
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
      case Story t -> Stream.concat(Stream.of(t.head()), t.steps().stream().flatMap(p -> Stream.concat(Stream.of(p.tokens()), p.undefinedError().stream())));
      case Plain _, Declaration _, Grammar _, WellFormedness _ -> Stream.of();
    };
  }
  private boolean canFail(Section s){ return uses.isError(s) || s instanceof Story t && t.steps().stream().anyMatch(p -> p.keyword().equals("action propagate")); }
  private int lines(Predicate<Kind> isCounted){ return sections.stream().filter(s -> s instanceof Story && isCounted.test(s.block().kind())).mapToInt(s -> ((Story)s).steps().size() + 1).sum(); }
  private void defines(){
    var isLong= operations().count() >= 5;
    var how= lines(k -> k == Kind.Define);
    var what= lines(k -> k == Kind.Terminology || k.keyword.endsWith("Story"));
    warn("MostlyDefines", "The Defines have more lines than the Stories and the Terminologies:", isLong && how > what ? List.of("Defines: "+how+" lines", "Stories and Terminologies: "+what+" lines") : List.of(), "A Define says how an operation works, as an implementation plan does. A Story says what must be true after it.\nWrite the Stories first, and keep a Define only when the Stories are not enough.");
    var chains= operations().map(levels.chains::get).filter(c -> c.size() >= deep).sorted(Comparator.comparing(c -> -c.size())).toList();
    var longest= chains.stream().filter(c -> chains.stream().filter(o -> o.getFirst().equals(c.getFirst())).findFirst().get() == c);
    warn("DeepDefines", "These chains of Defines are long, and no Story uses the operations after the first one:", longest.map(c -> c.size()+" levels: "+c.stream().map(n -> disp(n)).collect(Collectors.joining(" > "))).toList(), "This is how an implementation plan is written. In a design, Stories say what the first operation does, Notations compute the values, and most of the operations in the middle are not needed.");
    var computing= operations().filter(n -> uses.names.get(n).stream().noneMatch(this::canFail) && uses.reached(Stream.of(n)).stream().noneMatch(m -> uses.is(m, Kind.Todo)));
    warn("OnlyComputes", "These Defines do not use the state, directly or through other Defines:", computing.map(this::named).toList(), "They can be Signatures and Notations.");
  }
}
