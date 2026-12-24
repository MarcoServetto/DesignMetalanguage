package parser;

import org.junit.jupiter.api.Test;

public final class SequencesTest extends testUtils.DesignTestBase{
  @Test void dotsGlued(){ fail("""
In file: a.design

003| Grammar:
004| es ::= e1..en
   |        ~~^^~~

While inspecting the Grammar section
The sequence notation ".." is not separated by spaces.
A space is before and after it, or around the same separator on both sides, as in ",..,".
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
The sequence notation ".." is not separated by spaces.
A space is before and after it, or around the same separator on both sides, as in ",..,".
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
The first element contains "e2", but a sequence starts with index 0 or 1.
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
All the changing indexes have the same start and the same upper bound.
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
All the changing indexes have the same start and the same upper bound.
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
A separator is attached to both sides of the dots, with no spaces, as in ",..,".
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
A separator is attached to both sides of the dots, with no spaces, as in ",..,".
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
The two elements are identical, except for the index of some metavariables:
the index is 0 or 1 in the first element, and an upper bound in the last one, as in "X1 .. Xn".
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
Characters: f, ←, .

NonTerminals: x, e, xs

Grammar:
xs ::= x1 .. xn

Signature: f(xs) holds

Notation: f(x1 ;..; xn) holds

Notation: f([x0 ← e0] ",".."," [x(n+1) ← e(n+1)] x1 .. xm) holds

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
The two elements are identical, except for the index of some metavariables:
the index is 0 or 1 in the first element, and an upper bound in the last one, as in "X1 .. Xn".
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
The line before this ".." contains another sequence.
A repeated line contains no sequence.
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
A line made only of ".." repeats a line.
The line before is the first element and the line after is the last one; in a Story the three have the same letter,
and the first and the last have the same keyword.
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
A line made only of ".." repeats a line.
The line before is the first element and the line after is the last one; in a Story the three have the same letter,
and the first and the last have the same keyword.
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
}
