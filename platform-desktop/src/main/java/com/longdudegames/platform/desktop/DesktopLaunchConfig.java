package com.longdudegames.platform.desktop;

import com.longdudegames.platform.core.settings.SettingsBootstrap;
import com.longdudegames.platform.core.settings.WindowMode;
import java.util.Objects;

/** Pre-window desktop launch configuration derived from {@link SettingsBootstrap}. */
public record DesktopLaunchConfig(
    String title,
    int width,
    int height,
    WindowMode windowMode,
    boolean vsync,
    int foregroundFps,
    boolean steamDeck) {

  public DesktopLaunchConfig {
    Objects.requireNonNull(title, "title");
    Objects.requireNonNull(windowMode, "windowMode");
    if (width <= 0 || height <= 0) {
      throw new IllegalArgumentException("Window dimensions must be positive");
    }
    if (foregroundFps < 0) {
      throw new IllegalArgumentException("foregroundFps must be >= 0");
    }
  }

  public DesktopLaunchConfig(
      String title, int width, int height, boolean vsync, int foregroundFps) {
    this(title, width, height, WindowMode.WINDOWED, vsync, foregroundFps, false);
  }

  public static DesktopLaunchConfig defaults(String title) {
    return new DesktopLaunchConfig(title, 1280, 720, WindowMode.WINDOWED, true, 60, false);
  }

  public static DesktopLaunchConfig fromDisplaySettings(
      String title, SettingsBootstrap.DisplaySettingsSnapshot display, boolean steamDeck) {
    Objects.requireNonNull(display, "display");
    WindowMode effectiveMode = steamDeck ? WindowMode.FULLSCREEN : display.windowMode();
    return new DesktopLaunchConfig(
        title,
        display.resolution().width(),
        display.resolution().height(),
        effectiveMode,
        display.vsync(),
        display.fpsCap(),
        steamDeck);
  }
}
