package juloo.keyboard2;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.util.Log;
import java.io.OutputStream;

/**
 * Turns decorated text into a picture and hands it to the share sheet.
 *
 * Everything is drawn here on the device: a dark card in the app's colours,
 * the decorated text in the middle and the app's name at the bottom. No
 * service is called and nothing leaves the phone until the user picks an app
 * in the share sheet.
 *
 * The picture is written into the phone's gallery first, so it stays there
 * even if the user closes the share sheet, and so the app that receives it can
 * always read it back.
 */
public final class ShareImage
{
  /** The share sheet opened and the picture is in the gallery. */
  public static final int OK = 0;
  /** Drawing or saving failed. */
  public static final int FAILED = 1;
  /** The phone is older than Android 10, where saving needs a permission. */
  public static final int TOO_OLD = 2;
  /** Nothing on the phone can receive an image. */
  public static final int NO_APP = 3;

  private static final String TAG = "UKVideo";
  private static final int WIDTH = 1080;
  private static final int PAD = 96;
  private static final int FOOTER = 84;
  private static final int MAX_HEIGHT = 1920;
  private static final int MIN_HEIGHT = 1080;
  private static final float MAX_TEXT_SIZE = 66f;
  private static final float MIN_TEXT_SIZE = 30f;

  private static final int BACKGROUND_TOP = 0xff0b0d12;
  private static final int BACKGROUND_BOTTOM = 0xff1b2230;
  private static final int CARD_BORDER = 0xff2e3546;
  private static final int TEXT_COLOR = 0xffeceff4;
  private static final int DIM_COLOR = 0xff9aa0aa;

  private ShareImage() {}

  /** Draw, save and share. Returns one of the status constants above. */
  public static int share(Context context, String text, String style_name)
  {
    if (text == null || text.isEmpty())
      return FAILED;
    Bitmap bitmap;
    try
    {
      bitmap = render(context, text);
    }
    catch (Throwable t)
    {
      Log.w(TAG, "share image: drawing failed", t);
      return FAILED;
    }
    Uri uri = null;
    try
    {
      uri = save(context, bitmap);
    }
    catch (SecurityException e)
    {
      Log.w(TAG, "share image: no permission to write the gallery", e);
      return TOO_OLD;
    }
    catch (Throwable t)
    {
      Log.w(TAG, "share image: saving failed", t);
      return FAILED;
    }
    finally
    {
      bitmap.recycle();
    }
    if (uri == null)
      return Build.VERSION.SDK_INT >= 29 ? FAILED : TOO_OLD;

    Intent send = new Intent(Intent.ACTION_SEND);
    send.setType("image/png");
    send.putExtra(Intent.EXTRA_STREAM, uri);
    send.putExtra(Intent.EXTRA_TEXT, text);
    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    Intent chooser = Intent.createChooser(send,
        context.getString(R.string.tt_share_title));
    chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    try
    {
      context.startActivity(chooser);
    }
    catch (Throwable t)
    {
      Log.w(TAG, "share image: nothing to share with", t);
      return NO_APP;
    }
    Log.i(TAG, "share image: shared " + text.length() + " characters as " + uri);
    return OK;
  }

  // ---------------------------------------------------------------- drawing

