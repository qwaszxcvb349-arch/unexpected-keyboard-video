package juloo.keyboard2;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build.VERSION;
import android.util.Log;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import java.io.InputStream;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;

/**
 * Draws the background chosen by the user behind the keyboard keys: a video,
 * or a still image picked from the gallery.
 *
 * The video is drawn by a [TextureView] that fills the keyboard area, the image
 * by an [ImageView] on top of it. Both are scaled to fit inside the area: the
 * whole frame is always visible, nothing is cropped. Any duration works and the
 * video loops forever.
 *
 * Two modes: silent (the video is muted and never touches the audio focus) and
 * sound (the player takes the audio focus, which pauses any other app that is
 * playing). An image is always silent.
 *
 * While a background is shown the keys and the suggestion cards become
 * see-through so the background shows between the letters. Two limits keep the
 * letters readable: the keys never become fully transparent, and the scrim
 * behind them is dimmed (or brightened, on a light theme) enough to keep a
 * minimum contrast with the label colour, whatever the background looks like.
 */
public final class VideoBackground
{
  /** Preference keys, shared with [prefs.VideoBackgroundPreference]. */
  public static final String KEY_ENABLED = "video_background_enabled";
  public static final String KEY_URI = "video_background_uri";
  public static final String KEY_SOUND = "video_background_sound";
  public static final String KEY_DIM = "video_background_dim";
  /** How much of the key colour stays over the background, in percent. Not in
      [ConfigPrefs]: it is only read here, the keyboard view is told the value
      through [Keyboard2View#set_video_background]. */
  public static final String KEY_KEY_ALPHA = "video_background_key_alpha";
  public static final int DEFAULT_KEY_ALPHA = 40;
  /** The keys always keep a little of their own colour, so a letter never sits
      on the bare background. */
  public static final int MIN_KEY_ALPHA = 10;
  /** Value of [KEY_SOUND] that plays the sound of the video. */
  public static final String SOUND_ON = "sound";

  static final String TAG = "UKVideo";

  /** Smallest brightness difference kept between the letters and the
      background, on a 0-1 scale. */
  static final float MIN_CONTRAST = 0.35f;
  /** The background is never shown without at least this much dimming. */
  static final int MIN_DIM = 10;

  private final Context _context;
  private final View _layer;
  private final View _scrim;
  private final TextureView _view;
  private final ImageView _image_view;
  private boolean _image_shown = false;

  private ExoPlayer _player;
  private String _loaded_uri = null;
  private boolean _loaded_sound = false;
  private boolean _resumed = false;
  /** URI that failed to play, to avoid retrying it on every refresh. */
  private String _failed_uri = null;

  /** Dimming asked by the user, in percent. */
  private int _dim = 30;
  /** Brightness of what is drawn behind the scrim, 0 is black, 1 is white. */
  private float _background_luminance = 0.5f;
  /** Whether the scrim has to brighten instead of darken the background. */
  private boolean _scrim_light = false;
  /** Dimming actually applied, after the readability floor, in percent. */
  private int _effective_dim = MIN_DIM;

  public VideoBackground(Context context, View layer, View scrim,
      TextureView view, ImageView image_view)
  {
    _context = context.getApplicationContext();
    _layer = layer;
    _scrim = scrim;
    _view = view;
    _image_view = image_view;
  }

  /** Whether a video or an image is currently set up behind the keys. */
  public boolean is_active()
  {
    return _player != null || _image_shown;
  }

  /** Called when the [TextureView] finally has a surface: the player was
      attached before the keyboard was laid out, so hand it the texture again
      and make sure it is playing. */
  public void on_texture_ready()
  {
    Log.i(TAG, "texture ready, player=" + (_player != null));
    if (_player == null)
      return;
    _player.setVideoTextureView(_view);
    if (_resumed)
      _player.play();
  }

  /** Dimming applied to the background, in percent, after the readability
      floor. */
  public int effective_dim()
  {
    return _effective_dim;
  }

  /** How much of the key colour stays over the background, 0 to 1. */
  public float key_alpha()
  {
    return key_alpha(_context);
  }

  /* Static helpers, also used by the settings and the quick settings panel. */

  /** Whether a background is chosen and enabled. */
  public static boolean is_enabled(Context context)
  {
    SharedPreferences prefs =
      DirectBootAwarePreferences.get_shared_preferences(context);
    String uri = prefs.getString(KEY_URI, null);
    return prefs.getBoolean(KEY_ENABLED, false) && uri != null && !uri.isEmpty();
  }

