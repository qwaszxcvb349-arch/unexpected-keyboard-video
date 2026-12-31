package juloo.keyboard2;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * The sounds and vibration panel: the four bundled key sounds plus off, and
 * the vibration switch and duration.
 *
 * The sound level is not a setting of its own: it follows the system touch
 * sound setting, like the sound of any other key press on the phone.
 */
public final class SoundPane
{
  public interface Callback
  {
    /** Back to the keyboard. */
    void close_sound_pane();
    /** The sound or vibration settings were changed, apply them. */
    void sound_settings_changed();
  }

  private static final String KEY_VIBRATE = "vibrate_custom";
  private static final String KEY_VIBRATE_DURATION = "vibrate_duration";
  private static final int VIBRATE_DURATION_DEFAULT = 20;

  private static final int[] SOUND_LABELS = {
    R.string.in_sound_off, R.string.in_sound_click, R.string.in_sound_tock,
    R.string.in_sound_type, R.string.in_sound_pop,
  };

  private final Context _context;
  private final Callback _callback;
  private final SharedPreferences _prefs;
  private final LinearLayout _root;
  private final ScrollView _scroll;
  private final LinearLayout _sounds_row_1;
  private final LinearLayout _sounds_row_2;
  private final TextView _vibrate_view;
  private final TextView _duration_label;
  private final SeekBar _duration_bar;
  private final KeySound _preview;
  private final Handler _handler = new Handler(Looper.getMainLooper());

  public SoundPane(Context context, Callback callback)
  {
    _context = context;
    _callback = callback;
    _prefs = DirectBootAwarePreferences.get_shared_preferences(context);
    _preview = new KeySound(context);
    _root = new LinearLayout(context);
    _root.setOrientation(LinearLayout.VERTICAL);
    _scroll = new ScrollView(context);
    _scroll.addView(_root);
    _sounds_row_1 = new LinearLayout(context);
    _sounds_row_1.setOrientation(LinearLayout.HORIZONTAL);
    _sounds_row_2 = new LinearLayout(context);
    _sounds_row_2.setOrientation(LinearLayout.HORIZONTAL);
    _vibrate_view = new TextView(context);
    _duration_label = new TextView(context);
    _duration_bar = new SeekBar(context);
    build();
  }

  public View view()
  {
    return _scroll;
  }

