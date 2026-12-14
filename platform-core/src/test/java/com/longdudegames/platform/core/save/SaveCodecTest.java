package com.longdudegames.platform.core.save;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.longdudegames.platform.core.random.GameRandom;
import com.longdudegames.platform.core.registry.Registry;
import com.longdudegames.platform.core.registry.RegistryKey;
import com.longdudegames.platform.core.registry.ResourceId;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class SaveCodecTest {

  record RunState(int turn, int food, GameRandom.Snapshot rng) {}

  record ExtraStats(int wins) {}

  @Test
  void roundTripsPlainAndGzipWithCrossModeAutodetectionAndUnknownSections() {
    SaveSection<RunState> runSection =
        SaveSection.builder("game.run", RunState.class)
            .currentVersion(1)
            .defaultValue(() -> new RunState(1, 5, GameRandom.fromSeed(1L).snapshot()))
            .build();
    SaveSectionRegistry registry = new SaveSectionRegistry();
    registry.register(runSection);
    SaveCodec codec = new SaveCodec(registry);

    GameRandom rng = GameRandom.fromSeed(42L);
    rng.stream("loot").nextInt(100);

    ObjectNode modData = new ObjectMapper().createObjectNode();
    modData.put("relicCount", 4);

    SaveDocument doc =
        SaveDocument.builder(
                SaveMetadata.create(
                    "hexalite",
                    "0.1.0",
                    Instant.parse("2026-12-13T16:00:00Z"),
                    900,
                    "Turn 5",
                    List.of(ModRecord.base("0.1.0"), new ModRecord("relic_pack", "2.1.0"))))
            .section(runSection, new RunState(5, 12, rng.snapshot()))
            .unknownSection("relic_pack.state", new SaveDocument.RawSection(2, modData))
            .build();

    SaveCodec.EncodedSave plain = codec.encode(doc, false);
    SaveCodec.EncodedSave gzipped = codec.encode(doc, true);

    assertThat(SaveCodec.isGzip(plain.wireBytes())).isFalse();
    assertThat(SaveCodec.isGzip(gzipped.wireBytes())).isTrue();
    assertThat(plain.metadata().payloadChecksum()).isEqualTo(gzipped.metadata().payloadChecksum());

    SaveCodec.DecodedSave fromPlain = codec.decode(plain.wireBytes());
    SaveCodec.DecodedSave fromGzip = codec.decode(gzipped.wireBytes());

    for (SaveCodec.DecodedSave decoded : List.of(fromPlain, fromGzip)) {
      assertThat(decoded.migrated()).isFalse();
      assertThat(decoded.document().section(runSection).turn()).isEqualTo(5);
      assertThat(decoded.document().section(runSection).food()).isEqualTo(12);
      assertThat(
              GameRandom.restore(decoded.document().section(runSection).rng()).stream("loot")
                  .nextLong())
          .isEqualTo(rng.stream("loot").nextLong());
      assertThat(decoded.document().unknownSections()).containsKey("relic_pack.state");
      assertThat(decoded.document().unknownSections().get("relic_pack.state").version())
          .isEqualTo(2);
      assertThat(
              decoded
                  .document()
                  .unknownSections()
                  .get("relic_pack.state")
                  .data()
                  .get("relicCount")
                  .asInt())
          .isEqualTo(4);
      // Re-instantiate rng for second iteration comparison.
      rng = GameRandom.fromSeed(42L);
      rng.stream("loot").nextInt(100);
    }
  }

  @Test
  void detectsSingleByteTamperingAndCorruptGzipTrailer() {
    SaveSection<ExtraStats> stats =
        SaveSection.builder("game.stats", ExtraStats.class)
            .currentVersion(1)
            .defaultValue(new ExtraStats(0))
            .build();
    SaveSectionRegistry registry = new SaveSectionRegistry();
    registry.register(stats);
    SaveCodec codec = new SaveCodec(registry);

    SaveDocument doc =
        SaveDocument.builder(
                SaveMetadata.create("hexalite", "0.1.0", Instant.now(), 10, "ok", List.of()))
            .section(stats, new ExtraStats(3))
            .build();

    byte[] plain = codec.encode(doc, false).wireBytes();
    plain[plain.length - 3] ^= 0x01;
    assertThatThrownBy(() -> codec.decode(plain))
        .isInstanceOf(SaveCorruptionException.class)
        .hasMessageContaining("checksum mismatch");

    byte[] gzipped = codec.encode(doc, true).wireBytes();
    // Flip a bit in the gzip CRC32 trailer (last 8 bytes hold CRC32 + ISIZE).
    gzipped[gzipped.length - 6] ^= 0x01;
    assertThatThrownBy(() -> codec.decode(gzipped)).isInstanceOf(SaveCorruptionException.class);
  }

  @Test
  void rejectsFutureSectionVersionsAndIncompleteMigrationChains() {
    assertThatThrownBy(() ->
            SaveSection.builder("broken", ExtraStats.class)
                .currentVersion(3)
                .defaultValue(new ExtraStats(0))
                .migration(SectionMigration.step(1, n -> {}))
                .build())
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("missing step from v2");

    SaveSection<ExtraStats> v2Section =
        SaveSection.builder("game.stats", ExtraStats.class)
            .currentVersion(2)
            .defaultValue(new ExtraStats(0))
            .migration(SectionMigration.step(1, n -> {}))
            .build();
    SaveSectionRegistry writerReg = new SaveSectionRegistry();
    writerReg.register(v2Section);
    SaveCodec writerCodec = new SaveCodec(writerReg);

    byte[] v2Bytes =
        writerCodec
            .encode(
                SaveDocument.builder(
                        SaveMetadata.create(
                            "hexalite", "0.2.0", Instant.now(), 10, "v2", List.of()))
                    .section(v2Section, new ExtraStats(9))
                    .build(),
                false)
            .wireBytes();

    SaveSection<ExtraStats> v1Section =
        SaveSection.builder("game.stats", ExtraStats.class)
            .currentVersion(1)
            .defaultValue(new ExtraStats(0))
            .build();
    SaveSectionRegistry oldReg = new SaveSectionRegistry();
    oldReg.register(v1Section);
    SaveCodec oldCodec = new SaveCodec(oldReg);

    assertThatThrownBy(() -> oldCodec.decode(v2Bytes))
        .isInstanceOf(SaveVersionTooNewException.class);
  }

  @Test
  void resolvesMissingContentIdsIntoPlaceholdersWithoutThrowing() {
    Registry<String> cards = new Registry<>(RegistryKey.of(ResourceId.base("cards"), String.class));
    cards.register(ResourceId.base("farm"), "Farm Card");

    MissingContent.ResolvedContent<String> present =
        MissingContent.resolve(cards, ResourceId.base("farm"));
    MissingContent.ResolvedContent<String> missing =
        MissingContent.resolve(cards, ResourceId.parse("removed_mod:cursed_farm"));

    assertThat(present.isPresent()).isTrue();
    assertThat(((MissingContent.ResolvedContent.Present<String>) present).value())
        .isEqualTo("Farm Card");

    assertThat(missing.isPresent()).isFalse();
    MissingContent placeholder =
        ((MissingContent.ResolvedContent.Missing<String>) missing).missing();
    assertThat(placeholder.id()).isEqualTo(ResourceId.parse("removed_mod:cursed_farm"));
    assertThat(placeholder.registryId()).isEqualTo(ResourceId.base("cards"));
  }
}
