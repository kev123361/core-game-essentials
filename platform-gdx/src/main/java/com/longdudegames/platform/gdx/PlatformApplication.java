package com.longdudegames.platform.gdx;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.longdudegames.platform.core.GameModule;
import com.longdudegames.platform.core.PlatformContext;
import com.longdudegames.platform.core.QueuedMainThreadExecutor;
import com.longdudegames.platform.core.ServiceRegistry;
import com.longdudegames.platform.core.UserDataPaths;
import com.longdudegames.platform.core.event.EventBus;
import com.longdudegames.platform.core.i18n.Strings;
import com.longdudegames.platform.core.platform.NoopPlatformServices;
import com.longdudegames.platform.core.platform.PlatformServices;
import com.longdudegames.platform.core.registry.Registries;
import com.longdudegames.platform.core.save.CloudStorage;
import com.longdudegames.platform.core.save.ProfileStore;
import com.longdudegames.platform.core.save.SaveCodec;
import com.longdudegames.platform.core.save.SaveLoadResult;
import com.longdudegames.platform.core.save.SaveQueue;
import com.longdudegames.platform.core.save.SaveSectionRegistry;
import com.longdudegames.platform.core.save.SlotStore;
import com.longdudegames.platform.core.settings.PlatformSettings;
import com.longdudegames.platform.core.settings.SettingsLoadResult;
import com.longdudegames.platform.core.settings.SettingsStore;
import com.longdudegames.platform.gdx.asset.AssetService;
import com.longdudegames.platform.gdx.audio.AudioService;
import com.longdudegames.platform.gdx.audio.MusicPlayer;
import com.longdudegames.platform.gdx.display.DisplayService;
import com.longdudegames.platform.gdx.display.GdxDisplayBackend;
import com.longdudegames.platform.gdx.input.InputService;
import com.longdudegames.platform.gdx.screen.PlatformScreen;
import com.longdudegames.platform.gdx.screen.ScreenManager;
import com.longdudegames.platform.gdx.ui.PlatformSkin;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Post-window libGDX application shell coordinating core services, game module registration, frame
 * pumping, and idempotent clean shutdown.
 */
public class PlatformApplication extends ApplicationAdapter {
  private static final Logger LOG = LoggerFactory.getLogger(PlatformApplication.class);

  private final GameModule gameModule;
  private final UserDataPaths paths;
  private final PlatformServices platformServices;
  private final Clock clock;
  private final boolean smokeTest;
  private final Function<PlatformContext, PlatformScreen> initialScreenFactory;

  private final QueuedMainThreadExecutor mainThread = new QueuedMainThreadExecutor();
  private final EventBus eventBus = new EventBus();
  private final ServiceRegistry services = new ServiceRegistry();
  private final Registries registries = new Registries();
  private final Strings strings = Strings.loadDefault();
  private final SaveSectionRegistry saveSections = new SaveSectionRegistry();
  private final AtomicBoolean shutDown = new AtomicBoolean(false);

  private PlatformContext context;
  private SettingsStore settingsStore;
  private ProfileStore profileStore;
  private SlotStore slotStore;
  private SaveQueue saveQueue;
  private ScreenManager screenManager;
  private AssetService assetService;
  private DisplayService displayService;
  private AudioService audioService;
  private MusicPlayer musicPlayer;
  private InputService inputService;
  private PlatformSkin platformSkin;

  private SettingsLoadResult settingsLoadResult;
  private SaveLoadResult profileLoadResult;
  private boolean smokeTestCompleted;

  public PlatformApplication(GameModule gameModule) {
    this(
        gameModule,
        UserDataPaths.resolve(gameModule.studioName(), gameModule.id(), new String[0]),
        new NoopPlatformServices(),
        Clock.systemUTC(),
        false,
        null);
  }

  public PlatformApplication(GameModule gameModule, boolean smokeTest) {
    this(
        gameModule,
        UserDataPaths.resolve(gameModule.studioName(), gameModule.id(), new String[0]),
        new NoopPlatformServices(),
        Clock.systemUTC(),
        smokeTest,
        null);
  }

