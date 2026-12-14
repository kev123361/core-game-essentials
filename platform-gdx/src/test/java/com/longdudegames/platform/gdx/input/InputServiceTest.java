package com.longdudegames.platform.gdx.input;

import static org.assertj.core.api.Assertions.assertThat;

import com.longdudegames.platform.core.event.EventBus;
import com.longdudegames.platform.core.platform.NoopPlatformServices;
import com.longdudegames.platform.core.settings.GlyphStyle;
import com.longdudegames.platform.core.settings.InputBinding;
import com.longdudegames.platform.core.settings.PlatformSettings;
import com.longdudegames.platform.core.settings.SettingsStore;
import com.longdudegames.platform.testkit.TestPlatform;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InputServiceTest {

  @Test
  void deduplicatesRawPlayStationPadWhenSteamVirtualPadIsPresent() {
    List<String> connected = List.of("DualSense Wireless Controller", "Steam Virtual Gamepad");

    assertThat(
            ControllerDeduplicator.shouldSuppressDuplicate(
                "DualSense Wireless Controller", connected, true))
        .isTrue();
    assertThat(
            ControllerDeduplicator.shouldSuppressDuplicate(
                "Steam Virtual Gamepad", connected, true))
        .isFalse();
    assertThat(
            ControllerDeduplicator.shouldSuppressDuplicate(
                "DualSense Wireless Controller", connected, false))
        .isFalse();

    assertThat(ControllerDeduplicator.detectDeviceTypeFromName("DualSense Wireless Controller"))
        .isEqualTo(InputDeviceType.PLAYSTATION);
    assertThat(ControllerDeduplicator.detectDeviceTypeFromName("Nintendo Switch Pro Controller"))
        .isEqualTo(InputDeviceType.SWITCH);
    assertThat(ControllerDeduplicator.detectDeviceTypeFromName("Steam Deck"))
        .isEqualTo(InputDeviceType.STEAM_DECK);
    assertThat(ControllerDeduplicator.detectDeviceTypeFromName("Xbox One Controller"))
        .isEqualTo(InputDeviceType.XBOX);
  }

  @Test
  void tracksDeviceSwitchesGlyphsRebindingPersistenceAndHoldRepeat(@TempDir Path tempDir)
      throws IOException {
    EventBus bus = new EventBus();
    List<InputDeviceChangedEvent> deviceEvents = new ArrayList<>();
    bus.subscribe(InputDeviceChangedEvent.class, deviceEvents::add);

    SettingsStore settings =
        new SettingsStore(tempDir.resolve("settings.json"), TestPlatform.defaultClock(), bus);
    PlatformSettings.registerAll(settings);

    InputService input = new InputService(settings, bus, new NoopPlatformServices());
    assertThat(input.promptFor(InputActions.UI_ACCEPT)).isEqualTo("[Enter]");

    // Switching to PlayStation pad hides cursor and updates glyphs.
    input.setSyntheticActionHeld(InputActions.UI_DOWN, true, InputDeviceType.PLAYSTATION);
    input.update(0.016f, InputContext.UI);

    assertThat(input.lastUsedDevice()).isEqualTo(InputDeviceType.PLAYSTATION);
    assertThat(input.isCursorHidden()).isTrue();
    assertThat(input.promptFor(InputActions.UI_ACCEPT)).isEqualTo("[Cross]");
    assertThat(input.isJustPressed(InputActions.UI_DOWN)).isTrue();
    assertThat(input.isRepeated(InputActions.UI_DOWN)).isTrue();
    assertThat(deviceEvents).hasSize(1);

    // Hold-to-repeat fires after initial delay (0.35s).
    input.update(0.20f, InputContext.UI);
    assertThat(input.isRepeated(InputActions.UI_DOWN)).isFalse();
    input.update(0.20f, InputContext.UI);
    assertThat(input.isRepeated(InputActions.UI_DOWN)).isTrue();

    // Glyph style override forces Switch prompts.
    settings.set(PlatformSettings.INPUT_GLYPH_STYLE, GlyphStyle.SWITCH);
    assertThat(input.promptFor(InputActions.UI_TAB_LEFT)).isEqualTo("[L]");

    // Conflict detection & rebinding persistence across restart.
    assertThat(input.findConflictingAction(InputActions.UI_ACCEPT, "ESCAPE", false))
        .contains(InputActions.UI_BACK);
    input.rebindKeyboard(InputActions.UI_ACCEPT, "SPACE");
    settings.flush();

    SettingsStore reloaded =
        new SettingsStore(tempDir.resolve("settings.json"), TestPlatform.defaultClock(), null);
    PlatformSettings.registerAll(reloaded);
    InputService reloadedInput = new InputService(reloaded, null, new NoopPlatformServices());
    reloaded.load();
    assertThat(reloadedInput.binding(InputActions.UI_ACCEPT))
        .isEqualTo(new InputBinding("SPACE", "A"));
  }
}
