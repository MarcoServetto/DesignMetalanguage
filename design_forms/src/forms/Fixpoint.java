package forms;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

///Questions of the form "do the items have the form": every question starts with the answer start, until no answer changes.
///A solved question only depends on solved questions, so its answer is final.
final class Fixpoint<Q>{
  private final boolean start;
  private final BiPredicate<Q,Map<List<Item>,Fit>> answer;
  private final Map<Q,Boolean> answers= new HashMap<>();
  private final List<Q> open= new ArrayList<>();
  Fixpoint(boolean start, BiPredicate<Q,Map<List<Item>,Fit>> answer){
    this.start = start;
    this.answer = answer;
  }
  boolean get(Q question){
    if (answers.putIfAbsent(question, start) == null){
      open.add(question);
      if (open.size() == 1){ solve(); }
    }
    return answers.get(question);
  }
  private void solve(){
    var changed= true;
    while (changed){
      var size= open.size();
      var fits= new HashMap<List<Item>,Fit>();
      var flips= List.copyOf(open).stream().filter(q -> answers.get(q) == start && answer.test(q, fits) != start).toList();
      flips.forEach(q -> answers.put(q, !start));
      changed = !flips.isEmpty() || open.size() > size;
    }
    open.clear();
  }
}
