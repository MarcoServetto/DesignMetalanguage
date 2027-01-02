package examples;

import org.junit.jupiter.api.Test;

public final class ExplorerTest extends testUtils.ExamplesTestBase{
  @Test void aMistakeAfterElevenMoves(){ fail("""
In file: a.design

032| Story: //from the start the cable never breaks
033| A fact after(start,[_Moves]) ≡ lift(_ℕ,Cable)
034| B require Cable = stands
   | ^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- Cable = broken
Every "fact" holds, but "Cable = stands" does not.
Error BrokenStory
""", """
Characters: lift, by, up, down, falls, stands, broken, after, start

NonTerminals: Cable, Lift, Move, Moves

//A lift at a floor. The cable breaks above floor 10.
Grammar:
Cable ::= stands | broken
Lift ::= lift(ℕ,Cable)
Move ::= up | down | falls
Moves ::= Move1 .. Moven

Signature: start ≝ Lift

Notation: start ≝ lift(0,stands)

Signature: Lift → Lift' by Move holds

Notation: lift(ℕ,stands) → lift(ℕ + 1,stands) by up holds

Notation: lift(ℕ + 1,stands) → lift(ℕ,stands) by down holds

Notation: lift(ℕ,stands) → lift(0,broken) by falls holds where:
- 10 ≤ ℕ holds

Signature: after(Lift,[Moves]) ≝ Lift'

Notation: after(Lift,[]) ≝ Lift

Notation: after(Lift,[Move Moves]) ≝ after(Lift',[Moves]) where:
- Lift → Lift' by Move holds

Story: //from the start the cable never breaks
A fact after(start,[_Moves]) ≡ lift(_ℕ,Cable)
B require Cable = stands
"""); }
  @Test void allTheExamplesAreFound(){ exact("""
a.design line 26: holds in 5 examples.
a.design line 30: holds in 3 examples.
a.design line 34: has no example.
""", """
Characters: by, broken, adds, after

NonTerminals: State, Move, Moves

Grammar:
State ::= ℕ | broken
Move ::= adds
Moves ::= Move1 .. Moven

Signature: State → State' by Move holds

Notation: ℕ → ℕ + 1 by adds holds where:
- ℕ < 3 holds

Notation: 3 → broken by adds holds

Notation: broken → broken by adds holds

Signature: after(State,[Moves]) ≝ State'

Notation: after(State,[]) ≝ State

Notation: after(State,[Move Moves]) ≝ after(State',[Moves]) where:
- State → State' by Move holds

Story:
A fact after(0,[_Moves]) ≡ State
B require after(State,[adds adds adds adds]) ≡ broken

Story:
A fact after(1,[_Moves]) ≡ ℕ
B require ℕ ≤ 3 holds

Story:
A fact after(broken,[_Moves]) ≡ _ℕ
B require 1 < 0 holds
"""); }
  @Test void anExampleThatIsNotDecided(){ exact("""
a.design line 40: holds in [###] examples, not decided in [###], and there may be others.
  Tried "Moves" up to [###] elements, "State" up to [###] characters.
  The search could not decide the example with these values:
- State = ended
""", """
Characters: by, runs, waits, ended, asks, ends, retries, nags, after, canGoOn, isMine

NonTerminals: Info, State, Move, Moves

Grammar:
Info ::= [ℕ1 .. ℕn]
State ::= runs | waits(Info) | ended
Move ::= asks(Info) | ends | retries(Info) | nags(Info)
Moves ::= Move1 .. Moven

Signature: State → State' by Move holds

Notation: runs → waits(Info) by asks(Info) holds

Notation: runs → ended by ends holds

Notation: waits(Info) → runs by retries(Info) holds

Notation: State → State by nags(_Info) holds

Signature: isMine(Move) holds

Notation: isMine(asks(_Info)) holds

Notation: isMine(ends) holds

Notation: isMine(retries(_Info)) holds

Signature: after(State,[Moves]) ≝ State'

Notation: after(State,[]) ≝ State

Notation: after(State,[Move Moves]) ≝ after(State',[Moves]) where:
- State → State' by Move holds

Terminology canGoOn(State):
A fact State → _State by Move holds
A fact isMine(Move) holds

Story: //nobody is stuck
A fact after(runs,[_Moves]) ≡ State
B require canGoOn(State)
"""); }
  private static String shop(String door){ return """
Characters: surelyCloses, next, shop, by, open, closing, closed, orders, serves, closes, locks, after

NonTerminals: Door, Shop, Move, Moves

//A shop with ℕ open orders.
Grammar:
Door ::= open | closing | closed
Shop ::= shop(Door,ℕ)
Move ::= orders | serves | closes | locks
Moves ::= Move1 .. Moven

Signature: Shop → Shop' by Move holds

Notation: shop(Door,ℕ) → shop(Door,ℕ + 1) by orders holds where:
- %s

Notation: shop(Door,ℕ + 1) → shop(Door,ℕ) by serves holds

Notation: shop(open,ℕ) → shop(closing,ℕ) by closes holds

Notation: shop(closing,0) → shop(closed,0) by locks holds

Signature: after(Shop,[Moves]) ≝ Shop'

Notation: after(Shop,[]) ≝ Shop

Notation: after(Shop,[Move Moves]) ≝ after(Shop',[Moves]) where:
- Shop → Shop' by Move holds

Signature: Shop ∈ next(Shop') holds

Notation: Shop ∈ next(Shop') holds where:
- Shop' → Shop by _Move holds

Signature: surelyCloses(Shop) holds

Notation: surelyCloses(shop(closed,_ℕ)) holds

Notation: surelyCloses(Shop) holds where:
- @next(Shop) ≡ Set
- forall Shop' ∈ Set, surelyCloses(Shop') holds

Story: //once it is closing, it closes, whatever the customers do
A require surelyCloses(shop(closing,ℕ)) holds
""".formatted(door); }
  @Test void aPromiseThatIsKept(){ ok("""
a.design line 43: holds.
""", shop("Door = open")); }
  @Test void aPromiseThatIsNotKept(){ fail("""
In file: a.design

043| Story: //once it is closing, it closes, whatever the customers do
044| A require surelyCloses(shop(closing,ℕ)) holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- ℕ = 0
"surelyCloses(shop(closing,ℕ)) holds" does not hold.
Error BrokenStory
""", shop("Door ≠ closed")); }
  @Test void aResultOfAnotherForm(){ exact("""
a.design line 12: holds in [###] examples, and there may be others.
  Tried "E" up to [###], "ℕ" up to [###].
""", """
Characters: ⇓, bad

NonTerminals: E

Grammar:
E ::= ℕ | bad

Signature: E ⇓ E' holds

Notation: E ⇓ E holds

Story:
A fact E ⇓ _ℕ holds
B require not(E = bad)
"""); }
  @Test void aResultThatIsNotOfTheFormOfTheSignature(){ exact("""
a.design line 15: holds in [###] examples, and there may be others.
  Tried "I" up to [###] characters, "ℕ" up to [###].
""", """
Characters: cut

NonTerminals: I

Grammar:
I ::= [ℕ,ℕ']

Well formedness:
in I ::= [ℕ,ℕ'] : ℕ ≤ ℕ' holds

Signature: cut(I) ≝ I'

Notation: cut([ℕ,ℕ']) ≝ [ℕ + 1,ℕ']

Story:
A fact cut([ℕ,ℕ']) ≡ _I
B require ℕ < ℕ' holds
"""); }
  @Test void aLastCallWithAnotherResult(){ exact("""
a.design line 21: holds in [###] examples, and there may be others.
  Tried "E" up to [###] characters, "ℕ" up to [###].
""", """
Characters: run, up, raise, raised

NonTerminals: E, R

Grammar:
E ::= ℕ | raise(ℕ) | up(E)
R ::= ℕ | raised(ℕ)

Signature: run(E) ≝ R

Notation: run(ℕ) ≝ ℕ

Notation: run(raise(ℕ)) ≝ raised(ℕ)

Notation: run(up(E)) ≝ ℕ + 1 where:
- run(E) ≡ ℕ

Notation: run(up(E)) ≝ raised(ℕ) where:
- run(E) ≡ raised(ℕ)

Story:
A fact run(up(E)) ≡ raised(ℕ)
B require run(E) ≡ raised(ℕ)
"""); }
  private static String guests(String condition){ return """
Characters: enters, by, after

NonTerminals: Guest, Room, Guests

Grammar:
Guests ::= Guest1 .. Guestn
Room ::= [Guests]

Signature: Room → Room' by Guest holds

Notation: [Guests] → [Guests Guest] by Guest holds

Signature: after([Guests]) ≝ Room

Notation: after([]) ≝ []

Notation: after([Guests Guest]) ≝ Room where:
- after([Guests]) → Room by Guest holds

Story:
A fact after([_Guests]) ≡ [Guest Guest']
B require %s
""".formatted(condition); }
  @Test void twoDifferentGuests(){ fail("""
In file: a.design

020| Story:
021| A fact after([_Guests]) ≡ [Guest Guest']
022| B require Guest = Guest'
   | ^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- Guest = Guest1
- Guest' = Guest2
Every "fact" holds, but "Guest = Guest'" does not.
"Guest1", "Guest2" are characters with no name in the design: any other one of the same nonterminal gives the same result.
Error BrokenStory
""", guests("Guest = Guest'")); }
  @Test void theSameGuestTwice(){ fail("""
In file: a.design

020| Story:
021| A fact after([_Guests]) ≡ [Guest Guest']
022| B require Guest ≠ Guest'
   | ^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- Guest = Guest1
- Guest' = Guest1
Every "fact" holds, but "Guest ≠ Guest'" does not.
"Guest1" is a character with no name in the design: any other one of the same nonterminal gives the same result.
Error BrokenStory
""", guests("Guest ≠ Guest'")); }
  @Test void noExampleCanBeDecided(){ exact("""
a.design line 8: not decided.
  The search could not decide if "endless([###]) holds", of "a.design" line 3.
""", """
Characters: endless

Signature: endless(ℕ) holds

Notation: endless(ℕ) holds where:
- endless(ℕ + 1) holds

Story:
A fact ℕ ∈ {1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25} holds
B require not(endless(ℕ) holds)
"""); }
}
