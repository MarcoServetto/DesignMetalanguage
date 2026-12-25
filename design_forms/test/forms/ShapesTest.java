package forms;

import org.junit.jupiter.api.Test;

public final class ShapesTest extends testUtils.FormsTestBase{
  @Test void notationAfterTheWrongSignature(){ fail("""
In file: a.design

007| Notation: f(1) holds
   |           ^^^^^^^^^^

While inspecting the Notation section
This text does not have the form of its "Signature" "g(ℤ) holds" at "a.design" line 5.
It has the form of the "Signature" "f(ℤ) holds" at "a.design" line 3.
A "Notation:" defines the last "Signature:" before it.
Error NoForm
""", """
Characters: f,g

Signature: f(ℤ) holds

Signature: g(ℤ) holds

Notation: f(1) holds
"""); }
  @Test void missingArgument(){ fail("""
In file: a.design

005| Notation: f(1) holds
   |           ~~~^~~~~~~

While inspecting the Notation section
This text does not have the form of its "Signature" "f(ℤ,ℤ') holds" at "a.design" line 3.
After "f(1" that form needs ",", but there is ")".
Error NoForm
""", """
Characters: f

Signature: f(ℤ,ℤ') holds

Notation: f(1) holds
"""); }
  @Test void extraArgument(){ fail("""
In file: a.design

005| Notation: f(1,2) holds
   |           ~~~^~~~~~~~~

While inspecting the Notation section
This text does not have the form of its "Signature" "f(ℤ) holds" at "a.design" line 3.
After "f(1" that form needs ")", but there is ",".
Error NoForm
""", """
Characters: f

Signature: f(ℤ) holds

Notation: f(1,2) holds
"""); }
  @Test void wrongKindOfArgument(){ fail("""
In file: a.design

005| Notation: f("1") holds
   |           ~~^^^~~~~~~~

While inspecting the Notation section
This text does not have the form of its "Signature" "f(ℤ) holds" at "a.design" line 3.
After "f(" that form needs a text of form "ℤ", but there is `"1"`.
Error NoForm
""", """
Characters: f

Signature: f(ℤ) holds

Notation: f("1") holds
"""); }
  @Test void naturalAndInteger(){ fail("""
In file: a.design

007| Notation: f(-1) holds
   |           ~~^^~~~~~~~

While inspecting the Notation section
This text does not have the form of its "Signature" "f(ℕ) holds" at "a.design" line 3.
After "f(" that form needs a text of form "ℕ", but there is "-1".
Error NoForm
""", """
Characters: f,g

Signature: f(ℕ) holds

Notation: f(ℤ) holds

Notation: f(-1) holds

Signature: g(ℤ) holds

Notation: g(ℕ) holds
"""); }
  @Test void argumentOfAnUndefinedNonterminal(){ fail("""
In file: a.design

007| Notation: f("a") holds
   |           ~~^^^~~~~~~~

While inspecting the Notation section
This text does not have the form of its "Signature" "f(Path) holds" at "a.design" line 5.
After "f(" that form needs a text of form "Path", but there is `"a"`.
No "Grammar:" line defines "Path", so only its metavariables have that form.
Error NoForm
""", """
NonTerminals: Path

Characters: f

Signature: f(Path) holds

Notation: f("a") holds
"""); }
  @Test void excludedCharacter(){ fail("""
In file: a.design

012| Notation: f(f) holds
   |           ~~^~~~~~~~

While inspecting the Notation section
This text does not have the form of its "Signature" "f(Name) holds" at "a.design" line 8.
After "f(" that form needs a text of form "Name", but there is "f".
The alternatives of "Name" are:
- a
- b
Error NoForm
""", """
NonTerminals: Name

Characters: f

Grammar:
a,b in Name

Signature: f(Name) holds

Notation: f(a) holds

Notation: f(f) holds
"""); }
  @Test void wellFormednessOfOneCharacter(){ fail("""
In file: a.design

016| Notation: f("q") holds
   |           ~~^^^~~~~~~~

While inspecting the Notation section
This text does not have the form of its "Signature" "f(Plain) holds" at "a.design" line 12.
After "f(" that form needs a text of form "Plain", but there is `"q"`.
The alternatives of "Plain" are:
- UnicodeC, except "q"
Error NoForm
""", """
NonTerminals: Quote,Plain

Characters: f

Grammar:
Quote ::= "q"
Plain ::= UnicodeC

Well formedness:
in Plain ::= UnicodeC : UnicodeC ≠ "q"

Signature: f(Plain) holds

Notation: f("a") holds

Notation: f("q") holds
"""); }
  @Test void textLongerThanTheSignature(){ fail("""
In file: a.design

005| Notation: f(1) holds holds
   |           ~~~~~~~~~~~^^^^^

While inspecting the Notation section
This text does not have the form of its "Signature" "f(ℤ) holds" at "a.design" line 3.
After "f(1) holds" the text should end, but there is "holds".
Error NoForm
""", """
Characters: f

Signature: f(ℤ) holds

Notation: f(1) holds holds
"""); }
  @Test void textShorterThanTheSignature(){ fail("""
In file: a.design

005| Notation: f(1)
   |           ~~~~^

While inspecting the Notation section
This text does not have the form of its "Signature" "f(ℤ) holds" at "a.design" line 3.
After "f(1)" that form needs "holds", but the text ends.
Error NoForm
""", """
Characters: f

Signature: f(ℤ) holds

Notation: f(1)
"""); }
  @Test void listWithTheWrongSeparator(){ fail("""
In file: a.design

010| Notation: f([1 2]) holds
   |           ~~^^^^^~~~~~~~

While inspecting the Notation section
This text does not have the form of its "Signature" "f(L) holds" at "a.design" line 8.
After "f(" that form needs a text of form "L", but there is "[1 2]".
The alternatives of "L" are:
- [ℤ1 ,.., ℤn]
Error NoForm
""", """
NonTerminals: L

Characters: f

Grammar:
L ::= [ℤ1 ,.., ℤn]

Signature: f(L) holds

Notation: f([1 2]) holds
"""); }
  @Test void listWithAWrongElement(){ fail("""
In file: a.design

010| Notation: f([1,"a",2]) holds
   |           ~~^^^^^^^^^~~~~~~~

While inspecting the Notation section
This text does not have the form of its "Signature" "f(L) holds" at "a.design" line 8.
After "f(" that form needs a text of form "L", but there is `[1,"a",2]`.
The alternatives of "L" are:
- [ℤ1 ,.., ℤn]
Error NoForm
""", """
NonTerminals: L

Characters: f

Grammar:
L ::= [ℤ1 ,.., ℤn]

Signature: f(L) holds

Notation: f([1,"a",2]) holds
"""); }
  @Test void partOfASequence(){ fail("""
In file: a.design

016| Notation: f([xs ℤ]) holds
   |           ~~^^^^^^~~~~~~~

While inspecting the Notation section
This text does not have the form of its "Signature" "f(e) holds" at "a.design" line 10.
After "f(" that form needs a text of form "e", but there is "[xs ℤ]".
The alternatives of "e" are:
- [x1 .. xn]
Error NoForm
""", """
NonTerminals: x,xs,e

Characters: f

Grammar:
a,b,c in x
xs ::= x1 .. xn
e ::= [x1 .. xn]

Signature: f(e) holds

Notation: f([xs x xs']) holds

Notation: f([a xs]) holds

Notation: f([xs ℤ]) holds
"""); }
  @Test void premiseWithNoSignature(){ fail("""
In file: a.design

005| Notation: f(ℤ) holds where:
006| - g(ℤ) ≡ 1
   |   ^^^^^^^^

While inspecting the Notation section
This equality never holds.
No text can be both "g(ℤ)" and "1", and no "Signature:" containing "≝" can make them equal.
Error NeverEqual

In file: a.design

005| Notation: f(ℤ) holds where:
006| - g(ℤ) ≡ 1
007| - not(g(ℤ) holds)
   |       ^^^^^^^^^^

While inspecting the Notation section
This text does not have the form of any "Signature".
Error NoForm

In file: a.design

005| Notation: f(ℤ) holds where:
   | ... 2 lines ...
008| - f(ℤ) holds or f(ℤ,ℤ) holds
   |                 ~~~^~~~~~~~~

While inspecting the Notation section
This text does not have the form of any "Signature".
The closest is the "Signature" "f(ℤ) holds" at "a.design" line 3.
After "f(ℤ" that form needs ")", but there is ",".
Error NoForm
""", """
Characters: f,g

Signature: f(ℤ) holds

Notation: f(ℤ) holds where:
- g(ℤ) ≡ 1
- not(g(ℤ) holds)
- f(ℤ) holds or f(ℤ,ℤ) holds
"""); }
  @Test void premiseWithAForgottenHolds(){ fail("""
In file: a.design

005| Notation: f(ℤ) holds where:
006| - ℤ < 5
   |   ~~~~~^

While inspecting the Notation section
This text does not have the form of any "Signature".
The closest is the "Signature" "ℤ < ℤ' holds" of the common preface.
After "ℤ < 5" that form needs "holds", but the text ends.
Error NoForm
""", """
Characters: f

Signature: f(ℤ) holds

Notation: f(ℤ) holds where:
- ℤ < 5
"""); }
  @Test void wellFormednessCondition(){ fail("""
In file: a.design

008| Well formedness:
009| in e ::= f(ℤ) : ℤ > 0
   |                 ~~~~~^

While inspecting the Well formedness section
This text does not have the form of any "Signature".
The closest is the "Signature" "ℤ > ℤ' holds" of the common preface.
After "ℤ > 0" that form needs "holds", but the text ends.
Error NoForm
""", """
NonTerminals: e

Characters: f

Grammar:
e ::= f(ℤ)

Well formedness:
in e ::= f(ℤ) : ℤ > 0
"""); }
  @Test void textOverSequencesOfLines(){ ok("""
NonTerminals: T,v

Characters: ⊢,:,ok

Grammar:
v ::= ℤ
T ::= Str

Signature: ⊢ v : T holds

Signature: ok [v1 .. vn] holds

Notation: ok [v1 .. vn] holds where:
- ⊢ v1 : T1 holds
- ..
- ⊢ vn : Tn holds
"""); }
  @Test void wrongFirstLineOfASequence(){ fail("""
In file: a.design

013| Notation: ok [v1 .. vn] holds where:
014| - ⊢ T1 : v1 holds
   |   ~~^^~~~~~~~~~~~

While inspecting the Notation section
This text does not have the form of any "Signature".
The closest is the "Signature" "⊢ v : T holds" at "a.design" line 9.
After "⊢" that form needs a text of form "v", but there is "T1".
The alternatives of "v" are:
- ℤ
Error NoForm

In file: a.design

013| Notation: ok [v1 .. vn] holds where:
   | ... 2 lines ...
016| - ⊢ Tn : vn holds
   |   ~~^^~~~~~~~~~~~

While inspecting the Notation section
This text does not have the form of any "Signature".
The closest is the "Signature" "⊢ v : T holds" at "a.design" line 9.
After "⊢" that form needs a text of form "v", but there is "Tn".
The alternatives of "v" are:
- ℤ
Error NoForm
""", """
NonTerminals: T,v

Characters: ⊢,:,ok

Grammar:
v ::= ℤ
T ::= Str

Signature: ⊢ v : T holds

Signature: ok [v1 .. vn] holds

Notation: ok [v1 .. vn] holds where:
- ⊢ T1 : v1 holds
- ..
- ⊢ Tn : vn holds
"""); }
}
