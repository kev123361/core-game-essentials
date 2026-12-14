package com.longdudegames.platform.core.settings;

/** Outcome of loading settings from disk. */
public enum SettingsLoadResult {
  /** Primary {@code settings.json} loaded cleanly. */
  LOADED_PRIMARY,
  /** Primary file was corrupt or unreadable; recovered from {@code settings.json.bak}. */
  RECOVERED_FROM_BACKUP,
  /** Neither primary nor backup existed (first launch); defaults applied. */
  USED_DEFAULTS_NEW_FILE,
  /** Both primary and backup (if present) were corrupt/unreadable; defaults applied. */
  USED_DEFAULTS_CORRUPT
}
