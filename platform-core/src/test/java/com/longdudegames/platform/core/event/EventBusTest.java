package com.longdudegames.platform.core.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class EventBusTest {

  private record TurnEnded(int turn) {}

  private record OtherEvent(String tag) {}

  @Test
  void dispatchesInFifoOrderAndIsolatesEventTypes() {
    EventBus bus = new EventBus();
    List<String> calls = new ArrayList<>();

    bus.subscribe(TurnEnded.class, e -> calls.add("A:" + e.turn()));
    bus.subscribe(TurnEnded.class, e -> calls.add("B:" + e.turn()));
    bus.subscribe(OtherEvent.class, e -> calls.add("OTHER:" + e.tag()));

    bus.publish(new TurnEnded(1));
    bus.publish(new OtherEvent("x"));

    assertThat(calls).containsExactly("A:1", "B:1", "OTHER:x");
  }

  @Test
  void supportsUnsubscribeAndAutoCloseable() {
    EventBus bus = new EventBus();
    List<Integer> seen = new ArrayList<>();

    try (Subscription sub = bus.subscribe(TurnEnded.class, e -> seen.add(e.turn()))) {
      assertThat(bus.subscriberCount(TurnEnded.class)).isEqualTo(1);
      bus.publish(new TurnEnded(1));
    }

    assertThat(bus.subscriberCount(TurnEnded.class)).isZero();
    bus.publish(new TurnEnded(2));
    assertThat(seen).containsExactly(1);
  }

  @Test
  void allowsReentrantSubscribeAndUnsubscribeDuringPublish() {
    EventBus bus = new EventBus();
    List<String> calls = new ArrayList<>();
    AtomicReference<Subscription> selfSub = new AtomicReference<>();

    selfSub.set(
        bus.subscribe(
            TurnEnded.class,
            e -> {
              calls.add("once:" + e.turn());
              selfSub.get().unsubscribe();
              bus.subscribe(TurnEnded.class, next -> calls.add("added:" + next.turn()));
            }));
    bus.subscribe(TurnEnded.class, e -> calls.add("always:" + e.turn()));

    bus.publish(new TurnEnded(1));
    bus.publish(new TurnEnded(2));

    assertThat(calls).containsExactly("once:1", "always:1", "always:2", "added:2");
  }
}
