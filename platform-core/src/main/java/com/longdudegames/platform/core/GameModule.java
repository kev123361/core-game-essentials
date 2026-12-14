package com.longdudegames.platform.core;

/** Entry point implemented by games plugging into Core Game Essentials. */
public interface GameModule {

  /** Stable lowercase identifier used for save directories and namespaces (e.g. "hexalite"). */
  String id();

  /** Human-readable title displayed in the window title bar and menus. */
  String displayName();

  /** Studio name used for OS user-data folders (defaults to Long Dude Games). */
  default String studioName() {
    return PlatformInfo.DEFAULT_STUDIO_NAME;
  }

  /** Semantic version of the game written into save envelopes and crash reports. */
  default String version() {
    return "0.1.0";
  }

  /**
   * Whether saves written by this game should be gzip-compressed (false in dev, true in release).
   */
  default boolean compressSaves() {
    return false;
  }

  /**
   * Registers game-specific settings, save sections, registries, strings, and screens with the
   * platform during startup.
   */
  default void register(PlatformContext context) {}
}
