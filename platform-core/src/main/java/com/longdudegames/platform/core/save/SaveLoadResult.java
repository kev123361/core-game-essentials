package com.longdudegames.platform.core.save;

import java.util.Objects;
import java.util.Optional;

/** Outcome of loading a save file (with automatic {@code .bak} fallback). */
public final class SaveLoadResult {

  public enum Status {
    LOADED_PRIMARY,
    RECOVERED_FROM_BACKUP,
    NOT_FOUND,
    CORRUPT
  }

  private final Status status;
  private final SaveDocument document;
  private final boolean migrated;
  private final Throwable error;

  private SaveLoadResult(Status status, SaveDocument document, boolean migrated, Throwable error) {
    this.status = Objects.requireNonNull(status, "status");
    this.document = document;
    this.migrated = migrated;
    this.error = error;
  }

  public static SaveLoadResult loadedPrimary(SaveDocument doc, boolean migrated) {
    return new SaveLoadResult(
        Status.LOADED_PRIMARY, Objects.requireNonNull(doc, "doc"), migrated, null);
  }

  public static SaveLoadResult recoveredFromBackup(SaveDocument doc, boolean migrated) {
    return new SaveLoadResult(
        Status.RECOVERED_FROM_BACKUP, Objects.requireNonNull(doc, "doc"), migrated, null);
  }

  public static SaveLoadResult notFound() {
    return new SaveLoadResult(Status.NOT_FOUND, null, false, null);
  }

  public static SaveLoadResult corrupt(Throwable error) {
    return new SaveLoadResult(Status.CORRUPT, null, false, Objects.requireNonNull(error, "error"));
  }

  public Status status() {
    return status;
  }

  public boolean isSuccess() {
    return status == Status.LOADED_PRIMARY || status == Status.RECOVERED_FROM_BACKUP;
  }

  public boolean migrated() {
    return migrated;
  }

  public Optional<SaveDocument> document() {
    return Optional.ofNullable(document);
  }

  public SaveDocument requireDocument() {
    if (document == null) {
      throw new IllegalStateException(
          "SaveLoadResult has no document (status=" + status + ")", error);
    }
    return document;
  }

  public Optional<Throwable> error() {
    return Optional.ofNullable(error);
  }
}
