package parser;

import org.junit.jupiter.api.Test;

public final class NotationsTest extends testUtils.DesignTestBase{
  @Test void premisesNoWhere(){ fail("""
In file: a.design

005| Notation: f(ℤ) holds
   |           ^^^^^^^^^^

While inspecting the Notation section
This line does not end with "where:", but line 6 follows it in the same section.
A conclusion with premises must end with "where:", with the colon.
Error BadPremise
""", """
Characters: f

Signature: f(ℤ) holds

Notation: f(ℤ) holds
- ℤ < 3 holds
"""); }
  @Test void whereWithoutColon(){ fail("""
In file: a.design

005| Notation: f(ℤ) holds where
   |           ^^^^^^^^^^^^^^^^

While inspecting the Notation section
This line does not end with "where:", but line 6 follows it in the same section.
A conclusion with premises must end with "where:", with the colon.
Error BadPremise
""", """
Characters: f

Signature: f(ℤ) holds

Notation: f(ℤ) holds where
- ℤ < 3 holds
"""); }
  @Test void forall(){ fail("""
In file: a.design

005| Notation: f(Set) holds where:
006| - forall Symbol in Set, f(Symbol) holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
This premise does not have the form "forall X ∈ Set, condition".
Error BadPremise
""", """
Characters: f

Signature: f(Set) holds

Notation: f(Set) holds where:
- forall Symbol in Set, f(Symbol) holds
"""); }
  @Test void forall2(){ fail("""
In file: a.design

005| Notation: f(Set) holds where:
006| - forall Symbol ∈ Set f(Symbol) holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
This premise does not have the form "forall X ∈ Set, condition".
Error BadPremise
""", """
Characters: f

Signature: f(Set) holds

Notation: f(Set) holds where:
- forall Symbol ∈ Set f(Symbol) holds
"""); }
  @Test void forall3(){ fail("""
In file: a.design

005| Notation: f(Set) holds where:
006| - forall Symbol ∈ {1,2,3}, f(Symbol) holds
007| - forall Symbol ∈ Set,
   |   ~~~~~~~~~~~~~~~~~~~^

While inspecting the Notation section
The form of this premise must be "forall X ∈ Set, condition".
Expected: a condition.
Found: the end of the line.
Error BadPremise
""", """
Characters: f

Signature: f(Set) holds

Notation: f(Set) holds where:
- forall Symbol ∈ {1,2,3}, f(Symbol) holds
- forall Symbol ∈ Set,
"""); }
  @Test void not(){ fail("""
In file: a.design

005| Notation: f(Set) holds where:
006| - not f(Set) holds
   |   ^^^~~~~~~~~~~~~~

While inspecting the Notation section
This condition does not have the form "not(text)", "not(text = text)" or "not(text ≠ text)".
"(" must directly follow "not", and its ")" must be the end of the condition.
Error BadPremise
""", """
Characters: f

Signature: f(Set) holds

Notation: f(Set) holds where:
- not f(Set) holds
"""); }
  @Test void not2(){ fail("""
In file: a.design

005| Notation: f(Set) holds where:
006| - not(f(Set)) holds
   |   ^^^~~~~~~~~~~~~~~

While inspecting the Notation section
This condition does not have the form "not(text)", "not(text = text)" or "not(text ≠ text)".
"(" must directly follow "not", and its ")" must be the end of the condition.
Error BadPremise
""", """
Characters: f

Signature: f(Set) holds

Notation: f(Set) holds where:
- not(f(Set)) holds
"""); }
  @Test void and(){ fail("""
In file: a.design

005| Notation: f(Set) holds where:
006| - f(Set) holds and f(Set) holds
   |                ^^^

While inspecting the Notation section
"and" is not declared.
There is no conjunction: each condition is on its own line, and all of them have to hold.
Error Undeclared
""", """
Characters: f

Signature: f(Set) holds

Notation: f(Set) holds where:
- f(Set) holds and f(Set) holds
"""); }
  @Test void good(){ ok("""
Characters: f

Signature: f(Set) holds

Notation noReplacement: f(Set) holds where: //why
- forall Symbol ∈ {1,2}, forall Symbol' ∈ Set, f({Symbol}) holds or f({Symbol'}) holds
//here
- not(f({_Symbol}) holds)
- Set ≠ {} or Set = {1} or not(f({}) holds)
""", """
Characters: f

Signature: f(Set) holds

Notation noReplacement: f(Set) holds where: //why
- forall Symbol ∈ {1,2}, forall Symbol' ∈ Set, f({Symbol}) holds or f({Symbol'}) holds
//here
- not(f({_}) holds)
- Set ≠ {} or Set = {1} or not(f({}) holds)
"""); }
  @Test void orMissing(){ fail("""
In file: a.design

005| Notation: f(Set) holds where:
006| - f(Set) holds or
   |                ^^

While inspecting the Notation section
An alternative is missing next to this "or".
Error BadPremise
The same error occurs also in "a.design" line 9.
""", """
Characters: f

Signature: f(Set) holds

Notation: f(Set) holds where:
- f(Set) holds or

Notation: f(Set) holds where:
- f(Set) holds or or f(Set) holds
"""); }
  @Test void eqMissing(){ fail("""
In file: a.design

005| Notation: f(Set) holds where:
006| - Set =
   |       ^

While inspecting the Notation section
"=" compares two texts, but there is a text only on one side.
Error BadPremise
""", """
Characters: f

Signature: f(Set) holds

Notation: f(Set) holds where:
- Set =
"""); }
  @Test void eqTwice(){ fail("""
In file: a.design

005| Notation: f(Set) holds where:
006| - Set = Set' = Set''
   |              ^

While inspecting the Notation section
This condition contains a second "=".
A condition compares two texts with a single "=" or "≠".
Error BadPremise
""", """
Characters: f

Signature: f(Set) holds

Notation: f(Set) holds where:
- Set = Set' = Set''
"""); }
  @Test void eqInside(){ fail("""
In file: a.design

005| Notation: f(Set = {}) holds
   |                 ^

While inspecting the Notation section
This text contains "=".
"=" is reserved: it compares two whole texts in a premise, a "Well formedness:" condition or a "fact", "after" or "require" line.
The character for definitional equality is "≝", and the string literal `"="` is another character.
Error ReservedSyntax
""", """
Characters: f

Signature: f(Set) holds

Notation: f(Set = {}) holds
"""); }
  @Test void orInNot(){ fail("""
In file: a.design

005| Notation: f(Set) holds where:
006| - not(f(Set) holds or f({}) holds)
   |   ^^^~~~~~~~~~~~~~

While inspecting the Notation section
This condition does not have the form "not(text)", "not(text = text)" or "not(text ≠ text)".
"(" must directly follow "not", and its ")" must be the end of the condition.
Error BadPremise
""", """
Characters: f

Signature: f(Set) holds

Notation: f(Set) holds where:
- not(f(Set) holds or f({}) holds)
"""); }
  @Test void dashWithoutSpace(){ fail("""
In file: a.design

005| Notation: f(Set) holds where:
006| -f(Set) holds
   | ^^^^^^^^^^^^^

While inspecting the Notation section
This line is inside a "Notation:" section, but it does not start with "- ".
Every line after the first must be a premise starting with "- ".
Error UnexpectedLine
""", """
Characters: f

Signature: f(Set) holds

Notation: f(Set) holds where:
-f(Set) holds
"""); }
  @Test void lineWithoutDash(){ fail("""
In file: a.design

005| Notation: f(Set) holds where:
006| - f(Set) holds
007| f(Set) holds
   | ^^^^^^^^^^^^

While inspecting the Notation section
This line is inside a "Notation:" section, but it does not start with "- ".
Every line after the first must be a premise starting with "- ".
Error UnexpectedLine
""", """
Characters: f

Signature: f(Set) holds

Notation: f(Set) holds where:
- f(Set) holds
f(Set) holds
"""); }
  @Test void notTheSameText(){ ok("""
Characters: Int,isBase,isPair

NonTerminals: T

Grammar:
T ::= Int | (T → T') | [T T']

Well formedness:
in T ::= [T T'] : not(T = T') or not(T' = Int)

Signature: isBase(T) holds

Notation: isBase(T) holds where:
- not(T = (_T → _T))
- T = Int or not(T = [_T _T])
- not(T ≠ T)

Story:
A fact not(T = Int)
B require not(isBase(T) holds)
""", """
Characters: Int, isBase, isPair

NonTerminals: T

Grammar:
T ::= Int | (T → T') | [T T']

Well formedness:
in T ::= [T T'] : not(T = T') or not( T'=Int )

Signature: isBase(T) holds

Notation: isBase(T) holds where:
- not(T = (_T → _T))
- T = Int or not(T = [_T _T])
- not(T ≠ T)

Story:
A fact not(T = Int)
B require not(isBase(T) holds)
"""); }
  @Test void wrongUsesOfInsideNot(){ fail("""
In file: a.design

005| Notation: f(ℕ) holds where:
006| - not(ℕ = 1 ≠ 2)
   |             ^

While inspecting the Notation section
This condition contains a second "≠".
A condition compares two texts with a single "=" or "≠".
Error BadPremise

In file: a.design

005| Notation: f(ℕ) holds where:
006| - not(ℕ = 1 ≠ 2)
007| - not(ℕ = )
   |         ^

While inspecting the Notation section
"=" compares two texts, but there is a text only on one side.
Error BadPremise
The same error occurs also in "a.design" line 8.

In file: a.design

005| Notation: f(ℕ) holds where:
   | ... 3 lines ...
009| - not(not(ℕ = 1))
   |       ^^^

While inspecting the Notation section
This text contains "not".
"not" is reserved: a condition "not(text)", "not(text = text)" or "not(text ≠ text)" starts with it, in a premise, a "Well formedness:" condition or a "fact", "after" or "require" line.
Error ReservedSyntax

In file: a.design

005| Notation: f(ℕ) holds where:
   | ... 4 lines ...
010| - not(ℕ = 1 or ℕ = 2)
   |   ^^^~~~~~~

While inspecting the Notation section
This condition does not have the form "not(text)", "not(text = text)" or "not(text ≠ text)".
"(" must directly follow "not", and its ")" must be the end of the condition.
Error BadPremise
The same error occurs also in "a.design" lines 11, 12.
""", """
Characters: f

Signature: f(ℕ) holds

Notation: f(ℕ) holds where:
- not(ℕ = 1 ≠ 2)
- not(ℕ = )
- not(= 1)
- not(not(ℕ = 1))
- not(ℕ = 1 or ℕ = 2)
- not(ℕ) = 1
- not(ℕ = 1) holds
"""); }
}
