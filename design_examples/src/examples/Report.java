package examples;

import static message.Message.disp;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import examples.Unnoticed.Finding;
import model.Design;
import model.Kind;
import model.Section;
import model.Section.*;
import parser.Lexer;
import printer.Printer;

final class Report{
  private final Printer printer;
  private final World world;
  private final World.Run base;
  private final Map<Relation,List<Search>> users;
  private final Suggested suggested;
  Report(Design design, World world, World.Run base, Map<Relation,List<Search>> users){
    printer = new Printer(new Lexer(design.table()));
    this.world = world;
    this.base = base;
    this.users = users;
    suggested = new Suggested(design.table().names().keySet(), world, base);
  }
  String of(List<Finding> all){
    var relations= all.stream().collect(Collectors.groupingBy(Finding::relation, LinkedHashMap::new, Collectors.toList()));
    var groups= relations.keySet().stream().collect(Collectors.groupingBy(this::key, LinkedHashMap::new, Collectors.toList()));
    return groups.values().stream().map(rs -> rs.stream().collect(Collectors.toMap(r -> r, relations::get, (a, _) -> a, LinkedHashMap::new))).map(this::group).collect(Collectors.joining("\n\n"));
  }
  private Object key(Relation r){ return isUndecided(r) ? users.get(r) : r; }
  private boolean isUndecided(Relation r){ return !users.get(r).isEmpty() && users.get(r).stream().allMatch(Search::isUndecided); }
  private String group(Map<Relation,List<Finding>> all){
    var stories= all.entrySet().stream().flatMap(e -> suggested.of(e.getKey(), e.getValue()).stream()).toList();
    var r= all.keySet().iterator().next();
    var lines= all.values().stream().mapToInt(List::size).sum();
    var end= (stories.size() == 1 ? "This Story checks " : "These Stories check ")+(lines == 1 ? "one" : lines)+" of "+(all.size() == 1 ? "its" : "their")+" lines:";
    var why= isUndecided(r) ? undecided(all.keySet()) : users.get(r).isEmpty() ? head(r)+"\n"+(isUsed(r) ? "Only Defines and Stories with operations use" : "Nothing in the design uses")+" this Signature, so nothing checks its Notations." : unnoticed(r, all.get(r));
    return why+"\n"+(users.get(r).stream().allMatch(Search::isUndecided) ? end : (stories.size() == 1 ? "A Story that notices " : "Two Stories that notice ")+(lines == 1 ? "it:" : "all of them:"))+"\n\n"+String.join("\n\n", stories);
  }
  private String undecided(Collection<Relation> all){
    var stories= users.get(all.iterator().next());
    return "The "+places(stories, "")+(stories.size() == 1 ? " is" : " are")+" not decided, so nothing checks "+(all.size() == 1 ? "this Signature:" : "these "+all.size()+" Signatures:")+all.stream().map(r -> "\n- "+head(r)).collect(Collectors.joining());
  }
  private String unnoticed(Relation r, List<Finding> all){
    var file= file(all.getFirst().change().old());
    var stories= users.get(r).stream().collect(Collectors.partitioningBy(Search::isUndecided));
    var decided= stories.get(false);
    var other= stories.get(true);
    var why= "No Story was found that notices "+(all.size() == 1 ? "this line" : "these lines")+", although the "+places(decided, file)+(decided.size() == 1 ? " uses" : " use")+" this Signature:";
    var lines= all.stream().map(f -> "\n- line "+f.change().line()+" "+disp(f.change().text(printer))+".\n  Without it, "+disp(suggested.text(r, f.example()))+(f.change().isLoss() ? " is not true any more." : " is true too."));
    return head(r)+"\n"+why+lines.collect(Collectors.joining())+(other.isEmpty() ? "" : "\nThe "+places(other, file)+(other.size() == 1 ? " uses it too, but is" : " use it too, but are")+" not decided.");
  }
  String alone(Search s, Notation n){
    var file= file(s.origin);
    return "In all the "+s.examples.size()+" examples of the "+places(List.of(s), "")+", what is required holds by line "+(n.block().head().code().line() + 1)+(file(n).equals(file) ? "" : " of "+file(n))+" alone:\n- \"Notation: "+printer.text(n.conclusion())+"\"\nA mistake in the other Notations of that Signature does not make these examples fail.\n\n";
  }
  private String head(Relation r){
    var signature= (Signature)world.origin.getOrDefault(r.section, r.section);
    return file(signature)+" \"Signature: "+printer.text(signature.text())+"\"";
  }
  private static String file(Section s){ return s.block().head().code().source().name(); }
  private static String places(List<Search> all, String file){
    var lines= all.stream().collect(Collectors.groupingBy(s -> file(s.origin), LinkedHashMap::new, Collectors.mapping(s -> ""+(s.origin.block().head().code().line() + 1), Collectors.toList())));
    return (all.size() == 1 ? "Story at " : "Stories at ")+lines.entrySet().stream().map(e -> (e.getValue().size() == 1 ? "line " : "lines ")+String.join(", ", e.getValue())+(e.getKey().equals(file) ? "" : " of "+e.getKey())).collect(Collectors.joining(" and "));
  }
  private boolean isUsed(Relation r){
    var defines= world.design.relations.stream().filter(d -> d.section.block().kind() == Kind.Define).map(world::uses);
    return Stream.concat(world.stories.keySet().stream().map(base::search).filter(s -> s.usesState).map(world::uses), defines).anyMatch(all -> all.contains(r));
  }
}
