package juloo.keyboard2;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build.VERSION;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import org.json.JSONObject;

/**
 * Saves the keyboard settings into a plain JSON file and reads them back.
 *
 * The file holds nothing private: it is the preference store of the keyboard,
 * a list of sizes, colours and switches. The path of the background file is
 * left out, it is a private location and means nothing on another phone. No
 * clipboard content, no typed text and no dictionary word is ever written.
 *
 * Two copies are made when the system allows it: one in the app folder, which
 * is always readable back, and one in Downloads, which the user can find with
 * a file manager and keep after uninstalling the app.
 */
public final class SettingsBackup
{
  public static final String PREFIX = "zakhraf-settings-";
  public static final int FORMAT = 1;

  /** Keys that never go into a backup file. */
  static final String[] NOT_BACKED_UP = {
    "need_migration",
    "version",
    "video_background_uri",
    PrivacyMode.KEY_WAS_ENABLED,
  };

  static final String TAG = "UKVideo";

  private SettingsBackup() {}

  /** What happened, for the panel to show. */
  public static final class Result
  {
    /** Settings written, or settings put back. */
    public int applied;
    /** Settings the file holds but that were not used. */
    public int skipped;
    /** Where the backup went, or where it was read from. */
    public String path;
    /** One of "write", "json", "empty", "nothing", or null on success. */
    public String error;
  }

  /** A backup file that was found. */
  public static final class Found
  {
    public String path;
    public String json;
  }

  /* Writing */

