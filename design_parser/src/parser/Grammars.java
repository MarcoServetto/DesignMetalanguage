package parser;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import message.Err;
import message.Slice;
import model.Cond;
import model.Kind;
import model.Line;
import model.Section.Constraint;
import model.Section.Naming;
import model.Section.Productions;
import model.Section.Rule;
import model.Token;

record Grammars(Lexer lexer){
  static List<List<Line>> logicalLines(List<Line> lines){
    var res= new ArrayList<List<Line>>();
    var current= new ArrayList<Line>();
    for (var line : lines){
      var starts= current.isEmpty();
      if (starts && line.code().text().startsWith("|")){ throw Err.missingBackslash(line, res.isEmpty() ? line : res.getLast().getLast()); }
      if (!starts && line.code().text().contains("::=")){ throw Err.extraBackslash(line); }
      current.add(line);
      if (isContinued(line)){ continue; }
      res.add(List.copyOf(current));
      current.clear();
    }
    if (!current.isEmpty()){ throw Err.danglingBackslash(current.getLast()); }
    return res;
  }
  private static boolean isContinued(Line line){ return line.code().text().endsWith("\\"); }
  private static Slice content(Line line){
    var code= line.code();
    return isContinued(line) ? code.sub(0, code.size() - 1).strip() : code;
  }
  static boolean isNaming(List<Line> logical){ return !logical.getFirst().code().text().contains("::="); }
  static Naming naming(List<Line> logical){
    var code= logical.getFirst().code();
    var in= code.text().lastIndexOf(" in ");
    if (in == -1 || logical.size() != 1){ throw Err.badGrammarLine(code); }
    return new Naming(logical.getFirst(), Declarations.split(code.sub(0, in).strip()), code.sub(in + 4).strip().text());
  }
  Rule rule(List<Line> logical){ return isNaming(logical) ? naming(logical) : productions(logical); }
  private Productions productions(List<Line> logical){
    var first= content(logical.getFirst());
    var at= first.text().indexOf("::=");
    var name= nonTerminal(first.sub(0, at).strip());
    var tokens= new ArrayList<>(lexer.of(first.sub(at + 3)));
    logical.stream().skip(1).forEach(l -> tokens.addAll(lexer.of(content(l))));
    var bars= IntStream.range(0, tokens.size()).filter(i -> tokens.get(i).is("|") && !Brackets.inGroup(tokens, i)).boxed().toList();
    var res= new ArrayList<List<Token>>();
    var from= 0;
    for (int bar : bars){ res.add(alternative(tokens.subList(from, bar), tokens.get(bar).at())); from = bar + 1; }
    res.add(alternative(tokens.subList(from, tokens.size()), bars.isEmpty() ? first.sub(at, at + 3) : tokens.get(from - 1).at()));
    return new Productions(logical, name, List.copyOf(res));
  }
  private String nonTerminal(Slice name){
    if (!lexer.table().isNonTerminal(name.text())){ throw Err.notANonTerminal(name, lexer.table().nonTerminals()); }
    return name.text();
  }
  private static List<Token> alternative(List<Token> tokens, Slice near){
    if (tokens.isEmpty()){ throw Err.emptyAlternative(near); }
    Conditions.text(tokens, near);
    Sequences.of(tokens);
    return List.copyOf(tokens);
  }
  Constraint constraint(Line line, List<Productions> grammar){
    var code= line.code();
    var at= code.text().indexOf("::=");
    if (!code.text().startsWith("in ") || at == -1){ throw Err.badWellFormedness(code); }
    var name= nonTerminal(code.sub(3, at).strip());
    var known= grammar.stream().filter(p -> p.nonTerminal().equals(name)).flatMap(p -> p.alternatives().stream()).toList();
    var colons= IntStream.range(at, code.size()).filter(i -> (code.text()+" ").startsWith(" : ", i)).boxed().toList().reversed();
    if (colons.isEmpty()){ throw Err.noSpacedColon(code); }
    var colon= colons.stream().filter(c -> known.stream().anyMatch(p -> sameTokens(p, lexer.lex(code.sub(at + 3, c))))).findFirst()
      .orElseThrow(() -> Err.unknownProduction(code.sub(at + 3, colons.getLast()).strip(), name, known));
    var condition= code.sub(Math.min(colon + 3, code.size()));
    if (condition.isEmpty()){ throw Err.noCondition(code.sub(colon + 1)); }
    var tokens= lexer.of(condition);
    Sequences.of(tokens);
    return new Constraint(line, name, lexer.of(code.sub(at + 3, colon)), tokens, Conditions.premise(tokens, condition));
  }
  private static boolean sameTokens(List<Token> production, Lexer.Lexed read){
    return read.error().isEmpty() && read.tokens().stream().map(Token::text).toList().equals(production.stream().map(Token::text).toList());
  }
}
