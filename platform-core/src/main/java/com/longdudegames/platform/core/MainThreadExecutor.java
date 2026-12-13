package com.longdudegames.platform.core;

/** Schedules work from background threads onto the render/main thread. */
@FunctionalInterface
public interface MainThreadExecutor {

  /** Enqueues {@code task} to execute on the main/render thread. */
  void post(Runnable task);
}
