package model;

///The common preface. The comments stand for the infinite families that parser.Lexer reads directly.
public final class Preface{
  public static final Source source= Source.of("common preface", """
Characters: holds, ≝, ≡, ∈, ∉, ⊆, ∖, <, >, ≤, ≥, →, succ, @, +, -, *, /

Characters: (, ), [, ], {, }, ;

Characters: //also includes the comma character

Characters: //also includes all numbers: 0,1,-1,2,-2,3,-3, ...

Characters: //also includes all unicode strings as literals: "", "a", "b", ...

Characters: .chars, typed, .str, .ℤ, interchangeable

NonTerminals: Character, UnicodeC, TypedStr, Symbol, Symbols, Set, ℕ, ℤ, Str

NonTerminals: n,m,k,i,j

// ℕ holds all natural numbers, ℤ all integers, Str all Unicode strings, Character any character

Grammar:
n ::= ℕ
m ::= ℕ
k ::= ℕ
i ::= ℕ
j ::= ℕ

Grammar:
Symbol ::= Character \\
  | ( Symbols ) \\
  | [ Symbols ] \\
  | { Symbols } \\
  | () | [] | {} \\
  | Symbol Symbol'
Symbols ::= Symbol \\
  | Symbol , Symbols \\
  | Symbol ; Symbols

Well formedness:
in Symbol ::= Character : Character ≠ (
in Symbol ::= Character : Character ≠ )
in Symbol ::= Character : Character ≠ [
in Symbol ::= Character : Character ≠ ]
in Symbol ::= Character : Character ≠ {
in Symbol ::= Character : Character ≠ }
in Symbol ::= Character : Character ≠ ,
in Symbol ::= Character : Character ≠ ;
in Symbol ::= Character : Character ≠ ≝
in Symbol ::= Character : Character ≠ ≡
in Symbol ::= Character : Character ≠ holds

Signature: succ(ℤ,ℤ') holds
// The inductively defined set contains the following texts, one for
// each integer, with the second argument one greater than the first:
// Integer: 0                1                -1
// Text:    succ(0,1) holds  succ(1,2) holds  succ(-1,0) holds
// Integer: 2                -2                ...
// Text:    succ(2,3) holds  succ(-2,-1) holds  ...

Signature: ℤ < ℤ' holds

Notation: ℤ < ℤ' holds where:
- succ(ℤ,ℤ') holds

Notation: ℤ < ℤ'' holds where:
- ℤ < ℤ' holds
- succ(ℤ',ℤ'') holds

Signature: ℤ > ℤ' holds

Notation: ℤ > ℤ' holds where:
- ℤ' < ℤ holds

Signature: ℤ ≥ ℤ' holds

Notation: ℤ ≥ ℤ' holds where:
- ℤ > ℤ' holds

Notation: ℤ ≥ ℤ holds

Signature: ℤ ≤ ℤ' holds

Notation: ℤ ≤ ℤ' holds where:
- ℤ < ℤ' holds

Notation: ℤ ≤ ℤ holds

Grammar:
Set ::= { Symbol1 ,.., Symboln }

Signature: Symbol ∈ Set holds

Notation: Symbol ∈ { Symbol1 ,.., Symboln } holds where:
- Symbol = Symbol1 or..or Symbol = Symboln

Signature: Symbol ∉ Set holds

Notation: Symbol ∉ { Symbol1 ,.., Symboln } holds where:
- Symbol ≠ Symbol1
- ..
- Symbol ≠ Symboln

Signature: Symbol ∈ ∉ Symbol', Set holds

Notation: Symbol ∈ ∉ Symbol', Set holds where:
- Symbol ∈ Symbol' holds
- Symbol ∉ Set holds

Signature: @Symbol ≝ Set

Notation: @Symbol ≝ {Symbol1 ,.., Symboln} where:
- Symbol1 ∈ Symbol holds
- ..
- Symboln ∈ Symbol holds
- not(_Symbol ∈ ∉ Symbol, {Symbol1 ,.., Symboln} holds)

Signature: Set ⊆ Set' holds

Notation: Set ⊆ Set' holds where:
- forall Symbol ∈ Set, Symbol ∈ Set' holds

Signature: Set ∖ Set' ≝ Set''

Notation: Set ∖ Set' ≝ Set'' where:
- Set'' ⊆ Set holds
- forall Symbol ∈ Set'', Symbol ∉ Set' holds
- forall Symbol ∈ Set, Symbol ∈ Set' holds or Symbol ∈ Set'' holds

Signature: Symbol ≝ Symbol'

Signature: Symbol ≡ Symbol'

Notation: Symbol ≡ Symbol' where:
- Symbol ≝ Symbol'

Notation: Symbol ≡ Symbol //reflexivity

Notation: Symbol ≡ Symbol' where: //symmetry
- Symbol' ≡ Symbol

Notation: Symbol ≡ Symbol'' where: //transitivity
- Symbol ≡ Symbol'
- Symbol' ≡ Symbol''

Signature: ℤ1 + ℤ2 ≝ ℤ3

Notation: ℤ + 0 ≝ ℤ

Notation: ℤ1 + ℤ4 ≝ ℤ5 where:
- ℤ1 + ℤ2 ≡ ℤ3
- succ(ℤ2,ℤ4) holds
- succ(ℤ3,ℤ5) holds

Notation: ℤ1 + ℤ4 ≝ ℤ5 where:
- ℤ1 + ℤ2 ≡ ℤ3
- succ(ℤ4,ℤ2) holds
- succ(ℤ5,ℤ3) holds

Signature: ℤ1 - ℤ2 ≝ ℤ3

Notation: ℤ1 - ℤ2 ≝ ℤ3 where:
- ℤ3 + ℤ2 ≡ ℤ1

Signature: ℤ1 * ℤ2 ≝ ℤ3

Notation: 0 * ℤ ≝ 0

Notation: ℤ1 + 1 * ℤ2 ≝ ℤ2 + ℤ3 where:
- ℤ1 * ℤ2 ≡ ℤ3

Notation: ℤ1 - 1 * ℤ2 ≝ ℤ3 - ℤ2 where:
- ℤ1 * ℤ2 ≡ ℤ3

Signature: ℤ1 / ℤ2 ≝ ℤ3

Notation: ℤ1 * ℤ2 / ℤ2 ≝ ℤ1 where:
- ℤ2 ≠ 0

Signature: interchangeable(Symbol,Symbol') holds

Notation: interchangeable(Symbol,Symbol) holds //reflexivity

Notation: interchangeable(Symbol,Symbol') holds where: //symmetry
- interchangeable(Symbol',Symbol) holds

Notation: interchangeable(Symbol,Symbol'') holds where: //transitivity
- interchangeable(Symbol,Symbol') holds
- interchangeable(Symbol',Symbol'') holds

Notation: interchangeable(Symbol,Symbol') holds where: //parts
- Symbol = Character1 .. Charactern Symbol1 Character'1 .. Character'm
- Symbol' = Character1 .. Charactern Symbol2 Character'1 .. Character'm
- interchangeable(Symbol1,Symbol2) holds

Notation: interchangeable(Set,Set') holds where:
- Set ⊆ Set' holds
- Set' ⊆ Set holds

//UnicodeC holds all Str values of exactly one Unicode code point

Grammar:
TypedStr ::= UnicodeC1 .. UnicodeCn

Signature: Character.chars ≝ [TypedStr]
// For each named character we use the code points of its spelling.
// For Str we use the code points of its contents;
// for ℤ we use its decimal representation.

Signature: typed(Symbols) ≝ [TypedStr]

Notation: typed(Symbol) ≝ [TypedStr] where:
- Symbol = Character
- Character.chars ≝ [TypedStr]

Notation: typed(()) ≝ [TypedStr1 TypedStr2] where:
- (.chars ≝ [TypedStr1]
- ).chars ≝ [TypedStr2]

Notation: typed([]) ≝ [TypedStr1 TypedStr2] where:
- [.chars ≝ [TypedStr1]
- ].chars ≝ [TypedStr2]

Notation: typed({}) ≝ [TypedStr1 TypedStr2] where:
- {.chars ≝ [TypedStr1]
- }.chars ≝ [TypedStr2]

Notation: typed((Symbols)) ≝ [TypedStr1 TypedStr2 TypedStr3] where:
- (.chars ≝ [TypedStr1]
- typed(Symbols) ≡ [TypedStr2]
- ).chars ≝ [TypedStr3]

Notation: typed([Symbols]) ≝ [TypedStr1 TypedStr2 TypedStr3] where:
- [.chars ≝ [TypedStr1]
- typed(Symbols) ≡ [TypedStr2]
- ].chars ≝ [TypedStr3]

Notation: typed({Symbols}) ≝ [TypedStr1 TypedStr2 TypedStr3] where:
- {.chars ≝ [TypedStr1]
- typed(Symbols) ≡ [TypedStr2]
- }.chars ≝ [TypedStr3]

Notation: typed(Symbol'') ≝ [TypedStr TypedStr'] where:
- Symbol'' = Symbol Symbol'
- typed(Symbol) ≡ [TypedStr]
- typed(Symbol') ≡ [TypedStr']

Notation: typed(Symbols') ≝ [TypedStr1 TypedStr2 TypedStr3] where:
- Symbols' = Symbol , Symbols
- typed(Symbol) ≡ [TypedStr1]
- ,.chars ≝ [TypedStr2]
- typed(Symbols) ≡ [TypedStr3]

Notation: typed(Symbols') ≝ [TypedStr1 TypedStr2 TypedStr3] where:
- Symbols' = Symbol ; Symbols
- typed(Symbol) ≡ [TypedStr1]
- ;.chars ≝ [TypedStr2]
- typed(Symbols) ≡ [TypedStr3]

Signature: [TypedStr].str ≝ Str

Notation: [TypedStr].str ≝ Str where:
- typed(Str) ≡ [TypedStr]

Signature: [TypedStr].ℤ ≝ ℤ

Notation: [TypedStr].ℤ ≝ ℤ where:
- typed(ℤ) ≡ [TypedStr]

Characters: returns,throws,done,$none,hasOutcome,isTrue,equiv,oneOf

Define $none:
A fact 0 = 0

Terminology hasOutcome(Symbol):
A fact Symbol returns _Symbol

Terminology hasOutcome(Symbol):
A fact Symbol throws _Symbol

Terminology isTrue(Symbol):
A fact Symbol holds

Terminology equiv(Symbol,Symbol'):
A fact Symbol ≡ Symbol'

Terminology oneOf Set:
A fact Symbol ∈ Set holds
A fact Symbol

Story:
A fact typed(Symbols) ≡ [TypedStr]
A fact typed(Symbols) ≡ [TypedStr']
B require TypedStr = TypedStr'

Story:
A fact Character.chars ≝ [TypedStr]
A fact Character.chars ≝ [TypedStr']
B require TypedStr = TypedStr'

Story:
A fact ℤ ≡ ℤ'
B require ℤ = ℤ'

Story:
A fact Str ≡ Str'
B require Str = Str'

Story:
A fact Symbol ≝ Symbol'
A fact Symbol ≝ Symbol''
B require interchangeable(Symbol',Symbol'') holds
""");
}
