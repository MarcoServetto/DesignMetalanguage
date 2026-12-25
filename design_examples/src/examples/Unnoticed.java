package examples;

import static message.Message.disp;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import forms.CheckForms;
import forms.PrintDesugared;
import model.Cond;
import model.Design;
import model.Kind;
import model.Section;
import model.Section.*;
import model.Source;
import model.Token;
import parser.Brackets;
import parser.Conditions;
import parser.Lexer;
import parser.Parser;
import printer.Printer;

///Removes the lines of the Notations one at a time, and searches a Story that has another answer. A line that no Story notices gets the smallest example that depends on it.
public final class Unnoticed{
  static void main(String[] args){ main.Folder.run(args, Unnoticed::of); }
  public static String of(Design d){
    var res= new FutureTask<String>(() -> new Unnoticed(d).check());
    new Thread(null, res, "unnoticed", 1L << 29).start();
    try{ return res.get(); }
    catch (ExecutionException e){ if (e.getCause() instanceof RuntimeException r){ throw r; } throw new Error(e); }
    catch (InterruptedException e){ throw new Error(e); }
  }
  private static final int rounds= 8;
  private static final long steps= 3_000_000;
  private static final boolean isLog= Boolean.getBoolean("log");
  ///The Notation without some premises, with a false one so that the whole Notation is lost, or with two metavariables of its conclusion swapped.
  private record Change(Notation old, Notation now, int from, int to, String swap){
    boolean isLoss(){ return from == to; }
    int line(){ return 1 + (isLoss() ? old.block().head().code().line() : old.premises().get(from).line().code().line()); }
  }
  private final Design design;
  private final Printer printer;
  private final Lexer lexer;
  private final List<Change> changes= new ArrayList<>();
  private Unnoticed(Design design){
    this.design = design;
    lexer = new Lexer(design.table());
    printer = new Printer(lexer);
    design.files().stream().flatMap(f -> f.sections().stream()).forEach(s -> { if (s instanceof Notation n && n.block().kind() == Kind.Notation){ change(n); } });
  }
  private void change(Notation n){
    var no= tokens("1 < 0 holds");
    var all= n.premises();
    changes.add(new Change(n, new Notation(n.block(), n.conclusion(), Stream.concat(all.stream(), Stream.of(new Section.Premise(n.block().head(), no, Conditions.premise(no)))).toList()), 0, 0, ""));
    for (int i= 0; i < all.size(); i += 1){
      var to= i + 1 < all.size() && all.get(i + 1).tokens().isEmpty() ? i + 3 : i + 1;
      changes.add(new Change(n, new Notation(n.block(), n.conclusion(), Stream.concat(all.subList(0, i).stream(), all.subList(to, all.size()).stream()).toList()), i, to, ""));
      i = to - 1;
    }
    var start= equality(n.conclusion()) + 1;
    var metas= n.conclusion().stream().skip(start).filter(t -> t instanceof Token.Meta m && m.index().isEmpty()).map(t -> (Token.Meta)t).toList();
    var swaps= metas.stream().flatMap(a -> metas.stream().filter(b -> a.nonTerminal().equals(b.nonTerminal()) && a.primes() < b.primes()).findFirst().map(b -> List.of(a.text(), b.text())).stream()).distinct().toList();
    swaps.forEach(s -> changes.add(new Change(n, new Notation(n.block(), swapped(n.conclusion(), start, s, metas), all), 0, 0, disp(s.getFirst())+" and "+disp(s.getLast()))));
  }
  private static List<Token> swapped(List<Token> ts, int start, List<String> names, List<Token.Meta> metas){
    return IntStream.range(0, ts.size()).mapToObj(i -> i < start || !names.contains(ts.get(i).text()) ? ts.get(i) : metas.stream().filter(m -> names.contains(m.text()) && !m.text().equals(ts.get(i).text())).findFirst().<Token>map(m -> m).get()).toList();
  }
  private List<Token> tokens(String text){ return lexer.of(Source.of("", text).line(0)); }
  private Design with(List<Design.File> files){ return new Design(design.table(), design.preface(), files); }
  ///The design where some sections become other ones.
  private Design changed(Map<Section,List<Section>> now, List<Section> stories){
    var files= design.files().stream().map(f -> new Design.File(f.source(), f.sections().stream().flatMap(s -> now.getOrDefault(s, List.of(s)).stream()).toList()));
    return with(Stream.concat(files, Stream.of(new Design.File(Source.of("unnoticed", ""), stories))).toList());
  }
  ///All the changes in one design with no sugar: only the rules of one of them are active at a time.
  private static final class World{
    final Lexer lexer;
    final Compiler design;
    final Map<Section,Section> origin= new LinkedHashMap<>();
    private final Map<Section,Story> stories= new LinkedHashMap<>();
    private final List<Story> preface;
    private final Map<Relation,List<Relation.Rule>> all= new LinkedHashMap<>();
    World(Design d){
      var plain= plain(d, origin);
      lexer = new Lexer(plain.table());
      design = new Compiler(plain);
      relations().forEach(r -> all.put(r, List.copyOf(r.rules)));
      preface = plain.preface().sections().stream().<Story>mapMulti((s, out) -> { if (s instanceof Story t && t.block().kind() == Kind.Story){ out.accept(t); } }).toList();
      origin.forEach((s, o) -> { if (s.block().kind() == Kind.Story){ stories.putIfAbsent(o, (Story)s); } });
    }
    private Stream<Relation> relations(){ return Stream.concat(design.relations.stream(), design.nonTerminals.values().stream()); }
    ///The rules with no section are the ones of Symbol.
    private World.Run run(Set<Section> off){
      Runnable on= () -> all.forEach((r, rules) -> { r.rules.clear(); rules.stream().filter(x -> x.section() == null || !off.contains(origin.get(x.section()))).forEach(r.rules::add); });
      on.run();
      active = new Run(this, on);
      return active;
    }
    private World.Run active;
    ///All the runs share the relations: only the active one can use its engine.
    void on(Run r){
      if (active == r){ return; }
      active = r;
      r.on.run();
    }
    ///One choice of the rules.
    static final class Run{
      final Engine engine;
      final Sampler sampler;
      final List<Search> preface;
      final Map<Section,Search> stories= new LinkedHashMap<>();
      private final Runnable on;
      Run(World w, Runnable on){
        this.on = on;
        var random= new Random(0);
        engine = new Engine(w.design, random, false);
        sampler = new Sampler(engine, random);
        preface = w.preface.stream().map(s -> new Search(engine, s, s)).toList();
        w.stories.forEach((o, s) -> {
          var search= new Search(engine, s, (Story)o);
          if (search.isRead()){ stories.put(o, search); }
        });
      }
    }
    Relation of(Notation n){ return all.entrySet().stream().filter(e -> e.getValue().stream().anyMatch(x -> x.section() != null && origin.get(x.section()) == n)).findFirst().orElseThrow().getKey(); }
    String text(Txt t){ return t.size() == 0 ? "" : new Printer(lexer).text(lexer.of(Source.of("", t.toString()).line(0))); }
    ///All the relations that the Story depends on.
    Set<Relation> uses(Search s){
      var res= new LinkedHashSet<Relation>();
      if (s.isPredefined()){ design.relations.stream().filter(r -> r.isEquality).forEach(r -> uses(r, res)); }
      Stream.concat(s.facts.stream(), s.afters.stream()).forEach(p -> uses(p, res));
      return res;
    }
    private void uses(Relation r, Set<Relation> res){
      if (!res.add(r)){ return; }
      r.holes.forEach(h -> uses(h, res));
      r.rules.forEach(rule -> { rule.arguments().forEach(a -> uses(a, res)); rule.premises().forEach(p -> uses(p, res)); });
    }
    private void uses(examples.Premise p, Set<Relation> res){
      p.parts().forEach(x -> { switch(x){
        case examples.Premise.Text t -> { uses(t.text(), res); t.calls().forEach(c -> uses(c.relation(), res)); }
        case examples.Premise.Same s -> { uses(s.left(), res); uses(s.right(), res); }
        default -> {}
      } });
    }
    private void uses(List<Pat> ps, Set<Relation> res){
      if (ps.contains(new Pat.Lit("@"))){ design.relations.stream().filter(r -> r.characters.contains("∈")).forEach(r -> uses(r, res)); }
      ps.forEach(p -> { switch(p){
        case Pat.Var v -> uses(v.nonTerminal(), res);
        case Pat.Wild w -> uses(w.nonTerminal(), res);
        case Pat.Seq s -> uses(s.element(), res);
        case Pat.Lit _ -> {}
      } });
    }
    private void uses(String nonTerminal, Set<Relation> res){ if (design.nonTerminals.containsKey(nonTerminal) && !nonTerminal.equals("Symbol") && !nonTerminal.equals("Symbols")){ uses(design.nonTerminals.get(nonTerminal), res); } }
  }
  private static Design plain(Design d, Map<Section,Section> origin){
    var pieces= PrintDesugared.files(d);
    var res= Parser.of(pieces.entrySet().stream().map(e -> Source.of(e.getKey().source().name(), e.getValue().stream().map(PrintDesugared.Piece::text).collect(Collectors.joining("\n\n")))).toList());
    var sections= res.files().stream().flatMap(f -> f.sections().stream()).toList();
    var origins= pieces.values().stream().flatMap(List::stream).map(PrintDesugared.Piece::origin).toList();
    IntStream.range(0, sections.size()).forEach(i -> origin.put(sections.get(i), origins.get(i)));
    return res;
  }
  ///The Stories saying that the changed Notation gives nothing new, or that the lost Notation is not needed. First with the negation of the lost lines.
  private Map<Change,List<List<String>>> rules(){
    var now= new HashMap<Section,List<Section>>();
    changes.forEach(c -> now.computeIfAbsent(c.old, o -> new ArrayList<>(List.of(o))).add(c.now));
    var origin= new LinkedHashMap<Section,Section>();
    var all= changed(now, List.of());
    ///Only the Notations are needed, and the other sections can be long.
    plain(with(all.files().stream().map(f -> new Design.File(f.source(), f.sections().stream().filter(s -> !(s instanceof Story)).toList())).toList()), origin);
    var res= new LinkedHashMap<Change,List<List<String>>>();
    changes.stream().filter(c -> !c.isLoss()).forEach(c -> res.put(c, origin.entrySet().stream().filter(e -> e.getValue() == c.now).map(e -> stories(c, (Notation)e.getKey())).toList()));
    return res;
  }
  private List<String> stories(Change c, Notation n){
    var facts= n.premises().stream().map(p -> p.tokens().isEmpty() ? "A .." : "A fact "+printer.text(p.tokens())).toList();
    var at= equality(n.conclusion());
    var conclusion= at == -1 ? printer.text(n.conclusion()) : printer.text(n.conclusion().subList(0, at))+" ≡ "+printer.text(n.conclusion().subList(at + 1, n.conclusion().size()));
    var plain= story(facts, conclusion);
    var not= c.to > c.from + 1 ? List.<String>of() : not(c);
    return not.isEmpty() ? List.of(plain) : List.of(story(Stream.concat(facts.stream(), not.stream().map(t -> "A fact "+t)).toList(), conclusion), plain);
  }
  private static int equality(List<Token> ts){ return IntStream.range(0, ts.size()).filter(i -> ts.get(i).is("≝") && Brackets.unmatched(ts.subList(0, i)).isEmpty()).findFirst().orElse(-1); }
  private static String story(List<String> facts, String require){ return "Story:\n"+facts.stream().map(f -> f+"\n").collect(Collectors.joining())+(facts.isEmpty() ? "A" : "B")+" require "+require; }
  ///Nothing when the negation is not one line. A metavariable that is only in this line means any text.
  private List<String> not(Change c){
    var line= c.old.premises().get(c.from);
    var others= Stream.concat(c.now.premises().stream().flatMap(p -> p.tokens().stream()), c.old.conclusion().stream()).flatMap(Unnoticed::names).collect(Collectors.toSet());
    var mine= line.tokens().stream().filter(t -> t instanceof Token.Meta m && !others.contains(m.text())).map(Token::text).toList();
    if (mine.stream().distinct().count() != mine.size()){ return List.of(); }
    return not(line.condition()).stream().map(ts -> printer.text(ts.stream().map(t -> t instanceof Token.Meta m && mine.contains(m.text()) ? new Token.Wild(m.nonTerminal(), m.at()) : t).toList())).toList();
  }
  private static Stream<String> names(Token t){ return Stream.concat(Stream.of(t.text()), t instanceof Token.Meta m ? Stream.of(m.index().split("[+-]")) : Stream.of()); }
  private List<List<Token>> not(Cond c){
    return switch(c){
      case Cond.Text t -> List.of(join(tokens("not"), tokens("()").subList(0, 1), t.tokens(), tokens("()").subList(1, 2)));
      case Cond.Same s -> List.of(join(s.left().tokens(), tokens("≠"), s.right().tokens(), List.of()));
      case Cond.Different s -> List.of(join(s.left().tokens(), tokens("="), s.right().tokens(), List.of()));
      case Cond.Not(Cond.Text t) -> List.of(t.tokens());
      case Cond.Not(Cond b) -> not(b).stream().flatMap(ts -> not(Conditions.premise(ts)).stream()).toList();
      case Cond.Or o -> o.separators().stream().allMatch(t -> t.is("or")) ? o.alternatives().stream().flatMap(a -> not(a).stream()).toList() : List.of();
      case Cond.Forall _, Cond.Dots _ -> List.of();
    };
  }
  private static List<Token> join(Collection<Token> a, Collection<Token> b, Collection<Token> c, Collection<Token> d){ return Stream.of(a, b, c, d).flatMap(Collection::stream).toList(); }
  ///Each change with its Story, the first correct one.
  private Map<Change,List<Section>> rules= new LinkedHashMap<>();
  ///The Stories with no negation, used when nothing satisfies the negation.
  private final Map<Change,List<Section>> plains= new LinkedHashMap<>();
  private String check(){
    var time= System.nanoTime();
    var texts= rules();
    texts.replaceAll((_, all) -> all.stream().map(ss -> ss.stream().filter(s -> !s.matches("(?s).* or .*") && !s.contains("or..or")).toList()).toList());
    var written= texts.values().stream().flatMap(List::stream).flatMap(List::stream).distinct().toList();
    var parsed= Parser.of(Stream.concat(design.files().stream().map(Design.File::source), Stream.of(Source.of("unnoticed", String.join("\n\n", written)))).toList()).files().getLast().sections();
    var correct= Set.copyOf(CheckForms.correct(design, parsed));
    texts.forEach((c, all) -> plains.put(c, all.stream().filter(ss -> ss.size() == 2).map(ss -> parsed.get(written.indexOf(ss.getLast()))).filter(correct::contains).toList()));
    texts.forEach((c, all) -> rules.put(c, all.stream().flatMap(ss -> ss.stream().map(s -> parsed.get(written.indexOf(s))).filter(correct::contains).findFirst().stream()).toList()));
    log(time, "parsed");
    extra = Stream.concat(rules.values().stream(), plains.values().stream()).flatMap(List::stream).collect(Collectors.toSet());
    var now= new HashMap<Section,List<Section>>();
    changes.forEach(c -> now.computeIfAbsent(c.old, o -> new ArrayList<>(List.of(o))).add(c.now));
    world = new World(changed(now, List.copyOf(extra)));
    log(time, "compiled");
    base = world.run(off(Optional.empty()));
    var late= plains.values().stream().flatMap(List::stream).collect(Collectors.toSet());
    var first= base.stories.entrySet().stream().filter(e -> !late.contains(e.getKey()) || rules.values().stream().anyMatch(ss -> ss.contains(e.getKey()))).map(Map.Entry::getValue).toList();
    for (int round= 1; round <= rounds; round += 1){
      base.sampler.grow(1 + (round - 1) * 6 / rounds);
      first.forEach(s -> s.run(base.sampler, steps / first.size()));
    }
    base.stories.values().forEach(Search::again);
    log(time, "base");
    changes.forEach(c -> { findings.add(one(c)); log(time, at(c)+"\n  "+findings.getLast().kind+" "+findings.getLast().text); });
    world.on(base);
    var groups= findings.stream().filter(f -> f.kind == Answer.Unnoticed).collect(Collectors.groupingBy(f -> f.relation, LinkedHashMap::new, Collectors.toList()));
    var same= findings.stream().filter(f -> f.kind == Answer.Same).map(this::same);
    var count= Stream.of(Answer.values()).map(k -> k+" "+findings.stream().filter(f -> f.kind == k).count()).collect(Collectors.joining(", "));
    return Stream.of(groups.entrySet().stream().map(e -> group(e.getKey(), e.getValue())), same, Stream.of(count)).flatMap(s -> s).collect(Collectors.joining("\n\n"));
  }
  private enum Answer{ Noticed, Unnoticed, Same, Unknown }
  ///The arguments are the smallest example, and the text says how the change was noticed.
  private record Finding(Change change, Relation relation, Answer kind, List<Txt> example, int count, String text){}
  private final List<Finding> findings= new ArrayList<>();
  private String same(Finding f){ return at(f.change)+"\nNo example was found where this "+(f.change.isLoss() ? "Notation" : "line")+" matters: with it and without it the design gave the same answer in "+f.count+" examples.\nIf the other "+(f.change.isLoss() ? "Notations" : "lines")+" already say this, it can be removed."; }
  private String group(Relation r, List<Finding> all){
    var users= base.stories.entrySet().stream().filter(e -> !extra.contains(e.getKey()) && world.uses(e.getValue()).contains(r)).map(Map.Entry::getValue).toList();
    var decided= users.stream().filter(s -> s.examples.size() > s.unknown).toList();
    var why= "No Story was found that notices "+(all.size() == 1 ? "this line, although " : "these lines, although ")+places(decided)+" this Signature:";
    var lines= all.stream().map(f -> "\n- line "+f.change.line()+" "+disp(source(f.change))+".\n  "+(f.change.swap.isEmpty() ? "Without it, " : "With "+f.change.swap+" swapped, ")+disp(text(r, f.example))+(f.change.isLoss() ? " is not true any more." : " is true too.")).collect(Collectors.joining());
    var isTotal= r.isDirect && all.stream().anyMatch(f -> f.change.isLoss() && f.change.swap.isEmpty()) && isTotal(r);
    var requires= all.stream().filter(f -> !isTotal || !f.change.isLoss() || !f.change.swap.isEmpty()).collect(Collectors.toMap(f -> f.example, f -> f, (x, _) -> x, LinkedHashMap::new)).values().stream().toList();
    var stories= Stream.concat(isTotal ? Stream.of(total(r)) : Stream.of(), requires.isEmpty() ? Stream.of() : Stream.of(suggested(r, requires))).toList();
    if (decided.isEmpty()){ return head(all, r)+"\n"+(!isUsed(r) ? "Nothing in the design uses this Signature" : users.isEmpty() ? "Only Stories with operations use this Signature" : "This Signature is used only by "+places(users).replaceFirst(" uses?$", "")+", with no decided example")+", so nothing checks its "+(notations(r) == 1 ? "Notation" : notations(r)+" Notations")+".\n"+(stories.size() == 1 ? "A Story" : "Two Stories")+" about them, that would notice "+(all.size() == 1 ? "one lost or changed line" : all.size()+" lost or changed lines")+":\n\n"+String.join("\n\n", stories); }
    return head(all, r)+"\n"+why+lines+"\n"+(stories.size() == 1 ? "A Story that notices " : "Two Stories that notice ")+(all.size() == 1 ? "it:" : "all of them:")+"\n\n"+String.join("\n\n", stories);
  }
  private String head(List<Finding> all, Relation r){ return all.getFirst().change.old.block().head().code().source().name()+" \"Signature: "+printer.text(((Signature)r.section).text())+"\""; }
  private long notations(Relation r){ return changes.stream().map(Change::old).distinct().filter(n -> world.of(n) == r).count(); }
  ///Also by the Stories and the Defines about the state.
  private boolean isUsed(Relation r){
    var stories= world.stories.entrySet().stream().filter(e -> !extra.contains(e.getKey())).map(e -> world.uses(new Search(base.engine, e.getValue(), (Story)e.getKey())));
    var defines= world.design.relations.stream().filter(d -> !d.isPredefined() && d.section.block().kind() == Kind.Define).map(d -> { var res= new LinkedHashSet<Relation>(); world.uses(d, res); return res; });
    return Stream.concat(stories, defines).anyMatch(all -> all.contains(r));
  }
  private static String places(List<Search> all){ return (all.size() == 1 ? "the Story at line " : "the Stories at lines ")+all.stream().map(s -> ""+(s.origin.block().head().code().line() + 1)).collect(Collectors.joining(", "))+(all.size() == 1 ? " uses" : " use"); }
  ///The operation has a result for every input: a shorter Story than one example for each line.
  private String total(Relation r){
    var ts= ((Signature)r.section).text();
    var at= equality(ts);
    var word= ts.subList(0, at).stream().filter(t -> t instanceof Token.Char && t.text().matches("[a-z][a-zA-Z0-9]*")).map(Token::text).findFirst().orElse("text");
    var name= Stream.of("", "2", "3").map(e -> word+"HasResult"+e).filter(n -> !design.table().names().containsKey(n)).findFirst().get();
    var isCall= ts.getFirst().is(word) && ts.get(1).is("(") && ts.get(at - 1).is(")") && Brackets.unmatched(ts.subList(2, at - 1)).isEmpty();
    var head= name+(isCall ? printer.text(ts.subList(1, at)) : "("+ts.subList(0, at).stream().filter(t -> t instanceof Token.Meta).map(Token::text).distinct().collect(Collectors.joining(","))+")");
    var heads= printer.text(ts.subList(0, at))+" ≡ "+printer.text(ts.subList(at + 1, ts.size()).stream().map(t -> t instanceof Token.Meta m ? new Token.Wild(m.nonTerminal(), m.at()) : t).toList());
    return "Characters: "+name+"\n\nTerminology "+head+":\nA fact "+heads+"\n\nStory: //every input has a result\nA require "+head;
  }
  private String text(Relation r, List<Txt> a){ return world.text(r.with(a))+(r.isEquality ? (r.isDirect ? " ≝ " : " ≡ ")+world.text(a.getLast()) : ""); }
  private String suggested(Relation r, List<Finding> all){
    var unnamed= all.stream().flatMap(f -> f.example.stream()).flatMap(x -> x.characters.stream()).filter(base.engine.values::isUnnamed).distinct().toList();
    var others= all.stream().flatMap(f -> f.example.stream()).flatMap(x -> x.characters.stream()).distinct().toList();
    var facts= unnamed.stream().flatMap(u -> others.stream().filter(o -> !o.equals(u) && (unnamed.contains(o) ? kind(u).equals(kind(o)) && u.compareTo(o) < 0 : world.design.named.getOrDefault(kind(u), Set.of()).contains(o))).map(o -> "A fact "+u+" ≠ "+o)).toList();
    return story(facts, "")
      .replaceFirst("[AB] require $", "")+all.stream().map(f -> (facts.isEmpty() ? "A" : "B")+" require "+required(r, f)).collect(Collectors.joining("\n"));
  }
  private String required(Relation r, Finding f){
    if (f.change.isLoss()){ return text(r, f.example).replace(" ≝ ", " ≡ "); }
    var left= r.with(f.example);
    if (r.isEquality && base.engine.allResults(left).equals(Optional.of(List.of()))){
      var ts= ((Signature)r.section).text();
      var result= ts.subList(IntStream.range(0, ts.size()).filter(i -> ts.get(i).is("≝") || ts.get(i).is("≡")).max().getAsInt() + 1, ts.size());
      return "not("+world.text(left)+" ≡ "+printer.text(result.stream().map(t -> t instanceof Token.Meta m ? new Token.Wild(m.nonTerminal(), m.at()) : t).toList())+")";
    }
    return "not("+text(r, f.example).replace(" ≝ ", " ≡ ")+")";
  }
  private static String kind(String unnamed){ return unnamed.replaceAll("[0-9]+$", ""); }
  private Set<Section> extra;
  private World world;
  private World.Run base;
  ///The Notations that are not used by the changed design.
  private Set<Section> off(Optional<Change> c){ return Stream.concat(c.stream().map(Change::old), changes.stream().filter(x -> !Optional.of(x).equals(c)).map(Change::now)).collect(Collectors.toCollection(HashSet::new)); }
  private static void log(long time, String text){ if (isLog){ System.err.println((System.nanoTime() - time) / 1_000_000_000+"s "+text); } }
  private String at(Change c){ return c.old.block().head().code().source().name()+":"+c.line()+" "+source(c); }
  private String source(Change c){ return (c.isLoss() ? "Notation: "+printer.text(c.old.conclusion()) : "- "+c.old.premises().subList(c.from, c.to).stream().map(p -> p.tokens().isEmpty() ? ".." : printer.text(p.tokens())).collect(Collectors.joining(" "))); }
  ///The arguments of the relation: the design and the changed design have a different answer for this text, or the same one.
  private record Differences(List<List<Txt>> all, int same, int unknown){}
  private static final int enough= 300;
  private Finding one(Change c){
    var relation= world.of(c.old);
    if (!c.swap.isEmpty() && findings.stream().anyMatch(f -> f.change.old == c.old && f.change.isLoss() && f.kind == Answer.Unnoticed)){ return new Finding(c, relation, Answer.Unknown, List.of(), 0, "lost"); }
    var run= world.run(off(Optional.of(c)));
    spent = 0;
    run.engine.values.share(base.engine.values);
    var found= c.isLoss() ? lost(run, c, relation) : news(c, relation);
    if (found.all.isEmpty()){ return new Finding(c, relation, found.unknown == 0 && found.same >= enough && c.swap.isEmpty() ? Answer.Same : Answer.Unknown, List.of(), found.same, "same "+found.same+", unknown "+found.unknown); }
    var by= noticed(run, c, relation, found.all);
    if (!by.isEmpty()){ return new Finding(c, relation, Answer.Noticed, found.all.getFirst(), 0, by+" "+text(relation, found.all.getFirst())); }
    var old= findings.stream().filter(f -> f.kind == Answer.Unnoticed && f.relation == relation).map(Finding::example).filter(a -> isDifferent(run, c, relation, a)).findFirst();
    var example= old.orElseGet(() -> simple(run, c, relation, found.all.getFirst()));
    return new Finding(c, relation, Answer.Unnoticed, example, 0, "UNNOTICED "+text(relation, example));
  }
  private boolean isDifferent(World.Run run, Change c, Relation r, List<Txt> a){ return holds(base, r, a).equals(Optional.of(c.isLoss())) && holds(run, r, a).equals(Optional.of(!c.isLoss())); }
  ///The same example with different small numbers, and with the characters that the design names.
  private List<Txt> simple(World.Run run, Change c, Relation r, List<Txt> a){
    var isResult= r.isDirect && c.isLoss();
    var res= a;
    var inputs= isResult ? a.subList(0, a.size() - 1) : a;
    for (var x : inputs.stream().flatMap(t -> t.characters.stream()).distinct().toList()){
      var used= res.stream().flatMap(t -> t.characters.stream()).toList();
      var others= base.engine.values.isUnnamed(x) ? Stream.concat(world.design.named.getOrDefault(kind(x), Set.of()).stream().sorted(), IntStream.range(1, 5).mapToObj(i -> kind(x)+i)).filter(n -> !used.contains(n)).takeWhile(n -> !n.equals(x)) : Builtin.isInteger(Txt.of(x)) ? Stream.of("1", "2", "3", "4", "0").filter(n -> !used.contains(n)) : Stream.<String>of();
      var now= res;
      res = others.flatMap(n -> renamed(r, now, x, n, isResult).stream()).filter(n -> isDifferent(run, c, r, n)).findFirst().orElse(now);
    }
    return res;
  }
  ///The arguments are texts of their nonterminals, also for the Well formedness lines.
  private boolean isFormed(Relation r, List<Txt> a){
    world.on(base);
    return r.isNonTerminal() || base.engine.decide(1_000_000, () -> base.engine.areHoles(r, a)).orElse(false);
  }
  private Optional<List<Txt>> renamed(Relation r, List<Txt> a, String from, String to, boolean isResult){
    var res= a.stream().map(t -> new Txt(t.characters.stream().map(y -> y.equals(from) ? to : y).toList())).toList();
    if (!isFormed(r, res)){ return Optional.empty(); }
    if (!isResult){ return Optional.of(res); }
    var inputs= res.subList(0, res.size() - 1);
    return result(r, inputs).map(x -> Stream.concat(inputs.stream(), Stream.of(x)).toList());
  }
  private Optional<Txt> result(Relation r, List<Txt> inputs){
    world.on(base);
    var res= new ArrayList<Txt>();
    base.engine.decide(100_000, () -> base.engine.solve(new Engine.Goal(r, Stream.concat(inputs.stream(), Stream.of(Txt.unknown)).toList())).answers.stream().map(List::getLast).allMatch(res::add));
    return res.stream().findFirst();
  }
  ///Every random input of the operation has a result.
  private boolean isTotal(Relation r){
    world.on(base);
    base.engine.values.height = 3;
    var inputs= IntStream.range(0, 300).mapToObj(_ -> r.holes.stream().limit(r.holes.size() - 1).map(h -> base.engine.values.random(h, Env.empty)).toList()).distinct().filter(a -> base.engine.decide(50_000, () -> base.engine.areHoles(r, Stream.concat(a.stream(), Stream.of(Txt.unknown)).toList())).orElse(false)).toList();
    return inputs.size() >= 5 && inputs.stream().allMatch(a -> result(r, a).isPresent());
  }
  private static int size(List<Txt> arguments){ return arguments.stream().mapToInt(Txt::size).sum(); }
  ///Half of them are the smallest ones, and half are spread over the other ones.
  private static List<List<Txt>> pick(Collection<List<Txt>> all, int size){
    var sorted= all.stream().sorted(smallest).toList();
    if (sorted.size() <= size){ return sorted; }
    var half= size / 2;
    return Stream.concat(sorted.stream().limit(half), IntStream.range(0, half).mapToObj(i -> sorted.get(half + (int)((long)i * (sorted.size() - half) / half)))).toList();
  }
  private static final Comparator<List<Txt>> smallest= Comparator.<List<Txt>>comparingInt(Unnoticed::size).thenComparing(a -> a.stream().mapToInt(t -> t.toString().length()).sum()).thenComparing(List::toString);
  private Differences news(Change c, Relation relation){
    world.on(base);
    var all= rules.get(c).stream().map(base.stories::get).filter(s -> s != null).toList();
    var res= differences(all, relation);
    if (!res.all.isEmpty() || res.unknown > 0){ return res; }
    all.forEach(s -> vary(c, s));
    all.forEach(Search::again);
    var varied= differences(all, relation);
    if (!varied.all.isEmpty()){ return varied; }
    if (res.same >= enough){ return res; }
    ///The other lines can imply the line: then only the Story with no negation has examples.
    var both= Stream.concat(all.stream(), plains.get(c).stream().map(base.stories::get).filter(s -> s != null)).toList();
    both.forEach(s -> s.run(base.sampler, 300_000));
    both.forEach(Search::again);
    return differences(both, relation);
  }
  ///Tries the known examples after replacing one text with another one where two characters are swapped: for example, the same fields in another order.
  private void vary(Change c, Search s){
    var conclusion= c.old.conclusion();
    var names= conclusion.stream().limit(equality(conclusion) == -1 ? conclusion.size() : equality(conclusion)).flatMap(t -> t instanceof Token.Meta m ? Stream.of(m.nonTerminal()+"'".repeat(m.primes())+(m.index().isEmpty() ? "" : "#"+m.index())) : Stream.of()).collect(Collectors.toSet());
    var examples= new ArrayList<>(s.examples.stream().map(e -> new TreeMap<>(e.values())).peek(e -> e.keySet().retainAll(names)).distinct().sorted(Comparator.comparing(TreeMap::toString)).toList());
    Collections.shuffle(examples, new Random(0));
    examples.stream().flatMap(e -> e.keySet().stream().flatMap(k -> new Env(e).with(k.replaceAll("['#].*", "")).stream().flatMap(v -> swaps(v).limit(1)).map(x -> new Env(e).with(k, x)))).limit(10_000).takeWhile(_ -> s.all().isEmpty()).forEach(e -> s.run(base.sampler, e));
  }
  private static Stream<Txt> swaps(Txt t){
    var names= IntStream.range(0, t.size()).filter(i -> t.characters.get(i).matches("[a-z][a-zA-Z0-9]*")).boxed().toList();
    return names.stream().flatMap(i -> names.stream().filter(j -> i < j && !t.characters.get(i).equals(t.characters.get(j))).map(j -> {
      var res= new ArrayList<>(t.characters);
      Collections.swap(res, i, j);
      return new Txt(List.copyOf(res));
    }));
  }
  private Differences differences(List<Search> all, Relation relation){
    var broken= pick(all.stream().flatMap(s -> s.all().stream()).map(b -> arguments(relation, b)).flatMap(Optional::stream).distinct().toList(), 300).stream().filter(a -> isFormed(relation, a)).toList();
    return new Differences(broken, all.stream().mapToInt(s -> s.examples.size() - s.unknown).sum(), all.stream().mapToInt(s -> s.unknown).sum());
  }
  private Differences lost(World.Run run, Change c, Relation relation){
    var rules= world.all.get(relation).stream().filter(r -> world.origin.get(r.section()) == c.old).toList();
    var found= new ArrayList<List<Txt>>();
    var known= new int[2];
    world.on(base);
    var examples= base.sampler.samples(relation).stream().sorted(smallest).filter(a -> base.engine.decide(50_000, () -> rules.stream().anyMatch(r -> !base.engine.matching(r, a).isEmpty())).orElse(false)).limit(600).toList();
    for (var a : examples){
      var holds= holds(run, relation, a);
      if (holds.equals(Optional.of(false))){ found.add(a); }
      if (found.size() == 200 || spent > most){ break; }
      known[holds.isEmpty() ? 1 : 0] += 1;
    }
    return new Differences(found, known[0] - found.size(), known[1]);
  }
  ///The steps used to compare the texts of the two designs, for one change.
  private long spent= 0;
  private static final long most= 10_000_000;
  private Optional<Boolean> holds(World.Run run, Relation r, List<Txt> arguments){
    world.on(run);
    var before= run.engine.fuel;
    var res= run.engine.decide(200_000, () -> !run.engine.solve(new Engine.Goal(r, arguments)).answers.isEmpty());
    spent += before - run.engine.fuel;
    return res;
  }
  ///The relations that depend on this one.
  private List<Relation> changed(Relation r){ return world.design.relations.stream().filter(x -> { var all= new LinkedHashSet<Relation>(); world.uses(x, all); return all.contains(r); }).toList(); }
  ///The samples of the design are good guesses for the changed design.
  private void seed(World.Run run, Relation relation, List<List<Txt>> news){
    var changed= changed(relation);
    for (var r : world.design.relations){
      var all= List.copyOf(base.sampler.samples(r));
      if (r == relation){ run.sampler.samples(r).addAll(pick(news, 30)); }
      run.sampler.samples(r).addAll(changed.contains(r) ? pick(all, 30) : all);
    }
  }
  ///The Story that has another answer, or nothing.
  private String noticed(World.Run run, Change c, Relation relation, List<List<Txt>> found){
    world.on(run);
    if (found.stream().anyMatch(x -> isAmbiguous(run, relation, x))){ return "two results"; }
    var stories= run.stories.values().stream().filter(s -> !extra.contains(s.origin) && world.uses(s).contains(relation)).toList();
    var again= stories.stream().filter(s -> isNoticed(base.stories.get(s.origin), s)).findFirst();
    if (again.isPresent()){ return "again by "+line(again.get()); }
    seed(run, relation, c.isLoss() ? List.of() : found);
    var all= Stream.concat(run.preface.stream().filter(s -> relation.isEquality), stories.stream()).toList();
    var used= all.stream().flatMap(s -> world.uses(s).stream()).collect(Collectors.toSet());
    var changed= changed(relation).stream().filter(used::contains).toList();
    var news= new HashMap<Relation,LinkedHashSet<List<Txt>>>(Map.of(relation, new LinkedHashSet<>(found)));
    for (int round= 1; round <= 3 && !stories.isEmpty(); round += 1){
      run.sampler.grow(1 + round, 10_000, changed);
      for (var r : changed){ news.computeIfAbsent(r, _ -> new LinkedHashSet<>(different(run, r))); }
      world.on(run);
      if (round == 3){ propagate(run, changed, news); }
      for (var s : stories){
        for (var call : Stream.concat(s.facts.stream(), s.afters.stream()).flatMap(p -> calls(p)).filter(x -> changed.contains(x.relation())).toList()){
          var starts= news.get(call.relation()).stream().flatMap(as -> run.engine.matching(call.arguments(), as, Env.empty).stream()).limit(200).toList();
          for (var e : starts){ s.run(run.sampler, e); }
          if (s.broken().isPresent()){ return "target "+round+" by "+line(s); }
        }
      }
      for (var s : all){
        s.run(run.sampler, s.isPredefined() ? 100_000 : (round == 3 ? 3_000_000 : 500_000) / stories.size());
        if (s.broken().isPresent()){ return "search "+round+" by "+line(s); }
      }
      var empty= stories.stream().filter(s -> !base.stories.get(s.origin).examples.isEmpty() && s.examples.isEmpty() && !isLeft(base.stories.get(s.origin), s)).findFirst();
      if (empty.isPresent()){ return "empty by "+line(empty.get()); }
    }
    return "";
  }
  ///Adds the texts that differ because of a premise that differs.
  private void propagate(World.Run run, List<Relation> changed, Map<Relation,LinkedHashSet<List<Txt>>> news){
    for (var r : changed){
      for (var from : List.of(run, base)){
        world.on(from);
        var texts= r.rules.stream().flatMap(rule -> rule.premises().stream().flatMap(p -> calls(p)).filter(x -> news.containsKey(x.relation())).flatMap(x -> List.copyOf(news.get(x.relation())).stream().limit(20).flatMap(as -> from.engine.matching(x.arguments(), as, Env.empty).stream().limit(3)).flatMap(e -> from.sampler.derived(rule, e).stream()))).distinct().sorted(smallest).limit(50).toList();
        var other= from == run ? base : run;
        texts.stream().filter(a -> isFormed(r, a) && holds(other, r, a).equals(Optional.of(false))).forEach(news.get(r)::add);
      }
    }
    world.on(run);
  }
  private static Stream<examples.Premise.Call> calls(examples.Premise p){ return p instanceof examples.Premise.Not n ? calls(n.body()) : Sampler.calls(p).stream(); }
  ///Texts of a relation that depends on the change, where the two designs differ.
  private List<List<Txt>> different(World.Run run, Relation r){
    var news= pick(run.sampler.samples(r), 300).stream().takeWhile(_ -> spent < 3 * most).filter(a -> holds(base, r, a).equals(Optional.of(false))).limit(100);
    var lost= pick(base.sampler.samples(r), 300).stream().takeWhile(_ -> spent < 3 * most).filter(a -> holds(run, r, a).equals(Optional.of(false))).limit(100);
    return Stream.concat(news, lost).toList();
  }
  ///Then a Story of the common preface does not hold.
  private static boolean isAmbiguous(World.Run run, Relation r, List<Txt> arguments){
    if (!r.isDirect){ return false; }
    var goal= new Engine.Goal(r, Stream.concat(arguments.subList(0, arguments.size() - 1).stream(), Stream.of(Txt.unknown)).toList());
    return run.engine.decide(100_000, () -> run.engine.solve(goal).answers.stream().map(List::getLast).anyMatch(x -> run.engine.decide(50_000, () -> run.engine.interchange.holds(x, arguments.getLast())).equals(Optional.of(false)))).orElse(false);
  }
  private static String line(Search s){ return (s.isPredefined() ? "preface " : s.origin.block().head().code().source().name()+":")+(s.origin.block().head().code().line() + 1); }
  private static Optional<List<Txt>> arguments(Relation r, Search.Broken b){
    return switch(b.after()){
      case examples.Premise.Text t -> t.calls().stream().filter(c -> c.relation() == r).findFirst().map(c -> c.arguments().stream().map(a -> Pat.build(a, b.env()).get()).toList());
      case examples.Premise.Equal e -> e.left().calls().stream().filter(c -> c.relation() == r).findFirst().map(c -> Stream.concat(c.arguments().stream(), Stream.of(e.right().text())).map(a -> Pat.build(a, b.env()).get()).toList());
      default -> Optional.empty();
    };
  }
  ///A known example of the Story has another answer in the changed design. When a Story has only one example, that answer can also be not decided.
  private static boolean isNoticed(Search old, Search now){
    if (old.examples.size() == 1 && old.unknown == 0){ return !known(old, now).anyMatch(e -> now.afters.stream().allMatch(p -> now.engine().decide(p, e).equals(Optional.of(true)))); }
    return known(old, now).anyMatch(e -> now.afters.stream().anyMatch(p -> now.engine().decide(p, e).equals(Optional.of(false))));
  }
  private static boolean isLeft(Search old, Search now){ return known(old, now).findAny().isPresent(); }
  ///The examples of the Story that satisfy its facts in the changed design too.
  private static Stream<Env> known(Search old, Search now){
    return old.examples.stream().sorted(Comparator.comparingInt(Env::size).thenComparing(e -> new TreeMap<>(e.values()).toString())).filter(e -> now.facts.stream().allMatch(p -> now.engine().decide(p, e).orElse(false)));
  }
}
