package examples;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import model.Token;
import parser.Sequences;

///The parts of a text with metavariables. The index "#" is the position inside a sequence.
sealed interface Pat{
  record Lit(String text) implements Pat{}
  record Var(String nonTerminal, int primes, String index) implements Pat{}
  record Wild(String nonTerminal) implements Pat{}
  record Seq(List<Pat> element, String separator, String from, String to) implements Pat{}
  static List<Pat> of(List<Token> ts){
    var starts= IntStream.range(0, ts.size()).filter(i -> ts.get(i) instanceof Token.Seq).map(i -> i - Sequences.size(ts, i)).boxed().toList();
    var res= new ArrayList<Pat>();
    for (int i= 0; i < ts.size();){
      if (!starts.contains(i)){ res.add(of(ts.get(i))); i += 1; continue; }
      var dots= i;
      while (!(ts.get(dots) instanceof Token.Seq)){ dots += 1; }
      var size= dots - i;
      res.add(sequence(ts.subList(i, dots), ((Token.Seq)ts.get(dots)).separator(), ts.subList(dots + 1, dots + 1 + size)));
      i = dots + 1 + size;
    }
    return List.copyOf(res);
  }
  static Seq sequence(List<Token> first, String separator, List<Token> last){
    var at= IntStream.range(0, first.size()).filter(i -> !first.get(i).is(last.get(i).text())).findFirst().getAsInt();
    return new Seq(of(running(first, last)), separator, ((Token.Meta)first.get(at)).index(), ((Token.Meta)last.get(at)).index());
  }
  ///The metavariables that change have the index "#". A sequence inside the element does not change.
  static List<Token> running(List<Token> first, List<Token> last){
    return IntStream.range(0, first.size()).<Token>mapToObj(i -> first.get(i).is(last.get(i).text()) ? first.get(i) : running((Token.Meta)first.get(i))).toList();
  }
  private static Token running(Token.Meta m){ return new Token.Meta(m.nonTerminal(), m.primes(), "#", m.at()); }
  private static Pat of(Token t){
    return switch(t){
      case Token.Meta m -> new Var(m.nonTerminal(), m.primes(), m.index());
      case Token.Wild w -> new Wild(w.nonTerminal());
      case Token.Char _, Token.Reserved _ -> new Lit(t.text());
      case Token.Seq _ -> throw new AssertionError();
    };
  }
  static List<Pat> at(List<Pat> ps, int position){ return ps.stream().map(p -> p instanceof Var v && v.index.equals("#") ? new Var(v.nonTerminal, v.primes, ""+position) : p).toList(); }
  ///The text, when every metavariable has a value.
  ///Each sequence has a known length, or a length given by its text.
  static boolean hasLength(List<Pat> ps, Env env){ return ps.stream().allMatch(p -> !(p instanceof Seq s) || (env.index(s.from).isPresent() && env.unknown(s.to).size() <= 1)); }
  static Optional<Txt> build(List<Pat> ps, Env env){
    var res= new ArrayList<String>();
    return build(ps, env, res) ? Optional.of(new Txt(List.copyOf(res))) : Optional.empty();
  }
  private static boolean build(List<Pat> ps, Env env, List<String> res){ return ps.stream().allMatch(p -> build(p, env, res)); }
  private static boolean build(Pat p, Env env, List<String> res){
    return switch(p){
      case Lit l -> res.add(l.text);
      case Wild _ -> false;
      case Var v -> env.name(v).map(env::get).map(t -> { res.addAll(t.characters); return true; }).orElse(false);
      case Seq s -> build(s, env, res);
    };
  }
  private static boolean build(Seq s, Env env, List<String> res){
    var from= env.index(s.from);
    var to= env.index(s.to);
    if (from.isEmpty() || to.isEmpty()){ return false; }
    for (int i= from.getAsInt(); i <= to.getAsInt(); i += 1){
      if (i > from.getAsInt() && !s.separator.isEmpty()){ res.add(s.separator); }
      if (!build(at(s.element, i), env, res)){ return false; }
    }
    return true;
  }
  ///The metavariables with no value.
  static Stream<Var> unknown(List<Pat> ps, Env env){
    return ps.stream().flatMap(p -> switch(p){
      case Lit _, Wild _ -> Stream.<Var>of();
      case Var v -> Stream.concat(indexes(v.index, env), env.name(v).map(env::get).isPresent() || env.name(v).isEmpty() ? Stream.of() : Stream.of(v));
      case Seq s -> unknown(s, env);
    });
  }
  static Stream<Var> indexes(String index, Env env){ return env.unknown(index).stream().map(n -> new Var(n, 0, "")); }
  private static Stream<Var> unknown(Seq s, Env env){
    var bounds= Stream.concat(indexes(s.from, env), indexes(s.to, env)).toList();
    if (!bounds.isEmpty()){ return bounds.stream(); }
    return IntStream.rangeClosed(env.index(s.from).getAsInt(), env.index(s.to).getAsInt()).boxed().flatMap(i -> unknown(at(s.element, i), env));
  }
}
