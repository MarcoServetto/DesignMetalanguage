package parser;

import java.util.List;
import java.util.stream.IntStream;

import message.Err;
import model.Line;
import model.Section.Constraint;
import model.Section.Naming;
import model.Section.Productions;
import model.Section.Rule;
import model.Slice;
import model.Table;
import model.Table.Role;
import model.Token;

record Grammars(Lexer lexer){
  private static final String definition= "[^\"|]*::=.*";
  static boolean isNaming(Line line){ return !line.code().text().matches(definition); }
  static Naming naming(Line line){
    var code= line.code();
    var in= code.text().lastIndexOf(" in ");
    if (in == -1){ throw code.text().startsWith("|") ? Err.missingBackslash(code) : Err.badGrammarLine(code); }
    return new Naming(line, Declarations.split(code.sub(0, in)), code.sub(in + 4).strip());
  }
  Rule rule(Line line){ return isNaming(line) ? naming(line) : productions(line); }
  static String nonTerminal(Table table, Slice name){
    if (!table.isNonTerminal(name.text())){ throw Err.notANonTerminal(name, table.with(Role.NonTerminal)); }
    return name.text();
  }
  private Productions productions(Line line){
    var code= line.code();
    var at= code.text().indexOf("::=");
    var name= nonTerminal(lexer.table(), code.sub(0, at).strip());
    if (lexer.table().names().get(name).at().predefined() && !code.predefined()){ throw Err.predefinedProduction(code, name); }
    var tokens= lexer.of(code.sub(at + 3));
    if (tokens.isEmpty()){ throw Err.emptyAlternative(code.sub(at, at + 3), "after"); }
    var alternatives= Brackets.split(tokens, t -> t.is("|"));
    var empty= alternatives.indexOf(List.<Token>of());
    if (empty == 0){ throw Err.emptyAlternative(tokens.getFirst().at(), "before"); }
    if (empty != -1){ throw Err.emptyAlternative(tokens.stream().filter(t -> t.is("|")).toList().get(empty - 1).at(), "after"); }
    alternatives.forEach(Conditions::checkedText);
    return new Productions(line, name, tokens, alternatives);
  }
  Constraint constraint(Line line, List<Productions> all){
    var code= line.code();
    var at= code.text().indexOf("::=");
    if (!code.text().startsWith("in ") || at == -1){ throw Err.badWellFormedness(code); }
    var name= nonTerminal(lexer.table(), code.sub(3, at).strip());
    var known= all.stream().filter(p -> p.nonTerminal().equals(name)).flatMap(p -> p.alternatives().stream()).toList();
    var colons= IntStream.range(at, code.size()).filter(i -> (code.text()+" ").startsWith(" : ", i)).boxed().toList();
    if (colons.isEmpty()){ throw Err.noSpacedColon(code); }
    int colon= colons.reversed().stream().filter(c -> known.stream().anyMatch(p -> lexer.reads(code.sub(at + 3, c).text(), p))).findFirst()
      .orElseThrow(() -> Err.unknownProduction(code.sub(at + 3, colons.getFirst()).strip(), name, known));
    var condition= lexer.of(code.sub(colon + 2));
    if (condition.isEmpty()){ throw Err.noCondition(code.sub(colon + 1)); }
    Sequences.check(condition);
    return new Constraint(line, name, lexer.of(code.sub(at + 3, colon)), condition, Conditions.premise(condition));
  }
}
