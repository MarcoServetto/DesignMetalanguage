package message;

import static message.Message.disp;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import model.Block;
import model.Kind;
import model.Line;
import model.Section.Step;
import model.Slice;
import model.Table;
import model.Table.Declared;
import model.Token;

public final class Err{
  private static final String declareRule= "Characters, nonterminals and modules are declared by \"Characters:\", \"NonTerminals:\" and \"Modules:\" sections.";
  private static final String englishRule= "English is accepted only in comments, \"Axiom:\" and \"Implementation notes:\".";
  private static final String quoteRule= "A string literal starts and ends with the character `\"`.";
  private static final String apostropheRule= "The apostrophes of a metavariable are the character \"'\".";
  private static final String andRule= "There is no conjunction: each condition is on its own line, and all of them have to hold.";
  private static final Map<String,String> special= Map.ofEntries(
    Map.entry("::=", "\"::=\" is syntax only after the first nonterminal of a \"Grammar:\" or \"Well formedness:\" line.\nInside a text, \"::=\" is a character like any other, and \"Characters:\" sections declare characters."),
    Map.entry(":", "\":\" is syntax only in headers and \"Well formedness:\" lines.\nInside a text, \":\" is a character like any other, and \"Characters:\" sections declare characters."),
    Map.entry("where:", "\"where:\" is syntax only at the end of the first line of a \"Notation:\"."),
    Map.entry("where", "The premises of a \"Notation:\" are introduced by \"where:\", with the colon."),
    Map.entry("\\", "\"\\\" is syntax only at the end of a \"Grammar:\" line, after a space: the definition continues on the next line."),
    Map.entry("and", andRule), Map.entry("∧", andRule), Map.entry("&&", andRule),
    Map.entry("’", apostropheRule), Map.entry("‘", apostropheRule), Map.entry("′", apostropheRule), Map.entry("“", quoteRule), Map.entry("”", quoteRule));
  private static final Map<String,String> reservedUse= Map.of(
    "=", "\"=\" is reserved: it compares two whole texts in a premise, a \"Well formedness:\" condition or a \"fact\", \"after\" or \"require\" line.\nThe character for definitional equality is \"≝\", and the string literal `\"=\"` is another character.",
    "≠", "\"≠\" is reserved: it compares two whole texts in a premise, a \"Well formedness:\" condition or a \"fact\", \"after\" or \"require\" line.",
    "|", "\"|\" is reserved: it separates the whole alternatives of a \"Grammar:\" line.\nThe string literal `\"|\"` is another character.",
    "or", "\"or\" is reserved: it separates the whole alternatives of a premise or of a \"Well formedness:\" condition.",
    "not", "\"not\" is reserved: a condition \"not(text)\", \"not(text = text)\" or \"not(text ≠ text)\" starts with it, in a premise, a \"Well formedness:\" condition or a \"fact\", \"after\" or \"require\" line.",
    "forall", "\"forall\" is reserved: it is the first word of a premise or of a \"Well formedness:\" condition.");
  private static String reservedUse(Token t){ return reservedUse.get(t instanceof Token.Seq s ? s.separator() : t.text()); }
  public static final String noName= "is empty.\nHere \",\" separates the names; the character \",\" is already declared in the common preface.";
  public static final String nameWithSpace= "contains a space.\nCommas separate the names.";
  public static final String nameIsString= "is a string literal.\nEvery string literal is already a character, with no declaration.";
  public static final String nameWithQuote= "contains a quote.\nA quote always starts or ends a string literal.";
  public static final String nameIsInteger= "is an integer.\nEvery integer is already a character, with no declaration.";
  public static final String nameReserved= "is reserved syntax of the metalanguage.\nThe reserved words are \"..\", \"=\", \"≠\", \"|\", \"or\", \"not\", \"forall\".";
  public static final String nameWithDots= "contains \"..\", the reserved sequence notation.";
  public static final String nameIsWildcard= "starts with an underscore.\nA leading underscore is reserved for wildcards, as in \"_Symbol\".";
  public static final String nonTerminalWithDigit= "ends with a digit.\nA digit after a nonterminal is the index of a metavariable.";
  public static final String nonTerminalWithSymbol= "is not made of letters, digits and underscores.\nThe name of a nonterminal must be made only of letters, digits and underscores.";
  private static String quoted(List<Token> ts){ return disp(wide(ts.getLast().at(), ts.getFirst().at(), ts.getLast().at()).text()); }
  private static DesignError of(Code code, Slice at, String msg){ return new DesignError(code, at, msg); }
  private static Slice wide(Slice at, Slice first, Slice last){ return first.line() == at.line() && last.line() == at.line() ? first.upTo(last) : at; }
  //characters
  public static DesignError invisible(Slice at){
    var c= at.text().codePointAt(0);
    return of(Code.InvisibleCharacter, at,
      "This line contains the invisible character U+%04X%s.\nSpace and new line are the only invisible characters of a design.".formatted(c, Optional.ofNullable(Character.getName(c)).map(n -> " "+disp(n)).orElse("")));
  }
  public static DesignError unclosedString(Slice at){
    return of(Code.UnclosedString, at, "The string literal starting here is not closed on this line.\nA string literal ends at the next `\"`; there are no escape sequences.");
  }
  public static DesignError singleQuote(Slice at){ return of(Code.Undeclared, at, "This \"'\" does not follow a nonterminal.\n"+quoteRule); }
  //sections
  public static DesignError missingEmptyLine(Slice header){
    return of(Code.MissingEmptyLine, header, "This header is inside another section.\nAn empty line must separate two sections.");
  }
  private static String headerProblem(String t){
    if (t.startsWith("- ")){ return "It looks like a premise, and premises must directly follow the first line of their \"Notation:\"."; }
    if (t.matches("[A-Z] (invariant fact|fact|action|during|after|require|\\.\\.).*|Rejected because.*")){ return "It looks like a line of a Story, and these lines must directly follow the header of their section."; }
    if (t.startsWith("|")){ return "It looks like an alternative of a \"Grammar:\" line, and alternatives must directly follow that line."; }
    if (t.matches("[^\"]*::=.*") || t.replaceAll(", +", ",").matches("[^ ]+ in [^ ]+")){ return "It looks like a line of a \"Grammar:\" or \"Well formedness:\" section, and these lines must directly follow the header."; }
    var kinds= Stream.of(Kind.values()).filter(k -> k != Kind.Comments).toList();
    var started= kinds.stream().filter(k -> t.startsWith(k.keyword+" ")).reduce((_, b) -> b);
    var near= NameSuggester.best(t.split(":", 2)[0], kinds.stream().map(k -> k.keyword).toList()).flatMap(n -> kinds.stream().filter(k -> k.keyword.equals(n)).findFirst());
    if (near.isPresent() && !near.equals(started)){ return "Did you mean "+disp(near.get().form())+" ?"; }
    if (started.isPresent()){ return headerForm(started.get()); }
    return t.contains(":") ? "The headers are "+disp(kinds.stream().map(Kind::form).toList())+"." : "Text outside of sections must be a comment, starting with \"//\".";
  }
  public static DesignError unknownHeader(Slice line){
    return of(Code.UnknownHeader, line, "This line starts a section, but it is not a header.\n"+headerProblem(line.text()));
  }
  private static String headerForm(Kind k){
    if (k.content == Kind.Content.Head){ return "The header "+disp(k.form())+" must end with the colon; the stages start on the next line."; }
    if (k == Kind.Signature){ return "The header is either \"Signature:\" or \"Signature X:\", with \"X\" a declared nonterminal."; }
    return "The word "+disp(k.keyword)+" must be directly followed by the colon.";
  }
  public static DesignError missingHead(Block b){
    return of(Code.HeaderShape, b.head().code(), "The header of a %s section must contain the text it defines, as in %s.".formatted(disp(b.kind().keyword), disp(b.kind().form())));
  }
  public static DesignError contentAfterHeader(Block b){
    return of(Code.HeaderShape, b.content(), "A text follows the header %s on the same line.\nThe content of this section must start on the next line.".formatted(disp(b.kind().form())));
  }
  public static DesignError noContentAfterHeader(Block b){
    return of(Code.MissingContent, b.head().code(), "No text follows the header %s on the same line.\nThe text of this section must start on the line of the header.".formatted(disp(b.kind().form())));
  }
  public static DesignError linesAfterHeader(Block b){
    var list= b.kind().content == Kind.Content.List ? "\nMany sections of the same kind can declare names." : "";
    return of(Code.UnexpectedLine, b.lines().getFirst().code(), "A %s section must have a single line, and an empty line must separate two sections.".formatted(disp(b.kind().form()))+list);
  }
  public static DesignError noLines(Block b){
    return of(Code.MissingContent, b.head().code(), "This %s section has no content.\nThe content must directly follow the header, with no empty line between them.".formatted(disp(b.kind().form())));
  }
  public static DesignError misplaced(Block b, Optional<Block> before){
    var previous= before.map(p -> "This section follows the "+disp(p.kind().form())+" section at line "+(p.head().code().line() + 1)+".").orElse("This is the first section of the file.");
    var rule= b.kind().leader() == Kind.Signature ? "A \"Notation:\" must directly follow its \"Signature:\", or another \"Notation:\" of the same Signature."
      : "An \"Accept Story:\" must directly follow its \"Aim Story:\", or another \"Accept Story:\" of the same Aim Story.";
    var move= before.filter(p -> p.kind().content == Kind.Content.List).map(p -> "\nMove the "+disp(p.kind().form())+" section above the "+disp(b.kind().leader().form())+".").orElse("");
    return of(Code.MisplacedSection, b.head().code(), previous+"\n"+rule+move);
  }
  //names
  public static DesignError badName(Slice at, String problem){
    return of(Code.BadName, at, (at.isEmpty() ? "A name " : "The name "+disp(at.text())+" ")+problem);
  }
  public static DesignError alreadyDeclared(Slice at, Declared old, String rule){
    return of(Code.AlreadyDeclared, at, "The name %s is already declared as a %s in %s line %s.\nA name can be declared only once in the whole design.".formatted(
      disp(at.text()), old.role().name().toLowerCase(Locale.ROOT), disp(old.at().source().name()), old.at().line() + 1)+rule);
  }
  public static DesignError alreadyPredefined(List<Slice> names, String rule){
    var all= disp(names.stream().map(Slice::text).toList());
    var are= names.size() == 1 ? "The name "+all+" is" : "The names "+all+" are";
    return of(Code.AlreadyDeclared, names.getFirst(), are+" already declared in the common preface, which is part of every design."+rule);
  }
  public static DesignError ambiguousName(Slice at, Declared nonTerminal, String name){
    var index= at.text().substring(name.length()).replace("'", "");
    var where= nonTerminal.at().predefined() ? "in the common preface" : "in "+disp(nonTerminal.at().source().name())+" line "+(nonTerminal.at().line() + 1);
    var what= index.isEmpty() ? "with apostrophes" : "with index "+disp(index);
    return of(Code.AmbiguousName, at, "The name %s is also the nonterminal %s %s.\nThe nonterminal %s is declared %s, and an index is an integer or one of \"n\", \"m\", \"k\", \"i\", \"j\".".formatted(disp(at.text()), disp(name), what, disp(name), where)
      +(at.text().equals("in") ? "\nThe \"in\" of \"Grammar:\" and \"Well formedness:\" lines needs no declaration." : ""))
      .inside("the declaration of "+disp(at.text()), at);
  }
  public static DesignError notANonTerminal(Slice at, Collection<String> all){
    var hint= NameSuggester.didYouMean(at.text(), all);
    return of(Code.Undeclared, at, "%s is not a declared nonterminal.".formatted(disp(at.text()))
      +(hint.isEmpty() ? "\nThis must be a single name declared by a \"NonTerminals:\" section, with no apostrophes and no index." : hint));
  }
  public static DesignError undeclared(Slice at, List<String> candidates, boolean english){
    var text= at.text();
    if (special.containsKey(text)){ return of(Code.Undeclared, at, disp(text)+" is not declared.\n"+special.get(text)); }
    var hint= NameSuggester.didYouMean(text, candidates);
    return of(Code.Undeclared, at, disp(text)+" is not declared."+(hint.isEmpty() ? "\n"+declareRule+(english ? "\n"+englishRule : "") : hint));
  }
  public static DesignError partlyDeclared(Slice word, Slice rest, List<String> read, List<String> candidates){
    return new DesignError(Code.Undeclared, rest, word, "%s is not declared.\nIt is read as %s followed by %s, which is not declared.".formatted(
      disp(word.text()), disp(read), disp(rest.text()))+NameSuggester.didYouMean(word.text(), candidates));
  }
  public static DesignError apostrophe(Slice at, Token before){
    var why= switch(before){
      case Token.Meta m -> "In a metavariable the apostrophes come before the index, as in "+disp(new Token.Meta(m.nonTerminal(), m.primes() + 1, m.index(), at).text())+".";
      case Token.Wild w -> disp(w.text())+" is a wildcard, and only a metavariable can have apostrophes, as in "+disp(w.nonTerminal()+"'")+".";
      default -> disp(before.text())+" is a character, and only a metavariable can have apostrophes.";
    };
    return of(Code.Undeclared, at, "This apostrophe is not part of a metavariable.\n"+why);
  }
  public static DesignError escapedQuote(Slice at, Slice string){
    return new DesignError(Code.Undeclared, at, string.upTo(at), "%s is outside the string literal %s.\nA string literal ends at the next `\"`; there are no escape sequences.".formatted(disp(at.text()), disp(string.text())));
  }
  public static DesignError badWildcard(Slice at, Collection<String> nonTerminals){
    var name= at.text().substring(1);
    return of(Code.Undeclared, at, "%s is a wildcard for the nonterminal %s, which is not declared.".formatted(disp(at.text()), disp(name))+NameSuggester.didYouMean(name, nonTerminals));
  }
  //conditions
  public static DesignError reservedInText(Token t){ return of(Code.ReservedSyntax, t.at(), "This text contains "+disp(t.text())+".\n"+reservedUse(t)); }
  public static DesignError emptyText(Slice at){ return of(Code.MissingContent, at, "A text is missing here."); }
  public static DesignError missingAlternative(Token or){ return of(Code.BadPremise, or.at(), "An alternative is missing next to this "+disp(or.text())+"."); }
  public static DesignError missingSide(Token t){ return of(Code.BadPremise, t.at(), "%s compares two texts, but there is a text only on one side.".formatted(disp(t.text()))); }
  public static DesignError badForall(List<Token> ts, int i, String expected){
    var end= i >= ts.size();
    var at= end ? ts.getLast().at() : ts.get(i).at();
    return new DesignError(Code.BadPremise, at, ts.getFirst().at().upTo(ts.getLast().at()), "The form of this premise must be \"forall X ∈ Set, condition\".\nExpected: %s.\nFound: %s.".formatted(expected, end ? "the end of the line" : disp(ts.get(i).text())));
  }
  public static DesignError badForall(Slice line){ return of(Code.BadPremise, line, "This premise does not have the form \"forall X ∈ Set, condition\"."); }
  public static DesignError badNot(List<Token> ts){
    return new DesignError(Code.BadPremise, ts.getFirst().at(), ts.getFirst().at().upTo(ts.getLast().at()), "This condition does not have the form \"not(text)\", \"not(text = text)\" or \"not(text ≠ text)\".\n\"(\" must directly follow \"not\", and its \")\" must be the end of the condition.");
  }
  public static DesignError secondComparison(Token t){
    return of(Code.BadPremise, t.at(), "This condition contains a second %s.\nA condition compares two texts with a single \"=\" or \"≠\".".formatted(disp(t.text())));
  }
  public static DesignError insideBrackets(Token t){
    return of(Code.ReservedSyntax, t.at(), "This %s is inside brackets.\n%s".formatted(disp(t.text()), reservedUse(t)));
  }
  public static DesignError notAPremise(Slice line){
    return of(Code.UnexpectedLine, line, "This line is inside a \"Notation:\" section, but it does not start with \"- \".\nEvery line after the first must be a premise starting with \"- \".");
  }
  public static DesignError whereWithoutPremises(Slice at){
    return of(Code.MissingContent, at, "No premise follows this \"where:\".\nThe premises must directly follow, one for each line, starting with \"- \".");
  }
  public static DesignError premisesWithoutWhere(Slice conclusion, Slice premise){
    return of(Code.BadPremise, conclusion, "This line does not end with \"where:\", but line "+(premise.line() + 1)+" follows it in the same section.\nA conclusion with premises must end with \"where:\", with the colon.");
  }
  //grammar
  public static DesignError badGrammarLine(Slice line){
    return of(Code.BadGrammarLine, line, "This line is neither a definition \"X ::= text | text\" nor a list of names \"a,b,c in X\".\nA definition continues on the next line only when its line ends with a space and \"\\\".");
  }
  public static DesignError missingBackslash(Line line, Optional<Line> before){
    var why= before.isEmpty() ? "no definition \"X ::= text\" comes before it."
      : before.get().comment().endsWith("\\") ? "the \"\\\" at the end of line "+(before.get().code().line() + 1)+" is inside a comment."
      : "the line before does not end with \" \\\".";
    return of(Code.BadGrammarLine, line.code().sub(0, 1), "This line starts with \"|\" to continue a definition, but "+why+"\nA definition continues on the next line only when its line ends with a space and \"\\\".");
  }
  public static DesignError extraBackslash(Line line){
    return of(Code.BadGrammarLine, line.code(), "This line contains \"::=\", but the line before ends with \"\\\", so this line continues the definition before.");
  }
  public static DesignError danglingBackslash(Line line){
    return of(Code.BadGrammarLine, line.code().sub(line.code().size() - 1), "This \"\\\" continues the definition on the next line, but no line of this section follows.");
  }
  public static DesignError emptyAlternative(Slice near, String side){
    return of(Code.BadGrammarLine, near, "The alternative %s this %s is empty.\nAn alternative must contain a text; a sequence \"X1 .. Xn\" can have no elements.".formatted(side, disp(near.text())));
  }
  public static DesignError predefinedProduction(Slice line, String name){
    return of(Code.AlreadyDeclared, line, "The nonterminal "+disp(name)+" is already defined in the common preface, which is part of every design.");
  }
  public static final String namingRule= "A line \"a,b,c in X\" can name only the characters of a nonterminal with no other definition.";
  public static final String signatureRule= "A named \"Signature\" must be the only definition of its nonterminal.";
  public static DesignError alreadyDefined(Slice name, String where, String rule){
    return of(Code.AlreadyDeclared, name, "The nonterminal %s is already defined %s.\n".formatted(disp(name.text()), where)+rule);
  }
  public static DesignError noCondition(Slice colon){ return of(Code.MissingContent, colon, "No condition follows the colon."); }
  public static DesignError badWellFormedness(Slice line){
    return of(Code.BadGrammarLine, line, "This line does not have the form \"in X ::= text : condition\".");
  }
  public static DesignError noSpacedColon(Slice line){
    return of(Code.BadGrammarLine, line, "No \":\" of this line has a space on both sides.\nThe form is \"in X ::= text : condition\", where \" : \" separates the text from the condition.");
  }
  public static DesignError unknownProduction(Slice at, String name, List<List<Token>> known){
    if (known.isEmpty()){ return of(Code.UnknownProduction, at, "No line \"%s ::= text\" defines the alternatives of %s.".formatted(name, disp(name))); }
    return of(Code.UnknownProduction, at, "%s is not one of the alternatives of %s.\nA \"Well formedness:\" line must repeat one alternative exactly, including indexes and apostrophes. The alternatives are:\n".formatted(disp(at.text()), disp(name))
      +known.stream().map(p -> "- "+p.stream().map(Token::text).collect(Collectors.joining(" "))).collect(Collectors.joining("\n")));
  }
  //sequences
  public static DesignError gluedDots(Slice word, Slice dots, String before){
    var left= word.text().substring(0, dots.from() - word.from());
    var right= word.text().substring(left.length() + 2);
    var after= !right.isEmpty() && left.isEmpty() && before.endsWith(right.substring(0, 1)) ? right.substring(0, 1) : "";
    var separator= right.isEmpty() && left.matches(".*[,;]") ? left.substring(left.length() - 1) : after;
    var why= word.text().contains("...") ? "The sequence notation has two dots, not three."
      : !separator.isEmpty() ? "The separator %s must be attached to both sides of the dots, as in \"X1 %s..%s Xn\".".formatted(disp(separator), separator, separator)
      : right.isEmpty() && left.matches(".*[\\p{L}\\p{Nd}')\\]}]") ? "Two \".\" characters in a row must be written with a space between them, as in \"%s. .\".".formatted(left)
      : "The notation must be written \"X1 .. Xn\", or \"X1 ,.., Xn\" with the separator \",\".";
    return new DesignError(Code.BadSequence, dots, word, "This \"..\" is always read as the sequence notation, which must be surrounded by spaces.\n"+why);
  }
  public static DesignError noTemplate(List<Token> tokens, int at, String why){
    return of(Code.BadSequence, tokens.get(at).at(), "The texts before and after %s are not the first and the last element of a sequence.\n".formatted(disp(tokens.get(at).text()))
      +why);
  }
  public static final String sequenceRule= "The first and the last element can differ only in the index of some metavariables:\nthat index must be 0 or 1 in the first element, and an upper bound in the last one, as in \"X1 .. Xn\".";
  public static final String separatorRule= "A separator must be attached to both sides of the dots, as in \"X1 ,.., Xn\".";
  public static String nothingChanges(List<Token> before){
    var isName= before.size() == 1 && !(before.getFirst() instanceof Token.Meta);
    return "Both are "+quoted(before)+", with no index that changes."
      +(isName ? "\nA separator must be attached to both sides of the dots, as in \"X1 %s..%s Xn\".".formatted(before.getFirst().text(), before.getFirst().text()) : "");
  }
  public static String differentTokens(Token a, Token b){ return "The first contains %s where the last contains %s.\n".formatted(disp(a.text()), disp(b.text()))+sequenceRule; }
  public static String badStart(Token.Meta first){
    return "The first element contains %s, but a sequence must start with index 0 or 1.".formatted(disp(first.text()));
  }
  public static String noBound(Token.Meta last){ return "The last element contains %s, which has no index.".formatted(disp(last.text())); }
  public static String differentIndexes(Token first, Token last, Token first2, Token last2){
    return "The indexes do not change together: from %s to %s, but from %s to %s.\nAll the changing indexes must have the same start and the same upper bound.".formatted(
      disp(first.text()), disp(last.text()), disp(first2.text()), disp(last2.text()));
  }
  public static DesignError overlappingSequences(Slice dots, Slice first, Slice last){
    return new DesignError(Code.BadSequence, dots, wide(dots, first, last),
      "Two sequences share a part of this text.\nThe last element of the first sequence overlaps with the first element of the second one.");
  }
  public static DesignError dotsLine(Slice at, String problem){
    return of(Code.BadSequence, at, problem+"\nA line \"..\" stands for the lines between the first element of a sequence, just above, and the last one, just below.");
  }
  public static DesignError noLineTemplate(Slice at, String why){
    return of(Code.BadSequence, at, "The lines before and after \"..\" are not the first and the last element of a sequence.\n"+why);
  }
  public static DesignError nothingToSelect(Token.Meta m){
    var name= m.nonTerminal()+"'".repeat(m.primes());
    return of(Code.NothingToSelect, m.at(), "%s is the metavariable %s with index %s, but here no sequence of %s gives an element to select.\nSuch a sequence is %s.".formatted(disp(m.text()), disp(name), disp(m.index()), disp(name), disp(name+"1 .. "+name+"n")));
  }
  //stories
  public static DesignError noStage(Slice line){
    return of(Code.BadStoryLine, line, "This line does not start with the letter of a stage.\nA line must be an uppercase letter, a space, a keyword and a text, as in \"A fact X\".");
  }
  public static DesignError unknownKeyword(Slice line, Slice rest, List<String> keywords){
    var word= rest.text().split(" ")[0];
    var hint= NameSuggester.didYouMean(word, keywords);
    return new DesignError(Code.BadStoryLine, rest.sub(0, word.length()), line, "%s is not a keyword of this section.".formatted(disp(word))+(hint.isEmpty() ? "\nThe keywords are "+disp(keywords)+"." : hint));
  }
  public static DesignError keywordOnlyIn(Slice at, String where){ return of(Code.BadStoryLine, at, "%s is syntax only in %s.".formatted(disp(at.text()), where)); }
  public static DesignError unclosedPropagate(Slice at){ return of(Code.BadStoryLine, at, "This \"[\" has no \"]\" that closes it after a balanced text.\nThe form must be \"action propagate[error] text\"."); }
  public static DesignError emptyStep(Slice keyword){ return of(Code.MissingContent, keyword, "No text follows "+disp(keyword.text())+"."); }
  public static DesignError duringWithoutColon(Slice line, Slice during){
    return new DesignError(Code.BadStoryLine, during, line, "The word \"during\" must be directly followed by the colon.\nThe form is \"%s during: text\", where the text is plain English.".formatted(line.text().charAt(0)));
  }
  public static DesignError duringWithoutAction(Slice line){
    return of(Code.BadStage, line.sub(0, 1), "No action of stage \"%s\" comes directly before this \"during:\".\nA \"during:\" line must directly follow its action, with the letter of that action.".formatted(line.text().charAt(0)));
  }
  public static DesignError requireWithoutOutcome(Slice keyword, List<Token> tokens){
    return new DesignError(Code.BadStoryLine, keyword, keyword.upTo(tokens.getLast().at()), "The text of this \"action require\" has neither the form \"text returns text\" nor \"text throws text\".\n\"action require\" is sugar that rewrites the outcome of the action.");
  }
  public static DesignError propagateWithoutReturns(Slice keyword, List<Token> tokens, List<Token> head, boolean inText, boolean inHead){
    var what= inText ? "The head "+quoted(head)+" of this \"Define\" does not have the form \"text returns text\"."
      : inHead ? "The text of this \"action propagate\" does not have the form \"text returns text\"."
      : "The text of this \"action propagate\" and the head "+quoted(head)+" of this \"Define\" do not have the form \"text returns text\".";
    return new DesignError(Code.BadStoryLine, keyword, keyword.upTo(tokens.getLast().at()), what+"\n\"action propagate\" is sugar that rewrites the \"returns\" of the action and the \"returns\" of the \"Define\" into \"throws\".\nAn action with no \"returns\" has no error to propagate: its keyword is just \"action\".");
  }
  public static DesignError everyInAfter(Token t, String nonTerminal, String keyword){
    return of(Code.BadStoryLine, t.at(), "%s is new in this %s line, so the line would have to hold for every %s.\nIf one %3$s is enough, write a \"Terminology\" with this text, and use its name here.".formatted(disp(t.text()), disp(keyword), disp(nonTerminal)));
  }
  public static DesignError rejectedOutsideAim(Slice line, Kind kind){ return of(Code.UnexpectedLine, line, "\"Rejected because\" is inside a %s section.\nThese lines can be only in an \"Aim Story:\" section.".formatted(disp(kind.form()))); }
  public static DesignError rejectedAfterSteps(Slice line){ return of(Code.UnexpectedLine, line, "This \"Rejected because\" line is after a stage.\nIn an \"Aim Story:\" these lines must come before the first stage."); }
  public static DesignError badRejected(Slice line){ return of(Code.BadStoryLine, line, "This line does not have the form \"Rejected because reason: approach\"."); }
  public static DesignError noSteps(Slice line){ return of(Code.MissingContent, line, "No stage follows this line."); }
  public static DesignError firstStage(Slice line){ return of(Code.BadStage, line.sub(0, 1), "The first stage is "+disp(line.text().substring(0, 1))+".\nThe letters of the stages must start from \"A\"."); }
  public static DesignError badStage(Slice line, char last){
    return of(Code.BadStage, line.sub(0, 1), "Stage \"%s\" follows stage \"%s\".\nThe next line must have the same letter or the next letter of the alphabet.".formatted(line.text().charAt(0), last));
  }
  public static DesignError twoActions(Slice line){ return of(Code.BadStage, line.sub(0, 1), "The line before is an action of the same stage.\nA stage can contain only one action, so \"..\" can not repeat an action.\nIf the action is about many elements, use one operation that takes all of them."); }
  public static DesignError mixedStage(Slice line, Step last, Step step){
    return of(Code.BadStage, line.sub(0, 1), "Stage \"%s\" contains both %s and %s.\nThe lines sharing a letter are about the same state, so they must all have the same kind.".formatted(step.stage(), disp(last.keyword()), disp(step.keyword())));
  }
  public static DesignError sameStateTwice(Slice line, Step last, Step step){
    return of(Code.BadStage, line.sub(0, 1), "Stage \"%s\" contains %s and stage \"%s\" contains %s, with no action between them.\nLines with no action between them are about the same state, so they must have the same letter.".formatted(last.stage(), disp(last.keyword()), step.stage(), disp(step.keyword())));
  }
  public static DesignError afterWithoutAction(Slice line){
    return of(Code.BadStage, line, "No action comes directly before this \"after\".\nAn \"after\" line says what holds immediately after an action.");
  }
  //whole design
  private static final String formalRule= "Grammar, Well formedness, Signature and Notation sections cannot ";
  public static DesignError moduleInFormal(Token t){
    return of(Code.ImperativeInFormal, t.at(), "%s is a Module.\n".formatted(disp(t.text()))+formalRule+"mention Modules, because the state of a Module changes over time.\nTo name an operation in a Grammar, write it without its Module.");
  }
  public static DesignError imperativeInFormal(Token t, Block definition){
    var at= definition.head().code();
    var where= at.predefined() ? "of the common preface" : "at "+disp(at.source().name())+" line "+(at.line() + 1);
    return of(Code.ImperativeInFormal, t.at(), "%s is defined only by the %s %s, so it has a meaning only in Stories.\n".formatted(disp(t.text()), disp(definition.kind().form()), where)+formalRule+"use it.");
  }
  public static DesignError unbalanced(Token bracket, Optional<Token> opener){
    var why= opener.map(o -> "The "+disp(o.text())+" is closed by "+disp(bracket.text())+" instead of "+disp(Table.brackets.get(o.text()))+".")
      .orElse("This "+disp(bracket.text())+(Table.brackets.containsKey(bracket.text()) ? " is never closed in its text." : " has no opening bracket in its text."));
    var wide= wide(bracket.at(), opener.orElse(bracket).at(), bracket.at());
    return new DesignError(Code.UnbalancedBrackets, bracket.at(), wide, why+"\nThe brackets \"()\", \"[]\" and \"{}\" must be balanced in every text.");
  }
}
