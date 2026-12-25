package advice;

import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import model.Kind;

///The longest way to reach each operation with a Define, from an operation of a Story: a Story says what that operation is for, so the count starts again from it.
final class Levels{
  final Map<String,List<String>> chains= new LinkedHashMap<>();
  private final Uses uses;
  private final Set<String> told;
  private final Set<String> seen= new HashSet<>();
  ///Each operation is after its callers, except the callers that it uses, directly or through other operations.
  private final LinkedList<String> order= new LinkedList<>();
  Levels(Uses uses){
    this.uses = uses;
    told = uses.told();
    told.forEach(this::visit);
    uses.names.keySet().forEach(this::visit);
    order.forEach(n -> chains.put(n, chain(n)));
  }
  private void visit(String name){
    if (!uses.is(name, Kind.Define) || !seen.add(name)){ return; }
    uses.direct(name).forEach(this::visit);
    order.addFirst(name);
  }
  private List<String> chain(String name){
    var before= told.contains(name) ? Stream.<String>of() : callers(name).stream().map(c -> chains.getOrDefault(c, List.of())).max(Comparator.comparing(List::size)).stream().flatMap(List::stream);
    return Stream.concat(before, Stream.of(name)).toList();
  }
  private List<String> callers(String name){ return uses.names.keySet().stream().filter(c -> uses.is(c, Kind.Define) && uses.direct(c).contains(name)).toList(); }
}
