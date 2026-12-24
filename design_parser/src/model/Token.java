package model;

import message.Slice;

public sealed interface Token{
  String text();
  Slice at();
  default boolean is(String text){ return text().equals(text); }
  record Char(String text, Slice at) implements Token{}
  record Meta(String nonTerminal, int primes, String index, Slice at) implements Token{
    @Override public String text(){
      var simple= index.matches("[0-9]*|[nmkij]");
      return nonTerminal+"'".repeat(primes)+(simple ? index : "("+index+")");
    }
    public boolean sameButIndex(Meta other){ return nonTerminal.equals(other.nonTerminal) && primes == other.primes; }
  }
  record Wild(String nonTerminal, Slice at) implements Token{
    @Override public String text(){ return "_"+nonTerminal; }
  }
  record Seq(String separator, Slice at) implements Token{
    @Override public String text(){ return separator+".."+separator; }
  }
  record Reserved(String text, Slice at) implements Token{}
}