  /** The card itself, drawn from scratch. */
  static Bitmap render(Context context, String text)
  {
    TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    paint.setColor(TEXT_COLOR);
    paint.setTypeface(Typeface.create("serif", Typeface.NORMAL));
    paint.setSubpixelText(true);
    float size = MAX_TEXT_SIZE;
    StaticLayout layout = layout(text, paint, size);
    int height = PAD * 2 + layout.getHeight() + FOOTER;
    // Long text: shrink it until the card fits instead of cutting it off.
    while (height > MAX_HEIGHT && size > MIN_TEXT_SIZE)
    {
      size -= 6f;
      layout = layout(text, paint, size);
      height = PAD * 2 + layout.getHeight() + FOOTER;
    }
    if (height < MIN_HEIGHT)
      height = MIN_HEIGHT;

    Bitmap bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(bitmap);
    RectF card = new RectF(0, 0, WIDTH, height);

    Paint background = new Paint(Paint.ANTI_ALIAS_FLAG);
    background.setShader(new LinearGradient(0, 0, WIDTH, height,
          BACKGROUND_TOP, BACKGROUND_BOTTOM, Shader.TileMode.CLAMP));
    canvas.drawRoundRect(card, 48, 48, background);

    Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    border.setStyle(Paint.Style.STROKE);
    border.setStrokeWidth(3);
    border.setColor(CARD_BORDER);
    canvas.drawRoundRect(new RectF(1.5f, 1.5f, WIDTH - 1.5f, height - 1.5f),
        48, 48, border);

    Paint accent = new Paint(Paint.ANTI_ALIAS_FLAG);
    accent.setColor(DIM_COLOR);
    canvas.drawRoundRect(new RectF(WIDTH / 2f - 56, PAD - 44,
          WIDTH / 2f + 56, PAD - 38), 3, 3, accent);

    int content = height - PAD * 2 - FOOTER;
    float top = PAD + Math.max(0, (content - layout.getHeight()) / 2f);
    canvas.save();
    canvas.translate(PAD, top);
    layout.draw(canvas);
    canvas.restore();

    Paint signature = new Paint(Paint.ANTI_ALIAS_FLAG);
    signature.setColor(DIM_COLOR);
    signature.setTextSize(30);
    signature.setTextAlign(Paint.Align.CENTER);
    signature.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
    canvas.drawText(context.getString(R.string.tt_share_signature),
        WIDTH / 2f, height - PAD / 2f, signature);
    return bitmap;
  }

  private static StaticLayout layout(String text, TextPaint paint, float size)
  {
    paint.setTextSize(size);
    int width = WIDTH - PAD * 2;
    if (Build.VERSION.SDK_INT >= 23)
      return StaticLayout.Builder.obtain(text, 0, text.length(), paint, width)
        .setAlignment(Layout.Alignment.ALIGN_CENTER)
        .setLineSpacing(0f, 1.28f)
        .setIncludePad(true)
        .build();
    return new StaticLayout(text, paint, width, Layout.Alignment.ALIGN_CENTER,
        1.28f, 0f, true);
  }

  // ---------------------------------------------------------------- saving

  /** Write the picture into the gallery and return where it landed. */
  private static Uri save(Context context, Bitmap bitmap)
  {
    ContentResolver resolver = context.getContentResolver();
    String name = "zakhraf-" + System.currentTimeMillis() + ".png";
    String folder = context.getString(R.string.tt_share_signature);
    if (Build.VERSION.SDK_INT >= 29)
    {
      ContentValues values = new ContentValues();
      values.put(MediaStore.Images.Media.DISPLAY_NAME, name);
      values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
      values.put(MediaStore.Images.Media.RELATIVE_PATH,
          Environment.DIRECTORY_PICTURES + "/" + folder);
      values.put(MediaStore.Images.Media.IS_PENDING, 1);
      Uri uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
      if (uri == null)
        return null;
      OutputStream out = null;
      try
      {
        out = resolver.openOutputStream(uri);
        if (out == null || !bitmap.compress(Bitmap.CompressFormat.PNG, 100, out))
        {
          resolver.delete(uri, null, null);
          return null;
        }
      }
      catch (Exception e)
      {
        // No room or no write access: drop the half written entry.
        Log.w(TAG, "share image: could not write the gallery entry", e);
        resolver.delete(uri, null, null);
        return null;
      }
      finally
      {
        if (out != null)
        {
          try { out.close(); } catch (Exception e) { /* already saved */ }
        }
      }
      values.clear();
      values.put(MediaStore.Images.Media.IS_PENDING, 0);
      resolver.update(uri, values, null, null);
      return uri;
    }
    // Android 9 and older write to the gallery through the media store too,
    // but the app needs the storage permission for it.
    String saved = MediaStore.Images.Media.insertImage(resolver, bitmap, name, name);
    return saved == null ? null : Uri.parse(saved);
  }
}
