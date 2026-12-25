package examples;

import org.junit.jupiter.api.Test;

public final class OverlapsTest extends testUtils.ExamplesTestBase{
  @Test void differentActions(){ ok("""
In file: a.design

010| Define $foo:
   | ^^^^^^^^^^^^

While inspecting the Define section
This "Define" and the one at "a.design" line 7 can both apply, with different actions or outcomes, to "$foo".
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

011| Define os$add(Name) throws tooBig:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "os$add(Name)" does when
- `os.big(Name) returns "a"`
- `os.known(Name) returns "yes"`
Warning Gap

In file: a.design

014| Define os$add(Name) throws unknown:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
This "Define" and the one at "a.design" line 11 can both apply, with different actions or outcomes, to "os$add(Name)" when
- `os.big(Name) returns "yes"`
- `os.known(Name) returns "no"`
Warning Overlap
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
This "Define" and the one at "a.design" line 7 can both apply, with different actions or outcomes, to "os$add" when "os.size returns 4".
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
No "Define" says what "os$first" does when "os.items returns []".
Warning Gap

In file: a.design

013| Define os$first returns Item:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
This "Define" can apply in two ways, with different actions or outcomes, to "os$first" when "os.items returns [b a]".
If the state never allows two ways, write a Story with the "fact" twice, that requires the same values.
Warning Overlap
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
No "Define" says what "os$first" does when "os.items returns []".
Warning Gap
""", """
Modules: os

NonTerminals: Item, Items

Characters: a, b, .items, $first, many

Grammar:
Item ::= a | b
Items ::= Item1 .. Itemn

Well formedness:
in Items ::= Item1 .. Itemn : not(many(Item1 .. Itemn) holds)

Signature: many(Item1 .. Itemn) holds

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

009| Define os$twice returns "x":
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "os$twice" does when `os.on returns ""`.
Warning Gap

In file: a.design

013| Define os$twice returns "y":
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
This "Define" and the one at "a.design" line 9 can both apply, with different actions or outcomes, to "os$twice" when
- `os.on returns "a"`
- `os.on returns "b"`
Warning Overlap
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
This "Define" and the one at "a.design" line 12 can both apply, with different actions or outcomes, to "os$paint(red)".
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
This "Define" and the one at "a.design" line 11 can both apply, with different actions or outcomes, to "os$add" when
- "os.name returns Name"
- "not(isFree(Name) holds)"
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

019| Define os$check returns allA:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "os$check" does when
- "os.left returns [c]"
- "os.right returns []"
Warning Gap

In file: a.design

032| Define os$check throws c:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
This "Define" and the one at "a.design" line 29 can both apply, with different actions or outcomes, to "os$check" when
- "os.left returns [b]"
- "os.right returns [c]"
Warning Overlap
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
This "Define" can apply in two ways, with different actions or outcomes, to "os$undo".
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
This "Define" and the one at "a.design" line 14 can both apply, with different actions or outcomes, to `os$put(path("a"),"a")`.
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
  @Test void anOverlapThatTheSearchDoesNotFind(){ ok("""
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
No "Define" says what "os$x(1522756)" does when "not(os.other(1522756))".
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
  @Test void aTerminologyExcludesAnotherOne(){ ok("""
In file: a.design

025| Define os$pause(Path) returns done:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "os$pause(Path3)" does when "os.names returns {(Path3,off)}".
Warning Gap
""", """
Modules: os

NonTerminals: Path, Status

Characters: .status, .names, isKnown, hasStatus, $pause, $stop, noJob, on, off

Grammar:
Status ::= on | off

Todo: os.status(Path) returns Status

Todo: os.status(Path) throws noJob

Todo: os$stop(Path) returns done

Todo: os.names returns Set

Terminology Path hasStatus Status:
A fact os.names returns Set
A fact (Path,Status) ∈ Set holds

Terminology Path isKnown:
A fact Path hasStatus _Status

Define os$pause(Path) returns done:
A fact Path hasStatus on
B action os$stop(Path) returns done

Define os$pause(Path) throws noJob:
A fact not(Path isKnown)
"""); }
  @Test void aStoryExcludesTwoValues(){ ok("""
1 Story is not checked here: examples.Runs checks the Stories with actions.

In file: a.design

025| Define os$pause(Path) returns Status:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "os$pause(Path3)" does when "os.names returns {}".
Warning Gap
""", """
Modules: os

NonTerminals: Path, Status

Characters: .status, .names, isKnown, hasStatus, $pause, $stop, noJob, on, off

Grammar:
Status ::= on | off

Todo: os.status(Path) returns Status

Todo: os.status(Path) throws noJob

Todo: os$stop(Path) returns done

Todo: os.names returns Set

Terminology Path hasStatus Status:
A fact os.names returns Set
A fact (Path,Status) ∈ Set holds

Terminology Path isKnown:
A fact Path hasStatus _Status

Define os$pause(Path) returns Status:
A fact Path hasStatus Status
B action os$stop(Path) returns done

Story: //a path has one status
A fact Path hasStatus Status
A fact Path hasStatus Status'
B require Status = Status'
"""); }
  @Test void noStoryExcludesTwoValues(){ ok("""
In file: a.design

025| Define os$pause(Path) returns Status:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "os$pause(Path1)" does when "os.names returns {}".
Warning Gap

In file: a.design

025| Define os$pause(Path) returns Status:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
This "Define" can apply in two ways, with different actions or outcomes, to "os$pause(Path4)" when "os.names returns {(Path4,on),(Path4,off)}".
If the state never allows two ways, write a Story with the "fact" twice, that requires the same values.
Warning Overlap
""", """
Modules: os

NonTerminals: Path, Status

Characters: .status, .names, isKnown, hasStatus, $pause, $stop, noJob, on, off

Grammar:
Status ::= on | off

Todo: os.status(Path) returns Status

Todo: os.status(Path) throws noJob

Todo: os$stop(Path) returns done

Todo: os.names returns Set

Terminology Path hasStatus Status:
A fact os.names returns Set
A fact (Path,Status) ∈ Set holds

Terminology Path isKnown:
A fact Path hasStatus _Status

Define os$pause(Path) returns Status:
A fact Path hasStatus Status
B action os$stop(Path) returns done
"""); }
  @Test void theOutcomesOfATodoAreInTheGrammar(){ ok("""

""", """
Modules: os

NonTerminals: Path, Byte, Bytes, Content

Characters: $read, $send, $sent, noFile, hasBytes

Grammar:
Bytes ::= Byte1 .. Byten
Content ::= returns [Bytes] | throws noFile

Todo: os$read(Path) Content

Todo: os$send([Bytes]) returns done

Terminology Path hasBytes [Bytes]:
A fact os$read(Path) returns [Bytes]

Terminology Path hasBytes []:
A fact os$read(Path) throws noFile

Define os$sent(Path) returns done:
A fact Path hasBytes [Bytes]
B action os$send([Bytes]) returns done
"""); }
  @Test void twoErrorsAndASequence(){ ok("""
1 Story is not checked here: examples.Runs checks the Stories with actions.

In file: a.design

023| Define app$load throws Error:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
This "Define" can apply in two ways, with different actions or outcomes, to "app$load" when
- `app.names returns {"b",""}`
- `disk$read("b") throws Error`
- `disk$read("") throws Error'`
If the state never allows two ways, write a Story with the "fact" twice, that requires the same values.
Warning Overlap
""", """
Modules: app, disk

Characters: $load, .names, $read

NonTerminals: Names, Error

Grammar:
Names ::= {Str1 ,.., Strn}
Error ::= Str

Todo: app.names returns Names

Todo: disk$read(Str) returns Str'

Todo: disk$read(Str) throws Error

Define app$load returns done:
A fact app.names returns {Str1 ,.., Strn}
A fact disk$read(Str1) returns _Str
A ..
A fact disk$read(Strn) returns _Str

Define app$load throws Error:
A fact app.names returns Names
A fact Str ∈ Names holds
A fact disk$read(Str) throws Error

Story:
A fact app.names returns {}
B action require app$load returns done
"""); }
  @Test void aMessageWithTwoTargets(){ ok("""
1 Story is not checked here: examples.Runs checks the Stories with actions.

In file: a.design

044| Define app$delegate(Msg) returns Msg':
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what `app$delegate(compile(name("")))` does when "app.names returns {}".
Warning Gap

In file: a.design

044| Define app$delegate(Msg) returns Msg':
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
This "Define" can apply in two ways, with different actions or outcomes, to `app$delegate(mount(name("a"),name("b")))` when `app.names returns {("b",3),("a",3)}`.
If the state never allows two ways, write a Story with the "fact" twice, that requires the same values.
Warning Overlap
""", """
Modules: app

Characters: ←, $delegate, name, full, twice, mount, compile, .names

NonTerminals: Target, Msg, Names

Grammar:
Target ::= name(Str) | full(Str,ℕ)
Msg ::= mount(Target,Target') | compile(Target)
Names ::= {(Str1,ℕ1) ,.., (Strn,ℕn)}

Signature: twice(Set) holds

Notation: twice(Set) holds where:
- (Str,ℕ) ∈ Set holds
- (Str,ℕ') ∈ Set holds
- ℕ ≠ ℕ'

Well formedness:
in Names ::= {(Str1,ℕ1) ,.., (Strn,ℕn)} : not(twice({(Str1,ℕ1) ,.., (Strn,ℕn)}) holds)

Todo: app.names returns Names

Signature: Target ∈ Msg holds

Notation: Target ∈ mount(Target,Target') holds

Notation: Target' ∈ mount(Target,Target') holds

Notation: Target ∈ compile(Target) holds

Signature: Msg[Target←Target'] ≝ Msg'

Notation: mount(Target,Target')[Target←Target''] ≝ mount(Target'',Target') where:
- Target ≠ Target'

Notation: mount(Target',Target)[Target←Target''] ≝ mount(Target',Target'') where:
- Target ≠ Target'

Notation: mount(Target,Target)[Target←Target'] ≝ mount(Target',Target')

Notation: compile(Target)[Target←Target'] ≝ compile(Target')

Define app$delegate(Msg) returns Msg':
A fact name(Str) ∈ Msg holds
A fact app.names returns Names
A fact (Str,ℕ) ∈ Names holds
A fact Msg[name(Str)←full(Str,ℕ)] ≡ Msg'

Story:
A fact app.names returns {("a",1)}
B action require app$delegate(compile(name("a"))) returns compile(full("a",1))
"""); }
  @Test void aLiteralIsExcluded(){ ok("""

""", """
Modules: app

NonTerminals: Name

Characters: $info, .base, .file

Todo: app.base returns Str

Todo: app.file(Name,Str) returns Str'

Define app$info(Name,"base") returns Str:
A fact app.base returns Str

Define app$info(Name,Str) returns Str':
A fact Str ≠ "base"
A fact app.file(Name,Str) returns Str'
"""); }
  @Test void aCallWithAnyArgument(){ ok("""
In file: a.design

007| Define os$x returns 1:
   | ^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Define section
No "Define" says what "os$x" does when
- `os.big("a") returns "a"`
- `os.big(Str) returns "x"`
Warning Gap
""", """
Modules: os

Characters: .big, $x

Todo: os.big(Str) returns Str'

Define os$x returns 1:
A fact os.big("a") returns "x"

Define os$x returns 2:
A fact not(os.big(_Str) returns "x")
"""); }
  @Test void twoOrdersOfTheSameFacts(){ ok("""

""", """
Modules: os

NonTerminals: Name

Characters: .has, $x, some

Grammar:
a in Name

Todo: os.has(Name)

Terminology os some:
A fact os.has(Name)
A fact Name ≠ a

Define os$x returns 1:
A fact Name ≠ a
A fact os.has(Name)

Define os$x returns 2:
A fact not(os some)
"""); }
  @Test void aSequenceInsideOfATerminology(){ ok("""

""", """
Modules: os

NonTerminals: Name

Characters: .has, $x, all

Grammar:
a in Name

Todo: os.has(Name)

Terminology os all [Name1 .. Namen]:
A fact os.has(Name1)
A ..
A fact os.has(Namen)

Define os$x returns 1:
A fact os all [a]

Define os$x returns 2:
A fact not(os.has(a))
"""); }
  @Test void anAfterLineGivesTheResult(){ ok("""

""", """
Modules: os

Characters: $flip, .cur, $x

Todo: os$flip

Todo: os.cur returns Str

Define os$x returns Str:
A action os$flip
B after os.cur returns Str
"""); }
  @Test void anOutcomeThatIsANonTerminal(){ ok("""

""", """
Modules: os

NonTerminals: Path, Content

Characters: $read, $first, $x, noFile

Grammar:
Content ::= returns Str | throws noFile

Todo: os$read(Path) Content

Define os$first(Path) Content:
A action os$read(Path) Content

Define os$x(Path) returns 1:
A action os$first(Path) returns _Str

Define os$x(Path) returns 0:
A action os$first(Path) throws noFile
"""); }
  @Test void theOneOfOfTheState(){ ok("""

""", """
Modules: os

Characters: .on, $x, yes

Todo: os.on(Str)

Define os$x returns 1:
A fact oneOf {os.on("a"),os.on("b")}

Define os$x returns 0:
A fact not(os.on("a"))
A fact not(os.on("b"))
"""); }
  @Test void anAfterLineOfATerminology(){ ok("""

""", """
Modules: os

Characters: $write, .cur, $x, allows

Todo: os$write(Str) returns done

Todo: os.cur returns Str

Terminology os allows Str:
A action os$write(Str) returns done
B after os.cur returns Str

Define os$x(Str) returns 1:
A fact os allows Str
B action os$write(Str) returns done

Define os$x(Str) returns 2:
A action os$write(Str) returns done
B fact os.cur returns Str'
B fact Str' ≠ Str
"""); }
}
