package parser;

import org.junit.jupiter.api.Test;

public final class FilesTest extends testUtils.DesignTestBase{
  @Test void declarationsAreShared(){ ok("""
Signature: f(e) holds

//next file
NonTerminals: e

Characters: f
""", """
Signature: f(e) holds
""", """
NonTerminals: e

Characters: f
"""); }
  @Test void declaredInAnotherFile(){ fail("""
In file: b.design

001| Characters: b, a
   |                ^

While inspecting the Characters section
The name "a" is already declared as a character in "a.design" line 1.
A name can be declared only once in the whole design.
Error AlreadyDeclared
""", "Characters: a", "Characters: b, a"); }
  @Test void notationInTheNextFile(){ fail("""
[###]This is the first section of the file.[###]
""", """
Characters: a

Signature: a holds
""", "Notation: a holds"); }
}
