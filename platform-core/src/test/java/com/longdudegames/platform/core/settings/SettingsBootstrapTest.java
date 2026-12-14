package com.longdudegames.platform.core.settings;

import static org.assertj.core.api.Assertions.assertThat;

import com.longdudegames.platform.core.UserDataPaths;
import com.longdudegames.platform.core.io.AtomicFileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsBootstrapTest {

  @Test
  void readsSavedDisplaySettingsPriorToWindowCreation(@TempDir Path tempDir) throws IOException {
    UserDataPaths paths = UserDataPaths.fromRoot(tempDir);
    paths.ensureDirectoriesExist();
    Files.writeString(
        paths.settingsFile(),
        """
        {
          "display.window_mode": "WINDOWED",
          "display.monitor": 1,
          "display.resolution": { "width": 1600, "height": 900 },
          "display.vsync": false,
          "display.fps_cap": 144,
          "display.ui_scale": 1.25
        }
        """);

    SettingsBootstrap.DisplaySettingsSnapshot snap = SettingsBootstrap.readDisplaySettings(paths);

    assertThat(snap.loadResult()).isEqualTo(SettingsLoadResult.LOADED_PRIMARY);
    assertThat(snap.windowMode()).isEqualTo(WindowMode.WINDOWED);
    assertThat(snap.monitorIndex()).isEqualTo(1);
    assertThat(snap.resolution()).isEqualTo(new Resolution(1600, 900));
    assertThat(snap.vsync()).isFalse();
    assertThat(snap.fpsCap()).isEqualTo(144);
    assertThat(snap.uiScale()).isEqualTo(1.25f);
  }

  @Test
  void recoversFromBackupAndFallsBackToSafeDefaults(@TempDir Path tempDir) throws IOException {
    UserDataPaths paths = UserDataPaths.fromRoot(tempDir);
    paths.ensureDirectoriesExist();

    // Missing files -> defaults
    SettingsBootstrap.DisplaySettingsSnapshot fresh = SettingsBootstrap.readDisplaySettings(paths);
    assertThat(fresh.loadResult()).isEqualTo(SettingsLoadResult.USED_DEFAULTS_NEW_FILE);
    assertThat(fresh.windowMode()).isEqualTo(WindowMode.BORDERLESS);
    assertThat(fresh.resolution()).isEqualTo(new Resolution(1920, 1080));

    // Corrupt primary + valid backup -> recovers
    Files.writeString(paths.settingsFile(), "<<<corrupt>>>");
    Files.writeString(
        AtomicFileWriter.backupPathOf(paths.settingsFile()),
        "{\"display.window_mode\":\"FULLSCREEN\",\"display.fps_cap\":9999}");

    SettingsBootstrap.DisplaySettingsSnapshot recovered =
        SettingsBootstrap.readDisplaySettings(paths);
    assertThat(recovered.loadResult()).isEqualTo(SettingsLoadResult.RECOVERED_FROM_BACKUP);
    assertThat(recovered.windowMode()).isEqualTo(WindowMode.FULLSCREEN);
    assertThat(recovered.fpsCap()).isEqualTo(360); // clamped
  }
}