  /** Write a backup and say where it went. */
  public static Result write(Context context)
  {
    Result r = new Result();
    JSONObject root = to_json(context);
    String json = root.toString();
    String name = PREFIX + new SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US)
      .format(new Date()) + ".json";
    boolean written = false;
    try
    {
      File dir = context.getExternalFilesDir(null);
      if (dir != null)
      {
        File file = new File(dir, name);
        write_file(file, json);
        r.path = name;
        written = true;
      }
    }
    catch (Exception e)
    {
      Log.e(TAG, "backup: can't write in the app folder", e);
    }
    if (VERSION.SDK_INT >= 29)
    {
      try
      {
        if (write_downloads(context, name, json) != null)
        {
          r.path = "Download/" + name;
          written = true;
        }
      }
      catch (Exception e)
      {
        Log.e(TAG, "backup: can't write in Downloads", e);
      }
    }
    if (!written)
      r.error = "write";
    JSONObject settings = root.optJSONObject("settings");
    r.applied = settings == null ? 0 : settings.length();
    return r;
  }

  /** The settings as a JSON document. */
  public static JSONObject to_json(Context context)
  {
    JSONObject settings = new JSONObject();
    for (Map.Entry<String, ?> entry : prefs(context).getAll().entrySet())
    {
      String key = entry.getKey();
      if (skipped(key))
        continue;
      Object value = entry.getValue();
      try
      {
        if (value instanceof Boolean)
          settings.put(key, ((Boolean)value).booleanValue());
        else if (value instanceof Integer)
          settings.put(key, ((Integer)value).intValue());
        else if (value instanceof Long)
          settings.put(key, ((Long)value).longValue());
        else if (value instanceof Float)
          settings.put(key, ((Float)value).doubleValue());
        else if (value instanceof String)
          settings.put(key, (String)value);
        // Sets and anything else are not settings this keyboard can write
        // back, they are left out.
      }
      catch (Exception e)
      {
        Log.e(TAG, "backup: can't save " + key, e);
      }
    }
    JSONObject root = new JSONObject();
    try
    {
      root.put("app", "zakhraf");
      root.put("format", FORMAT);
      root.put("created", new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
          .format(new Date()));
      root.put("settings", settings);
    }
    catch (Exception e)
    {
      Log.e(TAG, "backup: can't build the file", e);
    }
    return root;
  }

  private static void write_file(File file, String text) throws Exception
  {
    try (FileOutputStream out = new FileOutputStream(file))
    {
      out.write(text.getBytes("UTF-8"));
    }
  }

  /** API 29 and later: a copy in Downloads, visible to any file manager. */
  private static Uri write_downloads(Context context, String name, String json)
    throws Exception
  {
    ContentValues values = new ContentValues();
    values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
    values.put(MediaStore.MediaColumns.MIME_TYPE, "application/json");
    values.put(MediaStore.MediaColumns.RELATIVE_PATH,
        Environment.DIRECTORY_DOWNLOADS);
    Uri uri = context.getContentResolver()
      .insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
    if (uri == null)
      return null;
    try (OutputStream out = context.getContentResolver().openOutputStream(uri))
    {
      if (out == null)
        return null;
      out.write(json.getBytes("UTF-8"));
    }
    return uri;
  }

  /* Reading */

  /** The newest backup that can be found, or [null]. Downloads is looked at
      first: it is the copy that survives uninstalling the app. */
  public static Found latest(Context context)
  {
    if (VERSION.SDK_INT >= 29)
    {
      Found found = read_downloads(context);
      if (found != null)
        return found;
    }
    return read_app_folder(context);
  }

  private static Found read_downloads(Context context)
  {
    try (Cursor cur = context.getContentResolver().query(
          MediaStore.Downloads.EXTERNAL_CONTENT_URI,
          new String[] {
            MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME },
          MediaStore.MediaColumns.DISPLAY_NAME + " LIKE ?",
          new String[] {PREFIX + "%"},
          MediaStore.MediaColumns.DATE_ADDED + " DESC"))
    {
      if (cur == null || !cur.moveToFirst())
        return null;
      long id = cur.getLong(0);
      String name = cur.getString(1);
      Uri uri = ContentUris.withAppendedId(
          MediaStore.Downloads.EXTERNAL_CONTENT_URI, id);
      String json = read_stream(context.getContentResolver(), uri);
      if (json == null)
        return null;
      Found found = new Found();
      found.path = "Download/" + name;
      found.json = json;
      return found;
    }
    catch (Exception e)
    {
      Log.e(TAG, "backup: can't read Downloads", e);
      return null;
    }
  }

  private static Found read_app_folder(Context context)
  {
    try
    {
      File dir = context.getExternalFilesDir(null);
      if (dir == null)
        return null;
      File[] files = dir.listFiles();
      if (files == null)
        return null;
      File newest = null;
      for (File f : files)
      {
        if (!f.getName().startsWith(PREFIX) || !f.getName().endsWith(".json"))
          continue;
        if (newest == null || f.lastModified() > newest.lastModified())
          newest = f;
      }
      if (newest == null)
        return null;
      Found found = new Found();
      found.path = newest.getName();
      found.json = read_file(newest);
      return found.json == null ? null : found;
    }
    catch (Exception e)
    {
      Log.e(TAG, "backup: can't read the app folder", e);
      return null;
    }
  }

  private static String read_file(File file) throws Exception
  {
    try (FileInputStream in = new FileInputStream(file))
    {
      return read_all(in);
    }
  }

  private static String read_stream(ContentResolver resolver, Uri uri)
    throws Exception
  {
    try (InputStream in = resolver.openInputStream(uri))
    {
      return in == null ? null : read_all(in);
    }
  }

  private static String read_all(InputStream in) throws Exception
  {
    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
    byte[] buffer = new byte[4096];
    int read;
    while ((read = in.read(buffer)) > 0)
      out.write(buffer, 0, read);
    return new String(out.toByteArray(), "UTF-8");
  }

  /** The text of the clipboard, for the restore-from-paste route. */
  public static String clipboard_text(Context context)
  {
    try
    {
      ClipboardManager cm = (ClipboardManager)context
        .getSystemService(Context.CLIPBOARD_SERVICE);
      if (cm == null || !cm.hasPrimaryClip())
        return null;
      ClipData clip = cm.getPrimaryClip();
      if (clip == null || clip.getItemCount() == 0)
        return null;
      CharSequence text = clip.getItemAt(0).getText();
      return text == null ? null : text.toString();
    }
    catch (Exception e)
    {
      return null;
    }
  }

  /* Restoring */

  /** Put the settings of a backup file back. */
  public static Result apply(Context context, String json)
  {
    Result r = new Result();
    if (json == null || json.trim().isEmpty())
    {
      r.error = "empty";
      return r;
    }
    JSONObject root;
    try
    {
      root = new JSONObject(json.trim());
    }
    catch (Exception e)
    {
      r.error = "json";
      return r;
    }
    JSONObject settings = root.optJSONObject("settings");
    if (settings == null)
    {
      // A bare list of settings is accepted, a file that announces itself as a
      // backup but has no settings is refused.
      if (root.opt("app") != null || root.opt("format") != null)
      {
        r.error = "json";
        return r;
      }
      settings = root;
    }
    Map<String, ?> existing = prefs(context).getAll();
    SharedPreferences.Editor editor = prefs(context).edit();
    Iterator<String> keys = settings.keys();
    while (keys.hasNext())
    {
      String key = keys.next();
      if (skipped(key))
      {
        r.skipped++;
        continue;
      }
      Object value = settings.opt(key);
      Object current = existing.get(key);
      if (!compatible(current, value))
      {
        r.skipped++;
        continue;
      }
      if (value instanceof Boolean)
        editor.putBoolean(key, ((Boolean)value).booleanValue());
      else if (value instanceof Number)
      {
        Number n = (Number)value;
        if (current instanceof Integer)
          editor.putInt(key, n.intValue());
        else if (current instanceof Long)
          editor.putLong(key, n.longValue());
        else if (current instanceof Float)
          editor.putFloat(key, n.floatValue());
        else if (n.doubleValue() == Math.rint(n.doubleValue()))
          editor.putInt(key, n.intValue());
        else
          editor.putFloat(key, n.floatValue());
      }
      else if (value instanceof String)
        editor.putString(key, (String)value);
      else
      {
        r.skipped++;
        continue;
      }
      r.applied++;
    }
    editor.apply();
    Log.i(TAG, "restore: applied=" + r.applied + " skipped=" + r.skipped);
    return r;
  }

  /** A setting is only written when the type matches the one already stored, so
      a broken file can't make the keyboard read a text where it expects a
      number. An unknown setting keeps the type of the file. */
  static boolean compatible(Object current, Object value)
  {
    if (value == null)
      return false;
    if (current == null)
      return value instanceof Boolean || value instanceof Number
        || value instanceof String;
    if (current instanceof Boolean)
      return value instanceof Boolean;
    if (current instanceof Integer || current instanceof Long
        || current instanceof Float)
      return value instanceof Number;
    if (current instanceof String)
      return value instanceof String;
    return false;
  }

  static boolean skipped(String key)
  {
    for (String k : NOT_BACKED_UP)
      if (k.equals(key))
        return true;
    return false;
  }

  static SharedPreferences prefs(Context context)
  {
    return DirectBootAwarePreferences.get_shared_preferences(context);
  }
}
