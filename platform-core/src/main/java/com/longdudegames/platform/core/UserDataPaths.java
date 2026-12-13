package com.longdudegames.platform.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Resolves per-OS user directories for device-local config/logs vs. cloud-syncable saves/profile.
 *
 * <ul>
 *   <li>Windows: config/logs in {@code %LOCALAPPDATA%/<Studio>/<GameId>}; saves/profile in {@code
 *       %APPDATA%/<Studio>/<GameId>} (matching Steam Auto-Cloud roots).
 *   <li>Linux: config/logs in {@code $XDG_CONFIG_HOME/<gameId>} (default {@code
 *       ~/.config/<gameId>}); saves/profile in {@code $XDG_DATA_HOME/<gameId>} (default {@code
 *       ~/.local/share/<gameId>}).
 *   <li>CLI override: {@code --data-dir <path>} (or {@code --data-dir=<path>}) places both config
 *       and data under the given directory for dev and tests.
 * </ul>
 */
public record UserDataPaths(Path configDir, Path dataDir, Path savesDir, Path logsDir) {

  public static final String DATA_DIR_FLAG = "--data-dir";

  public UserDataPaths {
    Objects.requireNonNull(configDir, "configDir");
    Objects.requireNonNull(dataDir, "dataDir");
    Objects.requireNonNull(savesDir, "savesDir");
    Objects.requireNonNull(logsDir, "logsDir");
  }

  public Path settingsFile() {
    return configDir.resolve("settings.json");
  }

  public Path profileFile() {
    return dataDir.resolve("profile.json");
  }

  /** Creates all resolved directories if they do not already exist. */
  public void ensureDirectoriesExist() throws IOException {
    Files.createDirectories(configDir);
    Files.createDirectories(dataDir);
    Files.createDirectories(savesDir);
    Files.createDirectories(logsDir);
  }

  public static UserDataPaths resolve(String studioName, String gameId, String[] args) {
    Optional<Path> override = parseDataDirArg(args);
    return resolve(
        OperatingSystem.detect(),
        System.getenv(),
        Path.of(System.getProperty("user.home", ".")),
        studioName,
        gameId,
        override.orElse(null));
  }

  public static UserDataPaths fromRoot(Path rootDir) {
    Objects.requireNonNull(rootDir, "rootDir");
    Path normalized = rootDir.toAbsolutePath().normalize();
    Path config = normalized.resolve("config");
    Path data = normalized.resolve("data");
    return new UserDataPaths(config, data, data.resolve("saves"), config.resolve("logs"));
  }

  public static UserDataPaths resolve(
      OperatingSystem os,
      Map<String, String> env,
      Path userHome,
      String studioName,
      String gameId,
      Path overrideDir) {
    Objects.requireNonNull(os, "os");
    Objects.requireNonNull(env, "env");
    Objects.requireNonNull(userHome, "userHome");
    requireNonBlank(studioName, "studioName");
    requireNonBlank(gameId, "gameId");

    if (overrideDir != null) {
      return fromRoot(overrideDir);
    }

    Path configDir;
    Path dataDir;
    if (os == OperatingSystem.WINDOWS) {
      Path localBase =
          envPath(env, "LOCALAPPDATA")
              .orElseGet(() -> userHome.resolve("AppData").resolve("Local"));
      Path roamingBase =
          envPath(env, "APPDATA").orElseGet(() -> userHome.resolve("AppData").resolve("Roaming"));
      configDir = localBase.resolve(studioName).resolve(gameId);
      dataDir = roamingBase.resolve(studioName).resolve(gameId);
    } else {
      Path xdgConfig = envPath(env, "XDG_CONFIG_HOME").orElseGet(() -> userHome.resolve(".config"));
      Path xdgData =
          envPath(env, "XDG_DATA_HOME")
              .orElseGet(() -> userHome.resolve(".local").resolve("share"));
      configDir = xdgConfig.resolve(gameId);
      dataDir = xdgData.resolve(gameId);
    }

    return new UserDataPaths(
        configDir.normalize(),
        dataDir.normalize(),
        dataDir.resolve("saves").normalize(),
        configDir.resolve("logs").normalize());
  }

  /** Parses {@code --data-dir <path>} or {@code --data-dir=<path>} from CLI arguments. */
  public static Optional<Path> parseDataDirArg(String[] args) {
    if (args == null) {
      return Optional.empty();
    }
    for (int i = 0; i < args.length; i++) {
      String arg = args[i];
      if (arg == null) {
        continue;
      }
      if (arg.equals(DATA_DIR_FLAG)) {
        if (i + 1 >= args.length || args[i + 1] == null || args[i + 1].isBlank()) {
          throw new IllegalArgumentException(DATA_DIR_FLAG + " requires a directory path");
        }
        return Optional.of(Path.of(args[i + 1]));
      }
      if (arg.startsWith(DATA_DIR_FLAG + "=")) {
        String value = arg.substring((DATA_DIR_FLAG + "=").length());
        if (value.isBlank()) {
          throw new IllegalArgumentException(DATA_DIR_FLAG + " requires a directory path");
        }
        return Optional.of(Path.of(value));
      }
    }
    return Optional.empty();
  }

  private static Optional<Path> envPath(Map<String, String> env, String key) {
    String value = env.get(key);
    if (value == null || value.isBlank()) {
      return Optional.empty();
    }
    return Optional.of(Path.of(value));
  }

  private static void requireNonBlank(String value, String name) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException(name + " must not be blank");
    }
  }
}
