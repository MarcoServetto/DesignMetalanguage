package examples;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import model.Section;

import examples.Premise.*;

///Finds the texts of the relations. An answer is always right; when there is no doubt there are no other answers.
final class Engine implements Guide{
  ///The arguments with no value are Txt.unknown.
  record Goal(Relation relation, List<Txt> arguments){}
  static final class Entry{
    final Goal goal;
    final LinkedHashSet<List<Txt>> answers= new LinkedHashSet<>();
    int doubt= 0;
    ///The smallest goal with known arguments that the search could not decide.
    Goal why= null;
    ///The first open goal that this goal depends on: itself when it is open, or "last" when its answers are final.
    private int depth;
    ///The first open goal that this open goal used.
    private int low= last;
    Entry(Goal goal, int depth){
      this.goal = goal;
      this.depth = depth;
    }
  }
  private static final int last= Integer.MAX_VALUE;
  ///The answers depend on their own negation.
  static final int paradox= 1;
  ///The search gave up, so other answers can exist.
  static final int blind= 2;
  ///The search takes too long.
  static final class Tired extends RuntimeException{
    private static final long serialVersionUID= 1L;
    Tired(){ super(null, null, false, false); }
  }
  static final Goal nothing= new Goal(null, List.of());
  final Compiler design;
  final Values values;
  final Interchange interchange;
  ///Then two results of the same operation are not equal texts.
  private final boolean isPlain;
  ///The open goals, and the goals with a final answer.
  private Map<Goal,Entry> table= new HashMap<>();
  ///Used to find the goals that depend on their own negation. At an odd level a negation is true when the level before has no answer, at an even level when the level before also has no doubt.
  private final List<Map<Goal,Entry>> levels= new ArrayList<>(List.of(table));
  private int level= 0;
  private void at(int level){ this.level = level; table = levels.get(level); }
  private final List<Entry> open= new ArrayList<>(List.of(new Entry(nothing, 0)));
  ///The goals that depend on their own negation.
  final Set<Goal> paradoxes= new LinkedHashSet<>();
  long fuel= Long.MAX_VALUE;
  Engine(Compiler design, Random random, boolean isPlain){
    this.design = design;
    this.isPlain = isPlain;
    values = new Values(design, random);
    interchange = new Interchange(this);
  }
  private void step(){
    fuel -= 1;
    if (fuel < 0){ throw new Tired(); }
  }
  ///Runs the search with a limited number of steps, unless a smaller limit is already there. After too many steps the open goals are forgotten.
  boolean within(long steps, Runnable search){
    var rest= Math.max(0, fuel - steps);
    var size= open.size();
    var before= level;
    fuel -= rest;
    try{ search.run(); return true; }
    catch(Tired | ArithmeticException | StackOverflowError t){
      if (rest == 0){ throw t; }
      var tired= open.subList(size, open.size());
      tired.forEach(e -> levels.forEach(l -> l.remove(e.goal, e)));
      tired.clear();
      at(before);
      doubt(blind);
      return false;
    }
    finally{ fuel += rest; }
  }
  private Entry top(){ return open.getLast(); }
  void doubt(int doubt){ top().doubt = Math.max(top().doubt, doubt); }
  private void inherit(Entry e){ uses(e); doubt(e.doubt); }
  private void uses(Entry e){
    top().low = Math.min(top().low, e.depth);
    if (e.doubt == blind && top().why == null){ top().why = e.why; }
  }
  ///The reason of the last search with no answer.
  Optional<Goal> why= Optional.empty();
  boolean isMember(String nonTerminal, Txt t){
    var r= design.nonTerminals.get(nonTerminal);
    return r == null || nonTerminal.equals("Symbol") ? values.isMember(nonTerminal, t) : !solve(new Goal(r, List.of(t))).answers.isEmpty();
  }
  ///The answers found by the Sampler, using all the equal texts known now.
  private final Map<Goal,Entry> learned= new HashMap<>();
  ///The next answers use all the equal texts known now.
  void forget(){
    table.clear();
    table.putAll(learned);
  }
  ///Remembers an answer found by the Sampler.
  void learn(Goal g){
    var e= new Entry(g, last);
    e.answers.add(g.arguments);
    table.put(g, e);
    learned.put(g, e);
  }
  ///The answers of the operations with many results.
  final Map<Relation,Set<List<Txt>>> many= new HashMap<>();
  private final Map<Txt,Txt> group= new HashMap<>();
  ///Two results of the same operation are in the same group: "≡" is symmetric and transitive.
  private Txt group(Txt t){
    var res= Builtin.sorted(t);
    return group.containsKey(res) ? group(group.get(res)) : res;
  }
  Entry solve(Goal g){
    var old= table.get(g);
    var e= old == null ? search(g, this::evaluate) : old;
    inherit(e);
    return e;
  }
  ///Collects the doubts of the search in a new entry.
  Entry search(Goal g, Consumer<Entry> search){
    step();
    var e= new Entry(g, open.size());
    open.add(e);
    search.accept(e);
    open.removeLast();
    e.depth = e.low < e.depth ? e.low : last;
    why = Optional.ofNullable(e.why);
    return e;
  }
  private void evaluate(Entry e){
    table.put(e.goal, e);
    int before;
    do{
      before = e.answers.size();
      e.low = last;
      e.doubt = 0;
      e.why = null;
      run(e);
    } while(e.low <= e.depth && e.answers.size() > before);
    if (e.low < e.depth){ table.remove(e.goal); }
    var unknown= e.goal.arguments.indexOf(Txt.unknown);
    var isOperation= e.goal.relation.isEquality && unknown == e.goal.arguments.size() - 1;
    if (e.doubt == blind && e.why == null && (unknown == -1 || isOperation)){ e.why = e.goal; }
    if (isOperation && level % 2 == 0){ equal(e.goal.relation, List.copyOf(e.answers)); }
  }
  ///These answers have the same arguments, so their results are equal texts.
  void equal(Relation r, List<List<Txt>> answers){
    if (answers.size() < 2 || isPlain){ return; }
    if (many.isEmpty()){ levels.forEach(l -> l.values().removeIf(x -> x.depth == last)); }
    if (many.computeIfAbsent(r, _ -> new LinkedHashSet<>()).addAll(answers)){ learned.clear(); }
    var first= group(answers.getFirst().getLast());
    answers.stream().map(a -> group(a.getLast())).filter(t -> !t.equals(first)).forEach(t -> group.put(t, first));
  }
  private void run(Entry e){
    var r= e.goal.relation;
    var arguments= e.goal.arguments;
    if (!Builtin.isReady(r, arguments)){ doubt(blind); return; }
    if (r.isCut || r.rules.isEmpty() && !Builtin.isComputed(r)){ doubt(blind); }
    r.rules.stream().takeWhile(_ -> !isAnswered(e)).forEach(rule -> known(rule.arguments(), arguments, rule.indexes().selections(), Env.empty, env -> premises(rule.premises(), env, this, end -> select(rule.indexes().selections(), end, true, x -> conclude(e, rule, x)))));
    if (!Builtin.isComputed(r) || (r.name.equals(Builtin.spelling) && isSpelled(r, arguments.getFirst()))){ return; }
    Builtin.answers(this, r, arguments).stream().filter(a -> isAnswer(arguments, a)).forEach(e.answers::add);
  }
  ///The design has a Notation for this character.
  private boolean isSpelled(Relation r, Txt character){ return r.rules.stream().anyMatch(rule -> !matching(rule, List.of(character, Txt.unknown)).isEmpty()); }
  private static boolean isAnswer(List<Txt> given, List<Txt> answer){ return IntStream.range(0, given.size()).allMatch(i -> given.get(i) == Txt.unknown || given.get(i).equals(answer.get(i))); }
  private boolean isAnswered(Entry e){ return !e.answers.isEmpty() && !e.goal.arguments.contains(Txt.unknown); }
  ///The rules that gave an answer.
  final Set<Relation.Rule> used= Collections.newSetFromMap(new IdentityHashMap<>());
  private void conclude(Entry e, Relation.Rule r, Env env){
    if (!r.indexes().arePositions(env)){ return; }
    var arguments= new ArrayList<Txt>();
    for (int i= 0; i < r.arguments().size(); i += 1){
      var given= e.goal.arguments.get(i);
      if (given != Txt.unknown){ arguments.add(given); continue; }
      var built= Pat.build(r.arguments().get(i), env);
      if (built.isEmpty()){ doubt(blind); return; }
      if (!isHole(e.goal.relation.holes.get(i), built.get())){ return; }
      if (built.get().characters.stream().anyMatch(c -> values.isUnnamed(c) && !characters(e.goal).contains(c))){ doubt(blind); }
      arguments.add(built.get());
    }
    if (level == 0){ used.add(r); }
    e.answers.add(List.copyOf(arguments));
  }
  private boolean isHole(List<Pat> hole, Txt t){
    if (hole.size() == 1 && hole.getFirst() instanceof Pat.Var v){ return isMember(v.nonTerminal(), t); }
    return finds(out -> match(hole, t, Env.empty, out));
  }
  private static boolean finds(Consumer<Consumer<Env>> search){
    var res= new boolean[1];
    search.accept(_ -> res[0] = true);
    return res[0];
  }
  ///An argument can give the length of a sequence of another one.
  private void known(List<List<Pat>> patterns, List<Txt> arguments, List<Indexes.Selection> selections, Env env, Consumer<Env> out){
    select(selections, env, false, e -> next(patterns, arguments, selections, e, out));
  }
  private void next(List<List<Pat>> patterns, List<Txt> arguments, List<Indexes.Selection> selections, Env env, Consumer<Env> out){
    var todo= IntStream.range(0, patterns.size()).filter(i -> arguments.get(i) != Txt.unknown).boxed().toList();
    if (todo.isEmpty()){ out.accept(env); return; }
    var next= todo.stream().filter(i -> Pat.hasLength(patterns.get(i), env)).findFirst().orElse(todo.getFirst());
    var rest= new ArrayList<>(arguments);
    rest.set(next, Txt.unknown);
    match(patterns.get(next), arguments.get(next), env, e -> known(patterns, rest, selections, e, out));
  }
  ///Gives a value to the indexes that select an element, as soon as the elements are known. At the end all of them must be known.
  private void select(List<Indexes.Selection> selections, Env env, boolean isEnd, Consumer<Env> out){
    if (selections.isEmpty()){ out.accept(env); return; }
    var s= selections.getFirst();
    var rest= selections.subList(1, selections.size());
    if (s.isKnown(env) && env.unknown(s.index()).size() <= 1){
      s.positions(env).boxed().forEach(i -> env.withIndex(s.index(), i).ifPresent(e -> select(rest, e, isEnd, out)));
      return;
    }
    if (isEnd){ doubt(blind); return; }
    select(rest, env, false, out);
  }
  void match(List<Pat> ps, Txt t, Env env, Consumer<Env> out){ match(ps, 0, t, 0, env, out); }
  private void match(List<Pat> ps, int k, Txt t, int i, Env env, Consumer<Env> out){
    step();
    if (k == ps.size()){ if (i == t.size()){ out.accept(env); } return; }
    switch(ps.get(k)){
      case Pat.Lit l -> { if (i < t.size() && t.get(i).equals(l.text())){ match(ps, k + 1, t, i + 1, env, out); } }
      case Pat.Wild w -> ends(ps, k, w.nonTerminal(), t, i, j -> match(ps, k + 1, t, j, env, out));
      case Pat.Var v -> env.name(v).ifPresentOrElse(name -> variable(name, v, ps, k, t, i, env, out), () -> doubt(blind));
      case Pat.Seq s -> env.index(s.from()).ifPresentOrElse(from -> elements(s, from, from, ps, k, t, i, env, out), () -> doubt(blind));
    }
  }
  private void variable(String name, Pat.Var v, List<Pat> ps, int k, Txt t, int i, Env env, Consumer<Env> out){
    var old= env.get(name);
    if (old != null){ if (old.isAt(t, i)){ match(ps, k + 1, t, i + old.size(), env, out); } return; }
    ends(ps, k, v.nonTerminal(), t, i, j -> match(ps, k + 1, t, j, env.with(name, t.sub(i, j)), out));
  }
  ///The ends of the parts of the text from i that have the nonterminal, and leave place for the next characters.
  private void ends(List<Pat> ps, int k, String nonTerminal, Txt t, int i, Consumer<Integer> out){
    var next= k + 1 < ps.size() && ps.get(k + 1) instanceof Pat.Lit l ? Optional.of(l.text()) : Optional.<String>empty();
    for (int j= k + 1 == ps.size() ? t.size() : i; j <= t.size(); j += 1){
      var isPossible= next.isEmpty() || j < t.size() && t.get(j).equals(next.get());
      if (!isPossible){ continue; }
      step();
      if ((nonTerminal.equals("Character") || Builtin.isBalanced(t, i, j)) && isMember(nonTerminal, t.sub(i, j))){ out.accept(j); }
    }
  }
  private void elements(Pat.Seq s, int from, int at, List<Pat> ps, int k, Txt t, int i, Env env, Consumer<Env> out){
    var to= env.index(s.to());
    var canEnd= at > from || from > 0;
    if (canEnd && env.unknown(s.to()).size() > 1){ doubt(blind); return; }
    if (canEnd){ env.withIndex(s.to(), at - 1).ifPresent(e -> match(ps, k + 1, t, i, e, out)); }
    if (to.isPresent() && at > to.getAsInt()){ return; }
    var element= Pat.at(at > from ? s.next() : s.element(), at);
    IntStream.rangeClosed(i, t.size()).filter(j -> Pat.isCharacter(s.element()) || Builtin.isBalanced(t, i, j)).forEach(j -> match(element, t.sub(i, j), env, e -> {
      if (j == i && to.isEmpty()){ doubt(blind); return; }
      elements(s, from, at + 1, ps, k, t, j, e, out);
    }));
  }
  ///Solves the premises in any order: first the ones with more known parts. A premise with no known answer waits for the other ones.
  void premises(List<Premise> todo, Env env, Guide guide, Consumer<Env> out){
    step();
    if (todo.isEmpty()){ out.accept(env); return; }
    if (isAnswered(top())){ return; }
    var ranks= new TreeMap<>(todo.stream().collect(Collectors.groupingBy(p -> rank(p, env))));
    ranks.remove(notReady);
    for (var p : guide.ready(ranks.values().stream().flatMap(List::stream).toList(), env)){
      var rest= todo.stream().filter(q -> q != p).toList();
      if (p instanceof Each e){ premises(Stream.concat(e.positions(env).stream(), rest.stream()).toList(), env, guide, out); return; }
      if (p instanceof Or o){ guide.some(o.all()).forEach(a -> premises(Stream.concat(Stream.of(a), rest.stream()).toList(), env, guide, out)); return; }
      var found= new LinkedHashSet<Env>();
      var e= search(top().goal, _ -> { if (!within(guide.steps(), () -> solve(p, env, found::add))){ found.clear(); } });
      uses(e);
      if (e.doubt == blind && (guide == this || found.isEmpty())){ found.forEach(x -> premises(rest, x, guide, out)); continue; }
      doubt(e.doubt);
      guide.some(List.copyOf(found)).forEach(x -> premises(rest, x, guide, out));
      return;
    }
    guide.guess(todo, env).forEach(x -> premises(todo, x, guide, out));
  }
  @Override public List<Premise> ready(List<Premise> all, Env env){ return all; }
  @Override public long steps(){ return Long.MAX_VALUE; }
  @Override public <T> List<T> some(List<T> all){ return all; }
  ///All the texts of a metavariable, or a few characters.
  @Override public List<Env> guess(List<Premise> todo, Env env){
    var unknown= todo.stream().flatMap(p -> p.unknown(env).stream()).distinct().toList();
    var small= unknown.stream().filter(v -> values.all(v.nonTerminal()).isPresent()).findFirst();
    var generic= unknown.stream().filter(v -> values.isGeneric(v.nonTerminal())).findFirst();
    if (small.isPresent()){ return with(small.get(), values.all(small.get().nonTerminal()).get().stream().filter(t -> isMember(small.get().nonTerminal(), t)), env); }
    if (generic.isPresent()){ return with(generic.get(), values.generic(generic.get().nonTerminal(), used(env)).stream(), env); }
    doubt(blind);
    return unknown.stream().filter(v -> !values.hasGrammar(v.nonTerminal())).findFirst().map(v -> with(v, values.characters(v.nonTerminal()).stream(), env)).orElse(List.of());
  }
  private static Set<String> characters(Goal g){ return g.arguments.stream().flatMap(t -> t.characters.stream()).collect(Collectors.toSet()); }
  private Set<String> used(Env env){ return Stream.concat(env.values().values().stream().flatMap(t -> t.characters.stream()), characters(top().goal).stream()).collect(Collectors.toSet()); }
  private static List<Env> with(Pat.Var v, Stream<Txt> texts, Env env){ return texts.map(t -> env.with(env.name(v).get(), t)).toList(); }
  boolean areHoles(Relation r, List<Txt> arguments){ return IntStream.range(0, arguments.size()).filter(i -> arguments.get(i) != Txt.unknown).allMatch(i -> isHole(r.holes.get(i), arguments.get(i))); }
  List<Env> matching(Relation.Rule r, List<Txt> arguments){ return matching(r.arguments(), arguments, r.indexes().selections(), Env.empty); }
  List<Env> matching(List<List<Pat>> patterns, List<Txt> arguments, Env env){ return matching(patterns, arguments, List.of(), env); }
  private List<Env> matching(List<List<Pat>> patterns, List<Txt> arguments, List<Indexes.Selection> selections, Env env){
    var res= new ArrayList<Env>();
    known(patterns, arguments, selections, env, res::add);
    return res;
  }
  private static final int notReady= 100;
  private static int rank(Premise p, Env env){
    if (p.unknown(env).isEmpty()){ return 0; }
    return switch(p){
      case Each e -> env.index(e.from()).isPresent() && env.index(e.to()).isPresent() ? 0 : notReady;
      case Same s -> Pat.isKnown(s.left(), env) || Pat.isKnown(s.right(), env) ? 0 : notReady;
      case Unread _, Not _ -> notReady;
      case Or _ -> 20;
      case Text t -> rank(t.calls().stream(), env);
      case Equal e -> Math.min(Math.min(rankSide(e.left(), env), rankSide(e.right(), env)), Pat.isKnown(e.left().text(), env) || Pat.isKnown(e.right().text(), env) ? 40 : notReady);
    };
  }
  private static int rankSide(Text t, Env env){ return rank(t.calls().stream().map(c -> c.with(List.of(new Pat.Wild("")))), env); }
  ///The number of unknown arguments of the best call.
  private static int rank(Stream<Call> calls, Env env){
    return calls.mapToInt(c -> {
      var arguments= arguments(c.arguments(), env);
      var unknown= (int)arguments.stream().filter(a -> a == Txt.unknown).count();
      return Builtin.isReady(c.relation(), arguments) && unknown < arguments.size() ? unknown : notReady;
    }).min().orElse(notReady);
  }
  private static List<Txt> arguments(List<List<Pat>> ps, Env env){ return ps.stream().map(p -> Pat.build(p, env).orElse(Txt.unknown)).toList(); }
  private void solve(Premise p, Env env, Consumer<Env> out){
    switch(p){
      case Same s -> {
        var left= Pat.build(s.left(), env);
        var known= left.or(() -> Pat.build(s.right(), env));
        if (known.isEmpty()){ doubt(blind); return; }
        match(left.isPresent() ? s.right() : s.left(), known.get(), env, out);
      }
      case Unread _ -> doubt(blind);
      case Not(Not(Same s)) when !wilds(s).isEmpty() -> { if (wilds(s).stream().noneMatch(this::hasTwoTexts)){ doubt(blind); } }
      case Not n -> { if (isFalse(n.body(), env)){ out.accept(env); } }
      case Text t when Pat.isKnown(t.text(), env) -> design.relations.stream().filter(r -> !r.isEquality).forEach(r -> read(r, 0, Pat.build(t.text(), env).get(), _ -> out.accept(env)));
      case Text t -> { if (t.isCut()){ doubt(blind); } t.calls().forEach(c -> answers(c, arguments(c.arguments(), env), env, (_, e) -> out.accept(e))); }
      case Equal e when e.isDirect() -> direct(e, env, out);
      case Equal e -> {
        var sides= Stream.of(e.left(), e.right()).sorted(Comparator.comparing(t -> Pat.isKnown(t.text(), env) ? t.calls().size() : notReady + rankSide(t, env))).toList();
        if (!Pat.isKnown(sides.getFirst().text(), env) && (sides.getLast().isCut() || !sides.getLast().calls().isEmpty())){ doubt(blind); }
        forms(sides.getFirst(), Txt.unknown, env, (t, x) -> forms(sides.getLast(), t, x, (_, y) -> out.accept(y)));
        var left= Pat.build(e.left().text(), env);
        var right= Pat.build(e.right().text(), env);
        if (left.isPresent() && right.isPresent() && !Collections.disjoint(groups(left.get()), groups(right.get()))){ out.accept(env); return; }
        if (!many.isEmpty() && !(isAtom(left) && isAtom(right))){ doubt(blind); }
      }
      case Or _, Each _ -> throw new AssertionError();
    }
  }
  ///The result has the form of the right side: no other text is read.
  private void direct(Equal e, Env env, Consumer<Env> out){
    var left= Pat.build(e.left().text(), env);
    var right= Pat.build(e.right().text(), env).orElse(Txt.unknown);
    if (left.isPresent()){ results(left.get(), right).forEach(t -> match(e.right().text(), t, env, out)); return; }
    if (e.left().isCut() || e.left().calls().isEmpty()){ doubt(blind); }
    e.left().calls().stream().filter(c -> c.relation().isDirect).forEach(c -> answers(c, Stream.concat(arguments(c.arguments(), env).stream(), Stream.of(right)).toList(), env, (a, x) -> match(e.right().text(), a.getLast(), x, out)));
  }
  ///Two different numbers, or two different strings, are never equal.
  private boolean isAtom(Optional<Txt> t){ return t.stream().flatMap(this::reached).anyMatch(x -> Builtin.isInteger(x) || Builtin.isString(x)); }
  ///The texts that the side of an equality is equal to. The expected text is Txt.unknown when any text is good.
  ///The results of an expected operation are other expected texts.
  private void forms(Text side, Txt expected, Env env, BiConsumer<Txt,Env> out){
    if (!Pat.isKnown(side.text(), env) && (side.isCut() || Builtin.isSet(expected) && side.text().size() > 1)){ doubt(blind); }
    if (expected != Txt.unknown){ match(side.text(), expected, env, e -> out.accept(expected, e)); }
    Pat.build(side.text(), env).ifPresent(t -> reached(t).filter(x -> expected == Txt.unknown || x.equals(expected)).forEach(x -> out.accept(x, env)));
    var calls= side.calls().stream().filter(c -> expected == Txt.unknown || !isOperation(expected) || isHole(c.relation().holes.getLast(), expected));
    calls.forEach(c -> answers(c, Stream.concat(arguments(c.arguments(), env).stream(), Stream.of(expected)).toList(), env, (a, e) -> reached(a.getLast()).forEach(x -> out.accept(x, e))));
  }
  private Set<Txt> groups(Txt t){ return reached(t).map(this::group).collect(Collectors.toSet()); }
  ///The text, its results, and their results.
  private Stream<Txt> reached(Txt t){
    if (!Builtin.isSymbol(t)){ doubt(blind); return Stream.of(); }
    var res= new ArrayList<>(List.of(t));
    for (int i= 0; i < res.size(); i += 1){ results(res.get(i)).stream().filter(r -> !res.contains(r)).forEach(res::add); }
    if (!res.stream().allMatch(Builtin::isSymbol)){ doubt(blind); }
    return res.stream().filter(Builtin::isSymbol);
  }
  private static List<String> wilds(Same s){ return Stream.of(s.left(), s.right()).flatMap(List::stream).flatMap(p -> p instanceof Pat.Wild w ? Stream.of(w.nonTerminal()) : Stream.of()).toList(); }
  ///Then the wildcard can be a text that makes the two sides different.
  private boolean hasTwoTexts(String nonTerminal){ return !values.hasGrammar(nonTerminal) || design.nonTerminals.get(nonTerminal).rules.stream().filter(r -> r.premises().isEmpty()).count() > 1; }
  ///No answer: the text does not hold when there is no doubt, else nothing is known.
  private boolean isFalse(Premise body, Env env){
    var found= new boolean[1];
    var here= level;
    at(Math.max(0, here - 1));
    var e= search(top().goal, _ -> found[0] = finds(out -> solve(body, env, out)));
    at(here);
    if (found[0]){ return false; }
    if (here > 0 && e.doubt == blind){ throw new Tired(); }
    if (here > 0){ return here % 2 == 1 || e.doubt == 0; }
    inherit(e);
    if (e.depth == last){ return e.doubt == 0; }
    open.subList(e.depth, open.size()).stream().map(o -> o.goal).min(Comparator.comparing(g -> g.relation.isNonTerminal())).ifPresent(paradoxes::add);
    doubt(paradox);
    return false;
  }
  ///Nothing when the search has doubts.
  Optional<Boolean> decide(long steps, BooleanSupplier question){
    var res= new ArrayList<Boolean>();
    within(steps, () -> {
      var e= search(nothing, _ -> res.add(question.getAsBoolean()));
      if (e.doubt != 0 && !res.getFirst()){ res.clear(); }
    });
    return res.stream().findFirst();
  }
  Optional<Boolean> decide(long steps, Premise p, Env env){ return decide(steps, () -> finds(out -> premises(List.of(p), env, this, out))); }
  ///An operation is decided when all its results are known.
  boolean isDecided(Goal g){
    return decide(1_000_000, () -> {
      var e= solve(g);
      return !e.answers.isEmpty() && (e.doubt == 0 || !g.arguments.contains(Txt.unknown));
    }).isPresent();
  }
  private Map<Goal,Set<List<Txt>>> answers(int level){ return levels.get(level).entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().answers)); }
  ///The goal has no answer, because it depends on its own negation.
  boolean isParadox(Goal g){
    var res= new boolean[1];
    within(20000, () -> {
      var e= solve(g);
      res[0] = !g.arguments.contains(Txt.unknown) && e.answers.isEmpty() && e.doubt == paradox;
    });
    for (int i= 1; res[0] && (i < 5 || !answers(i - 2).equals(answers(i - 4))); i += 1){
      var isOdd= i % 2 == 1;
      levels.add(new HashMap<>());
      at(i);
      res[0] = false;
      within(i < 100 ? 20000 : 0, () -> { var e= solve(g); res[0] = e.answers.isEmpty() != isOdd && (isOdd || e.doubt != blind); });
    }
    at(0);
    levels.subList(1, levels.size()).clear();
    return res[0];
  }
  ///The texts x such that "x ∈ set holds". Nothing when they are not all known.
  Optional<List<Txt>> membersOf(Txt set){
    var res= new ArrayList<Txt>();
    var in= new Pat.Lit("∈");
    var end= new Txt(Stream.of(Stream.of("∈"), set.characters.stream(), Stream.of("holds")).flatMap(s -> s).toList());
    var e= search(top().goal, _ -> design.relations.stream().filter(r -> !r.isEquality).forEach(r -> IntStream.range(0, r.left.size()).filter(i -> r.left.get(i).equals(in)).forEach(i -> read(r, i, end, a -> res.add(Relation.with(r.left.subList(0, i), a))))));
    inherit(e);
    if (e.doubt == 0 && e.depth == last){ return Optional.of(res.stream().filter(Builtin::isSymbol).distinct().sorted(Comparator.comparing(Txt::toString)).toList()); }
    doubt(blind);
    return Optional.empty();
  }
  ///The answers of the relation when its text, starting from a position, is this text with no metavariables.
  private void read(Relation r, int from, Txt t, Consumer<List<Txt>> out){ match(r.open.subList(from, r.open.size()), t, Env.empty, env -> answers(r, arguments(r.openHoles, env), out)); }
  private void answers(Call c, List<Txt> given, Env env, BiConsumer<List<Txt>,Env> out){
    answers(c.relation(), given, a -> known(c.arguments(), IntStream.range(0, a.size()).mapToObj(i -> given.get(i) == Txt.unknown ? a.get(i) : Txt.unknown).toList(), List.of(), env, e -> out.accept(a, e)));
  }
  private void answers(Relation r, List<Txt> given, Consumer<List<Txt>> out){
    if (areHoles(r, given)){ List.copyOf(solve(new Goal(r, given)).answers).forEach(out); return; }
    if (given.stream().anyMatch(t -> t != Txt.unknown && hasOperation(t))){ doubt(blind); }
  }
  ///The results of a text, for an error message.
  Optional<List<Txt>> allResults(Txt t){
    var res= new ArrayList<Txt>();
    return decide(100_000, () -> res.addAll(results(t))).map(_ -> res.stream().distinct().toList());
  }
  ///The right sides of the equalities having the text as left side.
  private List<Txt> results(Txt t){
    step();
    var res= new ArrayList<Txt>();
    operations(t).forEach(r -> read(r, 0, t, a -> res.add(a.getLast())));
    return res;
  }
  ///The results that the Notations give to this input. The expected result is Txt.unknown when any result is good.
  private List<Txt> results(Txt input, Txt expected){
    var res= new ArrayList<Txt>();
    conclusions(input, expected, true, (r, arguments) -> answers(r, arguments, a -> res.add(a.getLast())));
    return res;
  }
  ///The arguments of the equalities that can conclude this fact: with "≝" when it is direct, with "≡" when it is not.
  private void conclusions(Txt input, Txt result, boolean isDirect, BiConsumer<Relation,List<Txt>> out){
    operations(input).stream().filter(r -> r.isDirect == isDirect).forEach(r -> match(r.open, input, Env.empty, env -> out.accept(r, Stream.concat(arguments(r.openHoles.subList(0, r.holes.size() - 1), env).stream(), Stream.of(result)).toList())));
  }
  ///The Notation that concludes this fact.
  Optional<Section> source(Txt input, Txt result, boolean isDirect){
    var res= new ArrayList<Section>();
    decide(100_000, () -> { conclusions(input, result, isDirect, (r, arguments) -> source(r, arguments, res::add)); return true; });
    return res.stream().findFirst();
  }
  private void source(Relation r, List<Txt> arguments, Consumer<Section> out){
    r.rules.forEach(rule -> matching(rule, arguments).stream().filter(env -> finds(x -> premises(rule.premises(), env, this, x))).forEach(_ -> out.accept(rule.section())));
  }
  ///The answers of the relation when a part of its text is known.
  void others(Relation r, int from, int to, Txt part, Consumer<List<Txt>> out){ match(r.open.subList(from, to), part, Env.empty, env -> answers(r, arguments(r.openHoles, env), out)); }
  private boolean isOperation(Txt t){ return operations(t).stream().anyMatch(r -> finds(out -> match(r.open, t, Env.empty, out))); }
  boolean isLeft(Txt t){ return !operations(t).isEmpty(); }
  ///A part of the text has the form of an operation.
  private boolean hasOperation(Txt t){ return operations(t).stream().anyMatch(r -> IntStream.range(0, t.size()).anyMatch(i -> finds(out -> starts(r, t, i, out)))); }
  private void starts(Relation r, Txt t, int from, Consumer<Env> out){
    var end= IntStream.rangeClosed(from, t.size()).filter(i -> Builtin.isBalanced(t, from, i)).max().getAsInt();
    var part= Stream.concat(r.open.stream(), Stream.of(new Pat.Wild(""))).toList();
    match(part, t.sub(from, end), Env.empty, env -> { if (areHoles(r, arguments(r.openHoles, env))){ out.accept(env); } });
  }
  private final Map<Txt,List<Relation>> operations= new HashMap<>();
  ///The equalities that can have the text as left side: all the characters of the left side are in the text.
  private List<Relation> operations(Txt t){ return operations.computeIfAbsent(t, _ -> design.relations.stream().filter(r -> r.isEquality && t.characters.containsAll(r.characters)).toList()); }
}
