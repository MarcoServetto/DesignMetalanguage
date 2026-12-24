package model;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import message.Slice;

public record Table(LinkedHashMap<String,Declared> names){
  public static final Set<String> reserved= Set.of("..", "=", "≠", "|", "or", "not", "forall");
  public static final Set<String> indexNonTerminals= Set.of("ℕ", "n", "m", "k", "i", "j");
  public record Declared(Role role, Slice at, boolean predefined){}
  public enum Role{ Character, NonTerminal, Module }
  public boolean isNonTerminal(String name){ return names.containsKey(name) && names.get(name).role == Role.NonTerminal; }
  public Set<String> nonTerminals(){ return with(Role.NonTerminal); }
  public Set<String> modules(){ return with(Role.Module); }
  private Set<String> with(Role role){
    return names.entrySet().stream().filter(e -> e.getValue().role == role).map(Map.Entry::getKey).collect(Collectors.toSet());
  }
}
