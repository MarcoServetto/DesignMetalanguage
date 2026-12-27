package printer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import main.Folder;
import model.Source;
import parser.Parser;

public final class LatexTest{
  private static final Path designs= Path.of(System.getProperty("designs"));
  private static String latex(List<Source> sources){ return Latex.of(Parser.written(sources))+"\n"; }
  private static void ok(String expected, String text){ assertEquals(expected.stripLeading(), latex(List.of(Source.of("a.design", text)))); }
  @TestFactory Stream<DynamicTest> designs() throws Exception{
    try(var folders= Files.list(designs)){
      return List.copyOf(folders.sorted().toList()).stream().map(f -> DynamicTest.dynamicTest(f.getFileName().toString(), () -> latex(Folder.sources(f))));
    }
  }
  ///When it fails, design.tex has to be printed again, see the readme.txt of design_parser.
  @Test void literalInferencePaper() throws Exception{
    var paper= designs.getParent().resolveSibling("literal_inference_paper").resolve("design.tex");
    assertEquals(Files.readString(paper), latex(Folder.sources(designs.resolve("literal_inference"))));
  }
  @Test void grammar(){ ok("""

\\designfile{a}{%
\\explain{The terms $\\meta{E}$ and $\\meta{F}'_{1}$, in this order.}
\\grammar{%
\\naming{\\name{one}\\sym{,}\\sp \\name{two}}{\\meta{F}}%
\\production{\\meta{E}}{\\sym{\\{}\\meta{F}\\sym{\\}}\\alt \\meta{F}_{1}\\sp \\seq{,}\\sp \\meta{F}_{n}}{many}%
}
\\wellformedness{%
\\constraint{\\meta{E}}{\\sym{\\{}\\meta{F}\\sym{\\}}}{\\meta{F}\\sp \\sym{≠}\\sp \\name{one}}%
}
}
""", """
NonTerminals: E, F

//The terms E and F'1, in this order.
Grammar:
one, two in F
E ::= {F} | F1 ,.., Fn //many

Well formedness:
in E ::= {F} : F ≠ one
"""); }
  @Test void parts(){ ok("""

\\designfile{a}{%
\\explain{About the file}
}
\\designfile{terms}{%
\\explain{First line}
\\explain{and last line}
\\explain{All of them}
\\grammar{%
\\production{\\meta{E}}{\\word{one}}{}%
}
}
\\designfile{sizes}{%
\\explain{One line}
\\signature{\\word{size}\\sym{(}\\meta{E}\\sym{)}\\sp \\sym{≝}\\sp \\meta{ℕ}}
\\operation{}{\\word{size}\\sym{(}\\meta{E}\\sym{)}\\sp \\sym{≝}\\sp \\sym{1}}{%
}
}
""", """
//About the file

//(terms) First line
//and last line

NonTerminals: E

Characters: one, size

//All of them
Grammar:
E ::= one

//(sizes) One line

Signature: size(E) ≝ ℕ

Notation: size(E) ≝ 1
"""); }
  @Test void notations(){ ok("""

\\designfile{a}{%
\\grammar{%
\\production{\\meta{E}}{\\word{one}\\alt \\sym{\\{}\\meta{E}_{1}\\sp \\seq{}\\sp \\meta{E}_{n}\\sym{\\}}}{}%
}
\\signature{\\word{size}\\sym{(}\\meta{E}\\sym{)}\\sp \\sym{≝}\\sp \\meta{ℕ}}
\\operation{one}{\\word{size}\\sym{(}\\word{one}\\sym{)}\\sp \\sym{≝}\\sp \\sym{1}}{%
}
\\signature{\\meta{E}\\sp \\word{ok}\\sp \\word{holds}}
\\explain{Each one is ok}
\\metarule{many}{\\sym{\\{}\\meta{E}_{1}\\sp \\seq{}\\sp \\meta{E}_{n}\\sym{\\}}\\sp \\word{ok}\\sp \\word{holds}}{%
\\premise{\\meta{E}_{1}\\sp \\word{ok}\\sp \\word{holds}}%
\\premisedots%
\\premise{\\meta{E}_{n}\\sp \\word{ok}\\sp \\word{holds}}%
}
\\story{Story}{all}{}{%
\\step{A}{require}{}{\\meta{E}\\sp \\word{ok}\\sp \\word{holds}}%
}
}
""", """
NonTerminals: E

Characters: one, size, ok

Grammar:
E ::= one | {E1 .. En}

Signature: size(E) ≝ ℕ

//(one)
Notation: size(one) ≝ 1

Signature: E ok holds

//(many) Each one is ok
Notation: {E1 .. En} ok holds where:
- E1 ok holds
- ..
- En ok holds

//(all)
Story:
A require E ok holds
"""); }
}
