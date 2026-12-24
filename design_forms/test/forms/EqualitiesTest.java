package forms;

import org.junit.jupiter.api.Test;

public final class EqualitiesTest extends testUtils.FormsTestBase{
  @Test void equalityDefinedByNobody(){ fail("""
In file: a.design

012| Notation: f(L) holds where:
013| - size(L,1) ≡ 3
   |   ^^^^^^^^^^^^^

While inspecting the Notation section
This equality never holds.
No text can be both "size(L,1)" and "3", and no "Signature:" containing "≝" can make them equal.
The closest is the "Signature" "size(L) ≝ ℤ" at "a.design" line 8.
After "size(L" that form needs ")", but there is ",".
Error NeverEqual

In file: a.design

012| Notation: f(L) holds where:
   | ... 2 lines ...
015| - f(L) ≡ 3
   |   ^^^^^^^^

While inspecting the Notation section
This equality never holds.
No text can be both "f(L)" and "3", and no "Signature:" containing "≝" can make them equal.
Error NeverEqual
""", """
Characters: f,size

NonTerminals: L

Grammar:
L ::= [ℤ1 .. ℤn]

Signature: size(L) ≝ ℤ

Signature: f(L) holds

Notation: f(L) holds where:
- size(L,1) ≡ 3
- size(L) ≡ 3
- f(L) ≡ 3
- 3 ≡ size(L)
- L ≡ [1 2]
"""); }
  @Test void comparisonOfDifferentKinds(){ fail("""
In file: a.design

005| Notation: f(ℤ,Str) holds where:
006| - ℤ = Str
   |   ^^^^^^^

While inspecting the Notation section
This condition is always false.
No text can be both "ℤ" and "Str".
Error NeverEqual

In file: a.design

005| Notation: f(ℤ,Str) holds where:
006| - ℤ = Str
007| - ℤ ≠ Str
   |   ^^^^^^^

While inspecting the Notation section
This condition is always true.
No text can be both "ℤ" and "Str".
Error NeverEqual

In file: a.design

005| Notation: f(ℤ,Str) holds where:
   | ... 3 lines ...
009| - a ≠ b
   |   ^^^^^

While inspecting the Notation section
This condition is always true.
No text can be both "a" and "b".
Error NeverEqual

In file: a.design

005| Notation: f(ℤ,Str) holds where:
   | ... 4 lines ...
010| - ℤ = "3"
   |   ^^^^^^^

While inspecting the Notation section
This condition is always false.
No text can be both "ℤ" and `"3"`.
Error NeverEqual
""", """
Characters: f,a,b

Signature: f(ℤ,Str) holds

Notation: f(ℤ,Str) holds where:
- ℤ = Str
- ℤ ≠ Str
- ℤ = 3
- a ≠ b
- ℤ = "3"
"""); }
  @Test void equalityOfSets(){ fail("""
In file: a.design

005| Notation: f(Set) holds where:
   | ... 4 lines ...
010| - forall Symbol ∈ 5, Symbol ≠ 1
   |                   ^

While inspecting the Notation section
This text can not be a "Set".
A "forall" lists the elements of a set, as in "forall X ∈ {X1 ,.., Xn}, condition".
Error NoForm
""", """
Characters: f

Signature: f(Set) holds

Notation: f(Set) holds where:
- Set ≡ {1,2}
- Set ∖ {1} ≡ {2}
- {} ≡ {1}
- forall Symbol ∈ Set, Symbol ≠ 1
- forall Symbol ∈ 5, Symbol ≠ 1
"""); }
  @Test void comparisonOfAListWithOneElement(){ fail("""
In file: a.design

010| Notation: f(L) holds where:
   | ... 3 lines ...
014| - [ℤ1 ,.., ℤn] = 1
   |   ^^^^^^^^^^^^^^^^

While inspecting the Notation section
This condition is always false.
No text can be both "[ℤ1 ,.., ℤn]" and "1".
Error NeverEqual
""", """
Characters: f

NonTerminals: L

Grammar:
L ::= [ℤ1 ,.., ℤn]

Signature: f(L) holds

Notation: f(L) holds where:
- L = [ℤ]
- L ≠ []
- [ℤ1 ,.., ℤn] = [1,2,3]
- [ℤ1 ,.., ℤn] = 1
"""); }
  @Test void notTheSameAsATextThatItCanNeverBe(){ fail("""
In file: a.design

010| Notation: isBase(T) holds where:
011| - not(T = 3)
   |       ^^^^^

While inspecting the Notation section
This condition is always true.
No text can be both "T" and "3".
Error NeverEqual

In file: a.design

010| Notation: isBase(T) holds where:
   | ... 2 lines ...
013| - not(T ≠ 3)
   |       ^^^^^

While inspecting the Notation section
This condition is always false.
No text can be both "T" and "3".
Error NeverEqual
""", """
Characters: Int, isBase

NonTerminals: T

Grammar:
T ::= Int | (T → T')

Signature: isBase(T) holds

Notation: isBase(T) holds where:
- not(T = 3)
- not((T → T') = (_T → _T))
- not(T ≠ 3)
"""); }
}
