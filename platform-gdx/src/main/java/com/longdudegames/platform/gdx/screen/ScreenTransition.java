package com.longdudegames.platform.gdx.screen;

import java.util.Objects;

/** Pure fade-out → swap → fade-in transition state machine for {@link ScreenManager}. */
public final class ScreenTransition {

  public enum Phase {
    IDLE,
    FADING_OUT,
    FADING_IN
  }

  private Phase phase = Phase.IDLE;
  private float halfDuration = 0.15f;
  private float elapsed;
  private Runnable midpointAction;

  public void start(float totalDurationSeconds, Runnable midpointAction) {
    Objects.requireNonNull(midpointAction, "midpointAction");
    if (totalDurationSeconds <= 0f) {
      midpointAction.run();
      phase = Phase.IDLE;
      elapsed = 0f;
      this.midpointAction = null;
      return;
    }
    this.halfDuration = totalDurationSeconds * 0.5f;
    this.elapsed = 0f;
    this.midpointAction = midpointAction;
    this.phase = Phase.FADING_OUT;
  }

  public void update(float deltaSeconds) {
    if (phase == Phase.IDLE || deltaSeconds <= 0f) {
      return;
    }
    elapsed += deltaSeconds;
    if (phase == Phase.FADING_OUT && elapsed >= halfDuration) {
      elapsed -= halfDuration;
      Runnable action = midpointAction;
      midpointAction = null;
      phase = Phase.FADING_IN;
      if (action != null) {
        action.run();
      }
      if (elapsed >= halfDuration) {
        phase = Phase.IDLE;
        elapsed = 0f;
      }
    } else if (phase == Phase.FADING_IN && elapsed >= halfDuration) {
      phase = Phase.IDLE;
      elapsed = 0f;
    }
  }

  public Phase phase() {
    return phase;
  }

  public boolean isActive() {
    return phase != Phase.IDLE;
  }

  /** Returns fade overlay opacity in {@code [0, 1]}. */
  public float fadeAlpha() {
    if (phase == Phase.IDLE) {
      return 0f;
    }
    float ratio = Math.min(1f, Math.max(0f, elapsed / halfDuration));
    return phase == Phase.FADING_OUT ? ratio : (1f - ratio);
  }
}
