package com.longdudegames.platform.gdx.input;

/** Active input device family used for button prompts and cursor auto-hide. */
public enum InputDeviceType {
  KEYBOARD_MOUSE,
  XBOX,
  PLAYSTATION,
  SWITCH,
  STEAM_DECK,
  GENERIC_GAMEPAD;

  public boolean isGamepad() {
    return this != KEYBOARD_MOUSE;
  }
}
