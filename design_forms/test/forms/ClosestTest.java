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
}
