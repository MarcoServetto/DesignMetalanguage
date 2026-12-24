package parser;

import org.junit.jupiter.api.Test;

public final class NotationsTest extends testUtils.DesignTestBase{
  @Test void premisesNoWhere(){ fail("""
In file: a.design

005| Notation: f(ℤ) holds
   |           ^^^^^^^^^^

While inspecting the Notation section
This line does not end with "where:", but line 6 follows it in the same section.
A conclusion with premises ends with "where:".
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
A conclusion with premises ends with "where:".
The syntax that introduces the premises of a "Notation:" is "where:", with the colon.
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
   |   ~~~~~~~~~~~~~~^^~~~~~~~~~~~~~~~~~~~~~

While inspecting the Notation section
The form of this premise is "forall X ∈ Set, condition".
Expected: "∈".
Found: "in".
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
   |   ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~^^^^^

While inspecting the Notation section
The form of this premise is "forall X ∈ Set, condition".
Expected: a comma outside brackets.
Found: the end of the line.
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
The form of this premise is "forall X ∈ Set, condition".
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
This condition does not have the form "not(text)".
The parentheses start directly after "not" and end at the end of the condition.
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
This condition does not have the form "not(text)".
The parentheses start directly after "not" and end at the end of the condition.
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
Every word of a formal line is a declared character, a metavariable, an integer or a string literal.
English belongs in comments, "Axiom:" and "Implementation notes:".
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
- forall Symbol ∈ {1, 2}, forall Symbol' ∈ Set, f({Symbol}) holds or f({Symbol'}) holds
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
This text contains "=".
"=" is reserved: it compares two whole texts in a premise, a "Well formedness:" condition or a Story line.
The string literal `"="` is a different character.
Error ReservedSyntax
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
"=" is reserved: it compares two whole texts in a premise, a "Well formedness:" condition or a Story line.
The string literal `"="` is a different character.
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
   |                    ^^

While inspecting the Notation section
This text contains "or".
"or" is reserved: it separates the alternatives of a premise.
Error ReservedSyntax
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
Every line after the first is a premise or a side condition starting with "- ".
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
Every line after the first is a premise or a side condition starting with "- ".
Error UnexpectedLine
""", """
Characters: f

Signature: f(Set) holds

Notation: f(Set) holds where:
- f(Set) holds
f(Set) holds
"""); }
}
