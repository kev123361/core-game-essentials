package com.longdudegames.platform.testkit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class FakeClockTest {

  @Test
  void advancesDeterministically() {
    Instant start = Instant.parse("2026-12-13T00:00:00Z");
    FakeClock clock = new FakeClock(start);

    clock.advance(Duration.ofSeconds(15));

    assertThat(clock.instant()).isEqualTo(Instant.parse("2026-12-13T00:00:15Z"));
  }
}
