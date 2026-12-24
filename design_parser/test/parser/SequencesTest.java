package parser;

import org.junit.jupiter.api.Test;

public final class SequencesTest extends testUtils.DesignTestBase{
  @Test void dotsGlued(){ fail("""
In file: a.design

003| Grammar:
004| es ::= e1..en
   |        ~~^^~~

While inspecting the Grammar section
This ".." is always read as the sequence notation, which must be surrounded by spaces.
The notation must be written "X1 .. Xn", or "X1 ,.., Xn" with the separator ",".
Error BadSequence
""", """
NonTerminals: e, es

Grammar:
es ::= e1..en
"""); }
  @Test void dotsThree(){ fail("""
In file: a.design

003| Grammar:
004| es ::= e1 ... en
   |           ^^~

While inspecting the Grammar section
This ".." is always read as the sequence notation, which must be surrounded by spaces.
The sequence notation has two dots, not three.
Error BadSequence
""", """
NonTerminals: e, es

Grammar:
es ::= e1 ... en
"""); }
  @Test void dotsBadStart(){ fail("""
In file: a.design

003| Grammar:
004| es ::= e2 .. en
   |           ^^

While inspecting the Grammar section
The texts before and after ".." are not the first and the last element of a sequence.
The first element contains "e2", but a sequence must start with index 0 or 1.
Error BadSequence
""", """
NonTerminals: e, es

Grammar:
es ::= e2 .. en
"""); }
  @Test void dotsNoIndex(){ fail("""
In file: a.design

003| Grammar:
004| es ::= e1 .. e
   |           ^^

While inspecting the Grammar section
The texts before and after ".." are not the first and the last element of a sequence.
The last element contains "e", which has no index.
Error BadSequence
""", """
NonTerminals: e, es

Grammar:
es ::= e1 .. e
"""); }
  @Test void dotsDifferent(){ fail("""
In file: a.design

005| Grammar:
006| es ::= [x0←e1] .. [xn←en]
   |                ^^

While inspecting the Grammar section
The texts before and after ".." are not the first and the last element of a sequence.
The indexes do not change together: from "x0" to "xn", but from "e1" to "en".
All the changing indexes must have the same start and the same upper bound.
Error BadSequence
""", """
NonTerminals: e, es, x

Characters: ←

Grammar:
es ::= [x0←e1] .. [xn←en]
"""); }
  @Test void dotsDifferentBounds(){ fail("""
In file: a.design

005| Grammar:
006| es ::= [x1←e1] .. [xn←em]
   |                ^^

While inspecting the Grammar section
The texts before and after ".." are not the first and the last element of a sequence.
The indexes do not change together: from "x1" to "xn", but from "e1" to "em".
All the changing indexes must have the same start and the same upper bound.
Error BadSequence
""", """
NonTerminals: e, es, x

Characters: ←

Grammar:
es ::= [x1←e1] .. [xn←em]
"""); }
  @Test void dotsCommaMissing(){ fail("""
In file: a.design

003| Grammar:
004| es ::= e1, .. en
   |            ^^

While inspecting the Grammar section
The texts before and after ".." are not the first and the last element of a sequence.
A separator must be attached to both sides of the dots, as in "X1 ,.., Xn".
Error BadSequence
""", """
NonTerminals: e, es, x

Grammar:
es ::= e1, .. en
"""); }
  @Test void dotsCommaSpaced(){ fail("""
In file: a.design

003| Grammar:
004| es ::= e1 , .. , en
   |             ^^

While inspecting the Grammar section
The texts before and after ".." are not the first and the last element of a sequence.
Both are ",", with no index that changes.
A separator must be attached to both sides of the dots, as in "X1 ,.., Xn".
Error BadSequence
""", """
NonTerminals: e, es, x

Grammar:
es ::= e1 , .. , en
"""); }
  @Test void premiseDots(){ fail("""
In file: a.design

007| Notation: f(e) holds where:
008| - f(e1) holds
009| - ..
   | ^^^^

While inspecting the Notation section
The lines before and after ".." are not the first and the last element of a sequence.
The first contains ")" where the last contains ",".
The first and the last element can differ only in the index of some metavariables:
that index must be 0 or 1 in the first element, and an upper bound in the last one, as in "X1 .. Xn".
Error BadSequence
""", """
Characters: f

NonTerminals: e

Signature: f(e) holds

Notation: f(e) holds where:
- f(e1) holds
- ..
- f(e2, en) holds
"""); }
  @Test void good(){ ok("""
Characters: f,←,.

NonTerminals: x,e,xs

Grammar:
xs ::= x1 .. xn

Signature: f(xs) holds

Notation: f(x1 ;..; xn) holds

Notation: f([x0←e0] ",".."," [x(n+1)←e(n+1)] x1 .. xm) holds

Notation: f(1 x1 1 x1 .. 1 xn 1 xn) holds where:
- x1 ∈ {} holds or..or xn ∈ {} holds
- x1 = e1
- ..
- xn = en
""", """
Characters: f, ←, .

NonTerminals: x, e, xs

Grammar:
xs ::= x1 .. xn

Signature: f(xs) holds

Notation: f(x1 ;..; xn) holds

Notation: f([x0←e0] ",".."," [x(n+1)←e(n+1)] x1 .. xm) holds

Notation: f(1 x1 1 x1 .. 1 xn 1 xn) holds where:
- x1 ∈ {} holds or..or xn ∈ {} holds
- x1 = e1
- ..
- xn = en
"""); }
  @Test void overlap(){ fail("""
In file: a.design

005| Signature: x1 a .. xn a .. xn a
   |                         ^^

While inspecting the Signature section
The texts before and after ".." are not the first and the last element of a sequence.
Both are "xn a", with no index that changes.
Error BadSequence
""", """
NonTerminals: x

Characters: a

Signature: x1 a .. xn a .. xn a
"""); }
  @Test void overlap2(){ fail("""
In file: a.design

005| Signature: x0 .. x1 .. xn
   |                  ~~ ^^

While inspecting the Signature section
Two sequences share a part of this text.
The last element of the first sequence overlaps with the first element of the second one.
Error BadSequence
""", """
NonTerminals: x

Characters: a

Signature: x0 .. x1 .. xn
"""); }
  @Test void onlyDots(){ fail("""
In file: a.design

003| Signature: x1 ..
   |               ^^

While inspecting the Signature section
The texts before and after ".." are not the first and the last element of a sequence.
The first and the last element can differ only in the index of some metavariables:
that index must be 0 or 1 in the first element, and an upper bound in the last one, as in "X1 .. Xn".
Error BadSequence
""", """
NonTerminals: x

Signature: x1 ..
"""); }
  @Test void nothingChanges(){ fail("""
In file: a.design

003| Signature: x1 .. x1
   |               ^^

While inspecting the Signature section
The texts before and after ".." are not the first and the last element of a sequence.
Both are "x1", with no index that changes.
Error BadSequence
""", """
NonTerminals: x

Signature: x1 .. x1
"""); }
  @Test void linesNested(){ fail("""
In file: a.design

007| Notation: f(x) holds where:
008| - f(x1 .. xn) holds
009| - ..
   | ^^^^

While inspecting the Notation section
The lines before and after ".." are not the first and the last element of a sequence.
Both are "f(x1 .. xn) holds", with no index that changes.
Error BadSequence
""", """
Characters: f

NonTerminals: x

Signature: f(x) holds

Notation: f(x) holds where:
- f(x1 .. xn) holds
- ..
- f(x1 .. xn) holds
"""); }
  @Test void linesFirst(){ fail("""
In file: a.design

007| Notation: f(x) holds where:
008| - ..
   | ^^^^

While inspecting the Notation section
No line of the section comes before this "..".
A line ".." stands for the lines between the first element of a sequence, just above, and the last one, just below.
Error BadSequence
""", """
Characters: f

NonTerminals: x

Signature: f(x) holds

Notation: f(x) holds where:
- ..
- f(x) holds
"""); }
  @Test void storyLines(){ fail("""
In file: a.design

005| Story:
   | ... 5 lines ...
011| C ..
   | ^^^^

While inspecting the Story section
This ".." is in stage "C", but the lines before and after are in stages "C" and "D".
A line ".." stands for the lines between the first element of a sequence, just above, and the last one, just below.
Error BadSequence
""", """
Characters: f

Todo: f(ℕ)

Story:
A fact f(ℕ1)
A ..
A fact f(ℕn)
B action f(1)
C after f(ℕ1)
C ..
D after f(ℕn)
"""); }
  @Test void aRepeatedLineCanContainASequenceThatDoesNotChange(){ ok("""
Characters: get,all

NonTerminals: Row,Col

Signature: get(Row,[Col1 .. Coln]) ≝ Row'

Signature: all([Row1 .. Rown],[Col1 .. Colm]) ≝ [Row'1 .. Row'n]

Notation: all([Row1 .. Rown],[Col1 .. Colm]) ≝ [Row'1 .. Row'n] where:
- get(Row1,[Col1 .. Colm]) ≡ Row'1
- ..
- get(Rown,[Col1 .. Colm]) ≡ Row'n
""", """
Characters: get, all

NonTerminals: Row, Col

Signature: get(Row,[Col1 .. Coln]) ≝ Row'

Signature: all([Row1 .. Rown],[Col1 .. Colm]) ≝ [Row'1 .. Row'n]

Notation: all([Row1 .. Rown],[Col1 .. Colm]) ≝ [Row'1 .. Row'n] where:
- get(Row1,[Col1 .. Colm]) ≡ Row'1
- ..
- get(Rown,[Col1 .. Colm]) ≡ Row'n
"""); }
  @Test void aSequenceInsideARepeatedLineChanges(){ fail("""
In file: a.design

009| Notation: get holds where:
   | ... 2 lines ...
012| - get(Rown,[Coln .. Colm]) holds
   |                  ^^

While inspecting the Notation section
The texts before and after ".." are not the first and the last element of a sequence.
The first element contains "Coln", but a sequence must start with index 0 or 1.
Error BadSequence
""", """
Characters: get

NonTerminals: Row, Col

Signature: get(Row,[Col1 .. Coln]) holds

Signature: get holds

Notation: get holds where:
- get(Row1,[Col1 .. Colm]) holds
- ..
- get(Rown,[Coln .. Colm]) holds
"""); }
  @Test void indexesThatMeanNothing(){ fail("""
In file: a.design

011| Notation: f([a1 .. an],ak) holds
   |                        ^^

While inspecting the Notation section
"ak" is the metavariable "a" with index "k", but no sequence ends at "k" and "k" is used only in indexes.
So "ak" is any "a", and must be written with no index.
Error PointlessIndex
The same error occurs also in "a.design" line 17.

In file: a.design

025| Story:
026| A fact f([a1 .. an],am) holds
   |                     ^^

While inspecting the Story section
"am" is the metavariable "a" with index "m", but no sequence ends at "m" and "m" is used only in indexes.
So "am" is any "a", and must be written with no index.
Error PointlessIndex

In file: a.design

031| Todo: xs in $x
   |          ^^

While inspecting the Todo section
"in" is the metavariable "i" with index "n", but no sequence ends at "n" and "n" is used only in indexes.
So "in" is any "i", and must be written with no index.
Error PointlessIndex

In file: a.design

033| Story:
034| A action $none
035| B after [a1 .. an] in $x
   |                    ^^

While inspecting the Story section
"in" is the metavariable "i" with index "n", but here no other "i" has a different index.
So "in" is any "i", and must be written with no index.
Error PointlessIndex
""", """
Characters: f, g, h

NonTerminals: a, xs

Grammar:
a ::= 1 | (a)
xs ::= [a1 .. an]

Signature: f(xs,a) holds

Notation: f([a1 .. an],ak) holds

Notation: f([a1 .. an],an) holds

Signature: g(a) holds

Notation: g(ak) holds

Notation: g(a7) holds

Signature: h(xs,ℕ) ≝ a

Notation: h([a1 .. an],k) ≝ ak

Story:
A fact f([a1 .. an],am) holds
B require g(an) holds

Characters: $x

Todo: xs in $x

Story:
A action $none
B after [a1 .. an] in $x
"""); }
  @Test void indexesThatMeanSomething(){ fail("""
In file: a.design

015| Notation: g([a1 .. an]) holds where:
   | ... 3 lines ...
019| - ..
   | ^^^^

While inspecting the Notation section
The lines before and after ".." are not the first and the last element of a sequence.
The first contains "1" where the last contains "m".
The first and the last element can differ only in the index of some metavariables:
that index must be 0 or 1 in the first element, and an upper bound in the last one, as in "X1 .. Xn".
Error BadSequence
""", """
Characters: f, g

NonTerminals: a

Grammar:
a ::= 1 | (a)

Signature: f([a1 .. an],ℕ) ≝ a

Notation: f([a1 .. an],k) ≝ ak where:
- k < n + 1 holds

Signature: g([a1 .. an]) holds

Notation: g([a1 .. an]) holds where:
- a(n-1) = a1
- a'(n-1) = a'(n-1)
- f([a1 .. an],1) ≡ a1
- ..
- f([a1 .. an],m) ≡ am
"""); }
}
