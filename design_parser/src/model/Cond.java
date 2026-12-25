package model;

import java.util.List;
import java.util.stream.Stream;

public sealed interface Cond{
  default Stream<List<Token>> texts(){
    return switch(this){
      case Text t -> Stream.of(t.tokens);
      case Same s -> Stream.of(s.left.tokens, s.right.tokens);
      case Different d -> Stream.of(d.left.tokens, d.right.tokens);
      case Not n -> n.body.texts();
      case Or o -> o.alternatives.stream().flatMap(Cond::texts);
      case Forall f -> Stream.concat(f.set.texts(), f.body.texts());
      case Dots _ -> Stream.of();
    };
  }
  record Text(List<Token> tokens) implements Cond{}
  record Same(Text left, Text right) implements Cond{}
  record Different(Text left, Text right) implements Cond{}
  ///The body is a Text, a Same or a Different.
  record Not(Cond body) implements Cond{}
  record Or(List<Cond> alternatives, List<Token> separators) implements Cond{}
  record Forall(Token.Meta element, Text set, Cond body) implements Cond{}
  record Dots() implements Cond{}
}
