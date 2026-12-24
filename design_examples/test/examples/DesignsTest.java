package examples;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import parser.Parser;

///Every folder inside the "designs" of the parser but "jobs" is a design with no errors.
public final class DesignsTest extends testUtils.ExamplesTestBase{
  @TestFactory Stream<DynamicTest> designs() throws Exception{
    try(var folders= Files.list(Path.of(System.getProperty("designs")))){
      return List.copyOf(folders.map(f -> f.getFileName().toString()).filter(f -> !f.equals("jobs")).sorted().toList()).stream()
        .map(f -> DynamicTest.dynamicTest(f, () -> CheckStories.of(Parser.of(sources(f)))));
    }
  }
  @Test void jobs(){ failChanged("jobs", "jobs.design", """
In file: jobs.design

018| Signature: stuck(Job) holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Signature section
"stuck(running(remote)) holds" depends on its own negation, so it is neither true nor false.
Error Paradox
"""); }
}
