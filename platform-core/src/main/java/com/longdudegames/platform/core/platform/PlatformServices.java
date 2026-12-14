package com.longdudegames.platform.core.platform;

import com.longdudegames.platform.core.Service;
import com.longdudegames.platform.core.save.CloudStorage;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Abstraction over store/platform runtime services (Steamworks or local no-op).
 *
 * <p>{@link #restartAppIfNecessary()} and {@link #init()} are invoked by the desktop launcher
 * <em>before</em> creating the OpenGL window so overlays hook reliably.
 */
public interface PlatformServices extends Service {

  /**
   * Returns {@code true} if the platform launcher requested a relaunch (e.g. Steam), in which case
   * the process should exit immediately without opening a window.
   */
  boolean restartAppIfNecessary();

  /** Initializes platform services; returns {@code true} if connected to the store runtime. */
  boolean init();

  /** Pumps platform callbacks once per frame on the main thread. */
  void runCallbacks();

  boolean isSteamRunning();

  boolean isSteamDeck();

  boolean isOverlayActive();

  String userName();

  /**
   * Optional device-type hint from the store runtime (e.g. {@code "XBOX"}, {@code "PLAYSTATION"},
   * {@code "SWITCH"}, {@code "STEAM_DECK"}) for the most recently active controller.
   */
  Optional<String> activeControllerTypeHint();

  /**
   * Requests the floating on-screen keyboard (Steam Deck / Big Picture). Returns {@code false} if
   * unavailable so the caller can keep physical-keyboard focus.
   */
  boolean showOnScreenKeyboard(int x, int y, int width, int height, Consumer<Boolean> onDismissed);

  CloudStorage cloud();

  Achievements achievements();

  void shutdown();
}
