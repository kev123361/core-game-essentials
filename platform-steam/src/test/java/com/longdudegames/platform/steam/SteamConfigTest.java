package com.longdudegames.platform.steam;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class SteamConfigTest {

  @Test
  void developmentDefaultsUseSpacewarTestAppId() {
    SteamConfig config = SteamConfig.developmentDefaults();
    assertThat(config.appId()).isEqualTo(SteamConfig.SPACEWAR_TEST_APP_ID);
    assertThat(config.restartAppIfNecessary()).isFalse();
  }

  @Test
  void rejectsNonPositiveAppId() {
    assertThatThrownBy(() -> new SteamConfig(0, false))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
