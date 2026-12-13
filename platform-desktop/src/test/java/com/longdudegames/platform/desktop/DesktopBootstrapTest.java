package com.longdudegames.platform.desktop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import org.junit.jupiter.api.Test;

class DesktopBootstrapTest {

  @Test
  void buildsLwjgl3ConfigurationFromDefaults() {
    DesktopLaunchConfig config = DesktopLaunchConfig.defaults("Sample Game");
    Lwjgl3ApplicationConfiguration lwjgl = DesktopBootstrap.createLwjgl3Config(config);
    assertThat(lwjgl).isNotNull();
    assertThat(config.width()).isEqualTo(1280);
    assertThat(config.height()).isEqualTo(720);
    assertThat(config.vsync()).isTrue();
  }

  @Test
  void rejectsInvalidDimensions() {
    assertThatThrownBy(() -> new DesktopLaunchConfig("Bad", 0, 720, true, 60))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
