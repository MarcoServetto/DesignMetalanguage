package advice;

import org.junit.jupiter.api.Test;

public final class StoriesTest extends testUtils.AdviceTestBase{
  @Test void everythingIsTold(){ ok("""
1 Story, 0 Signatures, 0 Notations, 0 Terminologies, 2 Todos, 0 Defines.
""", """
Modules: os

Characters: .items, $items, ←

Todo: os.items returns Symbol

Todo: os$items ← Symbol

Story:
A action os$items ← Symbol
B after os.items returns Symbol
"""); }
  @Test void sectionsWithNoStory(){ ok("""
1 Story, 2 Signatures, 2 Notations, 0 Terminologies, 2 Todos, 1 Define.
Defines of level 1: os$clearAll

No Story uses these, directly or through other sections:
- "os$clearAll", at "a.design" line 23
Write a Story saying what must be true when each of them is used, or remove it.
Warning NoStory

The Defines use these operations, but no Story says what is true after them:
- "os$clear", at "a.design" line 21
Without it, nothing is known about the state after a Define using them.
Write a Story with the operation as its "action", and a line "after".
Warning UntoldEffect
""", """
Modules: os

NonTerminals: Item, Items

Characters: a, b, size, twice, .items, $clear, $clearAll, $other

Grammar:
Item ::= a | b
Items ::= Item1 .. Itemn

Signature: size([Items]) ≝ ℕ

Notation: size([]) ≝ 0

Signature: twice(ℕ) ≝ ℕ'

Notation: twice(ℕ) ≝ ℕ + ℕ

Todo: os.items returns [Items]

Todo: os$clear

Define os$clearAll:
A fact os.items returns [Items]
A fact twice(size([Items])) ≡ 4
B action os$clear
C action os$clearAll

Story:
A fact os.items returns [Items]
B require os.items returns [Items]
"""); }
  @Test void twoSectionsThatOnlyUseEachOther(){ ok("""
1 Story, 2 Signatures, 3 Notations, 0 Terminologies, 0 Todos, 0 Defines.

No Story uses these, directly or through other sections:
- "isEven(ℕ) holds", at "a.design" line 3
Write a Story saying what must be true when each of them is used, or remove it.
Warning NoStory
""", """
Characters: isEven, isOdd

Signature: isEven(ℕ) holds

Notation: isEven(0) holds

Notation: isEven(ℕ) holds where:
- ℕ > 0 holds
- isOdd(ℕ - 1) holds

Signature: isOdd(ℕ) holds

Notation: isOdd(ℕ) holds where:
- ℕ > 0 holds
- isEven(ℕ - 1) holds

Story:
A fact ℕ < 3 holds
B require ℕ < 4 holds
"""); }
  @Test void aSetOfAllTheResultsIsAUse(){ ok("""
1 Story, 1 Signature, 1 Notation, 0 Terminologies, 0 Todos, 0 Defines.
""", """
Characters: small

Signature: ℕ ∈ small(ℕ') holds

Notation: ℕ ∈ small(ℕ') holds where:
- ℕ ≤ ℕ' holds
- ℕ < 3 holds

Story:
A require @small(1) ≡ {0,1}
"""); }
  @Test void outcomes(){ ok("""
1 Story, 0 Signatures, 0 Notations, 1 Terminology, 4 Todos, 2 Defines.
Defines of level 1: os$save

The Stories use these operations, but no Story shows these cases of them:
- "os.free throws notSaved", at "a.design" line 11
- "os$save(Str) throws Symbol", at "a.design" line 13
- "os$save(Str) returns changed", at "a.design" line 16
Write a Story where the operation goes in that way, saying what must be true after it.
Warning UntoldOutcome

The Defines use these operations, but no Story says what is true after them:
- "os$write", at "a.design" line 5
Without it, nothing is known about the state after a Define using them.
Write a Story with the operation as its "action", and a line "after".
Warning UntoldEffect

These lines "action require" accept also other outcomes:
- "os$save(Str) returns done", at "a.design" line 25
They only exclude the outcomes of the other kind: "throws" for "returns", and "returns" for "throws".
Write a new metavariable as the outcome, and say its value in a line "after".
Warning LooseRequire
""", """
Modules: os

Characters: $save, $write, .free, full, changed, notSaved

Todo: os$write(Str) returns done

Todo: os$write(Str) throws full

Todo: os.free returns ℕ

Todo: os.free throws notSaved

Define os$save(Str) returns done:
A action propagate os$write(Str) returns done

Define os$save(Str) returns changed:
A fact os.free returns 0

Characters: hasPlace

Terminology hasPlace:
A fact os.free returns ℕ
A fact ℕ > 0 holds

Story:
A fact hasPlace
B action require os$save(Str) returns done
"""); }
  @Test void aStoryThatRequiresNothing(){ ok("""
5 Stories, 0 Signatures, 0 Notations, 0 Terminologies, 2 Todos, 0 Defines.

These Stories require nothing:
- "Story", at "a.design" line 9
- "Aim Story", at "a.design" line 13
The lines "fact" and the first "action" only say when a Story applies.
Add a line "after", "require" or "action require", about something that the design defines.
Warning NoRequirement
""", """
Modules: os

Characters: $save, .isFull

Todo: os$save(Str) returns done

Todo: os.isFull returns Symbol

Story:
A fact os.isFull returns Symbol
B action os$save("a") returns done

Aim Story:
Rejected because slow: save twice
A action os$save("a") returns done
B fact os.isFull returns Symbol

Accept Story:
A action os$save("a") returns done
B after os$save("a") returns done

Story:
A action require os$save("a") returns done

Story:
A invariant fact os.isFull returns Symbol
B action os$save("a") returns done
"""); }
  @Test void alternativesOfTheGrammar(){ ok("""
1 Story, 0 Signatures, 0 Notations, 0 Terminologies, 4 Todos, 0 Defines.

The Stories use these operations, but no Story shows these cases of them:
- "os$save(Str) returns done", at "a.design" line 12
Write a Story where the operation goes in that way, saying what must be true after it.
Warning UntoldOutcome

Only the grammar mentions these alternatives, but other alternatives of the same nonterminal are used:
- "slow(ℕ)" of "Error", at "a.design" line 7
- "down" of "Error", at "a.design" line 7
- "close" of "Event", at "a.design" line 7
Write a Story about the ones that need a behaviour of their own, and remove the ones that nothing can give.
Warning UntoldAlternative
""", """
NonTerminals: Error, Color, Event

Modules: os

Characters: full, slow, down, red, green, open, close, $save, .color, .last

Grammar:
Error ::= full | slow(ℕ) | down
Color ::= red | green
Event ::= open(Str) | close | ℕ

Todo: os$save(Str) returns done

Todo: os$save(Str) throws Error

Todo: os.color returns Color

Todo: os.last returns Event

Story:
A fact os.last returns open(Str)
A fact os.color returns Color
B action require os$save("a") throws Symbol
C after Symbol = full
C after os.color returns Color
"""); }
  @Test void aStoryThatSaysNothingDoesNotStartTheCount(){ ok("""
2 Stories, 0 Signatures, 0 Notations, 0 Terminologies, 2 Todos, 2 Defines.
Defines of level 1: os$a
Defines of level 2: os$b

The Defines use these operations, but no Story says what is true after them:
- "os$x ←", at "a.design" line 7
Without it, nothing is known about the state after a Define using them.
Write a Story with the operation as its "action", and a line "after".
Warning UntoldEffect

These Stories require nothing:
- "Story", at "a.design" line 19
The lines "fact" and the first "action" only say when a Story applies.
Add a line "after", "require" or "action require", about something that the design defines.
Warning NoRequirement
""", """
Modules: os

Characters: .x, $x, $a, $b, ←

Todo: os.x returns ℕ

Todo: os$x ← ℕ

Define os$a:
A action os$b

Define os$b:
A action os$x ← 1

Story:
A action os$a
B after os.x returns 1

Story:
A action os$b
B after 0 = 0
"""); }
  @Test void aStoryAboutEveryOperation(){ ok("""
1 Story, 0 Signatures, 0 Notations, 0 Terminologies, 5 Todos, 0 Defines.

No Story uses these, directly or through other sections:
- "os$delete", at "a.design" line 21
Write a Story saying what must be true when each of them is used, or remove it.
Warning NoStory

The Stories use these operations, but no Story shows these cases of them:
- "os$pause(Path) throws Symbol", at "a.design" line 17
Write a Story where the operation goes in that way, saying what must be true after it.
Warning UntoldOutcome
""", """
Modules: os

NonTerminals: Path, Step, Command, Steps

Characters: $pause, $resume, $delete, $all, .isOk, all

Grammar:
Path ::= Str
Command ::= $pause(Path) | $resume(Path)
Step ::= Command | all(Steps)
Steps ::= Command1 .. Commandn

Todo: os.isOk

Todo: os$pause(Path) returns done

Todo: os$pause(Path) throws Symbol

Todo: os$resume(Path) returns done

Todo: os$delete(Path) returns done

Story:
A invariant fact os.isOk
B action os Step returns done
"""); }
  @Test void aResultWithItsOwnCharacters(){ ok("""
1 Story, 1 Signature, 1 Notation, 0 Terminologies, 0 Todos, 0 Defines.
""", """
Characters: size, ok

Signature: size(Str) ≝ ok ℕ

Notation: size("") ≝ ok 0

Story:
A require size("") ≡ Symbol
"""); }
  @Test void aTextInsideBracketsIsAUse(){ ok("""
1 Story, 2 Signatures, 2 Notations, 1 Terminology, 3 Todos, 0 Defines.

The Stories use these operations, but no Story shows these cases of them:
- "os$save(Str) returns done", at "a.design" line 9
Write a Story where the operation goes in that way, saying what must be true after it.
Warning UntoldOutcome
""", """
Modules: os

Characters: .x, .y, small, big, size, $save

Todo: os.x returns ℕ

Todo: os.y(ℕ,ℕ') returns done

Todo: os$save(Str) returns done

Signature: small(ℕ) holds

Notation: small(0) holds

Signature: size(ℕ) ≝ ℕ'

Notation: size(ℕ) ≝ ℕ

Terminology ℕ big:
A fact ℕ > 10 holds

Story:
A require hasOutcome(os$save("a"))
A require isTrue(small(0))
A require oneOf {os.x returns ℕ, os.y(ℕ,1) returns done, ℕ big}
A require equiv(size(1),1)
"""); }
  @Test void theActionsAfterTheFirstOneHaveToHappen(){ ok("""
1 Story, 0 Signatures, 0 Notations, 0 Terminologies, 2 Todos, 0 Defines.
""", """
Modules: user

Characters: $request, $confirm

Todo: user$request(Str)

Todo: user$confirm(Str) returns Str'

Story:
A action user$request(Str)
B action user$confirm(Str) returns "no"
"""); }
  @Test void aTextInsideNotShowsNoOutcome(){ ok("""
1 Story, 0 Signatures, 0 Notations, 0 Terminologies, 2 Todos, 0 Defines.

The Stories use these operations, but no Story shows these cases of them:
- "os$save(Str) throws full", at "a.design" line 7
Write a Story where the operation goes in that way, saying what must be true after it.
Warning UntoldOutcome
""", """
Modules: os

Characters: $save, full

Todo: os$save(Str) returns done

Todo: os$save(Str) throws full

Story:
A action require os$save("a") returns done
"""); }
  @Test void aStoryWithAComputedArgument(){ ok("""
2 Stories, 1 Signature, 1 Notation, 0 Terminologies, 2 Todos, 3 Defines.
Defines of level 1: os$a, os$save

The Stories use these operations, but no Story shows these cases of them:
- "os.x throws full", at "a.design" line 7
Write a Story where the operation goes in that way, saying what must be true after it.
Warning UntoldOutcome
""", """
Modules: os

Characters: .x, $x, ←, dbl, $a, $save, full

Todo: os.x returns ℕ

Todo: os.x throws full

Signature: dbl(ℕ) ≝ ℕ'

Notation: dbl(ℕ) ≝ ℕ + ℕ

Define os$a:
A action os$save(1) returns done

Define os$save(ℕ) returns done:
A fact os.x returns ℕ

Define os$save(ℕ) throws full:
A fact os.x throws full

Story:
A action os$save(dbl(1)) returns done
B after os.x returns dbl(1)

Story:
A action os$a
B after os.x returns 1
"""); }
  @Test void aCaseWithAWildcard(){ ok("""
1 Story, 0 Signatures, 0 Notations, 0 Terminologies, 2 Todos, 2 Defines.
Defines of level 1: os$down

The Stories use these operations, but no Story shows these cases of them:
- "os$down(_ℕ) throws bad", at "a.design" line 12
Write a Story where the operation goes in that way, saying what must be true after it.
Warning UntoldOutcome

The Defines use these operations, but no Story says what is true after them:
- "os$x ←", at "a.design" line 7
Without it, nothing is known about the state after a Define using them.
Write a Story with the operation as its "action", and a line "after".
Warning UntoldEffect
""", """
Modules: os

Characters: .x, $x, $down, ←, bad

Todo: os.x returns ℕ

Todo: os$x ← ℕ

Define os$down(ℕ) returns done:
A action os$x ← ℕ

Define os$down(_ℕ) throws bad:
A fact os.x returns 3

Story:
A action os$down(3) returns done
B after os.x returns 3
"""); }
  @Test void anErrorOfAnActionPropagate(){ ok("""
6 Stories, 0 Signatures, 0 Notations, 0 Terminologies, 3 Todos, 4 Defines.
Defines of level 1: os$save, os$saveAll, os$copy

The Stories use these operations, but no Story shows these cases of them:
- "os$save(Str) throws Symbol", at "a.design" line 11
- "os$saveAll(Str) returns done", at "a.design" line 15
- "os$copy(Str) throws full", at "a.design" line 21
Write a Story where the operation goes in that way, saying what must be true after it.
Warning UntoldOutcome

These lines "action require" accept also other outcomes:
- `os$saveAll("a") throws slow`, at "a.design" line 27
- `os$write("a") throws full`, at "a.design" line 33
- `os$write("a") throws slow`, at "a.design" line 36
They only exclude the outcomes of the other kind: "throws" for "returns", and "returns" for "throws".
Write a new metavariable as the outcome, and say its value in a line "after".
Warning LooseRequire
""", """
Modules: os

Characters: $write, $save, $saveAll, $copy, full, slow

Todo: os$write(Str) returns done

Todo: os$write(Str) throws full

Todo: os$write(Str) throws slow

Define os$save(Str) returns done:
A action propagate os$write(Str) returns done
B action propagate os$write("end") returns done

Define os$saveAll(Str) returns done:
A action propagate os$write(Str) returns done

Define os$copy(Str) returns done:
A action propagate os$write(Str) returns done

Define os$copy(Str) throws full:
A fact Str = ""

Story:
A action require os$save("a") returns done

Story:
A action require os$saveAll("a") throws slow

Story:
A action require os$copy("a") returns done

Story:
A action require os$write("a") throws full

Story:
A action require os$write("a") throws slow

Story:
A action require os$write("b") returns done
"""); }
  @Test void noStory(){ ok("""
0 Stories, 1 Signature, 1 Notation, 0 Terminologies, 0 Todos, 0 Defines.

This design has no Story.
Write Stories saying what must be true when a person uses the program.
Warning NoStory
""", """
Characters: size

Signature: size(Str) ≝ ℕ

Notation: size("") ≝ 0
"""); }
  @Test void anOutcomeOfEachOperation(){ ok("""
1 Story, 0 Signatures, 0 Notations, 0 Terminologies, 3 Todos, 0 Defines.

No Story uses these, directly or through other sections:
- "os$drop", at "a.design" line 14
Write a Story saying what must be true when each of them is used, or remove it.
Warning NoStory

The Stories use these operations, but no Story shows these cases of them:
- "os$save returns done", at "a.design" line 10
- "os$load returns done", at "a.design" line 12
Write a Story where the operation goes in that way, saying what must be true after it.
Warning UntoldOutcome
""", """
Modules: os

NonTerminals: Step

Characters: $save, $load, $drop

Grammar:
Step ::= $save | $load

Todo: os$save returns done

Todo: os$load returns done

Todo: os$drop returns done

Story:
A require hasOutcome(os Step)
"""); }
  @Test void moreTextsAreInterchangeable(){ ok("""
1 Story, 2 Signatures, 3 Notations, 0 Terminologies, 0 Todos, 0 Defines.
""", """
NonTerminals: Color

Characters: gray, grey, mix

Grammar:
Color ::= gray | grey

Signature: interchangeable(Color,Color') holds

Notation: interchangeable(gray,grey) holds

Signature: mix(Color) ≝ Color'

Notation: mix(Color) ≝ gray

Notation: mix(gray) ≝ grey

Story:
A require mix(gray) ≡ grey
"""); }
  @Test void untoldEffect(){ ok("""
2 Stories, 0 Signatures, 0 Notations, 0 Terminologies, 6 Todos, 1 Define.
Defines of level 1: clock$tick

The Defines use these operations, but no Story says what is true after them:
- "clock$last ←", at "a.design" line 5
Without it, nothing is known about the state after a Define using them.
Write a Story with the operation as its "action", and a line "after".
Warning UntoldEffect
""", """
Modules: clock, mail, store

Characters: $tick, .now, .last, ←, $last, $send, $read, $drop, .all

Todo: clock$last ← ℕ

Todo: clock.last returns ℕ

Todo: mail$send(ℕ)

Todo: store$read returns ℕ

Todo: store$drop(ℕ) returns done

Todo: store.all returns [ℕ1 .. ℕn]

Define clock$tick(ℕ) returns done:
A action clock$last ← ℕ
B action mail$send(ℕ)
C action store$read returns ℕ'
D action store$drop(ℕ') returns done

Story:
A action store$drop(ℕ) returns done
B action clock$tick(ℕ) returns done
C after clock.last returns ℕ

Story:
A action store$drop(ℕ) returns done
B after store.all returns []
"""); }
  @Test void anotherErrorIsAccepted(){ ok("""
2 Stories, 0 Signatures, 0 Notations, 0 Terminologies, 3 Todos, 0 Defines.

These lines "action require" accept also other outcomes:
- "fs$read(Str) throws missing", at "a.design" line 16
They only exclude the outcomes of the other kind: "throws" for "returns", and "returns" for "throws".
Write a new metavariable as the outcome, and say its value in a line "after".
Warning LooseRequire

Only the grammar mentions these alternatives, but other alternatives of the same nonterminal are used:
- "broken" of "Error", at "a.design" line 7
Write a Story about the ones that need a behaviour of their own, and remove the ones that nothing can give.
Warning UntoldAlternative
""", """
Modules: fs

Characters: $read, missing, broken, .exists

NonTerminals: Error

Grammar:
Error ::= missing | broken

Todo: fs.exists(Str)

Todo: fs$read(Str) returns Str'

Todo: fs$read(Str) throws Error

Story:
A fact not(fs.exists(Str))
B action require fs$read(Str) throws missing

Story:
A fact fs.exists(Str)
B action require fs$read(Str) returns Str'
C after fs$read(Str) returns Str'
"""); }
  @Test void undefinedErrorOfAPropagate(){ ok("""
1 Story, 0 Signatures, 0 Notations, 0 Terminologies, 2 Todos, 1 Define.
Defines of level 1: fs$load

The Stories use these operations, but no Story shows these cases of them:
- "fs$read(Str) returns Str'", at "a.design" line 10
- "fs$load(Str) returns Str'", at "a.design" line 14
Write a Story where the operation goes in that way, saying what must be true after it.
Warning UntoldOutcome

These lines "action require" accept also other outcomes:
- "fs$load(Str) throws broken", at "a.design" line 17
They only exclude the outcomes of the other kind: "throws" for "returns", and "returns" for "throws".
Write a new metavariable as the outcome, and say its value in a line "after".
Warning LooseRequire
""", """
Modules: fs

Characters: $read, $load, missing, broken

NonTerminals: Error

Grammar:
Error ::= missing | broken

Todo: fs$read(Str) returns Str'

Todo: fs$read(Str) throws broken

Define fs$load(Str) returns Str':
A action propagate[missing] fs$read(Str) returns Str'

Story:
A fact fs$read(Str) throws broken
B action require fs$load(Str) throws broken
"""); }
  @Test void operationThatUsesItself(){ ok("""
1 Story, 0 Signatures, 0 Notations, 0 Terminologies, 3 Todos, 2 Defines.
Defines of level 1: app$stopAll

The Stories use these operations, but no Story shows these cases of them:
- "app$stopAll([P P1 .. Pn]) throws Symbol", at "a.design" line 16
Write a Story where the operation goes in that way, saying what must be true after it.
Warning UntoldOutcome

The Defines use these operations, but no Story says what is true after them:
- "app$stop", at "a.design" line 9
Without it, nothing is known about the state after a Define using them.
Write a Story with the operation as its "action", and a line "after".
Warning UntoldEffect
""", """
Modules: app

Characters: $stop, $stopAll, .runs

NonTerminals: P

Todo: app.runs(P)

Todo: app$stop(P) returns done

Todo: app$stop(P) throws Str

Define app$stopAll([]) returns done:
A fact 0 = 0

Define app$stopAll([P P1 .. Pn]) returns done:
A action propagate app$stop(P) returns done
B action propagate app$stopAll([P1 .. Pn]) returns done

Story:
A action app$stopAll([P1 .. Pn]) returns done
B after not(app.runs(P1))
B ..
B after not(app.runs(Pn))
"""); }
  @Test void knownResultOfAnActionRequire(){ ok("""
2 Stories, 0 Signatures, 0 Notations, 0 Terminologies, 2 Todos, 0 Defines.

These lines "action require" accept also other outcomes:
- "fs$read(Path) returns Str", at "a.design" line 11
They only exclude the outcomes of the other kind: "throws" for "returns", and "returns" for "throws".
Write a new metavariable as the outcome, and say its value in a line "after".
Warning LooseRequire
""", """
Modules: fs

NonTerminals: Path

Characters: $read, .text

Todo: fs.text(Path) returns Str

Todo: fs$read(Path) returns Str

Story: //it can return another text
A fact fs.text(Path) returns Str
B action require fs$read(Path) returns Str

Story:
A fact fs.text(Path) returns Str
B action require fs$read(Path) returns Str'
C after Str' = Str
"""); }
  @Test void effectToldByADefineOrARequire(){ ok("""
2 Stories, 0 Signatures, 0 Notations, 0 Terminologies, 4 Todos, 1 Define.
Defines of level 1: os$save
""", """
Modules: os

Characters: $write, $sync, .text, .isSaved, $save

Todo: os$write(Str,Str') returns done

Todo: os$sync returns done

Todo: os.text(Str) returns Str'

Todo: os.isSaved

Define os$save(Str) returns done:
A action os$write("a",Str) returns done
B after os.text("a") returns Str
C action os$sync returns done

Story:
A action os$sync returns done
B require os.isSaved

Story:
A action os$save(Str) returns done
B after os.text("a") returns Str
"""); }
  @Test void onlyOneOutcomeIsPossible(){ ok("""
3 Stories, 0 Signatures, 0 Notations, 0 Terminologies, 4 Todos, 1 Define.
Defines of level 1: fs$load
""", """
Modules: fs

Characters: $read, $load, $echo, .last, missing

Todo: fs$read(Str) returns Str'

Todo: fs$read(Str) throws missing

Todo: fs$echo(Str) returns Str

Todo: fs.last returns Str

Define fs$load(Str) returns Str':
A action propagate fs$read(Str) returns Str'

Story:
A fact fs$read(Str) throws missing
B action require fs$load(Str) throws missing

Story:
A fact fs$read(Str) returns Str'
B action require fs$load(Str) returns Str''
C after Str'' = Str'

Story:
A action require fs$echo(Str) returns Str
B after fs.last returns Str
"""); }
  @Test void knownIndexAsAResult(){ ok("""
2 Stories, 0 Signatures, 0 Notations, 0 Terminologies, 3 Todos, 0 Defines.

These lines "action require" accept also other outcomes:
- "fs$count returns n", at "a.design" line 11
They only exclude the outcomes of the other kind: "throws" for "returns", and "returns" for "throws".
Write a new metavariable as the outcome, and say its value in a line "after".
Warning LooseRequire
""", """
Modules: fs

Characters: $count, $drop, .files

Todo: fs.files returns [Str1 .. Strn]

Todo: fs$count returns ℕ

Todo: fs$drop([Str1 .. Strn]) returns 1

Story:
A fact fs.files returns [Str1 .. Strn]
B action require fs$count returns n

Story:
A action require fs$drop([Str1 .. Strn]) returns 1
B after fs.files returns []
"""); }
}
