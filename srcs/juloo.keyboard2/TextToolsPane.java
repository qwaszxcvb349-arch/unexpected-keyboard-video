package juloo.keyboard2;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputConnection;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Locale;

/**
 * The text tools panel: changes the text that is already in the app instead of
 * typing new text.
 *
 * The tools work on one of three scopes, chosen with the chips at the top: the
 * word before the cursor, the selected text, or the whole field. Every tool
 * writes its result straight into the app, and one tap on "back" puts the text
 * back exactly as it was.
 *
 * Nothing here is a guess about the app: the text is read from and written to
 * the app through the input connection the keyboard gives us.
 */
public final class TextToolsPane
{
  public interface Callback
  {
    /** The connection to the app being typed in, or null. */
    InputConnection input_connection();

    /** Go back to the keyboard. */
    void close_text_tools();
  }

  private static final String TAG = "UKVideo";
  private static final String PREF_SCOPE = "text_tools_scope";
  private static final int SCOPE_WORD = 0;
  private static final int SCOPE_SELECTION = 1;
  private static final int SCOPE_ALL = 2;
  /** How much text one call reads; the field itself limits it. */
  private static final int MAX_TEXT = 100000;

  private static final class Tool
  {
    final String id;
    final int label;
    Tool(String id, int label) { this.id = id; this.label = label; }
  }

  private static final Tool[] TOOLS = new Tool[]{
    new Tool("tashkeel", R.string.tt_tool_tashkeel),
    new Tool("tatweel", R.string.tt_tool_tatweel),
    new Tool("upper", R.string.tt_tool_upper),
    new Tool("lower", R.string.tt_tool_lower),
    new Tool("capitalize", R.string.tt_tool_capitalize),
    new Tool("no_spaces", R.string.tt_tool_no_spaces),
    new Tool("one_space", R.string.tt_tool_one_space),
    new Tool("trim", R.string.tt_tool_trim),
  };

  private final Context _context;
  private final Callback _callback;
  private final SharedPreferences _prefs;
  private final LinearLayout _root;
  private final TextView _source_view;
  private final TextView _result_view;
  private final TextView _count;
  private final TextView _status;
  private final TextView[] _scopes = new TextView[3];

  private int _scope = SCOPE_WORD;
  /** The text as it was before the last tool ran, for the undo button. */
  private String _last_original = null;
  private String _last_result = null;

