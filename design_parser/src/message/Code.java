package message;

public enum Code{
  InvisibleCharacter, UnclosedString,
  UnknownHeader, MissingEmptyLine, HeaderShape, MissingContent, UnexpectedLine, MisplacedSection,
  BadName, AlreadyDeclared, AmbiguousName, Undeclared, ReservedSyntax,
  BadGrammarLine, UnknownProduction, BadPremise, BadSequence, NothingToSelect,
  BadStoryLine, BadStage,
  UnbalancedBrackets, ImperativeInFormal,
  NoForm, AmbiguousReplacement, NeverEqual,
  BrokenStory, TwoResults, Paradox, ManyResults, NoExample, AnyText;
  ///A warning can be about a correct design.
  boolean isWarning(){ return compareTo(ManyResults) >= 0; }
}
