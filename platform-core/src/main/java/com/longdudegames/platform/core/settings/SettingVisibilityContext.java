package com.longdudegames.platform.core.settings;

/**
 * Runtime environment flags evaluated by {@link
 * SettingDefinition#isVisible(SettingVisibilityContext)}.
 */
public record SettingVisibilityContext(boolean steamDeck, boolean steamRunning) {

  public static final SettingVisibilityContext DESKTOP = new SettingVisibilityContext(false, false);
  public static final SettingVisibilityContext STEAM_DECK =
      new SettingVisibilityContext(true, true);
}
