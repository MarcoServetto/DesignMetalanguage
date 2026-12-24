package parser;

import org.junit.jupiter.api.Test;

public final class GrammarsTest extends testUtils.DesignTestBase{
  @Test void eqInGrammar(){ fail("""
In file: a.design

005| Grammar:
006| e ::= let e = e'
   |             ^

While inspecting the Grammar section
This text contains "=".
"=" is reserved: it compares two whole texts in a premise, a "Well formedness:" condition or a "fact", "after" or "require" line, also as "not(text = text)".
The character for definitional equality is "≝", and the string literal `"="` is another character.
Error ReservedSyntax
""", """
Characters: let

NonTerminals: e

Grammar:
e ::= let e = e'
"""); }
  @Test void continuation(){ fail("""
In file: a.design

003| Grammar:
004| e ::= 1
005|   | 2
   |   ^

While inspecting the Grammar section
This line starts with "|" to continue a definition, but the line before does not end with " \\".
A definition continues on the next line only when its line ends with a space and "\\".
Error BadGrammarLine
""", """
NonTerminals: e

Grammar:
e ::= 1
  | 2
"""); }
  @Test void continuationComment(){ fail("""
In file: a.design

003| Grammar:
004| e ::= 1 // one \\
005|   | 2
   |   ^

While inspecting the Grammar section
This line starts with "|" to continue a definition, but the "\\" at the end of line 4 is inside a comment.
A definition continues on the next line only when its line ends with a space and "\\".
Error BadGrammarLine
""", """
NonTerminals: e

Grammar:
e ::= 1 // one \\
  | 2
"""); }
  @Test void continuationDangling(){ fail("""
In file: a.design

003| Grammar:
004| e ::= 1 \\
005|   | 2 \\
   |       ^

While inspecting the Grammar section
This "\\" continues the definition on the next line, but no line of this section follows.
Error BadGrammarLine
""", """
NonTerminals: e

Grammar:
e ::= 1 \\
  | 2 \\
"""); }
  @Test void continuationExtra(){ fail("""
In file: a.design

003| Grammar:
   | ... 2 lines ...
006| v ::= 3
   | ^^^^^^^

While inspecting the Grammar section
This line contains "::=", but the line before ends with "\\", so this line continues the definition before.
Error BadGrammarLine
""", """
NonTerminals: e, v

Grammar:
e ::= 1 \\
  | 2 \\
v ::= 3
"""); }
  @Test void emptyAlt(){ fail("""
In file: a.design

003| Grammar:
004| e ::= 1 || 2
   |         ^

While inspecting the Grammar section
The alternative after this "|" is empty.
An alternative must contain a text; a sequence "X1 .. Xn" can have no elements.
Error BadGrammarLine
""", """
NonTerminals: e

Grammar:
e ::= 1 || 2
"""); }
  @Test void naming(){ fail("""
In file: a.design

003| Grammar:
004| e ::= 1
005| a, b in e
   |         ^

While inspecting the Grammar section
The nonterminal "e" is already defined by a "Grammar:" line.
A line "a,b,c in X" can name only the characters of a nonterminal with no other definition.
Error AlreadyDeclared

In file: a.design

003| Grammar:
   | ... 2 lines ...
006| c in y
   |      ^

While inspecting the Grammar section
"y" is not a declared nonterminal.
This must be a single name declared by a "NonTerminals:" section, with no apostrophes and no index.
Error Undeclared

In file: a.design

003| Grammar:
   | ... 3 lines ...
007| d in ℤ
   |      ^

While inspecting the Grammar section
The nonterminal "ℤ" is already defined in the common preface.
A line "a,b,c in X" can name only the characters of a nonterminal with no other definition.
Error AlreadyDeclared
""", """
NonTerminals: x, e

Grammar:
e ::= 1
a, b in e
c in y
d in ℤ
"""); }
  @Test void wfWrongProduction(){ fail("""
In file: a.design

006| Well formedness:
007| in e ::= e + e : e ≠ 1
   |          ^^^^^

While inspecting the Well formedness section
"e + e" is not one of the alternatives of "e".
A "Well formedness:" line must repeat one alternative exactly, including indexes and apostrophes. The alternatives are:
- 1
- e + e'
Error UnknownProduction
""", """
NonTerminals: e

Grammar:
e ::= 1 | e + e'

Well formedness:
in e ::= e + e : e ≠ 1
"""); }
  @Test void wfNoColon(){ fail("""
In file: a.design

006| Well formedness:
007| in e ::= e + e': e ≠ 1
   | ^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Well formedness section
No ":" of this line has a space on both sides.
The form is "in X ::= text : condition", where " : " separates the text from the condition.
Error BadGrammarLine
""", """
NonTerminals: e

Grammar:
e ::= 1 | e + e'

Well formedness:
in e ::= e + e': e ≠ 1
"""); }
  @Test void wfOldStyle(){ fail("""
In file: a.design

006| Well formedness:
007| in e: e ≠ 1
   | ^^^^^^^^^^^

While inspecting the Well formedness section
This line does not have the form "in X ::= text : condition".
Error BadGrammarLine
""", """
NonTerminals: e

Grammar:
e ::= 1 | e + e'

Well formedness:
in e: e ≠ 1
"""); }
  @Test void namesUsedByConstraint(){ fail("""
In file: a.design

005| Grammar:
006| e ::= λ x : e
   |           ^

While inspecting the Grammar section
":" is not declared.
":" is syntax only in headers and "Well formedness:" lines.
Inside a text, ":" is a character like any other, and "Characters:" sections declare characters.
Error Undeclared
""", """
Characters: λ, .

NonTerminals: x, e

Grammar:
e ::= λ x : e

Well formedness:
in e ::= λ x : e : x ≠ e
"""); }
  @Test void constraintColonInProduction(){ ok("""
Characters: λ,:,.

NonTerminals: x,e

Grammar:
e ::= λ x : e | λ x

Well formedness:
in e ::= λ x : e : x ≠ e
in e ::= λ x : x ≠ x
""", """
Characters: λ, :, .

NonTerminals: x, e

Grammar:
e ::= λ x : e | λ x

Well formedness:
in e ::= λ x : e : x ≠ e
in e ::= λ x : x ≠ x
"""); }
  @Test void constraintWithoutCondition(){ fail("""
In file: a.design

006| Well formedness:
007| in e ::= 1 :
   |            ^

While inspecting the Well formedness section
No condition follows the colon.
Error MissingContent
""", """
NonTerminals: e

Grammar:
e ::= 1

Well formedness:
in e ::= 1 :
"""); }
  @Test void undeclaredLeftSide(){ fail("""
In file: a.design

003| Grammar:
004| expr ::= 1
   | ^^^^

While inspecting the Grammar section
"expr" is not a declared nonterminal.
Did you mean "Expr" ?
Error Undeclared

In file: a.design

003| Grammar:
004| expr ::= 1
005| Exp' ::= 1
   | ^^^^

While inspecting the Grammar section
"Exp'" is not a declared nonterminal.
This must be a single name declared by a "NonTerminals:" section, with no apostrophes and no index.
Error Undeclared
""", """
NonTerminals: Expr

Grammar:
expr ::= 1
Exp' ::= 1
"""); }
  @Test void bnfAssign(){ fail("""
In file: a.design

003| Grammar:
004| e := 1
   | ^^^^^^

While inspecting the Grammar section
This line is neither a definition "X ::= text | text" nor a list of names "a,b,c in X".
A definition continues on the next line only when its line ends with a space and "\\".
Error BadGrammarLine
""", """
NonTerminals: e

Grammar:
e := 1
"""); }
  @Test void redefine(){ fail("""
In file: a.design

001| Grammar:
002| Symbol ::= 1
   | ^^^^^^^^^^^^

While inspecting the Grammar section
The nonterminal "Symbol" is already defined in the common preface, which is part of every design.
Error AlreadyDeclared
""", """
Grammar:
Symbol ::= 1
"""); }
  @Test void manyLines(){ ok("""
NonTerminals: LongNonTerminalName,OtherLongNonTerminalName

Grammar:
LongNonTerminalName ::= LongNonTerminalName OtherLongNonTerminalName | OtherLongNonTerminalName LongNonTerminalName | 1 | 2
OtherLongNonTerminalName ::= 1 \\
  | 2 \\
  | 3
""", """
NonTerminals: LongNonTerminalName, OtherLongNonTerminalName

Grammar:
LongNonTerminalName ::= LongNonTerminalName OtherLongNonTerminalName | OtherLongNonTerminalName LongNonTerminalName | 1 | 2
OtherLongNonTerminalName ::= 1 \\
  | 2 \\
  | 3
"""); }
  @Test void namedSignature(){ fail("""
In file: a.design

010| Signature v: 1
   |           ^

While inspecting the Signature section
The nonterminal "v" is already defined by a "Grammar:" line.
A named "Signature" must be the only definition of its nonterminal.
Error AlreadyDeclared

In file: a.design

012| Signature w: 1
   |           ^

While inspecting the Signature section
"w" is not a declared nonterminal.
This must be a single name declared by a "NonTerminals:" section, with no apostrophes and no index.
Error Undeclared
""", """
NonTerminals: e, v

Grammar:
v ::= 1

Signature e: Character1 .. Charactern

Notation: v

Signature v: 1

Signature w: 1
"""); }
  @Test void grammarWithPremise(){ fail("""
In file: a.design

003| Grammar:
004| e ::= 1 where e ≠ 2
   |         ^^^^^

While inspecting the Grammar section
"where" is not declared.
The premises of a "Notation:" are introduced by "where:", with the colon.
Error Undeclared
""", """
NonTerminals: e

Grammar:
e ::= 1 where e ≠ 2
"""); }
}
