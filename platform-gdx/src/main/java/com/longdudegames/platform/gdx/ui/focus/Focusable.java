package com.longdudegames.platform.gdx.ui.focus;

import com.badlogic.gdx.scenes.scene2d.Actor;

/** Implemented by Scene2D widgets that participate in keyboard/gamepad focus navigation. */
public interface Focusable {

  Actor asActor();

  boolean isFocusEnabled();

  void setFocused(boolean focused);

  /** Invoked on Enter / A / primary click. */
  void onActivate();

  /**
   * Invoked on Left/Right directional input while focused (for sliders and choice pickers). Return
   * {@code true} if the widget consumed the direction instead of moving focus.
   */
  default boolean onAdjust(Direction direction) {
    return false;
  }
}
