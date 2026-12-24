package parser;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import message.DesignErrors.Collector;
import message.Err;
import message.Slice;
import model.Block;
import model.Kind;
import model.Section.Naming;
import model.Table;
import model.Table.Declared;
import model.Table.Role;

final class Declarations{
  private final LinkedHashMap<String,Declared> names= new LinkedHashMap<>();
  private final Table table= new Table(names);
  private final Collector errors;
  private final Slice preface;
  private Declarations(Collector errors, Slice preface){
    this.errors = errors;
    this.preface = preface;
    names.put(",", new Declared(Role.Character, preface, true));
  }
  static Table of(List<Block> blocks, Slice preface, Collector errors){
    var res= new Declarations(errors, preface);
    res.all(blocks);
    return res.table;
  }
  private void all(List<Block> blocks){
    blocks.stream().filter(b -> b.kind().content == Kind.Content.List).forEach(this::list);
    var namings= blocks.stream().filter(b -> b.kind() == Kind.Grammar).toList();
    namings.forEach(b -> attempt(b, () -> namings(b).forEach(n -> naming(b, n, namings))));
    names.forEach((n, d) -> errors.attempt("the declaration of "+message.Message.disp(n), d.at(), () -> ambiguous(n, d)));
  }
  private void attempt(Block b, Runnable r){ errors.attempt(Blocks.header(b.kind()), b.head().code(), r); }
  private void list(Block b){
    var role= b.kind() == Kind.Modules ? Role.Module : b.kind() == Kind.NonTerminals ? Role.NonTerminal : Role.Character;
    if (!b.content().isEmpty()){ split(b.content()).forEach(n -> attempt(b, () -> declare(n, role))); }
  }
  static List<Slice> split(Slice list){
    var res= new ArrayList<Slice>();
    var from= 0;
    for (var part : list.text().split(",", -1)){
      res.add(list.sub(from, from + part.length()).strip());
      from += part.length() + 1;
    }
    return List.copyOf(res);
  }
  private static Stream<Naming> namings(Block b){
    return Grammars.logicalLines(b.lines()).stream().filter(Grammars::isNaming).map(Grammars::naming);
  }
  private void naming(Block b, Naming n, List<Block> grammars){
    var at= n.line().code();
    if (!table.isNonTerminal(n.nonTerminal())){ throw Err.namingUndeclared(at, n.nonTerminal(), table.nonTerminals()); }
    var predefined= names.get(n.nonTerminal()).predefined();
    var defined= grammars.stream().flatMap(g -> g.lines().stream()).anyMatch(l -> defines(l.code().text(), n.nonTerminal()));
    if (predefined || defined){ throw Err.namingDefined(at, n.nonTerminal(), predefined); }
    n.names().forEach(name -> attempt(b, () -> declare(name, Role.Character)));
  }
  private static boolean defines(String line, String name){
    return line.contains("::=") && line.substring(0, line.indexOf("::=")).strip().equals(name);
  }
  private void declare(Slice name, Role role){
    Names.check(name, role);
    var old= names.putIfAbsent(name.text(), new Declared(role, name, name.source() == preface.source()));
    if (old != null){ throw Err.alreadyDeclared(name, old); }
  }
  private void ambiguous(String name, Declared d){
    new Lexer(table).wholeMeta(name).ifPresent(n -> { throw Err.ambiguousName(d.at(), n); });
  }
}
