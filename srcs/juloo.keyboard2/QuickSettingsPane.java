package juloo.keyboard2;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.graphics.drawable.GradientDrawable;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import juloo.keyboard2.prefs.LayoutsPreference;
import juloo.keyboard2.prefs.VideoBackgroundPreference;
import org.json.JSONArray;

/**
 * The quick settings panel: the keyboard settings worth changing while typing,
 * reachable from the toolbar without leaving the app being typed in.
 *
 * It is a small notebook with one tab per family of settings: the theme, the
 * size, the key sounds, the vibration, the background, the decoration and the
 * language. Every change is written to the preferences straight away, which the
 * keyboard reloads at once.
 *
 * Two of the tabs need the keyboard itself: choosing a background file needs
 * the system file picker, which only an activity can open, and the decoration
 * panel belongs to the keyboard. The panel asks the keyboard for those through
 * [Callback], and falls back on the settings screen when the keyboard does not
 * handle them.
 */
public final class QuickSettingsPane
{
  public interface Callback
  {
    /** Show the full settings screen. */
    void open_settings();
    /** Back to the keyboard. */
    void close();
    /** Open the decoration panel. The keyboard implements this; by default the
        settings screen is opened instead. */
    default void open_decor() { open_settings(); }
  }

  static final String TAG = "UKVideo";

  /** Theme, size, sounds, vibration, background, decoration, language. */
  private static final int TAB_THEME = 0;
  private static final int TAB_SIZE = 1;
  private static final int TAB_SOUND = 2;
  private static final int TAB_VIBRATION = 3;
  private static final int TAB_BACKGROUND = 4;
  private static final int TAB_DECOR = 5;
  private static final int TAB_LANGUAGE = 6;
  private static final int TAB_BACKUP = 7;
  private static final int TAB_PRIVACY = 8;

  private static final int[] TAB_LABELS = new int[]{
    R.string.bg_tab_theme,
    R.string.bg_tab_size,
    R.string.bg_tab_sound,
    R.string.bg_tab_vibration,
    R.string.bg_tab_background,
    R.string.bg_tab_decor,
    R.string.bg_tab_language,
    R.string.bg_tab_backup,
    R.string.bg_tab_privacy,
  };

  /** Key sound identifiers, the first one is off. */
  static final String[] KEY_SOUNDS = new String[]{"off", "click", "tock", "pop"};
  private static final int[] KEY_SOUND_LABELS = new int[]{
    R.string.bg_sound_off, R.string.bg_sound_click,
    R.string.bg_sound_tock, R.string.bg_sound_pop,
  };

  private final Context _context;
  private final Callback _callback;
  private final SharedPreferences _prefs;
  private final LinearLayout _root;
  private final LinearLayout _tabs;
  private final LinearLayout _content;
  private final ScrollView _scroll;
  private SizeControls _size;
  private TextView _backup_status;
  private int _tab = TAB_THEME;

  public QuickSettingsPane(Context context, Callback callback)
  {
    _context = context;
    _callback = callback;
    _prefs = DirectBootAwarePreferences.get_shared_preferences(context);
    _root = new LinearLayout(context);
    _root.setOrientation(LinearLayout.VERTICAL);
    _root.setBackgroundColor(keyboard_color());
    _tabs = new LinearLayout(context);
    _tabs.setOrientation(LinearLayout.HORIZONTAL);
    _tabs.setPadding(dp(6), 0, dp(6), dp(4));
    _content = new LinearLayout(context);
    _content.setOrientation(LinearLayout.VERTICAL);
    _scroll = new ScrollView(context);
    _scroll.addView(_content);
    build();
  }

  public View view()
  {
    // The keyboard asks for the view every time it opens the panel, which is
    // also the moment a setting might have changed somewhere else.
    build();
    return _root;
  }

  /** Re-read the preferences and rebuild the panel. */
  public void refresh()
  {
    build();
  }

