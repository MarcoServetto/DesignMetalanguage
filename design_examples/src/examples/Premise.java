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
  ///A text that holds, or a side of an equality. When it is cut, the calls are not all the ways to read it.
  record Text(List<Pat> text, List<Call> calls, boolean isCut) implements Premise{}
  ///It is direct with "≝": the right side is a result of the left side.
  record Equal(Text left, Text right, boolean isDirect) implements Premise{}
  record Same(List<Pat> left, List<Pat> right) implements Premise{}
  ///A condition that the search can not decide, such as a text about the state.
  record Unread() implements Premise{}
  record Not(Premise body) implements Premise{}
  record Or(List<Premise> all) implements Premise{}
  ///All the positions of a sequence of lines, or at least one position of an "or..or".
  record Each(Premise body, String from, String to, boolean isAny) implements Premise{
    List<Premise> positions(Env env){
      var all= IntStream.rangeClosed(env.index(from).getAsInt(), env.index(to).getAsInt()).mapToObj(body::at).toList();
      return isAny ? List.of(new Or(all)) : all;
    }
  }
  default Premise at(int i){
    return switch(this){
      case Text t -> at(t, i);
      case Equal e -> new Equal(at(e.left, i), at(e.right, i), e.isDirect);
      case Same s -> new Same(Pat.at(s.left, i), Pat.at(s.right, i));
      case Unread u -> u;
      case Not n -> new Not(n.body.at(i));
      case Or o -> new Or(o.all.stream().map(p -> p.at(i)).toList());
      case Each e -> new Each(e.body.at(i), e.from, e.to, e.isAny);
    };
  }
  private static Text at(Text t, int i){ return new Text(Pat.at(t.text, i), t.calls.stream().map(c -> c.at(i)).toList(), t.isCut); }
  ///This condition, or the conditions inside of it.
  default Stream<Premise> parts(){
    return switch(this){
      case Equal e -> Stream.of(e.left, e.right);
      case Not n -> n.body.parts();
      case Or o -> o.all.stream().flatMap(Premise::parts);
      case Each e -> e.body.parts();
      case Unread _, Text _, Same _ -> Stream.of(this);
    };
  }
  default List<Pat.Var> unknown(Env env){
    return (switch(this){
      case Text t -> Pat.unknown(t.text, env);
      case Equal e -> Stream.concat(Pat.unknown(e.left.text, env), Pat.unknown(e.right.text, env));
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
