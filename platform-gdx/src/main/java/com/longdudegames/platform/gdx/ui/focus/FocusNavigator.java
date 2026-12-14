package com.longdudegames.platform.gdx.ui.focus;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure geometry-based directional focus search over {@link FocusRect}s (libGDX Y-up coordinates),
 * with support for explicit neighbor overrides.
 */
public final class FocusNavigator {
  private static final float PERPENDICULAR_WEIGHT = 2.5f;
  private static final float EPSILON = 0.5f;

  private FocusNavigator() {}

  public record Candidate<T>(T target, FocusRect bounds, boolean enabled) {}

  public record OverrideKey<T>(T from, Direction direction) {}

  /**
   * Finds the next enabled candidate in {@code direction} from {@code current}, honoring any
   * enabled explicit override first.
   */
  public static <T> Optional<T> findNext(
      T current,
      Direction direction,
      List<Candidate<T>> candidates,
      Map<OverrideKey<T>, T> overrides) {
    Objects.requireNonNull(direction, "direction");
    Objects.requireNonNull(candidates, "candidates");

    if (candidates.isEmpty()) {
      return Optional.empty();
    }

    if (current == null) {
      return candidates.stream().filter(Candidate::enabled).map(Candidate::target).findFirst();
    }

    if (overrides != null) {
      T explicit = overrides.get(new OverrideKey<>(current, direction));
      if (explicit != null) {
        for (Candidate<T> c : candidates) {
          if (c.target().equals(explicit) && c.enabled()) {
            return Optional.of(explicit);
          }
        }
      }
    }

    FocusRect origin = null;
    for (Candidate<T> c : candidates) {
      if (c.target().equals(current)) {
        origin = c.bounds();
        break;
      }
    }
    if (origin == null) {
      return candidates.stream().filter(Candidate::enabled).map(Candidate::target).findFirst();
    }

    float ox = origin.centerX();
    float oy = origin.centerY();

    T bestTarget = null;
    float bestScore = Float.POSITIVE_INFINITY;

    for (Candidate<T> candidate : candidates) {
      if (!candidate.enabled() || candidate.target().equals(current)) {
        continue;
      }
      float dx = candidate.bounds().centerX() - ox;
      float dy = candidate.bounds().centerY() - oy;

      float primary;
      float perpendicular;
      switch (direction) {
        case UP -> {
          primary = dy;
          perpendicular = Math.abs(dx);
        }
        case DOWN -> {
          primary = -dy;
          perpendicular = Math.abs(dx);
        }
        case RIGHT -> {
          primary = dx;
          perpendicular = Math.abs(dy);
        }
        case LEFT -> {
          primary = -dx;
          perpendicular = Math.abs(dy);
        }
        default -> throw new AssertionError();
      }

      if (primary <= EPSILON) {
        continue;
      }
      float score = primary + PERPENDICULAR_WEIGHT * perpendicular;
      if (score < bestScore) {
        bestScore = score;
        bestTarget = candidate.target();
      }
    }

    return Optional.ofNullable(bestTarget);
  }
}
