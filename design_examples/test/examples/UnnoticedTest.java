package examples;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import model.Source;
import parser.Parser;

public final class UnnoticedTest{
  private static void ok(String expected, String design){ assertEquals(expected.strip(), Unnoticed.of(Parser.written(List.of(Source.of("a.design", design))), 2).replaceAll("In all the [0-9]+ examples", "In all the examples")); }
  private static final String sorted= """
Characters: sorted

NonTerminals: Ns, L

Grammar:
Ns ::= ℕ1 .. ℕn
L ::= [Ns]

Signature: sorted(L) holds

Notation: sorted([]) holds

Notation: sorted([ℕ]) holds

Notation: sorted([ℕ ℕ' Ns]) holds where:
- ℕ ≤ ℕ' holds
- sorted([ℕ' Ns]) holds

""";
  @Test void everyLineIsNoticed(){ ok("""
The Stories notice all 5 lines of the Notations.
""", sorted+"""
Story:
A require sorted([]) holds
A require sorted([4]) holds
A require sorted([1 1 2]) holds
A require not(sorted([1 3 2]) holds)
A require not(sorted([2 1]) holds)
"""); }
  @Test void linesThatNoStoryNotices(){ ok("""
a.design "Signature: sorted(L) holds"
No Story was found that notices these lines, although the Story at line 19 uses this Signature:
- line 11 "Notation: sorted([]) holds".
  Without it, "sorted([]) holds" is not true any more.
- line 16 "- ℕ ≤ ℕ' holds".
  Without it, "sorted([2 1]) holds" is true too.
- line 17 "- sorted([ℕ' Ns]) holds".
  Without it, "sorted([0 2 0]) holds" is true too.
A Story that notices all of them:

Story:
A require sorted([]) holds
A require not(sorted([2 1]) holds)
A require not(sorted([0 2 0]) holds)

In all the examples of the Story at line 19 of a.design, what is required holds by line 13 alone:
- "Notation: sorted([ℕ]) holds"
A mistake in the other Notations of that Signature does not make these examples fail.

The Stories notice 2 of the 5 lines of the Notations.
""", sorted+"""
Story:
A fact sorted([ℕ ℕ' Ns]) holds
B require sorted([ℕ]) holds
"""); }
  @Test void anOperationWithAResultForEveryInput(){ ok("""
a.design "Signature: sign(ℤ) ≝ Sign"
No Story was found that notices these lines, although the Story at line 18 uses this Signature:
- line 10 "Notation: sign(ℤ) ≝ minus".
  Without it, "sign(-1) ≝ minus" is not true any more.
- line 13 "Notation: sign(0) ≝ zero".
  Without it, "sign(0) ≝ zero" is not true any more.
A Story that notices all of them:

Characters: signHasResult

Terminology signHasResult(ℤ):
A fact sign(ℤ) ≡ _Sign

Story: //every input has a result
A require signHasResult(ℤ)

The Stories notice 3 of the 5 lines of the Notations.
""", """
Characters: sign

NonTerminals: Sign

Grammar:
minus, zero, plus in Sign

Signature: sign(ℤ) ≝ Sign

Notation: sign(ℤ) ≝ minus where:
- ℤ < 0 holds

Notation: sign(0) ≝ zero

Notation: sign(ℤ) ≝ plus where:
- ℤ > 0 holds

Story:
A fact sign(ℤ) ≡ plus
B require ℤ > 0 holds
"""); }
  @Test void aSignatureThatNothingUses(){ ok("""
a.design "Signature: sorted(L) holds"
Nothing in the design uses this Signature, so nothing checks its Notations.
This Story checks 5 of its lines:

Story:
A require sorted([]) holds
A require sorted([1]) holds
A require sorted([1 1]) holds
A require not(sorted([2 1]) holds)
A require not(sorted([0 2 0]) holds)

The Stories notice 0 of the 5 lines of the Notations.
""", sorted); }
  @Test void aSignatureThatOnlyADefineUses(){ ok("""
a.design "Signature: sorted(L) holds"
Only Defines and Stories with operations use this Signature, so nothing checks its Notations.
This Story checks 5 of its lines:

Story:
A require sorted([]) holds
A require sorted([1]) holds
A require sorted([1 1]) holds
A require not(sorted([2 1]) holds)
A require not(sorted([0 2 0]) holds)

The Stories notice 0 of the 5 lines of the Notations.
""", sorted+"""
Modules: file

Characters: .read, isSorted, .check

Todo: file.read returns L

Define file.check returns isSorted:
A fact file.read returns L
A fact sorted(L) holds
"""); }
  @Test void aStoryThatIsNotDecided(){ ok("""
The Story at line 24 of a.design is not decided, so nothing checks these 2 Signatures:
- a.design "Signature: isFirst(X) holds"
- a.design "Signature: isLast(X) holds"
These Stories check 3 of their lines:

Story:
A require isFirst(a) holds

Story:
A require isLast(b) holds
A require not(isLast(a) holds)

The Stories notice 0 of the 6 lines of the Notations.
No text was found that depends on 3 of the other lines.
""", """
Characters: isFirst, isLast, starts

NonTerminals: X, Xs

Grammar:
a, b in X
Xs ::= X1 .. Xn

Signature: isFirst(X) holds

Notation: isFirst(a) holds

Signature: isLast(X) holds

Notation: isLast(X) holds where:
- X ≠ a

Signature: starts(X Xs) holds

Notation: starts(X1 .. Xn) holds where:
- isFirst(X1) holds
- isLast(Xn) holds

Story:
A require starts(a b) holds
"""); }
  @Test void aLineThatTheOtherLinesSay(){ ok("""
The Stories notice 2 of the 3 lines of the Notations.
No text was found that depends on one of the other lines.
""", """
Characters: isSmall

Signature: isSmall(ℕ) holds

Notation: isSmall(ℕ) holds where:
- ℕ < 3 holds
- ℕ < 9 holds

Story:
A require isSmall(2) holds
A require not(isSmall(3) holds)
"""); }
  @Test void anExampleWithAMetavariable(){ ok("""
a.design "Signature: areDifferent(Var,Var',Var'') holds"
Nothing in the design uses this Signature, so nothing checks its Notations.
This Story checks 4 of its lines:

Story:
A fact Var1 ≠ x
A fact Var1 ≠ y
B require areDifferent(Var1,x,y) holds
B require not(areDifferent(x,x,y) holds)
B require not(areDifferent(x,y,x) holds)
B require not(areDifferent(x,y,y) holds)

The Stories notice 0 of the 4 lines of the Notations.
""", """
Characters: areDifferent

NonTerminals: Var

Grammar:
x, y in Var

Signature: areDifferent(Var,Var',Var'') holds

Notation: areDifferent(Var,Var',Var'') holds where:
- Var ≠ Var'
- Var ≠ Var''
- Var' ≠ Var''
"""); }
  @Test void aStoryThatOneNotationAloneMakesTrue(){ ok("""
In all the examples of the Story at line 34 of a.design, what is required holds by line 22 alone:
- "Notation: Lift → Lift by rings holds"
A mistake in the other Notations of that Signature does not make these examples fail.

The Stories notice all 7 lines of the Notations.
""", """
Characters: lift, by, closed, jammed, up, jams, rings, after, start, canGoOn

NonTerminals: Door, Lift, Move, Moves

//With a jammed door the lift can not go up any more, and its alarm can ring.
Grammar:
Door ::= closed | jammed
Lift ::= lift(ℕ,Door)
Move ::= up | jams | rings
Moves ::= Move1 .. Moven

Signature: start ≝ Lift

Notation: start ≝ lift(0,closed)

Signature: Lift → Lift' by Move holds

Notation: lift(ℕ,closed) → lift(ℕ + 1,closed) by up holds

Notation: lift(ℕ,closed) → lift(ℕ,jammed) by jams holds

Notation: Lift → Lift by rings holds

Signature: after(Lift,[Moves]) ≝ Lift'

Notation: after(Lift,[]) ≝ Lift

Notation: after(Lift,[Move Moves]) ≝ after(Lift',[Moves]) where:
- Lift → Lift' by Move holds

Terminology canGoOn(Lift):
A fact Lift → _Lift by _Move holds

Story: //the lift is never stuck
A fact after(start,[_Moves]) ≡ Lift
B require canGoOn(Lift)

Story:
A require after(start,[up jams rings]) ≡ lift(1,jammed)
"""); }
}
