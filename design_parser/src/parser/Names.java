package parser;

import java.util.Optional;

import message.Err;
import message.Slice;
import model.Table;
import model.Table.Role;

final class Names{
  static void check(Slice at, Role role){ problem(at.text(), role).ifPresent(p -> { throw Err.badName(at, p); }); }
  private static Optional<String> problem(String n, Role role){
    if (n.isEmpty()){ return Optional.of(Err.noName); }
    if (n.contains(" ")){ return Optional.of(Err.nameWithSpace); }
    if (n.contains("\"")){ return Optional.of(Err.nameWithQuote); }
    if (n.matches("-?[0-9]+")){ return Optional.of(Err.nameIsInteger); }
    if (Table.reserved.contains(n)){ return Optional.of(Err.nameReserved); }
    if (n.contains("..")){ return Optional.of(Err.nameWithDots); }
    if (n.startsWith("_")){ return Optional.of(Err.nameIsWildcard); }
    var last= n.charAt(n.length() - 1);
    if (role != Role.NonTerminal){ return Optional.empty(); }
    if (last >= '0' && last <= '9'){ return Optional.of(Err.nonTerminalWithDigit); }
    var letters= n.codePoints().allMatch(c -> Character.isLetterOrDigit(c) || c == '_');
    return letters ? Optional.empty() : Optional.of(Err.nonTerminalWithSymbol);
  }
}
