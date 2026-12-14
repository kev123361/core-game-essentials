package com.longdudegames.platform.gdx.screen;

import com.longdudegames.platform.gdx.input.InputContext;

/** Lifecycle contract for screens and modal overlays hosted by {@link ScreenManager}. */
public interface PlatformScreen {

  default String name() {
    return getClass().getSimpleName();
  }

  default InputContext inputContext() {
    return InputContext.UI;
  }

  /**
   * When {@code true}, {@link ScreenManager} renders the screen beneath this one before rendering
   * this screen (used for pause overlays and modal dialogs).
   */
  default boolean isTransparent() {
    return false;
  }

  default void onEnter() {}

  default void onExit() {}

  default void onPause() {}

  default void onResume() {}

  default void update(float deltaSeconds) {}

  default void render(float deltaSeconds) {}

  default void resize(int width, int height) {}

  /** Invoked when the user presses Back/Escape/B. Return {@code true} if handled. */
  default boolean onBackRequested() {
    return false;
  }

  default void dispose() {}
}
