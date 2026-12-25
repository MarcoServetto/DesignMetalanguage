package advice;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import forms.CheckForms;
import forms.Desugared;
import model.Block;
import model.Kind;
import model.Section;
import model.Section.*;
import model.Table;
import model.Token;
import printer.Printer;

///What a design defines, and what uses it. A name is a nonterminal, the text of a Signature, or the characters of an operation or of a Terminology.
final class Uses{
  final Map<String,LinkedHashSet<Section>> names= new LinkedHashMap<>();
  ///The Todos and the Defines with an outcome that is in no Story.
  final List<Section> untold;
  private final Map<String,Set<String>> used= new HashMap<>();
  private final Set<String> byStories= new LinkedHashSet<>();
  private final Set<String> bySaying= new LinkedHashSet<>();
  private final Map<Block,String> owners= new HashMap<>();
  ///The characters that the design declares, in the name of each Signature.
  private final Map<String,List<String>> words= new HashMap<>();
  final CheckForms forms;
  private final Printer printer;
  private final Table table;
  Uses(Desugared plain, Printer printer){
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
      if (e.getKey() instanceof Signature g){ words.put(name, CheckForms.name(g.text()).stream().map(Token::text).filter(table::isOwn).toList()); }
    }
    plain.origin().keySet().forEach(s -> user(s).addAll(uses(s).filter(n -> !n.equals(owners.get(s.block()))).toList()));
    plain.origin().keySet().stream().filter(s -> s instanceof Story t && t.head().isEmpty() && !requirements(t).isEmpty()).forEach(s -> bySaying.addAll(uses(s).toList()));
    var heads= plain.origin().keySet().stream().filter(s -> !owners.containsKey(s.block()) || is(owners.get(s.block()), Kind.Terminology)).flatMap(this::heads).collect(Collectors.toSet());
    untold = plain.origin().entrySet().stream().filter(e -> isOperation(e.getValue()) && told().contains(name(e.getValue())) && !heads.contains(e.getKey().block()) && head(e.getKey()).equals(head(e.getValue()))).map(Map.Entry::getValue).toList();
  }
  private Set<String> user(Section s){ return owners.containsKey(s.block()) ? used.computeIfAbsent(owners.get(s.block()), _ -> new LinkedHashSet<>()) : byStories; }
  private static boolean isOperation(Section s){ return s instanceof Todo || s.block().kind() == Kind.Define; }
  static List<Token> tokens(Section s){ return s instanceof Todo t ? t.text() : s instanceof Story t ? t.head() : List.of(); }
  ///The requirements that say something: "0 = 0" says nothing.
  List<Step> requirements(Story s){ return s.steps().stream().filter(p -> !p.keyword().equals("fact") && !p.keyword().equals("action") && p.tokens().stream().anyMatch(this::isSaying)).toList(); }
  private boolean isSaying(Token t){ return t instanceof Token.Meta || table.isOwn(t.text()); }
  String head(Section s){ return printer.text(tokens(s)); }
  private String name(Section s){ return printer.text(CheckForms.name(tokens(s))); }
  boolean is(String name, Kind kind){ return names.containsKey(name) && names.get(name).stream().anyMatch(s -> s.block().kind() == kind); }
  Set<String> of(String name){ return used.getOrDefault(name, Set.of()); }
  private record Text(List<Token> tokens, String keyword){}
  private static Stream<Text> texts(Section s){
    return switch(s){
      case Notation n -> n.premises().stream().flatMap(p -> p.condition().texts()).map(t -> new Text(t, ""));
      case Story t -> t.steps().stream().flatMap(p -> p.condition().texts().map(x -> new Text(x, p.keyword())));
      default -> Stream.of();
    };
  }
  private Stream<Block> heads(Section s){ return texts(s).flatMap(t -> forms.heads(t.tokens, t.keyword).stream()); }
  private Stream<String> uses(Section s){
    var own= s instanceof Signature g ? g.text() : s instanceof Notation n ? n.conclusion() : tokens(s);
    return Stream.of(nonTerminals(own), texts(s).flatMap(t -> nonTerminals(t.tokens)), texts(s).flatMap(t -> elements(t.tokens)), heads(s).filter(owners::containsKey).map(owners::get)).flatMap(n -> n);
  }
  ///"@fv(e)" uses the Signature "x ∈ fv(e) holds".
  private Stream<String> elements(List<Token> ts){
    var written= ts.stream().map(Token::text).toList();
    return !written.contains("@") ? Stream.of() : words.keySet().stream().filter(n -> !words.get(n).isEmpty() && written.containsAll(words.get(n)));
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
  Set<String> told(){
    var terms= reached(bySaying.stream()).stream().filter(n -> is(n, Kind.Terminology)).flatMap(n -> of(n).stream());
    return Stream.concat(bySaying.stream(), terms).collect(Collectors.toCollection(LinkedHashSet::new));
  }
}
