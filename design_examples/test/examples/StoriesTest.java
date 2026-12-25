package examples;

import org.junit.jupiter.api.Test;

public final class StoriesTest extends testUtils.ExamplesTestBase{
  @Test void aWrongFunction(){ fail("""
In file: a.design

010| Story: //wrong for the other numbers
011| A fact double(ℤ) ≡ ℤ'
012| B require ℤ' > ℤ holds
   | ^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- ℤ = 0
- ℤ' = 0
Every "fact" holds, but "ℤ' > ℤ holds" does not.
Error BrokenStory
""", """
Characters: double

Signature: double(ℤ) ≝ ℤ'

Notation: double(ℤ) ≝ ℤ * 2

Story:
A require double(ℤ) ≡ ℤ + ℤ

Story: //wrong for the other numbers
A fact double(ℤ) ≡ ℤ'
B require ℤ' > ℤ holds
"""); }
  @Test void aWrongConstant(){ fail("""
In file: a.design

007| Story:
008| A require inc(1) ≡ 2
   | ^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold.
"inc(1) ≡ 2" does not hold.
"inc(1)" is equal to "3".
Error BrokenStory
""", """
Characters: inc

Signature: inc(ℤ) ≝ ℤ'

Notation: inc(ℤ) ≝ ℤ + 2

Story:
A require inc(1) ≡ 2
"""); }
  @Test void aMissingCase(){ fail("""
In file: a.design

049| Story: //progress
   | ... 2 lines ...
052| B require canStep(e) holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- T = Bool
- e = isZero((if isZero(10) then -1 else -1))
Every "fact" holds, but "canStep(e) holds" does not.
Error BrokenStory
""", """
Characters: ⊢, :, Bool, Num, if, then, else, true, false, isZero, ~>, canStep, isValue

NonTerminals: e, T

Grammar:
e ::= ℤ | true | false | isZero(e) | (if e then e' else e'')
T ::= Num | Bool

Signature: ⊢ e : T holds

Notation: ⊢ ℤ : Num holds

Notation: ⊢ true : Bool holds

Notation: ⊢ false : Bool holds

Notation: ⊢ isZero(e) : Bool holds where:
- ⊢ e : Num holds

Notation: ⊢ (if e then e' else e'') : T holds where:
- ⊢ e : Bool holds
- ⊢ e' : T holds
- ⊢ e'' : T holds

Signature: isValue(e) holds

Notation: isValue(e) holds where:
- e = ℤ or e = true or e = false

Signature: e ~> e' holds

Notation: (if true then e' else e'') ~> e' holds

Notation: (if false then e' else e'') ~> e'' holds

Notation: (if e then e' else e'') ~> (if e1 then e' else e'') holds where:
- e ~> e1 holds

Notation: isZero(0) ~> true holds

Notation: isZero(ℤ) ~> false holds where:
- ℤ ≠ 0

Signature: canStep(e) holds

Notation: canStep(e) holds where:
- e ~> _e holds

Story: //progress
A fact ⊢ e : T holds
A fact not(isValue(e) holds)
B require canStep(e) holds
"""); }
  @Test void aWrongTypingRule(){ fail("""
In file: a.design

027| Story: //preservation
   | ... 2 lines ...
030| B require ⊢ e' : T holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- T = Bool
- e = (if false then false else 10)
- e' = 10
Every "fact" holds, but "⊢ e' : T holds" does not.
Error BrokenStory
""", """
Characters: ⊢, :, Bool, Num, if, then, else, true, false, ~>

NonTerminals: e, T

Grammar:
e ::= ℤ | true | false | (if e then e' else e'')
T ::= Num | Bool

Signature: ⊢ e : T holds

Notation: ⊢ ℤ : Num holds

Notation: ⊢ true : Bool holds

Notation: ⊢ false : Bool holds

Notation: ⊢ (if e then e' else e'') : T holds where:
- ⊢ e : Bool holds
- ⊢ e' : T holds

Signature: e ~> e' holds

Notation: (if true then e' else e'') ~> e' holds

Notation: (if false then e' else e'') ~> e'' holds

Story: //preservation
A fact ⊢ e : T holds
A fact e ~> e' holds
B require ⊢ e' : T holds
"""); }
  @Test void anUnnamedCharacter(){ fail("""
In file: a.design

012| Story:
013| A require Person owns Pet holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- Person = Person1
- Pet = Pet4
"Person owns Pet holds" does not hold.
"Person1", "Pet4" are characters with no name in the design: any other one of the same nonterminal gives the same result.
Error BrokenStory
""", """
Characters: owns, by

NonTerminals: Pet, Person

Grammar:
kim in Person

Signature: Person owns Pet holds

Notation: kim owns Pet holds

Story:
A require Person owns Pet holds
"""); }
  @Test void aNotThatHolds(){ fail("""
In file: a.design

008| Story:
009| A fact small(ℕ) holds
010| B require not(small(ℕ + 1) holds)
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- ℕ = 1
Every "fact" holds, but "not(small(ℕ + 1) holds)" does not.
"1 + 1" is equal to "2".
Error BrokenStory
""", """
Characters: small

Signature: small(ℕ) holds

Notation: small(ℕ) holds where:
- ℕ < 3 holds

Story:
A fact small(ℕ) holds
B require not(small(ℕ + 1) holds)
"""); }
  @Test void aSequenceWithRepeatedElements(){ fail("""
In file: a.design

017| Story: //only if the item is there once
018| A fact [List] without Item ≡ [List']
019| B require not(Item isIn List' holds)
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- Item = cup
- List = cup cup
- List' = cup
Every "fact" holds, but "not(Item isIn List' holds)" does not.
Error BrokenStory
""", """
Characters: isIn, without

NonTerminals: Item, List

Grammar:
pen, cup in Item
List ::= Item1 .. Itemn

Signature: Item isIn List holds

Notation: Item isIn _List Item _List holds

Signature: [List] without Item ≝ [List']

Notation: [List Item List'] without Item ≝ [List List']

Story: //only if the item is there once
A fact [List] without Item ≡ [List']
B require not(Item isIn List' holds)
"""); }
  @Test void anExplicitStory(){ fail("""
In file: a.design

007| Story:
   | ... 2 lines ...
010| C after ℕ' > 1 holds
   | ^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- ℕ = 0
- ℕ' = 1
Every "fact" holds, but "ℕ' > 1 holds" does not.
Error BrokenStory
""", """
Characters: next

Signature: next(ℕ) ≝ ℕ'

Notation: next(ℕ) ≝ ℕ + 1

Story:
A fact next(ℕ) ≡ ℕ'
B action $none
C after ℕ' > 1 holds
"""); }
  @Test void twoWrongStories(){ fail("""
In file: a.design

007| Story:
008| A require next(ℕ) ≡ ℕ
   | ^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- ℕ = 10
"next(ℕ) ≡ ℕ" does not hold.
"next(10)" is equal to "11".
Error BrokenStory

In file: a.design

010| Story:
011| A require next(0) ≡ 1
012| A require next(1) ≡ 1
   | ^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold.
"next(1) ≡ 1" does not hold.
"next(1)" is equal to "2".
Error BrokenStory
""", """
Characters: next

Signature: next(ℕ) ≝ ℕ'

Notation: next(ℕ) ≝ ℕ + 1

Story:
A require next(ℕ) ≡ ℕ

Story:
A require next(0) ≡ 1
A require next(1) ≡ 1
"""); }
  @Test void anIndexWithAnApostrophe(){ ok("""
a.design line 13: holds.
""", """
Characters: removeLast, of

NonTerminals: Item, Items

Grammar:
pen, cup in Item
Items ::= Item0 .. Itemn

Signature: removeLast ℕ of [Items] ≝ [Items']

Notation: removeLast ℕ of [Item0 .. Item(k'+ℕ)] ≝ [Item0 .. Item(k'+0)]

Story:
A require removeLast 1 of [pen cup] ≡ [pen]
"""); }
  @Test void aWrongSum(){ fail("""
In file: a.design

013| Story:
014| A require size([a b]) ≡ 1 + 2
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold.
"size([a b]) ≡ 1 + 2" does not hold.
"size([a b])" is equal to "2".
"1 + 2" is equal to "3".
Error BrokenStory
""", """
Characters: size

NonTerminals: X, Xs

Grammar:
a, b in X
Xs ::= X1 .. Xn

Signature: size([Xs]) ≝ ℕ

Notation: size([X1 .. Xn]) ≝ n

Story:
A require size([a b]) ≡ 1 + 2
"""); }
}
