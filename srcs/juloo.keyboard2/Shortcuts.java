package juloo.keyboard2;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputConnection;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/**
 * Text shortcuts: a short word that expands into a full sentence while typing,
 * and the panel that manages them.
 *
 * The list is stored in the preferences, one entry per line. [apply_before_cursor]
 * is the whole typing side: the keyboard calls it when a word ends (space or
 * enter), and it replaces the word with its sentence if the word is a shortcut.
 *
 * This file also holds [Typing], the Arabic/English digit and Arabic
 * punctuation rules that the typing path applies to a committed key.
 */
public final class Shortcuts
{
  public interface Callback
  {
    /** The word being typed in the app, the candidate shortcut word. */
    String word_before_cursor();
    /** Back to the keyboard. */
    void close_shortcuts();
  }

  public static final String PREFS_KEY = "text_shortcuts";
  public static final String KEY_ENABLED = "shortcuts_enabled";

  private static final char ENTRY_SEP = '\u001e';
  private static final char FIELD_SEP = '\u001f';

  private final Context _context;
  private final Callback _callback;
  private final SharedPreferences _prefs;
  private final LinearLayout _root;
  private final ScrollView _scroll;
  private final LinearLayout _entries;
  private final LinearLayout _phrase_list;
  private final TextView _word_view;
  private final TextView _sentence_view;
  private final TextView _save_view;
  private final TextView _enabled_view;
  private String _word = "";
  private String _sentence = "";

  public Shortcuts(Context context, Callback callback)
  {
    _context = context;
    _callback = callback;
    _prefs = DirectBootAwarePreferences.get_shared_preferences(context);
    _root = new LinearLayout(context);
    _root.setOrientation(LinearLayout.VERTICAL);
    _scroll = new ScrollView(context);
    _scroll.addView(_root);
    _entries = new LinearLayout(context);
    _entries.setOrientation(LinearLayout.VERTICAL);
    _phrase_list = new LinearLayout(context);
    _phrase_list.setOrientation(LinearLayout.VERTICAL);
    _word_view = new TextView(context);
    _sentence_view = new TextView(context);
    _save_view = new TextView(context);
    _enabled_view = new TextView(context);
    build();
  }

  public View view()
  {
    return _scroll;
  }

  /* ---- The list ------------------------------------------------------ */

  public static List<String[]> load(SharedPreferences prefs)
  {
    List<String[]> entries = new ArrayList<String[]>();
    String raw = prefs.getString(PREFS_KEY, "");
    if (raw == null || raw.isEmpty())
      return entries;
    for (String entry : raw.split(String.valueOf(ENTRY_SEP)))
    {
      int sep = entry.indexOf(FIELD_SEP);
      if (sep <= 0 || sep >= entry.length() - 1)
        continue;
      entries.add(new String[]{
          entry.substring(0, sep), entry.substring(sep + 1) });
    }
    return entries;
  }

  public static void save(SharedPreferences prefs, List<String[]> entries)
  {
    StringBuilder builder = new StringBuilder();
    for (String[] entry : entries)
    {
      if (builder.length() > 0)
        builder.append(ENTRY_SEP);
      builder.append(entry[0]).append(FIELD_SEP).append(entry[1]);
    }
    prefs.edit().putString(PREFS_KEY, builder.toString()).apply();
  }

  public static void add(SharedPreferences prefs, String word, String sentence)
  {
    word = normalize_word(word);
    if (word.isEmpty() || sentence == null || sentence.trim().isEmpty())
      return;
    List<String[]> entries = load(prefs);
    for (int i = 0; i < entries.size(); i++)
      if (entries.get(i)[0].equals(word))
      {
        entries.set(i, new String[]{ word, sentence });
        save(prefs, entries);
        return;
      }
    entries.add(new String[]{ word, sentence });
    save(prefs, entries);
  }

  public static void remove(SharedPreferences prefs, String word)
  {
    List<String[]> entries = load(prefs);
    for (int i = 0; i < entries.size(); i++)
      if (entries.get(i)[0].equals(word))
      {
        entries.remove(i);
        break;
      }
    save(prefs, entries);
  }

  /** The sentence [word] expands to, or null. */
  public static String expand(SharedPreferences prefs, String word)
  {
    String key = normalize_word(word);
    if (key.isEmpty())
      return null;
    for (String[] entry : load(prefs))
      if (entry[0].equals(key))
        return entry[1];
    return null;
  }

