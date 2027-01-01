package juloo.keyboard2.suggestions;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Word suggestions that work without a downloaded dictionary: a small seed
    list of common Arabic words plus the words the user types, learned into
    shared preferences. */
public final class ArabicPredictor
{
  static final String PREFS = "zakhraf_words";
  static final int MAX_LEARNED = 1500;

  static ArabicPredictor _instance;

  public static void init(Context c)
  {
    if (_instance == null && c != null)
      _instance = new ArabicPredictor(c.getApplicationContext());
  }

  public static ArabicPredictor get()
  {
    return _instance;
  }

  /** Common Arabic words, used before the user has typed anything. */
  static final String[] SEED = {
    "يلا", "يعني", "يسطا", "يعم", "يوم", "يبقا", "تمام", "ماشي", "أوي",
    "بس", "خالص", "كمان", "علشان", "حاجة", "دلوقتي", "النهاردة", "بكرة",
    "إن", "شاء", "الله", "الحمد", "ربنا", "يكرمك", "تسلم", "ازيك", "عامل",
    "ايه", "الكلام", "ازاي", "فين", "امتى", "ليه", "عشان", "برضو", "برضه",
    "معلش", "خلاص", "طيب", "أهلا", "صباح", "الخير", "مساء", "نورت", "شكرا",
    "الف", "شكر", "جميل", "حبيبي", "يا", "صحبي", "والله", "انت",
    "انا", "احنا", "هو", "هي", "ممكن", "عايز", "عاوز", "محتاج", "هقولك",
    "قولي", "كلمني", "استنى", "ثانية", "دقيقة", "ساعة", "الصبح", "بالليل",
    "الاسبوع", "الشهر", "السنة", "رمضان", "كريم", "عيد", "مبارك", "كل",
    "سنة", "وأنت", "طيبة", "بخير", "الحمدلله"
  };

  final SharedPreferences _prefs;
  final Map<String, Integer> _learned = new HashMap<String, Integer>();

  /** Bundled Arabic word frequency list, most common first. */
  static final String WORDLIST_ASSET = "ar_words.txt";
  static final String WORDLIST_ASSET_EN = "en_words.txt";
  final List<String> _common = new ArrayList<String>();
  final List<String> _common_norm = new ArrayList<String>();
  final List<String> _common_en = new ArrayList<String>();

  ArabicPredictor(Context c)
  {
    _prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    load_wordlist(c);
    load_wordlist_en(c);
    load();
  }

  /** Read the bundled word list. Runs once, at keyboard startup. */
  void load_wordlist(Context c)
  {
    try
    {
      java.io.BufferedReader r = new java.io.BufferedReader(
          new java.io.InputStreamReader(c.getAssets().open(WORDLIST_ASSET), "UTF-8"));
      String line;
      while ((line = r.readLine()) != null)
      {
        line = line.trim();
        if (line.length() == 0 || line.charAt(0) == '#')
          continue;
        _common.add(line);
        _common_norm.add(normalize(line));
      }
      r.close();
    }
    catch (Exception e) { /* the seed list still works without it */ }
  }

  /** The English list, for the Latin layout. */
  void load_wordlist_en(Context c)
  {
    try
    {
      java.io.BufferedReader r = new java.io.BufferedReader(
          new java.io.InputStreamReader(c.getAssets().open(WORDLIST_ASSET_EN), "UTF-8"));
      String line;
      while ((line = r.readLine()) != null)
      {
        line = line.trim();
        if (line.length() == 0 || line.charAt(0) == '#')
          continue;
        _common_en.add(line);
      }
      r.close();
    }
    catch (Exception e) { /* optional */ }
  }

  /** Whether the word being typed uses Latin letters. */
  static boolean is_latin(String s)
  {
    for (int i = 0; i < s.length(); i++)
    {
      char c = s.charAt(i);
      if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z'))
        return true;
    }
    return false;
  }

