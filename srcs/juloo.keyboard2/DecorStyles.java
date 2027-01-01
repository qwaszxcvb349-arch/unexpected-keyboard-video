package juloo.keyboard2;

import android.content.Context;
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
 *
 * The display name of every style is a resource (tt_style_*) so the panel can
 * follow the phone's language; the ids are stable and are what the settings
 * and the tests use.
 */
public final class DecorStyles
{
  /** Which family of styles to list. */
  public static final int FILTER_ALL = 0;
  public static final int FILTER_LATIN = 1;
  public static final int FILTER_ARABIC = 2;

  /** One decorated variant of a text. */
  public static final class Style
  {
    public final String id;
    public final String name;
    public final String sample;
    public final boolean arabic;

    Style(String id, String name, String sample, boolean arabic)
    {
      this.id = id;
      this.name = name;
      this.sample = sample;
      this.arabic = arabic;
    }
  }

  interface Transform
  {
    String apply(String text);
  }

  private static final class Entry
  {
    final String id;
    final int name_res;
    final boolean arabic;
    final Transform transform;

    Entry(String id, int name_res, boolean arabic, Transform transform)
    {
      this.id = id;
      this.name_res = name_res;
      this.arabic = arabic;
      this.transform = transform;
    }
  }

  private static final List<Entry> ENTRIES = new ArrayList<Entry>();

