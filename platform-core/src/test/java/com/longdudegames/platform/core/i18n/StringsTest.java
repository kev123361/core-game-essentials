package com.longdudegames.platform.core.i18n;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class StringsTest {

  @Test
  void loadsDefaultEnglishStringsAndFormatsPlaceholders() {
    Strings strings = Strings.loadDefault();

    assertThat(strings.has("menu.continue")).isTrue();
    assertThat(strings.get("menu.continue")).isEqualTo("Continue");
    assertThat(strings.format("settings.display.confirm_message", 15))
        .isEqualTo("Reverting to previous settings in 15s.");
  }

  @Test
  void returnsBangWrappedKeyWhenMissingAndSupportsOverrides() throws IOException {
    Strings strings = Strings.loadDefault();

    assertThat(strings.has("game.custom_title")).isFalse();
    assertThat(strings.get("game.custom_title")).isEqualTo("!game.custom_title!");
    assertThat(strings.format("game.custom_title", 1)).isEqualTo("!game.custom_title!");

    String gameProps = "game.custom_title=Hexalite\nmenu.new_game=Start Run\n";
    strings.load(new ByteArrayInputStream(gameProps.getBytes(StandardCharsets.UTF_8)));

    assertThat(strings.get("game.custom_title")).isEqualTo("Hexalite");
    assertThat(strings.get("menu.new_game")).isEqualTo("Start Run");
  }
}
