package examples;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import examples.Premise.*;

///Finds the texts of the relations. An answer is always right; when the search is complete there are no other answers.
final class Engine{
  ///The arguments with no value are Txt.unknown.
  record Goal(Relation relation, List<Txt> arguments){}
  static final class Entry{
    final Goal goal;
    final LinkedHashSet<List<Txt>> answers= new LinkedHashSet<>();
    boolean isComplete= true;
    ///The search gave up, so other answers can exist.
    boolean isBlind= false;
    private boolean isOpen;
    private boolean isDone;
    private int depth;
    ///The first open goal that this goal depends on.
    private int low;
    private int round;
    Entry(Goal goal){ this.goal = goal; }
  }
  ///The search takes too long.
  static final class Tired extends RuntimeException{
    private static final long serialVersionUID= 1L;
    Tired(){ super(null, null, false, false); }
  }
  final Compiler design;
  final Values values;
  private final Map<Goal,Entry> table= new HashMap<>();
  private final List<Entry> open= new ArrayList<>();
  private final List<Entry> started= new ArrayList<>();
  private final List<Entry> partial= new ArrayList<>();
  ///The goals that depend on their own negation.
  final Set<Goal> paradoxes= new LinkedHashSet<>();
  private int growth= 0;
  private int round= 0;
  private long fuel= 0;
  Engine(Compiler design, Random random){
    this.design = design;
    values = new Values(design, random);
  }
  void step(){
    fuel -= 1;
    if (fuel < 0){ throw new Tired(); }
  }
  long fuel(){ return fuel; }
  ///Runs the search with a limited number of steps. After too many steps the goals with no final answer are forgotten.
  boolean within(long steps, Runnable search){
    fuel = steps;
    open.add(new Entry(new Goal(new Relation(null, "", List.of(), false), List.of())));
    try{ search.run(); return true; }
    catch(Tired | StackOverflowError _){ return false; }
    finally{ forget(0); }
  }
  ///Only the goals with a final answer are kept.
  private void forget(int size){
    open.subList(size, open.size()).clear();
    partial.clear();
    started.stream().filter(e -> !e.isDone).forEach(e -> table.remove(e.goal));
    started.clear();
  }
  ///All the solutions of a premise of a Story, or none when they take too many steps.
  List<Env> within(long steps, Premise p, Env env){
    assert open.size() == 1;
    var rest= Math.max(0, fuel - steps);
    fuel = Math.min(fuel, steps);
    try{ return all(p, env); }
    catch(Tired _){
      forget(1);
      incomplete();
      return List.of();
    }
    finally{ fuel += rest; }
  }
  private Entry top(){ return open.getLast(); }
  private void restart(){
    top().isComplete = true;
    top().isBlind = false;
  }
  void incomplete(){
    top().isComplete = false;
    top().isBlind = true;
  }
  boolean isMember(String nonTerminal, Txt t){
    var r= design.nonTerminals.get(nonTerminal);
    if (r == null || Builtin.isKnown(nonTerminal)){ return Builtin.isMember(design, values, nonTerminal, t); }
    return !solve(new Goal(r, List.of(t))).answers.isEmpty();
  }
  Entry solve(Goal g){
    var e= table.computeIfAbsent(g, Entry::new);
    if (!e.isDone && !e.isOpen && !(partial.contains(e) && e.round == round)){ evaluate(e); }
    if (!e.isDone){ top().low = Math.min(top().low, e.isOpen ? e.depth : e.low); }
    inherit(e);
    return e;
  }
  private void inherit(Entry e){
    top().isComplete &= e.isComplete;
    top().isBlind |= e.isBlind;
  }
  private void evaluate(Entry e){
    step();
    started.add(e);
    e.isOpen = true;
    e.depth = open.size();
    open.add(e);
    var before= growth;
    do{
      before = growth;
      round += 1;
      e.low = Integer.MAX_VALUE;
      restart();
      if (!Builtin.isComputed(e.goal.relation) && (e.goal.relation.isPartial || e.goal.relation.rules.isEmpty())){ incomplete(); }
      run(e);
    } while(e.low == e.depth && growth > before);
    open.removeLast();
    e.isOpen = false;
    e.round = round;
    if (e.low < e.depth){ partial.add(e); return; }
    e.isDone = true;
    partial.removeIf(p -> { p.isDone |= p.low >= e.depth; return p.isDone; });
  }
  private void run(Entry e){
    var arguments= e.goal.arguments;
    if (Builtin.answer(this, e.goal.relation, arguments, a -> answer(e, a))){ return; }
    for (var r : e.goal.relation.rules){
      if (isAnswered(e)){ return; }
      known(r.arguments(), arguments, Env.empty, env -> premises(r.premises(), env, last -> conclude(e, r, last)));
    }
  }
  private boolean isAnswered(Entry e){ return !e.answers.isEmpty() && !e.goal.arguments.contains(Txt.unknown); }
  private void answer(Entry e, List<Txt> arguments){ if (e.answers.add(arguments)){ growth += 1; } }
  private void conclude(Entry e, Relation.Rule r, Env env){
    var arguments= new ArrayList<Txt>();
    for (int i= 0; i < r.arguments().size(); i += 1){
      var given= e.goal.arguments.get(i);
      if (given != Txt.unknown){ arguments.add(given); continue; }
      var built= Pat.build(r.arguments().get(i), env);
      if (built.isEmpty()){ incomplete(); return; }
      if (!isHole(e.goal.relation.holes.get(i), built.get())){ return; }
      arguments.add(built.get());
    }
    answer(e, List.copyOf(arguments));
  }
  private boolean isHole(List<Pat> hole, Txt t){
    if (hole.size() == 1 && hole.getFirst() instanceof Pat.Var v){ return isMember(v.nonTerminal(), t); }
    var res= new boolean[1];
    match(hole, t, Env.empty, _ -> res[0] = true);
    return res[0];
  }
  private void known(List<List<Pat>> patterns, List<Txt> arguments, Env env, Consumer<Env> out){
    known(patterns, arguments, IntStream.range(0, patterns.size()).filter(i -> arguments.get(i) != Txt.unknown).boxed().toList(), env, out);
  }
  ///An argument can give the length of a sequence of another one.
  private void known(List<List<Pat>> patterns, List<Txt> arguments, List<Integer> todo, Env env, Consumer<Env> out){
    if (todo.isEmpty()){ out.accept(env); return; }
    var next= todo.stream().filter(i -> Pat.hasLength(patterns.get(i), env)).findFirst().orElse(todo.getFirst());
    var rest= todo.stream().filter(i -> !i.equals(next)).toList();
    match(patterns.get(next), arguments.get(next), env, e -> known(patterns, arguments, rest, e, out));
  }
  void match(List<Pat> ps, Txt t, Env env, Consumer<Env> out){ match(ps, 0, t, 0, env, out); }
  private void match(List<Pat> ps, int k, Txt t, int i, Env env, Consumer<Env> out){
    step();
    if (k == ps.size()){ if (i == t.size()){ out.accept(env); } return; }
    switch(ps.get(k)){
      case Pat.Lit l -> { if (i < t.size() && t.get(i).equals(l.text())){ match(ps, k + 1, t, i + 1, env, out); } }
      case Pat.Wild w -> ends(ps, k, w.nonTerminal(), t, i, j -> match(ps, k + 1, t, j, env, out));
      case Pat.Var v -> variable(v, ps, k, t, i, env, out);
      case Pat.Seq s -> sequence(s, ps, k, t, i, env, out);
    }
  }
  private void variable(Pat.Var v, List<Pat> ps, int k, Txt t, int i, Env env, Consumer<Env> out){
    var name= env.name(v);
    if (name.isEmpty()){ incomplete(); return; }
    var old= env.get(name.get());
    if (old != null){ if (old.isAt(t, i)){ match(ps, k + 1, t, i + old.size(), env, out); } return; }
    ends(ps, k, v.nonTerminal(), t, i, j -> match(ps, k + 1, t, j, env.with(name.get(), t.sub(i, j)), out));
  }
  ///The ends of the parts of the text from i that have the nonterminal, and leave place for the next characters.
  private void ends(List<Pat> ps, int k, String nonTerminal, Txt t, int i, Consumer<Integer> out){
    var next= k + 1 < ps.size() && ps.get(k + 1) instanceof Pat.Lit l ? Optional.of(l.text()) : Optional.<String>empty();
    for (int j= k + 1 == ps.size() ? t.size() : i; j <= t.size(); j += 1){
      var isPossible= next.isEmpty() || j < t.size() && t.get(j).equals(next.get());
      if (isPossible && Builtin.isBalanced(t, i, j) && isMember(nonTerminal, t.sub(i, j))){ out.accept(j); }
    }
  }
  private void sequence(Pat.Seq s, List<Pat> ps, int k, Txt t, int i, Env env, Consumer<Env> out){
    var from= env.index(s.from());
    if (from.isEmpty()){ incomplete(); return; }
    elements(s, from.getAsInt(), from.getAsInt(), ps, k, t, i, env, out);
  }
  private void elements(Pat.Seq s, int from, int at, List<Pat> ps, int k, Txt t, int i, Env env, Consumer<Env> out){
    var to= env.index(s.to());
    var canEnd= at > from || from > 0;
    if (canEnd && env.unknown(s.to()).size() > 1){ incomplete(); return; }
    if (canEnd){ env.withIndex(s.to(), at - 1).ifPresent(e -> match(ps, k + 1, t, i, e, out)); }
    if (to.isPresent() && at > to.getAsInt()){ return; }
    var element= Pat.at(s.element(), at);
    var separated= at > from && !s.separator().isEmpty() ? Stream.concat(Stream.of(new Pat.Lit(s.separator())), element.stream()).toList() : element;
    prefix(separated, 0, t, i, env, (j, e) -> {
      if (j == i && to.isEmpty()){ incomplete(); return; }
      elements(s, from, at + 1, ps, k, t, j, e, out);
    });
  }
  private interface Prefix{ void accept(int end, Env env); }
  private void prefix(List<Pat> ps, int k, Txt t, int i, Env env, Prefix out){
    var all= new ArrayList<>(ps.subList(k, ps.size()));
    IntStream.rangeClosed(i, t.size()).filter(j -> Builtin.isBalanced(t, i, j)).forEach(j -> match(all, t.sub(i, j), env, e -> out.accept(j, e)));
  }
  ///Solves the premises in any order: first the ones with more known parts.
  void premises(List<Premise> todo, Env env, Consumer<Env> out){
    step();
    if (todo.isEmpty()){ out.accept(env); return; }
    if (isAnswered(top())){ return; }
    var best= best(todo, env);
    var p= todo.get(best);
    if (!isReady(p, env)){ guess(todo, env, out); return; }
    var rest= Stream.concat(todo.subList(0, best).stream(), todo.subList(best + 1, todo.size()).stream()).toList();
    if (p instanceof Each e && !e.isAny()){ premises(Stream.concat(e.positions(env).stream(), rest.stream()).toList(), env, out); return; }
    if (p instanceof Each e){ e.positions(env).forEach(a -> premises(Stream.concat(Stream.of(a), rest.stream()).toList(), env, out)); return; }
    if (p instanceof Or o){ o.all().forEach(a -> premises(Stream.concat(Stream.of(a), rest.stream()).toList(), env, out)); return; }
    var wasComplete= top().isComplete;
    var wasBlind= top().isBlind;
    var found= all(p, env);
    if (found.isEmpty() && top().isBlind){ guess(todo, env, out); }
    top().isComplete &= wasComplete;
    top().isBlind |= wasBlind;
    found.forEach(e -> premises(rest, e, out));
  }
  int best(List<Premise> todo, Env env){ return IntStream.range(0, todo.size()).boxed().min(Comparator.comparing(i -> rank(todo.get(i), env))).get(); }
  boolean isReady(Premise p, Env env){ return rank(p, env) < notReady; }
  ///The search is stuck: it tries small numbers and a few names, and is not complete.
  private void guess(List<Premise> todo, Env env, Consumer<Env> out){
    incomplete();
    var number= todo.stream().filter(p -> p instanceof Equal).flatMap(p -> p.unknown(env).stream()).filter(v -> v.nonTerminal().equals("ℕ")).findFirst().flatMap(env::name);
    var name= todo.stream().flatMap(p -> p.unknown(env).stream()).filter(v -> v.index().isEmpty() && values.isName(v.nonTerminal())).findFirst();
    if (number.isEmpty()){ name.ifPresent(v -> values.characters(v.nonTerminal()).forEach(t -> premises(todo, env.with(env.name(v).get(), t), out))); }
    number.ifPresent(n -> IntStream.rangeClosed(0, 100).forEach(i -> premises(todo, env.with(n, Txt.of(i)), out)));
  }
  ///All the solutions of one premise. The search guesses no values.
  List<Env> all(Premise p, Env env){
    var res= new LinkedHashSet<Env>();
    restart();
    solve(p, env, res::add);
    return List.copyOf(res);
  }
  boolean isIncomplete(){ return !top().isComplete; }
  boolean areHoles(Relation r, List<Txt> arguments){ return IntStream.range(0, arguments.size()).filter(i -> arguments.get(i) != Txt.unknown).allMatch(i -> isHole(r.holes.get(i), arguments.get(i))); }
  List<Env> matching(List<List<Pat>> patterns, List<Txt> arguments, Env env){
    var res= new ArrayList<Env>();
    known(patterns, arguments, env, res::add);
    return res;
  }
  private static final int notReady= 100;
  private int rank(Premise p, Env env){
    return switch(p){
      case Each e -> env.index(e.from()).isPresent() && env.index(e.to()).isPresent() ? 0 : notReady;
      case Same s -> rank(s, env);
      case Unread _ -> 10;
      case Not n -> n.body().unknown(env).isEmpty() ? 5 : notReady;
      case Or _ -> p.unknown(env).isEmpty() ? 3 : 20;
      case Holds h -> h.calls().stream().mapToInt(c -> rank(c, env)).min().orElse(h.unknown(env).isEmpty() ? 5 : notReady);
      case Equal e -> rank(e, env);
    };
  }
  private static int rank(Same s, Env env){
    var known= Stream.of(s.left(), s.right()).filter(x -> Pat.build(x, env).isPresent()).count();
    return known == 2 || (known == 1 && s.isSame()) ? 0 : notReady;
  }
  private static int rank(Equal e, Env env){
    var call= Stream.concat(e.calls().stream(), e.rightCalls().stream()).mapToInt(c -> rank(c.with(List.of(new Pat.Wild(""))), env)).min().orElse(notReady);
    var isKnown= Pat.build(e.left(), env).isPresent() || Pat.build(e.right(), env).isPresent();
    return Math.min(call, isKnown ? 40 : notReady);
  }
  private static int rank(Call c, Env env){
    var arguments= arguments(c.arguments(), env);
    var unknown= (int)arguments.stream().filter(t -> t == Txt.unknown).count();
    if (unknown == 0){ return 4; }
    return unknown == arguments.size() || !Builtin.isReady(c.relation(), arguments) ? notReady : 5 + unknown;
  }
  private static List<Txt> arguments(List<List<Pat>> ps, Env env){ return ps.stream().map(p -> Pat.build(p, env).orElse(Txt.unknown)).toList(); }
  private void solve(Premise p, Env env, Consumer<Env> out){
    switch(p){
      case Same s -> solve(s, env, out);
      case Unread _ -> incomplete();
      case Not n -> { if (isFalse(n.body(), env)){ out.accept(env); } }
      case Holds h when h.calls().isEmpty() -> { if (holds(Pat.build(h.text(), env).get())){ out.accept(env); } }
      case Holds h -> h.calls().forEach(c -> call(c, arguments(c.arguments(), env), c.arguments(), env, out));
      case Equal e -> solve(e, env, out);
      case Or _, Each _ -> throw new AssertionError();
    }
  }
  private void solve(Same s, Env env, Consumer<Env> out){
    var left= Pat.build(s.left(), env);
    var right= Pat.build(s.right(), env);
    if (left.isPresent() && right.isPresent()){ if (left.equals(right) == s.isSame()){ out.accept(env); } return; }
    match(left.isPresent() ? s.right() : s.left(), left.or(() -> right).get(), env, out);
  }
  ///No answer: the text does not hold when the search is complete, else nothing is known.
  private boolean isFalse(Premise body, Env env){
    var found= new boolean[1];
    var e= new Entry(top().goal);
    e.depth = open.size();
    e.low = Integer.MAX_VALUE;
    open.add(e);
    solve(body, env, _ -> found[0] = true);
    open.removeLast();
    top().low = Math.min(top().low, e.low);
    if (e.low < e.depth){ open.subList(e.low, open.size()).stream().map(o -> o.goal).min(Comparator.comparing(g -> g.relation.isNonTerminal())).ifPresent(paradoxes::add); }
    var isKnown= e.isComplete && e.low == Integer.MAX_VALUE;
    if (!found[0]){
      inherit(e);
      top().isComplete &= isKnown;
    }
    return !found[0] && isKnown;
  }
  ///Nothing when the search is not complete.
  Optional<Boolean> decide(BooleanSupplier question){
    restart();
    var res= question.getAsBoolean();
    return res || top().isComplete ? Optional.of(res) : Optional.empty();
  }
  Optional<Boolean> decide(Premise p, Env env){
    if (p instanceof Not n){ return decide(n.body(), env).map(b -> !b); }
    return decide(() -> {
      var found= new boolean[1];
      premises(List.of(p), env, _ -> found[0] = true);
      return found[0];
    });
  }
  ///The goal has no answer, because it depends on its own negation.
  boolean isParadox(Goal g){
    var res= new boolean[1];
    within(20000, () -> {
      res[0] = !g.arguments.contains(Txt.unknown) && decide(() -> !solve(g).answers.isEmpty()).isEmpty() && !top().isBlind;
    });
    return res[0];
  }
  ///The texts x such that "x ∈ set holds". Nothing when they are not all known.
  Optional<List<Txt>> membersOf(Txt set){
    var end= Stream.concat(Stream.of("∈"), Stream.concat(set.characters.stream(), Stream.of("holds"))).toList();
    var res= new ArrayList<Txt>();
    var isKnown= new boolean[]{true};
    for (var r : design.relations){
      if (r.isEquality || r.text.size() < 3 || !r.text.get(1).equals(new Pat.Lit("∈"))){ continue; }
      match(r.text.subList(1, r.text.size()), new Txt(end), Env.empty, env -> {
        var e= solve(new Goal(r, arguments(r.holes, env)));
        isKnown[0] &= e.isDone && e.isComplete;
        e.answers.forEach(a -> res.add(a.getFirst()));
      });
    }
    return isKnown[0] ? Optional.of(res.stream().distinct().sorted(Comparator.comparing(Txt::toString)).toList()) : Optional.empty();
  }
  ///A text with no metavariables, read with every relation.
  private boolean holds(Txt t){
    var res= new boolean[1];
    design.relations.stream().filter(r -> !r.isEquality).forEach(r -> match(r.text, t, Env.empty, env -> res[0] |= !solve(new Goal(r, arguments(r.holes, env))).answers.isEmpty()));
    return res[0];
  }
  private void call(Call c, List<Txt> given, List<List<Pat>> patterns, Env env, Consumer<Env> out){
    fits(c.relation(), given, 0, as -> List.copyOf(solve(new Goal(c.relation(), as)).answers).forEach(a -> {
      var changed= IntStream.range(0, a.size()).mapToObj(i -> given.get(i) == Txt.unknown ? a.get(i) : Txt.unknown).toList();
      known(patterns, changed, env, out);
    }));
  }
  ///The arguments that do not have the form of their hole are replaced by the texts that they are equal to.
  private void fits(Relation r, List<Txt> given, int i, Consumer<List<Txt>> out){
    if (i == given.size()){ out.accept(given); return; }
    if (given.get(i) == Txt.unknown || isHole(r.holes.get(i), given.get(i))){ fits(r, given, i + 1, out); return; }
    results(given.get(i)).stream().filter(t -> isHole(r.holes.get(i), t)).forEach(t -> fits(r, IntStream.range(0, given.size()).mapToObj(j -> j == i ? t : given.get(j)).toList(), i + 1, out));
  }
  ///The results of a text, for an error message.
  Optional<List<Txt>> allResults(Txt t){
    var res= new ArrayList<Txt>();
    var isComplete= new boolean[1];
    within(100000, () -> { top().isComplete = true; res.addAll(results(t)); isComplete[0] = top().isComplete; });
    return isComplete[0] || !res.isEmpty() ? Optional.of(res.stream().distinct().toList()) : Optional.empty();
  }
  ///The right sides of the equalities having the text as left side.
  private List<Txt> results(Txt t){
    var res= new ArrayList<Txt>();
    for (var r : design.relations){
      if (isLeft(r, t)){ replaced(r, t, as -> solve(new Goal(r, as)).answers.forEach(a -> res.add(a.getLast()))); }
    }
    return res;
  }
  boolean isLeft(Txt t){ return design.relations.stream().anyMatch(r -> isLeft(r, t)); }
  ///All the characters of the left side of the equality are in the text.
  private static boolean isLeft(Relation r, Txt t){
    if (!r.isEquality){ return false; }
    var characters= r.left().stream().filter(p -> p instanceof Pat.Lit).map(p -> ((Pat.Lit)p).text()).toList();
    return !characters.isEmpty() && t.characters.containsAll(characters);
  }
  private void replaced(Relation r, Txt t, Consumer<List<Txt>> out){ split(r.left(), 0, t, 0, new ArrayList<>(), as -> fits(r, Stream.concat(as.stream(), Stream.of(Txt.unknown)).toList(), 0, out)); }
  private void split(List<Pat> ps, int k, Txt t, int i, List<Txt> done, Consumer<List<Txt>> out){
    step();
    if (k == ps.size()){ if (i == t.size()){ out.accept(List.copyOf(done)); } return; }
    if (ps.get(k) instanceof Pat.Lit l){ if (i < t.size() && t.get(i).equals(l.text())){ split(ps, k + 1, t, i + 1, done, out); } return; }
    for (int j= i; j <= t.size(); j += 1){
      if (!Builtin.isBalanced(t, i, j) || (i == 0 && j == t.size())){ continue; }
      done.add(t.sub(i, j));
      split(ps, k + 1, t, j, done, out);
      done.removeLast();
    }
  }
  private void solve(Equal e, Env env, Consumer<Env> out){
    var left= Pat.build(e.left(), env);
    var right= Pat.build(e.right(), env);
    if (left.isPresent()){ match(e.right(), left.get(), env, out); }
    else if (right.isPresent()){ match(e.left(), right.get(), env, out); }
    side(e.calls(), left, e.right(), right, env, out);
    side(e.rightCalls(), right, e.left(), left, env, out);
    if (left.isPresent() && right.isPresent() && !e.calls().isEmpty() && !e.rightCalls().isEmpty()){
      var all= results(right.get());
      if (results(left.get()).stream().anyMatch(all::contains)){ out.accept(env); }
    }
  }
  ///The results of the calls are the other side of the equality.
  private void side(List<Call> calls, Optional<Txt> text, List<Pat> other, Optional<Txt> known, Env env, Consumer<Env> out){
    if (calls.isEmpty() && text.isPresent()){ results(text.get()).forEach(t -> match(other, t, env, out)); return; }
    for (var c : calls){
      var arguments= arguments(c.arguments(), env);
      var isInverse= arguments.contains(Txt.unknown) || Builtin.isSet(c.relation());
      var patterns= Stream.concat(c.arguments().stream(), Stream.of(other)).toList();
      call(c, Stream.concat(arguments.stream(), Stream.of(isInverse ? known.orElse(Txt.unknown) : Txt.unknown)).toList(), patterns, env, out);
    }
  }
}
