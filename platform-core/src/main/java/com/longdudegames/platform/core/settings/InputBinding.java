package com.longdudegames.platform.core.settings;

/**
 * Engine-agnostic key/gamepad binding stored in settings for a named action. Empty strings mean
 * unbound for that device family.
 */
public record InputBinding(String keyboard, String gamepad) {

  public static final InputBinding UNBOUND = new InputBinding("", "");

  public InputBinding {
    keyboard = keyboard == null ? "" : keyboard.trim();
    gamepad = gamepad == null ? "" : gamepad.trim();
  }

  public boolean hasKeyboard() {
    return !keyboard.isEmpty();
  }

  public boolean hasGamepad() {
    return !gamepad.isEmpty();
  }
}
