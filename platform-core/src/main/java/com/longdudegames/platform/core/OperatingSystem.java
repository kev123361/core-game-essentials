package com.longdudegames.platform.core;

import java.util.Locale;

/** Operating system classification used for user-data paths and OS-specific file semantics. */
public enum OperatingSystem {
  WINDOWS,
  LINUX,
  MACOS,
  OTHER;

  public static OperatingSystem detect() {
    return fromOsName(System.getProperty("os.name", ""));
  }

  public static OperatingSystem fromOsName(String osName) {
    if (osName == null) {
      return OTHER;
    }
    String lower = osName.toLowerCase(Locale.ROOT);
    if (lower.contains("win")) {
      return WINDOWS;
    }
    if (lower.contains("nux") || lower.contains("nix") || lower.contains("aix")) {
      return LINUX;
    }
    if (lower.contains("mac") || lower.contains("darwin")) {
      return MACOS;
    }
    return OTHER;
  }
}
