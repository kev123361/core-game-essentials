package com.longdudegames.platform.core;

import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Type-safe registry holding platform and game {@link Service} instances. */
public final class ServiceRegistry {
  private final Map<Class<?>, Service> services = new ConcurrentHashMap<>();

  public <T extends Service> void register(Class<T> type, T instance) {
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(instance, "instance");
    if (!type.isInstance(instance)) {
      throw new IllegalArgumentException(
          "Instance of " + instance.getClass().getName() + " is not a " + type.getName());
    }
    Service existing = services.putIfAbsent(type, instance);
    if (existing != null) {
      throw new IllegalStateException("Service already registered for " + type.getName());
    }
  }

  public <T extends Service> void replace(Class<T> type, T instance) {
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(instance, "instance");
    if (!type.isInstance(instance)) {
      throw new IllegalArgumentException(
          "Instance of " + instance.getClass().getName() + " is not a " + type.getName());
    }
    services.put(type, instance);
  }

  public <T extends Service> T get(Class<T> type) {
    Objects.requireNonNull(type, "type");
    Service service = services.get(type);
    if (service == null) {
      throw new NoSuchElementException("No service registered for " + type.getName());
    }
    return type.cast(service);
  }

  public <T extends Service> Optional<T> find(Class<T> type) {
    Objects.requireNonNull(type, "type");
    return Optional.ofNullable(type.cast(services.get(type)));
  }

  public boolean contains(Class<? extends Service> type) {
    Objects.requireNonNull(type, "type");
    return services.containsKey(type);
  }
}
