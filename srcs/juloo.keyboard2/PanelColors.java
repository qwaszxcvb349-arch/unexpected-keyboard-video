package juloo.keyboard2;

import android.content.Context;

/**
 * The panels always use the app's own dark card style: dark background, light
 * text. It stays readable whatever keyboard theme is selected, and it is the
 * identity of the app.
 */
public final class PanelColors
{
  public static final int BACKGROUND = 0xff11151b;
  public static final int CARD = 0xff232b36;
  public static final int CARD_SELECTED = 0xff3ec6b0;
  public static final int TEXT = 0xffeef1f5;
  public static final int TEXT_ON_ACCENT = 0xff0d1116;

  private PanelColors() {}

  public static int label(Context context)
  {
    return TEXT;
  }

  public static int card(Context context)
  {
    return CARD;
  }

  public static int background(Context context)
  {
    return BACKGROUND;
  }

  public static int dim(Context context)
  {
    return 0xff9aa3ae;
  }
}
