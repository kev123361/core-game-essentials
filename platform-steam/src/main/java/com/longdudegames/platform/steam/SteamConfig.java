package com.longdudegames.platform.steam;

/** Configuration for Steamworks initialization. */
public record SteamConfig(int appId, boolean restartAppIfNecessary) {

  public static final int SPACEWAR_TEST_APP_ID = 480;

  public SteamConfig {
    if (appId <= 0) {
      throw new IllegalArgumentException("Steam appId must be positive");
    }
  }

  public static SteamConfig developmentDefaults() {
    return new SteamConfig(SPACEWAR_TEST_APP_ID, false);
  }
}
