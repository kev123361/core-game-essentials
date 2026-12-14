package com.longdudegames.platform.gdx.screen;

import com.longdudegames.platform.gdx.asset.AssetService;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Reusable loading screen abstraction that advances {@link AssetService} each frame and replaces
 * itself with the next screen once loading completes.
 */
public class LoadingScreen implements PlatformScreen {
  private final AssetService assets;
  private final ScreenManager screens;
  private final Supplier<PlatformScreen> nextScreenFactory;
  private boolean completed;

  public LoadingScreen(
      AssetService assets, ScreenManager screens, Supplier<PlatformScreen> nextScreenFactory) {
    this.assets = Objects.requireNonNull(assets, "assets");
    this.screens = Objects.requireNonNull(screens, "screens");
    this.nextScreenFactory = Objects.requireNonNull(nextScreenFactory, "nextScreenFactory");
  }

  public float progress() {
    return assets.progress();
  }

  @Override
  public void update(float deltaSeconds) {
    if (completed) {
      return;
    }
    if (assets.update()) {
      completed = true;
      screens.replace(nextScreenFactory.get());
    }
  }
}
