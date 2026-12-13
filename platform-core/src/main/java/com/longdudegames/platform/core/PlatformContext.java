package com.longdudegames.platform.core;

import com.longdudegames.platform.core.event.EventBus;
import com.longdudegames.platform.core.i18n.Strings;
import com.longdudegames.platform.core.registry.Registries;
import java.time.Clock;
import java.util.Objects;

/**
 * Shared context wiring core platform services and passed to {@link GameModule#register} during
 * startup.
 */
public final class PlatformContext {
  private final GameModule gameModule;
  private final UserDataPaths paths;
  private final Clock clock;
  private final MainThreadExecutor mainThread;
  private final EventBus events;
  private final ServiceRegistry services;
  private final Registries registries;
  private final Strings strings;

  public PlatformContext(
      GameModule gameModule,
      UserDataPaths paths,
      Clock clock,
      MainThreadExecutor mainThread,
      EventBus events,
      ServiceRegistry services,
      Registries registries,
      Strings strings) {
    this.gameModule = Objects.requireNonNull(gameModule, "gameModule");
    this.paths = Objects.requireNonNull(paths, "paths");
    this.clock = Objects.requireNonNull(clock, "clock");
    this.mainThread = Objects.requireNonNull(mainThread, "mainThread");
    this.events = Objects.requireNonNull(events, "events");
    this.services = Objects.requireNonNull(services, "services");
    this.registries = Objects.requireNonNull(registries, "registries");
    this.strings = Objects.requireNonNull(strings, "strings");
  }

  public static PlatformContext createDefault(
      GameModule gameModule, UserDataPaths paths, MainThreadExecutor mainThread) {
    return new PlatformContext(
        gameModule,
        paths,
        Clock.systemUTC(),
        mainThread,
        new EventBus(),
        new ServiceRegistry(),
        new Registries(),
        Strings.loadDefault());
  }

  public GameModule gameModule() {
    return gameModule;
  }

  public UserDataPaths paths() {
    return paths;
  }

  public Clock clock() {
    return clock;
  }

  public MainThreadExecutor mainThread() {
    return mainThread;
  }

  public EventBus events() {
    return events;
  }

  public ServiceRegistry services() {
    return services;
  }

  public Registries registries() {
    return registries;
  }

  public Strings strings() {
    return strings;
  }
}
