package examples;

import org.junit.jupiter.api.Test;

public final class ResultsTest extends testUtils.ExamplesTestBase{
  @Test void twoNumbers(){ fail("""
In file: common preface

288| Story: //the same input never has different results
   | ... 2 lines ...
291| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- "sign(0) ≝ 1", of "a.design" line 5
- "sign(0) ≝ -1", of "a.design" line 8
"interchangeable(1,-1) holds" does not hold.
Error BrokenStory
""", """
Characters: sign

Signature: sign(ℤ) ≝ ℤ'

Notation: sign(ℤ) ≝ 1 where:
- ℤ ≥ 0 holds

Notation: sign(ℤ) ≝ -1 where:
- ℤ ≤ 0 holds
"""); }
  @Test void twoStrings(){ fail("""
In file: common preface

288| Story: //the same input never has different results
   | ... 2 lines ...
291| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- `get({"b" ↦ "","b" ↦ "a"},"b") ≝ ""`, of "a.design" line 10
- `get({"b" ↦ "","b" ↦ "a"},"b") ≝ "a"`, of "a.design" line 10
`interchangeable("","a") holds` does not hold.
Error BrokenStory
""", """
Characters: ↦, get

NonTerminals: Map

Grammar:
Map ::= {Str1 ↦ Str'1 ,.., Strn ↦ Str'n}

Signature: get(Map,Str) ≝ Str'

Notation: get(Map,Str) ≝ Str' where:
- Str ↦ Str' ∈ Map holds
"""); }
  @Test void typedTwice(){ fail("""
In file: common preface

288| Story: //the same input never has different results
   | ... 2 lines ...
291| B require interchangeable(Symbol,Symbol') holds
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these facts:
- `typed(bob) ≝ ["b" "o" "b"]`
- `typed(bob) ≝ ["b"]`, of "a.design" line 8
`interchangeable(["b" "o" "b"],["b"]) holds` does not hold.
Error BrokenStory
""", """
NonTerminals: Name

Grammar:
bob, eve in Name

Signature: typed(Name) ≝ [TypedStr]

Notation: typed(bob) ≝ ["b"]
"""); }
}
