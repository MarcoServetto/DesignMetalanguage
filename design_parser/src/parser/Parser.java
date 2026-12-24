package parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import message.DesignErrors;
import message.DesignErrors.Collector;
import message.Err;
import message.Slice;
import message.Source;
import model.Block;
import model.Design;
import model.Design.File;
import model.Kind;
import model.Line;
import model.Section;
import model.Section.*;
import model.Table;
import model.Token;

public final class Parser{
  private record Blocked(Source source, List<Block> blocks){}
  public static Design of(List<Source> user){
    var files= DesignErrors.round(errors -> Stream.concat(Stream.of(Preface.source), user.stream())
      .map(s -> new Blocked(s, Blocks.of(s, errors))).toList());
    DesignErrors.round(errors -> { files.forEach(f -> placement(f.blocks, errors)); return 0; });
    var blocks= files.stream().flatMap(f -> f.blocks.stream()).toList();
    var table= DesignErrors.round(errors -> Declarations.of(blocks, Preface.source.line(0), errors));
    var parser= new Parser(new Lexer(table));
    var grammar= DesignErrors.round(errors -> parser.grammar(blocks, errors));
    var res= DesignErrors.round(errors -> files.stream().map(f -> new File(f.source, parser.sections(f.blocks, grammar, errors))).toList());
    DesignErrors.round(errors -> { Checks.of(table, res.stream().flatMap(f -> f.sections().stream()).toList(), errors); return 0; });
    return new Design(table, res.subList(1, res.size()));
  }
  private final Lexer lexer;
  private Parser(Lexer lexer){ this.lexer = lexer; }
  private static void placement(List<Block> all, Collector errors){
    var last= Optional.<Block>empty();
    for (var b : all){
      if (b.kind() == Kind.Comments){ continue; }
      var before= last;
      var after= last.map(Block::kind).orElse(Kind.Comments);
      var bad= b.kind().isNotation() && !after.isNotation() && after != Kind.Signature
        || b.kind() == Kind.AcceptStory && after != Kind.AimStory && after != Kind.AcceptStory;
      if (bad){ errors.attempt(() -> { throw Err.misplaced(b, before).inside(Blocks.header(b.kind()), b.head().code()); }); }
      last = Optional.of(b);
    }
  }
  private List<Productions> grammar(List<Block> blocks, Collector errors){
    var res= new ArrayList<Productions>();
    blocks.stream().filter(b -> b.kind() == Kind.Grammar).forEach(b -> Grammars.logicalLines(b.lines()).stream()
      .filter(l -> !Grammars.isNaming(l))
      .forEach(l -> attempt(b, errors, () -> res.add(production(b, l)))));
    return List.copyOf(res);
  }
  private Productions production(Block b, List<Line> logical){
    var res= (Productions)new Grammars(lexer).rule(logical);
    var predefined= lexer.table().names().get(res.nonTerminal()).predefined() && b.head().code().source() != Preface.source;
    if (predefined){ throw Err.predefinedProduction(logical.getFirst().code(), res.nonTerminal()); }
    return res;
  }
  private static void attempt(Block b, Collector errors, Runnable r){ errors.attempt(Blocks.header(b.kind()), b.head().code(), r); }
  private List<Section> sections(List<Block> blocks, List<Productions> grammar, Collector errors){
    var res= new ArrayList<Section>();
    blocks.forEach(b -> attempt(b, errors, () -> res.add(section(b, grammar))));
    return List.copyOf(res);
  }
  private Section section(Block b, List<Productions> grammar){
    return switch(b.kind()){
      case Characters, NonTerminals, Modules -> new Declaration(b, b.content().isEmpty() ? List.of() : Declarations.split(b.content()));
      case Grammar -> new Grammar(b, Grammars.logicalLines(b.lines()).stream().map(new Grammars(lexer)::rule).toList());
      case WellFormedness -> new WellFormedness(b, b.lines().stream().map(l -> new Grammars(lexer).constraint(l, grammar)).toList());
      case Signature -> new Signature(b, b.name().map(n -> signatureName(n, grammar)), text(b));
      case Notation, NotationNoReplacement -> new Premises(lexer).notation(b);
      case Todo -> new Todo(b, text(b));
      case Terminology, Define, Story, AimStory, AcceptStory -> new Stories(lexer).story(b);
      case Axiom, ImplementationNotes, Comments -> new Plain(b);
    };
  }
  private String signatureName(Slice name, List<Productions> grammar){
    var table= lexer.table();
    if (!table.isNonTerminal(name.text())){ throw Err.notANonTerminal(name, table.nonTerminals()); }
    var defined= table.names().get(name.text()).predefined() || grammar.stream().anyMatch(p -> p.nonTerminal().equals(name.text()));
    if (defined){ throw Err.signatureDefined(name, table.names().get(name.text()).predefined()); }
    return name.text();
  }
  private List<Token> text(Block b){
    var res= lexer.of(b.content());
    Conditions.text(res, b.content());
    Sequences.of(res);
    return res;
  }
}
