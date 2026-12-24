package model;

public enum Kind{
  Characters("Characters", Content.List, Lines.None),
  NonTerminals("NonTerminals", Content.List, Lines.None),
  Modules("Modules", Content.List, Lines.None),
  Grammar("Grammar", Content.None, Lines.Some),
  WellFormedness("Well formedness", Content.None, Lines.Some),
  Signature("Signature", Content.Text, Lines.None),
  Notation("Notation", Content.Text, Lines.Any),
  NotationNoReplacement("Notation noReplacement", Content.Text, Lines.Any),
  Todo("Todo", Content.Text, Lines.None),
  Terminology("Terminology", Content.Head, Lines.Some),
  Define("Define", Content.Head, Lines.Some),
  Story("Story", Content.None, Lines.Some),
  AimStory("Aim Story", Content.None, Lines.Some),
  AcceptStory("Accept Story", Content.None, Lines.Some),
  Axiom("Axiom", Content.English, Lines.Any),
  ImplementationNotes("Implementation notes", Content.English, Lines.Any),
  Comments("", Content.None, Lines.None);
  public enum Content{ None, List, Text, Head, English }
  public enum Lines{ None, Some, Any }
  public final String keyword;
  public final Content content;
  public final Lines lines;
  Kind(String keyword, Content content, Lines lines){
    this.keyword = keyword;
    this.content = content;
    this.lines = lines;
  }
  public String form(){ return keyword+(content == Content.Head ? " ..:" : ":"); }
  ///The kind that this kind follows; a kind that can be anywhere is its own leader.
  public Kind leader(){
    return switch(this){
      case Notation, NotationNoReplacement -> Signature;
      case AcceptStory -> AimStory;
      default -> this;
    };
  }
}
