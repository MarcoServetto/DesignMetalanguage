package forms;

import org.junit.jupiter.api.Test;

///Conditions of the well formedness that need what they define.
public final class CircularTest extends testUtils.FormsTestBase{
  @Test void aConditionAboutItsOwnNonterminal(){ fail("""
In file: a.design

013| Well formedness:
014| in Map ::= map(Str1 .. Strn) : not(twice(map(Str1 .. Strn)) holds)
   |                                    ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Well formedness section
This condition is circular.
It has the form of the "Signature" "twice(Map) holds" at "a.design" line 9 only when "map(Str1 .. Strn)" has the form "Map", but this line decides when that text has the form "Map".
Write a "Signature" about the parts of "map(Str1 .. Strn)", or about any "Symbol".
Error Circular
""", """
Characters: map, twice, fits

NonTerminals: Map, Strs

Grammar:
Strs ::= Str1 .. Strn
Map ::= map(Str1 .. Strn)

Signature: twice(Map) holds

Notation: twice(map(Strs Str Strs' Str Strs'')) holds

Well formedness:
in Map ::= map(Str1 .. Strn) : not(twice(map(Str1 .. Strn)) holds)
"""); }
  @Test void aConditionThatNothingSatisfies(){ fail("""
In file: a.design

013| Well formedness:
014| in Slot ::= slot(ℕ,ℕ') : fits(slot(ℕ,ℕ')) holds or ℕ = 0
   |                          ^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Well formedness section
This condition is circular.
It has the form of the "Signature" "fits(Slot) holds" at "a.design" line 8 only when "slot(ℕ,ℕ')" has the form "Slot", but this line decides when that text has the form "Slot".
Write a "Signature" about the parts of "slot(ℕ,ℕ')", or about any "Symbol".
Error Circular
""", """
Characters: slot, fits

NonTerminals: Slot

Grammar:
Slot ::= slot(ℕ,ℕ')

Signature: fits(Slot) holds

Notation: fits(slot(ℕ,ℕ')) holds where:
- ℕ < ℕ' holds

Well formedness:
in Slot ::= slot(ℕ,ℕ') : fits(slot(ℕ,ℕ')) holds or ℕ = 0
"""); }
  @Test void aConditionAboutItsOwnListInsideBrackets(){ fail("""
In file: a.design

012| Well formedness:
013| in Strs ::= Str1 .. Strn : not(twice([Str1 .. Strn]) holds)
   |                                ^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Well formedness section
This condition is circular.
It has the form of the "Signature" "twice([Strs]) holds" at "a.design" line 8 only when "Str1 .. Strn" has the form "Strs", but this line decides when that text has the form "Strs".
Write a "Signature" about the parts of "Str1 .. Strn", or about any "Symbol".
Error Circular
""", """
Characters: twice

NonTerminals: Strs

Grammar:
Strs ::= Str1 .. Strn

Signature: twice([Strs]) holds

Notation: twice([Str1 .. Strn Str Str'1 .. Str'm Str Str''1 .. Str''k]) holds

Well formedness:
in Strs ::= Str1 .. Strn : not(twice([Str1 .. Strn]) holds)
"""); }
  @Test void conditionsAboutThePartsOfAProduction(){ ok("""
Characters: map, twice, fits

NonTerminals: Map, Strs

Grammar:
Strs ::= Str1 .. Strn
Map ::= map(Str1 .. Strn)

Signature: twice(Strs) holds

Notation: twice(Strs Str Strs' Str Strs'') holds

Signature: fits(Symbol) holds

Notation: fits(map(Str1 .. Strn)) holds where:
- n < 9 holds

Well formedness:
in Map ::= map(Str1 .. Strn) : not(twice(Str1 .. Strn) holds)
in Map ::= map(Str1 .. Strn) : fits(map(Str1 .. Strn)) holds
"""); }
  @Test void aConditionAboutAnOtherProductionInsideTheText(){ ok("""
Characters: leaf, node, deep

NonTerminals: Tree

Grammar:
Tree ::= leaf | node(Tree)

Signature: deep(Tree) holds

Notation: deep(node(node(Tree))) holds

Well formedness:
in Tree ::= node(Tree) : not(deep(Tree) holds)
"""); }
  @Test void aProductionWithAnExcludedCharacter(){ fail("""
In file: a.design

012| Well formedness:
013| in Name ::= Str : Str ≠ ""
014| in Name ::= Str : good(Str) holds
   |                   ^^^^^^^^^^^^^^^

While inspecting the Well formedness section
This condition is circular.
It has the form of the "Signature" "good(Name) holds" at "a.design" line 8 only when "Str" is a "Name", but this line says when "Str" is a "Name".
Write a "Signature" about the parts of "Str", or about any "Symbol".
Error Circular
""", """
Characters: good

NonTerminals: Name

Grammar:
Name ::= Str

Signature: good(Name) holds

Notation: good("a") holds

Well formedness:
in Name ::= Str : Str ≠ ""
in Name ::= Str : good(Str) holds
"""); }
  @Test void aConditionAboutTheSymbolOfARecursiveProduction(){ ok("""
Characters: dir, twice

NonTerminals: Dir

Grammar:
Dir ::= dir(Str,[Dir1 .. Dirn])

Signature: twice(Symbol) holds

Notation: twice(dir(Str,[Dir Dir])) holds

Well formedness:
in Dir ::= dir(Str,[Dir1 .. Dirn]) : not(twice(dir(Str,[Dir1 .. Dirn])) holds)
"""); }
  @Test void aConditionThatNeedsASmallerTextOfTheProduction(){ ok("""
Characters: node, leaf, ok

NonTerminals: Tree

Grammar:
Tree ::= leaf | node(Tree,ℕ)

Signature: ok(Symbol,Tree) holds

Notation: ok(node(Tree,ℕ),node(Tree,0)) holds where:
- ℕ < 9 holds

Well formedness:
in Tree ::= node(Tree,ℕ) : ℕ = 0 or ok(node(Tree,ℕ),node(Tree,0)) holds
"""); }
  @Test void aConditionAboutThePartsOfTheParts(){ ok("""
Characters: z, s, deep

NonTerminals: Nat

Grammar:
Nat ::= z | s(Nat)

Signature: deep(s(s(Nat))) holds

Notation: deep(s(s(Nat))) holds

Well formedness:
in Nat ::= s(Nat) : not(deep(s(Nat)) holds)
"""); }
}
