package com.longdudegames.platform.core.settings;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DisplayChangeConfirmationTest {

  @Test
  void autoRevertsSettingsStoreAfterFifteenSeconds(@TempDir Path tempDir) {
    SettingsStoreTest.MutableClock clock = new SettingsStoreTest.MutableClock();
    SettingsStore store = new SettingsStore(tempDir.resolve("settings.json"), clock, null);
    PlatformSettings.registerAll(store);

    SettingsStore.SettingsSession edit = store.beginEdit();
    edit.set(PlatformSettings.DISPLAY_WINDOW_MODE, WindowMode.FULLSCREEN);
    edit.set(PlatformSettings.DISPLAY_RESOLUTION, new Resolution(2560, 1440));
    SettingsSnapshot previous = edit.commit();

    DisplayChangeConfirmation confirmation = new DisplayChangeConfirmation(clock);
    confirmation.begin(previous, store::restore);

    assertThat(confirmation.isPending()).isTrue();
    assertThat(confirmation.remainingSeconds()).isEqualTo(15L);

    clock.advance(Duration.ofMillis(14_999));
    assertThat(confirmation.remainingSeconds()).isEqualTo(1L);
    assertThat(confirmation.tick()).isFalse();
    assertThat(store.get(PlatformSettings.DISPLAY_WINDOW_MODE)).isEqualTo(WindowMode.FULLSCREEN);

    clock.advance(Duration.ofMillis(1));
    assertThat(confirmation.tick()).isTrue();
    assertThat(confirmation.isPending()).isFalse();
    assertThat(confirmation.remainingSeconds()).isZero();
    assertThat(store.get(PlatformSettings.DISPLAY_WINDOW_MODE)).isEqualTo(WindowMode.BORDERLESS);
    assertThat(store.get(PlatformSettings.DISPLAY_RESOLUTION))
        .isEqualTo(new Resolution(1920, 1080));
  }

  @Test
  void confirmCancelsPendingRevert(@TempDir Path tempDir) {
    SettingsStoreTest.MutableClock clock = new SettingsStoreTest.MutableClock();
    SettingsStore store = new SettingsStore(tempDir.resolve("settings.json"), clock, null);
    PlatformSettings.registerAll(store);

    SettingsSnapshot previous = store.snapshot();
    store.set(PlatformSettings.DISPLAY_WINDOW_MODE, WindowMode.WINDOWED);

    DisplayChangeConfirmation confirmation = new DisplayChangeConfirmation(clock);
    confirmation.begin(previous, store::restore);

    clock.advance(Duration.ofSeconds(5));
    assertThat(confirmation.remainingSeconds()).isEqualTo(10L);

    confirmation.confirm();
    assertThat(confirmation.isPending()).isFalse();

    clock.advance(Duration.ofSeconds(30));
    assertThat(confirmation.tick()).isFalse();
    assertThat(store.get(PlatformSettings.DISPLAY_WINDOW_MODE)).isEqualTo(WindowMode.WINDOWED);
  }

  @Test
  void manualRevertRestoresImmediately(@TempDir Path tempDir) {
    SettingsStoreTest.MutableClock clock = new SettingsStoreTest.MutableClock();
    SettingsStore store = new SettingsStore(tempDir.resolve("settings.json"), clock, null);
    PlatformSettings.registerAll(store);

    SettingsSnapshot previous = store.snapshot();
    store.set(PlatformSettings.DISPLAY_MONITOR, 2);

    DisplayChangeConfirmation confirmation = new DisplayChangeConfirmation(clock);
    confirmation.begin(previous, store::restore);
    confirmation.revert();

    assertThat(confirmation.isPending()).isFalse();
    assertThat(store.get(PlatformSettings.DISPLAY_MONITOR)).isZero();
  }
}
