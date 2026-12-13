package com.longdudegames.platform.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UserDataPathsTest {

  @Test
  void resolvesWindowsPathsFromEnvVars() {
    UserDataPaths paths =
        UserDataPaths.resolve(
            OperatingSystem.WINDOWS,
            Map.of(
                "LOCALAPPDATA", "/win/AppData/Local",
                "APPDATA", "/win/AppData/Roaming"),
            Path.of("/win"),
            "Long Dude Games",
            "hexalite",
            null);

    assertThat(paths.configDir()).isEqualTo(Path.of("/win/AppData/Local/Long Dude Games/hexalite"));
    assertThat(paths.logsDir())
        .isEqualTo(Path.of("/win/AppData/Local/Long Dude Games/hexalite/logs"));
    assertThat(paths.settingsFile())
        .isEqualTo(Path.of("/win/AppData/Local/Long Dude Games/hexalite/settings.json"));
    assertThat(paths.dataDir()).isEqualTo(Path.of("/win/AppData/Roaming/Long Dude Games/hexalite"));
    assertThat(paths.savesDir())
        .isEqualTo(Path.of("/win/AppData/Roaming/Long Dude Games/hexalite/saves"));
    assertThat(paths.profileFile())
        .isEqualTo(Path.of("/win/AppData/Roaming/Long Dude Games/hexalite/profile.json"));
  }

  @Test
  void fallsBackToWindowsUserHomeWhenEnvVarsMissing() {
    UserDataPaths paths =
        UserDataPaths.resolve(
            OperatingSystem.WINDOWS,
            Map.of(),
            Path.of("/users/player"),
            "Long Dude Games",
            "hexalite",
            null);

    assertThat(paths.configDir())
        .isEqualTo(Path.of("/users/player/AppData/Local/Long Dude Games/hexalite"));
    assertThat(paths.dataDir())
        .isEqualTo(Path.of("/users/player/AppData/Roaming/Long Dude Games/hexalite"));
  }

  @Test
  void resolvesLinuxPathsFromXdgEnvVars() {
    UserDataPaths paths =
        UserDataPaths.resolve(
            OperatingSystem.LINUX,
            Map.of(
                "XDG_CONFIG_HOME", "/home/deck/.xdg-config",
                "XDG_DATA_HOME", "/home/deck/.xdg-data"),
            Path.of("/home/deck"),
            "Long Dude Games",
            "hexalite",
            null);

    assertThat(paths.configDir()).isEqualTo(Path.of("/home/deck/.xdg-config/hexalite"));
    assertThat(paths.logsDir()).isEqualTo(Path.of("/home/deck/.xdg-config/hexalite/logs"));
    assertThat(paths.dataDir()).isEqualTo(Path.of("/home/deck/.xdg-data/hexalite"));
    assertThat(paths.savesDir()).isEqualTo(Path.of("/home/deck/.xdg-data/hexalite/saves"));
  }

  @Test
  void fallsBackToDefaultXdgDirectoriesOnLinux() {
    UserDataPaths paths =
        UserDataPaths.resolve(
            OperatingSystem.LINUX,
            Map.of("XDG_CONFIG_HOME", "  ", "XDG_DATA_HOME", ""),
            Path.of("/home/deck"),
            "Long Dude Games",
            "hexalite",
            null);

    assertThat(paths.configDir()).isEqualTo(Path.of("/home/deck/.config/hexalite"));
    assertThat(paths.dataDir()).isEqualTo(Path.of("/home/deck/.local/share/hexalite"));
  }

  @Test
  void parsesDataDirFlagAndOverridesOsPaths(@TempDir Path tempDir) throws IOException {
    assertThat(UserDataPaths.parseDataDirArg(new String[] {"--data-dir", tempDir.toString()}))
        .contains(tempDir);
    assertThat(UserDataPaths.parseDataDirArg(new String[] {"--data-dir=" + tempDir}))
        .contains(tempDir);
    assertThat(UserDataPaths.parseDataDirArg(new String[] {"--smoke-test"})).isEmpty();

    assertThatThrownBy(() -> UserDataPaths.parseDataDirArg(new String[] {"--data-dir"}))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> UserDataPaths.parseDataDirArg(new String[] {"--data-dir="}))
        .isInstanceOf(IllegalArgumentException.class);

    UserDataPaths paths =
        UserDataPaths.resolve(
            OperatingSystem.WINDOWS,
            Map.of("APPDATA", "/ignored"),
            Path.of("/ignored"),
            "Long Dude Games",
            "hexalite",
            tempDir);
    paths.ensureDirectoriesExist();

    assertThat(paths.configDir()).isEqualTo(tempDir.resolve("config")).isDirectory();
    assertThat(paths.logsDir()).isEqualTo(tempDir.resolve("config/logs")).isDirectory();
    assertThat(paths.dataDir()).isEqualTo(tempDir.resolve("data")).isDirectory();
    assertThat(paths.savesDir()).isEqualTo(tempDir.resolve("data/saves")).isDirectory();
  }

  @Test
  void classifiesOperatingSystemNames() {
    assertThat(OperatingSystem.fromOsName("Windows 11")).isEqualTo(OperatingSystem.WINDOWS);
    assertThat(OperatingSystem.fromOsName("Linux")).isEqualTo(OperatingSystem.LINUX);
    assertThat(OperatingSystem.fromOsName("Mac OS X")).isEqualTo(OperatingSystem.MACOS);
    assertThat(OperatingSystem.fromOsName(null)).isEqualTo(OperatingSystem.OTHER);
  }
}
