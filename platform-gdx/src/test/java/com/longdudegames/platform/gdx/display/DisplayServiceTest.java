package com.longdudegames.platform.gdx.display;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.longdudegames.platform.core.settings.PlatformSettings;
import com.longdudegames.platform.core.settings.Resolution;
import com.longdudegames.platform.core.settings.SettingsSnapshot;
import com.longdudegames.platform.core.settings.SettingsStore;
import com.longdudegames.platform.core.settings.WindowMode;
import com.longdudegames.platform.testkit.FakeClock;
import com.longdudegames.platform.testkit.TestPlatform;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DisplayServiceTest {

  @Test
  void appliesDesktopDisplayModesAndRevertsAfterTimeout(@TempDir Path tempDir) {
    FakeClock clock = TestPlatform.defaultClock();
    SettingsStore store = new SettingsStore(tempDir.resolve("settings.json"), clock, null);
    PlatformSettings.registerAll(store);

    RecordingDisplayBackend backend = new RecordingDisplayBackend();
    DisplayService display = new DisplayService(store, backend, clock, false);

    SettingsSnapshot prev = store.snapshot();
    store.set(PlatformSettings.DISPLAY_WINDOW_MODE, WindowMode.WINDOWED);
    store.set(PlatformSettings.DISPLAY_RESOLUTION, new Resolution(1280, 720));
    store.set(PlatformSettings.DISPLAY_VSYNC, false);
    store.set(PlatformSettings.DISPLAY_FPS_CAP, 120);

    display.applyWithConfirmation(prev);
    assertThat(backend.calls).contains("vsync:false", "fps:120", "windowed:1280x720");
    assertThat(display.confirmation().isPending()).isTrue();

    backend.calls.clear();
    clock.advance(Duration.ofSeconds(15));
    assertThat(display.tick()).isTrue();
    assertThat(store.get(PlatformSettings.DISPLAY_WINDOW_MODE)).isEqualTo(WindowMode.BORDERLESS);
    assertThat(backend.calls).contains("borderless:Primary");
  }

  @Test
  void steamDeckForcesFullscreenIgnoringWindowedSettings(@TempDir Path tempDir) {
    FakeClock clock = TestPlatform.defaultClock();
    SettingsStore store = new SettingsStore(tempDir.resolve("settings.json"), clock, null);
    PlatformSettings.registerAll(store);
    store.set(PlatformSettings.DISPLAY_WINDOW_MODE, WindowMode.WINDOWED);

    RecordingDisplayBackend backend = new RecordingDisplayBackend();
    DisplayService display = new DisplayService(store, backend, clock, true);

    display.applyWithConfirmation(store.snapshot());
    assertThat(backend.calls).contains("fullscreen:Primary:1920x1080");
    assertThat(display.confirmation().isPending()).isFalse();
  }

  @Test
  void computesClampedUiScaleAcrossTargetResolutions() {
    assertThat(DisplayService.computeUiScale(1280, 800, 1.0f)).isCloseTo(0.75f, within(0.01f));
    assertThat(DisplayService.computeUiScale(1920, 1080, 1.0f)).isCloseTo(1.0f, within(0.01f));
    assertThat(DisplayService.computeUiScale(2560, 1440, 1.0f)).isCloseTo(1.333f, within(0.01f));
    assertThat(DisplayService.computeUiScale(3840, 2160, 1.0f)).isCloseTo(2.0f, within(0.01f));
    assertThat(DisplayService.computeUiScale(3440, 1440, 1.25f)).isCloseTo(1.666f, within(0.01f));
    assertThat(DisplayService.computeUiScale(3840, 2160, 2.0f)).isEqualTo(2.0f);
  }

  private static final class RecordingDisplayBackend implements DisplayBackend {
    final List<String> calls = new ArrayList<>();
    private final MonitorInfo primary =
        new MonitorInfo(
            0,
            "Primary",
            0,
            0,
            new Resolution(1920, 1080),
            List.of(new Resolution(1920, 1080), new Resolution(1280, 720)));

    @Override
    public List<MonitorInfo> monitors() {
      return List.of(primary);
    }

    @Override
    public void setWindowed(Resolution resolution) {
      calls.add("windowed:" + resolution);
    }

    @Override
    public void setBorderless(MonitorInfo monitor) {
      calls.add("borderless:" + monitor.name());
    }

    @Override
    public void setFullscreen(MonitorInfo monitor, Resolution resolution) {
      calls.add("fullscreen:" + monitor.name() + ":" + resolution);
    }

    @Override
    public void setVsync(boolean enabled) {
      calls.add("vsync:" + enabled);
    }

    @Override
    public void setForegroundFps(int fpsCap) {
      calls.add("fps:" + fpsCap);
    }
  }
}
