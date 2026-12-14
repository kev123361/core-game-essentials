package com.longdudegames.platform.core.save;

import com.longdudegames.platform.core.io.AtomicFileWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Shared file-read and {@code .bak} recovery helper used by {@link ProfileStore} and {@link
 * SlotStore}.
 */
final class SaveFileLoader {
  private static final Logger LOG = LoggerFactory.getLogger(SaveFileLoader.class);

  private SaveFileLoader() {}

  static SaveLoadResult loadWithBackup(Path primaryFile, SaveCodec codec) {
    Path backupFile = AtomicFileWriter.backupPathOf(primaryFile);
    boolean primaryExists = Files.exists(primaryFile);
    boolean backupExists = Files.exists(backupFile);

    if (!primaryExists && !backupExists) {
      return SaveLoadResult.notFound();
    }

    Throwable primaryError = null;
    if (primaryExists) {
      try {
        byte[] raw = Files.readAllBytes(primaryFile);
        SaveCodec.DecodedSave decoded = codec.decode(raw);
        return SaveLoadResult.loadedPrimary(decoded.document(), decoded.migrated());
      } catch (Exception e) {
        primaryError = e;
        LOG.warn(
            "Primary save '{}' failed to load; trying backup: {}", primaryFile, e.getMessage());
      }
    }

    if (backupExists) {
      try {
        byte[] raw = Files.readAllBytes(backupFile);
        SaveCodec.DecodedSave decoded = codec.decode(raw);
        return SaveLoadResult.recoveredFromBackup(decoded.document(), decoded.migrated());
      } catch (Exception backupError) {
        LOG.warn("Backup save '{}' also failed to load: {}", backupFile, backupError.getMessage());
        if (primaryError != null) {
          primaryError.addSuppressed(backupError);
          return SaveLoadResult.corrupt(primaryError);
        }
        return SaveLoadResult.corrupt(backupError);
      }
    }

    return SaveLoadResult.corrupt(
        primaryError != null
            ? primaryError
            : new SaveCorruptionException("Save file unreadable: " + primaryFile));
  }
}
