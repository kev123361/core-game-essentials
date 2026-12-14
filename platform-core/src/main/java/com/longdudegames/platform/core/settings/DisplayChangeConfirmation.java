package com.longdudegames.platform.core.settings;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Pure state machine managing the "Keep these display settings? Reverting in 15s" safety flow.
 *
 * <p>Driven by an injected {@link Clock} so countdown and automatic revert are deterministic and
 * unit-testable without sleeping.
 */
public final class DisplayChangeConfirmation {
  public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(15);

  private final Clock clock;
  private final Duration timeout;

  private SettingsSnapshot previousSnapshot;
  private Consumer<SettingsSnapshot> onRevert;
  private Instant deadline;

  public DisplayChangeConfirmation(Clock clock) {
    this(clock, DEFAULT_TIMEOUT);
  }

  public DisplayChangeConfirmation(Clock clock, Duration timeout) {
    this.clock = Objects.requireNonNull(clock, "clock");
    this.timeout = Objects.requireNonNull(timeout, "timeout");
    if (timeout.isZero() || timeout.isNegative()) {
      throw new IllegalArgumentException("timeout must be positive");
    }
  }

  public void begin(SettingsSnapshot previousSnapshot, Consumer<SettingsSnapshot> onRevert) {
    this.previousSnapshot = Objects.requireNonNull(previousSnapshot, "previousSnapshot");
    this.onRevert = Objects.requireNonNull(onRevert, "onRevert");
    this.deadline = clock.instant().plus(timeout);
  }

  public boolean isPending() {
    return deadline != null;
  }

  /** Whole seconds remaining, rounded up (e.g. 15..1 while pending, 0 when idle). */
  public long remainingSeconds() {
    if (!isPending()) {
      return 0L;
    }
    Duration remaining = Duration.between(clock.instant(), deadline);
    if (remaining.isZero() || remaining.isNegative()) {
      return 0L;
    }
    long millis = remaining.toMillis();
    return (millis + 999L) / 1000L;
  }

  /** Accepts the new display settings and cancels the revert timer. */
  public void confirm() {
    clear();
  }

  /** Immediately reverts to the previous snapshot if a confirmation is pending. */
  public void revert() {
    if (!isPending()) {
      return;
    }
    SettingsSnapshot toRestore = previousSnapshot;
    Consumer<SettingsSnapshot> callback = onRevert;
    clear();
    callback.accept(toRestore);
  }

  /**
   * Checks whether the confirmation window has expired and automatically reverts if so.
   *
   * @return {@code true} if this tick triggered an automatic revert
   */
  public boolean tick() {
    if (!isPending()) {
      return false;
    }
    if (!clock.instant().isBefore(deadline)) {
      revert();
      return true;
    }
    return false;
  }

  private void clear() {
    this.previousSnapshot = null;
    this.onRevert = null;
    this.deadline = null;
  }
}
