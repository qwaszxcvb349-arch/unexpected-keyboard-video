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
import java.util.Calendar;

/**
 * Today's date, ready to type, in five shapes.
 *
 * The digits follow the Arabic digits setting: ٠١‏/٠١/٢٠٢٧ when it is on,
 * 01/01/2027 when it is off.
 */
public final class DateInsert
{
  public interface Callback
  {
    /** Type [text] into the app being typed in. */
    void insert_text(String text);
    /** Back to the keyboard. */
    void close_date();
  }

  public static final String KEY_ENABLED = "date_insert";

  /** The shapes of the date, in the order they are shown. */
  public static final String[] FORMATS = {
    "long", "dmy", "iso", "weekday", "month_year",
  };

  private static final int[] FORMAT_LABELS = {
    R.string.in_date_long, R.string.in_date_dmy, R.string.in_date_iso,
    R.string.in_date_weekday, R.string.in_date_month_year,
  };

  private static final String[] MONTHS_AR = {
    "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو",
    "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
  };

  private static final String[] WEEKDAYS_AR = {
    "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت",
  };

  private final Context _context;
  private final Callback _callback;
  private final SharedPreferences _prefs;
  private final ScrollView _scroll;
  private final LinearLayout _root;

  public DateInsert(Context context, Callback callback)
  {
    _context = context;
    _callback = callback;
    _prefs = DirectBootAwarePreferences.get_shared_preferences(context);
    _root = new LinearLayout(context);
    _root.setOrientation(LinearLayout.VERTICAL);
    _scroll = new ScrollView(context);
    _scroll.addView(_root);
    build();
  }

  public View view()
  {
    return _scroll;
  }

  /** Today's date in one of [FORMATS]. */
  public static String format(Context context, String id, Calendar cal,
      boolean arabic_digits)
  {
    int day = cal.get(Calendar.DAY_OF_MONTH);
    int month = cal.get(Calendar.MONTH);
    int year = cal.get(Calendar.YEAR);
    String month_name = MONTHS_AR[month];
    String weekday = WEEKDAYS_AR[cal.get(Calendar.DAY_OF_WEEK) - 1];
    String text;
    if ("dmy".equals(id))
      text = two(day) + "/" + two(month + 1) + "/" + year;
    else if ("iso".equals(id))
      text = year + "-" + two(month + 1) + "-" + two(day);
    else if ("weekday".equals(id))
      text = weekday + " " + day + " " + month_name + " " + year;
    else if ("month_year".equals(id))
      text = month_name + " " + year;
    else
      text = day + " " + month_name + " " + year;
    return Shortcuts.Typing.digits(text, arabic_digits);
  }

  private static String two(int value)
  {
    return value < 10 ? "0" + value : String.valueOf(value);
  }

  private void build()
  {
    _root.removeAllViews();
    _root.addView(header());
    if (!_prefs.getBoolean(KEY_ENABLED, true))
    {
      TextView off = new TextView(_context);
      off.setText(R.string.in_feature_off);
      off.setTextSize(14);
      off.setPadding(dp(16), dp(12), dp(16), dp(12));
      off.setTextColor(PanelColors.dim(_context));
      _root.addView(off);
      return;
    }
    TextView hint = new TextView(_context);
    hint.setText(R.string.in_date_hint);
    hint.setTextSize(12);
    hint.setPadding(dp(16), dp(2), dp(16), dp(8));
    hint.setTextColor(PanelColors.dim(_context));
    _root.addView(hint);
    Calendar cal = Calendar.getInstance();
    boolean arabic_digits = _prefs.getBoolean(
        Shortcuts.Typing.KEY_ARABIC_DIGITS, false);
    for (int i = 0; i < FORMATS.length; i++)
      _root.addView(row(FORMAT_LABELS[i], format(_context, FORMATS[i], cal,
              arabic_digits)));
  }

  private View row(int label, final String date)
  {
    LinearLayout row = new LinearLayout(_context);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(dp(12), dp(4), dp(12), dp(4));
    GradientDrawable bg = new GradientDrawable();
    bg.setCornerRadius(dp(18));
    bg.setColor(PanelColors.card(_context));
    row.setBackground(bg);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    lp.setMargins(dp(10), dp(4), dp(10), dp(4));
    row.setLayoutParams(lp);
    TextView name = new TextView(_context);
    name.setText(label);
    name.setTextSize(13);
    name.setTextColor(PanelColors.dim(_context));
    name.setLayoutParams(new LinearLayout.LayoutParams(0,
          ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    row.addView(name);
    TextView value = new TextView(_context);
    value.setText(date);
    value.setTextSize(16);
    value.setTextColor(PanelColors.label(_context));
    row.addView(value);
    row.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { _callback.insert_text(date); }
    });
    return row;
  }

  private View header()
  {
    LinearLayout header = new LinearLayout(_context);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.setPadding(dp(10), dp(6), dp(10), dp(6));
    TextView title = new TextView(_context);
    title.setText(R.string.in_date_title);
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
      public void onClick(View v) { _callback.close_date(); }
    });
    header.addView(back);
    return header;
  }

  private int dp(int value)
  {
    return (int)(value * _context.getResources().getDisplayMetrics().density);
  }
}
