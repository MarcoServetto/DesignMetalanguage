package forms;

import java.util.List;

import model.Token;

///One text of the design, where every sequence is written with the two elements before and after the dots: every token is one item.
record Text(Language language, List<Token> tokens, Fit sure, Fit maybe){
  static Text of(Language language, List<Token> all, boolean replace){
    var tokens= all.stream().filter(t -> !(t instanceof Token.Seq s && s.separator().isEmpty())).toList();
    var items= tokens.stream().map(Item::of).toList();
    return new Text(language, tokens, new Fit(language, items, replace, false), new Fit(language, items, replace, true));
  }
}
