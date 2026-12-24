package forms;

import org.junit.jupiter.api.Test;

public final class ReplacementsTest extends testUtils.FormsTestBase{
  @Test void replacementOfAPart(){ ok("""
Characters: twice

Signature: twice(ℤ) ≝ ℤ'

Notation: twice(ℤ) ≝ ℤ + ℤ
"""); }
  @Test void replacementInsideTheLeftSide(){ fail("""
In file: a.design

007| Notation: fact(ℤ + 1) ≝ ℤ + 1 * fact(ℤ)
   |           ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
This text has the form of the "Signature" "fact(ℤ) ≝ ℤ'" at "a.design" line 3 in 2 different ways:
- replacing "1 * fact(ℤ)"
- replacing "ℤ + 1" after "fact(ℤ + 1) ≝"
Write the replacement explicitly: use a new metavariable in this text, and define it with a premise containing "≡".
Error AmbiguousReplacement
""", """
Characters: fact

Signature: fact(ℤ) ≝ ℤ'

Notation: fact(0) ≝ 1

Notation: fact(ℤ + 1) ≝ ℤ + 1 * fact(ℤ)
"""); }
  @Test void replacementWithExplicitPremises(){ ok("""
Characters: fact

Signature: fact(ℤ) ≝ ℤ'

Notation: fact(0) ≝ 1

Notation: fact(ℤ') ≝ ℤ' * ℤ'' where:
- ℤ + 1 ≡ ℤ'
- fact(ℤ) ≡ ℤ''
"""); }
  @Test void noReplacementNeeded(){ ok("""
Characters: size

NonTerminals: L

Grammar:
L ::= [ℤ1 .. ℤn]

Signature: size(L) ≝ ℤ

Notation: size([]) ≝ 0

Notation: size([ℤ ℤ1 .. ℤn]) ≝ size([ℤ1 .. ℤn]) + 1
"""); }
  @Test void noreplacement(){ fail("""
In file: a.design

005| Notation noReplacement: twice(ℤ) ≝ ℤ + ℤ
   |                         ~~~~~~~~~~~~~^~~

While inspecting the Notation noReplacement section
This text does not have the form of its "Signature" "twice(ℤ) ≝ ℤ'" at "a.design" line 3.
After "twice(ℤ) ≝ ℤ" the text should end, but there is "+".
Error NoForm
""", """
Characters: twice

Signature: twice(ℤ) ≝ ℤ'

Notation noReplacement: twice(ℤ) ≝ ℤ + ℤ
"""); }
  @Test void replacementOfASequenceOfElements(){ ok("""
Characters: double,doubles

NonTerminals: L

Grammar:
L ::= [ℤ1 .. ℤn]

Signature: double(ℤ) ≝ ℤ'

Notation: double(ℤ) ≝ ℤ + ℤ

Signature: doubles(L) ≝ L'

Notation: doubles([ℤ1 .. ℤn]) ≝ [double(ℤ1) .. double(ℤn)]
"""); }
  @Test void twoWaysInAPremise(){ fail("""
In file: a.design

005| Notation: f(ℤ) holds where:
006| - f(1 + 2 * 3) holds
   |   ^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
This text has the form of the "Signature" "f(ℤ) holds" at "a.design" line 3 in 2 different ways:
- replacing "1 + 2"
- replacing "2 * 3"
Write the replacement explicitly: use a new metavariable in this text, and define it with a premise containing "≡".
Error AmbiguousReplacement
""", """
Characters: f

Signature: f(ℤ) holds

Notation: f(ℤ) holds where:
- f(1 + 2 * 3) holds
"""); }
  @Test void sumOfThreeNumbers(){ fail("""
In file: a.design

005| Notation: f(ℤ) holds where:
006| - f(ℤ + 1 - 2) holds
   |   ^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
This text has the form of the "Signature" "f(ℤ) holds" at "a.design" line 3 in 2 different ways:
- replacing "1 - 2"
- replacing "ℤ + 1"
Write the replacement explicitly: use a new metavariable in this text, and define it with a premise containing "≡".
Error AmbiguousReplacement
""", """
Characters: f

Signature: f(ℤ) holds

Notation: f(ℤ) holds where:
- f(ℤ + 1 - 2) holds
"""); }
  @Test void aReplacementNextToATextWithCommas(){ ok("""
Characters: select, from, eval, only

NonTerminals: Col, Cols, Query

Grammar:
Cols ::= Col1 ,.., Coln
Query ::= Col | (select Cols from Query)

Signature: only([ℕ]) ≝ [ℕ']

Signature: eval(Query) ≝ [ℕ]

Notation: eval((select Cols from Query)) ≝ only(only(eval(Query)))
"""); }
}
