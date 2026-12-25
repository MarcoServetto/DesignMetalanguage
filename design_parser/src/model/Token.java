package model;

import java.util.regex.Pattern;

public sealed interface Token{
  String text();
  Slice at();
  default boolean is(String text){ return text().equals(text); }
  record Char(String text, Slice at) implements Token{}
  record Meta(String nonTerminal, int primes, String index, Slice at) implements Token{
    private static final Pattern simple= Pattern.compile("[0-9]*|[nmkij]");
    @Override public String text(){
      return nonTerminal+"'".repeat(primes)+(simple.matcher(index).matches() ? index : "("+index+")");
    }
  }
  record Wild(String nonTerminal, Slice at) implements Token{
    @Override public String text(){ return "_"+nonTerminal; }
  }
  record Seq(String separator, Slice at) implements Token{
    @Override public String text(){ return separator+".."+separator; }
  }
  record Reserved(String text, Slice at) implements Token{}
}