  private void build()
  {
    _root.removeAllViews();
    _root.addView(header());

    _root.addView(section(R.string.in_sound_title));
    _sounds_row_1.removeAllViews();
    _sounds_row_2.removeAllViews();
    for (int i = 0; i < KeySound.NAMES.length; i++)
    {
      LinearLayout row = i < 3 ? _sounds_row_1 : _sounds_row_2;
      row.addView(sound_chip(KeySound.NAMES[i], SOUND_LABELS[i]));
    }
    _root.addView(_sounds_row_1);
    _root.addView(_sounds_row_2);
    _root.addView(note(R.string.in_sound_system_note));

    _root.addView(section(R.string.in_vibrate_title));
    _vibrate_view.setTextSize(16);
    _vibrate_view.setPadding(dp(16), dp(10), dp(16), dp(10));
    _vibrate_view.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { toggle_vibrate(); }
    });
    _root.addView(_vibrate_view);

    LinearLayout duration = new LinearLayout(_context);
    duration.setOrientation(LinearLayout.VERTICAL);
    duration.setPadding(dp(16), dp(4), dp(16), dp(2));
    _duration_label.setTextSize(14);
    duration.addView(_duration_label);
    _duration_bar.setMax(100);
    _duration_bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener()
    {
      public void onProgressChanged(SeekBar b, int progress, boolean from_user)
      {
        if (!from_user)
          return;
        _prefs.edit().putInt(KEY_VIBRATE_DURATION, progress).apply();
        refresh_vibration();
        _callback.sound_settings_changed();
      }
      public void onStartTrackingTouch(SeekBar b) {}
      public void onStopTrackingTouch(SeekBar b) {}
    });
    duration.addView(_duration_bar);
    _root.addView(duration);

    TextView test = new TextView(_context);
    test.setText(R.string.in_vibrate_test);
    test.setTextSize(15);
    test.setPadding(dp(16), dp(8), dp(16), dp(12));
    test.setTextColor(_context.getResources().getColor(R.color.tool_text));
    test.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { vibrate(vibrate_duration()); }
    });
    _root.addView(test);

    refresh_sounds();
    refresh_vibration();
  }

  private View header()
  {
    LinearLayout header = new LinearLayout(_context);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.setPadding(dp(10), dp(6), dp(10), dp(6));
    TextView title = new TextView(_context);
    title.setText(R.string.in_sound_title);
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
      public void onClick(View v) { _callback.close_sound_pane(); }
    });
    header.addView(back);
    return header;
  }

  private View section(int title)
  {
    TextView view = new TextView(_context);
    view.setText(title);
    view.setTextSize(13);
    view.setPadding(dp(16), dp(10), dp(16), dp(4));
    view.setTextColor(_context.getResources().getColor(R.color.tool_text_dim));
    return view;
  }

  private View note(int text)
  {
    TextView view = new TextView(_context);
    view.setText(text);
    view.setTextSize(12);
    view.setPadding(dp(16), dp(4), dp(16), dp(8));
    view.setTextColor(_context.getResources().getColor(R.color.tool_text_dim));
    return view;
  }

  private View sound_chip(final String id, int label)
  {
    TextView chip = new TextView(_context);
    chip.setText(label);
    chip.setTextSize(15);
    chip.setGravity(Gravity.CENTER);
    chip.setPadding(dp(4), dp(10), dp(4), dp(10));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    lp.setMargins(dp(4), dp(3), dp(4), dp(3));
    chip.setLayoutParams(lp);
    chip.setTag(id);
    chip.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { choose_sound(id); }
    });
    return chip;
  }

  private void choose_sound(String id)
  {
    _prefs.edit().putString(KeySound.KEY_SOUND, id).apply();
    refresh_sounds();
    _callback.sound_settings_changed();
    if (KeySound.OFF.equals(id))
      return;
    _preview.reload();
    _handler.postDelayed(new Runnable()
    {
      public void run() { _preview.play(); }
    }, 250);
  }

  private void refresh_sounds()
  {
    String current;
    try
    {
      current = _prefs.getString(KeySound.KEY_SOUND, KeySound.OFF);
    }
    catch (ClassCastException e)
    {
      current = KeySound.OFF;
    }
    for (LinearLayout row : new LinearLayout[]{ _sounds_row_1, _sounds_row_2 })
      for (int i = 0; i < row.getChildCount(); i++)
        style_chip(row.getChildAt(i), current != null
            && current.equals(row.getChildAt(i).getTag()));
  }

  private void style_chip(View chip, boolean selected)
  {
    GradientDrawable bg = new GradientDrawable();
    bg.setCornerRadius(dp(18));
    if (selected)
    {
      bg.setColor(_context.getResources().getColor(R.color.tool_cell));
      bg.setStroke(dp(2), _context.getResources().getColor(R.color.tool_text));
    }
    else
    {
      bg.setColor(_context.getResources().getColor(R.color.tool_cell));
    }
    chip.setBackground(bg);
    ((TextView)chip).setTextColor(_context.getResources().getColor(
          selected ? R.color.tool_text : R.color.tool_text_dim));
  }

  private void toggle_vibrate()
  {
    boolean enabled = !_prefs.getBoolean(KEY_VIBRATE, false);
    _prefs.edit().putBoolean(KEY_VIBRATE, enabled).apply();
    refresh_vibration();
    _callback.sound_settings_changed();
    if (enabled)
      vibrate(vibrate_duration());
  }

  private int vibrate_duration()
  {
    try
    {
      return _prefs.getInt(KEY_VIBRATE_DURATION, VIBRATE_DURATION_DEFAULT);
    }
    catch (ClassCastException e)
    {
      return VIBRATE_DURATION_DEFAULT;
    }
  }

  private void refresh_vibration()
  {
    boolean enabled = _prefs.getBoolean(KEY_VIBRATE, false);
    int duration = vibrate_duration();
    _vibrate_view.setText(_context.getString(R.string.in_vibrate_title) + "  "
        + _context.getString(enabled ? R.string.in_vibrate_on : R.string.in_vibrate_off));
    _vibrate_view.setTextColor(_context.getResources().getColor(
          enabled ? R.color.tool_text : R.color.tool_text_dim));
    _duration_label.setText(_context.getString(R.string.in_vibrate_duration)
        + "  " + duration + " " + _context.getString(R.string.in_ms));
    _duration_bar.setProgress(duration);
    _duration_bar.setEnabled(enabled);
  }

  private void vibrate(int duration)
  {
    if (duration <= 0)
      return;
    Vibrator vibrator = (Vibrator)_context.getSystemService(Context.VIBRATOR_SERVICE);
    if (vibrator == null || !vibrator.hasVibrator())
      return;
    try
    {
      if (Build.VERSION.SDK_INT >= 26)
        vibrator.vibrate(VibrationEffect.createOneShot(duration,
              VibrationEffect.DEFAULT_AMPLITUDE));
      else
        vibrator.vibrate(duration);
    }
    catch (Exception e)
    {
      Logs.exn("SoundPane.vibrate()", e);
    }
  }

  private int dp(int value)
  {
    return (int)(value * _context.getResources().getDisplayMetrics().density);
  }
}
