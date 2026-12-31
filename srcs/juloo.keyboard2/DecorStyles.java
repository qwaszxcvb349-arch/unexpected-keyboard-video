package juloo.keyboard2;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns plain text into decorated text, the way the "fancy text" keyboards do.
 *
 * Everything here is plain Unicode: the result can be pasted into any app and
 * stays selectable text, not a picture.
 *
 * Two families of styles:
 *  - Latin styles replace each letter with a letter from a decorative Unicode
 *    alphabet (mathematical bold, script, fraktur, circled, ...).
 *  - Arabic styles add combining marks (harakat, lines, waves, tatweel) and
 *    decorative symbols around the text, since Arabic has no such alphabets.
 *
 * A style that cannot be applied to a text (for example a Latin alphabet style
 * on Arabic letters) leaves those characters untouched instead of dropping
 * them.
 */
public final class DecorStyles
{
  /** One decorated variant of a text. */
  public static final class Style
  {
    public final String name;
    public final String sample;
    public final String id;

    Style(String id, String name, String sample)
    {
      this.id = id;
      this.name = name;
      this.sample = sample;
    }
  }

  interface Transform
  {
    String apply(String text);
  }

  private static final class Entry
  {
    final String id;
    final String name;
    final Transform transform;
    final boolean arabic;

    Entry(String id, String name, boolean arabic, Transform transform)
    {
      this.id = id;
      this.name = name;
      this.arabic = arabic;
      this.transform = transform;
    }
  }

  private static final List<Entry> ENTRIES = new ArrayList<Entry>();

