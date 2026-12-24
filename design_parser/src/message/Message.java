package message;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;

public final class Message{
  private static final int maxErrors= 8;
  private static final int maxPlaces= 6;
  static String of(List<DesignError> errors){
    var groups= errors.stream().collect(Collectors.groupingBy(Message::key, LinkedHashMap::new, Collectors.toList()));
    var shown= groups.values().stream().limit(maxErrors).map(Message::group).collect(Collectors.joining("\n\n"));
    var more= groups.size() - maxErrors;
    return more <= 0 ? shown : shown+"\n\n"+more+" more errors are not shown.";
  }
  private static String key(DesignError e){ return e.code+e.at.text()+e.getMessage(); }
  private static String group(List<DesignError> es){
    var first= of(es.getFirst());
    if (es.size() == 1){ return first; }
    var places= es.stream().skip(1).limit(maxPlaces).collect(Collectors.groupingBy(e -> e.at.source().name(), LinkedHashMap::new,
      Collectors.mapping(e -> ""+(e.at.line() + 1), Collectors.joining(", "))));
    var more= es.size() - 1 - maxPlaces;
    return first+"\nThe same error occurs also in "+places.entrySet().stream().map(e -> disp(e.getKey())+" line "+e.getValue()).collect(Collectors.joining("; "))
      +(more > 0 ? " and "+more+" more places." : ".");
  }
  public static String of(DesignError e){
    return "In file: "+e.at.source().name()+"\n\n"+excerpt(e)+"\n\nWhile inspecting "+e.inspecting()+"\n"+e.getMessage()+"\nError "+e.code;
  }
  private static String excerpt(DesignError e){
    var out= new ArrayList<String>();
    var line= e.at.line();
    e.section().filter(s -> s.line() < line).ifPresent(s -> before(out, s, line));
    out.add(numbered(e.at.source(), line));
    out.add("   | "+marks(e));
    return String.join("\n", out);
  }
  private static void before(ArrayList<String> out, Slice head, int line){
    out.add(numbered(head.source(), head.line()));
    var hidden= line - head.line() - 1;
    if (hidden == 1){ out.add(numbered(head.source(), line - 1)); }
    if (hidden > 1){ out.add("   | ... "+hidden+" lines ..."); }
  }
  private static String numbered(Source s, int line){ return "%03d| ".formatted(line + 1)+visible(s.lines().get(line)); }
  private static String marks(DesignError e){
    var line= e.at.source().lines().get(e.at.line());
    var res= " ".repeat(columns(line, e.wide.from()))+"~".repeat(columns(line, e.wide.to()) - columns(line, e.wide.from()));
    var from= columns(line, e.at.from());
    var size= Math.max(1, columns(line, e.at.to()) - from);
    var after= from + size < res.length() ? res.substring(from + size) : "";
    return (res+" ".repeat(from)).substring(0, from)+"^".repeat(size)+after;
  }
  private static int columns(String line, int to){ return line.codePointCount(0, to); }
  private static String visible(String s){
    return s.codePoints().mapToObj(c -> invisible(c) ? "?" : Character.toString(c)).collect(Collectors.joining());
  }
  public static boolean invisible(int c){
    if (c == ' '){ return false; }
    return switch(Character.getType(c)){
      case Character.CONTROL, Character.FORMAT, Character.SURROGATE, Character.UNASSIGNED, Character.PRIVATE_USE,
        Character.SPACE_SEPARATOR, Character.LINE_SEPARATOR, Character.PARAGRAPH_SEPARATOR -> true;
      default -> false;
    };
  }
  public static String disp(String s){ return s.contains("\"") ? "`"+s+"`" : "\""+s+"\""; }
  public static String disp(List<String> ss){ return ss.stream().map(Message::disp).collect(Collectors.joining(", ")); }
}
