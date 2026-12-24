package forms;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import model.Token;
import parser.Sequences;

///A text where every sequence is written with the same number of elements. The tokens at are the source of the items.
record Text(List<Item> items, List<Integer> at){
  ///The two elements are the ones written before and after the dots, so every token but the dots is one item.
  static Text withTwo(List<Token> ts){
    var kept= IntStream.range(0, ts.size()).filter(i -> !(ts.get(i) instanceof Token.Seq s && s.separator().isEmpty())).boxed().toList();
    return new Text(kept.stream().map(i -> ts.get(i) instanceof Token.Seq s ? new Item.Lit(s.separator()) : Item.of(ts.get(i))).toList(), kept);
  }
  String source(List<Token> ts, int from, int to){ return ts.get(at.get(from)).at().upTo(ts.get(at.get(to - 1)).at()).text(); }
  static List<Item> with(int size, List<Item> pattern){
    var res= new ArrayList<Item>();
    for (var item : pattern){
      if (!(item instanceof Item.Repeat r)){ res.add(item); continue; }
      for (int i= 0; i < Math.max(size, r.canBeEmpty() ? 0 : 1); i += 1){
        if (i > 0 && !r.separator().isEmpty()){ res.add(new Item.Lit(r.separator())); }
        res.addAll(r.element());
      }
    }
    return List.copyOf(res);
  }
  static List<Item> replace(List<Item> text, int i, List<Item> part){ return Stream.of(text.subList(0, i), part, text.subList(i + 1, text.size())).flatMap(List::stream).toList(); }
  static List<List<Item>> all(List<Item> pattern){ return IntStream.of(2, 1, 0).mapToObj(i -> with(i, pattern)).distinct().toList(); }
  static String show(List<Item> items){
    return items.stream().map(i -> switch(i){
      case Item.Lit l -> l.text();
      case Item.Form f -> f.nonTerminal();
      case Item.Repeat r -> show(r.element())+" "+r.separator()+".."+r.separator();
    }).collect(Collectors.joining(" "));
  }
}
