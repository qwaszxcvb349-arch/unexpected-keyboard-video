package juloo.keyboard2;

import android.content.Context;
import android.view.KeyEvent;
import android.view.inputmethod.InputConnection;

/**
 * Moving the cursor by dragging on the space bar.
 *
 * The keyboard hands every drag movement to [drag] while the finger stays on
 * the space bar, and commits a space only when the finger is lifted without
 * having moved the cursor ([moved]).
 *
 * One character every [STEP_DP] of travel, so a short drag moves one or two
 * characters and a long drag crosses a line.
 */
public final class SpaceCursor
{
  public static final String KEY_ENABLED = "space_cursor_drag";

  private static final float STEP_DP = 7.f;
  /** How much text is read to know where the cursor is. */
  private static final int LOOK = 2000;

  private final float _density;

  private boolean _active;
  private boolean _moved;
  private float _pending;
  private int _position;
  private int _length;

  public SpaceCursor(Context context)
  {
    this(context.getResources().getDisplayMetrics().density);
  }

  public SpaceCursor(float density)
  {
    _density = density;
  }

  /** The finger touched the space bar: remember where the cursor is. */
  public void start(InputConnection conn)
  {
    _active = true;
    _moved = false;
    _pending = 0.f;
    _position = 0;
    _length = 0;
    if (conn == null)
      return;
    CharSequence before = conn.getTextBeforeCursor(LOOK, 0);
    CharSequence after = conn.getTextAfterCursor(LOOK, 0);
    _position = before == null ? 0 : before.length();
    _length = _position + (after == null ? 0 : after.length());
  }

  public boolean active()
  {
    return _active;
  }

  /** Whether this touch moved the cursor, so no space should be typed. */
  public boolean moved()
  {
    return _moved;
  }

  public void stop()
  {
    _active = false;
    _pending = 0.f;
  }

  /**
   * [dx] is the movement since the last call, in pixels. Returns whether the
   * cursor moved, so the keyboard can leave the space out.
   */
  public boolean drag(InputConnection conn, float dx)
  {
    if (!_active || conn == null)
      return _moved;
    _pending += dx / _density;
    int steps = (int)(_pending / STEP_DP);
    if (steps == 0)
      return _moved;
    _pending -= steps * STEP_DP;
    int target = Math.max(0, Math.min(_length, _position + steps));
    if (target == _position)
      return _moved;
    boolean done = false;
    try
    {
      done = conn.setSelection(target, target);
    }
    catch (Exception e)
    {
      Logs.exn("SpaceCursor.drag()", e);
    }
    if (!done)
      done = send_arrows(conn, target - _position);
    if (done)
    {
      _position = target;
      _moved = true;
    }
    return _moved;
  }

  /** Editors that ignore [setSelection] still take arrow keys. */
  private boolean send_arrows(InputConnection conn, int steps)
  {
    int key = steps > 0 ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT;
    boolean sent = false;
    for (int i = 0; i < Math.abs(steps); i++)
    {
      if (!conn.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key)))
        break;
      conn.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, key));
      sent = true;
    }
    return sent;
  }
}
