package com.longdudegames.platform.steam;

import static org.assertj.core.api.Assertions.assertThat;

import com.codedisaster.steamworks.SteamController;
import com.codedisaster.steamworks.SteamLibraryLoader;
import com.longdudegames.platform.core.OperatingSystem;
import org.junit.jupiter.api.Test;

class SteamPlatformServicesTest {

  @Test
  void mapsSteamControllerInputTypesAndFallsBackToSteamDeck() {
    assertThat(SteamInputTypeMapper.toDeviceHint(SteamController.InputType.PS5Controller, false))
        .contains("PLAYSTATION");
    assertThat(
            SteamInputTypeMapper.toDeviceHint(SteamController.InputType.SwitchProController, false))
        .contains("SWITCH");
    assertThat(
            SteamInputTypeMapper.toDeviceHint(SteamController.InputType.XBoxOneController, false))
        .contains("XBOX");
    // Steam Deck reports Unknown on legacy ISteamController enum -> Deck flag resolves it.
    assertThat(SteamInputTypeMapper.toDeviceHint(SteamController.InputType.Unknown, true))
        .contains("STEAM_DECK");
    assertThat(SteamInputTypeMapper.toDeviceHint(SteamController.InputType.Unknown, false))
        .isEmpty();
  }

  @Test
  void resolvesNativeLibraryNamesPerOs() {
    assertThat(BundledSteamLibraryLoader.resolveResourceName("steam_api", OperatingSystem.WINDOWS))
        .isEqualTo("steam_api64.dll");
    assertThat(BundledSteamLibraryLoader.resolveResourceName("steam_api", OperatingSystem.LINUX))
        .isEqualTo("libsteam_api.so");
    assertThat(BundledSteamLibraryLoader.resolveResourceName("steam_api", OperatingSystem.MACOS))
        .isNull();
  }

  @Test
  void degradesGracefullyWhenSteamNativeLibrariesUnavailable() {
    SteamLibraryLoader failingLoader =
        new SteamLibraryLoader() {
          @Override
          public boolean loadLibrary(String libraryName) {
            return false;
          }
        };

    SteamPlatformServices services =
        new SteamPlatformServices(SteamConfig.developmentDefaults(), failingLoader);

    assertThat(services.restartAppIfNecessary()).isFalse();
    assertThat(services.init()).isFalse();
    assertThat(services.isSteamRunning()).isFalse();
    assertThat(services.showOnScreenKeyboard(0, 0, 100, 30, dismissed -> {})).isFalse();

    services.achievements().unlock("ACH_FIRST_WIN");
    assertThat(services.achievements().isUnlocked("ACH_FIRST_WIN")).isTrue();
    services.runCallbacks();
    services.shutdown();
  }
}
