package printer;

import model.Table;
import model.Token;

final class Spacing{
  static boolean isOpen(Token t){ return Table.brackets.containsKey(t.text()); }
  static boolean isClose(Token t){ return Table.brackets.containsValue(t.text()); }
  static boolean tight(Token a, Token b, boolean inBrackets){
    if (a.is("not") && b.is("(")){ return true; }
    if (!(isText(a) && isText(b))){ return false; }
    if (isClose(b) || isOpen(a)){ return true; }
    if (inBrackets && (a.is(",") || a.is("←") || b.is("←"))){ return true; }
    if (a.is(",")){ return false; }
    var first= b.text().charAt(0);
    if (b.is(",") || b.is(";") || first == '.' || first == '$' || a.is("@")){ return true; }
    var isName= a instanceof Token.Meta || a instanceof Token.Wild;
    var isWord= isName || Character.isLetter(a.text().codePointBefore(a.text().length()));
    var closed= isName || isClose(a) || a.is(".");
    if (b.is("(")){ return isWord || closed; }
    if (b.is("[")){ return closed; }
    return a.is(".") && (b instanceof Token.Meta || b instanceof Token.Wild || first == '"');
  }
  private static boolean isText(Token t){ return !(t instanceof Token.Seq || t instanceof Token.Reserved); }
}
