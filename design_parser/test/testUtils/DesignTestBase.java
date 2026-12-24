package testUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import message.DesignErrors;
import message.Source;
import model.Design;
import parser.Lexer;
import parser.Parser;
import printer.Printer;

public abstract class DesignTestBase{
  private static final String hole= "[###]";
  protected static void ok(String expected, String... files){ strCmp(expected, okPrinted(sources(files))); }
  protected static void fail(String expected, String... files){
    strCmp(expected, assertThrows(DesignErrors.class, () -> Parser.of(sources(files))).getMessage());
  }
  private static List<Source> sources(String... files){
    return IntStream.range(0, files.length).mapToObj(i -> Source.of((char)('a' + i)+".design", files[i])).toList();
  }
  ///Checks that the normalized text is read as the same design, and that it is its own normalized text.
  protected static String okPrinted(List<Source> sources){
    var design= Parser.of(sources);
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
