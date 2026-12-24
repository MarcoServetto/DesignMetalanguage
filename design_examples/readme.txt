The examples of the design metalanguage
=======================================

This tool searches small examples of a design, and reports the examples showing that the design is wrong.
It uses design_parser and design_forms, so a design with errors of those tools gets those errors first.

This tool is the opposite of a type system: a type system refuses what it can not prove correct,
while this tool reports an error only when it has found an example that breaks the design.
A design with no errors can still be wrong.

Running
-------
Java 26 is needed. From design_examples/Build/src:
  java -ea scripts/TestAll.java
    compiles everything and runs the tests.
  java -ea scripts/BuildExamples.java
    creates out/jars/DesignParser.jar, out/jars/DesignForms.jar and out/jars/DesignExamples.jar

From design_examples, with /abs/folder the absolute path of a design:
  java -ea --module-path out/jars -m DesignExamples/examples.CheckStories /abs/folder
    prints the errors, or what was checked and the warnings.
The exit code is 0 for a design with no errors, 1 for a design with errors, 2 for a bad argument.
A design gets the same answer every time: the random choices start from a fixed seed.

What is checked
---------------
Only the Stories with no action other than "$none" are checked, and only when every Signature that they
need has a Notation: the other Stories are about the state, or about a relation that the design leaves open.
The answer for a Story is one of
- holds in N examples: the facts and the other lines hold for N choices of the metavariables;
- not decided: the search found examples of the facts, but not if the other lines hold;
- no example found: the search found no values satisfying all the facts.
The Stories of the common preface are checked too: a design can break them.

Errors
------
BrokenStory  Values for which every "fact" of a Story holds, but a "require" or "after" line does not.
TwoResults   An operation equal to two different numbers, or to two different strings.
Paradox      A text that depends on its own negation.

Warnings
--------
ManyResults  An operation equal to two different texts that are not numbers or strings.
             This can be intended: "≝" does not need to be a function.
NoExample    A Notation that was never used, although every relation it needs has a Notation.
AnyText      A metavariable that any text satisfies, while the author can have meant a precise one:
             it occurs only in the result of a Notation, only inside one "not(..)", or only once in
             a condition of a Notation or of a Well formedness line.

How the examples are found
--------------------------
CheckStories  desugars the design, checks each Story and each Signature, and explains what is wrong.
Compiler      reads each Signature as a relation, and each Notation as a rule of that relation.
              A text can be read with many Signatures: all of them are kept.
Engine        finds the texts of a relation from its rules, starting from the known arguments.
              Each question is remembered with its answers, so a rule can depend on itself.
              An answer is always right. The engine also says if its search was complete:
              only then a text with no answer does not hold.
Builtin       computes the relations of the preface about numbers, strings and sets.
Values        makes random texts of a nonterminal from its grammar.
Sampler       collects known texts of each relation, starting from the rules with no premises,
              and finds random values that satisfy a list of premises.
Search        tries many values for one Story, and keeps the smallest one that breaks it.