  /** Open the panel on a given section: "theme", "size", "sound",
      "vibration", "background", "decor" or "language". Unknown names open the
      theme section. */
  public void show_section(String name)
  {
    int tab = TAB_THEME;
    if ("size".equals(name))
      tab = TAB_SIZE;
    else if ("sound".equals(name))
      tab = TAB_SOUND;
    else if ("vibration".equals(name))
      tab = TAB_VIBRATION;
    else if ("background".equals(name))
      tab = TAB_BACKGROUND;
    else if ("decor".equals(name) || "decoration".equals(name))
      tab = TAB_DECOR;
    else if ("language".equals(name))
      tab = TAB_LANGUAGE;
    else if ("backup".equals(name))
      tab = TAB_BACKUP;
    else if ("privacy".equals(name))
      tab = TAB_PRIVACY;
    build();
    show_tab(tab);
  }

  private void build()
  {
    // The tab strip and the scroll view are reused: detach them from the
    // previous build before adding them again.
    if (_tabs.getParent() instanceof ViewGroup)
      ((ViewGroup)_tabs.getParent()).removeView(_tabs);
    if (_scroll.getParent() instanceof ViewGroup)
      ((ViewGroup)_scroll.getParent()).removeView(_scroll);
    _root.removeAllViews();
    _root.addView(header());
    HorizontalScrollView tab_strip = new HorizontalScrollView(_context);
    tab_strip.setHorizontalScrollBarEnabled(false);
    tab_strip.addView(_tabs);
    _root.addView(tab_strip);
    _scroll.setLayoutParams(new LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT, content_height()));
    _root.addView(_scroll);
    _root.addView(footer());
    show_tab(_tab);
  }

  private View header()
  {
    LinearLayout header = new LinearLayout(_context);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.setPadding(dp(12), dp(8), dp(8), dp(4));
    TextView title = new TextView(_context);
    title.setText(R.string.bg_qs_title);
    title.setTextSize(16);
    title.setTextColor(color(R.color.tool_text));
    title.setLayoutParams(new LinearLayout.LayoutParams(0,
          ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    header.addView(title);
    TextView close = new TextView(_context);
    close.setText(R.string.bg_close);
    close.setTextSize(18);
    close.setPadding(dp(14), dp(4), dp(14), dp(8));
    close.setTextColor(color(R.color.tool_text));
    close.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { _callback.close(); }
    });
    header.addView(close);
    return header;
  }

  private View footer()
  {
    TextView all = new TextView(_context);
    all.setText(R.string.bg_all_settings);
    all.setTextSize(14);
    all.setGravity(Gravity.CENTER);
    all.setPadding(dp(12), dp(10), dp(12), dp(12));
    all.setTextColor(color(R.color.tool_text_dim));
    all.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { _callback.open_settings(); }
    });
    return all;
  }

  /** The panel scrolls inside a box, it never grows past the keyboard. */
  private int content_height()
  {
    int screen = _context.getResources().getDisplayMetrics().heightPixels;
    return (int)(screen * 0.42f);
  }

  private void show_tab(int tab)
  {
    _tab = tab;
    _tabs.removeAllViews();
    for (int i = 0; i < TAB_LABELS.length; i++)
      _tabs.addView(tab_chip(i));
    _content.removeAllViews();
    switch (tab)
    {
      case TAB_SIZE: build_size(); break;
      case TAB_SOUND: build_sound(); break;
      case TAB_VIBRATION: build_vibration(); break;
      case TAB_BACKGROUND: build_background(); break;
      case TAB_DECOR: build_decor(); break;
      case TAB_LANGUAGE: build_language(); break;
      case TAB_BACKUP: build_backup(); break;
      case TAB_PRIVACY: build_privacy(); break;
      case TAB_THEME:
      default: build_theme(); break;
    }
  }

  private View tab_chip(final int tab)
  {
    TextView chip = chip(_context.getString(TAB_LABELS[tab]), tab == _tab,
        new View.OnClickListener()
        {
          public void onClick(View v) { show_tab(tab); }
        });
    chip.setTextSize(13);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    lp.setMargins(dp(2), dp(2), dp(2), dp(2));
    chip.setLayoutParams(lp);
    return chip;
  }

  /* Sections */

  private void build_theme()
  {
    _content.addView(label(R.string.bg_theme_title));
    String[] names = _context.getResources().getStringArray(R.array.pref_theme_entries);
    String[] values = _context.getResources().getStringArray(R.array.pref_theme_values);
    String current = _prefs.getString("theme", "system");
    LinearLayout row = null;
    for (int i = 0; i < values.length; i++)
    {
      if (i % 3 == 0)
        row = new_row();
      final String value = values[i];
      TextView chip = chip(names[i], value.equals(current),
          new View.OnClickListener()
          {
            public void onClick(View v) { set_string("theme", value); }
          });
      chip.setTextSize(13);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
          ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
      lp.setMargins(dp(2), dp(2), dp(2), dp(2));
      chip.setLayoutParams(lp);
      row.addView(chip);
    }
  }

  private void build_size()
  {
    _content.addView(label(R.string.bg_size_title));
    if (_size == null)
      _size = new SizeControls(_context, new SizeControls.Callback()
      {
        public void size_changed() { Log.i(TAG, "quick settings: size changed"); }
      });
    _size.reload();
    _content.addView(_size.view());
  }

  private void build_sound()
  {
    _content.addView(label(R.string.bg_sound_key));
    String current = _prefs.getString("key_sound", "off");
    LinearLayout row = new_row();
    for (int i = 0; i < KEY_SOUNDS.length; i++)
    {
      final String value = KEY_SOUNDS[i];
      TextView chip = chip(_context.getString(KEY_SOUND_LABELS[i]),
          value.equals(current), new View.OnClickListener()
          {
            public void onClick(View v) { set_string("key_sound", value); }
          });
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
          ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
      lp.setMargins(dp(2), dp(2), dp(2), dp(2));
      chip.setLayoutParams(lp);
      row.addView(chip);
    }
    _content.addView(note(R.string.bg_sound_note));
  }

  private void build_vibration()
  {
    _content.addView(label(R.string.bg_vibrate_title));
    toggle(R.string.bg_vibrate_on, "vibrate_custom", false);
    slider(R.string.bg_vibrate_strength, "vibrate_duration", 0, 100, 20,
        "ms", 1);
    _content.addView(note(R.string.bg_vibrate_note));
  }

  private void build_background()
  {
    _content.addView(label(R.string.bg_bg_title));
    toggle(R.string.bg_bg_enabled, VideoBackground.KEY_ENABLED, false);
    String uri = _prefs.getString(VideoBackground.KEY_URI, null);
    String what;
    if (uri == null || uri.isEmpty())
      what = _context.getString(R.string.bg_bg_none);
    else
    {
      String name = VideoBackgroundPreference.display_name(_context, uri);
      int pattern = VideoBackground.is_image(_context, uri)
        ? R.string.bg_bg_is_image : R.string.bg_bg_is_video;
      what = _context.getString(pattern, name);
    }
    _content.addView(note_text(what));
    TextView choose = chip(_context.getString(R.string.bg_bg_choose), true,
        new View.OnClickListener()
        {
          public void onClick(View v) { _callback.open_settings(); }
        });
    LinearLayout choose_row = new_row();
    choose.setLayoutParams(new LinearLayout.LayoutParams(0,
          ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    choose_row.addView(choose);
    _content.addView(note(R.string.bg_bg_choose_note));
    _content.addView(label(R.string.bg_bg_sound));
    boolean sound = VideoBackground.SOUND_ON.equals(
        _prefs.getString(VideoBackground.KEY_SOUND, "silent"));
    LinearLayout sound_row = new_row();
    add_chip(sound_row, R.string.bg_bg_silent, !sound,
        VideoBackground.KEY_SOUND, "silent");
    add_chip(sound_row, R.string.bg_bg_sound_on, sound,
        VideoBackground.KEY_SOUND, VideoBackground.SOUND_ON);
    slider(R.string.bg_bg_dim, VideoBackground.KEY_DIM, 0, 80, 30, "%", 1);
    slider(R.string.bg_bg_key_alpha, VideoBackground.KEY_KEY_ALPHA, 0, 90,
        VideoBackground.DEFAULT_KEY_ALPHA, "%", 1);
    _content.addView(note(R.string.bg_bg_floor_note));
  }

  private void build_decor()
  {
    _content.addView(label(R.string.bg_decor_title));
    TextView open = chip(_context.getString(R.string.bg_decor_open), true,
        new View.OnClickListener()
        {
          public void onClick(View v) { _callback.open_decor(); }
        });
    LinearLayout row = new_row();
    open.setLayoutParams(new LinearLayout.LayoutParams(0,
          ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    row.addView(open);
    _content.addView(note(R.string.bg_decor_note));
  }

  private void build_language()
  {
    _content.addView(label(R.string.bg_lang_title));
    List<String> names = layout_labels();
    int current = current_layout();
    LinearLayout row = null;
    for (int i = 0; i < names.size(); i++)
    {
      if (i % 2 == 0)
        row = new_row();
      final int index = i;
      TextView chip = chip(names.get(i), i == current,
          new View.OnClickListener()
          {
            public void onClick(View v) { select_layout(index); }
          });
      chip.setTextSize(13);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
          ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
      lp.setMargins(dp(2), dp(2), dp(2), dp(2));
      chip.setLayoutParams(lp);
      row.addView(chip);
    }
    TextView manage = chip(_context.getString(R.string.bg_lang_manage), false,
        new View.OnClickListener()
        {
          public void onClick(View v) { _callback.open_settings(); }
        });
    LinearLayout manage_row = new_row();
    manage.setLayoutParams(new LinearLayout.LayoutParams(0,
          ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    manage_row.addView(manage);
    _content.addView(note(R.string.bg_lang_note));
  }

  /* Backup and privacy */

  private void build_backup()
  {
    _content.addView(label(R.string.bg_bk_title));
    _backup_status = note_text(_context.getString(R.string.bg_bk_none_yet));
    LinearLayout save_row = new_row();
    add_action(save_row, R.string.bg_bk_save, new View.OnClickListener()
    {
      public void onClick(View v) { do_backup(); }
    });
    LinearLayout last_row = new_row();
    add_action(last_row, R.string.bg_bk_restore_last, new View.OnClickListener()
    {
      public void onClick(View v) { do_restore_latest(); }
    });
    LinearLayout clip_row = new_row();
    add_action(clip_row, R.string.bg_bk_restore_clip, new View.OnClickListener()
    {
      public void onClick(View v) { do_restore_clipboard(); }
    });
    _content.addView(_backup_status);
    _content.addView(note(R.string.bg_bk_note));
  }

  private void do_backup()
  {
    SettingsBackup.Result r = SettingsBackup.write(_context);
    if (r.error != null || r.path == null)
      set_backup_status(_context.getString(R.string.bg_bk_failed));
    else
      set_backup_status(_context.getString(R.string.bg_bk_saved, r.path,
            r.applied));
  }

  private void do_restore_latest()
  {
    SettingsBackup.Found found = SettingsBackup.latest(_context);
    if (found == null)
    {
      set_backup_status(_context.getString(R.string.bg_bk_none));
      return;
    }
    restore(found.json, found.path);
  }

  private void do_restore_clipboard()
  {
    String text = SettingsBackup.clipboard_text(_context);
    if (text == null || text.trim().isEmpty())
    {
      set_backup_status(_context.getString(R.string.bg_bk_empty));
      return;
    }
    restore(text, _context.getString(R.string.bg_bk_from_clipboard));
  }

  private void restore(String json, String from)
  {
    SettingsBackup.Result r = SettingsBackup.apply(_context, json);
    if (r.error != null)
      set_backup_status(_context.getString(R.string.bg_bk_bad));
    else
      set_backup_status(_context.getString(R.string.bg_bk_restored, from,
            r.applied));
  }

  private void set_backup_status(String text)
  {
    if (_backup_status != null)
      _backup_status.setText(text);
    Log.i(TAG, "quick settings: backup: " + text);
  }

  private void build_privacy()
  {
    _content.addView(label(R.string.bg_pv_title));
    boolean on = PrivacyMode.is_on(_context);
    LinearLayout row = new LinearLayout(_context);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(dp(14), dp(6), dp(14), dp(6));
    TextView name = new TextView(_context);
    name.setText(R.string.bg_pv_on);
    name.setTextSize(15);
    name.setTextColor(color(R.color.tool_text));
    name.setLayoutParams(new LinearLayout.LayoutParams(0,
          ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    row.addView(name);
    Switch button = new Switch(_context);
    button.setChecked(on);
    button.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener()
    {
      public void onCheckedChanged(CompoundButton b, boolean checked)
      {
        PrivacyMode.set_on(_context, checked);
        show_tab(TAB_PRIVACY);
      }
    });
    row.addView(button);
    _content.addView(row);
    _content.addView(note(R.string.bg_pv_why));
    _content.addView(note(on ? R.string.bg_pv_state_on : R.string.bg_pv_state_off));
  }

  private void add_action(LinearLayout row, int text, View.OnClickListener click)
  {
    TextView action = chip(_context.getString(text), true, click);
    action.setLayoutParams(new LinearLayout.LayoutParams(0,
          ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    row.addView(action);
  }

  /* Language */

  /** Names of the layouts the user configured, in the order the keyboard
      switches between them. */
  private List<String> layout_labels()
  {
    List<String> out = new ArrayList<String>();
    String json = _prefs.getString("layouts", null);
    if (json == null || json.isEmpty())
    {
      out.add(_context.getString(R.string.pref_layout_e_system));
      return out;
    }
    LayoutsPreference.Serializer serializer = new LayoutsPreference.Serializer();
    List<String> ids = LayoutsPreference.get_layout_names(_context.getResources());
    String[] names = _context.getResources()
      .getStringArray(R.array.pref_layout_entries);
    try
    {
      JSONArray arr = new JSONArray(json);
      for (int i = 0; i < arr.length(); i++)
      {
        LayoutsPreference.Layout layout = serializer.load_item(arr.get(i));
        if (layout instanceof LayoutsPreference.NamedLayout)
        {
          String id = ((LayoutsPreference.NamedLayout)layout).name;
          int index = ids.indexOf(id);
          out.add(index >= 0 ? names[index] : id);
        }
        else if (layout instanceof LayoutsPreference.CustomLayout)
        {
          KeyboardData parsed = ((LayoutsPreference.CustomLayout)layout).parsed;
          out.add((parsed != null && parsed.name != null && !parsed.name.isEmpty())
              ? parsed.name : _context.getString(R.string.pref_layout_e_custom));
        }
        else
          out.add(_context.getString(R.string.pref_layout_e_system));
      }
    }
    catch (Exception e)
    {
      Log.e(TAG, "quick settings: can't read the layouts", e);
    }
    if (out.isEmpty())
      out.add(_context.getString(R.string.pref_layout_e_system));
    return out;
  }

  private boolean landscape()
  {
    return _context.getResources().getConfiguration().orientation
      == Configuration.ORIENTATION_LANDSCAPE;
  }

  private int current_layout()
  {
    return _prefs.getInt(landscape() ? "current_layout_landscape"
        : "current_layout_portrait", 0);
  }

  private void select_layout(int index)
  {
    Log.i(TAG, "quick settings: layout " + index);
    _prefs.edit()
      .putInt("current_layout_portrait", index)
      .putInt("current_layout_landscape", index)
      .apply();
    show_tab(TAB_LANGUAGE);
  }

  /* Widgets */

  private TextView label(int text)
  {
    TextView v = new TextView(_context);
    v.setText(text);
    v.setTextSize(15);
    v.setPadding(dp(14), dp(10), dp(14), dp(2));
    v.setTextColor(color(R.color.tool_text));
    return v;
  }

  private TextView note(int text)
  {
    TextView v = note_text(_context.getString(text));
    return v;
  }

  private TextView note_text(String text)
  {
    TextView v = new TextView(_context);
    v.setText(text);
    v.setTextSize(12);
    v.setPadding(dp(14), dp(4), dp(14), dp(6));
    v.setTextColor(color(R.color.tool_text_dim));
    return v;
  }

  private LinearLayout new_row()
  {
    LinearLayout row = new LinearLayout(_context);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setPadding(dp(10), dp(2), dp(10), dp(2));
    _content.addView(row);
    return row;
  }

  private void add_chip(LinearLayout row, int text, boolean selected,
      final String key, final String value)
  {
    TextView chip = chip(_context.getString(text), selected,
        new View.OnClickListener()
        {
          public void onClick(View v) { set_string(key, value); }
        });
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    lp.setMargins(dp(2), dp(2), dp(2), dp(2));
    chip.setLayoutParams(lp);
    row.addView(chip);
  }

  private TextView chip(String text, boolean selected, View.OnClickListener click)
  {
    TextView v = new TextView(_context);
    v.setText(text);
    v.setTextSize(14);
    v.setGravity(Gravity.CENTER);
    v.setPadding(dp(10), dp(7), dp(10), dp(7));
    v.setTextColor(color(selected ? R.color.tool_text : R.color.tool_text_dim));
    GradientDrawable bg = new GradientDrawable();
    bg.setCornerRadius(dp(14));
    if (selected)
      bg.setColor(color(R.color.tool_cell));
    else
    {
      bg.setColor(0);
      bg.setStroke(dp(1), color(R.color.tool_text_dim));
    }
    v.setBackground(bg);
    v.setOnClickListener(click);
    return v;
  }

  private void toggle(int text, final String key, boolean def)
  {
    LinearLayout row = new LinearLayout(_context);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(dp(14), dp(6), dp(14), dp(6));
    TextView label = new TextView(_context);
    label.setText(text);
    label.setTextSize(14);
    label.setTextColor(color(R.color.tool_text));
    label.setLayoutParams(new LinearLayout.LayoutParams(0,
          ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    row.addView(label);
    Switch button = new Switch(_context);
    boolean value;
    try
    {
      value = _prefs.getBoolean(key, def);
    }
    catch (ClassCastException e)
    {
      value = def;
    }
    button.setChecked(value);
    button.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener()
    {
      public void onCheckedChanged(CompoundButton b, boolean checked)
      {
        _prefs.edit().putBoolean(key, checked).apply();
      }
    });
    row.addView(button);
    _content.addView(row);
  }

  private void slider(int text, final String key, final int min, final int max,
      int def, final String suffix, final int scale)
  {
    LinearLayout row = new LinearLayout(_context);
    row.setOrientation(LinearLayout.VERTICAL);
    row.setPadding(dp(14), dp(6), dp(14), dp(2));
    final TextView label = new TextView(_context);
    label.setTextSize(14);
    label.setTextColor(color(R.color.tool_text));
    final int value = clamp(read_int(key, min, max, def, scale), min, max);
    label.setText(value_text(text, value, suffix, scale));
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
        label.setText(value_text(text, v, suffix, scale));
        if (scale == 1)
          _prefs.edit().putInt(key, v).apply();
        else
          _prefs.edit().putFloat(key, v / (float)scale).apply();
      }
      public void onStartTrackingTouch(SeekBar b) {}
      public void onStopTrackingTouch(SeekBar b) {}
    });
    row.addView(bar);
    _content.addView(row);
  }

  private int read_int(String key, int min, int max, int def, int scale)
  {
    if (scale != 1)
    {
      try
      {
        return Math.round(_prefs.getFloat(key, def / (float)scale) * scale);
      }
      catch (ClassCastException e)
      {
        return def;
      }
    }
    try
    {
      return _prefs.getInt(key, def);
    }
    catch (ClassCastException e)
    {
      return def;
    }
  }

  private String value_text(int text, int value, String suffix, int scale)
  {
    String number = scale == 1 ? String.valueOf(value)
      : String.format(Locale.US, scale == 10 ? "%.1f" : "%.2f",
          value / (float)scale);
    return _context.getString(text) + "  " + number + suffix;
  }

  private void set_string(String key, String value)
  {
    Log.i(TAG, "quick settings: " + key + "=" + value);
    _prefs.edit().putString(key, value).apply();
    // Repaint the tab so the chosen value shows.
    show_tab(_tab);
  }

  private static int clamp(int v, int min, int max)
  {
    return Math.max(min, Math.min(max, v));
  }

  private int color(int id)
  {
    return _context.getResources().getColor(id);
  }

  /** Background of the panel, the same colour as the keyboard. */
  private int keyboard_color()
  {
    try
    {
      TypedArray s = _context.getTheme()
        .obtainStyledAttributes(R.styleable.keyboard);
      int c = s.getColor(R.styleable.keyboard_colorKeyboard, 0xff000000);
      s.recycle();
      return c;
    }
    catch (Exception e)
    {
      return 0xff000000;
    }
  }

  private int dp(int v)
  {
    return (int)TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
        _context.getResources().getDisplayMetrics());
  }
}
