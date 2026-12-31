package juloo.keyboard2;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.util.Log;
import android.view.TextureView;
import android.widget.ImageView;
import java.io.InputStream;
import android.view.View;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;

/**
 * Plays the video chosen by the user behind the keyboard keys.
 *
 * The video is drawn by a [TextureView] that fills the keyboard area and is
 * scaled to fit inside it: the whole frame is always visible, nothing is
 * cropped. Any duration works and the video loops forever.
 *
 * Two modes: silent (the video is muted and never touches the audio focus) and
 * sound (the player takes the audio focus, which pauses any other app that is
 * playing).
 */
public final class VideoBackground
{
  /** Preference keys, shared with [prefs.VideoBackgroundPreference]. */
  public static final String KEY_ENABLED = "video_background_enabled";
  public static final String KEY_URI = "video_background_uri";
  public static final String KEY_SOUND = "video_background_sound";
  public static final String KEY_DIM = "video_background_dim";
  /** Value of [KEY_SOUND] that plays the sound of the video. */
  public static final String SOUND_ON = "sound";

  static final String TAG = "UKVideo";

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

  public VideoBackground(Context context, View layer, View scrim,
      TextureView view, ImageView image_view)
  {
    _context = context.getApplicationContext();
    _layer = layer;
    _scrim = scrim;
    _view = view;
    _image_view = image_view;
  }

  /** Whether a video is currently set up behind the keys. */
  public boolean is_active()
  {
    return _player != null || _image_shown;
  }

  /** A still image picked from the gallery is shown instead of a video. */
  private boolean is_image(Uri uri)
  {
    String type = null;
    try
    {
      type = _context.getContentResolver().getType(uri);
    }
    catch (Exception e) { /* Fall back on the extension. */ }
    if (type == null)
      type = uri.toString().toLowerCase();
    return type != null && type.contains("image");
  }

  private void show_image(Uri uri)
  {
    stop();
    try
    {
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
      Bitmap bmp;
      try (InputStream in = _context.getContentResolver().openInputStream(uri))
      {
        bmp = BitmapFactory.decodeStream(in, null, opts);
      }
      if (bmp == null)
        throw new Exception("can't decode the image");
      _image_view.setImageBitmap(bmp);
      _image_view.setVisibility(View.VISIBLE);
      _view.setVisibility(View.GONE);
      _layer.setVisibility(View.VISIBLE);
      _image_shown = true;
      Log.i(TAG, "showing the image " + uri);
    }
    catch (Exception e)
    {
      Log.e(TAG, "can't show " + uri, e);
      _failed_uri = uri.toString();
      stop();
    }
  }

  /** Read the preferences and apply them. */
  public void refresh()
  {
    SharedPreferences prefs =
      DirectBootAwarePreferences.get_shared_preferences(_context);
    boolean enabled = prefs.getBoolean(KEY_ENABLED, false);
    String uri_str = prefs.getString(KEY_URI, null);
    boolean sound = SOUND_ON.equals(prefs.getString(KEY_SOUND, "silent"));
    int dim = prefs.getInt(KEY_DIM, 30);
    Log.i(TAG, "refresh: enabled=" + enabled + " uri=" + uri_str + " sound="
        + sound + " dim=" + dim);
    if (!enabled || uri_str == null || uri_str.isEmpty()
        || uri_str.equals(_failed_uri))
    {
      stop();
      return;
    }
    _scrim.setBackgroundColor(Color.argb(dim * 255 / 100, 0, 0, 0));
    _layer.setVisibility(View.VISIBLE);
    if (_player != null && uri_str.equals(_loaded_uri)
        && sound == _loaded_sound)
    {
      if (_resumed)
        _player.play();
      return;
    }
    if (is_image(Uri.parse(uri_str)))
    {
      if (uri_str.equals(_loaded_uri) && _image_shown)
        return;
      _loaded_uri = uri_str;
      show_image(Uri.parse(uri_str));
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
    }
  }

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
