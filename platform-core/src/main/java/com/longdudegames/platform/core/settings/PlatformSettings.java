package com.longdudegames.platform.core.settings;

import java.util.List;

/** Built-in platform setting definitions shared across all games. */
public final class PlatformSettings {

  // Audio
  public static final SettingDefinition<Float> AUDIO_MASTER =
      SettingDefinition.floatSetting("audio.master")
          .range(0.0f, 1.0f)
          .step(0.05f)
          .defaultValue(0.8f)
          .category(SettingCategories.AUDIO)
          .labelKey("settings.audio.master")
          .build();

  public static final SettingDefinition<Float> AUDIO_MUSIC =
      SettingDefinition.floatSetting("audio.music")
          .range(0.0f, 1.0f)
          .step(0.05f)
          .defaultValue(0.8f)
          .category(SettingCategories.AUDIO)
          .labelKey("settings.audio.music")
          .build();

  public static final SettingDefinition<Float> AUDIO_SFX =
      SettingDefinition.floatSetting("audio.sfx")
          .range(0.0f, 1.0f)
          .step(0.05f)
          .defaultValue(0.8f)
          .category(SettingCategories.AUDIO)
          .labelKey("settings.audio.sfx")
          .build();

  public static final SettingDefinition<Float> AUDIO_UI =
      SettingDefinition.floatSetting("audio.ui")
          .range(0.0f, 1.0f)
          .step(0.05f)
          .defaultValue(0.8f)
          .category(SettingCategories.AUDIO)
          .labelKey("settings.audio.ui")
          .build();

  public static final SettingDefinition<Boolean> AUDIO_MUTE_UNFOCUSED =
      SettingDefinition.boolSetting("audio.mute_when_unfocused")
          .defaultValue(true)
          .category(SettingCategories.AUDIO)
          .labelKey("settings.audio.mute_when_unfocused")
          .build();

  // Display (mode/monitor/resolution hidden on Steam Deck under Gamescope)
  public static final SettingDefinition<WindowMode> DISPLAY_WINDOW_MODE =
      SettingDefinition.enumSetting("display.window_mode", WindowMode.class)
          .defaultValue(WindowMode.BORDERLESS)
          .category(SettingCategories.DISPLAY)
          .labelKey("settings.display.window_mode")
          .requiresConfirm(true)
          .visibleWhen(ctx -> !ctx.steamDeck())
          .build();

  public static final SettingDefinition<Integer> DISPLAY_MONITOR =
      SettingDefinition.intSetting("display.monitor")
          .range(0, 16)
          .step(1)
          .defaultValue(0)
          .category(SettingCategories.DISPLAY)
          .labelKey("settings.display.monitor")
          .requiresConfirm(true)
          .visibleWhen(ctx -> !ctx.steamDeck())
          .build();

  public static final SettingDefinition<Resolution> DISPLAY_RESOLUTION =
      SettingDefinition.resolutionSetting("display.resolution")
          .defaultValue(new Resolution(1920, 1080))
          .category(SettingCategories.DISPLAY)
          .labelKey("settings.display.resolution")
          .requiresConfirm(true)
          .visibleWhen(ctx -> !ctx.steamDeck())
          .build();

  public static final SettingDefinition<Boolean> DISPLAY_VSYNC =
      SettingDefinition.boolSetting("display.vsync")
          .defaultValue(true)
          .category(SettingCategories.DISPLAY)
          .labelKey("settings.display.vsync")
          .build();

  public static final SettingDefinition<Integer> DISPLAY_FPS_CAP =
      SettingDefinition.intSetting("display.fps_cap")
          .range(0, 360)
          .step(30)
          .defaultValue(0)
          .category(SettingCategories.DISPLAY)
          .labelKey("settings.display.fps_cap")
          .build();

  public static final SettingDefinition<Float> DISPLAY_UI_SCALE =
      SettingDefinition.floatSetting("display.ui_scale")
          .range(0.75f, 2.0f)
          .step(0.05f)
          .defaultValue(1.0f)
          .category(SettingCategories.DISPLAY)
          .labelKey("settings.display.ui_scale")
          .build();

  // Input
  public static final SettingDefinition<Float> INPUT_DEADZONE =
      SettingDefinition.floatSetting("input.deadzone")
          .range(0.05f, 0.50f)
          .step(0.05f)
          .defaultValue(0.20f)
          .category(SettingCategories.INPUT)
          .labelKey("settings.input.deadzone")
          .build();

  public static final SettingDefinition<GlyphStyle> INPUT_GLYPH_STYLE =
      SettingDefinition.enumSetting("input.glyph_style", GlyphStyle.class)
          .defaultValue(GlyphStyle.AUTO)
          .category(SettingCategories.INPUT)
          .labelKey("settings.input.glyph_style")
          .build();

  public static final SettingDefinition<Boolean> INPUT_HIDE_CURSOR_ON_GAMEPAD =
      SettingDefinition.boolSetting("input.hide_cursor_on_gamepad")
          .defaultValue(true)
          .category(SettingCategories.INPUT)
          .labelKey("settings.input.hide_cursor_on_gamepad")
          .build();

  // Gameplay / accessibility (English only in v0.1, no language setting)
  public static final SettingDefinition<Boolean> GAMEPLAY_SCREENSHAKE =
      SettingDefinition.boolSetting("gameplay.screenshake")
          .defaultValue(true)
          .category(SettingCategories.GAMEPLAY)
          .labelKey("settings.gameplay.screenshake")
          .build();

  public static final SettingDefinition<Boolean> GAMEPLAY_REDUCED_MOTION =
      SettingDefinition.boolSetting("gameplay.reduced_motion")
          .defaultValue(false)
          .category(SettingCategories.GAMEPLAY)
          .labelKey("settings.gameplay.reduced_motion")
          .build();

  private static final List<SettingDefinition<?>> ALL =
      List.of(
          AUDIO_MASTER,
          AUDIO_MUSIC,
          AUDIO_SFX,
          AUDIO_UI,
          AUDIO_MUTE_UNFOCUSED,
          DISPLAY_WINDOW_MODE,
          DISPLAY_MONITOR,
          DISPLAY_RESOLUTION,
          DISPLAY_VSYNC,
          DISPLAY_FPS_CAP,
          DISPLAY_UI_SCALE,
          INPUT_DEADZONE,
          INPUT_GLYPH_STYLE,
          INPUT_HIDE_CURSOR_ON_GAMEPAD,
          GAMEPLAY_SCREENSHAKE,
          GAMEPLAY_REDUCED_MOTION);

  private PlatformSettings() {}

  public static List<SettingDefinition<?>> all() {
    return ALL;
  }

  public static void registerAll(SettingsStore store) {
    for (SettingDefinition<?> definition : ALL) {
      store.register(definition);
    }
  }
}
