package model;

import java.util.List;
import java.util.Optional;

import message.Slice;

public sealed interface Section{
  Block block();
  record Plain(Block block) implements Section{}
  record Declaration(Block block, List<Slice> names) implements Section{}
  record Grammar(Block block, List<Rule> rules) implements Section{}
  record WellFormedness(Block block, List<Constraint> constraints) implements Section{}
  record Signature(Block block, Optional<String> nonTerminal, List<Token> text) implements Section{}
  record Notation(Block block, List<Token> conclusion, List<Premise> premises) implements Section{}
  record Todo(Block block, List<Token> text) implements Section{}
  record Story(Block block, List<Token> head, List<Slice> rejected, List<Step> steps) implements Section{}

  sealed interface Rule{}
  record Naming(Line line, List<Slice> names, String nonTerminal) implements Rule{}
  record Productions(List<Line> lines, String nonTerminal, List<List<Token>> alternatives) implements Rule{}
  record Constraint(Line line, String nonTerminal, List<Token> production, List<Token> tokens, Cond condition){}
  record Premise(Line line, List<Token> tokens, Cond condition){}
  record Step(Line line, char stage, String keyword, Optional<List<Token>> undefinedError, List<Token> tokens, Cond condition){}
}