  public TextToolsPane(Context context, Callback callback)
  {
    _context = context;
    _callback = callback;
    _prefs = DirectBootAwarePreferences.get_shared_preferences(context);
    _scope = read_scope();
    _root = new LinearLayout(context);
    _root.setOrientation(LinearLayout.VERTICAL);
    _root.setLayoutDirection(View.LAYOUT_DIRECTION_LOCALE);
    _root.setBackgroundColor(theme_color(R.attr.colorKeyboard, 0xff0b0d12));
    _root.setPadding(dp(6), dp(4), dp(6), dp(4));

    LinearLayout header = new LinearLayout(context);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);
    TextView back = chip(_context.getString(R.string.tt_back), new View.OnClickListener()
    {
      public void onClick(View v) { _callback.close_text_tools(); }
    });
    header.addView(back);
    TextView title = new TextView(context);
    title.setText(R.string.tt_tools_title);
    title.setTextSize(16);
    title.setTypeface(null, Typeface.BOLD);
    title.setTextColor(color(R.color.tool_text));
    title.setPadding(dp(10), 0, dp(6), 0);
    header.addView(title, new LinearLayout.LayoutParams(0,
          ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    _count = new TextView(context);
    _count.setTextSize(12);
    _count.setTextColor(color(R.color.tool_text_dim));
    _count.setPadding(dp(6), 0, dp(10), 0);
    header.addView(_count);
    _root.addView(header);

    // The text the tools will work on, and the result of the last one.
    LinearLayout card = new LinearLayout(context);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setPadding(dp(12), dp(8), dp(12), dp(8));
    card.setBackground(card_background());
    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    clp.setMargins(dp(4), dp(2), dp(4), dp(4));
    _source_view = new TextView(context);
    _source_view.setTextSize(13);
    _source_view.setTextColor(color(R.color.tool_text_dim));
    _source_view.setMaxLines(1);
    _source_view.setEllipsize(android.text.TextUtils.TruncateAt.END);
    card.addView(_source_view);
    _result_view = new TextView(context);
    _result_view.setTextSize(18);
    _result_view.setTextColor(color(R.color.tool_text));
    _result_view.setMaxLines(2);
    _result_view.setEllipsize(android.text.TextUtils.TruncateAt.END);
    _result_view.setPadding(0, dp(3), 0, 0);
    card.addView(_result_view);
    _root.addView(card, clp);

    // What the tools work on.
    LinearLayout scopes = new LinearLayout(context);
    scopes.setOrientation(LinearLayout.HORIZONTAL);
    scopes.setPadding(dp(4), 0, dp(4), 0);
    add_scope(scopes, SCOPE_WORD, R.string.tt_scope_word, 0);
    add_scope(scopes, SCOPE_SELECTION, R.string.tt_scope_selection, 1);
    add_scope(scopes, SCOPE_ALL, R.string.tt_scope_all, 2);
    _root.addView(scopes);

    // The tools, two per row.
    LinearLayout grid = new LinearLayout(context);
    grid.setOrientation(LinearLayout.VERTICAL);
    grid.setPadding(dp(4), dp(2), dp(4), dp(2));
    LinearLayout row = null;
    for (int i = 0; i < TOOLS.length; i++)
    {
      if (i % 2 == 0)
      {
        row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        grid.addView(row, new LinearLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
      }
      row.addView(tool_button(TOOLS[i]));
    }
    _root.addView(grid);

    // Undo, read aloud, copy.
    LinearLayout actions = new LinearLayout(context);
    actions.setOrientation(LinearLayout.HORIZONTAL);
    actions.setPadding(dp(4), dp(2), dp(4), dp(2));
    actions.addView(action_button(R.string.tt_undo, new View.OnClickListener()
    {
      public void onClick(View v) { undo(); }
    }));
    actions.addView(action_button(R.string.tt_speak, new View.OnClickListener()
    {
      public void onClick(View v) { speak(); }
    }));
    actions.addView(action_button(R.string.tt_copy, new View.OnClickListener()
    {
      public void onClick(View v) { copy_result(); }
    }));
    _root.addView(actions);

    _status = new TextView(context);
    _status.setTextSize(11);
    _status.setTextColor(color(R.color.tool_text_dim));
    _status.setPadding(dp(12), dp(2), dp(12), dp(2));
    _status.setMaxLines(1);
    _status.setEllipsize(android.text.TextUtils.TruncateAt.END);
    _status.setText(R.string.tt_tools_hint);
    _root.addView(_status);
  }

  public View view()
  {
    return _root;
  }

  /** Re-read the text from the app. Called by the keyboard when it opens. */
  public void refresh()
  {
    refresh_scopes();
    String text = read();
    _source_view.setText(text.isEmpty()
        ? _context.getString(R.string.tt_nothing) : text);
    _result_view.setText(text.isEmpty() ? "" : text);
    _last_original = null;
    _last_result = null;
    update_count(text);
    Log.i(TAG, "text tools: scope=" + _scope + " text='" + text + "'");
  }

  // ------------------------------------------------------------ read/write

  /** The text the current scope covers, exactly as the app holds it. */
  private String read()
  {
    InputConnection ic = _callback.input_connection();
    if (ic == null)
      return "";
    if (_scope == SCOPE_SELECTION)
    {
      CharSequence sel = ic.getSelectedText(0);
      return sel == null ? "" : sel.toString();
    }
    if (_scope == SCOPE_ALL)
    {
      CharSequence before = ic.getTextBeforeCursor(MAX_TEXT, 0);
      CharSequence after = ic.getTextAfterCursor(MAX_TEXT, 0);
      return (before == null ? "" : before.toString())
        + (after == null ? "" : after.toString());
    }
    return word_before(ic);
  }

  private static String word_before(InputConnection ic)
  {
    CharSequence before = ic.getTextBeforeCursor(200, 0);
    String text = before == null ? "" : before.toString();
    int start = text.length();
    while (start > 0)
    {
      if (Character.isWhitespace(text.charAt(start - 1)))
        break;
      start--;
    }
    return text.substring(start);
  }

  /**
   * Write [result] over the current scope. Returns false when the scope holds
   * no text to replace.
   */
  private boolean write(String original, String result)
  {
    InputConnection ic = _callback.input_connection();
    if (ic == null)
      return false;
    if (_scope == SCOPE_SELECTION)
    {
      if (original.isEmpty())
        return false;
      ic.commitText(result, 1);
      return true;
    }
    if (_scope == SCOPE_ALL)
    {
      CharSequence before = ic.getTextBeforeCursor(MAX_TEXT, 0);
      CharSequence after = ic.getTextAfterCursor(MAX_TEXT, 0);
      int bl = before == null ? 0 : before.length();
      int al = after == null ? 0 : after.length();
      if (bl == 0 && al == 0)
        return false;
      ic.deleteSurroundingText(bl, al);
      ic.commitText(result, 1);
      return true;
    }
    if (original.isEmpty())
      return false;
    ic.deleteSurroundingText(original.length(), 0);
    ic.commitText(result, 1);
    return true;
  }

  // ---------------------------------------------------------------- actions

  private void apply_tool(Tool tool)
  {
    String source = read();
    if (source.isEmpty())
    {
      status(R.string.tt_nothing);
      return;
    }
    String result = transform(tool.id, source);
    if (result.equals(source))
    {
      _result_view.setText(source);
      status(R.string.tt_no_change);
      return;
    }
    if (!write(source, result))
    {
      status(R.string.tt_nothing);
      return;
    }
    _last_original = source;
    _last_result = result;
    _result_view.setText(result);
    update_count(result);
    status(R.string.tt_applied);
    Log.i(TAG, "text tools: " + tool.id + " '" + source + "' -> '" + result + "'");
  }

  private void undo()
  {
    if (_last_original == null || _last_result == null)
    {
      status(R.string.tt_nothing);
      return;
    }
    InputConnection ic = _callback.input_connection();
    if (ic == null)
      return;
    // The result was just written, so it sits right before the cursor.
    ic.deleteSurroundingText(_last_result.length(), 0);
    ic.commitText(_last_original, 1);
    _result_view.setText(_last_original);
    update_count(_last_original);
    _last_original = null;
    _last_result = null;
    status(R.string.tt_undone);
  }

  private void copy_result()
  {
    String text = _result_view.getText().toString();
    if (text.isEmpty())
    {
      status(R.string.tt_nothing);
      return;
    }
    ClipboardManager cm =
      (ClipboardManager)_context.getSystemService(Context.CLIPBOARD_SERVICE);
    if (cm == null)
      return;
    cm.setPrimaryClip(ClipData.newPlainText("text_tools", text));
    status(R.string.tt_copied);
  }

  private void speak()
  {
    String text = _result_view.getText().toString();
    if (text.isEmpty())
    {
      status(R.string.tt_nothing);
      return;
    }
    if (!Speak.speak(_context, text))
    {
      status(R.string.tt_tts_missing);
      Speak.warn_missing(_context);
    }
    else
      status(R.string.tt_tts_reading);
  }

  private void update_count(String text)
  {
    _count.setText(_context.getString(R.string.tt_chars, text.length()));
  }

  private void status(int res)
  {
    _status.setText(res);
  }

  // ------------------------------------------------------------- transforms

  /** The pure text change behind one tool, so it can be tested on its own. */
  static String transform(String id, String text)
  {
    if (text == null)
      return "";
    if (id.equals("tashkeel"))
      return strip_harakat(text);
    if (id.equals("tatweel"))
      return text.replace("\u0640", "");
    if (id.equals("upper"))
      return text.toUpperCase(Locale.ROOT);
    if (id.equals("lower"))
      return text.toLowerCase(Locale.ROOT);
    if (id.equals("capitalize"))
      return title_case(text);
    if (id.equals("no_spaces"))
      return remove_spaces(text);
    if (id.equals("one_space"))
      return single_spaces(text);
    if (id.equals("trim"))
      return trim(text);
    return text;
  }

  /** Arabic diacritics, the marks that sit on the letters. */
  static boolean is_haraka(char c)
  {
    return (c >= '\u0610' && c <= '\u061A')
      || (c >= '\u064B' && c <= '\u065F')
      || c == '\u0670'
      || (c >= '\u06D6' && c <= '\u06DC')
      || (c >= '\u06DF' && c <= '\u06E4')
      || (c >= '\u06E7' && c <= '\u06E8')
      || (c >= '\u06EA' && c <= '\u06ED')
      || (c >= '\u08D3' && c <= '\u08FF');
  }

  static String strip_harakat(String text)
  {
    StringBuilder b = new StringBuilder(text.length());
    for (int i = 0; i < text.length(); i++)
    {
      char c = text.charAt(i);
      if (!is_haraka(c))
        b.append(c);
    }
    return b.toString();
  }

  static String title_case(String text)
  {
    StringBuilder b = new StringBuilder(text.length());
    boolean start = true;
    for (int i = 0; i < text.length(); i++)
    {
      char c = text.charAt(i);
      if (Character.isWhitespace(c))
      {
        start = true;
        b.append(c);
      }
      else if (start)
      {
        b.append(Character.toUpperCase(c));
        start = false;
      }
      else
        b.append(Character.toLowerCase(c));
    }
    return b.toString();
  }

  static String remove_spaces(String text)
  {
    StringBuilder b = new StringBuilder(text.length());
    for (int i = 0; i < text.length(); i++)
    {
      char c = text.charAt(i);
      if (!Character.isWhitespace(c))
        b.append(c);
    }
    return b.toString();
  }

  static String single_spaces(String text)
  {
    StringBuilder b = new StringBuilder(text.length());
    boolean space = false;
    for (int i = 0; i < text.length(); i++)
    {
      char c = text.charAt(i);
      if (Character.isWhitespace(c))
      {
        if (!space)
          b.append(' ');
        space = true;
      }
      else
      {
        b.append(c);
        space = false;
      }
    }
    return b.toString();
  }

  static String trim(String text)
  {
    int start = 0;
    int end = text.length();
    while (start < end && Character.isWhitespace(text.charAt(start)))
      start++;
    while (end > start && Character.isWhitespace(text.charAt(end - 1)))
      end--;
    return text.substring(start, end);
  }

  // ------------------------------------------------------------------ build

  private View tool_button(final Tool tool)
  {
    TextView v = chip(_context.getString(tool.label), new View.OnClickListener()
    {
      public void onClick(View view) { apply_tool(tool); }
    });
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    lp.setMargins(dp(3), dp(3), dp(3), dp(3));
    v.setLayoutParams(lp);
    return v;
  }

  private void add_scope(LinearLayout row, final int scope, int label, int slot)
  {
    TextView v = chip(_context.getString(label), new View.OnClickListener()
    {
      public void onClick(View view)
      {
        if (_scope == scope)
          return;
        _scope = scope;
        write_scope();
        refresh();
      }
    });
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    lp.setMargins(dp(3), dp(2), dp(3), dp(2));
    v.setLayoutParams(lp);
    _scopes[slot] = v;
    row.addView(v);
  }

  private void refresh_scopes()
  {
    for (int i = 0; i < _scopes.length; i++)
    {
      if (_scopes[i] == null)
        continue;
      boolean on = _scope == i;
      _scopes[i].setBackground(on ? filled_background(R.color.tool_text) : cell_background());
      _scopes[i].setTextColor(color(on ? R.color.tool_cell : R.color.tool_text));
    }
  }

  private TextView chip(String label, View.OnClickListener click)
  {
    TextView v = new TextView(_context);
    v.setText(label);
    v.setTextSize(14);
    v.setGravity(Gravity.CENTER);
    v.setPadding(dp(12), dp(7), dp(12), dp(7));
    v.setTextColor(color(R.color.tool_text));
    v.setBackground(cell_background());
    v.setOnClickListener(click);
    return v;
  }

  private TextView action_button(int label, View.OnClickListener click)
  {
    TextView v = chip(_context.getString(label), click);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    lp.setMargins(dp(3), dp(2), dp(3), dp(2));
    v.setLayoutParams(lp);
    return v;
  }

  private GradientDrawable filled_background(int color_res)
  {
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(color(color_res));
    bg.setCornerRadius(dp(16));
    return bg;
  }

  private GradientDrawable cell_background()
  {
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(color(R.color.tool_cell));
    bg.setCornerRadius(dp(16));
    return bg;
  }

  private GradientDrawable card_background()
  {
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(color(R.color.tool_cell));
    bg.setCornerRadius(dp(14));
    return bg;
  }

  // ------------------------------------------------------------------ prefs

  private int read_scope()
  {
    String value = _prefs.getString(PREF_SCOPE, "word");
    if (value.equals("selection"))
      return SCOPE_SELECTION;
    if (value.equals("all"))
      return SCOPE_ALL;
    return SCOPE_WORD;
  }

  private void write_scope()
  {
    String value = _scope == SCOPE_SELECTION ? "selection"
      : _scope == SCOPE_ALL ? "all" : "word";
    _prefs.edit().putString(PREF_SCOPE, value).apply();
  }

  // ------------------------------------------------------------------- bits

  private int color(int res)
  {
    if (res == R.color.tool_text)
      return PanelColors.label(_context);
    if (res == R.color.tool_text_dim)
      return PanelColors.dim(_context);
    if (res == R.color.tool_cell)
      return PanelColors.card(_context);
    return _context.getResources().getColor(res);
  }

  private int theme_color(int attr, int fallback)
  {
    TypedValue v = new TypedValue();
    if (_context.getTheme().resolveAttribute(attr, v, true)
        && v.type >= TypedValue.TYPE_FIRST_COLOR_INT
        && v.type <= TypedValue.TYPE_LAST_COLOR_INT)
      return v.data;
    return fallback;
  }

  private int dp(int v)
  {
    return (int)(v * _context.getResources().getDisplayMetrics().density);
  }
}
