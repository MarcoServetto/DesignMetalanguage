package examples;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import forms.Language;
import model.Section;
import model.Token;
import parser.Brackets;

///One way a Story can go, with metavariables: what is known in each state, and the conditions on the metavariables.
final class World{
  ///The kind is "returns", "throws", "holds" for a text with no outcome, or "none" for an operation that has no outcome.
  record Known(List<Token> call, String kind, List<Token> value){}
  ///The state after an action, or a state that comes from nothing known when the parent is -1.
  record State(int parent, List<Token> action, List<Known> known, List<List<Token>> negations){
    State copy(){ return new State(parent, action, new ArrayList<>(known), new ArrayList<>(negations)); }
  }
  ///A line of the run: the section is the case of the Define that is applied, or the Story that is used.
  record Move(int depth, String keyword, List<Token> text, Section section){}
  private final Language language;
  final Map<String,List<Token>> values= new HashMap<>();
  ///Each fact is one line, or the three lines of a sequence.
  final List<List<List<Token>>> facts= new ArrayList<>();
  ///The metavariables replaced by a text that must have their form.
  final Map<Token,List<Token>> kept= new LinkedHashMap<>();
  final List<State> states= new ArrayList<>();
  final List<Move> trail= new ArrayList<>();
  final Set<Section> used= new HashSet<>();
  ///The metavariables of the sequences and of their indexes are never replaced.
  private final Set<String> blocked= new HashSet<>();
  private final Map<String,Integer> primes= new HashMap<>();
  ///The metavariables that existed when the world was frozen are never replaced.
  private Map<String,Integer> frozen= Map.of();
  boolean isFixed= false;
  int frozenStates= 0;
  int at= 0;
  ///Some facts were not read.
  final Set<String> unread= new LinkedHashSet<>();
  ///What is read as unchanged after an action, when no Story says it.
  String guess= "";
  ///The next line says what holds now.
  boolean isNew= false;
  World(Language language){ this(language, new HashMap<>()); }
  private World(Language language, Map<String,Boolean> ones){ this.language = language; this.ones = ones; root(); }
  World copy(){
    var res= new World(language, ones);
    res.values.putAll(values);
    res.facts.addAll(facts);
    res.kept.putAll(kept);
    res.states.clear();
    states.forEach(s -> res.states.add(s.copy()));
    res.trail.addAll(trail);
    res.used.addAll(used);
    res.blocked.addAll(blocked);
    res.primes.putAll(primes);
    res.own = own;
    res.frozen = frozen;
    res.isFixed = isFixed;
    res.frozenStates = frozenStates;
    res.at = at;
    res.guess = guess;
    res.isNew = isNew;
    res.unread.addAll(unread);
    return res;
  }
  void root(){ at = add(new State(-1, List.of(), new ArrayList<>(), new ArrayList<>())); }
  private int add(State s){ states.add(s); return states.size() - 1; }
  ///The same action in the same state gives the same state.
  void move(List<Token> action){
    var same= IntStream.range(0, states.size()).filter(i -> states.get(i).parent == at && same(on(states.get(i).action), action)).findFirst();
    at = same.orElseGet(() -> add(new State(at, action, new ArrayList<>(), new ArrayList<>())));
  }
  ///The other world comes from this one and says nothing new about its metavariables.
  boolean isSame(World o){
    var known= all().stream().flatMap(List::stream).flatMap(List::stream).map(Token::text).collect(Collectors.toSet());
    return facts.size() == o.facts.size() && known.stream().filter(k -> !values.containsKey(k) && o.values.containsKey(k)).map(k -> o.on(o.values.get(k))).allMatch(v -> v.size() == 1 && v.getFirst() instanceof Token.Meta m && !known.contains(m.text()));
  }
  void freeze(){ isFixed = true; frozen = Map.copyOf(primes); frozenStates = states.size(); }
  boolean isFrozen(Token.Meta m){ return isFixed && m.primes() < frozen.getOrDefault(m.nonTerminal(), 0); }
  static String base(Token.Meta m){ return m.nonTerminal()+"'".repeat(m.primes()); }
  static boolean same(List<Token> a, List<Token> b){ return a.size() == b.size() && IntStream.range(0, a.size()).allMatch(i -> a.get(i).is(b.get(i).text())); }
  static Token character(String text){ return new Token.Char(text, null); }
  static List<Token> join(List<Token> a, String middle, List<Token> b){ return Stream.of(a, middle.isEmpty() ? List.<Token>of() : List.of(character(middle)), b).flatMap(List::stream).toList(); }
  ///The text with the known metavariables replaced.
  List<Token> on(List<Token> ts){
    if (ts.stream().noneMatch(t -> values.containsKey(t.text()))){ return ts; }
    return ts.stream().flatMap(t -> values.containsKey(t.text()) ? on(values.get(t.text())).stream() : Stream.of(t)).toList();
  }
  List<List<Token>> rows(List<List<Token>> rows){ return rows.stream().map(this::on).toList(); }
  ///The facts, and the forms of the replaced metavariables.
  List<List<List<Token>>> all(){ return Stream.concat(forms(), facts.stream().map(this::rows)).distinct().toList(); }
  ///The metavariables of the Story are all there, the other ones only to check one form of a text.
  Stream<List<List<Token>>> forms(){ return forms(Set.of()); }
  Set<String> formNames(){ return kept.keySet().stream().map(t -> form((Token.Meta)t)).collect(Collectors.toSet()); }
  private String form(Token.Meta m){ return m.nonTerminal()+" "+on(kept.get(m)).stream().map(Token::text).toList(); }
  Stream<List<List<Token>>> forms(Set<String> known){
    var done= new HashSet<>(known);
    var own= kept.keySet().stream().map(t -> (Token.Meta)t).sorted(java.util.Comparator.comparing((Token.Meta m) -> !isOwn(m)));
    return own.filter(m -> done.add(form(m)) && !m.nonTerminal().equals("Symbol") || isOwn(m) && !isFixed).map(m -> List.of(join(List.of(m), "=", on(kept.get(m)))));
  }
  ///No fact says that a text is different from itself.
  boolean isPossible(){ return all().stream().map(rows -> split(rows.getFirst(), "≠")).noneMatch(s -> s.size() == 2 && same(s.getFirst(), s.getLast())); }
  private boolean isOwn(Token.Meta m){ return m.primes() < own.getOrDefault(m.nonTerminal(), 0); }
  ///The metavariables of the Story.
  Map<String,Integer> own= Map.of();
  void own(){ own = Map.copyOf(primes); }
  void fact(List<Token> ts){ facts.add(List.of(ts)); }
  Token.Meta fresh(String nonTerminal){ return new Token.Meta(nonTerminal, primes.merge(nonTerminal, 1, Integer::sum) - 1, "", null); }
  ///Keeps the names of these metavariables.
  void declare(List<List<Token>> rows){
    rows.stream().flatMap(List::stream).forEach(t -> { if (t instanceof Token.Meta m){
      primes.merge(m.nonTerminal(), m.primes() + 1, Math::max);
      if (m.index().matches("[0-9]*")){ return; }
      blocked.add(base(m));
      Stream.of(m.index().split("[+-]")).filter(n -> !n.matches("[0-9]*")).forEach(n -> { blocked.add(n); primes.merge(n.replace("'", ""), n.length(), Math::max); });
    } });
  }
  ///The same rows with new metavariables: the names already renamed are in the map.
  List<List<Token>> renamed(List<List<Token>> rows, Map<String,Integer> names){
    var res= rows.stream().map(ts -> ts.stream().map(t -> t instanceof Token.Meta m ? new Token.Meta(m.nonTerminal(), rename(m.nonTerminal(), m.primes(), names), index(m.index(), names), m.at()) : t).toList()).toList();
    declare(res);
    return res;
  }
  private int rename(String nonTerminal, int old, Map<String,Integer> names){ return names.computeIfAbsent(nonTerminal+"'".repeat(old), _ -> fresh(nonTerminal).primes()); }
  private String index(String index, Map<String,Integer> names){
    return java.util.regex.Pattern.compile("([nmkijℕ])('*)").matcher(index).replaceAll(m -> m.group(1)+"'".repeat(rename(m.group(1), m.group(2).length(), names)));
  }
  List<Token> opened(List<Token> ts){ return ts.stream().map(t -> t instanceof Token.Wild w ? fresh(w.nonTerminal()) : t).toList(); }
  private static int depth(Token t){ return t instanceof Token.Char ? Builtin.depth(t.text()) : 0; }
  static List<Integer> outside(List<Token> ts){
    var res= new ArrayList<Integer>();
    var depth= 0;
    for (int i= 0; i < ts.size(); i += 1){
      if (depth(ts.get(i)) < 0){ depth -= 1; continue; }
      if (depth == 0){ res.add(i); }
      if (depth(ts.get(i)) > 0){ depth += 1; }
    }
    return res;
  }
  static List<List<Token>> split(List<Token> ts, String separator){
    var ends= Stream.of(Stream.of(-1), outside(ts).stream().filter(i -> ts.get(i).is(separator)), Stream.of(ts.size())).flatMap(s -> s).toList();
    return IntStream.range(1, ends.size()).mapToObj(i -> ts.subList(ends.get(i - 1) + 1, ends.get(i))).toList();
  }
  private static boolean hasSequence(List<Token> ts){ return outside(ts).stream().anyMatch(i -> ts.get(i) instanceof Token.Seq); }
  private static boolean isVariable(Token t){ return t instanceof Token.Meta || t instanceof Token.Wild; }
  private static String nonTerminal(Token t){ return t instanceof Token.Meta m ? m.nonTerminal() : ((Token.Wild)t).nonTerminal(); }
  private static final List<Token> any= List.of(new Token.Meta("Symbols", 0, "", null));
  ///Some text of the metavariable has the character outside of brackets.
  private boolean hides(Token t, String character){
    if (t instanceof Token.Seq){ return true; }
    var c= character(character);
    var open= "([{".indexOf(character);
    var parts= open == -1 ? List.of(List.of(c)) : List.of(List.of(c, character(")]}".substring(open, open + 1))), List.of(c, any.getFirst(), character(")]}".substring(open, open + 1))));
    return isVariable(t) && parts.stream().anyMatch(p -> hides(t, p));
  }
  private boolean hides(Token t, List<Token> c){
    return Stream.of(List.<Token>of(), any).flatMap(a -> Stream.of(List.<Token>of(), any).map(b -> Stream.of(a, c, b).flatMap(List::stream).toList())).anyMatch(ts -> language.canBe(ts, nonTerminal(t)));
  }
  private boolean hides(List<Token> ts, String character){ return outside(ts).stream().anyMatch(i -> hides(ts.get(i), character)); }
  private final Map<String,Boolean> ones;
  ///A character, a text in brackets, or a metavariable for only one of them.
  private boolean isOne(Token t){ return !isVariable(t) || ones.computeIfAbsent(nonTerminal(t), n -> !language.canBe(List.of(), n) && !language.canBe(List.of(any.getFirst(), any.getFirst()), n)); }
  ///Makes the two texts equal: false when no choice of the metavariables can.
  boolean equal(List<Token> x, List<Token> y){
    var a= on(x);
    var b= on(y);
    if (same(a, b)){ return true; }
    if (a.size() == 1 && isVariable(a.getFirst())){ return bind(a.getFirst(), b); }
    if (b.size() == 1 && isVariable(b.getFirst())){ return bind(b.getFirst(), a); }
    if (a.isEmpty() || b.isEmpty()){ return Stream.concat(a.stream(), b.stream()).allMatch(t -> isVariable(t) && bind(t, List.of())); }
    if (hasSequence(a) || hasSequence(b)){ return isPossible(a, b) && isPossible(b, a) && equation(a, b); }
    var commas= split(a, ",");
    if (commas.size() > 1 && commas.size() == split(b, ",").size()){ return IntStream.range(0, commas.size()).allMatch(i -> equal(commas.get(i), split(b, ",").get(i))); }
    if (isOne(a.getFirst()) && isOne(b.getFirst())){ return edge(a, b, true); }
    if (isOne(a.getLast()) && isOne(b.getLast())){ return edge(a, b, false); }
    if (!isPossible(a, b) || !isPossible(b, a)){ return false; }
    var once= outside(a).stream().map(a::get).filter(t -> t instanceof Token.Char && depth(t) == 0).map(Token::text).filter(c -> split(a, c).size() == 2 && split(b, c).size() == 2 && !hides(a, c) && !hides(b, c)).findFirst();
    if (once.isEmpty()){ return equation(a, b); }
    return equal(split(a, once.get()).getFirst(), split(b, once.get()).getFirst()) && equal(split(a, once.get()).getLast(), split(b, once.get()).getLast());
  }
  ///Each character of a can be in b.
  private boolean isPossible(List<Token> a, List<Token> b){ return outside(a).stream().map(a::get).filter(t -> t instanceof Token.Char).map(Token::text).allMatch(c -> outside(b).stream().anyMatch(i -> b.get(i).is(c)) || hides(b, c)); }
  private boolean equation(List<Token> a, List<Token> b){ fact(join(a, "=", b)); return true; }
  ///The first or the last characters of both texts, or the first or the last brackets.
  private boolean edge(List<Token> a, List<Token> b, boolean isFirst){
    var x= edge(a, isFirst);
    var y= edge(b, isFirst);
    var isVariable= isVariable(x.getFirst()) || isVariable(y.getFirst());
    if (!isVariable && !x.getFirst().is(y.getFirst().text())){ return false; }
    var isInside= isVariable ? equal(x, y) : x.size() == 1 || equal(x.subList(1, x.size() - 1), y.subList(1, y.size() - 1));
    return isInside && equal(isFirst ? a.subList(x.size(), a.size()) : a.subList(0, a.size() - x.size()), isFirst ? b.subList(y.size(), b.size()) : b.subList(0, b.size() - y.size()));
  }
  private static List<Token> edge(List<Token> ts, boolean isFirst){
    var starts= outside(ts);
    if (isFirst){ return ts.subList(0, starts.size() == 1 ? ts.size() : starts.get(1)); }
    return ts.subList(starts.getLast(), ts.size());
  }
  private boolean bind(Token v, List<Token> t){
    if (t.size() != 1 && Brackets.unmatched(t).isPresent()){ return equation(List.of(v), t); }
    if (!language.canBe(t, nonTerminal(v))){ return false; }
    if (v instanceof Token.Wild){ return true; }
    var x= (Token.Meta)v;
    if (canReplace(x, t)){ return replace(x, t); }
    if (t.size() == 1 && t.getFirst() instanceof Token.Meta y && canReplace(y, List.of(x))){ return replace(y, List.of(x)); }
    if (t.isEmpty()){ unread.add("\""+x.text()+"\" must be empty"); return true; }
    return equation(List.of(x), t);
  }
  private boolean canReplace(Token.Meta x, List<Token> t){ return x.index().matches("[0-9]*") && !blocked.contains(base(x)) && !isFrozen(x) && t.stream().noneMatch(u -> u.is(x.text())); }
  private boolean replace(Token.Meta x, List<Token> t){
    values.put(x.text(), t);
    var isSame= t.size() == 1 && t.getFirst() instanceof Token.Meta y && y.nonTerminal().equals(x.nonTerminal());
    if (!isSame && !t.isEmpty()){ kept.put(x, t); }
    return true;
  }
  boolean isPlain(Token.Meta m){ return m.index().matches("[0-9]*") && !blocked.contains(base(m)); }
}
