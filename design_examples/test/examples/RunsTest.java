package examples;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

import message.DesignErrors;
import model.Source;
import parser.Parser;

public final class RunsTest extends testUtils.ExamplesTestBase{
  ///Two operations store a number, and "$twice" uses "$add".
  private static final String box= """
Modules: box

Characters: .size, .limit, $size, $add, $twice, $reset, ←, tooBig

Todo: box.size returns ℕ

Todo: box.limit returns ℕ

Todo: box$size ← ℕ

Todo: box$reset

Story:
A action box$size ← ℕ
B after box.size returns ℕ

Define box$add(ℕ) returns done:
A fact box.size returns ℕ'
A fact ℕ' + ℕ ≤ 9 holds
B action box$size ← ℕ' + ℕ

Define box$add(ℕ) throws tooBig:
A fact box.size returns ℕ'
A fact ℕ' + ℕ > 9 holds

Define box$twice(ℕ):
A action box$add(ℕ) returns done
B action box$add(ℕ) returns done

""";
  private static void runs(String expected, String story){ assertEquals(expected.strip(), Runs.of(design(story))); }
  private static model.Design design(String story){ return Parser.written(List.of(Source.of("a.design", box+story))); }
  private static void broken(String expected, model.Design d){ assertEquals(expected.strip(), assertThrows(DesignErrors.class, () -> Runs.of(d)).getMessage().strip()); }
  @Test void chain(){ runs("""
a.design line 30: holds in 1 run.
""", """
Story:
A fact box.size returns 1
B action box$twice(2)
C after box.size returns 5
"""); }
  @Test void brokenChain(){ broken("""
a.design line 30: does not hold.

In file: a.design

030| Story:
   | ^^^^^^

While inspecting the Story section
This Story does not hold in this run:
  fact box.size returns 1
  action box$twice(2)   //Define at a.design line 26
    action box$add(2) returns done   //Define at a.design line 17
      action box$size ← 3
    action box$add(2) returns done   //Define at a.design line 17
      fact box.size returns 3
      (box.size returns 3, by the Story at a.design line 13)
      action box$size ← 5
      (box.size returns 5, by the Story at a.design line 13)
"box.size returns 3" does not hold.
Error BrokenRun
""", design("""
Story:
A fact box.size returns 1
B action box$twice(2)
C after box.size returns 3
""")); }
  @Test void eachOutcome(){ runs("""
a.design line 30: holds in 1 run.
""", """
Story:
A fact box.size returns ℕ
B action box$add(5) throws Symbol
C after Symbol = tooBig
C after box.size returns ℕ
"""); }
  @Test void noOutcome(){ broken("""
a.design line 37: holds in 1 run.
a.design line 37: does not hold.

In file: a.design

037| Story:
   | ^^^^^^

While inspecting the Story section
This Story does not hold in this run:
  fact box.size returns 0
No Define applies to "box$half".
Error BrokenRun
""", design("""
Characters: $half

Define box$half returns done:
A fact box.size returns ℕ
A fact ℕ > 1 holds
B action box$size ← 1

Story:
A action require box$half returns done
B after box.size returns 1
""")); }
  @Test void theStoryNeverHappens(){ runs("""
a.design line 30: not decided.
  No example of a run was found.
""", """
Story:
A fact box.size returns ℕ
A fact ℕ > 9 holds
B action box$add(1) returns done
C after box.size returns 0
"""); }
  @Test void unchangedIsNotAnError(){ runs("""
a.design line 35: holds in 1 run.
a.design line 40: not decided.
  No Story says what "box.size" is after "box$reset".
""", """
Characters: $clear

Define box$clear:
A action box$reset

Story:
A fact box.limit returns ℕ
B action box$clear
C after box.limit returns ℕ

Story:
A fact box.size returns 5
B action box$clear
C after box.size returns 0
"""); }
  @Test void theWorldCanChange(){ runs("""
a.design line 30: holds in 1 run, 1 other run has no example.
""", """
Story:
A fact box.size returns 1
B action box$add(2) returns done
C after box.size returns 3
D fact box.size returns 8
E action box$add(2) throws tooBig
"""); }
  @Test void aLaterFactExcusesNothing(){ broken("""
a.design line 30: does not hold.

In file: a.design

030| Story:
   | ^^^^^^

While inspecting the Story section
This Story does not hold in this run:
  fact box.size returns 7
  action box$add(1) returns done   //Define at a.design line 17
    action box$size ← 8
    (box.size returns 8, by the Story at a.design line 13)
"box.size returns 2" does not hold.
Error BrokenRun
""", design("""
Story:
A fact box.size returns ℕ
B action box$add(1) returns done
C after box.size returns 2
D fact ℕ = 1
""")); }
  @Test void onlyTodos(){ runs("""
a.design line 30: not decided.
  No Define is used.
""", """
Story:
A action box$size ← 1
B action box$size ← 2
C after box.size returns 2
"""); }
  @Test void theRestOfAList(){ assertEquals("""
a.design line 32: holds in 1 run, 1 other run has no example.
a.design line 32: holds in 1 run.""", Runs.of(Parser.written(List.of(Source.of("a.design", """
Modules: shop

NonTerminals: Item, Items, Status, Active

Characters: is, waiting, sold, .items, $items, $pay, $drop, ←, paid, free

Grammar:
Item ::= Str is Status
Status ::= Active | sold
Active ::= waiting(ℕ)
Items ::= Item1 .. Itemn

Todo: shop.items returns [Items]

Todo: shop$items ← [Items]

Story:
A action shop$items ← [Items]
B after shop.items returns [Items]

Define shop$drop(Str) returns Symbol:
A fact shop.items returns [Items Str is Status Items']
B action shop$items ← [Items Items']
C action shop$pay returns Symbol

Define shop$pay returns paid:
A fact shop.items returns [_Items _Str is waiting(_ℕ) _Items]

Define shop$pay returns free:
A fact shop.items returns []

Story:
A fact shop.items returns ["a" is waiting(1) "b" is waiting(2)]
B action require shop$drop("a") returns _Symbol
C after shop.items returns ["b" is waiting(2)]
"""))))); }
  @Test void theStoriesAboutEachStateHoldAlsoWhenTheWorldChanges(){ runs("""
a.design line 39: holds in 2 runs.
""", """
Characters: $show

Story:
A fact box.size returns ℕ
B require ℕ ≤ 9 holds

Define box$show returns ℕ:
A fact box.size returns ℕ

Story:
A action box$add(1) returns done
B fact box.size returns ℕ
C action box$show returns ℕ'
D after ℕ' ≤ 9 holds
"""); }
  @Test void noStateIsAgainstAStory(){ runs("""
a.design line 39: holds in 1 run.
""", """
Characters: $set

Story:
A fact box.size returns ℕ
B require ℕ ≤ 9 holds

Define box$set(ℕ):
A action box$size ← ℕ

Story:
A action box$set(ℕ)
B after ℕ ≤ 9 holds
"""); }
  @Test void anActionCanChangeWhatItReturns(){ runs("""
a.design line 46: not decided.
  No Story says what "box$pop" is after "box$pop returns 2".
""", """
Characters: $push, $pop, $swap

Todo: box$push(ℕ) returns done

Todo: box$pop returns ℕ

Story:
A action box$push(ℕ) returns done
B after box$pop returns ℕ

Define box$swap:
A action box$pop returns ℕ
B action box$pop returns ℕ'
C action box$push(ℕ) returns done
D action box$push(ℕ') returns done

Story:
A action box$push(1) returns done
B action box$push(2) returns done
C action box$swap
D after box$pop returns 1
"""); }
  private static final String ask= """
Characters: $ask, $go

Todo: box$ask returns ℕ

Story:
A action box$ask returns ℕ
B after ℕ = 1

""";
  @Test void aStoryLimitsTheResultOfAnAction(){ runs("""
a.design line 41: holds in 1 run.
a.design line 41: holds in 1 run.
""", ask+"""
Define box$go returns done:
A action box$ask returns 1

Story:
A action require box$go returns done
"""); }
  @Test void aStoryLimitsTheResultInAFact(){ runs("""
a.design line 41: holds in 1 run.
""", ask+"""
Define box$go returns ℕ:
A fact box$ask returns ℕ

Story:
A action box$go returns ℕ
B after ℕ = 1
"""); }
  @Test void aRunThatStopsIsChecked(){ broken("""
a.design line 38: does not hold.

In file: a.design

038| Story:
   | ^^^^^^

While inspecting the Story section
This Story does not hold in this run:
  action box$jump   //Define at a.design line 32
    action box$size ← 2
    (box.size returns 2, by the Story at a.design line 13)
"box.size returns 3" does not hold.
Error BrokenRun
""", design("""
Characters: $jump, $one

Define box$jump:
A action box$size ← 2

Define box$one:
A fact box.size returns 1

Story:
A action box$jump
B after box.size returns 3
C action box$one
""")); }
  @Test void aStoryForSomeStates(){ runs("""
a.design line 44: not decided.
  No Story says what "box.size" is after "box$inc returns done".
""", """
Characters: $inc, $go

Todo: box$inc returns done

Story:
A fact box.limit returns 9
A fact box.size returns ℕ
A fact ℕ' ≡ ℕ + 1
B action box$inc returns done
C after box.size returns ℕ'

Define box$go:
A action box$inc returns done

Story:
A fact box.size returns 1
B action box$go
C after box.size returns 2
"""); }
  @Test void aStoryForSomeArguments(){ runs("""
a.design line 43: not decided.
  No Story says what "box.get(Str')" is after "box$put(Str,3)".
""", """
Characters: .get, $put, $set

Todo: box.get(Str) returns ℕ

Todo: box$put(Str,ℕ)

Story:
A action box$put(Str,ℕ)
B after box.get(Str) returns ℕ

Define box$set(Str,ℕ):
A action box$put(Str,ℕ)

Story:
A fact box.get(Str') returns ℕ'
B action box$set(Str,3)
C after box.get(Str') returns 3
"""); }
  @Test void twoStoriesForTwoRanges(){ runs("""
a.design line 47: holds in 1 run.
a.design line 51: not decided.
  No Story says what "box.size" is after "box$clamp(ℕ)".
""", """
Characters: $clamp, $go

Todo: box$clamp(ℕ)

Story:
A fact ℕ < 9 holds
B action box$clamp(ℕ)
C after box.size returns ℕ

Story:
A fact ℕ > 9 holds
B action box$clamp(ℕ)
C after box.size returns 9

Define box$go(ℕ):
A action box$clamp(ℕ)

Story:
A action box$go(8)
B after box.size returns 8

Story:
A action box$go(ℕ)
B after not(box.size returns 10)
"""); }
  @Test void aStoryWithASequenceIsRead(){ runs("""
a.design line 45: not decided.
  No Story says what `box.get("a")` is after `box$zero({"a","b"})`.
""", """
Characters: .get, $zero, $go

Todo: box.get(Str) returns ℕ

Todo: box$zero({Str1 ,.., Strn})

Story:
A action box$zero({Str1 ,.., Strn})
B after box.get(Str1) returns 0
B ..
B after box.get(Strn) returns 0

Define box$go:
A action box$zero({"a","b"})

Story:
A fact box.get("a") returns 5
B action box$go
C after box.get("a") returns 5
"""); }
  @Test void aFactDoesNotHappen(){ broken("""
a.design line 30: does not hold.

In file: a.design

030| Story:
   | ^^^^^^

While inspecting the Story section
This Story does not hold in this run:
  fact box.size returns 1
  fact box$add(3) returns done   //Define at a.design line 17
    action box$size ← 4
  action box$add(2) returns done   //Define at a.design line 17
    fact box.size returns 1
    action box$size ← 3
    (box.size returns 3, by the Story at a.design line 13)
"box.size returns 6" does not hold.
Error BrokenRun
""", design("""
Story:
A fact box.size returns 1
A fact box$add(3) returns done
B action box$add(2) returns done
C after box.size returns 6
""")); }
  @Test void aLineWithNoExampleDoesNotHold(){ runs("""
a.design line 53: not decided.
  No example of a run was found.
""", """
Characters: .get, $del, $drop, missing

Todo: box.get(Str) returns ℕ

Todo: box.get(Str) throws missing

Todo: box$del(Str)

Story:
A action box$del(Str)
B after box.get(Str) throws missing

Story:
A fact Str ≠ Str'
A fact box.get(Str') returns ℕ
B action box$del(Str)
C after box.get(Str') returns ℕ

Define box$drop(Str,Str'):
A action box$del(Str')
B action box$del(Str)
C action box$del(Str)

Story:
A fact Str ≠ Str'
B action box$drop(Str,Str')
C after box.get(Str') returns 1
"""); }
  @Test void aStoryThatSaysNotIsRead(){ runs("""
a.design line 39: not decided.
  No Story says what "box.size" is after "box$reset".
""", """
Characters: $clear

Story:
A action box$reset
B after not(box.size returns 5)

Define box$clear:
A action box$reset

Story:
A fact box.size returns 5
B action box$clear
C after box.size returns 5
"""); }
  @Test void aTodoCanThrow(){ runs("""
a.design line 39: holds in 1 run.
a.design line 39: not decided.
  No Story says if "box$save" returns or throws.
""", """
Characters: $save, $keep

Todo: box$save returns done

Todo: box$save throws Symbol

Define box$keep returns done:
A action propagate box$save returns done

Story:
A action require box$keep returns done
"""); }
  @Test void theFirstActionIsATodo(){ broken("""
a.design line 30: does not hold.

In file: a.design

030| Story:
   | ^^^^^^

While inspecting the Story section
This Story does not hold in this run:
  action box$size ← 1
  action box$add(1) returns done   //Define at a.design line 17
    fact box.size returns 1
    (box.size returns 1, by the Story at a.design line 13)
    action box$size ← 2
    (box.size returns 2, by the Story at a.design line 13)
"box.size returns 3" does not hold.
Error BrokenRun
""", design("""
Story:
A action box$size ← 1
B action box$add(1) returns done
C after box.size returns 3
""")); }
  @Test void eachStateShowsItsFacts(){ broken("""
a.design line 30: does not hold.

In file: a.design

030| Story:
   | ^^^^^^

While inspecting the Story section
This Story does not hold in this run:
  fact box.size returns 2
  action box$add(1) returns done   //Define at a.design line 17
    action box$size ← 3
  fact box.size returns 2
"2 ≠ 2" does not hold.
Error BrokenRun
""", design("""
Story:
A fact box.size returns 2
B action box$add(1) returns done
C fact box.size returns ℕ
D require 2 ≠ ℕ
""")); }
  @Test void aCharacterAsTheArgument(){ runs("""
a.design line 51: holds in 2 runs.
""", """
NonTerminals: Key

Characters: .get, $put, $fill

Grammar:
a, b in Key

Todo: box.get(Key) returns ℕ

Todo: box$put(Key,ℕ)

Story:
A action box$put(Key,ℕ)
B after box.get(Key) returns ℕ

Define box$fill(a):
A action box$put(a,1)

Define box$fill(b):
A action box$put(b,2)

Story:
A action box$fill(Key)
B after not(box.get(Key) returns 3)
"""); }
  @Test void bank3(){ broken("""
transfer.design line 4: does not hold.
transfer.design line 4: does not hold.

In file: transfer.design

004| Story:
   | ^^^^^^

While inspecting the Story section
This Story does not hold in this run:
  fact bank.balance(Account) returns 10
  action bank$withdraw(Account,4) returns done   //Define at bank.design line 60
    action bank.balance(Account) returns 10
    action bank$replace(Account,10,14) returns done
    (bank.balance(Account) returns 14, by the Story at bank.design line 44)
"bank.balance(Account) returns 6" does not hold.
Error BrokenRun
""", Parser.written(sources("bank").stream().map(s -> Source.of(s.name(), String.join("\n", s.lines()).replace("ℕ',ℕ' - ℕ)", "ℕ',ℕ' + ℕ)"))).toList())); }
  @Test void requiredError(){ broken("""
a.design line 38: holds in 1 run.
a.design line 38: holds in 1 run.
a.design line 41: not decided.
  No example of a run was found.
a.design line 41: does not hold.

In file: a.design

041| Story:
   | ^^^^^^

While inspecting the Story section
This Story does not hold.
"box$check(2) throws tooBig" does not hold.
Error BrokenRun
""", design("""
Characters: $check, tooSmall

Define box$check(ℕ) throws tooBig:
A fact ℕ > 9 holds

Define box$check(ℕ) throws tooSmall:
A fact ℕ < 5 holds

Story:
A action require box$check(10) throws tooBig

Story:
A action require box$check(2) throws tooBig
""")); }
  @Test void requiredResult(){ broken("""
a.design line 37: holds in 1 run.
a.design line 37: holds in 1 run.
a.design line 41: holds in 1 run.
a.design line 41: does not hold.
a.design line 44: holds in 1 run.
a.design line 44: does not hold.

In file: a.design

041| Story:
   | ^^^^^^

While inspecting the Story section
This Story does not hold.
No Define applies to "box$next(0)".
Error BrokenRun

In file: a.design

044| Story:
   | ^^^^^^

While inspecting the Story section
This Story does not hold.
"box$next(2) returns ℕ''" with "ℕ' + 2 ≡ ℕ''" does not hold.
Error BrokenRun
""", design("""
Characters: $next, tooSmall

Define box$next(ℕ) returns ℕ':
A fact ℕ > 0 holds
A fact ℕ - 1 ≡ ℕ'
B action box$size ← ℕ'

Story:
A fact ℕ > 0 holds
B action require box$next(ℕ) returns _ℕ

Story:
A action require box$next(ℕ) returns ℕ'

Story:
A fact ℕ > 0 holds
B action require box$next(ℕ) returns ℕ' + 2
""")); }
  @Test void aTodoWithATerminologyAfterIt(){ runs("""
a.design line 45: holds in 1 run.
""", """
Characters: $limit, $full, isLimit

Todo: box$limit ← ℕ

Terminology isLimit(ℕ):
A fact box.limit returns ℕ

Story:
A action box$limit ← ℕ
B after isLimit(ℕ)

Define box$full:
A fact box.size returns ℕ
B action box$limit ← ℕ

Story:
A fact box.size returns 3
B action box$full
C after box.limit returns 3
"""); }
  @Test void aTodoThatNeverThrows(){ runs("""
a.design line 36: not decided.
  No Define is used.
a.design line 42: holds in 1 run.
a.design line 42: holds in 1 run.
""", """
Characters: $read, $copy

Todo: box$read returns ℕ

Todo: box$read throws tooBig

Story:
A action require box$read returns _ℕ

Define box$copy returns ℕ:
A action box$read returns ℕ

Story:
A action require box$copy returns _ℕ
"""); }
  @Test void aTerminologyThatIsNotTheSameAsItsLines(){ runs("""
a.design line 43: holds in 1 run.
a.design line 43: not decided.
  The Story at a.design line 36 is not used.
""", """
Characters: $less, positive

Terminology positive:
A fact box.limit returns ℕ
A fact ℕ > 0 holds

Story:
A require positive

Define box$less returns ℕ':
A fact box.limit returns ℕ
A fact ℕ - 1 ≡ ℕ'

Story:
A action require box$less returns _ℕ
"""); }
  @Test void requiredResultAndAnError(){ broken("""
a.design line 38: holds in 1 run.
a.design line 38: holds in 1 run.
a.design line 41: holds in 1 run.
a.design line 41: does not hold.

In file: a.design

041| Story:
   | ^^^^^^

While inspecting the Story section
This Story does not hold.
"not(box$keep(6) throws _Symbol)" does not hold.
Error BrokenRun
""", design("""
Characters: $keep

Define box$keep(ℕ) returns done:
A fact ℕ > 0 holds

Define box$keep(ℕ) throws tooBig:
A fact ℕ > 5 holds

Story:
A action require box$keep(5) returns done

Story:
A action require box$keep(6) returns done
""")); }
  @Test void aTerminologyThatOnlySaysThatThereIsAResult(){ runs("""
a.design line 49: holds in 1 run.
""", """
Characters: $inc, $w, ok

Todo: box$inc

Terminology ok:
A fact box.limit returns ℕ

Story:
A action box$inc
B after ok

Story:
A fact box.size returns 1
B action box$inc
C after box.limit returns 2

Define box$w:
A action box$inc

Story:
A fact box.size returns 1
B action box$w
C after box.limit returns 2
"""); }
  @Test void aTerminologyForOneValue(){ runs("""
a.design line 42: holds in 1 run.
a.design line 42: not decided.
  The Story at a.design line 35 is not used.
""", """
Characters: $keep, ok

Terminology ok(0):
A fact box.limit returns 0

Story:
A fact box.size returns ℕ
B require ok(ℕ)

Define box$keep returns done:
A fact box.size returns 0

Story:
A action require box$keep returns done
"""); }
  @Test void everyErrorIsAnotherOutcome(){ broken("""
a.design line 38: holds in 1 run.
a.design line 38: does not hold.

In file: a.design

038| Story:
   | ^^^^^^

While inspecting the Story section
This Story does not hold.
"not(box$keep(7) returns _Symbol)" does not hold.
Error BrokenRun
""", design("""
Characters: $keep

Define box$keep(ℕ) returns done:
A fact ℕ > 2 holds

Define box$keep(ℕ) throws tooBig:
A fact ℕ > 5 holds

Story:
A action require box$keep(7) throws _Symbol
""")); }
  @Test void theOtherOutcomeIsNotDecided(){ runs("""
a.design line 42: holds in 1 run.
a.design line 42: not decided.
  No Story says if "box.read" returns or throws.
""", """
Characters: $keep, .read

Todo: box.read returns ℕ

Todo: box.read throws Symbol

Define box$keep returns done:
A fact 0 = 0

Define box$keep throws Symbol:
A fact box.read throws Symbol

Story:
A action require box$keep returns done
"""); }
  @Test void aCallWithAReplacement(){ runs("""
a.design line 38: holds in 1 run.
""", """
Characters: $keep

Define box$keep(ℕ) returns done:
A fact ℕ > 0 holds

Define box$keep(Symbol) throws tooBig:
A fact Symbol ∉ {1} holds

Story:
A require box$keep(0 + 1) returns done
"""); }
  @Test void aBrokenCallWithAReplacement(){ broken("""
a.design line 35: not decided.
  No example of a run was found.
a.design line 35: does not hold.

In file: a.design

035| Story:
   | ^^^^^^

While inspecting the Story section
This Story does not hold.
"box$keep(ℕ) returns 5" with "1 + 1 ≡ ℕ" does not hold.
Error BrokenRun
""", design("""
Characters: $keep

Define box$keep(ℕ) returns ℕ:
A fact ℕ > 0 holds

Story:
A action require box$keep(1 + 1) returns 5
""")); }
  @Test void aSequenceAsTheArgument(){ runs("""
a.design line 40: holds in 1 run.
a.design line 40: not decided.
  A line has a sequence.
""", """
Characters: $first

NonTerminals: xs

Grammar:
xs ::= [Str1 .. Strn]

Define box$first(xs) returns "z":
A fact 0 = 0

Story:
A action require box$first([Str1 .. Strn]) returns Strk
"""); }
  @Test void anAfterLineDoesNotDecideTheDefine(){ runs("""
a.design line 36: holds in 1 run.
a.design line 36: holds in 1 run.
""", """
Characters: $keep

Define box$keep returns done:
A action box$size ← 3
B after box.size returns 4

Story:
A action require box$keep returns done
"""); }
  @Test void duringIsNotChecked(){ runs("""
a.design line 30: holds in 1 run.
a.design line 30: holds in 1 run.
""", """
Story:
A fact box.size returns 1
B action require box$add(2) returns done
B during: The user sees that box.size returns 7.
C after box.size returns 3
"""); }
}
