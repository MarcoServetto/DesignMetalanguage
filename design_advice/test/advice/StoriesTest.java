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
Write a Story showing what each of them is for, or remove it.
Warning NoStory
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
0 Stories, 2 Signatures, 3 Notations, 0 Terminologies, 0 Todos, 0 Defines.

No Story uses these, directly or through other sections:
- "isEven(ℕ) holds", at "a.design" line 3
Write a Story showing what each of them is for, or remove it.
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

No Story shows these outcomes:
- "os.free throws notSaved", at "a.design" line 11
- "os$save(Str) returns changed", at "a.design" line 16
Write a Story where the operation ends in that way.
Warning UntoldOutcome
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
The lines "fact" and "action" only say when a Story applies.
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

Only the grammar mentions these alternatives, but other alternatives of the same nonterminal are used:
- "slow(ℕ)" of "Error", at "a.design" line 7
- "down" of "Error", at "a.design" line 7
- "close" of "Event", at "a.design" line 7
Write a Story about each of them, or remove it.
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

These Stories require nothing:
- "Story", at "a.design" line 19
The lines "fact" and "action" only say when a Story applies.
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
Write a Story showing what each of them is for, or remove it.
Warning NoStory

No Story shows these outcomes:
- "os$pause(Path) throws Symbol", at "a.design" line 17
Write a Story where the operation ends in that way.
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
}
