package com.longdudegames.platform.core.io;

import com.longdudegames.platform.core.OperatingSystem;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Objects;

/**
 * Crash-safe file writer using a same-directory temp file, {@code fsync}, rolling {@code .bak}
 * backup, atomic move, and Linux directory {@code fsync}.
 *
 * <p>On Windows, antivirus/indexer/Steam locks can cause {@code ATOMIC_MOVE} to throw {@link
 * AccessDeniedException}; writes retry with bounded exponential backoff.
 */
public final class AtomicFileWriter {
  public static final int DEFAULT_MAX_WINDOWS_ATTEMPTS = 5;
  public static final long DEFAULT_INITIAL_BACKOFF_MS = 20L;

  private final OperatingSystem os;
  private final FileOps fileOps;
  private final int maxMoveAttempts;
  private final long initialBackoffMs;
  private final Sleeper sleeper;

  public AtomicFileWriter() {
    this(
        OperatingSystem.detect(),
        FileOps.SYSTEM,
        DEFAULT_MAX_WINDOWS_ATTEMPTS,
        DEFAULT_INITIAL_BACKOFF_MS,
        Thread::sleep);
  }

  public AtomicFileWriter(
      OperatingSystem os,
      FileOps fileOps,
      int maxMoveAttempts,
      long initialBackoffMs,
      Sleeper sleeper) {
    this.os = Objects.requireNonNull(os, "os");
    this.fileOps = Objects.requireNonNull(fileOps, "fileOps");
    if (maxMoveAttempts <= 0) {
      throw new IllegalArgumentException("maxMoveAttempts must be positive");
    }
    if (initialBackoffMs < 0) {
      throw new IllegalArgumentException("initialBackoffMs must be >= 0");
    }
    this.maxMoveAttempts = maxMoveAttempts;
    this.initialBackoffMs = initialBackoffMs;
    this.sleeper = Objects.requireNonNull(sleeper, "sleeper");
  }

  public static Path tempPathOf(Path target) {
    Objects.requireNonNull(target, "target");
    return target.resolveSibling(target.getFileName().toString() + ".tmp");
  }

  public static Path backupPathOf(Path target) {
    Objects.requireNonNull(target, "target");
    return target.resolveSibling(target.getFileName().toString() + ".bak");
  }

  public void writeString(Path target, String content) throws IOException {
    Objects.requireNonNull(content, "content");
    write(target, content.getBytes(StandardCharsets.UTF_8));
  }

  public void write(Path target, byte[] data) throws IOException {
    Objects.requireNonNull(target, "target");
    Objects.requireNonNull(data, "data");

    Path normalized = target.toAbsolutePath().normalize();
    Path parent = normalized.getParent();
    if (parent != null) {
      fileOps.createDirectories(parent);
    }

    Path tmp = tempPathOf(normalized);
    Path bak = backupPathOf(normalized);

    fileOps.writeAndSync(tmp, data);

    if (fileOps.exists(normalized)) {
      fileOps.copyToBackup(normalized, bak);
    }

    moveWithRetry(tmp, normalized);

    if (os == OperatingSystem.LINUX && parent != null) {
      fileOps.syncDirectory(parent);
    }
  }

  private void moveWithRetry(Path tmp, Path target) throws IOException {
    int attempts = os == OperatingSystem.WINDOWS ? maxMoveAttempts : 1;
    long delayMs = initialBackoffMs;
    for (int attempt = 1; attempt <= attempts; attempt++) {
      try {
        fileOps.atomicMove(tmp, target);
        return;
      } catch (AtomicMoveNotSupportedException e) {
        fileOps.fallbackMove(tmp, target);
        return;
      } catch (AccessDeniedException e) {
        if (attempt == attempts) {
          throw e;
        }
        sleepUninterruptibly(delayMs);
        delayMs = Math.max(delayMs * 2, 1L);
      }
    }
  }

  private void sleepUninterruptibly(long millis) throws IOException {
    if (millis <= 0) {
      return;
    }
    try {
      sleeper.sleep(millis);
    } catch (InterruptedException ie) {
      Thread.currentThread().interrupt();
      throw new IOException("Interrupted while retrying atomic file move", ie);
    }
  }

  @FunctionalInterface
  public interface Sleeper {
    void sleep(long millis) throws InterruptedException;
  }

  /** Low-level filesystem operations abstracted for deterministic fault-injection testing. */
  public interface FileOps {
    void createDirectories(Path dir) throws IOException;

    boolean exists(Path path);

    void writeAndSync(Path tmp, byte[] data) throws IOException;

    void copyToBackup(Path source, Path backup) throws IOException;

    void atomicMove(Path tmp, Path target) throws IOException;

    void fallbackMove(Path tmp, Path target) throws IOException;

    void syncDirectory(Path dir) throws IOException;

    FileOps SYSTEM =
        new FileOps() {
          @Override
          public void createDirectories(Path dir) throws IOException {
            Files.createDirectories(dir);
          }

          @Override
          public boolean exists(Path path) {
            return Files.exists(path);
          }

          @Override
          public void writeAndSync(Path tmp, byte[] data) throws IOException {
            try (FileChannel channel =
                FileChannel.open(
                    tmp,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING,
                    StandardOpenOption.WRITE)) {
              ByteBuffer buffer = ByteBuffer.wrap(data);
              while (buffer.hasRemaining()) {
                channel.write(buffer);
              }
              channel.force(true);
            }
          }

          @Override
          public void copyToBackup(Path source, Path backup) throws IOException {
            Files.copy(source, backup, StandardCopyOption.REPLACE_EXISTING);
          }

          @Override
          public void atomicMove(Path tmp, Path target) throws IOException {
            Files.move(
                tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
          }

          @Override
          public void fallbackMove(Path tmp, Path target) throws IOException {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
          }

          @Override
          public void syncDirectory(Path dir) throws IOException {
            try (FileChannel dirChannel = FileChannel.open(dir, StandardOpenOption.READ)) {
              dirChannel.force(true);
            }
          }
        };
  }
}
