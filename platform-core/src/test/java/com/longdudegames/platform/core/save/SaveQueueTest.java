package com.longdudegames.platform.core.save;

import static org.assertj.core.api.Assertions.assertThat;

import com.longdudegames.platform.core.QueuedMainThreadExecutor;
import com.longdudegames.platform.core.event.EventBus;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SaveQueueTest {

  record TurnData(int turn) {}

  private static final SaveSection<TurnData> TURN =
      SaveSection.builder("game.turn", TurnData.class)
          .currentVersion(1)
          .defaultValue(new TurnData(1))
          .build();

  @Test
  void coalescesPendingWritesForSameTargetAndPostsEventsToMainThread(@TempDir Path tempDir)
      throws Exception {
    SaveSectionRegistry reg = new SaveSectionRegistry();
    reg.register(TURN);
    SlotStore slotStore = new SlotStore(tempDir.resolve("saves"), new SaveCodec(reg), false);

    QueuedMainThreadExecutor mainThread = new QueuedMainThreadExecutor();
    EventBus bus = new EventBus();
    List<SaveCompletedEvent> completed = new ArrayList<>();
    List<SaveFailedEvent> failed = new ArrayList<>();
    bus.subscribe(SaveCompletedEvent.class, completed::add);
    bus.subscribe(SaveFailedEvent.class, failed::add);

    CountDownLatch workerStarted = new CountDownLatch(1);
    CountDownLatch releaseWorker = new CountDownLatch(1);
    List<Integer> executedTurns = new CopyOnWriteArrayList<>();

    try (SaveQueue queue = new SaveQueue(mainThread, bus)) {
      // Block the single writer thread so subsequent autosave writes queue up and coalesce.
      queue.enqueue(
          "slot:autosave",
          () -> {
            workerStarted.countDown();
            try {
              releaseWorker.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
              Thread.currentThread().interrupt();
            }
            executedTurns.add(1);
            return slotStore.save(SlotId.AUTOSAVE, turnDoc(1));
          });

      assertThat(workerStarted.await(5, TimeUnit.SECONDS)).isTrue();

      for (int t = 2; t <= 5; t++) {
        int turn = t;
        queue.enqueue(
            "slot:autosave",
            () -> {
              executedTurns.add(turn);
              return slotStore.save(SlotId.AUTOSAVE, turnDoc(turn));
            });
      }

      // Also enqueue a failing task on a different key.
      queue.enqueue(
          "slot:failing",
          () -> {
            throw new IOException("Disk full");
          });

      assertThat(queue.pendingCount()).isEqualTo(2); // autosave (coalesced) + failing
      releaseWorker.countDown();

      assertThat(queue.drain(Duration.ofSeconds(5))).isTrue();
    }

    // Events must not be dispatched until the main thread drains its queue.
    assertThat(completed).isEmpty();
    assertThat(failed).isEmpty();

    mainThread.drain();

    assertThat(executedTurns).containsExactly(1, 5);
    assertThat(completed).hasSize(2);
    assertThat(completed.get(1).metadata().summary()).isEqualTo("Turn 5");
    assertThat(failed).hasSize(1);
    assertThat(failed.get(0).targetKey()).isEqualTo("slot:failing");

    SaveLoadResult loaded = slotStore.load(SlotId.AUTOSAVE);
    assertThat(loaded.requireDocument().section(TURN).turn()).isEqualTo(5);
  }

  private static SaveDocument turnDoc(int turn) {
    return SaveDocument.builder(
            SaveMetadata.create(
                "hexalite",
                "0.1.0",
                Instant.parse("2026-12-13T16:00:00Z"),
                turn * 5L,
                "Turn " + turn,
                List.of()))
        .section(TURN, new TurnData(turn))
        .build();
  }
}
