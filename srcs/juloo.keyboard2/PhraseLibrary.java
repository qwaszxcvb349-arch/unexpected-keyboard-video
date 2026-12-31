package juloo.keyboard2;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * The ready-made phrases: greetings, romantic lines and wisdom, in Arabic.
 *
 * The panel lists the phrases of one category at a time. Tapping a phrase
 * types it into the app being typed in, a long press copies it instead.
 *
 * The phrases are plain strings in this file, so nothing is downloaded.
 */
public final class PhraseLibrary
{
  public interface Callback
  {
    /** Type [text] into the app being typed in. */
    void insert_phrase(String text);
    /** Back to the keyboard. */
    void close_phrases();
  }

  private static final int[] CATEGORY_LABELS = {
    R.string.in_phrase_greetings,
    R.string.in_phrase_romantic,
    R.string.in_phrase_wisdom,
  };

  private static final String[][] PHRASES = new String[][]{
    new String[]{
      "صباح الخير، يومك سعيد إن شاء الله.",
      "مساء الخير، أخبارك إيه؟",
      "إزيك؟ وحشتني والله.",
      "أهلاً وسهلاً، نورت.",
      "كل سنة وأنت طيب.",
      "رمضان كريم، تقبل الله.",
      "عيد سعيد عليك وعلى أهلك.",
      "مبروك النجاح، تستاهل كل خير.",
      "سلامتك، ألف لا بأس عليك.",
      "شكراً جزيلاً، ربنا يبارك فيك.",
      "لو محتاج أي حاجة أنا موجود.",
      "تصبح على خير، أحلام سعيدة.",
    },
    new String[]{
      "بحبك أكتر من أي حاجة في الدنيا.",
      "وحشتني، نفسي أشوفك دلوقتي.",
      "أنت أحلى حاجة حصلتلي.",
      "قلبي معاك في كل لحظة.",
      "كل يوم بحبك أكتر من اللي قبله.",
      "أنت سبب ضحكتي.",
      "مبسوط إني عرفتك.",
      "خلي بالك من نفسك عشان أنا محتاجك.",
      "أحلام سعيدة يا أغلى إنسان.",
      "مهما بعدت، أنت في قلبي.",
      "أنت أماني وبيتي.",
      "بحبك يا حبيبي.",
    },
    new String[]{
      "الصبر مفتاح الفرج.",
      "من جد وجد، ومن زرع حصد.",
      "لا تؤجل عمل اليوم إلى الغد.",
      "الوقت من ذهب، لا تضيعه.",
      "العلم نور والجهل ظلام.",
      "خير الكلام ما قل ودل.",
      "من سار على الدرب وصل.",
      "راحة البال أفضل من أي مال.",
      "اعمل خيراً وارمِه في البحر.",
      "النجاح يبدأ بخطوة صغيرة كل يوم.",
      "القناعة كنز لا يفنى.",
      "اجتهد في يومك، يكفيك شره.",
    },
  };

  private final Context _context;
  private final Callback _callback;
  private final LinearLayout _root;
  private final LinearLayout _chips;
  private final LinearLayout _list;
  private int _category = 0;

  public PhraseLibrary(Context context, Callback callback)
  {
    _context = context;
    _callback = callback;
    _root = new LinearLayout(context);
    _root.setOrientation(LinearLayout.VERTICAL);
    _chips = new LinearLayout(context);
    _chips.setOrientation(LinearLayout.HORIZONTAL);
    _list = new LinearLayout(context);
    _list.setOrientation(LinearLayout.VERTICAL);
    build();
  }

  public View view()
  {
    return _root;
  }

  public static int category_count()
  {
    return PHRASES.length;
  }

  public static int category_label(int category)
  {
    return CATEGORY_LABELS[category];
  }

  public static String[] phrases(int category)
  {
    return PHRASES[category];
  }

  private void build()
  {
    _root.removeAllViews();
    _root.addView(header());
    _chips.setPadding(dp(8), dp(2), dp(8), dp(6));
    _root.addView(_chips);
    ScrollView scroll = new ScrollView(_context);
    scroll.addView(_list);
    _root.addView(scroll);
    refresh();
  }

  private View header()
  {
    LinearLayout header = new LinearLayout(_context);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.setPadding(dp(10), dp(6), dp(10), dp(6));
    TextView title = new TextView(_context);
    title.setText(R.string.in_phrases_title);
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
      public void onClick(View v) { _callback.close_phrases(); }
    });
    header.addView(back);
    return header;
  }

  private void refresh()
  {
    _chips.removeAllViews();
    for (int i = 0; i < PHRASES.length; i++)
      _chips.addView(chip(i));
    _list.removeAllViews();
    String[] phrases = PHRASES[_category];
    for (int i = 0; i < phrases.length; i++)
      _list.addView(row(phrases[i]));
  }

  private View chip(final int category)
  {
    TextView chip = new TextView(_context);
    chip.setText(CATEGORY_LABELS[category]);
    chip.setTextSize(15);
    chip.setGravity(Gravity.CENTER);
    chip.setPadding(dp(14), dp(8), dp(14), dp(8));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    lp.setMargins(dp(4), dp(3), dp(4), dp(3));
    chip.setLayoutParams(lp);
    GradientDrawable bg = new GradientDrawable();
    bg.setCornerRadius(dp(18));
    bg.setColor(_context.getResources().getColor(R.color.tool_cell));
    if (category == _category)
      bg.setStroke(dp(2), _context.getResources().getColor(R.color.tool_text));
    chip.setBackground(bg);
    chip.setTextColor(_context.getResources().getColor(
          category == _category ? R.color.tool_text : R.color.tool_text_dim));
    chip.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v)
      {
        _category = category;
        refresh();
      }
    });
    return chip;
  }

  private View row(final String phrase)
  {
    TextView row = new TextView(_context);
    row.setText(phrase);
    row.setTextSize(15);
    row.setPadding(dp(16), dp(12), dp(16), dp(12));
    row.setTextColor(_context.getResources().getColor(R.color.tool_text));
    row.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { _callback.insert_phrase(phrase); }
    });
    row.setOnLongClickListener(new View.OnLongClickListener()
    {
      public boolean onLongClick(View v)
      {
        copy(phrase);
        return true;
      }
    });
    return row;
  }

  private void copy(String phrase)
  {
    ClipboardManager cm =
      (ClipboardManager)_context.getSystemService(Context.CLIPBOARD_SERVICE);
    if (cm == null)
      return;
    cm.setPrimaryClip(ClipData.newPlainText("phrase", phrase));
    Toast.makeText(_context, R.string.in_copied, Toast.LENGTH_SHORT).show();
  }

  private int dp(int value)
  {
    return (int)(value * _context.getResources().getDisplayMetrics().density);
  }
}
