package com.longdudegames.platform.core.save;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.longdudegames.platform.core.random.GameRandom;
import com.longdudegames.platform.core.registry.ResourceId;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 1,000-iteration deterministic randomized save/load round-trip test required by P4. */
class SaveRoundTripFuzzTest {

  record FuzzRun(int turn, int food, int gold, List<ResourceId> deck, GameRandom.Snapshot rng) {}

  private static final SaveSection<FuzzRun> RUN_SECTION =
      SaveSection.builder("game.fuzz_run", FuzzRun.class)
          .currentVersion(1)
          .defaultValue(() -> new FuzzRun(0, 0, 0, List.of(), GameRandom.fromSeed(1L).snapshot()))
          .build();

  @Test
  void thousandIterationRandomizedRoundTrip(@TempDir Path tempDir) throws Exception {
    SaveSectionRegistry registry = new SaveSectionRegistry();
    registry.register(RUN_SECTION);
    SaveCodec codec = new SaveCodec(registry);
    ObjectMapper mapper = new ObjectMapper();

    GameRandom fuzz = GameRandom.fromSeed(20261213L);
    List<String> summaries =
        List.of(
            "",
            "Turn 1",
            "Quotes \"and\" \\backslashes\\",
            "Unicode: ⚔️ Hexalite — Tier III",
            "Line1\nLine2");
    List<ResourceId> cardPool =
        List.of(
            ResourceId.base("farm"),
            ResourceId.base("foresters_hut"),
            ResourceId.base("mine"),
            ResourceId.base("barracks"),
            ResourceId.parse("mod_a:dragon_knight"),
            ResourceId.parse("mod_b:market/grand"));

    SlotStore plainStore = new SlotStore(tempDir.resolve("saves"), codec, false);
    SlotStore gzipStore = new SlotStore(tempDir.resolve("saves"), codec, true);

    for (int i = 0; i < 1000; i++) {
      boolean compress = fuzz.nextBoolean();
      SlotId slot = SlotId.manual((i % 5) + 1);
      GameRandom runRng = GameRandom.fromSeed(fuzz.nextLong());
      runRng.stream("draw").nextInt(100);
      long expectedNextDraw = runRng.stream("draw").nextLong();
      // Re-create identical pre-draw state for saving:
      GameRandom savedRng = GameRandom.fromSeed(runRng.seed());
      savedRng.stream("draw").nextInt(100);

      int deckSize = fuzz.nextInt(1, 8);
      List<ResourceId> deck = new ArrayList<>(deckSize);
      for (int c = 0; c < deckSize; c++) {
        deck.add(fuzz.pick(cardPool));
      }

      FuzzRun runData =
          new FuzzRun(
              fuzz.nextInt(1, 500),
              fuzz.nextInt(0, 10_000),
              fuzz.nextInt(0, 10_000),
              List.copyOf(deck),
              savedRng.snapshot());

      SaveMetadata meta =
          SaveMetadata.create(
              "hexalite",
              "0.1." + fuzz.nextInt(10),
              Instant.ofEpochSecond(1_700_000_000L + fuzz.nextInt(10_000_000)),
              fuzz.nextInt(0, 100_000),
              fuzz.pick(summaries) + " #" + i,
              List.of(ModRecord.base("0.1.0"), new ModRecord("mod_" + (i % 3), "1.0." + (i % 4))));

      SaveDocument.Builder builder = SaveDocument.builder(meta).section(RUN_SECTION, runData);
      int unknownCount = fuzz.nextInt(0, 3);
      for (int u = 0; u < unknownCount; u++) {
        ObjectNode node = mapper.createObjectNode();
        node.put("counter", fuzz.nextInt(1000));
        node.put("flag", fuzz.nextBoolean());
        builder.unknownSection("unknown.mod_" + u, new SaveDocument.RawSection(u + 1, node));
      }

      SaveDocument original = builder.build();
      SlotStore writerStore = compress ? gzipStore : plainStore;
      SlotStore readerStore = fuzz.nextBoolean() ? gzipStore : plainStore;

      SaveMetadata writtenMeta = writerStore.save(slot, original);
      SaveLoadResult loaded = readerStore.load(slot);

      assertThat(loaded.status()).isEqualTo(SaveLoadResult.Status.LOADED_PRIMARY);
      SaveDocument restored = loaded.requireDocument();
      assertThat(restored.metadata()).isEqualTo(writtenMeta);
      assertThat(restored.section(RUN_SECTION).turn()).isEqualTo(runData.turn());
      assertThat(restored.section(RUN_SECTION).food()).isEqualTo(runData.food());
      assertThat(restored.section(RUN_SECTION).gold()).isEqualTo(runData.gold());
      assertThat(restored.section(RUN_SECTION).deck()).isEqualTo(runData.deck());
      assertThat(GameRandom.restore(restored.section(RUN_SECTION).rng()).stream("draw").nextLong())
          .isEqualTo(expectedNextDraw);
      assertThat(restored.unknownSections().keySet())
          .isEqualTo(original.unknownSections().keySet());
    }
  }
}
