package juloo.keyboard2;

import android.content.SharedPreferences;
import android.view.inputmethod.InputConnection;
import java.util.HashMap;
import java.util.HashSet;

/**
 * Auto-correct while typing, for Arabic and for Franco.
 *
 * Arabic: the words that are almost always typed wrong (اللة، هاذا، لاكن…)
 * and the repeated letters of fast typing are fixed when the word ends.
 * Franco: a word written with Latin letters and Franco digits (7abiby، 3araby)
 * is turned into Arabic script.
 *
 * Nothing is downloaded: both lists are in this file. Every correction is a
 * whole word, the rest of the sentence is never touched.
 */
public final class AutoCorrect
{
  public static final String KEY_ARABIC = "autocorrect_arabic";
  public static final String KEY_FRANCO = "franco_arabic";

  /** Words almost always typed wrong, and their fix. */
  private static final String[][] WORDS = {
    { "اللة", "الله" },
    { "واللة", "والله" },
    { "باللة", "بالله" },
    { "ياللة", "يا الله" },
    { "لاكن", "لكن" },
    { "لاكنه", "لكنه" },
    { "هاذا", "هذا" },
    { "هاذه", "هذه" },
    { "هذة", "هذه" },
    { "الذى", "الذي" },
    { "التى", "التي" },
    { "إسم", "اسم" },
    { "إبن", "ابن" },
    { "شئ", "شيء" },
    { "شيئ", "شيء" },
    { "مسؤل", "مسؤول" },
    { "مسئول", "مسؤول" },
    { "رأيس", "رئيس" },
    { "بأذن", "بإذن" },
    { "مثلأ", "مثلاً" },
    { "مساءا", "مساءً" },
    { "صباحا", "صباحاً" },
    { "شكرا", "شكراً" },
    { "دائما", "دائماً" },
    { "انشالله", "إن شاء الله" },
    { "إنشالله", "إن شاء الله" },
    { "انشاءالله", "إن شاء الله" },
    { "ماشاءالله", "ما شاء الله" },
    { "باذنالله", "بإذن الله" },
    { "استغفرالله", "أستغفر الله" },
    { "الحمدلله", "الحمد لله" },
    { "بسمالله", "بسم الله" },
    { "يالله", "يا الله" },
    { "اللهمصلي", "اللهم صل" },
    { "جزاكاللهخير", "جزاك الله خيراً" },
  };

  /** Two or three words typed together. */
  private static final String[][] PHRASES = {
    { "ان شاء الله", "إن شاء الله" },
    { "إنشاء الله", "إن شاء الله" },
    { "انشاء الله", "إن شاء الله" },
    { "ماشاء الله", "ما شاء الله" },
    { "باذن الله", "بإذن الله" },
    { "اللهم صلي", "اللهم صل" },
    { "لا اله الا الله", "لا إله إلا الله" },
    { "لا اله إلا الله", "لا إله إلا الله" },
    { "ان لله وان اليه راجعون", "إنا لله وإنا إليه راجعون" },
  };

  /** English words that must never be turned into Arabic script. */
  private static final String[] ENGLISH = {
    "the", "this", "that", "these", "those", "there", "their", "them", "they",
    "then", "than", "thank", "thanks", "think", "thing", "three", "through",
    "with", "without", "which", "while", "white", "what", "when", "where",
    "who", "why", "how", "she", "should", "shall", "ship", "shop", "short",
    "show", "shut", "and", "are", "was", "were", "for", "not", "but", "have",
    "has", "had", "from", "you", "your", "our", "out", "about", "after",
    "before", "again", "still", "just", "only", "also", "more", "most", "much",
    "many", "some", "any", "every", "each", "both", "other", "same", "very",
    "too", "yes", "okay", "hello", "love", "good", "morning", "night", "sorry",
    "sure", "please", "month", "path", "math", "both", "with", "health",
    "theatre", "theme", "theory", "thousand", "third", "thursday", "shirt",
    "shed", "shelf", "shame", "shape", "share", "sharp", "shelter", "shift",
    "shine", "shock", "shoe", "shoot", "shore", "shoulder", "shout", "shuffle",
  };

  private static final HashMap<String, String> WORD_MAP = new HashMap<String, String>();
  private static final HashMap<String, String> PHRASE_MAP = new HashMap<String, String>();
  private static final HashSet<String> ENGLISH_SET = new HashSet<String>();

  static
  {
    for (String[] pair : WORDS)
      if (!WORD_MAP.containsKey(pair[0]))
        WORD_MAP.put(pair[0], pair[1]);
    for (String[] pair : PHRASES)
      if (!PHRASE_MAP.containsKey(pair[0]))
        PHRASE_MAP.put(pair[0], pair[1]);
    for (String word : ENGLISH)
      ENGLISH_SET.add(word);
  }

