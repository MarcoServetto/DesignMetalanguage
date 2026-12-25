The advice about a design
=========================

This tool reads the shape of a design: what its Stories do not say, and where the design reads like an implementation plan.
It uses design_parser and design_forms, so a design with errors of those tools gets those errors first.
It is fast, because it searches no example. The examples are the job of design_examples.

Everything it prints is a warning: a right design can have some of them. The warnings are for a person, or for an agent
that is asked to improve the design.

Running
-------
Java 26 is needed. From design_advice/Build/src:
  java -ea scripts/TestAll.java
    compiles everything and runs the tests.
  java -ea scripts/BuildAdvice.java
    creates out/jars/DesignParser.jar, out/jars/DesignForms.jar and out/jars/DesignAdvice.jar

From design_advice, with /abs/folder the absolute path of a design:
  java -ea --module-path out/jars -m DesignAdvice/advice.Advise /abs/folder
    prints the errors, or the shape of the design and the warnings.
The exit code is 0 for a design with no errors, 1 for a design with errors, 2 for a bad argument.

The levels of the Defines
-------------------------
An operation that a Story uses, directly or through a Terminology, is at level 1.
The level of any other operation is one more than the largest level of the Defines using it, directly or through a Terminology: the longest way to reach it.
So an operation used by a Story and also by a Define of level 2 is at level 1.
- The longest way counts how many Defines a reader has to open to know what the first operation does.
- The count starts again from an operation with a Story, because the Story already says what that operation does.
  A Story that requires nothing does not count.
A good design is flat: a third level is rare.

Warnings
--------
NoStory            No Story uses a section, directly or through other sections.
                   When an untold section is used only by other untold sections, only those are reported.
UntoldOutcome      A Story uses the operation, but no Story shows this case of it: an outcome, or the arguments of one of its Defines.
                   A text inside "not(..)" does not show its outcome.
                   The cases of an operation that uses itself are shown by any Story about it, except for its errors.
                   An error that comes only from an "action propagate" is reported when no Story shows any error of the operation.
UntoldEffect       A Todo "os$x" that a Define uses, when no line "after" or "require" follows it, and some "os.y" tells something about the state.
                   An operation that returns a value is not reported.
LooseRequire       A line "action require" with a known outcome, as "action require os$read(Str) throws missing", when the operation can have
                   another outcome of the same kind. The line only requires that there is an error, so any other error is accepted too.
NoRequirement      A Story that requires nothing about the design: every design satisfies it.
                   A Story with two actions requires something: after the first action, the second one has to happen.
UntoldAlternative  An alternative of a grammar that nothing else mentions, when other alternatives of the same nonterminal are used.
TextHead           The head of a Define, a Terminology or a Todo contains a text with a result, as in "returns ℕ + 1" or "os$wait(ℕ + 1)".
                   It stays as it is written.
MostlyDefines      A design with at least 5 operations told by Defines, where the Defines have more lines than the Stories and
                   the Terminologies.
DeepDefines        A chain of Defines with four levels or more.
OnlyComputes       A Define that does not use the state, directly or through other Defines. It can be a Notation.
                   A Define with an error, or with an "action propagate", is not reported.

How a design is read
--------------------
- A text uses each Signature, Todo, Terminology and Define whose form some of its instances have.
- "@fv(e)" uses the Signature "x ∈ fv(e) holds".
- A text inside brackets uses each name with all its characters there: "hasOutcome(os$save(Str))" uses "os$save".
- The elements of "oneOf {..}" are read as lines of the Story.
- Two operations are the same when the characters outside of the brackets are the same.
- When some operations use each other, each of them is counted once.

Folders
-------
src/advice  Uses finds what each section uses, Levels counts the levels, Advise writes the report.
