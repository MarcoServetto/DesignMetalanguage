package parser;

import org.junit.jupiter.api.Test;

public final class TokensTest extends testUtils.DesignTestBase{
  @Test void characterOfATodoWithANotationOfItsOwn(){ ok("""
Characters: $ping

Todo: $ping returns done

Signature: Character.chars ≝ [TypedStr]

Notation: $ping.chars ≝ ["p"]
""", """
Characters: $ping

Todo: $ping returns done

Signature: Character.chars ≝ [TypedStr]

Notation: $ping.chars ≝ ["p"]
"""); }
  @Test void characterOfATodoInANamedSignature(){ ok("""
NonTerminals: Status

Characters: $go,pending

Todo: $go returns pending

Signature Status: Character

Notation: pending
""", """
NonTerminals: Status

Characters: $go, pending

Todo: $go returns pending

Signature Status: Character

Notation: pending
"""); }
  @Test void propagateBeforeATextStartingWithABracket(){ ok("""
Characters: $go,$get

Todo: [Str]$get returns Str'

Define $go(Str) returns Str':
A action propagate [Str]$get returns Str'
""", """
Characters: $go,$get

Todo: [Str]$get returns Str'

Define $go(Str) returns Str':
A action propagate [Str]$get returns Str'
"""); }
  @Test void keywordGluedToACharacter(){ ok("""
Characters: requires

Todo: + ℤ returns done

Todo: requires returns done

Story:
A action require + 1 returns done

Story:
A action requires returns done
""", """
Characters: requires

Todo: + ℤ returns done

Todo: requires returns done

Story:
A action require+1 returns done

Story:
A action requires returns done
"""); }
  @Test void characterEndingInABackslash(){ ok("""
Characters: /\\

NonTerminals: F

Grammar:
F ::= "a" | F /\\
""", """
Characters: /\\

NonTerminals: F

Grammar:
F ::= "a" | F /\\
"""); }
  @Test void backslashWithNoSpace(){ fail("""
In file: a.design

003| Grammar:
004| F ::= "a"\\
005|   | "b"
   |   ^

While inspecting the Grammar section
This line starts with "|" to continue a definition, but the line before does not end with " \\".
A definition continues on the next line only when its line ends with a space and "\\".
Error BadGrammarLine
""", """
NonTerminals: F

Grammar:
F ::= "a"\\
  | "b"
"""); }
  @Test void forallWithNoSpaces(){ ok("""
Characters: f

Signature: f(Set) holds

Notation: f(Set) holds where:
- forall Symbol ∈ Set, Symbol ∈ Set holds
- forall ℤ ∈ {1,2}, ℤ = 1
""", """
Characters: f

Signature: f(Set) holds

Notation: f(Set) holds where:
- forall Symbol∈Set, Symbol ∈ Set holds
- forall ℤ ∈{1,2}, ℤ = 1
"""); }
  @Test void singleBracketsAroundSeparators(){ fail("""
In file: a.design

005| Notation: f(TypedStr) holds where:
006| - (.chars ≝ [TypedStr] or ).chars ≝ [TypedStr]
007| - (.chars ≠ ).chars
   |           ^

While inspecting the Notation section
This "≠" is inside brackets.
"≠" is reserved: it compares two whole texts in a premise, a "Well formedness:" condition or a "fact", "after" or "require" line.
Error ReservedSyntax
""", """
Characters: f

Signature: f(TypedStr) holds

Notation: f(TypedStr) holds where:
- (.chars ≝ [TypedStr] or ).chars ≝ [TypedStr]
- (.chars ≠ ).chars
- not().chars ≝ [TypedStr])
"""); }
  @Test void singleBracketOfANamedSignature(){ ok("""
NonTerminals: Open,Tok

Characters: isOpen

Signature Open: Character

Notation: (

Signature Tok: Character1 .. Charactern

Notation: ((

Signature: isOpen(Open) holds

Notation: isOpen(() holds
""", """
NonTerminals: Open,Tok

Characters: isOpen

Signature Open: Character

Notation: (

Signature Tok: Character1 .. Charactern

Notation: ( (

Signature: isOpen(Open) holds

Notation: isOpen(() holds
"""); }
  @Test void nonterminalNamedLikeAHeader(){ ok("""
NonTerminals: Define

Characters: :

Grammar:
Define ::= Str :
Define ::= "a" :
""", """
NonTerminals: Define

Characters: :

Grammar:
Define ::= Str :
Define::= "a" :
"""); }
  @Test void outcomeInTheWrongPosition(){ fail("""
In file: a.design

005| Define $x returns ℤ:
006| A action propagate f(1) returns
   |   ^^^^^^^^^^^^^^^^~~~~~~~~~~~~~

While inspecting the Define section
The text of this "action propagate" does not have the form "text returns text".
"action propagate" is sugar that rewrites the "returns" of the action and the "returns" of the "Define" into "throws".
An action with no "returns" has no error to propagate: its keyword is just "action".
Error BadStoryLine
The same error occurs also in "a.design" lines 7, 8.

In file: a.design

010| Story:
011| A action require throws
   |   ^^^^^^^^^^^^^^~~~~~~~

While inspecting the Story section
The text of this "action require" has neither the form "text returns text" nor "text throws text".
"action require" is sugar that rewrites the outcome of the action.
Error BadStoryLine
""", """
Characters: $x,f

Todo: f(ℤ) returns 1

Define $x returns ℤ:
A action propagate f(1) returns
B action propagate returns f(1)
C action propagate f(returns 1)

Story:
A action require throws
"""); }
  @Test void separatorOnlyBeforeTheDots(){ fail("""
In file: a.design

001| Signature: {ℤ1 ,.. ℤn}
   |                ~^^

While inspecting the Signature section
This ".." is always read as the sequence notation, which must be surrounded by spaces.
The separator "," must be attached to both sides of the dots, as in "X1 ,.., Xn".
Error BadSequence

In file: a.design

003| Signature: {ℤ1 ;.. ℤn}
   |                ~^^

While inspecting the Signature section
This ".." is always read as the sequence notation, which must be surrounded by spaces.
The separator ";" must be attached to both sides of the dots, as in "X1 ;..; Xn".
Error BadSequence

In file: a.design

005| Signature: (.. ℤn)
   |            ~^^

While inspecting the Signature section
This ".." is always read as the sequence notation, which must be surrounded by spaces.
The notation must be written "X1 .. Xn", or "X1 ,.., Xn" with the separator ",".
Error BadSequence
""", """
Signature: {ℤ1 ,.. ℤn}

Signature: {ℤ1 ;.. ℤn}

Signature: (.. ℤn)
"""); }
  @Test void differentKeywordsInTwoStages(){ fail("""
In file: a.design

001| Story:
002| A fact 0 = 0
003| B invariant fact 0 = 0
   | ^

While inspecting the Story section
Stage "A" contains "fact" and stage "B" contains "invariant fact", with no action between them.
Lines with no action between them are about the same state, so they must have the same letter.
Error BadStage
""", """
Story:
A fact 0 = 0
B invariant fact 0 = 0
"""); }
  @Test void wrongBracketInPropagate(){ fail("""
In file: a.design

005| Define $x returns ℤ:
006| A action propagate[(1] f(1) returns ℤ
   |                   ^

While inspecting the Define section
This "[" has no "]" that closes it after a balanced text.
The form must be "action propagate[error] text".
Error BadStoryLine
""", """
Characters: $x,f

Todo: f(ℤ) returns 1

Define $x returns ℤ:
A action propagate[(1] f(1) returns ℤ
"""); }
  @Test void charactersLikeIntegers(){ ok("""
Characters: 01,-0

Signature: 01 holds
""", """
Characters: 01, -0

Signature: 01 holds
"""); }
  @Test void charactersThatShowNothing(){ fail("""
In file: a.design

001| Characters: a?,a
   |              ^

While inspecting the file
This line contains the invisible character U+3164 "HANGUL FILLER".
Space and new line are the only invisible characters of a design.
Error InvisibleCharacter
""", """
Characters: a\u3164,a
"""); }
  @Test void manyWrongNamingLines(){ fail("""
In file: a.design

001| Grammar:
002| a b c
   | ^^^^^

While inspecting the Grammar section
This line is neither a definition "X ::= text | text" nor a list of names "a,b,c in X".
A definition continues on the next line only when its line ends with a space and "\\".
Error BadGrammarLine

In file: a.design

001| Grammar:
   | ... 2 lines ...
004| zzz
   | ^^^

While inspecting the Grammar section
This line is neither a definition "X ::= text | text" nor a list of names "a,b,c in X".
A definition continues on the next line only when its line ends with a space and "\\".
Error BadGrammarLine

In file: a.design

001| Grammar:
002| a b c
003| ,,, in X
   | ^

While inspecting the Grammar section
A name is empty.
Here "," separates the names; the character "," is already declared in the common preface.
A line "a,b,c in X" declares new characters of form X.
Error BadName
The same error occurs also in "a.design" line 3.
""", """
Grammar:
a b c
,,, in X
zzz
"""); }
  @Test void undeclaredNameInTheConclusionAndBelow(){ fail("""
In file: a.design

005| Notation: g(ℤ) holds where:
   |           ^

While inspecting the Notation section
"g" is not declared.
Characters, nonterminals and modules are declared by "Characters:", "NonTerminals:" and "Modules:" sections.
Error Undeclared

In file: a.design

005| Notation: g(ℤ) holds where:
006| - h(ℤ) holds
   |   ^

While inspecting the Notation section
"h" is not declared.
Characters, nonterminals and modules are declared by "Characters:", "NonTerminals:" and "Modules:" sections.
Error Undeclared
""", """
Characters: f

Signature: f(ℤ) holds

Notation: g(ℤ) holds where:
- h(ℤ) holds
"""); }
  @Test void separatorsInsideBrackets(){ fail("""
In file: a.design

005| Grammar:
006| X ::= (1 | 2) 3
   |          ^

While inspecting the Grammar section
This "|" is inside brackets.
"|" is reserved: it separates the whole alternatives of a "Grammar:" line.
The string literal `"|"` is another character.
Error ReservedSyntax

In file: a.design

010| Notation: f(X) holds where:
011| - f(1 = X) holds
   |       ^

While inspecting the Notation section
This "=" is inside brackets.
"=" is reserved: it compares two whole texts in a premise, a "Well formedness:" condition or a "fact", "after" or "require" line, also as "not(text = text)".
The character for definitional equality is "≝", and the string literal `"="` is another character.
Error ReservedSyntax

In file: a.design

010| Notation: f(X) holds where:
011| - f(1 = X) holds
012| - f(1 or X) holds
   |       ^^

While inspecting the Notation section
This "or" is inside brackets.
"or" is reserved: it separates the whole alternatives of a premise or of a "Well formedness:" condition.
Error ReservedSyntax
""", """
NonTerminals: X

Characters: f

Grammar:
X ::= (1 | 2) 3

Signature: f(X) holds

Notation: f(X) holds where:
- f(1 = X) holds
- f(1 or X) holds
- not(f(1) holds) or f(2) holds
"""); }
}
