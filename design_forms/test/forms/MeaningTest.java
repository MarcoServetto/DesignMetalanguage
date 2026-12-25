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
  @Test void aReplacementInARequireLineIsATerminology(){ desugared("""
Characters: swapFirstTwo,size

NonTerminals: x,xs

Signature xs: Character1 .. Charactern

Notation: [x1 .. xn]

Signature: swapFirstTwo(xs) ≝ xs'

Notation: swapFirstTwo([x x' x1 .. xn]) ≝ [x' x x1 .. xn]

Signature: size(xs) ≝ ℕ

Notation: size([x1 .. xn]) ≝ n

Characters: existsSwapFirstTwo

Terminology existsSwapFirstTwo(xs):
A fact swapFirstTwo(xs) ≡ xs'
//above
A fact size(xs') ≡ size(xs) //same size

//Swapping preserves the size.
Story: //swap
A action $none
B after existsSwapFirstTwo(xs)

Characters: exists2SwapFirstTwo

Terminology exists2SwapFirstTwo(x,x',[x1 .. xn],n):
A fact swapFirstTwo([x x' x1 .. xn]) ≡ xs''
A fact size(xs'') ≡ n + 2

Characters: exists3SwapFirstTwo

Terminology exists3SwapFirstTwo(xs):
A fact swapFirstTwo(xs) ≡ xs'''
A fact not(size(xs''') ≡ 0)

Characters: exists4SwapFirstTwo

Terminology exists4SwapFirstTwo(xs,xs'):
A fact swapFirstTwo(xs) ≡ xs''''
A fact swapFirstTwo(xs') ≡ xs'''''
A fact swapFirstTwo(xs'''') ≡ xs''''''
A fact size(xs'''''') ≡ size(xs''''')

Story:
A action $none
B after exists2SwapFirstTwo(x,x',[x1 .. xn],n)
B after exists3SwapFirstTwo(xs)
B after exists4SwapFirstTwo(xs,xs')
""", """
Characters: swapFirstTwo, size

NonTerminals: x, xs

Grammar:
xs ::= [x1 .. xn]

Signature: swapFirstTwo(xs) ≝ xs'

Notation: swapFirstTwo([x x' x1 .. xn]) ≝ [x' x x1 .. xn]

Signature: size(xs) ≝ ℕ

Notation: size([x1 .. xn]) ≝ n

//Swapping preserves the size.
Story: //swap
//above
A require size(swapFirstTwo(xs)) ≡ size(xs) //same size

Story:
A require size(swapFirstTwo([x x' x1 .. xn])) ≡ n + 2
A require not(size(swapFirstTwo(xs)) ≡ 0)
A require size(swapFirstTwo(swapFirstTwo(xs))) ≡ size(swapFirstTwo(xs'))
"""); }
  @Test void aReplacementInAnAfterLineIsATerminology(){ desugared("""
Characters: $x,inside,set,rev,existsRev

NonTerminals: xs

Signature xs: Character1 .. Charactern

Notation: [ℤ1 .. ℤn]

Signature: rev(xs) ≝ xs'

Notation: rev(xs) ≝ xs

Todo: xs inside$x

Todo: set(xs) returns$none

Characters: $withRev

Define $withRev(xs) returns Symbol:
A fact rev(xs) ≡ xs'
B action set(xs') returns Symbol

Characters: exists2Rev

Terminology exists2Rev(xs):
A fact rev(xs) ≡ xs'''
A fact xs''' inside$x

Characters: exists3Rev

Terminology exists3Rev([xs1 .. xsn]):
A fact rev(xs1) ≡ xs''''1
A ..
A fact rev(xsn) ≡ xs''''n
A fact xs''''1 inside$x
A ..
A fact xs''''n inside$x

Characters: exists4Rev

Terminology exists4Rev:
A fact rev([1 2]) ≡ xs'''''
A fact xs''''' inside$x

Story:
A fact xs'' inside$x
A fact rev(xs) ≡ xs'
A fact rev(xs') ≡ xs''
B action $withRev(xs) returns$none
C after exists2Rev(xs)
D action $none
E after exists3Rev([xs1 .. xsn])
E after exists4Rev
""", """
Characters: $x, inside, set, rev, existsRev

NonTerminals: xs

Grammar:
xs ::= [ℤ1 .. ℤn]

Signature: rev(xs) ≝ xs'

Notation: rev(xs) ≝ xs

Todo: xs inside $x

Todo: set(xs) returns $none

Story:
A fact rev(rev(xs)) inside $x
B action set(rev(xs)) returns $none
C after rev(xs) inside $x
D action $none
E after rev(xs1) inside $x
E ..
E after rev(xsn) inside $x
E after rev([1 2]) inside $x
"""); }
  @Test void aReplacementInAnActionLineIsADefine(){ desugared("""
Characters: $x,←,is,rev,set,get,reset,both,noRev

NonTerminals: xs

Signature xs: Character1 .. Charactern

Notation: [ℤ1 .. ℤn]

Signature: rev(xs) ≝ xs'

Notation: rev([ℤ]) ≝ [ℤ]

Todo: $x is xs

Todo: set(xs) returns done

Todo: set(xs) throws Symbol

Todo: get(xs) returns xs'

Todo: $x ← xs

Characters: $withRev

Define $withRev(xs) returns Symbol:
A fact rev(xs) ≡ xs'
B action set(xs') returns Symbol

Define $withRev(xs) throws Symbol':
A fact rev(xs) ≡ xs'
B action set(xs') throws Symbol'

Story:
A action $withRev(xs) returns done
B after $x is xs

Story:
A action $none
B after $withRev(xs) returns done

Characters: $with2Rev

Define $with2Rev(ℤ):
A fact rev([ℤ]) ≡ xs'
B action $x ← xs'

Characters: $with3Rev

Define $with3Rev(xs) returns xs''':
A fact rev(xs) ≡ xs''
B action get(xs'') returns xs'''

Story:
A fact rev(xs) ≡ xs'
B action $with2Rev(ℤ)
C action $with3Rev(xs) returns xs'

Characters: $with4Rev

Define $with4Rev(xs) returns Symbol:
A fact rev(xs) ≡ xs'
A fact rev(xs') ≡ xs''
B action set(xs'') returns Symbol

Define $with4Rev(xs) throws Symbol':
A fact rev(xs) ≡ xs'
A fact rev(xs') ≡ xs''
B action set(xs'') throws Symbol'

Define reset(xs):
A action $with4Rev(xs) returns done

Characters: $with5Rev

Define $with5Rev(xs) returns Symbol:
A fact rev(xs) ≡ xs''
B action set(xs'') returns Symbol

Define $with5Rev(xs) throws Symbol':
A fact rev(xs) ≡ xs''
B action set(xs'') throws Symbol'

Define both(xs) returns xs':
A action $with5Rev(xs) returns done
B action get(xs) returns xs'

Define both(xs) throws Symbol:
A action $with5Rev(xs) throws Symbol

Define both(xs) throws noRev:
A fact not(hasOutcome($with5Rev(xs)))
""", """
Characters: $x, ←, is, rev, set, get, reset, both, noRev

NonTerminals: xs

Grammar:
xs ::= [ℤ1 .. ℤn]

Signature: rev(xs) ≝ xs'

Notation: rev([ℤ]) ≝ [ℤ]

Todo: $x is xs

Todo: set(xs) returns done

Todo: set(xs) throws Symbol

Todo: get(xs) returns xs'

Todo: $x ← xs

Story:
A action require set(rev(xs)) returns done
B after $x is xs

Story:
A action $x ← rev([_ℤ])
B action get(rev(xs)) returns rev(xs)

Define reset(xs):
A action set(rev(rev(xs))) returns done

Define both(xs) returns xs':
A action propagate[noRev] set(rev(xs)) returns done
B action propagate get(xs) returns xs'
"""); }
  @Test void replacementsBeforeAndInsideTheOutcomeOfAnAction(){ desugared("""
Characters: $x,is,rev,size,add,$push,$clear,item,exists

NonTerminals: xs,T

Modules: store

Signature xs: Character1 .. Charactern

Notation: [ℤ1 .. ℤn]

Signature T: Character1 .. Charactern

Notation: item(ℤ)

Signature: rev(xs) ≝ xs'

Notation: rev([ℤ]) ≝ [ℤ]

Signature: size(xs) ≝ ℕ

Notation: size([ℤ1 .. ℤn]) ≝ n

Todo: store is xs

Todo: store$push(T) returns ℕ

Todo: store$push(T) throws Symbol

Todo: store$clear

Characters: $withResult

Define $withResult(ℤ) returns ℕ:
A fact ℤ + 1 ≡ ℤ'
B action store$push(item(ℤ')) returns ℕ

Define $withResult(ℤ) throws Symbol:
A fact ℤ + 1 ≡ ℤ'
B action store$push(item(ℤ')) throws Symbol

Characters: existsRev

Terminology existsRev([ℤ1 .. ℤn]):
A fact rev([ℤ1 .. ℤn]) ≡ xs''
A fact store is xs''

Characters: exists2Rev

Terminology exists2Rev(xs'):
A fact rev(xs') ≡ xs'''
A fact store is xs'''

Story: //sums in the arguments
A fact store is xs
A fact rev([ℤ]) ≡ xs
A fact size([ℤ1 .. ℤn]) ≡ ℕ
A fact ℕ + 1 ≡ ℕ'
B action $withResult(ℤ) returns ℕ'
C after existsRev([ℤ1 .. ℤn])
D action store$clear
E after not(store is rev([_ℤ]))
E after exists2Rev(xs')

Characters: $with2Result

Define $with2Result(ℤ) returns ℕ':
A fact ℤ * 2 ≡ ℤ'
B action store$push(item(ℤ')) returns ℕ'

Define $with2Result(ℤ) throws Symbol:
A fact ℤ * 2 ≡ ℤ'
B action store$push(item(ℤ')) throws Symbol

Terminology exists(ℤ):
A fact store$push(item(ℤ')) returns ℕ
A fact ℤ * 2 ≡ ℤ'
A fact ℕ + 1 ≡ ℕ'
A fact rev([ℤ]) ≡ xs
B action $with2Result(ℤ) returns ℕ'
C fact store is xs

Characters: $with3Result

Define $with3Result(ℤ) returns Symbol':
A fact ℤ + 1 ≡ ℤ'
B action store$push(item(ℤ')) returns Symbol'

Define $with3Result(ℤ) throws Symbol'':
A fact ℤ + 1 ≡ ℤ'
B action store$push(item(ℤ')) throws Symbol''

Characters: with3ResultThrows

Terminology with3ResultThrows(ℤ):
A fact $with3Result(ℤ) throws Symbol

Aim Story:
A action $with3Result(ℤ) throws Symbol
B after Symbol = 3

Aim Story:
A action $none
B after with3ResultThrows(ℤ)

Characters: $with4Result

Define $with4Result(ℤ1) returns ℕ:
A fact ℤ1 + 1 ≡ ℤ'
B action store$push(item(ℤ')) returns ℕ

Define $with4Result(ℤ1) throws Symbol:
A fact ℤ1 + 1 ≡ ℤ'
B action store$push(item(ℤ')) throws Symbol

Characters: $with5Result

Define $with5Result(ℤ1) returns ℕ':
A fact ℤ1 + 1 ≡ ℤ''
B action store$push(item(ℤ'')) returns ℕ'

Define $with5Result(ℤ1) throws Symbol':
A fact ℤ1 + 1 ≡ ℤ''
B action store$push(item(ℤ'')) throws Symbol'

Story:
A fact ℤ1 + 2 ≡ ℕ
A fact ℤ1 + 2 ≡ ℕ'
B action $with4Result(ℤ1) returns ℕ
C action $with5Result(ℤ1) returns ℕ'
""", """
Characters: $x, is, rev, size, add, $push, $clear, item, exists

NonTerminals: xs, T

Modules: store

Grammar:
xs ::= [ℤ1 .. ℤn]
T ::= item(ℤ)

Signature: rev(xs) ≝ xs'

Notation: rev([ℤ]) ≝ [ℤ]

Signature: size(xs) ≝ ℕ

Notation: size([ℤ1 .. ℤn]) ≝ n

Todo: store is xs

Todo: store$push(T) returns ℕ

Todo: store$push(T) throws Symbol

Todo: store$clear

Story: //sums in the arguments
A fact store is rev([ℤ])
B action store$push(item(ℤ + 1)) returns size([ℤ1 .. ℤn]) + 1
C after store is rev([ℤ1 .. ℤn])
D action store$clear
E after not(store is rev([_ℤ]))
E after store is rev(xs')

Terminology exists(ℤ):
A fact store$push(item(ℤ * 2)) returns ℕ
B action store$push(item(ℤ * 2)) returns ℕ + 1
C fact store is rev([ℤ])

Aim Story:
A action require store$push(item(ℤ + 1)) throws Symbol
B after Symbol = 3

Story:
A action store$push(item(ℤ1 + 1)) returns ℤ1 + 2
B action store$push(item(ℤ1 + 1)) returns ℤ1 + 2
"""); }
  @Test void anIndexSelectsAnElementOfTheStory(){ desugared("""
Characters: $x,is,next,set,get

NonTerminals: a,xs

Signature a: Character1 .. Charactern

Notation: ℕ

Signature xs: Character1 .. Charactern

Notation: [a1 .. an]

Signature: next(a) ≝ a'

Notation: next(ℕ) ≝ a where:
- ℕ + 1 ≡ a

Todo: $x is xs

Todo: set(a) returns done

Characters: $withNext

Define $withNext(a') returns Symbol:
A fact next(a') ≡ a''
B action set(a'') returns Symbol

Characters: existsNext

Terminology existsNext([a1 .. an],a''):
A fact next(a'') ≡ a'''
A fact $x is [a1 .. an a''']

Story:
A fact $x is [a1 .. an]
B action $withNext(ak) returns done
C after existsNext([a1 .. an],ak)
D action $none
E after next(ak) ≡ an

Story:
A fact $x is [a1 .. an]
B action $none
C after next(ak) ≡ an
""", """
Characters: $x, is, next, set, get

NonTerminals: a, xs

Grammar:
a ::= ℕ
xs ::= [a1 .. an]

Signature: next(a) ≝ a'

Notation: next(ℕ) ≝ ℕ + 1

Todo: $x is xs

Todo: set(a) returns done

Story:
A fact $x is [a1 .. an]
B action set(next(ak)) returns done
C after $x is [a1 .. an next(ak)]
D require next(ak) ≡ an

Story:
A fact $x is [a1 .. an]
B require next(ak) ≡ an
"""); }
  @Test void wildcardsInTheHeadOfADefineAndOfATerminology(){ desugared("""
Modules: os

Characters: .newer,yes,isAny

Todo: os.all(ℕ) returns ℕ'

Characters: .all

Terminology isAny(ℕ,ℕ'):
A fact ℕ > 3 holds

Define os.newer(ℕ,ℕ'',ℕ''') returns yes:
A fact isAny(ℕ,ℕ'''')
A fact os.all(ℕ) returns ℕ'
""", """
Modules: os

Characters: .newer, yes, isAny

Todo: os.all(ℕ) returns ℕ'

Characters: .all

Terminology isAny(ℕ,_ℕ):
A fact ℕ > 3 holds

Define os.newer(ℕ,_ℕ,_ℕ) returns yes:
A fact isAny(ℕ,_ℕ)
A fact os.all(ℕ) returns ℕ'
"""); }
}