  static
  {
    // ---------------------------------------------------------------- Latin
    add("bold", R.string.tt_style_bold, false, new Transform() {
      public String apply(String t) { return map_latin(t, "bold"); }
    });
    add("italic", R.string.tt_style_italic, false, new Transform() {
      public String apply(String t) { return map_latin(t, "italic"); }
    });
    add("bolditalic", R.string.tt_style_bolditalic, false, new Transform() {
      public String apply(String t) { return map_latin(t, "bolditalic"); }
    });
    add("script", R.string.tt_style_script, false, new Transform() {
      public String apply(String t) { return map_latin(t, "script"); }
    });
    add("boldscript", R.string.tt_style_boldscript, false, new Transform() {
      public String apply(String t) { return map_latin(t, "boldscript"); }
    });
    add("fraktur", R.string.tt_style_fraktur, false, new Transform() {
      public String apply(String t) { return map_latin(t, "fraktur"); }
    });
    add("boldfraktur", R.string.tt_style_boldfraktur, false, new Transform() {
      public String apply(String t) { return map_latin(t, "boldfraktur"); }
    });
    add("doublestruck", R.string.tt_style_doublestruck, false, new Transform() {
      public String apply(String t) { return map_latin(t, "doublestruck"); }
    });
    add("monospace", R.string.tt_style_monospace, false, new Transform() {
      public String apply(String t) { return map_latin(t, "monospace"); }
    });
    add("sans", R.string.tt_style_sans, false, new Transform() {
      public String apply(String t) { return map_latin(t, "sans"); }
    });
    add("sansbold", R.string.tt_style_sansbold, false, new Transform() {
      public String apply(String t) { return map_latin(t, "sansbold"); }
    });
    add("sansitalic", R.string.tt_style_sansitalic, false, new Transform() {
      public String apply(String t) { return map_latin(t, "sansitalic"); }
    });
    add("sansbolditalic", R.string.tt_style_sansbolditalic, false, new Transform() {
      public String apply(String t) { return map_latin(t, "sansbolditalic"); }
    });
    add("circled", R.string.tt_style_circled, false, new Transform() {
      public String apply(String t) { return map_latin(t, "circled"); }
    });
    add("circledneg", R.string.tt_style_circledneg, false, new Transform() {
      public String apply(String t) { return map_latin(t, "circledneg"); }
    });
    add("squared", R.string.tt_style_squared, false, new Transform() {
      public String apply(String t) { return map_latin(t, "squared"); }
    });
    add("squaredneg", R.string.tt_style_squaredneg, false, new Transform() {
      public String apply(String t) { return map_latin(t, "squaredneg"); }
    });
    add("fullwidth", R.string.tt_style_fullwidth, false, new Transform() {
      public String apply(String t) { return map_latin(t, "fullwidth"); }
    });
    add("smallcaps", R.string.tt_style_smallcaps, false, new Transform() {
      public String apply(String t) { return small_caps(t); }
    });
    add("upsidedown", R.string.tt_style_upsidedown, false, new Transform() {
      public String apply(String t) { return upside_down(t); }
    });
    add("strike", R.string.tt_style_strike, false, new Transform() {
      public String apply(String t) { return overlay_each(t, '\u0336'); }
    });
    add("underline", R.string.tt_style_underline, false, new Transform() {
      public String apply(String t) { return overlay_each(t, '\u0332'); }
    });
    add("doubleunderline", R.string.tt_style_doubleunderline, false, new Transform() {
      public String apply(String t) { return overlay_each(t, '\u0333'); }
    });
    add("wavy", R.string.tt_style_wavy, false, new Transform() {
      public String apply(String t) { return overlay_each(t, '\u0330'); }
    });
    add("spaced", R.string.tt_style_spaced, false, new Transform() {
      public String apply(String t) { return spaced(t, ' '); }
    });
    add("hearts", R.string.tt_style_hearts, false, new Transform() {
      public String apply(String t) { return wrap(t, "\u2665 ", " \u2665"); }
    });
    add("stars", R.string.tt_style_stars, false, new Transform() {
      public String apply(String t) { return wrap(t, "\u2726 ", " \u2726"); }
    });

    // --------------------------------------------------------------- Arabic
    add("ar_tashkeel", R.string.tt_style_ar_tashkeel, true, new Transform() {
      public String apply(String t) { return arabic_tashkeel(t); }
    });
    add("ar_tatweel", R.string.tt_style_ar_tatweel, true, new Transform() {
      public String apply(String t) { return arabic_join(t, '\u0640', 1); }
    });
    add("ar_tatweel_long", R.string.tt_style_ar_tatweel_long, true, new Transform() {
      public String apply(String t) { return arabic_join(t, '\u0640', 2); }
    });
    add("ar_tashkeel_tatweel", R.string.tt_style_ar_tashkeel_tatweel, true, new Transform() {
      public String apply(String t) { return arabic_join(arabic_tashkeel(t), '\u0640', 1); }
    });
    add("ar_line_above", R.string.tt_style_ar_line_above, true, new Transform() {
      public String apply(String t) { return arabic_overlay(t, '\u0304'); }
    });
    add("ar_line_below", R.string.tt_style_ar_line_below, true, new Transform() {
      public String apply(String t) { return arabic_overlay(t, '\u0332'); }
    });
    add("ar_double_below", R.string.tt_style_ar_double_below, true, new Transform() {
      public String apply(String t) { return arabic_overlay(t, '\u0333'); }
    });
    add("ar_wave", R.string.tt_style_ar_wave, true, new Transform() {
      public String apply(String t) { return arabic_overlay(t, '\u0303'); }
    });
    add("ar_dot_above", R.string.tt_style_ar_dot_above, true, new Transform() {
      public String apply(String t) { return arabic_overlay(t, '\u0307'); }
    });
    add("ar_dots_above", R.string.tt_style_ar_dots_above, true, new Transform() {
      public String apply(String t) { return arabic_overlay(t, '\u0308'); }
    });
    add("ar_ring", R.string.tt_style_ar_ring, true, new Transform() {
      public String apply(String t) { return arabic_overlay(t, '\u030a'); }
    });
    add("ar_grave", R.string.tt_style_ar_grave, true, new Transform() {
      public String apply(String t) { return arabic_overlay(t, '\u0301'); }
    });
    add("ar_sukun", R.string.tt_style_ar_sukun, true, new Transform() {
      public String apply(String t) { return arabic_overlay(t, '\u0652'); }
    });
    add("ar_fathatan", R.string.tt_style_ar_fathatan, true, new Transform() {
      public String apply(String t) { return arabic_overlay(t, '\u064b'); }
    });
    add("ar_hearts", R.string.tt_style_ar_hearts, true, new Transform() {
      public String apply(String t) { return wrap(t, "\u2665 ", " \u2665"); }
    });
    add("ar_hearts_between", R.string.tt_style_ar_hearts_between, true, new Transform() {
      public String apply(String t) { return arabic_between(t, " \u2764 "); }
    });
    add("ar_stars", R.string.tt_style_ar_stars, true, new Transform() {
      public String apply(String t) { return wrap(t, "\u2726 ", " \u2726"); }
    });
    add("ar_brackets", R.string.tt_style_ar_brackets, true, new Transform() {
      public String apply(String t) { return wrap(t, "\u300e", "\u300f"); }
    });
    add("ar_brackets_lent", R.string.tt_style_ar_brackets_lent, true, new Transform() {
      public String apply(String t) { return wrap(t, "\u3010", "\u3011"); }
    });
    add("ar_quran", R.string.tt_style_ar_quran, true, new Transform() {
      public String apply(String t) { return wrap(t, "\uFD3F", "\uFD3E"); }
    });
    add("ar_flower", R.string.tt_style_ar_flower, true, new Transform() {
      public String apply(String t) { return wrap(t, "\u2740 ", " \u2740"); }
    });
    add("ar_spaced", R.string.tt_style_ar_spaced, true, new Transform() {
      public String apply(String t) { return spaced(t, ' '); }
    });
    add("ar_dots_between", R.string.tt_style_ar_dots_between, true, new Transform() {
      public String apply(String t) { return arabic_between(t, " \u2022 "); }
    });
    add("ar_ornate", R.string.tt_style_ar_ornate, true, new Transform() {
      public String apply(String t) {
        return wrap(arabic_join(arabic_tashkeel(t), '\u0640', 1),
            "\u273F ", " \u273F");
      }
    });
    add("ar_ornate_heavy", R.string.tt_style_ar_ornate_heavy, true, new Transform() {
      public String apply(String t) {
        return wrap(arabic_overlay(arabic_tashkeel(t), '\u0303'),
            "\u2748 ", " \u2748");
      }
    });
  }

