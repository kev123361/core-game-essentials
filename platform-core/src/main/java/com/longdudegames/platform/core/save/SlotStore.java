package com.longdudegames.platform.core.save;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.longdudegames.platform.core.Service;
import com.longdudegames.platform.core.io.AtomicFileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Manages manual save slots, {@code autosave}, and {@code run-suspend} under {@code <savesDir>}.
 *
 * <p>Each slot writes {@code <slot>.sav} first and a small {@code <slot>.meta.json} header second.
 * Listing reads only the headers on the happy path; if a header is missing, corrupt, or out of sync
 * with {@code <slot>.sav}, it is automatically rebuilt from the save file.
 */
public final class SlotStore implements Service {
  public static final String SAVE_EXTENSION = ".sav";
  public static final String META_EXTENSION = ".meta.json";
  private static final Logger LOG = LoggerFactory.getLogger(SlotStore.class);

  private final Path savesDir;
  private final SaveCodec codec;
  private final AtomicFileWriter writer;
  private final ObjectMapper metaMapper;
  private final boolean compress;

  public SlotStore(Path savesDir, SaveCodec codec, boolean compress) {
    this(savesDir, codec, new AtomicFileWriter(), compress);
  }

  public SlotStore(Path savesDir, SaveCodec codec, AtomicFileWriter writer, boolean compress) {
    this.savesDir = Objects.requireNonNull(savesDir, "savesDir");
    this.codec = Objects.requireNonNull(codec, "codec");
    this.writer = Objects.requireNonNull(writer, "writer");
    this.metaMapper = SaveCodec.defaultObjectMapper();
    this.compress = compress;
  }

  public Path savesDir() {
    return savesDir;
  }

  public Path savePath(SlotId slotId) {
    Objects.requireNonNull(slotId, "slotId");
    return savesDir.resolve(slotId.value() + SAVE_EXTENSION);
  }

  public Path metaPath(SlotId slotId) {
    Objects.requireNonNull(slotId, "slotId");
    return savesDir.resolve(slotId.value() + META_EXTENSION);
  }

  /** Writes {@code <slot>.sav} atomically first, then writes {@code <slot>.meta.json} second. */
  public SaveMetadata save(SlotId slotId, SaveDocument document) throws IOException {
    Objects.requireNonNull(slotId, "slotId");
    SaveCodec.EncodedSave encoded = codec.encode(document, compress);
    Path savFile = savePath(slotId);
    writer.write(savFile, encoded.wireBytes());
    writeMetaBestEffort(slotId, savFile, encoded.metadata());
    return encoded.metadata();
  }

  public SaveLoadResult load(SlotId slotId) {
    Objects.requireNonNull(slotId, "slotId");
    return SaveFileLoader.loadWithBackup(savePath(slotId), codec);
  }

  /**
   * Reads a slot's summary from {@code .meta.json}, automatically rebuilding the header from {@code
   * .sav} if the header is missing, corrupt, or out of sync with the save file's size/timestamp.
   */
  public Optional<SlotSummary> readSummary(SlotId slotId) {
    Objects.requireNonNull(slotId, "slotId");
    Path savFile = savePath(slotId);
    Path bakFile = AtomicFileWriter.backupPathOf(savFile);
    boolean savExists = Files.exists(savFile);
    boolean bakExists = Files.exists(bakFile);
    if (!savExists && !bakExists) {
      return Optional.empty();
    }

    if (savExists) {
      Optional<SaveMetadata> fastMeta = tryReadFreshMeta(slotId, savFile);
      if (fastMeta.isPresent()) {
        return Optional.of(
            new SlotSummary(slotId, SlotSummary.Status.VALID, fastMeta.get(), false));
      }
    }

    // Rebuild header from the actual save file (with .bak fallback).
    SaveLoadResult loaded = load(slotId);
    if (!loaded.isSuccess()) {
      return Optional.of(new SlotSummary(slotId, SlotSummary.Status.CORRUPT, null, false));
    }

    SaveMetadata metadata = loaded.requireDocument().metadata();
    if (savExists && loaded.status() == SaveLoadResult.Status.LOADED_PRIMARY) {
      writeMetaBestEffort(slotId, savFile, metadata);
    }
    return Optional.of(new SlotSummary(slotId, SlotSummary.Status.VALID, metadata, true));
  }

