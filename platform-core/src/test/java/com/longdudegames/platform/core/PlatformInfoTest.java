package com.longdudegames.platform.core;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PlatformInfoTest {

  @Test
  void exposesPlatformAndStudioMetadata() {
    assertThat(PlatformInfo.PLATFORM_NAME).isEqualTo("Core Game Essentials");
    assertThat(PlatformInfo.DEFAULT_STUDIO_NAME).isEqualTo("Long Dude Games");
  }
}