  /** How much of the key colour stays over the background, 0 to 1, never below
      [MIN_KEY_ALPHA]. */
  public static float key_alpha(Context context)
  {
    SharedPreferences prefs =
      DirectBootAwarePreferences.get_shared_preferences(context);
    int percent;
    try
    {
      percent = prefs.getInt(KEY_KEY_ALPHA, DEFAULT_KEY_ALPHA);
    }
    catch (ClassCastException e)
    {
      percent = DEFAULT_KEY_ALPHA;
    }
    percent = Math.max(MIN_KEY_ALPHA, Math.min(100, percent));
    return percent / 100f;
  }

  /** Whether [uri] points at a still image instead of a video. */
  public static boolean is_image(Context context, String uri_str)
  {
    return "image".equals(kind_of(context, uri_str));
  }

  /** "image", "video" or "" when the type can't be told. */
  public static String kind_of(Context context, String uri_str)
  {
    if (uri_str == null || uri_str.isEmpty())
      return "";
    Uri uri = Uri.parse(uri_str);
    String type = null;
    try
    {
      type = context.getContentResolver().getType(uri);
    }
    catch (Exception e) { /* Fall back on the extension. */ }
    if (type == null)
      type = uri_str.toLowerCase();
    if (type.contains("image"))
      return "image";
    if (type.contains("video"))
      return "video";
    return "";
  }

  /** Read the preferences and apply them. */
  public void refresh()
  {
    SharedPreferences prefs =
      DirectBootAwarePreferences.get_shared_preferences(_context);
    boolean enabled = prefs.getBoolean(KEY_ENABLED, false);
    String uri_str = prefs.getString(KEY_URI, null);
    boolean sound = SOUND_ON.equals(prefs.getString(KEY_SOUND, "silent"));
    int dim;
    try
    {
      dim = prefs.getInt(KEY_DIM, 30);
    }
    catch (ClassCastException e)
    {
      dim = 30;
    }
    _dim = Math.max(0, Math.min(100, dim));
    Log.i(TAG, "refresh: enabled=" + enabled + " uri=" + uri_str + " sound="
        + sound + " dim=" + _dim);
    if (!enabled || uri_str == null || uri_str.isEmpty()
        || uri_str.equals(_failed_uri))
    {
      stop();
      apply_transparency(false);
      return;
    }
    _layer.setVisibility(View.VISIBLE);
    if (is_image(_context, uri_str))
    {
      if (!uri_str.equals(_loaded_uri) || !_image_shown)
      {
        _loaded_uri = uri_str;
        show_image(Uri.parse(uri_str));
      }
      if (_image_shown)
        apply_scrim(_background_luminance);
      apply_transparency(_image_shown);
      return;
    }
    if (_player != null && uri_str.equals(_loaded_uri)
        && sound == _loaded_sound)
    {
      if (_resumed)
        _player.play();
      apply_scrim(_background_luminance);
      apply_transparency(true);
      return;
    }
    stop();
    _loaded_uri = uri_str;
    _loaded_sound = sound;
    try
    {
      _player = create_player(Uri.parse(uri_str), sound);
    }
    catch (Exception e)
    {
      Log.e(TAG, "can't play " + uri_str, e);
      _failed_uri = uri_str;
      stop();
      apply_transparency(false);
      return;
    }
    // [stop] hid the layer: show it again now that the player exists, or the
    // texture view is never drawn and never gets a surface.
    _layer.setVisibility(View.VISIBLE);
    apply_scrim(_background_luminance);
    apply_transparency(true);
    sample_video_luminance(0);
  }

  /* Background image */

  private void show_image(Uri uri)
  {
    stop();
    try
    {
      Bitmap bmp = decode_image(uri);
      if (bmp == null)
        throw new Exception("can't decode the image");
      _image_view.setImageBitmap(bmp);
      _image_view.setVisibility(View.VISIBLE);
      _view.setVisibility(View.GONE);
      _layer.setVisibility(View.VISIBLE);
      _image_shown = true;
      _background_luminance = mean_luminance(bmp);
      Log.i(TAG, "showing the image " + uri + " " + bmp.getWidth() + "x"
          + bmp.getHeight() + " luminance=" + _background_luminance);
    }
    catch (Exception e)
    {
      Log.e(TAG, "can't show " + uri, e);
      _failed_uri = uri.toString();
      stop();
    }
  }

