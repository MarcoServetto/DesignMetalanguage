package examples;

import java.math.BigInteger;
import java.util.List;
import java.util.stream.Stream;

///A text with no metavariables: its characters.
final class Txt{
  static final Txt unknown= new Txt(List.of(" "));
  final List<String> characters;
  private final int hash;
  Txt(List<String> characters){
    this.characters = characters;
    hash = characters.hashCode();
  }
  static Txt of(String... characters){ return new Txt(List.of(characters)); }
  static Txt of(long number){ return of(""+number); }
  int size(){ return characters.size(); }
  String get(int i){ return characters.get(i); }
  Txt sub(int from, int to){ return from == 0 && to == size() ? this : new Txt(List.copyOf(characters.subList(from, to))); }
  ///This text with another part from a position to another one.
  Txt with(int from, int to, Txt part){ return new Txt(Stream.of(sub(0, from), part, sub(to, size())).flatMap(t -> t.characters.stream()).toList()); }
  ///Fails when the number is too large for the search.
  long number(){ return new BigInteger(characters.getFirst()).longValueExact(); }
  boolean isAt(Txt other, int at){ return at + size() <= other.size() && other.characters.subList(at, at + size()).equals(characters); }
  @Override public boolean equals(Object o){ return this == o || o instanceof Txt t && hash == t.hash && characters.equals(t.characters); }
  @Override public int hashCode(){ return hash; }
  @Override public String toString(){ return String.join(" ", characters); }
}
