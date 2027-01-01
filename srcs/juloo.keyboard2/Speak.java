package juloo.keyboard2;

import android.content.Context;
import android.media.AudioAttributes;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;
import android.widget.Toast;
import java.util.Locale;

/**
 * Reads text out loud with the phone's own text to speech engine.
 *
 * One engine is shared by the panels: the first request starts it, and later
 * requests reuse it. Arabic text is read with an Arabic voice when the phone
 * has one, everything else with the phone's own language.
 *
 * The speech asks for the accessibility audio stream, so it ducks the video
 * background instead of fighting it.
 */
public final class Speak
{
  private static final String TAG = "UKVideo";
  private static final String UTTERANCE_ID = "zakhraf";

  private static Speak _instance = null;
  private static boolean _failed = false;

  private final TextToSpeech _tts;
  private volatile boolean _ready = false;
  private String _pending = null;

  private Speak(Context context)
  {
    _tts = new TextToSpeech(context.getApplicationContext(),
        new TextToSpeech.OnInitListener()
        {
          public void onInit(int status)
          {
            if (status != TextToSpeech.SUCCESS)
            {
              Log.w(TAG, "speak: the engine did not start, status=" + status);
              _failed = true;
              return;
            }
            try
            {
              _tts.setAudioAttributes(new AudioAttributes.Builder()
                  .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                  .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                  .build());
              _tts.setSpeechRate(0.98f);
              _tts.setPitch(1f);
              _tts.setOnUtteranceProgressListener(new UtteranceProgressListener()
              {
                public void onStart(String id) {}
                public void onDone(String id) {}
                public void onError(String id) { Log.w(TAG, "speak: " + id); }
              });
              _ready = true;
              Log.i(TAG, "speak: ready");
              if (_pending != null)
              {
                String text = _pending;
                _pending = null;
                say(text);
              }
            }
            catch (Throwable t)
            {
              Log.w(TAG, "speak: the engine refused the settings", t);
              _failed = true;
            }
          }
        });
  }

  /**
   * Read [text] out loud. Returns false when the phone has no engine at all;
   * the engine starting up counts as success, the text is spoken as soon as it
   * is ready.
   */
  public static synchronized boolean speak(Context context, String text)
  {
    if (text == null || text.isEmpty())
      return false;
    if (_failed)
      return false;
    if (_instance == null)
    {
      try
      {
        _instance = new Speak(context);
      }
      catch (Throwable t)
      {
        Log.w(TAG, "speak: no text to speech engine", t);
        _failed = true;
        return false;
      }
    }
    if (!_instance._ready)
    {
      _instance._pending = text;
      return true;
    }
    _instance.say(text);
    return true;
  }

  /** Stop whatever is being read right now. */
  public static synchronized void stop()
  {
    if (_instance == null)
      return;
    _instance._pending = null;
    try { _instance._tts.stop(); } catch (Throwable t) { /* already stopped */ }
  }

  /** Let go of the engine. The next request starts a new one. */
  public static synchronized void release()
  {
    if (_instance == null)
      return;
    try { _instance._tts.shutdown(); } catch (Throwable t) { /* already gone */ }
    _instance = null;
  }

  private void say(String text)
  {
    Locale locale = contains_arabic(text) ? arabic_locale() : Locale.getDefault();
    try
    {
      int available = _tts.isLanguageAvailable(locale);
      if (available < TextToSpeech.LANG_AVAILABLE)
        locale = Locale.getDefault();
      _tts.setLanguage(locale);
      _tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID);
    }
    catch (Throwable t)
    {
      Log.w(TAG, "speak: could not speak", t);
    }
  }

  private Locale arabic_locale()
  {
    Locale eg = new Locale("ar", "EG");
    if (_tts.isLanguageAvailable(eg) >= TextToSpeech.LANG_AVAILABLE)
      return eg;
    return new Locale("ar");
  }

  static boolean contains_arabic(String text)
  {
    for (int i = 0; i < text.length(); i++)
      if (text.charAt(i) >= '\u0600' && text.charAt(i) <= '\u06FF')
        return true;
    return false;
  }

  /** Tells the user, in the keyboard's own words, that there is no engine. */
  static void warn_missing(Context context)
  {
    Toast.makeText(context, R.string.tt_tts_missing, Toast.LENGTH_SHORT).show();
  }
}
