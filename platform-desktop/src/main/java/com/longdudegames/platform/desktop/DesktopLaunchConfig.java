package com.longdudegames.platform.desktop;

import java.util.Objects;

/** Pre-window desktop launch configuration. */
public record DesktopLaunchConfig(
    String title, int width, int height, boolean vsync, int foregroundFps) {

  public DesktopLaunchConfig {
    Objects.requireNonNull(title, "title");
    if (width <= 0 || height <= 0) {
      throw new IllegalArgumentException("Window dimensions must be positive");
    }
    if (foregroundFps < 0) {
      throw new IllegalArgumentException("foregroundFps must be >= 0");
    }
  }

  public static DesktopLaunchConfig defaults(String title) {
    return new DesktopLaunchConfig(title, 1280, 720, true, 60);
  }
}
