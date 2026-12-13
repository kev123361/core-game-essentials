package com.longdudegames.platform.core.random;

/**
 * Reference SplitMix64 generator (Sebastiano Vigna) used to seed {@link GameRandom} and derive
 * independent sub-stream seeds.
 */
public final class SplitMix64 {
  private long state;

  public SplitMix64(long seed) {
    this.state = seed;
  }

  public long nextLong() {
    long z = (state += 0x9e3779b97f4a7c15L);
    z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
    z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
    return z ^ (z >>> 31);
  }
}
