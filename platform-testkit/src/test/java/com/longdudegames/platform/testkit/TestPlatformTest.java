package com.longdudegames.platform.testkit;

import static org.assertj.core.api.Assertions.assertThat;

import com.longdudegames.platform.core.GameModule;
import com.longdudegames.platform.core.PlatformContext;
import com.longdudegames.platform.core.QueuedMainThreadExecutor;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TestPlatformTest {

  @Test
  void createsIsolatedContextInTempDir(@TempDir Path tempDir) {
    GameModule module =
        new GameModule() {
          @Override
          public String id() {
            return "test";
          }

          @Override
          public String displayName() {
            return "Test";
          }
        };
    FakeClock clock = TestPlatform.defaultClock();
    QueuedMainThreadExecutor mainThread = new QueuedMainThreadExecutor();

    PlatformContext ctx = TestPlatform.createContext(module, tempDir, clock, mainThread);

    assertThat(ctx.paths().configDir()).startsWithRaw(tempDir);
    assertThat(ctx.clock()).isSameAs(clock);
    assertThat(ctx.strings().get("menu.settings")).isEqualTo("Settings");
  }
}
