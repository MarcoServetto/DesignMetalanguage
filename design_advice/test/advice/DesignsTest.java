package advice;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

///Every folder inside the "designs" of the parser is flat.
public final class DesignsTest extends testUtils.AdviceTestBase{
  @TestFactory Stream<DynamicTest> designs() throws Exception{
    try(var folders= Files.list(Path.of(System.getProperty("designs")))){
      return List.copyOf(folders.map(f -> f.getFileName().toString()).sorted().toList()).stream()
        .map(f -> DynamicTest.dynamicTest(f, () -> assertFalse(folder(f).contains("DeepDefines"))));
    }
  }
}
