package juloo.keyboard2.prefs;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.preference.Preference;
import android.preference.PreferenceManager;
import android.provider.OpenableColumns;
import android.util.AttributeSet;
import juloo.keyboard2.R;
import juloo.keyboard2.VideoBackground;

/**
 * Lets the user choose the video shown behind the keyboard.
 *
 * Tapping the preference opens a small dialog to pick a video with the system
 * file picker or to remove the current one. The chosen URI is kept in the
 * preferences and the read permission is persisted so the keyboard can open it
 * later, even after a reboot.
 */
public class VideoBackgroundPreference extends Preference
  implements Preference.OnPreferenceClickListener
{
  public static final int REQUEST_CODE = 0x766264;
  public static final String KEY_URI = VideoBackground.KEY_URI;

  /** Implemented by the settings activity to open the system file picker. */
  public interface PickerHost
  {
    void start_video_picker(int request_code);
  }

  public VideoBackgroundPreference(Context context, AttributeSet attrs)
  {
    super(context, attrs);
    setOnPreferenceClickListener(this);
    refresh_summary();
  }

  @Override
  public boolean onPreferenceClick(Preference p)
  {
    final Context context = getContext();
    new AlertDialog.Builder(context)
      .setTitle(R.string.pref_video_background_pick_title)
      .setItems(new CharSequence[] {
          context.getString(R.string.pref_video_background_choose),
          context.getString(R.string.pref_video_background_clear) },
        new DialogInterface.OnClickListener()
        {
          public void onClick(DialogInterface dialog, int which)
          {
            if (which == 0)
              start_picker();
            else
              clear(context);
          }
        })
      .show();
    return true;
  }

  private void start_picker()
  {
    Context context = getContext();
    if (context instanceof PickerHost)
      ((PickerHost)context).start_video_picker(REQUEST_CODE);
  }

  /** Store the video chosen in the system file picker. */
  public static void set_result(Context context, Uri uri)
  {
    try
    {
      context.getContentResolver().takePersistableUriPermission(uri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION);
    }
    catch (Exception e)
    {
      // The provider does not offer a persistable permission. The video will
      // still play until the app is restarted.
    }
    prefs(context).edit().putString(KEY_URI, uri.toString()).apply();
  }

  static void clear(Context context)
  {
    prefs(context).edit().remove(KEY_URI).apply();
  }

  static SharedPreferences prefs(Context context)
  {
    return PreferenceManager.getDefaultSharedPreferences(context);
  }

  /** Show the name of the chosen video, or a hint when there is none. */
  public void refresh_summary()
  {
    String uri = prefs(getContext()).getString(KEY_URI, null);
    if (uri == null || uri.isEmpty())
    {
      setSummary(R.string.pref_video_background_summary_empty);
      return;
    }
    setSummary(display_name(getContext(), uri));
  }

  static String display_name(Context context, String uri_str)
  {
    Uri uri = Uri.parse(uri_str);
    try
    {
      Cursor c = context.getContentResolver().query(uri,
          new String[] { OpenableColumns.DISPLAY_NAME }, null, null, null);
      if (c != null)
      {
        try
        {
          if (c.moveToFirst() && !c.isNull(0))
            return c.getString(0);
        }
        finally
        {
          c.close();
        }
      }
    }
    catch (Exception e) { /* Fall through to the raw uri. */ }
    String last = uri.getLastPathSegment();
    return (last == null || last.isEmpty()) ? uri_str : last;
  }
}
