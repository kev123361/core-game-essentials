package com.longdudegames.platform.core.settings;

import com.longdudegames.platform.core.UserDataPaths;
import java.time.Clock;
import java.util.Objects;

/**
 * Pre-window settings reader invoked by the desktop launcher before creating the LWJGL3 window
 * (avoiding a visible resize flash at boot).
 */
public final class SettingsBootstrap {

  private SettingsBootstrap() {}

  /** Validated display settings extracted from disk (or defaults) prior to GL initialization. */
  public record DisplaySettingsSnapshot(
      WindowMode windowMode,
      int monitorIndex,
      Resolution resolution,
      boolean vsync,
      int fpsCap,
      float uiScale,
      SettingsLoadResult loadResult) {}

  public static DisplaySettingsSnapshot readDisplaySettings(UserDataPaths paths) {
    Objects.requireNonNull(paths, "paths");
    SettingsStore store = new SettingsStore(paths.settingsFile(), Clock.systemUTC(), null);
    store.register(PlatformSettings.DISPLAY_WINDOW_MODE);
    store.register(PlatformSettings.DISPLAY_MONITOR);
    store.register(PlatformSettings.DISPLAY_RESOLUTION);
    store.register(PlatformSettings.DISPLAY_VSYNC);
    store.register(PlatformSettings.DISPLAY_FPS_CAP);
    store.register(PlatformSettings.DISPLAY_UI_SCALE);

    SettingsLoadResult result = store.load();
    return new DisplaySettingsSnapshot(
        store.get(PlatformSettings.DISPLAY_WINDOW_MODE),
        store.get(PlatformSettings.DISPLAY_MONITOR),
        store.get(PlatformSettings.DISPLAY_RESOLUTION),
        store.get(PlatformSettings.DISPLAY_VSYNC),
        store.get(PlatformSettings.DISPLAY_FPS_CAP),
        store.get(PlatformSettings.DISPLAY_UI_SCALE),
        result);
  }
}
