The forms of the design metalanguage
====================================

This tool reads the texts of a design against its grammar and its Signatures.
It uses design_parser, so a design with parsing errors gets those errors first.

This tool is the opposite of a type system: a type system refuses what it can not prove correct,
while this tool reports an error only when no instance of the metavariables can make the text correct.
A text that is right only for some instances is accepted.
There is one limit: no algorithm can decide if two grammars have a text in common. To find a common text
the tool replaces at most two items of a text with their alternatives, so a design can get an error if the
common texts need more. No design of design_parser/designs needs more.

Running
-------
Java 26 is needed. From design_forms/Build/src:
  java -ea scripts/TestAll.java
    compiles everything and runs the tests.
  java -ea scripts/BuildForms.java
    creates out/jars/DesignParser.jar and out/jars/DesignForms.jar

From design_forms, with /abs/folder the absolute path of a design:
  java -ea --module-path out/jars -m DesignForms/forms.CheckForms /abs/folder
    prints the errors, or the number of files with no errors.
  java -ea --module-path out/jars -m DesignForms/forms.PrintDesugared /abs/folder
    prints the same design with no syntactic sugar.
The exit code is 0 for a design with no errors, 1 for a design with errors, 2 for a bad argument.

Errors
------
NoForm                The conclusion of a Notation does not have the form of its Signature, up to
                      replacement of definitional equality.
                      A premise or a Well formedness condition does not have the form of any Signature.
                      The text of a fact, after or require line does not have the form of a Signature
                      or of the head of a Todo, a Terminology or a Define.
                      The text of an action does not have the form of the head of a Todo or a Define.
                      The errors of an "action propagate" are also errors of its Define: a Story about an error
                      that no Todo and no Define can give is reported.
                      The set of a "forall" can not be a Set.
AmbiguousReplacement  The smallest replacements giving that form are more than one.
NeverEqual            An equality between texts that can not be the same text, when no chain of Signatures
                      containing "≝" relates them.
                      A comparison "=", "≠", "not(A = B)" or "not(A ≠ B)" between texts that can not be the same text.
Circular              A line "in Map ::= map(Strs) : .." with a condition having the form of a Signature about a "Map",
                      as "twice(Map) holds", when only that production makes the text a "Map".

Desugaring
----------
The printed design has no errors, and desugars to itself.
- a replacement by definitional equality is a new metavariable and a premise with "≡";
  in a Story, a Terminology or a Define the premise is a "fact" before every action, since a definitional
  equality does not depend on the state;
- an "after" or "require" line with replacements is a new Terminology: its facts are the premises with "≡"
  and the line. So the line holds only if the replaced texts have a result.
  The arguments of the Terminology are the metavariables of the line. An xk that selects an element is an
  argument x', since the Terminology does not have the whole sequence;
- an "action" line with replacements before its outcome is a new Define, with one case for "returns" and one
  for "throws": so the action has no outcome when a replaced text has no result.
  The Define comes before the other sugar: "action require" and "action propagate" use the new operation.
  A replacement in the outcome is still a "fact". When it is only a part of the outcome, as in
  returns [ℤ + 1], the whole line only gets facts;
- a grammar is one named Signature for each nonterminal, with one Notation for each alternative;
  the Well formedness lines are the premises of those Notations;
- an "or" gives one Notation for each alternative, and a "forall" gives the elements of its set;
- a wildcard outside of "not" is a new metavariable;
- "require", "action propagate" and "action require" are the Stories and Defines that they stand for.
  The "during:" lines of an action are in every Story and Define with that action and its original outcome.
  When the outcome of an "action require" has a new metavariable, one value is enough: the second Story requires
  a new Terminology, with the whole line as its fact. The metavariables of the line that are not new are its arguments.
  An xk with a new k, or an x2, is one of the x: the argument is their sequence, also when only a line before has it;
Some sugar has no other notation, and stays as written:
- a replacement that uses the result of the previous element of a sequence, as in e[x1←v1] .. [xn←vn]:
  it is one premise for the whole sequence;
- a replacement inside a sequence that is inside a repeated line: it needs a metavariable with two indexes;
- a replacement whose result needs to be a sequence, as in f(rev([1 2])) when f needs [ℤ1 .. ℤn];
- a replacement needed only by some elements of a sequence;
- a replacement of a text with a wildcard inside "not(..)", as in not(f(_ℤ + 1) holds): the wildcard
  means every integer, and a metavariable would mean one integer;
- "or..or", and an "or" or "forall" inside a repeated line.

How a text gets a form
----------------------
Item       a character, a nonterminal, or a sequence: the pieces of a text and of a form.
           A sequence is a nonterminal too: its productions are its element and two shorter sequences.
Text       a text of the design, where a sequence is written with the two elements around the dots.
Fit        all the forms of all the parts of one text, as in a parser for ambiguous grammars.
           One item of the text can be the next items of the form: a character is only itself, and a
           metavariable stands for all the texts of its nonterminal, so it has the forms that all of
           those texts have, ignoring the empty text (Language.isAlways).
           With maybe, it has the forms that some of those texts have (Language.canBe).
           A text replaced with an equality is like a metavariable for the right side of the equality.
Ways       the smallest sets of replacements that give a form to a text.
Language   the productions of every nonterminal, the equalities of the Signatures, and the two questions
           isAlways and canBe. A Fit without replacements answers both.
Fixpoint   solves the questions that depend on each other.
CheckForms chooses the forms that each line can have.
PrintDesugared  chooses the sections that each section becomes.
Desugar    replaces parts of a text with new metavariables.
Scope      finds the names of the new metavariables.
FormErr    explains a missing form: the closest form, and the first point where the text leaves it.
