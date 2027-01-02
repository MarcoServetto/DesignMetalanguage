package examples;

import static message.Message.disp;

import java.math.BigInteger;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.function.BinaryOperator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import forms.Desugared;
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
import parser.Brackets;
import parser.Lexer;
import printer.Printer;

public final class CheckStories{
  static void main(String[] args){ main.Folder.run(args, CheckStories::of); }
  public static String of(Design d){ return of(d, 18); }
  public static String of(Design d, int rounds){ return deep(() -> check(d, rounds)); }
  static String deep(Callable<String> check){
    var res= new FutureTask<String>(check);
    new Thread(null, res, "stories", 1L << 29).start();
    try{ return res.get(); }
    catch (ExecutionException e){ if (e.getCause() instanceof RuntimeException r){ throw r; } throw new Error(e); }
    catch (InterruptedException e){ throw new Error(e); }
  }
  private static String check(Design d, int rounds){
    var desugared= Desugared.of(d);
    var cases= new Cases(desugared.design(), d.table().names().keySet());
    var plain= cases.joined;
    var sections= plain.files().stream().flatMap(f -> f.sections().stream()).filter(s -> !Cases.isOwn(s)).toList();
    var origins= List.copyOf(desugared.origin().values());
    assert origins.size() == sections.size();
    var origin= new LinkedHashMap<Section,Section>();
    IntStream.range(0, sections.size()).forEach(i -> origin.put(sections.get(i), origins.get(i)));
    var self= new CheckStories(new Compiler(plain), new Lexer(plain.table()), origin);
    var stories= Stream.concat(plain.preface().sections().stream(), sections.stream()).filter(s -> s.block().kind() == Kind.Story).map(s -> new Search(self.engine, (Story)s, (Story)origin.getOrDefault(s, s))).toList();
    var own= stories.stream().filter(s -> !s.isPredefined() && !s.usesState).count();
    var preface= stories.stream().filter(Search::isPredefined).toList();
    for (int round= 1; round <= rounds && preface.stream().allMatch(s -> s.broken().isEmpty()); round += 1){
      self.sampler.grow(1 + (round - 1) * 6 / rounds);
      stories.forEach(s -> s.run(self.sampler, s.isPredefined() ? 100_000 : steps / Math.max(1, own)));
    }
    var isBroken= preface.stream().anyMatch(s -> s.broken().isPresent());
    for (int left= isBroken ? 10 : 0; left > 0; left = preface.stream().allMatch(s -> s.all().stream().allMatch(b -> s.unexplained(b, self.plain) > 0)) ? left - 1 : 0){ preface.forEach(s -> s.run(self.sampler, 1_000_000)); }
    self.engine.forget();
    stories.forEach(Search::again);
    stories.stream().filter(s -> !s.isPredefined()).forEach(self::check);
    self.checkRelations();
    self.errors.endRound();
    if (isBroken){ self.warnings = self.errors; }
    d.files().stream().flatMap(f -> f.sections().stream()).forEach(self::anyText);
    self.checkPreface(preface);
    self.errors.endRound();
    self.check(cases, rounds);
    if (!self.unread.isEmpty()){ self.report.add((self.unread.size() == 1 ? "1 Story is" : self.unread.size()+" Stories are")+" not checked here: examples.Runs checks the Stories with actions."); }
    return (String.join("\n", self.report)+"\n\n"+self.warnings.text()).strip();
  }
  private static final long steps= 3_000_000;
  private final Engine engine;
  private final Engine plain;
  private final Sampler sampler;
  private final Lexer lexer;
  private final Map<Section,Section> origin;
  private final Collector errors= new Collector();
  private Collector warnings= new Collector();
  private final Set<Section> unread= new HashSet<>();
  private final Set<String> report= new LinkedHashSet<>();
  private CheckStories(Compiler design, Lexer lexer, Map<Section,Section> origin){
    var random= new Random(0);
    engine = new Engine(design, random, false);
    plain = new Engine(design, random, true);
    sampler = new Sampler(engine, random);
    this.lexer = lexer;
    this.origin = origin;
  }
  private void check(Search s){
    s.broken().ifPresent(b -> errors.attempt(s.origin.block(), () -> { throw broken(s.origin, b); }));
    if (s.isPredefined()){ return; }
    var isAboutState= s.examples.isEmpty() ? !s.isRead() : s.isUndecided() && Sampler.usesState(s.afters);
    if (isAboutState){ unread.add(s.origin); return; }
    var head= s.origin.block().head().code();
    report.add(head.source().name()+" line "+(head.line() + 1)+": "+result(s));
  }
  private String result(Search s){
    if (s.examples.isEmpty()){ return s.isComplete() ? "has no example." : "no example found."+why(s); }
    var decided= s.examples.size() - s.unknown();
    if (decided == 0){ return "not decided."+why(s); }
    return "holds in "+decided+(decided == 1 ? " example" : " examples")+(s.unknown() == 0 ? "" : ", not decided in "+s.unknown())+(s.isComplete() ? "." : ", and there may be others."+tried(s))+s.undecided().map(b -> values(s.origin, b)).filter(v -> !v.isEmpty()).map(v -> "\n  The search could not decide the example with these values:"+v).orElse("");
  }
  private String tried(Search s){
    var longest= new TreeMap<String,Txt>();
    s.examples.forEach(e -> e.values().forEach((name, t) -> longest.merge(name.replaceAll("'*(#.*)?$", ""), t, BinaryOperator.maxBy(Comparator.comparing(x -> Builtin.isInteger(x) ? new BigInteger(x.get(0)).abs() : BigInteger.valueOf(x.size()))))));
    longest.keySet().removeIf(n -> !engine.values.isInfinite(n));
    return longest.isEmpty() ? "" : "\n  Tried "+longest.entrySet().stream().map(e -> disp(e.getKey())+" up to "+size(e.getKey(), e.getValue())).collect(Collectors.joining(", "))+".";
  }
  private String size(String nonTerminal, Txt t){
    if (Builtin.isInteger(t) || !engine.values.hasGrammar(nonTerminal)){ return ""+t; }
    var elements= engine.design.nonTerminals.get(nonTerminal).rules.stream().filter(r -> r.arguments().getFirst().size() == 1 && r.arguments().getFirst().getFirst() instanceof Pat.Seq).flatMap(r -> engine.matching(r, List.of(t)).stream().map(e -> e.index(((Pat.Seq)r.arguments().getFirst().getFirst()).to()).getAsInt())).findFirst();
    return elements.map(n -> n+(n == 1 ? " element" : " elements")).orElseGet(() -> t.size()+(t.size() == 1 ? " character" : " characters"));
  }
  private String why(Search s){
    var sizes= s.why.stream().collect(Collectors.groupingBy(g -> g.arguments().stream().mapToInt(Txt::size).sum(), TreeMap::new, Collectors.toList()));
    var smallest= sizes.values().stream().flatMap(l -> l.stream().sorted(Comparator.comparing(g -> text(g.relation().with(g.arguments()))))).limit(10);
    return smallest.filter(g -> !isNew(g.relation()) && !engine.isDecided(g)).findFirst().map(g -> "\n  "+undecided(g)+".").orElse("");
  }
  private String undecided(Engine.Goal g){
    var r= g.relation();
    var text= disp(text(r.with(g.arguments())));
    if (r.isNonTerminal()){ return "The search could not decide if "+text+" is of form "+disp(r.name); }
    if (r.rules.isEmpty() && !r.isCut && !Builtin.isComputed(r)){ return "Nothing is known about "+text+where(r); }
    return "The search could not decide "+(r.isEquality ? "the result of " : "if ")+text+where(r);
  }
  private String where(Relation r){ return where(r.section); }
  private String where(Section s){
    var head= origin.getOrDefault(s, s).block().head().code();
    return head.predefined() ? "" : ", of "+disp(head.source().name())+" line "+(head.line() + 1);
  }
  private void checkRelations(){
    var all= engine.design.relations.stream().filter(r -> origin.containsKey(r.section) && !isNew(r)).toList();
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
      case Grammar g -> g.rules().forEach(r -> { if (r instanceof Productions p){ p.alternatives().forEach(a -> twice(s, a)); } });
      case WellFormedness w -> w.constraints().forEach(c -> anyText(s, c.tokens(), c.condition(), Stream.of(c.production())));
      default -> {}
    }
  }
  private void twice(Section s, List<Token> production){
    var seen= new HashSet<String>();
    production.stream().filter(t -> t instanceof Token.Meta m && m.index().isEmpty() && !seen.add(t.text())).findFirst().ifPresent(t -> warnings.attempt(s.block(), () -> { throw new DesignError(Code.AnyText, t.at(), disp(t.text())+" occurs twice in this production, so both must be the same text.\nIf this is on purpose, write "+disp(t.text()+"'")+" and a \"Well formedness\" line with "+disp(t.text()+" = "+t.text()+"'")+"."); }));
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
    free.filter(t -> !isOnce || Collections.frequency(here, t.text()) == 1).findFirst().ifPresent(t -> anyText(s, t, why));
  }
  private void anyText(Section s, Token t, String why){
    var kind= t instanceof Token.Meta m ? m.nonTerminal() : ((Token.Wild)t).nonTerminal();
    warnings.attempt(s.block(), () -> { throw new DesignError(Code.AnyText, t.at(), disp(t.text())+" "+why.formatted(disp(kind), disp("_"+kind))); });
  }
  static Stream<String> names(Token t){ return Stream.concat(Stream.of(t.text()), t instanceof Token.Meta m ? Stream.of(m.index().split("[+-]")) : Stream.of()); }
  private static Stream<String> name(Token t){ return t instanceof Token.Meta m ? Stream.of(m.nonTerminal()+"'".repeat(m.primes())) : Stream.of(); }
  private void paradox(Relation r, Block b){
    var smallest= List.copyOf(engine.paradoxes).stream().filter(g -> g.relation() == r).sorted(Comparator.comparing(g -> r.with(g.arguments()).size())).limit(200);
    smallest.filter(engine::isParadox).map(g -> r.with(g.arguments())).findFirst().ifPresent(t -> errors.attempt(b, () -> { throw new DesignError(Code.Paradox, b.head().code(), (r.isNonTerminal() ? "That "+disp(text(t))+" is of form "+disp(r.name) : disp(text(t)))+" depends on its own negation, so it is neither true nor false."); }));
  }
  private void noExample(Block b){ warnings.attempt(b, () -> { throw new DesignError(Code.NoExample, b.head().code(), "No example of this "+disp(b.kind().keyword)+" was found."); }); }
  private void checkPreface(List<Search> stories){
    var best= Comparator.<Search.Broken,Long>comparing(b -> b.search().unexplained(b, plain)).thenComparing(b -> -facts(b).flatMap(f -> source(f).stream()).filter(origin::containsKey).distinct().count()).thenComparing(b -> facts(b).mapToInt(Txt::size).sum());
    stories.stream().flatMap(s -> s.all().stream()).min(best).ifPresent(b -> errors.attempt(b.search().origin.block(), () -> { throw brokenPreface(b); }));
  }
  private static Stream<Txt> facts(Search.Broken b){ return b.search().origin.steps().stream().filter(p -> p.keyword().equals("fact")).map(p -> text(p, b)); }
  private static Txt text(Step p, Search.Broken b){ return Pat.build(Pat.of(p.tokens()), b.env()).get(); }
  private Optional<Section> source(Txt fact){
    var at= IntStream.range(0, fact.size()).filter(i -> fact.get(i).equals("≝") || fact.get(i).equals("≡")).findFirst().getAsInt();
    return engine.source(fact.sub(0, at), fact.sub(at + 1, fact.size()), fact.get(at).equals("≝"));
  }
  private DesignError brokenPreface(Search.Broken b){
    var require= b.search().origin.steps().getLast();
    var facts= facts(b).map(f -> "\n- "+disp(text(f))+source(f).map(this::where).orElse("")).distinct().collect(Collectors.joining());
    return new DesignError(Code.BrokenStory, require.line().code(), "This Story does not hold with these facts:"+facts+"\n"+disp(text(text(require, b)))+" does not hold."+unnamed(facts(b)));
  }
  private DesignError broken(Story origin, Search.Broken b){
    var step= Search.lines(origin, "require", "after").get(b.line());
    var code= step.getFirst().line().code();
    var condition= disp(step.stream().map(p -> p.tokens().isEmpty() ? ".." : text(p.tokens())).collect(Collectors.joining(" ")));
    var values= values(origin, b);
    var isExample= values.isEmpty() ? "This Story does not hold.\n" : "This Story does not hold with these values:"+values+"\n";
    var hasFacts= origin.steps().stream().anyMatch(p -> p.keyword().equals("fact"));
    return new DesignError(Code.BrokenStory, code, code, isExample+(hasFacts ? "Every \"fact\" holds, but "+condition+" does not." : condition+" does not hold.")+reasons(b)+unnamed(b.env().values().values().stream()));
  }
  private String values(Story origin, Search.Broken b){
    var names= Stream.concat(origin.steps().stream().flatMap(p -> p.tokens().stream()).flatMap(CheckStories::name), Indexes.of(origin.steps().stream().map(p -> p.tokens()).toList()).selected()).distinct().toList();
    return b.env().values().entrySet().stream().filter(e -> names.contains(e.getKey().replaceAll("#.*", ""))).map(e -> "\n- "+e.getKey().replace("#", "")+value(e.getValue())).sorted().collect(Collectors.joining());
  }
  private void check(Cases cases, int rounds){
    var searches= new LinkedHashMap<Cases.Found,Optional<Search>>();
    cases.found.forEach((f, s) -> searches.put(f, s.map(t -> new Search(engine, t, t))));
    var done= new LinkedHashMap<String,Runnable>();
    for (int round= 1; round <= rounds; round += 1){
      sampler.size(1 + (round - 1) * 6 / rounds);
      searches.forEach((f, s) -> {
        var name= f.other().map(o -> where(f.section())+where(o)).orElseGet(() -> cases.call(f, Env.empty)+cases.lines(f, Env.empty));
        if (done.containsKey(name)){ return; }
        s.ifPresent(q -> q.run(sampler, steps / Math.max(40, searches.size())));
        var env= s.isEmpty() ? Optional.of(Env.empty) : s.get().broken().map(Search.Broken::env);
        env.ifPresent(e -> done.put(name, () -> warn(f, cases.call(f, e), cases.lines(f, e))));
      });
    }
    done.values().forEach(Runnable::run);
  }
  private void warn(Cases.Found f, String call, List<String> lines){
    var when= lines.isEmpty() ? "." : lines.size() == 1 ? " when "+disp(lines.getFirst())+"." : " when"+lines.stream().map(l -> "\n- "+disp(l)).collect(Collectors.joining());
    var head= origin.get(f.section()).block().head().code();
    var other= f.other().map(o -> origin.get(o).block().head().code());
    var isSelf= other.equals(Optional.of(head));
    var message= other.isEmpty() ? "No \"Define\" says what "+disp(call)+" does"+when
      : isSelf ? "This \"Define\" can apply in two ways, with different actions or outcomes, to "+disp(call)+when+(lines.isEmpty() ? "" : "\nIf the state never allows two ways, write a Story with the \"fact\" twice, that requires the same values.")
      : "This \"Define\" and the one at "+disp(other.get().source().name())+" line "+(other.get().line() + 1)+" can both apply, with different actions or outcomes, to "+disp(call)+when;
    warnings.attempt(origin.get(f.section()).block(), () -> { throw new DesignError(other.isEmpty() ? Code.Gap : Code.Overlap, head, message); });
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
      var known= env;
      var forms= p instanceof Premise.Not ? List.<Optional<String>>of() : p.parts().flatMap(x -> x instanceof Premise.Text t ? t.calls().stream() : Stream.of()).map(c -> otherForm(c, known)).toList();
      if (forms.stream().allMatch(Optional::isPresent)){ forms.stream().limit(1).forEach(f -> res.add(f.get())); }
      if (!(p instanceof Premise.Equal e)){ continue; }
      Stream.of(e.left(), e.right()).flatMap(s -> Pat.build(s.text(), known).stream()).filter(engine::isLeft).map(this::reason).forEach(res::add);
      var unknown= p.unknown(env);
      if (unknown.isEmpty()){ continue; }
      var results= Pat.build(e.left().text(), env).flatMap(engine::allResults).orElse(List.of());
      if (results.size() != 1 || unknown.size() != 1){ break; }
      env = env.with(env.name(unknown.getFirst()).get(), results.getFirst());
    }
    return String.join("", res);
  }
  private Optional<String> otherForm(Premise.Call c, Env env){
    var given= Engine.arguments(c.arguments(), env);
    return IntStream.range(0, given.size()).filter(i -> given.get(i) != Txt.unknown).boxed().flatMap(i -> c.relation().holes.get(i).getFirst() instanceof Pat.Var v ? otherForm(v.nonTerminal(), given.get(i)).stream() : Stream.of()).findFirst();
  }
  private Optional<String> otherForm(String nonTerminal, Txt t){
    if (engine.decide(100_000, () -> engine.isMember(nonTerminal, t)).orElse(true)){ return Optional.empty(); }
    var productions= engine.values.hasGrammar(nonTerminal) ? engine.design.nonTerminals.get(nonTerminal).rules : List.<Relation.Rule>of();
    var closest= productions.stream().filter(r -> !engine.matching(List.of(different(r.arguments().getFirst())), List.of(t), Env.empty).isEmpty()).findFirst();
    return Optional.of("\n"+disp(text(t))+" is not of form "+disp(nonTerminal)+closest.map(r -> where(r.section())+(engine.matching(r, List.of(t)).isEmpty() ? ": a metavariable written twice in a production must be the same text" : ": a \"Well formedness\" line excludes it")).orElse("")+".");
  }
  private static List<Pat> different(List<Pat> ps){ return IntStream.range(0, ps.size()).mapToObj(i -> ps.get(i) instanceof Pat.Var v && v.index().isEmpty() ? new Pat.Var(v.nonTerminal(), i, "") : ps.get(i)).toList(); }
  private boolean isNew(Relation r){ return r.section.block().kind() == Kind.Terminology && origin.getOrDefault(r.section, r.section).block().kind() != Kind.Terminology; }
  private String reason(Txt side){
    var results= engine.allResults(side).map(all -> all.isEmpty() ? " has no result: no \"Notation\" gives one." : " is equal to "+all.stream().limit(3).map(t -> disp(text(t))).collect(Collectors.joining(" and to "))+".");
    return results.map(r -> "\n"+disp(text(side))+r).orElse("");
  }
  private String text(List<Token> ts){ return new Printer(lexer).text(ts); }
  private String value(Txt t){ return t.size() == 0 ? " is empty" : " = "+text(t); }
  private String text(Txt t){ return t.size() == 0 ? "" : text(lexer.of(Source.of("", t.toString()).line(0))); }
}
