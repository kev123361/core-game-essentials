package com.longdudegames.platform.core.save;

/** Thrown when a save file fails framing, gzip, checksum, JSON, or schema validation. */
public class SaveCorruptionException extends RuntimeException {
  public SaveCorruptionException(String message) {
    super(message);
  }

  public SaveCorruptionException(String message, Throwable cause) {
    super(message, cause);
  }
}
