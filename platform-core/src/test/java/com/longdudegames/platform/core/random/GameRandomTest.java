package com.longdudegames.platform.core.random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GameRandomTest {

  @Test
  void sameSeedProducesIdenticalSequencesAcrossInstances() {
    GameRandom a = GameRandom.fromSeed(42L);
    GameRandom b = GameRandom.fromSeed(42L);

    for (int i = 0; i < 100; i++) {
      assertThat(a.nextLong()).isEqualTo(b.nextLong());
      assertThat(a.nextInt(100)).isEqualTo(b.nextInt(100));
      assertThat(a.nextDouble()).isEqualTo(b.nextDouble());
      assertThat(a.nextFloat()).isEqualTo(b.nextFloat());
    }
  }

  @Test
  void producesPinnedGoldenValuesForFixedSeed() {
    // Independently computed reference vectors for SplitMix64 and xoshiro256**.
    SplitMix64 sm = new SplitMix64(1L);
    assertThat(sm.nextLong()).isEqualTo(-7995527694508729151L);

    GameRandom rng = GameRandom.fromSeed(123456789L);
    assertThat(rng.nextLong()).isEqualTo(-3319538800208704318L);
    assertThat(rng.nextLong()).isEqualTo(-2180975897313532600L);
    assertThat(rng.nextLong()).isEqualTo(1514321867679316104L);
  }

  @Test
  void namedSubStreamsAreDeterministicAndIsolated() {
    GameRandom r1 = GameRandom.fromSeed(999L);
    GameRandom r2 = GameRandom.fromSeed(999L);

    // Draw heavily from "combat" on r1; "loot" must remain identical to r2.
    for (int i = 0; i < 50; i++) {
      r1.stream("combat").nextLong();
      r1.nextLong();
    }

    assertThat(r1.stream("loot").nextLong()).isEqualTo(r2.stream("loot").nextLong());
    assertThat(r1.stream("loot").nextInt(1000)).isEqualTo(r2.stream("loot").nextInt(1000));
    assertThat(r1.stream("loot").nextLong()).isNotEqualTo(r2.stream("combat").nextLong());
  }

  @Test
  void snapshotAndRestoreRoundTripsViaJsonForRootAndSubStreams() throws Exception {
    ObjectMapper mapper = new ObjectMapper();
    GameRandom original = GameRandom.fromSeed(777L);

    // Advance root and multiple sub-streams.
    original.nextLong();
    original.nextInt(50);
    original.stream("loot").nextInt(100);
    original.stream("shuffle").nextLong();
    original.stream("shuffle").nextLong();

    String json = mapper.writeValueAsString(original.snapshot());
    GameRandom.Snapshot parsed = mapper.readValue(json, GameRandom.Snapshot.class);
    GameRandom restored = GameRandom.restore(parsed);

    for (int i = 0; i < 25; i++) {
      assertThat(restored.nextLong()).isEqualTo(original.nextLong());
      assertThat(restored.stream("loot").nextLong()).isEqualTo(original.stream("loot").nextLong());
      assertThat(restored.stream("shuffle").nextInt(1000))
          .isEqualTo(original.stream("shuffle").nextInt(1000));
      // Even a sub-stream not touched prior to snapshot must match deterministically.
      assertThat(restored.stream("untouched").nextLong())
          .isEqualTo(original.stream("untouched").nextLong());
    }
  }

  @Test
  void shuffleAndPickAreDeterministicAndBounded() {
    List<String> deckA = new ArrayList<>(List.of("farm", "hut", "mine", "barracks", "market"));
    List<String> deckB = new ArrayList<>(deckA);

    GameRandom a = GameRandom.fromSeed(31415L);
    GameRandom b = GameRandom.fromSeed(31415L);
    a.shuffle(deckA);
    b.shuffle(deckB);

    assertThat(deckA)
        .isEqualTo(deckB)
        .containsExactlyInAnyOrderElementsOf(List.of("farm", "hut", "mine", "barracks", "market"));
    assertThat(a.pick(deckA)).isEqualTo(b.pick(deckB));

    for (int i = 0; i < 200; i++) {
      int v = a.nextInt(-10, 10);
      assertThat(v).isGreaterThanOrEqualTo(-10).isLessThan(10);
      assertThat(a.nextDouble()).isGreaterThanOrEqualTo(0.0).isLessThan(1.0);
      assertThat(a.nextFloat()).isGreaterThanOrEqualTo(0.0f).isLessThan(1.0f);
    }
  }

  @Test
  void validatesInvalidInputsAndCorruptSnapshots() {
    GameRandom rng = GameRandom.fromSeed(1L);
    assertThatThrownBy(() -> rng.nextInt(0)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> rng.nextInt(5, 5)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> rng.nextBoolean(-0.1)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> rng.nextBoolean(1.1)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> rng.pick(List.of())).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> rng.stream("  ")).isInstanceOf(IllegalArgumentException.class);

    assertThatThrownBy(() ->
            GameRandom.restore(new GameRandom.Snapshot(1L, new long[] {0, 0, 0, 0}, Map.of())))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () -> GameRandom.restore(new GameRandom.Snapshot(1L, new long[] {1, 2}, Map.of())))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
