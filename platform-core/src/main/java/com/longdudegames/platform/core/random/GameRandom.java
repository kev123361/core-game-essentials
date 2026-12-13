package com.longdudegames.platform.core.random;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Deterministic, serializable PRNG based on {@code xoshiro256**} seeded via {@link SplitMix64}.
 *
 * <p>Supports named independent sub-streams (e.g. {@code stream("loot")}, {@code
 * stream("shuffle")}) and full state snapshots for reproducible save/reload across JDK versions.
 */
public final class GameRandom {
  private static final int STATE_LENGTH = 4;

  private final long seed;
  private long s0;
  private long s1;
  private long s2;
  private long s3;
  private final Map<String, GameRandom> streams = new LinkedHashMap<>();

  private GameRandom(long seed, long s0, long s1, long s2, long s3) {
    if ((s0 | s1 | s2 | s3) == 0L) {
      throw new IllegalArgumentException("xoshiro256** state must not be all zeros");
    }
    this.seed = seed;
    this.s0 = s0;
    this.s1 = s1;
    this.s2 = s2;
    this.s3 = s3;
  }

  /** Creates a deterministic generator initialized from {@code seed} via {@link SplitMix64}. */
  public static GameRandom fromSeed(long seed) {
    SplitMix64 splitMix = new SplitMix64(seed);
    long a = splitMix.nextLong();
    long b = splitMix.nextLong();
    long c = splitMix.nextLong();
    long d = splitMix.nextLong();
    if ((a | b | c | d) == 0L) {
      a = 0x9e3779b97f4a7c15L;
    }
    return new GameRandom(seed, a, b, c, d);
  }

  /** Restores a generator and all of its named sub-streams from a {@link Snapshot}. */
  public static GameRandom restore(Snapshot snapshot) {
    Objects.requireNonNull(snapshot, "snapshot");
    long[] state = snapshot.state();
    if (state == null || state.length != STATE_LENGTH) {
      throw new IllegalArgumentException("Snapshot state must have length " + STATE_LENGTH);
    }
    GameRandom rng = new GameRandom(snapshot.seed(), state[0], state[1], state[2], state[3]);
    if (snapshot.streams() != null) {
      for (Map.Entry<String, Snapshot> entry : snapshot.streams().entrySet()) {
        String name = requireValidStreamName(entry.getKey());
        rng.streams.put(name, restore(entry.getValue()));
      }
    }
    return rng;
  }

  public long seed() {
    return seed;
  }

  /**
   * Returns a named sub-stream deterministically derived from this generator's seed and {@code
   * name}. Repeated calls with the same name return the same stateful stream instance.
   */
  public GameRandom stream(String name) {
    String valid = requireValidStreamName(name);
    return streams.computeIfAbsent(valid, key -> fromSeed(deriveStreamSeed(seed, key)));
  }

  /** Captures an immutable, Jackson-serializable snapshot of this generator and all sub-streams. */
  public Snapshot snapshot() {
    Map<String, Snapshot> childSnapshots = new LinkedHashMap<>();
    for (Map.Entry<String, GameRandom> entry : streams.entrySet()) {
      childSnapshots.put(entry.getKey(), entry.getValue().snapshot());
    }
    return new Snapshot(
        seed, new long[] {s0, s1, s2, s3}, Collections.unmodifiableMap(childSnapshots));
  }

  public long nextLong() {
    long result = Long.rotateLeft(s1 * 5L, 7) * 9L;
    long t = s1 << 17;

    s2 ^= s0;
    s3 ^= s1;
    s1 ^= s2;
    s0 ^= s3;

    s2 ^= t;
    s3 = Long.rotateLeft(s3, 45);
    return result;
  }

  public int nextInt() {
    return (int) (nextLong() >>> 32);
  }

  /** Returns a uniformly distributed integer in {@code [0, bound)}. */
  public int nextInt(int bound) {
    if (bound <= 0) {
      throw new IllegalArgumentException("bound must be positive: " + bound);
    }
    int r = (int) (nextLong() >>> 33);
    int m = bound - 1;
    if ((bound & m) == 0) {
      return (int) ((bound * (long) r) >> 31);
    }
    int u = r;
    while (u - (r = u % bound) + m < 0) {
      u = (int) (nextLong() >>> 33);
    }
    return r;
  }

  /** Returns a uniformly distributed integer in {@code [origin, bound)}. */
  public int nextInt(int origin, int bound) {
    if (origin >= bound) {
      throw new IllegalArgumentException("origin (" + origin + ") must be < bound (" + bound + ")");
    }
    long range = (long) bound - (long) origin;
    if (range <= Integer.MAX_VALUE) {
      return origin + nextInt((int) range);
    }
    // Full 32-bit signed span fallback via rejection sampling on raw int.
    int value;
    do {
      value = nextInt();
    } while (value < origin || value >= bound);
    return value;
  }

  /** Returns a uniformly distributed double in {@code [0.0, 1.0)}. */
  public double nextDouble() {
    return (nextLong() >>> 11) * 0x1.0p-53;
  }

  /** Returns a uniformly distributed float in {@code [0.0f, 1.0f)}. */
  public float nextFloat() {
    return (nextLong() >>> 40) * 0x1.0p-24f;
  }

  public boolean nextBoolean() {
    return (nextLong() >>> 63) != 0L;
  }

  public boolean nextBoolean(double probability) {
    if (Double.isNaN(probability) || probability < 0.0 || probability > 1.0) {
      throw new IllegalArgumentException("probability must be in [0.0, 1.0]: " + probability);
    }
    if (probability == 0.0) {
      return false;
    }
    if (probability == 1.0) {
      return true;
    }
    return nextDouble() < probability;
  }

  /** In-place Fisher-Yates shuffle using this generator. */
  public <T> void shuffle(List<T> list) {
    Objects.requireNonNull(list, "list");
    for (int i = list.size() - 1; i > 0; i--) {
      int j = nextInt(i + 1);
      T tmp = list.get(i);
      list.set(i, list.get(j));
      list.set(j, tmp);
    }
  }

  /** Returns a uniformly chosen element from a non-empty list. */
  public <T> T pick(List<T> list) {
    Objects.requireNonNull(list, "list");
    if (list.isEmpty()) {
      throw new IllegalArgumentException("Cannot pick from an empty list");
    }
    return list.get(nextInt(list.size()));
  }

  private static String requireValidStreamName(String name) {
    if (name == null || name.isBlank()) {
      throw new IllegalArgumentException("Stream name must not be blank");
    }
    return name;
  }

  private static long deriveStreamSeed(long rootSeed, String name) {
    long hash = 0xcbf29ce484222325L;
    byte[] bytes = name.getBytes(StandardCharsets.UTF_8);
    for (byte b : bytes) {
      hash ^= (b & 0xffL);
      hash *= 0x100000001b3L;
    }
    return new SplitMix64(rootSeed ^ hash).nextLong();
  }

  /** Immutable serializable snapshot of a {@link GameRandom} and its named sub-streams. */
  public record Snapshot(long seed, long[] state, Map<String, Snapshot> streams) {
    public Snapshot {
      state = state == null ? null : state.clone();
      streams =
          streams == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(streams));
    }

    @Override
    public long[] state() {
      return state == null ? null : state.clone();
    }
  }
}
