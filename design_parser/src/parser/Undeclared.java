package parser;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import message.DesignError;
import message.Err;
import model.Slice;
import model.Table;
import model.Table.Role;
import model.Token;

final class Undeclared{
  static final String lookAlike= "->|=>|<=|>=|==|!=|:=|<-(?![0-9])";
  private static final String letter= "[\\p{L}\\p{Nd}_']";
  private static final String symbol= "[^ \",;()\\[\\]{}\\p{L}\\p{Nd}_']";
  private static final Pattern words= Pattern.compile(lookAlike+"|"+symbol+"*[$.@#&]"+letter+"+|"+letter+"+|"+symbol+"+");
  static DesignError of(Table table, Slice s, Slice rest, List<Token> before){
    var i= rest.from() - s.from();
    var around= words.matcher(s.text()).results().filter(m -> m.end() > i).findFirst().get();
    var from= before.stream().map(Token::at).filter(t -> t.text().matches(symbol+"+")).mapToInt(t -> t.to() - s.from()).reduce(around.start(), Math::max);
    var word= rest.text().startsWith("where:") ? rest.sub(0, 6) : s.sub(from, around.end());
    var read= before.stream().filter(t -> t.at().from() >= word.from()).toList();
    var touching= before.stream().filter(t -> t.at().to() == rest.from()).findFirst();
    if (rest.text().startsWith("'")){ return touching.filter(t -> !t.text().matches(".*"+symbol+"|[(\\[{,;]")).map(t -> Err.apostrophe(rest.sub(0, 1), t)).orElseGet(() -> Err.singleQuote(rest.sub(0, 1))); }
    if (touching.filter(t -> t.text().endsWith("\\\"") || (t.text().startsWith("\"") && word.text().startsWith("\\"))).isPresent()){ return Err.escapedQuote(word, touching.get().at()); }
    if (word.text().startsWith("_")){ return Err.badWildcard(word, table.with(Role.NonTerminal)); }
    var candidates= Stream.concat(table.names().keySet().stream(), Table.reserved.stream()).toList();
    var startsWithName= !read.isEmpty() && read.getFirst() instanceof Token.Char && table.names().containsKey(read.getFirst().text());
    if (startsWithName){ return Err.partlyDeclared(word, s.sub(i, around.end()), read.stream().map(Token::text).toList(), candidates); }
    var english= Stream.of(s.text().split(" +")).filter(w -> w.matches("\\p{L}{2,}") && !table.names().containsKey(w)).count() > 1;
    return Err.undeclared(word, candidates, english);
  }
}
