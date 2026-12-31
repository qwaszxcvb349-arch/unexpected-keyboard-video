package juloo.keyboard2;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import org.json.JSONArray;

/**
 * The translation panel: reads the word before the cursor (or the clipboard),
 * translates it and writes the result back into the field being typed in.
 *
 * Franco to Arabic works offline. The other languages go through a free
 * Google endpoint that needs no key.
 */
public final class TranslationPane
{
  public interface Callback
  {
    String source_text();
    void apply_translation(String source, String translated);
    void close_translation();
  }

  private static final String[][] LANGS = new String[][]{
    {"auto", "تلقائي"}, {"ar", "العربية"}, {"en", "الإنجليزية"},
    {"fr", "الفرنسية"}, {"tr", "التركية"}, {"es", "الإسبانية"},
    {"de", "الألمانية"}, {"it", "الإيطالية"}, {"ru", "الروسية"},
    {"hi", "الهندية"}, {"ur", "الأردية"}, {"fa", "الفارسية"},
    {"id", "الإندونيسية"}, {"ko", "الكورية"}, {"zh-CN", "الصينية"},
    {"ja", "اليابانية"}, {"pt", "البرتغالية"},
  };

  private final Context _context;
  private final Callback _callback;
  private final SharedPreferences _prefs;
  private final LinearLayout _root;
  private final TextView _source_view;
  private final TextView _result_view;
  private final TextView _source_lang_view;
  private final TextView _target_lang_view;
  private TextView _franco_view;
  private final Handler _handler = new Handler(Looper.getMainLooper());

  private int _source_index = 0;
  private int _target_index = 1;
  private boolean _franco = false;
  private String _source_text = "";

  public TranslationPane(Context context, Callback callback)
  {
    _context = context;
    _callback = callback;
    _prefs = DirectBootAwarePreferences.get_shared_preferences(context);
    _root = new LinearLayout(context);
    _root.setOrientation(LinearLayout.VERTICAL);
    _source_lang_view = chip("", new View.OnClickListener()
    {
      public void onClick(View v) { cycle_source(); }
    });
    _target_lang_view = chip("", new View.OnClickListener()
    {
      public void onClick(View v) { cycle_target(); }
    });
    _source_view = text_view(15);
    _result_view = text_view(18);
    build();
    refresh_langs();
  }

  public View view() { return _root; }

  private void build()
  {
    _root.removeAllViews();
    LinearLayout header = new LinearLayout(_context);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.setPadding(dp(8), dp(6), dp(8), dp(6));
    header.addView(_source_lang_view);
    TextView swap = chip("⇄", new View.OnClickListener()
    {
      public void onClick(View v)
      {
        int t = _source_index;
        _source_index = _target_index;
        _target_index = t;
        refresh_langs();
      }
    });
    header.addView(swap);
    header.addView(_target_lang_view);
    TextView back = chip(_context.getString(R.string.decor_back),
        new View.OnClickListener()
        {
          public void onClick(View v) { _callback.close_translation(); }
        });
    header.addView(back);
    _root.addView(header);

    ScrollView scroll = new ScrollView(_context);
    LinearLayout body = new LinearLayout(_context);
    body.setOrientation(LinearLayout.VERTICAL);
    body.setPadding(dp(12), dp(4), dp(12), dp(8));
    body.addView(_source_view);
    body.addView(_result_view);
    TextView privacy = text_view(11);
    privacy.setText(R.string.tr_privacy);
    privacy.setAlpha(0.7f);
    body.addView(privacy);
    scroll.addView(body);
    _root.addView(scroll);

    LinearLayout actions = new LinearLayout(_context);
    actions.setOrientation(LinearLayout.HORIZONTAL);
    actions.setPadding(dp(8), dp(4), dp(8), dp(8));
    actions.addView(button(_context.getString(R.string.tr_translate),
          new View.OnClickListener()
          {
            public void onClick(View v) { translate(); }
          }));
    actions.addView(button(_context.getString(R.string.tr_insert),
          new View.OnClickListener()
          {
            public void onClick(View v)
            {
              String result = _result_view.getText().toString();
              if (result.isEmpty())
                return;
              _callback.apply_translation(_source_text, result);
              _callback.close_translation();
            }
          }));
    _franco_view = button(_context.getString(R.string.tr_franco),
        new View.OnClickListener()
        {
          public void onClick(View v)
          {
            _franco = !_franco;
            refresh_langs();
            translate();
          }
        });
    actions.addView(_franco_view);
    _root.addView(actions);
  }

