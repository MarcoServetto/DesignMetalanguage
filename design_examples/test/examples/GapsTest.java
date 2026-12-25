package examples;

import org.junit.jupiter.api.Test;

public final class GapsTest extends testUtils.ExamplesTestBase{
  @Test void forgottenError(){ ok("""
In file: a.design

011| Define $save(Path,Str) returns done:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "$save(Path,Str)" does when "fs$write(Path,Str) throws diskFull".
Warning Gap
""", """
Modules: fs

NonTerminals: Path

Characters: $write, $save, .read, diskFull, noFile

Todo: fs$write(Path,Str) returns done

Todo: fs$write(Path,Str) throws diskFull

Define $save(Path,Str) returns done:
A action fs$write(Path,Str) returns done
"""); }
  @Test void propagatedError(){ ok("""

""", """
Modules: fs

NonTerminals: Path

Characters: $write, $save, .read, diskFull, noFile

Todo: fs$write(Path,Str) returns done

Todo: fs$write(Path,Str) throws diskFull

Define $save(Path,Str) returns done:
A action propagate fs$write(Path,Str) returns done
"""); }
  @Test void errorOnPurpose(){ ok("""
1 Story is not checked here: examples.Runs checks the Stories with actions.
""", """
Modules: fs

NonTerminals: Path

Characters: $write, $save, .read, diskFull, noFile

Todo: fs$write(Path,Str) returns done

Todo: fs$write(Path,Str) throws diskFull

Define $save(Path,Str) returns done:
A action fs$write(Path,Str) returns done

Story: //the disk is never full
A fact fs$write(Path,Str) throws diskFull
B action $none
C after not(hasOutcome($save(Path,Str)))
"""); }
  @Test void calledDefine(){ ok("""
In file: a.design

014| Define $saveAll(Path,Str) returns done:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "$saveAll(Path,Str)" does when "$save(Path,Str) throws diskFull".
Warning Gap
""", """
Modules: fs

NonTerminals: Path

Characters: $write, $save, $saveAll, .read, diskFull, noFile

Todo: fs$write(Path,Str) returns done

Todo: fs$write(Path,Str) throws diskFull

Define $save(Path,Str) returns done:
A action propagate fs$write(Path,Str) returns done

Define $saveAll(Path,Str) returns done:
A action $save(Path,Str) returns done
"""); }
  @Test void forgottenAlternative(){ ok("""
In file: a.design

012| Define user$ask returns 1:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "user$ask" does when "user.answer returns cancel".
Warning Gap
""", """
Modules: user

NonTerminals: Answer

Characters: yes, no, cancel, .answer, $ask

Grammar:
Answer ::= yes | no | cancel

Todo: user.answer returns Answer

Define user$ask returns 1:
A fact user.answer returns yes

Define user$ask returns 0:
A fact user.answer returns no
"""); }
  @Test void allTheAlternatives(){ ok("""

""", """
Modules: user

NonTerminals: Answer

Characters: yes, no, cancel, .answer, $ask

Grammar:
Answer ::= yes | no | cancel

Todo: user.answer returns Answer

Define user$ask returns 1:
A fact user.answer returns yes

Define user$ask returns 0:
A fact user.answer returns no

Define user$ask throws cancel:
A fact user.answer returns cancel
"""); }
  @Test void equalNumbers(){ ok("""
In file: a.design

007| Define os$add(ℕ) throws small:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "os$add(10)" does when "os.size returns 10".
Warning Gap
""", """
Modules: os

Characters: .size, $add, small, large

Todo: os.size returns ℕ

Define os$add(ℕ) throws small:
A fact os.size returns ℕ'
A fact ℕ < ℕ' holds

Define os$add(ℕ) throws large:
A fact os.size returns ℕ'
A fact ℕ > ℕ' holds
"""); }
  @Test void allTheNumbers(){ ok("""

""", """
Modules: os

Characters: .size, $add, small, large

Todo: os.size returns ℕ

Define os$add(ℕ) throws small:
A fact os.size returns ℕ'
A fact ℕ < ℕ' holds

Define os$add(ℕ) throws large:
A fact os.size returns ℕ'
A fact ℕ ≥ ℕ' holds
"""); }
  @Test void oneText(){ ok("""
In file: a.design

005| Define os$add(Str) returns done:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what `os$add("a")` does.
Warning Gap
""", """
Modules: os

Characters: $add

Define os$add(Str) returns done:
A fact Str ≠ "a"
"""); }
  @Test void moreSpecificHead(){ ok("""
a.design line 16: not decided.
  The search could not decide if `hasOutcome(os$put(a,""))`.
1 Story is not checked here: examples.Runs checks the Stories with actions.

In file: a.design

010| Define os$put(a,Str) returns done:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what `os$put(c,"")` does.
Warning Gap
""", """
Modules: os

NonTerminals: Name, Names

Characters: a, b, c, $put, unknown

Grammar:
Name ::= a | b | c

Define os$put(a,Str) returns done:
A action $none

Define os$put(b,Str) throws unknown:
A action $none

Story:
A action require os$put(Name,Str) returns done
"""); }
  @Test void condition(){ ok("""
In file: a.design

015| Define db$add(Name) throws known:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "db$add(Name4)" does when "db.names returns []".
Warning Gap
""", """
Modules: db

NonTerminals: Name, Names

Characters: .names, $add, known, isKnown

Grammar:
Names ::= Name1 .. Namen

Todo: db.names returns [Names]

Terminology db isKnown Name:
A fact db.names returns [Names Name Names']

Define db$add(Name) throws known:
A fact db isKnown Name
"""); }
  @Test void noCaseForTheResultOfADefine(){ ok("""

""", """
Modules: os

Characters: .size, .half, $add

Todo: os.size returns ℕ

Define os.half returns ℕ:
A fact os.size returns ℕ
A fact ℕ < 5 holds

Define os.half returns 0:
A fact os.size returns ℕ
A fact ℕ ≥ 5 holds

Define os$add returns done:
A fact os.half returns ℕ
A fact ℕ < 5 holds
"""); }
  @Test void aSignatureWithNoNotation(){ ok("""
In file: a.design

011| Define os$check(Str) throws wrong:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "os$check(Str)" does when
- "os.good returns Hash"
- "hash(Str) ≡ Hash"
Warning Gap
""", """
Modules: os

NonTerminals: Hash

Characters: hash, .good, $check, wrong

Signature: hash(Str) ≝ Hash

Todo: os.good returns Hash

Define os$check(Str) throws wrong:
A fact os.good returns Hash
A fact not(hash(Str) ≡ Hash)
"""); }
  @Test void allTheAnswersOfASignatureWithNoNotation(){ ok("""

""", """
Modules: os

NonTerminals: Hash

Characters: hash, .good, $check, wrong

Signature: hash(Str) ≝ Hash

Todo: os.good returns Hash

Define os$check(Str) throws wrong:
A fact os.good returns Hash
A fact not(hash(Str) ≡ Hash)

Define os$check(Str) returns done:
A fact os.good returns Hash
A fact hash(Str) ≡ Hash
"""); }
  @Test void aValueOfTheStateUsedInAComputation(){ ok("""
In file: a.design

013| Define os$pay(Id) returns done:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "os$pay(Id)" does when "not(Id owes _ℕ)".
Warning Gap

In file: a.design

013| Define os$pay(Id) returns done:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
This "Define" can apply in two ways, with different actions or outcomes, to "os$pay(Id)" when
- "Id owes 2399"
- "os$charge(4799) returns done"
- "Id owes 2401"
- "os$charge(4801) returns done"
If the state never allows two ways, write a Story with the "fact" twice, that requires the same values.
Warning Overlap
""", """
Modules: os

NonTerminals: Id

Characters: owes, $charge, $pay, refused

Todo: Id owes ℕ

Todo: os$charge(ℕ) returns done

Todo: os$charge(ℕ) throws refused

Define os$pay(Id) returns done:
A fact Id owes ℕ
B action propagate os$charge(ℕ + 2400) returns done
"""); }
  @Test void aStoryAboutTwoGetters(){ ok("""
1 Story is not checked here: examples.Runs checks the Stories with actions.
""", """
Modules: os

Characters: .start, .now, $wait, tooLate

Todo: os.start returns ℕ

Todo: os.now returns ℕ

Story:
A fact os.start returns ℕ
A fact os.now returns ℕ'
B require ℕ ≤ ℕ' holds

Define os$wait returns done:
A fact os.start returns ℕ
A fact os.now returns ℕ

Define os$wait throws tooLate:
A fact os.start returns ℕ
A fact os.now returns ℕ'
A fact ℕ < ℕ' holds
"""); }
  @Test void withNoStoryAboutTwoGetters(){ ok("""
In file: a.design

009| Define os$wait returns done:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "os$wait" does when
- "os.start returns 10"
- "os.now returns 3"
Warning Gap
""", """
Modules: os

Characters: .start, .now, $wait, tooLate

Todo: os.start returns ℕ

Todo: os.now returns ℕ

Define os$wait returns done:
A fact os.start returns ℕ
A fact os.now returns ℕ

Define os$wait throws tooLate:
A fact os.start returns ℕ
A fact os.now returns ℕ'
A fact ℕ < ℕ' holds
"""); }
  @Test void aStoryRequiresTheOppositeOfACondition(){ ok("""
1 Story is not checked here: examples.Runs checks the Stories with actions.
""", """
Modules: os

Characters: .size, $add, big

Todo: os.size returns ℕ

Story:
A fact os.size returns ℕ
B require not(ℕ = 7)

Define os$add returns done:
A fact os.size returns ℕ
A fact ℕ < 7 holds

Define os$add throws big:
A fact os.size returns ℕ
A fact ℕ > 7 holds
"""); }
  @Test void aFactBeforeTheFactThatGivesItsValue(){ ok("""

""", """
Modules: os

NonTerminals: Name

Characters: .has, .cur, $x

Todo: os.has(Name)

Todo: os.cur returns Name

Define os$x returns 1:
A fact not(os.has(Name))
A fact os.cur returns Name

Define os$x returns 2:
A fact os.cur returns Name
A fact os.has(Name)
"""); }
  @Test void anotherChoiceHasTheOutcome(){ ok("""

""", """
Modules: os

Characters: .on, $x, yes, no, someYes

NonTerminals: Flag

Grammar:
Flag ::= yes | no

Todo: os.on(Str) returns yes

Todo: os.on(Str) returns no

Define os$x returns 1:
A fact Str ∈ {"a","b"} holds
A fact os.on(Str) returns yes

Define os$x returns 2:
A fact os.on("a") returns no
A fact os.on("b") returns no
"""); }
  @Test void manySumsForTheSameNumber(){ ok("""

""", """
Modules: os

Characters: $x

Define os$x(ℕ) returns done:
A fact ℕ' + ℕ'' ≡ ℕ
A fact ℕ' = 3

Define os$x(ℕ) throws 1:
A fact ℕ < 3 holds
"""); }
  @Test void theTextOfTheOtherCall(){ ok("""

""", """
Modules: os

Characters: .big, $x

Todo: os.big(Str) returns Str'

Define os$x returns 1:
A fact os.big(Str) returns "x"
A fact Str = "a"

Define os$x returns 2:
A fact not(os.big("a") returns "x")
"""); }
  @Test void aGetterThatCanHaveNoOutcome(){ ok("""

""", """
Modules: os

Characters: .n, .on, $x, low, yes, no

NonTerminals: Flag

Grammar:
Flag ::= yes | no

Todo: os.n returns ℕ

Todo: os.on returns Flag

Terminology os low:
A fact os.n returns ℕ
A fact ℕ < 3 holds

Define os$x returns 1:
A fact os low

Define os$x returns 2:
A fact not(os low)

Define os$x returns 2:
A fact not(hasOutcome(os.n))
A fact os.on returns yes
"""); }
  @Test void aTodoForOnlyOneText(){ ok("""

""", """
Modules: os

Characters: .at, $x, bad

Todo: os.at(0) returns Str

Todo: os.at(ℕ) throws bad

Define os$x(ℕ) throws bad:
A fact os.at(ℕ) throws bad

Define os$x(0) returns 1:
A fact os.at(0) returns _Str
"""); }
  @Test void aTerminologyInsideOfAnotherOne(){ ok("""

""", """
Modules: os

NonTerminals: Name

Characters: .has, $x, t1, t2

Todo: os.has(Name)

Terminology os t1 Name:
A fact os t2 Name

Terminology os t2 Name:
A fact os.has(Name)

Define os$x(Name) returns 1:
A fact os t1 Name

Define os$x(Name) returns 2:
A fact not(os.has(Name))
"""); }
  @Test void aStoryAboutTheLengthOfAGetter(){ ok("""
1 Story is not checked here: examples.Runs checks the Stories with actions.
""", """
Modules: os

NonTerminals: Name, Names

Characters: .names, $x

Grammar:
Names ::= Name1 .. Namen

Todo: os.names returns [Names]

Story:
A fact os.names returns [Name1 .. Namen]
B require n ≤ 1 holds

Define os$x returns 0:
A fact os.names returns []

Define os$x returns 1:
A fact os.names returns [_Name]
"""); }
}