  /**
   * Replace the shortcut word before the cursor with its sentence. Called by
   * the keyboard when a word ends. Returns whether something was replaced.
   */
  public static boolean apply_before_cursor(InputConnection conn,
      SharedPreferences prefs)
  {
    if (conn == null || !prefs.getBoolean(KEY_ENABLED, true))
      return false;
    CharSequence before = conn.getTextBeforeCursor(200, 0);
    if (before == null)
      return false;
    String text = before.toString();
    int end = text.length();
    int stop = end;
    while (stop > 0 && Character.isWhitespace(text.charAt(stop - 1)))
      stop--;
    int start = stop;
    while (start > 0 && !Character.isWhitespace(text.charAt(start - 1)))
      start--;
    String word = text.substring(start, stop);
    String sentence = expand(prefs, word);
    if (sentence == null)
      return false;
    // One edit for the delete and the insert: apps that re-read the text
    // between the two calls can otherwise put the letters out of order.
    conn.beginBatchEdit();
    try
    {
      conn.deleteSurroundingText(end - start, 0);
      conn.commitText(sentence + text.substring(stop, end), 1);
    }
    finally
    {
      conn.endBatchEdit();
    }
    return true;
  }

  static String normalize_word(String word)
  {
    if (word == null)
      return "";
    return word.trim().toLowerCase();
  }

  /* ---- The panel ----------------------------------------------------- */

