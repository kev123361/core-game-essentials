package com.longdudegames.platform.gdx.input;

/** Hold-to-repeat timer for directional menu navigation and slider adjustments. */
public final class RepeatTimer {
  public static final float DEFAULT_INITIAL_DELAY = 0.35f;
  public static final float DEFAULT_REPEAT_INTERVAL = 0.08f;

  private final float initialDelay;
  private final float repeatInterval;
  private boolean held;
  private float elapsed;
  private boolean repeating;

  public RepeatTimer() {
    this(DEFAULT_INITIAL_DELAY, DEFAULT_REPEAT_INTERVAL);
  }

  public RepeatTimer(float initialDelay, float repeatInterval) {
    this.initialDelay = initialDelay;
    this.repeatInterval = repeatInterval;
  }

  /**
   * Advances the timer given whether the input is currently held. Returns {@code true} on the
   * initial press frame and on each subsequent repeat tick.
   */
  public boolean update(boolean currentlyHeld, float deltaSeconds) {
    if (!currentlyHeld) {
      held = false;
      repeating = false;
      elapsed = 0f;
      return false;
    }
    if (!held) {
      held = true;
      repeating = false;
      elapsed = 0f;
      return true;
    }
    elapsed += Math.max(0f, deltaSeconds);
    if (!repeating) {
      if (elapsed >= initialDelay) {
        elapsed -= initialDelay;
        repeating = true;
        return true;
      }
      return false;
    }
    if (elapsed >= repeatInterval) {
      elapsed -= repeatInterval;
      return true;
    }
    return false;
  }

  public void reset() {
    held = false;
    repeating = false;
    elapsed = 0f;
  }
}
