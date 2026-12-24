package examples;

import static message.Message.disp;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import forms.PrintDesugared;
import message.Code;
import message.DesignError;
import message.DesignErrors.Collector;
import message.Message;
import model.Block;
import model.Cond;
import model.Design;
import model.Kind;
import model.Section;
import model.Section.*;
import model.Source;
import model.Token;
import parser.Lexer;
import parser.Parser;
import printer.Printer;

///Searches small examples of the Stories with no operations: an example that breaks a Story is an error of the design.
public final class CheckStories{
  static void main(String[] args){ main.Folder.run(args, CheckStories::of); }
  ///The search is recursive on the size of the texts.
  public static String of(Design d){
    var res= new FutureTask<String>(() -> check(d));
    new Thread(null, res, "stories", 1L << 29).start();
    try{ return res.get(); }
    catch (ExecutionException e){ if (e.getCause() instanceof RuntimeException r){ throw r; } throw new Error(e); }
    catch (InterruptedException e){ throw new Error(e); }
  }
  private static String check(Design d){
    var pieces= PrintDesugared.files(d);
    var sources= pieces.entrySet().stream().map(e -> Source.of(e.getKey().source().name(), e.getValue().stream().map(PrintDesugared.Piece::text).collect(Collectors.joining("\n\n")))).toList();
    var plain= Parser.of(sources);
    var preface= plain.preface().sections();
    var sections= plain.files().stream().flatMap(f -> f.sections().stream()).toList();
    var origins= pieces.values().stream().flatMap(List::stream).map(PrintDesugared.Piece::origin).toList();
    assert origins.size() == sections.size();
    var self= new CheckStories(new Compiler(plain), new Lexer(plain.table()));
    preface.forEach(s -> self.check(s, s));
    IntStream.range(0, sections.size()).forEach(i -> self.check(sections.get(i), origins.get(i)));
    var origin= new IdentityHashMap<Section,Section>();
    IntStream.range(0, sections.size()).forEach(i -> origin.put(sections.get(i), origins.get(i)));
    self.checkRelations(origins, origin);
    self.errors.endRound();
    d.files().stream().flatMap(f -> f.sections().stream()).forEach(self::anyText);
    if (!self.unread.isEmpty()){ self.report.add((self.unread.size() == 1 ? "1 Story is" : self.unread.size()+" Stories are")+" not checked: only the Stories about Notations are."); }
    return (String.join("\n", self.report)+"\n\n"+self.warnings.text()).strip();
  }
  private final Engine engine;
  private final Sampler sampler;
  private final Lexer lexer;
  private final Collector errors= new Collector();
  private final Collector warnings= new Collector();
  private static final String unchecked= "unchecked";
  private final Set<Section> unread= new HashSet<>();
  private final Set<String> report= new LinkedHashSet<>();
  private CheckStories(Compiler design, Lexer lexer){
    var random= new Random(0);
    engine = new Engine(design, random);
    sampler = new Sampler(engine, random);
    this.lexer = lexer;
  }
  private void check(Section plain, Section origin){
    if (!(plain instanceof Story s && plain.block().kind() == Kind.Story)){ return; }
    var result= result(s, (Story)origin);
    var head= origin.block().head().code();
    if (result.equals(unchecked)){ unread.add(origin); }
    else if (!head.predefined()){ report.add(head.source().name()+" line "+(head.line() + 1)+": "+result); }
  }
  private void checkRelations(List<Section> origins, Map<Section,Section> origin){
    var all= engine.design.relations.stream().filter(r -> origin.containsKey(r.section)).toList();
    for (int round= 1; round <= Search.rounds; round += 1){ sampler.grow(new LinkedHashSet<>(all), round); }
    all.stream().filter(r -> r.isEquality).forEach(r -> twoResults(r, origin.get(r.section).block()));
    var found= new HashMap<Block,Boolean>();
    all.forEach(r -> r.rules.forEach(rule -> found.merge(origin.get(rule.section()).block(), !Sampler.isRead(rule.premises()) || sampler.hasExample(r, rule), Boolean::logicalOr)));
    origins.stream().map(Section::block).distinct().filter(b -> !found.getOrDefault(b, true)).forEach(this::noExample);
    Stream.concat(all.stream(), engine.design.nonTerminals.values().stream().filter(r -> origin.containsKey(r.section))).forEach(r -> paradox(r, origin.get(r.section).block()));
  }
  private void anyText(Section s){
    switch(s){
      case Notation n -> {
        var at= IntStream.range(0, n.conclusion().size()).filter(i -> n.conclusion().get(i).is("≝")).findFirst().orElse(n.conclusion().size());
        var premises= n.premises().stream().map(Section.Premise::tokens);
        anyText(s, n.conclusion().subList(at, n.conclusion().size()), Stream.concat(Stream.of(n.conclusion().subList(0, at)), premises), true, "occurs only in the result, so any %1$s is a result.\nIf this is on purpose, write %2$s.");
        n.premises().forEach(p -> anyText(s, p.tokens(), p.condition(), Stream.concat(Stream.of(n.conclusion()), n.premises().stream().filter(o -> o != p).map(Section.Premise::tokens))));
      }
      case WellFormedness w -> w.constraints().forEach(c -> anyText(s, c.tokens(), c.condition(), Stream.of(c.production())));
      default -> {}
    }
  }
  private void anyText(Section s, List<Token> condition, Cond cond, Stream<List<Token>> others){
    if (cond instanceof Cond.Not){ anyText(s, condition, others, false, "occurs only inside this \"not(..)\", so one %1$s for which the text does not hold is enough.\nIf the text must hold for no %1$s, write %2$s."); return; }
    anyText(s, condition, others, true, "occurs only here, so any %1$s is accepted.\nIf this is on purpose, write %2$s.");
  }
  private void anyText(Section s, List<Token> part, Stream<List<Token>> others, boolean isOnce, String why){
    var known= others.flatMap(List::stream).map(Token::text).toList();
    var free= part.stream().filter(t -> t instanceof Token.Meta m && m.index().isEmpty() && !m.nonTerminal().matches("[nmkij]") && !known.contains(m.text())).toList();
    free.stream().filter(t -> !isOnce || free.stream().filter(o -> o.is(t.text())).count() == 1).findFirst().ifPresent(t -> warnings.attempt(s.block(), () -> {
      var kind= ((Token.Meta)t).nonTerminal();
      throw new DesignError(Code.AnyText, t.at(), disp(t.text())+" "+why.formatted(disp(kind), disp("_"+kind)));
    }));
  }
  private static Stream<String> name(Token t){ return t instanceof Token.Meta m ? Stream.of(m.nonTerminal()+"'".repeat(m.primes())) : Stream.of(); }
  private void paradox(Relation r, Block b){
    var smallest= engine.paradoxes.stream().filter(g -> g.relation() == r).filter(engine::isParadox).map(g -> r.with(g.arguments())).min(Comparator.comparing(Txt::size));
    smallest.ifPresent(t -> errors.attempt(b, () -> { throw new DesignError(Code.Paradox, b.head().code(), (r.isNonTerminal() ? "That "+disp(text(t))+" is of form "+disp(r.name) : disp(text(t)))+" depends on its own negation, so it is neither true nor false."); }));
  }
  private void noExample(Block b){ warnings.attempt(b, () -> { throw new DesignError(Code.NoExample, b.head().code(), "No example of this "+disp(b.kind().keyword)+" was found."); }); }
  private void twoResults(Relation r, Block b){
    var results= new LinkedHashMap<List<Txt>,Set<Txt>>();
    sampler.samples(r).forEach(a -> results.computeIfAbsent(a.subList(0, a.size() - 1), _ -> new LinkedHashSet<>()).add(a.getLast()));
    var many= results.entrySet().stream().filter(e -> e.getValue().size() > 1).toList();
    var wrong= many.stream().filter(e -> isSpelled(e.getValue(), Builtin::isInteger) || isSpelled(e.getValue(), Builtin::isString)).toList();
    var smallest= (wrong.isEmpty() ? many : wrong).stream().min(Comparator.comparing(e -> e.getKey().stream().mapToInt(Txt::size).sum()));
    smallest.ifPresent(e -> (wrong.isEmpty() ? warnings : errors).attempt(b, () -> { throw twoResults(b, r, e.getKey(), e.getValue(), !wrong.isEmpty()); }));
  }
  private static boolean isSpelled(Set<Txt> all, Predicate<Txt> kind){ return all.stream().filter(kind).count() > 1; }
  private DesignError twoResults(Block b, Relation r, List<Txt> arguments, Set<Txt> results, boolean isWrong){
    var left= r.with(arguments);
    var shown= results.stream().limit(3).toList();
    var msg= disp(text(left))+" is equal to "+shown.stream().map(t -> disp(text(t))).collect(Collectors.joining(" and to "))+"."+unnamed(Stream.concat(Stream.of(left), shown.stream()));
    var code= b.head().code();
    return new DesignError(isWrong ? Code.TwoResults : Code.ManyResults, code, isWrong ? msg+"\nTwo different numbers, or two different strings, are never equal." : msg);
  }
  private static List<Step> steps(Story s, String... keywords){ return s.steps().stream().filter(p -> List.of(keywords).contains(p.keyword())).toList(); }
  private String result(Story s, Story origin){
    var usesState= s.steps().stream().anyMatch(p -> p.keyword().startsWith("action") && !p.tokens().getFirst().is("$none"));
    if (usesState){ return unchecked; }
    var afters= steps(s, "require", "after");
    var search= new Search(engine, sampler, engine.design.steps(steps(s, "fact")), engine.design.steps(afters));
    search.run();
    search.broken.ifPresent(b -> errors.attempt(origin.block(), () -> { throw broken(origin, b); }));
    if (search.examples.isEmpty()){ return Sampler.isRead(search.facts) ? "no example found." : unchecked; }
    var decided= search.examples.size() - search.unknown.size();
    if (decided == 0){ return "not decided."; }
    return "holds in "+decided+(decided == 1 ? " example" : " examples")+(search.unknown.isEmpty() ? "" : ", not decided in "+search.unknown.size())+".";
  }
  private DesignError broken(Story origin, Search.Broken b){
    var step= steps(origin, "require", "after").get(b.line());
    var code= step.line().code();
    var names= origin.steps().stream().flatMap(p -> p.tokens().stream()).flatMap(CheckStories::name).distinct().toList();
    var values= b.env().values().entrySet().stream().filter(e -> names.contains(e.getKey().replaceAll("#.*", ""))).map(e -> "\n- "+e.getKey().replace("#", "")+" = "+text(e.getValue())).sorted().toList();
    var isExample= values.isEmpty() ? "This Story does not hold.\n" : "This Story does not hold with these values:"+String.join("", values)+"\n";
    var hasFacts= origin.steps().stream().anyMatch(p -> p.keyword().equals("fact"));
    return new DesignError(Code.BrokenStory, code, code, isExample+(hasFacts ? "Every \"fact\" holds, but "+disp(text(step.tokens()))+" does not." : disp(text(step.tokens()))+" does not hold.")+reasons(b)+unnamed(b.env().values().values().stream()));
  }
  private String unnamed(Stream<Txt> texts){
    var all= texts.flatMap(t -> t.characters.stream()).filter(engine.values::isUnnamed).distinct().sorted().toList();
    return all.isEmpty() ? "" : "\nThe design gives no name to "+all.stream().map(Message::disp).collect(Collectors.joining(", "))+": any other character of the same nonterminal gives the same result.";
  }
  private String reasons(Search.Broken b){
    if (!(b.after() instanceof Premise.Equal e)){ return ""; }
    return Stream.of(e.left(), e.right()).map(p -> Pat.build(p, b.env()).get()).filter(engine::isLeft).map(this::reason).collect(Collectors.joining());
  }
  private String reason(Txt side){
    var results= engine.allResults(side).map(all -> all.isEmpty() ? " has no result: no \"Notation\" gives one." : " is equal to "+all.stream().limit(3).map(t -> disp(text(t))).collect(Collectors.joining(" and to "))+".");
    return results.map(r -> "\n"+disp(text(side))+r).orElse("");
  }
  private String text(List<Token> ts){ return new Printer(lexer).text(ts); }
  private String text(Txt t){ return t.size() == 0 ? "" : text(lexer.of(Source.of("", t.toString()).line(0))); }
}
