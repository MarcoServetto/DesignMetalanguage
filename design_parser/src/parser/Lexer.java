package parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import message.DesignError;
import message.Err;
import model.Slice;
import model.Source;
import model.Table;
import model.Token;

public record Lexer(Table table){
  private static final Pattern literal= Pattern.compile("\"[^\"]*\"|0|-?[1-9][0-9]*");
  private static final Pattern number= Pattern.compile("0|[1-9][0-9]*");
  private static final Pattern shortIndex= Pattern.compile(number+"|[nmkij]");
  private static final Pattern underscore= Pattern.compile("_");
  private static final Pattern apostrophes= Pattern.compile("'*");
  private static final Pattern sign= Pattern.compile("[+-]");
  private static final Pattern lookAlike= Pattern.compile(Undeclared.lookAlike);
  private record Index(String text, Slice rest){}
  public List<Token> of(Slice s){
    var out= new ArrayList<Token>();
    var rest= s.strip();
    while (!rest.isEmpty()){
      var next= next(s, rest);
      if (next.isEmpty()){ throw error(s, rest, out); }
      out.add(next.get());
      rest = rest.sub(next.get().at().size()).strip();
    }
    return List.copyOf(out);
  }
  public boolean reads(String text, List<Token> expected){
    try{ return texts(of(Source.of("", text).line(0))).equals(texts(expected)); }
    catch (DesignError e){ return false; }
  }
  private static List<String> texts(List<Token> ts){ return ts.stream().map(Token::text).toList(); }
  private DesignError error(Slice s, Slice rest, List<Token> before){
    if (rest.text().startsWith("\"")){ return Err.unclosedString(rest); }
    if (!rest.text().startsWith("..")){ return Undeclared.of(table, s, rest, before); }
    var i= rest.from() - s.from();
    var start= s.text().lastIndexOf(' ', i) + 1;
    var word= s.sub(start, i + (rest.text()+" ").indexOf(' '));
    return Err.gluedDots(word, rest.sub(0, 2), s.sub(0, start).strip().text());
  }
  private Optional<Token> next(Slice s, Slice rest){
    var token= rest.text().startsWith("..") ? Optional.<Token>empty() : single(rest);
    var separator= token.map(Token::text).orElse("");
    var dots= separator+".."+separator;
    var spaced= (" "+s.text()+" ").startsWith(" "+dots+" ", rest.from() - s.from());
    return spaced ? Optional.of(new Token.Seq(separator, rest.sub(0, dots.length()))) : token;
  }
  private Optional<Token> single(Slice s){
    var min= match(lookAlike, s).mapToInt(Slice::size).findFirst().orElse(0);
    return Stream.of(chars(match(literal, s)), wilds(s), metas(s),
      prefixes(s).filter(p -> Table.reserved.contains(p.text())).map(p -> new Token.Reserved(p.text(), p)),
      chars(prefixes(s).filter(p -> table.names().containsKey(p.text()) && !table.isNonTerminal(p.text())))
      ).<Token>flatMap(ts -> ts).reduce(Lexer::longest).filter(t -> t.at().size() >= min);
  }
  private static <T extends Token> T longest(T a, T b){ return b.at().size() > a.at().size() ? b : a; }
  private static Stream<Slice> match(Pattern p, Slice s){
    var m= p.matcher(s.text());
    return m.lookingAt() ? Stream.of(s.sub(0, m.end())) : Stream.empty();
  }
  ///A name contains no space.
  private Stream<Slice> prefixes(Slice s){
    var longest= table.names().keySet().stream().mapToInt(String::length).max().getAsInt();
    var size= Math.min((s.text()+" ").indexOf(' '), longest);
    return IntStream.range(0, size).mapToObj(i -> s.sub(0, size - i));
  }
  private static Stream<Token> chars(Stream<Slice> ss){ return ss.map(s -> new Token.Char(s.text(), s)); }
  private Stream<Slice> nonTerminals(Slice s){ return prefixes(s).filter(p -> table.isNonTerminal(p.text())); }
  private Stream<Token> wilds(Slice s){
    return match(underscore, s).flatMap(u -> Stream.concat(
      nonTerminals(s.sub(1)).map(n -> new Token.Wild(n.text(), s.sub(0, n.size() + 1))),
      Stream.of(new Token.Wild("Symbol", u))));
  }
  private Stream<Token.Meta> metas(Slice s){ return nonTerminals(s).map(n -> meta(s, n)); }
  private Token.Meta meta(Slice s, Slice name){
    var primes= match(apostrophes, s.sub(name.size())).findFirst().get().size();
    var index= index(s.sub(name.size() + primes));
    return new Token.Meta(name.text(), primes, index.text, s.sub(0, s.size() - index.rest.size()));
  }
  private Index index(Slice s){
    return match(shortIndex, s).map(at -> new Index(at.text(), s.sub(at.size()))).findFirst()
      .or(() -> s.text().startsWith("(") ? sum(s.sub(1)) : Optional.empty()).orElse(new Index("", s));
  }
  private Optional<Index> sum(Slice s){
    return Stream.concat(chars(match(number, s)), metas(s).filter(m -> Table.indexNonTerminals.contains(m.nonTerminal())))
      .reduce(Lexer::longest).flatMap(t -> sum(t.text(), s.sub(t.at().size())));
  }
  private Optional<Index> sum(String soFar, Slice rest){
    if (rest.text().startsWith(")")){ return Optional.of(new Index(soFar, rest.sub(1))); }
    return match(sign, rest).findFirst().flatMap(op -> sum(rest.sub(1)).map(i -> new Index(soFar+op.text()+i.text, i.rest)));
  }
  ///The nonterminal of the metavariable written name, if name has an index or apostrophes.
  public Optional<String> indexed(String name){
    return metas(Source.of("", name).line(0)).filter(m -> m.at().size() == name.length()).map(Token.Meta::nonTerminal).filter(n -> !n.equals(name)).findFirst();
  }
}
