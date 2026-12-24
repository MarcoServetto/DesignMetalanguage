package model;

import java.util.List;

public sealed interface Cond{
  record Text(List<Token> tokens) implements Cond{}
  record Same(Text left, Text right) implements Cond{}
  record Different(Text left, Text right) implements Cond{}
  record Not(Text text) implements Cond{}
  record NotSame(Text left, Text right) implements Cond{}
  record Or(List<Cond> alternatives, List<Token> separators) implements Cond{}
  record Forall(Token.Meta element, Text set, Cond body) implements Cond{}
  record Dots() implements Cond{}
}
