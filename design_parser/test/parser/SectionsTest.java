package parser;

import org.junit.jupiter.api.Test;

public final class SectionsTest extends testUtils.DesignTestBase{
  @Test void missingEmptyLine(){ fail("""
In file: a.design

001| NonTerminals: e
002| Characters: a
   | ^^^^^^^^^^^^^

While inspecting the NonTerminals section
This header is inside another section.
An empty line must separate two sections.
Error MissingEmptyLine

In file: a.design

001| NonTerminals: e
002| Characters: a
003| Grammar:
   | ^^^^^^^^

While inspecting the NonTerminals section
This header is inside another section.
An empty line must separate two sections.
Error MissingEmptyLine
""", """
NonTerminals: e
Characters: a
Grammar:
e ::= a
"""); }
  @Test void emptyLineInsideNotation(){ fail("""
In file: a.design

007| - a holds
   | ^^^^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
It looks like a premise, and premises must directly follow the first line of their "Notation:".
Error UnknownHeader
""", """
Characters: a

Signature: a holds

Notation: a holds where:

- a holds
"""); }
  @Test void emptyLineInsideStory(){ fail("""
In file: a.design

003| Story:
   | ^^^^^^

While inspecting the Story section
This "Story:" section has no content.
The content must directly follow the header, with no empty line between them.
Error MissingContent

In file: a.design

005| A fact a
   | ^^^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
It looks like a line of a Story, and these lines must directly follow the header of their section.
Error UnknownHeader
""", """
Characters: a

Story:

A fact a
"""); }
  @Test void unknownHeader(){ fail("""
In file: a.design

001| Character: a, b
   | ^^^^^^^^^^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
Did you mean "Characters:" ?
Error UnknownHeader
""", """
Character: a, b
"""); }
  @Test void unknownHeader2(){ fail("""
In file: a.design

001| Nonterminals: a, b
   | ^^^^^^^^^^^^^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
Did you mean "NonTerminals:" ?
Error UnknownHeader
""", """
Nonterminals: a, b
"""); }
  @Test void unknownHeader3(){ fail("""
In file: a.design

001| Implementation Notes: foo
   | ^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
Did you mean "Implementation notes:" ?
Error UnknownHeader
""", """
Implementation Notes: foo
"""); }
  @Test void unknownHeader4(){ fail("""
In file: a.design

001| Goal: be fast
   | ^^^^^^^^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
The headers are "Characters:", "NonTerminals:", "Modules:", "Grammar:", "Well formedness:", "Signature:", "Notation:", "Notation noReplacement:", "Todo:", "Terminology ..:", "Define ..:", "Story:", "Aim Story:", "Accept Story:", "Axiom:", "Implementation notes:".
Error UnknownHeader
""", """
Goal: be fast
"""); }
  @Test void defineNoHead(){ fail("""
In file: a.design

003| Define: foo
   | ^^^^^^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
Did you mean "Define ..:" ?
Error UnknownHeader
""", """
Characters: foo

Define: foo
A fact foo
"""); }
  @Test void defineNoColon(){ fail("""
In file: a.design

003| Define foo
   | ^^^^^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
The header "Define ..:" must end with the colon; the stages start on the next line.
Error UnknownHeader
""", """
Characters: foo

Define foo
A fact foo
"""); }
  @Test void signatureOnNextLine(){ fail("""
In file: a.design

003| Signature:
   | ^^^^^^^^^^

While inspecting the Signature section
No text follows the header "Signature:" on the same line.
The text of this section must start on the line of the header.
Error MissingContent
""", """
Characters: foo

Signature:
foo holds
"""); }
  @Test void grammarOnHeaderLine(){ fail("""
In file: a.design

003| Grammar: e ::= 1
   |          ^^^^^^^

While inspecting the Grammar section
A text follows the header "Grammar:" on the same line.
The content of this section must start on the next line.
Error HeaderShape
""", """
NonTerminals: e

Grammar: e ::= 1
"""); }
  @Test void twoLinesOfCharacters(){ fail("""
In file: a.design

001| Characters: a, b,
002|   c, d
   |   ^^^^

While inspecting the Characters section
A "Characters:" section must have a single line, and an empty line must separate two sections.
Many sections of the same kind can declare names.
Error UnexpectedLine
""", """
Characters: a, b,
  c, d
"""); }
  @Test void namesBelow(){ fail("""
In file: a.design

001| Characters:
002| a, b
   | ^^^^

While inspecting the Characters section
A "Characters:" section must have a single line, and an empty line must separate two sections.
Many sections of the same kind can declare names.
Error UnexpectedLine
""", """
Characters:
a, b
"""); }
  @Test void notationWithoutSignature(){ fail("""
In file: a.design

003| Notation: f(1) holds
   | ^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
This section follows the "Characters:" section at line 1.
A "Notation:" must directly follow its "Signature:", or another "Notation:" of the same Signature.
Move the "Characters:" section above the "Signature:".
Error MisplacedSection
""", """
Characters: f

Notation: f(1) holds
"""); }
  @Test void notationAfterGrammar(){ fail("""
In file: a.design

010| Notation: f(1) holds
   | ^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
This section follows the "Grammar:" section at line 7.
A "Notation:" must directly follow its "Signature:", or another "Notation:" of the same Signature.
Error MisplacedSection
""", """
Characters: f

NonTerminals: e

Signature: f(e) holds

Grammar:
e ::= 1 | 2

Notation: f(1) holds
"""); }
  @Test void accept(){ fail("""
In file: a.design

008| Accept Story:
   | ^^^^^^^^^^^^^

While inspecting the Accept Story section
This section follows the "Story:" section at line 5.
An "Accept Story:" must directly follow its "Aim Story:", or another "Accept Story:" of the same Aim Story.
Error MisplacedSection
""", """
Characters: f

Todo: f

Story:
A fact f

Accept Story:
A fact f
"""); }
  @Test void comments(){ ok("""
//top

//one
//two
Characters: a //names
//below

NonTerminals: e

Grammar:
//first
e ::= 1 \\ //one
  | 2 | 3 \\ //two three
//between
  | 4 //four
//second
a1,b1,c1 in Q

NonTerminals: Q

Axiom: foo "bar //baz
more "text

Implementation notes:
foo
//bar
""", """
//top

//one
//two
Characters: a //names
//below

NonTerminals: e

Grammar:
//first
e ::= 1 \\ //one
  | 2 | 3 \\ //two three
  //between
  | 4 //four
//second
a1,b1,c1 in Q

NonTerminals: Q

Axiom: foo "bar //baz
  more "text



Implementation notes:
foo
//bar
"""); }
  @Test void headerWithSpaces(){ ok("""
Characters: a

Signature: a holds

Notation: a holds
""", """
  Characters: a

  Signature: a holds

  Notation: a holds
"""); }
  @Test void notationFirst(){ fail("""
In file: a.design

001| Notation: 1 holds
   | ^^^^^^^^^^^^^^^^^

While inspecting the Notation section
This is the first section of the file.
A "Notation:" must directly follow its "Signature:", or another "Notation:" of the same Signature.
Error MisplacedSection
""", """
Notation: 1 holds
"""); }
  @Test void noPremises(){ fail("""
In file: a.design

005| Notation: a holds where:
   |                   ^^^^^^

While inspecting the Notation section
No premise follows this "where:".
The premises must directly follow, one for each line, starting with "- ".
Error MissingContent
""", """
Characters: a

Signature: a holds

Notation: a holds where:
"""); }
  @Test void terminologyColon(){ fail("""
In file: a.design

003| Terminology: Str a:
   | ^^^^^^^^^^^^^^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
Did you mean "Terminology ..:" ?
Error UnknownHeader
""", """
Characters: a

Terminology: Str a:
A fact 0 = 0
"""); }
  @Test void invisible(){ fail("""
In file: a.design

001| Characters: a,?b
   |               ^

While inspecting the file
This line contains the invisible character U+0009 "CHARACTER TABULATION".
Space and new line are the only invisible characters of a design.
Error InvisibleCharacter

In file: a.design

003| Axiom: non?breaking
   |           ^

While inspecting the file
This line contains the invisible character U+00A0 "NO-BREAK SPACE".
Space and new line are the only invisible characters of a design.
Error InvisibleCharacter
""", """
Characters: a,\tb

Axiom: non\u00a0breaking
"""); }
  @Test void emptyAxiom(){ fail("""
In file: a.design

001| Axiom:
   | ^^^^^^

While inspecting the Axiom section
This "Axiom:" section has no content.
The content must directly follow the header, with no empty line between them.
Error MissingContent
""", """
Axiom:
"""); }
  @Test void missingEmptyLineInAxiom(){ fail("""
In file: a.design

001| Axiom: foo
002| Story:
   | ^^^^^^

While inspecting the Axiom section
This header is inside another section.
An empty line must separate two sections.
Error MissingEmptyLine
""", """
Axiom: foo
Story:
A fact 0 = 0
"""); }
  @Test void aDeclarationBetweenASignatureAndItsNotation(){ fail("""
In file: a.design

007| Notation: hours(ℕ) ≝ ℕ + ℕ
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
This section follows the "Characters:" section at line 5.
A "Notation:" must directly follow its "Signature:", or another "Notation:" of the same Signature.
Move the "Characters:" section above the "Signature:".
Error MisplacedSection
""", """
Characters: hours

Signature: hours(ℕ) ≝ ℕ'

Characters: days

Notation: hours(ℕ) ≝ ℕ + ℕ
"""); }
}
