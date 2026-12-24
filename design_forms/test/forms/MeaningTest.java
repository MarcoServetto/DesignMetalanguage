package forms;

import org.junit.jupiter.api.Test;

public final class MeaningTest extends testUtils.FormsTestBase{
  @Test void theSideOfAnEqualityThatFitsIsNotReplaced(){ desugared("""
Characters: rev,size,f

NonTerminals: E

Signature E: Character1 .. Charactern

Notation: ℕ

Notation: size(E)

Notation: E + E'

Signature: size(E) ≝ ℕ

Signature: rev(E) ≝ E'

Notation: rev(E) ≝ 1 + size(E)

Signature: f(E) holds

Notation: f(E) holds where:
- rev(E) ≡ 1 + size(E)
- rev(E) ≡ 1 + 2 + 3
""", """
Characters: rev, size, f

NonTerminals: E

Grammar:
E ::= ℕ | size(E) | E + E'

Signature: size(E) ≝ ℕ

Signature: rev(E) ≝ E'

Notation: rev(E) ≝ 1 + size(E)

Signature: f(E) holds

Notation: f(E) holds where:
- rev(E) ≡ 1 + size(E)
- rev(E) ≡ 1 + 2 + 3
"""); }
  @Test void theElementOfAForallOccursTwice(){ desugared("""
Characters: f,lt

Signature: lt(ℤ,ℤ') holds

Signature: f(Set) holds

Notation: f(Set) holds where:
- Set = {ℤ1 ,.., ℤn}
- ℤ1 + 1 ≡ ℤ''1
- ..
- ℤn + 1 ≡ ℤ''n
- lt(ℤ1,ℤ''1) holds
- ..
- lt(ℤn,ℤ''n) holds
- Set = {ℤ'1 ,.., ℤ'm}
- ℤ'1 + ℤ'1 ≡ ℤ'''1
- ..
- ℤ'm + ℤ'm ≡ ℤ'''m
- ℤ'''1 < 3 holds
- ..
- ℤ'''m < 3 holds
""", """
Characters: f, lt

Signature: lt(ℤ,ℤ') holds

Signature: f(Set) holds

Notation: f(Set) holds where:
- forall ℤ ∈ Set, lt(ℤ,ℤ + 1) holds
- forall ℤ ∈ Set, ℤ + ℤ < 3 holds
"""); }
  @Test void anEqualityWhoseResultIsASetOfElements(){ desugared("""
Characters: dom,f

NonTerminals: x,G

Signature G: Character1 .. Charactern

Notation: [x1 ,.., xn]

Signature: dom(G) ≝ {x1 ,.., xn}

Signature: f(G) holds

Notation: f(G) holds where:
- dom(G) ≡ Set
- x ∈ Set holds
""", """
Characters: dom, f

NonTerminals: x, G

Grammar:
G ::= [x1 ,.., xn]

Signature: dom(G) ≝ {x1 ,.., xn}

Signature: f(G) holds

Notation: f(G) holds where:
- x ∈ dom(G) holds
"""); }
  @Test void anEqualityWhoseResultIsASequenceStays(){ desugared("""
Characters: rev,f,ok

Signature: rev([ℤ1 .. ℤn]) ≝ [ℤ'1 .. ℤ'n]

Signature: f([ℤ1 .. ℤn]) holds

Signature: ok holds

Notation: ok holds where:
- f(rev([1 2])) holds
""", """
Characters: rev, f, ok

Signature: rev([ℤ1 .. ℤn]) ≝ [ℤ'1 .. ℤ'n]

Signature: f([ℤ1 .. ℤn]) holds

Signature: ok holds

Notation: ok holds where:
- f(rev([1 2])) holds
"""); }
  @Test void aNewIndexIsNotAMetavariableOfTheText(){ desugared("""
Characters: f

Signature: f(Set,ℕ) holds

Notation: f(Set,n) holds where:
- Set = {ℤ1 ,.., ℤm}
- ℤ1 < n holds
- ..
- ℤm < n holds
""", """
Characters: f

Signature: f(Set,ℕ) holds

Notation: f(Set,n) holds where:
- forall ℤ ∈ Set, ℤ < n holds
"""); }
  @Test void aNewMetavariableIsNotAnIndexOfTheText(){ desugared("""
Characters: f,ok,size

Signature: size(Set) ≝ ℕ

Signature: f([ℤ1 .. ℤn],ℕ) holds

Signature: ok holds

Notation: ok holds where:
- f([ℤ1 .. ℤ(ℕ+1)],ℕ') holds
- size({1}) ≡ ℕ''
- f([ℤ1 .. ℤ(ℕ+1)],ℕ'') holds
""", """
Characters: f, ok, size

Signature: size(Set) ≝ ℕ

Signature: f([ℤ1 .. ℤn],ℕ) holds

Signature: ok holds

Notation: ok holds where:
- f([ℤ1 .. ℤ(ℕ+1)],_ℕ) holds
- f([ℤ1 .. ℤ(ℕ+1)],size({1})) holds
"""); }
  @Test void manyForallLines(){ desugared("""
Characters: f

Signature: f(Set) holds

Notation: f(Set) holds where:
- Set = {ℤ1 ,.., ℤn}
- ℤ1 < 1 holds
- ..
- ℤn < 1 holds
- Set = {ℤ'1 ,.., ℤ'm}
- ℤ'1 < 2 holds
- ..
- ℤ'm < 2 holds
- Set = {ℤ''1 ,.., ℤ''k}
- ℤ''1 < 3 holds
- ..
- ℤ''k < 3 holds
- Set = {ℤ'''1 ,.., ℤ'''i}
- ℤ'''1 < 4 holds
- ..
- ℤ'''i < 4 holds
- Set = {ℤ''''1 ,.., ℤ''''j}
- ℤ''''1 < 5 holds
- ..
- ℤ''''j < 5 holds
- Set = {ℤ'''''1 ,.., ℤ'''''(n')}
- ℤ'''''1 < 6 holds
- ..
- ℤ'''''(n') < 6 holds
""", """
Characters: f

Signature: f(Set) holds

Notation: f(Set) holds where:
- forall ℤ ∈ Set, ℤ < 1 holds
- forall ℤ ∈ Set, ℤ < 2 holds
- forall ℤ ∈ Set, ℤ < 3 holds
- forall ℤ ∈ Set, ℤ < 4 holds
- forall ℤ ∈ Set, ℤ < 5 holds
- forall ℤ ∈ Set, ℤ < 6 holds
"""); }
  @Test void twoSignaturesWithTheSameLeftSide(){ desugared("""
Characters: f,get,missing,g

NonTerminals: Opt

Signature Opt: Character1 .. Charactern

Notation: missing

Notation: ℤ

Signature: get(Str) ≝ missing

Signature: get(Str) ≝ ℤ

Signature: f(Opt) holds

Signature: g(Str) holds

Notation: g(Str) holds where:
- get(Str) ≡ Opt
- not(f(Opt) holds)
""", """
Characters: f, get, missing, g

NonTerminals: Opt

Grammar:
Opt ::= missing | ℤ

Signature: get(Str) ≝ missing

Signature: get(Str) ≝ ℤ

Signature: f(Opt) holds

Signature: g(Str) holds

Notation: g(Str) holds where:
- not(f(get(Str)) holds)
"""); }
  @Test void aWildcardInsideNotStaysThere(){ desugared("""
Characters: f,g

Signature: f(ℤ) holds

Signature: g(Set) holds

Notation: g(Set) holds where:
- Set = {ℤ1 ,.., ℤn}
- ℤ1 = 1 or not(ℤ1 < _ℕ holds) or ℤ1 < ℕ1 holds
- ..
- ℤn = 1 or not(ℤn < _ℕ holds) or ℤn < ℕn holds
- not(f(_ℤ + 1) holds)
""", """
Characters: f, g

Signature: f(ℤ) holds

Signature: g(Set) holds

Notation: g(Set) holds where:
- forall ℤ ∈ Set, ℤ = 1 or not(ℤ < _ℕ holds) or ℤ < _ℕ holds
- not(f(_ℤ + 1) holds)
"""); }
  @Test void aReplacementInOnlyOneElementOfASequenceStays(){ desugared("""
Characters: f

NonTerminals: E

Signature E: Character1 .. Charactern

Notation: ℤ + ℤ'

Signature: f([E,ℤ1 ,.., ℤn]) holds

Notation: f([ℤ1 + 1 ,.., ℤn + 1]) holds

Signature: f([ℤ1 ,.., ℤn,E]) holds

Notation: f([ℤ1 + 1 ,.., ℤn + 1]) holds
""", """
Characters: f

NonTerminals: E

Grammar:
E ::= ℤ + ℤ'

Signature: f([E , ℤ1 ,.., ℤn]) holds

Notation: f([ℤ1 + 1 ,.., ℤn + 1]) holds

Signature: f([ℤ1 ,.., ℤn , E]) holds

Notation: f([ℤ1 + 1 ,.., ℤn + 1]) holds
"""); }
  @Test void aForallOverAnyText(){ desugared("""
Characters: f

Signature: f(Symbol) holds

Notation: f(Symbol) holds where:
- Symbol = {ℤ1 ,.., ℤn}
- ℤ1 < 1 holds
- ..
- ℤn < 1 holds
""", """
Characters: f

Signature: f(Symbol) holds

Notation: f(Symbol) holds where:
- forall ℤ ∈ Symbol, ℤ < 1 holds
"""); }
  @Test void aWellFormednessLineAboutThePrefaceStays(){ desugared("""
Characters: bad,good

Well formedness:
in Symbol ::= Character : Character ≠ bad

Signature: good holds

Notation: good holds
""", """
Characters: bad, good

Well formedness:
in Symbol ::= Character : Character ≠ bad

Signature: good holds

Notation: good holds
"""); }
  @Test void notTheSameTextWithWildcards(){ desugared("""
Characters: Int,isBase

NonTerminals: T

Signature T: Character1 .. Charactern

Notation: Int

Notation: (T → T')

Signature: isBase(T) holds

Notation: isBase(T) holds where:
- not(T = (_T → _T))

Notation: isBase(T) holds where:
- T = (T' → Int)
- T ≠ (T'' → T''')

Notation: isBase(T) holds where:
- not(T = (Int → _T))
- T ≠ (T' → T'')
""", """
Characters: Int, isBase

NonTerminals: T

Grammar:
T ::= Int | (T → T')

Signature: isBase(T) holds

Notation: isBase(T) holds where:
- not(T = (_T → _T))

Notation: isBase(T) holds where:
- T = (_T → Int) or not(T = (Int → _T))
- T ≠ (_T → _T)
"""); }
}
