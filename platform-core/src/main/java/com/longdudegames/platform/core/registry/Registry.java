package com.longdudegames.platform.core.registry;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Insertion-ordered content registry keyed by {@link ResourceId}.
 *
 * <p>Rejects duplicate registrations by default; explicit {@link #override} supports future mod
 * load-order overrides. Once {@link #freeze()} is called after content loading, further mutations
 * fail fast.
 */
public final class Registry<T> {
  private final RegistryKey<T> key;
  private final Map<ResourceId, T> entries = new LinkedHashMap<>();
  private boolean frozen;

  public Registry(RegistryKey<T> key) {
    this.key = Objects.requireNonNull(key, "key");
  }

  public RegistryKey<T> key() {
    return key;
  }

  public ResourceId id() {
    return key.id();
  }

  public void register(ResourceId id, T value) {
    ensureMutable();
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(value, "value");
    if (!key.valueType().isInstance(value)) {
      throw new IllegalArgumentException(
          "Value for " + id + " must be an instance of " + key.valueType().getName());
    }
    if (entries.containsKey(id)) {
      throw new IllegalStateException("Duplicate entry " + id + " in registry " + key.id());
    }
    entries.put(id, value);
  }

  /** Replaces an existing entry (or registers it if absent), intended for mod overrides. */
  public void override(ResourceId id, T value) {
    ensureMutable();
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(value, "value");
    if (!key.valueType().isInstance(value)) {
      throw new IllegalArgumentException(
          "Value for " + id + " must be an instance of " + key.valueType().getName());
    }
    entries.put(id, value);
  }

  public Optional<T> get(ResourceId id) {
    Objects.requireNonNull(id, "id");
    return Optional.ofNullable(entries.get(id));
  }

  public T require(ResourceId id) {
    return get(id)
        .orElseThrow(
            () -> new NoSuchElementException("Missing entry " + id + " in registry " + key.id()));
  }

  public boolean contains(ResourceId id) {
    Objects.requireNonNull(id, "id");
    return entries.containsKey(id);
  }

  public int size() {
    return entries.size();
  }

  public Set<ResourceId> ids() {
    return Collections.unmodifiableSet(entries.keySet());
  }

  public Collection<T> all() {
    return Collections.unmodifiableCollection(entries.values());
  }

  public Map<ResourceId, T> entries() {
    return Collections.unmodifiableMap(entries);
  }

  public void freeze() {
    this.frozen = true;
  }

  public boolean isFrozen() {
    return frozen;
  }

  private void ensureMutable() {
    if (frozen) {
      throw new IllegalStateException("Registry " + key.id() + " is frozen");
    }
  }
}
