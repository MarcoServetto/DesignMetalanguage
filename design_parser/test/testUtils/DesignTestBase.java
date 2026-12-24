package testUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import main.Folder;
import message.DesignErrors;
import model.Source;
import model.Design;
import parser.Lexer;
import parser.Parser;
import printer.Printer;

public abstract class DesignTestBase{
  private static final String hole= "[###]";
  protected static void ok(String expected, String... files){ strCmp(expected, okPrinted(sources(files))); }
  protected static void fail(String expected, String... files){
    strCmp(expected, assertThrows(DesignErrors.class, () -> Parser.written(sources(files))).getMessage());
  }
  ///The error of a design of the folder "designs", after replacing in one file each text with the next one.
  protected static void failChanged(String design, String file, String expected, String... changes){
    var sources= Folder.sources(Path.of(System.getProperty("designs"), design)).stream().map(s -> s.name().equals(file) ? changed(s, List.of(changes)) : s).toList();
    strCmp(expected, assertThrows(DesignErrors.class, () -> Parser.written(sources)).getMessage());
  }
  private static Source changed(Source s, List<String> changes){
    var text= String.join("\n", s.lines());
    for (int i= 0; i < changes.size(); i += 2){
      assertEquals(2, text.split(Pattern.quote(changes.get(i)), -1).length);
      text = text.replace(changes.get(i), changes.get(i + 1));
    }
    return Source.of(s.name(), text);
  }
  private static List<Source> sources(String... files){
    return IntStream.range(0, files.length).mapToObj(i -> Source.of((char)('a' + i)+".design", files[i])).toList();
  }
  ///Checks that the normalized text is read as the same design, and that it is its own normalized text.
  protected static String okPrinted(List<Source> sources){
    var design= Parser.written(sources);
    var printed= print(design);
    var again= Parser.of(design.files().stream().map(f -> Source.of(f.source().name(), print(design, f))).toList());
    assertEquals(printed, print(again));
    assertEquals(comments(sources), comments(again.files().stream().map(Design.File::source).toList()));
    return printed;
  }
  private static String print(Design d){ return d.files().stream().map(f -> print(d, f)).collect(Collectors.joining("\n//next file\n")); }
  private static String print(Design d, Design.File f){ return new Printer(new Lexer(d.table())).of(f); }
  private static List<String> comments(List<Source> sources){
    return sources.stream().flatMap(s -> s.lines().stream()).flatMap(DesignTestBase::comment).sorted().toList();
  }
  private static Stream<String> comment(String line){
    var m= Pattern.compile("^(?:[^\"/]|\"[^\"]*\"|/(?!/))*(//.*)$").matcher(line);
    return m.matches() ? Stream.of(m.group(1).strip()) : Stream.of();
  }
  private static void strCmp(String expected, String actual){
    var regex= Stream.of(expected.strip().split(Pattern.quote(hole), -1)).map(Pattern::quote).collect(Collectors.joining(".*"));
    if (!Pattern.compile(regex, Pattern.DOTALL).matcher(actual.strip()).matches()){ assertEquals(expected.strip(), actual.strip()); }
  }
}
