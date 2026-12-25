package message;

public enum Code{
  InvisibleCharacter, UnclosedString,
  UnknownHeader, MissingEmptyLine, HeaderShape, MissingContent, UnexpectedLine, MisplacedSection,
  BadName, AlreadyDeclared, AmbiguousName, Undeclared, ReservedSyntax,
  BadGrammarLine, UnknownProduction, BadPremise, BadSequence, NothingToSelect,
  BadStoryLine, BadStage,
  UnbalancedBrackets, ImperativeInFormal,
  NoForm, AmbiguousReplacement, NeverEqual, Circular,
  BrokenStory, BrokenRun, Paradox, NoExample, AnyText, Overlap, Gap;
  ///A warning can be about a correct design.
  boolean isWarning(){ return compareTo(NoExample) >= 0; }
}
