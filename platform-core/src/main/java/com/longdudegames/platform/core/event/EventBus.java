package com.longdudegames.platform.core.event;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Synchronous, render-thread event bus dispatching events by exact runtime class in FIFO
 * subscription order. Safe to subscribe or unsubscribe while publishing.
 */
public final class EventBus {
  private final Map<Class<?>, List<Consumer<?>>> listeners = new ConcurrentHashMap<>();

  public <E> Subscription subscribe(Class<E> eventType, Consumer<E> handler) {
    Objects.requireNonNull(eventType, "eventType");
    Objects.requireNonNull(handler, "handler");
    List<Consumer<?>> list =
        listeners.computeIfAbsent(eventType, ignored -> new CopyOnWriteArrayList<>());
    list.add(handler);
    return () -> list.remove(handler);
  }

  @SuppressWarnings("unchecked")
  public void publish(Object event) {
    Objects.requireNonNull(event, "event");
    List<Consumer<?>> list = listeners.get(event.getClass());
    if (list == null || list.isEmpty()) {
      return;
    }
    for (Consumer<?> raw : list) {
      ((Consumer<Object>) raw).accept(event);
    }
  }

  public int subscriberCount(Class<?> eventType) {
    Objects.requireNonNull(eventType, "eventType");
    List<Consumer<?>> list = listeners.get(eventType);
    return list == null ? 0 : list.size();
  }
}
