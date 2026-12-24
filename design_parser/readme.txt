The parser of the design metalanguage
=====================================

The parser reads a design, reports the errors that can be found without parsing the texts
against the grammar, and prints the design in a normalized format.

The input is the absolute path of a folder.
Every file with extension .design inside the folder, at any depth, is part of the same design.

Running
-------
Java 26 is needed. From design_parser/Build/src:
  java -ea scripts/TestAll.java
    compiles everything and runs the tests.
  java -ea scripts/BuildParser.java
    creates out/DesignParser.jar

From design_parser, with /abs/folder the absolute path of a design:
  java -ea --module-path out/DesignParser.jar -m DesignParser/main.CheckDesign /abs/folder
    prints the errors, or the number of files with no errors.
  java -ea --module-path out/DesignParser.jar -m DesignParser/main.PrintDesign /abs/folder
    prints the errors, or the whole design in the normalized format.
The exit code is 0 for a design with no errors, 1 for a design with errors, 2 for a bad argument.

Rounds
------
parser.Parser runs the rounds in order. Each round needs the results of the rounds before,
so a round with errors reports all of its errors, and the rounds after it do not run.
1  Every invisible character other than space and new line is an error.
   Blocks: lines are grouped by empty lines, comments are separated, headers are recognized.
2  Declarations: Characters, NonTerminals, Modules and the lines "a,b,c in X" of all the files
   and of the common preface give a single Table of names.
3  Grammars: the Lexer of that Table reads the productions.
4  Every line of every section is read. Well formedness lines repeat a production, so this round
   needs round 3.
   Notations follow their Signature, Accept Stories follow their Aim Story.
5  Checks: lines made only of "..", the stages of the Stories, nonterminals with more than one kind
   of definition, imperative terms used in the functional core, and brackets.
6  Indexes, only for the design as a person writes it: an index that means nothing. An index variable, as k in
   Xk, must be the bound of a sequence or occur outside of the indexes, and some X must have another index.
   The desugared designs can have indexes that mean nothing, so Parser.of does not run this round.

Folders
-------
Each folder uses only the folders above it.
src/model     positions in the source (Slice), and the result: Design, Section, Cond, Token;
              Preface holds the common preface
src/message   the text of every error (Err), their format (Message)
src/parser    the rounds
src/printer   the normalized format
src/main      the two programs
designs       designs with no errors, one for each folder; the tests check all of them
