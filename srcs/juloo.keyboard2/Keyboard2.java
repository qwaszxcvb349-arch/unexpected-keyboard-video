package juloo.keyboard2;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.drawable.Drawable;
import android.inputmethodservice.InputMethodService;
import android.os.Build.VERSION;
import android.os.Handler;
import android.os.IBinder;
import android.os.SystemClock;
import android.text.InputType;
import android.util.Log;
import android.util.LogPrinter;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.ImageView;
import android.view.inputmethod.InputMethodSubtype;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import juloo.cdict.Cdict;
import juloo.keyboard2.dict.Dictionaries;
import juloo.keyboard2.dict.DictionariesActivity;
import juloo.keyboard2.dict.DictionarySwitcher;
import juloo.keyboard2.suggestions.CandidatesView;
import juloo.keyboard2.suggestions.Suggestions;

public class Keyboard2 extends InputMethodService
  implements SharedPreferences.OnSharedPreferenceChangeListener
{
  /** The view containing the keyboard and candidates view. */
  private ViewGroup _keyboard_container_view;
  private Receiver _recvr;
  private ToolsPane _tools_pane;
  private QuickSettingsPane _quick_settings;
  private TranslationPane _translation_pane;
  private TextToolsPane _text_tools;
  private TextEditPane _text_edit;
  private SoundPane _sound_pane;
  private PhraseLibrary _phrases;
  private EmojiSearch _emoji_search;
  private Stickers _stickers;
  /** The part of the keyboard that is drawn over the video background. */
  private ViewGroup _keyboard_content_view;
  private View _toolbar;
  private Keyboard2View _keyboard_layout_view;
  private CandidatesView _candidates_view;
  /** Whether the word strip currently holds words, so a later refresh does
      not hand the slot back to the toolbar. */
  private boolean _strip_has_words;
  /** Plays the video behind the keys, 'null' when the view is not created. */
  private VideoBackground _video_background;
  private Suggestions _suggestions;
  private KeyEventHandler _keyeventhandler;

  /** Installed and current locales. */
  private Dictionaries _dictionaries;
  private ViewGroup _emojiPane = null;
  private ViewGroup _clipboard_pane = null;
  private DecorPane _decor_pane = null;
  private Handler _handler;

  private Config _config;

  private FoldStateTracker _foldStateTracker;

  /** Show the keyboard as soon as a window gets the focus, until this time.
      Static because the keyboard might not be running yet. */
  private static long _show_on_next_input_until = 0;

  void set_layout(KeyboardData l)
  {
    _keyboard_layout_view.setKeyboard(l);
    _keyeventhandler.layout_changed(l);
  }

  void incrTextLayout(int delta)
  {
    _config.incr_current_layout(delta);
    // The active dictionary depends on the current layout.
    refresh_current_dictionary();
    refresh_candidates_view();
    set_layout(_config.current_layout());
  }

  void setSpecialLayout(KeyboardData l)
  {
    _config.set_special_layout(l);
    set_layout(l);
  }

  @Override
  protected void attachBaseContext(android.content.Context base)
  {
    super.attachBaseContext(AppLocale.wrap(base));
  }

  @Override
  public void onCreate()
  {
    super.onCreate();
    SharedPreferences prefs = DirectBootAwarePreferences.get_shared_preferences(this);
    _handler = new Handler(getMainLooper());
    _foldStateTracker = new FoldStateTracker(this);
    _dictionaries = Dictionaries.instance(this);
    Config.initGlobalConfig(prefs, getResources(),
        _foldStateTracker.isUnfolded(), _dictionaries);
    _config = Config.globalConfig();
    _recvr = this.new Receiver();
    juloo.keyboard2.suggestions.ArabicPredictor.init(this);
    _suggestions = new Suggestions(_recvr, _config);
    _keyeventhandler = new KeyEventHandler(_config, _recvr, _suggestions);
    KeyValue.Stateful._handler = _recvr;
    _config.handler = _keyeventhandler;
    prefs.registerOnSharedPreferenceChangeListener(this);
    Logs.set_debug_logs(getResources().getBoolean(R.bool.debug_logs));
    refreshSubtypeImm();
    create_keyboard_view();
    ClipboardHistoryService.on_startup(this, _keyeventhandler);
    _foldStateTracker.setChangedCallback(() -> { refresh_config(); });
    register_debug_receiver();
  }

  /**
   * Test hook: the emulator test opens a panel with
   *   adb shell am broadcast -a juloo.keyboard2.DEBUG --es panel decor
   * Only active in builds that keep debug logs on.
   */
  private void register_debug_receiver()
  {
    if (!getResources().getBoolean(R.bool.debug_logs))
      return;
    android.content.BroadcastReceiver receiver =
      new android.content.BroadcastReceiver()
      {
        @Override
        public void onReceive(android.content.Context context,
            android.content.Intent intent)
        {
          String panel = intent.getStringExtra("panel");
          Log.i("UKVideo", "debug panel: " + panel);
          if (panel == null)
            return;
          if (panel.equals("theme"))
          {
            String v = intent.getStringExtra("value");
            if (v != null)
            {
              // The keyboard reads its settings from the direct-boot aware
              // prefs file, not from the default one.
              android.content.SharedPreferences sp =
                DirectBootAwarePreferences.get_shared_preferences(Keyboard2.this);
              boolean ok = sp.edit().putString("theme", v).commit();
              String back = sp.getString("theme", "?");
              Log.i("UKVideo", "theme set " + v + " stored=" + ok + " read=" + back);
            }
            return;
          }
          if (panel.equals("type"))
          {
            // Type text through the editor, for automated tests. The word is
            // then handed to the handler exactly like real typing does, so
            // suggestions and word replacement behave as they do for a user.
            String text = intent.getStringExtra("text");
            if (text != null)
            {
              android.view.inputmethod.InputConnection c =
                getCurrentInputConnection();
              if (c != null)
              {
                c.commitText(text, 1);
                refresh_word_suggestions();
              }
            }
            return;
          }
          if (panel.equals("tool"))
          {
            String id = intent.getStringExtra("id");
            if (id != null)
              run_tool(id);
            return;
          }
          if (panel.equals("suggest"))
          {
            // Tap the Nth visible suggestion, for automated tests.
            int n = intent.getIntExtra("index", 0);
            if (_suggestions != null && n < _suggestions.count)
              _keyeventhandler.suggestion_entered(_suggestions.suggestions[n]);
            return;
          }
          switch (panel)
          {
            case "decor": show_decor_pane(); break;
            case "tools": show_tools_pane(); break;
            case "quick": show_quick_settings(); break;
            case "translate": show_translation_pane(); break;
            case "text_tools": show_text_tools(); break;
            case "text_edit": show_text_edit(); break;
            case "sound": show_sound_pane(); break;
            case "phrases": show_phrases(); break;
            case "emoji_search": show_emoji_search(); break;
            case "stickers": show_stickers(); break;
            case "calc": show_calc(); break;
            case "counter": show_counter(); break;
            case "date": show_date(); break;
            case "keyboard":
              ensure_visible();
              setInputView(_keyboard_container_view);
              _keyboard_layout_view.reset();
              break;
          }
        }
      };
    if (android.os.Build.VERSION.SDK_INT >= 33)
      registerReceiver(receiver,
          new android.content.IntentFilter("juloo.keyboard2.DEBUG"),
          android.content.Context.RECEIVER_EXPORTED);
    else
      registerReceiver(receiver,
          new android.content.IntentFilter("juloo.keyboard2.DEBUG"));
  }

  @Override
  public void onDestroy() {
    super.onDestroy();
    PasteTranslate.release();

    if (_video_background != null)
    {
      _video_background.release();
      _video_background = null;
    }
    _foldStateTracker.close();
  }

  private void create_keyboard_view()
  {
    _keyboard_container_view = (ViewGroup)inflate_view(R.layout.keyboard);
    _keyboard_layout_view = (Keyboard2View)_keyboard_container_view.findViewById(R.id.keyboard_view);
    _candidates_view = (CandidatesView)_keyboard_container_view.findViewById(R.id.candidates_view);
    _keyboard_content_view = (ViewGroup)_keyboard_container_view.findViewById(R.id.keyboard_content);
    _toolbar = _keyboard_container_view.findViewById(R.id.toolbar);
    // The video layer fills the keyboard but must not stretch it: a
    // match_parent child inside a wrap_content container measures as tall as
    // the whole screen and leaves an empty band under the keys.
    final View video_layer_view = _keyboard_container_view.findViewById(R.id.video_layer);
    _keyboard_content_view.addOnLayoutChangeListener(
        new View.OnLayoutChangeListener()
        {
          public void onLayoutChange(View v, int l, int t, int r, int b,
              int ol, int ot, int or, int ob)
          {
            if (video_layer_view == null)
              return;
            ViewGroup.LayoutParams lp = video_layer_view.getLayoutParams();
            if (lp.height != b - t)
            {
              lp.height = b - t;
              video_layer_view.setLayoutParams(lp);
            }
          }
        });
    _decor_pane = null;
    if (_video_background != null)
      _video_background.release();
    _video_background = new VideoBackground(this,
        _keyboard_container_view.findViewById(R.id.video_layer),
        _keyboard_container_view.findViewById(R.id.video_scrim),
        (TextureView)_keyboard_container_view.findViewById(R.id.video_background),
        (ImageView)_keyboard_container_view.findViewById(R.id.background_image));
    _tools_pane = null;
    setup_toolbar();
    setup_tashkeel_row();
    PasteTranslate.install(_keyboard_container_view);
  }

  private void setup_toolbar()
  {
    View.OnClickListener switch_language = new View.OnClickListener()
    {
      public void onClick(View v)
      {
        _recvr.handle_event_key(KeyValue.Event.SWITCH_TEXT);
        _keyboard_container_view.postDelayed(new Runnable()
        {
          public void run() { update_lang_labels(); }
        }, 150);
      }
    };
    View lang_primary = _keyboard_container_view.findViewById(R.id.tool_lang_primary);
    if (lang_primary != null)
      lang_primary.setOnClickListener(switch_language);
    View lang_second = _keyboard_container_view.findViewById(R.id.tool_lang_second);
    if (lang_second != null)
      lang_second.setOnClickListener(switch_language);
    set_tool(R.id.tool_globe, KeyValue.Event.CHANGE_METHOD_PICKER);
    View stickers = _keyboard_container_view.findViewById(R.id.tool_stickers);
    if (stickers != null)
      stickers.setOnClickListener(new View.OnClickListener()
      {
        public void onClick(View v) { show_stickers(); }
      });
    View translate = _keyboard_container_view.findViewById(R.id.tool_translate);
    if (translate != null)
      translate.setOnClickListener(new View.OnClickListener()
      {
        public void onClick(View v) { show_translation_pane(); }
      });
    set_tool(R.id.tool_emoji, KeyValue.Event.SWITCH_EMOJI);
    set_tool(R.id.tool_decor, KeyValue.Event.SWITCH_DECOR);
    View gear = _keyboard_container_view.findViewById(R.id.tool_settings);
    if (gear != null)
      gear.setOnClickListener(new View.OnClickListener()
      {
        public void onClick(View v) { show_quick_settings(); }
      });
    View grid = _keyboard_container_view.findViewById(R.id.tool_grid);
    if (grid != null)
      grid.setOnClickListener(new View.OnClickListener()
      {
        public void onClick(View v) { show_tools_pane(); }
      });
  }

  /** The language key shows the layout in use: «ع» for Arabic, «En» for
      English. The key for the other language sits next to it. */
  /** Feed the word before the cursor to the suggestions, so the strip shows
      when the keyboard opens on a field that already has text. */
  void refresh_word_suggestions()
  {
    if (_keyeventhandler == null)
      return;
    android.view.inputmethod.InputConnection ic = getCurrentInputConnection();
    if (ic == null)
      return;
    CharSequence before = ic.getTextBeforeCursor(64, 0);
    if (before == null)
    {
      _keyeventhandler.currently_typed_word("");
      return;
    }
    String t = before.toString();
    int i = t.length();
    while (i > 0 && !Character.isWhitespace(t.charAt(i - 1)))
      i--;
    _keyeventhandler.currently_typed_word(t.substring(i));
  }

  void update_lang_labels()
  {
    if (_keyboard_container_view == null)
      return;
    android.widget.TextView primary =
      (android.widget.TextView)_keyboard_container_view.findViewById(R.id.tool_lang_primary);
    android.widget.TextView second =
      (android.widget.TextView)_keyboard_container_view.findViewById(R.id.tool_lang_second);
    if (primary == null || second == null)
      return;
    KeyboardData layout = _config.current_layout();
    boolean arabic = layout == null || !"latin".equals(layout.script);
    primary.setText(arabic ? "\u0639" : "En");
    second.setText(arabic ? "En" : "\u0639");
    // The language circle takes its colour from the theme, so a new theme
    // changes it too.
    // The keyboard theme lives on the inflated views' context, not on the
    // service theme: resolving from [getTheme()] always gave the app accent.
    android.view.ContextThemeWrapper ctx =
      new android.view.ContextThemeWrapper(this, _config.theme);
    android.util.TypedValue tv = new android.util.TypedValue();
    int accent = 0xFF06B6D4;
    int key = 0xFF1E293B;
    int label = 0xFFFFFFFF;
    if (ctx.getTheme().resolveAttribute(R.attr.colorKeyActivated, tv, true) && tv.data != 0)
      accent = tv.data;
    if (ctx.getTheme().resolveAttribute(R.attr.colorKey, tv, true) && tv.data != 0)
      key = tv.data;
    if (ctx.getTheme().resolveAttribute(R.attr.colorLabel, tv, true) && tv.data != 0)
      label = tv.data;
    // The accent has to stand out from the keys: on themes whose accent is
    // close to the key colour (Ramadan's purple) the label colour is used
    // instead, so the circle is always visible.
    if (Math.abs(luma(accent) - luma(key)) < 0.25f)
      accent = label;
    int ink = luma(accent) > 0.5f ? 0xFF101828 : 0xFFFFFFFF;
    primary.setTextColor(ink);
    // The other language has no circle: it takes the theme's label colour,
    // like the icons next to it.
    second.setTextColor(label);
    // Every toolbar icon takes the same label colour. Tinting them here
    // instead of relying on the style keeps them readable on dark themes.
    apply_toolbar_icon_color(label);
    primary.setBackground(accent_circle(accent, arabic));
    second.setBackground(accent_circle(accent, !arabic));
  }

  /** Tint every icon button in the toolbar with [color]. */
  private void apply_toolbar_icon_color(int color)
  {
    View toolbar = _keyboard_container_view.findViewById(R.id.toolbar);
    if (!(toolbar instanceof android.view.ViewGroup))
      return;
    android.content.res.ColorStateList tint =
      android.content.res.ColorStateList.valueOf(color);
    android.view.ViewGroup g = (android.view.ViewGroup)toolbar;
    for (int i = 0; i < g.getChildCount(); i++)
    {
      View v = g.getChildAt(i);
      if (v instanceof android.widget.ImageView)
        ((android.widget.ImageView)v).setImageTintList(tint);
    }
  }

  /** Perceived brightness of a colour, 0 to 1. */
  static float luma(int c)
  {
    float r = ((c >> 16) & 0xFF) / 255f;
    float g = ((c >> 8) & 0xFF) / 255f;
    float b = (c & 0xFF) / 255f;
    return 0.299f * r + 0.587f * g + 0.114f * b;
  }

  /** An oval in the theme accent colour, or nothing. */
  static android.graphics.drawable.Drawable accent_circle(int color, boolean on)
  {
    if (!on)
      return null;
    android.graphics.drawable.GradientDrawable d =
      new android.graphics.drawable.GradientDrawable();
    d.setShape(android.graphics.drawable.GradientDrawable.OVAL);
    d.setColor(color);
    return d;
  }

  private void set_tool(int id, final KeyValue.Event ev)
  {
    View v = _keyboard_container_view.findViewById(id);
    if (v == null)
      return;
    v.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View _) { _recvr.handle_event_key(ev); }
    });
  }

  /** The Arabic diacritics, offered in their own row above the letters. The
      row closes as soon as one is picked. */
  static final String[] TASHKEEL = {
    "\u064E", "\u064F", "\u0650", "\u0651", "\u0652",
    "\u064B", "\u064C", "\u064D"
  };

  void toggle_tashkeel_row()
  {
    View row = _keyboard_container_view.findViewById(R.id.tashkeel_row);
    if (row == null)
      return;
    row.setVisibility(row.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
  }

  private void setup_tashkeel_row()
  {
    final View row = _keyboard_container_view.findViewById(R.id.tashkeel_row);
    if (!(row instanceof android.widget.LinearLayout))
      return;
    android.widget.LinearLayout ll = (android.widget.LinearLayout)row;
    ll.removeAllViews();
    float d = getResources().getDisplayMetrics().density;
    for (int i = 0; i < TASHKEEL.length; i++)
    {
      final String mark = TASHKEEL[i];
      android.widget.TextView v = new android.widget.TextView(this);
      android.widget.LinearLayout.LayoutParams lp =
        new android.widget.LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.MATCH_PARENT, 1f);
      v.setLayoutParams(lp);
      v.setGravity(android.view.Gravity.CENTER);
      v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 20);
      v.setTextColor(0xFFEAF6F7);
      v.setText(mark);
      v.setOnClickListener(new View.OnClickListener()
      {
        public void onClick(View _v)
        {
          android.view.inputmethod.InputConnection c = getCurrentInputConnection();
          if (c != null)
            c.commitText(mark, 1);
          row.setVisibility(View.GONE);
        }
      });
      ll.addView(v);
    }
  }


  /* Calculator, word counter, date insert, privacy mode and settings backup,
     opened from the tools pane. */

  private QuickCalc _quick_calc;
  private TextCounter _text_counter;
  private DateInsert _date_insert;

  /** The text of the field being typed in, around the cursor. */
  String editor_text()
  {
    android.view.inputmethod.InputConnection c = getCurrentInputConnection();
    if (c == null)
      return "";
    CharSequence before = c.getTextBeforeCursor(2000, 0);
    CharSequence after = c.getTextAfterCursor(2000, 0);
    return "" + (before == null ? "" : before) + (after == null ? "" : after);
  }

  void back_to_keyboard()
  {
    setInputView(_keyboard_container_view);
    _keyboard_layout_view.reset();
  }

  void commit_text(String text)
  {
    android.view.inputmethod.InputConnection c = getCurrentInputConnection();
    if (c != null && text != null)
      c.commitText(text, 1);
  }

  void show_calc()
  {
    ensure_visible();
    if (_quick_calc == null)
      _quick_calc = new QuickCalc(new ContextThemeWrapper(this, _config.theme),
          new QuickCalc.Callback()
          {
            public String editor_text() { return Keyboard2.this.editor_text(); }
            public void apply_result(String expression, String result)
            { commit_text(result); }
            public void close_calc() { back_to_keyboard(); }
          });
    setInputView(style_pane(_quick_calc.view()));
  }

  void show_counter()
  {
    ensure_visible();
    if (_text_counter == null)
      _text_counter = new TextCounter(new ContextThemeWrapper(this, _config.theme),
          new TextCounter.Callback()
          {
            public String editor_text() { return Keyboard2.this.editor_text(); }
            public void close_counter() { back_to_keyboard(); }
          });
    setInputView(style_pane(_text_counter.view()));
    _text_counter.refresh();
  }

  void show_date()
  {
    ensure_visible();
    if (_date_insert == null)
      _date_insert = new DateInsert(new ContextThemeWrapper(this, _config.theme),
          new DateInsert.Callback()
          {
            public void insert_text(String text)
            {
              commit_text(text);
              back_to_keyboard();
            }
            public void close_date() { back_to_keyboard(); }
          });
    setInputView(style_pane(_date_insert.view()));
  }

  void toggle_privacy()
  {
    PrivacyMode.set_on(this, !PrivacyMode.is_on(this));
    back_to_keyboard();
  }

  void run_backup()
  {
    SettingsBackup.Result r = SettingsBackup.write(this);
    Log.i("UKVideo", "backup: " + (r == null ? "null" : r.path));
    // Say where the file went: a silent save looks like nothing happened.
    String message;
    if (r == null || r.error != null)
      message = "مش قادر أحفظ النسخة الاحتياطية";
    else
      message = "النسخة الاحتياطية اتحفظت: " + r.path;
    android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_LONG).show();
    back_to_keyboard();
  }

  /** 0: full width, 1: shifted to the right, 2: shifted to the left. */
  int one_handed_mode()
  {
    return DirectBootAwarePreferences.get_shared_preferences(this)
      .getInt("one_handed_mode", 0);
  }

  void cycle_one_handed()
  {
    int mode = (one_handed_mode() + 1) % 3;
    DirectBootAwarePreferences.get_shared_preferences(this)
      .edit().putInt("one_handed_mode", mode).apply();
    apply_one_handed();
    back_to_keyboard();
  }

  /** Shrink the keys and move them to one side, so one thumb reaches all of
      them. The toolbar and the word strip stay full width. */
  void apply_one_handed()
  {
    if (_keyboard_layout_view == null)
      return;
    android.view.ViewGroup.LayoutParams lp = _keyboard_layout_view.getLayoutParams();
    int mode = one_handed_mode();
    int width = getResources().getDisplayMetrics().widthPixels;
    lp.width = (mode == 0) ? android.view.ViewGroup.LayoutParams.MATCH_PARENT
      : (int)(width * 0.86f);
    if (lp instanceof android.widget.LinearLayout.LayoutParams)
    {
      android.widget.LinearLayout.LayoutParams llp =
        (android.widget.LinearLayout.LayoutParams)lp;
      llp.gravity = (mode == 2) ? android.view.Gravity.START
        : (mode == 1) ? android.view.Gravity.END
        : android.view.Gravity.CENTER_HORIZONTAL;
    }
    _keyboard_layout_view.setLayoutParams(lp);
  }

  /** The toolbar and the word strip share one slot: exactly one of them is
      visible at any time. */
  void update_top_slot(boolean show_strip)
  {
    // The original keyboard has no toolbar: it is an option, off by default.
    boolean toolbar = _config.toolbar_enabled;
    if (_candidates_view != null)
      _candidates_view.setVisibility(show_strip ? View.VISIBLE : View.GONE);
    if (_toolbar != null)
      _toolbar.setVisibility(toolbar && !show_strip ? View.VISIBLE : View.GONE);
    View slot = _keyboard_container_view == null ? null
      : _keyboard_container_view.findViewById(R.id.top_slot);
    if (slot != null)
    {
      int h = (show_strip || toolbar) ? (int)(38 * getResources().getDisplayMetrics().density) : 0;
      ViewGroup.LayoutParams lp = slot.getLayoutParams();
      if (lp.height != h)
      {
        lp.height = h;
        slot.setLayoutParams(lp);
      }
    }
  }

  void show_tools_pane()
  {
    ensure_visible();
    Log.i("UKVideo", "tools pane: opening");
    if (_tools_pane == null)
      _tools_pane = new ToolsPane(new ContextThemeWrapper(this, _config.theme),
          new ToolsPane.Callback()
      {
        public void tool_clicked(String id)
        {
          run_tool(id);
        }

        public void close_tools()
        {
          setInputView(_keyboard_container_view);
          _keyboard_layout_view.reset();
        }
      });
    setInputView(style_pane(_tools_pane.view()));
  }

  /** One place for every tool, so the tests can open them too. */
  void run_tool(String id)
  {
          Log.i("UKVideo", "tools pane: " + id);
          if (id.equals("mic"))
            _recvr.handle_event_key(KeyValue.Event.SWITCH_VOICE_TYPING);
          else if (id.equals("settings"))
            show_quick_settings();
          else if (id.equals("size"))
          {
            show_quick_settings();
            if (_quick_settings != null)
              _quick_settings.show_section("size");
          }
          else if (id.equals("text_tools"))
            show_text_tools();
          else if (id.equals("sound"))
            show_sound_pane();
          else if (id.equals("phrases"))
            show_phrases();
          else if (id.equals("emoji_search"))
            show_emoji_search();
          else if (id.equals("stickers") || id.equals("gif"))
            show_stickers();
          else if (id.equals("edit_text"))
            show_text_edit();
          else if (id.equals("translate"))
            show_translation_pane();
          else if (id.equals("general"))
            _recvr.handle_event_key(KeyValue.Event.CONFIG);
          else if (id.equals("decor"))
            show_decor_pane();
          else if (id.equals("calc"))
            show_calc();
          else if (id.equals("counter"))
            show_counter();
          else if (id.equals("date"))
            show_date();
          else if (id.equals("privacy"))
            toggle_privacy();
          else if (id.equals("backup"))
            run_backup();
          else if (id.equals("onehand"))
            cycle_one_handed();
          else if (id.equals("clipboard"))
            _recvr.handle_event_key(KeyValue.Event.SWITCH_CLIPBOARD);
  }

  void show_translation_pane()
  {
    ensure_visible();
    Log.i("UKVideo", "translation pane: opening");
    if (_translation_pane == null)
      _translation_pane = new TranslationPane(
          new ContextThemeWrapper(this, _config.theme),
          new TranslationPane.Callback()
          {
            public String source_text()
            {
              InputConnection conn = getCurrentInputConnection();
              if (conn == null)
                return "";
              CharSequence before = conn.getTextBeforeCursor(200, 0);
              if (before == null)
                return "";
              String text = before.toString();
              int start = text.length();
              while (start > 0)
              {
                char c = text.charAt(start - 1);
                if (c == ' ' || c == '\n' || c == '\t')
                  break;
                start--;
              }
              return text.substring(start);
            }

            public void apply_translation(String source, String translated)
            {
              InputConnection conn = getCurrentInputConnection();
              if (conn == null || translated == null || translated.isEmpty())
                return;
              if (source != null && !source.isEmpty())
                conn.deleteSurroundingText(source.length(), 0);
              conn.commitText(translated, 1);
            }

            public void close_translation()
            {
              setInputView(_keyboard_container_view);
              _keyboard_layout_view.reset();
            }
          });
    setInputView(style_pane(_translation_pane.view()));
    _translation_pane.start();
  }

  void show_text_tools()
  {
    ensure_visible();
    Log.i("UKVideo", "text tools: opening");
    if (_text_tools == null)
      _text_tools = new TextToolsPane(
          new ContextThemeWrapper(this, _config.theme),
          new TextToolsPane.Callback()
          {
            public InputConnection input_connection()
            { return getCurrentInputConnection(); }

            public void close_text_tools()
            {
              setInputView(_keyboard_container_view);
              _keyboard_layout_view.reset();
            }
          });
    setInputView(style_pane(_text_tools.view()));
    _text_tools.refresh();
  }

  void show_text_edit()
  {
    ensure_visible();
    Log.i("UKVideo", "text edit: opening");
    if (_text_edit == null)
      _text_edit = new TextEditPane(
          new ContextThemeWrapper(this, _config.theme),
          new TextEditPane.Callback()
          {
            public InputConnection input_connection()
            { return getCurrentInputConnection(); }

            public void close_text_edit()
            {
              setInputView(_keyboard_container_view);
              _keyboard_layout_view.reset();
            }
          });
    setInputView(style_pane(_text_edit.view()));
    _text_edit.refresh();
  }

  void show_sound_pane()
  {
    ensure_visible();
    if (_sound_pane == null)
      _sound_pane = new SoundPane(new ContextThemeWrapper(this, _config.theme),
          new SoundPane.Callback()
          {
            public void close_sound_pane()
            {
              setInputView(_keyboard_container_view);
              _keyboard_layout_view.reset();
            }

            public void sound_settings_changed()
            { _keyboard_layout_view.reload_sound(); }
          });
    setInputView(style_pane(_sound_pane.view()));
  }

  void show_phrases()
  {
    ensure_visible();
    if (_phrases == null)
      _phrases = new PhraseLibrary(new ContextThemeWrapper(this, _config.theme),
          new PhraseLibrary.Callback()
          {
            public void insert_phrase(String text)
            {
              InputConnection conn = getCurrentInputConnection();
              if (conn != null && text != null)
                conn.commitText(text, 1);
              setInputView(_keyboard_container_view);
              _keyboard_layout_view.reset();
            }

            public void close_phrases()
            {
              setInputView(_keyboard_container_view);
              _keyboard_layout_view.reset();
            }
          });
    setInputView(style_pane(_phrases.view()));
  }

  void show_emoji_search()
  {
    ensure_visible();
    if (_emoji_search == null)
      _emoji_search = new EmojiSearch(new ContextThemeWrapper(this, _config.theme),
          new EmojiSearch.Callback()
          {
            public void insert_emoji(String emoji)
            {
              InputConnection conn = getCurrentInputConnection();
              if (conn != null && emoji != null)
                conn.commitText(emoji, 1);
            }

            public void close_emoji_search()
            {
              setInputView(_keyboard_container_view);
              _keyboard_layout_view.reset();
            }
          });
    setInputView(style_pane(_emoji_search.view()));
  }

  void show_stickers()
  {
    ensure_visible();
    if (_stickers == null)
      _stickers = new Stickers(new ContextThemeWrapper(this, _config.theme),
          new Stickers.Callback()
          {
            public void sticker_chosen(String name)
            {
              // The sticker goes into the message; the share sheet is only for
              // apps that do not take pictures from the keyboard.
              if (!Stickers.insert_sticker(Keyboard2.this, name))
                Stickers.share_sticker(Keyboard2.this, name);
              else
              {
                setInputView(_keyboard_container_view);
                _keyboard_layout_view.reset();
              }
            }

            public void close_stickers()
            {
              setInputView(_keyboard_container_view);
              _keyboard_layout_view.reset();
            }
          });
    setInputView(style_pane(_stickers.view()));
  }

  void show_quick_settings()
  {
    ensure_visible();
    Log.i("UKVideo", "quick settings: opening");
    if (_quick_settings == null)
      _quick_settings = new QuickSettingsPane(
          new ContextThemeWrapper(this, _config.theme),
          new QuickSettingsPane.Callback()
          {
            public void open_settings()
            { start_activity(SettingsActivity.class); }

            public void close()
            {
              setInputView(_keyboard_container_view);
              _keyboard_layout_view.reset();
            }
          });
    setInputView(style_pane(_quick_settings.view()));
  }

  InputMethodManager get_imm()
  {
    return (InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
  }

  private void refreshSubtypeImm()
  {
    _config.refresh_device_locale(getResources(), DeviceLocales.load(this));
  }

  private void refresh_current_dictionary()
  {
    _config.should_show_dictionary_switch =
      (_config.device_locales.installed.size() > 0);
    String dict_name = _dictionaries.get_selected(_config);
    if (dict_name == null)
      dict_name = (_config.device_locales.default_ != null) ?
        _config.device_locales.default_.dictionary : null;
    _dictionaries.set_current_dictionary(_config, dict_name);
  }

  /** Remember and apply the dictionary chosen by the user for the current
      context. */
  private void select_dictionary(String dict_name)
  {
    _dictionaries.set_selected(_config, dict_name);
    refresh_current_dictionary();
    refresh_candidates_view();
  }

  private void refresh_candidates_view()
  {
    boolean should_show =
      _config.suggestions
      && _config.editor_config.should_show_candidates_view
      && !_config.split_layout;
    if (should_show)
    {
      _candidates_view.refresh_config(_config);
      _keyeventhandler.dictionary_changed();
    }
    // Only one of the two is ever visible: the strip takes the slot when it
    // has words, the toolbar keeps it otherwise.
    update_top_slot(_strip_has_words);
  }

  /** Might re-create the keyboard view. [set_layout()] and [setInputView()]
      must be called soon after. */
  private void refresh_config()
  {
    int prev_theme = _config.theme;
    _config.refresh(getResources(), _foldStateTracker.isUnfolded(), _dictionaries);
    refresh_current_dictionary();
    // Refreshing the theme config requires re-creating the views
    if (prev_theme != _config.theme)
    {
      create_keyboard_view();
      _emojiPane = null;
      _clipboard_pane = null;
      setInputView(_keyboard_container_view);
    }
    // Set keyboard background opacity. It is fully transparent while a video
    // is playing behind the keys.
    if (_video_background != null)
      _video_background.refresh();
    boolean video = _video_background != null && _video_background.is_active();
    Drawable bg = _keyboard_content_view.getBackground().mutate();
    bg.setAlpha(video ? 0 : _config.keyboardOpacity);
    _keyboard_content_view.setBackground(bg);
    _keyboard_layout_view.reload_sound();
    _keyboard_layout_view.set_video_background(video,
        _video_background != null ? _video_background.key_alpha() : 0.25f);
    _keyboard_layout_view.reset();
    refresh_candidates_view();
  }

  /** Show the keyboard when the window below the current one gets the focus
      back. Showing it right now would have no effect as the system hides the
      keyboard when the focus changes. If the keyboard is not running, the
      system starts it at that moment. */
  static void show_on_next_input()
  {
    // Some windows never start input, like the lock screen. Do not show the
    // keyboard later in an unrelated window.
    _show_on_next_input_until = SystemClock.uptimeMillis() + 3000;
  }

  /** Show the keyboard even if no text box is focused. */
  void show_self()
  {
    // No app has been connected to the keyboard yet.
    if (getCurrentInputEditorInfo() == null)
      return;
    if (VERSION.SDK_INT < 28)
      get_imm().showSoftInputFromInputMethod(getConnectionToken(), 0);
    else
      requestShowSelf(0);
  }

  @Override
  public void onStartInput(EditorInfo info, boolean restarting)
  {
    super.onStartInput(info, restarting);
    if (SystemClock.uptimeMillis() < _show_on_next_input_until)
    {
      _show_on_next_input_until = 0;
      show_self();
    }
  }

  @Override
  public void onStartInputView(EditorInfo info, boolean restarting)
  {
    // Start on the toolbar, with the word strip hidden.
    _strip_has_words = false;
    if (_toolbar != null)
      _toolbar.setVisibility(View.VISIBLE);
    if (_candidates_view != null)
      _candidates_view.setVisibility(View.GONE);
    update_lang_labels();
    apply_one_handed();
    View tashkeel_row = _keyboard_container_view.findViewById(R.id.tashkeel_row);
    if (tashkeel_row != null)
      tashkeel_row.setVisibility(View.GONE);
    _config.editor_config.refresh(info, getResources());
    refresh_config();
    _config.refresh_special_layout(getResources());
    set_layout(_config.current_layout());
    _keyeventhandler.started();
    // The field may already hold text with the cursor inside a word: offer
    // suggestions for it right away, like a keyboard that was typing. This
    // runs after the layout and the handler are ready, otherwise the toolbar
    // takes the slot back.
    refresh_word_suggestions();
    setInputView(_keyboard_container_view);
    Logs.debug_startup_input_view(info, _config);
  }

  @Override
  public void setExtractViewShown(boolean shown){
      super.setExtractViewShown(false);
  }

  @Override
  public void setInputView(View v)
  {
    ViewParent parent = v.getParent();
    if (parent != null && parent instanceof ViewGroup)
      ((ViewGroup)parent).removeView(v);
    super.setInputView(v);
    updateSoftInputWindowLayoutParams();
    v.requestApplyInsets();
    if (_video_background != null)
    {
      // Only the keyboard itself has a video background, not the emoji and
      // clipboard panes.
      if (v == _keyboard_container_view)
        _video_background.resume();
      else
        _video_background.pause();
    }
  }

  @Override
  public void updateFullscreenMode() {
    super.updateFullscreenMode();
    updateSoftInputWindowLayoutParams();
  }

  private void updateSoftInputWindowLayoutParams() {
    final Window window = getWindow().getWindow();
    // On API >= 35, Keyboard2View behaves as edge-to-edge
    // APIs 30 to 34 have visual artifact when edge-to-edge is enabled
    if (VERSION.SDK_INT >= 35)
    {
      WindowManager.LayoutParams wattrs = window.getAttributes();
      wattrs.layoutInDisplayCutoutMode =
        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
      // Allow to draw behind system bars
      wattrs.setFitInsetsTypes(0);
      window.setDecorFitsSystemWindows(false);
    }
    updateLayoutHeightOf(window, ViewGroup.LayoutParams.MATCH_PARENT);
    final View inputArea = window.findViewById(android.R.id.inputArea);

    updateLayoutHeightOf(
            (View) inputArea.getParent(),
            isFullscreenMode()
                    ? ViewGroup.LayoutParams.MATCH_PARENT
                    : ViewGroup.LayoutParams.WRAP_CONTENT);
    updateLayoutGravityOf((View) inputArea.getParent(), Gravity.BOTTOM);

  }

  private static void updateLayoutHeightOf(final Window window, final int layoutHeight) {
    final WindowManager.LayoutParams params = window.getAttributes();
    if (params != null && params.height != layoutHeight) {
      params.height = layoutHeight;
      window.setAttributes(params);
    }
  }

  private static void updateLayoutHeightOf(final View view, final int layoutHeight) {
    final ViewGroup.LayoutParams params = view.getLayoutParams();
    if (params != null && params.height != layoutHeight) {
      params.height = layoutHeight;
      view.setLayoutParams(params);
    }
  }

  private static void updateLayoutGravityOf(final View view, final int layoutGravity) {
    final ViewGroup.LayoutParams lp = view.getLayoutParams();
    if (lp instanceof LinearLayout.LayoutParams) {
      final LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) lp;
      if (params.gravity != layoutGravity) {
        params.gravity = layoutGravity;
        view.setLayoutParams(params);
      }
    } else if (lp instanceof FrameLayout.LayoutParams) {
      final FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) lp;
      if (params.gravity != layoutGravity) {
        params.gravity = layoutGravity;
        view.setLayoutParams(params);
      }
    }
  }

  @Override
  public void onCurrentInputMethodSubtypeChanged(InputMethodSubtype subtype)
  {
    refreshSubtypeImm();
    refresh_current_dictionary();
    refresh_candidates_view();
    set_layout(_config.current_layout());
  }

  @Override
  public void onUpdateSelection(int oldSelStart, int oldSelEnd, int newSelStart, int newSelEnd, int candidatesStart, int candidatesEnd)
  {
    super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd);
    _keyeventhandler.selection_updated(oldSelStart, newSelStart, newSelEnd);
    if ((oldSelStart == oldSelEnd) != (newSelStart == newSelEnd))
      _keyboard_layout_view.set_selection_state(newSelStart != newSelEnd);
  }

  @Override
  public void onFinishInputView(boolean finishingInput)
  {
    super.onFinishInputView(finishingInput);
    _keyboard_layout_view.reset();
    if (_video_background != null)
      _video_background.pause();
  }

  @Override
  public void onWindowHidden()
  {
    super.onWindowHidden();
    if (_video_background != null)
      _video_background.pause();
  }

  @Override
  public void onSharedPreferenceChanged(SharedPreferences _prefs, String _key)
  {
    refresh_config();
    set_layout(_config.current_layout());
  }

  @Override
  public boolean onEvaluateFullscreenMode()
  {
    /* Entirely disable fullscreen mode. */
    return false;
  }

  @Override
  public boolean onEvaluateInputViewShown()
  {
    // Since Android 16, this method returns [false] for unknown reasons.
    if (super.onEvaluateInputViewShown())
      return true;
    if (getResources().getConfiguration().hardKeyboardHidden
        == Configuration.HARDKEYBOARDHIDDEN_NO
        && _config.physical_keyboard_behavior.equals(
          ConfigPrefs.Physical_keyboard_behavior.Hide))
    {
      Logs.debug("Physical keyboard is present");
      return false;
    }
    return true;
  }

  /** Show the "decorate the text" panel, filled with the word being typed. */
  /** The keyboard window must be up for a pane to be visible at all. */
  private void ensure_visible()
  {
    requestShowSelf(0);
  }

  /** Give a panel the keyboard theme colours so it stays readable. */
  private View style_pane(View view)
  {
    view.setBackgroundColor(PanelColors.BACKGROUND);
    return view;
  }

  void show_decor_pane()
  {
    ensure_visible();
    Log.i("UKVideo", "decor pane: opening");
    if (_decor_pane == null)
      _decor_pane = new DecorPane(new ContextThemeWrapper(this, _config.theme),
          _decor_callback);
    _decor_pane.refresh();
    setInputView(style_pane(_decor_pane.view()));
  }

  private final DecorPane.Callback _decor_callback = new DecorPane.Callback()
  {
    public String decor_source_text()
    {
      InputConnection conn = getCurrentInputConnection();
      if (conn == null)
        return "";
      CharSequence before = conn.getTextBeforeCursor(64, 0);
      if (before == null)
        return "";
      String text = before.toString();
      // Keep the last word only, spaces and line breaks end it.
      int start = text.length();
      while (start > 0)
      {
        char c = text.charAt(start - 1);
        if (c == ' ' || c == '\n' || c == '\t')
          break;
        start--;
      }
      return text.substring(start);
    }

    public void decor_apply(String source, String decorated)
    {
      InputConnection conn = getCurrentInputConnection();
      if (conn == null || decorated == null || decorated.isEmpty())
        return;
      if (source != null && !source.isEmpty())
        conn.deleteSurroundingText(source.length(), 0);
      conn.commitText(decorated, 1);
    }

    public void close_decor_pane()
    {
      setInputView(_keyboard_container_view);
      _keyboard_layout_view.reset();
    }
  };

  public void launch_dictionaries_activity()
  {
    start_activity(DictionariesActivity.class);
  }

  /** Called from [onClick] attributes. */
  public void launch_dictionaries_activity(View v)
  {
    launch_dictionaries_activity();
  }

  void start_activity(Class cls)
  {
    Intent intent = new Intent(this, cls);
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    startActivity(intent);
  }

  /** Not static */
  public class Receiver implements KeyEventHandler.IReceiver,
         KeyValue.Stateful.Symbol_provider, DictionarySwitcher.Callback
  {
    public void handle_event_key(KeyValue.Event ev)
    {
      switch (ev)
      {
        case CONFIG:
          start_activity(SettingsActivity.class);
          break;

        case SWITCH_TEXT:
          _config.set_special_layout(null);
          set_layout(_config.current_layout());
          break;

        case SWITCH_NUMERIC:
          setSpecialLayout(_config.load_numeric_layout(getResources()));
          break;

        case SWITCH_DECOR:
          show_decor_pane();
          break;

        case SWITCH_TASHKEEL:
          toggle_tashkeel_row();
          break;

        case SWITCH_EMOJI:
          if (_emojiPane == null)
            _emojiPane = (ViewGroup)inflate_view(R.layout.emoji_pane);
          setInputView(_emojiPane);
          break;

        case SWITCH_CLIPBOARD:
          if (_clipboard_pane == null)
            _clipboard_pane = (ViewGroup)inflate_view(R.layout.clipboard_pane);
          setInputView(_clipboard_pane);
          break;

        case SWITCH_BACK_EMOJI:
        case SWITCH_BACK_CLIPBOARD:
          setInputView(_keyboard_container_view);
          break;

        case CHANGE_METHOD_PICKER:
          get_imm().showInputMethodPicker();
          break;

        case CHANGE_METHOD_PREV:
          if (VERSION.SDK_INT < 28)
            get_imm().switchToLastInputMethod(getConnectionToken());
          else
            switchToPreviousInputMethod();
          break;

        case CHANGE_METHOD_NEXT:
          if (VERSION.SDK_INT < 28)
            get_imm().switchToNextInputMethod(getConnectionToken(), false);
          else
            switchToNextInputMethod(false);
          break;

        case ACTION:
          InputConnection conn = getCurrentInputConnection();
          if (conn != null)
            conn.performEditorAction(_config.editor_config.actionId);
          break;

        case SWITCH_FORWARD:
          incrTextLayout(1);
          break;

        case SWITCH_BACKWARD:
          incrTextLayout(-1);
          break;

        case SWITCH_GREEKMATH:
          setSpecialLayout(_config.load_numpad(getResources(), R.xml.greekmath));
          break;

        case CAPS_LOCK:
          set_shift_state(true, true);
          break;

        case SWITCH_VOICE_TYPING:
          if (!VoiceImeSwitcher.switch_to_voice_ime(Keyboard2.this, get_imm(),
                Config.globalPrefs()))
            _config.shouldOfferVoiceTyping = false;
          break;

        case SWITCH_VOICE_TYPING_CHOOSER:
          VoiceImeSwitcher.choose_voice_ime(Keyboard2.this, get_imm(),
              Config.globalPrefs());
          break;

        case HIDE_SELF:
          Keyboard2.this.requestHideSelf(0);
          break;

        case CHANGE_DICTIONARY:
          new DictionarySwitcher(Keyboard2.this, _dictionaries, this).choose();
          break;
      }
    }

    public void set_shift_state(boolean state, boolean lock)
    {
      _keyboard_layout_view.set_shift_state(state, lock);
    }

    public void set_compose_pending(boolean pending)
    {
      _keyboard_layout_view.set_compose_pending(pending);
    }

    public void selection_state_changed(boolean selection_is_ongoing)
    {
      _keyboard_layout_view.set_selection_state(selection_is_ongoing);
    }

    public InputConnection getCurrentInputConnection()
    {
      return Keyboard2.this.getCurrentInputConnection();
    }

    public Handler getHandler()
    {
      return _handler;
    }

    public void set_suggestions(Suggestions suggestions)
    {
      Log.i("UKVideo", "suggestions count=" + suggestions.count
          + (suggestions.count > 0 ? " first=" + suggestions.suggestions[0] : ""));
      _candidates_view.set_candidates(suggestions);
      _strip_has_words = suggestions.count > 0;
      // The toolbar and the word strip share one slot: the toolbar shows while
      // the field is empty, the strip takes its place as soon as a word is
      // being typed, so the keyboard never jumps.
      update_top_slot(_strip_has_words);
    }

    public String provide_stateful_key_symbol(KeyValue.Stateful q)
    {
      switch (q)
      {
        case Complete_first: return _suggestions.suggestions[0];
        case Complete_second: return _suggestions.suggestions[1];
        case Complete_third: return _suggestions.suggestions[2];
        case Complete_emoji: return _suggestions.emoji_suggestion;
      }
      return "";
    }

    public void on_change_dictionary(String dict_name)
    {
      select_dictionary(dict_name);
    }

    public void launch_dictionaries_activity()
    {
      Keyboard2.this.launch_dictionaries_activity();
    }
  }

  private IBinder getConnectionToken()
  {
    return getWindow().getWindow().getAttributes().token;
  }

  private View inflate_view(int layout)
  {
    return View.inflate(new ContextThemeWrapper(this, _config.theme), layout, null);
  }
}
