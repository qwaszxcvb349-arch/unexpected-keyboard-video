package juloo.keyboard2;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.Locale;

/**
 * The size of the keyboard: height, key size, spacing between the keys, side
 * margins and the gap under the last row. Every slider is applied as soon as
 * it moves, and one button puts everything back to the default.
 *
 * A setting that exists in a portrait and in a landscape flavour is only
 * written for the orientation the phone is in, so changing the size in
 * portrait does not undo what was tuned in landscape. The reset button puts
 * every flavour back.
 */
public final class SizeControls
{
  public interface Callback
  {
    /** A size setting changed and has been saved. */
    void size_changed();
  }

  /** One slider: the two preference keys, the label, the range and how the
      number is stored. */
  private static final class Slider
  {
    final String key; final String key_land; final int label;
    final String suffix; final int min; final int max; final int def;
    final int min_land; final int max_land; final int def_land;
    /** 1 for an int setting, 10 or 100 for a float one stored as a fraction. */
    final int scale;

    Slider(String key, String key_land, int label, String suffix, int min,
        int max, int def, int min_land, int max_land, int def_land, int scale)
    {
      this.key = key; this.key_land = key_land; this.label = label;
      this.suffix = suffix; this.min = min; this.max = max; this.def = def;
      this.min_land = min_land; this.max_land = max_land;
      this.def_land = def_land; this.scale = scale;
    }
  }

  private static final Slider[] SLIDERS = new Slider[]{
    new Slider("keyboard_height", "keyboard_height_landscape",
        R.string.bg_size_height, "%", 10, 100, 35, 20, 65, 50, 1),
    new Slider("character_size", null, R.string.bg_size_key, "x",
        75, 150, 115, 75, 150, 115, 100),
    new Slider("key_horizontal_margin", null, R.string.bg_size_hspace, "",
        0, 50, 20, 0, 50, 20, 10),
    new Slider("key_vertical_margin", null, R.string.bg_size_vspace, "",
        0, 50, 15, 0, 50, 15, 10),
    new Slider("horizontal_margin_portrait", "horizontal_margin_landscape",
        R.string.bg_size_side, "dp", 0, 30, 3, 0, 200, 28, 1),
    new Slider("margin_bottom_portrait", "margin_bottom_landscape",
        R.string.bg_size_bottom, "dp", 0, 250, 7, 0, 120, 3, 1),
  };

  private final Context _context;
  private final Callback _callback;
  private final SharedPreferences _prefs;
  private final LinearLayout _root;

  public SizeControls(Context context, Callback callback)
  {
    _context = context;
    _callback = callback;
    _prefs = DirectBootAwarePreferences.get_shared_preferences(context);
    _root = new LinearLayout(context);
    _root.setOrientation(LinearLayout.VERTICAL);
    build();
  }

  public View view()
  {
    return _root;
  }

  /** Re-read the preferences and rebuild the sliders. */
  public void reload()
  {
    build();
  }

  private void build()
  {
    _root.removeAllViews();
    for (Slider s : SLIDERS)
      _root.addView(slider_row(s));
    TextView reset = new TextView(_context);
    reset.setText(R.string.bg_size_reset);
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
    row.setPadding(dp(14), dp(5), dp(14), dp(1));
    final TextView label = new TextView(_context);
    label.setTextSize(14);
    label.setTextColor(_context.getResources().getColor(R.color.tool_text));
    final int min = min(s);
    final int max = max(s);
    final int value = clamp(read(s), min, max);
    label.setText(label_text(s, value));
    row.addView(label);
    SeekBar bar = new SeekBar(_context);
    bar.setMax(Math.max(1, max - min));
    bar.setProgress(clamp(value - min, 0, Math.max(1, max - min)));
    bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener()
    {
      public void onProgressChanged(SeekBar b, int progress, boolean from_user)
      {
        if (!from_user)
          return;
        int v = min + progress;
        label.setText(label_text(s, v));
        write(s, v);
      }
      public void onStartTrackingTouch(SeekBar b) {}
      public void onStopTrackingTouch(SeekBar b) {}
    });
    row.addView(bar);
    return row;
  }

  private String label_text(Slider s, int value)
  {
    String number;
    if (s.scale == 1)
      number = String.valueOf(value);
    else
      number = String.format(Locale.US, s.scale == 10 ? "%.1f" : "%.2f",
          value / (float)s.scale);
    return _context.getString(s.label) + "  " + number + s.suffix;
  }

  private boolean landscape()
  {
    return _context.getResources().getConfiguration().orientation
      == Configuration.ORIENTATION_LANDSCAPE;
  }

  private String key(Slider s)
  {
    return (s.key_land != null && landscape()) ? s.key_land : s.key;
  }

  private int min(Slider s)
  {
    return (s.key_land != null && landscape()) ? s.min_land : s.min;
  }

  private int max(Slider s)
  {
    return (s.key_land != null && landscape()) ? s.max_land : s.max;
  }

  private int def(Slider s)
  {
    return (s.key_land != null && landscape()) ? s.def_land : s.def;
  }

  private int read(Slider s)
  {
    String k = key(s);
    int d = def(s);
    if (s.scale != 1)
    {
      float f;
      try
      {
        f = _prefs.getFloat(k, d / (float)s.scale);
      }
      catch (ClassCastException e)
      {
        f = d / (float)s.scale;
      }
      return Math.round(f * s.scale);
    }
    try
    {
      return _prefs.getInt(k, d);
    }
    catch (ClassCastException e)
    {
      return d;
    }
  }

  private void write(Slider s, int value)
  {
    SharedPreferences.Editor e = _prefs.edit();
    String k = key(s);
    if (s.scale == 1)
      e.putInt(k, value);
    else
      e.putFloat(k, value / (float)s.scale);
    e.apply();
    if (_callback != null)
      _callback.size_changed();
  }

  /** Put every size setting back to the value the app ships with. */
  private void reset_defaults()
  {
    SharedPreferences.Editor e = _prefs.edit();
    e.putInt("keyboard_height", 35);
    e.putInt("keyboard_height_landscape", 50);
    e.putInt("keyboard_height_unfolded", 35);
    e.putInt("keyboard_height_landscape_unfolded", 50);
    e.putFloat("character_size", 1.15f);
    e.putFloat("key_horizontal_margin", 2.f);
    e.putFloat("key_vertical_margin", 1.5f);
    e.putInt("horizontal_margin_portrait", 3);
    e.putInt("horizontal_margin_landscape", 28);
    e.putInt("horizontal_margin_portrait_unfolded", 3);
    e.putInt("horizontal_margin_landscape_unfolded", 28);
    e.putInt("margin_bottom_portrait", 7);
    e.putInt("margin_bottom_landscape", 3);
    e.putInt("margin_bottom_portrait_unfolded", 7);
    e.putInt("margin_bottom_landscape_unfolded", 3);
    e.apply();
    build();
    if (_callback != null)
      _callback.size_changed();
  }

  private static int clamp(int v, int min, int max)
  {
    return Math.max(min, Math.min(max, v));
  }

  private int dp(int v)
  {
    return (int)(v * _context.getResources().getDisplayMetrics().density);
  }
}
