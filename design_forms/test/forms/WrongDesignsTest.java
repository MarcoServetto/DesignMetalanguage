package forms;

import org.junit.jupiter.api.Test;

///Correct designs with one subtle mistake.
public final class WrongDesignsTest extends testUtils.FormsTestBase{
  @Test void computedArgumentInTheWrongPlace(){ failChanged("bank", "bank.design", """
In file: bank.design

056| Define bank$deposit(Account,ℕ) returns done:
057| A action propagate[closed] bank.balance(Account) returns ℕ'
058| B action propagate bank$replace(Account,ℕ' + ℕ) returns done
   |                    ~~~~~~~~~~~~~~~~~~~~~~~~~~~^~~~~~~~~~~~~~

While inspecting the Define section
This text does not have the form of any "Todo" or "Define".
The closest is the "Todo" "bank$replace(Account,ℕ,ℕ') returns done" at "bank.design" line 40.
After "bank$replace(Account,ℕ' + ℕ" that form needs ",", but there is ")".
Error NoForm
""", """
B action propagate bank$replace(Account,ℕ',ℕ' + ℕ) returns done""", """
B action propagate bank$replace(Account,ℕ' + ℕ) returns done"""); }
  @Test void emptyListWithoutBrackets(){ failChanged("bank", "bank.design", """
In file: bank.design

022| Notation: total() ≝ 0
   |           ^^^^^^^^^^^

While inspecting the Notation section
This text does not have the form of its "Signature" "total([Events]) ≝ ℤ" at "bank.design" line 20.
It has the form of the "Signature" "Symbol ≝ Symbol'" of the common preface.
A "Notation:" defines the last "Signature:" before it.
Error NoForm
""", """
Notation: total([]) ≝ 0""", """
Notation: total() ≝ 0"""); }
  @Test void listWithoutBrackets(){ failChanged("bank", "bank.design", """
In file: bank.design

034| Story:
   | ... 2 lines ...
037| B require total(Events) ≡ ℕ
   |           ^^^^^^^^^^^^^^^^^

While inspecting the Story section
This equality never holds.
No text can be both "total(Events)" and "ℕ", and no "Signature:" containing "≝" defines one of them.
The closest is the "Signature" "total([Events]) ≝ ℤ" at "bank.design" line 20.
After "total(" that form needs "[", but there is "Events".
Error NeverEqual
""", """
B require total([Events]) ≡ ℕ""", """
B require total(Events) ≡ ℕ"""); }
  @Test void otherSignature(){ failChanged("bank", "bank.design", """
In file: bank.design

022| Notation: ℤ1 + 1 * ℤ2 ≝ ℤ2 + ℤ1 * ℤ2
   |           ^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
This text does not have the form of its "Signature" "total([Events]) ≝ ℤ" at "bank.design" line 20.
It has the form of the "Signature" "ℤ1 + ℤ2 ≝ ℤ3" of the common preface.
A "Notation:" defines the last "Signature:" before it.
Error NoForm
""", """
Notation: total([]) ≝ 0""", """
Notation: ℤ1 + 1 * ℤ2 ≝ ℤ2 + ℤ1 * ℤ2"""); }
  @Test void factWithoutHolds(){ failChanged("bank", "bank.design", """
In file: bank.design

065| Define bank$withdraw(Account,ℕ) throws insufficient(ℕ'):
066| A action bank.balance(Account) returns ℕ'
067| B fact ℕ' < ℕ
   |        ~~~~~~^

While inspecting the Define section
This text does not have the form of any "Signature", "Todo", "Terminology" or "Define".
The closest is the "Signature" "ℤ < ℤ' holds" of the common preface.
After "ℕ' < ℕ" that form needs "holds", but the text ends.
Error NoForm
""", """
B fact ℕ' < ℕ holds""", """
B fact ℕ' < ℕ"""); }
  @Test void functionAsAction(){ failChanged("bank", "bank.design", """
In file: bank.design

065| Define bank$withdraw(Account,ℕ) throws insufficient(ℕ'):
066| A action total([Events]) ≝ ℕ'
   |          ^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
This text does not have the form of any "Todo" or "Define".
It has the form of the "Signature" "total([Events]) ≝ ℤ" at "bank.design" line 20.
The text of an "action" must have the form of a "Todo" or of the head of a "Define".
Error NoForm
""", """
Define bank$withdraw(Account,ℕ) throws insufficient(ℕ'):
A action bank.balance(Account) returns ℕ'""", """
Define bank$withdraw(Account,ℕ) throws insufficient(ℕ'):
A action total([Events]) ≝ ℕ'"""); }
  @Test void swappedJudgment(){ failChanged("lambda", "lambda.design", """
In file: lambda.design

024| Notation: x ∈ fv(λ x1 .. xn.e.) holds where:
025| - x ∉ {x1 ,.., xn} holds
026| - fv(e) ∈ x holds
   |   ^^^^^~~~~~~~~~~

While inspecting the Notation section
This text does not have the form of any "Signature".
The closest is the "Signature" "x ∈ fv(e) holds" at "lambda.design" line 20.
At the start that form needs a text of form "x", but there is "fv(e)".
The alternatives of "x" are:
- a
- b
- c
Error NoForm
""", """
- x ∈ fv(e) holds""", """
- fv(e) ∈ x holds"""); }
}
