package message;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import model.Slice;
import model.Source;

public final class Message{
  ///The other ones of the same kind are only counted, so one kind never hides another one.
  private static final int maxSameCode= 5;
  private static final int maxPlaces= 6;
  public static final Pattern invisible= Pattern.compile("[\\p{C}\\p{Z}\u034F\u115F\u1160\u17B4\u17B5\u180B-\u180F\u3164\uFE00-\uFE0F\uFFA0&&[^ ]]");
  static String of(List<DesignError> errors){
    var groups= List.copyOf(errors.stream().collect(Collectors.groupingBy(Message::key, LinkedHashMap::new, Collectors.toList())).values());
    var few= IntStream.range(0, groups.size()).filter(i -> groups.subList(0, i).stream().filter(g -> code(g) == code(groups.get(i))).count() < maxSameCode).mapToObj(groups::get).toList();
    var shown= few.stream().map(Message::group).collect(Collectors.joining("\n\n"));
    var more= groups.size() - few.size();
    var noun= noun(errors.getFirst()).toLowerCase();
    return more == 0 ? shown : shown+"\n\n"+(more == 1 ? "1 more "+noun+" is" : more+" more "+noun+"s are")+" not shown.";
  }
  private static Code code(List<DesignError> group){ return group.getFirst().code; }
  private static String key(DesignError e){ return e.code+e.at.text()+e.getMessage(); }
  private static String group(List<DesignError> es){
    var first= of(es.getFirst());
    if (es.size() == 1){ return first; }
    var places= es.stream().skip(1).limit(maxPlaces).collect(Collectors.groupingBy(e -> e.at.source().name(), LinkedHashMap::new,
      Collectors.mapping(e -> ""+(e.at.line() + 1), Collectors.collectingAndThen(Collectors.toCollection(LinkedHashSet::new), ls -> String.join(", ", ls)))));
    var more= es.size() - 1 - maxPlaces;
    return first+"\nThe same "+noun(es.getFirst()).toLowerCase()+" occurs also in "+places.entrySet().stream().map(e -> disp(e.getKey())+(e.getValue().contains(",") ? " lines " : " line ")+e.getValue()).collect(Collectors.joining("; "))
      +(more > 0 ? " and "+more+" more places." : ".");
  }
  private static String of(DesignError e){
    return "In file: "+e.at.source().name()+"\n\n"+excerpt(e)+"\n\nWhile inspecting "+e.inspecting+"\n"+e.getMessage()+"\n"+noun(e)+" "+e.code;
  }
  private static String noun(DesignError e){ return e.code.isWarning() ? "Warning" : "Error"; }
  private static String excerpt(DesignError e){
    var out= new ArrayList<String>();
    var line= e.at.line();
    e.section.filter(s -> s.line() < line).ifPresent(s -> before(out, s, line));
    out.add(numbered(e.at.source(), line));
    out.add(margin(line)+"| "+marks(e));
    return String.join("\n", out);
  }
  private static void before(ArrayList<String> out, Slice head, int line){
    out.add(numbered(head.source(), head.line()));
    var hidden= line - head.line() - 1;
    if (hidden == 1){ out.add(numbered(head.source(), line - 1)); }
    if (hidden > 1){ out.add(margin(line)+"| ... "+hidden+" lines ..."); }
  }
  private static String margin(int line){ return " ".repeat(Math.max(3, (""+(line + 1)).length())); }
  private static String numbered(Source s, int line){ return "%03d| ".formatted(line + 1)+invisible.matcher(s.lines().get(line)).replaceAll("?"); }
  private static String marks(DesignError e){
    var line= e.at.source().lines().get(e.at.line())+" ";
    return IntStream.range(0, Math.max(e.wide.to(), Math.max(e.at.to(), e.at.from() + 1)))
      .filter(i -> !Character.isLowSurrogate(line.charAt(i)))
      .mapToObj(i -> i == e.at.from() || e.at.has(i) ? "^" : e.wide.has(i) ? "~" : " ").collect(Collectors.joining());
  }
  public static String disp(String s){ return s.contains("\"") ? "`"+s+"`" : "\""+s+"\""; }
  public static String disp(List<String> ss){ return ss.stream().map(Message::disp).collect(Collectors.joining(", ")); }
}
