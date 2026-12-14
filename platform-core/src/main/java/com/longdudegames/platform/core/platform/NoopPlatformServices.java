package com.longdudegames.platform.core.platform;

import com.longdudegames.platform.core.save.CloudStorage;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/** Local/offline {@link PlatformServices} used in development, CI, and non-Steam builds. */
public final class NoopPlatformServices implements PlatformServices {
  private final boolean steamDeck;
  private final CloudStorage cloud = new CloudStorage.NoopCloudStorage();
  private final Achievements achievements = new Achievements.NoopAchievements();

  public NoopPlatformServices() {
    this(detectSteamDeckFromEnv(System.getenv()));
  }

  public NoopPlatformServices(boolean steamDeck) {
    this.steamDeck = steamDeck;
  }

  /** Heuristic detecting Steam Deck / Gamescope even when Steamworks is not loaded. */
  public static boolean detectSteamDeckFromEnv(Map<String, String> env) {
    if (env == null) {
      return false;
    }
    return "1".equals(env.get("SteamDeck"))
        || "1".equals(env.get("STEAM_DECK"))
        || (env.get("GAMESCOPE_WAYLAND_DISPLAY") != null
            && !env.get("GAMESCOPE_WAYLAND_DISPLAY").isBlank());
  }

  @Override
  public boolean restartAppIfNecessary() {
    return false;
  }

  @Override
  public boolean init() {
    return false;
  }

  @Override
  public void runCallbacks() {}

  @Override
  public boolean isSteamRunning() {
    return false;
  }

  @Override
  public boolean isSteamDeck() {
    return steamDeck;
  }

  @Override
  public boolean isOverlayActive() {
    return false;
  }

  @Override
  public String userName() {
    return System.getProperty("user.name", "Player");
  }

  @Override
  public Optional<String> activeControllerTypeHint() {
    return steamDeck ? Optional.of("STEAM_DECK") : Optional.empty();
  }

  @Override
  public boolean showOnScreenKeyboard(
      int x, int y, int width, int height, Consumer<Boolean> onDismissed) {
    return false;
  }

  @Override
  public CloudStorage cloud() {
    return cloud;
  }

  @Override
  public Achievements achievements() {
    return achievements;
  }

  @Override
  public void shutdown() {}
}
