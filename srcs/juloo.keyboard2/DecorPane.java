package juloo.keyboard2;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;

/**
 * The "decorate the text" panel, shown inside the keyboard.
 *
 * The panel takes the word being typed (the text before the cursor in the app)
 * and lists every decorated variant of it. Tapping one replaces that word with
 * the decorated text, so the result is real Unicode text in the app, not a
 * picture.
 *
 * The panel has no text field of its own: an input method cannot type into
 * itself, the text comes from the app the keyboard is typing into.
 */
public final class DecorPane
{
  /** Implemented by the keyboard. */
  public interface Callback
  {
    /** The text the panel should decorate, usually the word before the cursor. */
    String decor_source_text();

    /** Replace the source text with the decorated one. */
    void decor_apply(String source, String decorated);

    /** Go back to the keyboard. */
    void close_decor_pane();
  }

  private final Context _context;
  private final Callback _callback;
  private final View _root;
  private final LinearLayout _list;
  private final TextView _source_view;
  private String _source = "";

  public DecorPane(Context context, Callback callback)
  {
    _context = context;
    _callback = callback;
    _root = View.inflate(context, R.layout.decor_pane, null);
    _list = (LinearLayout)_root.findViewById(R.id.decor_list);
    _source_view = (TextView)_root.findViewById(R.id.decor_source);
    _root.findViewById(R.id.decor_back).setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { _callback.close_decor_pane(); }
    });
    _root.findViewById(R.id.decor_copy).setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { copy_first(); }
    });
  }

  public View view()
  {
    return _root;
  }

  /** Re-read the text to decorate and rebuild the list. */
  public void refresh()
  {
    String text = _callback.decor_source_text();
    if (text == null)
      text = "";
    if (text.equals(_source) && _list.getChildCount() > 0)
      return;
    _source = text;
    _source_view.setText(text.isEmpty()
        ? _context.getString(R.string.decor_hint) : text);
    _list.removeAllViews();
    List<DecorStyles.Style> styles = DecorStyles.styles(text);
    Log.i("UKVideo", "decor pane: source='" + text + "' styles=" + styles.size());
    for (final DecorStyles.Style style : styles)
    {
      TextView row = new TextView(_context);
      row.setText(style.sample.isEmpty() ? style.name : style.sample);
      row.setTextSize(18);
      row.setPadding(16, 10, 16, 10);
      row.setOnClickListener(new View.OnClickListener()
      {
        public void onClick(View v)
        {
          _callback.decor_apply(_source, style.sample);
        }
      });
      _list.addView(row, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT));
    }
  }

  private void copy_first()
  {
    if (_source.isEmpty())
      return;
    ClipboardManager cm =
      (ClipboardManager)_context.getSystemService(Context.CLIPBOARD_SERVICE);
    if (cm == null)
      return;
    String decorated = DecorStyles.styles(_source).get(0).sample;
    cm.setPrimaryClip(ClipData.newPlainText("decor", decorated));
  }
}
