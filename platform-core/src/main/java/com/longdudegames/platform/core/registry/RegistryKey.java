package com.longdudegames.platform.core.registry;

import java.util.Objects;

/** Type-safe identifier for a {@link Registry} within {@link Registries}. */
public record RegistryKey<T>(ResourceId id, Class<T> valueType) {

  public RegistryKey {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(valueType, "valueType");
  }

  public static <T> RegistryKey<T> of(ResourceId id, Class<T> valueType) {
    return new RegistryKey<>(id, valueType);
  }
}
