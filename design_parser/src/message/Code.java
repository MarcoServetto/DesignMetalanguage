package message;

public enum Code{
  InvisibleCharacter, UnclosedString,
  UnknownHeader, MissingEmptyLine, HeaderShape, MissingContent, UnexpectedLine, MisplacedSection,
  BadName, AlreadyDeclared, AmbiguousName, Undeclared, ReservedSyntax,
  BadGrammarLine, UnknownProduction, BadPremise, BadSequence,
  BadStoryLine, BadStage,
  UnbalancedBrackets, ImperativeInFormal,
  NoForm, AmbiguousReplacement, NeverEqual,
  BrokenStory, TwoResults, Paradox, ManyResults, NoExample, OnlyInNot;
  ///A warning can be about a correct design.
  boolean isWarning(){ return this == ManyResults || this == NoExample || this == OnlyInNot; }
}
