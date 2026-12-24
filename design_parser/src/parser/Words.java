package parser;

import message.Slice;

final class Words{
  static boolean isWord(int c){ return Character.isLetterOrDigit(c) || c == '_' || c == '\''; }
  static boolean isSymbol(int c){ return !isWord(c) && " \",;()[]{}".indexOf(c) == -1; }
  static Slice chunk(Slice s, int i){
    var from= s.text().lastIndexOf(' ', i) + 1;
    var to= s.text().indexOf(' ', i);
    return s.sub(from, to == -1 ? s.size() : to);
  }
}
