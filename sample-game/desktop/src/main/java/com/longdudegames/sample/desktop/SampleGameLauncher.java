package com.longdudegames.sample.desktop;

import com.longdudegames.platform.desktop.DesktopBootstrap;
import com.longdudegames.sample.SampleGameModule;

/** Desktop entry point for the sample game using {@link DesktopBootstrap}. */
public final class SampleGameLauncher {

  private SampleGameLauncher() {}

  public static void main(String[] args) {
    DesktopBootstrap.bootAndLaunch(
        new SampleGameModule(), args, null, SampleGameModule::createInitialScreen);
  }

  static boolean isSmokeTest(String[] args) {
    return DesktopBootstrap.isSmokeTest(args);
  }
}
