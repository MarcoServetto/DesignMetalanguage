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
  java -ea --module-path out/jars -m DesignExamples/examples.Unnoticed /abs/folder
    prints the lines of the Notations that no Story notices, and Stories that notice them.
    The design must have no errors for examples.CheckStories.
  java -ea --module-path out/jars -m DesignExamples/examples.Runs /abs/folder
    prints an answer for each Story with actions, see "The runs of a Story".
The exit code is 0 for a design with no errors, 1 for a design with errors, 2 for a bad argument.
A design gets the same answer every time: the random choices start from a fixed seed.
A design with many Stories needs about one minute, and some minutes for examples.Runs.

What is checked
---------------
Each two Defines of the same operation are compared, and each Define with itself.
The tool searches also a call of a Define that no case describes.
Only the Stories with no action other than "$none" are checked, and only when every Signature that they
need has a Notation: the other Stories are about the state, or about a relation that the design leaves open.
The answer for a Story is one of
- holds in N examples: the facts and the other lines hold for N choices of the metavariables;
- not decided: the search found examples of the facts, but not if the other lines hold;
- no example found: the search found no values satisfying all the facts.
Under the last two answers, the next line shows the smallest text that the tool could not decide.
The two Stories of the common preface are checked too: the same input never has different results, and
two results are equal only when they are interchangeable.
They are reported only when the design has no other error. One mistake breaks them in many ways:
the report shows only one example, with the lines of the Notations giving its facts.

Errors
------
BrokenStory  Values for which every "fact" of a Story holds, but a "require" or "after" line does not.
Paradox      A text that depends on its own negation.
BrokenRun    A run of a Story where a "require", "after" or "invariant fact" line does not hold. Only examples.Runs gives it.

Warnings
--------
NoExample    A Notation that was never used, although every relation it needs has a Notation.
AnyText      A metavariable that any text satisfies, while the author can have meant a precise one:
             it occurs only in the result of a Notation, only inside one "not(..)", or only once in
             a condition of a Notation or of a Well formedness line.
             A wildcard in "≠" is reported too: "E ≠ f(_E)" holds as soon as one E is different.
             "not(E = f(_E))" holds only when E is different from every f(E).
Overlap      A call, and the outcomes of the calls inside of the Defines, for which two Defines apply, or one Define
             in two ways, with different actions or outcomes.
             The Defines can still be right, when the state is never like that: a Story can say it.
Gap          A call of an operation, and the outcomes of the calls inside of its Defines, for which no Define
             of that operation applies: often an error that nobody handles, or a case that the author forgot.
             A Story with "after not(hasOutcome(..))" says that the call has no outcome on purpose.

The lines that no Story notices
-------------------------------
Unnoticed loses one line at a time: a Notation with all its premises, or one premise.
A Story notices the line if the Story does not hold, or loses all its examples, without that line.
The result is advice, not a list of errors: for each line that no Story notices, Unnoticed prints
a text that has another answer without the line, and a Story with that text. For example, for a sorted list:
  heap.design "Signature: sorted(L) holds"
  No Story was found that notices these lines, although the Story at line 148 uses this Signature:
  - line 109 "- ℕ ≤ ℕ' holds".
    Without it, "sorted([1 0]) holds" is true too.
  - line 110 "- sorted([ℕ' Ns]) holds".
    Without it, "sorted([0 2 0]) holds" is true too.
  A Story that notices all of them:

  Story:
  A require not(sorted([1 0]) holds)
  A require not(sorted([0 2 0]) holds)
The suggested Story says what the design says: if the author does not agree with that Story, a Notation is wrong.
When an operation has a result for each of 300 random inputs, the suggested Story is that every input has a result.
There is one message for each Signature. The first messages are about the Signatures that no Story uses.
When a Story is not decided, one message lists all the Signatures that only that Story uses.
A design with 3 lines in its Notations needs about one minute, one with 25 to 50 lines from 2 to 5 minutes,
and one with 70 lines, or with large texts, 10 minutes or more.

What Unnoticed does not see:
- the lines of the Grammar, Well formedness and Define sections;
- a line that is wrong, when a Story notices that line;
- a line with no text that depends on it: the other lines can already say the same, or the text is too large.
  The last line of the report counts these lines;
- a Story that notices the line only with a large example: the report can have a line that a Story notices.

