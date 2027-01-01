package juloo.keyboard2.suggestions;

import android.content.Context;
import android.text.InputType;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.LinearLayout;
import android.widget.TextView;
import juloo.keyboard2.Config;

/** The word suggestion strip shown directly above the letter keys. A row of
    tappable Arabic words; tapping one completes the word being typed. */
public class CandidatesView extends LinearLayout
{
  static final int NUM_CANDIDATES = 6;

  /** Suggestions currently visible. Entries are [null] when there are less
      than [NUM_CANDIDATES] suggestions. */
  String[] _items = new String[NUM_CANDIDATES];
  TextView[] _item_views = new TextView[NUM_CANDIDATES];

  public CandidatesView(Context context, AttributeSet attrs)
  {
    super(context, attrs);
  }

  @Override
  protected void onFinishInflate()
  {
    super.onFinishInflate();
    removeAllViews();
    float d = getResources().getDisplayMetrics().density;
    // The words take the label colour of the theme, so they stay readable on
    // every theme and over a video.
    android.util.TypedValue tv = new android.util.TypedValue();
    int label = 0xFFEAF6F7;
    if (getContext().getTheme().resolveAttribute(juloo.keyboard2.R.attr.colorLabel, tv, true))
      label = tv.data;
    for (int i = 0; i < NUM_CANDIDATES; i++)
    {
      TextView v = new TextView(getContext());
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
          0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
      int gap = (int)(2 * d);
      lp.setMarginStart(gap);
      lp.setMarginEnd(gap);
      lp.topMargin = (int)(2 * d);
      lp.bottomMargin = (int)(2 * d);
      v.setLayoutParams(lp);
      v.setGravity(Gravity.CENTER);
      v.setSingleLine(true);
      v.setTextColor(label);
      v.setBackgroundResource(juloo.keyboard2.R.drawable.suggestions_item_background);
      v.setVisibility(View.GONE);
      final int index = i;
      v.setOnClickListener(new View.OnClickListener()
          {
            @Override
            public void onClick(View _v)
            {
              String it = _items[index];
              if (it != null)
                Config.globalConfig().handler.suggestion_entered(it);
            }
          });
      addView(v);
      _item_views[i] = v;
    }
  }

  public void set_candidates(Suggestions s)
  {
    int s_count = s.count;
    for (int i = 0; i < NUM_CANDIDATES; i++)
      _items[i] = (i < s_count) ? s.suggestions[i] : null;
    for (int i = 0; i < _item_views.length; i++)
    {
      TextView v = _item_views[i];
      if (_items[i] != null)
      {
        v.setText(_items[i]);
        v.setVisibility(View.VISIBLE);
      }
      else
      {
        v.setVisibility(View.GONE);
      }
    }
  }

  void clear_candidates()
  {
    for (int i = 0; i < _item_views.length; i++)
    {
      _items[i] = null;
      _item_views[i].setVisibility(View.GONE);
    }
  }

  public void refresh_config(Config config)
  {
    clear_candidates();
    set_sizes(config);
    apply_label_color();
  }

  /** The words take the theme's label colour. Resolved again on every config
      change, because the theme can change while the strip exists. */
  void apply_label_color()
  {
    android.util.TypedValue tv = new android.util.TypedValue();
    int label = 0xFFEAF6F7;
    if (getContext().getTheme().resolveAttribute(juloo.keyboard2.R.attr.colorLabel, tv, true)
        && tv.data != 0)
      label = tv.data;
    for (TextView v : _item_views)
      v.setTextColor(label);
    android.util.Log.i("UKVideo", "strip label color="
        + Integer.toHexString(label));
  }

  /** The strip is a fixed 38dp tall row, independent of the key height. */
  void set_sizes(Config config)
  {
    for (int i = 0; i < NUM_CANDIDATES; i++)
      _item_views[i].setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
  }

  /** Whether the candidates view should be shown for a given editor. */
  public static boolean should_show(EditorInfo info)
  {
    int variation = info.inputType & InputType.TYPE_MASK_VARIATION;
    int flags = info.inputType & InputType.TYPE_MASK_FLAGS;
    switch (info.inputType & InputType.TYPE_MASK_CLASS)
    {
      case InputType.TYPE_CLASS_TEXT:
        switch (variation)
        {
          case InputType.TYPE_TEXT_VARIATION_PASSWORD:
          case InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD:
          case InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD:
            return false;
          default:
            if ((flags &
                  (InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                   | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT))
                == InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
              return false;
            return true;
        }
      case InputType.TYPE_CLASS_NUMBER:
        return false;
      default: return false;
    }
  }
}
