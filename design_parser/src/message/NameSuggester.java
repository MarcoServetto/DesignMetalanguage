package message;

import java.util.Collection;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;

public final class NameSuggester{
  private static final double strongSimilarity= 0.6;
  private static final int shortName= 4;
  private static final Map<String,String> lookAlikes= Map.ofEntries(
    Map.entry("->", "→"), Map.entry("<-", "←"), Map.entry("<=", "≤"), Map.entry(">=", "≥"), Map.entry("⩽", "≤"), Map.entry("⩾", "≥"),
    Map.entry("!=", "≠"), Map.entry("==", "="), Map.entry(":=", "≝"), Map.entry("≔", "≝"), Map.entry("≜", "≝"), Map.entry("≐", "≝"),
    Map.entry("−", "-"), Map.entry("–", "-"), Map.entry("…", ".."), Map.entry("∀", "forall"), Map.entry("∨", "or"), Map.entry("¬", "not"),
    Map.entry("lambda", "λ"), Map.entry("Terminals", "Characters"), Map.entry("Aim", "Aim Story"), Map.entry("Accept", "Accept Story"));
  public static String didYouMean(String name, Collection<String> candidates){
    return best(name, candidates).map(b -> "\nDid you mean "+Message.disp(b)+" ?").orElse("");
  }
  public static Optional<String> best(String name, Collection<String> candidates){
    var known= Optional.ofNullable(lookAlikes.get(name)).filter(candidates::contains);
    if (known.isPresent()){ return known; }
    return candidates.stream()
      .filter(c -> c.codePointCount(0, c.length()) > 1 && similarity(name, c) >= strongSimilarity)
      .max(Comparator.comparingDouble((String c) -> similarity(name, c)).thenComparing(Comparator.reverseOrder()));
  }
  private static double similarity(String a, String b){
    if (a.equalsIgnoreCase(b)){ return 0.99; }
    if (a.length() <= shortName){ return isExtension(a, b) ? 0.9 : 0; }
    return 1.0 - distance(a, b) / (double)Math.max(a.length(), b.length());
  }
  ///A short name is similar only to itself with one more letter or a leading symbol.
  private static boolean isExtension(String a, String b){
    return a.length() > 1 && b.length() == a.length() + 1 && (b.startsWith(a) || (b.endsWith(a) && !Character.isLetter(b.charAt(0))));
  }
  private static int distance(String a, String b){
    var d= new int[a.length() + 1][b.length() + 1];
    for (int i= 0; i <= a.length(); i += 1){
      for (int j= 0; j <= b.length(); j += 1){
        d[i][j] = i * j == 0 ? i + j : Math.min(Math.min(d[i][j - 1], d[i - 1][j]) + 1, d[i - 1][j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
      }
    }
    return d[a.length()][b.length()];
  }
}
