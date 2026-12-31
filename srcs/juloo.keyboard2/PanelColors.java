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

  /** Colour of the text in a panel. */
  public static int label(Context context)
  {
    return theme(context).labelColor;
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
    return theme(context).secondaryLabelColor;
  }
}
