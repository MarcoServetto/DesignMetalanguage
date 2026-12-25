package advice;

import org.junit.jupiter.api.Test;

public final class DefinesTest extends testUtils.AdviceTestBase{
  @Test void levelsOfDefines(){ ok("""
1 Story, 0 Signatures, 0 Notations, 0 Terminologies, 2 Todos, 5 Defines.
Defines of level 1: os$a
Defines of level 2: os$b
Defines of level 3: os$c
Defines of level 4: os$d

These chains of Defines are long, and no Story uses the operations after the first one:
- 4 levels: "os$a" > "os$b" > "os$c" > "os$d"
This is how an implementation plan is written. A design says what happens with Stories, and computes with Notations.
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

These chains of Defines are long, and no Story uses the operations after the first one:
- 4 levels: "os$a" > "os$b" > "os$c" > "os$d"
This is how an implementation plan is written. A design says what happens with Stories, and computes with Notations.
Warning DeepDefines

These Defines have only one case, and only one other operation uses them:
- "os$c", at "a.design" line 15, used by "os$b"
- "os$d", at "a.design" line 19, used by "os$c"
Their lines can be written in the Define using them.
Warning OneCaller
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
}
