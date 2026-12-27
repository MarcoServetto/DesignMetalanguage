package model;

public record Slice(Source source, int start, int from, int to){
  public Slice{ assert 0 <= from && from <= to && to <= source.logical().get(start).length(); }
  public String text(){ return source.logical().get(start).substring(from, to); }
  public int size(){ return to - from; }
  public boolean isEmpty(){ return from == to; }
  public boolean has(int i){ return from <= i && i < to; }
  public boolean predefined(){ return source == Preface.source; }
  public Slice sub(int a, int b){ return new Slice(source, start, from + a, from + b); }
  public Slice sub(int a){ return sub(a, size()); }
  public Slice strip(){
    var t= text();
    var start= t.length() - t.stripLeading().length();
    return t.isBlank() ? sub(0, 0) : sub(start, t.stripTrailing().length());
  }
  public Slice upTo(Slice last){
    assert start == last.start;
    return new Slice(source, start, from, last.to);
  }
  public int line(){ return physical().start; }
  public boolean isContinued(){ return sub(size()).line() != line(); }
  public Slice physical(){
    var size= source.lines().get(start).length();
    return from > size ? new Slice(source, start + 1, from - size - 1, to - size - 1).physical() : new Slice(source, start, from, Math.min(to, size));
  }
}
