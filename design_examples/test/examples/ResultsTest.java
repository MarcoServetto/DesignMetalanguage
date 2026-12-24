package examples;

import org.junit.jupiter.api.Test;

public final class ResultsTest extends testUtils.ExamplesTestBase{
  @Test void twoNumbers(){ fail("""
In file: a.design

003| Signature: sign(ℤ) ≝ ℤ'
   | ^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Signature section
"sign(0)" is equal to "1" and to "-1".
Two different numbers, or two different strings, are never equal.
Error TwoResults
""", """
Characters: sign

Signature: sign(ℤ) ≝ ℤ'

Notation: sign(ℤ) ≝ 1 where:
- ℤ ≥ 0 holds

Notation: sign(ℤ) ≝ -1 where:
- ℤ ≤ 0 holds
"""); }
  @Test void twoStrings(){ fail("""
In file: a.design

008| Signature: get(Map,Str) ≝ Str'
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Signature section
`get({"b" ↦ "b","b" ↦ "a"},"b")` is equal to `"a"` and to `"b"`.
Two different numbers, or two different strings, are never equal.
Error TwoResults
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

268| Story:
   | ... 2 lines ...
271| B require TypedStr = TypedStr'
   | ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

While inspecting the Story section
This Story does not hold with these values:
- Symbols = bob
- TypedStr = "b"
- TypedStr' = "b" "o" "b"
Every "fact" holds, but "TypedStr = TypedStr'" does not.
Error BrokenStory
""", """
NonTerminals: Name

Grammar:
bob, eve in Name

Signature: typed(Name) ≝ [TypedStr]

Notation: typed(bob) ≝ ["b"]
"""); }
}
