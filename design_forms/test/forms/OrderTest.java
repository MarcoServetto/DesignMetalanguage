package forms;

import org.junit.jupiter.api.Test;

public final class OrderTest extends testUtils.FormsTestBase{
  @Test void aSignatureBetweenAnotherOneAndItsNotations(){ fail("""
In file: a.design

007| Notation: small(0) holds
   |           ^^^^^^^^^^^^^^

While inspecting the Notation section
This text does not have the form of its "Signature" "big(ℕ) holds" at "a.design" line 5.
It has the form of the "Signature" "small(ℕ) holds" at "a.design" line 3.
A "Notation:" defines the last "Signature:" before it.
Error NoForm
""", """
Characters: small, big

Signature: small(ℕ) holds

Signature: big(ℕ) holds

Notation: small(0) holds

Notation: small(ℕ + 1) holds where:
- ℕ + 1 < 3 holds

Notation: big(ℕ) holds where:
- not(small(ℕ) holds)
"""); }
}
