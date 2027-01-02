package testUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import examples.CheckStories;
import main.Folder;
import message.DesignErrors;
import model.Source;
import parser.Parser;

public abstract class ExamplesTestBase{
  private static final int rounds= 6;
  protected static void ok(String expected, String design){ assertEquals(expected.strip(), report(List.of(Source.of("a.design", design)))); }
  protected static String report(List<Source> sources){ return CheckStories.of(Parser.written(sources), rounds).replaceAll("holds in [0-9]+ examples?(, not decided in [0-9]+)?(, and there may be others)?\\.(\n  Tried .*)?(\n  The search could not decide the example with these values:(\n- .*)*)?", "holds.").strip(); }
  protected static void exact(String expected, String design){ matches(expected, CheckStories.of(Parser.written(List.of(Source.of("a.design", design))), rounds)); }
  protected static void fail(String expected, String design){ fail(expected, List.of(Source.of("a.design", design))); }
  protected static void failChanged(String design, String file, String expected, String... changes){
    fail(expected, sources(design).stream().map(s -> s.name().equals(file) ? changed(s, List.of(changes)) : s).toList());
  }
  protected static List<Source> sources(String design){ return Folder.sources(Path.of(System.getProperty("designs"), design)); }
  private static void fail(String expected, List<Source> sources){
    var design= Parser.written(sources);
    matches(expected, assertThrows(DesignErrors.class, () -> CheckStories.of(design, rounds)).getMessage().strip());
  }
  private static void matches(String expected, String actual){
    var regex= Stream.of(expected.strip().split(Pattern.quote("[###]"), -1)).map(Pattern::quote).collect(Collectors.joining(".*"));
    if (!Pattern.compile(regex, Pattern.DOTALL).matcher(actual).matches()){ assertEquals(expected.strip(), actual); }
  }
  private static Source changed(Source s, List<String> changes){
    var text= String.join("\n", s.lines());
    for (int i= 0; i < changes.size(); i += 2){
      assertEquals(2, text.split(Pattern.quote(changes.get(i)), -1).length);
      text = text.replace(changes.get(i), changes.get(i + 1));
    }
    return Source.of(s.name(), text);
  }
}
