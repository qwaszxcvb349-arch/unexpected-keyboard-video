package juloo.keyboard2;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.provider.Settings;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * The key-press sounds: four small sounds bundled in the app, or off.
 *
 * The sound follows the system touch-sound settings: nothing plays when the
 * system "touch sounds" switch is off, and the level follows the system
 * sound volume (the same stream Android uses for its own key clicks). Nothing
 * is downloaded, all the sounds are in assets/sounds/.
 *
 * The class reads its preference itself, so it needs no field in Config.
 * Create it once, call [reload] when the settings change and [release] when
 * the keyboard goes away.
 */
public final class KeySound
{
  /** Preference: "off", "click", "tock", "type" or "pop". */
  public static final String KEY_SOUND = "key_sound";
  public static final String OFF = "off";
  /** The bundled sounds, the value of [KEY_SOUND] for each one. */
  public static final String[] NAMES = { "off", "click", "tock", "type", "pop" };

  private static final String CACHE_DIR = "key_sounds";

  private final Context _context;
  private final SharedPreferences _prefs;

  private SoundPool _pool;
  private int _sample = 0;
  private String _loaded = OFF;

  public KeySound(Context context)
  {
    _context = context.getApplicationContext();
    _prefs = DirectBootAwarePreferences.get_shared_preferences(_context);
    reload();
  }

  /** Re-read the preference and (re)load the chosen sound. */
  public void reload()
  {
    String name = read_name();
    if (_pool != null && name.equals(_loaded))
      return;
    release_pool();
    _loaded = name;
    if (OFF.equals(name) || !is_bundled(name))
      return;
    SoundPool pool = new_pool();
    if (pool == null)
      return;
    _pool = pool;
    _sample = load_sample(pool, name);
    if (_sample == 0)
      release_pool();
  }

  /** Play the key sound, if one is chosen and the system allows it. */
  public void play()
  {
    if (_sample == 0 || _pool == null)
      return;
    if (!system_sound_enabled())
      return;
    float volume = system_volume();
    if (volume <= 0.f)
      return;
    try
    {
      _pool.play(_sample, volume, volume, 1, 0, 1.f);
    }
    catch (Exception e)
    {
      Logs.exn("KeySound.play()", e);
    }
  }

  public boolean enabled()
  {
    return _sample != 0;
  }

  /** Free the sounds. The object must not be used afterwards. */
  public void release()
  {
    release_pool();
  }

  private String read_name()
  {
    try
    {
      String name = _prefs.getString(KEY_SOUND, OFF);
      return name == null ? OFF : name;
    }
    catch (ClassCastException e)
    {
      return OFF;
    }
  }

  private static boolean is_bundled(String name)
  {
    for (String n : NAMES)
      if (n.equals(name))
        return true;
    return false;
  }

  private SoundPool new_pool()
  {
    try
    {
      AudioAttributes attrs = new AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build();
      return new SoundPool.Builder().setMaxStreams(4)
        .setAudioAttributes(attrs).build();
    }
    catch (Exception e)
    {
      Logs.exn("KeySound.new_pool()", e);
      return null;
    }
  }

  private void release_pool()
  {
    if (_pool != null)
    {
      try
      {
        _pool.release();
      }
      catch (Exception e) {}
    }
    _pool = null;
    _sample = 0;
  }

  /** Load [name] from the assets, falling back to a copy in the cache. */
  private int load_sample(SoundPool pool, String name)
  {
    String asset = "sounds/" + name + ".ogg";
    AssetManager am = _context.getAssets();
    try
    {
      AssetFileDescriptor afd = am.openFd(asset);
      int id = pool.load(afd, 1);
      afd.close();
      if (id != 0)
        return id;
    }
    catch (Exception e)
    {
      // The asset is compressed in the apk, copy it out and load the file.
    }
    try
    {
      File file = cache_file(name);
      if (!file.exists() || file.length() == 0)
        copy_asset(am, asset, file);
      return pool.load(file.getAbsolutePath(), 1);
    }
    catch (Exception e)
    {
      Logs.exn("KeySound.load_sample(" + name + ")", e);
      return 0;
    }
  }

  private File cache_file(String name)
  {
    File dir = new File(_context.getCacheDir(), CACHE_DIR);
    if (!dir.exists())
      dir.mkdirs();
    return new File(dir, name + ".ogg");
  }

  private static void copy_asset(AssetManager am, String asset, File out)
    throws Exception
  {
    InputStream in = am.open(asset);
    OutputStream os = new FileOutputStream(out);
    try
    {
      byte[] buffer = new byte[4096];
      int n;
      while ((n = in.read(buffer)) > 0)
        os.write(buffer, 0, n);
    }
    finally
    {
      in.close();
      os.close();
    }
  }

  /** The system "touch sounds" switch, on by default. */
  private boolean system_sound_enabled()
  {
    try
    {
      return Settings.System.getInt(_context.getContentResolver(),
          Settings.System.SOUND_EFFECTS_ENABLED, 1) != 0;
    }
    catch (Exception e)
    {
      return true;
    }
  }

  /** The system sound volume, as a ratio of its maximum. */
  private float system_volume()
  {
    try
    {
      AudioManager am = (AudioManager)_context.getSystemService(
          Context.AUDIO_SERVICE);
      if (am == null)
        return 0.7f;
      int max = am.getStreamMaxVolume(AudioManager.STREAM_SYSTEM);
      int volume = am.getStreamVolume(AudioManager.STREAM_SYSTEM);
      if (max <= 0)
        return 0.7f;
      return Math.max(0.f, Math.min(1.f, (float)volume / (float)max));
    }
    catch (Exception e)
    {
      return 0.7f;
    }
  }
}
