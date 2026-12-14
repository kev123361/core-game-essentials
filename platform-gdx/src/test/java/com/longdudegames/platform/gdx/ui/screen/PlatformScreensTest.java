package com.longdudegames.platform.gdx.ui.screen;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PlatformScreensTest {

  @Test
  void formatsPlaytimeCleanlyForLoadScreen() {
    assertThat(LoadGameScreen.formatPlaytime(5)).isEqualTo("0m 05s");
    assertThat(LoadGameScreen.formatPlaytime(125)).isEqualTo("2m 05s");
    assertThat(LoadGameScreen.formatPlaytime(3665)).isEqualTo("1h 01m");
  }

  @Test
  void buildsTitleConfigWithEntries() {
    TitleConfig config =
        TitleConfig.builder("Hexalite")
            .subtitle("Strategy Roguelite")
            .versionText("v0.1.0")
            .entry("menu.continue", ctx -> false, ctx -> {})
            .entry("menu.new_game", ctx -> {})
            .build();

    assertThat(config.title()).isEqualTo("Hexalite");
    assertThat(config.entries()).hasSize(2);
    assertThat(config.confirmQuitOnBack()).isTrue();
  }
}
