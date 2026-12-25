package examples;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.regex.Pattern;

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
a.design line 33: holds in 1 run.
""", """
Story:
A fact box.size returns ℕ'
B action box$twice(ℕ)
C after box.size returns ℕ' + ℕ + ℕ
"""); }
  @Test void brokenChain(){ broken("""
""", design("""
Story:
A fact box.size returns 1
B action box$twice(2)
C after box.size returns 3
""")); }
  @Test void eachOutcome(){ runs("""
""", """
Story:
A fact box.size returns ℕ
B action box$add(5) throws Symbol
C after Symbol = tooBig
C after box.size returns ℕ
"""); }
  @Test void noOutcome(){ broken("""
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
""", """
Story:
A fact box.size returns ℕ
A fact ℕ > 9 holds
B action box$add(1) returns done
C after box.size returns 0
"""); }
  @Test void unchangedIsNotAnError(){ runs("""
""", """
Define box$add(ℕ) returns done:
A fact ℕ = 0
B action box$reset

Story:
A fact box.limit returns ℕ
B action box$add(1) returns done
C after box.limit returns ℕ

Story:
A fact box.size returns 5
B action box$add(0) returns done
C after box.size returns 0
"""); }
  @Test void theWorldCanChange(){ runs("""
""", """
Story:
A fact box.size returns 1
B action box$add(2) returns done
C after box.size returns 3
D fact box.size returns 8
E action box$add(2) throws tooBig
"""); }
  @Test void onlyTodos(){ runs("""
""", """
Story:
A action box$size ← 1
B action box$size ← 2
C after box.size returns 2
"""); }
  @Test void bank3(){ }
}
