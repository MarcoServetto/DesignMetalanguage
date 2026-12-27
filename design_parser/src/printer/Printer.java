package printer;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import model.Design.File;
import model.Line;
import model.Section;
import model.Section.*;
import model.Slice;
import model.Token;
import parser.Lexer;

public record Printer(Lexer lexer){
  public String of(File f){ return f.sections().stream().map(this::section).collect(Collectors.joining("\n\n", "", "\n")); }
  public String section(Section s){
    var b= s.block();
    var out= new ArrayList<String>();
    line(out, b.head(), header(s));
    switch(s){
      case Plain _ -> b.lines().forEach(l -> line(out, l, l.code().text()));
      case Grammar g -> g.rules().forEach(r -> rule(out, r));
      case WellFormedness w -> w.constraints().forEach(c -> line(out, c.line(), "in "+c.nonTerminal()+" ::= "+text(c.production())+" : "+text(c.tokens())));
      case Notation n -> n.premises().forEach(p -> line(out, p.line(), "- "+(p.tokens().isEmpty() ? ".." : text(p.tokens()))));
      case Story t -> {
        t.rejected().forEach(l -> line(out, l, l.code().text()));
        t.steps().forEach(p -> step(out, p));
      }
      case Declaration _, Signature _, Todo _ -> {}
    }
    out.addAll(b.below());
    return String.join("\n", out);
  }
  public static String during(Line line, char stage){ return line.code().text().replaceFirst("[A-Z] +during: *", stage+" during: "); }
  private static void line(ArrayList<String> out, Line line, String text){
    out.addAll(line.above());
    out.add(commented(text, line.comment()));
  }
  private static String commented(String text, String comment){ return text.isEmpty() ? comment : (text.stripTrailing()+" "+comment).stripTrailing(); }
  private String header(Section s){
    var start= s.block().kind().keyword;
    return switch(s){
      case Plain p -> p.block().head().code().text();
      case Declaration d -> start+": "+names(d.names());
      case Signature g -> (start+" "+g.block().name().text()).strip()+": "+text(g.text());
      case Notation n -> start+": "+text(n.conclusion())+(n.premises().isEmpty() ? "" : " where:");
      case Todo t -> start+": "+text(t.text());
      case Story t -> (start+" "+text(t.head())).strip()+":";
      case Grammar _, WellFormedness _ -> start+":";
    };
  }
  private static String names(List<Slice> names){ return names.stream().map(Slice::text).collect(Collectors.joining(",")); }
  private void step(ArrayList<String> out, Step p){
    line(out, p.line(), p.stage()+" "+p.keyword()+p.undefinedError().map(e -> "["+text(e)+"]").orElse("")+" "+text(p.tokens()));
    p.during().forEach(l -> line(out, l, during(l, p.stage())));
  }
  private void rule(ArrayList<String> out, Rule r){
    switch(r){
      case Naming n -> line(out, n.line(), names(n.names())+" in "+n.nonTerminal().text());
      case Productions p -> productions(out, p);
    }
  }
  private void productions(ArrayList<String> out, Productions p){
    for (var l : p.lines()){
      var start= l == p.lines().getFirst() ? p.nonTerminal()+" ::= " : "  ";
      var end= l == p.lines().getLast() ? "" : " \\";
      line(out, l, start+text(p.tokens().stream().filter(t -> t.at().line() == l.code().line()).toList())+end);
    }
  }
  ///Tokens printed with few spaces, that are read again as the same tokens.
  public String text(List<Token> tokens){
    var res= new ArrayList<String>();
    var last= "";
    var from= 0;
    var depth= 0;
    for (int i= 0; i < tokens.size(); i += 1){
      var t= tokens.get(i);
      var together= last+t.text();
      var tight= i == 0 || (Spacing.tight(tokens.get(i - 1), t, depth > 0) && !looksIndexed(tokens.subList(i - 1, tokens.size())) && lexer.reads(together, tokens.subList(from, i + 1)));
      if (!tight){ res.add(last); from = i; }
      last = tight ? together : t.text();
      if (Spacing.isOpen(t)){ depth += 1; }
      if (Spacing.isClose(t)){ depth -= 1; }
    }
    res.add(last);
    return String.join(" ", res);
  }
  private boolean looksIndexed(List<Token> tokens){
    return tokens.get(1).is("(") && lexer.indexed(tokens.stream().map(Token::text).takeWhile(t -> !t.equals(")")).collect(Collectors.joining("", "", ")"))).isPresent();
  }
}
