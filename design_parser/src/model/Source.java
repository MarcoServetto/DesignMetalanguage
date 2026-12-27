package model;

import java.util.ArrayList;
import java.util.List;

public record Source(String name, List<String> lines, List<String> logical){
  public static Source of(String name, String text){
    var lines= List.of((text+"\n").replace("\r\n", "\n").split("\n", -1));
    var res= new Source(name, lines, new ArrayList<>(lines));
    for (int i= lines.size() - 1; i >= 0; i -= 1){
      if (res.isEscaped(i)){ res.logical.set(i, lines.get(i).substring(0, lines.get(i).length() - 1)+"  "+res.logical.get(i + 1)); }
    }
    return new Source(name, lines, List.copyOf(res.logical));
  }
  public boolean isEscaped(int i){ return i < lines.size() - 2 && lines.get(i).endsWith("\\"); }
  public Slice line(int i){ return new Slice(this, i, 0, logical.get(i).length()); }
}
