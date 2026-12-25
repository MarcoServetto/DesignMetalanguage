package examples;

import org.junit.jupiter.api.Test;

public final class PrefaceTest extends testUtils.ExamplesTestBase{
  @Test void redBlueBad(){ fail("""
In file: common preface

288| Story: //the same input never has different results
   | ... 2 lines ...
291| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- "op(10) ≝ blue", of "a.design" line 12
- "op(10) ≝ red", of "a.design" line 10
"interchangeable(blue,red) holds" does not hold.
Error BrokenStory
""", """
Characters: op, red, blue

NonTerminals: Res

Grammar:
Res ::= red | blue

Signature: op(ℕ) ≝ Res

Notation: op(ℕ) ≝ red

Notation: op(ℕ) ≝ blue
"""); }
  @Test void listOk(){ ok("""

""", """
Characters: op

NonTerminals: Res

Grammar:
Res ::= [Set]

Signature: op(ℕ) ≝ Res

Notation: op(ℕ) ≝ [{1,2}]

Notation: op(ℕ) ≝ [{2,1}]
"""); }
  @Test void listBad(){ fail("""
In file: common preface

288| Story: //the same input never has different results
   | ... 2 lines ...
291| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- "op(3) ≝ [{1,2}]", of "a.design" line 10
- "op(3) ≝ [{2,3}]", of "a.design" line 12
"interchangeable([{1,2}],[{2,3}]) holds" does not hold.
Error BrokenStory
""", """
Characters: op

NonTerminals: Res

Grammar:
Res ::= [Set]

Signature: op(ℕ) ≝ Res

Notation: op(ℕ) ≝ [{1,2}]

Notation: op(ℕ) ≝ [{2,3}]
"""); }
  @Test void recordOk(){ ok("""

""", """
Characters: op, state, end

NonTerminals: Res

Grammar:
Res ::= state(ℕ,[Set]) end

Signature: op(ℕ) ≝ Res

Notation: op(ℕ) ≝ state(3,[{1,2}]) end

Notation: op(ℕ) ≝ state(3,[{2,1,2}]) end
"""); }
  @Test void orderBad(){ fail("""
In file: common preface

288| Story: //the same input never has different results
   | ... 2 lines ...
291| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- "op(2) ≝ [2,1]", of "a.design" line 12
- "op(2) ≝ [1,2]", of "a.design" line 10
"interchangeable([2,1],[1,2]) holds" does not hold.
Error BrokenStory
""", """
Characters: op

NonTerminals: Res

Grammar:
Res ::= [ℕ,ℕ']

Signature: op(ℕ) ≝ Res

Notation: op(ℕ) ≝ [1,2]

Notation: op(ℕ) ≝ [2,1]
"""); }
  @Test void grayOk(){ ok("""

""", """
Characters: op, gray, grey

NonTerminals: Res

Grammar:
Res ::= [gray] | [grey]

Signature: op(ℕ) ≝ Res

Notation: op(ℕ) ≝ [gray]

Notation: op(ℕ) ≝ [grey]

Signature: interchangeable(gray,grey) holds

Notation: interchangeable(gray,grey) holds
"""); }
  @Test void grayBad(){ fail("""
In file: common preface

288| Story: //the same input never has different results
   | ... 2 lines ...
291| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- "op(10) ≝ [grey]", of "a.design" line 12
- "op(10) ≝ [gray]", of "a.design" line 10
"interchangeable([grey],[gray]) holds" does not hold.
Error BrokenStory
""", """
Characters: op, gray, grey

NonTerminals: Res

Grammar:
Res ::= [gray] | [grey]

Signature: op(ℕ) ≝ Res

Notation: op(ℕ) ≝ [gray]

Notation: op(ℕ) ≝ [grey]
"""); }
  @Test void graySetOk(){ ok("""

""", """
Characters: op, gray, grey

NonTerminals: Res

Grammar:
Res ::= {gray,1} | {1,grey}

Signature: op(ℕ) ≝ Res

Notation: op(ℕ) ≝ {gray,1}

Notation: op(ℕ) ≝ {1,grey}

Signature: interchangeable(gray,grey) holds

Notation: interchangeable(gray,grey) holds
"""); }
  @Test void divideZeroBad(){ fail("""
In file: common preface

288| Story: //the same input never has different results
   | ... 2 lines ...
291| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- "div(0,0) ≝ 3", of "a.design" line 5
- "div(0,0) ≝ 2", of "a.design" line 5
"interchangeable(3,2) holds" does not hold.
Error BrokenStory
""", """
Characters: div

Signature: div(ℤ,ℤ') ≝ ℤ''

Notation: div(ℤ1 * ℤ2,ℤ2) ≝ ℤ1
"""); }
  @Test void divideOk(){ ok("""

""", """
Characters: div

Signature: div(ℤ,ℤ') ≝ ℤ''

Notation: div(ℤ1 * ℤ2,ℤ2) ≝ ℤ1 where:
- ℤ2 ≠ 0
"""); }
  @Test void oneTwoBad(){ fail("""
In file: common preface

293| Story: //equivalent results must be interchangeable
   | ... 3 lines ...
297| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- "1 ≝ 2", of "a.design" line 9
- "foo(0) ≝ 1", of "a.design" line 5
- "2 ≡ 1"
"interchangeable(2,1) holds" does not hold.
Error BrokenStory
""", """
Characters: foo

Signature: foo(ℕ) ≝ ℕ'

Notation: foo(ℕ) ≝ ℕ + 1

Signature: ℕ ≝ ℕ'

Notation: 1 ≝ 2
"""); }
  @Test void oneTwoEquivBad(){ fail("""
In file: common preface

293| Story: //equivalent results must be interchangeable
   | ... 3 lines ...
297| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- "foo(0) ≝ 1", of "a.design" line 5
- "foo(0) ≝ 2", of "a.design" line 5
- "1 ≡ 2", of "a.design" line 9
"interchangeable(1,2) holds" does not hold.
Error BrokenStory
""", """
Characters: foo

Signature: foo(ℕ) ≝ ℕ'

Notation: foo(ℕ) ≝ ℕ + 1

Signature: ℕ ≡ ℕ'

Notation: 1 ≡ 2
"""); }
  @Test void rgbBad(){ fail("""
In file: common preface

293| Story: //equivalent results must be interchangeable
   | ... 3 lines ...
297| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- "pick(1) ≝ rgb(1,2,3)", of "a.design" line 10
- "rgb(1,2,3) ≝ rgb(4,5,6)", of "a.design" line 14
- "rgb(1,2,3) ≡ rgb(4,5,6)"
"interchangeable(rgb(1,2,3),rgb(4,5,6)) holds" does not hold.
Error BrokenStory
""", """
Characters: rgb, pick

NonTerminals: Color

Grammar:
Color ::= rgb(ℕ,ℕ',ℕ'')

Signature: pick(ℕ) ≝ Color

Notation: pick(ℕ) ≝ rgb(ℕ,2,3)

Signature: rgb(ℕ,ℕ',ℕ'') ≝ Color

Notation: rgb(1,2,3) ≝ rgb(4,5,6)
"""); }
  @Test void maxOk(){ ok("""

""", """
Characters: max, foo

Signature: max ≝ ℕ

Notation: max ≝ 10

Signature: foo(ℕ) ≝ ℕ'

Notation: foo(ℕ) ≝ max + ℕ
"""); }
  @Test void spellingBad(){ fail("""
In file: common preface

288| Story: //the same input never has different results
   | ... 2 lines ...
291| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- `).chars ≝ ["a"]`, of "a.design" line 5
- `).chars ≝ ["b"]`, of "a.design" line 7
`interchangeable(["a"],["b"]) holds` does not hold.
Error BrokenStory
""", """
Characters: foo

Signature: Character.chars ≝ [TypedStr]

Notation: ).chars ≝ ["a"]

Notation: ).chars ≝ ["b"]
"""); }
  @Test void oneInputBad(){ fail("""
In file: common preface

288| Story: //the same input never has different results
   | ... 2 lines ...
291| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- "foo(3,7) ≝ blue", of "a.design" line 12
- "foo(3,7) ≝ red", of "a.design" line 10
"interchangeable(blue,red) holds" does not hold.
Error BrokenStory
""", """
Characters: foo, red, blue

NonTerminals: Color

Grammar:
Color ::= red | blue

Signature: foo(ℕ,ℕ') ≝ Color

Notation: foo(ℕ,ℕ') ≝ red

Notation: foo(3,7) ≝ blue
"""); }
  @Test void divideSameResultOk(){ ok("""

""", """
Characters: div

Signature: div(ℤ,ℤ') ≝ ℤ''

Notation: div(0,ℤ) ≝ 0 where:
- ℤ ≠ 0
"""); }
  @Test void colorsOk(){ ok("""

""", """
Characters: rgb, red, pick

NonTerminals: Color

Grammar:
Color ::= rgb(ℕ,ℕ',ℕ'') | red

Signature: pick(ℕ) ≝ [Color]

Notation: pick(ℕ) ≝ [red]

Notation: pick(ℕ) ≝ [rgb(ℕ,0,0)] where:
- ℕ > 200 holds

Signature: interchangeable(Color,Color') holds

Notation: interchangeable(red,rgb(ℕ,0,0)) holds where:
- ℕ > 200 holds
"""); }
  @Test void colorsBad(){ fail("""
In file: common preface

288| Story: //the same input never has different results
   | ... 2 lines ...
291| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- "pick(0) ≝ [rgb(0,0,0)]", of "a.design" line 12
- "pick(0) ≝ [red]", of "a.design" line 10
"interchangeable([rgb(0,0,0)],[red]) holds" does not hold.
Error BrokenStory
""", """
Characters: rgb, red, pick

NonTerminals: Color

Grammar:
Color ::= rgb(ℕ,ℕ',ℕ'') | red

Signature: pick(ℕ) ≝ [Color]

Notation: pick(ℕ) ≝ [red]

Notation: pick(ℕ) ≝ [rgb(ℕ,0,0)]

Signature: interchangeable(Color,Color') holds

Notation: interchangeable(red,rgb(ℕ,0,0)) holds where:
- ℕ > 200 holds
"""); }
  @Test void colorIsAResultBad(){ fail("""
In file: common preface

288| Story: //the same input never has different results
   | ... 2 lines ...
291| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- "rgb(1,2,3) ≝ rgb(4,5,6)", of "a.design" line 12
- "rgb(1,2,3) ≝ rgb(1,2,3)", of "a.design" line 10
"interchangeable(rgb(4,5,6),rgb(1,2,3)) holds" does not hold.
Error BrokenStory
""", """
Characters: rgb

NonTerminals: Color

Grammar:
Color ::= rgb(ℕ,ℕ',ℕ'')

Signature: Color ≝ Color'

Notation: Color ≝ Color

Notation: rgb(1,2,3) ≝ rgb(4,5,6)
"""); }
  @Test void colorNeverAResultOk(){ ok("""

""", """
Characters: rgb

NonTerminals: Color

Grammar:
Color ::= rgb(ℕ,ℕ',ℕ'')

Signature: Color ≝ Color'

Notation: rgb(1,2,3) ≝ rgb(4,5,6)
"""); }
  @Test void storyInterchangeable(){ ok("""
a.design line 8: holds.
a.design line 13: holds.
a.design line 17: holds.
""", """
Characters: red, blue

NonTerminals: Color

Grammar:
Color ::= red | blue

Story:
A require interchangeable([{1,2}],[{2,1,2}]) holds
A require not(interchangeable([1,2],[2,1]) holds)
A require not(interchangeable(red,blue) holds)

Story:
A fact interchangeable(Color,Color') holds
B require Color = Color'

Story:
A require not(2 ≝ 1 + 1)
A require 1 + 1 ≝ 2
A require 2 ≡ 1 + 1
"""); }
  @Test void memberParts(){ ok("""
a.design line 8: holds.
""", """
Characters: part

Signature: part(Symbol,Symbol') holds

Notation: part(Symbol,Symbol1) holds where:
- Symbol = Character1 .. Charactern Symbol1 Character'1 .. Character'm

Story:
A require part([3],3) holds
A require part([3],[3]) holds
A require not(part([3],4) holds)
"""); }
  @Test void theSignatureAgainOk(){ ok("""

""", """
Characters: op, gray, grey, blue

NonTerminals: Res

Grammar:
Res ::= [gray] | [grey] | [blue]

Signature: op(ℕ) ≝ Res

Notation: op(ℕ) ≝ [gray]

Notation: op(ℕ) ≝ [grey]

Signature: interchangeable(Symbol,Symbol') holds

Notation: interchangeable(gray,grey) holds
"""); }
  @Test void theSignatureAgainBad(){ fail("""
In file: common preface

288| Story: //the same input never has different results
   | ... 2 lines ...
291| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- "op(3) ≝ [gray]", of "a.design" line 10
- "op(3) ≝ [blue]", of "a.design" line 12
"interchangeable([gray],[blue]) holds" does not hold.
Error BrokenStory
""", """
Characters: op, gray, grey, blue

NonTerminals: Res

Grammar:
Res ::= [gray] | [grey] | [blue]

Signature: op(ℕ) ≝ Res

Notation: op(ℕ) ≝ [gray]

Notation: op(ℕ) ≝ [blue]

Signature: interchangeable(Symbol,Symbol') holds

Notation: interchangeable(gray,grey) holds
"""); }
  @Test void anotherNumberOfArguments(){ fail("""
In file: common preface

288| Story: //the same input never has different results
   | ... 2 lines ...
291| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- "op(0) ≝ [grey]", of "a.design" line 12
- "op(0) ≝ [gray]", of "a.design" line 10
"interchangeable([grey],[gray]) holds" does not hold.
Error BrokenStory
""", """
Characters: op, gray, grey, blue

NonTerminals: Res

Grammar:
Res ::= [gray] | [grey] | [blue]

Signature: op(ℕ) ≝ Res

Notation: op(ℕ) ≝ [gray]

Notation: op(ℕ) ≝ [grey]

Signature: interchangeable(ℕ) holds

Notation: interchangeable(ℕ) holds
"""); }
  @Test void extendedInEveryPart(){ ok("""
a.design line 18: holds.
a.design line 21: holds.
a.design line 24: not decided.
  The search could not decide if "interchangeable({grey,1},{1,blue}) holds".
a.design line 27: holds.
""", """
Characters: op, gray, grey, blue

NonTerminals: Res

Grammar:
Res ::= [gray] | [grey] | [blue]

Signature: op(ℕ) ≝ Res

Notation: op(ℕ) ≝ [gray]

Notation: op(ℕ) ≝ [grey]

Signature: interchangeable(Symbol,Symbol') holds

Notation: interchangeable(gray,grey) holds

Story:
A require interchangeable([grey],[gray]) holds

Story:
A require not(interchangeable([grey],[blue]) holds)

Story:
A require not(interchangeable({grey,1},{1,blue}) holds)

Story:
A require interchangeable({grey,1},{1,gray}) holds
"""); }
  @Test void extendedInTwoSteps(){ ok("""
a.design line 20: holds.
a.design line 23: holds.
""", """
Characters: op, gray, grey, blue

NonTerminals: Res

Grammar:
Res ::= [gray] | [grey] | [blue]

Signature: op(ℕ) ≝ Res

Notation: op(ℕ) ≝ [gray]

Notation: op(ℕ) ≝ [grey]

Signature: interchangeable(Symbol,Symbol') holds

Notation: interchangeable(gray,grey) holds

Notation: interchangeable(gray,blue) holds

Story:
A require interchangeable([grey],[blue]) holds

Story:
A require interchangeable([Symbol,grey],[Symbol,blue]) holds
"""); }
}
