package model;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public record Table(Map<String,Declared> names){
  public static final Set<String> reserved= Set.of("..", "=", "≠", "|", "or", "not", "forall");
  public static final Map<String,String> brackets= Map.of("(", ")", "[", "]", "{", "}");
  public static final Set<String> indexNonTerminals= Set.of("ℕ", "n", "m", "k", "i", "j");
  public record Declared(Role role, Slice at){}
  public enum Role{ Character, NonTerminal, Module }
  public boolean isNonTerminal(String name){ return names.containsKey(name) && names.get(name).role == Role.NonTerminal; }
  ///Declared by the design, and not by the common preface.
  public boolean isOwn(String name){ return names.containsKey(name) && !names.get(name).at.predefined(); }
  public Set<String> with(Role role){
    return names.entrySet().stream().filter(e -> e.getValue().role == role).map(Map.Entry::getKey).collect(Collectors.toSet());
  }
}
