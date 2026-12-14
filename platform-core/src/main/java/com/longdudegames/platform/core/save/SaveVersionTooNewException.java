package com.longdudegames.platform.core.save;

/** Thrown when a save section has a higher schema version than this build supports. */
public final class SaveVersionTooNewException extends SaveCorruptionException {
  private final String sectionId;
  private final int foundVersion;
  private final int supportedVersion;

  public SaveVersionTooNewException(String sectionId, int foundVersion, int supportedVersion) {
    super(
        "Section '"
            + sectionId
            + "' has version v"
            + foundVersion
            + ", newer than supported v"
            + supportedVersion);
    this.sectionId = sectionId;
    this.foundVersion = foundVersion;
    this.supportedVersion = supportedVersion;
  }

  public String sectionId() {
    return sectionId;
  }

  public int foundVersion() {
    return foundVersion;
  }

  public int supportedVersion() {
    return supportedVersion;
  }
}
