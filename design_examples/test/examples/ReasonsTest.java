package examples;

import org.junit.jupiter.api.Test;

public final class ReasonsTest extends testUtils.ExamplesTestBase{
  @Test void allTheTextsOfASmallNonterminalAreTried(){ ok("""
a.design line 21: holds.

In file: a.design

017| Notation: isLost(Sheet) holds where:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
No example of this "Notation" was found.
Warning NoExample
""", """
Characters: a1, b1, isLost, points

NonTerminals: Cell, Sheet

Grammar:
Cell ::= a1 | b1
Sheet ::= [Cell Cell']

Signature: points(Sheet,Cell,Cell') holds

Notation: points([Cell Cell'],a1,Cell) holds

Notation: points([Cell Cell'],b1,Cell') holds

Signature: isLost(Sheet) holds

Notation: isLost(Sheet) holds where:
- not(points(Sheet,Cell,a1) holds)
- not(points(Sheet,Cell,b1) holds)

Story:
A fact Sheet = [Cell Cell']
B require not(isLost(Sheet) holds)
"""); }
  @Test void theTextThatIsNotDecided(){ ok("""
a.design line 13: not decided.
  The search could not decide if "hasLess(0) holds", of "a.design" line 8.

In file: a.design

010| Notation: hasLess(ℕ) holds where:
011| - ℕ' < ℕ holds
   |   ^^

While inspecting the Notation section
"ℕ'" occurs only here, so any "ℕ" is accepted.
If this is on purpose, write "_ℕ".
Warning AnyText
""", """
Characters: a1, b1, hasLess

NonTerminals: Cell

Grammar:
Cell ::= a1 | b1

Signature: hasLess(ℕ) holds

Notation: hasLess(ℕ) holds where:
- ℕ' < ℕ holds

Story:
A require not(hasLess(0) holds)
"""); }
  @Test void theFactThatIsNotDecided(){ ok("""
a.design line 15: no example found.
  The search could not decide if "hasLess(0) holds", of "a.design" line 10.

In file: a.design

012| Notation: hasLess(ℕ) holds where:
013| - ℕ' < ℕ holds
   |   ^^

While inspecting the Notation section
"ℕ'" occurs only here, so any "ℕ" is accepted.
If this is on purpose, write "_ℕ".
Warning AnyText
""", """
Characters: least

Signature: least(ℕ) holds

Notation: least(ℕ) holds where:
- not(hasLess(ℕ) holds)

Characters: hasLess

Signature: hasLess(ℕ) holds

Notation: hasLess(ℕ) holds where:
- ℕ' < ℕ holds

Story:
A fact least(ℕ) holds
B require ℕ = 0
"""); }
  @Test void oneNewCharacterStandsForAllTheCharactersWithNoName(){ ok("""
a.design line 22: holds.
""", """
Characters: ↦, isLost, points

NonTerminals: Cell, Sheet

Grammar:
a1, b1 in Cell
Sheet ::= [Cell ↦ Cell']

Signature: points(Sheet,Cell,Cell') holds

Notation: points([Cell ↦ Cell'],Cell,Cell') holds

Notation: points([Cell ↦ Cell'],Cell'',Cell'') holds where:
- Cell ≠ Cell''

Signature: isLost(Sheet) holds

Notation: isLost(Sheet) holds where:
- not(points(Sheet,Cell,Cell) holds)
- not(points(Sheet,Cell,a1) holds)

Story:
A require not(isLost([a1 ↦ a1]) holds)
"""); }
  @Test void nothingIsKnownAboutTheSpellingOfANewCharacter(){ ok("""
a.design line 13: not decided.
  The search could not decide the result of "Cell1.chars".

In file: a.design

010| Notation: spells(Str) holds where:
011| - Cell.chars.str ≡ Str
   |   ^^^^

While inspecting the Notation section
"Cell" occurs only here, so any "Cell" is accepted.
If this is on purpose, write "_Cell".
Warning AnyText
""", """
Characters: spells

NonTerminals: Cell

Grammar:
a1, b1 in Cell

Signature: spells(Str) holds

Notation: spells(Str) holds where:
- Cell.chars.str ≡ Str

Story:
A require spells("a1") holds
A require not(spells("c1") holds)
"""); }
  @Test void aLongComputation(){ ok("""
a.design line 11: holds.
""", """
Characters: isEven

Signature: isEven(ℕ) holds

Notation: isEven(0) holds

Notation: isEven(ℕ) holds where:
- ℕ - 2 ≡ ℕ'
- isEven(ℕ') holds

Story:
A require isEven(6000) holds
A require not(isEven(6001) holds)
"""); }
  @Test void aTextWithTwoDifferentPartsWrittenWithOneMetavariable(){ fail("""
In file: a.design

014| Story:
015| A require isMixed(pair(red,blue)) holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold.
"isMixed(pair(red,blue)) holds" does not hold.
"pair(red,blue)" is not of form "Pair", of "a.design" line 5: a metavariable written twice in a production must be the same text.
Error BrokenStory
""", """
Characters: pair, isMixed

NonTerminals: Color, Pair

Grammar:
red, blue in Color
Pair ::= pair(Color,Color)

Signature: isMixed(Pair) holds

Notation: isMixed(pair(Color,Color')) holds where:
- Color ≠ Color'

Story:
A require isMixed(pair(red,blue)) holds
"""); }
  @Test void aTextThatAWellFormednessExcludes(){ fail("""
In file: a.design

017| Story:
018| A require isMixed(pair(red,blue)) holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold.
"isMixed(pair(red,blue)) holds" does not hold.
"pair(red,blue)" is not of form "Pair", of "a.design" line 5: a "Well formedness" line excludes it.
Error BrokenStory
""", """
Characters: pair, isMixed

NonTerminals: Color, Pair

Grammar:
red, blue in Color
Pair ::= pair(Color,Color')

Well formedness:
in Pair ::= pair(Color,Color') : Color = Color'

Signature: isMixed(Pair) holds

Notation: isMixed(pair(Color,Color')) holds where:
- Color ≠ Color'

Story:
A require isMixed(pair(red,blue)) holds
"""); }
}
