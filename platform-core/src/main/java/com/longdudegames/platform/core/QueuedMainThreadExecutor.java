package com.longdudegames.platform.core;

import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Thread-safe {@link MainThreadExecutor} backed by a FIFO queue drained once per frame on the main
 * thread.
 */
public final class QueuedMainThreadExecutor implements MainThreadExecutor {
  private final Queue<Runnable> queue = new ConcurrentLinkedQueue<>();

  @Override
  public void post(Runnable task) {
    Objects.requireNonNull(task, "task");
    queue.add(task);
  }

  /**
   * Executes all tasks currently queued at the time {@code drain()} is called. Tasks posted while
   * draining run on the next {@code drain()} call, preventing infinite frame loops.
   *
   * @return number of tasks executed
   */
  public int drain() {
    int snapshotSize = queue.size();
    int executed = 0;
    while (executed < snapshotSize) {
      Runnable next = queue.poll();
      if (next == null) {
        break;
      }
      next.run();
      executed++;
    }
    return executed;
  }

  public int pendingCount() {
    return queue.size();
  }
}
