package parser;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import message.DesignErrors.Collector;
import message.Err;
import message.Slice;
import message.Source;
import model.Block;
import model.Kind;
import model.Kind.Content;
import model.Kind.Lines;
import model.Line;

final class Blocks{
  private static final List<Kind> kinds= Arrays.stream(Kind.values()).filter(k -> k != Kind.Comments).toList();
  static List<Block> of(Source source, Collector errors){
    errors.attempt(() -> visible(source));
    var res= new ArrayList<Block>();
    var group= new ArrayList<Slice>();
    for (int i= 0; i <= source.lines().size(); i += 1){
      var line= i == source.lines().size() ? Optional.<Slice>empty() : Optional.of(source.line(i).strip()).filter(s -> !s.isEmpty());
      line.ifPresent(group::add);
      if (line.isPresent() || group.isEmpty()){ continue; }
      var done= List.copyOf(group);
      errors.attempt(() -> res.add(block(done)));
      group.clear();
    }
    return List.copyOf(res);
  }
  private static void visible(Source source){
    IntStream.range(0, source.lines().size()).mapToObj(source::line).forEach(l -> IntStream.range(0, l.size())
      .filter(i -> message.Message.invisible(l.text().codePointAt(i)) && !Character.isLowSurrogate(l.text().charAt(i)))
      .findFirst().ifPresent(i -> { throw Err.invisible(l, i); }));
  }
  private static Block block(List<Slice> raw){
    var first= IntStream.range(0, raw.size()).filter(i -> !raw.get(i).text().startsWith("//")).findFirst();
    if (first.isEmpty()){ return comments(raw); }
    var i= first.getAsInt();
    var header= raw.get(i);
    var kind= kind(header);
    raw.stream().skip(i + 1).filter(l -> !l.text().startsWith("//") && isHeader(l)).findFirst()
      .ifPresent(l -> { throw Err.missingEmptyLine(l).inside(header(kind), header); });
    try{ return block(kind, raw, i); }
    catch (message.DesignError e){ throw e.inside(header(kind), header); }
  }
  static String header(Kind kind){ return "the "+kind.keyword+" section"; }
  private static Block comments(List<Slice> raw){
    var start= raw.getFirst().sub(0, 0);
    return new Block(Kind.Comments, new Line(List.of(), start, ""), Optional.empty(), start, List.of(), texts(raw));
  }
  private static List<String> texts(List<Slice> raw){ return raw.stream().map(Slice::text).toList(); }
  private static boolean isHeader(Slice line){ return kinds.stream().anyMatch(k -> matches(k, line.text())); }
  private static boolean matches(Kind kind, String line){
    if (kind.content == Content.Head){ return line.startsWith(kind.keyword+" ") && Comments.code(line).endsWith(":"); }
    return line.startsWith(kind.keyword+":") || (kind == Kind.Signature && line.matches("Signature [^ :]+:.*"));
  }
  private static Kind kind(Slice line){
    return kinds.stream().filter(k -> matches(k, line.text())).findFirst().orElseThrow(() -> Err.unknownHeader(line, kinds));
  }
  private static Block block(Kind kind, List<Slice> raw, int headerAt){
    var english= kind.content == Content.English;
    var header= raw.get(headerAt);
    var lines= new ArrayList<Line>();
    var above= new ArrayList<String>();
    for (var l : raw.subList(headerAt + 1, raw.size())){
      if (!english && l.text().startsWith("//")){ above.add(l.text()); continue; }
      lines.add(line(List.copyOf(above), l, english || l.text().startsWith(Stories.rejected)));
      above.clear();
    }
    var head= line(texts(raw.subList(0, headerAt)), header, english);
    var colon= kind.content == Content.Head ? head.code().size() - 1 : header.text().indexOf(':');
    var name= Optional.of(header.sub(kind.keyword.length(), colon).strip()).filter(n -> !n.isEmpty());
    var content= kind.content == Content.Head ? name.orElseThrow(() -> Err.missingHead(header, kind)) : head.code().sub(colon + 1).strip();
    var res= new Block(kind, head, kind.content == Content.Head ? Optional.empty() : name, content, List.copyOf(lines), List.copyOf(above));
    checkShape(res);
    return res;
  }
  private static Line line(List<String> above, Slice raw, boolean english){
    var code= english ? raw.text() : Comments.code(raw.text());
    return new Line(above, raw.sub(0, code.length()), raw.text().substring(code.length()).strip());
  }
  private static void checkShape(Block b){
    var kind= b.kind();
    if (kind.content == Content.None && !b.content().isEmpty()){ throw Err.contentAfterHeader(b); }
    if (kind.content == Content.Text && b.content().isEmpty()){ throw Err.noContentAfterHeader(b); }
    if (kind.lines == Lines.None && !b.lines().isEmpty()){ throw Err.linesAfterHeader(b); }
    if (kind.lines == Lines.Some && b.lines().isEmpty()){ throw Err.noLines(b); }
    if (kind.content == Content.English && b.content().isEmpty() && b.lines().isEmpty()){ throw Err.noLines(b); }
  }
}
