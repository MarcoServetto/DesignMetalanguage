package forms;

import org.junit.jupiter.api.Test;

public final class ClosestTest extends testUtils.FormsTestBase{
  @Test void argumentsInTheWrongOrder(){ fail("""
In file: a.design

016| Notation: merge((ℕ H1 H2),H) ≝ make(H1,ℕ,merge(H2,H))
   |           ~~~~~~~~~~~~~~~~~~~~~^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
This text does not have the form of its "Signature" "merge(H,H') ≝ H''" at "a.design" line 12.
After "merge((ℕ H1 H2),H) ≝" that form needs a text of form "H", but there is "make(H1,ℕ,merge(H2,H))".
The closest operation is the "Signature" "make(ℕ,H,H') ≝ H''" at "a.design" line 8.
After "make(" that form needs a text of form "ℕ", but there is "H1".
Error NoForm
""", """
Characters: leaf, make, merge

NonTerminals: H

Grammar:
H ::= leaf | (ℕ H H')

Signature: make(ℕ,H,H') ≝ H''

Notation: make(ℕ,H,H') ≝ (ℕ H H')

Signature: merge(H,H') ≝ H''

Notation: merge(H,leaf) ≝ H

Notation: merge((ℕ H1 H2),H) ≝ make(H1,ℕ,merge(H2,H))
"""); }
  @Test void aMissingArgumentInsideAnOperation(){ fail("""
In file: a.design

014| Notation: swap((ℕ H H')) ≝ make(ℕ,H')
   |           ~~~~~~~~~~~~~~~~~^^^^^^^^^^

While inspecting the Notation section
This text does not have the form of its "Signature" "swap(H) ≝ H'" at "a.design" line 12.
After "swap((ℕ H H')) ≝" that form needs a text of form "H", but there is "make(ℕ,H')".
The closest operation is the "Signature" "make(ℕ,H,H') ≝ H''" at "a.design" line 8.
After "make(ℕ,H'" that form needs ",", but there is ")".
Error NoForm
""", """
Characters: leaf, make, swap

NonTerminals: H

Grammar:
H ::= leaf | (ℕ H H')

Signature: make(ℕ,H,H') ≝ H''

Notation: make(ℕ,H,H') ≝ (ℕ H H')

Signature: swap(H) ≝ H'

Notation: swap((ℕ H H')) ≝ make(ℕ,H')
"""); }
  @Test void anOperationThatStartsWithAMetavariable(){ fail("""
In file: a.design

014| Notation: make(H) ≝ bad ++ H
   |           ~~~~~~~~~~^^^^^^^^

While inspecting the Notation section
This text does not have the form of its "Signature" "make(H) ≝ H'" at "a.design" line 12.
After "make(H) ≝" that form needs a text of form "H", but there is "bad ++ H".
The closest operation is the "Signature" "H ++ H' ≝ H''" at "a.design" line 8.
At the start that form needs a text of form "H", but there is "bad".
The alternatives of "H" are:
- leaf
- (ℕ H H')
Error NoForm
""", """
Characters: leaf, make, ++, bad

NonTerminals: H

Grammar:
H ::= leaf | (ℕ H H')

Signature: H ++ H' ≝ H''

Notation: H ++ H' ≝ H

Signature: make(H) ≝ H'

Notation: make(H) ≝ bad ++ H
"""); }
  @Test void theWrongPartIsAllTheTextOfTheOperation(){ fail("""
In file: a.design

014| Notation: make(H) ≝ bad(++ H)
   |           ~~~~~~~~~~^^^^^^^^^

While inspecting the Notation section
This text does not have the form of its "Signature" "make(H) ≝ H'" at "a.design" line 12.
After "make(H) ≝" that form needs a text of form "H", but there is "bad(++ H)".
The closest operation is the "Signature" "H ++ H' ≝ H''" at "a.design" line 8.
At the start that form needs a text of form "H", but there is "bad(++ H)".
The alternatives of "H" are:
- leaf
- (ℕ H H')
Error NoForm
""", """
Characters: leaf, make, ++, bad

NonTerminals: H

Grammar:
H ::= leaf | (ℕ H H')

Signature: H ++ H' ≝ H''

Notation: H ++ H' ≝ H

Signature: make(H) ≝ H'

Notation: make(H) ≝ bad(++ H)
"""); }
}
