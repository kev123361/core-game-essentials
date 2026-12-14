package com.longdudegames.platform.desktop;

import com.longdudegames.platform.core.GameModule;
import com.longdudegames.platform.core.PlatformInfo;
import com.longdudegames.platform.core.UserDataPaths;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Global uncaught-exception handler writing crash reports to {@code <logsDir>} and displaying an
 * LWJGL {@code tinyfd} message box (no Swing dependency).
 */
public final class CrashHandler {
  private static final Logger LOG = LoggerFactory.getLogger(CrashHandler.class);
  private static final DateTimeFormatter FILE_STAMP =
      DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);

  private CrashHandler() {}

  public static void install(UserDataPaths paths, GameModule module, boolean showDialog) {
    Objects.requireNonNull(paths, "paths");
    Objects.requireNonNull(module, "module");
    Thread.setDefaultUncaughtExceptionHandler(
        (thread, error) -> handleCrash(paths, module, thread.getName(), error, showDialog));
  }

  /** Writes a crash report file and optionally displays a native tinyfd dialog. */
  public static Path handleCrash(
      UserDataPaths paths,
      GameModule module,
      String threadName,
      Throwable error,
      boolean showDialog) {
    LOG.error("Uncaught fatal exception on thread '{}'", threadName, error);
    Path reportFile = writeCrashReport(paths, module, threadName, error, Instant.now());
    if (showDialog) {
      showNativeDialog(module.displayName(), reportFile, error);
    }
    return reportFile;
  }

  public static Path writeCrashReport(
      UserDataPaths paths,
      GameModule module,
      String threadName,
      Throwable error,
      Instant timestamp) {
    String fileName = "crash-" + FILE_STAMP.format(timestamp) + ".log";
    Path reportFile = paths.logsDir().resolve(fileName);
    StringBuilder sb = new StringBuilder();
    sb.append("=== ").append(PlatformInfo.PLATFORM_NAME).append(" Crash Report ===\n");
    sb.append("Timestamp (UTC): ").append(timestamp).append('\n');
    sb.append("Game: ")
        .append(module.displayName())
        .append(" (")
        .append(module.id())
        .append(") v")
        .append(module.version())
        .append('\n');
    sb.append("Thread: ").append(threadName).append('\n');
    sb.append("OS: ")
        .append(System.getProperty("os.name"))
        .append(" ")
        .append(System.getProperty("os.version"))
        .append(" (")
        .append(System.getProperty("os.arch"))
        .append(")\n");
    sb.append("Java: ").append(System.getProperty("java.version")).append('\n');
    sb.append('\n');

    StringWriter stack = new StringWriter();
    if (error != null) {
      error.printStackTrace(new PrintWriter(stack));
    }
    sb.append(stack).append('\n');

    if (Files.exists(paths.settingsFile())) {
      sb.append("=== Settings Snapshot ===\n");
      try {
        sb.append(Files.readString(paths.settingsFile(), StandardCharsets.UTF_8)).append('\n');
      } catch (IOException e) {
        sb.append("(unreadable: ").append(e.getMessage()).append(")\n");
      }
    }

    try {
      Files.createDirectories(paths.logsDir());
      Files.writeString(reportFile, sb.toString(), StandardCharsets.UTF_8);
      return reportFile;
    } catch (IOException e) {
      LOG.error("Unable to write crash report to {}", reportFile, e);
      return reportFile;
    }
  }

  private static void showNativeDialog(String title, Path reportFile, Throwable error) {
    try {
      String summary =
          error != null && error.getMessage() != null ? error.getMessage() : "Fatal error";
      String safeMessage =
          (title
                  + " encountered an unexpected error and must close.\n\n"
                  + summary
                  + "\n\nCrash log saved to:\n"
                  + reportFile)
              .replace("\"", "'")
              .replace("`", "'");
      TinyFileDialogs.tinyfd_messageBox(title + " — Crash", safeMessage, "ok", "error", true);
    } catch (Throwable dialogError) {
      LOG.warn("Unable to display tinyfd crash dialog", dialogError);
    }
  }
}
