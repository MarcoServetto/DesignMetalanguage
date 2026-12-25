package testUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;

import advice.Advise;
import main.Folder;
import model.Source;
import parser.Parser;

public abstract class AdviceTestBase{
  protected static void ok(String expected, String design){ assertEquals(expected.strip(), Advise.of(Parser.written(List.of(Source.of("a.design", design))))); }
  protected static String folder(String design){ return Advise.of(Parser.written(Folder.sources(Path.of(System.getProperty("designs"), design)))); }
}
