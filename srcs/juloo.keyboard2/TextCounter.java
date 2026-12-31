package juloo.keyboard2;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * The word and character counter of the text being typed, shown in a panel.
 *
 * The panel reads the text of the field from the keyboard and counts it; the
 * keyboard calls [refresh] when the text changes, so the numbers follow what
 * is typed.
 */
public final class TextCounter
{
  public interface Callback
  {
    /** The whole text of the field being typed in. */
    String editor_text();
    /** Back to the keyboard. */
    void close_counter();
  }

  public static final String KEY_ENABLED = "text_counter";

  private static final int[] LABELS = {
    R.string.in_counter_words,
    R.string.in_counter_chars,
    R.string.in_counter_chars_no_spaces,
    R.string.in_counter_lines,
  };

  private final Context _context;
  private final Callback _callback;
  private final SharedPreferences _prefs;
  private final ScrollView _scroll;
  private final LinearLayout _root;
  private final TextView[] _values = new TextView[4];

  public TextCounter(Context context, Callback callback)
  {
    _context = context;
    _callback = callback;
    _prefs = DirectBootAwarePreferences.get_shared_preferences(context);
    _root = new LinearLayout(context);
    _root.setOrientation(LinearLayout.VERTICAL);
    _scroll = new ScrollView(context);
    _scroll.addView(_root);
    build();
  }

  public View view()
  {
    return _scroll;
  }

  /** Words, characters, characters without spaces, lines. */
  public static int[] count(String text)
  {
    int[] result = new int[4];
    if (text == null)
      return result;
    result[1] = text.codePointCount(0, text.length());
    int without_spaces = 0;
    for (int i = 0; i < text.length(); i++)
    {
      char c = text.charAt(i);
      if (Character.isHighSurrogate(c) && i + 1 < text.length()
          && Character.isLowSurrogate(text.charAt(i + 1)))
      {
        without_spaces++;
        i++;
        continue;
      }
      if (!Character.isWhitespace(c))
        without_spaces++;
    }
    result[2] = without_spaces;
    result[3] = text.isEmpty() ? 0 : text.split("\n", -1).length;
    int words = 0;
    boolean in_word = false;
    for (int i = 0; i < text.length(); i++)
    {
      boolean space = Character.isWhitespace(text.charAt(i));
      if (!space && !in_word)
        words++;
      in_word = !space;
    }
    result[0] = words;
    return result;
  }

  /** Re-read the text of the field and show the new numbers. */
  public void refresh()
  {
    String text = _callback.editor_text();
    int[] counts = count(text);
    boolean arabic = _prefs.getBoolean(Shortcuts.Typing.KEY_ARABIC_DIGITS, false);
    for (int i = 0; i < _values.length; i++)
      _values[i].setText(Shortcuts.Typing.digits(String.valueOf(counts[i]), arabic));
  }

  private void build()
  {
    _root.removeAllViews();
    _root.addView(header());
    if (!_prefs.getBoolean(KEY_ENABLED, true))
    {
      _root.addView(off_note());
      return;
    }
    TextView hint = new TextView(_context);
    hint.setText(R.string.in_counter_hint);
    hint.setTextSize(12);
    hint.setPadding(dp(16), dp(2), dp(16), dp(8));
    hint.setTextColor(PanelColors.dim(_context));
    _root.addView(hint);
    for (int i = 0; i < LABELS.length; i++)
    {
      LinearLayout row = new LinearLayout(_context);
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setGravity(Gravity.CENTER_VERTICAL);
      row.setPadding(dp(16), dp(10), dp(16), dp(10));
      TextView label = new TextView(_context);
      label.setText(LABELS[i]);
      label.setTextSize(15);
      label.setTextColor(PanelColors.dim(_context));
      label.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
      row.addView(label);
      TextView value = new TextView(_context);
      value.setTextSize(20);
      value.setTextColor(PanelColors.label(_context));
      _values[i] = value;
      row.addView(value);
      _root.addView(row);
    }
    refresh();
  }

  private View off_note()
  {
    TextView view = new TextView(_context);
    view.setText(R.string.in_feature_off);
    view.setTextSize(14);
    view.setPadding(dp(16), dp(12), dp(16), dp(12));
    view.setTextColor(PanelColors.dim(_context));
    return view;
  }

  private View header()
  {
    LinearLayout header = new LinearLayout(_context);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.setPadding(dp(10), dp(6), dp(10), dp(6));
    TextView title = new TextView(_context);
    title.setText(R.string.in_counter_title);
    title.setTextSize(16);
    title.setTextColor(PanelColors.label(_context));
    title.setLayoutParams(new LinearLayout.LayoutParams(0,
          ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    header.addView(title);
    TextView back = new TextView(_context);
    back.setText(R.string.in_back);
    back.setTextSize(16);
    back.setPadding(dp(12), dp(6), dp(12), dp(6));
    back.setTextColor(PanelColors.label(_context));
    back.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { _callback.close_counter(); }
    });
    header.addView(back);
    return header;
  }

  private int dp(int value)
  {
    return (int)(value * _context.getResources().getDisplayMetrics().density);
  }
}
