package com.longdudegames.platform.testkit;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Objects;

/** Mutable {@link Clock} for deterministic time-based tests. */
public final class FakeClock extends Clock {
  private Instant current;
  private final ZoneId zone;

  public FakeClock(Instant initial) {
    this(initial, ZoneOffset.UTC);
  }

  public FakeClock(Instant initial, ZoneId zone) {
    this.current = Objects.requireNonNull(initial, "initial");
    this.zone = Objects.requireNonNull(zone, "zone");
  }

  public void advance(Duration duration) {
    Objects.requireNonNull(duration, "duration");
    current = current.plus(duration);
  }

  public void set(Instant instant) {
    current = Objects.requireNonNull(instant, "instant");
  }

  @Override
  public ZoneId getZone() {
    return zone;
  }

  @Override
  public Clock withZone(ZoneId zone) {
    return new FakeClock(current, zone);
  }

  @Override
  public Instant instant() {
    return current;
  }
}
