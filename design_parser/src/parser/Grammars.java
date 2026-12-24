package parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import message.Err;
import model.Line;
import model.Section.Constraint;
import model.Section.Naming;
import model.Section.Productions;
import model.Section.Rule;
import model.Slice;
import model.Table.Role;
import model.Token;

///The signed nonterminals are the ones with a named Signature.
record Grammars(Lexer lexer, List<Productions> all, List<Slice> signed){
  private static final String definition= "[^\"|]*::=.*";
  static List<List<Line>> logicalLines(List<Line> lines){
    var res= new ArrayList<List<Line>>();
    var current= new ArrayList<Line>();
    for (var line : lines){
      var starts= current.isEmpty();
      if (starts && line.code().text().startsWith("|") && !line.code().text().contains(" in ")){ throw Err.missingBackslash(line, res.isEmpty() ? Optional.empty() : Optional.of(res.getLast().getLast())); }
      if (!starts && line.code().text().matches(definition)){ throw Err.extraBackslash(line); }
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
    return isContinued(line) ? code.sub(0, code.size() - 1) : code;
  }
  static boolean isNaming(List<Line> logical){ return !logical.getFirst().code().text().matches(definition); }
  static Naming naming(List<Line> logical){
    var code= logical.getFirst().code();
    var in= code.text().lastIndexOf(" in ");
    if (in == -1 || logical.size() != 1){ throw Err.badGrammarLine(code); }
    return new Naming(logical.getFirst(), Declarations.split(code.sub(0, in)), code.sub(in + 4).strip().text());
  }
  Rule rule(List<Line> logical){
    if (!isNaming(logical)){ return productions(logical); }
    var res= naming(logical);
    var code= res.line().code();
    checkUndefined(code.sub(code.size() - res.nonTerminal().length()), Err.namingRule);
    return res;
  }
  void checkUndefined(Slice at, String rule){
    var name= nonTerminal(at);
    if (predefined(name)){ throw Err.alreadyDefined(at, "in the common preface", rule); }
    if (all.stream().anyMatch(p -> p.nonTerminal().equals(name))){ throw Err.alreadyDefined(at, "by a \"Grammar:\" line", rule); }
    if (signed.stream().anyMatch(s -> s.text().equals(name) && !s.equals(at))){ throw Err.alreadyDefined(at, "by a \"Signature "+name+":\"", rule); }
  }
  private boolean predefined(String nonTerminal){ return lexer.table().names().get(nonTerminal).predefined(); }
  private String nonTerminal(Slice name){
    if (!lexer.table().isNonTerminal(name.text())){ throw Err.notANonTerminal(name, lexer.table().with(Role.NonTerminal)); }
    return name.text();
  }
  Productions productions(List<Line> logical){
    var first= logical.getFirst().code();
    var at= first.text().indexOf("::=");
    var name= nonTerminal(first.sub(0, at).strip());
    if (predefined(name) && first.source() != Preface.source){ throw Err.predefinedProduction(first, name); }
    var tokens= new ArrayList<>(lexer.of(content(logical.getFirst()).sub(at + 3)));
    logical.stream().skip(1).forEach(l -> tokens.addAll(lexer.of(content(l))));
    if (tokens.isEmpty()){ throw Err.emptyAlternative(first.sub(at, at + 3), "after"); }
    Brackets.checkSeparators(tokens);
    var alternatives= Brackets.split(tokens, t -> t.is("|"));
    var empty= alternatives.indexOf(List.<Token>of());
    if (empty == 0){ throw Err.emptyAlternative(tokens.getFirst().at(), "before"); }
    if (empty != -1){ throw Err.emptyAlternative(tokens.stream().filter(t -> t.is("|")).toList().get(empty - 1).at(), "after"); }
    alternatives.forEach(Conditions::checkedText);
    return new Productions(logical, name, List.copyOf(tokens), alternatives);
  }
  Constraint constraint(Line line){
    var code= line.code();
    var at= code.text().indexOf("::=");
    if (!code.text().startsWith("in ") || at == -1){ throw Err.badWellFormedness(code); }
    var name= nonTerminal(code.sub(3, at).strip());
    var known= all.stream().filter(p -> p.nonTerminal().equals(name)).flatMap(p -> p.alternatives().stream()).toList();
    var colons= IntStream.range(at, code.size()).filter(i -> (code.text()+" ").startsWith(" : ", i)).boxed().toList();
    if (colons.isEmpty()){ throw Err.noSpacedColon(code); }
    int colon= colons.reversed().stream().filter(c -> known.stream().anyMatch(p -> lexer.reads(code.sub(at + 3, c).text(), p))).findFirst()
      .orElseThrow(() -> Err.unknownProduction(code.sub(at + 3, colons.getFirst()).strip(), name, known));
    var condition= lexer.of(code.sub(colon + 2));
    if (condition.isEmpty()){ throw Err.noCondition(code.sub(colon + 1)); }
    Sequences.of(condition);
    return new Constraint(line, name, lexer.of(code.sub(at + 3, colon)), condition, Conditions.premise(condition));
  }
}
