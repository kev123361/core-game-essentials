package com.longdudegames.platform.core.registry;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

/** Holder managing all named {@link Registry} instances for a game. */
public final class Registries {
  private final Map<ResourceId, Registry<?>> byId = new LinkedHashMap<>();

  public <T> Registry<T> create(RegistryKey<T> key) {
    Objects.requireNonNull(key, "key");
    if (byId.containsKey(key.id())) {
      throw new IllegalStateException("Registry already exists for " + key.id());
    }
    Registry<T> registry = new Registry<>(key);
    byId.put(key.id(), registry);
    return registry;
  }

  public <T> Registry<T> get(RegistryKey<T> key) {
    return find(key)
        .orElseThrow(() -> new NoSuchElementException("No registry registered for " + key.id()));
  }

  @SuppressWarnings("unchecked")
  public <T> Optional<Registry<T>> find(RegistryKey<T> key) {
    Objects.requireNonNull(key, "key");
    Registry<?> raw = byId.get(key.id());
    if (raw == null) {
      return Optional.empty();
    }
    if (!raw.key().valueType().equals(key.valueType())) {
      throw new IllegalArgumentException(
          "Registry "
              + key.id()
              + " holds "
              + raw.key().valueType().getName()
              + ", requested "
              + key.valueType().getName());
    }
    return Optional.of((Registry<T>) raw);
  }

  public Map<ResourceId, Registry<?>> all() {
    return Collections.unmodifiableMap(byId);
  }

  public void freezeAll() {
    for (Registry<?> registry : byId.values()) {
      registry.freeze();
    }
  }
}
