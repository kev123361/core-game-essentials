package com.longdudegames.platform.gdx.display;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Graphics;
import com.longdudegames.platform.core.settings.Resolution;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** libGDX {@link DisplayBackend} delegating to {@link Gdx#graphics}. */
public final class GdxDisplayBackend implements DisplayBackend {

  @Override
  public List<MonitorInfo> monitors() {
    if (Gdx.graphics == null) {
      return List.of(
          new MonitorInfo(
              0, "Primary", 0, 0, new Resolution(1920, 1080), List.of(new Resolution(1920, 1080))));
    }
    Graphics.Monitor[] rawMonitors = Gdx.graphics.getMonitors();
    if (rawMonitors == null || rawMonitors.length == 0) {
      Graphics.DisplayMode mode = Gdx.graphics.getDisplayMode();
      Resolution res =
          mode != null ? new Resolution(mode.width, mode.height) : new Resolution(1920, 1080);
      return List.of(new MonitorInfo(0, "Primary", 0, 0, res, List.of(res)));
    }

    List<MonitorInfo> result = new ArrayList<>(rawMonitors.length);
    for (int i = 0; i < rawMonitors.length; i++) {
      Graphics.Monitor monitor = rawMonitors[i];
      Graphics.DisplayMode current = Gdx.graphics.getDisplayMode(monitor);
      Resolution nativeRes =
          current != null
              ? new Resolution(current.width, current.height)
              : new Resolution(1920, 1080);
      List<Resolution> modes = extractResolutions(Gdx.graphics.getDisplayModes(monitor), nativeRes);
      result.add(
          new MonitorInfo(i, monitor.name, monitor.virtualX, monitor.virtualY, nativeRes, modes));
    }
    return List.copyOf(result);
  }

  @Override
  public void setWindowed(Resolution resolution) {
    if (Gdx.graphics == null) {
      return;
    }
    Gdx.graphics.setUndecorated(false);
    Gdx.graphics.setResizable(true);
    Gdx.graphics.setWindowedMode(resolution.width(), resolution.height());
  }

  @Override
  public void setBorderless(MonitorInfo monitor) {
    if (Gdx.graphics == null) {
      return;
    }
    Gdx.graphics.setUndecorated(true);
    Gdx.graphics.setResizable(false);
    Gdx.graphics.setWindowedMode(
        monitor.nativeResolution().width(), monitor.nativeResolution().height());
  }

  @Override
  public void setFullscreen(MonitorInfo monitor, Resolution resolution) {
    if (Gdx.graphics == null) {
      return;
    }
    Graphics.Monitor[] rawMonitors = Gdx.graphics.getMonitors();
    Graphics.Monitor target =
        rawMonitors != null && monitor.index() < rawMonitors.length
            ? rawMonitors[monitor.index()]
            : Gdx.graphics.getPrimaryMonitor();
    Graphics.DisplayMode best = findBestMode(Gdx.graphics.getDisplayModes(target), resolution);
    if (best == null) {
      best = Gdx.graphics.getDisplayMode(target);
    }
    if (best != null) {
      Gdx.graphics.setFullscreenMode(best);
    }
  }

  @Override
  public void setVsync(boolean enabled) {
    if (Gdx.graphics != null) {
      Gdx.graphics.setVSync(enabled);
    }
  }

  @Override
  public void setForegroundFps(int fpsCap) {
    if (Gdx.graphics != null) {
      Gdx.graphics.setForegroundFPS(Math.max(0, fpsCap));
    }
  }

  public static List<Resolution> extractResolutions(
      Graphics.DisplayMode[] modes, Resolution fallback) {
    Set<Resolution> unique = new LinkedHashSet<>();
    if (modes != null) {
      for (Graphics.DisplayMode mode : modes) {
        if (mode != null
            && mode.width >= Resolution.MIN_DIMENSION
            && mode.height >= Resolution.MIN_DIMENSION) {
          unique.add(new Resolution(mode.width, mode.height));
        }
      }
    }
    if (unique.isEmpty() && fallback != null) {
      unique.add(fallback);
    }
    List<Resolution> sorted = new ArrayList<>(unique);
    sorted.sort(
        Comparator.comparingInt((Resolution r) -> r.width() * r.height())
            .thenComparingInt(Resolution::width)
            .reversed());
    return List.copyOf(sorted);
  }

  private static Graphics.DisplayMode findBestMode(
      Graphics.DisplayMode[] modes, Resolution target) {
    if (modes == null) {
      return null;
    }
    Graphics.DisplayMode best = null;
    for (Graphics.DisplayMode mode : modes) {
      if (mode.width == target.width() && mode.height == target.height()) {
        if (best == null || mode.refreshRate > best.refreshRate) {
          best = mode;
        }
      }
    }
    return best;
  }
}
