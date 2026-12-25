package examples;

import org.junit.jupiter.api.Test;

///One change makes the design wrong. The holes are the values, that depend on how the search works.
public final class WrongDesignsTest extends testUtils.ExamplesTestBase{
  @Test void aDivisionInsteadOfAProduct(){ failChanged("stack_machine", "machine.design", """
In file: typing.design
[###]
069| B require State' = State''
[###]
Every "fact" holds, but "State' = State''" does not.
Error BrokenStory[###]
""", """
- ℤ1 * ℤ2 ≡ ℤ3""", """
- ℤ1 * ℤ3 ≡ ℤ2"""); }
  @Test void noOccursCheck(){ failChanged("infer", "infer.design", """
In file: infer.design
[###]
128| A require not(infer(λ y.y(y).) : _τ holds)
[###]
"not(infer(λ y. y(y).) : _τ holds)" does not hold.
Error BrokenStory
""", """
- not(α occurs τ holds)""", """
- α = α"""); }
  @Test void aColumnTwice(){ failChanged("query", "query.design", """
In file: common preface
[###]
This Story does not hold with these facts:
- [###]{[###]}([###] ≝ [###], of "query.design" line [###]
- [###]{[###]}([###] ≝ [###], of "query.design" line [###]
[###]
Error BrokenStory
""", """
in Row ::= {Col0 ↦ Val0 ,.., Coln ↦ Valn} : not(twice([Col0 .. Coln]) holds)
""", """
"""); }
  @Test void sameDirectionForTheArguments(){ failChanged("subtype", "subtype.design", """
In file: subtype.design
[###]
This Story does not hold with these values:
[###]
Error BrokenStory
""", """
- T3 <: T1 holds""", """
- T1 <: T3 holds"""); }
  @Test void wrongLengthOfTheEmptyList(){ failChanged("rle", "rle.design", """
In file: rle.design

137| Story: //the length does not need to decode
[###]
- Runs is empty
[###]
"length([])" is equal to "1".
Error BrokenStory
""", """
Notation: length([]) ≝ 0""", """
Notation: length([]) ≝ 1"""); }
  @Test void noTurns(){ failChanged("sched", "sched.design", """
In file: sched.design
[###]
136| B require S = ⟨run(q#1*3,2) [p#1*1]⟩
[###]
- S = ⟨ run(p # 1 * 1,2)[q # 1 * 3] ⟩
Every "fact" holds, but "S = ⟨ run(q # 1 * 3,2)[p # 1 * 1] ⟩" does not.
Error BrokenStory
""", """
- n > n' holds""", """
- n ≥ n' holds""", """
- n ≤ n' holds""", """
- n < n' holds"""); }
}