  static void add(String id, int name_res, boolean arabic, Transform t)
  {
    ENTRIES.add(new Entry(id, name_res, arabic, t));
  }

  private DecorStyles() {}

  /** Every style, in display order. */
  public static List<Style> styles(Context context, String text)
  {
    return styles(context, text, FILTER_ALL);
  }

  /** The styles of one family, in display order. */
  public static List<Style> styles(Context context, String text, int filter)
  {
    List<Style> out = new ArrayList<Style>(ENTRIES.size());
    for (Entry e : ENTRIES)
    {
      if (filter == FILTER_LATIN && e.arabic)
        continue;
      if (filter == FILTER_ARABIC && !e.arabic)
        continue;
      String name = context == null ? e.id : context.getString(e.name_res);
      out.add(new Style(e.id, name, apply(e.id, text), e.arabic));
    }
    return out;
  }

  /** How many styles one family has. */
  public static int count(int filter)
  {
    int n = 0;
    for (Entry e : ENTRIES)
    {
      if (filter == FILTER_LATIN && e.arabic)
        continue;
      if (filter == FILTER_ARABIC && !e.arabic)
        continue;
      n++;
    }
    return n;
  }

  public static String[] ids()
  {
    String[] out = new String[ENTRIES.size()];
    for (int i = 0; i < ENTRIES.size(); i++)
      out[i] = ENTRIES.get(i).id;
    return out;
  }

  /** The style with this id, or null. */
  public static Style find(Context context, String id, String text)
  {
    for (Entry e : ENTRIES)
      if (e.id.equals(id))
        return new Style(e.id, context == null ? e.id : context.getString(e.name_res),
            apply(e.id, text), e.arabic);
    return null;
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
    // Every alphabet starts with the 26 capitals and holds the small letters
    // 26 code points further on.
    int[] capitals = alphabet(name);
    if (capitals == null)
      return text;
    StringBuilder b = new StringBuilder(text.length());
    for (int i = 0; i < text.length(); i++)
    {
      char c = text.charAt(i);
      if (c >= 'a' && c <= 'z')
      {
        int hole = holes(name, c);
        b.appendCodePoint(hole != 0 ? hole : capitals[c - 'a'] + 26);
      }
      else if (c >= 'A' && c <= 'Z')
      {
        int hole = holes(name, c);
        b.appendCodePoint(hole != 0 ? hole : capitals[c - 'A']);
      }
      else
        b.append(c);
    }
    return b.toString();
  }

  private static String map_symbols(String text, String name)
  {
    StringBuilder b = new StringBuilder(text.length());
    // The wide style is a plain shift of the printable ASCII block, letters
    // and digits included.
    if (name.equals("fullwidth"))
    {
      for (int i = 0; i < text.length(); i++)
      {
        char c = text.charAt(i);
        if (c >= '!' && c <= '~')
          b.append((char)(c + 0xFEE0));
        else
          b.append(c);
      }
      return b.toString();
    }
    for (int i = 0; i < text.length(); i++)
    {
      char c = text.charAt(i);
      if (c >= 'a' && c <= 'z')
        b.appendCodePoint(letter_symbol(name, c - 'a', false));
      else if (c >= 'A' && c <= 'Z')
        b.appendCodePoint(letter_symbol(name, c - 'A', true));
      else if (c >= '0' && c <= '9')
      {
        int digit = digit_symbol(name, c - '0');
        if (digit != 0)
          b.appendCodePoint(digit);
        else
          b.append(c);
      }
      else
        b.append(c);
    }
    return b.toString();
  }

  /** The circled and squared letters. There are no lowercase negative ones. */
  private static int letter_symbol(String name, int index, boolean upper)
  {
    if (name.equals("circled"))
      return upper ? 0x24B6 + index : 0x24D0 + index;
    if (name.equals("circledneg"))
      return 0x1F150 + index;
    if (name.equals("squared"))
      return 0x1F130 + index;
    return 0x1F170 + index; // squaredneg
  }

