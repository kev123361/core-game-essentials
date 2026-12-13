package com.longdudegames.platform.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;

class CoreServicesTest {

  private interface SampleService extends Service {
    String label();
  }

  @Test
  void serviceRegistryRegistersLooksUpAndReplacesServices() {
    ServiceRegistry registry = new ServiceRegistry();
    SampleService first = () -> "first";
    SampleService second = () -> "second";

    assertThat(registry.contains(SampleService.class)).isFalse();
    assertThat(registry.find(SampleService.class)).isEmpty();
    assertThatThrownBy(() -> registry.get(SampleService.class))
        .isInstanceOf(NoSuchElementException.class);

    registry.register(SampleService.class, first);
    assertThat(registry.contains(SampleService.class)).isTrue();
    assertThat(registry.get(SampleService.class)).isSameAs(first);

    assertThatThrownBy(() -> registry.register(SampleService.class, second))
        .isInstanceOf(IllegalStateException.class);

    registry.replace(SampleService.class, second);
    assertThat(registry.get(SampleService.class).label()).isEqualTo("second");
  }

  @Test
  void queuedMainThreadExecutorDrainsFifoAndDefersReentrantTasks() {
    QueuedMainThreadExecutor executor = new QueuedMainThreadExecutor();
    List<String> order = new ArrayList<>();

    executor.post(() -> {
      order.add("first");
      executor.post(() -> order.add("reentrant"));
    });
    executor.post(() -> order.add("second"));

    int firstBatch = executor.drain();
    assertThat(firstBatch).isEqualTo(2);
    assertThat(order).containsExactly("first", "second");
    assertThat(executor.pendingCount()).isEqualTo(1);

    int secondBatch = executor.drain();
    assertThat(secondBatch).isEqualTo(1);
    assertThat(order).containsExactly("first", "second", "reentrant");
  }

  @Test
  void platformContextWiresCoreServicesAndInvokesModuleRegister() {
    List<String> log = new ArrayList<>();
    GameModule module =
        new GameModule() {
          @Override
          public String id() {
            return "demo";
          }

          @Override
          public String displayName() {
            return "Demo";
          }

          @Override
          public void register(PlatformContext context) {
            log.add(context.gameModule().id() + ":" + context.strings().get("menu.new_game"));
          }
        };

    QueuedMainThreadExecutor mainThread = new QueuedMainThreadExecutor();
    PlatformContext ctx =
        PlatformContext.createDefault(
            module, UserDataPaths.fromRoot(java.nio.file.Path.of("build/tmp-test")), mainThread);
    module.register(ctx);

    assertThat(log).containsExactly("demo:New Game");
    assertThat(ctx.clock()).isNotNull();
    assertThat(ctx.events()).isNotNull();
    assertThat(ctx.services()).isNotNull();
    assertThat(ctx.registries()).isNotNull();
  }
}
