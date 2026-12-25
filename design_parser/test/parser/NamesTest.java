package parser;

import org.junit.jupiter.api.Test;

public final class NamesTest extends testUtils.DesignTestBase{
  @Test void dup(){ fail("""
In file: a.design

001| Characters: a, b, a
   |                   ^

While inspecting the Characters section
The name "a" is already declared as a character in "a.design" line 1.
A name can be declared only once in the whole design.
Error AlreadyDeclared
""", """
Characters: a, b, a
"""); }
  @Test void dupPreface(){ fail("""
In file: a.design

001| Characters: a, holds
   |                ^^^^^

While inspecting the Characters section
The name "holds" is already declared in the common preface, which is part of every design.
Error AlreadyDeclared
""", """
Characters: a, holds
"""); }
  @Test void dupKinds(){ fail("""
In file: a.design

003| NonTerminals: a
   |               ^

While inspecting the NonTerminals section
The name "a" is already declared as a character in "a.design" line 1.
A name can be declared only once in the whole design.
Error AlreadyDeclared
""", """
Characters: a

NonTerminals: a
"""); }
  @Test void reserved(){ fail("""
In file: a.design

001| Characters: a, or, =, |
   |                ^^

While inspecting the Characters section
The name "or" is reserved syntax of the metalanguage.
The reserved words are "..", "=", "≠", "|", "or", "not", "forall".
Error BadName

In file: a.design

001| Characters: a, or, =, |
   |                    ^

While inspecting the Characters section
The name "=" is reserved syntax of the metalanguage.
The reserved words are "..", "=", "≠", "|", "or", "not", "forall".
Error BadName

In file: a.design

001| Characters: a, or, =, |
   |                       ^

While inspecting the Characters section
The name "|" is reserved syntax of the metalanguage.
The reserved words are "..", "=", "≠", "|", "or", "not", "forall".
Error BadName
""", """
Characters: a, or, =, |
"""); }
  @Test void ambiguous(){ fail("""
In file: a.design

001| NonTerminals: e, en
   |                  ^^

While inspecting the declaration of "en"
The name "en" is also the nonterminal "e" with index "n".
The nonterminal "e" is declared in "a.design" line 1, and an index is an integer or one of "n", "m", "k", "i", "j".
Error AmbiguousName

In file: a.design

003| Characters: e1, in
   |             ^^

While inspecting the declaration of "e1"
The name "e1" is also the nonterminal "e" with index "1".
The nonterminal "e" is declared in "a.design" line 1, and an index is an integer or one of "n", "m", "k", "i", "j".
Error AmbiguousName

In file: a.design

003| Characters: e1, in
   |                 ^^

While inspecting the declaration of "in"
The name "in" is also the nonterminal "i" with index "n".
The nonterminal "i" is declared in the common preface, and an index is an integer or one of "n", "m", "k", "i", "j".
The "in" of "Grammar:" and "Well formedness:" lines needs no declaration.
Error AmbiguousName
""", """
NonTerminals: e, en

Characters: e1, in
"""); }
  @Test void namesBad(){ fail("""
In file: a.design

001| Characters: a b, "a", 12, , _a, a..b
   |             ^^^

While inspecting the Characters section
The name "a b" contains a space.
Commas separate the names.
Error BadName

In file: a.design

001| Characters: a b, "a", 12, , _a, a..b
   |                  ^^^

While inspecting the Characters section
The name `"a"` is a string literal.
Every string literal is already a character, with no declaration.
Error BadName

In file: a.design

001| Characters: a b, "a", 12, , _a, a..b
   |                       ^^

While inspecting the Characters section
The name "12" is an integer.
Every integer is already a character, with no declaration.
Error BadName

In file: a.design

001| Characters: a b, "a", 12, , _a, a..b
   |                          ^

While inspecting the Characters section
A name is empty.
Here "," separates the names; the character "," is already declared in the common preface.
Error BadName

In file: a.design

001| Characters: a b, "a", 12, , _a, a..b
   |                             ^^

While inspecting the Characters section
The name "_a" starts with an underscore.
A leading underscore is reserved for wildcards, as in "_Symbol".
Error BadName

In file: a.design

001| Characters: a b, "a", 12, , _a, a..b
   |                                 ^^^^

While inspecting the Characters section
The name "a..b" contains "..", the reserved sequence notation.
Error BadName

In file: a.design

003| NonTerminals: a1, a+b
   |               ^^

While inspecting the NonTerminals section
The name "a1" ends with a digit.
A digit after a nonterminal is the index of a metavariable.
Error BadName

In file: a.design

003| NonTerminals: a1, a+b
   |                   ^^^

While inspecting the NonTerminals section
The name "a+b" is not made of letters, digits and underscores.
The name of a nonterminal must be made only of letters, digits and underscores.
Error BadName
""", """
Characters: a b, "a", 12, , _a, a..b

NonTerminals: a1, a+b
"""); }
}
