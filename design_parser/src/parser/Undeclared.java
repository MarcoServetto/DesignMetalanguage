package parser;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import message.DesignError;
import message.Err;
import message.NameSuggester;
import message.Slice;
import model.Table;
import model.Token;

final class Undeclared{
  private static final List<String> glued= List.of("->", "=>", "<=", ">=", "==", "!=", ":=", "<-");
  static Optional<String> lookAlike(Table table, String s, int i){
    return glued.stream()
      .filter(g -> s.startsWith(g, i) && !(g.equals("<-") && Lexer.digits(s, i + 2) > i + 2))
      .filter(g -> table.names().keySet().stream().noneMatch(n -> n.length() >= g.length() && s.startsWith(n, i)))
      .findFirst();
  }
  static DesignError of(Table table, Slice s, int i, List<Token> before){
    var glued= lookAlike(table, s.text(), i);
    if (glued.isPresent()){ return Err.undeclared(s.sub(i, i + glued.get().length()), candidates(table)); }
    var from= start(table, s.text(), i);
    var word= s.sub(from, end(s.text(), i));
    var read= before.stream().filter(t -> t.at().from() >= word.from()).map(Token::text).toList();
    if (s.text().charAt(i) == '\'' && !before.isEmpty() && before.getLast().at().to() == s.from() + i){ return Err.apostrophe(s.sub(i, i + 1), before.getLast()); }
    var afterString= !before.isEmpty() && before.getLast().text().endsWith("\\\"") && before.getLast().at().to() == s.from() + i;
    if (afterString){ return Err.escapedQuote(word, before.getLast().at()); }
    if (word.text().startsWith("_")){ return Err.badWildcard(word, table.nonTerminals()); }
    if (!read.isEmpty()){ return Err.partlyDeclared(word, s.sub(i, word.to() - s.from()), read, candidates(table)); }
    return Err.undeclared(word, candidates(table));
  }
  private static List<String> candidates(Table table){
    return Stream.concat(table.names().keySet().stream(), Table.reserved.stream()).toList();
  }
  private static int start(Table table, String s, int i){
    var from= i;
    if (!Words.isWord(s.codePointAt(i))){ return from; }
    while (from > 0 && Words.isWord(s.charAt(from - 1))){ from -= 1; }
    if (from == 0){ return from; }
    var sigil= s.substring(from - 1, from);
    var names= table.names().keySet();
    var isPrefix= Words.isSymbol(sigil.charAt(0)) && !names.contains(sigil) && names.stream().anyMatch(n -> n.startsWith(sigil));
    return isPrefix ? from - 1 : from;
  }
  private static int end(String s, int i){
    var word= Words.isWord(s.codePointAt(i));
    var to= i + Character.charCount(s.codePointAt(i));
    while (to < s.length() && (word ? Words.isWord(s.codePointAt(to)) : Words.isSymbol(s.codePointAt(to)))){ to += Character.charCount(s.codePointAt(to)); }
    if (!word && to < s.length() && Words.isWord(s.codePointAt(to)) && "$.@#&".indexOf(s.charAt(to - 1)) != -1){ return end(s, to); }
    return to;
  }
}
