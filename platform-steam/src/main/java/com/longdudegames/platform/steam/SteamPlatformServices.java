package com.longdudegames.platform.steam;

import com.codedisaster.steamworks.SteamAPI;
import com.codedisaster.steamworks.SteamController;
import com.codedisaster.steamworks.SteamControllerHandle;
import com.codedisaster.steamworks.SteamFriends;
import com.codedisaster.steamworks.SteamFriendsCallback;
import com.codedisaster.steamworks.SteamLibraryLoader;
import com.codedisaster.steamworks.SteamUserStats;
import com.codedisaster.steamworks.SteamUserStatsCallback;
import com.codedisaster.steamworks.SteamUtils;
import com.codedisaster.steamworks.SteamUtilsCallback;
import com.longdudegames.platform.core.platform.Achievements;
import com.longdudegames.platform.core.platform.NoopPlatformServices;
import com.longdudegames.platform.core.platform.PlatformServices;
import com.longdudegames.platform.core.save.CloudStorage;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Steamworks implementation of {@link PlatformServices} using {@code steamworks4j} (Path A: gamepad
 * emulation + controller device-type query + Steam Deck detection + floating keyboard + overlay
 * tracking + Auto-Cloud directory layout).
 *
 * <p>Degrades gracefully when the Steam client is absent (local development / CI runs).
 */
public final class SteamPlatformServices implements PlatformServices {
  private static final Logger LOG = LoggerFactory.getLogger(SteamPlatformServices.class);

  private final SteamConfig config;
  private final SteamLibraryLoader libraryLoader;
  private final CloudStorage cloud = new CloudStorage.NoopCloudStorage();
  private final SteamAchievements achievements = new SteamAchievements();
  private final SteamControllerHandle[] controllerHandles =
      new SteamControllerHandle[SteamController.STEAM_CONTROLLER_MAX_COUNT];

  private boolean librariesLoaded;
  private boolean initialized;
  private boolean steamDeck;
  private volatile boolean overlayActive;
  private volatile Consumer<Boolean> pendingKeyboardCallback;

  private SteamUtils steamUtils;
  private SteamFriends steamFriends;
  private SteamController steamController;
  private SteamUserStats steamUserStats;

  public SteamPlatformServices(SteamConfig config) {
    this(config, new BundledSteamLibraryLoader());
  }

  public SteamPlatformServices(SteamConfig config, SteamLibraryLoader libraryLoader) {
    this.config = Objects.requireNonNull(config, "config");
    this.libraryLoader = Objects.requireNonNull(libraryLoader, "libraryLoader");
    this.steamDeck = NoopPlatformServices.detectSteamDeckFromEnv(System.getenv());
  }

  @Override
  public boolean restartAppIfNecessary() {
    if (!config.restartAppIfNecessary()) {
      return false;
    }
    if (!ensureLibrariesLoaded()) {
      return false;
    }
    try {
      return SteamAPI.restartAppIfNecessary(config.appId());
    } catch (Throwable t) {
      LOG.warn("SteamAPI.restartAppIfNecessary failed: {}", t.getMessage());
      return false;
    }
  }

  @Override
  public boolean init() {
    if (initialized) {
      return true;
    }
    if (!ensureLibrariesLoaded()) {
      LOG.info("Steamworks native libraries unavailable; continuing in offline mode.");
      return false;
    }
    try {
      if (!SteamAPI.init()) {
        LOG.info("Steam client not running; continuing in offline mode.");
        return false;
      }
      steamUtils =
          new SteamUtils(
              new SteamUtilsCallback() {
                @Override
                public void onFloatingGamepadTextInputDismissed() {
                  Consumer<Boolean> cb = pendingKeyboardCallback;
                  pendingKeyboardCallback = null;
                  if (cb != null) {
                    cb.accept(true);
                  }
                }
              });
      steamFriends =
          new SteamFriends(
              new SteamFriendsCallback() {
                @Override
                public void onGameOverlayActivated(
                    boolean active, boolean userInitiated, int appID) {
                  overlayActive = active;
                }
              });
      steamController = new SteamController();
      steamController.init();
      steamUserStats = new SteamUserStats(new SteamUserStatsCallback() {});
      achievements.attach(steamUserStats);
      steamDeck = steamUtils.isSteamRunningOnSteamDeck() || steamDeck;
      initialized = true;
      LOG.info(
          "Steamworks initialized (appId={}, deck={}, bigPicture={})",
          config.appId(),
          steamDeck,
          steamUtils.isSteamInBigPictureMode());
      return true;
    } catch (Throwable t) {
      LOG.warn("Steamworks init failed; continuing in offline mode: {}", t.getMessage());
      shutdown();
      return false;
    }
  }

