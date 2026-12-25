package forms;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import model.Token;
import parser.Sequences;

///Replaces parts of a text with new metavariables, and collects the equalities defining the new metavariables.
final class Desugar{
  ///The tokens between from and to become a new text with the metavariables of result. A wildcard needs no equality.
  record Part(int from, int to, List<Token> result, boolean isWild){
    boolean inside(Part p){ return p.from <= from && to <= p.to && p.to - p.from > to - from; }
    boolean isAt(int from, int to){ return this.from == from && this.to == to; }
    Part shift(int n){ return new Part(from + n, to + n, result, isWild); }
  }
  ///The part is in the first element of the sequence, and the same part of the last element is some tokens after it.
  private record Twin(int distance, String start, String bound){}
  private final Scope scope;
  private final List<Token> ts;
  private final OptionalInt line;
  private final List<Part> parts;
  private final Map<Part,List<Token>> replaced= new HashMap<>();
  final List<List<Token>> equalities= new ArrayList<>();
  final List<Token> result;
  Desugar(Scope scope, List<Token> ts, OptionalInt line, List<Part> all){
    this.scope = scope;
    this.ts = ts;
    this.line = line;
    parts = all.stream().filter(p -> isPossible(p) && hasTwin(p, all)).sorted(Comparator.<Part>comparingInt(p -> p.to - p.from).thenComparing(Part::from)).toList();
    parts.forEach(this::define);
    result = build(0, ts.size(), parts);
  }
  ///A result with a sequence has no name. A part across the border of an element is replaced by a different metavariable in each element, and a part inside two sequences needs two indexes: this can not be written.
  private boolean isPossible(Part p){
    if (p.result.stream().anyMatch(t -> t instanceof Token.Seq)){ return false; }
    var dots= IntStream.range(0, ts.size()).filter(i -> ts.get(i) instanceof Token.Seq).boxed().toList();
    return dots.stream().filter(i -> isInElement(p, i)).count() <= 1 && dots.stream().allMatch(i -> isInElement(p, i) || isOutside(p, i));
  }
  ///The same part of the other element is replaced too.
  private boolean hasTwin(Part p, List<Part> all){
    return IntStream.range(0, ts.size()).filter(i -> ts.get(i) instanceof Token.Seq && isInElement(p, i)).map(i -> p.to <= i ? size(i) + 1 : -size(i) - 1).allMatch(d -> all.stream().anyMatch(q -> q.isAt(p.from + d, p.to + d)));
  }
  private boolean isInElement(Part p, int dots){
    var size= size(dots);
    return (dots - size <= p.from && p.to <= dots) || (dots < p.from && p.to <= dots + size + 1);
  }
  private boolean isOutside(Part p, int dots){
    var size= size(dots);
    return p.to <= dots - size || dots + size < p.from || (p.from <= dots - size && dots + size < p.to);
  }
  private void define(Part p){
    if (replaced.containsKey(p)){ return; }
    var names= new HashMap<String,String>();
    p.result.forEach(t -> { if (t instanceof Token.Meta m){ names.put(m.text(), scope.fresh(m.nonTerminal())); } });
    var twin= twin(p);
    var last= twin.map(w -> parts.stream().filter(q -> q.isAt(p.from + w.distance, p.to + w.distance)).findFirst().get());
    replaced.put(p, named(p, names, twin.map(Twin::start).orElse("")));
    last.ifPresent(q -> replaced.put(q, named(p, names, twin.get().bound)));
    if (p.isWild){ return; }
    equalities.add(equality(p));
    last.ifPresent(q -> { equalities.add(List.of()); equalities.add(equality(q)); });
  }
  private List<Token> named(Part p, Map<String,String> names, String index){
    return p.result.stream().flatMap(t -> t instanceof Token.Meta m ? scope.tokens(Scope.indexed(names.get(m.text()), index)).stream() : Stream.of(t)).toList();
  }
  private List<Token> equality(Part p){
    return Stream.of(build(p.from, p.to, parts.stream().filter(q -> q.inside(p)).toList()), scope.tokens("≡"), replaced.get(p)).flatMap(List::stream).toList();
  }
  private List<Token> build(int from, int to, List<Part> inner){
    var res= new ArrayList<Token>();
    for (int i= from; i < to;){
      var at= i;
      var part= inner.stream().filter(p -> p.from == at).max(Comparator.comparing(Part::to));
      res.addAll(part.map(replaced::get).orElse(List.of(ts.get(i))));
      i = part.map(Part::to).orElse(i + 1);
    }
    return List.copyOf(res);
  }
  ///The metavariables of the text before the replacements. The elements of a sequence are one text in brackets.
  List<List<Token>> arguments(){
    var all= IntStream.range(0, ts.size()).mapToObj(i -> parts.stream().filter(p -> p.isWild && p.from == i).findFirst().map(p -> replaced.get(p).getFirst()).orElse(ts.get(i))).toList();
    return IntStream.range(0, ts.size()).filter(i -> all.get(i) instanceof Token.Meta).mapToObj(i -> argument(all, i)).toList();
  }
  private List<Token> argument(List<Token> all, int i){
    var at= new Part(i, i + 1, List.of(), false);
    var dots= IntStream.range(0, ts.size()).filter(d -> ts.get(d) instanceof Token.Seq && isInElement(at, d) && !all.get(i).is(all.get(other(i, d)).text())).boxed().min(Comparator.comparing(this::size));
    return dots.map(d -> Stream.of(scope.tokens("["), List.of(all.get(Math.min(i, other(i, d)))), scope.tokens(".."), List.of(all.get(Math.max(i, other(i, d)))), scope.tokens("]")).flatMap(List::stream).toList()).orElse(List.of(all.get(i)));
  }
  private int other(int i, int dots){ return i < dots ? i + size(dots) + 1 : i - size(dots) - 1; }
  private Optional<Twin> twin(Part p){
    return IntStream.range(p.to, ts.size()).filter(i -> ts.get(i) instanceof Token.Seq && i - size(i) <= p.from).mapToObj(this::twin).findFirst();
  }
  private int size(int at){ return line.equals(OptionalInt.of(at)) ? at : Sequences.size(ts.subList(from(at), to(at)), at - from(at)); }
  ///A sequence inside a repeated line.
  private int from(int at){ return line.isPresent() && line.getAsInt() < at ? line.getAsInt() + 1 : 0; }
  private int to(int at){ return line.isPresent() && at < line.getAsInt() ? line.getAsInt() : ts.size(); }
  private Twin twin(int at){
    var size= size(at);
    var i= IntStream.range(at - size, at).filter(j -> !ts.get(j).is(ts.get(j + size + 1).text())).findFirst().getAsInt();
    return new Twin(size + 1, ((Token.Meta)ts.get(i)).index(), ((Token.Meta)ts.get(i + size + 1)).index());
  }
}
