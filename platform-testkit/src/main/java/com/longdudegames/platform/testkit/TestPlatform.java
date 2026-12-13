package com.longdudegames.platform.testkit;

import com.longdudegames.platform.core.GameModule;
import com.longdudegames.platform.core.PlatformContext;
import com.longdudegames.platform.core.QueuedMainThreadExecutor;
import com.longdudegames.platform.core.ServiceRegistry;
import com.longdudegames.platform.core.UserDataPaths;
import com.longdudegames.platform.core.event.EventBus;
import com.longdudegames.platform.core.i18n.Strings;
import com.longdudegames.platform.core.registry.Registries;
import java.nio.file.Path;
import java.time.Instant;

/** Factory helpers for building isolated {@link PlatformContext} instances in tests. */
public final class TestPlatform {

  private TestPlatform() {}

  public static UserDataPaths pathsIn(Path tempDir) {
    return UserDataPaths.fromRoot(tempDir);
  }

  public static PlatformContext createContext(
      GameModule module, Path tempDir, FakeClock clock, QueuedMainThreadExecutor mainThread) {
    return new PlatformContext(
        module,
        pathsIn(tempDir),
        clock,
        mainThread,
        new EventBus(),
        new ServiceRegistry(),
        new Registries(),
        Strings.loadDefault());
  }

  public static FakeClock defaultClock() {
    return new FakeClock(Instant.parse("2026-12-13T12:00:00Z"));
  }
}
