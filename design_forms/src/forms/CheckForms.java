package forms;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import message.DesignErrors.Collector;
import model.Block;
import model.Cond;
import model.Design;
import model.Kind;
import model.Section;
import model.Section.*;
import model.Token;
import parser.Brackets;

///Every text has the form of a Signature, a Todo, a Terminology or a Define.
public final class CheckForms{
  static void main(String[] args){ main.Folder.run(args, d -> { of(d); return "No errors in "+d.files().size()+(d.files().size() == 1 ? " design file." : " design files."); }); }
  public static void of(Design design){
    var errors= new Collector();
    var preface= design.preface().sections();
    var user= design.files().stream().flatMap(f -> f.sections().stream()).toList();
    new CheckForms(design, Stream.concat(preface.stream(), user.stream()).toList(), errors).check(user);
    errors.endRound();
  }
  private final Language language;
  private final Collector errors;
  private final List<Shape> signatures= new ArrayList<>();
  private final List<Shape> operations= new ArrayList<>();
  private final List<Shape> terms= new ArrayList<>();
  CheckForms(Design design, List<Section> all, Collector errors){
    language = new Language(design.table(), all);
    this.errors = errors;
    for (var s : all){
      if (s instanceof Signature g){ signatures.add(new Shape(language, g.block(), g.text())); }
      if (s instanceof Todo t){ operations.add(new Shape(language, t.block(), t.text())); }
      if (s instanceof Story t && !t.head().isEmpty()){ (t.block().kind() == Kind.Define ? operations : terms).add(new Shape(language, t.block(), t.head())); }
    }
    while (operations.addAll(failures(all))){}
  }
  ///An "action propagate" gives more heads to its Define: one for the errors of the action, and one for its missing outcome.
  private List<Shape> failures(List<Section> all){
    return all.stream().flatMap(s -> s instanceof Story t ? failures(t) : Stream.of()).filter(s -> operations.stream().noneMatch(o -> o.form().equals(s.form()))).toList();
  }
  private Stream<Shape> failures(Story t){
    return t.steps().stream().filter(p -> p.keyword().equals("action propagate")).flatMap(p -> Stream.concat(
      canThrow(p.tokens()) ? Stream.of(throwing(t.head(), List.of(new Token.Meta("Symbol", 0, "", t.head().getLast().at())))) : Stream.of(),
      p.undefinedError().stream().map(e -> throwing(t.head(), e)))).map(h -> new Shape(language, t.block(), h));
  }
  boolean canThrow(List<Token> action){ return isPossible(throwing(action, List.of(new Token.Meta("Symbol", 0, "", action.getLast().at()))), "action"); }
  ///The text before "returns", with "throws" and the error.
  static List<Token> throwing(List<Token> ts, List<Token> error){
    var at= Brackets.outside(ts, "returns").getAsInt();
    return Stream.<List<Token>>of(ts.subList(0, at), List.of(new Token.Char("throws", ts.get(at).at())), error).flatMap(List::stream).toList();
  }
  private void check(List<Section> sections){
    Signature last= null;
    for (var s : sections){
      if (s instanceof Signature g){ last = g; }
      if (s instanceof Notation n){ notation(last, n); }
      if (s instanceof WellFormedness w){ w.constraints().forEach(c -> errors.attempt(w.block(), () -> condition(c.condition(), signatures, true))); }
      if (s instanceof Story t){ t.steps().forEach(p -> errors.attempt(t.block(), () -> step(p))); }
    }
  }
  private void notation(Signature signature, Notation n){
    var replace= n.block().kind() == Kind.Notation;
    errors.attempt(n.block(), () -> text(n.conclusion(), List.of(new Shape(language, signature.block(), signature.text())), replace));
    n.premises().forEach(p -> errors.attempt(n.block(), () -> condition(p.condition(), signatures, replace)));
  }
  private void step(Step p){ condition(p.condition(), shapes(p.keyword()), true); }
  ///The premises have no keyword.
  List<Shape> shapes(String keyword){
    if (keyword.isEmpty()){ return signatures; }
    return keyword.startsWith("action") ? operations : Stream.of(signatures, operations, terms).flatMap(List::stream).toList();
  }
  boolean isPossible(List<Token> ts, String keyword){
    var maybe= new Fit(language, Text.withTwo(ts).items(), true, true);
    return shapes(keyword).stream().anyMatch(s -> maybe.has(s.form()));
  }
  Shape shape(Block b, List<Token> tokens){ return new Shape(language, b, tokens); }
  boolean isSet(List<Token> ts){ return new Fit(language, Text.withTwo(ts).items(), false, false).has(List.of(new Item.Form("Set"))); }
  ///The replacements that give the best form to a text. The sides of an equality with no Signature of its own are two texts.
  List<Desugar.Part> parts(List<Token> ts, List<Shape> shapes){
    var text= Text.withTwo(ts);
    var fit= new Fit(language, text.items(), true, false);
    var best= shapes.stream().filter(s -> fit.has(s.form())).min(Comparator.<Shape>comparingInt(s -> fit.ways(s.form()).cost()).thenComparing(CheckForms::isAnyEquality));
    if (best.isPresent() && shapes.size() > 1 && isAnyEquality(best.get())){
      var at= IntStream.range(0, ts.size()).filter(i -> ts.get(i).is("≡") || ts.get(i).is("≝")).findFirst().getAsInt();
      var lefts= language.equalities().stream().map(Language.Equality::left).toList();
      return Stream.concat(parts(ts.subList(0, at), lefts).stream(), parts(ts.subList(at + 1, ts.size()), lefts).stream().map(p -> p.shift(at + 1))).toList();
    }
    var sets= best.map(s -> fit.ways(s.form()).sets()).orElse(Set.of());
    return sets.size() != 1 ? List.of() : sets.iterator().next().stream().map(r -> new Desugar.Part(text.at().get(r.from()), text.at().get(r.to() - 1) + 1, language.fresh(r), false)).toList();
  }
  private void condition(Cond c, List<Shape> shapes, boolean replace){
    switch(c){
      case Cond.Text t -> text(t.tokens(), shapes, replace);
      case Cond.Not n -> text(n.text().tokens(), shapes, replace);
      case Cond.Or o -> o.alternatives().forEach(a -> condition(a, shapes, replace));
      case Cond.Forall f -> {
        if (maybe(f.set().tokens(), true).noneMatch(t -> t.has(List.of(new Item.Form("Set"))))){ throw FormErr.neverSet(f.set().tokens()); }
        condition(f.body(), shapes, replace);
      }
      case Cond.Same s -> compare(s.left().tokens(), s.right().tokens(), replace, "false");
      case Cond.Different d -> compare(d.left().tokens(), d.right().tokens(), replace, "true");
      case Cond.Dots _ -> {}
    }
  }
  private void compare(List<Token> left, List<Token> right, boolean replace, String result){
    if (!canBeEqual(left, right, replace)){ throw FormErr.neverSame(left, right, result); }
  }
  private boolean canBeEqual(List<Token> left, List<Token> right, boolean replace){ return maybe(left, replace).anyMatch(f -> f.has(Item.of(right))) || maybe(right, replace).anyMatch(f -> f.has(Item.of(left))); }
  private Stream<Fit> maybe(List<Token> ts, boolean replace){ return Text.all(Item.of(ts)).stream().map(t -> new Fit(language, t, replace, true)); }
  ///An equality with no Signature of its own needs one side that some Signature defines.
  private void equality(List<Token> ts, boolean replace){
    var at= IntStream.range(0, ts.size()).filter(i -> ts.get(i).is("≡") || ts.get(i).is("≝")).findFirst().getAsInt();
    var left= ts.subList(0, at);
    var right= ts.subList(at + 1, ts.size());
    if (canBeEqual(left, right, replace)){ return; }
    var shapes= language.equalities().stream().map(Language.Equality::left).toList();
    var maybe= Stream.of(left, right).map(s -> new Fit(language, Text.withTwo(s).items(), replace, true)).toList();
    if (maybe.stream().anyMatch(f -> shapes.stream().anyMatch(s -> f.has(s.form())))){ return; }
    throw FormErr.neverEqual(left, right, shapes, new FormErr.Fits(new Fit(language, Text.withTwo(left).items(), replace, false), maybe.getFirst()));
  }
  private static boolean isAnyEquality(Shape s){
    var symbol= new Item.Form("Symbol");
    return Stream.of("≡", "≝").anyMatch(c -> s.form().equals(List.of(symbol, new Item.Lit(c), symbol)));
  }
  private void text(List<Token> ts, List<Shape> shapes, boolean replace){
    var text= Text.withTwo(ts);
    var fit= new Fit(language, text.items(), replace, false);
    var best= shapes.stream().filter(s -> fit.has(s.form())).min(Comparator.<Shape>comparingInt(s -> fit.ways(s.form()).cost()).thenComparing(CheckForms::isAnyEquality));
    if (best.isPresent() && fit.ways(best.get().form()).sets().size() > 1){ throw FormErr.ambiguous(ts, text, best.get(), fit.ways(best.get().form())); }
    if (best.isPresent() && (shapes.size() == 1 || !isAnyEquality(best.get()))){ return; }
    var maybe= new Fit(language, text.items(), replace, true);
    var possible= shapes.stream().filter(s -> maybe.has(s.form())).toList();
    if (shapes.size() > 1 && !possible.isEmpty() && possible.stream().allMatch(CheckForms::isAnyEquality)){ equality(ts, replace); }
    if (!possible.isEmpty()){ return; }
    Stream.of(signatures, operations, terms).flatMap(List::stream).filter(s -> fit.has(s.form())).max(Comparator.comparing(s -> FormErr.similar(s, text))).ifPresent(s -> { throw FormErr.otherForm(ts, shapes, s); });
    throw FormErr.noForm(ts, text, shapes, new FormErr.Fits(fit, maybe));
  }
}
