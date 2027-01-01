package juloo.keyboard2;

import android.content.Context;
import android.content.res.Configuration;
import java.util.Locale;

/**
 * The app speaks Arabic: its own context is always configured for Arabic, so
 * every screen and panel shows Arabic whatever the phone's language is.
 */
public final class AppLocale
{
  public static final Locale ARABIC = new Locale("ar");

  private AppLocale() {}

  public static Context wrap(Context base)
  {
    Configuration config = new Configuration(base.getResources().getConfiguration());
    config.setLocale(ARABIC);
    config.setLayoutDirection(ARABIC);
    return base.createConfigurationContext(config);
  }
}