  /** Decode the image, downsampled to a size the keyboard can afford to keep in
      memory. [ImageDecoder] applies the rotation recorded by the camera. */
  private Bitmap decode_image(Uri uri) throws Exception
  {
    if (VERSION.SDK_INT >= 28)
      return decode_image_28(uri);
    BitmapFactory.Options opts = new BitmapFactory.Options();
    opts.inJustDecodeBounds = true;
    try (InputStream in = _context.getContentResolver().openInputStream(uri))
    {
      BitmapFactory.decodeStream(in, null, opts);
    }
    int sample = 1;
    while (opts.outWidth / (sample * 2) > 2048)
      sample *= 2;
    opts.inJustDecodeBounds = false;
    opts.inSampleSize = sample;
    opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
    try (InputStream in = _context.getContentResolver().openInputStream(uri))
    {
      return BitmapFactory.decodeStream(in, null, opts);
    }
  }

  /** API 28 and later: keeps the orientation and the alpha of the image. */
  private Bitmap decode_image_28(Uri uri) throws Exception
  {
    ImageDecoder.Source src =
      ImageDecoder.createSource(_context.getContentResolver(), uri);
    return ImageDecoder.decodeBitmap(src, new ImageDecoder.OnHeaderDecodedListener()
    {
      public void onHeaderDecoded(ImageDecoder decoder, ImageDecoder.ImageInfo info,
          ImageDecoder.Source source)
      {
        int width = info.getSize().getWidth();
        int sample = 1;
        while (width / (sample * 2) > 2048)
          sample *= 2;
        decoder.setTargetSampleSize(sample);
        // Software: the pixels are read to measure the brightness.
        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
      }
    });
  }

  /** Average brightness of a bitmap, 0 is black, 1 is white. Only a few dozen
      pixels are read. */
  static float mean_luminance(Bitmap bmp)
  {
    if (bmp == null || bmp.getWidth() == 0 || bmp.getHeight() == 0)
      return 0.5f;
    int step_x = Math.max(1, bmp.getWidth() / 32);
    int step_y = Math.max(1, bmp.getHeight() / 32);
    float sum = 0.f;
    int count = 0;
    try
    {
      for (int y = 0; y < bmp.getHeight(); y += step_y)
        for (int x = 0; x < bmp.getWidth(); x += step_x)
        {
          sum += luminance(bmp.getPixel(x, y));
          count++;
        }
    }
    catch (Exception e)
    {
      return 0.5f;
    }
    return count == 0 ? 0.5f : sum / count;
  }

  static float luminance(int color)
  {
    return (0.2126f * Color.red(color) + 0.7152f * Color.green(color)
        + 0.0722f * Color.blue(color)) / 255f;
  }

  /** Measure the brightness of the video once a frame is on screen. The player
      needs a moment before the first frame is available. */
  private void sample_video_luminance(final int attempt)
  {
    if (_view == null)
      return;
    Bitmap frame = null;
    try
    {
      frame = _view.getBitmap(24, 24);
    }
    catch (Exception e) { /* Not ready yet. */ }
    if (frame == null)
    {
      if (attempt < 4)
        _view.postDelayed(new Runnable()
        {
          public void run() { sample_video_luminance(attempt + 1); }
        }, 300);
      return;
    }
    _background_luminance = mean_luminance(frame);
    frame.recycle();
    Log.i(TAG, "video luminance=" + _background_luminance);
    if (_player != null)
      apply_scrim(_background_luminance);
  }

  /* Readability */

  /** Colour of the key labels of the current theme. */
  private float label_luminance()
  {
    try
    {
      TypedArray s = _view.getContext().getTheme()
        .obtainStyledAttributes(R.styleable.keyboard);
      int color = s.getColor(R.styleable.keyboard_colorLabel, Color.WHITE);
      s.recycle();
      return luminance(color);
    }
    catch (Exception e)
    {
      return 1f;
    }
  }

  /** Dim the background enough that the letters stay readable, and never less
      than [MIN_DIM]. A light theme gets a white scrim instead of a black one,
      its letters are darker than the background. */
  private void apply_scrim(float background_luminance)
  {
    float label = label_luminance();
    float alpha = Math.max(MIN_DIM, _dim) / 100f;
    if (label >= 0.5f)
    {
      _scrim_light = false;
      if (background_luminance > 0.01f)
        alpha = Math.max(alpha,
            1f - (label - MIN_CONTRAST) / background_luminance);
    }
    else
    {
      _scrim_light = true;
      if (background_luminance < 0.99f)
        alpha = Math.max(alpha,
            (MIN_CONTRAST + label - background_luminance)
            / (1f - background_luminance));
    }
    alpha = Math.max(0f, Math.min(0.92f, alpha));
    _effective_dim = Math.round(alpha * 100f);
    int rgb = _scrim_light ? 255 : 0;
    _scrim.setBackgroundColor(Color.argb((int)(alpha * 255f), rgb, rgb, rgb));
    Log.i(TAG, "dim: asked=" + _dim + "% applied=" + _effective_dim
        + "% light=" + _scrim_light + " background=" + background_luminance
        + " label=" + label);
  }

