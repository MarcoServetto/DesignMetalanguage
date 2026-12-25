package advice;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import forms.CheckForms;
import forms.Desugared;
import model.Block;
import model.Cond;
import model.Kind;
import model.Section;
import model.Section.*;
import model.Table;
import model.Token;
import parser.Brackets;
import printer.Printer;

///What a design defines, and what uses it. A name is a nonterminal, the text of a Signature, or the characters of an operation or of a Terminology.
final class Uses{
  final Map<String,LinkedHashSet<Section>> names= new LinkedHashMap<>();
  ///The Todos and the Defines that are in no Story, when the Stories use their name, and the sections they come from.
  final Map<Section,Section> untold;
  ///The operations that a Story does just before a line "after" about something.
  final Set<String> observed;
  private final Map<String,Set<String>> used= new HashMap<>();
  private final Set<String> byStories= new LinkedHashSet<>();
  private final Set<String> bySaying= new LinkedHashSet<>();
  private final Map<Block,String> owners= new HashMap<>();
  ///The characters that the design declares, in the name of each Signature, operation and Terminology.
  private final Map<String,List<String>> words= new HashMap<>();
  final CheckForms forms;
  private final Desugared plain;
  private final Printer printer;
  private final Table table;
  Uses(Desugared plain, Printer printer){
    this.plain = plain;
    this.printer = printer;
    table = plain.design().table();
    forms = CheckForms.reading(plain.design());
    var last= "";
    for (var e : plain.origin().entrySet()){
      if (e.getKey() instanceof Signature g){ last = g.block().name().isEmpty() ? printer.text(g.text()) : g.block().name().text(); }
      var name= switch(e.getValue()){
        case Story _, Todo _ -> name(e.getValue());
        case Signature _, Notation _, Grammar _ when !(e.getKey() instanceof Grammar) -> last;
        default -> "";
      };
      if (name.isEmpty()){ continue; }
      names.computeIfAbsent(name, _ -> new LinkedHashSet<>()).add(e.getValue());
      owners.put(e.getKey().block(), name);
      var head= e.getKey() instanceof Signature g ? g.text() : tokens(e.getValue());
      words.putIfAbsent(name, CheckForms.name(head).stream().map(Token::text).filter(table::isOwn).toList());
    }
    plain.design().preface().sections().stream().filter(s -> s instanceof Story).forEach(s -> byStories.addAll(uses(s).toList()));
    plain.origin().keySet().forEach(s -> user(s).addAll(uses(s).filter(n -> !n.equals(owners.get(s.block()))).toList()));
    plain.origin().entrySet().stream().filter(e -> e.getValue() instanceof Story t && t.head().isEmpty() && isRequiring(t)).forEach(e -> bySaying.addAll(uses(e.getKey()).toList()));
    var heads= plain.origin().keySet().stream().filter(s -> !owners.containsKey(s.block()) || is(owners.get(s.block()), Kind.Terminology)).map(Uses::shown).flatMap(this::heads).collect(Collectors.toSet());
    observed = plain.origin().keySet().stream().flatMap(s -> s instanceof Story t && t.head().isEmpty() ? observed(t) : Stream.of()).filter(owners::containsKey).map(owners::get).collect(Collectors.toSet());
    var told= told();
    var cases= plain.origin().entrySet().stream().filter(e -> isOperation(e.getValue()) && told.contains(name(e.getValue())) && name(e.getKey()).equals(name(e.getValue()))).toList();
    var failing= cases.stream().filter(e -> isError(e.getKey()) && (!isPropagated(e) || heads.contains(e.getKey().block()))).map(e -> name(e.getKey())).collect(Collectors.toCollection(LinkedHashSet::new));
    var recursive= plain.origin().keySet().stream().filter(s -> owners.containsKey(s.block()) && uses(s).anyMatch(owners.get(s.block())::equals)).map(s -> owners.get(s.block())).collect(Collectors.toSet());
    untold = cases.stream().filter(e -> !heads.contains(e.getKey().block()) && (isError(e.getKey()) || !recursive.contains(name(e.getKey()))) && (!isPropagated(e) || failing.add(name(e.getKey())))).collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, _) -> a, LinkedHashMap::new));
  }
  ///An "action propagate" gives this error to its Define.
  boolean isPropagated(Map.Entry<Section,Section> e){ return isError(e.getKey()) && !isError(e.getValue()); }
  private Set<String> user(Section s){ return owners.containsKey(s.block()) ? used.computeIfAbsent(owners.get(s.block()), _ -> new LinkedHashSet<>()) : byStories; }
  private static boolean isOperation(Section s){ return s instanceof Todo || s.block().kind() == Kind.Define; }
  static List<Token> tokens(Section s){ return s instanceof Todo t ? t.text() : s instanceof Story t ? t.head() : List.of(); }
  ///The facts and the first action only say when the Story applies, but the other actions have to happen. A requirement as "0 = 0" says nothing.
  boolean isRequiring(Story s){
    var steps= s.steps().stream().filter(p -> !p.keyword().equals("fact")).toList();
    return steps.stream().anyMatch(p -> (p != steps.getFirst() || !p.keyword().equals("action")) && p.tokens().stream().anyMatch(this::isSaying));
  }
  ///The outcome of a text inside "not(..)" is not shown.
  private static Section shown(Section s){ return s instanceof Story t ? new Story(t.block(), t.head(), t.rejected(), t.steps().stream().filter(p -> !(p.condition() instanceof Cond.Not(Cond.Text x) && Brackets.outcome(x.tokens()) < x.tokens().size())).toList()) : s; }
  private Stream<Block> observed(Story s){
    var steps= s.steps();
    var afters= IntStream.range(0, steps.size()).filter(i -> steps.get(i).keyword().equals("after") && steps.get(i).tokens().stream().anyMatch(this::isSaying));
    return afters.mapToObj(i -> steps.subList(0, i).reversed().stream().filter(p -> p.keyword().startsWith("action")).findFirst().get()).distinct().flatMap(p -> forms.heads(p.tokens(), p.keyword()).stream());
  }
  boolean isError(Section s){ return head(s).contains(" throws "); }
  private boolean isSaying(Token t){ return t instanceof Token.Meta || table.isOwn(t.text()); }
  String head(Section s){ return printer.text(tokens(s)); }
  private String name(Section s){ return printer.text(CheckForms.name(tokens(s))); }
  boolean is(String name, Kind kind){ return names.containsKey(name) && names.get(name).stream().anyMatch(s -> s.block().kind() == kind); }
  Set<String> of(String name){ return used.getOrDefault(name, Set.of()); }
  private record Text(List<Token> tokens, String keyword){}
  private static Stream<Text> texts(Section s){
    return switch(s){
      case Notation n -> n.premises().stream().flatMap(p -> p.condition().texts()).map(t -> new Text(t, ""));
      case Story t -> t.steps().stream().flatMap(p -> p.condition().texts().flatMap(Uses::choices).map(x -> new Text(x, p.keyword())));
      default -> Stream.of();
    };
  }
  ///The text, and the elements of "oneOf {..}".
  private static Stream<List<Token>> choices(List<Token> ts){
    if (!ts.getFirst().is("oneOf")){ return Stream.of(ts); }
    var ends= IntStream.range(1, ts.size()).filter(i -> i == 1 || i == ts.size() - 1 || ts.get(i).is(",") && Brackets.unmatched(ts.subList(2, i)).isEmpty()).boxed().toList();
    return Stream.concat(Stream.of(ts), IntStream.range(1, ends.size()).mapToObj(i -> ts.subList(ends.get(i - 1) + 1, ends.get(i))).filter(p -> !p.isEmpty()));
  }
  ///The heads of the operations that the action can be.
  Stream<List<Token>> heads(List<Token> action){
    var blocks= forms.heads(action, "action");
    return plain.origin().keySet().stream().filter(s -> blocks.contains(s.block())).map(Uses::tokens);
  }
  private Stream<Block> heads(Section s){ return texts(s).flatMap(t -> forms.heads(t.tokens, t.keyword).stream()); }
  private Stream<String> uses(Section s){
    var own= s instanceof Signature g ? g.text() : s instanceof Notation n ? n.conclusion() : tokens(s);
    return Stream.of(nonTerminals(own), texts(s).flatMap(t -> nonTerminals(t.tokens)), texts(s).flatMap(t -> elements(t.tokens)), heads(s).filter(owners::containsKey).map(owners::get)).flatMap(n -> n);
  }
  ///"@fv(e)" uses the Signature "x ∈ fv(e) holds", and "hasOutcome(os$save(Str))" uses the operation "os$save".
  private Stream<String> elements(List<Token> ts){
    var isSet= ts.stream().anyMatch(t -> t.is("@"));
    var written= IntStream.range(0, ts.size()).filter(i -> isSet || Brackets.unmatched(ts.subList(0, i)).isPresent()).mapToObj(ts::get).toList();
    return words.keySet().stream().filter(n -> !words.get(n).isEmpty() && words.get(n).stream().allMatch(w -> written.stream().anyMatch(t -> forms.canName(t, w))));
  }
  private static Stream<String> nonTerminals(List<Token> ts){
    return ts.stream().flatMap(t -> switch(t){
      case Token.Meta m -> Stream.of(m.nonTerminal());
      case Token.Wild w -> Stream.of(w.nonTerminal());
      case Token.Char _, Token.Seq _, Token.Reserved _ -> Stream.of();
    });
  }
  ///The names, and what they use directly or through other names.
  Set<String> reached(Stream<String> from){
    var res= new LinkedHashSet<String>();
    var next= new ArrayList<>(from.toList());
    while (!next.isEmpty()){
      var name= next.removeLast();
      if (res.add(name)){ next.addAll(of(name)); }
    }
    return res;
  }
  Set<String> reachedByStories(){ return reached(byStories.stream()); }
  ///What the Stories with a requirement use directly, or through a Terminology.
  Set<String> told(){ return opened(bySaying); }
  ///What a name uses directly, or through a Terminology.
  Set<String> direct(String name){ return opened(of(name)); }
  private Set<String> opened(Set<String> from){
    var res= new LinkedHashSet<>(from);
    while (res.addAll(res.stream().filter(n -> is(n, Kind.Terminology)).flatMap(n -> of(n).stream()).toList())){}
    return res;
  }
}
