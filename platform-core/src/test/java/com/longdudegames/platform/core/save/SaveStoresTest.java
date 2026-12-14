package com.longdudegames.platform.core.save;

import static org.assertj.core.api.Assertions.assertThat;

import com.longdudegames.platform.core.io.AtomicFileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SaveStoresTest {

  record CounterData(int value) {}

  private static final SaveSection<CounterData> COUNTER =
      SaveSection.builder("game.counter", CounterData.class)
          .currentVersion(1)
          .defaultValue(new CounterData(0))
          .build();

  private static SaveCodec createCodec() {
    SaveSectionRegistry reg = new SaveSectionRegistry();
    reg.register(COUNTER);
    return new SaveCodec(reg);
  }

  private static SaveDocument doc(int value, String summary) {
    return SaveDocument.builder(
            SaveMetadata.create(
                "hexalite",
                "0.1.0",
                Instant.parse("2026-12-13T16:00:00Z"),
                value * 10L,
                summary,
                List.of()))
        .section(COUNTER, new CounterData(value))
        .build();
  }

  @Test
  void profileStoreSavesLoadsRecoversFromBackupAndReportsCorruption(@TempDir Path tempDir)
      throws IOException {
    ProfileStore store = new ProfileStore(tempDir.resolve("profile.sav"), createCodec(), true);

    assertThat(store.exists()).isFalse();
    assertThat(store.load().status()).isEqualTo(SaveLoadResult.Status.NOT_FOUND);

    store.save(doc(1, "v1"));
    store.save(doc(2, "v2"));
    assertThat(store.exists()).isTrue();
    assertThat(store.load().requireDocument().section(COUNTER).value()).isEqualTo(2);

    // Corrupt primary -> recovers v1 from .bak
    Files.writeString(store.profileFile(), "corrupt!");
    SaveLoadResult recovered = store.load();
    assertThat(recovered.status()).isEqualTo(SaveLoadResult.Status.RECOVERED_FROM_BACKUP);
    assertThat(recovered.requireDocument().section(COUNTER).value()).isEqualTo(1);

    // Corrupt backup too -> CORRUPT
    Files.writeString(AtomicFileWriter.backupPathOf(store.profileFile()), "also corrupt!");
    assertThat(store.load().status()).isEqualTo(SaveLoadResult.Status.CORRUPT);

    store.delete();
    assertThat(store.exists()).isFalse();
  }

  @Test
  void slotStoreOrdersSlotsAndRebuildsDriftedOrMissingMetaHeaders(@TempDir Path tempDir)
      throws IOException {
    SlotStore store = new SlotStore(tempDir.resolve("saves"), createCodec(), true);
    assertThat(store.hasAnyValidSave()).isFalse();

    store.save(SlotId.manual(2), doc(20, "Manual 2"));
    store.save(SlotId.AUTOSAVE, doc(10, "Auto"));
    store.save(SlotId.RUN_SUSPEND, doc(5, "Suspended"));
    store.save(SlotId.manual(1), doc(15, "Manual 1"));

    assertThat(store.hasAnyValidSave()).isTrue();
    List<SlotSummary> listed = store.listSlots();
    assertThat(listed)
        .extracting(SlotSummary::slotId)
        .containsExactly(SlotId.RUN_SUSPEND, SlotId.AUTOSAVE, SlotId.manual(1), SlotId.manual(2));
    assertThat(listed).allMatch(s -> s.isValid() && !s.metadataRebuilt());

    // Delete meta header -> readSummary rebuilds it from .sav, then next call is fast-path.
    Files.delete(store.metaPath(SlotId.manual(1)));
    SlotSummary rebuilt = store.readSummary(SlotId.manual(1)).orElseThrow();
    assertThat(rebuilt.metadataRebuilt()).isTrue();
    assertThat(rebuilt.metadata().summary()).isEqualTo("Manual 1");
    assertThat(store.metaPath(SlotId.manual(1))).exists();

    SlotSummary fastAgain = store.readSummary(SlotId.manual(1)).orElseThrow();
    assertThat(fastAgain.metadataRebuilt()).isFalse();

    // Corrupt meta header -> rebuilt cleanly.
    Files.writeString(store.metaPath(SlotId.manual(2)), "{broken");
    SlotSummary rebuiltFromCorruptMeta = store.readSummary(SlotId.manual(2)).orElseThrow();
    assertThat(rebuiltFromCorruptMeta.metadataRebuilt()).isTrue();
    assertThat(rebuiltFromCorruptMeta.metadata().summary()).isEqualTo("Manual 2");

    // Out-of-band modification of .sav (meta drift) -> detected and rebuilt.
    SaveCodec codec = createCodec();
    byte[] replacedBytes = codec.encode(doc(99, "Replaced out-of-band"), false).wireBytes();
    Path savPath = store.savePath(SlotId.AUTOSAVE);
    Files.write(savPath, replacedBytes);
    Files.setLastModifiedTime(savPath, FileTime.from(Instant.parse("2026-12-13T18:00:00Z")));

    SlotSummary drifted = store.readSummary(SlotId.AUTOSAVE).orElseThrow();
    assertThat(drifted.metadataRebuilt()).isTrue();
    assertThat(drifted.metadata().summary()).isEqualTo("Replaced out-of-band");

    // Corrupt slot with no backup shows as CORRUPT in listSlots().
    Files.writeString(store.savePath(SlotId.manual(3)), "garbage");
    SlotSummary corruptSlot = store.readSummary(SlotId.manual(3)).orElseThrow();
    assertThat(corruptSlot.status()).isEqualTo(SlotSummary.Status.CORRUPT);

    store.delete(SlotId.manual(3));
    assertThat(store.readSummary(SlotId.manual(3))).isEmpty();
  }
}
