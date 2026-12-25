package forms;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import model.Token;
import parser.Sequences;

///A piece of a text: a character, any text of a nonterminal, or a sequence.
sealed interface Item{
  ///The items of a sequence, or the item itself.
  default Stream<Item> parts(){ return this instanceof Repeat r ? Stream.concat(r.element.stream().flatMap(Item::parts), r.separator.isEmpty() ? Stream.of() : Stream.of(new Lit(r.separator))) : Stream.of(this); }
  record Lit(String text) implements Item{}
  ///The characters except are the ones that a Well formedness line excludes.
  record Form(String nonTerminal, Set<Lit> except) implements Item{ Form(String nonTerminal){ this(nonTerminal, Set.of()); } }
  record Repeat(List<Item> element, String separator, boolean canBeEmpty) implements Item{
    Repeat notEmpty(){ return new Repeat(element, separator, false); }
    ///The element, or two shorter sequences. With isText the first one is a single element, so every sequence is written in one way.
    List<List<Item>> productions(boolean isText){
      var part= separator.isEmpty() ? this : notEmpty();
      var two= new ArrayList<>(isText ? element : List.of(part));
      if (!separator.isEmpty()){ two.add(new Lit(separator)); }
      two.add(part);
      return canBeEmpty ? List.of(List.of(), element, two) : List.of(element, two);
    }
  }
  static List<Item> of(List<Token> ts){
    var res= new ArrayList<Item>();
    for (int at= 0; at < ts.size(); at += 1){
      if (!(ts.get(at) instanceof Token.Seq dots)){ res.add(of(ts.get(at))); continue; }
      var size= Sequences.size(ts, at);
      var element= res.subList(res.size() - size, res.size());
      var repeat= new Repeat(List.copyOf(element), dots.separator(), startsAtOne(ts.subList(at - size, at), ts.subList(at + 1, at + 1 + size)));
      element.clear();
      res.add(repeat);
      at += size;
    }
    return List.copyOf(res);
  }
  private static boolean startsAtOne(List<Token> first, List<Token> last){
    return IntStream.range(0, first.size()).anyMatch(i -> !first.get(i).is(last.get(i).text()) && ((Token.Meta)first.get(i)).index().equals("1"));
  }
  static Item of(Token t){
    return switch(t){
      case Token.Char c -> new Lit(c.text());
      case Token.Meta m -> new Form(m.nonTerminal());
      case Token.Wild w -> new Form(w.nonTerminal());
      case Token.Seq s -> new Lit(s.separator());
      case Token.Reserved _ -> throw new AssertionError(t);
    };
  }
  static String show(List<Item> items){
    return items.stream().map(i -> switch(i){
      case Lit l -> l.text();
      case Form f -> f.nonTerminal();
      case Repeat r -> show(r.element())+" "+r.separator()+".."+r.separator();
    }).collect(Collectors.joining(" "));
  }
}
