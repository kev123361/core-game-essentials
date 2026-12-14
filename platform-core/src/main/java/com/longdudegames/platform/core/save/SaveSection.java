package com.longdudegames.platform.core.save;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Defines a typed save section with its own independent schema version and ordered migration chain.
 */
public final class SaveSection<T> {
  private final String id;
  private final int currentVersion;
  private final Class<T> dataType;
  private final Supplier<T> defaultSupplier;
  private final Map<Integer, SectionMigration> migrationsByFromVersion;

  private SaveSection(
      String id,
      int currentVersion,
      Class<T> dataType,
      Supplier<T> defaultSupplier,
      List<SectionMigration> migrations) {
    if (id == null || id.isBlank()) {
      throw new IllegalArgumentException("Section id must not be blank");
    }
    if (currentVersion < 1) {
      throw new IllegalArgumentException("currentVersion must be >= 1 for section " + id);
    }
    this.id = id;
    this.currentVersion = currentVersion;
    this.dataType = Objects.requireNonNull(dataType, "dataType");
    this.defaultSupplier = Objects.requireNonNull(defaultSupplier, "defaultSupplier");
    this.migrationsByFromVersion = validateChain(id, currentVersion, migrations);
  }

  public static <T> Builder<T> builder(String id, Class<T> dataType) {
    return new Builder<>(id, dataType);
  }

  public String id() {
    return id;
  }

  public int currentVersion() {
    return currentVersion;
  }

  public Class<T> dataType() {
    return dataType;
  }

  public T createDefault() {
    return Objects.requireNonNull(defaultSupplier.get(), "defaultSupplier returned null for " + id);
  }

  /** Returns the ordered migrations required to upgrade from {@code storedVersion} to current. */
  public List<SectionMigration> migrationPathFrom(int storedVersion) {
    if (storedVersion < 1) {
      throw new SaveCorruptionException("Invalid stored version " + storedVersion + " for " + id);
    }
    if (storedVersion > currentVersion) {
      throw new SaveVersionTooNewException(id, storedVersion, currentVersion);
    }
    List<SectionMigration> path = new ArrayList<>();
    int v = storedVersion;
    while (v < currentVersion) {
      SectionMigration step = migrationsByFromVersion.get(v);
      if (step == null) {
        throw new SaveCorruptionException(
            "No migration defined for section '"
                + id
                + "' from v"
                + v
                + " toward v"
                + currentVersion);
      }
      path.add(step);
      v = step.toVersion();
    }
    return path;
  }

  private static Map<Integer, SectionMigration> validateChain(
      String id, int currentVersion, List<SectionMigration> migrations) {
    Map<Integer, SectionMigration> byFrom = new HashMap<>();
    List<SectionMigration> sorted = new ArrayList<>(migrations);
    sorted.sort(Comparator.comparingInt(SectionMigration::fromVersion));
    for (SectionMigration m : sorted) {
      Objects.requireNonNull(m, "migration");
      if (m.fromVersion() < 1 || m.toVersion() <= m.fromVersion()) {
        throw new IllegalArgumentException(
            "Invalid migration step v"
                + m.fromVersion()
                + "->v"
                + m.toVersion()
                + " in section "
                + id);
      }
      if (m.toVersion() > currentVersion) {
        throw new IllegalArgumentException(
            "Migration target v"
                + m.toVersion()
                + " exceeds currentVersion v"
                + currentVersion
                + " in section "
                + id);
      }
      if (byFrom.putIfAbsent(m.fromVersion(), m) != null) {
        throw new IllegalArgumentException(
            "Duplicate migration from v" + m.fromVersion() + " in section " + id);
      }
    }
    // Every version in [1, currentVersion) must have a valid path reaching currentVersion.
    for (int start = 1; start < currentVersion; start++) {
      int v = start;
      int hops = 0;
      while (v < currentVersion) {
        SectionMigration next = byFrom.get(v);
        if (next == null) {
          throw new IllegalArgumentException(
              "Incomplete migration chain for section '"
                  + id
                  + "': missing step from v"
                  + v
                  + " to reach v"
                  + currentVersion);
        }
        v = next.toVersion();
        if (++hops > currentVersion) {
          throw new IllegalArgumentException("Cycle detected in migrations for section " + id);
        }
      }
    }
    return Map.copyOf(byFrom);
  }

  public static final class Builder<T> {
    private final String id;
    private final Class<T> dataType;
    private int currentVersion = 1;
    private Supplier<T> defaultSupplier;
    private final List<SectionMigration> migrations = new ArrayList<>();

    Builder(String id, Class<T> dataType) {
      this.id = id;
      this.dataType = dataType;
    }

    public Builder<T> currentVersion(int version) {
      this.currentVersion = version;
      return this;
    }

    public Builder<T> defaultValue(Supplier<T> supplier) {
      this.defaultSupplier = Objects.requireNonNull(supplier, "supplier");
      return this;
    }

    public Builder<T> defaultValue(T constant) {
      Objects.requireNonNull(constant, "constant");
      this.defaultSupplier = () -> constant;
      return this;
    }

    public Builder<T> migration(SectionMigration migration) {
      this.migrations.add(Objects.requireNonNull(migration, "migration"));
      return this;
    }

    public SaveSection<T> build() {
      return new SaveSection<>(id, currentVersion, dataType, defaultSupplier, migrations);
    }
  }
}
