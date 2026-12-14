package com.longdudegames.platform.core.save;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/** Metadata stored in both the save envelope and the lightweight {@code .meta.json} header. */
public record SaveMetadata(
    int envelopeSchema,
    String gameId,
    String gameVersion,
    Instant savedAt,
    long playtimeSeconds,
    String summary,
    List<ModRecord> mods,
    String payloadChecksum) {

  public static final int CURRENT_ENVELOPE_SCHEMA = 1;

  public SaveMetadata {
    if (envelopeSchema <= 0) {
      throw new IllegalArgumentException("envelopeSchema must be positive");
    }
    if (gameId == null || gameId.isBlank()) {
      throw new IllegalArgumentException("gameId must not be blank");
    }
    if (gameVersion == null || gameVersion.isBlank()) {
      throw new IllegalArgumentException("gameVersion must not be blank");
    }
    Objects.requireNonNull(savedAt, "savedAt");
    if (playtimeSeconds < 0) {
      throw new IllegalArgumentException("playtimeSeconds must be >= 0");
    }
    summary = summary == null ? "" : summary;
    mods =
        mods == null || mods.isEmpty() ? List.of(ModRecord.base(gameVersion)) : List.copyOf(mods);
    payloadChecksum = payloadChecksum == null ? "" : payloadChecksum;
  }

  public static SaveMetadata create(
      String gameId,
      String gameVersion,
      Instant savedAt,
      long playtimeSeconds,
      String summary,
      List<ModRecord> mods) {
    return new SaveMetadata(
        CURRENT_ENVELOPE_SCHEMA, gameId, gameVersion, savedAt, playtimeSeconds, summary, mods, "");
  }

  public SaveMetadata withPayloadChecksum(String checksum) {
    return new SaveMetadata(
        envelopeSchema, gameId, gameVersion, savedAt, playtimeSeconds, summary, mods, checksum);
  }
}
