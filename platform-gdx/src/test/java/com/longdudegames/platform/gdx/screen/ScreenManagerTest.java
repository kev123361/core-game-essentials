package com.longdudegames.platform.gdx.screen;

import static org.assertj.core.api.Assertions.assertThat;

import com.longdudegames.platform.core.event.EventBus;
import com.longdudegames.platform.gdx.asset.AssetService;
import com.longdudegames.platform.gdx.input.InputContext;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScreenManagerTest {

  @Test
  void managesScreenStackModalLayerTransparencyAndBackNavigation() {
    EventBus bus = new EventBus();
    List<ScreenChangedEvent> events = new ArrayList<>();
    bus.subscribe(ScreenChangedEvent.class, events::add);
    ScreenManager manager = new ScreenManager(bus);

    List<String> log = new ArrayList<>();
    RecordingScreen title = new RecordingScreen("Title", InputContext.UI, false, log);
    RecordingScreen play = new RecordingScreen("Play", InputContext.GAMEPLAY, false, log);
    RecordingScreen pauseModal = new RecordingScreen("Pause", InputContext.DIALOG, true, log);

    manager.resize(1280, 720);
    manager.push(title);
    assertThat(manager.activeInputContext()).isEqualTo(InputContext.UI);

    manager.push(play);
    assertThat(manager.activeInputContext()).isEqualTo(InputContext.GAMEPLAY);
    assertThat(manager.screenDepth()).isEqualTo(2);

    manager.pushModal(pauseModal);
    assertThat(manager.hasModal()).isTrue();
    assertThat(manager.activeInputContext()).isEqualTo(InputContext.DIALOG);

    // Transparent modal renders Play underneath Pause, NOT Title.
    log.clear();
    manager.render(0.016f);
    assertThat(log).containsExactly("render:Play", "render:Pause");

    // Back pops modal first, then returns to Play.
    assertThat(manager.handleBack()).isTrue();
    assertThat(manager.hasModal()).isFalse();
    assertThat(manager.activeScreen().orElseThrow().name()).isEqualTo("Play");
    assertThat(manager.activeInputContext()).isEqualTo(InputContext.GAMEPLAY);

    // Back pops Play, returns to Title; Back on root Title returns false.
    assertThat(manager.handleBack()).isTrue();
    assertThat(manager.activeScreen().orElseThrow().name()).isEqualTo("Title");
    assertThat(manager.handleBack()).isFalse();
    assertThat(events).isNotEmpty();

    manager.disposeAll();
    assertThat(manager.screenDepth()).isZero();
  }

  @Test
  void fadeTransitionRunsMidpointActionAndReturnsToIdle() {
    ScreenManager manager = new ScreenManager(null);
    List<String> log = new ArrayList<>();
    manager.push(new RecordingScreen("Title", InputContext.UI, false, log));

    manager.replaceWithFade(new RecordingScreen("Game", InputContext.GAMEPLAY, false, log), 0.4f);
    assertThat(manager.transition().isActive()).isTrue();
    assertThat(manager.activeScreen().orElseThrow().name()).isEqualTo("Title");

    manager.update(0.1f);
    assertThat(manager.transition().phase()).isEqualTo(ScreenTransition.Phase.FADING_OUT);
    assertThat(manager.transition().fadeAlpha()).isBetween(0.4f, 0.6f);

    manager.update(0.15f); // crosses 0.2s midpoint -> swaps to Game
    assertThat(manager.transition().phase()).isEqualTo(ScreenTransition.Phase.FADING_IN);
    assertThat(manager.activeScreen().orElseThrow().name()).isEqualTo("Game");

    manager.update(0.2f);
    assertThat(manager.transition().isActive()).isFalse();
    assertThat(manager.transition().fadeAlpha()).isZero();
  }

  @Test
  void loadingScreenReplacesSelfWhenAssetServiceFinishes() {
    AssetService assets = new AssetService();
    ScreenManager manager = new ScreenManager(null);
    List<String> log = new ArrayList<>();
    LoadingScreen loading =
        new LoadingScreen(
            assets, manager, () -> new RecordingScreen("Ready", InputContext.UI, false, log));

    manager.push(loading);
    assertThat(loading.progress()).isEqualTo(1.0f);
    manager.update(0.016f);
    assertThat(manager.activeScreen().orElseThrow().name()).isEqualTo("Ready");
  }

  private static final class RecordingScreen implements PlatformScreen {
    private final String name;
    private final InputContext context;
    private final boolean transparent;
    private final List<String> log;

    RecordingScreen(String name, InputContext context, boolean transparent, List<String> log) {
      this.name = name;
      this.context = context;
      this.transparent = transparent;
      this.log = log;
    }

    @Override
    public String name() {
      return name;
    }

    @Override
    public InputContext inputContext() {
      return context;
    }

    @Override
    public boolean isTransparent() {
      return transparent;
    }

    @Override
    public void onEnter() {
      log.add("enter:" + name);
    }

    @Override
    public void onExit() {
      log.add("exit:" + name);
    }

    @Override
    public void onPause() {
      log.add("pause:" + name);
    }

    @Override
    public void onResume() {
      log.add("resume:" + name);
    }

    @Override
    public void render(float deltaSeconds) {
      log.add("render:" + name);
    }

    @Override
    public void dispose() {
      log.add("dispose:" + name);
    }
  }
}
