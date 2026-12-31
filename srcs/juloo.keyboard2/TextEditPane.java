package juloo.keyboard2;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputConnection;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The edit text panel: the things a phone keyboard makes awkward when you are
 * fixing text you already wrote - selecting everything, copying, cutting,
 * pasting and moving the cursor around without hunting for the exact spot with
 * a finger.
 *
 * Everything goes through the input connection, so it works in any app that
 * follows the normal text editing contract.
 */
public final class TextEditPane
{
  public interface Callback
  {
    /** The connection to the app being typed in, or null. */
    InputConnection input_connection();

    /** Go back to the keyboard. */
    void close_text_edit();
  }

  private static final String TAG = "UKVideo";

  private final Context _context;
  private final Callback _callback;
  private final LinearLayout _root;
  private final TextView _info;
  private final TextView _status;

  public TextEditPane(Context context, Callback callback)
  {
    _context = context;
    _callback = callback;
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
      public void onClick(View v) { _callback.close_text_edit(); }
    });
    header.addView(back);
    TextView title = new TextView(context);
    title.setText(R.string.tt_edit_title);
    title.setTextSize(16);
    title.setTypeface(null, Typeface.BOLD);
    title.setTextColor(color(R.color.tool_text));
    title.setPadding(dp(10), 0, dp(6), 0);
    header.addView(title, new LinearLayout.LayoutParams(0,
          ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    _info = new TextView(context);
    _info.setTextSize(12);
    _info.setTextColor(color(R.color.tool_text_dim));
    _info.setPadding(dp(6), 0, dp(10), 0);
    header.addView(_info);
    _root.addView(header);

    // What is selected right now.
    LinearLayout card = new LinearLayout(context);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setPadding(dp(12), dp(8), dp(12), dp(8));
    card.setBackground(card_background());
    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    clp.setMargins(dp(4), dp(2), dp(4), dp(4));
    _status = new TextView(context);
    _status.setTextSize(15);
    _status.setTextColor(color(R.color.tool_text));
    _status.setMaxLines(2);
    _status.setEllipsize(android.text.TextUtils.TruncateAt.END);
    card.addView(_status);
    _root.addView(card, clp);

    // Selection and the clipboard.
    LinearLayout row1 = new LinearLayout(context);
    row1.setOrientation(LinearLayout.HORIZONTAL);
    row1.setPadding(dp(4), 0, dp(4), 0);
    row1.addView(action_button(R.string.tt_edit_select_all, new View.OnClickListener()
    {
      public void onClick(View v) { select_all(); }
    }));
    row1.addView(action_button(R.string.tt_copy, new View.OnClickListener()
    {
      public void onClick(View v) { copy(); }
    }));
    row1.addView(action_button(R.string.tt_edit_cut, new View.OnClickListener()
    {
      public void onClick(View v) { cut(); }
    }));
    row1.addView(action_button(R.string.tt_paste, new View.OnClickListener()
    {
      public void onClick(View v) { paste(); }
    }));
    _root.addView(row1);

    // The cursor.
    LinearLayout row2 = new LinearLayout(context);
    row2.setOrientation(LinearLayout.HORIZONTAL);
    row2.setPadding(dp(4), 0, dp(4), 0);
    // The arrows keep their order in Arabic too, a cursor pad is a cursor pad.
    row2.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
    row2.addView(action_button(R.string.tt_edit_left, new View.OnClickListener()
    {
      public void onClick(View v) { key(KeyEvent.KEYCODE_DPAD_LEFT); }
    }));
    row2.addView(action_button(R.string.tt_edit_up, new View.OnClickListener()
    {
      public void onClick(View v) { key(KeyEvent.KEYCODE_DPAD_UP); }
    }));
    row2.addView(action_button(R.string.tt_edit_down, new View.OnClickListener()
    {
      public void onClick(View v) { key(KeyEvent.KEYCODE_DPAD_DOWN); }
    }));
    row2.addView(action_button(R.string.tt_edit_right, new View.OnClickListener()
    {
      public void onClick(View v) { key(KeyEvent.KEYCODE_DPAD_RIGHT); }
    }));
    _root.addView(row2);

    // The edges of the line and deleting.
    LinearLayout row3 = new LinearLayout(context);
    row3.setOrientation(LinearLayout.HORIZONTAL);
    row3.setPadding(dp(4), 0, dp(4), 0);
    row3.addView(action_button(R.string.tt_edit_home, new View.OnClickListener()
    {
      public void onClick(View v) { key(KeyEvent.KEYCODE_MOVE_HOME); }
    }));
    row3.addView(action_button(R.string.tt_edit_end, new View.OnClickListener()
    {
      public void onClick(View v) { key(KeyEvent.KEYCODE_MOVE_END); }
    }));
    row3.addView(action_button(R.string.tt_edit_delete, new View.OnClickListener()
    {
      public void onClick(View v) { key(KeyEvent.KEYCODE_DEL); }
    }));
    row3.addView(action_button(R.string.tt_edit_forward_delete, new View.OnClickListener()
    {
      public void onClick(View v) { key(KeyEvent.KEYCODE_FORWARD_DEL); }
    }));
    _root.addView(row3);
  }

  public View view()
  {
    return _root;
  }

  /** Re-read the selection. Called by the keyboard when it opens. */
  public void refresh()
  {
    InputConnection ic = _callback.input_connection();
    if (ic == null)
    {
      _status.setText("");
      return;
    }
    String sel = selection(ic);
    if (sel != null && !sel.isEmpty())
      _status.setText(_context.getString(R.string.tt_edit_selected) + ": " + sel);
    else
    {
      String word = word_before(ic);
      _status.setText(word.isEmpty() ? ""
          : _context.getString(R.string.tt_edit_cursor) + ": " + word);
    }
    update_info();
  }

  // ---------------------------------------------------------------- actions

  private void select_all()
  {
    InputConnection ic = _callback.input_connection();
    if (ic == null)
      return;
    ic.performContextMenuAction(android.R.id.selectAll);
    String sel = selection(ic);
    if (sel == null || sel.isEmpty())
    {
      // Some apps ignore the menu action; ctrl+A is the other way in.
      ctrl_a(ic);
      sel = selection(ic);
    }
    if (sel == null || sel.isEmpty())
      status(_context.getString(R.string.tt_no_selection));
    else
      status(_context.getString(R.string.tt_edit_selected) + ": " + sel);
    update_info();
    Log.i(TAG, "edit pane: select all -> " + (sel == null ? 0 : sel.length()));
  }

  private void copy()
  {
    InputConnection ic = _callback.input_connection();
    if (ic == null)
      return;
    String text = selection(ic);
    if (text == null || text.isEmpty())
      text = word_before(ic);
    if (text == null || text.isEmpty())
    {
      status(_context.getString(R.string.tt_no_selection));
      return;
    }
    if (!copy_to_clipboard(text))
      return;
    status(_context.getString(R.string.tt_copied) + ": " + text);
    update_info();
  }

  private void cut()
  {
    InputConnection ic = _callback.input_connection();
    if (ic == null)
      return;
    String text = selection(ic);
    if (text == null || text.isEmpty())
    {
      status(_context.getString(R.string.tt_no_selection));
      return;
    }
    if (!copy_to_clipboard(text))
      return;
    ic.commitText("", 1);
    status(_context.getString(R.string.tt_edit_cut) + ": " + text);
    update_info();
  }

  private void paste()
  {
    InputConnection ic = _callback.input_connection();
    if (ic == null)
      return;
    ClipboardManager cm =
      (ClipboardManager)_context.getSystemService(Context.CLIPBOARD_SERVICE);
    if (cm == null || !cm.hasPrimaryClip())
    {
      status(_context.getString(R.string.tt_clipboard_empty));
      return;
    }
    ClipData clip = cm.getPrimaryClip();
    if (clip == null || clip.getItemCount() == 0)
    {
      status(_context.getString(R.string.tt_clipboard_empty));
      return;
    }
    CharSequence text = clip.getItemAt(0).coerceToText(_context);
    if (text == null || text.length() == 0)
    {
      status(_context.getString(R.string.tt_clipboard_empty));
      return;
    }
    ic.commitText(text, 1);
    status(_context.getString(R.string.tt_pasted));
    update_info();
  }

  private void key(int code)
  {
    InputConnection ic = _callback.input_connection();
    if (ic == null)
      return;
    ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
    ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
    status(_context.getString(R.string.tt_edit_moved));
    update_info();
  }

  private void ctrl_a(InputConnection ic)
  {
    int meta = KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON;
    ic.sendKeyEvent(new KeyEvent(0, 0, KeyEvent.ACTION_DOWN,
          KeyEvent.KEYCODE_A, 0, meta));
    ic.sendKeyEvent(new KeyEvent(0, 0, KeyEvent.ACTION_UP,
          KeyEvent.KEYCODE_A, 0, meta));
  }

  // ------------------------------------------------------------------ state

  private void update_info()
  {
    InputConnection ic = _callback.input_connection();
    if (ic == null)
    {
      _info.setText("");
      return;
    }
    String sel = selection(ic);
    if (sel != null && !sel.isEmpty())
    {
      _info.setText(_context.getString(R.string.tt_selected_chars, sel.length()));
      return;
    }
    String word = word_before(ic);
    _info.setText(_context.getString(R.string.tt_chars, word == null ? 0 : word.length()));
  }

  private void status(String text)
  {
    _status.setText(text);
  }

  private static String selection(InputConnection ic)
  {
    CharSequence sel = ic.getSelectedText(0);
    return sel == null ? null : sel.toString();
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

  private boolean copy_to_clipboard(String text)
  {
    ClipboardManager cm =
      (ClipboardManager)_context.getSystemService(Context.CLIPBOARD_SERVICE);
    if (cm == null)
      return false;
    cm.setPrimaryClip(ClipData.newPlainText("text", text));
    return true;
  }

  // ------------------------------------------------------------------ build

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
    lp.setMargins(dp(3), dp(3), dp(3), dp(3));
    v.setLayoutParams(lp);
    return v;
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
