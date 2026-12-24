package message;

import static message.Message.disp;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import model.Block;
import model.Kind;
import model.Line;
import model.Section.Step;
import model.Table.Declared;
import model.Token;
import parser.Sequences.Match;

public final class Err{
  private static final String textRule= "Every word of a formal line is a declared character, a metavariable, an integer or a string literal.\nEnglish belongs in comments, \"Axiom:\" and \"Implementation notes:\".";
  private static final Map<String,String> positional= Map.of(
    "::=", "\"::=\" is syntax only after the first nonterminal of a \"Grammar:\" line, and in a \"Well formedness:\" line.",
    "where:", "\"where:\" is syntax only at the end of the first line of a \"Notation:\", when lines starting with \"- \" follow.",
    "where", "The syntax that introduces the premises of a \"Notation:\" is \"where:\", with the colon.",
    ":", "\":\" is syntax only in headers, and surrounded by spaces in a \"Well formedness:\" line.",
    "\\", "\"\\\" is syntax only at the end of a \"Grammar:\" line that continues on the next line.");
  private static final Map<String,String> reservedUse= Map.of(
    "=", "\"=\" is reserved: it compares two whole texts in a premise, a \"Well formedness:\" condition or a Story line.\nThe string literal `\"=\"` is a different character.",
    "≠", "\"≠\" is reserved: it compares two whole texts in a premise, a \"Well formedness:\" condition or a Story line.",
    "|", "\"|\" is reserved: it separates the alternatives of a \"Grammar:\" line.\nThe string literal `\"|\"` is a different character.",
    "or", "\"or\" is reserved: it separates the alternatives of a premise.",
    "or..or", "\"or..or\" is reserved: it separates the alternatives of a premise.",
    "not", "\"not\" is reserved: a premise or Story line of form \"not(..)\" starts with it and contains one text.",
    "forall", "\"forall\" is reserved: it is the first word of a premise.");
  public static final String noName= "is empty.\nA comma separates two names.";
  public static final String nameWithSpace= "contains a space.\nCommas separate the names.";
  public static final String nameWithQuote= "contains a quote.\nEvery string literal is already a character, with no declaration.";
  public static final String nameIsInteger= "is an integer.\nEvery integer is already a character, with no declaration.";
  public static final String nameReserved= "is reserved syntax of the metalanguage.\nThe reserved words are \"..\", \"=\", \"≠\", \"|\", \"or\", \"not\", \"forall\".";
  public static final String nameWithDots= "contains \"..\", the reserved sequence notation.";
  public static final String nameIsWildcard= "starts with an underscore.\nA leading underscore is reserved for wildcards, as in \"_Symbol\".";
  public static final String nonTerminalWithDigit= "ends with a digit.\nA digit after a nonterminal is the index of a metavariable.";
  public static final String nonTerminalWithSymbol= "contains a symbol.\nThe name of a nonterminal is made of letters, digits and underscores.";
  private static String quoted(List<Token> ts){ return disp(ts.stream().map(Token::text).collect(Collectors.joining(" "))); }
  private static DesignError of(Code code, Slice at, String msg){ return new DesignError(code, at, msg); }
  //characters
  public static DesignError invisible(Slice line, int at){
    var c= line.text().codePointAt(at);
    return of(Code.InvisibleCharacter, line.sub(at, at + Character.charCount(c)),
      "This line contains the invisible character \"%s\" U+%04X.\nSpace and new line are the only invisible characters of a design.".formatted(Character.getName(c), c));
  }
  public static DesignError unclosedString(Slice at){
    return of(Code.UnclosedString, at, "The string literal starting here is not closed on this line.\nA string literal ends at the next `\"`; there are no escape sequences.");
  }
  //sections
  public static DesignError missingEmptyLine(Slice header){
    return of(Code.MissingEmptyLine, header, "This header is inside another section.\nAn empty line separates two sections.");
  }
  public static DesignError unknownHeader(Slice line, List<Kind> kinds){
    var t= line.text();
    var belongs= t.startsWith("- ") ? "a premise, and premises directly follow the first line of their \"Notation:\""
      : t.matches("[A-Z] (invariant fact|fact|action|after|require|\\.\\.).*") ? "a stage of a Story, and stages directly follow the header of their section"
      : t.startsWith("|") ? "an alternative of a \"Grammar:\" line, and alternatives directly follow that line"
      : t.contains("::=") ? "a line of a \"Grammar:\" or \"Well formedness:\" section, and these lines directly follow the header"
      : "";
    if (!belongs.isEmpty()){ return of(Code.UnknownHeader, line, "After an empty line a new section starts, but this line is not a header.\nThis line looks like "+belongs+"."); }
    var byLetters= kinds.stream().filter(k -> t.regionMatches(true, 0, k.keyword, 0, k.keyword.length())).reduce((a, b) -> b.keyword.length() > a.keyword.length() ? b : a);
    var word= t.contains(":") ? t.substring(0, t.indexOf(':')) : t.split(" ")[0];
    var near= byLetters.or(() -> NameSuggester.best(word, kinds.stream().map(k -> k.keyword).toList()).flatMap(n -> kinds.stream().filter(k -> k.keyword.equals(n)).findFirst()));
    var all= kinds.stream().map(Kind::form).toList();
    return of(Code.UnknownHeader, line, "After an empty line a new section starts, but this line is not a header.\n"
      +near.map(k -> "The header is written "+disp(k.form())+(k.content == Kind.Content.Head ? ", with a text between the word and the colon." : ".")).orElse("The headers are "+disp(all)+"."));
  }
  public static DesignError missingHead(Slice header, Kind kind){
    return of(Code.HeaderShape, header, "The header of a %s section contains the text it defines, as in %s.".formatted(disp(kind.keyword), disp(kind.form())));
  }
  public static DesignError contentAfterHeader(Block b){
    return of(Code.HeaderShape, b.content(), "The header %s is alone on its line.\nThe content of the section starts on the next line.".formatted(disp(b.kind().form())));
  }
  public static DesignError noContentAfterHeader(Block b){
    return of(Code.MissingContent, b.head().code(), "The text of a %s section is missing.\nThe text is on the same line as the header.".formatted(disp(b.kind().form())));
  }
  public static DesignError linesAfterHeader(Block b){
    var list= b.kind().content == Kind.Content.List ? "\nAll its names are on the same line as the header; a section of the same kind can declare more names." : "";
    return of(Code.UnexpectedLine, b.lines().getFirst().code(), "A %s section has a single line, and an empty line separates two sections.".formatted(disp(b.kind().form()))+list);
  }
  public static DesignError noLines(Block b){
    return of(Code.MissingContent, b.head().code(), "This %s section has no content.\nThe content directly follows the header, with no empty line between them.".formatted(disp(b.kind().form())));
  }
  public static DesignError misplaced(Block b, Optional<Block> before){
    var previous= before.map(p -> "This section follows the "+disp(p.kind().form())+" section at line "+(p.head().code().line() + 1)+".").orElse("This is the first section of the file.");
    var rule= b.kind().isNotation() ? "A \"Notation:\" directly follows its \"Signature:\", or another \"Notation:\" of the same Signature."
      : "An \"Accept Story:\" directly follows its \"Aim Story:\", or another \"Accept Story:\" of the same Aim Story.";
    return of(Code.MisplacedSection, b.head().code(), previous+"\n"+rule);
  }
  //names
  public static DesignError badName(Slice at, String problem){
    return of(Code.BadName, at, (at.isEmpty() ? "A name " : "The name "+disp(at.text())+" ")+problem);
  }
  public static DesignError alreadyDeclared(Slice at, Declared old){
    var where= old.predefined() ? "in the common preface, which is part of every design" : "in "+old.at().place();
    return of(Code.AlreadyDeclared, at, "The name %s is already declared as a %s %s.\nA name is declared only once in the whole design.".formatted(
      disp(at.text()), old.role().name().toLowerCase(java.util.Locale.ROOT), where));
  }
  public static DesignError ambiguousName(Slice at, String nonTerminal){
    return of(Code.AmbiguousName, at, "The name %s is also a metavariable of the nonterminal %s.\nA nonterminal followed by an index is a metavariable, and \"n\", \"m\", \"k\", \"i\", \"j\" are indexes.".formatted(disp(at.text()), disp(nonTerminal)));
  }
  public static DesignError notANonTerminal(Slice at, Collection<String> all){
    return of(Code.Undeclared, at, "%s is not a declared nonterminal.".formatted(disp(at.text()))+NameSuggester.didYouMean(at.text(), all));
  }
  public static DesignError undeclared(Slice at, List<String> candidates){
    var text= at.text();
    if (positional.containsKey(text)){ return of(Code.Undeclared, at, disp(text)+" is not declared.\n"+positional.get(text)); }
    var hint= NameSuggester.didYouMean(text, candidates);
    return of(Code.Undeclared, at, disp(text)+" is not declared."+(hint.isEmpty() ? "\n"+textRule : hint));
  }
  public static DesignError partlyDeclared(Slice word, Slice rest, List<String> read, List<String> candidates){
    var hint= NameSuggester.didYouMean(word.text(), candidates);
    return new DesignError(Code.Undeclared, rest, word, "%s is not declared.\nIt starts with the declared %s, but the remaining %s is not declared.".formatted(
      disp(word.text()), disp(read), disp(rest.text()))+(hint.isEmpty() ? "\n"+textRule : hint));
  }
  public static DesignError apostrophe(Slice at, Token before){
    var why= before instanceof Token.Meta m ? "In a metavariable the apostrophes come before the index, as in "+disp(m.nonTerminal()+"'"+m.index())+"."
      : disp(before.text())+" is a character, and only a metavariable has apostrophes.";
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
  public static DesignError reservedInText(Token t){ return of(Code.ReservedSyntax, t.at(), "This text contains "+disp(t.text())+".\n"+reservedUse.get(t.text())); }
  public static DesignError emptyText(Slice at){ return of(Code.MissingContent, at, "A text is missing here."); }
  public static DesignError missingAlternative(Token or){ return of(Code.BadPremise, or.at(), "An alternative is missing next to this "+disp(or.text())+"."); }
  public static DesignError missingSide(Token t){ return of(Code.BadPremise, t.at(), "%s compares two texts, but there is a text only on one side.".formatted(disp(t.text()))); }
  public static DesignError badForall(List<Token> ts, int i, String expected){
    var end= i >= ts.size();
    var at= end ? ts.getLast().at() : ts.get(i).at();
    return new DesignError(Code.BadPremise, at, ts.getFirst().at().upTo(ts.getLast().at()), "The form of this premise is \"forall X ∈ Set, condition\".\nExpected: %s.\nFound: %s.".formatted(expected, end ? "the end of the line" : disp(ts.get(i).text())));
  }
  public static DesignError badNot(List<Token> ts){
    return new DesignError(Code.BadPremise, ts.getFirst().at(), ts.getFirst().at().upTo(ts.getLast().at()), "This condition does not have the form \"not(text)\".\nThe parentheses start directly after \"not\" and end at the end of the condition.");
  }
  public static DesignError notAPremise(Slice line){
    return of(Code.UnexpectedLine, line, "This line is inside a \"Notation:\" section, but it does not start with \"- \".\nEvery line after the first is a premise or a side condition starting with \"- \".");
  }
  public static DesignError whereWithoutPremises(Slice at){
    return of(Code.MissingContent, at, "No premise follows this \"where:\".\nThe premises directly follow, one for each line, starting with \"- \".");
  }
  public static DesignError premisesWithoutWhere(Slice conclusion, Slice premise){
    var where= conclusion.text().endsWith("where") ? "\n"+positional.get("where") : "";
    return of(Code.BadPremise, conclusion, "This line does not end with \"where:\", but line "+(premise.line() + 1)+" follows it in the same section.\nA conclusion with premises ends with \"where:\"."+where);
  }
  //grammar
  public static DesignError badGrammarLine(Slice line){
    return of(Code.BadGrammarLine, line, "This line is neither a definition \"X ::= text | text\" nor a list of names \"a,b,c in X\".");
  }
  public static DesignError missingBackslash(Line line, Line before){
    var comment= before.comment().endsWith("\\") ? "The \"\\\" at the end of line "+(before.code().line() + 1)+" is inside a comment."
      : "The line before does not end with \"\\\".";
    return of(Code.BadGrammarLine, line.code().sub(0, 1), "This line starts with \"|\" as if it was continuing the line before.\n"+comment+"\nA grammar line continues on the next line only when it ends with \"\\\".");
  }
  public static DesignError extraBackslash(Line line){
    return of(Code.BadGrammarLine, line.code(), "This line contains \"::=\", but the line before ends with \"\\\", so both are one definition.");
  }
  public static DesignError danglingBackslash(Line line){
    return of(Code.BadGrammarLine, line.code().sub(line.code().size() - 1), "This \"\\\" continues the line, but no line of this section follows.");
  }
  public static DesignError emptyAlternative(Slice near){
    return of(Code.BadGrammarLine, near, "An alternative next to this "+disp(near.text())+" is empty.");
  }
  public static DesignError predefinedProduction(Slice line, String name){
    return of(Code.AlreadyDeclared, line, "The nonterminal "+disp(name)+" is already defined in the common preface, which is part of every design.");
  }
  public static DesignError namingUndeclared(Slice line, String name, Collection<String> all){
    return of(Code.Undeclared, line.sub(line.size() - name.length()), disp(name)+" is not a declared nonterminal.\nA line \"a,b,c in X\" gives names to characters of a nonterminal X."+NameSuggester.didYouMean(name, all));
  }
  public static DesignError namingDefined(Slice line, String name, boolean predefined){
    var where= predefined ? "in the common preface" : "by a \"Grammar:\" line";
    return of(Code.AlreadyDeclared, line.sub(line.size() - name.length()), "The nonterminal %s is already defined %s.\nThis line works only on a nonterminal with no other definition.".formatted(disp(name), where));
  }
  public static DesignError signatureDefined(Slice name, boolean predefined){
    return of(Code.AlreadyDeclared, name, "The nonterminal %s is already defined %s.\nA named \"Signature\" is the only definition of its nonterminal.".formatted(disp(name.text()), predefined ? "in the common preface" : "by a \"Grammar:\" line"));
  }
  public static DesignError noCondition(Slice colon){ return of(Code.MissingContent, colon, "No condition follows the colon."); }
  public static DesignError badWellFormedness(Slice line){
    return of(Code.BadGrammarLine, line, "This line does not have the form \"in X ::= text : condition\".");
  }
  public static DesignError noSpacedColon(Slice line){
    return of(Code.BadGrammarLine, line, "This line has no colon between the production and its condition.\nThe form is \"in X ::= text : condition\", with a space on both sides of the colon.");
  }
  public static DesignError unknownProduction(Slice at, String name, List<List<Token>> known){
    if (known.isEmpty()){ return of(Code.UnknownProduction, at, "No \"Grammar:\" line defines "+disp(name)+"."); }
    return of(Code.UnknownProduction, at, "%s is not one of the alternatives of %s.\nThe alternative is repeated exactly as in the \"Grammar:\" line. The alternatives are:\n".formatted(disp(at.text()), disp(name))
      +known.stream().map(p -> "- "+p.stream().map(Token::text).collect(Collectors.joining(" "))).collect(Collectors.joining("\n")));
  }
  //sequences
  public static DesignError gluedDots(Slice word, Slice dots, boolean dotIsCharacter){
    var hint= word.text().contains("...") ? "\nThe sequence notation has two dots, not three."
      : dotIsCharacter ? "\nTwo adjacent \".\" characters are read as the sequence notation, while \". .\" is read as two characters." : "";
    return new DesignError(Code.BadSequence, dots, word, "The sequence notation \"..\" is not separated by spaces.\nA space is before and after it, or around the same separator on both sides, as in \",..,\"."+hint);
  }
  public static DesignError noTemplate(List<Token> tokens, int at, String why){
    return of(Code.BadSequence, tokens.get(at).at(), "The texts before and after %s are not the first and the last element of a sequence.\n".formatted(disp(tokens.get(at).text()))
      +(why.isEmpty() ? sequenceRule : why));
  }
  private static final String sequenceRule= "The two elements are identical, except for the index of some metavariables:\nthe index is 0 or 1 in the first element, and an upper bound in the last one, as in \"X1 .. Xn\".";
  public static final String differentLengths= sequenceRule;
  public static final String halfSeparator= "A separator is attached to both sides of the dots, with no spaces, as in \",..,\".";
  public static String nothingChanges(List<Token> before){ return "Both are "+quoted(before)+", with no index that changes."; }
  public static String differentTokens(Token a, Token b){ return "The first contains %s where the last contains %s.\n".formatted(disp(a.text()), disp(b.text()))+sequenceRule; }
  public static String badStart(Token.Meta first){
    return "The first element contains %s, but a sequence starts with index 0 or 1.".formatted(disp(first.text()));
  }
  public static String noBound(Token.Meta last){ return "The last element contains %s, which has no index.".formatted(disp(last.text())); }
  public static String differentIndexes(Token first, Token last, Token first2, Token last2){
    return "The indexes do not change together: from %s to %s, but from %s to %s.\nAll the changing indexes have the same start and the same upper bound.".formatted(
      disp(first.text()), disp(last.text()), disp(first2.text()), disp(last2.text()));
  }
  public static DesignError overlappingSequences(List<Token> tokens, Match a, Match b){
    return new DesignError(Code.BadSequence, tokens.get(b.at()).at(), tokens.get(b.at() - b.size()).at().upTo(tokens.get(a.at() + a.size()).at()),
      "Two sequences share a part of this text.\nThe last element of the first sequence overlaps with the first element of the second one.");
  }
  public static DesignError dotsNeedNeighbours(Slice at){
    return of(Code.BadSequence, at, "A line made only of \"..\" repeats a line.\nThe line before is the first element and the line after is the last one; in a Story the three have the same letter,\nand the first and the last have the same keyword.");
  }
  public static DesignError nestedSequence(Slice at){ return of(Code.BadSequence, at, "The line before this \"..\" contains another sequence.\nA repeated line contains no sequence."); }
  public static DesignError noLineTemplate(Slice at, String why){
    return of(Code.BadSequence, at, "The lines before and after \"..\" are not the first and the last element of a sequence.\n"+why);
  }
  //stories
  public static DesignError noStage(Slice line, List<String> keywords){
    return of(Code.BadStoryLine, line, "This line does not start with the letter of a stage.\nA line is an uppercase letter, a space, one of %s, and a text.".formatted(disp(keywords)));
  }
  public static DesignError unknownKeyword(Slice line, Slice rest, List<String> keywords){
    var word= rest.text().split(" ")[0];
    return new DesignError(Code.BadStoryLine, rest.sub(0, word.length()), line, "%s is not a keyword of a Story line.\nThe keywords are %s.".formatted(disp(word), disp(keywords))+NameSuggester.didYouMean(word, keywords));
  }
  public static DesignError keywordOnlyIn(Slice at, String where){ return of(Code.BadStoryLine, at, "%s is syntax only in %s.".formatted(disp(at.text()), where)); }
  public static DesignError unclosedPropagate(Slice at){ return of(Code.BadStoryLine, at, "This \"[\" is not closed.\nThe form is \"action propagate[error]\"."); }
  public static DesignError emptyStep(Slice keyword){ return of(Code.MissingContent, keyword, "No text follows "+disp(keyword.text())+"."); }
  public static DesignError noOutcome(Slice keyword, List<Token> tokens, List<String> outcomes){
    return new DesignError(Code.BadStoryLine, keyword, keyword.upTo(tokens.getLast().at()), "The text of this %s does not contain %s.\n%s is sugar that rewrites the outcome of the action.".formatted(
      disp(keyword.text()), String.join(" or ", outcomes.stream().map(Message::disp).toList()), disp(keyword.text())));
  }
  public static DesignError propagateHead(Slice keyword, List<Token> head){
    return of(Code.BadStoryLine, keyword, "The head of this \"Define\" is "+quoted(head)+", which does not contain \"returns\".\n\"action propagate\" is sugar that rewrites the outcome of the head.");
  }
  public static DesignError rejectedOutsideAim(Slice line, Kind kind){ return of(Code.UnexpectedLine, line, "\"Rejected because\" is inside a %s section.\nIt documents an approach only in an \"Aim Story:\".".formatted(disp(kind.form()))); }
  public static DesignError rejectedAfterSteps(Slice line){ return of(Code.UnexpectedLine, line, "This \"Rejected because\" line is after a stage.\nIn an \"Aim Story:\" these lines come before the first stage."); }
  public static DesignError badRejected(Slice line){ return of(Code.BadStoryLine, line, "This line does not have the form \"Rejected because reason: approach\"."); }
  public static DesignError noSteps(Slice line){ return of(Code.MissingContent, line, "No stage follows this line."); }
  public static DesignError firstStage(Slice line){ return of(Code.BadStage, line.sub(0, 1), "The first stage is "+disp(line.text().substring(0, 1))+".\nThe letters of the stages start from \"A\"."); }
  public static DesignError badStage(Slice line, char last){
    return of(Code.BadStage, line.sub(0, 1), "Stage \"%s\" follows stage \"%s\".\nThe next line has the same letter or the next letter of the alphabet.".formatted(line.text().charAt(0), last));
  }
  public static DesignError twoActions(Slice line){ return of(Code.BadStage, line.sub(0, 1), "The line before is an action of the same stage.\nAn action is alone in its stage."); }
  public static DesignError mixedStage(Slice line, Step last, Step step){
    return of(Code.BadStage, line.sub(0, 1), "Stage \"%s\" contains both %s and %s.\nThe lines sharing a letter are about the same state, so they all have the same kind.".formatted(step.stage(), disp(last.keyword()), disp(step.keyword())));
  }
  public static DesignError sameStateTwice(Slice line, Step last, Step step){
    return of(Code.BadStage, line.sub(0, 1), "Stage \"%s\" and stage \"%s\" both contain %s lines, with no action between them.\nThe state changes only with an action, and the lines about the same state share the same letter.".formatted(last.stage(), step.stage(), disp(step.keyword())));
  }
  public static DesignError afterWithoutAction(Slice line){
    return of(Code.BadStage, line, "The stage before this \"after\" is not an action.\nAn \"after\" line says what holds immediately after an action.");
  }
  //whole design
  public static DesignError imperativeInFormal(Token t, boolean module){
    var what= module ? disp(t.text())+" is a Module." : disp(t.text())+" comes from the head of a \"Todo:\", \"Terminology\" or \"Define\", and no \"Signature:\" or \"Grammar:\" contains it.";
    return of(Code.ImperativeInFormal, t.at(), what+"\nGrammar, Well formedness, Signature and Notation sections cannot refer to the state of the world.");
  }
  public static DesignError unbalanced(Token bracket, Optional<Token> opener){
    var isOpen= "([{".contains(bracket.text());
    var why= isOpen ? "is never closed" : opener.map(o -> "closes the "+disp(o.text())+" opened before").orElse("has no opening bracket");
    var wide= opener.filter(o -> o.at().line() == bracket.at().line()).map(o -> o.at().upTo(bracket.at())).orElse(bracket.at());
    return new DesignError(Code.UnbalancedBrackets, bracket.at(), wide, "In this text the "+disp(bracket.text())+" "+why+".");
  }
}