  public List<SlotSummary> listSlots() throws IOException {
    if (!Files.isDirectory(savesDir)) {
      return List.of();
    }
    Set<SlotId> discovered = new TreeSet<>();
    try (Stream<Path> entries = Files.list(savesDir)) {
      entries.forEach(path -> {
        String name = path.getFileName().toString();
        String id = extractSlotId(name);
        if (id != null) {
          try {
            discovered.add(SlotId.of(id));
          } catch (IllegalArgumentException ignored) {
            LOG.debug("Ignoring non-slot file in saves dir: {}", name);
          }
        }
      });
    }
    List<SlotSummary> summaries = new ArrayList<>();
    for (SlotId slotId : discovered) {
      readSummary(slotId).ifPresent(summaries::add);
    }
    return List.copyOf(summaries);
  }

  public boolean hasAnyValidSave() throws IOException {
    for (SlotSummary summary : listSlots()) {
      if (summary.isValid()) {
        return true;
      }
    }
    return false;
  }

  public void delete(SlotId slotId) throws IOException {
    Objects.requireNonNull(slotId, "slotId");
    Path savFile = savePath(slotId);
    Path metaFile = metaPath(slotId);
    Files.deleteIfExists(savFile);
    Files.deleteIfExists(AtomicFileWriter.backupPathOf(savFile));
    Files.deleteIfExists(metaFile);
    Files.deleteIfExists(AtomicFileWriter.backupPathOf(metaFile));
  }

  private Optional<SaveMetadata> tryReadFreshMeta(SlotId slotId, Path savFile) {
    Path metaFile = metaPath(slotId);
    if (!Files.exists(metaFile)) {
      return Optional.empty();
    }
    try {
      long actualSize = Files.size(savFile);
      long actualMtime = Files.getLastModifiedTime(savFile).toMillis();
      SlotMetaFile parsed = metaMapper.readValue(Files.readAllBytes(metaFile), SlotMetaFile.class);
      if (parsed == null || parsed.metadata() == null) {
        return Optional.empty();
      }
      if (parsed.saveFileSizeBytes() != actualSize
          || parsed.saveLastModifiedMillis() != actualMtime) {
        LOG.info("Slot '{}' meta header drifted from save file; rebuilding.", slotId);
        return Optional.empty();
      }
      return Optional.of(parsed.metadata());
    } catch (Exception e) {
      LOG.warn("Slot '{}' meta header unreadable; rebuilding: {}", slotId, e.getMessage());
      return Optional.empty();
    }
  }

  private void writeMetaBestEffort(SlotId slotId, Path savFile, SaveMetadata metadata) {
    try {
      long size = Files.size(savFile);
      long mtime = Files.getLastModifiedTime(savFile).toMillis();
      SlotMetaFile metaFile = new SlotMetaFile(metadata, size, mtime);
      byte[] bytes = metaMapper.writeValueAsBytes(metaFile);
      writer.write(metaPath(slotId), bytes);
    } catch (IOException e) {
      LOG.warn("Failed to write meta header for slot '{}': {}", slotId, e.getMessage());
    }
  }

  private static String extractSlotId(String fileName) {
    if (fileName.endsWith(SAVE_EXTENSION)) {
      return fileName.substring(0, fileName.length() - SAVE_EXTENSION.length());
    }
    if (fileName.endsWith(SAVE_EXTENSION + ".bak")) {
      return fileName.substring(0, fileName.length() - (SAVE_EXTENSION + ".bak").length());
    }
    return null;
  }

  record SlotMetaFile(SaveMetadata metadata, long saveFileSizeBytes, long saveLastModifiedMillis) {}
}