  static
  {
    // ---------------------------------------------------------------- Latin
    add("bold", "عريض", false, new Transform() {
      public String apply(String t) { return map_latin(t, "bold"); }
    });
    add("italic", "مائل", false, new Transform() {
      public String apply(String t) { return map_latin(t, "italic"); }
    });
    add("bolditalic", "عريض مائل", false, new Transform() {
      public String apply(String t) { return map_latin(t, "bolditalic"); }
    });
    add("script", "خط اليد", false, new Transform() {
      public String apply(String t) { return map_latin(t, "script"); }
    });
    add("boldscript", "خط اليد عريض", false, new Transform() {
      public String apply(String t) { return map_latin(t, "boldscript"); }
    });
    add("fraktur", "قوطي", false, new Transform() {
      public String apply(String t) { return map_latin(t, "fraktur"); }
    });
    add("boldfraktur", "قوطي عريض", false, new Transform() {
      public String apply(String t) { return map_latin(t, "boldfraktur"); }
    });
    add("doublestruck", "مزدوج", false, new Transform() {
      public String apply(String t) { return map_latin(t, "doublestruck"); }
    });
    add("monospace", "آلة كاتبة", false, new Transform() {
      public String apply(String t) { return map_latin(t, "monospace"); }
    });
    add("sans", "بسيط", false, new Transform() {
      public String apply(String t) { return map_latin(t, "sans"); }
    });
    add("sansbold", "بسيط عريض", false, new Transform() {
      public String apply(String t) { return map_latin(t, "sansbold"); }
    });
    add("sansitalic", "بسيط مائل", false, new Transform() {
      public String apply(String t) { return map_latin(t, "sansitalic"); }
    });
    add("sansbolditalic", "بسيط عريض مائل", false, new Transform() {
      public String apply(String t) { return map_latin(t, "sansbolditalic"); }
    });
    add("circled", "دوائر", false, new Transform() {
      public String apply(String t) { return map_latin(t, "circled"); }
    });
    add("circledneg", "دوائر معتمة", false, new Transform() {
      public String apply(String t) { return map_latin(t, "circledneg"); }
    });
    add("squared", "مربعات", false, new Transform() {
      public String apply(String t) { return map_latin(t, "squared"); }
    });
    add("squaredneg", "مربعات معتمة", false, new Transform() {
      public String apply(String t) { return map_latin(t, "squaredneg"); }
    });
    add("fullwidth", "عريض شرقي", false, new Transform() {
      public String apply(String t) { return map_latin(t, "fullwidth"); }
    });
    add("smallcaps", "حروف صغيرة", false, new Transform() {
      public String apply(String t) { return small_caps(t); }
    });
    add("upsidedown", "مقلوب", false, new Transform() {
      public String apply(String t) { return upside_down(t); }
    });
    add("strike", "مشطوب", false, new Transform() {
      public String apply(String t) { return overlay_each(t, '\u0336'); }
    });
    add("underline", "مسطّر", false, new Transform() {
      public String apply(String t) { return overlay_each(t, '\u0332'); }
    });
    add("doubleunderline", "مسطّر مزدوج", false, new Transform() {
      public String apply(String t) { return overlay_each(t, '\u0333'); }
    });
    add("wavy", "موجة", false, new Transform() {
      public String apply(String t) { return overlay_each(t, '\u0330'); }
    });
    add("spaced", "متباعد", false, new Transform() {
      public String apply(String t) { return spaced(t, ' '); }
    });
    add("hearts", "قلوب", false, new Transform() {
      public String apply(String t) { return wrap(t, "\u2665 ", " \u2665"); }
    });
    add("stars", "نجوم", false, new Transform() {
      public String apply(String t) { return wrap(t, "\u2726 ", " \u2726"); }
    });

    // --------------------------------------------------------------- Arabic
    add("ar_tashkeel", "تشكيل", true, new Transform() {
      public String apply(String t) { return arabic_tashkeel(t); }
    });
    add("ar_tatweel", "تطويل", true, new Transform() {
      public String apply(String t) { return arabic_join(t, '\u0640', 1); }
    });
    add("ar_tatweel_long", "تطويل طويل", true, new Transform() {
      public String apply(String t) { return arabic_join(t, '\u0640', 2); }
    });
    add("ar_tashkeel_tatweel", "تشكيل وتطويل", true, new Transform() {
      public String apply(String t) { return arabic_join(arabic_tashkeel(t), '\u0640', 1); }
    });
    add("ar_line_above", "خط فوق", true, new Transform() {
      public String apply(String t) { return arabic_overlay(t, '\u0304'); }
    });
    add("ar_line_below", "خط تحت", true, new Transform() {
      public String apply(String t) { return arabic_overlay(t, '\u0332'); }
    });
    add("ar_double_below", "خطين تحت", true, new Transform() {
      public String apply(String t) { return arabic_overlay(t, '\u0333'); }
    });
    add("ar_wave", "موجة", true, new Transform() {
      public String apply(String t) { return arabic_overlay(t, '\u0303'); }
    });
    add("ar_dot_above", "نقطة فوق", true, new Transform() {
      public String apply(String t) { return arabic_overlay(t, '\u0307'); }
    });
    add("ar_dots_above", "نقطتين فوق", true, new Transform() {
      public String apply(String t) { return arabic_overlay(t, '\u0308'); }
    });
    add("ar_ring", "دائرة فوق", true, new Transform() {
      public String apply(String t) { return arabic_overlay(t, '\u030a'); }
    });
    add("ar_grave", "مائل", true, new Transform() {
      public String apply(String t) { return arabic_overlay(t, '\u0301'); }
    });
    add("ar_sukun", "سكون", true, new Transform() {
      public String apply(String t) { return arabic_overlay(t, '\u0652'); }
    });
    add("ar_fathatan", "فتحتين", true, new Transform() {
      public String apply(String t) { return arabic_overlay(t, '\u064b'); }
    });
    add("ar_hearts", "قلوب", true, new Transform() {
      public String apply(String t) { return wrap(t, "\u2665 ", " \u2665"); }
    });
    add("ar_hearts_between", "قلوب بين الحروف", true, new Transform() {
      public String apply(String t) { return arabic_between(t, " \u2764 "); }
    });
    add("ar_stars", "نجوم", true, new Transform() {
      public String apply(String t) { return wrap(t, "\u2726 ", " \u2726"); }
    });
    add("ar_brackets", "أقواس", true, new Transform() {
      public String apply(String t) { return wrap(t, "\u300e", "\u300f"); }
    });
    add("ar_brackets_lent", "أقواس مزخرفة", true, new Transform() {
      public String apply(String t) { return wrap(t, "\u3010", "\u3011"); }
    });
    add("ar_quran", "أقواس قرآنية", true, new Transform() {
      public String apply(String t) { return wrap(t, "\uFD3F", "\uFD3E"); }
    });
    add("ar_flower", "ورد", true, new Transform() {
      public String apply(String t) { return wrap(t, "\u2740 ", " \u2740"); }
    });
    add("ar_spaced", "متباعد", true, new Transform() {
      public String apply(String t) { return spaced(t, ' '); }
    });
    add("ar_dots_between", "نقاط بين الحروف", true, new Transform() {
      public String apply(String t) { return arabic_between(t, " \u2022 "); }
    });
    add("ar_ornate", "زخرفة كاملة", true, new Transform() {
      public String apply(String t) {
        return wrap(arabic_join(arabic_tashkeel(t), '\u0640', 1),
            "\u273F ", " \u273F");
      }
    });
    add("ar_ornate_heavy", "زخرفة ثقيلة", true, new Transform() {
      public String apply(String t) {
        return wrap(arabic_overlay(arabic_tashkeel(t), '\u0303'),
            "\u2748 ", " \u2748");
      }
    });
  }

