package juloo.keyboard2;

import android.content.Context;
import android.content.Intent;
import android.view.inputmethod.InputConnection;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.InputStream;
import java.util.HashMap;

/**
 * The bundled stickers, drawn for this app: nothing is downloaded and no
 * provider or key is involved.
 *
 * Tapping a sticker hands its name to the keyboard, which decides what to do
 * with it. A long press shares the picture through the phone's share sheet.
 */
public final class Stickers
{
  public interface Callback
  {
    /** A sticker was picked, [name] is one of [NAMES]. */
    void sticker_chosen(String name);
    /** Back to the keyboard. */
    void close_stickers();
  }

  /** The files in assets/stickers/, without the extension. */
  public static final String[] NAMES = {
    "heart_red", "heart_pink", "smile", "laugh", "sad", "love", "wink",
    "star", "sparkle", "moon", "sun", "cloud_rain", "flower", "tulip",
    "broken_heart", "gift", "crown", "coffee", "cat",
  };

  private static final int COLUMNS = 4;

  private static final HashMap<String, Bitmap> _cache = new HashMap<String, Bitmap>();

  private final Context _context;
  private final Callback _callback;
  private final LinearLayout _root;
  private final LinearLayout _grid;

  public Stickers(Context context, Callback callback)
  {
    _context = context;
    _callback = callback;
    _root = new LinearLayout(context);
    _root.setOrientation(LinearLayout.VERTICAL);
    _grid = new LinearLayout(context);
    _grid.setOrientation(LinearLayout.VERTICAL);
    build();
  }

  public View view()
  {
    return _root;
  }

  /** Read a sticker from the assets, or null. */
  public static Bitmap load(Context context, String name)
  {
    Bitmap cached = _cache.get(name);
    if (cached != null)
      return cached;
    try
    {
      InputStream in = context.getAssets().open("stickers/" + name + ".png");
      Bitmap bitmap = BitmapFactory.decodeStream(in);
      in.close();
      if (bitmap != null)
        _cache.put(name, bitmap);
      return bitmap;
    }
    catch (Exception e)
    {
      Logs.exn("Stickers.load(" + name + ")", e);
      return null;
    }
  }

  /**
   * Save a sticker into the phone pictures and return its uri, or null.
   *
   * The uri is a content uri, so it can also be given to
   * [InputConnection.commitContent] to put the sticker straight into a chat.
   */
  public static Uri save_to_gallery(Context context, String name)
  {
    Bitmap bitmap = load(context, name);
    if (bitmap == null)
      return null;
    try
    {
      String url = MediaStore.Images.Media.insertImage(
          context.getContentResolver(), bitmap, "zakhraf_" + name, null);
      return url == null ? null : Uri.parse(url);
    }
    catch (Exception e)
    {
      Logs.exn("Stickers.save_to_gallery(" + name + ")", e);
      return null;
    }
  }

  /** Put the sticker into the message being written. Falls back to the share
      sheet when the app does not take pictures from the keyboard. */
  public static boolean insert_sticker(Keyboard2 ime, String name)
  {
    if (android.os.Build.VERSION.SDK_INT < 25)
      return false;
    InputConnection ic = ime.getCurrentInputConnection();
    Uri uri = save_to_gallery(ime, name);
    if (ic == null || uri == null)
      return false;
    try
    {
      android.content.ClipDescription desc =
        new android.content.ClipDescription("sticker", new String[]{"image/png"});
      android.view.inputmethod.InputContentInfo info =
        new android.view.inputmethod.InputContentInfo(uri, desc, null);
      return ic.commitContent(info,
          InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null);
    }
    catch (Exception e)
    {
      Logs.exn("Stickers.insert_sticker(" + name + ")", e);
      return false;
    }
  }

  /** Send a sticker through the phone's share sheet. */
  public static void share_sticker(Context context, String name)
  {
    Uri uri = save_to_gallery(context, name);
    if (uri == null)
    {
      toast(context, R.string.in_sticker_failed);
      return;
    }
    Intent send = new Intent(Intent.ACTION_SEND);
    send.setType("image/png");
    send.putExtra(Intent.EXTRA_STREAM, uri);
    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    send.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    try
    {
      Intent chooser = Intent.createChooser(send,
          context.getString(R.string.in_sticker_share));
      chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      context.startActivity(chooser);
    }
    catch (Exception e)
    {
      Logs.exn("Stickers.share_sticker() chooser", e);
      toast(context, R.string.in_sticker_failed);
    }
  }

  private static void toast(Context context, int message)
  {
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
  }

  private void build()
  {
    _root.removeAllViews();
    _root.addView(header());
    TextView hint = new TextView(_context);
    hint.setText(R.string.in_stickers_hint);
    hint.setTextSize(12);
    hint.setPadding(dp(16), dp(2), dp(16), dp(8));
    hint.setTextColor(PanelColors.dim(_context));
    _root.addView(hint);
    ScrollView scroll = new ScrollView(_context);
    scroll.addView(_grid);
    _root.addView(scroll);
    fill_grid();
  }

  private View header()
  {
    LinearLayout header = new LinearLayout(_context);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.setPadding(dp(10), dp(6), dp(10), dp(6));
    TextView title = new TextView(_context);
    title.setText(R.string.in_stickers_title);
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
      public void onClick(View v) { _callback.close_stickers(); }
    });
    header.addView(back);
    return header;
  }

  private void fill_grid()
  {
    _grid.removeAllViews();
    LinearLayout row = null;
    for (int i = 0; i < NAMES.length; i++)
    {
      if (i % COLUMNS == 0)
      {
        row = new LinearLayout(_context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(6), dp(2), dp(6), dp(2));
        _grid.addView(row);
      }
      row.addView(cell(NAMES[i]));
    }
  }

  private View cell(final String name)
  {
    ImageView view = new ImageView(_context);
    view.setImageBitmap(load(_context, name));
    view.setScaleType(ImageView.ScaleType.FIT_CENTER);
    view.setAdjustViewBounds(true);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    lp.setMargins(dp(6), dp(6), dp(6), dp(6));
    view.setLayoutParams(lp);
    view.setOnClickListener(new View.OnClickListener()
    {
      public void onClick(View v) { _callback.sticker_chosen(name); }
    });
    view.setOnLongClickListener(new View.OnLongClickListener()
    {
      public boolean onLongClick(View v)
      {
        share_sticker(_context, name);
        return true;
      }
    });
    return view;
  }

  private int dp(int value)
  {
    return (int)(value * _context.getResources().getDisplayMetrics().density);
  }
}
