package forms;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import main.Folder;
import model.Design;
import model.Source;
import parser.Parser;

///Every folder inside the "designs" of the parser is a design with no errors, and so is the common preface.
public final class DesignsTest{
  @TestFactory Stream<DynamicTest> designs() throws Exception{
    try(var folders= Files.list(Path.of(System.getProperty("designs")))){
      return List.copyOf(folders.sorted().toList()).stream().map(f -> DynamicTest.dynamicTest(f.getFileName().toString(), () -> CheckForms.of(Parser.of(Folder.sources(f)))));
    }
  }
  @Test void preface(){
    var design= Parser.of(List.of(Source.of("a.design", "Characters: a\n\nTodo: a returns 1\n\nTodo: a throws 1")));
    CheckForms.of(new Design(design.table(), design.preface(), Stream.of(design.files(), List.of(design.preface())).flatMap(List::stream).toList()));
  }
}
