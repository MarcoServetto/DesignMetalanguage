package forms;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import message.DesignErrors.Collector;
import model.Cond;
import model.Design;
import model.Kind;
import model.Line;
import model.Section;
import model.Source;
import model.Section.*;
import model.Table;
import model.Token;
import parser.Brackets;
import parser.Conditions;
import parser.Lexer;
import parser.Sequences;
import printer.Printer;

///Prints a design with no syntactic sugar.
public final class PrintDesugared{
  static void main(String[] args){ main.Folder.run(args, PrintDesugared::of); }
  public static String of(Design d){
    return files(d).entrySet().stream().map(e -> "//file "+e.getKey().source().name()+"\n\n"+e.getValue().stream().map(Piece::text).collect(Collectors.joining("\n\n"))).collect(Collectors.joining("\n\n"));
  }
  ///One section with no sugar, and the section that it comes from.
  public record Piece(Section origin, String text){}
  public static Map<Design.File,List<Piece>> files(Design d){
    CheckForms.of(d);
    var sugar= new PrintDesugared(d);
    var res= new LinkedHashMap<Design.File,List<Piece>>();
    d.files().forEach(f -> res.put(f, sugar.file(f)));
    return res;
  }
  private final CheckForms forms;
  private final Lexer lexer;
  private final Printer printer;
  private final List<Section> all;
  private final Set<String> done= new HashSet<>();
  private PrintDesugared(Design d){
    all = d.files().stream().flatMap(f -> f.sections().stream()).toList();
    forms = new CheckForms(d, Stream.concat(d.preface().sections().stream(), all.stream()).toList(), new Collector());
    lexer = new Lexer(new Table(new HashMap<>(d.table().names())));
    printer = new Printer(lexer);
  }
  private List<Piece> file(Design.File f){
    var pieces= new ArrayList<Piece>();
    Signature last= null;
    var start= 0;
    for (var s : f.sections()){
      if (s instanceof Signature g){ last = g; }
      var isAccept= s.block().kind() == Kind.AcceptStory;
      if (!isAccept){ start = pieces.size(); }
      var res= new ArrayList<String>();
      switch(s){
        case Grammar g -> grammar(res, g);
        case WellFormedness w -> wellFormedness(res, w);
        case Notation n -> notations(res, n, last);
        case Story t -> stories(res, t);
        case Plain _, Declaration _, Signature _, Todo _ -> res.add(printer.section(s));
      }
      for (var t : res){
        var isBefore= isAccept && t.lines().noneMatch(l -> l.startsWith(s.block().kind().keyword));
        pieces.add(isBefore ? start : pieces.size(), new Piece(s, t));
        start += isBefore ? 1 : 0;
      }
    }
    return pieces;
  }
  private void grammar(List<String> res, Grammar g){
    var namings= g.rules().stream().filter(r -> r instanceof Naming).toList();
    if (!namings.isEmpty()){ res.add(printer.section(new Grammar(g.block(), namings))); }
    g.rules().forEach(r -> { if (r instanceof Productions p && done.add(p.nonTerminal())){ signature(res, p.nonTerminal()); } });
  }
  ///The conditions on a grammar of the preface stay.
  private void wellFormedness(List<String> res, WellFormedness w){
    var others= w.constraints().stream().filter(c -> productions(c.nonTerminal()).isEmpty()).toList();
    if (!others.isEmpty()){ res.add(printer.section(new WellFormedness(w.block(), others))); }
  }
  private List<Productions> productions(String nonTerminal){
    var rules= all.stream().<Rule>flatMap(s -> s instanceof Grammar g ? g.rules().stream() : Stream.of());
    return rules.<Productions>flatMap(r -> r instanceof Productions p && p.nonTerminal().equals(nonTerminal) ? Stream.of(p) : Stream.of()).toList();
  }
  ///All the productions of a nonterminal, with the conditions of the Well formedness lines repeating each production.
  private void signature(List<String> res, String nonTerminal){
    res.add("Signature "+nonTerminal+": Character1 .. Charactern");
    var constraints= all.stream().<Constraint>flatMap(s -> s instanceof WellFormedness w ? w.constraints().stream() : Stream.of()).filter(c -> c.nonTerminal().equals(nonTerminal)).toList();
    productions(nonTerminal).stream().flatMap(p -> p.alternatives().stream()).forEach(a -> {
      var rows= constraints.stream().filter(c -> printer.text(c.production()).equals(printer.text(a))).map(Row::of).toList();
      res.addAll(notations("Notation:", a, List.of(), rows, true));
    });
  }
  private void notations(List<String> res, Notation n, Signature last){
    var isReplaced= n.block().kind() == Kind.Notation;
    var shapes= isReplaced ? List.of(forms.shape(last.block(), last.text())) : List.<Shape>of();
    var texts= notations(n.block().kind().keyword+":", n.conclusion(), shapes, n.premises().stream().map(Row::of).toList(), isReplaced);
    if (texts.isEmpty()){ return; }
    res.add(commented(n.block().head(), texts.getFirst()));
    res.addAll(texts.subList(1, texts.size()));
  }
  private static String commented(Line head, String text){
    var lines= new ArrayList<>(head.above());
    lines.addAll(text.lines().toList());
    lines.set(head.above().size(), (lines.get(head.above().size())+" "+head.comment()).strip());
    return String.join("\n", lines);
  }
  ///One Notation for each choice of an alternative of every "or".
  private List<String> notations(String keyword, List<Token> conclusion, List<Shape> shapes, List<Row> rows, boolean isReplaced){
    var or= IntStream.range(0, rows.size()).filter(i -> Row.isAlone(rows, i) && isOr(rows.get(i))).boxed().findFirst();
    if (or.isPresent()){
      return alternatives(rows.get(or.get()).tokens()).stream().flatMap(ts -> notations(keyword, conclusion, shapes, Row.set(rows, or.get(), rows.get(or.get()).with(ts)), isReplaced).stream()).toList();
    }
    var scope= new Scope(lexer, Stream.concat(conclusion.stream(), IntStream.range(0, rows.size()).boxed().flatMap(i -> free(rows, i))));
    var lines= new ArrayList<Row>();
    for (var u : units(IntStream.range(0, rows.size()).boxed().flatMap(i -> forall(scope, rows, i).stream()).toList())){
      var res= unit(scope, u, isReplaced);
      res.equalities.forEach(e -> lines.add(Row.of(0, "", e)));
      lines.addAll(split(u, res.result));
    }
    var res= new Desugar(scope, conclusion, OptionalInt.empty(), Stream.concat(forms.parts(conclusion, shapes).stream(), wilds(conclusion)).toList());
    res.equalities.forEach(e -> lines.add(Row.of(0, "", e)));
    return List.of(keyword+" "+printer.text(res.result)+(lines.isEmpty() ? "" : " where:")+lines.stream().map(r -> "\n"+line(r, "-")).collect(Collectors.joining()));
  }
  private static boolean isOr(Row r){ return Conditions.premise(r.tokens()) instanceof Cond.Or o && o.separators().stream().allMatch(t -> t.is("or")); }
  private static List<List<Token>> alternatives(List<Token> ts){
    var ors= Stream.of(IntStream.of(-1), IntStream.range(0, ts.size()).filter(i -> ts.get(i).is("or")), IntStream.of(ts.size())).flatMapToInt(i -> i).boxed().toList();
    return IntStream.range(1, ors.size()).mapToObj(i -> ts.subList(ors.get(i - 1) + 1, ors.get(i))).toList();
  }
  private static Optional<Cond.Forall> expanded(List<Row> rows, int i){
    return Row.isAlone(rows, i) && Conditions.premise(rows.get(i).tokens()) instanceof Cond.Forall f ? Optional.of(f) : Optional.empty();
  }
  ///The element of a "forall" is not used by the other lines.
  private static Stream<Token> free(List<Row> rows, int i){ return rows.get(i).tokens().stream().filter(t -> expanded(rows, i).filter(f -> t.is(f.element().text())).isEmpty()); }
  ///A "forall" alone becomes the elements of its set and one condition for each element.
  private List<Row> forall(Scope scope, List<Row> rows, int i){
    var row= rows.get(i);
    if (expanded(rows, i).isEmpty()){ return List.of(row); }
    var f= expanded(rows, i).get();
    var name= scope.fresh(f.element().nonTerminal());
    var bound= scope.freshIndex();
    var set= f.set().tokens();
    var body= row.tokens().subList(3 + set.size() + 1, row.tokens().size());
    var elements= scope.tokens((forms.isSet(set) ? "=" : "≡")+" {"+name+"1 ,.., "+Scope.indexed(name, bound)+"}");
    return List.of(row.with(Stream.concat(set.stream(), elements.stream()).toList()),
      Row.of(0, "", instance(scope, body, f.element(), name+"1")), Row.of(0, "", List.of()), Row.of(0, "", instance(scope, body, f.element(), Scope.indexed(name, bound))));
  }
  private static List<Token> instance(Scope scope, List<Token> body, Token.Meta element, String name){
    return body.stream().map(t -> t.is(element.text()) ? scope.tokens(name).getFirst() : t).toList();
  }
  ///A line, or two lines with a ".." between them.
  private static List<List<Row>> units(List<Row> rows){
    var res= new ArrayList<List<Row>>();
    for (int i= 0; i < rows.size(); i += 1){
      var isSequence= i + 1 < rows.size() && rows.get(i + 1).isDots();
      res.add(rows.subList(i, isSequence ? i + 3 : i + 1));
      if (isSequence){ i += 2; }
    }
    return res;
  }
  private Desugar unit(Scope scope, List<Row> unit, boolean isReplaced){
    var ts= unit.stream().flatMap(r -> r.isDots() ? Stream.of(new Token.Seq("", unit.getFirst().tokens().getFirst().at())) : r.tokens().stream()).toList();
    return new Desugar(scope, ts, unit.size() == 1 ? OptionalInt.empty() : OptionalInt.of(ts.size() / 2), unit.stream().filter(r -> !r.isDots()).flatMap(r -> parts(r, isReplaced).map(p -> r == unit.getFirst() ? p : p.shift(r.tokens().size() + 1))).toList());
  }
  private static List<Row> split(List<Row> unit, List<Token> ts){
    if (unit.size() == 1){ return List.of(unit.getFirst().with(ts)); }
    var size= ts.size() / 2;
    return List.of(unit.getFirst().with(ts.subList(0, size)), unit.get(1), unit.getLast().with(ts.subList(size + 1, ts.size())));
  }
  private Stream<Desugar.Part> parts(Row r, boolean isReplaced){
    var condition= r.isAction() ? new Cond.Text(r.tokens()) : Conditions.premise(r.tokens());
    var shapes= forms.shapes(r.keyword());
    return switch(condition){
      case Cond.Text t -> Stream.concat(isReplaced ? forms.parts(t.tokens(), shapes).stream() : Stream.of(), wilds(r.tokens()));
      case Cond.Not n -> isReplaced && n.body() instanceof Cond.Text x ? forms.parts(x.tokens(), shapes).stream().map(p -> p.shift(2)).filter(p -> r.tokens().subList(p.from(), p.to()).stream().noneMatch(t -> t instanceof Token.Wild)) : Stream.of();
      case Cond.Same _, Cond.Different _, Cond.Or _ -> wilds(r.tokens());
      case Cond.Forall _, Cond.Dots _ -> Stream.of();
    };
  }
  ///A wildcard inside "not(..)" means every text.
  private static boolean isInNot(List<Token> before){ return before.stream().filter(t -> t.is("not") || t.is("or") || t.is("or..or")).reduce((_, b) -> b).filter(t -> t.is("not")).isPresent(); }
  private static Stream<Desugar.Part> wilds(List<Token> ts){
    return IntStream.range(0, ts.size()).boxed().flatMap(i -> ts.get(i) instanceof Token.Wild w && !isInNot(ts.subList(0, i)) ? Stream.of(new Desugar.Part(i, i + 1, List.of(new Token.Meta(w.nonTerminal(), 0, "", w.at())), true)) : Stream.of());
  }
  private String line(Row r, String start){
    return r.above().stream().map(l -> l+"\n").collect(Collectors.joining())+(start+" "+(r.isDots() ? ".." : printer.text(r.tokens()))+" "+r.comment()).strip();
  }
  private Stream<String> lines(Row r, char stage){
    var during= r.during().stream().flatMap(l -> Stream.concat(l.above().stream(), Stream.of(Printer.during(l, stage))));
    return Stream.concat(Stream.of(line(r, stage+(r.isDots() ? "" : " "+r.keyword()))), during);
  }
  private record Tale(List<Token> head, List<Row> rows){}
  private void stories(List<String> res, Story t){
    var scope= new Scope(lexer, Stream.concat(Stream.of(t.head()), t.steps().stream().map(Step::tokens)).flatMap(List::stream));
    var head= t.head().stream().map(x -> x instanceof Token.Wild w ? scope.tokens(scope.fresh(w.nonTerminal())).getFirst() : x).toList();
    var first= new Tale(head, t.steps().stream().map(Row::of).map(r -> r.isAction() ? defined(res, t, scope, r) : r).toList());
    var tales= new ArrayList<>(List.of(first.head.isEmpty() ? first : propagated(first)));
    tales.addAll(first.head.isEmpty() ? List.of() : failures(first));
    for (int i= 0; i < tales.size(); i += 1){
      while (tales.get(i).rows.stream().anyMatch(r -> r.keyword().equals("action require"))){ required(res, tales, i); }
    }
    for (var tale : tales){
      var isFirst= tale == tales.getFirst();
      var keyword= t.block().kind().keyword+(tale.head.isEmpty() ? "" : " "+printer.text(tale.head))+":";
      var rejected= t.rejected().stream().filter(_ -> isFirst).flatMap(l -> Stream.concat(l.above().stream(), Stream.of((l.code().text()+" "+l.comment()).strip())));
      var text= Stream.of(Stream.of(keyword), rejected, lines(res, tale)).flatMap(s -> s).collect(Collectors.joining("\n"));
      res.add(isFirst ? commented(t.block().head(), text) : text);
    }
  }
  private static Tale propagated(Tale t){ return new Tale(t.head, t.rows.stream().map(r -> r.keyword().equals("action propagate") ? r.as(r.stage(), "action") : r).toList()); }
  private static List<Token> join(List<Token> a, List<Token> b){ return Stream.concat(a.stream(), b.stream()).toList(); }
  ///One Define for each error that an "action propagate" can give. An action that can not throw gives none.
  private List<Tale> failures(Tale t){
    var res= new ArrayList<Tale>();
    var scope= new Scope(lexer, Stream.concat(Stream.of(t.head), t.rows.stream().map(Row::tokens)).flatMap(List::stream));
    for (int i= 0; i < t.rows.size(); i += 1){
      var r= t.rows.get(i);
      if (!r.keyword().equals("action propagate")){ continue; }
      var call= r.tokens().subList(0, Brackets.outside(r.tokens(), "returns").getAsInt());
      var before= propagated(t).rows.subList(0, i).stream().map(Row::bare).toList();
      if (forms.canThrow(r.tokens())){
        var error= scope.tokens(scope.fresh("Symbol"));
        res.add(new Tale(CheckForms.throwing(t.head, error), Row.add(before, Row.of(r.stage(), "action", CheckForms.throwing(r.tokens(), error)))));
      }
      if (r.undefinedError().isEmpty()){ continue; }
      var isLastFact= !before.isEmpty() && before.getLast().keyword().endsWith("fact");
      var undefined= Row.of(isLastFact ? before.getLast().stage() : r.stage(), "fact", scope.tokens("not(hasOutcome("+printer.text(call)+"))"));
      res.add(new Tale(CheckForms.throwing(t.head, r.undefinedError().get()), Row.add(before, undefined)));
    }
    return res;
  }
  ///The first "action require" becomes an "action", and one more Story requires the same outcome.
  private void required(List<String> res, List<Tale> tales, int at){
    var t= tales.get(at);
    var i= IntStream.range(0, t.rows.size()).filter(j -> t.rows.get(j).keyword().equals("action require")).findFirst().getAsInt();
    var r= t.rows.get(i);
    var before= t.rows.subList(0, i).stream().map(Row::bare).toList();
    tales.set(at, new Tale(t.head, Row.set(t.rows, i, r.as(r.stage(), "action"))));
    tales.add(at + 1, new Tale(t.head, Row.add(before, Row.of(r.stage(), "require", outcome(res, t, before, r.tokens())))));
  }
  ///A new metavariable of the outcome needs only one value, so a Terminology gives a name to the whole line.
  private List<Token> outcome(List<String> res, Tale t, List<Row> before, List<Token> written){
    var scope= new Scope(lexer, t.rows.stream().map(Row::tokens).flatMap(List::stream));
    var ts= written.stream().map(x -> x instanceof Token.Wild w ? scope.tokens(scope.fresh(w.nonTerminal())).getFirst() : x).toList();
    var end= Brackets.outcome(ts);
    var line= Row.of(0, "require", ts);
    var given= Row.add(before, line.with(ts.subList(0, end)));
    var used= IntStream.range(0, given.size()).boxed().flatMap(i -> metas(free(given, i))).flatMap(m -> Stream.concat(Stream.of(m.text()), bases(m))).collect(Collectors.toSet());
    var selected= names(scope, List.of(line));
    var fresh= metas(ts.stream()).filter(m -> !used.contains(m.text()) && !(selected.containsKey(m.text()) && bases(m).allMatch(used::contains))).toList();
    if (fresh.isEmpty()){ return ts; }
    fresh.forEach(m -> selected.remove(m.text()));
    selected.values().forEach(m -> used.add(m.text()));
    var row= line.with(renamed(ts, selected));
    var d= unit(scope, List.of(row), true);
    var known= d.arguments().stream().flatMap(a -> metas(a.stream()).allMatch(m -> used.contains(m.text())) ? Stream.of(a) : metas(a.stream()).filter(m -> used.contains(m.text())).map(List::<Token>of));
    var sizes= fresh.stream().flatMap(PrintDesugared::bases).filter(used::contains).map(scope::tokens);
    var indexed= fresh.stream().filter(m -> !m.index().isEmpty()).map(m -> Scope.name(m.nonTerminal(), m.primes())).toList();
    var elements= units(given).stream().flatMap(u -> unit(scope, u, false).arguments().stream()).filter(a -> metas(a.stream()).anyMatch(m -> !m.index().isEmpty() && indexed.contains(Scope.name(m.nonTerminal(), m.primes()))));
    var head= head(res, operation(ts.subList(0, end)), ts.subList(end, ts.size()), Stream.of(known, sizes, elements).flatMap(x -> x).toList());
    res.add("Terminology "+printer.text(head)+":"+facts(d.equalities)+"\n"+line(row.with(d.result), "A fact"));
    return selected(scope, head, selected);
  }
  private static Stream<Token.Meta> metas(Stream<Token> ts){ return ts.flatMap(t -> t instanceof Token.Meta m ? Stream.of(m) : Stream.of()); }
  private static Stream<String> bases(Token.Meta m){ return Stream.of(m.index().split("[+-]")).filter(n -> !n.matches("[0-9]*")); }
  private static String operation(List<Token> call){
    var words= call.stream().filter(t -> t instanceof Token.Char).map(Token::text).filter(t -> t.matches("[$.]?[a-z][a-zA-Z0-9]*"));
    return words.sorted(Comparator.comparing(w -> w.matches("[a-z].*"))).findFirst().orElse("outcome").replaceFirst("[$.]", "");
  }
  private Stream<String> lines(List<String> res, Tale t){
    var scope= new Scope(lexer, Stream.concat(Stream.of(t.head), t.rows.stream().map(Row::tokens)).flatMap(List::stream));
    var isFact= t.rows.getFirst().keyword().endsWith("fact");
    var start= isFact ? t.rows.getFirst().stage() : -1;
    var rows= new ArrayList<Row>();
    var facts= new ArrayList<Row>();
    for (var u : units(t.rows)){
      var unit= unit(scope, u, true);
      var isExistential= !unit.equalities.isEmpty() && (u.getFirst().keyword().equals("require") || u.getFirst().keyword().equals("after"));
      var lines= isExistential ? List.of(u.getFirst().bare().with(terminology(res, scope, u, unit))) : split(u, unit.result);
      if (!isExistential){ unit.equalities.forEach(e -> facts.add(Row.of(start, "fact", e))); }
      var isFirstOfStage= rows.isEmpty() || rows.getLast().stage() < u.getFirst().stage();
      if (u.getFirst().keyword().equals("require") && isFirstOfStage){ rows.add(Row.of(u.getFirst().stage(), "action", scope.tokens("$none"))); }
      lines.forEach(r -> rows.add(r.keyword().equals("require") || (r.isDots() && u.getFirst().keyword().equals("require")) ? r.as(r.stage() + 1, "after") : r));
    }
    rows.addAll((int)rows.stream().filter(r -> r.stage() == start).count(), facts);
    var stages= rows.stream().map(Row::stage).distinct().toList();
    return rows.stream().flatMap(r -> lines(r, (char)('A' + stages.indexOf(r.stage()))));
  }
  ///A line that needs replacements holds if some texts satisfy all the equalities and the line.
  private List<Token> terminology(List<String> res, Scope scope, List<Row> rows, Desugar old){
    var names= names(scope, rows);
    var unit= rows.stream().map(r -> r.with(renamed(r.tokens(), names))).toList();
    var d= names.isEmpty() ? old : unit(scope, unit, true);
    var head= head(res, "exists", d.equalities.getFirst(), d.arguments());
    res.add("Terminology "+printer.text(head)+":"+facts(d.equalities)+split(unit, d.result).stream().map(r -> "\n"+line(r, r.isDots() ? "A" : "A fact")).collect(Collectors.joining()));
    return selected(scope, head, names);
  }
  ///The metavariables selected by an index, and a metavariable with no index for each of them: the new section does not have the whole sequence.
  private static Map<String,Token> names(Scope scope, List<Row> rows){
    var changes= Sequences.changes(rows.stream().map(Row::tokens).toList());
    var res= new LinkedHashMap<String,Token>();
    var selected= rows.stream().flatMap(r -> r.tokens().stream()).filter(t -> t instanceof Token.Meta m && !m.index().matches("[0-9]*") && changes.stream().noneMatch(c -> c.first().is(t.text()) || c.last().is(t.text())));
    selected.forEach(t -> res.computeIfAbsent(t.text(), _ -> scope.tokens(scope.fresh(((Token.Meta)t).nonTerminal())).getFirst()));
    return res;
  }
  private static List<Token> renamed(List<Token> ts, Map<String,Token> names){ return ts.stream().map(t -> names.getOrDefault(t.text(), t)).toList(); }
  private static List<Token> selected(Scope scope, List<Token> head, Map<String,Token> names){
    var old= names.entrySet().stream().collect(Collectors.toMap(e -> e.getValue().text(), e -> scope.tokens(e.getKey()).getFirst()));
    return renamed(head, old);
  }
  ///An operation that needs replacements has no outcome when a replaced text has no result. Its outcomes are the ones of the replaced operation.
  private Row defined(List<String> res, Story t, Scope scope, Row r){
    var names= names(scope, List.of(r));
    var ts= renamed(r.tokens(), names);
    var end= Stream.of("returns", "throws").flatMapToInt(o -> Brackets.outside(ts, o).stream()).min().orElse(ts.size());
    var parts= parts(r.with(ts), true).toList();
    var d= new Desugar(scope, ts.subList(0, end), OptionalInt.empty(), parts.stream().filter(p -> p.to() <= end).toList());
    var inOutcome= parts.stream().filter(p -> p.from() > end && !p.isWild()).max(Comparator.comparing(p -> p.to() - p.from()));
    var isAll= inOutcome.filter(p -> p.from() > end + 1 || p.to() < ts.size() || p.result().size() > 1).isEmpty();
    if (d.equalities.isEmpty() || !isAll){ return r; }
    var head= head(res, "$with", d.equalities.getFirst(), d.arguments());
    var form= inOutcome.map(p -> ((Token.Meta)p.result().getFirst()).nonTerminal()).orElse("Symbol");
    var outcomes= end == ts.size() ? List.of(List.<Token>of()) : Stream.of("returns", "throws").map(o -> scope.tokens(o+" "+scope.fresh(ts.get(end).is(o) ? form : "Symbol"))).filter(o -> forms.isPossible(join(d.result, o), "action")).toList();
    for (var o : outcomes){
      forms.define(t.block(), join(head, o));
      res.add("Define "+printer.text(join(head, o))+":"+facts(d.equalities)+"\nB action "+printer.text(join(d.result, o)));
    }
    return r.with(join(selected(scope, head, names), r.tokens().subList(end, ts.size())));
  }
  private String facts(List<List<Token>> equalities){ return equalities.stream().map(e -> "\n"+(e.isEmpty() ? "A .." : "A fact "+printer.text(e))).collect(Collectors.joining()); }
  ///A new character, and its arguments.
  private List<Token> head(List<String> res, String prefix, List<Token> named, List<List<Token>> all){
    var word= named.stream().filter(t -> t instanceof Token.Char).map(Token::text).filter(t -> t.matches("[a-zA-Z][a-zA-Z0-9]*")).findFirst().orElse("result");
    var end= word.substring(0, 1).toUpperCase(Locale.ROOT)+word.substring(1);
    var name= IntStream.iterate(1, i -> i + 1).mapToObj(i -> prefix+(i == 1 ? "" : i)+end).filter(n -> !lexer.table().names().containsKey(n)).findFirst().get();
    lexer.table().names().put(name, new Table.Declared(Table.Role.Character, named.getFirst().at()));
    res.add("Characters: "+name);
    var arguments= all.stream().map(printer::text).distinct().collect(Collectors.joining(","));
    return lexer.of(Source.of("", name+(arguments.isEmpty() ? "" : "("+arguments+")")).line(0));
  }
}
