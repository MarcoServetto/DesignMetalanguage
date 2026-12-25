package advice;

import org.junit.jupiter.api.Test;

public final class DefinesTest extends testUtils.AdviceTestBase{
  @Test void levelsOfDefines(){ ok("""
1 Story, 0 Signatures, 0 Notations, 0 Terminologies, 2 Todos, 5 Defines.
Defines of level 1: os$a
Defines of level 2: os$b
Defines of level 3: os$c
Defines of level 4: os$d

The Defines use these operations, but no Story says what is true after them:
- "os$x ←", at "a.design" line 7
Without it, nothing is known about the state after a Define using them.
Write a Story with the operation as its "action", and a line "after".
Warning UntoldEffect

These chains of Defines are long, and no Story uses the operations after the first one:
- 4 levels: "os$a" > "os$b" > "os$c" > "os$d"
This is how an implementation plan is written. In a design, Stories say what the first operation does, Notations compute the values, and most of the operations in the middle are not needed.
Warning DeepDefines
""", """
Modules: os

Characters: .x, $x, $a, $b, $c, $d, $e, ←

Todo: os.x returns ℕ

Todo: os$x ← ℕ

Define os$a:
A action os$b
B action os$d

Define os$b:
A action os$c
B action os$x ← 1

Define os$c:
A fact os.x returns ℕ
B action os$d
C action os$x ← 2

Define os$c:
A fact os.x returns 3

Define os$d:
A fact os.x returns ℕ
B action os$x ← ℕ + 1

Story:
A action os$a
B after os.x returns 3
"""); }
  @Test void aStoryStartsTheCountAgain(){ ok("""
1 Story, 0 Signatures, 0 Notations, 1 Terminology, 2 Todos, 4 Defines.
Defines of level 1: os$a, os$c
Defines of level 2: os$b, os$d

The Defines use these operations, but no Story says what is true after them:
- "os$x ←", at "a.design" line 7
Without it, nothing is known about the state after a Define using them.
Write a Story with the operation as its "action", and a line "after".
Warning UntoldEffect
""", """
Modules: os

Characters: .x, $x, $a, $b, $c, $d, ←, isThree

Todo: os.x returns ℕ

Todo: os$x ← ℕ

Define os$a:
A action os$b
B action os$d

Define os$b:
A action os$c

Define os$c:
A action os$d

Define os$d:
A fact os.x returns ℕ
B action os$x ← ℕ + 1

Terminology isThree:
A action os$c
B fact os.x returns 3

Story:
A action os$a
B after isThree
"""); }
  @Test void definesThatUseEachOther(){ ok("""
1 Story, 0 Signatures, 0 Notations, 0 Terminologies, 2 Todos, 4 Defines.
Defines of level 1: os$a
Defines of level 2: os$b
Defines of level 3: os$c
Defines of level 4: os$d

The Defines use these operations, but no Story says what is true after them:
- "os$x ←", at "a.design" line 7
Without it, nothing is known about the state after a Define using them.
Write a Story with the operation as its "action", and a line "after".
Warning UntoldEffect

These chains of Defines are long, and no Story uses the operations after the first one:
- 4 levels: "os$a" > "os$b" > "os$c" > "os$d"
This is how an implementation plan is written. In a design, Stories say what the first operation does, Notations compute the values, and most of the operations in the middle are not needed.
Warning DeepDefines
""", """
Modules: os

Characters: .x, $x, $a, $b, $c, $d, ←

Todo: os.x returns ℕ

Todo: os$x ← ℕ

Define os$a:
A action os$b

Define os$b:
A action os$c

Define os$c:
A action os$d
B action os$b

Define os$d:
A action os$x ← 1
B action os$a

Story:
A action os$a
B after os.x returns 1
"""); }
  @Test void definesThatOnlyCompute(){ ok("""
1 Story, 0 Signatures, 0 Notations, 0 Terminologies, 2 Todos, 5 Defines.
Defines of level 1: os.double, os.min, os.safe, os.next

These Defines do not use the state, directly or through other Defines:
- "os.double", at "a.design" line 9
- "os.min", at "a.design" line 12
They can be Signatures and Notations.
Warning OnlyComputes
""", """
Modules: os

Characters: .x, .double, .safe, .next, $show, .min, zero

Todo: os.x returns ℕ

Todo: os$show(ℕ)

Define os.double(ℕ) returns ℕ':
A fact ℕ + ℕ ≡ ℕ'

Define os.min(ℕ,ℕ') returns ℕ:
A fact ℕ ≤ ℕ' holds

Define os.min(ℕ,ℕ') returns ℕ':
A fact ℕ' < ℕ holds
A fact os.double(ℕ') returns _ℕ

Define os.safe(ℕ) throws zero:
A fact ℕ = 0

Define os.next returns ℕ:
A fact os.x returns ℕ'
A fact ℕ' + 1 ≡ ℕ

Story:
A fact os.next returns ℕ
B require os.min(ℕ,0) returns 0
B require os.double(2) returns 4
B require os.safe(0) throws zero
C action os$show(ℕ)
"""); }
  @Test void anOutcomeThatIsNotComputed(){ ok("""
1 Story, 1 Signature, 2 Notations, 0 Terminologies, 2 Todos, 3 Defines.
Defines of level 1: os.used, os.size

These heads contain a text that is not computed:
- "ℕ + 1" in "os.state returns busy(ℕ + 1)", at "a.design" line 18
- "ℕ + 1" in "os.used returns ℕ + 1", at "a.design" line 20
- "size(Str)" in "os.size(Str) returns [size(Str)]", at "a.design" line 23
Write a new metavariable in its place. A Define or a Terminology computes it in a line "fact" with "≡"; for a Todo, a Story says its value.
Warning TextHead
""", """
Modules: os

NonTerminals: State

Characters: .all, .used, .state, .size, busy, size

Grammar:
State ::= busy(ℕ) | [ℕ]

Signature: size(Str) ≝ ℕ

Notation: size("") ≝ 0

Notation: size("a") ≝ 1

Todo: os.all returns ℕ

Todo: os.state returns busy(ℕ + 1)

Define os.used returns ℕ + 1:
A fact os.all returns ℕ

Define os.size(Str) returns [size(Str)]:
A fact os.all returns 1

Define os.size(Str) returns ℕ:
A fact os.all returns 2
A fact size(Str) ≡ ℕ

Story:
A fact os.used returns Symbol
A fact os.size(Str) returns Symbol'
A fact os.state returns Symbol
B require Symbol ≠ Symbol'
"""); }
  @Test void aTerminologyBetweenDefines(){ ok("""
1 Story, 0 Signatures, 0 Notations, 1 Terminology, 2 Todos, 4 Defines.
Defines of level 1: os$a
Defines of level 2: os$b
Defines of level 3: os$c
Defines of level 4: os$d

The Defines use these operations, but no Story says what is true after them:
- "os$x ←", at "a.design" line 7
Without it, nothing is known about the state after a Define using them.
Write a Story with the operation as its "action", and a line "after".
Warning UntoldEffect

These chains of Defines are long, and no Story uses the operations after the first one:
- 4 levels: "os$a" > "os$b" > "os$c" > "os$d"
This is how an implementation plan is written. In a design, Stories say what the first operation does, Notations compute the values, and most of the operations in the middle are not needed.
Warning DeepDefines
""", """
Modules: os

Characters: .x, $x, $a, $b, $c, $d, ←, ready, done1

Todo: os.x returns ℕ

Todo: os$x ← ℕ

Define os$a:
A fact ready
B action os$x ← 1

Terminology ready:
A action os$b

Define os$b:
A action os$c

Define os$c:
A action os$d

Define os$d:
A action os$x ← 2

Story:
A action os$a
B after os.x returns 1
"""); }
  @Test void aDefineThatPropagatesAnError(){ ok("""
2 Stories, 0 Signatures, 0 Notations, 0 Terminologies, 0 Todos, 3 Defines.
Defines of level 1: os.div
Defines of level 2: os.safe

These lines "action require" accept also other outcomes:
- "os.div(2) returns 1", at "a.design" line 14
- "os.div(0) throws zero", at "a.design" line 17
They only exclude the outcomes of the other kind: "throws" for "returns", and "returns" for "throws".
Write a new metavariable as the outcome, and say its value in a line "after".
Warning LooseRequire
""", """
Modules: os

Characters: .safe, .div, zero

Define os.safe(ℕ) returns ℕ':
A fact ℕ - 1 ≡ ℕ'

Define os.safe(ℕ) throws zero:
A fact ℕ = 0

Define os.div(ℕ) returns ℕ':
A action propagate os.safe(ℕ) returns ℕ'

Story:
A action require os.div(2) returns 1

Story:
A action require os.div(0) throws zero
"""); }
  @Test void aHeadThatIsNotComputed(){ ok("""
1 Story, 0 Signatures, 0 Notations, 1 Terminology, 2 Todos, 2 Defines.
Defines of level 1: os$down

These heads contain a text that is not computed:
- "ℕ + 1" in "os$down(ℕ + 1)", at "a.design" line 12
- "ℕ * 2" in "small(ℕ * 2)", at "a.design" line 15
Write a new metavariable in its place. A Define or a Terminology computes it in a line "fact" with "≡"; for a Todo, a Story says its value.
Warning TextHead

The Defines use these operations, but no Story says what is true after them:
- "os$x ←", at "a.design" line 7
Without it, nothing is known about the state after a Define using them.
Write a Story with the operation as its "action", and a line "after".
Warning UntoldEffect
""", """
Modules: os

Characters: .x, $x, $down, ←, small

Todo: os.x returns ℕ

Todo: os$x ← ℕ

Define os$down(0):
A action os$x ← 0

Define os$down(ℕ + 1):
A action os$down(ℕ)

Terminology small(ℕ * 2):
A fact ℕ < 3 holds

Story:
A action os$down(ℕ)
B after os.x returns 0
B after small(2 * 2)
"""); }
  @Test void aNotationWithNoReplacement(){ ok("""
1 Story, 1 Signature, 1 Notation, 0 Terminologies, 0 Todos, 0 Defines.
""", """
Characters: f

Signature: f(ℕ) ≝ ℕ'

Notation noReplacement: f(ℕ) ≝ ℕ

Story:
A require f(1) ≡ 1
"""); }
  @Test void moreDefinesThanStories(){ ok("""
1 Story, 0 Signatures, 0 Notations, 0 Terminologies, 1 Todo, 5 Defines.
Defines of level 1: app$open, app$read, app$move, app$copy, app$drop

The Stories use these operations, but no Story shows these cases of them:
- "os$save(Path) returns done", at "a.design" line 7
Write a Story where the operation goes in that way, saying what must be true after it.
Warning UntoldOutcome

The Defines have more lines than the Stories and the Terminologies:
- Defines: 15 lines
- Stories and Terminologies: 7 lines
A Define says how an operation works, as an implementation plan does. A Story says what must be true after it.
Write the Stories first, and keep a Define only when the Stories are not enough.
Warning MostlyDefines
""", """
Modules: os, app

NonTerminals: Path

Characters: $open, $read, $move, $copy, $drop, $save

Todo: os$save(Path) returns done

Define app$open(Path) returns done:
A action propagate os$save(Path) returns done
B after hasOutcome(os$save(Path))

Define app$read(Path) returns done:
A action propagate os$save(Path) returns done
B after hasOutcome(os$save(Path))

Define app$move(Path) returns done:
A action propagate os$save(Path) returns done
B after hasOutcome(os$save(Path))

Define app$copy(Path) returns done:
A action propagate os$save(Path) returns done
B after hasOutcome(os$save(Path))

Define app$drop(Path) returns done:
A action propagate os$save(Path) returns done
B after hasOutcome(os$save(Path))

Story:
A action app$open(Path) returns done
B action app$read(Path) returns done
C action app$move(Path) returns done
D action app$copy(Path) returns done
E action app$drop(Path) returns done
F after hasOutcome(os$save(Path))
"""); }
}
