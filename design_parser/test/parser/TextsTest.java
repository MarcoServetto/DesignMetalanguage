package parser;

import org.junit.jupiter.api.Test;

public final class TextsTest extends testUtils.DesignTestBase{
  @Test void undeclaredTypo(){ fail("""
In file: a.design

003| Terminology Str hasContents Str':
   |                 ~~~~~~~~~~^

While inspecting the Terminology section
"hasContents" is not declared.
It is read as "hasContent" followed by "s", which is not declared.
Did you mean "hasContent" ?
Error Undeclared
""", """
Characters: hasContent

Terminology Str hasContents Str':
A fact 0 = 0
"""); }
  @Test void undeclaredWord(){ fail("""
In file: a.design

005| Notation: e → e' holds where:
006| - there exists a value
   |   ^^^^^

While inspecting the Notation section
"there" is not declared.
Characters, nonterminals and modules are declared by "Characters:", "NonTerminals:" and "Modules:" sections.
English is accepted only in comments, "Axiom:" and "Implementation notes:".
Error Undeclared
""", """
NonTerminals: e

Signature: e → e' holds

Notation: e → e' holds where:
- there exists a value
"""); }
  @Test void arrows(){ fail("""
In file: a.design

003| Signature: e -> e' holds
   |              ^^

While inspecting the Signature section
"->" is not declared.
Did you mean "→" ?
Error Undeclared
""", """
NonTerminals: e

Signature: e -> e' holds
"""); }
  @Test void le(){ fail("""
In file: a.design

005| Notation: f(ℤ) holds where:
006| - ℤ <= 3 holds
   |     ^^

While inspecting the Notation section
"<=" is not declared.
Did you mean "≤" ?
Error Undeclared
""", """
Characters: f

Signature: f(ℤ) holds

Notation: f(ℤ) holds where:
- ℤ <= 3 holds
"""); }
  @Test void string(){ fail("""
In file: a.design

005| Story:
006| A fact f returns "hello
   |                  ^^^^^^

While inspecting the Story section
The string literal starting here is not closed on this line.
A string literal ends at the next `"`; there are no escape sequences.
Error UnclosedString
""", """
Characters: f

Todo: f

Story:
A fact f returns "hello
"""); }
  @Test void apostrophe(){ fail("""
In file: a.design

003| Signature: e0' ≝ holds'
   |              ^

While inspecting the Signature section
This apostrophe is not part of a metavariable.
In a metavariable the apostrophes come before the index, as in "e'0".
Error Undeclared
""", """
NonTerminals: e

Signature: e0' ≝ holds'
"""); }
  @Test void closingDots(){ fail("""
In file: a.design

005| Signature: λ x.λ x'.e.. holds
   |                  ~~~~^^

While inspecting the Signature section
This ".." is always read as the sequence notation, which must be surrounded by spaces.
Two "." characters in a row must be written with a space between them, as in "x'.e. .".
Error BadSequence
""", """
Characters: λ, .

NonTerminals: x, e

Signature: λ x.λ x'.e.. holds
"""); }
  @Test void unbalanced(){ fail("""
In file: a.design

007| Notation: f(f(ℤ) holds
   |            ^

While inspecting the Notation section
This "(" is never closed in its text.
The brackets "()", "[]" and "{}" must be balanced in every text.
Error UnbalancedBrackets
The same error occurs also in "a.design" line 11.

In file: a.design

009| Notation: f(f(ℤ)) holds where:
   | ... 2 lines ...
012| - f(f(ℤ]) holds
   |      ~~^

While inspecting the Notation section
The "(" is closed by "]" instead of ")".
The brackets "()", "[]" and "{}" must be balanced in every text.
Error UnbalancedBrackets
""", """
Characters: f

NonTerminals: e

Signature: f(f(ℤ)) holds

Notation: f(f(ℤ) holds

Notation: f(f(ℤ)) holds where:
- (.chars ≝ ["a"]
- not((f(f(ℤ)) holds)
- f(f(ℤ]) holds
"""); }
  @Test void unbalancedGrammar(){ fail("""
In file: a.design

005| Grammar:
006| e ::= 1 | f(e
   |            ^

While inspecting the Grammar section
This "(" is never closed in its text.
The brackets "()", "[]" and "{}" must be balanced in every text.
Error UnbalancedBrackets
""", """
Characters: f

NonTerminals: e

Grammar:
e ::= 1 | f(e
"""); }
  @Test void moduleInNotation(){ fail("""
In file: a.design

007| Signature: Str ∈ fs holds
   |                  ^^

While inspecting the Signature section
"fs" is a Module.
Grammar, Well formedness, Signature and Notation sections cannot mention Modules, because the state of a Module changes over time.
To name an operation in a Grammar, write it without its Module.
Error ImperativeInFormal
The same error occurs also in "a.design" line 10.
""", """
Characters: $read

Modules: fs

Todo: fs$read(Str) returns Str'

Signature: Str ∈ fs holds

Notation: Str ∈ ℤ holds where:
- fs$read(Str) returns Str'
"""); }
  @Test void tokens(){ fail("""
In file: a.design

005| Signature: aba e(1) e (1) e(n+1) e (n + 1) e(ℕ'2+1-m) e(ℕ'(2)) E_x'3 Paths Path1 Pathsn e'n _e _ _Paths |- == <= x.y a' 0 -0 007 1-2 1 - 2 n-1 ("a b" "//" "") // e
   |                                                                                  ^^^^^^

While inspecting the Signature section
"Pathsn" is the metavariable "Paths" with index "n", but here no sequence of "Paths" gives an element to select.
Such a sequence is "Paths1 .. Pathsn".
Error NothingToSelect
""", """
Characters: a, b, ab, ba, λ, ., $, x.y, |-, ==, <=, a'

NonTerminals: e, E_x, Path, Paths, ns

Signature: aba e(1) e (1) e(n+1) e (n + 1) e(ℕ'2+1-m) e(ℕ'(2)) E_x'3 Paths Path1 Pathsn e'n _e _ _Paths |- == <= x.y a' 0 -0 007 1-2 1 - 2 n-1 ("a b" "//" "") // e

Signature: e
"""); }
  @Test void stringEscape(){ fail("""
In file: a.design

003| Story:
004| A fact a = "say \\"hi\\""
   |            ~~~~~~~^^

While inspecting the Story section
"hi" is outside the string literal `"say \\"`.
A string literal ends at the next `"`; there are no escape sequences.
Error Undeclared
""", """
Characters: a

Story:
A fact a = "say \\"hi\\""
"""); }
  @Test void primesAfterIndex(){ fail("""
In file: a.design

003| Signature: en' ≝ e
   |              ^

While inspecting the Signature section
This apostrophe is not part of a metavariable.
In a metavariable the apostrophes come before the index, as in "e'n".
Error Undeclared
""", """
NonTerminals: e

Signature: en' ≝ e
"""); }
  @Test void sigils(){ fail("""
In file: a.design

005| Todo: fs$readFiles(Str) returns Str'
   |         ~~~~~~~~~^

While inspecting the Todo section
"$readFiles" is not declared.
It is read as "$readFile" followed by "s", which is not declared.
Did you mean "$readFile" ?
Error Undeclared

In file: a.design

007| Todo: fs.readFile(Str) returns Str'
   |         ^^^^^^^^^

While inspecting the Todo section
".readFile" is not declared.
Did you mean "$readFile" ?
Error Undeclared
""", """
Modules: fs

Characters: $readFile

Todo: fs$readFiles(Str) returns Str'

Todo: fs.readFile(Str) returns Str'
"""); }
  @Test void wildcard(){ fail("""
In file: a.design

003| Signature: f(_) ≝ _foo
   |                   ^^^^

While inspecting the Signature section
"_foo" is a wildcard for the nonterminal "foo", which is not declared.
Error Undeclared
""", """
Characters: f

Signature: f(_) ≝ _foo
"""); }
  @Test void englishWithTokens(){ fail("""
In file: a.design

007| Notation: f(e) holds where:
008| - exists e' in x
   |   ^^^^^^

While inspecting the Notation section
"exists" is not declared.
Characters, nonterminals and modules are declared by "Characters:", "NonTerminals:" and "Modules:" sections.
English is accepted only in comments, "Axiom:" and "Implementation notes:".
Error Undeclared
""", """
Characters: f

NonTerminals: e, x

Signature: f(e) holds

Notation: f(e) holds where:
- exists e' in x
"""); }
  @Test void whereInStory(){ fail("""
In file: a.design

005| Story:
006| A fact f where:
   |          ^^^^^^

While inspecting the Story section
"where:" is not declared.
"where:" is syntax only at the end of the first line of a "Notation:".
Error Undeclared
""", """
Characters: f

Todo: f

Story:
A fact f where:
"""); }
  @Test void backslash(){ fail("""
In file: a.design

005| Notation: f holds where:
006| - f holds or \\ f holds
   |              ^

While inspecting the Notation section
"\\" is not declared.
"\\" is syntax only as the last character of a line: it escapes the new line.
Error Undeclared
""", """
Characters: f

Signature: f holds

Notation: f holds where:
- f holds or \\ f holds
"""); }
  @Test void escapedNewLine(){ ok("""
Characters: f,g,\\
  h

NonTerminals: X,\\
  Y,Z

Grammar:
a,b in X

Signature: f holds

Notation: f holds where:
- f holds or g h holds
- g holds //g

Signature: g holds

Signature: g h holds

Story:
A fact f holds
B require g holds
""", """
Characters:\\
f, g,\\
h

NonTerminals: X,\\
  Y, Z

Grammar:
a, b\\
in X

Signature: \\
  f holds

Notation: f holds \\
where:
- f holds or \\
  g h holds
- g \\
  holds //g

Signature: g holds

Signature: g h holds

Story:
A fact \\
  f holds
B require g holds
"""); }
  @Test void escapedNewLineErrors(){ fail("""
In file: a.design

003| NonTerminals: X,\\
004|   Y, f
   |      ^

While inspecting the NonTerminals section
The name "f" is already declared as a character in "a.design" line 1.
A name can be declared only once in the whole design.
Error AlreadyDeclared
""", """
Characters: f

NonTerminals: X,\\
  Y, f
"""); }
  @Test void escapedNewLineInAString(){ fail("""
In file: a.design

003| Signature: f "a\\
   |              ^^^

While inspecting the file
The string literal starting here is not closed on this line.
A string literal ends at the next `"`; there are no escape sequences.
Error UnclosedString
""", """
Characters: f

Signature: f "a\\
b" holds
"""); }
  @Test void unbalancedCharacters(){ ok("""
Characters: isBracket

NonTerminals: Any

Grammar:
Any ::= Character | "x"

Signature: isBracket(Any) holds

Notation: isBracket(() holds

Notation: isBracket(]) holds

Notation: isBracket(Any) holds where:
- Any = (
- ).chars ≝ [TypedStr]
""", """
Characters: isBracket

NonTerminals: Any

Grammar:
Any ::= Character | "x"

Signature: isBracket(Any) holds

Notation: isBracket(() holds

Notation: isBracket(]) holds

Notation: isBracket(Any) holds where:
- Any = (
- ).chars ≝ [TypedStr]
"""); }
  @Test void terminologyInFormal(){ fail("""
In file: a.design

012| Notation: Str < Str' holds where:
013| - exists(Str)
   |   ^^^^^^

While inspecting the Notation section
"exists" is defined only by the "Terminology ..:" at "a.design" line 7, so it has a meaning only in Stories.
Grammar, Well formedness, Signature and Notation sections cannot use it.
Error ImperativeInFormal
""", """
Modules: fs

Characters: $read, exists

Todo: fs$read(Str) returns Str'

Terminology exists(Str):
A fact fs$read(Str) returns _Str

Signature: Str < Str' holds

Notation: Str < Str' holds where:
- exists(Str)
"""); }
  @Test void sameUndeclaredManyTimes(){ fail("""
In file: a.design

003| Signature: e ⊢ e' holds
   |              ^

While inspecting the Signature section
"⊢" is not declared.
Characters, nonterminals and modules are declared by "Characters:", "NonTerminals:" and "Modules:" sections.
Error Undeclared
The same error occurs also in "a.design" lines 5, 7, 8.
""", """
NonTerminals: e

Signature: e ⊢ e' holds

Notation: e ⊢ e holds

Notation: e ⊢ e' holds where:
- e' ⊢ e holds
"""); }
  @Test void andSymbol(){ fail("""
In file: a.design

005| Notation: e holds where:
006| - e holds ∧ e holds
   |           ^

While inspecting the Notation section
"∧" is not declared.
There is no conjunction: each condition is on its own line, and all of them have to hold.
Error Undeclared

In file: a.design

008| Notation: e holds where:
009| - e holds && e holds
   |           ^^

While inspecting the Notation section
"&&" is not declared.
There is no conjunction: each condition is on its own line, and all of them have to hold.
Error Undeclared
""", """
NonTerminals: e

Signature: e holds

Notation: e holds where:
- e holds ∧ e holds

Notation: e holds where:
- e holds && e holds
"""); }
}
