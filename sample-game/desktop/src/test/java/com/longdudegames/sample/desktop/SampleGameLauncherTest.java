package com.longdudegames.sample.desktop;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SampleGameLauncherTest {

  @Test
  void detectsSmokeTestFlag() {
    assertThat(SampleGameLauncher.isSmokeTest(new String[] {"--smoke-test"})).isTrue();
    assertThat(SampleGameLauncher.isSmokeTest(new String[] {})).isFalse();
    assertThat(SampleGameLauncher.isSmokeTest(null)).isFalse();
  }
}
