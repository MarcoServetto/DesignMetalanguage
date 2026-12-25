package forms;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import message.DesignErrors.Collector;
import model.Block;
import model.Cond;
import model.Design;
import model.Kind;
import model.Section;
import model.Section.*;
import model.Table;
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
  ///The sections with no errors, from some sections of the design.
  public static List<Section> correct(Design design, List<Section> sections){
    var errors= new Collector();
    var all= Stream.concat(Stream.of(design.preface()), design.files().stream()).flatMap(f -> f.sections().stream()).toList();
    var self= new CheckForms(design, all, errors);
    return sections.stream().filter(s -> { self.check(List.of(s)); return !errors.clear(); }).toList();
  }
  public static CheckForms reading(Design design){ return new CheckForms(design, Stream.concat(Stream.of(design.preface()), design.files().stream()).flatMap(f -> f.sections().stream()).toList(), new Collector()); }
  ///The characters outside of the brackets, before the outcome or the result.
  public static List<Token> name(List<Token> head){
    return IntStream.range(0, Math.min(Brackets.outcome(head), Brackets.outside(head, "≝").orElse(head.size()))).filter(i -> head.get(i) instanceof Token.Char c && !Table.brackets.containsKey(c.text()) && Brackets.unmatched(head.subList(0, i)).isEmpty()).mapToObj(head::get).toList();
  }
  ///The heads whose form some instance of the text has, with their names written in the text or in the grammar of its metavariables. An equality has the heads of its two sides.
  public List<Block> heads(List<Token> text, String keyword){
    var at= at(text);
    var sides= at.isEmpty() ? Stream.<List<Token>>of() : Stream.of(text.subList(0, at.getAsInt()), text.subList(at.getAsInt() + 1, text.size()));
    return Stream.concat(fitting(text, shapes(keyword)), sides.flatMap(s -> fitting(s, lefts()))).map(Shape::block).toList();
  }
  ///The heads of the operations that the action can be, also with the errors that an "action propagate" gives to a Define.
  public Stream<List<Token>> operations(List<Token> action){ return fitting(action, operations).map(Shape::tokens); }
  ///All the instances of the text have the form of the other text.
  public boolean isAlways(List<Token> text, List<Token> form){ return instances(Item.of(text)).allMatch(t -> new Fit(language, t, false, false).has(Item.of(form))); }
  ///The text with and without the items that can be empty.
  private Stream<List<Item>> instances(List<Item> text){
    if (text.isEmpty()){ return Stream.of(text); }
    var first= List.of(text.getFirst());
    return instances(text.subList(1, text.size())).flatMap(r -> Stream.concat(Stream.of(Stream.concat(first.stream(), r.stream()).toList()), language.canBe(first, List.of()) ? Stream.of(r) : Stream.of()));
  }
  ///A Signature gives a result to every instance of the text.
  public boolean hasResult(List<Token> text){ return lefts().stream().anyMatch(s -> isNamed(s, text) && Text.of(language, text, false).sure().has(s.form())); }
  private boolean isNamed(Shape s, List<Token> text){ return s.name().stream().allMatch(t -> isAtom(t.text()) || text.stream().anyMatch(o -> canName(o, t.text()))); }
  ///The character is written in the token, or in the grammar of its nonterminal.
  public boolean canName(Token t, String character){
    return switch(t){
      case Token.Meta m -> language.written(m.nonTerminal()).contains(character);
      case Token.Wild w -> language.written(w.nonTerminal()).contains(character);
      case Token.Char _, Token.Seq _, Token.Reserved _ -> t.is(character);
    };
  }
  private Stream<Shape> fitting(List<Token> text, List<Shape> shapes){
    var res= fitting(text, shapes, false);
    return (res.isEmpty() ? fitting(text, shapes, true) : res).stream();
  }
  private List<Shape> fitting(List<Token> text, List<Shape> shapes, boolean replace){
    var fit= Text.of(language, text, replace).maybe();
    return shapes.stream().filter(s -> !isAnyEquality(s) && isNamed(s, text) && fit.has(s.form())).toList();
  }
  ///Some instances of the two texts are the same text.
  public boolean canBeEqual(List<Token> left, List<Token> right){ return canBeEqual(left, right, false); }
  ///Some instances are the same text, maybe after replacing an operation with its result.
  public boolean canBeReplaced(List<Token> left, List<Token> right){ return canBeEqual(left, right, true); }
  private static final List<Item> set= List.of(new Item.Form("Set"));
  private static final List<List<Item>> anyEquality= Stream.of("≡", "≝").map(c -> List.<Item>of(new Item.Form("Symbol"), new Item.Lit(c), new Item.Form("Symbol"))).toList();
  private final Table table;
  private final List<Section> all;
  private final Language language;
  private final Collector errors;
  private final List<Shape> signatures= new ArrayList<>();
  private final List<Shape> operations= new ArrayList<>();
  private final List<Shape> terms= new ArrayList<>();
  CheckForms(Design design, List<Section> all, Collector errors){
    table = design.table();
    this.all = all;
    language = Language.of(table, all);
    this.errors = errors;
    for (var s : all){
      if (s instanceof Signature g){ signatures.add(new Shape(g.block(), g.text())); }
      if (s instanceof Todo t){ operations.add(new Shape(t.block(), t.text())); }
      if (s instanceof Story t && !t.head().isEmpty()){ (t.block().kind() == Kind.Define ? operations : terms).add(new Shape(t.block(), t.head())); }
    }
    while (operations.addAll(failures(all))){}
  }
  ///An "action propagate" gives more heads to its Define: one for each error of the action, and one for its missing outcome.
  private List<Shape> failures(List<Section> all){
    return all.stream().flatMap(s -> s instanceof Story t ? failures(t) : Stream.of()).filter(s -> operations.stream().noneMatch(o -> o.form().equals(s.form()))).toList();
  }
  private Stream<Shape> failures(Story t){
    return t.steps().stream().filter(p -> p.keyword().equals("action propagate")).flatMap(p -> Stream.concat(errors(p.tokens()), p.undefinedError().stream())).map(e -> new Shape(t.block(), throwing(t.head(), e)));
  }
  ///The errors of the Todos and of the Defines that the action can use.
  private Stream<List<Token>> errors(List<Token> action){
    var text= Text.of(language, throwing(action), true).maybe();
    return List.copyOf(operations).stream().map(Shape::tokens).filter(o -> Brackets.outside(o, "throws").isPresent() && text.has(Item.of(o))).map(o -> o.subList(Brackets.outside(o, "throws").getAsInt() + 1, o.size()));
  }
  void define(Block b, List<Token> head){ operations.add(new Shape(b, head)); }
  boolean canThrow(List<Token> action){ return isPossible(throwing(action), "action"); }
  private static List<Token> throwing(List<Token> action){ return throwing(action, List.of(new Token.Meta("Symbol", 0, "", action.getLast().at()))); }
  ///The text before "returns", with "throws" and the error.
  static List<Token> throwing(List<Token> ts, List<Token> error){
    var at= Brackets.outside(ts, "returns").getAsInt();
    return Stream.<List<Token>>of(ts.subList(0, at), List.of(new Token.Char("throws", ts.get(at).at())), error).flatMap(List::stream).toList();
  }
  private void check(List<Section> sections){
    var last= new ArrayList<Shape>();
    for (var s : sections){
      if (s instanceof Signature g){ last.clear(); last.add(new Shape(g.block(), g.text())); }
      if (s instanceof Notation n){
        var own= defined(last, n);
        notation(own.orElse(last.getFirst()), n);
        if (own.isEmpty()){ defined(signatures, n).ifPresent(last::add); }
      }
      if (s instanceof WellFormedness w){ w.constraints().forEach(c -> errors.attempt(w.block(), () -> { condition(c.condition(), signatures, true); circular(c, c.condition()); })); }
      if (s instanceof Story t){ t.steps().forEach(p -> errors.attempt(t.block(), () -> step(p))); }
    }
  }
  ///Every form of the text needs the production to be a text of its nonterminal.
  private void circular(Constraint c, Cond condition){
    switch(condition){
      case Cond.Not n -> circular(c, n.body());
      case Cond.Or o -> o.alternatives().forEach(a -> circular(c, a));
      case Cond.Forall f -> circular(c, f.body());
      case Cond.Text t -> {
        var character= new Token.Char(" ", t.tokens().getFirst().at());
        var closed= closed(t.tokens(), c.production(), character);
        if (closed.equals(t.tokens())){ return; }
        var closing= Language.of(table, all).closing(c, character);
        var open= Text.of(closing, t.tokens(), true).maybe();
        var needed= Text.of(closing, closed, true).maybe();
        var forms= signatures.stream().filter(s -> Text.of(language, t.tokens(), true).maybe().has(s.form())).toList();
        if (!forms.isEmpty() && forms.stream().allMatch(s -> !open.has(s.form()) && needed.has(s.form()))){ throw FormErr.circular(t.tokens(), forms.getFirst(), c); }
      }
      case Cond.Same _, Cond.Different _, Cond.Dots _ -> {}
    }
  }
  ///The text with the character in the place of the production.
  private static List<Token> closed(List<Token> ts, List<Token> production, Token character){
    var at= Collections.indexOfSubList(texts(ts), texts(production));
    return at == -1 ? ts : Stream.of(ts.subList(0, at), List.of(character), closed(ts.subList(at + production.size(), ts.size()), production, character)).flatMap(List::stream).toList();
  }
  private static List<String> texts(List<Token> ts){ return ts.stream().map(Token::text).toList(); }
  ///The last Signature. After an error, also the Signatures of the wrong Notations.
  private Optional<Shape> defined(List<Shape> shapes, Notation n){
    var text= Text.of(language, n.conclusion(), true).sure();
    return shapes.stream().filter(s -> text.has(s.form()) && !isAnyEquality(s)).findFirst();
  }
  private void notation(Shape signature, Notation n){
    var replace= n.block().kind() == Kind.Notation;
    errors.attempt(n.block(), () -> forms(n.conclusion(), List.of(signature), replace));
    n.premises().forEach(p -> errors.attempt(n.block(), () -> condition(p.condition(), signatures, replace)));
  }
  private void step(Step p){ condition(p.condition(), shapes(p.keyword()), true); }
  ///The premises have no keyword.
  List<Shape> shapes(String keyword){
    if (keyword.isEmpty()){ return signatures; }
    return keyword.startsWith("action") ? operations : Stream.of(signatures, operations, terms).flatMap(List::stream).toList();
  }
  boolean isPossible(List<Token> ts, String keyword){ return shapes(keyword).stream().anyMatch(s -> Text.of(language, ts, true).maybe().has(s.form())); }
  Shape shape(Block b, List<Token> tokens){ return new Shape(b, tokens); }
  boolean isSet(List<Token> ts){ return Text.of(language, ts, false).maybe().has(set); }
  ///The replacements that give the best form to a text. The sides of an equality with no Signature of its own are two texts.
  List<Desugar.Part> parts(List<Token> ts, List<Shape> shapes){
    var text= Text.of(language, ts, true);
    var fit= shapes.stream().anyMatch(s -> text.sure().has(s.form())) ? text.sure() : text.maybe();
    var best= shapes.stream().filter(s -> fit.has(s.form())).min(Comparator.<Shape>comparingInt(s -> fit.ways(s.form()).cost()).thenComparing(CheckForms::isAnyEquality));
    if (best.isPresent() && shapes.size() > 1 && isAnyEquality(best.get())){
      var at= at(ts).getAsInt();
      if (isWritten(ts.subList(0, at), ts.subList(at + 1, ts.size()))){ return List.of(); }
      return Stream.concat(parts(ts.subList(0, at), lefts()).stream(), parts(ts.subList(at + 1, ts.size()), lefts()).stream().map(p -> p.shift(at + 1))).toList();
    }
    var sets= best.map(s -> fit.ways(s.form()).sets()).orElse(Set.of());
    var at= IntStream.range(0, ts.size()).filter(i -> !(ts.get(i) instanceof Token.Seq q && q.separator().isEmpty())).toArray();
    return sets.size() != 1 ? List.of() : sets.iterator().next().stream().map(r -> new Desugar.Part(at[r.from()], at[r.to() - 1] + 1, result(text, best.get(), sets.iterator().next().size(), r), false)).toList();
  }
  ///The right side of the equality, or a metavariable of the form needed when the right side is wider, is a sequence, or is not the only one.
  private List<Token> result(Text text, Shape shape, int cost, Ways.Replaced r){
    if (r.form().size() > 1 || !(r.form().getFirst() instanceof Item.Form f)){ return r.result(); }
    var tokens= Stream.of(text.tokens().subList(0, r.from()), r.result(), text.tokens().subList(r.to(), text.tokens().size())).flatMap(List::stream).toList();
    var isGood= Text.of(language, tokens, true).sure().ways(shape.form()).cost() < cost;
    var isPrecise= r.result().stream().noneMatch(t -> t instanceof Token.Seq) && language.equalities(language.chunk(r.form())).stream().filter(q -> !text.maybe().ways(q.left().form(), r.from(), r.to()).isNone()).map(Language.Equality::right).distinct().count() == 1;
    return isGood && isPrecise ? r.result() : List.of(new Token.Meta(f.nonTerminal(), 0, "", r.result().getFirst().at()));
  }
  private void condition(Cond c, List<Shape> shapes, boolean replace){
    switch(c){
      case Cond.Text t -> text(t.tokens(), shapes, replace);
      case Cond.Not(Cond.Same s) -> compare(s.left().tokens(), s.right().tokens(), "true");
      case Cond.Not(Cond.Different d) -> compare(d.left().tokens(), d.right().tokens(), "false");
      case Cond.Not n -> condition(n.body(), shapes, replace);
      case Cond.Or o -> o.alternatives().forEach(a -> condition(a, shapes, replace));
      case Cond.Forall f -> {
        if (!side(f.set().tokens(), true).test(set)){ throw FormErr.neverSet(f.set().tokens()); }
        condition(f.body(), shapes, replace);
      }
      case Cond.Same s -> compare(s.left().tokens(), s.right().tokens(), "false");
      case Cond.Different d -> compare(d.left().tokens(), d.right().tokens(), "true");
      case Cond.Dots _ -> {}
    }
  }
  private void compare(List<Token> left, List<Token> right, String result){
    if (!canBeEqual(left, right, false)){ throw FormErr.neverSame(left, right, result); }
  }
  private boolean canBeEqual(List<Token> left, List<Token> right, boolean replace){ return side(left, replace).test(Item.of(right)) || side(right, replace).test(Item.of(left)); }
  ///Some instance of the text has the form.
  private Predicate<List<Item>> side(List<Token> ts, boolean replace){
    var fits= Stream.concat(Stream.of(Text.of(language, ts, replace).maybe()), language.instances(Item.of(ts)).map(t -> new Fit(language, t, replace, true))).toList();
    return f -> fits.stream().anyMatch(t -> t.has(f));
  }
  private static OptionalInt at(List<Token> ts){ return IntStream.range(0, ts.size()).filter(i -> ts.get(i).is("≡") || ts.get(i).is("≝")).findFirst(); }
  ///One Signature gives a form to the two sides with no replacement.
  private boolean isWritten(List<Token> left, List<Token> right){
    var l= Text.of(language, left, false).sure();
    var r= Text.of(language, right, false).sure();
    return language.equalities().stream().anyMatch(q -> l.has(q.left().form()) && r.has(q.right()) || r.has(q.left().form()) && l.has(q.right()));
  }
  private List<Shape> lefts(){ return language.equalities().stream().map(Language.Equality::left).toList(); }
  ///An equality with no Signature of its own needs Signatures relating its two sides.
  private void equality(List<Token> ts, boolean replace){
    if (at(ts).isEmpty()){ return; }
    var left= ts.subList(0, at(ts).getAsInt());
    var right= ts.subList(at(ts).getAsInt() + 1, ts.size());
    if (replace && !isWritten(left, right)){ Stream.of(left, right).forEach(s -> best(Text.of(language, s, true), lefts())); }
    var isRelated= canBeEqual(left, right, replace) || !(isAtom(left) && isAtom(right)) && areRelated(side(left, replace), side(right, replace));
    if (!isRelated){ throw FormErr.neverEqual(left, right, Text.of(language, left, replace), lefts()); }
  }
  ///Two different texts are equal only when a chain of equalities sharing a side relates them.
  private boolean areRelated(Predicate<List<Item>> left, Predicate<List<Item>> right){
    var reached= near(left).collect(Collectors.toSet());
    while (reached.addAll(reached.stream().flatMap(q -> near(f -> language.canBe(q.left().form(), f) || language.canBe(q.right(), f))).toList())){}
    return near(right).anyMatch(reached::contains);
  }
  private Stream<Language.Equality> near(Predicate<List<Item>> side){ return language.equalities().stream().filter(q -> side.test(q.left().form()) || side.test(q.right())); }
  ///Integers and strings are equal only to themselves.
  private static boolean isAtom(List<Token> ts){
    var isFamily= ts.getFirst() instanceof Token.Meta m && Set.of("ℤ", "ℕ", "Str", "UnicodeC").contains(m.nonTerminal());
    return ts.size() == 1 && (isFamily || isAtom(ts.getFirst().text()));
  }
  private static boolean isAtom(String text){ return text.matches("-?[0-9]+|\".*"); }
  ///The forms with the smallest replacements, that must be unique.
  private static List<Shape> best(Text text, List<Shape> shapes){
    var ways= shapes.stream().map(s -> text.sure().ways(s.form())).reduce(Ways.none, Ways::or);
    var best= shapes.stream().filter(s -> text.sure().has(s.form()) && text.sure().ways(s.form()).cost() == ways.cost()).toList();
    if (ways.sets().size() > 1 && shapes.stream().noneMatch(s -> text.maybe().ways(s.form()).cost() < ways.cost())){ throw FormErr.ambiguous(text, best.getFirst(), ways); }
    return best;
  }
  private static boolean isAnyEquality(Shape s){ return anyEquality.contains(s.form()); }
  ///A Signature of any equality gives no form to the two sides.
  private void text(List<Token> ts, List<Shape> shapes, boolean replace){
    if (forms(ts, shapes, replace).stream().allMatch(CheckForms::isAnyEquality)){ equality(ts, replace); }
  }
  ///The forms that the text can have.
  private List<Shape> forms(List<Token> ts, List<Shape> shapes, boolean replace){
    var text= Text.of(language, ts, replace);
    var best= best(text, shapes);
    if (!best.stream().allMatch(CheckForms::isAnyEquality)){ return best; }
    var possible= shapes.stream().filter(s -> text.maybe().has(s.form())).toList();
    if (!possible.isEmpty()){ return possible; }
    if (shapes.stream().map(Shape::form).anyMatch(side(ts, replace))){ return shapes; }
    Stream.of(signatures, operations, terms).flatMap(List::stream).filter(s -> text.sure().has(s.form()) && !isAnyEquality(s)).max(Comparator.comparing(s -> FormErr.similar(s, text))).ifPresent(s -> { throw FormErr.otherForm(text, shapes, s); });
    throw FormErr.noForm(text, shapes);
  }
}
