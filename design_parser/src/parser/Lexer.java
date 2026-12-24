package parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import message.DesignError;
import message.Err;
import message.Slice;
import model.Table;
import model.Table.Role;
import model.Token;

public record Lexer(Table table){
  public record Lexed(List<Token> tokens, Optional<DesignError> error){}
  public List<Token> of(Slice s){
    var res= lex(s);
    res.error().ifPresent(e -> { throw e; });
    return res.tokens();
  }
  public Lexed lex(Slice s){
    var out= new ArrayList<Token>();
    var i= 0;
    while (i < s.size()){
      if (s.text().charAt(i) == ' '){ i += 1; continue; }
      var next= next(s, i);
      if (next.isEmpty() || glued(s, next.get())){ return new Lexed(List.copyOf(out), Optional.of(error(s, i, out))); }
      out.add(next.get());
      i = next.get().at().to() - s.from();
    }
    return new Lexed(List.copyOf(out), Optional.empty());
  }
  private DesignError error(Slice s, int i, List<Token> before){
    var text= s.text();
    if (text.charAt(i) == '"'){ return Err.unclosedString(s.sub(i)); }
    if (text.startsWith("..", i)){ return Err.gluedDots(Words.chunk(s, i), s.sub(i, i + 2), table.names().containsKey(".")); }
    return Undeclared.of(table, s, i, before);
  }
  private static boolean glued(Slice s, Token t){
    return t.is("..") && !spaced(s, t.at().from() - s.from(), t.at().to() - s.from());
  }
  private static boolean spaced(Slice s, int from, int to){
    var text= s.text();
    return (from == 0 || text.charAt(from - 1) == ' ') && (to == text.length() || text.charAt(to) == ' ');
  }
  private Optional<Token> next(Slice s, int i){
    if (Undeclared.lookAlike(table, s.text(), i).isPresent()){ return Optional.empty(); }
    var single= single(s, i);
    if (single.isEmpty()){ return single; }
    var sep= single.get().text();
    var seq= sep+".."+sep;
    if (sep.equals("..") || !s.text().startsWith(seq, i) || !spaced(s, i, i + seq.length())){ return single; }
    return Optional.of(new Token.Seq(sep, s.sub(i, i + seq.length())));
  }
  private Optional<Token> single(Slice s, int i){
    return Stream.of(string(s, i), integer(s, i), wild(s, i), meta(s, i), reserved(s, i), named(s, i))
      .flatMap(Optional::stream)
      .reduce((a, b) -> b.at().size() > a.at().size() ? b : a);
  }
  private static Optional<Token> string(Slice s, int i){
    var end= s.text().charAt(i) == '"' ? s.text().indexOf('"', i + 1) : -1;
    return Optional.of(end).filter(e -> e != -1).map(e -> character(s.sub(i, e + 1)));
  }
  private static Token character(Slice at){ return new Token.Char(at.text(), at); }
  private static Optional<Token> integer(Slice s, int i){
    var minus= s.text().charAt(i) == '-' ? 1 : 0;
    var end= digits(s.text(), i + minus);
    if (end == i + minus || (minus == 1 && s.text().charAt(i + 1) == '0')){ return Optional.empty(); }
    return Optional.of(character(s.sub(i, end)));
  }
  static int digits(String s, int i){
    if (s.startsWith("0", i)){ return i + 1; }
    var end= i;
    while (end < s.length() && s.charAt(end) >= '0' && s.charAt(end) <= '9'){ end += 1; }
    return end;
  }
  private Optional<Token> named(Slice s, int i){
    return prefixes(s.text(), i).filter(n -> table.names().containsKey(n) && !table.isNonTerminal(n))
      .findFirst().map(n -> character(s.sub(i, i + n.length())));
  }
  private static Optional<Token> reserved(Slice s, int i){
    return prefixes(s.text(), i).filter(Table.reserved::contains)
      .findFirst().map(n -> reserved(n, s.sub(i, i + n.length())));
  }
  private static Token reserved(String text, Slice at){
    return text.equals("..") ? new Token.Seq("", at) : new Token.Reserved(text, at);
  }
  private Optional<Token> wild(Slice s, int i){
    if (s.text().charAt(i) != '_'){ return Optional.empty(); }
    var name= nonTerminals(s.text(), i + 1).findFirst();
    return Optional.of(new Token.Wild(name.orElse("Symbol"), s.sub(i, i + 1 + name.map(String::length).orElse(0))));
  }
  private Stream<String> nonTerminals(String s, int i){ return prefixes(s, i).filter(table::isNonTerminal); }
  private static Stream<String> prefixes(String s, int i){
    return IntStream.iterate(s.length(), e -> e > i, e -> e - 1).mapToObj(e -> s.substring(i, e));
  }
  private Optional<Token> meta(Slice s, int i){
    return meta(s.text(), i).map(m -> new Token.Meta(m.nonTerminal, m.primes, m.index, s.sub(i, m.end)));
  }
  private record Meta(String nonTerminal, int primes, String index, int end){}
  private record Index(String text, int end){}
  private Optional<Meta> meta(String s, int i){
    return nonTerminals(s, i).map(n -> meta(n, s, i + n.length())).reduce((a, b) -> b.end > a.end ? b : a);
  }
  private Meta meta(String nonTerminal, String s, int i){
    var primes= 0;
    while (s.startsWith("'", i + primes)){ primes += 1; }
    var end= i + primes;
    var index= index(s, end).orElse(new Index("", end));
    return new Meta(nonTerminal, primes, index.text, index.end);
  }
  private Optional<Index> index(String s, int i){
    var end= digits(s, i);
    if (end > i){ return Optional.of(new Index(s.substring(i, end), end)); }
    if (i < s.length() && "nmkij".indexOf(s.charAt(i)) != -1){ return Optional.of(new Index(s.substring(i, i + 1), i + 1)); }
    return s.startsWith("(", i) ? sum(s, i + 1) : Optional.empty();
  }
  private Optional<Index> sum(String s, int start){
    var res= operand(s, start);
    while (res.isPresent()){
      var soFar= res.get();
      if (s.startsWith(")", soFar.end)){ return Optional.of(new Index(soFar.text, soFar.end + 1)); }
      if (!s.startsWith("+", soFar.end) && !s.startsWith("-", soFar.end)){ return Optional.empty(); }
      res = operand(s, soFar.end + 1).map(o -> new Index(soFar.text+s.charAt(soFar.end)+o.text, o.end));
    }
    return Optional.empty();
  }
  private Optional<Index> operand(String s, int i){
    var end= digits(s, i);
    if (end > i){ return Optional.of(new Index(s.substring(i, end), end)); }
    return meta(s, i).filter(m -> Table.indexNonTerminals.contains(m.nonTerminal))
      .map(m -> new Index(new Token.Meta(m.nonTerminal, m.primes, m.index, null).text(), m.end));
  }
  Optional<String> wholeMeta(String name){
    return meta(name, 0).filter(m -> m.end == name.length() && !m.nonTerminal.equals(name)).map(Meta::nonTerminal);
  }
}