The runs of a Story
-------------------
examples.Runs checks the Stories with an action on an operation that has some Defines.
A "run" of a Story chooses one Define for each action, and one for each action of that Define,
down to the operations of the Todos. The facts of the chosen Defines are facts of the run.
The tool writes the runs of each Story, and searches an example of each run where an "after", "require"
or "invariant fact" line does not hold. The answer for a Story is one of
- holds in N runs: each one of those runs has examples, and all the lines hold in all of them.
  The same line counts the runs with no example, and the ones where some line is not decided;
- not decided: the next line says why. A Story with no run and a Story with no example of a run are not decided;
- does not hold: the error BrokenRun shows the run. The search of that Story ends there.
For example, with a Define of "$twice" doing two times "$add":
  a.design line 30: does not hold.

  In file: a.design

  030| Story:
     | ^^^^^^

  While inspecting the Story section
  This Story does not hold in this run:
    fact box.size returns 1
    action box$twice(2)   //Define at a.design line 26
      action box$add(2) returns done   //Define at a.design line 17
        action box$size ← 3
      action box$add(2) returns done   //Define at a.design line 17
        fact box.size returns 3
        (box.size returns 3, by the Story at a.design line 13)
        action box$size ← 5
        (box.size returns 5, by the Story at a.design line 13)
  "box.size returns 3" does not hold.
  Error BrokenRun
"(.., by the Story at ..)" is what a Story about a Todo says of the state after that action.
The runs are read in this way:
- About the operations of the Todos, the tool knows only what the Stories about their actions say.
  Those Stories, and the ones about "$none", are not checked: they are used.
- The same operation has the same result in the same state. A state is everything between two actions.
- When no Story says what an operation returns after an action, the tool reads that operation as unchanged.
  That reading never gives an error: a line that is false only with that reading is not decided.
  When a Story about that action says it only for some states or some arguments, the tool also searches an example of the others.
- An operation of a Todo without a dot, as "st$pop returns ℕ", can change the state also when it returns a result.
- A Terminology in what a Story says about a Todo is the same as its lines, when it has only one meaning and no new
  metavariable. In a Story about "$none", a new metavariable can also be the whole result of one operation.
  A check that needs another Terminology there is not decided.
- A Story about each state holds in all the states of a run: a run with another state is not possible.
- When a Todo can return and throw, and nothing says which one, a line that is false only when it throws is not decided.
- Between two actions of a Story, the world can change: a fact after an action can be about a new state.
- "action require f(X) returns Y" also asks that some Define of "f(X)" applies and gives that outcome.
- An Aim followed by an Accept is not checked.
This tool does not see
- a mistake in an operation that no Story uses, or in a Todo;
- a Story about the action of a Todo and the outcome of a Define, or about a "oneOf" of outcomes: it has no answer;
- a result that no Story gives: many Stories need one more Story about a Todo, and the answer names it;
- the lines about the state with a sequence, as "fact f(X1) returns Y1 .. fact f(Xn) returns Yn";
- the runs after the first 12 of a Story, the shortest ones first: the answer says that there are other runs;
- an example with rich values, as a list of records that satisfies many facts: that run has no example.

How a design is read
--------------------
- "≡" is reflexive, symmetric and transitive: "a ≡ b" holds when results of a and results of b meet.
- "≝" is only what a Notation concludes, from an input to its result: "a ≝ a" and "b ≝ a" do not follow.
- "interchangeable" ignores the order and the repetitions inside of sets, and uses the Notations that
  the design adds. When the design adds some, two different texts with sets are not decided.
- Nothing is known about the text of a Todo, and about a Signature with no Notation.
  A condition that needs one of those is not decided, it is never false.
- An operation inside a text that is not of the form of any Signature is only text:
  with "inc(ℕ) ≝ ℕ'" the tool does not decide if "inc(inc(0)) ≡ 2".
  With "≝" the right side is only text too: "inc(5) ≝ 4 + 2" is not decided, while "inc(5) ≡ 4 + 2" is.
- "forall" is read only after desugaring; a "forall" that is still there is not decided.
- the computed relations, as "ℤ < ℤ" and "Set ⊆ Set", do not see the Notations that a design adds to the
  relations of the common preface, as "b ∈ {a} holds".