  static void add(String id, String name, boolean arabic, Transform t)
  {
    ENTRIES.add(new Entry(id, name, arabic, t));
  }

  private DecorStyles() {}

  /** All the styles, in display order. */
  public static List<Style> styles(String text)
  {
    List<Style> out = new ArrayList<Style>(ENTRIES.size());
    for (Entry e : ENTRIES)
      out.add(new Style(e.id, e.name, apply(e.id, text)));
    return out;
  }

  public static String[] ids()
  {
    String[] out = new String[ENTRIES.size()];
    for (int i = 0; i < ENTRIES.size(); i++)
      out[i] = ENTRIES.get(i).id;
    return out;
  }

  /** Apply one style by its id. Unknown ids return the text unchanged. */
  public static String apply(String id, String text)
  {
    if (text == null)
      return "";
    for (Entry e : ENTRIES)
      if (e.id.equals(id))
        return e.transform.apply(text);
    return text;
  }

  // ------------------------------------------------------------ Latin maps

  /** Code points of the mathematical alphanumeric alphabets, 26 letters each. */
  private static int[] alphabet(String name)
  {
    if (name.equals("bold")) return range(0x1D400);
    if (name.equals("italic")) return range(0x1D434);
    if (name.equals("bolditalic")) return range(0x1D468);
    if (name.equals("script")) return range(0x1D49C);
    if (name.equals("boldscript")) return range(0x1D4D0);
    if (name.equals("fraktur")) return range(0x1D504);
    if (name.equals("boldfraktur")) return range(0x1D56C);
    if (name.equals("doublestruck")) return range(0x1D538);
    if (name.equals("monospace")) return range(0x1D670);
    if (name.equals("sans")) return range(0x1D5A0);
    if (name.equals("sansbold")) return range(0x1D5D4);
    if (name.equals("sansitalic")) return range(0x1D608);
    if (name.equals("sansbolditalic")) return range(0x1D63C);
    return null;
  }

  private static int[] range(int start)
  {
    int[] out = new int[26];
    for (int i = 0; i < 26; i++)
      out[i] = start + i;
    return out;
  }

  /**
   * The Unicode math alphabets have holes where the letter already existed as
   * a symbol; those are filled with the letter from a nearby alphabet.
   */
  private static int holes(String name, char letter)
  {
    if (name.equals("script"))
      switch (letter)
      {
        case 'B': return 0x212C;
        case 'E': return 0x2130;
        case 'F': return 0x2131;
        case 'H': return 0x210B;
        case 'I': return 0x2110;
        case 'L': return 0x2112;
        case 'M': return 0x2133;
        case 'R': return 0x211B;
        case 'e': return 0x212F;
        case 'g': return 0x210A;
        case 'o': return 0x2134;
      }
    if (name.equals("fraktur"))
      switch (letter)
      {
        case 'C': return 0x212D;
        case 'H': return 0x210C;
        case 'I': return 0x2111;
        case 'R': return 0x211C;
        case 'Z': return 0x2128;
      }
    if (name.equals("doublestruck"))
      switch (letter)
      {
        case 'C': return 0x2102;
        case 'H': return 0x210D;
        case 'N': return 0x2115;
        case 'P': return 0x2119;
        case 'Q': return 0x211A;
        case 'R': return 0x211D;
        case 'Z': return 0x2124;
      }
    return 0;
  }

