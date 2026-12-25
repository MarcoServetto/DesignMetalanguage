package parser;

import org.junit.jupiter.api.Test;

///Correct designs with one subtle mistake.
public final class WrongDesignsTest extends testUtils.DesignTestBase{
  @Test void indexesOfTwoSequences(){ failChanged("stack_machine", "typing.design", """
In file: typing.design

043| Notation: ⊢ run([V1 .. Vn],[Is]) : [Ts] holds where:
044| - ⊢ V1 : T1 holds
045| - ..
   | ^^^^

While inspecting the Notation section
The lines before and after ".." are not the first and the last element of a sequence.
The indexes do not change together: from "V1" to "Vn", but from "T1" to "Tm".
All the changing indexes must have the same start and the same upper bound.
Error BadSequence
""", """
- ⊢ Vn : Tn holds""", """
- ⊢ Vn : Tm holds"""); }
  @Test void actionInTheStageOfAFact(){ failChanged("bank", "transfer.design", """
In file: transfer.design

004| Story:
   | ... 4 lines ...
009| D action require bank$withdraw(Account,4) throws Symbol
   | ^

While inspecting the Story section
Stage "D" contains both "fact" and "action require".
The lines sharing a letter are about the same state, so they must all have the same kind.
Error BadStage
""", """
D fact bank.balance(Account) returns 1 //another client was faster
E action require bank$withdraw(Account,4) throws Symbol
F after Symbol = insufficient(1)
F after""", """
D fact bank.balance(Account) returns 1 //another client was faster
D action require bank$withdraw(Account,4) throws Symbol
E after Symbol = insufficient(1)
E after"""); }
  @Test void otherProduction(){ failChanged("system_f", "syntax.design", """
In file: syntax.design

020| Well formedness:
021| in e ::= {fs} : not(duplicate(labels(fs)) holds)
022| in v ::= {fs} : not(duplicate(labels(vfs)) holds)
   |          ^^^^

While inspecting the Well formedness section
"{fs}" is not one of the alternatives of "v".
A "Well formedness:" line must repeat one alternative exactly, including indexes and apostrophes. The alternatives are:
- λ x : T . e .
- Λ X . e .
- { vfs }
Error UnknownProduction
""", """
in v ::= {vfs} : not(""", """
in v ::= {fs} : not("""); }
  @Test void propagateWithoutReturns(){ failChanged("editor", "commands.design", """
In file: commands.design

013| Define editor$type(Str):
   | ... 2 lines ...
016| B action propagate editor$edit([TypedStr TypedStr'' ▮ TypedStr'])
   |   ^^^^^^^^^^^^^^^^~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~

While inspecting the Define section
The text of this "action propagate" and the head "editor$type(Str)" of this "Define" do not have the form "text returns text".
"action propagate" is sugar that rewrites the "returns" of the action and the "returns" of the "Define" into "throws".
An action with no "returns" has no error to propagate: its keyword is just "action".
Error BadStoryLine
""", """
B action editor$edit([TypedStr TypedStr'' ▮ TypedStr'])""", """
B action propagate editor$edit([TypedStr TypedStr'' ▮ TypedStr'])"""); }
  @Test void keywordAsCharacter(){ failChanged("commit_graph", "graph.design", """
In file: graph.design

019| Characters: repeated, redeclared, dangling, cyclic, in
   |                                                     ^^

While inspecting the declaration of "in"
The name "in" is also the nonterminal "i" with index "n".
The nonterminal "i" is declared in the common preface, and an index is an integer or one of "n", "m", "k", "i", "j".
The "in" of "Grammar:" and "Well formedness:" lines needs no declaration.
Error AmbiguousName
""", """
Characters: repeated, redeclared, dangling, cyclic""", """
Characters: repeated, redeclared, dangling, cyclic, in"""); }
  @Test void halfSeparator(){ failChanged("json", "grammar.design", """
In file: grammar.design

007| Grammar:
008| Json ::= null | true | false | ℤ | Str \\
009|   | [Json1, .., Jsonn] \\
   |             ^^~

While inspecting the Grammar section
This ".." is always read as the sequence notation, which must be surrounded by spaces.
The separator "," must be attached to both sides of the dots, as in "X1 ,.., Xn".
Error BadSequence
""", """
  | [Json1 ,.., Jsonn] \\""", """
  | [Json1, .., Jsonn] \\"""); }
  @Test void declarationInsideASignature(){ failChanged("regex", "core.design", """
In file: core.design

047| Notation: Str' ∈ finds(R,Str) holds where:
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Notation section
This section follows the "Characters:" section at line 45.
A "Notation:" must directly follow its "Signature:", or another "Notation:" of the same Signature.
Move the "Characters:" section above the "Signature:".
Error MisplacedSection
""", """
Characters: accepts, finds""", """
Characters: accepts""", """
Signature: Str' ∈ finds(R,Str) holds""", """
Signature: Str' ∈ finds(R,Str) holds

Characters: finds"""); }
  @Test void terminologyInANotation(){ failChanged("file_sync", "plan.design", """
In file: plan.design

022| Notation: decide(Entry,Entry',Entry'') ≝ conflict where:
   | ... 2 lines ...
025| - not(equiv(Entry',Entry''))
   |       ^^^^^

While inspecting the Notation section
"equiv" is defined only by the "Terminology ..:" of the common preface, so it has a meaning only in Stories.
Grammar, Well formedness, Signature and Notation sections cannot use it.
Error ImperativeInFormal
""", """
- Entry' ≠ Entry''""", """
- not(equiv(Entry',Entry''))"""); }
  @Test void declaredInTwoFiles(){ failChanged("bank", "transfer.design", """
In file: transfer.design

001| Characters: transferred, closed
   |                          ^^^^^^

While inspecting the Characters section
The name "closed" is already declared as a character in "bank.design" line 7.
A name can be declared only once in the whole design.
Error AlreadyDeclared
""", """
Characters: transferred""", """
Characters: transferred, closed"""); }
  @Test void twoClosingDots(){ failChanged("system_f", "reduction.design", """
In file: reduction.design

094| Story: //nested binders
095| A require ⊢ Λ X.Λ X'.e.. : ∀ X.∀ X'.T. . holds
   |                   ~~~~^^

While inspecting the Story section
This ".." is always read as the sequence notation, which must be surrounded by spaces.
Two "." characters in a row must be written with a space between them, as in "X'.e. .".
Error BadSequence
""", """
Story: //preservation""", """
Story: //nested binders
A require ⊢ Λ X.Λ X'.e.. : ∀ X.∀ X'.T. . holds

Story: //preservation"""); }
  @Test void forallWithoutComma(){ failChanged("commit_graph", "graph.design", """
In file: graph.design

088| Notation: Hash ∈ bases(Graph,Hash',Hash'') holds where:
   | ... 2 lines ...
091| - forall Hash''' ∈ Set Hash''' ∈ history(Graph,Hash) holds or not(Hash ∈ history(Graph,Hash''') holds)
   |   ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~^

While inspecting the Notation section
The form of this premise must be "forall X ∈ Set, condition".
Expected: a comma outside brackets.
Found: the end of the line.
Error BadPremise
""", """
forall Hash''' ∈ Set, Hash""", """
forall Hash''' ∈ Set Hash"""); }
  @Test void factsInTwoStages(){ failChanged("editor", "commands.design", """
In file: commands.design

063| Story: //redo cancels undo
064| A fact editor.buffer returns Buffer
065| B fact editor.undoStack returns [Buffer1 .. Buffern]
   | ^

While inspecting the Story section
Stage "A" contains "fact" and stage "B" contains "fact", with no action between them.
Lines with no action between them are about the same state, so they must have the same letter.
Error BadStage
""", """
A fact editor.undoStack returns [Buffer1 .. Buffern]
A fact n > 0 holds
B action editor$undo returns done
C action require editor$redo returns done
D after editor.buffer returns Buffer
D after editor.undoStack""", """
B fact editor.undoStack returns [Buffer1 .. Buffern]
B fact n > 0 holds
C action editor$undo returns done
D action require editor$redo returns done
E after editor.buffer returns Buffer
E after editor.undoStack"""); }
}