- "a, b in X" names some characters of an infinite set: the characters with no name all behave in the
  same way, so one new character stands for all of them. Nothing is known about their ".chars".
- A Notation can write one metavariable, or one sequence, where the Signature has two:
  "head(X1 .. Xn) ≝ X1" for "head(X Xs) ≝ X'". What needs such a Notation is not decided.
- An "after" line of a Define does not decide if that Define applies.
- A 'getter' is a Todo with no arguments and only one outcome, as "Todo: os.names returns Set".
  "Todo: os.names returns {Str1 ,.., Strn}" is not a getter: the result is not written with a sequence.
  A Terminology that needs only getters is read as a condition on their results.
  A Story with no action other than "$none", that needs only getters, holds in every state:
  a state that breaks it is never the example of a Gap or of an Overlap.
- A call is reported as a Gap only when each Define has a line that does not hold, and as an Overlap only when
  every line of both holds. The same operation has the same outcome in the same state. The outcomes of a Todo are the
  ones that it declares: "Todo: f(X) returns ℕ" can return any number, also when a Story excludes some of them.
  So a warning can need a state that the design never reaches: no Story about getters keeps it away.
  The outcomes of a Define are the ones of its cases, but only one Define inside of another one is read.
  A Terminology is read inside of a Define and inside of another Terminology, but not deeper.
  When a line can hold for many values, a Gap is reported only when it holds for one, and the other lines do not.
  A call of a form that no Define has is reported only when a Define or a Story does that call with new metavariables.
  An operation called with a text more specific than its Todo or its Define can have all the outcomes.
  A Signature with no Notation can give any answer, and always gives one: the Gap shows the chosen answer.
  Nothing is reported when the tool can not decide what a line says, or can not write that the line does not hold:
  sequences of calls, and a sequence used again in a later line.
- An index is never negative: "X1 .. X(n-1)" has no reading for n = 0.
- An index selects an element that is there: "f([X1 .. Xn],Xk)" has no reading for n = 0.
- Two results of the same operation are equal texts.
- The Notations that a design adds for "+", "-", "*", "/" give more results;
  the ones for ".chars" replace the spelling of that character.
- An operation in the result of a Define is only text: "Define os$x(ℤ) returns ℤ / ℤ':" is read as a Define that applies
  also when "ℤ / ℤ'" has no result.
- Numbers do not need to fit in 64 bits, but an operation on larger numbers is not decided.

What is not found
-----------------
- A mistake that no Story talks about. Unnoticed finds some of the lines that no Story talks about.
- A mistake in a "during:" line, because its text is English.
- An example that needs large texts, many different numbers, or the same name used in a special way:
  for example a substitution that captures a variable under two binders.

How the examples are found
--------------------------
CheckStories  desugars the design, checks each Story and each Signature, and explains what is wrong.
Cases         chooses the outcomes of the calls inside of the Defines of an operation, one call at a time, and
              writes one Story for each choice where every Define stops, or where two Defines apply:
              an example is a call with no case, or with two.
Runs          writes the runs of each Story, and one Story for each line to check, with the facts of the run.
RunWorld      what is known in one run: its states, its facts, and the texts that replace the metavariables.
Compiler      reads each Signature as a relation, and each Notation as a rule of that relation.
              A text can be read with many Signatures: all of them are kept.
Engine        finds the texts of a relation from its rules, starting from the known arguments.
              Each question is remembered with its answers, so a rule can depend on itself.
              An answer is always right. The engine also says if other answers can exist:
              only without that doubt a text with no answer does not hold.
Builtin       computes the relations of the preface about numbers, strings and sets.
Interchange   decides if two texts are interchangeable.
Values        makes random texts of a nonterminal from its grammar.
Guide         the choices of a search: the Engine tries everything, the Sampler tries some values.
Sampler       collects known texts of each relation, starting from the rules with no premises,
              and finds random values that satisfy a list of premises.
Search        tries many values for one Story, and keeps the smallest one that breaks it.
Unnoticed     loses the Notations and their premises one at a time, and searches a Story that has another answer.
Change        a design that loses one Notation, or one premise of it.
LostLines     writes one Story for each lost premise: what breaks it holds only without the premise.
World         compiles all the changes together, and has the rules of one of them at a time.
Suggested     writes the Stories that notice some changes.
Report        explains the changes that no Story notices.
