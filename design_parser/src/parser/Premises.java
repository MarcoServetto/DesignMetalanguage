package parser;

import java.util.ArrayList;
import java.util.List;

import message.Err;
import message.Slice;
import model.Block;
import model.Cond;
import model.Line;
import model.Section.Notation;
import model.Section.Premise;
import model.Token;

record Premises(Lexer lexer){
  Notation notation(Block b){
    var content= b.content();
    var where= content.text().matches("(.* )?where:");
    var conclusion= where ? content.sub(0, content.size() - 6).strip() : content;
    if (where && b.lines().isEmpty()){ throw Err.whereWithoutPremises(content.sub(content.size() - 6)); }
    if (!where && !b.lines().isEmpty()){ throw Err.premisesWithoutWhere(content, b.lines().getFirst().code()); }
    if (conclusion.isEmpty()){ throw Err.emptyText(content); }
    var text= lexer.of(conclusion);
    Conditions.text(text, conclusion);
    Sequences.of(text);
    var premises= new ArrayList<Premise>();
    b.lines().forEach(l -> premises.add(premise(l)));
    for (int i= 0; i < premises.size(); i += 1){ checkDots(premises, i); }
    return new Notation(b, text, List.copyOf(premises));
  }
  private Premise premise(Line line){
    var code= line.code();
    if (!code.text().startsWith("- ")){ throw Err.notAPremise(code); }
    var text= code.sub(2).strip();
    if (text.text().equals("..")){ return new Premise(line, List.of(), new Cond.Dots()); }
    var tokens= lexer.of(text);
    var condition= Conditions.premise(tokens, text);
    Sequences.of(tokens);
    return new Premise(line, tokens, condition);
  }
  private static void checkDots(List<Premise> ps, int i){
    if (!(ps.get(i).condition() instanceof Cond.Dots)){ return; }
    var at= ps.get(i).line().code();
    if (i == 0 || i == ps.size() - 1 || ps.get(i + 1).condition() instanceof Cond.Dots){ throw Err.dotsNeedNeighbours(at); }
    checkTemplate(ps.get(i - 1).tokens(), ps.get(i + 1).tokens(), at);
  }
  static void checkTemplate(List<Token> before, List<Token> after, Slice at){
    var nested= before.stream().anyMatch(t -> t instanceof Token.Seq);
    if (nested){ throw Err.nestedSequence(at); }
    Sequences.problem(before, after).ifPresent(p -> { throw Err.noLineTemplate(at, p); });
  }
}
