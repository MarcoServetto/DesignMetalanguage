package forms;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import model.Source;
import model.Token;
import parser.Lexer;

///The metavariables used by one section, and the new ones.
final class Scope{
  private final Lexer lexer;
  private final Set<String> names;
  private final Set<String> indexes;
  Scope(Lexer lexer, Stream<Token> used){
    this.lexer = lexer;
    var metas= used.<Token.Meta>flatMap(t -> t instanceof Token.Meta m ? Stream.of(m) : Stream.of()).toList();
    names = metas.stream().map(m -> name(m.nonTerminal(), m.primes())).collect(Collectors.toCollection(HashSet::new));
    indexes = metas.stream().map(Token.Meta::index).collect(Collectors.toCollection(HashSet::new));
  }
  static String name(String nonTerminal, int primes){ return nonTerminal+"'".repeat(primes); }
  String fresh(String nonTerminal){
    return IntStream.iterate(0, i -> i + 1).mapToObj(i -> name(nonTerminal, i)).filter(names::add).findFirst().get();
  }
  String freshIndex(){ return Stream.of("n", "m", "k", "i", "j").filter(c -> indexes.stream().noneMatch(i -> i.contains(c))).findFirst().filter(indexes::add).orElseThrow(); }
  List<Token> tokens(String text){ return lexer.of(Source.of("", text).line(0)); }
  static String indexed(String name, String index){ return name+(index.matches("[0-9]*|[nmkij]") ? index : "("+index+")"); }
}
