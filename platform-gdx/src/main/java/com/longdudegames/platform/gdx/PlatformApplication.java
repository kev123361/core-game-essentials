package com.longdudegames.platform.gdx;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.longdudegames.platform.core.GameModule;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** libGDX application shell hosting a {@link GameModule}. */
public class PlatformApplication extends ApplicationAdapter {
  private static final Logger LOG = LoggerFactory.getLogger(PlatformApplication.class);

  private final GameModule gameModule;
  private final boolean smokeTest;
  private boolean smokeTestCompleted;

  public PlatformApplication(GameModule gameModule) {
    this(gameModule, false);
  }

  public PlatformApplication(GameModule gameModule, boolean smokeTest) {
    this.gameModule = Objects.requireNonNull(gameModule, "gameModule");
    this.smokeTest = smokeTest;
  }

  public GameModule gameModule() {
    return gameModule;
  }

  public boolean isSmokeTest() {
    return smokeTest;
  }

  @Override
  public void create() {
    LOG.info("Starting {} ({})", gameModule.displayName(), gameModule.id());
  }

  @Override
  public void render() {
    Gdx.gl.glClearColor(0.08f, 0.09f, 0.12f, 1f);
    Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
    if (smokeTest && !smokeTestCompleted) {
      smokeTestCompleted = true;
      LOG.info("Smoke test frame rendered; exiting.");
      Gdx.app.exit();
    }
  }
}
