package com.longdudegames.sample;

import com.longdudegames.platform.core.GameModule;

/** Minimal sample game module used to exercise and demonstrate Core Game Essentials. */
public final class SampleGameModule implements GameModule {

  @Override
  public String id() {
    return "sample-game";
  }

  @Override
  public String displayName() {
    return "Core Game Essentials — Sample Game";
  }
}
