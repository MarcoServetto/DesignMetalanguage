package forms;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

///Questions that depend on each other: every question starts with the answer start, until no answer changes.
///A solved question only depends on solved questions, so its answer is final.
final class Fixpoint<Q,A>{
  private final A start;
  private final Supplier<Function<Q,A>> round;
  private final Map<Q,A> answers= new HashMap<>();
  private final List<Q> open= new ArrayList<>();
  Fixpoint(A start, Supplier<Function<Q,A>> round){
    this.start = start;
    this.round = round;
  }
  A get(Q question){
    if (answers.putIfAbsent(question, start) == null){
      open.add(question);
      if (open.size() == 1){ solve(); }
    }
    return answers.get(question);
  }
  ///The first questions open the last ones, so the last ones are answered first.
  private void solve(){
    var changed= true;
    while (changed){
      var size= open.size();
      var answer= round.get();
      changed = List.copyOf(open).reversed().stream().filter(q -> isChanged(q, answer.apply(q))).count() + open.size() > size;
    }
    open.clear();
  }
  private boolean isChanged(Q question, A answer){ return !answer.equals(answers.put(question, answer)); }
}
