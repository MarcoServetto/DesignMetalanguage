package parser;

import org.junit.jupiter.api.Test;

public final class MistakesTest extends testUtils.DesignTestBase{
  @Test void bracketsAsAlternatives(){ ok("""
NonTerminals: Bracket

Grammar:
Bracket ::= ( | ) | [ | ]

Characters: isOpen

Signature: isOpen Bracket holds

Notation: isOpen(holds where:
- Bracket = ( or Bracket = )
""", """
NonTerminals: Bracket

Grammar:
Bracket ::= ( | ) | [ | ]

Characters: isOpen

Signature: isOpen Bracket holds

Notation: isOpen ( holds where:
- Bracket = ( or Bracket = )
"""); }
  @Test void groupedAlternatives(){ fail("""
In file: a.design

003| Grammar:
004| X ::= (1 | 2) 3
   |          ^

While inspecting the Grammar section
This "|" is inside brackets.
"|" is reserved: it separates the whole alternatives of a "Grammar:" line.
The string literal `"|"` is another character.
Error ReservedSyntax
""", """
NonTerminals: X

Grammar:
X ::= (1 | 2) 3
"""); }
  @Test void quotedDefinitionSymbol(){ ok("""
NonTerminals: Rule,X

Grammar:
Rule ::= X \\
  | X "::=" Rule
X ::= 1
""", """
NonTerminals: Rule, X

Grammar:
Rule ::= X \\
  | X "::=" Rule
X ::= 1
"""); }
  @Test void nameStartingWithABar(){ ok("""
NonTerminals: Op

Grammar:
||,&& in Op
""", """
NonTerminals: Op

Grammar:
||,&& in Op
"""); }
  @Test void halfOpenInterval(){ fail("""
In file: a.design

003| Grammar:
004| Interval ::= [ ℤ , ℤ' )
   |              ~~~~~~~~~^

While inspecting the Grammar section
The "[" is closed by ")" instead of "]".
The brackets "()", "[]" and "{}" must be balanced in every text.
Error UnbalancedBrackets
""", """
NonTerminals: Interval

Grammar:
Interval ::= [ ℤ , ℤ' )
"""); }
  @Test void spacesInsideAKeyword(){ ok("""
Characters: f

Todo: f returns done

Story:
A invariant fact 0 = 0
B action require f returns done
""", """
Characters: f

Todo: f returns done

Story:
A invariant  fact 0 = 0
B action   require f returns done
"""); }
  @Test void definitionInEnglish(){ ok("""
Implementation notes:
We do two things.
Define the order as follows:
first a then b.
""", """
Implementation notes:
We do two things.
Define the order as follows:
first a then b.
"""); }
  @Test void repeatedAction(){ fail("""
In file: a.design

005| Story:
   | ... 2 lines ...
008| A action f(ℕn)
   | ^

While inspecting the Story section
The line before is an action of the same stage.
A stage can contain only one action.
Error BadStage
""", """
Characters: f

Todo: f(ℕ)

Story:
A action f(ℕ1)
A ..
A action f(ℕn)
"""); }
  @Test void reservedSeparator(){ fail("""
In file: a.design

003| Signature: f e1 =..= en holds
   |                 ^^^^

While inspecting the Signature section
This text contains "=..=".
"=" is reserved: it compares two whole texts in a premise, a "Well formedness:" condition or a "fact", "after" or "require" line.
The character for definitional equality is "≝", and the string literal `"="` is another character.
Error ReservedSyntax
""", """
Characters: f

Signature: f e1 =..= en holds

NonTerminals: e
"""); }
  @Test void sequenceInPropagate(){ fail("""
In file: a.design

005| Define g returns done:
006| A action propagate[f .. g] f returns done
   |                      ^^

While inspecting the Define section
The texts before and after ".." are not the first and the last element of a sequence.
The first and the last element can differ only in the index of some metavariables:
that index must be 0 or 1 in the first element, and an upper bound in the last one, as in "X1 .. Xn".
Error BadSequence
""", """
Characters: f, g

Todo: f returns done

Define g returns done:
A action propagate[f .. g] f returns done
"""); }
  @Test void overlappingLines(){ fail("""
In file: a.design

005| Notation: f(9) holds where:
   | ... 3 lines ...
009| - ..
   | ^^^^

While inspecting the Notation section
The line before this ".." is already the last element of another sequence.
A line ".." stands for the lines between the first element of a sequence, just above, and the last one, just below.
Error BadSequence
""", """
Characters: f

Signature: f(ℕ) holds

Notation: f(9) holds where:
- f(ℕ0) holds
- ..
- f(ℕ1) holds
- ..
- f(ℕn) holds
"""); }
  @Test void twoDotsLines(){ fail("""
In file: a.design

005| Notation: f(9) holds where:
006| - f(ℕ0) holds
007| - ..
   | ^^^^

While inspecting the Notation section
The line after this ".." is another "..".
A line ".." stands for the lines between the first element of a sequence, just above, and the last one, just below.
Error BadSequence
""", """
Characters: f

Signature: f(ℕ) holds

Notation: f(9) holds where:
- f(ℕ0) holds
- ..
- ..
- f(ℕn) holds
"""); }
  @Test void twoDefinitions(){ fail("""
In file: a.design

003| Grammar:
004| a in e
   |      ^

While inspecting the Grammar section
The nonterminal "e" is already defined by a "Signature e:".
A line "a,b,c in X" can name only the characters of a nonterminal with no other definition.
Error AlreadyDeclared

In file: a.design

006| Signature e: a
   |           ^

While inspecting the Signature section
The nonterminal "e" is already defined by a "Signature e:".
A named "Signature" must be the only definition of its nonterminal.
Error AlreadyDeclared
The same error occurs also in "a.design" line 8.
""", """
NonTerminals: e

Grammar:
a in e

Signature e: a

Signature e: a a
"""); }
  @Test void arabicDigit(){ fail("""
In file: a.design

001| NonTerminals: x٣
   |               ^^

While inspecting the NonTerminals section
The name "x٣" ends with a digit.
A digit after a nonterminal is the index of a metavariable.
Error BadName
""", """
NonTerminals: x٣
"""); }
  @Test void overlappingOnTwoLines(){ fail("""
In file: a.design

003| Grammar:
004| X ::= e0 .. e1 \\
005|   .. en
   |   ^^

While inspecting the Grammar section
Two sequences share a part of this text.
The last element of the first sequence overlaps with the first element of the second one.
Error BadSequence
""", """
NonTerminals: e, X

Grammar:
X ::= e0 .. e1 \\
  .. en
"""); }
  @Test void whereWithoutSpace(){ ok("""
Characters: f

Signature: f(ℕ) holds

Signature: f(ℕ)

Notation: f(0) where:
- f(1)
""", """
Characters: f

Signature: f(ℕ) holds

Signature: f(ℕ)

Notation: f(0)where:
- f(1)
"""); }
  @Test void apostrophes(){ fail("""
In file: a.design

005| Signature: f(X(n+1)')
   |                    ^

While inspecting the Signature section
This apostrophe is not part of a metavariable.
In a metavariable the apostrophes come before the index, as in "X'(n+1)".
Error Undeclared

In file: a.design

007| Signature: f(X'1')
   |                 ^

While inspecting the Signature section
This apostrophe is not part of a metavariable.
In a metavariable the apostrophes come before the index, as in "X''1".
Error Undeclared

In file: a.design

009| Signature: f(_X')
   |                ^

While inspecting the Signature section
This apostrophe is not part of a metavariable.
"_X" is a wildcard, and only a metavariable can have apostrophes.
Error Undeclared

In file: a.design

011| Signature: f'(X)
   |             ^

While inspecting the Signature section
This apostrophe is not part of a metavariable.
"f" is a character, and only a metavariable can have apostrophes.
Error Undeclared

In file: a.design

013| Signature: f(X’)
   |               ^

While inspecting the Signature section
"’" is not declared.
The apostrophes of a metavariable are the character "'".
Error Undeclared

In file: a.design

015| Signature: f(“a”)
   |              ^

While inspecting the Signature section
"“" is not declared.
A string literal starts and ends with the character `"`.
Error Undeclared

In file: a.design

017| Signature: f('a')
   |              ^

While inspecting the Signature section
This "'" does not follow a nonterminal.
A string literal starts and ends with the character `"`.
Error Undeclared
""", """
NonTerminals: X

Characters: f

Signature: f(X(n+1)')

Signature: f(X'1')

Signature: f(_X')

Signature: f'(X)

Signature: f(X’)

Signature: f(“a”)

Signature: f('a')
"""); }
  @Test void loneStage(){ fail("""
In file: a.design

001| Story:
002| A
   | ^

While inspecting the Story section
This line does not start with the letter of a stage.
A line must be an uppercase letter, a space, a keyword and a text, as in "A fact X".
Error BadStoryLine

In file: a.design

001| Story:
002| A
003| A fact
   |   ^^^^

While inspecting the Story section
No text follows "fact".
Error MissingContent
""", """
Story:
A
A fact
"""); }
  @Test void allTheBadLines(){ fail("""
In file: a.design

005| Notation: f(ℕ) holds where:
006| - g(ℕ) holds
   |   ^

While inspecting the Notation section
"g" is not declared.
Characters, nonterminals and modules are declared by "Characters:", "NonTerminals:" and "Modules:" sections.
Error Undeclared

In file: a.design

005| Notation: f(ℕ) holds where:
   | ... 2 lines ...
008| - h(ℕ) holds
   |   ^

While inspecting the Notation section
"h" is not declared.
Characters, nonterminals and modules are declared by "Characters:", "NonTerminals:" and "Modules:" sections.
Error Undeclared
""", """
Characters: f

Signature: f(ℕ) holds

Notation: f(ℕ) holds where:
- g(ℕ) holds
- f(ℕ) holds
- h(ℕ) holds
"""); }
  @Test void undeclaredWords(){ fail("""
In file: a.design

003| Signature: f(ℕ) ⊢ ℕ' holds
   |                 ^

While inspecting the Signature section
"⊢" is not declared.
Characters, nonterminals and modules are declared by "Characters:", "NonTerminals:" and "Modules:" sections.
Error Undeclared

In file: a.design

005| Signature: there exists a value holds
   |            ^^^^^

While inspecting the Signature section
"there" is not declared.
Characters, nonterminals and modules are declared by "Characters:", "NonTerminals:" and "Modules:" sections.
English is accepted only in comments, "Axiom:" and "Implementation notes:".
Error Undeclared

In file: a.design

007| Signature: f(T) and f(ℕ)
   |              ^

While inspecting the Signature section
"T" is not declared.
Characters, nonterminals and modules are declared by "Characters:", "NonTerminals:" and "Modules:" sections.
Error Undeclared

In file: a.design

009| Signature: f(ℕ) where ℕ
   |                 ^^^^^

While inspecting the Signature section
"where" is not declared.
The premises of a "Notation:" are introduced by "where:", with the colon.
Error Undeclared

In file: a.design

011| Signature: λz f(ℕ)
   |            ^^

While inspecting the Signature section
"λz" is not declared.
Characters, nonterminals and modules are declared by "Characters:", "NonTerminals:" and "Modules:" sections.
Error Undeclared

In file: a.design

013| Signature: fλ(ℕ)
   |            ~^

While inspecting the Signature section
"fλ" is not declared.
It is read as "f" followed by "λ", which is not declared.
Error Undeclared

In file: a.design

015| Signature: ℕ × ℕ'
   |              ^

While inspecting the Signature section
"×" is not declared.
Characters, nonterminals and modules are declared by "Characters:", "NonTerminals:" and "Modules:" sections.
Error Undeclared

In file: a.design

017| Signature: ℕ => ℕ'
   |              ^^

While inspecting the Signature section
"=>" is not declared.
Characters, nonterminals and modules are declared by "Characters:", "NonTerminals:" and "Modules:" sections.
Error Undeclared
""", """
Characters: f, :

Signature: f(ℕ) ⊢ ℕ' holds

Signature: there exists a value holds

Signature: f(T) and f(ℕ)

Signature: f(ℕ) where ℕ

Signature: λz f(ℕ)

Signature: fλ(ℕ)

Signature: ℕ × ℕ'

Signature: ℕ => ℕ'
"""); }
  @Test void colonNotDeclared(){ fail("""
In file: a.design

005| Grammar:
006| e ::= λ x : T . e
   |           ^

While inspecting the Grammar section
":" is not declared.
":" is syntax only in headers and "Well formedness:" lines.
Inside a text, ":" is a character like any other, and "Characters:" sections declare characters.
Error Undeclared
""", """
NonTerminals: e,x,T

Characters: λ, .

Grammar:
e ::= λ x : T . e
"""); }
  @Test void headers(){ fail("""
In file: a.design

001| Terminals: a, b
   | ^^^^^^^^^^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
Did you mean "Characters:" ?
Error UnknownHeader

In file: a.design

003| Notation no replacement: f
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
Did you mean "Notation noReplacement:" ?
Error UnknownHeader

In file: a.design

005| Aim:
   | ^^^^

While inspecting the file
This line starts a section, but it is not a header.
Did you mean "Aim Story:" ?
Error UnknownHeader

In file: a.design

008| # My design
   | ^^^^^^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
Text outside of sections must be a comment, starting with "//".
Error UnknownHeader

In file: a.design

010| Notation E-Var: f(e) holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
The word "Notation" must be directly followed by the colon.
Error UnknownHeader

In file: a.design

012| Define f: A fact 0 = 0
   | ^^^^^^^^^^^^^^^^^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
The header "Define ..:" must end with the colon; the stages start on the next line.
Error UnknownHeader

In file: a.design

014| Signature a b: x
   | ^^^^^^^^^^^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
The header is either "Signature:" or "Signature X:", with "X" a declared nonterminal.
Error UnknownHeader

In file: a.design

016| a, b in x
   | ^^^^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
It looks like a line of a "Grammar:" or "Well formedness:" section, and these lines must directly follow the header.
Error UnknownHeader

1 more error is not shown.
""", """
Terminals: a, b

Notation no replacement: f

Aim:
A fact 0 = 0

# My design

Notation E-Var: f(e) holds

Define f: A fact 0 = 0

Signature a b: x

a, b in x

Prose with: colon
"""); }
  @Test void moreHeaders(){ fail("""
In file: a.design

001| Implementation Notes: hello
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
Did you mean "Implementation notes:" ?
Error UnknownHeader

In file: a.design

003| Characters: a
004| Characters: b
   | ^^^^^^^^^^^^^

While inspecting the Characters section
This header is inside another section.
An empty line must separate two sections.
Error MissingEmptyLine

In file: a.design

003| Characters: a
004| Characters: b
005| Characters: c
   | ^^^^^^^^^^^^^

While inspecting the Characters section
This header is inside another section.
An empty line must separate two sections.
Error MissingEmptyLine

In file: a.design

007| Rejected because slow: we do it
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
It looks like a line of a Story, and these lines must directly follow the header of their section.
Error UnknownHeader

In file: a.design

009| This is some prose.
   | ^^^^^^^^^^^^^^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
Text outside of sections must be a comment, starting with "//".
Error UnknownHeader

In file: a.design

011| - f(1)
   | ^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
It looks like a premise, and premises must directly follow the first line of their "Notation:".
Error UnknownHeader

In file: a.design

013| A fact 0 = 0
   | ^^^^^^^^^^^^

While inspecting the file
This line starts a section, but it is not a header.
It looks like a line of a Story, and these lines must directly follow the header of their section.
Error UnknownHeader
""", """
Implementation Notes: hello

Characters: a
Characters: b
Characters: c

Rejected because slow: we do it

This is some prose.

- f(1)

A fact 0 = 0
"""); }
  @Test void redeclared(){ fail("""
In file: a.design

001| Characters: (, ), [, ], →, ∈, foo
   |             ^

While inspecting the Characters section
The names "(", ")", "[", "]", "→", "∈" are already declared in the common preface, which is part of every design.
Error AlreadyDeclared

In file: a.design

003| Characters: foo
   |             ^^^

While inspecting the Characters section
The name "foo" is already declared as a character in "a.design" line 1.
A name can be declared only once in the whole design.
Error AlreadyDeclared

In file: a.design

007| Grammar:
008| 0, "1", foo, holds in D
   | ^

While inspecting the Grammar section
The name "0" is an integer.
Every integer is already a character, with no declaration.
A line "a,b,c in X" declares new characters of form X.
Error BadName

In file: a.design

007| Grammar:
008| 0, "1", foo, holds in D
   |    ^^^

While inspecting the Grammar section
The name `"1"` is a string literal.
Every string literal is already a character, with no declaration.
A line "a,b,c in X" declares new characters of form X.
Error BadName

In file: a.design

007| Grammar:
008| 0, "1", foo, holds in D
   |         ^^^

While inspecting the Grammar section
The name "foo" is already declared as a character in "a.design" line 1.
A name can be declared only once in the whole design.
A line "a,b,c in X" declares new characters of form X.
Error AlreadyDeclared

In file: a.design

007| Grammar:
008| 0, "1", foo, holds in D
   |              ^^^^^

While inspecting the Grammar section
The name "holds" is already declared in the common preface, which is part of every design.
A line "a,b,c in X" declares new characters of form X.
Error AlreadyDeclared
""", """
Characters: (, ), [, ], →, ∈, foo

Characters: foo

NonTerminals: D

Grammar:
0, "1", foo, holds in D
"""); }
  @Test void letAndIn(){ fail("""
In file: a.design

001| Characters: let, in
   |                  ^^

While inspecting the declaration of "in"
The name "in" is also the nonterminal "i" with index "n".
The nonterminal "i" is declared in the common preface, and an index is an integer or one of "n", "m", "k", "i", "j".
The "in" of "Grammar:" and "Well formedness:" lines needs no declaration.
Error AmbiguousName

In file: a.design

005| Characters: pn, p'
   |             ^^

While inspecting the declaration of "pn"
The name "pn" is also the nonterminal "p" with index "n".
The nonterminal "p" is declared in "a.design" line 3, and an index is an integer or one of "n", "m", "k", "i", "j".
Error AmbiguousName

In file: a.design

005| Characters: pn, p'
   |                 ^^

While inspecting the declaration of "p'"
The name "p'" is also the nonterminal "p" with apostrophes.
The nonterminal "p" is declared in "a.design" line 3, and an index is an integer or one of "n", "m", "k", "i", "j".
Error AmbiguousName
""", """
Characters: let, in

NonTerminals: p

Characters: pn, p'
"""); }
  @Test void gluedSequences(){ fail("""
In file: a.design

005| Signature: f(x1,..,xn)
   |            ~~~~~^^~~~~

While inspecting the Signature section
This ".." is always read as the sequence notation, which must be surrounded by spaces.
The notation must be written "X1 .. Xn", or "X1 ,.., Xn" with the separator ",".
Error BadSequence

In file: a.design

007| Signature: x1, .., xn
   |                ^^~

While inspecting the Signature section
This ".." is always read as the sequence notation, which must be surrounded by spaces.
The separator "," must be attached to both sides of the dots, as in "X1 ,.., Xn".
Error BadSequence

In file: a.design

009| Signature: [x1, ..., xn]
   |                 ^^~~

While inspecting the Signature section
This ".." is always read as the sequence notation, which must be surrounded by spaces.
The sequence notation has two dots, not three.
Error BadSequence

In file: a.design

011| Signature: x1 + .. + xn
   |                 ^^

While inspecting the Signature section
The texts before and after ".." are not the first and the last element of a sequence.
Both are "+", with no index that changes.
A separator must be attached to both sides of the dots, as in "X1 +..+ Xn".
Error BadSequence

In file: a.design

013| Signature: f(x1) holds or .. or f(xn) holds
   |                        ^^

While inspecting the Signature section
This text contains "or".
"or" is reserved: it separates the whole alternatives of a premise or of a "Well formedness:" condition.
Error ReservedSyntax
""", """
NonTerminals: x

Characters: f

Signature: f(x1,..,xn)

Signature: x1, .., xn

Signature: [x1, ..., xn]

Signature: x1 + .. + xn

Signature: f(x1) holds or .. or f(xn) holds
"""); }
  @Test void storySequences(){ fail("""
In file: a.design

005| Story:
006| A ..
   | ^^^^

While inspecting the Story section
No line of the section comes before this "..".
A line ".." stands for the lines between the first element of a sequence, just above, and the last one, just below.
Error BadSequence

In file: a.design

012| Story:
013| A fact f(ℕ1) holds
014| A ..
   | ^^^^

While inspecting the Story section
The line before this ".." is "fact", but the line after is "invariant fact".
A line ".." stands for the lines between the first element of a sequence, just above, and the last one, just below.
Error BadSequence
""", """
Characters: f

Signature: f(ℕ) holds

Story:
A ..
A fact f(ℕ1) holds
A ..
B require f(ℕn) holds
B ..

Story:
A fact f(ℕ1) holds
A ..
A invariant fact f(ℕn) holds
"""); }
  @Test void stateTwice(){ fail("""
In file: a.design

001| Story:
002| A fact 0 = 0
003| B fact 1 = 1
   | ^

While inspecting the Story section
Stage "A" and stage "B" both contain "fact" lines, with no action between them.
Consecutive "fact" lines are about the same state, and lines about the same state must have the same letter.
Error BadStage

In file: a.design

005| Story:
006| A after 0 = 0
   | ^^^^^^^^^^^^^

While inspecting the Story section
No action comes directly before this "after".
An "after" line says what holds immediately after an action.
Error BadStage
""", """
Story:
A fact 0 = 0
B fact 1 = 1

Story:
A after 0 = 0
"""); }
  @Test void reservedInTexts(){ fail("""
In file: a.design

003| Signature: f(ℕ) = ℕ'
   |                 ^

While inspecting the Signature section
This text contains "=".
"=" is reserved: it compares two whole texts in a premise, a "Well formedness:" condition or a "fact", "after" or "require" line.
The character for definitional equality is "≝", and the string literal `"="` is another character.
Error ReservedSyntax
The same error occurs also in "a.design" line 23.

In file: a.design

007| Notation: f(ℕ) ≝ ℕ' where:
008| - not(f(1) = f(2))
   |            ^

While inspecting the Notation section
This "=" is inside brackets.
"=" is reserved: it compares two whole texts in a premise, a "Well formedness:" condition or a "fact", "after" or "require" line.
The character for definitional equality is "≝", and the string literal `"="` is another character.
Error ReservedSyntax
The same error occurs also in "a.design" line 9.

In file: a.design

007| Notation: f(ℕ) ≝ ℕ' where:
   | ... 2 lines ...
010| - ℕ = ℕ' = ℕ''
   |          ^

While inspecting the Notation section
This condition contains a second "=".
A condition compares two texts with a single "=" or "≠".
Error BadPremise

In file: a.design

007| Notation: f(ℕ) ≝ ℕ' where:
   | ... 3 lines ...
011| - not(f) (f)
   |   ^^^~~~~~~~

While inspecting the Notation section
This condition does not have the form "not(text)".
"(" must directly follow "not", and its ")" must be the end of the condition.
Error BadPremise
The same error occurs also in "a.design" line 12.

In file: a.design

007| Notation: f(ℕ) ≝ ℕ' where:
   | ... 5 lines ...
013| - = 3
   |   ^

While inspecting the Notation section
"=" compares two texts, but there is a text only on one side.
Error BadPremise

In file: a.design

007| Notation: f(ℕ) ≝ ℕ' where:
   | ... 6 lines ...
014| - ℕ ≠
   |     ^

While inspecting the Notation section
"≠" compares two texts, but there is a text only on one side.
Error BadPremise

In file: a.design

007| Notation: f(ℕ) ≝ ℕ' where:
   | ... 7 lines ...
015| - or 1
   |   ^^

While inspecting the Notation section
An alternative is missing next to this "or".
Error BadPremise
The same error occurs also in "a.design" line 16.

In file: a.design

007| Notation: f(ℕ) ≝ ℕ' where:
   | ... 9 lines ...
017| - f | 1
   |     ^

While inspecting the Notation section
This text contains "|".
"|" is reserved: it separates the whole alternatives of a "Grammar:" line.
The string literal `"|"` is another character.
Error ReservedSyntax
""", """
Characters: f

Signature: f(ℕ) = ℕ'

Signature: f(ℕ) ≝ ℕ'

Notation: f(ℕ) ≝ ℕ' where:
- not(f(1) = f(2))
- (ℕ = 1 or ℕ = 2) or ℕ = 3
- ℕ = ℕ' = ℕ''
- not(f) (f)
- not not(f)
- = 3
- ℕ ≠
- or 1
- 1 or
- f | 1
- f(ℕ], ℕ' ] holds

Todo: f ( returns done

Story:
A action f(1) = 1
"""); }
  @Test void forallForms(){ fail("""
In file: a.design

005| Notation: f(ℕ) holds where:
006| - forall x : f(ℕ)
   | ^^^^^^^^^^^^^^^^^

While inspecting the Notation section
This premise does not have the form "forall X ∈ Set, condition".
Error BadPremise

In file: a.design

005| Notation: f(ℕ) holds where:
006| - forall x : f(ℕ)
007| - forall ℕ ∈ {1,2}. f(ℕ)
   |                   ^

While inspecting the Notation section
"." is not declared.
Characters, nonterminals and modules are declared by "Characters:", "NonTerminals:" and "Modules:" sections.
Error Undeclared

In file: a.design

005| Notation: f(ℕ) holds where:
   | ... 2 lines ...
008| - forall f ∈ {1}, f(ℕ) holds
   |   ~~~~~~~^~~~~~~~~~~~~~~~~~~

While inspecting the Notation section
The form of this premise must be "forall X ∈ Set, condition".
Expected: a metavariable.
Found: "f".
Error BadPremise
""", """
Characters: f

Signature: f(ℕ) holds

Notation: f(ℕ) holds where:
- forall x : f(ℕ)
- forall ℕ ∈ {1,2}. f(ℕ)
- forall f ∈ {1}, f(ℕ) holds
"""); }
  @Test void barWithoutDefinition(){ fail("""
In file: a.design

003| Grammar:
004|   | 1
   |   ^

While inspecting the Grammar section
This line starts with "|" to continue a definition, but no definition "X ::= text" comes before it.
A definition continues on the next line only when its line ends with "\\".
Error BadGrammarLine
""", """
NonTerminals: e

Grammar:
  | 1
"""); }
  @Test void brokenDefinitions(){ fail("""
In file: a.design

003| Grammar:
004| e, e' ::= x
   | ^^^^^

While inspecting the Grammar section
"e, e'" is not a declared nonterminal.
This must be a single name declared by a "NonTerminals:" section, with no apostrophes and no index.
Error Undeclared

In file: a.design

003| Grammar:
004| e, e' ::= x
005| Foo ::= 1
   | ^^^

While inspecting the Grammar section
"Foo" is not a declared nonterminal.
This must be a single name declared by a "NonTerminals:" section, with no apostrophes and no index.
Error Undeclared

In file: a.design

003| Grammar:
   | ... 2 lines ...
006| e ::= 1 | | 2
   |         ^

While inspecting the Grammar section
The alternative after this "|" is empty.
An alternative must contain a text; a sequence "X1 .. Xn" can have no elements.
Error BadGrammarLine
The same error occurs also in "a.design" line 8.

In file: a.design

003| Grammar:
   | ... 3 lines ...
007| e ::= | 2
   |       ^

While inspecting the Grammar section
The alternative before this "|" is empty.
An alternative must contain a text; a sequence "X1 .. Xn" can have no elements.
Error BadGrammarLine

In file: a.design

003| Grammar:
   | ... 5 lines ...
009| e ::=
   |   ^^^

While inspecting the Grammar section
The alternative after this "::=" is empty.
An alternative must contain a text; a sequence "X1 .. Xn" can have no elements.
Error BadGrammarLine
""", """
NonTerminals: e, x

Grammar:
e, e' ::= x
Foo ::= 1
e ::= 1 | | 2
e ::= | 2
e ::= 1 |
e ::=
"""); }
  @Test void lineWithoutDefinition(){ fail("""
In file: a.design

003| Grammar:
004| e ::= 1
005|   2
   |   ^

While inspecting the Grammar section
This line is neither a definition "X ::= text | text" nor a list of names "a,b,c in X".
A definition continues on the next line only when its line ends with "\\".
Error BadGrammarLine
""", """
NonTerminals: e

Grammar:
e ::= 1
  2
"""); }
  @Test void brokenWellFormedness(){ fail("""
In file: a.design

007| Well formedness:
008| in e ::= 1 :x ≠ 1
   | ^^^^^^^^^^^^^^^^^

While inspecting the Well formedness section
No ":" of this line has a space on both sides.
The form is "in X ::= text : condition", where " : " separates the text from the condition.
Error BadGrammarLine

In file: a.design

007| Well formedness:
008| in e ::= 1 :x ≠ 1
009| in x ::= x : 1 = 1
   |          ^

While inspecting the Well formedness section
No line "x ::= text" defines the alternatives of "x".
Error UnknownProduction

In file: a.design

007| Well formedness:
   | ... 2 lines ...
010| in e ::= 3 : 1 = 1
   |          ^

While inspecting the Well formedness section
"3" is not one of the alternatives of "e".
A "Well formedness:" line must repeat one alternative exactly, including indexes and apostrophes. The alternatives are:
- 1
Error UnknownProduction

In file: a.design

007| Well formedness:
   | ... 3 lines ...
011| in e ::= 1 :
   |            ^

While inspecting the Well formedness section
No condition follows the colon.
Error MissingContent

In file: a.design

007| Well formedness:
   | ... 4 lines ...
012| in e ::= 1 : e = 1 or not(e = 2)
   |                             ^

While inspecting the Well formedness section
This "=" is inside brackets.
"=" is reserved: it compares two whole texts in a premise, a "Well formedness:" condition or a "fact", "after" or "require" line.
The character for definitional equality is "≝", and the string literal `"="` is another character.
Error ReservedSyntax
""", """
NonTerminals: e, x

Grammar:
e ::= 1
a in x

Well formedness:
in e ::= 1 :x ≠ 1
in x ::= x : 1 = 1
in e ::= 3 : 1 = 1
in e ::= 1 :
in e ::= 1 : e = 1 or not(e = 2)
"""); }
  @Test void imperativeTerms(){ fail("""
In file: a.design

009| Notation: g(ℕ) holds where:
010| - f(ℕ) returns done
   |   ^

While inspecting the Notation section
"f" is defined only by the "Todo:" at "a.design" line 5, so it has a meaning only in Stories.
Grammar, Well formedness, Signature and Notation sections cannot use it.
Error ImperativeInFormal

In file: a.design

009| Notation: g(ℕ) holds where:
010| - f(ℕ) returns done
011| - fs = 1
   |   ^^

While inspecting the Notation section
"fs" is a Module.
Grammar, Well formedness, Signature and Notation sections cannot mention Modules, because the state of a Module changes over time.
Error ImperativeInFormal

In file: a.design

009| Notation: g(ℕ) holds where:
   | ... 2 lines ...
012| - isTrue(ℕ > 0)
   |   ^^^^^^

While inspecting the Notation section
"isTrue" is defined only by the "Terminology ..:" of the common preface, so it has a meaning only in Stories.
Grammar, Well formedness, Signature and Notation sections cannot use it.
Error ImperativeInFormal
""", """
Characters: f, g

Modules: fs

Todo: f(ℕ) returns done

Signature: g(ℕ) holds

Notation: g(ℕ) holds where:
- f(ℕ) returns done
- fs = 1
- isTrue(ℕ > 0)
"""); }
  @Test void escapes(){ fail("""
In file: a.design

001| Signature: ["a\\"b"]
   |             ~~~~^

While inspecting the Signature section
"b" is outside the string literal `"a\\"`.
A string literal ends at the next `"`; there are no escape sequences.
Error Undeclared

In file: a.design

003| Signature: ["\\""]
   |                ^^

While inspecting the Signature section
The string literal starting here is not closed on this line.
A string literal ends at the next `"`; there are no escape sequences.
Error UnclosedString

In file: a.design

005| Signature: ["a"\\ 1]
   |             ~~~^

While inspecting the Signature section
"\\" is outside the string literal `"a"`.
A string literal ends at the next `"`; there are no escape sequences.
Error Undeclared
""", """
Signature: ["a\\"b"]

Signature: ["\\""]

Signature: ["a"\\ 1]
"""); }
  @Test void charactersInSignature(){ fail("""
In file: a.design

009| Notation: f ) ( ] holds
   |             ^

While inspecting the Notation section
This ")" has no opening bracket in its text.
The brackets "()", "[]" and "{}" must be balanced in every text.
Error UnbalancedBrackets
""", """
NonTerminals: E

Characters: f

Signature E: Character1 .. Charactern

Signature: f(E) holds

Notation: f ) ( ] holds
"""); }
}
