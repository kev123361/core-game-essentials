package com.longdudegames.platform.core.save;

import com.longdudegames.platform.core.MainThreadExecutor;
import com.longdudegames.platform.core.Service;
import com.longdudegames.platform.core.event.EventBus;
import java.io.IOException;
import java.time.Duration;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Single-writer, coalescing background save queue.
 *
 * <p>Guarantees that no two save writes race on disk. If a newer write for the same {@code
 * targetKey} (e.g. {@code "slot:autosave"}) is enqueued while an older one is still waiting, the
 * pending write is replaced in place. Completion and failure events are posted back onto {@link
 * MainThreadExecutor}. Call {@link #drain(Duration)} or {@link #close()} on exit/SIGTERM so all
 * saves complete before Steam Auto-Cloud syncs.
 */
public final class SaveQueue implements Service, AutoCloseable {
  public static final Duration DEFAULT_SHUTDOWN_TIMEOUT = Duration.ofSeconds(3);
  private static final Logger LOG = LoggerFactory.getLogger(SaveQueue.class);

  private final MainThreadExecutor mainThread;
  private final EventBus eventBus;

  private final Object lock = new Object();
  private final Map<String, SaveTask> pending = new LinkedHashMap<>();
  private boolean inFlight;
  private boolean shutdown;
  private final Thread worker;

  public SaveQueue(MainThreadExecutor mainThread, EventBus eventBus) {
    this.mainThread = Objects.requireNonNull(mainThread, "mainThread");
    this.eventBus = eventBus;
    this.worker = new Thread(this::runLoop, "cge-save-queue");
    this.worker.setDaemon(true);
    this.worker.start();
  }

  @FunctionalInterface
  public interface SaveTask {
    SaveMetadata execute() throws IOException;
  }

  /** Enqueues a write for {@code targetKey}, replacing any still-pending write for the same key. */
  public void enqueue(String targetKey, SaveTask task) {
    if (targetKey == null || targetKey.isBlank()) {
      throw new IllegalArgumentException("targetKey must not be blank");
    }
    Objects.requireNonNull(task, "task");
    synchronized (lock) {
      if (shutdown) {
        throw new IllegalStateException("SaveQueue is shut down");
      }
      pending.put(targetKey, task);
      lock.notifyAll();
    }
  }

  public void enqueueProfile(ProfileStore store, SaveDocument snapshot) {
    Objects.requireNonNull(store, "store");
    Objects.requireNonNull(snapshot, "snapshot");
    enqueue("profile", () -> store.save(snapshot));
  }

  public void enqueueSlot(SlotStore store, SlotId slotId, SaveDocument snapshot) {
    Objects.requireNonNull(store, "store");
    Objects.requireNonNull(slotId, "slotId");
    Objects.requireNonNull(snapshot, "snapshot");
    enqueue("slot:" + slotId.value(), () -> store.save(slotId, snapshot));
  }

  public int pendingCount() {
    synchronized (lock) {
      return pending.size();
    }
  }

  /**
   * Blocks until all currently queued and in-flight writes finish, or {@code timeout} elapses.
   *
   * @return {@code true} if the queue drained completely within {@code timeout}
   */
  public boolean drain(Duration timeout) {
    Objects.requireNonNull(timeout, "timeout");
    long deadlineNanos = System.nanoTime() + timeout.toNanos();
    synchronized (lock) {
      while (!pending.isEmpty() || inFlight) {
        long remainingNanos = deadlineNanos - System.nanoTime();
        if (remainingNanos <= 0L) {
          return false;
        }
        long millis = remainingNanos / 1_000_000L;
        int nanos = (int) (remainingNanos % 1_000_000L);
        try {
          lock.wait(millis, nanos);
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
          return false;
        }
      }
      return true;
    }
  }

  @Override
  public void close() {
    close(DEFAULT_SHUTDOWN_TIMEOUT);
  }

  public boolean close(Duration timeout) {
    boolean drained = drain(timeout);
    synchronized (lock) {
      shutdown = true;
      lock.notifyAll();
    }
    try {
      worker.join(Math.max(1L, timeout.toMillis()));
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
    return drained;
  }

  private void runLoop() {
    while (true) {
      String key;
      SaveTask task;
      synchronized (lock) {
        while (pending.isEmpty() && !shutdown) {
          try {
            lock.wait();
          } catch (InterruptedException e) {
            if (shutdown) {
              return;
            }
          }
        }
        if (pending.isEmpty() && shutdown) {
          return;
        }
        Iterator<Map.Entry<String, SaveTask>> it = pending.entrySet().iterator();
        Map.Entry<String, SaveTask> next = it.next();
        it.remove();
        key = next.getKey();
        task = next.getValue();
        inFlight = true;
      }

      try {
        SaveMetadata metadata = task.execute();
        postEvent(new SaveCompletedEvent(key, metadata));
      } catch (Throwable error) {
        LOG.error("Background save '{}' failed", key, error);
        postEvent(new SaveFailedEvent(key, error));
      } finally {
        synchronized (lock) {
          inFlight = false;
          lock.notifyAll();
        }
      }
    }
  }

  private void postEvent(Object event) {
    mainThread.post(() -> {
      if (eventBus != null) {
        eventBus.publish(event);
      }
    });
  }
}
