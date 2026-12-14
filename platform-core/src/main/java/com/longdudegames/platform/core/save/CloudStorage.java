package com.longdudegames.platform.core.save;

import com.longdudegames.platform.core.Service;

/**
 * Cloud sync hook. In v0.1 Steam Auto-Cloud handles synchronization declaratively using the
 * directory layout in {@code docs/steam-setup.md}, so {@link NoopCloudStorage} is the default.
 */
public interface CloudStorage extends Service {

  boolean isEnabled();

  /** Default no-op implementation used when Steam Auto-Cloud or local-only mode is active. */
  final class NoopCloudStorage implements CloudStorage {
    @Override
    public boolean isEnabled() {
      return false;
    }
  }
}
