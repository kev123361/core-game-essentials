package com.longdudegames.platform.core.save;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Validated, filename-safe save slot identifier (manual slots, {@code autosave}, {@code
 * run-suspend}).
 */
public record SlotId(String value) implements Comparable<SlotId> {

  private static final Pattern VALID_PATTERN = Pattern.compile("^[a-z0-9][a-z0-9_-]*$");

  public static final SlotId AUTOSAVE = new SlotId("autosave");
  public static final SlotId RUN_SUSPEND = new SlotId("run-suspend");

  public SlotId {
    Objects.requireNonNull(value, "value");
    if (!VALID_PATTERN.matcher(value).matches()) {
      throw new IllegalArgumentException("Invalid slot id: '" + value + "'");
    }
  }

  public static SlotId of(String value) {
    return new SlotId(value);
  }

  public static SlotId manual(int slotNumber) {
    if (slotNumber < 1) {
      throw new IllegalArgumentException("Manual slot number must be >= 1: " + slotNumber);
    }
    return new SlotId("slot-" + slotNumber);
  }

  @Override
  public int compareTo(SlotId other) {
    int rankDiff = Integer.compare(sortRank(this.value), sortRank(other.value));
    if (rankDiff != 0) {
      return rankDiff;
    }
    return this.value.compareTo(other.value);
  }

  private static int sortRank(String id) {
    if (id.equals(RUN_SUSPEND.value)) {
      return 0;
    }
    if (id.equals(AUTOSAVE.value)) {
      return 1;
    }
    return 2;
  }

  @Override
  public String toString() {
    return value;
  }
}
