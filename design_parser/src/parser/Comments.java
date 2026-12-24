package parser;

final class Comments{
  static String code(String line){
    var inString= false;
    for (int i= 0; i < line.length(); i += 1){
      if (line.charAt(i) == '"'){ inString = !inString; }
      if (!inString && line.startsWith("//", i)){ return line.substring(0, i).stripTrailing(); }
    }
    return line;
  }
}
