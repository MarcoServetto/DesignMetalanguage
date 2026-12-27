package forms;

import org.junit.jupiter.api.Test;

public final class PrintDesugaredTest extends testUtils.FormsTestBase{
  @Test void replacementOnTheLeftAndOnTheRight(){ desugared("""
Characters: ×

Signature: ℤ1 × ℤ2 ≝ ℤ3

Notation: ℤ' × ℤ2 ≝ ℤ'' where:
- ℤ1 × ℤ2 ≡ ℤ3
- ℤ1 + 1 ≡ ℤ'
- ℤ2 + ℤ3 ≡ ℤ''
""", """
Characters: ×

Signature: ℤ1 × ℤ2 ≝ ℤ3

Notation: ℤ1 + 1 × ℤ2 ≝ ℤ2 + ℤ3 where:
- ℤ1 × ℤ2 ≡ ℤ3
"""); }
  @Test void forallIsASequence(){ desugared("""
Characters: small

Signature: small(Set) holds

Notation: small(Set) holds where:
- Set = {ℤ1 ,.., ℤn}
- ℤ1 < 10 holds
- ..
- ℤn < 10 holds
""", """
Characters: small

Signature: small(Set) holds

Notation: small(Set) holds where:
- forall ℤ ∈ Set, ℤ < 10 holds
"""); }
  @Test void oneNotationForEachAlternative(){ desugared("""
Characters: near,far

Signature: near(ℤ) holds

//about
Notation: near(ℤ) holds where: //twice
- ℤ = 1
- ℤ < 5 holds //limit

Notation: near(ℤ) holds where:
- ℤ = 1
- ℤ < 6 holds //limit

Notation: near(ℤ) holds where:
- ℤ = 2
- ℤ < 5 holds //limit

Notation: near(ℤ) holds where:
- ℤ = 2
- ℤ < 6 holds //limit
""", """
Characters: near,far

Signature: near(ℤ) holds

//about
Notation: near(ℤ) holds where: //twice
- ℤ = 1 or ℤ = 2
- ℤ < 5 holds or ℤ < 6 holds //limit
"""); }
  @Test void wildcardsAreNewMetavariables(){ desugared("""
Characters: pair,first

Signature: first(Symbol) ≝ Symbol'

Notation: first(pair(Symbol,Symbol')) ≝ Symbol
""", """
Characters: pair,first

Signature: first(Symbol) ≝ Symbol'

Notation: first(pair(Symbol,_Symbol)) ≝ Symbol
"""); }
  @Test void grammarsAreSignatures(){ desugared("""
Characters: λ,.,duplicate

NonTerminals: e,x,xs

Grammar:
a,b in x

Signature e: Character1 .. Charactern

Notation: x

Notation: λ xs.e. where:
- not(duplicate(xs) holds)

Notation: e(e1 .. en)

Signature xs: Character1 .. Charactern

Notation: x1 .. xn

Signature: duplicate(xs) holds

Notation: duplicate(xs x xs' x xs'') holds
""", """
Characters: λ,.,duplicate

NonTerminals: e,x,xs

Grammar:
a,b in x
e ::= x | λ xs.e. | e(e1 .. en)
xs ::= x1 .. xn

Signature: duplicate(xs) holds

Notation: duplicate(xs x xs' x xs'') holds

Well formedness:
in e ::= λ xs.e. : not(duplicate(xs) holds)
"""); }
  @Test void requireIsAnActionAndAfterLines(){ desugared("""
Characters: hasSize

Terminology Str hasSize ℕ:
A fact ℕ = 1

Story:
A fact Str hasSize ℕ
A fact Str hasSize ℕ'
B action $none
C after ℕ = ℕ' //one size
C after ℕ ≠ 7
""", """
Characters: hasSize

Terminology Str hasSize ℕ:
A fact ℕ = 1

Story:
A fact Str hasSize ℕ
A fact Str hasSize ℕ'
B require ℕ = ℕ' //one size
B require ℕ ≠ 7
"""); }
  @Test void propagateIsOneDefineForEachError(){ desugared("""
Characters: $readFile,$writeFile,$copy,missing

Modules: fs

Todo: fs$readFile(Str) returns Str'

Todo: fs$readFile(Str) throws Symbol

Todo: fs$writeFile(Str,Str') returns done

Todo: fs$writeFile(Str,Str') throws Symbol

Define fs$copy(Str,Str') returns done:
A action fs$readFile(Str) returns Str''
B action fs$writeFile(Str',Str'') returns done

Define fs$copy(Str,Str') throws Symbol:
A action fs$readFile(Str) throws Symbol

Define fs$copy(Str,Str') throws missing:
A fact not(hasOutcome(fs$readFile(Str)))

Define fs$copy(Str,Str') throws Symbol':
A action fs$readFile(Str) returns Str''
B action fs$writeFile(Str',Str'') throws Symbol'
""", """
Characters: $readFile,$writeFile,$copy,missing

Modules: fs

Todo: fs$readFile(Str) returns Str'

Todo: fs$readFile(Str) throws Symbol

Todo: fs$writeFile(Str,Str') returns done

Todo: fs$writeFile(Str,Str') throws Symbol

Define fs$copy(Str,Str') returns done:
A action propagate[missing] fs$readFile(Str) returns Str''
B action propagate fs$writeFile(Str',Str'') returns done
"""); }
  @Test void actionRequireIsTwoStories(){ desugared("""
Characters: $readFile,$writeFile,$copy,missing

Modules: fs

Todo: fs$readFile(Str) returns Str'

Todo: fs$readFile(Str) throws Symbol

Todo: fs$writeFile(Str,Str') returns done

Todo: fs$writeFile(Str,Str') throws Symbol

Story:
A fact not(hasOutcome(fs$readFile("a")))
B action fs$writeFile("a","") returns done
C after fs$readFile("a") returns ""

Story:
A fact not(hasOutcome(fs$readFile("a")))
B action $none
C after fs$writeFile("a","") returns done
""", """
Characters: $readFile,$writeFile,$copy,missing

Modules: fs

Todo: fs$readFile(Str) returns Str'

Todo: fs$readFile(Str) throws Symbol

Todo: fs$writeFile(Str,Str') returns done

Todo: fs$writeFile(Str,Str') throws Symbol

Story:
A fact not(hasOutcome(fs$readFile("a")))
B action require fs$writeFile("a","") returns done
C after fs$readFile("a") returns ""
"""); }
  @Test void actionRequireWithANewMetavariableAsOutcome(){ desugared("""
Modules: user,fs

Characters: $choose,$pick,$names,$count,$first,$at,$len,size,pair

NonTerminals: xs

Signature xs: Character1 .. Charactern

Notation: [Str1 .. Strn]

Signature: size(xs) ≝ ℕ

Notation: size([Str1 .. Strn]) ≝ n

Todo: user$choose([Str1 .. Strn]) returns Str

Todo: user$pick returns Str

Todo: fs$names returns [Str1 .. Strn]

Todo: fs$count returns n

Todo: fs$first(Str) returns pair(Str',ℕ)

Todo: fs$at(ℕ) returns pair(Str,ℕ')

Todo: fs$len(Str) returns ℕ

Characters: chooseReturns

Terminology chooseReturns([Str1 .. Strn]):
A fact user$choose([Str1 .. Strn]) returns Strk

Story: //one of the arguments
A action user$choose([Str1 .. Strn]) returns Strk

Story:
A action $none
B after chooseReturns([Str1 .. Strn])

Characters: pickReturns

Terminology pickReturns([Str1 .. Strn]):
A fact user$pick returns Strk

Story: //one of the names
A fact fs$names returns [Str1 .. Strn]
B action user$pick returns Strk

Story:
A fact fs$names returns [Str1 .. Strn]
B action $none
C after pickReturns([Str1 .. Strn])

Characters: pick2Returns

Terminology pick2Returns([Str1 .. Strn]):
A fact user$pick returns Str2

Story: //the second name
A fact fs$names returns [Str1 .. Strn]
B action user$pick returns Str2

Story:
A fact fs$names returns [Str1 .. Strn]
B action $none
C after pick2Returns([Str1 .. Strn])

Characters: namesReturns

Terminology namesReturns(n):
A fact fs$names returns [Str1 .. Strn]

Story: //the length is known
A fact fs$count returns n
B action fs$names returns [Str1 .. Strn]

Story:
A fact fs$count returns n
B action $none
C after namesReturns(n)

Characters: firstReturns

Terminology firstReturns(Str):
A fact fs$first(Str) returns pair(Str',1)

Story: //the wildcard before the outcome is not new
A action fs$first(Str) returns pair(Str',1)

Story:
A action $none
B after firstReturns(Str)

Characters: first2Returns

Terminology first2Returns(Str):
A fact fs$first(Str) returns pair(Str,ℕ)

Story: //only the number is new
A action fs$first(Str) returns pair(Str,ℕ)

Story:
A action $none
B after first2Returns(Str)

Story: //nothing is new
A fact fs$names returns xs
A fact size(xs) ≡ ℕ
B action fs$len("a") returns ℕ

Characters: existsSize

Terminology existsSize(xs):
A fact size(xs) ≡ ℕ
A fact fs$len("a") returns ℕ

Story:
A fact fs$names returns xs
B action $none
C after existsSize(xs)

Characters: lenReturns

Terminology lenReturns:
A fact size(xs) ≡ ℕ
A fact fs$len("a") returns ℕ

Story: //the replaced text is new
A fact size(xs) ≡ ℕ
B action fs$len("a") returns ℕ

Story:
A action $none
B after lenReturns

Characters: $withSize

Define $withSize(xs) returns Symbol:
A fact size(xs) ≡ ℕ'
B action fs$at(ℕ') returns Symbol

Characters: withSizeReturns

Terminology withSizeReturns(xs):
A fact $withSize(xs) returns pair(Str,ℕ)

Story: //a replacement before the outcome
A action $withSize(xs) returns pair(Str,ℕ)

Story:
A action $none
B after withSizeReturns(xs)

Characters: countReturns

Terminology countReturns:
A fact fs$count returns n

Characters: names2Returns

Terminology names2Returns(n):
A fact fs$names returns [Str1 .. Strn]

Story: //two outcomes
A action fs$count returns n
B action fs$names returns [Str1 .. Strn]
C action user$choose([Str1 .. Strn]) returns Strn

Story:
A action fs$count returns n
B action fs$names returns [Str1 .. Strn]
C action $none
D after user$choose([Str1 .. Strn]) returns Strn

Story:
A action fs$count returns n
B action $none
C after names2Returns(n)

Story:
A action $none
B after countReturns
""", """
Modules: user,fs

Characters: $choose,$pick,$names,$count,$first,$at,$len,size,pair

NonTerminals: xs

Grammar:
xs ::= [Str1 .. Strn]

Signature: size(xs) ≝ ℕ

Notation: size([Str1 .. Strn]) ≝ n

Todo: user$choose([Str1 .. Strn]) returns Str

Todo: user$pick returns Str

Todo: fs$names returns [Str1 .. Strn]

Todo: fs$count returns n

Todo: fs$first(Str) returns pair(Str',ℕ)

Todo: fs$at(ℕ) returns pair(Str,ℕ')

Todo: fs$len(Str) returns ℕ

Story: //one of the arguments
A action require user$choose([Str1 .. Strn]) returns Strk

Story: //one of the names
A fact fs$names returns [Str1 .. Strn]
B action require user$pick returns Strk

Story: //the second name
A fact fs$names returns [Str1 .. Strn]
B action require user$pick returns Str2

Story: //the length is known
A fact fs$count returns n
B action require fs$names returns [Str1 .. Strn]

Story: //the wildcard before the outcome is not new
A action require fs$first(_Str) returns pair(_Str,1)

Story: //only the number is new
A action require fs$first(Str) returns pair(Str,ℕ)

Story: //nothing is new
A fact fs$names returns xs
B action require fs$len("a") returns size(xs)

Story: //the replaced text is new
A action require fs$len("a") returns size(xs)

Story: //a replacement before the outcome
A action require fs$at(size(xs)) returns pair(Str,ℕ)

Story: //two outcomes
A action require fs$count returns n
B action require fs$names returns [Str1 .. Strn]
C action require user$choose([Str1 .. Strn]) returns Strn
"""); }
  @Test void actionRequireWithSequencesIndexesAndAcceptStories(){ desugared("""
Modules: u

Characters: $ask,$move,.list,$count,moved

Todo: u.list returns [Str1 .. Strn]

Todo: u$count returns n

Todo: u$move(Str) returns moved([Str1 .. Strn],ℕ)

Todo: u$ask returns Str

Todo: u$ask throws Symbol

Characters: moveReturns

Terminology moveReturns(Strn,[Str1 .. Strn]):
A fact u$move(Strn) returns moved([Str1 .. Strn],ℕ)

Story: //the last one, and a new number
A fact u.list returns [Str1 .. Strn]
B action u$move(Strn) returns moved([Str1 .. Strn],ℕ)

Story:
A fact u.list returns [Str1 .. Strn]
B action $none
C after moveReturns(Strn,[Str1 .. Strn])

Characters: askReturns

Terminology askReturns(n,[Str1 .. Strn]):
A fact u$ask returns Str(n-k)

Story: //the new index has a known part
A fact u.list returns [Str1 .. Strn]
B action u$ask returns Str(n-k)

Story:
A fact u.list returns [Str1 .. Strn]
B action $none
C after askReturns(n,[Str1 .. Strn])

Characters: askThrows

Terminology askThrows:
A fact u$ask throws Str

Aim Story:
A action u$ask returns "a"

Aim Story:
A action $none
B after u$ask returns "a"

Accept Story: //any error
A action u$ask throws Str

Accept Story:
A action $none
B after askThrows
""", """
Modules: u

Characters: $ask, $move, .list, $count, moved

Todo: u.list returns [Str1 .. Strn]

Todo: u$count returns n

Todo: u$move(Str) returns moved([Str1 .. Strn],ℕ)

Todo: u$ask returns Str

Todo: u$ask throws Symbol

Story: //the last one, and a new number
A fact u.list returns [Str1 .. Strn]
B action require u$move(Strn) returns moved([Str1 .. Strn],ℕ)

Story: //the new index has a known part
A fact u.list returns [Str1 .. Strn]
B action require u$ask returns Str(n-k)

Aim Story:
A action require u$ask returns "a"

Accept Story: //any error
A action require u$ask throws _Str
"""); }
  @Test void duringWithRequire(){ desugared("""
Modules: fs

Characters: $save,saved

Todo: fs$save(Str) returns done

Todo: fs saved Str

Story:
A fact fs saved "a"
B action fs$save("a") returns done
//about the dialog
B during: The user is shown a dialog, and accepts.
B during: The dialog closes.
C action $none
D after fs saved "a"
E action fs$save("b") returns done
E during: The user accepts.
F action fs$save("c") returns done
F during: The user is shown "c" //twice
G after fs saved "c"

Story:
A fact fs saved "a"
B action fs$save("a") returns done
B during: The user is shown a dialog, and accepts.
B during: The dialog closes.
C action $none
D after fs saved "a"
E action fs$save("b") returns done
E during: The user accepts.
F action $none
G after fs$save("c") returns done

Story:
A fact fs saved "a"
B action fs$save("a") returns done
B during: The user is shown a dialog, and accepts.
B during: The dialog closes.
C action $none
D after fs saved "a"
E action $none
F after fs$save("b") returns done
""", """
Modules: fs

Characters: $save,saved

Todo: fs$save(Str) returns done

Todo: fs saved Str

Story:
A fact fs saved "a"
B action fs$save("a") returns done
//about the dialog
B during: The user is shown a dialog, and accepts.
B during: The dialog closes.
C require fs saved "a"
D action require fs$save("b") returns done
D during: The user accepts.
E action require fs$save("c") returns done
E during: The user is shown "c" //twice
F after fs saved "c"
"""); }
  @Test void duringWithPropagate(){ desugared("""
Characters: $readFile,$writeFile,$copy,missing

Modules: fs

Todo: fs$readFile(Str) returns Str'

Todo: fs$readFile(Str) throws Symbol

Todo: fs$writeFile(Str,Str') returns done

Todo: fs$writeFile(Str,Str') throws Symbol

Define fs$copy(Str,Str') returns done:
A action fs$readFile(Str) returns Str''
A during: The light is on.
B action fs$writeFile(Str',Str'') returns done
B during: The light blinks.

Define fs$copy(Str,Str') throws Symbol:
A action fs$readFile(Str) throws Symbol

Define fs$copy(Str,Str') throws missing:
A fact not(hasOutcome(fs$readFile(Str)))

Define fs$copy(Str,Str') throws Symbol':
A action fs$readFile(Str) returns Str''
A during: The light is on.
B action fs$writeFile(Str',Str'') throws Symbol'
""", """
Characters: $readFile,$writeFile,$copy,missing

Modules: fs

Todo: fs$readFile(Str) returns Str'

Todo: fs$readFile(Str) throws Symbol

Todo: fs$writeFile(Str,Str') returns done

Todo: fs$writeFile(Str,Str') throws Symbol

Define fs$copy(Str,Str') returns done:
A action propagate[missing] fs$readFile(Str) returns Str''
A during: The light is on.
B action propagate fs$writeFile(Str',Str'') returns done
B during: The light blinks.
"""); }
  @Test void duringWithAReplacementInTheAction(){ desugared("""
Modules: fs

Characters: $save

Todo: fs$save(ℕ) returns done

Characters: $withResult

Define $withResult returns Symbol:
A fact 1 + 1 ≡ ℕ
B action fs$save(ℕ) returns Symbol

Story:
A action $withResult returns done
A during: The user waits.
""", """
Modules: fs

Characters: $save

Todo: fs$save(ℕ) returns done

Story:
A action fs$save(1 + 1) returns done
A during: The user waits.
"""); }
}
