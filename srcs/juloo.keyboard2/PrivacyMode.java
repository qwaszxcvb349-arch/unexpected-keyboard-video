package juloo.keyboard2;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

/**
 * Privacy mode: while it is on the keyboard keeps nothing about what the user
 * copies or types.
 *
 * What it stops, and how:
 * - the clipboard history: the history lives in memory in
 *   [ClipboardHistoryService]; turning its switch off empties it and the
 *   service refuses every new entry;
 * - the personal dictionary: this build stores no word the user typed, and
 *   anything that starts storing some has to ask [is_on] first;
 * - any text history: nothing typed is written anywhere, and the clipboard is
 *   only read by the paste-translation chip, which is turned off with the rest.
 *
 * The switch the user had for the clipboard history is remembered, so turning
 * privacy mode off gives them their setting back instead of guessing.
 */
public final class PrivacyMode
{
  /** Whether privacy mode is on. */
  public static final String KEY = "privacy_mode";
  /** Value of the clipboard history switch before privacy mode was turned on. */
  static final String KEY_WAS_ENABLED = "privacy_mode_clipboard_was";

  static final String TAG = "UKVideo";

  private PrivacyMode() {}

  public static boolean is_on(Context context)
  {
    try
    {
      return prefs(context).getBoolean(KEY, false);
    }
    catch (Exception e)
    {
      return false;
    }
  }

  /** Turn privacy mode on or off and apply it right away. */
  public static void set_on(Context context, boolean on)
  {
    SharedPreferences p = prefs(context);
    boolean was = p.getBoolean("clipboard_history_enabled", true);
    boolean previous = p.getBoolean(KEY_WAS_ENABLED, true);
    p.edit()
      .putBoolean(KEY, on)
      .putBoolean(KEY_WAS_ENABLED, on ? was : previous)
      .apply();
    // The history is held in memory by [ClipboardHistoryService]: its own
    // switch empties it and refuses every new entry. Turning privacy mode off
    // only gives the switch back if it is still off, the user might have turned
    // it on by hand in the meantime.
    boolean enabled = on ? false : previous;
    if (!on && p.getBoolean("clipboard_history_enabled", true))
      enabled = true;
    try
    {
      ClipboardHistoryService.set_history_enabled(enabled);
    }
    catch (Exception e)
    {
      Log.e(TAG, "can't set the clipboard history", e);
      p.edit().putBoolean("clipboard_history_enabled", enabled).apply();
    }
    Log.i(TAG, "privacy mode: " + on + " clipboard history: " + enabled);
    if (on)
      PasteTranslate.release();
  }

  private static SharedPreferences prefs(Context context)
  {
    return DirectBootAwarePreferences.get_shared_preferences(context);
  }
}
