package com.longdudegames.platform.gdx.input;

import com.longdudegames.platform.core.settings.GlyphStyle;
import com.longdudegames.platform.core.settings.InputBinding;
import java.util.Locale;
import java.util.Objects;

/**
 * Resolves displayable button prompts for an {@link InputBinding} and active {@link
 * InputDeviceType}, honoring the user's {@link GlyphStyle} override.
 */
public final class GlyphProvider {

  public InputDeviceType effectiveDevice(InputDeviceType detected, GlyphStyle override) {
    Objects.requireNonNull(detected, "detected");
    if (override == null || override == GlyphStyle.AUTO) {
      return detected;
    }
    return switch (override) {
      case AUTO -> detected;
      case XBOX -> InputDeviceType.XBOX;
      case PLAYSTATION -> InputDeviceType.PLAYSTATION;
      case SWITCH -> InputDeviceType.SWITCH;
      case STEAM_DECK -> InputDeviceType.STEAM_DECK;
      case KEYBOARD -> InputDeviceType.KEYBOARD_MOUSE;
    };
  }

  public String glyphFor(InputBinding binding, InputDeviceType detected, GlyphStyle override) {
    Objects.requireNonNull(binding, "binding");
    InputDeviceType device = effectiveDevice(detected, override);
    if (!device.isGamepad()) {
      return formatKeyboardToken(binding.keyboard());
    }
    return formatGamepadToken(binding.gamepad(), device);
  }

  public static String formatKeyboardToken(String token) {
    if (token == null || token.isBlank()) {
      return "[Unbound]";
    }
    return switch (token.trim().toUpperCase(Locale.ROOT)) {
      case "ESCAPE" -> "[Esc]";
      case "ENTER" -> "[Enter]";
      case "SPACE" -> "[Space]";
      case "UP" -> "[Up]";
      case "DOWN" -> "[Down]";
      case "LEFT" -> "[Left]";
      case "RIGHT" -> "[Right]";
      default -> "[" + token.trim().toUpperCase(Locale.ROOT) + "]";
    };
  }

  public static String formatGamepadToken(String token, InputDeviceType device) {
    if (token == null || token.isBlank()) {
      return "[Unbound]";
    }
    String code = token.trim().toUpperCase(Locale.ROOT);
    return switch (device) {
      case PLAYSTATION ->
          switch (code) {
            case "A" -> "[Cross]";
            case "B" -> "[Circle]";
            case "X" -> "[Square]";
            case "Y" -> "[Triangle]";
            case "LB" -> "[L1]";
            case "RB" -> "[R1]";
            case "START" -> "[Options]";
            case "BACK" -> "[Share]";
            default -> "[" + code + "]";
          };
      case SWITCH ->
          switch (code) {
            case "LB" -> "[L]";
            case "RB" -> "[R]";
            case "START" -> "[+]";
            case "BACK" -> "[-]";
            default -> "[" + code + "]";
          };
      case STEAM_DECK ->
          switch (code) {
            case "LB" -> "[L1]";
            case "RB" -> "[R1]";
            case "START" -> "[Menu]";
            case "BACK" -> "[View]";
            default -> "[" + code + "]";
          };
      default ->
          switch (code) {
            case "START" -> "[Menu]";
            case "BACK" -> "[View]";
            default -> "[" + code + "]";
          };
    };
  }
}
