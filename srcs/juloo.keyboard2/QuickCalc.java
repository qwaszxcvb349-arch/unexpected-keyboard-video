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
import java.util.Locale;

/**
 * A small calculator inside the keyboard.
 *
 * The panel takes the operation written in the field (or the last one, after
 * a sentence), shows its result, and puts the result in place of the
 * operation when it is tapped.
 *
 * The parser handles + - * / % and brackets, decimals and negative numbers,
 * with the Arabic digits and the Arabic operation signs as well.
 */
public final class QuickCalc
{
  public interface Callback
  {
    /** The text of the field, the operation is taken from its end. */
    String editor_text();
    /** Replace [expression] with [result] in the field. */
    void apply_result(String expression, String result);
    /** Back to the keyboard. */
    void close_calc();
  }

  public static final String KEY_ENABLED = "quick_calc";

  private final Context _context;
  private final Callback _callback;
  private final SharedPreferences _prefs;
  private final ScrollView _scroll;
  private final LinearLayout _root;
  private final TextView _expression_view;
  private final TextView _result_view;
  private final TextView _insert_view;
  private String _expression = "";
  private String _result = null;

  public QuickCalc(Context context, Callback callback)
  {
    _context = context;
    _callback = callback;
    _prefs = DirectBootAwarePreferences.get_shared_preferences(context);
    _root = new LinearLayout(context);
    _root.setOrientation(LinearLayout.VERTICAL);
    _scroll = new ScrollView(context);
    _scroll.addView(_root);
    _expression_view = new TextView(context);
    _result_view = new TextView(context);
    _insert_view = new TextView(context);
    build();
  }

  public View view()
  {
    return _scroll;
  }

  /* ---- The calculator ------------------------------------------------ */

  /** The operation at the end of [text], or an empty string. */
  public static String expression_in(String text)
  {
    if (text == null)
      return "";
    int start = text.length();
    while (start > 0 && is_math_char(text.charAt(start - 1)))
      start--;
    return text.substring(start).trim();
  }

  private static boolean is_math_char(char c)
  {
    if (c >= '0' && c <= '9')
      return true;
    if (c >= '٠' && c <= '٩')
      return true;
    switch (c)
    {
      case '+': case '-': case '*': case '/': case '%':
      case '(': case ')': case '.': case ',':
      case '×': case '÷': case '−': case '–': case '٪': case '٫':
      case ' ': case '=':
        return true;
      default:
        return false;
    }
  }

  /** The result of [expression] as text, or null when it does not parse. */
  public static String evaluate(String expression)
  {
    if (expression == null)
      return null;
    String text = normalize(expression);
    while (text.startsWith("="))
      text = text.substring(1);
    while (text.endsWith("="))
      text = text.substring(0, text.length() - 1);
    if (text.isEmpty())
      return null;
    Parser parser = new Parser(text);
    double value;
    try
    {
      value = parser.expression();
      parser.skip_spaces();
      if (!parser.done())
        return null;
    }
    catch (RuntimeException e)
    {
      return null;
    }
    return format(value);
  }

  static String normalize(String expression)
  {
    StringBuilder out = new StringBuilder(expression.length());
    for (int i = 0; i < expression.length(); i++)
    {
      char c = expression.charAt(i);
      if (c >= '٠' && c <= '٩')
        c = (char)('0' + (c - '٠'));
      switch (c)
      {
        case '×': case 'x': case 'X': c = '*'; break;
        case '÷': case '\\': c = '/'; break;
        case '−': case '–': case '—': c = '-'; break;
        case '٪': c = '%'; break;
        case '٫': case '،': c = '.'; break;
        case '٬': continue;
        default: break;
      }
      if (c == ' ' || c == '\t' || c == '\n')
        continue;
      out.append(c);
    }
    return out.toString();
  }

  static String format(double value)
  {
    if (Double.isNaN(value) || Double.isInfinite(value))
      return null;
    if (Math.abs(value) < 1e15 && Math.abs(value - Math.rint(value)) < 1e-9)
      return String.valueOf((long)Math.rint(value));
    String text = String.format(Locale.US, "%.6f", value);
    while (text.endsWith("0"))
      text = text.substring(0, text.length() - 1);
    if (text.endsWith("."))
      text = text.substring(0, text.length() - 1);
    return text;
  }

  /** Recursive descent over + - * / % and brackets. */
  private static final class Parser
  {
    private final String _text;
    private int _at;

    Parser(String text)
    {
      _text = text;
      _at = 0;
    }

    boolean done()
    {
      return _at >= _text.length();
    }

    void skip_spaces()
    {
      while (_at < _text.length() && _text.charAt(_at) == ' ')
        _at++;
    }

    double expression()
    {
      double value = term();
      while (true)
      {
        skip_spaces();
        if (done())
          return value;
        char c = _text.charAt(_at);
        if (c == '+')
        {
          _at++;
          value += term();
        }
        else if (c == '-')
        {
          _at++;
          value -= term();
        }
        else
        {
          return value;
        }
      }
    }

