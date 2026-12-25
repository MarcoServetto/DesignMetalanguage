package forms;

import java.util.List;
import java.util.stream.IntStream;

import message.Message;
import model.Block;
import model.Token;

///The form that a Signature, a Todo, a Terminology or a Define gives to its texts.
record Shape(Block block, List<Token> tokens, List<Item> form, List<Token> name){
  Shape(Block block, List<Token> tokens){ this(block, tokens, Item.of(tokens), CheckForms.name(tokens)); }
  String where(){
    var at= tokens.getFirst().at();
    var place= at.predefined() ? "of the common preface" : "at "+Message.disp(at.source().name())+" line "+(at.line() + 1);
    return Message.disp(block.kind().keyword)+" "+Message.disp(text())+" "+place;
  }
  ///The error of an "action propagate" is written in another line.
  private String text(){
    var error= IntStream.range(0, tokens.size()).filter(i -> tokens.get(i).is("throws") && !tokens.get(i).at().text().equals("throws")).findFirst();
    if (error.isEmpty()){ return text(tokens); }
    return text(tokens.subList(0, error.getAsInt()))+" throws "+text(tokens.subList(error.getAsInt() + 1, tokens.size()));
  }
  private static String text(List<Token> ts){ return ts.getFirst().at().upTo(ts.getLast().at()).text(); }
}
