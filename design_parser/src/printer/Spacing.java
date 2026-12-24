package printer;

import model.Token;

final class Spacing{
  static boolean space(Token a, Token b){ return !tight(a, b); }
  private static boolean tight(Token a, Token b){
    if (a.is("not") && b.is("(")){ return true; }
    if (!(isText(a) && isText(b))){ return false; }
    if (")]}".contains(b.text()) || "([{".contains(a.text())){ return true; }
    var first= b.text().charAt(0);
    if (b.is(",") || b.is(";") || first == '.' || first == '$' || a.is("@")){ return true; }
    var isName= a instanceof Token.Meta || a instanceof Token.Wild;
    var isWord= isName || Character.isLetter(a.text().codePointBefore(a.text().length()));
    var closed= isName || ")]}.".contains(a.text());
    if (b.is("(")){ return isWord || closed; }
    if (b.is("[")){ return closed; }
    return a.is(".") && Character.isLetter(b.text().codePointAt(0));
  }
  private static boolean isText(Token t){ return !(t instanceof Token.Seq || t instanceof Token.Reserved); }
}
