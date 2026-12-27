package printer;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import message.DesignError;
import model.Design;
import model.Design.File;
import model.Kind;
import model.Section;
import model.Section.*;
import model.Slice;
import model.Source;
import model.Table;
import model.Token;
import parser.Lexer;

///The macros are defined by the document using the result.
public record Latex(Lexer lexer, Set<String> names){
  private static final Pattern named= Pattern.compile("//\\(([^)]*)\\)(.*)");
  private static final Pattern word= Pattern.compile("(.*?)([.,:]*)");
  private static final Map<String,String> escapes= Map.of("\\", "\\textbackslash{}", "^", "\\textasciicircum{}", "~", "\\textasciitilde{}");
  public static String of(Design d){
    var names= d.files().stream().flatMap(f -> f.sections().stream()).flatMap(Latex::names).collect(Collectors.toSet());
    var latex= new Latex(new Lexer(d.table()), names);
    return d.files().stream().map(latex::file).collect(Collectors.joining("\n"));
  }
  private static Stream<String> names(Section s){
    var rules= s instanceof Grammar g ? g.rules() : List.<Rule>of();
    return rules.stream().flatMap(r -> r instanceof Naming n ? n.names().stream() : Stream.of()).map(Slice::text);
  }
  private String file(File f){
    return "\\designfile{"+f.source().name().replace(".design", "")+"}{%\n"+f.sections().stream().map(this::section).collect(Collectors.joining())+"}";
  }
  private String section(Section s){
    var above= Stream.concat(s.block().head().above().stream(), Stream.of(s.block().head().comment())).toList();
    var name= above.stream().map(named::matcher).filter(m -> m.matches()).map(m -> m.group(1)).findFirst().orElse("");
    var body= switch(s){
      case Plain p -> comments(Stream.concat(Stream.of(p.block().head()), p.block().lines().stream()).map(l -> l.code().text()).toList());
      case Declaration _, Todo _ -> "";
      case Grammar g -> macro("grammar", g.rules().stream().map(this::rule));
      case WellFormedness w -> macro("wellformedness", w.constraints().stream().map(c -> "\\constraint{"+meta(c.nonTerminal())+"}{"+text(c.production())+"}{"+text(c.tokens())+"}"));
      case Signature g -> "\\signature{"+text(g.text())+"}\n";
      case Notation n -> macro((n.conclusion().stream().anyMatch(t -> t.is("≝")) ? "operation{" : "metarule{")+name+"}{"+text(n.conclusion())+"}", n.premises().stream().map(p -> p.tokens().isEmpty() ? "\\premisedots" : "\\premise{"+text(p.tokens())+"}"));
      case Story t -> macro("story{"+t.block().kind().keyword+"}{"+name+"}{"+text(t.head())+"}", t.steps().stream().map(p -> comments(p.line().above())+"\\step{"+p.stage()+"}{"+p.keyword()+"}{"+p.undefinedError().map(this::text).orElse("")+"}{"+(p.tokens().isEmpty() ? "\\seq{}" : text(p.tokens()))+"}"));
    };
    var part= s.block().kind() == Kind.Comments && !name.isEmpty() ? "}\n\\designfile{"+name+"}{%\n" : "";
    return part+comments(above)+body;
  }
  private static String macro(String start, Stream<String> rows){ return "\\"+start+"{%\n"+rows.map(r -> r+"%\n").collect(Collectors.joining())+"}\n"; }
  private String rule(Rule r){
    return switch(r){
      case Naming n -> "\\naming{"+n.names().stream().map(Slice::text).map(this::symbol).collect(Collectors.joining("\\sym{,}\\sp "))+"}{"+meta(n.nonTerminal().text())+"}";
      case Productions p -> "\\production{"+meta(p.nonTerminal())+"}{"+p.alternatives().stream().map(this::text).collect(Collectors.joining("\\alt "))+"}{"+comment(p.lines().getLast().comment())+"}";
    };
  }
  private String text(List<Token> ts){
    return IntStream.range(0, ts.size()).mapToObj(i -> (i != 0 && spaced(ts.get(i - 1).at(), ts.get(i).at()) ? "\\sp " : "")+token(ts.get(i))).collect(Collectors.joining());
  }
  private static boolean spaced(Slice a, Slice b){ return a.line() != b.line() || a.to() != b.from(); }
  private String token(Token t){
    return switch(t){
      case Token.Meta m -> meta(m.nonTerminal())+"'".repeat(m.primes())+(m.index().isEmpty() ? "" : "_{"+escape(m.index())+"}");
      case Token.Wild w -> "\\wild{"+w.nonTerminal()+"}";
      case Token.Seq s -> "\\seq{"+escape(s.separator())+"}";
      case Token.Char _, Token.Reserved _ -> symbol(t.text());
    };
  }
  private static String meta(String nonTerminal){ return "\\meta{"+nonTerminal+"}"; }
  private String symbol(String s){
    var macro= names.contains(s) ? "name" : Character.isLetter(s.codePointAt(0)) ? "word" : "sym";
    return "\\"+macro+"{"+escape(s)+"}";
  }
  private static String escape(String s){
    return s.codePoints().mapToObj(Character::toString).map(c -> escapes.getOrDefault(c, "{}_#%&$".contains(c) ? "\\"+c : c)).collect(Collectors.joining());
  }
  private String comments(List<String> lines){ return lines.stream().map(this::comment).filter(c -> !c.isEmpty()).map(c -> "\\explain{"+c+"}\n").collect(Collectors.joining()); }
  private String comment(String line){
    var m= named.matcher(line);
    var text= m.matches() ? m.group(2) : line.replaceFirst("^//", "");
    return Stream.of(text.strip().split(" +")).map(this::commentWord).collect(Collectors.joining(" "));
  }
  private String commentWord(String s){
    var m= word.matcher(s);
    m.matches();
    return code(m.group(1))+escape(m.group(2));
  }
  ///A word of a comment that is a text of the design, and not an English word.
  private String code(String s){
    try{
      var ts= lexer.of(Source.of("", s).line(0));
      var isWord= s.chars().allMatch(Character::isLetter);
      var isCode= ts.stream().anyMatch(t -> t instanceof Token.Meta m && !(isWord && (ts.size() != 1 || Table.indexNonTerminals.contains(m.nonTerminal()))));
      return isCode ? "$"+text(ts)+"$" : escape(s);
    }
    catch (DesignError _){ return escape(s); }
  }
}
