package com.longdudegames.platform.gdx.display;

import com.longdudegames.platform.core.settings.Resolution;
import java.util.List;

/** Low-level window and monitor control seam abstracted for unit testing. */
public interface DisplayBackend {

  List<MonitorInfo> monitors();

  void setWindowed(Resolution resolution);

  void setBorderless(MonitorInfo monitor);

  void setFullscreen(MonitorInfo monitor, Resolution resolution);

  void setVsync(boolean enabled);

  void setForegroundFps(int fpsCap);
}
