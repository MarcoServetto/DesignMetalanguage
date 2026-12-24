package parser;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import main.Folder;

///Every folder inside "designs" is a design with no errors.
public final class DesignsTest extends testUtils.DesignTestBase{
  @TestFactory Stream<DynamicTest> designs() throws Exception{
    try(var folders= Files.list(Path.of(System.getProperty("designs")))){
      return List.copyOf(folders.sorted().toList()).stream().map(f -> DynamicTest.dynamicTest(f.getFileName().toString(), () -> okPrinted(Folder.sources(f))));
    }
  }
}