    double term()
    {
      double value = unary();
      while (true)
      {
        skip_spaces();
        if (done())
          return value;
        char c = _text.charAt(_at);
        if (c == '*')
        {
          _at++;
          value *= unary();
        }
        else if (c == '/')
        {
          _at++;
          double divisor = unary();
          if (divisor == 0)
            throw new IllegalArgumentException("division by zero");
          value /= divisor;
        }
        else if (c == '%')
        {
          _at++;
          double divisor = unary();
          if (divisor == 0)
            throw new IllegalArgumentException("division by zero");
          value %= divisor;
        }
        else
        {
          return value;
        }
      }
    }

    double unary()
    {
      skip_spaces();
      if (done())
        throw new IllegalArgumentException("missing number");
      char c = _text.charAt(_at);
      if (c == '-')
      {
        _at++;
        return -unary();
      }
      if (c == '+')
      {
        _at++;
        return unary();
      }
      return primary();
    }

    double primary()
    {
      skip_spaces();
      if (done())
        throw new IllegalArgumentException("missing number");
      char c = _text.charAt(_at);
      if (c == '(')
      {
        _at++;
        double value = expression();
        skip_spaces();
        if (done() || _text.charAt(_at) != ')')
          throw new IllegalArgumentException("missing bracket");
        _at++;
        return value;
      }
      int start = _at;
      while (_at < _text.length())
      {
        char d = _text.charAt(_at);
        if ((d >= '0' && d <= '9') || d == '.')
          _at++;
        else
          break;
      }
      if (_at == start)
        throw new IllegalArgumentException("missing number");
      return Double.parseDouble(_text.substring(start, _at));
    }
  }

  /* ---- The panel ----------------------------------------------------- */

  private void build()
  {
    _root.removeAllViews();
    _root.addView(header());
    if (!_prefs.getBoolean(KEY_ENABLED, true))
    {
      _root.addView(label(R.string.in_feature_off, 14));
      return;
    }
    _root.addView(label(R.string.in_calc_expression, 13));
    _expression_view.setTextSize(20);
    _expression_view.setPadding(dp(16), dp(2), dp(16), dp(10));
    _expression_view.setTextColor(PanelColors.label(_context));
    _root.addView(_expression_view);
    _root.addView(label(R.string.in_calc_result, 13));
    _result_view.setTextSize(26);
    _result_view.setPadding(dp(16), dp(2), dp(16), dp(10));
    _result_view.setTextColor(PanelColors.label(_context));
    _root.addView(_result_view);
    _root.addView(button(R.string.in_calc_insert, new View.OnClickListener()
    {
      public void onClick(View v) { insert(); }
    }));
    _root.addView(button(R.string.in_calc_reload, new View.OnClickListener()
    {
      public void onClick(View v) { read_expression(); }
    }));
    _root.addView(label(R.string.in_calc_hint, 12));
    read_expression();
  }

  /** Take the operation from the field and work it out. */
  public void read_expression()
  {
    String text = _callback.editor_text();
    _expression = expression_in(text);
    if (_expression.isEmpty())
    {
      _expression_view.setText(R.string.in_calc_empty);
      _expression_view.setTextColor(PanelColors.dim(_context));
      _result = null;
      _result_view.setText(R.string.in_calc_none);
      return;
    }
    _expression_view.setText(_expression);
    _expression_view.setTextColor(PanelColors.label(_context));
    _result = evaluate(_expression);
    _result_view.setText(_result == null ? _context.getString(R.string.in_calc_error) : _result);
    _result_view.setTextColor(_result == null
        ? PanelColors.dim(_context) : PanelColors.label(_context));
  }

  private void insert()
  {
    if (_result == null || _expression.isEmpty())
      return;
    _callback.apply_result(_expression, _result);
  }

  private View header()
  {
    LinearLayout header = new LinearLayout(_context);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.setPadding(dp(10), dp(6), dp(10), dp(6));
    TextView title = new TextView(_context);
    title.setText(R.string.in_calc_title);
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
      public void onClick(View v) { _callback.close_calc(); }
    });
    header.addView(back);
    return header;
  }

  private View label(int text, int size)
  {
    TextView view = new TextView(_context);
    view.setText(text);
    view.setTextSize(size);
    view.setPadding(dp(16), dp(8), dp(16), dp(2));
    view.setTextColor(PanelColors.dim(_context));
    return view;
  }

  private View button(int label, View.OnClickListener listener)
  {
    TextView button = new TextView(_context);
    button.setText(label);
    button.setTextSize(15);
    button.setGravity(Gravity.CENTER);
    button.setPadding(dp(16), dp(10), dp(16), dp(10));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    lp.setMargins(dp(12), dp(4), dp(12), dp(4));
    button.setLayoutParams(lp);
    GradientDrawable bg = new GradientDrawable();
    bg.setCornerRadius(dp(18));
    bg.setColor(PanelColors.card(_context));
    button.setBackground(bg);
    button.setTextColor(PanelColors.label(_context));
    button.setOnClickListener(listener);
    return button;
  }

  private int dp(int value)
  {
    return (int)(value * _context.getResources().getDisplayMetrics().density);
  }
}
