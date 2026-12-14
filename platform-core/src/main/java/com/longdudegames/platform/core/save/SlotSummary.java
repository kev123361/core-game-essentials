package com.longdudegames.platform.core.save;

import java.util.Objects;

/** Lightweight slot entry displayed on the Load Game screen. */
public record SlotSummary(
    SlotId slotId, Status status, SaveMetadata metadata, boolean metadataRebuilt) {

  public enum Status {
    VALID,
    CORRUPT
  }

  public SlotSummary {
    Objects.requireNonNull(slotId, "slotId");
    Objects.requireNonNull(status, "status");
    if (status == Status.VALID && metadata == null) {
      throw new IllegalArgumentException("Valid SlotSummary requires non-null metadata");
    }
  }

  public boolean isValid() {
    return status == Status.VALID;
  }
}
