package model;

import java.util.List;

public record Source(String name, List<String> lines){
  public static Source of(String name, String text){
    return new Source(name, List.of((text+"\n").replace("\r\n", "\n").split("\n", -1)));
  }
  public Slice line(int i){ return new Slice(this, i, 0, lines.get(i).length()); }
}