  static String map_latin(String text, String name)
  {
    if (name.equals("circled") || name.equals("circledneg")
        || name.equals("squared") || name.equals("squaredneg")
        || name.equals("fullwidth"))
      return map_symbols(text, name);
    int[] lower = alphabet(name);
    if (lower == null)
      return text;
    int[] upper = new int[26];
    for (int i = 0; i < 26; i++)
      upper[i] = lower[i] + 26;
    StringBuilder b = new StringBuilder(text.length());
    for (int i = 0; i < text.length(); i++)
    {
      char c = text.charAt(i);
      if (c >= 'a' && c <= 'z')
      {
        int hole = holes(name, c);
        b.appendCodePoint(hole != 0 ? hole : lower[c - 'a']);
      }
      else if (c >= 'A' && c <= 'Z')
      {
        int hole = holes(name, c);
        b.appendCodePoint(hole != 0 ? hole : upper[c - 'A']);
      }
      else
        b.append(c);
    }
    return b.toString();
  }

  private static String map_symbols(String text, String name)
  {
    StringBuilder b = new StringBuilder(text.length());
    for (int i = 0; i < text.length(); i++)
    {
      char c = text.charAt(i);
      if (c >= 'a' && c <= 'z')
        b.appendCodePoint(symbol_for(name, c - 'a', false));
      else if (c >= 'A' && c <= 'Z')
        b.appendCodePoint(symbol_for(name, c - 'A', true));
      else if (c >= '0' && c <= '9' && !name.equals("fullwidth"))
        b.appendCodePoint(symbol_for(name, c - '0', true));
      else if (name.equals("fullwidth") && c >= '!' && c <= '~')
        b.append((char)(c + 0xFEE0));
      else
        b.append(c);
    }
    return b.toString();
  }

  private static int symbol_for(String name, int index, boolean upper)
  {
    if (name.equals("circled"))
    {
      if (upper && index < 26)
        return 0x24B6 + index;
      return 0x24D0 + index;
    }
    if (name.equals("circledneg"))
    {
      if (upper && index < 26)
        return 0x1F150 + index;
      return 0x1F150 + index;
    }
    if (name.equals("squared"))
    {
      if (upper && index < 26)
        return 0x1F130 + index;
      return 0x1F130 + index;
    }
    // squaredneg
    if (upper && index < 26)
      return 0x1F170 + index;
    return 0x1F170 + index;
  }

  static String small_caps(String text)
  {
    String lower = "abcdefghijklmnopqrstuvwxyz";
    String caps = "\u1D00\u0299\u1D04\u1D05\u1D07\u0493\u0262\u029C\u026A\u1D0A\u1D0B\u029F\u1D0D\u0274\u1D0F\u1D18\u01EB\u0280\u0455\u1D1B\u1D1C\u1D20\u1D21x\u028F\u1D22";
    StringBuilder b = new StringBuilder(text.length());
    for (int i = 0; i < text.length(); i++)
    {
      char c = Character.toLowerCase(text.charAt(i));
      int idx = lower.indexOf(c);
      b.append(idx >= 0 ? caps.charAt(idx) : text.charAt(i));
    }
    return b.toString();
  }

