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
  @Test void aLaterFactCounts(){ runs("""
a.design line 30: holds in 1 run.
""", """
Story:
A fact box.size returns ℕ
B action box$add(1) returns done
C after box.size returns 2
D fact ℕ = 1
"""); }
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
}
