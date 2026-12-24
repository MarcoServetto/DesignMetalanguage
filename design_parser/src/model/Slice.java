package model;

public record Slice(Source source, int line, int from, int to){
  public Slice{ assert 0 <= from && from <= to && to <= source.lines().get(line).length(); }
  public String text(){ return source.lines().get(line).substring(from, to); }
  public int size(){ return to - from; }
  public boolean isEmpty(){ return from == to; }
  public boolean has(int i){ return from <= i && i < to; }
  public boolean predefined(){ return source == Preface.source; }
  public Slice sub(int a, int b){ return new Slice(source, line, from + a, from + b); }
  public Slice sub(int a){ return sub(a, size()); }
  public Slice strip(){
    var t= text();
    var start= t.length() - t.stripLeading().length();
    return t.isBlank() ? sub(0, 0) : sub(start, t.stripTrailing().length());
  }
  public Slice upTo(Slice last){
    assert line == last.line;
    return new Slice(source, line, from, last.to);
  }
}
