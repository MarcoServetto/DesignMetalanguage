package parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import message.DesignErrors.Collector;
import message.Err;
import message.Message;
import model.Block;
import model.Kind;
import model.Kind.Content;
import model.Kind.Lines;
import model.Line;
import model.Slice;
import model.Source;

final class Blocks{
  static List<Block> of(Source source, Collector errors){
    var lines= IntStream.range(0, source.lines().size()).mapToObj(source::line).toList();
    var res= new ArrayList<Block>();
    var group= new ArrayList<Slice>();
    for (var line : lines){
      var blank= line.text().isBlank();
      if (!blank){ group.add(line.strip()); }
      if (group.isEmpty() || (!blank && line != lines.getLast())){ continue; }
      errors.attempt(() -> {
        var b= block(group);
        var headers= headers(b);
        headers.forEach(l -> errors.attempt(b, () -> { throw Err.missingEmptyLine(l); }));
        if (headers.isEmpty()){ errors.attempt(b, () -> { checkShape(b); res.add(b); }); }
      });
      group.clear();
    }
    return res;
  }
  static void visible(Source source, Collector errors){
    IntStream.range(0, source.lines().size()).forEach(i -> errors.attempt(() -> visible(source.line(i))));
  }
  private static void visible(Slice line){
    var m= Message.invisible.matcher(line.text());
    if (m.find()){ throw Err.invisible(line.sub(m.start(), m.end())); }
  }
  private static Block block(List<Slice> raw){
    var headerAt= IntStream.range(0, raw.size()).filter(i -> !isComment(raw.get(i))).findFirst().orElse(raw.size() - 1);
    var header= raw.get(headerAt);
    var kind= kinds(code(header)).findFirst().orElseThrow(() -> Err.unknownHeader(header));
    var english= kind.content == Content.English;
    var head= line(raw.subList(0, headerAt), header, english);
    var parts= parts(kind, head.code()).get();
    var lines= new ArrayList<Line>();
    var above= new ArrayList<Slice>();
    for (var l : raw.subList(headerAt + 1, raw.size())){
      if (!english && isComment(l)){ above.add(l); continue; }
      lines.add(line(above, l, english || l.text().startsWith(Stories.rejected)));
      above.clear();
    }
    return new Block(kind, head, part(head, parts, 1), part(head, parts, 2), List.copyOf(lines), texts(above));
  }
  private static Slice part(Line head, MatchResult parts, int i){ return head.code().sub(parts.start(i), parts.end(i)).strip(); }
  private static boolean isComment(Slice line){ return line.text().startsWith("//"); }
  private static List<String> texts(List<Slice> lines){ return lines.stream().map(Slice::text).toList(); }
  private static Stream<Kind> kinds(Slice code){ return Stream.of(Kind.values()).filter(k -> parts(k, code).isPresent()); }
  ///The name before the colon and the content after the colon.
  private static Optional<MatchResult> parts(Kind kind, Slice code){
    var form= switch(kind){
      case Terminology, Define -> "( .*):()";
      case Signature -> "((?: [^ :]+)?):(.*)";
      case Comments -> "()()";
      default -> "():(.*)";
    };
    var m= Pattern.compile(kind.keyword+form).matcher(code.text());
    return m.matches() ? Optional.of(m) : Optional.empty();
  }
  private static Line line(List<Slice> above, Slice raw, boolean english){
    var code= english ? raw : code(raw);
    return new Line(texts(above), code, raw.sub(code.size()).strip().text());
  }
  private static Slice code(Slice line){
    var inString= false;
    for (int i= 0; i < line.size(); i += 1){
      if (line.text().charAt(i) == '"'){ inString = !inString; }
      if (!inString && line.text().startsWith("//", i)){ return line.sub(0, i).strip(); }
    }
    return line;
  }
  ///In an English section, a line like "Define the order as follows:" is not a header.
  private static List<Slice> headers(Block b){
    var isEnglish= b.kind().content == Content.English;
    return b.lines().stream().map(Line::code).filter(l -> kinds(l).anyMatch(k -> !isEnglish || k.content != Content.Head)).toList();
  }
  private static void checkShape(Block b){
    var kind= b.kind();
    if (kind.content == Content.Head && b.name().isEmpty()){ throw Err.missingHead(b); }
    if (kind.content == Content.None && !b.content().isEmpty()){ throw Err.contentAfterHeader(b); }
    if (kind.content == Content.Text && b.content().isEmpty()){ throw Err.noContentAfterHeader(b); }
    if (kind.lines == Lines.None && !b.lines().isEmpty()){ throw Err.linesAfterHeader(b); }
    var needsLines= kind.lines == Lines.Some || (kind.content == Content.English && b.content().isEmpty());
    if (needsLines && b.lines().isEmpty()){ throw Err.noLines(b); }
  }
}
