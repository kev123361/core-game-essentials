package com.longdudegames.platform.core.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.longdudegames.platform.core.event.EventBus;
import com.longdudegames.platform.core.io.AtomicFileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsStoreTest {

  @Test
  void firstLoadUsesDefaultsAndInvokesApplyHooks(@TempDir Path tempDir) {
    MutableClock clock = new MutableClock();
    AtomicReference<Float> appliedMaster = new AtomicReference<>();
    SettingDefinition<Float> master =
        SettingDefinition.floatSetting("audio.master")
            .range(0f, 1f)
            .defaultValue(0.8f)
            .category(SettingCategories.AUDIO)
            .onApply(appliedMaster::set)
            .build();

    SettingsStore store =
        new SettingsStore(tempDir.resolve("settings.json"), clock, new EventBus());
    store.register(master);

    SettingsLoadResult result = store.load();
    assertThat(result).isEqualTo(SettingsLoadResult.USED_DEFAULTS_NEW_FILE);
    assertThat(store.get(master)).isEqualTo(0.8f);
    assertThat(appliedMaster.get()).isEqualTo(0.8f);
  }

  @Test
  void corruptPrimaryRecoversFromBackupThenFallsBackToDefaults(@TempDir Path tempDir)
      throws IOException {
    Path file = tempDir.resolve("settings.json");
    Path backup = AtomicFileWriter.backupPathOf(file);
    MutableClock clock = new MutableClock();

    // Write valid backup and corrupt primary.
    Files.writeString(backup, "{\"audio.master\": 0.45, \"display.vsync\": false}");
    Files.writeString(file, "{not valid json");

    SettingsStore store = new SettingsStore(file, clock, null);
    PlatformSettings.registerAll(store);

    assertThat(store.load()).isEqualTo(SettingsLoadResult.RECOVERED_FROM_BACKUP);
    assertThat(store.get(PlatformSettings.AUDIO_MASTER)).isEqualTo(0.45f);
    assertThat(store.get(PlatformSettings.DISPLAY_VSYNC)).isFalse();

    // Corrupt both files -> falls back to defaults.
    Files.writeString(backup, "[1, 2, 3]");
    assertThat(store.load()).isEqualTo(SettingsLoadResult.USED_DEFAULTS_CORRUPT);
    assertThat(store.get(PlatformSettings.AUDIO_MASTER)).isEqualTo(0.8f);
    assertThat(store.get(PlatformSettings.DISPLAY_VSYNC)).isTrue();
  }

  @Test
  void clampsOutOfRangeValuesAndRetainsUnknownKeysAcrossSave(@TempDir Path tempDir)
      throws IOException {
    Path file = tempDir.resolve("settings.json");
    Files.writeString(
        file,
        """
        {
          "audio.master": 9.5,
          "display.fps_cap": -20,
          "display.window_mode": "NOT_A_MODE",
          "display.resolution": "1280x800",
          "display.vsync": "wrong_type",
          "future.mod_setting": { "enabled": true, "weight": 42 }
        }
        """);

    MutableClock clock = new MutableClock();
    SettingsStore store = new SettingsStore(file, clock, null);
    PlatformSettings.registerAll(store);

    assertThat(store.load()).isEqualTo(SettingsLoadResult.LOADED_PRIMARY);
    assertThat(store.get(PlatformSettings.AUDIO_MASTER)).isEqualTo(1.0f);
    assertThat(store.get(PlatformSettings.DISPLAY_FPS_CAP)).isEqualTo(0);
    assertThat(store.get(PlatformSettings.DISPLAY_WINDOW_MODE)).isEqualTo(WindowMode.BORDERLESS);
    assertThat(store.get(PlatformSettings.DISPLAY_RESOLUTION)).isEqualTo(new Resolution(1280, 800));
    assertThat(store.get(PlatformSettings.DISPLAY_VSYNC)).isTrue();
    assertThat(store.unknownKeys()).containsKey("future.mod_setting");

    // Edit one setting, flush, and reload into a fresh store -> unknown key must survive intact.
    store.set(PlatformSettings.AUDIO_MUSIC, 0.35f);
    store.flush();

    SettingsStore reloaded = new SettingsStore(file, clock, null);
    PlatformSettings.registerAll(reloaded);
    assertThat(reloaded.load()).isEqualTo(SettingsLoadResult.LOADED_PRIMARY);
    assertThat(reloaded.get(PlatformSettings.AUDIO_MUSIC)).isEqualTo(0.35f);
    assertThat(reloaded.get(PlatformSettings.DISPLAY_RESOLUTION))
        .isEqualTo(new Resolution(1280, 800));
    assertThat(reloaded.unknownKeys().get("future.mod_setting").get("weight").asInt())
        .isEqualTo(42);
  }

  @Test
  void debouncesPersistenceUntilWindowElapsesAndFlushWritesImmediately(@TempDir Path tempDir)
      throws IOException {
    Path file = tempDir.resolve("settings.json");
    MutableClock clock = new MutableClock();
    SettingsStore store =
        new SettingsStore(file, clock, Duration.ofMillis(500), new AtomicFileWriter(), null);
    PlatformSettings.registerAll(store);

    store.set(PlatformSettings.AUDIO_MASTER, 0.5f);
    assertThat(store.isDirty()).isTrue();
    assertThat(file).doesNotExist();

    clock.advance(Duration.ofMillis(300));
    assertThat(store.tick()).isFalse();
    assertThat(file).doesNotExist();

    // Another edit resets the debounce timer.
    store.set(PlatformSettings.AUDIO_MASTER, 0.6f);
    clock.advance(Duration.ofMillis(300));
    assertThat(store.tick()).isFalse();
    assertThat(file).doesNotExist();

    clock.advance(Duration.ofMillis(200));
    assertThat(store.tick()).isTrue();
    assertThat(store.isDirty()).isFalse();
    assertThat(file).exists();

    // Immediate flush bypasses debounce window.
    store.set(PlatformSettings.AUDIO_SFX, 0.25f);
    assertThat(store.isDirty()).isTrue();
    store.flush();
    assertThat(store.isDirty()).isFalse();

    SettingsStore check = new SettingsStore(file, clock, null);
    PlatformSettings.registerAll(check);
    check.load();
    assertThat(check.get(PlatformSettings.AUDIO_SFX)).isEqualTo(0.25f);
  }

  @Test
  void pendingSessionIsolatesEditsSupportsBindingsAndTracksConfirmRequired(@TempDir Path tempDir)
      throws IOException {
    Path file = tempDir.resolve("settings.json");
    MutableClock clock = new MutableClock();
    EventBus bus = new EventBus();
    List<SettingChangedEvent> events = new ArrayList<>();
    bus.subscribe(SettingChangedEvent.class, events::add);

    SettingDefinition<InputBinding> endTurn =
        SettingDefinition.bindingSetting("input.bind.end_turn")
            .defaultValue(new InputBinding("SPACE", "Y"))
            .category(SettingCategories.INPUT)
            .build();

    SettingsStore store = new SettingsStore(file, clock, bus);
    PlatformSettings.registerAll(store);
    store.register(endTurn);

    SettingsStore.SettingsSession session = store.beginEdit();
    assertThat(session.hasUnsavedChanges()).isFalse();
    assertThat(session.hasConfirmRequiredChanges()).isFalse();

    session.set(PlatformSettings.DISPLAY_WINDOW_MODE, WindowMode.WINDOWED);
    session.set(endTurn, new InputBinding("E", "RB"));
    assertThat(session.hasUnsavedChanges()).isTrue();
    assertThat(session.hasConfirmRequiredChanges()).isTrue();
    assertThat(store.get(PlatformSettings.DISPLAY_WINDOW_MODE)).isEqualTo(WindowMode.BORDERLESS);
    assertThat(events).isEmpty();

    SettingsSnapshot previous = session.commit();
    assertThat(previous.get(PlatformSettings.DISPLAY_WINDOW_MODE)).isEqualTo(WindowMode.BORDERLESS);
    assertThat(store.get(PlatformSettings.DISPLAY_WINDOW_MODE)).isEqualTo(WindowMode.WINDOWED);
    assertThat(store.get(endTurn)).isEqualTo(new InputBinding("E", "RB"));
    assertThat(events).hasSize(2);

    assertThatThrownBy(() -> session.set(PlatformSettings.AUDIO_MASTER, 0.1f))
        .isInstanceOf(IllegalStateException.class);

    // Save and reload binding.
    store.flush();
    SettingsStore reloaded = new SettingsStore(file, clock, null);
    PlatformSettings.registerAll(reloaded);
    reloaded.register(endTurn);
    reloaded.load();
    assertThat(reloaded.get(endTurn)).isEqualTo(new InputBinding("E", "RB"));
  }

  @Test
  void visibilityPredicateHidesDesktopDisplayOptionsOnSteamDeck(@TempDir Path tempDir) {
    SettingsStore store =
        new SettingsStore(tempDir.resolve("settings.json"), new MutableClock(), null);
    PlatformSettings.registerAll(store);

    List<String> desktopDisplayIds =
        store
            .definitionsInCategory(SettingCategories.DISPLAY, SettingVisibilityContext.DESKTOP)
            .stream()
            .map(SettingDefinition::id)
            .toList();
    List<String> deckDisplayIds =
        store
            .definitionsInCategory(SettingCategories.DISPLAY, SettingVisibilityContext.STEAM_DECK)
            .stream()
            .map(SettingDefinition::id)
            .toList();

    assertThat(desktopDisplayIds)
        .contains("display.window_mode", "display.monitor", "display.resolution", "display.vsync");
    assertThat(deckDisplayIds)
        .doesNotContain("display.window_mode", "display.monitor", "display.resolution")
        .contains("display.vsync", "display.fps_cap", "display.ui_scale");
  }

  static final class MutableClock extends Clock {
    private Instant now = Instant.parse("2026-12-13T12:00:00Z");

    void advance(Duration duration) {
      now = now.plus(duration);
    }

    @Override
    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return now;
    }
  }
}
