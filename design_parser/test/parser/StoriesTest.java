package parser;

import org.junit.jupiter.api.Test;

public final class StoriesTest extends testUtils.DesignTestBase{
  @Test void storyBad(){ fail("""
In file: a.design

005| Story:
006| A fact f
007| B fact f
   | ^

While inspecting the Story section
Stage "A" contains "fact" and stage "B" contains "fact", with no action between them.
Lines with no action between them are about the same state, so they must have the same letter.
Error BadStage
""", """
Characters: f

Todo: f

Story:
A fact f
B fact f
C action f
C action f
"""); }
  @Test void storyBad2(){ fail("""
In file: a.design

005| Story:
006| A action f
007| C after f
   | ^

While inspecting the Story section
Stage "C" follows stage "A".
The next line must have the same letter or the next letter of the alphabet.
Error BadStage
""", """
Characters: f

Todo: f

Story:
A action f
C after f
"""); }
  @Test void storyBad3(){ fail("""
In file: a.design

005| Story:
006| A fact f
007| B after f
   | ^^^^^^^^^

While inspecting the Story section
No action comes directly before this "after".
An "after" line says what holds immediately after an action.
Error BadStage
""", """
Characters: f

Todo: f

Story:
A fact f
B after f
"""); }
  @Test void storyBad4(){ fail("""
In file: a.design

005| Story:
006| Given f
   | ^^^^^^^

While inspecting the Story section
This line does not start with the letter of a stage.
A line must be an uppercase letter, a space, a keyword and a text, as in "A fact X".
Error BadStoryLine
""", """
Characters: f

Todo: f

Story:
Given f
"""); }
  @Test void storyBad5(){ fail("""
In file: a.design

005| Story:
006| A given f
   | ~~^^^^^~~

While inspecting the Story section
"given" is not a keyword of this section.
The keywords are "fact", "invariant fact", "action", "during:", "after", "require", "action require".
Error BadStoryLine
""", """
Characters: f

Todo: f

Story:
A given f
"""); }
  @Test void storyBad6(){ fail("""
In file: a.design

005| Story:
006| A action f
007| A after f
   | ^

While inspecting the Story section
Stage "A" contains both "action" and "after".
The lines sharing a letter are about the same state, so they must all have the same kind.
Error BadStage
""", """
Characters: f

Todo: f

Story:
A action f
A after f
"""); }
  @Test void storyPropagate(){ fail("""
In file: a.design

005| Story:
006| A action propagate f returns done
   |   ^^^^^^^^^^^^^^^^

While inspecting the Story section
"action propagate" is syntax only in a "Define" section.
Error BadStoryLine

In file: a.design

008| Define f:
009| A action propagate f returns done
   |   ^^^^^^^^^^^^^^^^~~~~~~~~~~~~~~~

While inspecting the Define section
The head "f" of this "Define" does not have the form "text returns text".
"action propagate" is sugar that rewrites the "returns" of the action and the "returns" of the "Define" into "throws".
An action with no "returns" has no error to propagate: its keyword is just "action".
Error BadStoryLine
""", """
Characters: f

Todo: f

Story:
A action propagate f returns done

Define f:
A action propagate f returns done
"""); }
  @Test void storyOr(){ fail("""
In file: a.design

005| Story:
006| A fact f or f
   |          ^^

While inspecting the Story section
This text contains "or".
"or" is reserved: it separates the whole alternatives of a premise or of a "Well formedness:" condition.
Error ReservedSyntax
""", """
Characters: f

Todo: f

Story:
A fact f or f
"""); }
  @Test void rejected(){ fail("""
In file: a.design

005| Story:
006| Rejected because it is slow: do foo
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
"Rejected because" is inside a "Story:" section.
These lines can be only in an "Aim Story:" section.
Error UnexpectedLine
""", """
Characters: f

Todo: f

Story:
Rejected because it is slow: do foo
A fact f
"""); }
  @Test void start(){ fail("""
In file: a.design

005| Story:
006| B fact f
   | ^

While inspecting the Story section
The first stage is "B".
The letters of the stages must start from "A".
Error BadStage
""", """
Characters: f

Todo: f

Story:
B fact f
"""); }
  @Test void afterFirst(){ fail("""
In file: a.design

005| Story:
006| A after f
   | ^^^^^^^^^

While inspecting the Story section
No action comes directly before this "after".
An "after" line says what holds immediately after an action.
Error BadStage
""", """
Characters: f

Todo: f

Story:
A after f
"""); }
  @Test void backwards(){ fail("""
In file: a.design

005| Story:
   | ... 2 lines ...
008| A after f
   | ^

While inspecting the Story section
Stage "A" follows stage "B".
The next line must have the same letter or the next letter of the alphabet.
Error BadStage
""", """
Characters: f

Todo: f

Story:
A fact f
B action f
A after f
"""); }
  @Test void twoActions(){ fail("""
In file: a.design

005| Story:
006| A action f
007| A action f
   | ^

While inspecting the Story section
The line before is an action of the same stage.
A stage can contain only one action, so ".." can not repeat an action.
If the action is about many elements, use one operation that takes all of them.
Error BadStage
""", """
Characters: f

Todo: f

Story:
A action f
A action f
"""); }
  @Test void afterAfter(){ fail("""
In file: a.design

005| Story:
   | ... 2 lines ...
008| C after f
   | ^

While inspecting the Story section
Stage "B" contains "after" and stage "C" contains "after", with no action between them.
Lines with no action between them are about the same state, so they must have the same letter.
Error BadStage
""", """
Characters: f

Todo: f

Story:
A action f
B after f
C after f
"""); }
  @Test void keywordOnly(){ fail("""
In file: a.design

005| Story:
006| A action
   |   ^^^^^^

While inspecting the Story section
No text follows "action".
Error MissingContent
""", """
Characters: f

Todo: f

Story:
A action
"""); }
  @Test void keywordsUppercase(){ fail("""
In file: a.design

005| Story:
006| A Fact f
   | ~~^^^^~~

While inspecting the Story section
"Fact" is not a keyword of this section.
Did you mean "fact" ?
Error BadStoryLine
""", """
Characters: f

Todo: f

Story:
A Fact f
"""); }
  @Test void requireOutcome(){ fail("""
In file: a.design

005| Story:
006| A action require f
   |   ^^^^^^^^^^^^^^~~

While inspecting the Story section
The text of this "action require" has neither the form "text returns text" nor "text throws text".
"action require" is sugar that rewrites the outcome of the action.
Error BadStoryLine

In file: a.design

008| Story:
009| A action not(f)
   |          ^^^

While inspecting the Story section
This text contains "not".
"not" is reserved: a condition "not(text)", "not(text = text)" or "not(text ≠ text)" starts with it, in a premise, a "Well formedness:" condition or a "fact", "after" or "require" line.
Error ReservedSyntax

In file: a.design

011| Define f:
012| A action require f returns done
   |   ^^^^^^^^^^^^^^

While inspecting the Define section
"action require" is syntax only in "Story", "Aim Story" and "Accept Story" sections.
Error BadStoryLine
""", """
Characters: f

Todo: f

Story:
A action require f

Story:
A action not(f)

Define f:
A action require f returns done
"""); }
  @Test void rejectedLate(){ fail("""
In file: a.design

005| Aim Story:
006| A fact f
007| Rejected because slow: foo
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Aim Story section
This "Rejected because" line is after a stage.
In an "Aim Story:" these lines must come before the first stage.
Error UnexpectedLine

In file: a.design

009| Aim Story:
010| Rejected because slow
   | ^^^^^^^^^^^^^^^^^^^^^

While inspecting the Aim Story section
This line does not have the form "Rejected because reason: approach".
Error BadStoryLine
""", """
Characters: f

Todo: f

Aim Story:
A fact f
Rejected because slow: foo

Aim Story:
Rejected because slow
A fact f

Aim Story:
Rejected because slow: foo
"""); }
  @Test void good(){ ok("""
Characters: f

Todo: f returns done

Aim Story: //aim
Rejected because it's "slow": see http://foo
A invariant fact f returns done
A fact not(f throws _Symbol)
B action require f returns done
C after 1 = 1 //ok
//end

//between

Accept Story:
A require f returns done

Define f returns done:
A action propagate["a" "b"] f returns done
B action propagate f returns done
C action f throws _Symbol
""", """
Characters: f

Todo: f returns done

Aim Story: //aim
Rejected because it's "slow": see http://foo
A invariant fact f returns done
A fact not(f throws _)
B action require f returns done
C after 1 = 1 //ok
//end

//between

Accept Story:
A require f returns done

Define f returns done:
A action propagate["a" "b"] f returns done
B action propagate f returns done
C action f throws _
"""); }
  @Test void propagateBracket(){ fail("""
In file: a.design

005| Define f returns done:
006| A action propagate[f f returns done
   |                   ^

While inspecting the Define section
This "[" has no "]" that closes it after a balanced text.
The form must be "action propagate[error] text".
Error BadStoryLine
""", """
Characters: f

Todo: f returns done

Define f returns done:
A action propagate[f f returns done
"""); }
  @Test void wildcardsAfterAnAction(){ fail("""
In file: a.design

020| Story:
021| A action f
022| B after g(Str) returns _Str
   |                        ^^^^

While inspecting the Story section
"_Str" is new in this "after" line, so the line would have to hold for every "Str".
If one "Str" is enough, write a "Terminology" with this text, and use its name here.
Error BadStoryLine
The same error occurs also in "a.design" line 34.

In file: a.design

024| Story:
025| A fact g("a") returns _
026| B require g(_)
   |             ^

While inspecting the Story section
"_Symbol" is new in this "require" line, so the line would have to hold for every "Symbol".
If one "Symbol" is enough, write a "Terminology" with this text, and use its name here.
Error BadStoryLine
""", """
Characters: f, g, p

Todo: f

Todo: g(Str) returns Str'

Terminology p(Str):
A fact g(Str) returns _Str

Define g(Str):
A action f
B after g(Str) returns _Str

Story:
A fact g(Str) returns _Str
B action f
C after p(Str)
C after not(g(Str) returns _Str)

Story:
A action f
B after g(Str) returns _Str

Story:
A fact g("a") returns _
B require g(_)

Aim Story:
A action f
B after p("a")

Accept Story:
A action f
B after "a" ≠ _Str
"""); }
  @Test void aNewOutcomeAfterAnAction(){ fail("""
In file: a.design

013| Story:
014| A action desk$set(Name,Path) returns done
015| B after desk.opens(Name) returns Path'
   |                                  ^^^^^

While inspecting the Story section
"Path'" is new in this "after" line, so the line would have to hold for every "Path".
If one "Path" is enough, write a "Terminology" with this text, and use its name here.
Error BadStoryLine
""", """
Modules: desk

NonTerminals: Path, Name

Characters: $set, $get, .opens, shows

Todo: desk$set(Name,Path) returns done

Todo: desk$get(Name) returns Path

Todo: desk.opens(Name) returns Path

Story:
A action desk$set(Name,Path) returns done
B after desk.opens(Name) returns Path'
"""); }
  @Test void knownTextsAfterAnAction(){ ok("""
Modules: desk

NonTerminals: Path,Name

Characters: $set,$get,.opens,shows

Todo: desk$set(Name,Path) returns done

Todo: desk$get(Name) returns Path

Todo: desk.opens(Name) returns Path

Terminology shows(Name):
A fact desk.opens(Name) returns _Path

Story:
A action desk$set(Name,Path) returns done
B after desk.opens(Name) returns Path
B after shows(Name)

Story:
A fact not(desk.opens(Name) returns _Path)
B action desk$set(Name,Path) returns done
C after not(desk.opens(Name) returns Path')

Story:
A action require desk$get(Name) returns Path
B after desk.opens(Name) returns Path

Characters: .names,.size

Todo: desk.names returns [Name1 .. Namen]

Todo: desk.size returns ℕ

Story:
A fact desk.names returns [Name1 .. Namen]
B action desk$set(Name,Path) returns done
C after desk.size returns n
""", """
Modules: desk

NonTerminals: Path, Name

Characters: $set, $get, .opens, shows

Todo: desk$set(Name,Path) returns done

Todo: desk$get(Name) returns Path

Todo: desk.opens(Name) returns Path

Terminology shows(Name):
A fact desk.opens(Name) returns _Path

Story:
A action desk$set(Name,Path) returns done
B after desk.opens(Name) returns Path
B after shows(Name)

Story:
A fact not(desk.opens(Name) returns _Path)
B action desk$set(Name,Path) returns done
C after not(desk.opens(Name) returns Path')

Story:
A action require desk$get(Name) returns Path
B after desk.opens(Name) returns Path

Characters: .names, .size

Todo: desk.names returns [Name1 .. Namen]

Todo: desk.size returns ℕ

Story:
A fact desk.names returns [Name1 .. Namen]
B action desk$set(Name,Path) returns done
C after desk.size returns n
"""); }
  @Test void aNewOutcomeUsedByALaterAction(){ fail("""
In file: a.design

013| Story:
014| A action folder$start
015| B after folder.reachable returns Port
   |                                  ^^^^

While inspecting the Story section
"Port" is new in this "after" line, so the line would have to hold for every "Port".
If one "Port" is enough, write a "Terminology" with this text, and use its name here.
Error BadStoryLine
""", """
Modules: folder

Characters: $start, .reachable, $send

NonTerminals: Port

Todo: folder$start

Todo: folder.reachable returns Port

Todo: folder$send(Port) returns done

Story:
A action folder$start
B after folder.reachable returns Port
C action folder$send(Port) returns done
"""); }
  @Test void anOutcomeInsideATerminology(){ fail("""
In file: a.design

021| Story:
022| A action $f(Str,"Hi")
023| B after Str has Str'
   |                 ^^^^

While inspecting the Story section
"Str'" is new in this "after" line, so the line would have to hold for every "Str".
If one "Str" is enough, write a "Terminology" with this text, and use its name here.
Error BadStoryLine
The same error occurs also in "a.design" line 28.
""", """
Characters: f, $f, has, both, all, odd

Todo: f(Str) returns Str'

Todo: $f(Str,Str')

Todo: all(Str) returns [Symbols]

Terminology Str has Str':
A fact f(Str) returns Str'

Terminology both(Str,Str'):
A fact f(Str) returns Str'

Terminology both(Str,Str'):
A fact f(Str') returns Str

Terminology odd(Str,Str'):
A fact all(Str) returns [_Symbols Str' _Symbols]

Story:
A action $f(Str,"Hi")
B after Str has Str'

Story:
A action $f(Str,"Hi")
B after Str has "Hi"
B after f("Hi") has f(Str')

Story:
A fact Str has Str'
B action $f("a","Hi")
C after Str has Str'
C after Str'' has Str''
C after not(Str has Str''')

Story:
A action $f(Str,"Hi")
B after both(Str,Str')
B after odd(Str,Str')

Define $f(Str,Str'):
A action $f(Str',Str)
B after Str has Str''
"""); }
  @Test void anActionForEachElementOfAList(){ fail("""
In file: a.design

014| Story:
   | ... 3 lines ...
018| B action os$delete(Pathn)
   | ^

While inspecting the Story section
The line before is an action of the same stage.
A stage can contain only one action, so ".." can not repeat an action.
If the action is about many elements, use one operation that takes all of them.
Error BadStage
""", """
Modules: os

NonTerminals: Path

Characters: $delete, .all

Grammar:
Path ::= Str

Todo: os$delete(Path)

Todo: os.all returns [Path1 .. Pathn]

Story:
A fact os.all returns [Path1 .. Pathn]
B action os$delete(Path1)
B ..
B action os$delete(Pathn)
"""); }
  @Test void during(){ ok("""
Modules: os

Characters: $writeSecret,userRefusal,.secretUpdateDialog,closed

Todo: os$writeSecret(Str) throws userRefusal

Todo: os.secretUpdateDialog returns closed

Story:
A action os$writeSecret(Str) throws userRefusal
A during: The user is shown a dialog asking whether to update the secret, and refuses.
B after os.secretUpdateDialog returns closed
""", """
Modules: os

Characters: $writeSecret,userRefusal,.secretUpdateDialog,closed

Todo: os$writeSecret(Str) throws userRefusal

Todo: os.secretUpdateDialog returns closed

Story:
A action os$writeSecret(Str) throws userRefusal
A during: The user is shown a dialog asking whether to update the secret, and refuses.
B after os.secretUpdateDialog returns closed
"""); }
  @Test void duringEveryAction(){ ok("""
Characters: f

Todo: f returns done

Aim Story:
Rejected because slow: foo
A action require f returns done //the action
//about the dialog
A during: A dialog shows "f (see http://foo
A during: The dialog closes.
B action f returns done
B during: ..
C after 1 = 1

Accept Story:
A action f returns done
A during: not( f //text

Define f returns done:
A fact 1 = 1
B action propagate[f] f returns done
B during: One.
C action f throws _Symbol
C during: Two.

Terminology f:
A action f returns done
A during: Three.
""", """
Characters: f

Todo: f returns done

Aim Story:
Rejected because slow: foo
A action require f returns done //the action
//about the dialog
A   during:A dialog shows "f (see http://foo
A during:   The dialog closes.
B action f returns done
B during: ..
C after 1 = 1

Accept Story:
A action f returns done
A during: not( f //text

Define f returns done:
A fact 1 = 1
B action propagate[f] f returns done
B during: One.
C action f throws _Symbol
C during: Two.

Terminology f:
A action f returns done
A during: Three.
"""); }
  @Test void duringIsACharacterOfAGrammar(){ ok("""
Characters: during

NonTerminals: A

Grammar:
A ::= Str | \\
  A during A //interval
""", """
Characters: during

NonTerminals: A

Grammar:
A ::= Str | \\
  A during A //interval
"""); }
  @Test void duringBadForm(){ fail("""
In file: a.design

005| Story:
006| A action f
007| A during The user refuses.
   | ~~^^^^^^~~~~~~~~~~~~~~~~~~

While inspecting the Story section
The word "during" must be directly followed by the colon.
The form is "A during: text", where the text is plain English.
Error BadStoryLine

In file: a.design

005| Story:
   | ... 2 lines ...
008| A during:
   |   ^^^^^^^

While inspecting the Story section
No text follows "during:".
Error MissingContent

In file: a.design

005| Story:
   | ... 4 lines ...
010| B while: The user refuses.
   | ~~^^^^^^~~~~~~~~~~~~~~~~~~

While inspecting the Story section
"while:" is not a keyword of this section.
The keywords are "fact", "invariant fact", "action", "during:", "after", "require", "action require".
Error BadStoryLine
""", """
Characters: f

Todo: f

Story:
A action f
A during The user refuses.
A during:
B action f
B while: The user refuses.
"""); }
  @Test void duringWithNoAction(){ fail("""
In file: a.design

005| Story:
006| A during: The user refuses.
   | ^

While inspecting the Story section
No action of stage "A" comes directly before this "during:".
A "during:" line must directly follow its action, with the letter of that action.
Error BadStage
""", """
Characters: f

Todo: f

Story:
A during: The user refuses.
A action f
"""); }
  @Test void duringWithAnotherLetterOrTooLate(){ fail("""
In file: a.design

005| Story:
   | ... 2 lines ...
008| B during: The user refuses.
   | ^

While inspecting the Story section
No action of stage "B" comes directly before this "during:".
A "during:" line must directly follow its action, with the letter of that action.
Error BadStage

In file: a.design

011| Story:
   | ... 2 lines ...
014| A during: The dialog closes.
   | ^

While inspecting the Story section
No action of stage "A" comes directly before this "during:".
A "during:" line must directly follow its action, with the letter of that action.
Error BadStage
The same error occurs also in "a.design" line 18.
""", """
Characters: f

Todo: f

Story:
A action f
A during: The user is asked.
B during: The user refuses.
C after f

Story:
A action f
B after f
A during: The dialog closes.

Story:
A fact f
A during: The user waits.
B action f
"""); }
  @Test void duringAfterAnEmptyLine(){ fail("""
In file: a.design

008| A during: The user refuses.
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting [###]
This line starts a section, but it is not a header.
It looks like a line of a Story, and these lines must directly follow the header of their section.
Error UnknownHeader
""", """
Characters: f

Todo: f

Story:
A action f

A during: The user refuses.
"""); }
}