  @Override
  public void runCallbacks() {
    if (!initialized) {
      return;
    }
    try {
      SteamAPI.runCallbacks();
      if (steamController != null) {
        steamController.runFrame();
      }
    } catch (Throwable t) {
      LOG.warn("Error pumping Steam callbacks: {}", t.getMessage());
    }
  }

  @Override
  public boolean isSteamRunning() {
    return initialized && SteamAPI.isSteamRunning();
  }

  @Override
  public boolean isSteamDeck() {
    return steamDeck;
  }

  @Override
  public boolean isOverlayActive() {
    return overlayActive;
  }

  @Override
  public String userName() {
    if (initialized && steamFriends != null) {
      try {
        String name = steamFriends.getPersonaName();
        if (name != null && !name.isBlank()) {
          return name;
        }
      } catch (Throwable ignored) {
      }
    }
    return System.getProperty("user.name", "Player");
  }

  @Override
  public Optional<String> activeControllerTypeHint() {
    if (initialized && steamController != null) {
      try {
        int count = steamController.getConnectedControllers(controllerHandles);
        for (int i = 0; i < count; i++) {
          SteamControllerHandle handle = controllerHandles[i];
          if (handle != null) {
            SteamController.InputType type = steamController.getInputTypeForHandle(handle);
            Optional<String> mapped = SteamInputTypeMapper.toDeviceHint(type, steamDeck);
            if (mapped.isPresent()) {
              return mapped;
            }
          }
        }
      } catch (Throwable t) {
        LOG.debug("Unable to query SteamController input type: {}", t.getMessage());
      }
    }
    return steamDeck ? Optional.of("STEAM_DECK") : Optional.empty();
  }

  @Override
  public boolean showOnScreenKeyboard(
      int x, int y, int width, int height, Consumer<Boolean> onDismissed) {
    if (!initialized || steamUtils == null) {
      return false;
    }
    try {
      if (!steamDeck && !steamUtils.isSteamInBigPictureMode()) {
        return false;
      }
      pendingKeyboardCallback = onDismissed;
      boolean shown =
          steamUtils.showFloatingGamepadTextInput(
              SteamUtils.FloatingGamepadTextInputMode.ModeSingleLine, x, y, width, height);
      if (!shown) {
        pendingKeyboardCallback = null;
      }
      return shown;
    } catch (Throwable t) {
      pendingKeyboardCallback = null;
      LOG.warn("showFloatingGamepadTextInput failed: {}", t.getMessage());
      return false;
    }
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
  public void shutdown() {
    achievements.detach();
    if (steamController != null) {
      try {
        steamController.shutdown();
        steamController.dispose();
      } catch (Throwable ignored) {
      }
      steamController = null;
    }
    if (steamUserStats != null) {
      try {
        steamUserStats.dispose();
      } catch (Throwable ignored) {
      }
      steamUserStats = null;
    }
    if (steamFriends != null) {
      try {
        steamFriends.dispose();
      } catch (Throwable ignored) {
      }
      steamFriends = null;
    }
    if (steamUtils != null) {
      try {
        steamUtils.dispose();
      } catch (Throwable ignored) {
      }
      steamUtils = null;
    }
    if (initialized) {
      try {
        SteamAPI.shutdown();
      } catch (Throwable ignored) {
      }
      initialized = false;
    }
  }

  private boolean ensureLibrariesLoaded() {
    if (librariesLoaded) {
      return true;
    }
    try {
      librariesLoaded = SteamAPI.loadLibraries(libraryLoader);
      return librariesLoaded;
    } catch (Throwable t) {
      LOG.warn("SteamAPI.loadLibraries failed: {}", t.getMessage());
      return false;
    }
  }
}
