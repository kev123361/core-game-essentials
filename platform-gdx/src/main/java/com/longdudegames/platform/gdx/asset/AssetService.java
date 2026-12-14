package com.longdudegames.platform.gdx.asset;

import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.utils.Disposable;
import com.longdudegames.platform.core.Service;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Lazy wrapper around libGDX {@link AssetManager} supporting async loading progress and safe unit
 * testing without a GL context.
 */
public final class AssetService implements Service, Disposable {
  private final Supplier<AssetManager> managerFactory;
  private AssetManager manager;

  public AssetService() {
    this(AssetManager::new);
  }

  public AssetService(Supplier<AssetManager> managerFactory) {
    this.managerFactory = Objects.requireNonNull(managerFactory, "managerFactory");
  }

  public <T> void load(String fileName, Class<T> type) {
    ensureManager().load(fileName, type);
  }

  /** Advances asynchronous loading; returns {@code true} once all queued assets are loaded. */
  public boolean update() {
    return manager == null || manager.update();
  }

  public boolean update(int millis) {
    return manager == null || manager.update(millis);
  }

  public float progress() {
    return manager == null ? 1.0f : manager.getProgress();
  }

  public void finishLoading() {
    if (manager != null) {
      manager.finishLoading();
    }
  }

  public boolean isLoaded(String fileName) {
    return manager != null && manager.isLoaded(fileName);
  }

  public <T> T get(String fileName, Class<T> type) {
    return ensureManager().get(fileName, type);
  }

  public void unload(String fileName) {
    if (manager != null && manager.isLoaded(fileName)) {
      manager.unload(fileName);
    }
  }

  @Override
  public void dispose() {
    if (manager != null) {
      manager.dispose();
      manager = null;
    }
  }

  private AssetManager ensureManager() {
    if (manager == null) {
      manager = Objects.requireNonNull(managerFactory.get(), "AssetManager factory returned null");
    }
    return manager;
  }
}
