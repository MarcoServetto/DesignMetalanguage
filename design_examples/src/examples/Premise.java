package examples;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

///A condition of a Notation or of a Story.
sealed interface Premise{
  ///One way to read a text as a relation. The arguments are the metavariables of its Signature.
  record Call(Relation relation, List<List<Pat>> arguments){
    Call with(List<Pat> last){ return new Call(relation, Stream.concat(arguments.stream(), Stream.of(last)).toList()); }
    private Call at(int i){ return new Call(relation, arguments.stream().map(a -> Pat.at(a, i)).toList()); }
  }
  record Holds(List<Pat> text, List<Call> calls) implements Premise{}
  record Equal(List<Pat> left, List<Call> calls, List<Pat> right, List<Call> rightCalls) implements Premise{}
  record Same(List<Pat> left, List<Pat> right, boolean isSame) implements Premise{}
  ///A condition that the search can not decide, such as a text about the state.
  record Unread() implements Premise{}
  record Not(Premise body) implements Premise{}
  record Or(List<Premise> all) implements Premise{}
  ///All the positions of a sequence of lines, or at least one position of an "or..or".
  record Each(Premise body, String from, String to, boolean isAny) implements Premise{
    List<Premise> positions(Env env){ return IntStream.rangeClosed(env.index(from).getAsInt(), env.index(to).getAsInt()).mapToObj(body::at).toList(); }
  }
  default Premise at(int i){
    return switch(this){
      case Holds h -> new Holds(Pat.at(h.text, i), at(h.calls, i));
      case Equal e -> new Equal(Pat.at(e.left, i), at(e.calls, i), Pat.at(e.right, i), at(e.rightCalls, i));
      case Same s -> new Same(Pat.at(s.left, i), Pat.at(s.right, i), s.isSame);
      case Unread u -> u;
      case Not n -> new Not(n.body.at(i));
      case Or o -> new Or(o.all.stream().map(p -> p.at(i)).toList());
      case Each e -> new Each(e.body.at(i), e.from, e.to, e.isAny);
    };
  }
  private static List<Call> at(List<Call> calls, int i){ return calls.stream().map(c -> c.at(i)).toList(); }
  ///This condition, or the conditions inside of it.
  default Stream<Premise> parts(){
    return switch(this){
      case Not n -> n.body.parts();
      case Or o -> o.all.stream().flatMap(Premise::parts);
      case Each e -> e.body.parts();
      case Unread _, Holds _, Equal _, Same _ -> Stream.of(this);
    };
  }
  default Stream<Call> allCalls(){
    return parts().flatMap(p -> switch(p){
      case Holds h -> h.calls.stream();
      case Equal e -> Stream.concat(e.calls.stream(), e.rightCalls.stream());
      default -> Stream.of();
    });
  }
  default List<Pat.Var> unknown(Env env){
    return (switch(this){
      case Holds h -> Pat.unknown(h.text, env);
      case Equal e -> Stream.concat(Pat.unknown(e.left, env), Pat.unknown(e.right, env));
      case Same s -> Stream.concat(Pat.unknown(s.left, env), Pat.unknown(s.right, env));
      case Unread _ -> Stream.<Pat.Var>of();
      case Not n -> n.body.unknown(env).stream();
      case Or o -> o.all.stream().flatMap(p -> p.unknown(env).stream());
      case Each e -> unknown(e, env);
    }).distinct().toList();
  }
  private static Stream<Pat.Var> unknown(Each e, Env env){
    var bounds= Stream.concat(env.unknown(e.from).stream(), env.unknown(e.to).stream()).toList();
    return bounds.isEmpty() ? e.positions(env).stream().flatMap(p -> p.unknown(env).stream()) : bounds.stream();
  }
}