  /* Transparency of the keys and of the suggestion cards */

  /** Make the keys and the cards behind the letters see-through, or put them
      back to their normal look. */
  private void apply_transparency(final boolean active)
  {
    final View root = top_view();
    if (root == null)
      return;
    final float alpha = active ? key_alpha() : 1f;
    apply_transparency_to(root, active, alpha);
    // [Keyboard2] sets its own default after [refresh], set the value the user
    // chose once more when it is done.
    root.post(new Runnable()
    {
      public void run() { apply_transparency_to(root, active, alpha); }
    });
  }

  private static void apply_transparency_to(View root, boolean active,
      float alpha)
  {
    try
    {
      Keyboard2View keyboard = find_view(root, Keyboard2View.class);
      if (keyboard != null)
        keyboard.set_video_background(active, alpha);
      View candidates = root.findViewById(R.id.candidates_view);
      if (candidates instanceof ViewGroup)
        dim_cards((ViewGroup)candidates, active, alpha);
    }
    catch (Exception e)
    {
      Log.e(TAG, "can't set the key transparency", e);
    }
  }

  /** The suggestion cards sit behind the words the keyboard proposes. */
  private static void dim_cards(ViewGroup cards, boolean active, float alpha)
  {
    int card_alpha = active ? (int)(255 * Math.max(0.2f, alpha)) : 255;
    for (int i = 0; i < cards.getChildCount(); i++)
    {
      Drawable d = cards.getChildAt(i).getBackground();
      if (d == null)
        continue;
      d = d.mutate();
      d.setAlpha(card_alpha);
    }
  }

  private View top_view()
  {
    View v = _layer;
    while (v != null && v.getParent() instanceof View)
      v = (View)v.getParent();
    return v;
  }

  private static <T extends View> T find_view(View root, Class<T> cls)
  {
    if (cls.isInstance(root))
      return cls.cast(root);
    if (root instanceof ViewGroup)
    {
      ViewGroup group = (ViewGroup)root;
      for (int i = 0; i < group.getChildCount(); i++)
      {
        T found = find_view(group.getChildAt(i), cls);
        if (found != null)
          return found;
      }
    }
    return null;
  }

  /* Video */

  private ExoPlayer create_player(Uri uri, boolean sound)
  {
    Log.i(TAG, "creating the player for " + uri);
    ExoPlayer player = new ExoPlayer.Builder(_context).build();
    player.setRepeatMode(Player.REPEAT_MODE_ONE);
    AudioAttributes attrs = new AudioAttributes.Builder()
      .setUsage(C.USAGE_MEDIA)
      .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
      .build();
    // In silent mode the player never asks for the audio focus and stays
    // muted, so it can't interrupt anything else.
    player.setAudioAttributes(attrs, sound);
    player.setVolume(sound ? 1.f : 0.f);
    player.setVideoTextureView(_view);
    player.setMediaItem(MediaItem.fromUri(uri));
    player.addListener(new Player.Listener()
    {
      @Override
      public void onPlayerError(PlaybackException e)
      {
        Log.e(TAG, "playback error " + e.getMessage());
        _failed_uri = _loaded_uri;
        stop();
      }
    });
    player.prepare();
    if (_resumed)
      player.play();
    return player;
  }

  /** Start or resume the playback. */
  public void resume()
  {
    _resumed = true;
    if (_player != null)
      _player.play();
  }

  /** Pause the playback, the keyboard is not visible anymore. */
  public void pause()
  {
    _resumed = false;
    if (_player != null)
      _player.pause();
  }

  public void release()
  {
    _resumed = false;
    stop();
  }

  private void stop()
  {
    if (_player != null)
    {
      try
      {
        _player.release();
      }
      catch (Exception e) { /* Already released. */ }
      _player = null;
    }
    _loaded_uri = null;
    _image_shown = false;
    _background_luminance = 0.5f;
    if (_image_view != null)
    {
      _image_view.setImageDrawable(null);
      _image_view.setVisibility(View.GONE);
    }
    if (_view != null)
      _view.setVisibility(View.VISIBLE);
    _layer.setVisibility(View.GONE);
  }
}
