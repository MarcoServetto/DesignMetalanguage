package forms;

import java.util.List;

import message.Message;
import model.Block;
import model.Token;

///The form that a Signature, a Todo, a Terminology or a Define gives to its texts.
record Shape(Language language, Block block, List<Token> tokens, List<Item> form){
  Shape(Language language, Block block, List<Token> tokens){ this(language, block, tokens, Item.of(tokens)); }
  String where(){
    var at= tokens.getFirst().at();
    var place= at.predefined() ? "of the common preface" : "at "+Message.disp(at.source().name())+" line "+(at.line() + 1);
    return Message.disp(block.kind().keyword)+" "+Message.disp(at.upTo(tokens.getLast().at()).text())+" "+place;
  }
}
