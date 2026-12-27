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
  java -ea --module-path out/DesignParser.jar -m DesignParser/main.PrintLatex /abs/folder
    prints the errors, or the whole design as LaTeX, see "The LaTeX of a design".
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
   The text of a "during:" line is English: "//" and quotes in it are only text.
5  Checks: lines made only of "..", the stages of the Stories, nonterminals with more than one kind
   of definition, imperative terms used in the functional core, and brackets.
   A wildcard, or a new metavariable as an outcome, can not be in an "after" or "require" line of a Story:
   the metavariables of a Story are universal, and a Terminology gives a name to "one of them".
6  Indexes, only for the design as a person writes it: Xk selects one of the X that a sequence, or an index
   that is a number, already introduces, so there must be one.

The LaTeX of a design
---------------------
A paper can show a design without writing it again: main.PrintLatex prints the design as calls of LaTeX macros,
and the paper defines those macros. ../literal_inference_paper is an example: design_macros.tex defines the macros,
and test/printer/LatexTest.java checks that design.tex is what main.PrintLatex prints. To print design.tex again:
  java -ea --module-path out/DesignParser.jar -m DesignParser/main.PrintLatex /abs/designs/literal_inference > ../literal_inference_paper/design.tex
Each file x.design is a macro \designfile{x}{..}, with the macros below inside, in the order of the design.
A comment //(y) text with an empty line above and below is the title of a part of the file: \designfile{y}{..} has the macros from that title to the next one.
  \explain{text}                              the comments above a section; the terms of the design are in $..$
  \grammar{..}                                with \production{nonterminal}{alternatives}{comment} and \naming{names}{nonterminal}
  \wellformedness{..}                         with \constraint{nonterminal}{production}{condition}
  \signature{text}
  \metarule{name}{conclusion}{premises}       a Notation; each premise is a \premise{text}, and the line ".." is \premisedots
  \operation{name}{conclusion}{premises}      a Notation with ≝
  \story{keyword}{name}{head}{steps}          with \step{stage}{keyword}{undefined error}{text}
The name of a Notation or of a Story is at the start of the comment above it: //(name) text of the comment
In a text, \meta{E}'_{1} is a metavariable, \wild{E} a wildcard, \seq{separator} the dots of a sequence,
\name{one} a name declared by "one in E", \word{ok} and \sym{:} the other characters, \alt the | of a grammar, \sp a space.
The sections Characters, NonTerminals, Modules and Todo are not printed, nor the comments inside of the other sections,
except for the steps of a Story.

Folders
-------
Each folder uses only the folders above it.
src/model     positions in the source (Slice), and the result: Design, Section, Cond, Token;
              Preface holds the common preface
src/message   the text of every error (Err), their format (Message)
src/parser    the rounds
src/printer   the normalized format, and the LaTeX
src/main      the three programs
designs       designs with no errors, one for each folder; the tests check all of them
