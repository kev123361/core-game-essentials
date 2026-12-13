package com.longdudegames.sample.desktop;

import com.longdudegames.platform.desktop.DesktopBootstrap;
import com.longdudegames.platform.desktop.DesktopLaunchConfig;
import com.longdudegames.platform.gdx.PlatformApplication;
import com.longdudegames.sample.SampleGameModule;
import java.util.Arrays;

/** Desktop entry point for the sample game. */
public final class SampleGameLauncher {

  private SampleGameLauncher() {}

  public static void main(String[] args) {
    boolean smokeTest = isSmokeTest(args);
    SampleGameModule module = new SampleGameModule();
    DesktopLaunchConfig config = DesktopLaunchConfig.defaults(module.displayName());
    DesktopBootstrap.launch(config, new PlatformApplication(module, smokeTest));
  }

  static boolean isSmokeTest(String[] args) {
    return args != null && Arrays.asList(args).contains("--smoke-test");
  }
}
