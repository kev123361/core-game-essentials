package com.longdudegames.sample;

import com.longdudegames.platform.core.random.GameRandom;
import com.longdudegames.platform.core.save.SaveSection;

/** Persistent demo run state exercising SaveSection, GameRandom snapshots, and SlotStore. */
public record SampleRunState(int counter, int lastRoll, GameRandom.Snapshot rng) {

  public static final SaveSection<SampleRunState> SECTION =
      SaveSection.builder("sample.run", SampleRunState.class)
          .currentVersion(1)
          .defaultValue(() -> new SampleRunState(0, 0, GameRandom.fromSeed(12345L).snapshot()))
          .build();
}
