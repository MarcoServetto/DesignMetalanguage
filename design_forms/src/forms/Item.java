package forms;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import model.Token;
import parser.Sequences;

///A piece of a text: a character, any text of a nonterminal, or a sequence.
sealed interface Item{
  record Lit(String text) implements Item{}
  record Form(String nonTerminal) implements Item{}
  record Repeat(List<Item> element, String separator, boolean canBeEmpty) implements Item{}
  static List<Item> of(List<Token> ts){
    var res= new ArrayList<Item>();
    var from= 0;
    for (int at= 0; at < ts.size(); at += 1){
      if (!(ts.get(at) instanceof Token.Seq dots)){ continue; }
      var size= Sequences.size(ts, at);
      ts.subList(from, at - size).forEach(t -> res.add(of(t)));
      var first= ts.subList(at - size, at);
      var last= ts.subList(at + 1, at + 1 + size);
      var startsAtOne= IntStream.range(0, size).anyMatch(i -> !first.get(i).is(last.get(i).text()) && ((Token.Meta)first.get(i)).index().equals("1"));
      res.add(new Repeat(first.stream().map(Item::of).toList(), dots.separator(), startsAtOne));
      from = at + size + 1;
    }
    ts.subList(from, ts.size()).forEach(t -> res.add(of(t)));
    return List.copyOf(res);
  }
  static Item of(Token t){
    return switch(t){
      case Token.Char c -> new Lit(c.text());
      case Token.Meta m -> new Form(m.nonTerminal());
      case Token.Wild w -> new Form(w.nonTerminal());
      case Token.Seq _, Token.Reserved _ -> throw new AssertionError(t);
    };
  }
}