  private void build()
  {
    _root.removeAllViews();
    _root.addView(header());

    TextView hint = new TextView(_context);
    hint.setText(R.string.in_shortcuts_hint);
    hint.setTextSize(12);
    hint.setPadding(dp(16), dp(2), dp(16), dp(8));
    hint.setTextColor(_context.getResources().getColor(R.color.tool_text_dim));
    _root.addView(hint);

    _enabled_view.setTextSize(15);
    _enabled_view.setPadding(dp(16), dp(8), dp(16), dp(8));
    _enabled_view.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v)
      {
        boolean enabled = !_prefs.getBoolean(KEY_ENABLED, true);
        _prefs.edit().putBoolean(KEY_ENABLED, enabled).apply();
        refresh_enabled();
      }
    });
    _root.addView(_enabled_view);

    _word_view.setTextSize(15);
    _word_view.setPadding(dp(16), dp(8), dp(16), dp(8));
    _word_view.setTextColor(_context.getResources().getColor(R.color.tool_text));
    _word_view.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { pick_word(); }
    });
    _root.addView(_word_view);

    _sentence_view.setTextSize(15);
    _sentence_view.setPadding(dp(16), dp(8), dp(16), dp(8));
    _sentence_view.setTextColor(_context.getResources().getColor(R.color.tool_text));
    _root.addView(_sentence_view);

    LinearLayout sources = new LinearLayout(_context);
    sources.setOrientation(LinearLayout.HORIZONTAL);
    sources.setPadding(dp(10), dp(4), dp(10), dp(4));
    sources.addView(button(R.string.in_shortcuts_from_clipboard,
          new View.OnClickListener()
          {
            public void onClick(View v) { sentence_from_clipboard(); }
          }));
    sources.addView(button(R.string.in_shortcuts_from_phrases,
          new View.OnClickListener()
          {
            public void onClick(View v) { show_phrases(); }
          }));
    _root.addView(sources);

    _save_view.setTextSize(15);
    _save_view.setGravity(Gravity.CENTER);
    _save_view.setPadding(dp(16), dp(10), dp(16), dp(10));
    _save_view.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { save_entry(); }
    });
    _root.addView(_save_view);

    _root.addView(_phrase_list);
    _root.addView(_entries);

    pick_word();
    refresh_enabled();
    refresh_entry_views();
  }

  private View header()
  {
    LinearLayout header = new LinearLayout(_context);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.setPadding(dp(10), dp(6), dp(10), dp(6));
    TextView title = new TextView(_context);
    title.setText(R.string.in_shortcuts_title);
    title.setTextSize(16);
    title.setTextColor(_context.getResources().getColor(R.color.tool_text));
    title.setLayoutParams(new LinearLayout.LayoutParams(0,
          ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    header.addView(title);
    TextView back = new TextView(_context);
    back.setText(R.string.in_back);
    back.setTextSize(16);
    back.setPadding(dp(12), dp(6), dp(12), dp(6));
    back.setTextColor(_context.getResources().getColor(R.color.tool_text));
    back.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { _callback.close_shortcuts(); }
    });
    header.addView(back);
    return header;
  }

  private View button(int label, View.OnClickListener listener)
  {
    TextView button = new TextView(_context);
    button.setText(label);
    button.setTextSize(14);
    button.setGravity(Gravity.CENTER);
    button.setPadding(dp(12), dp(8), dp(12), dp(8));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    lp.setMargins(dp(4), dp(2), dp(4), dp(2));
    button.setLayoutParams(lp);
    GradientDrawable bg = new GradientDrawable();
    bg.setCornerRadius(dp(18));
    bg.setColor(_context.getResources().getColor(R.color.tool_cell));
    button.setBackground(bg);
    button.setTextColor(_context.getResources().getColor(R.color.tool_text));
    button.setOnClickListener(listener);
    return button;
  }

  private void pick_word()
  {
    String word = _callback.word_before_cursor();
    _word = word == null ? "" : normalize_word(word);
    refresh_labels();
  }

  private void sentence_from_clipboard()
  {
    ClipboardManager cm =
      (ClipboardManager)_context.getSystemService(Context.CLIPBOARD_SERVICE);
    if (cm == null || !cm.hasPrimaryClip() || cm.getPrimaryClip() == null)
      return;
    ClipData clip = cm.getPrimaryClip();
    if (clip.getItemCount() == 0)
      return;
    CharSequence text = clip.getItemAt(0).coerceToText(_context);
    if (text == null)
      return;
    _sentence = text.toString().trim();
    refresh_labels();
  }

  private void show_phrases()
  {
    _phrase_list.removeAllViews();
    for (int c = 0; c < PhraseLibrary.category_count(); c++)
    {
      TextView header = new TextView(_context);
      header.setText(PhraseLibrary.category_label(c));
      header.setTextSize(13);
      header.setPadding(dp(16), dp(8), dp(16), dp(4));
      header.setTextColor(_context.getResources().getColor(R.color.tool_text_dim));
      _phrase_list.addView(header);
      for (final String phrase : PhraseLibrary.phrases(c))
      {
        TextView row = new TextView(_context);
        row.setText(phrase);
        row.setTextSize(14);
        row.setPadding(dp(24), dp(8), dp(16), dp(8));
        row.setTextColor(_context.getResources().getColor(R.color.tool_text));
        row.setOnClickListener(new View.OnClickListener()
        {
          public void onClick(View v)
          {
            _sentence = phrase;
            _phrase_list.removeAllViews();
            refresh_labels();
          }
        });
        _phrase_list.addView(row);
      }
    }
  }

  private void save_entry()
  {
    if (_word.isEmpty() || _sentence.isEmpty())
      return;
    add(_prefs, _word, _sentence);
    _sentence = "";
    refresh_labels();
    refresh_entry_views();
  }

  private void refresh_labels()
  {
    _word_view.setText(_context.getString(R.string.in_shortcuts_word) + ": "
        + (_word.isEmpty() ? _context.getString(R.string.in_shortcuts_none) : _word));
    _sentence_view.setText(_context.getString(R.string.in_shortcuts_sentence) + ": "
        + (_sentence.isEmpty() ? _context.getString(R.string.in_shortcuts_none) : _sentence));
    boolean ready = !_word.isEmpty() && !_sentence.isEmpty();
    _save_view.setText(R.string.in_shortcuts_save);
    _save_view.setTextColor(_context.getResources().getColor(
          ready ? R.color.tool_text : R.color.tool_text_dim));
    _save_view.setEnabled(ready);
    GradientDrawable bg = new GradientDrawable();
    bg.setCornerRadius(dp(18));
    bg.setColor(_context.getResources().getColor(R.color.tool_cell));
    _save_view.setBackground(bg);
  }

  private void refresh_enabled()
  {
    boolean enabled = _prefs.getBoolean(KEY_ENABLED, true);
    _enabled_view.setText(_context.getString(R.string.in_shortcuts_enabled) + ": "
        + _context.getString(enabled ? R.string.in_on : R.string.in_off));
    _enabled_view.setTextColor(_context.getResources().getColor(
          enabled ? R.color.tool_text : R.color.tool_text_dim));
  }

  private void refresh_entry_views()
  {
    _entries.removeAllViews();
    List<String[]> entries = load(_prefs);
    if (entries.isEmpty())
    {
      TextView empty = new TextView(_context);
      empty.setText(R.string.in_shortcuts_empty);
      empty.setTextSize(13);
      empty.setPadding(dp(16), dp(10), dp(16), dp(10));
      empty.setTextColor(_context.getResources().getColor(R.color.tool_text_dim));
      _entries.addView(empty);
      return;
    }
    for (String[] entry : entries)
    {
      LinearLayout row = new LinearLayout(_context);
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setGravity(Gravity.CENTER_VERTICAL);
      row.setPadding(dp(16), dp(8), dp(10), dp(8));
      TextView text = new TextView(_context);
      text.setText(entry[0] + "  ←  " + entry[1]);
      text.setTextSize(14);
      text.setTextColor(_context.getResources().getColor(R.color.tool_text));
      text.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
      row.addView(text);
      final String word = entry[0];
      TextView delete = new TextView(_context);
      delete.setText(R.string.in_delete);
      delete.setTextSize(13);
      delete.setPadding(dp(10), dp(6), dp(10), dp(6));
      delete.setTextColor(_context.getResources().getColor(R.color.tool_text_dim));
      delete.setOnClickListener(new View.OnClickListener()
      {
        public void onClick(View v)
        {
          remove(_prefs, word);
          refresh_entry_views();
        }
      });
      row.addView(delete);
      _entries.addView(row);
    }
  }

  private int dp(int value)
  {
    return (int)(value * _context.getResources().getDisplayMetrics().density);
  }

  /* ---- Digits and Arabic punctuation --------------------------------- */

  /**
   * The typing rules that change a committed key: Arabic or English digits,
   * and the Arabic punctuation marks (، ؛ ؟) instead of the Latin ones.
   */
  public static final class Typing
  {
    public static final String KEY_ARABIC_DIGITS = "arabic_digits";
    public static final String KEY_ARABIC_PUNCT = "auto_arabic_punct";

    private static final char[] ARABIC_DIGITS = "٠١٢٣٤٥٦٧٨٩".toCharArray();

    /** Convert the digits of [text] to Arabic or to English. */
    public static String digits(String text, boolean arabic)
    {
      if (text == null || text.isEmpty())
        return text;
      StringBuilder builder = new StringBuilder(text.length());
      for (int i = 0; i < text.length(); i++)
      {
        char c = text.charAt(i);
        if (arabic && c >= '0' && c <= '9')
          builder.append(ARABIC_DIGITS[c - '0']);
        else if (!arabic && c >= '٠' && c <= '٩')
          builder.append((char)('0' + (c - '٠')));
        else
          builder.append(c);
      }
      return builder.toString();
    }

    /** The Latin punctuation marks that have an Arabic form. */
    public static String punctuation(String text)
    {
      if (text == null || text.isEmpty())
        return text;
      StringBuilder builder = new StringBuilder(text.length());
      for (int i = 0; i < text.length(); i++)
      {
        char c = text.charAt(i);
        switch (c)
        {
          case ',': builder.append('،'); break;
          case ';': builder.append('؛'); break;
          case '?': builder.append('؟'); break;
          default: builder.append(c);
        }
      }
      return builder.toString();
    }

    public static boolean has_arabic(String text)
    {
      if (text == null)
        return false;
      for (int i = 0; i < text.length(); i++)
      {
        char c = text.charAt(i);
        if (c >= 'ء' && c <= 'ي')
          return true;
      }
      return false;
    }

    /**
     * Apply the rules to a key about to be typed. [arabic_context] says whether
     * the active layout is Arabic, which decides the punctuation.
     */
    public static String transform(String text, SharedPreferences prefs,
        boolean arabic_context)
    {
      if (text == null)
        return null;
      boolean arabic_digits = prefs.getBoolean(KEY_ARABIC_DIGITS, true);
      String result = digits(text, arabic_digits);
      if (prefs.getBoolean(KEY_ARABIC_PUNCT, true)
          && (arabic_context || has_arabic(text)))
        result = punctuation(result);
      return result;
    }
  }
}
