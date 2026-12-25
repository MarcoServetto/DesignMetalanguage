package examples;

import org.junit.jupiter.api.Test;

public final class MeaningTest extends testUtils.ExamplesTestBase{
  @Test void anOrWithNoAlternatives(){ ok("""
a.design line 14: holds.
""", """
Characters: any

NonTerminals: X, List

Grammar:
a, b in X
List ::= X1 .. Xn

Signature: any[List] holds

Notation: any[X1 .. Xn] holds where:
- X1 = a or..or Xn = a

Story:
A fact any[List] holds
B require [List] ≠ []
"""); }
  @Test void twoTextsThatNeedEachOther(){ ok("""
a.design line 17: holds.
""", """
Characters: hh, pp

NonTerminals: X

Signature: hh(X) holds

Notation: hh(X) holds where:
- pp(X) holds

Notation: hh(X) holds

Signature: pp(X) holds

Notation: pp(X) holds where:
- hh(X) holds

Story:
A require hh(X) holds
A require pp(X) holds
"""); }
  @Test void twoTextsThatNeedEachOtherAndAHardOne(){ ok("""
a.design line 18: not decided.
  The search could not decide if "hh(X1) holds", of "a.design" line 5.

In file: a.design

010| Notation: hh(X) holds where:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
No example of this "Notation" was found.
Warning NoExample

In file: a.design

010| Notation: hh(X) holds where:
011| - ℕ * 2 ≡ 402
   |   ^

While inspecting the Notation section
"ℕ" occurs only here, so any "ℕ" is accepted.
If this is on purpose, write "_ℕ".
Warning AnyText
""", """
Characters: hh, pp

NonTerminals: X

Signature: hh(X) holds

Notation: hh(X) holds where:
- pp(X) holds

Notation: hh(X) holds where:
- ℕ * 2 ≡ 402

Signature: pp(X) holds

Notation: pp(X) holds where:
- hh(X) holds

Story:
A require hh(X) holds
A require pp(X) holds
"""); }
  @Test void aNegationWithAHiddenAnswer(){ ok("""
a.design line 21: not decided.

In file: a.design

007| Notation: p(X) holds where:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
No example of this "Notation" was found.
Warning NoExample

In file: a.design

012| Notation: q(X) holds where:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
No example of this "Notation" was found.
Warning NoExample

In file: a.design

018| Notation: s(X) holds where:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
No example of this "Notation" was found.
Warning NoExample
""", """
Characters: p, q, s

NonTerminals: X

Signature: p(X) holds

Notation: p(X) holds where:
- not(q(X) holds)

Signature: q(X) holds

Notation: q(X) holds where:
- p(X) holds
- s(X) holds

Signature: s(X) holds

Notation: s(X) holds where:
- 1 < 0 holds

Story:
A require p(X) holds
"""); }
  @Test void aNegationThatIsNeverNeeded(){ ok("""
In file: a.design

014| Notation: p(X) holds where:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
No example of this "Notation" was found.
Warning NoExample
""", """
Characters: p, f

NonTerminals: X

Grammar:
a, b in X

Signature: f(X) ≝ X'

Notation: f(X) ≝ a

Signature: p(X) holds

Notation: p(X) holds where:
- not(p(X) holds)
- f(X) ≡ b
"""); }
  @Test void aWellFormednessThatUsesItsOwnNonterminal(){ ok("""
In file: a.design

007| Notation: X1 .. Xn where:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
No example of this "Notation" was found.
Warning NoExample
""", """
Characters: dup

NonTerminals: X, U

Signature U: Symbol

Notation: X1 .. Xn where:
- not(dup(X1 .. Xn) holds)

Signature: dup(Symbol) holds

Notation: dup(_U X _U X _U) holds
"""); }
  @Test void theResultOfAResult(){ fail("""
In file: common preface

293| Story: //equivalent results must be interchangeable
   | ... 3 lines ...
297| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- "f(a) ≝ g(b)", of "a.design" line 10
- "g(b) ≝ c", of "a.design" line 14
- "g(b) ≡ c"
"interchangeable(g(b),c) holds" does not hold.
Error BrokenStory
""", """
Characters: f, g, a, b, c

NonTerminals: E

Grammar:
E ::= a | b | c | f(E) | g(E)

Signature: f(E) ≝ E'

Notation: f(a) ≝ g(b)

Signature: g(E) ≝ E'

Notation: g(b) ≝ c

Story:
A require f(a) ≡ c
"""); }
  @Test void twoResultsAreEqual(){ fail("""
In file: common preface

288| Story: //the same input never has different results
   | ... 2 lines ...
291| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- "f(a) ≝ b", of "a.design" line 10
- "f(a) ≝ c", of "a.design" line 12
"interchangeable(b,c) holds" does not hold.
Error BrokenStory
""", """
Characters: f, a, b, c

NonTerminals: E

Grammar:
E ::= a | b | c

Signature: f(E) ≝ E'

Notation: f(a) ≝ b

Notation: f(a) ≝ c

Story:
A require b ≡ c
"""); }
  @Test void aUnionInAnotherOrder(){ ok("""
a.design line 17: holds.
""", """
Characters: ∪, both

NonTerminals: X

Grammar:
a, b in X

Signature: Set ∪ Set' ≝ Set''

Notation: Set ∪ Set' ≝ @both(Set,Set')

Signature: X ∈ both(Set,Set') holds

Notation: X ∈ both(Set,Set') holds where:
- X ∈ Set holds or X ∈ Set' holds

Story:
A require {b} ∪ {a} ≡ {b,a}
"""); }
  @Test void aSetInAnotherOrder(){ ok("""
a.design line 19: holds.

In file: a.design

016| Notation: bar holds where:
017| - @ss ≡ {b,X}
   |            ^

While inspecting the Notation section
"X" occurs only here, so any "X" is accepted.
If this is on purpose, write "_X".
Warning AnyText
""", """
Characters: ss, bar

NonTerminals: X

Grammar:
a, b in X

Signature: X ∈ ss holds

Notation: a ∈ ss holds

Notation: b ∈ ss holds

Signature: bar holds

Notation: bar holds where:
- @ss ≡ {b,X}

Story:
A require bar holds
"""); }
  @Test void membersOfManyCharacters(){ ok("""
a.design line 12: holds.
""", """
Characters: edges

NonTerminals: X

Grammar:
a, b in X

Signature: (X,X') ∈ edges holds

Notation: (a,b) ∈ edges holds

Story:
A require @edges ≡ {(a,b)}
"""); }
  @Test void membersWithTwoMetavariables(){ ok("""
a.design line 12: holds.
""", """
Characters: near, ok

Grammar:
a, b, c in X

NonTerminals: X

Signature: X ∈ near(X) holds

Notation: a ∈ near(b) holds

Story:
A require @near(b) ≡ {a}
"""); }
  @Test void twoTerminologiesForTheSameText(){ ok("""
a.design line 10: holds.
""", """
Characters: isSmall

Terminology isSmall(0):
A fact 1 = 1

Terminology isSmall(ℕ):
A fact 0 < ℕ holds
A fact ℕ < 3 holds

Story:
A fact ℕ < 3 holds
B require isSmall(ℕ)
"""); }
  @Test void aTextOfTwoSignatures(){ ok("""
a.design line 16: holds.
""", """
Characters: p, a, b

NonTerminals: E

Grammar:
E ::= a | b

Signature: p Symbol holds

Notation: p ℤ holds

Signature: p a E holds

Notation: p a E holds

Story:
A fact Symbol = a E
B require p Symbol holds
"""); }
  @Test void anOperationOfTwoSignatures(){ ok("""
a.design line 16: holds.
""", """
Characters: f, g, a, b

NonTerminals: E

Grammar:
E ::= a | b

Signature: f(Symbol) ≝ E

Notation: f(a) ≝ a

Signature: f(g(E)) ≝ E'

Notation: f(g(E)) ≝ b

Story:
A fact Symbol = g(E)
B require f(Symbol) ≡ b
"""); }
  @Test void aTextSplitInManyWays(){ ok("""
a.design line 13: holds.
""", """
Characters: pair

NonTerminals: X, Xs

Grammar:
a, b in X
Xs ::= X0 .. Xn

Signature: pair(Xs Xs') holds

Notation: pair(X Xs) holds

Story:
A require pair(Xs X) holds
"""); }
  @Test void anIndexWithTheSameMetavariableTwice(){ ok("""
a.design line 12: holds.
""", """
Characters: half

NonTerminals: X, Xs

Grammar:
Xs ::= X1 .. Xn

Signature: half(Xs) ≝ ℕ

Notation: half(X1 .. X(n+n)) ≝ n

Story:
A require half(X X') ≡ 1
"""); }
  @Test void anIndexThatDecreases(){ ok("""
a.design line 12: holds.
""", """
Characters: missing

NonTerminals: X, Xs

Grammar:
Xs ::= X1 .. Xn

Signature: missing(Xs) ≝ ℕ

Notation: missing(X1 .. X(5-n)) ≝ n

Story:
A require missing(X X') ≡ 3
"""); }
  @Test void anIndexIsNotNegative(){ ok("""
a.design line 12: holds.
""", """
Characters: f, pre

NonTerminals: X, Xs

Grammar:
Xs ::= X1 .. Xn

Signature: pre(ℕ, Xs) holds

Notation: pre(n, X1 .. X(n-1)) holds

Story:
A fact pre(ℕ, Xs) holds
B require ℕ > 0 holds
"""); }
  @Test void anIndexWithAnIndexedMetavariable(){ ok("""
a.design line 12: holds.
""", """
Characters: f, len

NonTerminals: X, Xs

Grammar:
Xs ::= X1 .. Xn

Signature: len(Xs) ≝ ℕ

Notation: len(X1 .. X(ℕ'2)) ≝ ℕ'2

Story:
A fact len(X1 .. Xn) ≡ ℕ
B require ℕ = n
"""); }
  @Test void aLengthWithAnApostrophe(){ ok("""
a.design line 12: holds.
""", """
Characters: f, len

NonTerminals: X, Xs

Grammar:
Xs ::= X1 .. Xn

Signature: len(Xs) ≝ ℕ

Notation: len(X1 .. X(ℕ')) ≝ ℕ'

Story:
A fact len(X1 .. X(n')) ≡ ℕ
B require ℕ = n'
"""); }
  @Test void largeNumbers(){ ok("""
a.design line 7: holds.
""", """
Characters: f

Signature: f(ℕ) ≝ ℕ'

Notation: f(ℕ) ≝ ℕ + 1

Story:
A require 2147483647 < 2147483648 holds
"""); }
  @Test void aLargeNumberInANotation(){ ok("""
a.design line 7: holds.
""", """
Characters: f

Signature: f(ℕ) holds

Notation: f(3000000000) holds

Story:
A fact f(ℕ) holds
B require ℕ > 5 holds
"""); }
  @Test void largeProducts(){ ok("""
a.design line 7: holds.
a.design line 11: holds.
""", """
Characters: toMs

Signature: toMs(ℕ) ≝ ℕ'

Notation: toMs(ℕ) ≝ ℕ * 86400000

Story:
A fact toMs(ℕ) ≡ ℤ
B require ℤ ≥ ℕ holds

Story:
A require 0 < 50000 * 50000 holds
"""); }
  @Test void aNonterminalWithALongerName(){ ok("""
a.design line 9: holds.
""", """
Characters: isX

NonTerminals: X, Xs

Signature: isX(Symbol) holds

Notation: isX(X) holds

Story:
A require not(isX(Xs) holds)
"""); }
  @Test void aDefineWithOnlyFacts(){ ok("""
a.design line 6: holds.
""", """
Characters: $ready

Define $ready:
A fact 1 = 1

Story:
A require $ready
"""); }
  @Test void theNoneAction(){ ok("""
a.design line 3: holds.
""", """
Characters: ready

Story:
A require $none
"""); }
  @Test void nothingIsKnownAboutATodo(){ ok("""
a.design line 8: not decided.
  Nothing is known about "up", of "a.design" line 3.
""", """
Characters: up, down

Todo: up

Terminology down:
A fact not(up)

Story:
A require not(down)
"""); }
  @Test void aTodoInAStory(){ ok("""
a.design line 5: not decided.
  Nothing is known about "ready", of "a.design" line 3.
""", """
Characters: ready

Todo: ready

Story:
A require ready
"""); }
  @Test void aTerminologyWithTheNoneAction(){ ok("""
a.design line 8: holds.
""", """
Characters: small

Terminology small(ℕ):
A fact ℕ < 3 holds
B action $none
C after ℕ < 4 holds

Story:
A require small(1)
"""); }
  @Test void oneOfSomeTodo(){ ok("""
a.design line 5: not decided.
  Nothing is known about "file ready", of "a.design" line 3.
""", """
Characters: file, ready, gone

Todo: file ready

Story:
A require oneOf {file ready}
"""); }
  @Test void nothingIsKnownAboutTheState(){ ok("""
a.design line 10: not decided.
  Nothing is known about "fs$go", of "a.design" line 5.
""", """
Modules: fs

Characters: go, $go

Todo: fs$go

Define $go:
A action fs$go

Story:
A require not($go)
"""); }
  @Test void aNewResultOfADivision(){ ok("""
a.design line 7: holds.
""", """
Characters: f

Signature: ℤ1 / ℤ2 ≝ ℤ3

Notation: ℤ / 0 ≝ 0

Story:
A require 5 / 0 ≡ 0
"""); }
  @Test void aNewSpelling(){ ok("""
a.design line 7: holds.
a.design line 10: holds.
""", """
Characters: aa

Signature: Character.chars ≝ [TypedStr]

Notation: aa.chars ≝ ["z"]

Story:
A require not(aa.chars ≝ ["a" "a"])

Story:
A require typed(aa) ≡ ["z"]
"""); }
  @Test void aSignatureWithAnEquivalence(){ fail("""
In file: a.design

012| Story:
013| A require not(b ≡ f(a))
   | ^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold.
"not(b ≡ f(a))" does not hold.
Error BrokenStory
""", """
Characters: f, a, b

NonTerminals: E

Grammar:
E ::= a | b

Signature: f(E) ≡ E'

Notation: f(a) ≡ b

Story:
A require not(b ≡ f(a))

Story:
A require not(f(a) ≝ b)
"""); }
  @Test void anOperationInsideAText(){ ok("""
a.design line 12: not decided.
""", """
Characters: inc

NonTerminals: E

Grammar:
E ::= ℕ | inc(E)

Signature: inc(ℕ) ≝ ℕ'

Notation: inc(ℕ) ≝ ℕ + 1

Story:
A fact E = inc(inc(0))
B require not(E ≡ 2)
"""); }
  @Test void aGrammarWithNoFiniteText(){ ok("""
a.design line 12: no example found.

In file: a.design

010| Notation: ok(E) holds
   | ^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
No example of this "Notation" was found.
Warning NoExample
""", """
Characters: f, ok

NonTerminals: E

Grammar:
E ::= f(E)

Signature: ok(E) holds

Notation: ok(E) holds

Story:
A fact E = E'
B require ok(E) holds
"""); }
  @Test void aNamedSignatureWithNoNotation(){ ok("""
a.design line 11: no example found.
  The search could not decide if `"a"` is of form "Foo".

In file: a.design

009| Notation: go(Foo) holds
   | ^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
No example of this "Notation" was found.
Warning NoExample
""", """
Characters: ok, go

NonTerminals: Foo, X

Signature Foo: X ok holds

Signature: go(Foo) holds

Notation: go(Foo) holds

Story:
A fact go(Symbol) holds
B require 1 < 0 holds
"""); }
  @Test void aLengthUsedOnlyInsideNot(){ ok("""

""", """
Characters: short

NonTerminals: X, Xs

Grammar:
Xs ::= X1 .. Xn

Signature: short(Xs) holds

Notation: short(X1 .. Xn) holds where:
- not(n > 3 holds)
"""); }
  @Test void lengthsOfSequences(){ ok("""
a.design line 16: holds.
a.design line 19: holds.
a.design line 22: holds.
a.design line 27: holds.
""", """
Characters: take

NonTerminals: X, Xs

Grammar:
a, b, c in X
Xs ::= X1 .. Xn

Signature: take(ℕ,[Xs]) ≝ [Xs']

Notation: take(n,[X1 .. Xn Xs]) ≝ [X1 .. Xn]

Notation: take(ℕ,[X1 .. Xn]) ≝ [X1 .. Xn] where:
- n < ℕ holds

Story:
A require take(2,[a b c]) ≡ [a b]

Story:
A require take(5,[a b c]) ≡ [a b c]

Story:
A fact take(ℕ,[Xs]) ≡ [Xs']
A fact take(ℕ,[Xs]) ≡ [Xs'']
B require Xs' = Xs''

Story:
A fact take(ℕ,[X1 .. Xn]) ≡ [X'1 .. X'm]
B require m ≤ ℕ holds
B require m ≤ n holds
"""); }
  @Test void twoParadoxes(){ fail("""
In file: a.design

003| Signature: p(ℕ) holds
   | ^^^^^^^^^^^^^^^^^^^^^

While inspecting the Signature section
"p(1000) holds" depends on its own negation, so it is neither true nor false.
Error Paradox

In file: a.design

012| Signature: r(ℕ) holds
   | ^^^^^^^^^^^^^^^^^^^^^

While inspecting the Signature section
"r(149) holds" depends on its own negation, so it is neither true nor false.
Error Paradox
""", """
Characters: p, r, count

Signature: p(ℕ) holds

Notation: p(ℕ) holds where:
- not(p(ℕ) holds)

Notation: p(ℕ) holds where:
- count(150) holds
- r(ℕ + 1000) holds

Signature: r(ℕ) holds

Notation: r(ℕ) holds where:
- not(r(ℕ) holds)

Signature: count(ℕ) holds

Notation: count(0) holds

Notation: count(ℕ + 1) holds where:
- count(ℕ) holds
"""); }
  @Test void aReplacementInARequireNeedsAResult(){ fail("""
In file: a.design

017| Story:
018| A require size(swapFirstTwo(xs)) ≡ size(xs)
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- xs = []
"size(swapFirstTwo(xs)) ≡ size(xs)" does not hold.
"swapFirstTwo([])" has no result: no "Notation" gives one.
Error BrokenStory
""", """
Characters: swapFirstTwo, size

NonTerminals: x, xs

Grammar:
x ::= 1 | 2 | 3
xs ::= [x1 .. xn]

Signature: swapFirstTwo(xs) ≝ xs'

Notation: swapFirstTwo([x x' x1 .. xn]) ≝ [x' x x1 .. xn]

Signature: size(xs) ≝ ℕ

Notation: size([x1 .. xn]) ≝ n

Story:
A require size(swapFirstTwo(xs)) ≡ size(xs)

Story:
A require size(swapFirstTwo([x x' x1 .. xn])) ≡ n + 2

Story:
A fact xs = [x x' x1 .. xn]
B require size(swapFirstTwo(xs)) ≡ size(xs)

Story:
A fact swapFirstTwo(xs) ≡ xs'
B require size(xs') ≡ size(xs)
"""); }
  @Test void repeatedLinesOfAStory(){ fail("""
In file: a.design

033| Story:
034| A fact 1 = 1
035| B require even(ℕ1) holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- ℕ1 = 1
Every "fact" holds, but "even(ℕ1) holds .. even(ℕn) holds" does not.
Error BrokenStory
""", """
Characters: even, allEven, rev, size

NonTerminals: xs

Grammar:
xs ::= [ℕ1 .. ℕn]

Signature: even(ℕ) holds

Notation: even(0) holds

Notation: even(2) holds

Signature: allEven(xs) holds

Notation: allEven([ℕ1 .. ℕn]) holds where:
- even(ℕ1) holds
- ..
- even(ℕn) holds

Story:
A fact even(ℕ1) holds
A ..
A fact even(ℕn) holds
B require allEven([ℕ1 .. ℕn]) holds

Story:
A fact allEven([ℕ1 .. ℕn]) holds
B require even(ℕ1) holds
B ..
B require even(ℕn) holds

Story:
A fact 1 = 1
B require even(ℕ1) holds
B ..
B require even(ℕn) holds
B require 1 = 1
"""); }
  @Test void wildcardsInsideNotAreChosenInsideNot(){ ok("""
a.design line 23: holds.

In file: a.design

015| Notation: g(T) holds where:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
No example of this "Notation" was found.
Warning NoExample

In file: a.design

020| Notation: h(T) holds where:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
No example of this "Notation" was found.
Warning NoExample
""", """
Characters: Int, f, g, h, hh

NonTerminals: T

Grammar:
T ::= Int | (T → T')

Signature: f(T) holds

Notation: f(T) holds where:
- not(T = (_T → _T))

Signature: g(T) holds

Notation: g(T) holds where:
- not(T = _T)

Signature: h(T) holds

Notation: h(T) holds where:
- not(T ≠ _T)

Story:
A require f(Int) holds
A require not(f((T → T')) holds)
A require not(g(T) holds)
A require not(h(T) holds)
"""); }
  @Test void anIndexSelectsAnElement(){ fail("""
In file: a.design

059| Story:
060| A fact f([a1 .. an],a) holds
061| B require a = ak
   | ^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- a = 5
- a1 = 5
- a2 = 4
- k = 2
Every "fact" holds, but "a = ak" does not.
Error BrokenStory

In file: a.design

063| Story:
064| A require get([a1 .. an],1) ≡ ak
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- a1 = 5
- a2 = 1
- k = 2
"get([a1 .. an],1) ≡ ak" does not hold.
"get([5 1],1)" is equal to "5".
Error BrokenStory

In file: a.design

070| Story:
071| A require f([a1 .. an],next(ak)) holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- a1 = 2
- k = 1
"f([a1 .. an],next(ak)) holds" does not hold.
Error BrokenStory
""", """
Characters: f, g, get, last, pair, two, next

NonTerminals: a, xs

Grammar:
a ::= ℕ
xs ::= [a1 .. an]

Signature: f(xs,a) holds

Notation: f([a1 .. an],ak) holds

Signature: g(a,xs,a') holds

Notation: g(a0,[a1 .. an],ai) holds

Signature: get(xs,ℕ) ≝ a

Notation: get([a1 .. an],k) ≝ ak

Signature: last(xs) ≝ a

Notation: last([a1 .. an]) ≝ an

Signature: pair(xs,a,a') holds

Notation: pair([a1 .. an],ak,a(k+1)) holds

Signature: two(xs,xs',a) holds

Notation: two([a1 .. an],[a'1 .. a'm],a'k) holds

Story: //exactly the elements
A require f([5 6 7],5) holds
A require f([5 6 7],7) holds
A require not(f([5 6 7],8) holds)
A require not(f([],0) holds)
A require g(9,[],9) holds
A require not(g(9,[],8) holds)
A require g(9,[1 2],2) holds
A require get([5 6 7],2) ≡ 6
A require not(get([5 6 7],4) ≡ _ℕ)
A require not(get([5 6 7],0) ≡ _ℕ)
A require last([5 6 7]) ≡ 7
A require not(last([]) ≡ _ℕ)
A require pair([5 6 7],5,6) holds
A require pair([5 6 7],6,7) holds
A require not(pair([5 6 7],5,7) holds)
A require not(pair([5 6 7],7,_a) holds)
A require two([1],[2 3],3) holds
A require not(two([1],[2 3],1) holds)

Story:
A require f([a1 .. an],ak) holds

Story:
A require f([a1 .. an],an) holds

Story:
A fact f([a1 .. an],a) holds
B require a = ak

Story:
A require get([a1 .. an],1) ≡ ak

Signature: next(a) ≝ a'

Notation: next(ℕ) ≝ ℕ + 1

Story:
A require f([a1 .. an],next(ak)) holds
"""); }
  @Test void equalTextsThatDoNotClash(){ ok("""
a.design line 32: holds.
a.design line 42: holds.
""", """
Characters: foo, pick, red, blue

NonTerminals: Color

Grammar:
Color ::= red | blue

Signature: foo(ℤ) ≝ ℤ'

Notation: foo(ℤ) ≝ ℤ + 1

Characters: clash

Signature: clash(Symbol,Symbol') holds

Notation: clash(Symbol,Symbol') holds where:
- clash(Symbol',Symbol) holds

Notation: clash(ℤ,ℤ') holds where:
- ℤ ≠ ℤ'

Notation: clash(Str,Str') holds where:
- Str ≠ Str'

Notation: clash([TypedStr],[TypedStr']) holds where:
- TypedStr ≠ TypedStr'

Notation: clash(Set,Set') holds where:
- Symbol ∈ Set holds
- forall Symbol' ∈ Set', clash(Symbol,Symbol') holds

Story:
A fact Symbol ≡ Symbol'
B require not(clash(Symbol,Symbol') holds)

Signature: pick(ℕ) ≝ Set

Notation: pick(ℕ) ≝ {1,2}

Notation: pick(ℕ) ≝ {2,1}

Story:
A require not(clash(foo(2),3) holds)
A require not(clash({foo(2)},{3}) holds)
A require not(clash({1,2},{2,1,1}) holds)
A require not(clash({{1,2}},{{2,1}}) holds)
A require clash({1,2},{2,3}) holds
A require clash({},{1}) holds
A require clash({{1}},{{1,2}}) holds
"""); }
  @Test void equalTextsThatClash(){ fail("""
In file: a.design

032| Story:
033| A fact Symbol ≡ Symbol'
034| B require not(clash(Symbol,Symbol') holds)
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- Symbol = red
- Symbol' = blue
Every "fact" holds, but "not(clash(Symbol,Symbol') holds)" does not.
Error BrokenStory
""", """
Characters: foo, pick, red, blue

NonTerminals: Color

Grammar:
Color ::= red | blue

Signature: foo(ℤ) ≝ ℤ'

Notation: foo(ℤ) ≝ ℤ + 1

Characters: clash

Signature: clash(Symbol,Symbol') holds

Notation: clash(Symbol,Symbol') holds where:
- clash(Symbol',Symbol) holds

Notation: clash(ℤ,ℤ') holds where:
- ℤ ≠ ℤ'

Notation: clash(Str,Str') holds where:
- Str ≠ Str'

Notation: clash([TypedStr],[TypedStr']) holds where:
- TypedStr ≠ TypedStr'

Notation: clash(Set,Set') holds where:
- Symbol ∈ Set holds
- forall Symbol' ∈ Set', clash(Symbol,Symbol') holds

Story:
A fact Symbol ≡ Symbol'
B require not(clash(Symbol,Symbol') holds)

Signature: clash(Color,Color') holds

Notation: clash(Color,Color') holds where:
- Color ≠ Color'

Signature: pick(ℕ) ≝ Color

Notation: pick(ℕ) ≝ red

Notation: pick(ℕ) ≝ blue
"""); }
  @Test void aSumInACondition(){ ok("""
a.design line 8: holds.
""", """
Characters: isNext

Signature: isNext(ℕ,ℕ') holds

Notation: isNext(ℕ,ℕ') holds where:
- ℕ' ≡ ℕ + 1

Story:
A require isNext(1,2) holds
A require not(isNext(1,3) holds)
A require not(4 + 1 ≡ 2 + 2)
"""); }
  @Test void aSumIsNotTheTextOfAResult(){ ok("""
a.design line 7: not decided.
""", """
Characters: inc

Signature: inc(ℕ) ≝ ℕ'

Notation: inc(ℕ) ≝ ℕ + 1

Story:
A require inc(5) ≝ 4 + 2
"""); }
  @Test void aTextWithTheCharactersOfAnOperation(){ ok("""
a.design line 23: holds.
""", """
Characters: ↦, bothIn

NonTerminals: Cell, Sheet

Grammar:
a1, b1 in Cell
Sheet ::= [Cell1 ↦ ℕ1 .. Celln ↦ ℕn]

Signature: Sheet[Cell ↦ ℕ] ≝ Sheet'

Notation: [Cell1 ↦ ℕ1 .. Celln ↦ ℕn][Cell ↦ ℕ] ≝ [Cell1 ↦ ℕ1 .. Celln ↦ ℕn Cell ↦ ℕ]

Signature: Cell ∈ Sheet holds

Notation: Celli ∈ [Cell1 ↦ ℕ1 .. Celln ↦ ℕn] holds

Signature: bothIn(Sheet) holds

Notation: bothIn(Sheet) holds where:
- a1 ∈ Sheet holds
- b1 ∈ Sheet holds

Story:
A require not(bothIn([a1 ↦ 1]) holds)
A require not(bothIn([a1 ↦ 1][a1 ↦ 2]) holds)
A require bothIn([a1 ↦ 1][b1 ↦ 2]) holds
"""); }
  @Test void aRelationInsideTheTextOfAnother(){ ok("""
a.design line 28: holds.
""", """
Characters: s, $, .up, .all, selects

NonTerminals: X, Path, Step

Grammar:
X ::= 0 | s(X) | [X X']
Step ::= .up | .all
Path ::= $ Step1 .. Stepn

Signature: X Step selects X' holds

Notation: s(X) .up selects X holds

Notation: X .all selects X holds

Notation: [X X'] .all selects X holds

Characters: find

Signature: X ∈ find(X',Path) holds

Notation: X ∈ find(X,$) holds

Notation: X'' ∈ find(X,$ Step Step1 .. Stepn) holds where:
- X Step selects X' holds
- X'' ∈ find(X',$ Step1 .. Stepn) holds

Story:
A require @find(s(s(0)),$ .up .up) ≡ {0}
A require @find([0 s(0)],$ .all) ≡ {0,[0 s(0)]}
A require @find(0,$ .up) ≡ {}
"""); }
}
