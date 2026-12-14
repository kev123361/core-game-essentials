package com.longdudegames.platform.desktop;

import static org.assertj.core.api.Assertions.assertThat;

import com.longdudegames.platform.core.GameModule;
import com.longdudegames.platform.core.OperatingSystem;
import com.longdudegames.platform.core.QueuedMainThreadExecutor;
import com.longdudegames.platform.core.UserDataPaths;
import com.longdudegames.platform.core.save.SaveCodec;
import com.longdudegames.platform.core.save.SaveDocument;
import com.longdudegames.platform.core.save.SaveLoadResult;
import com.longdudegames.platform.core.save.SaveMetadata;
import com.longdudegames.platform.core.save.SaveQueue;
import com.longdudegames.platform.core.save.SaveSection;
import com.longdudegames.platform.core.save.SaveSectionRegistry;
import com.longdudegames.platform.core.save.SlotId;
import com.longdudegames.platform.core.save.SlotStore;
import com.longdudegames.platform.core.settings.PlatformSettings;
import com.longdudegames.platform.core.settings.SettingsStore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CrashAndShutdownTest {

  @Test
  void writesCrashReportWithStackTraceAndSettingsSnapshot(@TempDir Path tempDir)
      throws IOException {
    UserDataPaths paths = UserDataPaths.fromRoot(tempDir);
    paths.ensureDirectoriesExist();
    Files.writeString(paths.settingsFile(), "{\"audio.master\":0.7}");

    GameModule module =
        new GameModule() {
          @Override
          public String id() {
            return "hexalite";
          }

          @Override
          public String displayName() {
            return "Hexalite";
          }
        };

    Path report =
        CrashHandler.writeCrashReport(
            paths,
            module,
            "LWJGL Application",
            new IllegalStateException("Boom!"),
            Instant.parse("2026-12-13T17:00:00Z"));

    assertThat(report).exists();
    String text = Files.readString(report);
    assertThat(text)
        .contains("Core Game Essentials Crash Report")
        .contains("Hexalite (hexalite)")
        .contains("IllegalStateException: Boom!")
        .contains("\"audio.master\":0.7");
  }

  @Test
  void linuxSigtermDuringQueuedAutosaveFlushesSaveAndSettingsCleanly(@TempDir Path tempDir)
      throws Exception {
    Assumptions.assumeTrue(OperatingSystem.detect() == OperatingSystem.LINUX);

    String javaBin = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    String classpath = System.getProperty("java.class.path");
    Path readyMarker = tempDir.resolve("ready.flag");

    Process child =
        new ProcessBuilder(
                javaBin,
                "-cp",
                classpath,
                SigtermChildMain.class.getName(),
                tempDir.toString(),
                readyMarker.toString())
            .redirectErrorStream(true)
            .start();

    // Wait for child to enqueue save + dirty settings and arm shutdown hook.
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
    while (!Files.exists(readyMarker) && System.nanoTime() < deadline) {
      Thread.sleep(25);
    }
    assertThat(readyMarker).exists();

    // Send real SIGTERM (same signal Steam Deck sends on "Exit game").
    child.destroy();
    boolean exited = child.waitFor(10, TimeUnit.SECONDS);
    assertThat(exited).isTrue();

    // Verify both save slot and settings were flushed intact on disk.
    UserDataPaths paths = UserDataPaths.fromRoot(tempDir);
    SaveSectionRegistry reg = new SaveSectionRegistry();
    reg.register(SigtermChildMain.STATE_SECTION);
    SlotStore slotStore = new SlotStore(paths.savesDir(), new SaveCodec(reg), true);
    SaveLoadResult loaded = slotStore.load(SlotId.AUTOSAVE);
    assertThat(loaded.status()).isEqualTo(SaveLoadResult.Status.LOADED_PRIMARY);
    assertThat(loaded.requireDocument().section(SigtermChildMain.STATE_SECTION).turn())
        .isEqualTo(42);
    assertThat(Files.readString(paths.settingsFile())).contains("0.42");
  }

  public record ChildState(int turn) {}

  /**
   * Child JVM entrypoint exercised by {@link
   * #linuxSigtermDuringQueuedAutosaveFlushesSaveAndSettingsCleanly}.
   */
  public static final class SigtermChildMain {
    static final SaveSection<ChildState> STATE_SECTION =
        SaveSection.builder("child.state", ChildState.class)
            .currentVersion(1)
            .defaultValue(new ChildState(0))
            .build();

    public static void main(String[] args) throws Exception {
      UserDataPaths paths = UserDataPaths.fromRoot(Path.of(args[0]));
      paths.ensureDirectoriesExist();
      Path readyMarker = Path.of(args[1]);

      SettingsStore settings = new SettingsStore(paths.settingsFile(), Clock.systemUTC(), null);
      PlatformSettings.registerAll(settings);
      settings.set(PlatformSettings.AUDIO_MASTER, 0.42f);

      SaveSectionRegistry reg = new SaveSectionRegistry();
      reg.register(STATE_SECTION);
      SlotStore slots = new SlotStore(paths.savesDir(), new SaveCodec(reg), true);
      SaveQueue queue = new SaveQueue(new QueuedMainThreadExecutor(), null);

      Runtime.getRuntime()
          .addShutdownHook(
              new Thread(() -> {
                try {
                  settings.flush();
                } catch (IOException ignored) {
                }
                queue.close(Duration.ofSeconds(3));
              }));

      // Enqueue a slightly delayed save so it is in-flight when SIGTERM hits.
      queue.enqueue(
          "slot:autosave",
          () -> {
            try {
              Thread.sleep(150);
            } catch (InterruptedException ignored) {
              Thread.currentThread().interrupt();
            }
            SaveDocument doc =
                SaveDocument.builder(
                        SaveMetadata.create(
                            "sigterm-test", "0.1.0", Instant.now(), 10, "Turn 42", List.of()))
                    .section(STATE_SECTION, new ChildState(42))
                    .build();
            return slots.save(SlotId.AUTOSAVE, doc);
          });

      Files.writeString(readyMarker, "armed");
      Thread.sleep(30_000);
    }
  }
}
