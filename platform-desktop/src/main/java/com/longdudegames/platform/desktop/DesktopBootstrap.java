package com.longdudegames.platform.desktop;

import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import java.util.Objects;

/** Bootstraps a desktop LWJGL3 window from {@link DesktopLaunchConfig}. */
public final class DesktopBootstrap {

  private DesktopBootstrap() {}

  public static Lwjgl3ApplicationConfiguration createLwjgl3Config(DesktopLaunchConfig config) {
    Objects.requireNonNull(config, "config");
    Lwjgl3ApplicationConfiguration lwjgl = new Lwjgl3ApplicationConfiguration();
    lwjgl.setTitle(config.title());
    lwjgl.setWindowedMode(config.width(), config.height());
    lwjgl.useVsync(config.vsync());
    if (config.foregroundFps() > 0) {
      lwjgl.setForegroundFPS(config.foregroundFps());
    }
    return lwjgl;
  }

  public static void launch(DesktopLaunchConfig config, ApplicationListener listener) {
    Objects.requireNonNull(listener, "listener");
    Lwjgl3ApplicationConfiguration lwjgl = createLwjgl3Config(config);
    new Lwjgl3Application(listener, lwjgl);
  }
}
