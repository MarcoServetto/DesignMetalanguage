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
import model.Section;
import model.Section.*;
import model.Slice;
import model.Source;

public final class Parser{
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
    var parser= new Parser(new Grammars(lexer, productions(lexer, blocks, errors), signed(blocks)));
    errors.endRound();
    var res= IntStream.range(0, files.size()).mapToObj(i -> new File(sources.get(i), parser.sections(files.get(i), errors))).toList();
    errors.endRound();
    new Checks(lexer.table(), parser.grammars.all(), res.stream().flatMap(f -> f.sections().stream()).toList(), errors).all();
    errors.endRound();
    return new Design(lexer.table(), res.getFirst(), res.subList(1, res.size()));
  }
  private final Grammars grammars;
  private Parser(Grammars grammars){ this.grammars = grammars; }
  private static List<Productions> productions(Lexer lexer, List<Block> blocks, Collector errors){
    var res= new ArrayList<Productions>();
    blocks.stream().filter(b -> b.kind() == Kind.Grammar).forEach(b -> Grammars.logicalLines(b.lines()).stream().filter(l -> !Grammars.isNaming(l))
      .forEach(l -> errors.attempt(b, () -> res.add(new Grammars(lexer, List.of(), List.of()).productions(l)))));
    return List.copyOf(res);
  }
  private static List<Slice> signed(List<Block> blocks){
    return blocks.stream().filter(b -> b.kind() == Kind.Signature && !b.name().isEmpty()).map(Block::name).toList();
  }
  private List<Section> sections(List<Block> file, Collector errors){
    var res= new ArrayList<Section>();
    IntStream.range(0, file.size()).forEach(i -> errors.attempt(file.get(i), () -> {
      checkPlace(file.get(i), file.subList(0, i));
      res.add(section(file.get(i), errors));
    }));
    return List.copyOf(res);
  }
  private static void checkPlace(Block b, List<Block> above){
    var last= above.reversed().stream().filter(p -> p.kind() != Kind.Comments).findFirst();
    var leader= b.kind().leader();
    var good= leader == b.kind() || last.filter(p -> p.kind().leader() == leader).isPresent();
    if (!good){ throw Err.misplaced(b, last); }
  }
  private Section section(Block b, Collector errors){
    return switch(b.kind()){
      case Characters, NonTerminals, Modules -> new Declaration(b, Declarations.split(b.content()));
      case Grammar -> new Grammar(b, errors.each(b, Grammars.logicalLines(b.lines()), grammars::rule));
      case WellFormedness -> new WellFormedness(b, errors.each(b, b.lines(), grammars::constraint));
      case Signature -> signature(b);
      case Notation, NotationNoReplacement -> notation(b, errors);
      case Todo -> new Todo(b, Conditions.checkedText(grammars.lexer().of(b.content())));
      case Terminology, Define, Story, AimStory, AcceptStory -> new Stories(grammars.lexer()).story(b, errors);
      case Axiom, ImplementationNotes, Comments -> new Plain(b);
    };
  }
  private Signature signature(Block b){
    if (!b.name().isEmpty()){ grammars.checkUndefined(b.name(), Err.signatureRule); }
    return new Signature(b, Conditions.checkedText(grammars.lexer().of(b.content())));
  }
  private Notation notation(Block b, Collector errors){
    var content= b.content();
    var where= content.text().matches("(.*[^\\p{L}\\p{Nd}_$.])?where:");
    var conclusion= where ? content.sub(0, content.size() - 6) : content;
    if (where && b.lines().isEmpty()){ throw Err.whereWithoutPremises(content.sub(content.size() - 6)); }
    if (!where && !b.lines().isEmpty()){ throw Err.premisesWithoutWhere(content, b.lines().getFirst().code()); }
    if (conclusion.isEmpty()){ throw Err.emptyText(content); }
    var text= Conditions.checkedText(grammars.lexer().of(conclusion));
    return new Notation(b, text, errors.each(b, b.lines(), this::premise));
  }
  private Premise premise(Line line){
    var code= line.code();
    if (!code.text().startsWith("- ")){ throw Err.notAPremise(code); }
    if (code.text().matches("- *\\.\\.")){ return new Premise(line, List.of(), new Cond.Dots()); }
    if (code.text().matches("- *forall .*") && !code.text().matches("- *forall +[^ ]+ +∈ .*,.*")){ throw Err.badForall(code); }
    var tokens= grammars.lexer().of(code.sub(2));
    var condition= Conditions.premise(tokens);
    Sequences.of(tokens);
    return new Premise(line, tokens, condition);
  }
}
