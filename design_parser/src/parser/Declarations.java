package parser;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import message.DesignErrors.Collector;
import message.Err;
import model.Block;
import model.Kind;
import model.Slice;
import model.Table;
import model.Table.Declared;
import model.Table.Role;

final class Declarations{
  static Table of(List<Block> blocks, Collector errors){
    var names= new LinkedHashMap<String,Declared>();
    names.put(",", new Declared(Role.Character, Preface.source.line(0), true));
    blocks.forEach(b -> errors.attempt(b, () -> declare(names, b, errors)));
    var table= new Table(names);
    names.forEach((n, d) -> errors.attempt(() -> new Lexer(table).indexed(n).ifPresent(m -> { throw Err.ambiguousName(d.at(), names.get(m), m); })));
    return table;
  }
  private static Role role(Block b){
    return switch(b.kind()){
      case NonTerminals -> Role.NonTerminal;
      case Modules -> Role.Module;
      default -> Role.Character;
    };
  }
  private static List<Slice> names(Block b){
    return switch(b.kind()){
      case Characters, NonTerminals, Modules -> split(b.content());
      case Grammar -> Grammars.logicalLines(b.lines()).stream().filter(Grammars::isNaming).flatMap(l -> Grammars.naming(l).names().stream()).toList();
      default -> List.of();
    };
  }
  static List<Slice> split(Slice list){
    var res= new ArrayList<Slice>();
    var from= 0;
    for (var part : list.isEmpty() ? new String[0] : list.text().split(",", -1)){
      res.add(list.sub(from, from + part.length()).strip());
      from += part.length() + 1;
    }
    return List.copyOf(res);
  }
  private static void declare(Map<String,Declared> names, Block b, Collector errors){
    var rule= b.kind() == Kind.Grammar ? "\nA line \"a,b,c in X\" declares new characters of form X." : "";
    var clash= new ArrayList<Slice>();
    names(b).forEach(n -> errors.attempt(b, () -> {
      problem(n.text(), role(b)).ifPresent(p -> { throw Err.badName(n, p+rule); });
      var old= names.putIfAbsent(n.text(), new Declared(role(b), n, n.source() == Preface.source));
      if (old != null && !old.predefined()){ throw Err.alreadyDeclared(n, old, rule); }
      if (old != null){ clash.add(n); }
    }));
    if (!clash.isEmpty()){ errors.attempt(b, () -> { throw Err.alreadyPredefined(clash, rule); }); }
  }
  private static Optional<String> problem(String n, Role role){
    if (n.isEmpty()){ return Optional.of(Err.noName); }
    if (n.contains(" ")){ return Optional.of(Err.nameWithSpace); }
    if (n.contains("\"")){ return Optional.of(n.matches("\".*\"") ? Err.nameIsString : Err.nameWithQuote); }
    if (n.matches("-?[0-9]+")){ return Optional.of(Err.nameIsInteger); }
    if (Table.reserved.contains(n)){ return Optional.of(Err.nameReserved); }
    if (n.contains("..")){ return Optional.of(Err.nameWithDots); }
    if (n.startsWith("_")){ return Optional.of(Err.nameIsWildcard); }
    if (role != Role.NonTerminal){ return Optional.empty(); }
    if (n.matches(".*\\p{Nd}")){ return Optional.of(Err.nonTerminalWithDigit); }
    return n.matches("[\\p{L}\\p{Nd}_]+") ? Optional.empty() : Optional.of(Err.nonTerminalWithSymbol);
  }
}