  private void refresh_langs()
  {
    _source_lang_view.setText(LANGS[_source_index][1]);
    _target_lang_view.setText(LANGS[_target_index][1]);
    _franco_view.setText(_franco ? "فرانكو ✓" : "فرانكو");
  }

  private void cycle_source()
  {
    _source_index = (_source_index + 1) % LANGS.length;
    refresh_langs();
  }

  private void cycle_target()
  {
    _target_index = (_target_index + 1) % LANGS.length;
    refresh_langs();
  }

  /** Read the text to translate, then translate it. */
  public void start()
  {
    _source_text = _callback.source_text();
    if (_source_text == null)
      _source_text = "";
    _source_view.setText(_source_text.isEmpty()
        ? _context.getString(R.string.tr_hint) : _source_text);
    _result_view.setText("");
    if (!_source_text.isEmpty())
      translate();
  }

  private void translate()
  {
    if (_source_text.isEmpty())
      _source_text = _callback.source_text();
    if (_source_text == null || _source_text.isEmpty())
      return;
    if (_franco)
    {
      _result_view.setText(Franco.to_arabic(_source_text));
      return;
    }
    if (!_prefs.getBoolean("translation_enabled", true))
    {
      _result_view.setText(R.string.tr_disabled);
      return;
    }
    final String source = _source_text;
    final String sl = LANGS[_source_index][0];
    final String tl = LANGS[_target_index][0];
    _result_view.setText("…");
    new Thread(new Runnable()
    {
      public void run()
      {
        final String result = online(source, sl, tl);
        _handler.post(new Runnable()
        {
          public void run()
          {
            _result_view.setText(result);
          }
        });
      }
    }).start();
  }

  /** Free Google endpoint, no key. Returns a message on failure. */
  private String online(String text, String source_lang, String target_lang)
  {
    HttpURLConnection c = null;
    try
    {
      String url = "https://translate.googleapis.com/translate_a/single?client=gtx"
        + "&sl=" + URLEncoder.encode(source_lang, "UTF-8")
        + "&tl=" + URLEncoder.encode(target_lang, "UTF-8")
        + "&dt=t&q=" + URLEncoder.encode(text, "UTF-8");
      c = (HttpURLConnection)new URL(url).openConnection();
      c.setConnectTimeout(8000);
      c.setReadTimeout(8000);
      c.setRequestProperty("User-Agent", "Mozilla/5.0");
      StringBuilder sb = new StringBuilder();
      try (BufferedReader r = new BufferedReader(
            new InputStreamReader(c.getInputStream(), "UTF-8")))
      {
        String line;
        while ((line = r.readLine()) != null)
          sb.append(line);
      }
      JSONArray arr = new JSONArray(sb.toString());
      JSONArray sentences = arr.getJSONArray(0);
      StringBuilder out = new StringBuilder();
      for (int i = 0; i < sentences.length(); i++)
      {
        JSONArray s = sentences.getJSONArray(i);
        if (!s.isNull(0))
          out.append(s.getString(0));
      }
      return out.toString();
    }
    catch (Exception e)
    {
      Log.i("UKVideo", "translation failed: " + e);
      return _context.getString(R.string.tr_failed);
    }
    finally
    {
      if (c != null)
        c.disconnect();
    }
  }

  private TextView chip(String label, View.OnClickListener click)
  {
    TextView v = new TextView(_context);
    v.setText(label);
    v.setTextSize(14);
    v.setPadding(dp(12), dp(8), dp(12), dp(8));
    v.setTextColor(_context.getResources().getColor(R.color.tool_text));
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(_context.getResources().getColor(R.color.tool_cell));
    bg.setCornerRadius(dp(16));
    v.setBackground(bg);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    lp.setMargins(dp(4), 0, dp(4), 0);
    v.setLayoutParams(lp);
    v.setOnClickListener(click);
    return v;
  }

  private TextView button(String label, View.OnClickListener click)
  {
    TextView v = chip(label, click);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    lp.setMargins(dp(4), 0, dp(4), 0);
    v.setLayoutParams(lp);
    v.setGravity(Gravity.CENTER);
    return v;
  }

  private TextView text_view(int size)
  {
    TextView v = new TextView(_context);
    v.setTextSize(size);
    v.setPadding(dp(4), dp(8), dp(4), dp(8));
    v.setTextColor(_context.getResources().getColor(R.color.tool_text));
    return v;
  }

  private int dp(int v)
  {
    return (int)(v * _context.getResources().getDisplayMetrics().density);
  }
}
