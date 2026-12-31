package juloo.keyboard2;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * The quick settings panel: the keyboard settings that are worth changing
 * while typing, applied live. Every change is written to the preferences,
 * which the keyboard reloads at once.
 */
public final class QuickSettingsPane
{
  public interface Callback
  {
    /** Show the full settings screen. */
    void open_settings();
    /** Back to the keyboard. */
    void close();
  }

  /** One slider: preference key, label, min, max, default, suffix. */
  private static final class Slider
  {
    final String key; final int label; final int min; final int max;
    final int def; final String suffix;
    Slider(String key, int label, int min, int max, int def, String suffix)
    { this.key = key; this.label = label; this.min = min; this.max = max;
      this.def = def; this.suffix = suffix; }
  }

  private static final Slider[] SLIDERS = new Slider[]{
    new Slider("keyboard_height", R.string.qs_height, 10, 100, 35, "%"),
    new Slider("key_vertical_margin", R.string.qs_key_height, 0, 5, 2, "%"),
    new Slider("key_horizontal_margin", R.string.qs_key_space, 0, 5, 2, "%"),
    new Slider("horizontal_margin_portrait", R.string.qs_side_margin, 0, 30, 3, "dp"),
    new Slider("margin_bottom_portrait", R.string.qs_bottom_gap, 0, 250, 7, "dp"),
    new Slider("video_background_dim", R.string.qs_dim, 0, 80, 30, "%"),
  };

  private final Context _context;
  private final Callback _callback;
  private final LinearLayout _root;
  private final SharedPreferences _prefs;

  public QuickSettingsPane(Context context, Callback callback)
  {
    _context = context;
    _callback = callback;
    _prefs = DirectBootAwarePreferences.get_shared_preferences(context);
    _root = new LinearLayout(context);
    _root.setOrientation(LinearLayout.VERTICAL);
    build();
  }

  public View view() { return _root; }

  private void build()
  {
    _root.removeAllViews();
    LinearLayout header = new LinearLayout(_context);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.setPadding(dp(10), dp(6), dp(10), dp(6));
    TextView title = new TextView(_context);
    title.setText(R.string.qs_title);
    title.setTextSize(16);
    title.setTextColor(_context.getResources().getColor(R.color.tool_text));
    title.setLayoutParams(new LinearLayout.LayoutParams(0,
          ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    header.addView(title);
    TextView close = new TextView(_context);
    close.setText(R.string.decor_back);
    close.setTextSize(16);
    close.setPadding(dp(12), dp(6), dp(12), dp(6));
    close.setTextColor(_context.getResources().getColor(R.color.tool_text));
    close.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { _callback.close(); }
    });
    header.addView(close);
    _root.addView(header);

    for (final Slider s : SLIDERS)
      _root.addView(slider_row(s));

    TextView reset = new TextView(_context);
    reset.setText(R.string.qs_reset);
    reset.setTextSize(15);
    reset.setPadding(dp(16), dp(10), dp(16), dp(12));
    reset.setTextColor(_context.getResources().getColor(R.color.tool_text));
    reset.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { reset_defaults(); }
    });
    _root.addView(reset);
  }

  private View slider_row(final Slider s)
  {
    LinearLayout row = new LinearLayout(_context);
    row.setOrientation(LinearLayout.VERTICAL);
    row.setPadding(dp(16), dp(6), dp(16), dp(2));
    TextView label = new TextView(_context);
    int value = read(s);
    label.setText(_context.getString(s.label) + "  " + value + s.suffix);
    label.setTextSize(14);
    label.setTextColor(_context.getResources().getColor(R.color.tool_text));
    row.addView(label);
    SeekBar bar = new SeekBar(_context);
    bar.setMax(s.max - s.min);
    bar.setProgress(Math.max(0, Math.min(s.max - s.min, value - s.min)));
    final TextView label_ref = label;
    bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener()
    {
      public void onProgressChanged(SeekBar b, int p, boolean from_user)
      {
        if (!from_user)
          return;
        int v = s.min + p;
        label_ref.setText(_context.getString(s.label) + "  " + v + s.suffix);
        write(s.key, v);
      }
      public void onStartTrackingTouch(SeekBar b) {}
      public void onStopTrackingTouch(SeekBar b) {}
    });
    row.addView(bar);
    return row;
  }

  private int read(Slider s)
  {
    try
    {
      return _prefs.getInt(s.key, s.def);
    }
    catch (ClassCastException e)
    {
      return s.def;
    }
  }

  private void write(String key, int value)
  {
    _prefs.edit().putInt(key, value).apply();
  }

  private void reset_defaults()
  {
    SharedPreferences.Editor e = _prefs.edit();
    for (Slider s : SLIDERS)
      e.putInt(s.key, s.def);
    e.apply();
    build();
  }

  private int dp(int v)
  {
    return (int)(v * _context.getResources().getDisplayMetrics().density);
  }
}
