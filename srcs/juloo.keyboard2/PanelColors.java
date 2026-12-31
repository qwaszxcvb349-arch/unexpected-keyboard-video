package juloo.keyboard2;

import android.content.Context;
import android.view.ContextThemeWrapper;

/**
 * Colours for the panels, taken from the keyboard theme in use so a panel is
 * always readable whatever theme is selected.
 */
public final class PanelColors
{
  private PanelColors() {}

  private static Theme theme(Context context)
  {
    Context themed = new ContextThemeWrapper(context,
        Config.globalConfig().theme);
    return new Theme(themed, null);
  }

  /** Whether [color] is a light colour, judged on its brightness. */
  private static boolean is_light(int color)
  {
    double l = 0.2126 * android.graphics.Color.red(color)
      + 0.7152 * android.graphics.Color.green(color)
      + 0.0722 * android.graphics.Color.blue(color);
    return l > 140;
  }

  /**
   * Colour of the text in a panel. It is chosen from the panel background so
   * the text stays readable whatever the theme does.
   */
  public static int label(Context context)
  {
    return is_light(background(context)) ? 0xff12161c : 0xffeef1f5;
  }

  /** Colour of the cards behind the panel rows. */
  public static int card(Context context)
  {
    return theme(context).colorKey;
  }

  /** Colour of the panel background. */
  public static int background(Context context)
  {
    return theme(context).keyboardGradientEnd;
  }

  /** A dimmed label, for hints and disabled entries. */
  public static int dim(Context context)
  {
    int c = label(context);
    return android.graphics.Color.argb(150,
        android.graphics.Color.red(c), android.graphics.Color.green(c),
        android.graphics.Color.blue(c));
  }
}
