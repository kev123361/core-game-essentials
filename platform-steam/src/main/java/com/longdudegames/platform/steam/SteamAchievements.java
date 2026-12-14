package com.longdudegames.platform.steam;

import com.codedisaster.steamworks.SteamUserStats;
import com.longdudegames.platform.core.platform.Achievements;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** {@link Achievements} adapter forwarding unlocks to {@link SteamUserStats} when connected. */
public final class SteamAchievements implements Achievements {
  private static final Logger LOG = LoggerFactory.getLogger(SteamAchievements.class);

  private final Achievements fallback = new Achievements.NoopAchievements();
  private volatile SteamUserStats userStats;

  void attach(SteamUserStats userStats) {
    this.userStats = userStats;
  }

  void detach() {
    this.userStats = null;
  }

  @Override
  public void unlock(String achievementId) {
    Objects.requireNonNull(achievementId, "achievementId");
    fallback.unlock(achievementId);
    SteamUserStats stats = this.userStats;
    if (stats != null) {
      try {
        if (stats.setAchievement(achievementId)) {
          stats.storeStats();
        }
      } catch (Throwable t) {
        LOG.warn("Failed to store Steam achievement '{}': {}", achievementId, t.getMessage());
      }
    }
  }

  @Override
  public boolean isUnlocked(String achievementId) {
    Objects.requireNonNull(achievementId, "achievementId");
    SteamUserStats stats = this.userStats;
    if (stats != null) {
      try {
        return stats.isAchieved(achievementId, false);
      } catch (Throwable t) {
        LOG.warn("Failed to query Steam achievement '{}': {}", achievementId, t.getMessage());
      }
    }
    return fallback.isUnlocked(achievementId);
  }
}
