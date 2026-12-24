package parser;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import message.DesignErrors.Collector;
import message.Err;
import model.Block;
import model.Cond;
import model.Design;
import model.Design.File;
import model.Kind;
import model.Line;
import model.Preface;
import model.Section;
import model.Section.*;
import model.Slice;
import model.Source;
import model.Token;

public final class Parser{
  ///The design as a person writes it. The desugared designs can have indexes that mean nothing.
  public static Design written(List<Source> user){
    var res= of(user);
    Indexes.check(res);
    return res;
  }
  public static Design of(List<Source> user){
    var errors= new Collector();
    var sources= Stream.concat(Stream.of(Preface.source), user.stream()).toList();
    user.forEach(s -> Blocks.visible(s, errors));
    errors.endRound();
    var files= sources.stream().map(s -> Blocks.of(s, errors)).toList();
    errors.endRound();
    var blocks= files.stream().flatMap(List::stream).toList();
    var lexer= new Lexer(Declarations.of(blocks, errors));
    errors.endRound();
    var parser= new Parser(new Grammars(lexer), errors);
    var grammar= blocks.stream().filter(b -> b.kind() == Kind.Grammar).flatMap(b -> parser.rules(b).stream())
      .<Productions>flatMap(r -> r instanceof Productions p ? Stream.of(p) : Stream.of()).toList();
    errors.endRound();
    var res= IntStream.range(0, files.size()).mapToObj(i -> new File(sources.get(i), parser.sections(files.get(i), grammar))).toList();
    errors.endRound();
    new Checks(lexer.table(), grammar, res.stream().flatMap(f -> f.sections().stream()).toList(), errors).all();
    errors.endRound();
    return new Design(lexer.table(), res.getFirst(), res.subList(1, res.size()));
  }
  private final Grammars grammars;
  private final Collector errors;
  private Parser(Grammars grammars, Collector errors){ this.grammars = grammars; this.errors = errors; }
  private List<Rule> rules(Block b){ return errors.each(b, Grammars.logicalLines(b.lines()), grammars::rule); }
  private List<Section> sections(List<Block> file, List<Productions> grammar){
    var res= new ArrayList<Section>();
    IntStream.range(0, file.size()).forEach(i -> errors.attempt(file.get(i), () -> {
      checkPlace(file.get(i), file.subList(0, i));
      res.add(section(file.get(i), grammar));
    }));
    return List.copyOf(res);
  }
  private static void checkPlace(Block b, List<Block> above){
    var last= above.reversed().stream().filter(p -> p.kind() != Kind.Comments).findFirst();
    var leader= b.kind().leader();
    var good= leader == b.kind() || last.filter(p -> p.kind().leader() == leader).isPresent();
    if (!good){ throw Err.misplaced(b, last); }
  }
  private Section section(Block b, List<Productions> grammar){
    return switch(b.kind()){
      case Characters, NonTerminals, Modules -> new Declaration(b, Declarations.split(b.content()));
      case Grammar -> new Grammar(b, rules(b));
      case WellFormedness -> new WellFormedness(b, errors.each(b, b.lines(), l -> grammars.constraint(l, grammar)));
      case Signature -> new Signature(b, text(b.content()));
      case Notation, NotationNoReplacement -> notation(b);
      case Todo -> new Todo(b, text(b.content()));
      case Terminology, Define, Story, AimStory, AcceptStory -> new Stories(grammars.lexer()).story(b, errors);
      case Axiom, ImplementationNotes, Comments -> new Plain(b);
    };
  }
  private List<Token> text(Slice s){ return Conditions.checkedText(grammars.lexer().of(s)); }
  private Notation notation(Block b){
    var content= b.content();
    var where= content.text().matches("(.*[^\\p{L}\\p{Nd}_$.])?where:");
    var conclusion= where ? content.sub(0, content.size() - 6) : content;
    if (where && b.lines().isEmpty()){ throw Err.whereWithoutPremises(content.sub(content.size() - 6)); }
    if (!where && !b.lines().isEmpty()){ throw Err.premisesWithoutWhere(content, b.lines().getFirst().code()); }
    if (conclusion.isEmpty()){ throw Err.emptyText(content); }
    var tokens= errors.each(b, List.of(conclusion), this::text).stream().findFirst().orElse(List.of());
    return new Notation(b, tokens, errors.each(b, b.lines(), this::premise));
  }
  private Premise premise(Line line){
    var code= line.code();
    if (!code.text().startsWith("- ")){ throw Err.notAPremise(code); }
    if (code.text().matches("- *\\.\\.")){ return new Premise(line, List.of(), new Cond.Dots()); }
    if (code.text().matches("- *forall .*") && !code.text().matches("- *forall .*∈.*,.*")){ throw Err.badForall(code); }
    var tokens= grammars.lexer().of(code.sub(2));
    var condition= Conditions.premise(tokens);
    Sequences.check(tokens);
    return new Premise(line, tokens, condition);
  }
}
