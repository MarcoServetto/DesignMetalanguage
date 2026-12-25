package forms;

import org.junit.jupiter.api.Test;

public final class PrintDesugaredTest extends testUtils.FormsTestBase{
  @Test void replacementOnTheLeftAndOnTheRight(){ desugared("""
Characters: ×

Signature: ℤ1 × ℤ2 ≝ ℤ3

Notation: ℤ' × ℤ2 ≝ ℤ'' where:
- ℤ1 × ℤ2 ≡ ℤ3
- ℤ1 + 1 ≡ ℤ'
- ℤ2 + ℤ3 ≡ ℤ''
""", """
Characters: ×

Signature: ℤ1 × ℤ2 ≝ ℤ3

Notation: ℤ1 + 1 × ℤ2 ≝ ℤ2 + ℤ3 where:
- ℤ1 × ℤ2 ≡ ℤ3
"""); }
  @Test void forallIsASequence(){ desugared("""
Characters: small

Signature: small(Set) holds

Notation: small(Set) holds where:
- Set = {ℤ1 ,.., ℤn}
- ℤ1 < 10 holds
- ..
- ℤn < 10 holds
""", """
Characters: small

Signature: small(Set) holds

Notation: small(Set) holds where:
- forall ℤ ∈ Set, ℤ < 10 holds
"""); }
  @Test void oneNotationForEachAlternative(){ desugared("""
Characters: near,far

Signature: near(ℤ) holds

//about
Notation: near(ℤ) holds where: //twice
- ℤ = 1
- ℤ < 5 holds //limit

Notation: near(ℤ) holds where:
- ℤ = 1
- ℤ < 6 holds //limit

Notation: near(ℤ) holds where:
- ℤ = 2
- ℤ < 5 holds //limit

Notation: near(ℤ) holds where:
- ℤ = 2
- ℤ < 6 holds //limit
""", """
Characters: near,far

Signature: near(ℤ) holds

//about
Notation: near(ℤ) holds where: //twice
- ℤ = 1 or ℤ = 2
- ℤ < 5 holds or ℤ < 6 holds //limit
"""); }
  @Test void wildcardsAreNewMetavariables(){ desugared("""
Characters: pair,first

Signature: first(Symbol) ≝ Symbol'

Notation: first(pair(Symbol,Symbol')) ≝ Symbol
""", """
Characters: pair,first

Signature: first(Symbol) ≝ Symbol'

Notation: first(pair(Symbol,_Symbol)) ≝ Symbol
"""); }
  @Test void grammarsAreSignatures(){ desugared("""
Characters: λ,.,duplicate

NonTerminals: e,x,xs

Grammar:
a,b in x

Signature e: Character1 .. Charactern

Notation: x

Notation: λ xs.e. where:
- not(duplicate(xs) holds)

Notation: e(e1 .. en)

Signature xs: Character1 .. Charactern

Notation: x1 .. xn

Signature: duplicate(xs) holds

Notation: duplicate(xs x xs' x xs'') holds
""", """
Characters: λ,.,duplicate

NonTerminals: e,x,xs

Grammar:
a,b in x
e ::= x | λ xs.e. | e(e1 .. en)
xs ::= x1 .. xn

Signature: duplicate(xs) holds

Notation: duplicate(xs x xs' x xs'') holds

Well formedness:
in e ::= λ xs.e. : not(duplicate(xs) holds)
"""); }
  @Test void requireIsAnActionAndAfterLines(){ desugared("""
Characters: hasSize

Terminology Str hasSize ℕ:
A fact ℕ = 1

Story:
A fact Str hasSize ℕ
A fact Str hasSize ℕ'
B action $none
C after ℕ = ℕ' //one size
C after ℕ ≠ 7
""", """
Characters: hasSize

Terminology Str hasSize ℕ:
A fact ℕ = 1

Story:
A fact Str hasSize ℕ
A fact Str hasSize ℕ'
B require ℕ = ℕ' //one size
B require ℕ ≠ 7
"""); }
  @Test void propagateIsOneDefineForEachError(){ desugared("""
Characters: $readFile,$writeFile,$copy,missing

Modules: fs

Todo: fs$readFile(Str) returns Str'

Todo: fs$readFile(Str) throws Symbol

Todo: fs$writeFile(Str,Str') returns done

Todo: fs$writeFile(Str,Str') throws Symbol

Define fs$copy(Str,Str') returns done:
A action fs$readFile(Str) returns Str''
B action fs$writeFile(Str',Str'') returns done

Define fs$copy(Str,Str') throws Symbol:
A action fs$readFile(Str) throws Symbol

Define fs$copy(Str,Str') throws missing:
A fact not(hasOutcome(fs$readFile(Str)))

Define fs$copy(Str,Str') throws Symbol':
A action fs$readFile(Str) returns Str''
B action fs$writeFile(Str',Str'') throws Symbol'
""", """
Characters: $readFile,$writeFile,$copy,missing

Modules: fs

Todo: fs$readFile(Str) returns Str'

Todo: fs$readFile(Str) throws Symbol

Todo: fs$writeFile(Str,Str') returns done

Todo: fs$writeFile(Str,Str') throws Symbol

Define fs$copy(Str,Str') returns done:
A action propagate[missing] fs$readFile(Str) returns Str''
B action propagate fs$writeFile(Str',Str'') returns done
"""); }
  @Test void actionRequireIsTwoStories(){ desugared("""
Characters: $readFile,$writeFile,$copy,missing

Modules: fs

Todo: fs$readFile(Str) returns Str'

Todo: fs$readFile(Str) throws Symbol

Todo: fs$writeFile(Str,Str') returns done

Todo: fs$writeFile(Str,Str') throws Symbol

Story:
A fact not(hasOutcome(fs$readFile("a")))
B action fs$writeFile("a","") returns done
C after fs$readFile("a") returns ""

Story:
A fact not(hasOutcome(fs$readFile("a")))
B action $none
C after hasOutcome(fs$writeFile("a",""))
C after not(fs$writeFile("a","") throws _Symbol)
""", """
Characters: $readFile,$writeFile,$copy,missing

Modules: fs

Todo: fs$readFile(Str) returns Str'

Todo: fs$readFile(Str) throws Symbol

Todo: fs$writeFile(Str,Str') returns done

Todo: fs$writeFile(Str,Str') throws Symbol

Story:
A fact not(hasOutcome(fs$readFile("a")))
B action require fs$writeFile("a","") returns done
C after fs$readFile("a") returns ""
"""); }
}
