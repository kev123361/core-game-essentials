package com.longdudegames.platform.gdx.display;

import com.longdudegames.platform.core.settings.Resolution;
import java.util.List;
import java.util.Objects;

/** Describes a connected desktop monitor and its deduplicated, sorted display resolutions. */
public record MonitorInfo(
    int index,
    String name,
    int virtualX,
    int virtualY,
    Resolution nativeResolution,
    List<Resolution> supportedResolutions) {

  public MonitorInfo {
    if (index < 0) {
      throw new IllegalArgumentException("Monitor index must be >= 0");
    }
    name = name == null || name.isBlank() ? "Monitor " + (index + 1) : name;
    Objects.requireNonNull(nativeResolution, "nativeResolution");
    supportedResolutions =
        supportedResolutions == null || supportedResolutions.isEmpty()
            ? List.of(nativeResolution)
            : List.copyOf(supportedResolutions);
  }
}
