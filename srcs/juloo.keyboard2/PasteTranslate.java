package juloo.keyboard2;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.drawable.GradientDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputConnection;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The "translate what you just copied" chip.
 *
 * When the user copies text, a small chip appears above the suggestions. It
 * says what it will do with that text: translate it into Arabic, translate it
 * into English, or turn Franco into Arabic. Tapping it writes the result where
 * the cursor is, so the user never leaves the app they are typing in.
 *
 * The chip only reads the clipboard while the keyboard is on screen, keeps the
 * copied text in memory until it is used or dismissed, and is turned off with
 * privacy mode. The translation itself goes through the same free endpoint as
 * the translation panel; Franco is converted offline.
 *
 * The keyboard has no hook for a widget of its own, so the chip installs
 * itself in the keyboard view: [VideoBackground#refresh] calls [install] on
 * every refresh, which is cheap and does nothing when it is already in place.
 */
public final class PasteTranslate
{
  static final String TAG = "UKVideo";

  /** Longest text the chip offers to translate. */
  static final int MAX_CHARS = 400;
  /** How long a message stays on the chip. */
  static final int MESSAGE_MS = 4000;
  /** Length of the copied text shown on the chip. */
  static final int PREVIEW_CHARS = 26;

  private static PasteTranslate _instance = null;

  /** The keyboard context: it carries the theme and leads to the input
      connection. */
  private final Context _context;
  private final Handler _handler = new Handler(Looper.getMainLooper());
  private final ClipboardManager _clipboard;
  private final ClipboardManager.OnPrimaryClipChangedListener _listener;

  private LinearLayout _bar;
  private TextView _chip;
  private ViewGroup _host;
  /** The copied text waiting to be translated, [null] when there is none. */
  private String _text = null;
  /** Last text the chip was offered for, to not offer it twice. */
  private String _last_seen = null;
  private boolean _busy = false;
  private Runnable _reset = null;

  /** Put the chip in the keyboard of [any_view]. Safe to call again. */
  public static void install(View any_view)
  {
    if (any_view == null)
      return;
    Context context = any_view.getContext();
    if (PrivacyMode.is_on(context))
    {
      release();
      return;
    }
    if (_instance == null)
      _instance = new PasteTranslate(context);
    _instance.attach(any_view);
  }

  /** Take the chip out and stop reading the clipboard. */
  public static void release()
  {
    if (_instance == null)
      return;
    _instance.detach();
    _instance = null;
  }

  private PasteTranslate(Context context)
  {
    _context = context;
    _clipboard = (ClipboardManager)context
      .getSystemService(Context.CLIPBOARD_SERVICE);
    _listener = new ClipboardManager.OnPrimaryClipChangedListener()
    {
      public void onPrimaryClipChanged() { on_clip_changed(); }
    };
    if (_clipboard != null)
      _clipboard.addPrimaryClipChangedListener(_listener);
  }

  /* Installation */

  private void attach(View any_view)
  {
    ViewGroup host = find_host(any_view);
    if (host == null)
      return;
    if (_bar == null)
      build();
    if (_host == host && _bar.getParent() == host)
      return;
    if (_bar.getParent() instanceof ViewGroup)
      ((ViewGroup)_bar.getParent()).removeView(_bar);
    _host = host;
    // Index 0 of the keyboard content is above the suggestions.
    host.addView(_bar, 0);
  }

  private void detach()
  {
    if (_clipboard != null)
    {
      try
      {
        _clipboard.removePrimaryClipChangedListener(_listener);
      }
      catch (Exception e) { /* The clipboard is gone with the process. */ }
    }
    if (_bar != null && _bar.getParent() instanceof ViewGroup)
      ((ViewGroup)_bar.getParent()).removeView(_bar);
    _handler.removeCallbacksAndMessages(null);
    _bar = null;
    _chip = null;
    _host = null;
  }

  private ViewGroup find_host(View view)
  {
    View root = view;
    while (root.getParent() instanceof View)
      root = (View)root.getParent();
    View host = root.findViewById(R.id.keyboard_content);
    return (host instanceof ViewGroup) ? (ViewGroup)host : null;
  }

  private void build()
  {
    _bar = new LinearLayout(_context);
    _bar.setOrientation(LinearLayout.HORIZONTAL);
    _bar.setGravity(Gravity.CENTER_VERTICAL);
    _bar.setPadding(dp(6), dp(3), dp(6), dp(3));
    _bar.setVisibility(View.GONE);
    _chip = new TextView(_context);
    _chip.setTextSize(13);
    _chip.setPadding(dp(10), dp(5), dp(10), dp(5));
    _chip.setTextColor(color(R.color.tool_text));
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(color(R.color.tool_cell));
    bg.setCornerRadius(dp(14));
    _chip.setBackground(bg);
    _chip.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { translate(); }
    });
    _bar.addView(_chip);
    TextView close = new TextView(_context);
    close.setText(R.string.bg_tp_close);
    close.setTextSize(15);
    close.setPadding(dp(10), dp(4), dp(10), dp(4));
    close.setTextColor(color(R.color.tool_text_dim));
    close.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { hide(); }
    });
    _bar.addView(close);
  }

  /* Clipboard */

  private void on_clip_changed()
  {
    if (PrivacyMode.is_on(_context))
    {
      hide();
      return;
    }
    String text = clipboard_text();
    if (text == null)
    {
      hide();
      return;
    }
    text = text.trim();
    if (text.isEmpty() || text.length() > MAX_CHARS || text.equals(_last_seen))
    {
      hide();
      return;
    }
    _last_seen = text;
    _text = text;
    show_offer();
  }

  private String clipboard_text()
  {
    try
    {
      if (_clipboard == null || !_clipboard.hasPrimaryClip())
        return null;
      ClipData clip = _clipboard.getPrimaryClip();
      if (clip == null || clip.getItemCount() == 0)
        return null;
      CharSequence text = clip.getItemAt(0).getText();
      return text == null ? null : text.toString();
    }
    catch (Exception e)
    {
      // The clipboard can't be read while the keyboard is disconnected.
      return null;
    }
  }

  /* The chip */

  private void show_offer()
  {
    if (_chip == null || _text == null)
      return;
    boolean arabic = has_arabic(_text);
    int label;
    if (!arabic && looks_franco(_text))
      label = R.string.bg_tp_franco;
    else if (arabic)
      label = R.string.bg_tp_to_english;
    else
      label = R.string.bg_tp_to_arabic;
    _chip.setText(_context.getString(label) + "  " + preview(_text));
    _bar.setVisibility(View.VISIBLE);
  }

  private void hide()
  {
    _text = null;
    if (_bar != null)
      _bar.setVisibility(View.GONE);
  }

  private void message(int text)
  {
    if (_chip == null)
      return;
    _chip.setText(text);
    _bar.setVisibility(View.VISIBLE);
    if (_reset != null)
      _handler.removeCallbacks(_reset);
    _reset = new Runnable()
    {
      public void run()
      {
        _reset = null;
        if (_text != null)
          show_offer();
        else
          hide();
      }
    };
    _handler.postDelayed(_reset, MESSAGE_MS);
  }

  /* Translating */

  private void translate()
  {
    if (_text == null || _busy)
      return;
    final String text = _text;
    final boolean arabic = has_arabic(text);
    if (!arabic && looks_franco(text))
    {
      // Franco is Arabic written with Latin letters: offline and instant.
      insert(Franco.to_arabic(text));
      return;
    }
    final String target = arabic ? "en" : "ar";
    _busy = true;
    _chip.setText(R.string.bg_tp_busy);
    new Thread(new Runnable()
    {
      public void run()
      {
        final String result = online(text, target);
        _handler.post(new Runnable()
        {
          public void run() { translated(result); }
        });
      }
    }).start();
  }

  private void translated(String result)
  {
    _busy = false;
    // The chip was closed while the translation was on its way.
    if (_text == null)
      return;
    if (result == null)
      message(R.string.bg_tp_failed);
    else
      insert(result);
  }

  /** Same free endpoint as the translation panel, no key. Returns [null] when
      the translation could not be fetched. */
  static String online(String text, String target)
  {
    String result = TranslationPane.online(text, "auto", target);
    // [TranslationPane] answers with a message starting with "تعذر" when it
    // can't reach the endpoint.
    if (result == null || result.startsWith("تعذر"))
      return null;
    result = result.trim();
    return result.isEmpty() ? null : result;
  }

  private void insert(String text)
  {
    if (text == null || text.isEmpty())
    {
      message(R.string.bg_tp_failed);
      return;
    }
    InputConnection conn = input_connection();
    if (conn == null)
    {
      message(R.string.bg_tp_no_field);
      return;
    }
    conn.commitText(text, 1);
    Log.i(TAG, "paste translate: inserted " + text.length() + " characters");
    _last_seen = text;
    hide();
  }

  /** The input connection of the keyboard this chip lives in. */
  private InputConnection input_connection()
  {
    Context c = _context;
    while (c instanceof ContextWrapper)
    {
      if (c instanceof InputMethodService)
        return ((InputMethodService)c).getCurrentInputConnection();
      c = ((ContextWrapper)c).getBaseContext();
    }
    return null;
  }

  /* Text helpers */

  /** Whether the text is written with Arabic letters. */
  static boolean has_arabic(String text)
  {
    for (int i = 0; i < text.length(); i++)
    {
      char c = text.charAt(i);
      if (c >= 0x0600 && c <= 0x06FF)
        return true;
    }
    return false;
  }

  /** Whether the text looks like Arabic written with Latin letters: the digits
      that stand for Arabic letters are the reliable sign. */
  static boolean looks_franco(String text)
  {
    String lower = text.toLowerCase();
    for (int i = 0; i < lower.length(); i++)
    {
      char c = lower.charAt(i);
      if (c == '2' || c == '3' || c == '5' || c == '6' || c == '7'
          || c == '8' || c == '9')
        return true;
    }
    return false;
  }

  static String preview(String text)
  {
    String one_line = text.replace('\n', ' ').replace('\t', ' ').trim();
    if (one_line.length() <= PREVIEW_CHARS)
      return one_line;
    return one_line.substring(0, PREVIEW_CHARS) + "…";
  }

  private int color(int id)
  {
    return _context.getResources().getColor(id);
  }

  private int dp(int v)
  {
    return (int)(v * _context.getResources().getDisplayMetrics().density);
  }
}
