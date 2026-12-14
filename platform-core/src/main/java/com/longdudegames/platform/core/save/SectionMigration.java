package com.longdudegames.platform.core.save;

import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Objects;

/**
 * Migrates a single save section's JSON tree from {@link #fromVersion()} to {@link #toVersion()}.
 */
public interface SectionMigration {

  int fromVersion();

  int toVersion();

  void apply(ObjectNode sectionData);

  static SectionMigration step(int fromVersion, java.util.function.Consumer<ObjectNode> migrator) {
    Objects.requireNonNull(migrator, "migrator");
    if (fromVersion < 1) {
      throw new IllegalArgumentException("fromVersion must be >= 1");
    }
    int toVersion = fromVersion + 1;
    return new SectionMigration() {
      @Override
      public int fromVersion() {
        return fromVersion;
      }

      @Override
      public int toVersion() {
        return toVersion;
      }

      @Override
      public void apply(ObjectNode sectionData) {
        migrator.accept(sectionData);
      }
    };
  }
}
