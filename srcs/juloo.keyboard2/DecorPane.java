package juloo.keyboard2;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/**
 * The "decorate the text" panel, shown inside the keyboard.
 *
 * The panel takes the word being typed (the text before the cursor in the app)
 * and lists every decorated variant of it. The first line is a live preview of
 * the style under the finger; tapping a style writes that style straight into
 * the app, so the result is real Unicode text, not a picture.
 *
 * The panel has no text field of its own: an input method cannot type into
 * itself, the text comes from the app the keyboard is typing into.
 *
 * Because the app's text changes as soon as a style is written, the panel
 * remembers what it last wrote and deletes exactly that before writing the
 * next style. Tapping style after style therefore replaces the word instead of
 * piling decorations on top of each other.
 */
public final class DecorPane
{
  /** Implemented by the keyboard. */
  public interface Callback
  {
    /** The text the panel should decorate, usually the word before the cursor. */
    String decor_source_text();

    /** Replace the source text with the decorated one. */
    void decor_apply(String source, String decorated);

    /** Go back to the keyboard. */
    void close_decor_pane();
  }

  private static final String TAG = "UKVideo";

  private final Context _context;
  private final Callback _callback;
  private final LinearLayout _root;
  private final LinearLayout _grid;
  private final TextView _preview;
  private final TextView _count;
  private final TextView _status;
  private final TextView[] _filters = new TextView[3];
  private final List<View> _cards = new ArrayList<View>();
  private final List<String> _card_ids = new ArrayList<String>();

  /** The word the styles are built from. */
  private String _source = "";
  /** What this panel last wrote into the app, so the next tap can replace it. */
  private String _applied = null;
  /** The style under the finger, previewed in the top card. */
  private String _selected = null;
  private int _filter = DecorStyles.FILTER_ALL;
  private boolean _built = false;

  public DecorPane(Context context, Callback callback)
  {
    _context = context;
    _callback = callback;
    _root = new LinearLayout(context);
    _root.setOrientation(LinearLayout.VERTICAL);
    _root.setLayoutDirection(View.LAYOUT_DIRECTION_LOCALE);
    _root.setBackgroundColor(theme_color(R.attr.colorKeyboard, 0xff0b0d12));
    _root.setPadding(dp(6), dp(4), dp(6), dp(4));

    // Header: back, title, how many styles are listed.
    LinearLayout header = new LinearLayout(context);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);
    TextView back = chip(_context.getString(R.string.tt_back), new View.OnClickListener()
    {
      public void onClick(View v) { _callback.close_decor_pane(); }
    });
    back.setContentDescription(_context.getString(R.string.tt_back));
    header.addView(back);
    TextView title = new TextView(context);
    title.setText(R.string.tt_decor_title);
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