  /**
   * The digits of the circled styles. The squared styles have no digits, so 0
   * means "leave the digit alone" instead of replacing it with a letter.
   */
  private static int digit_symbol(String name, int digit)
  {
    if (name.equals("circled"))
      return digit == 0 ? 0x24EA : 0x245F + digit;
    if (name.equals("circledneg"))
      return digit == 0 ? 0x24FF : 0x2775 + digit;
    return 0;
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
      boolean already = (i + 1 < text.length()) && text.charAt(i + 1) == mark;
      if (!is_combining(c) && c != ' ' && c != '\n' && !already)
        b.append(mark);
    }
    return b.toString();
  }

  static String spaced(String text, char sep)
  {
    StringBuilder b = new StringBuilder(text.length() * 2);
    for (int i = 0; i < text.length(); i++)
    {
      if (i > 0 && !is_combining(text.charAt(i)))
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

  /**
   * Arabic letters that connect to the following letter. The letters that
   * never join forward are hamza, the four alef forms, waw with hamza, teh
   * marbuta, dal, thal, ra, zay, waw and alef maqsura; everything else in the
   * block does, tatweel included.
   */
  static boolean arabic_joins(char c)
  {
    if (c < '\u0620' || c > '\u064A')
      return false;
    switch (c)
    {
      case '\u0621': // hamza
      case '\u0622': // alef with madda
      case '\u0623': // alef with hamza above
      case '\u0624': // waw with hamza
      case '\u0625': // alef with hamza below
      case '\u0627': // alef
      case '\u0629': // teh marbuta
      case '\u062F': // dal
      case '\u0630': // thal
      case '\u0631': // ra
      case '\u0632': // zay
      case '\u0648': // waw
      case '\u0649': // alef maqsura
        return false;
    }
    return true;
  }

  static boolean is_arabic(char c)
  {
    return c >= '\u0600' && c <= '\u06FF';
  }

  /** A mark that sits on another character instead of taking a slot. */
  static boolean is_combining(char c)
  {
    int type = Character.getType(c);
    return type == Character.NON_SPACING_MARK
      || type == Character.ENCLOSING_MARK
      || type == Character.COMBINING_SPACING_MARK;
  }

  static String arabic_join(String text, char fill, int count)
  {
    StringBuilder b = new StringBuilder(text.length() * 2);
    char base = 0;
    for (int i = 0; i < text.length(); i++)
    {
      char c = text.charAt(i);
      b.append(c);
      if (!is_combining(c))
        base = c;
      // A letter and the marks on it are one cluster: the fill only goes
      // after the whole cluster, otherwise a mark would sit on the fill.
      boolean cluster_ends = (i + 1 >= text.length())
        || !is_combining(text.charAt(i + 1));
      if (!cluster_ends)
        continue;
      boolean next_is_letter = (i + 1 < text.length())
        && is_arabic(text.charAt(i + 1)) && !is_combining(text.charAt(i + 1));
      if (base != 0 && is_arabic(base) && arabic_joins(base) && next_is_letter)
        for (int k = 0; k < count; k++)
          b.append(fill);
    }
    return b.toString();
  }

  /**
   * Adds a haraka after every Arabic letter. Existing marks are left alone, so
   * a text that is already vocalised does not get a second layer.
   */
  static String arabic_tashkeel(String text)
  {
    char[] harakat = { '\u064E', '\u0650', '\u064F' }; // fatha, kasra, damma
    StringBuilder b = new StringBuilder(text.length() * 2);
    int n = 0;
    for (int i = 0; i < text.length(); i++)
    {
      char c = text.charAt(i);
      b.append(c);
      if (!is_arabic(c) || is_combining(c) || c == '\u0640')
        continue;
      // Already vocalised: leave the existing mark alone.
      boolean has_mark = (i + 1 < text.length()) && is_combining(text.charAt(i + 1));
      if (!has_mark)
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
      if (!is_arabic(c) || is_combining(c) || c == '\u0640')
        continue;
      boolean has_mark = (i + 1 < text.length()) && is_combining(text.charAt(i + 1));
      if (!has_mark)
        b.append(mark);
    }
    return b.toString();
  }

  static String arabic_between(String text, String between)
  {
    StringBuilder b = new StringBuilder(text.length() * 2);
    boolean first = true;
    for (int i = 0; i < text.length(); i++)
    {
      char c = text.charAt(i);
      if (!is_combining(c))
      {
        if (!first)
          b.append(between);
        first = false;
      }
      b.append(c);
    }
    return b.toString();
  }
}
