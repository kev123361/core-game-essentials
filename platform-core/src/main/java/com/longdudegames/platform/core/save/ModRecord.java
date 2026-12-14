package com.longdudegames.platform.core.save;

import java.util.Objects;

/** Records a content module or mod active when a save file was written. */
public record ModRecord(String id, String version) {

  public ModRecord {
    if (id == null || id.isBlank()) {
      throw new IllegalArgumentException("Mod id must not be blank");
    }
    if (version == null || version.isBlank()) {
      throw new IllegalArgumentException("Mod version must not be blank");
    }
  }

  public static ModRecord base(String gameVersion) {
    return new ModRecord("base", Objects.requireNonNull(gameVersion, "gameVersion"));
  }
}
