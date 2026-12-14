package com.longdudegames.platform.desktop;

import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.longdudegames.platform.core.GameModule;
import com.longdudegames.platform.core.PlatformContext;
import com.longdudegames.platform.core.UserDataPaths;
import com.longdudegames.platform.core.platform.NoopPlatformServices;
import com.longdudegames.platform.core.platform.PlatformServices;
import com.longdudegames.platform.core.save.SaveQueue;
import com.longdudegames.platform.core.settings.SettingsBootstrap;
import com.longdudegames.platform.core.settings.WindowMode;
import com.longdudegames.platform.gdx.PlatformApplication;
import com.longdudegames.platform.gdx.screen.PlatformScreen;
import java.io.IOException;
import java.time.Clock;
import java.util.Arrays;
import java.util.Objects;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Pre-window desktop launcher bootstrap implementing the split boot order required for Steam
 * overlay hooking and zero-flash display configuration:
 *
 * <ol>
 *   <li>Resolve {@link UserDataPaths} (honoring {@code --data-dir}) and configure file logging.
 *   <li>Install global {@link CrashHandler}.
 *   <li>Pre-read display settings via {@link SettingsBootstrap}.
 *   <li>Run {@link PlatformServices#restartAppIfNecessary()} and {@link PlatformServices#init()}
 *       <em>before</em> creating the OpenGL window.
 *   <li>Install JVM {@code SIGTERM} shutdown hook flushing settings and draining {@link SaveQueue}.
 *   <li>Create and launch {@link Lwjgl3Application}.
 * </ol>
 */
public final class DesktopBootstrap {
  public static final String SMOKE_TEST_FLAG = "--smoke-test";

  private DesktopBootstrap() {}

  public static boolean isSmokeTest(String[] args) {
    return args != null && Arrays.asList(args).contains(SMOKE_TEST_FLAG);
  }

  public static Lwjgl3ApplicationConfiguration createLwjgl3Config(DesktopLaunchConfig config) {
    Objects.requireNonNull(config, "config");
    Lwjgl3ApplicationConfiguration lwjgl = new Lwjgl3ApplicationConfiguration();
    lwjgl.setTitle(config.title());
    lwjgl.useVsync(config.vsync());
    if (config.foregroundFps() > 0) {
      lwjgl.setForegroundFPS(config.foregroundFps());
    }

    if (config.windowMode() == WindowMode.BORDERLESS) {
      lwjgl.setDecorated(false);
      lwjgl.setResizable(false);
      lwjgl.setWindowedMode(config.width(), config.height());
    } else if (config.windowMode() == WindowMode.FULLSCREEN) {
      // Actual monitor DisplayMode resolution happens when GLFW is initialized on desktop;
      // setting windowed dimensions as fallback keeps config creation safe outside GLFW.
      lwjgl.setWindowedMode(config.width(), config.height());
    } else {
      lwjgl.setDecorated(true);
      lwjgl.setResizable(true);
      lwjgl.setWindowedMode(config.width(), config.height());
    }
    return lwjgl;
  }

  /**
   * Full pre-window bootstrap and launch for a desktop game using {@link PlatformApplication}.
   *
   * @return {@code false} if the store launcher requested an immediate restart (caller should exit)
   */
  public static boolean bootAndLaunch(
      GameModule module,
      String[] args,
      PlatformServices platformServices,
      Function<PlatformContext, PlatformScreen> initialScreenFactory) {
    Objects.requireNonNull(module, "module");
    PlatformServices services =
        platformServices != null ? platformServices : new NoopPlatformServices();
    boolean smokeTest = isSmokeTest(args);

    // 1. Paths & logging before first logger initialization.
    UserDataPaths paths = UserDataPaths.resolve(module.studioName(), module.id(), args);
    try {
      paths.ensureDirectoriesExist();
      DesktopLogging.attachFileAppender(paths.logsDir());
    } catch (IOException ignored) {
      // Console logging still works if logs directory is unwritable.
    }

    Logger log = LoggerFactory.getLogger(DesktopBootstrap.class);

    // 2. Global crash handler (suppress native dialog during CI smoke tests).
    CrashHandler.install(paths, module, !smokeTest);

    // 3. Pre-read display settings before window creation.
    SettingsBootstrap.DisplaySettingsSnapshot displaySettings =
        SettingsBootstrap.readDisplaySettings(paths);

    // 4. Platform services (Steam restart check + init MUST precede GL window creation).
    if (services.restartAppIfNecessary()) {
      log.info("Platform launcher requested restart; exiting before window creation.");
      return false;
    }
    boolean storeConnected = services.init();
    log.info(
        "Platform services initialized (steam={}, deck={})",
        storeConnected,
        services.isSteamDeck());

    // 5. Build application & register SIGTERM shutdown hook.
    PlatformApplication app =
        new PlatformApplication(
            module, paths, services, Clock.systemUTC(), smokeTest, initialScreenFactory);
    Runtime.getRuntime()
        .addShutdownHook(
            new Thread(
                () -> app.shutdown(SaveQueue.DEFAULT_SHUTDOWN_TIMEOUT), "cge-shutdown-hook"));

    // 6. Build LWJGL3 window config and launch.
    DesktopLaunchConfig launchConfig =
        smokeTest
            ? DesktopLaunchConfig.defaults(module.displayName())
            : DesktopLaunchConfig.fromDisplaySettings(
                module.displayName(), displaySettings, services.isSteamDeck());
    Lwjgl3ApplicationConfiguration lwjgl = createLwjgl3Config(launchConfig);
    if (!smokeTest && launchConfig.windowMode() == WindowMode.FULLSCREEN) {
      lwjgl.setFullscreenMode(Lwjgl3ApplicationConfiguration.getDisplayMode());
    } else if (!smokeTest && launchConfig.windowMode() == WindowMode.BORDERLESS) {
      var mode = Lwjgl3ApplicationConfiguration.getDisplayMode();
      if (mode != null) {
        lwjgl.setWindowedMode(mode.width, mode.height);
        lwjgl.setWindowPosition(0, 0);
      }
    }

    try {
      new Lwjgl3Application(app, lwjgl);
    } catch (Throwable fatal) {
      CrashHandler.handleCrash(paths, module, Thread.currentThread().getName(), fatal, !smokeTest);
      app.shutdown(SaveQueue.DEFAULT_SHUTDOWN_TIMEOUT);
      throw fatal;
    }
    return true;
  }

  public static void launch(DesktopLaunchConfig config, ApplicationListener listener) {
    Objects.requireNonNull(listener, "listener");
    Lwjgl3ApplicationConfiguration lwjgl = createLwjgl3Config(config);
    new Lwjgl3Application(listener, lwjgl);
  }
}
