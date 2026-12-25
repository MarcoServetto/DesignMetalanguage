package forms;

import org.junit.jupiter.api.Test;

public final class BordersTest extends testUtils.FormsTestBase{
  @Test void aMetavariableAcrossTwoPartsOfTheForm(){ ok("""
Characters: f, hex

NonTerminals: Byte, Pair

Grammar:
Pair ::= UnicodeC UnicodeC'
Byte ::= Pair

Signature: hex(UnicodeC Byte) holds

Signature: f(Byte) holds

Notation: f(Byte) holds where:
- hex(Byte UnicodeC) holds
"""); }
  @Test void twoTextsSharingOnlyLongerInstances(){ ok("""
Characters: f

NonTerminals: Byte, Pair

Grammar:
Pair ::= UnicodeC UnicodeC'
Byte ::= Pair

Signature: f(Byte) holds

Notation: f(Byte) holds where:
- "0" Byte = Byte' "0"
"""); }
  @Test void aSequenceOfReplacementsWithThreeElements(){ ok("""
Characters: f, g

Signature: g(ℤ) ≝ ℤ'

Signature: f([ℤ,ℤ',ℤ'']) holds

Notation: f([g(ℤ1) ,.., g(ℤn)]) holds
"""); }
  @Test void aResultThatIsNotASymbol(){ fail("""
In file: a.design

007| Notation: f(pair(3)) holds
   |           ~~^^^^^^^~~~~~~~

While inspecting the Notation section
This text does not have the form of its "Signature" "f(ℤ,ℤ') holds" at "a.design" line 5.
After "f(" that form needs a text of form "ℤ", but there is "pair(3)".
Error NoForm
""", """
Characters: f, pair

Signature: pair(ℤ) ≝ ℤ1 , ℤ2

Signature: f(ℤ,ℤ') holds

Notation: f(pair(3)) holds
"""); }
  @Test void anArgumentThatCanBeEmpty(){ fail("""
In file: a.design

012| Notation: run(λ a.a) holds
   |           ~~~~^^^^^~~~~~~~

While inspecting the Notation section
This text does not have the form of its "Signature" "run(es) holds" at "a.design" line 10.
After "run(" that form needs a text of form "es", but there is "λ a.a".
The alternatives of "es" are:
- e1 .. en
Error NoForm
""", """
Characters: λ, ., run

NonTerminals: x, e, es

Grammar:
a, b in x
e ::= x | λ x.e. | e(es)
es ::= e1 .. en

Signature: run(es) holds

Notation: run(λ a.a) holds
"""); }
  @Test void anAmbiguousFact(){ fail("""
In file: a.design

005| Story:
006| A fact f(1 + ℤ * 2) holds
   |        ^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This text has the form of the "Signature" "f(ℤ) holds" at "a.design" line 3 in 2 different ways:
- replacing "1 + ℤ"
- replacing "ℤ * 2"
Write the replacement explicitly: use a new metavariable in this text, and define it with a line containing "≡".
Error AmbiguousReplacement
""", """
Characters: f

Signature: f(ℤ) holds

Story:
A fact f(1 + ℤ * 2) holds
B require f(ℤ) holds
"""); }
}
