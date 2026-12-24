package parser;

import org.junit.jupiter.api.Test;

public final class NamesTest extends testUtils.DesignTestBase{
  @Test void dup(){ fail("""
In file: a.design

001| Characters: a, b, a
   |                   ^

While inspecting the Characters section
The name "a" is already declared as a character in "a.design" line 1.
A name is declared only once in the whole design.
Error AlreadyDeclared
""", """
Characters: a, b, a
"""); }
  @Test void dupPreface(){ fail("""
In file: a.design

001| Characters: a, holds
   |                ^^^^^

While inspecting the Characters section
The name "holds" is already declared as a character in the common preface, which is part of every design.
A name is declared only once in the whole design.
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
A name is declared only once in the whole design.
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

003| Characters: e1, in
   |             ^^

While inspecting the declaration of "e1"
The name "e1" is also a metavariable of the nonterminal "e".
A nonterminal followed by an index is a metavariable, and "n", "m", "k", "i", "j" are indexes.
Error AmbiguousName

In file: a.design

003| Characters: e1, in
   |                 ^^

While inspecting the declaration of "in"
The name "in" is also a metavariable of the nonterminal "i".
A nonterminal followed by an index is a metavariable, and "n", "m", "k", "i", "j" are indexes.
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
The name `"a"` contains a quote.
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
A comma separates two names.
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
The name "a+b" contains a symbol.
The name of a nonterminal is made of letters, digits and underscores.
Error BadName
""", """
Characters: a b, "a", 12, , _a, a..b

NonTerminals: a1, a+b
"""); }
}
