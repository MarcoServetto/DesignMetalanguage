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
That "{pen,pen}" is of form "Items" depends on its own negation, so it is neither true nor false.
Error Paradox
""", """
Characters: twice

NonTerminals: Item, Items

Grammar:
pen, cup in Item
Items ::= {Item1 ,.., Itemn}

Well formedness:
in Items ::= {Item1 ,.., Itemn} : not(twice({Item1 ,.., Itemn}) holds)

Signature: twice(Items) holds

Notation: twice({Item,Item}) holds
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
  @Test void twoResults(){ ok("""
In file: a.design

008| Signature: pick(Item,Item') ≝ Item''
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Signature section
"pick(Item1,Item2)" is equal to "Item1" and to "Item2".
The design gives no name to "Item1", "Item2": any other character of the same nonterminal gives the same result.
Warning ManyResults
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
1 Story is not checked: only the Stories about Notations are.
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
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
"Job'" occurs only in "not(Job ~> Job' holds)".
One "Job'" for which this condition is true is enough. With "_Job" the condition must be true for every "Job".
Warning OnlyInNot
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

005| Grammar:
   | ^^^^^^^^

While inspecting the Grammar section
"Items" occurs only in "not(twice(Items) holds)".
One "Items" for which this condition is true is enough. With "_Items" the condition must be true for every "Items".
Warning OnlyInNot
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
}
