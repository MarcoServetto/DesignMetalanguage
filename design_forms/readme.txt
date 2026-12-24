The forms of the design metalanguage
====================================

This tool reads the texts of a design against its grammar and its Signatures.
It uses design_parser, so a design with parsing errors gets those errors first.

This tool is the opposite of a type system: a type system refuses what it can not prove correct,
while this tool reports an error only when no instance of the metavariables can make the text correct.
A text that is right only for some instances is accepted.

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
The exit code is 0 for a design with no errors, 1 for a design with errors, 2 for a bad argument.

Errors
------
NoForm                The conclusion of a Notation does not have the form of its Signature, up to
                      replacement of definitional equality.
                      A premise or a Well formedness condition does not have the form of any Signature.
                      The text of a fact, after or require line does not have the form of a Signature
                      or of the head of a Todo, a Terminology or a Define.
                      The text of an action does not have the form of the head of a Todo or a Define.
                      The set of a "forall" can not be a Set.
AmbiguousReplacement  The smallest replacements giving that form are more than one.
NeverEqual            An equality between texts that can not be the same text, when no Signature
                      containing "≝" defines one of them.
                      A comparison "=" or "≠" between texts that can not be the same text.

How a text gets a form
----------------------
Item       a character, a nonterminal, or a sequence: the pieces of a text and of a form.
Text       a text where a sequence is written with a fixed number of elements.
Language   the productions of every nonterminal: Grammar lines, and Notations of named Signatures.
Fit        a table with all the forms of all the parts of one text, from the shortest parts to the
           longest, as in a parser for ambiguous grammars.
           A metavariable of the text stands for all the texts of its nonterminal, so it has the forms
           that all of its productions have (Language.isAlways).
           With maybe, it has the forms that at least one instance can have (Reach).
Ways       the smallest sets of replacements that give a form to a text.
Fixpoint   solves the questions about nonterminals, that depend on each other.
Reach      the characters inside the texts of a nonterminal: a fast answer before a precise question.
CheckForms chooses the forms that each line can have.
FormErr    explains a missing form: the closest form, and the first point where the text leaves it.
