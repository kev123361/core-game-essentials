package com.longdudegames.platform.gdx.display;

import com.longdudegames.platform.core.Service;
import com.longdudegames.platform.core.settings.DisplayChangeConfirmation;
import com.longdudegames.platform.core.settings.PlatformSettings;
import com.longdudegames.platform.core.settings.Resolution;
import com.longdudegames.platform.core.settings.SettingsSnapshot;
import com.longdudegames.platform.core.settings.SettingsStore;
import com.longdudegames.platform.core.settings.WindowMode;
import java.time.Clock;
import java.util.List;
import java.util.Objects;

/**
 * Coordinates monitor enumeration, runtime display-mode switching (windowed, borderless,
 * fullscreen), Steam Deck Gamescope overrides, UI scaling, and 15-second revert confirmation.
 */
public final class DisplayService implements Service {
  public static final float REFERENCE_HEIGHT = 1080f;
  public static final float MIN_UI_SCALE = 0.75f;
  public static final float MAX_UI_SCALE = 2.0f;

  private final SettingsStore settings;
  private final DisplayBackend backend;
  private final DisplayChangeConfirmation confirmation;
  private final boolean steamDeck;

  public DisplayService(
      SettingsStore settings, DisplayBackend backend, Clock clock, boolean steamDeck) {
    this.settings = Objects.requireNonNull(settings, "settings");
    this.backend = Objects.requireNonNull(backend, "backend");
    this.confirmation = new DisplayChangeConfirmation(Objects.requireNonNull(clock, "clock"));
    this.steamDeck = steamDeck;
  }

  public boolean isSteamDeck() {
    return steamDeck;
  }

  public DisplayChangeConfirmation confirmation() {
    return confirmation;
  }

  public List<MonitorInfo> monitors() {
    return backend.monitors();
  }

  public MonitorInfo monitor(int index) {
    List<MonitorInfo> all = backend.monitors();
    if (all.isEmpty()) {
      return new MonitorInfo(
          0, "Primary", 0, 0, new Resolution(1920, 1080), List.of(new Resolution(1920, 1080)));
    }
    int clamped = Math.max(0, Math.min(all.size() - 1, index));
    return all.get(clamped);
  }

  public List<Resolution> availableResolutions(int monitorIndex) {
    return monitor(monitorIndex).supportedResolutions();
  }

  /** Applies all display settings currently committed in {@link SettingsStore}. */
  public void applyFromSettings() {
    boolean vsync = settings.get(PlatformSettings.DISPLAY_VSYNC);
    int fpsCap = settings.get(PlatformSettings.DISPLAY_FPS_CAP);
    backend.setVsync(vsync);
    backend.setForegroundFps(fpsCap);

    MonitorInfo targetMonitor = monitor(settings.get(PlatformSettings.DISPLAY_MONITOR));
    if (steamDeck) {
      // Under Gamescope on Steam Deck, always stay fullscreen at native resolution.
      backend.setFullscreen(targetMonitor, targetMonitor.nativeResolution());
      return;
    }

    WindowMode mode = settings.get(PlatformSettings.DISPLAY_WINDOW_MODE);
    Resolution resolution = settings.get(PlatformSettings.DISPLAY_RESOLUTION);
    switch (mode) {
      case WINDOWED -> backend.setWindowed(resolution);
      case BORDERLESS -> backend.setBorderless(targetMonitor);
      case FULLSCREEN -> backend.setFullscreen(targetMonitor, resolution);
    }
  }

  /**
   * Applies committed display settings and starts the 15-second confirmation countdown (no-op for
   * confirmation on Steam Deck where mode/resolution options are hidden).
   */
  public void applyWithConfirmation(SettingsSnapshot previousSnapshot) {
    Objects.requireNonNull(previousSnapshot, "previousSnapshot");
    applyFromSettings();
    if (!steamDeck) {
      confirmation.begin(
          previousSnapshot,
          prev -> {
            settings.restore(prev);
            applyFromSettings();
          });
    }
  }

  /** Advances the revert countdown; returns {@code true} if an automatic revert occurred. */
  public boolean tick() {
    return confirmation.tick();
  }

  /**
   * Computes effective UI scale from the current viewport dimensions and user {@code
   * display.ui_scale} setting, clamped to {@code [0.75, 2.0]}.
   */
  public float effectiveUiScale(int viewportWidth, int viewportHeight) {
    float userScale = settings.get(PlatformSettings.DISPLAY_UI_SCALE);
    return computeUiScale(viewportWidth, viewportHeight, userScale);
  }

  public static float computeUiScale(int viewportWidth, int viewportHeight, float userScale) {
    if (viewportWidth <= 0 || viewportHeight <= 0) {
      return clampScale(userScale);
    }
    float autoBase = Math.max(0.75f, Math.min(2.0f, viewportHeight / REFERENCE_HEIGHT));
    return clampScale(autoBase * userScale);
  }

  private static float clampScale(float scale) {
    if (!Float.isFinite(scale)) {
      return 1.0f;
    }
    return Math.max(MIN_UI_SCALE, Math.min(MAX_UI_SCALE, scale));
  }
}
