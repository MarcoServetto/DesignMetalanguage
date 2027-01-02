package examples;

import org.junit.jupiter.api.Test;

public final class WarningsTest extends testUtils.ExamplesTestBase{
  @Test void aRuleThatNeverApplies(){ ok("""
In file: a.design

005| Notation: isSmall(ℕ) holds where:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
No example of this "Notation" was found.
Warning NoExample
""", """
Characters: isSmall

Signature: isSmall(ℕ) holds

Notation: isSmall(ℕ) holds where:
- ℕ < 0 holds
"""); }
  @Test void aParadox(){ fail("""
In file: a.design

005| Grammar:
   | ^^^^^^^^

While inspecting the Grammar section
That "{Item1,Item1}" is of form "Items" depends on its own negation, so it is neither true nor false.
Error Paradox
""", """
Characters: twice

NonTerminals: Item, Items

Grammar:
pen, cup in Item
Items ::= {Item1 ,.., Itemn}

Well formedness:
in Items ::= {Item1 ,.., Itemn} : not(twice({Item1 ,.., Itemn}) holds)

Signature: twice(Symbol) holds

Notation: twice(Items) holds where:
- Items = {Item,Item}
"""); }
  @Test void aPremiseThatNoNotationConcludes(){ ok("""
In file: a.design

014| Notation: isGreen(Color) holds where:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
No example of this "Notation" was found.
Warning NoExample
""", """
Characters: isRed, isGreen

NonTerminals: Color

Grammar:
red, green in Color

Signature: isRed(Color) holds

Notation: isRed(red) holds

Signature: isGreen(Color) holds

Notation: isGreen(Color) holds where:
- isRed(Color) holds
- Color ≠ red
"""); }
  @Test void twoResults(){ fail("""
In file: common preface

288| Story: //the same input never has different results
   | ... 2 lines ...
291| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- "pick(cup,pen) ≝ pen", of "a.design" line 12
- "pick(cup,pen) ≝ cup", of "a.design" line 10
"interchangeable(pen,cup) holds" does not hold.
Error BrokenStory
""", """
Characters: pick

NonTerminals: Item

Grammar:
pen, cup in Item

Signature: pick(Item,Item') ≝ Item''

Notation: pick(Item,Item') ≝ Item

Notation: pick(Item,Item') ≝ Item'
"""); }
  @Test void aSignatureWithNoNotationIsNotARuleWithNoExample(){ ok("""
1 Story is not checked here: examples.Runs checks the Stories with actions.
""", """
Characters: isBlank, isWord

Signature: isBlank(UnicodeC) holds

Signature: isWord([UnicodeC]) holds

Notation: isWord([UnicodeC]) holds where:
- not(isBlank(UnicodeC) holds)

Story:
A fact isWord([UnicodeC]) holds
B require UnicodeC = "a"
"""); }
  @Test void aMetavariableOnlyInsideNot(){ ok("""
In file: a.design

014| Notation: isStuck(Job) holds where:
015| - not(Job ~> Job' holds)
   |              ^^^^

While inspecting the Notation section
"Job'" occurs only inside this "not(..)", so one "Job" for which the text does not hold is enough.
If the text must hold for no "Job", write "_Job".
Warning AnyText
""", """
Characters: isStuck, ~>, queued, finished

NonTerminals: Job

Grammar:
Job ::= queued | finished

Signature: Job ~> Job' holds

Notation: queued ~> finished holds

Signature: isStuck(Job) holds

Notation: isStuck(Job) holds where:
- not(Job ~> Job' holds)
"""); }
  @Test void aWellFormednessAboutAnyText(){ ok("""
In file: a.design

009| Well formedness:
010| in Items ::= {Item1 ,.., Itemn} : not(twice(Items) holds)
   |                                             ^^^^^

While inspecting the Well formedness section
"Items" occurs only inside this "not(..)", so one "Items" for which the text does not hold is enough.
If the text must hold for no "Items", write "_Items".
Warning AnyText
""", """
Characters: twice

NonTerminals: Item, Items

Grammar:
pen, cup in Item
Items ::= {Item1 ,.., Itemn}

Well formedness:
in Items ::= {Item1 ,.., Itemn} : not(twice(Items) holds)

Signature: twice(Items) holds

Notation: twice({Item,Item}) holds
"""); }
  @Test void aMetavariableOnlyOnce(){ ok("""
In file: a.design

018| Notation: State ~>> State'' holds where:
019| - State ~> State' holds
   |            ^^^^^^

While inspecting the Notation section
"State'" occurs only here, so any "State" is accepted.
If this is on purpose, write "_State".
Warning AnyText
""", """
Characters: ~>, ~>>

NonTerminals: State

Grammar:
start, middle, end in State

Signature: State ~> State' holds

Notation: start ~> middle holds

Notation: middle ~> end holds

Signature: State ~>> State' holds

Notation: State ~>> State holds

Notation: State ~>> State'' holds where:
- State ~> State' holds
- State ~>> State'' holds
"""); }
  @Test void aMetavariableOnlyInTheResult(){ fail("""
In file: a.design

010| Notation: sub(α,τ,α) ≝ τ'
   |                        ^^

While inspecting the Notation section
"τ'" occurs only in the result, so any "τ" is a result.
If this is on purpose, write "_τ".
Warning AnyText

In file: common preface

288| Story: //the same input never has different results
   | ... 2 lines ...
291| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- "sub(α4,α4,α4) ≝ α3", of "a.design" line 10
- "sub(α4,α4,α4) ≝ α2", of "a.design" line 10
"interchangeable(α3,α2) holds" does not hold.
"α2", "α3", "α4" are characters with no name in the design: any other one of the same nonterminal gives the same result.
Error BrokenStory
""", """
Characters: ⇒, sub

NonTerminals: τ, α

Grammar:
τ ::= α | (τ ⇒ τ')

Signature: sub(α,τ,τ') ≝ τ''

Notation: sub(α,τ,α) ≝ τ'

Notation: sub(α,τ,α') ≝ α' where:
- α ≠ α'

Notation: sub(α,τ,(τ' ⇒ τ'')) ≝ (sub(α,τ,τ') ⇒ sub(α,τ,τ''))
"""); }
  @Test void aNotationWithALongResult(){ ok("""

""", """
Characters: names

Signature: names ≝ Set

Notation: names ≝ {"n1","n2","n3","n4","n5","n6","n7","n8","n9","n10","n11","n12","n13","n14","n15","n16","n17","n18","n19","n20","n21","n22","n23","n24","n25","n26","n27","n28","n29","n30","n31","n32","n33","n34","n35","n36","n37","n38","n39","n40","n41","n42","n43","n44","n45","n46","n47","n48","n49","n50","n51","n52","n53","n54","n55","n56","n57","n58","n59","n60"}
"""); }
  @Test void aWildcardInTheHeadOfADefine(){ ok("""

""", """
Modules: os

Characters: .newer, yes, no

Define os.newer(ℕ,_ℕ) returns yes:
A fact ℕ > 3 holds

Define os.newer(ℕ,_ℕ) returns no:
A fact ℕ ≤ 3 holds
"""); }
  @Test void anExampleOnlyInAStory(){ ok("""
a.design line 27: holds.
""", """
Characters: value, isBig

NonTerminals: X, Xs

Grammar:
a, b in X
Xs ::= X1 .. Xn

Signature: value([Xs]) ≝ ℕ

Notation: value([]) ≝ 0

Notation: value([a Xs]) ≝ ℕ' where:
- value([Xs]) ≝ ℕ
- ℕ' ≡ ℕ + ℕ

Notation: value([b Xs]) ≝ ℕ' where:
- value([Xs]) ≝ ℕ
- ℕ'' ≡ ℕ + ℕ
- ℕ' ≡ ℕ'' + 1

Signature: isBig([Xs]) holds

Notation: isBig([Xs]) holds where:
- value([Xs]) ≝ 700001

Story:
A require isBig([b a a a a b b a a b b b a b a b a b a b]) holds
"""); }
  @Test void aProductionWithTheSameMetavariableTwice(){ ok("""
In file: a.design

011| Notation: isMixed(pair(Color,Color')) holds where:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
No example of this "Notation" was found.
Warning NoExample

In file: a.design

005| Grammar:
006| red, blue in Color
007| Pair ::= pair(Color,Color)
   |                     ^^^^^

While inspecting the Grammar section
"Color" occurs twice in this production, so both must be the same text.
If this is on purpose, write "Color'" and a "Well formedness" line with "Color = Color'".
Warning AnyText
""", """
Characters: pair, isMixed

NonTerminals: Color, Pair

Grammar:
red, blue in Color
Pair ::= pair(Color,Color)

Signature: isMixed(Pair) holds

Notation: isMixed(pair(Color,Color')) holds where:
- Color ≠ Color'
"""); }
}
