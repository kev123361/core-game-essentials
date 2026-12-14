package com.longdudegames.platform.core.save;

import com.longdudegames.platform.core.Service;
import com.longdudegames.platform.core.io.AtomicFileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Persistence store for the user's meta-progression profile ({@code <dataDir>/profile.sav}), synced
 * via Steam Auto-Cloud.
 */
public final class ProfileStore implements Service {
  private final Path profileFile;
  private final SaveCodec codec;
  private final AtomicFileWriter writer;
  private final boolean compress;

  public ProfileStore(Path profileFile, SaveCodec codec, boolean compress) {
    this(profileFile, codec, new AtomicFileWriter(), compress);
  }

  public ProfileStore(
      Path profileFile, SaveCodec codec, AtomicFileWriter writer, boolean compress) {
    this.profileFile = Objects.requireNonNull(profileFile, "profileFile");
    this.codec = Objects.requireNonNull(codec, "codec");
    this.writer = Objects.requireNonNull(writer, "writer");
    this.compress = compress;
  }

  public Path profileFile() {
    return profileFile;
  }

  public boolean exists() {
    return Files.exists(profileFile) || Files.exists(AtomicFileWriter.backupPathOf(profileFile));
  }

  public SaveLoadResult load() {
    return SaveFileLoader.loadWithBackup(profileFile, codec);
  }

  public SaveMetadata save(SaveDocument document) throws IOException {
    SaveCodec.EncodedSave encoded = codec.encode(document, compress);
    writer.write(profileFile, encoded.wireBytes());
    return encoded.metadata();
  }

  public void delete() throws IOException {
    Files.deleteIfExists(profileFile);
    Files.deleteIfExists(AtomicFileWriter.backupPathOf(profileFile));
  }
}
