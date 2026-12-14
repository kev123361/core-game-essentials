package com.longdudegames.platform.core.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.longdudegames.platform.core.OperatingSystem;
import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AtomicFileWriterTest {

  @Test
  void writesAtomicallyAndCreatesRollingBackupOnSubsequentWrite(@TempDir Path tempDir)
      throws IOException {
    Path target = tempDir.resolve("nested/settings.json");
    AtomicFileWriter writer = new AtomicFileWriter();

    writer.writeString(target, "{\"v\":1}");
    assertThat(Files.readString(target)).isEqualTo("{\"v\":1}");
    assertThat(AtomicFileWriter.backupPathOf(target)).doesNotExist();
    assertThat(AtomicFileWriter.tempPathOf(target)).doesNotExist();

    writer.writeString(target, "{\"v\":2}");
    assertThat(Files.readString(target)).isEqualTo("{\"v\":2}");
    assertThat(Files.readString(AtomicFileWriter.backupPathOf(target))).isEqualTo("{\"v\":1}");
    assertThat(AtomicFileWriter.tempPathOf(target)).doesNotExist();
  }

  @Test
  void crashDuringTempWriteLeavesExistingPrimaryUntouched(@TempDir Path tempDir)
      throws IOException {
    Path target = tempDir.resolve("save.json");
    Files.writeString(target, "{\"good\":true}");

    AtomicFileWriter.FileOps failingOps =
        new DelegatingFileOps() {
          @Override
          public void writeAndSync(Path tmp, byte[] data) throws IOException {
            Files.writeString(tmp, "{\"partial\":");
            throw new IOException("Simulated power loss");
          }
        };

    AtomicFileWriter writer =
        new AtomicFileWriter(OperatingSystem.LINUX, failingOps, 3, 1L, ms -> {});

    assertThatThrownBy(() -> writer.writeString(target, "{\"v\":2}"))
        .isInstanceOf(IOException.class)
        .hasMessageContaining("Simulated power loss");
    assertThat(Files.readString(target)).isEqualTo("{\"good\":true}");
  }

  @Test
  void windowsRetriesAccessDeniedWithBackoffAndSkipsDirFsync(@TempDir Path tempDir)
      throws IOException {
    Path target = tempDir.resolve("settings.json");
    AtomicInteger moveAttempts = new AtomicInteger();
    AtomicInteger dirSyncCalls = new AtomicInteger();
    List<Long> sleeps = new ArrayList<>();

    AtomicFileWriter.FileOps flakyWindowsOps =
        new DelegatingFileOps() {
          @Override
          public void atomicMove(Path tmp, Path dest) throws IOException {
            if (moveAttempts.incrementAndGet() < 3) {
              throw new AccessDeniedException(dest.toString());
            }
            super.atomicMove(tmp, dest);
          }

          @Override
          public void syncDirectory(Path dir) throws IOException {
            dirSyncCalls.incrementAndGet();
          }
        };

    AtomicFileWriter writer =
        new AtomicFileWriter(OperatingSystem.WINDOWS, flakyWindowsOps, 5, 10L, sleeps::add);

    writer.writeString(target, "{\"ok\":true}");

    assertThat(Files.readString(target)).isEqualTo("{\"ok\":true}");
    assertThat(moveAttempts.get()).isEqualTo(3);
    assertThat(sleeps).containsExactly(10L, 20L);
    assertThat(dirSyncCalls.get()).isZero();
  }

  @Test
  void linuxSyncsParentDirectoryAndFallsBackWhenAtomicMoveUnsupported(@TempDir Path tempDir)
      throws IOException {
    Path target = tempDir.resolve("settings.json");
    AtomicInteger dirSyncCalls = new AtomicInteger();
    AtomicInteger fallbackCalls = new AtomicInteger();

    AtomicFileWriter.FileOps ops =
        new DelegatingFileOps() {
          @Override
          public void atomicMove(Path tmp, Path dest) throws IOException {
            throw new AtomicMoveNotSupportedException(tmp.toString(), dest.toString(), "test");
          }

          @Override
          public void fallbackMove(Path tmp, Path dest) throws IOException {
            fallbackCalls.incrementAndGet();
            super.fallbackMove(tmp, dest);
          }

          @Override
          public void syncDirectory(Path dir) throws IOException {
            dirSyncCalls.incrementAndGet();
            if (OperatingSystem.detect() == OperatingSystem.LINUX) {
              super.syncDirectory(dir);
            }
          }
        };

    AtomicFileWriter writer = new AtomicFileWriter(OperatingSystem.LINUX, ops, 1, 0L, ms -> {});
    writer.writeString(target, "{\"linux\":true}");

    assertThat(Files.readString(target)).isEqualTo("{\"linux\":true}");
    assertThat(fallbackCalls.get()).isEqualTo(1);
    assertThat(dirSyncCalls.get()).isEqualTo(1);
  }

  private static class DelegatingFileOps implements AtomicFileWriter.FileOps {
    @Override
    public void createDirectories(Path dir) throws IOException {
      SYSTEM.createDirectories(dir);
    }

    @Override
    public boolean exists(Path path) {
      return SYSTEM.exists(path);
    }

    @Override
    public void writeAndSync(Path tmp, byte[] data) throws IOException {
      SYSTEM.writeAndSync(tmp, data);
    }

    @Override
    public void copyToBackup(Path source, Path backup) throws IOException {
      SYSTEM.copyToBackup(source, backup);
    }

    @Override
    public void atomicMove(Path tmp, Path target) throws IOException {
      SYSTEM.atomicMove(tmp, target);
    }

    @Override
    public void fallbackMove(Path tmp, Path target) throws IOException {
      SYSTEM.fallbackMove(tmp, target);
    }

    @Override
    public void syncDirectory(Path dir) throws IOException {
      SYSTEM.syncDirectory(dir);
    }
  }
}
