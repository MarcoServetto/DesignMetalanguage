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
Stage "A" and stage "B" both contain "fact" lines, with no action between them.
The state changes only with an action, and the lines about the same state share the same letter.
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
The next line has the same letter or the next letter of the alphabet.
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
The stage before this "after" is not an action.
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
A line is an uppercase letter, a space, one of "invariant fact", "fact", "action require", "action propagate", "action", "after", "require", and a text.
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
"given" is not a keyword of a Story line.
The keywords are "invariant fact", "fact", "action require", "action propagate", "action", "after", "require".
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
The lines sharing a letter are about the same state, so they all have the same kind.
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
   |   ^^^^^^^^^^^^^^^^

While inspecting the Define section
The head of this "Define" is "f", which does not contain "returns".
"action propagate" is sugar that rewrites the outcome of the head.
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
"or" is reserved: it separates the alternatives of a premise.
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
It documents an approach only in an "Aim Story:".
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
The letters of the stages start from "A".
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
The stage before this "after" is not an action.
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
The next line has the same letter or the next letter of the alphabet.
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
An action is alone in its stage.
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
Stage "B" and stage "C" both contain "after" lines, with no action between them.
The state changes only with an action, and the lines about the same state share the same letter.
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
"Fact" is not a keyword of a Story line.
The keywords are "invariant fact", "fact", "action require", "action propagate", "action", "after", "require".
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
The text of this "action require" does not contain "returns" or "throws".
"action require" is sugar that rewrites the outcome of the action.
Error BadStoryLine

In file: a.design

008| Story:
009| A action not(f)
   |          ^^^

While inspecting the Story section
This text contains "not".
"not" is reserved: a premise or Story line of form "not(..)" starts with it and contains one text.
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
In an "Aim Story:" these lines come before the first stage.
Error UnexpectedLine

In file: a.design

009| Aim Story:
010| Rejected because slow
   | ^^^^^^^^^^^^^^^^^^^^^

While inspecting the Aim Story section
This line does not have the form "Rejected because reason: approach".
Error BadStoryLine

In file: a.design

013| Aim Story:
014| Rejected because slow: foo
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Aim Story section
No stage follows this line.
Error MissingContent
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
This "[" is not closed.
The form is "action propagate[error]".
Error BadStoryLine
""", """
Characters: f

Todo: f returns done

Define f returns done:
A action propagate[f f returns done
"""); }
}
