package examples;

import org.junit.jupiter.api.Test;

public final class HuntedTest extends testUtils.ExamplesTestBase{
  @Test void aChainOfNegationsThatEnds(){ ok("""
In file: a.design

005| Notation: b(ℕ) holds where:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
No example of this "Notation" was found.
Warning NoExample

In file: a.design

011| Notation: c(ℕ + 1) holds where:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
No example of this "Notation" was found.
Warning NoExample

In file: a.design

016| Notation: e(ℕ + 1) holds where:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
No example of this "Notation" was found.
Warning NoExample
""", """
Characters: b, c, e

Signature: b(ℕ) holds

Notation: b(ℕ) holds where:
- not(b(ℕ) holds)
- c(ℕ) holds

Signature: c(ℕ) holds

Notation: c(ℕ + 1) holds where:
- not(e(ℕ + 1) holds)

Signature: e(ℕ) holds

Notation: e(ℕ + 1) holds where:
- not(b(ℕ) holds)
"""); }
  @Test void noParadoxWhenANegationIsNotDecided(){ ok("""
In file: a.design

005| Notation: p(ℕ) holds where:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
No example of this "Notation" was found.
Warning NoExample

In file: a.design

011| Notation: q holds where:
   | ^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
No example of this "Notation" was found.
Warning NoExample
""", """
Characters: p, q

Signature: p(ℕ) holds

Notation: p(ℕ) holds where:
- not(p(ℕ) holds)
- not(q holds)

Signature: q holds

Notation: q holds where:
- ℕ * ℕ' ≡ 35
- ℕ > 1 holds
- ℕ' > 1 holds
"""); }
  @Test void noParadoxWhenNothingIsKnownAboutANegation(){ ok("""

""", """
Characters: p, open

Signature: open(ℕ) holds

Signature: p(ℕ) holds

Notation: p(ℕ) holds where:
- not(p(ℕ) holds)
- not(open(ℕ) holds)
"""); }
  @Test void aSequenceThatFillsTwoHoles(){ ok("""
a.design line 13: not decided.
  The search could not decide the result of "head(a b)", of "a.design" line 9.
""", """
Characters: head

NonTerminals: X, Xs

Grammar:
a, b in X
Xs ::= X1 .. Xn

Signature: head(X Xs) ≝ X'

Notation: head(X1 .. Xn) ≝ X1

Story:
A require head(a b) ≡ a
"""); }
  @Test void aWildcardThatFillsTwoHoles(){ ok("""
a.design line 13: not decided.
""", """
Characters: p

NonTerminals: X, Xs

Grammar:
a, b in X
Xs ::= X1 .. Xn

Signature: p(X Xs) holds

Notation: p(a b) holds

Story:
A require not(p(_Xs) holds)
"""); }
  @Test void aMetavariableThatIsAllTheTextOfTheSignature(){ ok("""
a.design line 12: not decided.
  The search could not decide if "p(a + b) holds", of "a.design" line 8.
""", """
Characters: p, a, b

NonTerminals: E

Grammar:
E ::= a | b | E + E'

Signature: p(E + E') holds

Notation: p(E) holds

Story:
A require p(a + b) holds
"""); }
  @Test void twoResultsOfAThirdTextAreEqual(){ fail("""
In file: common preface

288| Story: //the same input never has different results
   | ... 2 lines ...
291| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- "same(plus(999,1000),2) ≝ plus(999,1000)", of "a.design" line 12
- "same(plus(999,1000),2) ≝ plus(1000,999)", of "a.design" line 10
"interchangeable(plus(999,1000),plus(1000,999)) holds" does not hold.
Error BrokenStory
""", """
Characters: same, plus

NonTerminals: E

Grammar:
E ::= ℕ | plus(E,E')

Signature: same(E,ℕ) ≝ E'

Notation: same(plus(E,E'),ℕ) ≝ plus(E',E)

Notation: same(E,ℕ) ≝ E

Story:
A require plus(1,ℕ + 1000) ≡ plus(ℕ + 1000,1)
"""); }
  @Test void theTextWhoseResultIsKnown(){ ok("""
a.design line 22: holds.
""", """
Characters: f, r, q, a, b

NonTerminals: E

Grammar:
E ::= a | b | f(E)

Signature: f(E) ≝ E'

Notation: f(a) ≝ b

Signature: r(E) holds

Notation: r(f(a)) holds

Signature: q(E,ℕ) holds

Notation: q(E,ℕ) holds where:
- E ≡ E'
- r(E') holds

Story:
A require q(b,ℕ + 1000) holds
"""); }
  @Test void anEqualityWithNoCharacters(){ ok("""
a.design line 12: holds.
""", """
Characters: foo, bar

NonTerminals: E

Grammar:
E ::= foo | bar

Signature: E ≝ E'

Notation: foo ≝ bar

Story:
A require foo ≡ bar
"""); }
  @Test void aSetInAnotherOrder(){ ok("""
a.design line 12: holds.
""", """
Characters: ss

NonTerminals: X

Grammar:
a, b in X

Signature: ss(X) ≝ Set

Notation: ss(X) ≝ {a,b}

Story:
A require ss(X) ≡ {b,a}
"""); }
  @Test void theNumberWithSomeCharacters(){ ok("""
a.design line 8: holds.

In file: a.design

005| Notation: p(ℕ) holds where:
006| - [TypedStr].ℤ ≡ ℕ
   |    ^^^^^^^^

While inspecting the Notation section
"TypedStr" occurs only here, so any "TypedStr" is accepted.
If this is on purpose, write "_TypedStr".
Warning AnyText
""", """
Characters: p

Signature: p(ℕ) holds

Notation: p(ℕ) holds where:
- [TypedStr].ℤ ≡ ℕ

Story:
A require p(ℕ) holds
"""); }
  @Test void theCharacterQuestionMark(){ ok("""
a.design line 14: holds.
""", """
Characters: flip, ?, !

NonTerminals: Op

Grammar:
Op ::= ? | !

Signature: flip(Op) ≝ Op'

Notation: flip(?) ≝ !

Notation: flip(!) ≝ ?

Story:
A require not(flip(Op) ≡ Op)
"""); }
  @Test void twoSignaturesWithOtherIndexes(){ ok("""
a.design line 16: holds.
""", """
Characters: f

NonTerminals: X

Grammar:
a, b in X

Signature: f(X0 .. Xn) holds

Notation: f(a a) holds

Signature: f(X1 .. Xn) holds

Notation: f() holds

Story:
A require f() holds
"""); }
  @Test void theEmptyTextIsNotEqualToAnyText(){ ok("""
a.design line 17: holds.
""", """
Characters: tail, isEmpty

NonTerminals: X, Xs

Grammar:
a, b in X
Xs ::= X1 .. Xn

Signature: tail(Xs) ≝ Xs'

Notation: tail(X Xs) ≝ Xs

Signature: isEmpty(Xs) holds

Notation: isEmpty() holds

Story:
A fact tail(Xs) ≡ Xs'
B require not(isEmpty(Xs') holds)
"""); }
  @Test void anAfterDoesNotDecideIfADefineApplies(){ ok("""
a.design line 8: holds.

In file: a.design

003| Define $foo(ℕ):
   | ^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "$foo(5)" does.
Warning Gap
""", """
Characters: $foo

Define $foo(ℕ):
A fact ℕ < 5 holds
B action $none
C after ℕ < 3 holds

Story:
A require $foo(4)
"""); }
  @Test void onlyASymbolIsCollected(){ ok("""
a.design line 12: holds.
""", """
Characters: edges

NonTerminals: X

Grammar:
a, b in X

Signature: X, X' ∈ edges holds

Notation: a, b ∈ edges holds

Story:
A require @edges ≡ {}
"""); }
  @Test void allTheNamedCharactersAreTried(){ fail("""
In file: a.design

014| Story:
015| A fact isWarm(Color) holds
016| B require Color = red
   | ^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- Color = yellow
Every "fact" holds, but "Color = red" does not.
Error BrokenStory
""", """
Characters: isWarm

NonTerminals: Color

Grammar:
blue, green, red, white, yellow in Color

Signature: isWarm(Color) holds

Notation: isWarm(red) holds

Notation: isWarm(yellow) holds

Story:
A fact isWarm(Color) holds
B require Color = red
"""); }
  @Test void aDifferenceWithAWildcardIsAlmostAlwaysTrue(){ fail("""
In file: a.design

013| Story:
014| A require not(isBase((T → T')) holds)
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- T = Int
- T' = Int
"not(isBase((T → T')) holds)" does not hold.
Error BrokenStory
""", """
Characters: Int, isBase

NonTerminals: T

Grammar:
T ::= Int | (T → T')

Signature: isBase(T) holds

Notation: isBase(T) holds where:
- T ≠ (_T → _T)

Story:
A require not(isBase((T → T')) holds)
"""); }
  @Test void notTheSameTextWithWildcards(){ ok("""
a.design line 18: holds.
a.design line 22: holds.
a.design line 26: not decided.
  The search could not decide if "isPair(Int) holds", of "a.design" line 13.
""", """
Characters: Int, isBase, isPair

NonTerminals: T

Grammar:
T ::= Int | (T → T')

Signature: isBase(T) holds

Notation: isBase(T) holds where:
- not(T = (_T → _T))

Signature: isPair(T) holds

Notation: isPair(T) holds where:
- not((_T → Int) = (Int → _T))

Story:
A fact isBase(T) holds
B require T = Int

Story:
A require isBase(Int) holds
A require not(isBase((T → T')) holds)

Story:
A require isPair(T) holds
"""); }
  @Test void twoResultsFoundOnlyByTheSamples(){ fail("""
In file: a.design

011| Story:
012| A require not(b ≡ c)
   | ^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold.
"not(b ≡ c)" does not hold.
Error BrokenStory
""", """
Characters: b, c, f

Signature: f(ℕ) ≝ Symbol

Notation: f(ℕ) ≝ b where:
- 100 + 1 ≡ ℕ

Notation: f(ℕ) ≝ c where:
- 100 + 1 ≡ ℕ

Story:
A require not(b ≡ c)
"""); }
  @Test void twoResultsFoundOnlyByTheSamplesAreEqual(){ fail("""
In file: common preface

288| Story: //the same input never has different results
   | ... 2 lines ...
291| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- "f(101) ≝ c", of "a.design" line 8
- "f(101) ≝ b", of "a.design" line 5
"interchangeable(c,b) holds" does not hold.
Error BrokenStory
""", """
Characters: b, c, f

Signature: f(ℕ) ≝ Symbol

Notation: f(ℕ) ≝ b where:
- 100 + 1 ≡ ℕ

Notation: f(ℕ) ≝ c where:
- 100 + 1 ≡ ℕ

Story:
A require b ≡ c
"""); }
  @Test void aSetOfTextsThatContainTheSignOfTheMembers(){ ok("""
a.design line 12: holds.
""", """
Characters: a, b, s

NonTerminals: X

Grammar:
X ::= a | b

Signature: X ∈ X' ∈ s holds

Notation: a ∈ b ∈ s holds

Story:
A require @s ≡ {a ∈ b}
"""); }
  @Test void semicolonsAreNotASet(){ fail("""
In file: a.design

003| Story:
004| A require {a;b} ≡ {b;a}
   |           ^^^^^^^^^^^^^

While inspecting the Story section
This equality never holds.
No text can be both "{a;b}" and "{b;a}", and no "Signature:" containing "≝" can make them equal.
Error NeverEqual
""", """
Characters: a, b

Story:
A require {a;b} ≡ {b;a}
"""); }
  @Test void aResultWithSemicolonsIsNotASet(){ fail("""
In file: a.design

007| Story:
008| A require f(a) ≡ {b;a}
   | ^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold.
"f(a) ≡ {b; a}" does not hold.
"f(a)" is equal to "{a; b}".
Error BrokenStory
""", """
Characters: a, b, f

Signature: f(Symbol) ≝ Symbol'

Notation: f(a) ≝ {a;b}

Story:
A require f(a) ≡ {b;a}
"""); }
  @Test void anIndexThatCancelsOut(){ ok("""
a.design line 12: holds.
""", """
Characters: a, b, c, d, f

NonTerminals: X

Grammar:
X ::= a | b | c | d

Signature: f(Symbols) holds

Notation: f(X1 .. X(n-n+8)) holds

Story:
A require f(a b c d a b c c) holds
"""); }
  @Test void aDivisionThatIsTooBig(){ ok("""
a.design line 3: not decided.
""", """
Characters: a

Story:
A require -9223372036854775808 / -1 ≡ 9223372036854775808
"""); }
}
