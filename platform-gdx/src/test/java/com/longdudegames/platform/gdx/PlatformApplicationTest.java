package com.longdudegames.platform.gdx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.longdudegames.platform.core.GameModule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class PlatformApplicationTest {

  @AfterEach
  void resetGdxGlobals() {
    Gdx.gl = null;
    Gdx.app = null;
  }

  @Test
  void smokeTestExitsAfterFirstRenderFrame() {
    Gdx.gl = mock(GL20.class);
    Gdx.app = mock(Application.class);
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

    PlatformApplication app = new PlatformApplication(module, true);
    app.create();
    app.render();

    assertThat(app.gameModule().id()).isEqualTo("test-game");
    verify(Gdx.gl).glClear(GL20.GL_COLOR_BUFFER_BIT);
    verify(Gdx.app).exit();
  }
}
