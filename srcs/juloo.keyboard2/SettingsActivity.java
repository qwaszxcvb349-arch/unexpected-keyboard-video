package juloo.keyboard2;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.preference.PreferenceActivity;
import android.preference.PreferenceManager;
import juloo.keyboard2.prefs.VideoBackgroundPreference;

public class SettingsActivity extends PreferenceActivity
  implements VideoBackgroundPreference.PickerHost
{
  @Override
  protected void attachBaseContext(android.content.Context base)
  {
    super.attachBaseContext(AppLocale.wrap(base));
  }

  private VideoBackgroundPreference _video_background_pref = null;

  @Override
  public void onCreate(Bundle savedInstanceState)
  {
    super.onCreate(savedInstanceState);
    // The preferences can't be read when in direct-boot mode. Avoid crashing
    // and don't allow changing the settings.
    // Run the config migration on this prefs as it might be different from the
    // one used by the keyboard, which have been migrated.
    try
    {
      Config.migrate(getPreferenceManager().getSharedPreferences());
    }
    catch (Exception _e) { fallbackEncrypted(); return; }
    addPreferencesFromResource(R.xml.settings);

    _video_background_pref =
      (VideoBackgroundPreference)findPreference("video_background_picker");

    boolean foldableDevice = FoldStateTracker.isFoldableDevice(this);
    findPreference("margin_bottom_portrait_unfolded").setEnabled(foldableDevice);
    findPreference("margin_bottom_landscape_unfolded").setEnabled(foldableDevice);
    findPreference("horizontal_margin_portrait_unfolded").setEnabled(foldableDevice);
    findPreference("horizontal_margin_landscape_unfolded").setEnabled(foldableDevice);
    findPreference("keyboard_height_unfolded").setEnabled(foldableDevice);
    findPreference("keyboard_height_landscape_unfolded").setEnabled(foldableDevice);
  }

  @Override
  public void start_video_picker(int request_code)
  {
    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    // Videos and still images are both accepted as a keyboard background.
    intent.setType("*/*");
    intent.putExtra(Intent.EXTRA_MIME_TYPES,
        new String[]{"video/*", "image/*"});
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
    try
    {
      startActivityForResult(intent, request_code);
    }
    catch (Exception e)
    {
      // No app can pick a video on this device.
    }
  }

  @Override
  protected void onActivityResult(int request_code, int result_code,
      Intent data)
  {
    super.onActivityResult(request_code, result_code, data);
    if (request_code != VideoBackgroundPreference.REQUEST_CODE
        || result_code != RESULT_OK || data == null)
      return;
    Uri uri = data.getData();
    if (uri == null)
      return;
    VideoBackgroundPreference.set_result(this, uri);
    if (_video_background_pref != null)
      _video_background_pref.refresh_summary();
  }

  @Override
  protected void onResume()
  {
    super.onResume();
    if (_video_background_pref != null)
      _video_background_pref.refresh_summary();
  }

  void fallbackEncrypted()
  {
    // Can't communicate with the user here.
    finish();
  }

  protected void onStop()
  {
    DirectBootAwarePreferences
      .copy_preferences_to_protected_storage(this,
          getPreferenceManager().getSharedPreferences());
    super.onStop();
  }
}