  static String upside_down(String text)
  {
    String from = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    int[] to = new int[] {
      0x0250, 0x0071, 0x0254, 0x0070, 0x01DD, 0x025F, 0x0183, 0x0265,
      0x1D09, 0x027E, 0x029E, 0x05DF, 0x026F, 0x0075, 0x006F, 0x0064,
      0x0062, 0x0279, 0x0073, 0x0287, 0x006E, 0x028C, 0x028D, 0x0078,
      0x028E, 0x007A,
      0x2200, 0x0042, 0x0186, 0x15E1, 0x018E, 0x2132, 0x0500, 0x0048,
      0x0049, 0x05DF, 0x029E, 0x2C62, 0x0057, 0x004E, 0x004F, 0x0500,
      0x2118, 0x0053, 0x22A5, 0x2229, 0x028C, 0x028D, 0x0058, 0x2144,
      0x005A,
      0x0030, 0x0196, 0x223F, 0x01B7, 0x01B8, 0x01B5, 0x0039, 0x01B4,
      0x0038, 0x0036
    };
    StringBuilder b = new StringBuilder(text.length());
    for (int i = text.length() - 1; i >= 0; i--)
    {
      char c = text.charAt(i);
      int idx = from.indexOf(c);
      if (idx >= 0 && idx < to.length)
        b.appendCodePoint(to[idx]);
      else
        b.append(c);
    }
    return b.toString();
  }

  static String overlay_each(String text, char mark)
  {
    StringBuilder b = new StringBuilder(text.length() * 2);
    for (int i = 0; i < text.length(); i++)
    {
      char c = text.charAt(i);
      b.append(c);
      if (c != ' ' && c != '\n')
        b.append(mark);
    }
    return b.toString();
  }

  static String spaced(String text, char sep)
  {
    StringBuilder b = new StringBuilder(text.length() * 2);
    for (int i = 0; i < text.length(); i++)
    {
      if (i > 0)
        b.append(sep);
      b.append(text.charAt(i));
    }
    return b.toString();
  }

  static String wrap(String text, String before, String after)
  {
    return before + text + after;
  }

  // ----------------------------------------------------------------- Arabic

  /** Arabic letters that connect to the following letter. */
  static boolean arabic_joins(char c)
  {
    return (c >= '\u0620' && c <= '\u064A' && c != '\u0621' && c != '\u0627'
        && c != '\u062F' && c != '\u0630' && c != '\u0631' && c != '\u0632'
        && c != '\u0648' && c != '\u0629' && c != '\u0649')
        || c == '\u0629';
  }

  static boolean is_arabic(char c)
  {
    return c >= '\u0600' && c <= '\u06FF';
  }

  static String arabic_join(String text, char fill, int count)
  {
    StringBuilder b = new StringBuilder(text.length() * 2);
    for (int i = 0; i < text.length(); i++)
    {
      char c = text.charAt(i);
      b.append(c);
      boolean next_is_arabic = (i + 1 < text.length()) && is_arabic(text.charAt(i + 1));
      if (is_arabic(c) && arabic_joins(c) && next_is_arabic)
        for (int k = 0; k < count; k++)
          b.append(fill);
    }
    return b.toString();
  }

  /** Adds a haraka after every Arabic letter. */
  static String arabic_tashkeel(String text)
  {
    char[] harakat = { '\u064E', '\u0650', '\u064F' }; // fatha, kasra, damma
    StringBuilder b = new StringBuilder(text.length() * 2);
    int n = 0;
    for (int i = 0; i < text.length(); i++)
    {
      char c = text.charAt(i);
      b.append(c);
      if (is_arabic(c))
        b.append(harakat[n++ % harakat.length]);
    }
    return b.toString();
  }

  static String arabic_overlay(String text, char mark)
  {
    StringBuilder b = new StringBuilder(text.length() * 2);
    for (int i = 0; i < text.length(); i++)
    {
      char c = text.charAt(i);
      b.append(c);
      if (is_arabic(c))
        b.append(mark);
    }
    return b.toString();
  }

  static String arabic_between(String text, String between)
  {
    StringBuilder b = new StringBuilder(text.length() * 2);
    for (int i = 0; i < text.length(); i++)
    {
      if (i > 0)
        b.append(between);
      b.append(text.charAt(i));
    }
    return b.toString();
  }
}
