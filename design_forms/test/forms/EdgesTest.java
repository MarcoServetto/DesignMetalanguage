package forms;

import org.junit.jupiter.api.Test;

public final class EdgesTest extends testUtils.FormsTestBase{
  @Test void constantsAreOperations(){ ok("""
Characters: limit, small

Signature: limit ≝ ℕ

Notation: limit ≝ 10

Signature: small(ℕ) holds

Notation: small(ℕ) holds where:
- ℕ < limit holds

Notation: small(ℕ) holds where:
- limit ≡ ℕ
"""); }
  @Test void anEqualityBetweenAnySymbols(){ ok("""
Characters: a, b, f

Signature: Symbol ≝ Symbol'

Notation: a ≝ b

Signature: f holds

Notation: f holds where:
- a ≡ b
"""); }
  @Test void aReplacementIsAPartOfASequence(){ ok("""
Characters: a, remove, :

NonTerminals: Env, x, T

Grammar:
x ::= a
T ::= ℤ
Env ::= x1 : T1 ,.., xn : Tn

Signature: remove(x;Env) ≝ Env'

Notation: remove(x;x' : T , Env) ≝ x' : T , remove(x;Env) where:
- x ≠ x'
"""); }
  @Test void aReplacementCoversTwoItems(){ ok("""
Characters: a, next, f

NonTerminals: x

Grammar:
x ::= a

Signature: next(x) ≝ a ℤ

Signature: f(x ℤ) holds

Notation: f(next(x)) holds
"""); }
  @Test void aReplacementIsTwoElementsOfASequence(){ ok("""
Characters: a, dup, f

NonTerminals: x

Grammar:
x ::= a

Signature: dup(x) ≝ x x

Signature: f([x1 .. xn]) holds

Notation: f([dup(x) x]) holds
"""); }
  @Test void aSequenceOfThreeElements(){ ok("""
Characters: f

Signature: f([ℤ,ℤ',ℤ'']) holds

Notation: f([ℤ1 ,.., ℤn]) holds
"""); }
  @Test void equalSequencesOfThreeElements(){ ok("""
Characters: f

Signature: f holds

Notation: f holds where:
- [ℤ1 .. ℤn] [1 2 3] = [1 2 3] [ℤ1 .. ℤn]
"""); }
  @Test void aResultWithOneElement(){ ok("""
Characters: f, rev

NonTerminals: Single

Grammar:
Single ::= [ℤ]

Signature: rev([ℤ1 .. ℤn]) ≝ [ℤ'1 .. ℤ'n]

Signature: f(Single) holds

Notation: f(rev([ℤ])) holds
"""); }
  @Test void anExceptionOfOneCharacter(){ ok("""
Characters: hidden, f

NonTerminals: FileName

Grammar:
FileName ::= TypedStr

Well formedness:
in FileName ::= TypedStr : TypedStr ≠ "."

Signature: hidden("." TypedStr) holds

Signature: f holds

Notation: f holds where:
- hidden(FileName) holds
"""); }
  @Test void aNamedSignatureWithAReplacement(){ ok("""
Characters: f

NonTerminals: Even

Signature Even: ℤ

Notation: 0

Notation: Even + 2

Signature: f(Even) holds

Notation: f(2) holds where:
- Even = 4
"""); }
  @Test void setsAreEqualInAnyOrder(){ ok("""
Characters: f

Signature: f holds

Notation: f holds where:
- @{1,2} ≡ {2,1}
- {1,2} ≡ {2,1}
"""); }
  @Test void aMetavariableAcrossTwoItems(){ ok("""
Characters: f

NonTerminals: Byte

Grammar:
Byte ::= UnicodeC UnicodeC'

Signature: f holds

Notation: f holds where:
- "0" Byte = Byte' "0"
"""); }
  @Test void aMetavariableThatCanBeTwoElements(){ ok("""
Characters: f

NonTerminals: M

Grammar:
M ::= ℤ , ℤ' | Str

Signature: f([ℤ1 ,.., ℤn]) holds

Notation: f([M , 1]) holds
"""); }
  @Test void emptyElements(){ ok("""
Characters: f

NonTerminals: Row, Table

Grammar:
Row ::= ℤ1 .. ℤn
Table ::= [Row1 ;..; Rown]

Signature: f(Table) holds

Notation: f([ ; 1 2]) holds

Notation: f([1 ; ; 2]) holds

Notation: f([;]) holds
"""); }
  @Test void aSignatureWithTheOtherEquality(){ ok("""
Characters: foo, f

Signature: foo(ℤ) ≡ Str

Notation: foo(1) ≡ "a"

Signature: f(Str) holds

Notation: f(foo(1)) holds
"""); }
  @Test void mutuallyRecursiveNonterminals(){ ok("""
NonTerminals: e, es, x

Characters: f

Grammar:
e ::= es | x
es ::= e es' | x

Signature: f holds

Notation: f holds where:
- e = es
"""); }
  @Test void aMetavariableForAnEquality(){ ok("""
Characters: a, b, f

NonTerminals: Eq

Signature Eq: Symbol ≡ Symbol'

Notation: a ≡ b

Signature: f(ℤ) holds

Notation: f(1) holds where:
- Eq
"""); }
  @Test void aLongChainOfOperators(){ ok("""
Characters: f

NonTerminals: E

Grammar:
E ::= ℤ | E + E'

Signature: f(E) holds

Notation: f(1 + 1 + 1 + 1 + 1 + 1 + 1 + 1 + 1 + 1 + 1 + 1 + 1 + 1) holds
"""); }
  @Test void aLongSequence(){ ok("""
Characters: f

Signature: f([TypedStr]) holds

Notation: f(["a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a" "a"]) holds
"""); }
  @Test void separatorWithNoElement(){ fail("""
In file: a.design

005| Notation: f([1,]) holds
   |           ~~~~^~~~~~~~~

While inspecting the Notation section
This text does not have the form of its "Signature" "f([ℤ1 ,.., ℤn]) holds" at "a.design" line 3.
After "f([1" that form needs "]", but there is ",".
Error NoForm
""", """
Characters: f

Signature: f([ℤ1 ,.., ℤn]) holds

Notation: f([1,]) holds
"""); }
  @Test void aWrongElementAfterAPartOfASequence(){ fail("""
In file: a.design

014| Notation: f(Env , x : ℤ) holds
   |           ~~~~~~^~~~~~~~~~~~~~

While inspecting the Notation section
This text does not have the form of its "Signature" "f(Env) holds" at "a.design" line 12.
After "f(Env" that form needs ")", but there is ",".
Error NoForm
""", """
Characters: f

NonTerminals: Env, T, x

Characters: a, :

Grammar:
x ::= a
T ::= Str
Env ::= x1 : T1 ,.., xn : Tn

Signature: f(Env) holds

Notation: f(Env , x : ℤ) holds
"""); }
  @Test void noReplacementInAComparison(){ fail("""
In file: a.design

005| Notation: f holds where:
006| - ℤ = 1 + 2
   |   ^^^^^^^^^

While inspecting the Notation section
This condition is always false.
No text can be both "ℤ" and "1 + 2".
Error NeverEqual
""", """
Characters: f

Signature: f holds

Notation: f holds where:
- ℤ = 1 + 2
"""); }
  @Test void noReplacementInADifference(){ fail("""
In file: a.design

005| Notation: f holds where:
006| - ℤ ≠ ℤ' + 1
   |   ^^^^^^^^^^

While inspecting the Notation section
This condition is always true.
No text can be both "ℤ" and "ℤ' + 1".
Error NeverEqual
""", """
Characters: f

Signature: f holds

Notation: f holds where:
- ℤ ≠ ℤ' + 1
"""); }
  @Test void differentIntegers(){ fail("""
In file: a.design

005| Notation: f holds where:
006| - 1 ≡ 2
   |   ^^^^^

While inspecting the Notation section
This equality never holds.
No text can be both "1" and "2", and no "Signature:" containing "≝" can make them equal.
Error NeverEqual
""", """
Characters: f

Signature: f holds

Notation: f holds where:
- 1 ≡ 2
"""); }
  @Test void ambiguousOnlyForSomeInstances(){ ok("""
Characters: f

NonTerminals: E

Grammar:
E ::= ℕ | E + E' | E * E'

Signature: f(E) holds

Notation: f(ℤ * 1 + ℤ' * 2) holds
"""); }
  @Test void ambiguousWithASequenceThatCanBeEmpty(){ fail("""
In file: a.design

013| Notation: f(2 * 3 + size(xs)) holds
   |           ^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
This text has the form of the "Signature" "f(ℤ) holds" at "a.design" line 11 in 2 different ways:
- replacing "2 * 3"
- replacing "3 + size(xs)"
Write the replacement explicitly: use a new metavariable in this text, and define it with a premise containing "≡".
Error AmbiguousReplacement
""", """
Characters: f, size, a

NonTerminals: x, xs

Grammar:
x ::= a
xs ::= x1 .. xn

Signature: size(xs) ≝ ℤ

Signature: f(ℤ) holds

Notation: f(2 * 3 + size(xs)) holds
"""); }
  @Test void ambiguousPartsOfASequence(){ fail("""
In file: a.design

013| Notation: f(x x' ++ xs) holds
   |           ^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
This text has the form of the "Signature" "f(xs) holds" at "a.design" line 11 in at least 4 different ways:
- replacing "++ xs"
- replacing "++"
- replacing "x' ++ xs"
- replacing "x' ++"
Write the replacement explicitly: use a new metavariable in this text, and define it with a premise containing "≡".
Error AmbiguousReplacement
""", """
Characters: f, ++, a

NonTerminals: x, xs

Grammar:
x ::= a
xs ::= x1 .. xn

Signature: xs ++ xs' ≝ xs''

Signature: f(xs) holds

Notation: f(x x' ++ xs) holds
"""); }
  @Test void ambiguousBetweenTwoSignatures(){ fail("""
In file: a.design

009| Notation: g holds where:
010| - f(1 + 2 * 3) holds
   |   ^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
This text has the form of the "Signature" "f(ℤ * ℤ') holds" at "a.design" line 3 in 2 different ways:
- replacing "1 + 2"
- replacing "2 * 3"
Write the replacement explicitly: use a new metavariable in this text, and define it with a premise containing "≡".
Error AmbiguousReplacement
""", """
Characters: f, g

Signature: f(ℤ * ℤ') holds

Signature: f(ℤ + ℤ') holds

Signature: g holds

Notation: g holds where:
- f(1 + 2 * 3) holds
"""); }
  @Test void wrongResult(){ fail("""
In file: a.design

005| Notation: g(ℤ) ≝ "a"
   |           ~~~~~~~^^^

While inspecting the Notation section
This text does not have the form of its "Signature" "g(ℤ) ≝ ℤ'" at "a.design" line 3.
After "g(ℤ) ≝" that form needs a text of form "ℤ", but there is `"a"`.
Error NoForm
""", """
Characters: g

Signature: g(ℤ) ≝ ℤ'

Notation: g(ℤ) ≝ "a"
"""); }
  @Test void aPremiseWithTheFormOfATerminology(){ fail("""
In file: a.design

007| Notation: g(shut) holds where:
008| - open("a") shut
   |   ^^^^^^^^^^^^^^

While inspecting the Notation section
This text does not have the form of any "Signature".
It has the form of the "Terminology" "open(Str) shut" at "a.design" line 10.
A premise must have the form of a "Signature".
Error NoForm
""", """
Characters: g, open, shut

Signature: g(open) holds

Signature: g(shut) holds

Notation: g(shut) holds where:
- open("a") shut

Terminology open(Str) shut:
A fact Str = "a"
"""); }
  @Test void anEmptyArgument(){ fail("""
In file: a.design

010| Notation: f([],1) holds
   |           ~~~^~~~~~~~~~

While inspecting the Notation section
This text does not have the form of its "Signature" "f([P],ℤ) holds" at "a.design" line 8.
After "f([" that form needs a text of form "P", but there is "]".
The alternatives of "P" are:
- a
Error NoForm
""", """
Characters: f, a

NonTerminals: P

Grammar:
P ::= a

Signature: f([P],ℤ) holds

Notation: f([],1) holds
"""); }
  @Test void theSameTextInTwoPlaces(){ fail("""
In file: a.design

005| Notation: f(1 + 1 + 1) holds
   |           ^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
This text has the form of the "Signature" "f(ℤ) holds" at "a.design" line 3 in 2 different ways:
- replacing "1 + 1" after "f("
- replacing "1 + 1" after "f(1 +"
Write the replacement explicitly: use a new metavariable in this text, and define it with a premise containing "≡".
Error AmbiguousReplacement
""", """
Characters: f

Signature: f(ℤ) holds

Notation: f(1 + 1 + 1) holds
"""); }
  @Test void ambiguousSideOfAnEquality(){ fail("""
In file: a.design

007| Notation: f(ℕ) holds where:
008| - 7 - ℕ mod 2 ≡ 0
   |   ^^^^^^^^^^^

While inspecting the Notation section
This text has the form of the "Signature" "ℤ1 - ℤ2 ≝ ℤ3" of the common preface in 2 different ways:
- replacing "7 - ℕ"
- replacing "ℕ mod 2"
Write the replacement explicitly: use a new metavariable in this text, and define it with a premise containing "≡".
Error AmbiguousReplacement
""", """
Characters: f, mod

Signature: ℕ mod ℕ' ≝ ℕ''

Signature: f(ℕ) holds

Notation: f(ℕ) holds where:
- 7 - ℕ mod 2 ≡ 0
"""); }
}
