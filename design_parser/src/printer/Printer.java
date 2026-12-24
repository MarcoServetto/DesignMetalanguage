package printer;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import message.Slice;
import message.Source;
import model.Block;
import model.Design.File;
import model.Kind;
import model.Line;
import model.Section;
import model.Section.*;
import model.Token;
import parser.Lexer;

public record Printer(Lexer lexer){
  private static final int maxWidth= 100;
  public String of(File f){ return f.sections().stream().map(this::section).collect(Collectors.joining("\n\n", "", "\n")); }
  private String section(Section s){
    var b= s.block();
    var res= new ArrayList<String>(b.head().above());
    res.add(comment(header(s), b.head()));
    lines(s, res);
    res.addAll(b.below());
    return res.stream().filter(l -> !l.isEmpty()).collect(Collectors.joining("\n"));
  }
  private static String comment(String text, Line line){ return (text+" "+line.comment()).strip(); }
  private String header(Section s){
    var b= s.block();
    var start= b.kind().keyword;
    return switch(s){
      case Plain _ -> b.head().code().text();
      case Declaration d -> (start+": "+names(d.names())).strip();
      case Signature g -> start+g.nonTerminal().map(n -> " "+n).orElse("")+": "+text(g.text());
      case Notation n -> start+": "+text(n.conclusion())+(n.premises().isEmpty() ? "" : " where:");
      case Todo t -> start+": "+text(t.text());
      case Story t -> start+(t.head().isEmpty() ? "" : " "+text(t.head()))+":";
      case Grammar _, WellFormedness _ -> start+":";
    };
  }
  private static String names(List<Slice> names){ return names.stream().map(Slice::text).collect(Collectors.joining(", ")); }
  private void lines(Section s, ArrayList<String> out){
    switch(s){
      case Plain p -> p.block().lines().forEach(l -> out.add(l.code().text()));
      case Grammar g -> g.rules().forEach(r -> rule(r, out));
      case WellFormedness w -> w.constraints().forEach(c -> line(out, c.line(), "in "+c.nonTerminal()+" ::= "+text(c.production())+" : "+text(c.tokens())));
      case Notation n -> n.premises().forEach(p -> line(out, p.line(), "- "+(p.tokens().isEmpty() ? ".." : text(p.tokens()))));
      case Story t -> story(t, out);
      case Declaration _, Signature _, Todo _ -> {}
    }
  }
  private static void line(ArrayList<String> out, Line line, String text){
    out.addAll(line.above());
    out.add(comment(text, line));
  }
  private void story(Story t, ArrayList<String> out){
    t.block().lines().stream().limit(t.rejected().size()).forEach(l -> line(out, l, l.code().text()));
    t.steps().forEach(s -> line(out, s.line(), (s.stage()+" "+s.keyword()+s.undefinedError().map(e -> "["+text(e)+"]").orElse("")+" "+text(s.tokens())).strip()));
  }
  private void rule(Rule r, ArrayList<String> out){
    switch(r){
      case Naming n -> line(out, n.line(), names(n.names())+" in "+n.nonTerminal());
      case Productions p -> productions(p, out);
    }
  }
  private void productions(Productions p, ArrayList<String> out){
    p.lines().forEach(l -> out.addAll(l.above()));
    var texts= p.alternatives().stream().map(this::text).toList();
    var single= p.nonTerminal()+" ::= "+String.join(" | ", texts);
    if (p.lines().size() == 1 || (single.length() <= maxWidth && p.lines().stream().allMatch(l -> l.comment().isEmpty()))){
      out.add(comment(single, p.lines().getFirst()));
      return;
    }
    for (int i= 0; i < texts.size(); i += 1){
      var alternative= i;
      var comments= p.lines().stream().filter(l -> owner(p, l) == alternative).map(Line::comment).filter(c -> !c.isEmpty()).toList();
      var start= i == 0 ? p.nonTerminal()+" ::= " : "  | ";
      out.add((start+texts.get(i)+(i == texts.size() - 1 ? "" : " \\")+" "+String.join(" ", comments)).stripTrailing());
    }
  }
  private static int owner(Productions p, Line line){
    return IntStream.range(0, p.alternatives().size()).filter(i -> p.alternatives().get(i).getFirst().at().line() <= line.code().line()).max().orElse(0);
  }
  private boolean looksIndexed(List<Token> tokens){
    var together= tokens.stream().map(Token::text).takeWhile(t -> !t.equals(")")).collect(Collectors.joining("", "", ")"));
    return tokens.get(1).is("(") && !lexer.lex(Source.of("", together).line(0)).tokens().getFirst().is(tokens.getFirst().text());
  }
  ///Tokens printed with few spaces, that are read again as the same tokens.
  public String text(List<Token> tokens){
    var spaces= IntStream.range(0, tokens.size()).mapToObj(i -> i + 1 < tokens.size() && (Spacing.space(tokens.get(i), tokens.get(i + 1)) || looksIndexed(tokens.subList(i, tokens.size())))).collect(Collectors.toCollection(ArrayList::new));
    while (true){
      var res= IntStream.range(0, tokens.size()).mapToObj(i -> tokens.get(i).text()+(spaces.get(i) ? " " : "")).collect(Collectors.joining());
      var read= lexer.lex(Source.of("", res).line(0)).tokens();
      var bad= IntStream.range(0, tokens.size()).filter(i -> i >= read.size() || !read.get(i).is(tokens.get(i).text())).findFirst();
      if (bad.isEmpty()){ return res; }
      var add= Stream.iterate(bad.getAsInt(), i -> i + 1).filter(i -> !spaces.get(i)).findFirst().get();
      assert add < tokens.size() - 1;
      spaces.set(add, true);
    }
  }
}
