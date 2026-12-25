package forms;

import org.junit.jupiter.api.Test;

public final class ShellTest extends testUtils.FormsTestBase{
  @Test void actionThatIsASignature(){ fail("""
In file: a.design

005| Story:
006| A action f(1) holds
   |          ^^^^^^^^^^

While inspecting the Story section
This text does not have the form of any "Define".
It has the form of the "Signature" "f(ℤ) holds" at "a.design" line 3.
The text of an "action" must have the form of a "Todo" or of the head of a "Define".
Error NoForm
""", """
Characters: f

Signature: f(ℤ) holds

Story:
A action f(1) holds
"""); }
  @Test void actionWithOtherArguments(){ fail("""
In file: a.design

005| Story:
006| A action $get(1) returns 1
   |          ~~~~~^~~~~~~~~~~~

While inspecting the Story section
This text does not have the form of any "Todo" or "Define".
The closest is the "Todo" "$get(Str) returns ℤ" at "a.design" line 3.
After "$get(" that form needs a text of form "Str", but there is "1".
Error NoForm
""", """
Characters: $get

Todo: $get(Str) returns ℤ

Story:
A action $get(1) returns 1
"""); }
  @Test void actionWithNoOutcome(){ fail("""
In file: a.design

005| Define $none:
006| A action $get("a")
   |          ~~~~~~~~~^

While inspecting the Define section
This text does not have the form of any "Todo" or "Define".
The closest is the "Todo" "$get(Str) returns ℤ" at "a.design" line 3.
After `$get("a")` that form needs "returns", but the text ends.
Error NoForm
""", """
Characters: $get

Todo: $get(Str) returns ℤ

Define $none:
A action $get("a")
"""); }
  @Test void afterWithATerm(){ fail("""
In file: a.design

015| Story:
016| A action $get(Str) returns ℤ
017| B after seen(ℤ)
   |         ~~~~~^~

While inspecting the Story section
This text does not have the form of any "Signature", "Todo", "Terminology" or "Define".
The closest is the "Terminology" "seen(Str)" at "a.design" line 7.
After "seen(" that form needs a text of form "Str", but there is "ℤ".
Error NoForm
""", """
Characters: $get,seen,.count

Todo: $get(Str) returns ℤ

Todo: Str.count returns ℤ

Terminology seen(Str):
A fact Str.count returns ℤ
A fact ℤ > 0 holds

Story:
A action $get(Str) returns ℤ
B after seen(Str)

Story:
A action $get(Str) returns ℤ
B after seen(ℤ)
"""); }
  @Test void wildcards(){ fail("""
In file: a.design

009| Story:
010| A action $get(_ℤ) returns _
   |          ~~~~~^^~~~~~~~~~~~

While inspecting the Story section
This text does not have the form of any "Todo" or "Define".
The closest is the "Todo" "$get(Str) returns ℤ" at "a.design" line 3.
After "$get(" that form needs a text of form "Str", but there is "_ℤ".
Error NoForm
""", """
Characters: $get

Todo: $get(Str) returns ℤ

Story:
A action $get(_Str) returns _
B action $get(_) returns _ℤ

Story:
A action $get(_ℤ) returns _
"""); }
  @Test void computedArgument(){ ok("""
Characters: $set,.count

Todo: $set(ℤ) returns ℤ'

Todo: .count returns ℤ

Story:
A fact .count returns ℤ
B action $set(ℤ + 1) returns 0
C after .count returns ℤ + 1
"""); }
  @Test void outcomeOfAnyOperation(){ ok("""
Characters: $go,finished

Todo: $go returns 1

Terminology finished(Symbol):
A fact Symbol returns _
"""); }
  @Test void anErrorThatNoOperationGives(){ fail("""
In file: a.design

026| Story:
027| A action $readAll(Str) throws missing
   |          ~~~~~~~~~~~~~~~~~~~~~^^^^^^^

While inspecting the Story section
This text does not have the form of any "Todo" or "Define".
The closest is the "Define" "$readAll(Str) throws full" at "a.design" line 15.
After "$readAll(Str) throws" that form needs "full", but there is "missing".
Error NoForm
""", """
Characters: $get, $read, $readAll, full, missing

NonTerminals: Error

Grammar:
Error ::= full | missing

Todo: $get(Str) returns ℤ

Todo: $get(Str) throws full

Define $read(Str) returns ℤ:
A action propagate $get(Str) returns ℤ

Define $readAll(Str) returns ℤ:
A action propagate $read(Str) returns ℤ

Story:
A action $readAll(Str) throws full
B after 1 < 2 holds

Story:
A action $readAll(Str) throws Error
B after Error = full

Story:
A action $readAll(Str) throws missing
B after 1 < 2 holds
"""); }
  @Test void everyErrorOfAnAction(){ ok("""
Characters: $get, $read, $odd, $even, full, missing, noLine

NonTerminals: Error

Grammar:
Error ::= full | missing | noLine(ℕ)

Todo: $get(Str) returns ℤ

Todo: $get(Str) throws Error

Define $odd(Str) returns ℤ:
A action propagate $even(Str) returns ℤ

Define $even(Str) returns ℤ:
A action propagate $odd(Str) returns ℤ

Define $even(Str) returns ℤ:
A action propagate $get(Str) returns ℤ

Story:
A action require $odd("a") throws noLine(3)

Story:
A action require $even("a") throws missing
"""); }
}
