package com.longdudegames.platform.core.event;

/** Handle returned by {@link EventBus#subscribe} that cancels the subscription when closed. */
@FunctionalInterface
public interface Subscription extends AutoCloseable {

  void unsubscribe();

  @Override
  default void close() {
    unsubscribe();
  }
}
