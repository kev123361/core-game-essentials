package com.longdudegames.platform.core.platform;

import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Platform achievement service abstraction (stubbed in v0.1). */
public interface Achievements {

  void unlock(String achievementId);

  boolean isUnlocked(String achievementId);

  /** In-memory no-op implementation used when Steam is not active. */
  final class NoopAchievements implements Achievements {
    private final Set<String> unlocked = ConcurrentHashMap.newKeySet();

    @Override
    public void unlock(String achievementId) {
      Objects.requireNonNull(achievementId, "achievementId");
      unlocked.add(achievementId);
    }

    @Override
    public boolean isUnlocked(String achievementId) {
      Objects.requireNonNull(achievementId, "achievementId");
      return unlocked.contains(achievementId);
    }
  }
}