  public PlatformApplication(
      GameModule gameModule,
      UserDataPaths paths,
      PlatformServices platformServices,
      Clock clock,
      boolean smokeTest,
      Function<PlatformContext, PlatformScreen> initialScreenFactory) {
    this.gameModule = Objects.requireNonNull(gameModule, "gameModule");
    this.paths = Objects.requireNonNull(paths, "paths");
    this.platformServices = Objects.requireNonNull(platformServices, "platformServices");
    this.clock = Objects.requireNonNull(clock, "clock");
    this.smokeTest = smokeTest;
    this.initialScreenFactory = initialScreenFactory;
  }

  public GameModule gameModule() {
    return gameModule;
  }

  public boolean isSmokeTest() {
    return smokeTest;
  }

  public PlatformContext context() {
    return context;
  }

  public SettingsStore settingsStore() {
    return settingsStore;
  }

  public SaveSectionRegistry saveSections() {
    return saveSections;
  }

  public ProfileStore profileStore() {
    return profileStore;
  }

  public SlotStore slotStore() {
    return slotStore;
  }

  public SaveQueue saveQueue() {
    return saveQueue;
  }

  public ScreenManager screenManager() {
    return screenManager;
  }

  public AssetService assetService() {
    return assetService;
  }

  public DisplayService displayService() {
    return displayService;
  }

  public AudioService audioService() {
    return audioService;
  }

  public MusicPlayer musicPlayer() {
    return musicPlayer;
  }

  public InputService inputService() {
    return inputService;
  }

  public PlatformSkin platformSkin() {
    return platformSkin;
  }

  public SettingsLoadResult settingsLoadResult() {
    return settingsLoadResult;
  }

  public SaveLoadResult profileLoadResult() {
    return profileLoadResult;
  }

