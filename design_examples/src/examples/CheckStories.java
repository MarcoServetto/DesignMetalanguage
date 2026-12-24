package examples;

import static message.Message.disp;

import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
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
  public static String of(Design d){ return of(d, 18); }
  ///More rounds find more examples. The search is recursive on the size of the texts.
  public static String of(Design d, int rounds){
    var res= new FutureTask<String>(() -> check(d, rounds));
    new Thread(null, res, "stories", 1L << 29).start();
    try{ return res.get(); }
    catch (ExecutionException e){ if (e.getCause() instanceof RuntimeException r){ throw r; } throw new Error(e); }
    catch (InterruptedException e){ throw new Error(e); }
  }
  private static String check(Design d, int rounds){
    var pieces= PrintDesugared.files(d);
    var sources= pieces.entrySet().stream().map(e -> Source.of(e.getKey().source().name(), e.getValue().stream().map(PrintDesugared.Piece::text).collect(Collectors.joining("\n\n")))).toList();
    var plain= Parser.of(sources);
    var sections= plain.files().stream().flatMap(f -> f.sections().stream()).toList();
    var origins= pieces.values().stream().flatMap(List::stream).map(PrintDesugared.Piece::origin).toList();
    assert origins.size() == sections.size();
    var origin= new LinkedHashMap<Section,Section>();
    IntStream.range(0, sections.size()).forEach(i -> origin.put(sections.get(i), origins.get(i)));
    var self= new CheckStories(new Compiler(plain), new Lexer(plain.table()), origin);
    var stories= Stream.concat(plain.preface().sections().stream(), sections.stream()).filter(s -> s.block().kind() == Kind.Story).map(s -> new Search(self.engine.design, (Story)s, (Story)origin.getOrDefault(s, s))).toList();
    var own= stories.stream().filter(s -> !s.isPredefined()).count();
    for (int round= 1; round <= rounds && !self.isHopeless(); round += 1){
      self.sampler.grow(1 + (round - 1) * 6 / rounds);
      stories.forEach(s -> s.run(self.engine, self.sampler, s.isPredefined() ? 100_000 : steps / own));
    }
    self.engine.forget();
    stories.forEach(s -> s.again(self.engine));
    stories.stream().filter(s -> !s.isPredefined()).forEach(self::check);
    self.checkRelations();
    self.errors.endRound();
    stories.stream().filter(s -> s.isPredefined()).forEach(self::check);
    self.errors.endRound();
    d.files().stream().flatMap(f -> f.sections().stream()).forEach(self::anyText);
    if (!self.unread.isEmpty()){ self.report.add((self.unread.size() == 1 ? "1 Story is" : self.unread.size()+" Stories are")+" not checked: only the Stories about Notations are."); }
    return (String.join("\n", self.report)+"\n\n"+self.warnings.text()).strip();
  }
  ///The steps of one round to search the examples of all the Stories.
  private static final long steps= 3_000_000;
  private final Engine engine;
  private final Sampler sampler;
  private final Lexer lexer;
  ///The section that each section with no sugar comes from.
  private final Map<Section,Section> origin;
  private final Collector errors= new Collector();
  private final Collector warnings= new Collector();
  private final Set<Section> unread= new HashSet<>();
  private final Set<String> report= new LinkedHashSet<>();
  private CheckStories(Compiler design, Lexer lexer, Map<Section,Section> origin){
    var random= new Random(0);
    engine = new Engine(design, random);
    sampler = new Sampler(engine, random);
    this.lexer = lexer;
    this.origin = origin;
  }
  private void check(Search s){
    s.broken(engine).ifPresent(b -> errors.attempt(s.origin.block(), () -> { throw broken(s.origin, b); }));
    if (s.isPredefined()){ return; }
    if (s.examples.isEmpty() && !s.isRead()){ unread.add(s.origin); return; }
    var head= s.origin.block().head().code();
    report.add(head.source().name()+" line "+(head.line() + 1)+": "+result(s));
  }
  private String result(Search s){
    if (s.examples.isEmpty()){ return "no example found."+why(s); }
    var decided= s.examples.size() - s.unknown;
    if (decided == 0){ return "not decided."+why(s); }
    return "holds in "+decided+(decided == 1 ? " example" : " examples")+(s.unknown == 0 ? "" : ", not decided in "+s.unknown)+".";
  }
  ///The smallest text that a long search can not decide.
  private String why(Search s){
    var smallest= s.why.stream().sorted(Comparator.comparing((Engine.Goal g) -> g.arguments().stream().mapToInt(Txt::size).sum()).thenComparing(g -> text(g.relation().with(g.arguments())))).limit(10);
    return smallest.filter(g -> !isNew(g.relation()) && !engine.isDecided(g)).findFirst().map(g -> "\n  "+undecided(g)+".").orElse("");
  }
  private String undecided(Engine.Goal g){
    var r= g.relation();
    var text= disp(text(r.with(g.arguments())));
    if (r.isNonTerminal()){ return "The search could not decide if "+text+" is of form "+disp(r.name); }
    if (r.rules.isEmpty() && !r.isCut && !Builtin.isComputed(r)){ return "Nothing is known about "+text+where(r); }
    return "The search could not decide "+(r.isEquality ? "the result of " : "if ")+text+where(r);
  }
  private String where(Relation r){
    var head= origin.getOrDefault(r.section, r.section).block().head().code();
    return head.predefined() ? "" : ", of "+disp(head.source().name())+" line "+(head.line() + 1);
  }
  private void checkRelations(){
    var all= engine.design.relations.stream().filter(r -> origin.containsKey(r.section) && !isNew(r)).toList();
    equalities().forEach(r -> twoResults(r, origin.get(r.section).block()));
    var found= new LinkedHashMap<Block,Boolean>();
    all.forEach(r -> r.rules.forEach(rule -> found.merge(origin.get(rule.section()).block(), !Sampler.isRead(rule.premises()) || sampler.hasExample(r, rule), Boolean::logicalOr)));
    found.forEach((b, isFound) -> { if (!isFound){ noExample(b); } });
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
    if (cond instanceof Cond.Different){ anyText(s, condition, others, true, "occurs only in this \"≠\", so one different %1$s is enough.\nIf every %1$s must be different, write \"not(A = B)\" with %2$s."); return; }
    anyText(s, condition, others, true, "occurs only here, so any %1$s is accepted.\nIf this is on purpose, write %2$s.");
  }
  private void anyText(Section s, List<Token> part, Stream<List<Token>> others, boolean isOnce, String why){
    var known= others.flatMap(List::stream).flatMap(CheckStories::names).toList();
    var here= part.stream().flatMap(CheckStories::names).toList();
    var free= part.stream().filter(t -> t instanceof Token.Meta m && m.index().isEmpty() && !known.contains(m.text()) || t instanceof Token.Wild && why.contains("≠"));
    free.filter(t -> !isOnce || Collections.frequency(here, t.text()) == 1).findFirst().ifPresent(t -> warnings.attempt(s.block(), () -> {
      var kind= t instanceof Token.Meta m ? m.nonTerminal() : ((Token.Wild)t).nonTerminal();
      throw new DesignError(Code.AnyText, t.at(), disp(t.text())+" "+why.formatted(disp(kind), disp("_"+kind)));
    }));
  }
  ///The metavariables that the token uses, also the ones of its index.
  private static Stream<String> names(Token t){ return Stream.concat(Stream.of(t.text()), t instanceof Token.Meta m ? Stream.of(m.index().split("[+-]")) : Stream.of()); }
  private static Stream<String> name(Token t){ return t instanceof Token.Meta m ? Stream.of(m.nonTerminal()+"'".repeat(m.primes())) : Stream.of(); }
  private void paradox(Relation r, Block b){
    var smallest= List.copyOf(engine.paradoxes).stream().filter(g -> g.relation() == r).filter(engine::isParadox).map(g -> r.with(g.arguments())).min(Comparator.comparing(Txt::size));
    smallest.ifPresent(t -> errors.attempt(b, () -> { throw new DesignError(Code.Paradox, b.head().code(), (r.isNonTerminal() ? "That "+disp(text(t))+" is of form "+disp(r.name) : disp(text(t)))+" depends on its own negation, so it is neither true nor false."); }));
  }
  private void noExample(Block b){ warnings.attempt(b, () -> { throw new DesignError(Code.NoExample, b.head().code(), "No example of this "+disp(b.kind().keyword)+" was found."); }); }
  ///The arguments with many results.
  private List<Map.Entry<List<Txt>,Set<Txt>>> manyResults(Relation r){
    var results= new LinkedHashMap<List<Txt>,Set<Txt>>();
    Stream.concat(sampler.samples(r).stream(), engine.many.getOrDefault(r, Set.of()).stream()).forEach(a -> results.computeIfAbsent(a.subList(0, a.size() - 1), _ -> new LinkedHashSet<>()).add(a.getLast()));
    return results.entrySet().stream().filter(e -> e.getValue().size() > 1).toList();
  }
  private static boolean isWrong(Set<Txt> results){ return isSpelled(results, Builtin::isInteger) || isSpelled(results, Builtin::isString); }
  ///Two different numbers are equal: then every text with a number is equal to many other ones.
  private boolean isHopeless(){ return equalities().anyMatch(r -> manyResults(r).stream().anyMatch(e -> isWrong(e.getValue()))); }
  private Stream<Relation> equalities(){ return engine.design.relations.stream().filter(r -> r.isEquality && origin.containsKey(r.section)); }
  private void twoResults(Relation r, Block b){
    var many= manyResults(r);
    var wrong= many.stream().filter(e -> isWrong(e.getValue())).toList();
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
  private DesignError broken(Story origin, Search.Broken b){
    var step= Search.lines(origin, "require", "after").get(b.line());
    var code= step.getFirst().line().code();
    var condition= disp(step.stream().map(p -> p.tokens().isEmpty() ? ".." : text(p.tokens())).collect(Collectors.joining(" ")));
    var names= origin.steps().stream().flatMap(p -> p.tokens().stream()).flatMap(CheckStories::name).distinct().toList();
    var values= b.env().values().entrySet().stream().filter(e -> names.contains(e.getKey().replaceAll("#.*", ""))).map(e -> "\n- "+e.getKey().replace("#", "")+(e.getValue().size() == 0 ? " is empty" : " = "+text(e.getValue()))).sorted().toList();
    var isExample= values.isEmpty() ? "This Story does not hold.\n" : "This Story does not hold with these values:"+String.join("", values)+"\n";
    var hasFacts= origin.steps().stream().anyMatch(p -> p.keyword().equals("fact"));
    return new DesignError(Code.BrokenStory, code, code, isExample+(hasFacts ? "Every \"fact\" holds, but "+condition+" does not." : condition+" does not hold.")+reasons(b)+unnamed(b.env().values().values().stream()));
  }
  private String unnamed(Stream<Txt> texts){
    var all= texts.flatMap(t -> t.characters.stream()).filter(engine.values::isUnnamed).distinct().sorted().toList();
    return all.isEmpty() ? "" : "\n"+all.stream().map(Message::disp).collect(Collectors.joining(", "))+(all.size() == 1 ? " is a character" : " are characters")+" with no name in the design: any other one of the same nonterminal gives the same result.";
  }
  private String reasons(Search.Broken b){
    var isNew= b.after() instanceof Premise.Text t && t.calls().size() == 1 && isNew(t.calls().getFirst().relation());
    var lines= isNew ? ((Premise.Text)b.after()).calls().getFirst().relation().rules.getFirst().premises() : List.of(b.after());
    var res= new LinkedHashSet<String>();
    var env= b.env();
    for (var p : lines){
      if (!(p instanceof Premise.Equal e)){ continue; }
      var known= env;
      Stream.of(e.left(), e.right()).flatMap(s -> Pat.build(s.text(), known).stream()).filter(engine::isLeft).map(this::reason).forEach(res::add);
      var unknown= p.unknown(env);
      if (unknown.isEmpty()){ continue; }
      var results= Pat.build(e.left().text(), env).flatMap(engine::allResults).orElse(List.of());
      if (results.size() != 1 || unknown.size() != 1){ break; }
      env = env.with(env.name(unknown.getFirst()).get(), results.getFirst());
    }
    return String.join("", res);
  }
  ///A Terminology that comes from the replacements in a line of a Story.
  private boolean isNew(Relation r){ return r.section.block().kind() == Kind.Terminology && origin.getOrDefault(r.section, r.section).block().kind() != Kind.Terminology; }
  private String reason(Txt side){
    var results= engine.allResults(side).map(all -> all.isEmpty() ? " has no result: no \"Notation\" gives one." : " is equal to "+all.stream().limit(3).map(t -> disp(text(t))).collect(Collectors.joining(" and to "))+".");
    return results.map(r -> "\n"+disp(text(side))+r).orElse("");
  }
  private String text(List<Token> ts){ return new Printer(lexer).text(ts); }
  private String text(Txt t){ return t.size() == 0 ? "" : text(lexer.of(Source.of("", t.toString()).line(0))); }
}
