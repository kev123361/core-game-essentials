package com.longdudegames.platform.gdx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.longdudegames.platform.core.GameModule;
import com.longdudegames.platform.core.UserDataPaths;
import com.longdudegames.platform.core.platform.NoopPlatformServices;
import com.longdudegames.platform.core.settings.PlatformSettings;
import com.longdudegames.platform.core.settings.SettingsLoadResult;
import com.longdudegames.platform.testkit.TestPlatform;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlatformApplicationTest {

  @AfterEach
  void resetGdxGlobals() {
    Gdx.gl = null;
    Gdx.app = null;
  }

  @Test
  void smokeTestBootsEvenWithCorruptSettingsAndFlushesOnDispose(@TempDir Path tempDir)
      throws IOException {
    Gdx.gl = mock(GL20.class);
    Gdx.app = mock(Application.class);

    UserDataPaths paths = UserDataPaths.fromRoot(tempDir);
    paths.ensureDirectoriesExist();
    Files.writeString(paths.settingsFile(), "{corrupt json");

    GameModule module =
        new GameModule() {
          @Override
          public String id() {
            return "test-game";
          }

          @Override
          public String displayName() {
            return "Test Game";
          }
        };

    PlatformApplication app =
        new PlatformApplication(
            module, paths, new NoopPlatformServices(), TestPlatform.defaultClock(), true, null);
    app.create();
    assertThat(app.settingsLoadResult()).isEqualTo(SettingsLoadResult.USED_DEFAULTS_CORRUPT);

    app.settingsStore().set(PlatformSettings.AUDIO_MASTER, 0.35f);
    app.render();

    verify(Gdx.gl).glClear(GL20.GL_COLOR_BUFFER_BIT);
    verify(Gdx.app).exit();

    app.dispose();
    assertThat(Files.readString(paths.settingsFile())).contains("0.35");
  }
}
