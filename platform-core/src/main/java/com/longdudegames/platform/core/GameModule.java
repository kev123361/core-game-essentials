package com.longdudegames.platform.core;

/** Entry point implemented by games plugging into Core Game Essentials. */
public interface GameModule {

  /** Stable lowercase identifier used for save directories and namespaces (e.g. "hexalite"). */
  String id();

  /** Human-readable title displayed in the window title bar and menus. */
  String displayName();
}