  private AutoCorrect() {}

  /* ---- Arabic -------------------------------------------------------- */

  /** The fix of one Arabic word, or the word itself. */
  public static String correct_arabic(String word)
  {
    if (word == null || word.length() < 2)
      return word;
    String squeezed = squeeze(word);
    String fixed = WORD_MAP.get(squeezed);
    if (fixed != null)
      return fixed;
    return squeezed;
  }

  /** Collapse a run of three or more of the same Arabic letter to one. */
  static String squeeze(String word)
  {
    StringBuilder out = new StringBuilder(word.length());
    for (int i = 0; i < word.length(); i++)
    {
      char c = word.charAt(i);
      int run = 1;
      while (i + run < word.length() && word.charAt(i + run) == c)
        run++;
      if (run >= 3 && is_arabic(c))
        out.append(c);
      else
        out.append(word, i, i + run);
      i += run - 1;
    }
    return out.toString();
  }

  static boolean is_arabic(char c)
  {
    return c >= '\u0621' && c <= '\u064A';
  }

  /* ---- Franco -------------------------------------------------------- */

  /** Whether [word] looks like Arabic written with Latin letters. */
  public static boolean is_franco(String word)
  {
    if (word == null || word.length() < 2)
      return false;
    String lower = word.toLowerCase();
    boolean digit = false;
    boolean latin = false;
    for (int i = 0; i < lower.length(); i++)
    {
      char c = lower.charAt(i);
      if (c >= '0' && c <= '9')
      {
        if (c != '0' && c != '1' && c != '4')
          digit = true;
      }
      else if ((c >= 'a' && c <= 'z') || c == '\'' || c == '-')
        latin = true;
      else
        return false;
    }
    if (!latin)
      return false;
    if (ENGLISH_SET.contains(lower))
      return false;
    if (digit)
      return true;
    // No Franco digit: only the letter pairs that Arabic needs anyway.
    return lower.contains("kh") || lower.contains("sh") || lower.contains("dh")
      || lower.contains("gh") || lower.contains("aa") || lower.contains("ee")
      || lower.contains("oo") || lower.contains("ou") || lower.contains("th");
  }

  /** Turn a Franco word into Arabic script, keeping the rest as it is. */
  public static String franco_to_arabic(String word)
  {
    return Franco.to_arabic(word);
  }

  /* ---- The typing hook ----------------------------------------------- */

  /** Fix [word] with whichever rule applies, or return it unchanged. */
  public static String correct(String word, SharedPreferences prefs)
  {
    if (word == null || word.isEmpty())
      return word;
    if (prefs.getBoolean(KEY_FRANCO, false) && is_franco(word))
      return franco_to_arabic(word);
    if (prefs.getBoolean(KEY_ARABIC, true) && has_arabic(word))
      return correct_arabic(word);
    return word;
  }

  static boolean has_arabic(String word)
  {
    for (int i = 0; i < word.length(); i++)
      if (is_arabic(word.charAt(i)))
        return true;
    return false;
  }

  /**
   * Correct what was just typed, before the cursor. Called by the keyboard
   * when a word ends. Returns whether the text was replaced.
   */
  public static boolean apply_before_cursor(InputConnection conn,
      SharedPreferences prefs)
  {
    if (conn == null)
      return false;
    CharSequence before = conn.getTextBeforeCursor(200, 0);
    if (before == null)
      return false;
    String text = before.toString();
    int end = text.length();
    int stop = end;
    while (stop > 0 && Character.isWhitespace(text.charAt(stop - 1)))
      stop--;
    if (stop == 0)
      return false;
    // A two or three word phrase first, then the single word.
    int start = word_start(text, stop);
    for (int words = 3; words >= 2; words--)
    {
      int from = start;
      for (int i = 1; i < words; i++)
      {
        if (from == 0)
          break;
        from = word_start(text, from - 1);
      }
      if (from == start)
        continue;
      String phrase = text.substring(from, stop);
      String fixed = PHRASE_MAP.get(phrase);
      if (fixed == null)
        fixed = PHRASE_MAP.get(phrase.trim());
      if (fixed != null)
        return replace(conn, text, from, end, fixed);
    }
    String word = text.substring(start, stop);
    String corrected = correct(word, prefs);
    if (corrected == null || corrected.equals(word))
      return false;
    return replace(conn, text, start, end, corrected);
  }

  private static int word_start(String text, int end)
  {
    int start = end;
    while (start > 0 && !Character.isWhitespace(text.charAt(start - 1)))
      start--;
    return start;
  }

  private static boolean replace(InputConnection conn, String text, int start,
      int end, String replacement)
  {
    conn.deleteSurroundingText(end - start, 0);
    conn.commitText(replacement + text.substring(end), 1);
    return true;
  }
}
