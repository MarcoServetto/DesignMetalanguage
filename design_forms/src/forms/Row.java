package forms;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import model.Section.Constraint;
import model.Section.Premise;
import model.Section.Step;
import model.Token;

///One line of a Notation or of a Story. A line ".." has no tokens. Lines with the same stage share a letter.
record Row(int stage, String keyword, List<Token> tokens, Optional<List<Token>> undefinedError, List<String> above, String comment){
  static Row of(int stage, String keyword, List<Token> tokens){ return new Row(stage, keyword, tokens, Optional.empty(), List.of(), ""); }
  static Row of(Premise p){ return new Row(0, "", p.tokens(), Optional.empty(), p.line().above(), p.line().comment()); }
  static Row of(Constraint c){ return new Row(0, "", c.tokens(), Optional.empty(), c.line().above(), c.line().comment()); }
  static Row of(Step s){ return new Row(s.stage() * 10, s.keyword(), s.tokens(), s.undefinedError(), s.line().above(), s.line().comment()); }
  static List<Row> set(List<Row> rows, int i, Row r){ return IntStream.range(0, rows.size()).mapToObj(j -> j == i ? r : rows.get(j)).toList(); }
  static List<Row> add(List<Row> rows, Row r){
    var res= new ArrayList<>(rows);
    res.add(r);
    return List.copyOf(res);
  }
  static boolean isAlone(List<Row> rows, int i){ return IntStream.of(i - 1, i, i + 1).noneMatch(j -> 0 <= j && j < rows.size() && rows.get(j).isDots()); }
  Row with(List<Token> tokens){ return new Row(stage, keyword, tokens, undefinedError, above, comment); }
  Row as(int stage, String keyword){ return new Row(stage, keyword, tokens, undefinedError, above, comment); }
  Row bare(){ return of(stage, keyword, tokens); }
  boolean isDots(){ return tokens.isEmpty(); }
  boolean isAction(){ return keyword.startsWith("action"); }
}
