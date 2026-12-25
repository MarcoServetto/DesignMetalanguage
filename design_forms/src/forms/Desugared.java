package forms;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import model.Design;
import model.Section;
import model.Source;
import parser.Parser;

///A design with no sugar, and the section that each of its sections comes from.
public record Desugared(Design design, Map<Section,Section> origin){
  public static Desugared of(Design d){
    var pieces= PrintDesugared.files(d);
    var design= Parser.of(pieces.entrySet().stream().map(e -> Source.of(e.getKey().source().name(), e.getValue().stream().map(PrintDesugared.Piece::text).collect(Collectors.joining("\n\n")))).toList());
    var origins= pieces.values().stream().flatMap(List::stream).map(PrintDesugared.Piece::origin).toList();
    var res= new LinkedHashMap<Section,Section>();
    var sections= design.files().stream().flatMap(f -> f.sections().stream()).toList();
    assert origins.size() == sections.size();
    IntStream.range(0, sections.size()).forEach(i -> res.put(sections.get(i), origins.get(i)));
    return new Desugared(design, res);
  }
}
