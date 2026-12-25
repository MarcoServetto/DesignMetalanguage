package forms;

import java.util.List;
import java.util.function.Function;

///Some items of a form. Two equal chunks of a language are the same object, so finding an answer about a chunk is fast.
final class Chunk{
  final List<Item> items;
  private final Function<List<Item>,Chunk> unique;
  private final Chunk[] starts;
  private final Chunk[] ends;
  Chunk(List<Item> items, Function<List<Item>,Chunk> unique){
    this.items = List.copyOf(items);
    this.unique = unique;
    starts = new Chunk[items.size() + 1];
    ends = new Chunk[items.size() + 1];
  }
  int size(){ return items.size(); }
  Chunk start(int to){ return starts[to] != null ? starts[to] : (starts[to] = unique.apply(items.subList(0, to))); }
  Chunk end(int from){ return ends[from] != null ? ends[from] : (ends[from] = unique.apply(items.subList(from, items.size()))); }
}
