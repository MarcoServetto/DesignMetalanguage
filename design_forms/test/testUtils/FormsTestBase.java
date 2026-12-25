package testUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import forms.CheckForms;
import forms.PrintDesugared;
import main.Folder;
import message.DesignErrors;
import model.Source;
import parser.Parser;

public abstract class FormsTestBase{
  protected static void ok(String design){ CheckForms.of(Parser.written(List.of(Source.of("a.design", design)))); }
  protected static void desugared(String expected, String design){
    var once= PrintDesugared.of(Parser.written(List.of(Source.of("a.design", design))));
    assertEquals("//file a.design\n\n"+expected.strip(), once);
    assertEquals(once, twice(once));
  }
  protected static String twice(String printed){
    var files= Pattern.compile("^//file ", Pattern.MULTILINE).splitAsStream(printed).filter(s -> !s.isEmpty()).map(s -> s.split("\n", 2)).map(s -> Source.of(s[0], s[1])).toList();
    return PrintDesugared.of(Parser.of(files));
  }
  protected static void fail(String expected, String design){ fail(expected, List.of(Source.of("a.design", design))); }
  ///The error of a design of the folder "designs", after replacing in one file each text with the next one.
  protected static void failChanged(String design, String file, String expected, String... changes){
    fail(expected, Folder.sources(Path.of(System.getProperty("designs"), design)).stream().map(s -> s.name().equals(file) ? changed(s, List.of(changes)) : s).toList());
  }
  private static void fail(String expected, List<Source> sources){
    var design= Parser.written(sources);
    assertEquals(expected.strip(), assertThrows(DesignErrors.class, () -> CheckForms.of(design)).getMessage().strip());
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