  void load()
  {
    try
    {
      for (Map.Entry<String, ?> e : _prefs.getAll().entrySet())
      {
        if (e.getValue() instanceof Integer)
          _learned.put(e.getKey(), (Integer)e.getValue());
      }
    }
    catch (Exception e) { /* ignore corrupt prefs */ }
  }

  /** Record a word the user actually typed. */
  public void learn(String word)
  {
    if (word == null)
      return;
    word = word.trim();
    if (word.length() < 2 || word.length() > 24)
      return;
    Integer c = _learned.get(word);
    int n = (c == null) ? 1 : c + 1;
    _learned.put(word, n);
    try
    {
      SharedPreferences.Editor ed = _prefs.edit();
      ed.putInt(word, n);
      if (_learned.size() > MAX_LEARNED)
        prune(ed);
      ed.apply();
    }
    catch (Exception e) { /* never crash the keyboard over a word */ }
  }

  void prune(SharedPreferences.Editor ed)
  {
    List<Map.Entry<String, Integer>> all =
      new ArrayList<Map.Entry<String, Integer>>(_learned.entrySet());
    Collections.sort(all, new Comparator<Map.Entry<String, Integer>>() {
      public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b)
      { return b.getValue() - a.getValue(); }
    });
    for (int i = MAX_LEARNED / 2; i < all.size(); i++)
    {
      _learned.remove(all.get(i).getKey());
      ed.remove(all.get(i).getKey());
    }
  }

  /** Fill [out] with up to [out.length] suggestions for [prefix]. Returns the
      number of suggestions written. */
  public int suggest(String prefix, String[] out)
  {
    int max = out.length;
    if (prefix == null)
      return 0;
    String p = normalize(prefix);
    if (p.length() == 0)
      return 0;
    List<String> hits = new ArrayList<String>();
    List<Integer> scores = new ArrayList<Integer>();
    for (Map.Entry<String, Integer> e : _learned.entrySet())
      add(hits, scores, e.getKey(), p, e.getValue() * 10 + 100);
    if (is_latin(prefix))
    {
      for (int i = 0; i < _common_en.size(); i++)
        add(hits, scores, _common_en.get(i), p, 5000 - i / 4);
    }
    else
    {
      for (int i = 0; i < _common.size(); i++)
        add(hits, scores, _common.get(i), p, 5000 - i / 4);
    }
    for (String w : SEED)
      add(hits, scores, w, p, 10);
    List<Integer> order = new ArrayList<Integer>();
    for (int i = 0; i < hits.size(); i++)
      order.add(i);
    Collections.sort(order, new Comparator<Integer>() {
      public int compare(Integer a, Integer b)
      { return scores.get(b) - scores.get(a); }
    });
    int n = 0;
    for (int i = 0; i < order.size() && n < max; i++)
      out[n++] = hits.get(order.get(i));
    return n;
  }

  static void add(List<String> hits, List<Integer> scores, String word,
      String prefix, int score)
  {
    if (word == null || word.length() < 2)
      return;
    String w = normalize(word);
    if (!w.startsWith(prefix) || w.equals(prefix))
      return;
    if (hits.contains(word))
      return;
    hits.add(word);
    scores.add(score);
  }

  /** Fold Arabic letter variants so a prefix matches either spelling. */
  static String normalize(String w)
  {
    StringBuilder b = new StringBuilder(w.length());
    for (int i = 0; i < w.length(); i++)
    {
      char c = w.charAt(i);
      switch (c)
      {
        case 'أ': case 'إ': case 'آ': c = 'ا'; break;
        case 'ى': c = 'ي'; break;
        case 'ؤ': c = 'و'; break;
        case 'ئ': c = 'ي'; break;
        case 'ة': c = 'ه'; break;
        default: break;
      }
      if (c == '\u064B' || c == '\u064C' || c == '\u064D' || c == '\u064E'
          || c == '\u064F' || c == '\u0650' || c == '\u0651' || c == '\u0652')
        continue;
      b.append(c);
    }
    return b.toString();
  }
}