  @Override
  public void create() {
    LOG.info(
        "Booting {} ({}) v{}", gameModule.displayName(), gameModule.id(), gameModule.version());
    try {
      paths.ensureDirectoriesExist();
    } catch (IOException e) {
      LOG.warn("Failed to pre-create user data directories", e);
    }

    settingsStore = new SettingsStore(paths.settingsFile(), clock, eventBus);
    PlatformSettings.registerAll(settingsStore);

    SaveCodec codec = new SaveCodec(saveSections);
    profileStore = new ProfileStore(paths.profileFile(), codec, gameModule.compressSaves());
    slotStore = new SlotStore(paths.savesDir(), codec, gameModule.compressSaves());
    saveQueue = new SaveQueue(mainThread, eventBus);
    screenManager = new ScreenManager(eventBus);
    assetService = new AssetService();
    displayService =
        new DisplayService(
            settingsStore, new GdxDisplayBackend(), clock, platformServices.isSteamDeck());
    audioService = new AudioService();
    musicPlayer = new MusicPlayer(audioService);
    inputService = new InputService(settingsStore, eventBus, platformServices);

    services.register(PlatformServices.class, platformServices);
    services.register(CloudStorage.class, platformServices.cloud());
    services.register(SettingsStore.class, settingsStore);
    services.register(SaveSectionRegistry.class, saveSections);
    services.register(ProfileStore.class, profileStore);
    services.register(SlotStore.class, slotStore);
    services.register(SaveQueue.class, saveQueue);
    services.register(ScreenManager.class, screenManager);
    services.register(AssetService.class, assetService);
    services.register(DisplayService.class, displayService);
    services.register(AudioService.class, audioService);
    services.register(MusicPlayer.class, musicPlayer);
    services.register(InputService.class, inputService);

    context =
        new PlatformContext(
            gameModule, paths, clock, mainThread, eventBus, services, registries, strings);

    // Let game register its own settings, save sections, registries, and strings before load.
    onRegisterServices(context);
    gameModule.register(context);

    settingsLoadResult = settingsStore.load();
    LOG.info("Settings load outcome: {}", settingsLoadResult);

    audioService.bindSettings(settingsStore, eventBus);
    inputService.attachControllers();

    if (Gdx.graphics != null) {
      float uiScale =
          displayService.effectiveUiScale(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
      platformSkin = new PlatformSkin(uiScale);
      services.register(PlatformSkin.class, platformSkin);
    }

    eventBus.subscribe(
        com.longdudegames.platform.gdx.input.ControllerDisconnectedEvent.class,
        ev -> {
          if (platformSkin != null
              && screenManager.activeInputContext()
                  == com.longdudegames.platform.gdx.input.InputContext.GAMEPLAY) {
            screenManager.pushModal(
                new com.longdudegames.platform.gdx.ui.screen.ControllerDisconnectedScreen(
                    context, ev.controllerName()));
          }
        });

    profileLoadResult = profileStore.load();
    LOG.info("Profile load outcome: {}", profileLoadResult.status());

    registries.freezeAll();

    if (initialScreenFactory != null) {
      PlatformScreen initial = initialScreenFactory.apply(context);
      if (initial != null) {
        screenManager.push(initial);
      }
    }
  }

  /** Hook for subclasses to wire extra services before module registration. */
  protected void onRegisterServices(PlatformContext context) {}

  @Override
  public void render() {
    float delta = Gdx.graphics != null ? Gdx.graphics.getDeltaTime() : (1f / 60f);

    platformServices.runCallbacks();
    mainThread.drain();

    if (settingsStore != null) {
      try {
        settingsStore.tick();
      } catch (IOException e) {
        LOG.warn("Debounced settings save failed", e);
      }
    }
    if (displayService != null) {
      displayService.tick();
    }
    if (musicPlayer != null) {
      musicPlayer.update(delta);
    }
    if (inputService != null && screenManager != null) {
      inputService.update(delta, screenManager.activeInputContext());
    }

    onFrameUpdate(delta);

    if (screenManager != null) {
      screenManager.update(delta);
    }

    Gdx.gl.glClearColor(0.08f, 0.09f, 0.12f, 1f);
    Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

    if (screenManager != null) {
      screenManager.render(delta);
    }

    if (smokeTest && !smokeTestCompleted) {
      smokeTestCompleted = true;
      LOG.info("Smoke test frame rendered; exiting cleanly.");
      Gdx.app.exit();
    }
  }

  /** Hook invoked every frame before {@link ScreenManager#update(float)}. */
  protected void onFrameUpdate(float deltaSeconds) {}

  @Override
  public void pause() {
    if (audioService != null) {
      audioService.setFocused(false);
    }
  }

  @Override
  public void resume() {
    if (audioService != null) {
      audioService.setFocused(true);
    }
  }

  @Override
  public void resize(int width, int height) {
    if (screenManager != null) {
      screenManager.resize(width, height);
    }
  }

  @Override
  public void dispose() {
    shutdown(SaveQueue.DEFAULT_SHUTDOWN_TIMEOUT);
  }

  /**
   * Idempotent clean shutdown safe to call from both {@link #dispose()} and a JVM {@code SIGTERM}
   * shutdown hook. Flushes pending settings, drains {@link SaveQueue}, disposes GL resources if on
   * the main thread, and shuts down {@link PlatformServices}.
   */
  public void shutdown(Duration saveDrainTimeout) {
    if (!shutDown.compareAndSet(false, true)) {
      return;
    }
    LOG.info("Shutting down {}...", gameModule.id());
    if (inputService != null) {
      inputService.detachControllers();
    }
    if (musicPlayer != null) {
      musicPlayer.stop();
    }
    if (audioService != null) {
      audioService.stopAllLoops();
    }
    if (settingsStore != null) {
      try {
        settingsStore.flush();
      } catch (IOException e) {
        LOG.error("Failed to flush settings on shutdown", e);
      }
    }
    if (saveQueue != null) {
      boolean drained = saveQueue.close(saveDrainTimeout);
      if (!drained) {
        LOG.warn("SaveQueue did not finish draining within {}", saveDrainTimeout);
      }
    }
    if (screenManager != null) {
      try {
        screenManager.disposeAll();
      } catch (Exception e) {
        LOG.warn("Error disposing screens during shutdown", e);
      }
    }
    if (platformSkin != null) {
      try {
        platformSkin.dispose();
      } catch (Exception e) {
        LOG.warn("Error disposing skin during shutdown", e);
      }
    }
    if (assetService != null) {
      try {
        assetService.dispose();
      } catch (Exception e) {
        LOG.warn("Error disposing assets during shutdown", e);
      }
    }
    try {
      platformServices.shutdown();
    } catch (Exception e) {
      LOG.warn("Error shutting down platform services", e);
    }
  }
}