    // The live preview. Tapping it writes the previewed style into the app.
    _preview = new TextView(context);
    _preview.setTextSize(23);
    _preview.setGravity(Gravity.CENTER);
    _preview.setMaxLines(2);
    _preview.setEllipsize(android.text.TextUtils.TruncateAt.END);
    _preview.setTextColor(color(R.color.tool_text));
    _preview.setPadding(dp(12), dp(12), dp(12), dp(12));
    _preview.setMinHeight(dp(58));
    _preview.setBackground(card_background(true));
    _preview.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { apply_selected(); }
    });
    LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    plp.setMargins(dp(4), dp(2), dp(4), dp(4));
    _root.addView(_preview, plp);

    // The family filters.
    LinearLayout filters = new LinearLayout(context);
    filters.setOrientation(LinearLayout.HORIZONTAL);
    filters.setPadding(dp(4), 0, dp(4), 0);
    add_filter(filters, DecorStyles.FILTER_ALL, R.string.tt_decor_all, 0);
    add_filter(filters, DecorStyles.FILTER_LATIN, R.string.tt_decor_latin, 1);
    add_filter(filters, DecorStyles.FILTER_ARABIC, R.string.tt_decor_arabic, 2);
    _root.addView(filters);

    // The styles themselves.
    _grid = new LinearLayout(context);
    _grid.setOrientation(LinearLayout.VERTICAL);
    _grid.setPadding(0, dp(2), 0, dp(2));
    ScrollView scroll = new ScrollView(context);
    scroll.setVerticalScrollBarEnabled(true);
    scroll.addView(_grid, new LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    _root.addView(scroll, new LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT, dp(152)));

    // Share, read aloud and copy the previewed text.
    LinearLayout actions = new LinearLayout(context);
    actions.setOrientation(LinearLayout.HORIZONTAL);
    actions.setPadding(dp(4), dp(2), dp(4), dp(2));
    actions.addView(action_button(R.string.tt_share, new View.OnClickListener()
    {
      public void onClick(View v) { share_preview(); }
    }));
    actions.addView(action_button(R.string.tt_speak, new View.OnClickListener()
    {
      public void onClick(View v) { speak_preview(); }
    }));
    actions.addView(action_button(R.string.tt_copy, new View.OnClickListener()
    {
      public void onClick(View v) { copy_preview(); }
    }));
    _root.addView(actions);

    _status = new TextView(context);
    _status.setTextSize(11);
    _status.setTextColor(color(R.color.tool_text_dim));
    _status.setPadding(dp(12), dp(2), dp(12), dp(2));
    _status.setMaxLines(1);
    _status.setEllipsize(android.text.TextUtils.TruncateAt.END);
    _status.setText(R.string.tt_decor_tap);
    _root.addView(_status);
  }

  public View view()
  {
    return _root;
  }

  /**
   * Re-read the text to decorate and rebuild the list. Called by the keyboard
   * every time the panel opens.
   */
  public void refresh()
  {
    String text = _callback.decor_source_text();
    if (text == null)
      text = "";
    // Reopening after a style was written: the app now holds the decorated
    // word, keep decorating the word it came from.
    if (_applied != null && text.equals(_applied))
    {
      if (_built)
        return;
    }
    else if (_built && text.equals(_source))
      return;
    else
    {
      _source = text;
      _applied = null;
      _selected = null;
    }
    _built = true;
    Log.i(TAG, "decor pane: source='" + _source + "' filter=" + _filter);
    rebuild();
  }

  // ------------------------------------------------------------------ build

  private void rebuild()
  {
    _grid.removeAllViews();
    _cards.clear();
    _card_ids.clear();
    List<DecorStyles.Style> styles =
      DecorStyles.styles(_context, _source, _filter);
    _count.setText(_context.getString(R.string.tt_decor_count, styles.size()));
    if (_selected == null && !styles.isEmpty())
      _selected = styles.get(0).id;
    LinearLayout row = null;
    for (int i = 0; i < styles.size(); i++)
    {
      if (i % 2 == 0)
      {
        row = new LinearLayout(_context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        _grid.addView(row, new LinearLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,
              ViewGroup.LayoutParams.WRAP_CONTENT));
      }
      row.addView(style_card(styles.get(i)));
    }
    if (row != null && styles.size() % 2 == 1)
    {
      View filler = new View(_context);
      row.addView(filler, new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    }
    refresh_filters();
    update_preview();
  }

  private View style_card(final DecorStyles.Style style)
  {
    LinearLayout card = new LinearLayout(_context);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setGravity(Gravity.CENTER);
    card.setPadding(dp(8), dp(7), dp(8), dp(7));
    card.setBackground(card_background(style.id.equals(_selected)));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    lp.setMargins(dp(3), dp(3), dp(3), dp(3));
    card.setLayoutParams(lp);
    TextView sample = new TextView(_context);
    boolean has_sample = style.sample != null && !style.sample.isEmpty();
    sample.setText(has_sample ? style.sample : style.name);
    sample.setTextSize(has_sample ? 17 : 13);
    sample.setSingleLine(true);
    sample.setEllipsize(android.text.TextUtils.TruncateAt.END);
    sample.setGravity(Gravity.CENTER);
    sample.setTextColor(color(has_sample ? R.color.tool_text : R.color.tool_text_dim));
    card.addView(sample);
    if (has_sample)
    {
      TextView name = new TextView(_context);
      name.setText(style.name);
      name.setTextSize(10);
      name.setSingleLine(true);
      name.setGravity(Gravity.CENTER);
      name.setTextColor(color(R.color.tool_text_dim));
      card.addView(name);
    }
    card.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v)
      {
        _selected = style.id;
        highlight();
        update_preview();
        apply(style);
      }
    });
    card.setOnLongClickListener(new View.OnLongClickListener()
    {
      public boolean onLongClick(View v)
      {
        _selected = style.id;
        highlight();
        update_preview();
        return true;
      }
    });
    _cards.add(card);
    _card_ids.add(style.id);
    return card;
  }

  /** Redraw the selected ring without rebuilding the whole list. */
  private void highlight()
  {
    for (int i = 0; i < _cards.size(); i++)
      _cards.get(i).setBackground(card_background(_card_ids.get(i).equals(_selected)));
  }

  private void update_preview()
  {
    DecorStyles.Style style = _selected == null ? null
      : DecorStyles.find(_context, _selected, _source);
    if (_source.isEmpty())
    {
      _preview.setText(R.string.tt_decor_hint);
      _preview.setTextColor(color(R.color.tool_text_dim));
      _preview.setTextSize(14);
      return;
    }
    _preview.setTextColor(color(R.color.tool_text));
    _preview.setTextSize(23);
    _preview.setText(style == null ? _source : style.sample);
  }

  // ----------------------------------------------------------------- action

  private void apply_selected()
  {
    DecorStyles.Style style = _selected == null ? null
      : DecorStyles.find(_context, _selected, _source);
    if (style != null)
      apply(style);
  }

  /** Write one style into the app, replacing whatever this panel wrote before. */
  private void apply(DecorStyles.Style style)
  {
    if (_source.isEmpty())
    {
      status(R.string.tt_nothing);
      return;
    }
    String current = _applied != null ? _applied : _source;
    Log.i(TAG, "decor pane: apply " + style.id + " over '" + current + "'");
    _callback.decor_apply(current, style.sample);
    _applied = style.sample;
    status(R.string.tt_applied);
  }

  private void copy_preview()
  {
    String text = _preview.getText().toString();
    if (_source.isEmpty() || text.isEmpty())
    {
      status(R.string.tt_nothing);
      return;
    }
    ClipboardManager cm =
      (ClipboardManager)_context.getSystemService(Context.CLIPBOARD_SERVICE);
    if (cm == null)
      return;
    cm.setPrimaryClip(ClipData.newPlainText("decor", text));
    status(R.string.tt_copied);
  }

  private void speak_preview()
  {
    String text = _preview.getText().toString();
    if (_source.isEmpty() || text.isEmpty())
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

  private void share_preview()
  {
    String text = _preview.getText().toString();
    if (_source.isEmpty() || text.isEmpty())
    {
      status(R.string.tt_nothing);
      return;
    }
    DecorStyles.Style style = _selected == null ? null
      : DecorStyles.find(_context, _selected, _source);
    int result = ShareImage.share(_context, text, style == null ? "" : style.name);
    Log.i(TAG, "decor pane: share result=" + result);
    if (result == ShareImage.OK)
      status(R.string.tt_decor_share_ok);
    else if (result == ShareImage.TOO_OLD)
      status(R.string.tt_decor_share_old);
    else if (result == ShareImage.NO_APP)
      status(R.string.tt_share_no_app);
    else
      status(R.string.tt_decor_share_fail);
  }

  private void status(int res)
  {
    _status.setText(res);
  }

  // ------------------------------------------------------------------ bits

  private void add_filter(LinearLayout row, final int filter, int label, int slot)
  {
    TextView v = chip(_context.getString(label), new View.OnClickListener()
    {
      public void onClick(View view)
      {
        if (_filter == filter)
          return;
        _filter = filter;
        _selected = null;
        rebuild();
      }
    });
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    lp.setMargins(dp(3), dp(2), dp(3), dp(2));
    v.setLayoutParams(lp);
    v.setGravity(Gravity.CENTER);
    _filters[slot] = v;
    row.addView(v);
  }

  private void refresh_filters()
  {
    for (int i = 0; i < _filters.length; i++)
    {
      if (_filters[i] == null)
        continue;
      boolean on = _filter == i;
      _filters[i].setBackground(on ? filled_background(R.color.tool_text) : cell_background());
      _filters[i].setTextColor(color(on ? R.color.tool_cell : R.color.tool_text));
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

  private GradientDrawable card_background(boolean selected)
  {
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(color(R.color.tool_cell));
    bg.setCornerRadius(dp(14));
    if (selected)
      bg.setStroke(dp(2), color(R.color.tool_text));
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

  /** A colour from the keyboard theme, with a fallback when the theme has none. */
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
