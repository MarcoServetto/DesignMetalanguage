package examples;

import org.junit.jupiter.api.Test;

public final class OverlapsTest extends testUtils.ExamplesTestBase{
  @Test void differentActions(){ ok("""
In file: a.design

010| Define $foo:
   | ^^^^^^^^^^^^

While inspecting the Define section
No "fact" shows that this "Define" and the one at "a.design" line 7 exclude each other.
They have different actions or outcomes.
Warning Overlap
""", """
Modules: os

Characters: $put, $get, $foo

Todo: os$put(Str,Str') returns done

Define $foo:
A action os$put("a","Hi") returns done

Define $foo:
A action os$put("b","Hi") returns done
"""); }
  @Test void differentErrorsForTheSameCall(){ ok("""
In file: a.design

014| Define os$add(Name) throws unknown:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "fact" shows that this "Define" and the one at "a.design" line 11 exclude each other.
They have different actions or outcomes.
Warning Overlap

In file: a.design

011| Define os$add(Name) throws tooBig:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "os$add(Name)" does when
- `os.big(Name) returns ""`
- `os.known(Name) returns "yes"`
Warning Gap
""", """
Modules: os

NonTerminals: Name

Characters: big, .big, .known, $add, tooBig, unknown

Todo: os.big(Name) returns Str

Todo: os.known(Name) returns Str

Define os$add(Name) throws tooBig:
A fact os.big(Name) returns "yes"

Define os$add(Name) throws unknown:
A fact os.known(Name) returns "no"

Define os$add(Name) returns done:
A fact os.big(Name) returns "no"
A fact os.known(Name) returns "yes"
"""); }
  @Test void numbersThatOverlap(){ ok("""
In file: a.design

011| Define os$add throws large:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "fact" shows that this "Define" and the one at "a.design" line 7 exclude each other.
They have different actions or outcomes, for example with these values:
- ℕ = 4
Warning Overlap
""", """
Modules: os

Characters: .size, $add, small, large

Todo: os.size returns ℕ

Define os$add throws small:
A fact os.size returns ℕ
A fact ℕ < 5 holds

Define os$add throws large:
A fact os.size returns ℕ
A fact ℕ > 3 holds
"""); }
  @Test void numbersThatDoNotOverlap(){ ok("""

""", """
Modules: os

Characters: .size, $add, small, large

Todo: os.size returns ℕ

Define os$add throws small:
A fact os.size returns ℕ
A fact ℕ < 5 holds

Define os$add throws large:
A fact os.size returns ℕ
A fact ℕ ≥ 5 holds
"""); }
  @Test void twoChoicesInOneCase(){ ok("""
In file: a.design

013| Define os$first returns Item:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "fact" shows that this "Define" can apply in only one way to a call.
Two ways have different actions or outcomes, for example with these values:
- Item = b, or Item = a
- Items is empty, or Items = b
- Items' = a, or Items' is empty
Warning Overlap

In file: a.design

013| Define os$first returns Item:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "os$first" does when "os.items returns []".
Warning Gap
""", """
Modules: os

NonTerminals: Item, Items

Characters: a, b, .items, $first

Grammar:
Item ::= a | b
Items ::= Item1 .. Itemn

Todo: os.items returns [Items]

Define os$first returns Item:
A fact os.items returns [Items Item Items']
"""); }
  @Test void twoChoicesExcludedByTheFormOfTheResult(){ ok("""
In file: a.design

020| Define os$first returns Item:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "fact" shows that this "Define" can apply in only one way to a call.
Two ways have different actions or outcomes.
Warning Overlap
""", """
Modules: os

NonTerminals: Item, Items

Characters: a, b, .items, $first, many

Grammar:
Item ::= a | b
Items ::= Item1 .. Itemn

Well formedness:
in Items ::= Item1 .. Itemn : not(many(Item1 .. Itemn) holds)

Signature: many(Items) holds

Notation: many(Item Item' Items) holds

Todo: os.items returns [Items]

Define os$first returns Item:
A fact os.items returns [Items Item Items']
"""); }
  @Test void aFactAndItsNegation(){ ok("""
In file: a.design

009| Define os$add(Name) throws exists:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "os$add(Name)" does when
- `not(os.has(Name,"x"))`
- "os.has(Name,Str)"
Warning Gap
""", """
Modules: os

NonTerminals: Name

Characters: .has, $add, exists

Todo: os.has(Name,Str)

Define os$add(Name) throws exists:
A fact os.has(Name,"x")

Define os$add(Name) returns done:
A fact not(os.has(Name,_Str))
"""); }
  @Test void anErrorOfTheFirstAction(){ ok("""

""", """
Modules: os

NonTerminals: Name

Characters: $read, $log, $add, failed

Todo: os$read(Name) returns Str

Todo: os$read(Name) throws failed

Todo: os$log(Str)

Define os$add(Name) returns Str:
A action os$read(Name) returns Str

Define os$add(Name) throws failed:
A action os$read(Name) throws failed
B action os$log("failed")
"""); }
  @Test void theStateChangesBetweenTwoFacts(){ ok("""
In file: a.design

013| Define os$twice returns "y":
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "fact" shows that this "Define" and the one at "a.design" line 9 exclude each other.
They have different actions or outcomes.
Warning Overlap

In file: a.design

009| Define os$twice returns "x":
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "os$twice" does when
- `os.on returns "b"`
- `os.on returns "a"`
Warning Gap
""", """
Modules: os

Characters: .on, $flip, $twice, yes, no

Todo: os.on returns Str

Todo: os$flip

Define os$twice returns "x":
A fact os.on returns "a"
B action os$flip

Define os$twice returns "y":
A action os$flip
B fact os.on returns "b"
"""); }
  @Test void callsOfDifferentForms(){ ok("""
In file: a.design

015| Define os$paint(red):
   | ^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "fact" shows that this "Define" and the one at "a.design" line 12 exclude each other.
They have different actions or outcomes, for example with these values:
- Color = red
Warning Overlap
""", """
Modules: os

NonTerminals: Color

Characters: red, blue, $paint, $put

Grammar:
Color ::= red | blue

Todo: os$put(Str) returns done

Define os$paint(Color):
A action os$put("color") returns done

Define os$paint(red):
A action os$put("red") returns done
"""); }
  @Test void theSearchCanNotDecide(){ ok("""
In file: a.design

015| Define os$add returns done:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "fact" shows that this "Define" and the one at "a.design" line 11 exclude each other.
They have different actions or outcomes.
Warning Overlap
""", """
Modules: os

NonTerminals: Name

Characters: .name, $add, free, taken, isFree

Signature: isFree(Name) holds

Todo: os.name returns Name

Define os$add throws taken:
A fact os.name returns Name
A fact not(isFree(Name) holds)

Define os$add returns done:
A fact os.name returns Name
"""); }
  @Test void theSameCallWithOtherNames(){ ok("""
In file: a.design

009| Define os$add(Name) throws exists:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "os$add(Name)" does when
- `not(os.has(Name,"x"))`
- "os.has(Name,Str)"
Warning Gap
""", """
Modules: os

NonTerminals: Name

Characters: .has, $add, exists

Todo: os.has(Name,Str)

Define os$add(Name) throws exists:
A fact os.has(Name,"x")

Define os$add(Name') returns done:
A fact not(os.has(Name',_Str))
"""); }
  @Test void twoSequences(){ ok("""
In file: a.design

032| Define os$check throws c:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "fact" shows that this "Define" and the one at "a.design" line 29 exclude each other.
They have different actions or outcomes, for example with these values:
- Items is empty
- Items' is empty
Warning Overlap

In file: a.design

019| Define os$check returns allA:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "os$check" does when
- "os.left returns []"
- "os.right returns [b]"
Warning Gap
""", """
Modules: os

NonTerminals: Item, Items

Characters: a, b, c, .left, .right, $check, same, allA

Grammar:
Item ::= a | b | c
Items ::= Item1 .. Itemn

Signature: Item same Item' holds

Notation: Item same Item holds

Todo: os.left returns [Items]

Todo: os.right returns [Items]

Define os$check returns allA:
A fact os.left returns [Item1 .. Itemn]
A fact Item1 same a holds
A ..
A fact Itemn same a holds
A fact os.right returns [Item'1 .. Item'm]
A fact Item'1 same a holds
A ..
A fact Item'm same a holds

Define os$check throws b:
A fact os.left returns [Items b Items']

Define os$check throws c:
A fact os.right returns [c Items]
"""); }
  @Test void aRenamedResultInsideOfACall(){ ok("""

""", """
Modules: os

NonTerminals: Name

Characters: .first, .big, $add, small

Todo: os.first returns Name

Todo: os.big(Name) returns Str

Define os$add(Str) returns done:
A fact os.first returns Name
A fact os.big(Name) returns Str

Define os$add(Str) throws small:
A fact os.first returns Name'
A fact os.big(Name') returns Str'
A fact Str' ≠ Str
"""); }
  @Test void aSecondActionWithAnUnknownText(){ ok("""
In file: a.design

013| Define os$undo:
   | ^^^^^^^^^^^^^^^

While inspecting the Define section
No "fact" shows that this "Define" can apply in only one way to a call.
Two ways have different actions or outcomes, for example with these values:
- Str = "b"
- Str' = "a", or Str' = ""
Warning Overlap
""", """
Modules: os

Characters: .first, .second, $first, $second, $undo

Todo: os.first returns Str

Todo: os$first ← Str

Todo: os$second ← Str

Characters: ←

Define os$undo:
A fact os.first returns Str
B action os$first ← Str
C action os$second ← Str'
"""); }
  @Test void aCallWithValues(){ ok("""
In file: a.design

020| Define os$put(path("a"),Str) returns done:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "fact" shows that this "Define" and the one at "a.design" line 14 exclude each other.
They have different actions or outcomes, for example with these values:
- Path = path("a")
- Str = ""
Warning Overlap
""", """
Modules: os

NonTerminals: Path

Characters: absent, $put, $write, $delete, path

Grammar:
Path ::= path(Str)

Todo: os$write(Path,Str) returns done

Todo: os$delete(Path) returns done

Define os$put(Path,Str) returns done:
A action propagate os$write(Path,Str) returns done

Define os$put(Path,absent) returns done:
A action propagate os$delete(Path) returns done

Define os$put(path("a"),Str) returns done:
A action os$delete(path("a")) returns done
"""); }
  @Test void aFactAboutATextThatIsAlsoInAHead(){ ok("""

""", """
Modules: os

NonTerminals: Kind

Characters: $add, .kind, small, large

Grammar:
Kind ::= small | large

Todo: os.kind(Str) returns Kind

Define os$add("a") returns done:
A fact os.kind("a") returns Kind
A fact Kind = small

Define os$add(Str) throws small:
A fact Str ≠ "a"

Define os$add(Str) throws large:
A fact Str = "a"
A fact os.kind("a") returns Kind
A fact Kind ≠ small
"""); }
  @Test void aResultInsideOfBrackets(){ ok("""

""", """
Modules: os

NonTerminals: Item, Items

Characters: a, b, .items, $put, $x, twice

Grammar:
Item ::= a | b
Items ::= Item1 .. Itemn

Signature: twice([Items]) ≝ [Items']

Todo: os.items returns [Items]

Todo: os$put([Items])

Define os$x:
A fact os.items returns [Items]
A fact twice([Items]) ≡ [Items']
B action os$put([Items'])
"""); }
  @Test void anExampleThatTheSearchDoesNotFind(){ ok("""
In file: a.design

010| Define os$x(ℕ) throws other:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "fact" shows that this "Define" and the one at "a.design" line 7 exclude each other.
They have different actions or outcomes.
Warning Overlap

In file: a.design

007| Define os$x(ℕ) throws rare:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No example of this "Define" was found.
Warning NoExample

In file: a.design

007| Define os$x(ℕ) throws rare:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "os$x(0)" does when "not(os.other(0))".
Warning Gap
""", """
Modules: os

Characters: .other, $x, rare, other

Todo: os.other(ℕ)

Define os$x(ℕ) throws rare:
A fact ℕ * ℕ ≡ 1522756

Define os$x(ℕ) throws other:
A fact os.other(ℕ)
"""); }
}
