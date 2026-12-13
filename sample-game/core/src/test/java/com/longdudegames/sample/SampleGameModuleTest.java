package com.longdudegames.sample;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SampleGameModuleTest {

  @Test
  void providesStableGameIdentifiers() {
    SampleGameModule module = new SampleGameModule();
    assertThat(module.id()).isEqualTo("sample-game");
    assertThat(module.displayName()).contains("Sample Game");
  }
}
