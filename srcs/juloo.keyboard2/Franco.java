package juloo.keyboard2;

import java.util.HashMap;
import java.util.Map;

/** Turns Arabic written with Latin letters (Franco) back into Arabic script. */
public final class Franco
{
  private static final String[][] PAIRS = new String[][]{
    {"kh", "خ"}, {"th", "ث"}, {"dh", "ذ"}, {"sh", "ش"}, {"gh", "غ"},
    {"aa", "ا"}, {"ee", "ي"}, {"ii", "ي"}, {"oo", "و"}, {"uu", "و"},
    {"2", "ء"}, {"3", "ع"}, {"5", "خ"}, {"6", "ط"}, {"7", "ح"}, {"8", "ق"},
    {"9", "ص"}, {"'", "ء"},
    {"a", "ا"}, {"b", "ب"}, {"c", "ك"}, {"d", "د"}, {"e", "ي"}, {"f", "ف"},
    {"g", "ج"}, {"h", "ه"}, {"i", "ي"}, {"j", "ج"}, {"k", "ك"}, {"l", "ل"},
    {"m", "م"}, {"n", "ن"}, {"o", "و"}, {"p", "ب"}, {"q", "ق"}, {"r", "ر"},
    {"s", "س"}, {"t", "ت"}, {"u", "و"}, {"v", "ف"}, {"w", "و"}, {"x", "كس"},
    {"y", "ي"}, {"z", "ز"},
  };

  private static final Map<String, String> MAP = new HashMap<>();

  static
  {
    for (String[] p : PAIRS)
      if (!MAP.containsKey(p[0]))
        MAP.put(p[0], p[1]);
  }

  private Franco() {}

  /** Convert one word or sentence. Unknown characters are kept as they are. */
  public static String to_arabic(String input)
  {
    if (input == null)
      return "";
    StringBuilder out = new StringBuilder();
    String lower = input.toLowerCase();
    int i = 0;
    while (i < lower.length())
    {
      char c = lower.charAt(i);
      if (c == ' ' || c == '\n' || c == '\t')
      {
        out.append(c);
        i++;
        continue;
      }
      String two = i + 1 < lower.length() ? lower.substring(i, i + 2) : null;
      if (two != null && MAP.containsKey(two))
      {
        out.append(MAP.get(two));
        i += 2;
        continue;
      }
      String one = String.valueOf(c);
      if (MAP.containsKey(one))
      {
        out.append(MAP.get(one));
        i++;
        continue;
      }
      out.append(input.charAt(i));
      i++;
    }
    return out.toString();
  }
}
