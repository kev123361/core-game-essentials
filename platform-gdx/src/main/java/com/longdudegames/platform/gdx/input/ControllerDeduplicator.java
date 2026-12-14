package com.longdudegames.platform.gdx.input;

import java.util.Collection;
import java.util.Locale;

/**
 * Controller family detection and physical-vs-Steam-virtual deduplication (per plan R2 / 1.2-#2).
 *
 * <p>When Steam Input gamepad emulation is active, SDL/Jamepad can expose both a physical
 * PlayStation/Switch controller and Steam's virtual gamepad simultaneously if Steam did not filter
 * the raw HID device. This helper identifies virtual pads and suppresses raw physical duplicates.
 */
public final class ControllerDeduplicator {

  private ControllerDeduplicator() {}

  public static boolean isSteamVirtualController(String controllerName) {
    if (controllerName == null) {
      return false;
    }
    String lower = controllerName.toLowerCase(Locale.ROOT);
    return lower.contains("steam virtual")
        || lower.contains("valve")
        || lower.contains("xinput controller")
        || (lower.contains("microsoft x-box 360 pad") && lower.contains("steam"));
  }

  public static boolean isRawNonXboxPhysical(String controllerName) {
    InputDeviceType type = detectDeviceTypeFromName(controllerName);
    return (type == InputDeviceType.PLAYSTATION || type == InputDeviceType.SWITCH)
        && !isSteamVirtualController(controllerName);
  }

  /**
   * Returns {@code true} if {@code controllerName} should be ignored because a Steam virtual
   * controller is simultaneously present while running under Steam.
   */
  public static boolean shouldSuppressDuplicate(
      String controllerName, Collection<String> allConnectedNames, boolean steamRunning) {
    if (!steamRunning || controllerName == null || allConnectedNames == null) {
      return false;
    }
    if (!isRawNonXboxPhysical(controllerName)) {
      return false;
    }
    for (String other : allConnectedNames) {
      if (isSteamVirtualController(other)) {
        return true;
      }
    }
    return false;
  }

  /** Classifies controller family from SDL/Jamepad device name as a fallback glyph heuristic. */
  public static InputDeviceType detectDeviceTypeFromName(String controllerName) {
    if (controllerName == null || controllerName.isBlank()) {
      return InputDeviceType.GENERIC_GAMEPAD;
    }
    String lower = controllerName.toLowerCase(Locale.ROOT);
    if (lower.contains("steam deck") || lower.contains("neptune")) {
      return InputDeviceType.STEAM_DECK;
    }
    if (lower.contains("dualsense")
        || lower.contains("dualshock")
        || lower.contains("playstation")
        || lower.contains("ps5")
        || lower.contains("ps4")
        || lower.contains("wireless controller")
        || lower.contains("sony")) {
      return InputDeviceType.PLAYSTATION;
    }
    if (lower.contains("nintendo")
        || lower.contains("switch")
        || lower.contains("pro controller")
        || lower.contains("joy-con")) {
      return InputDeviceType.SWITCH;
    }
    if (lower.contains("xbox") || lower.contains("x-box") || lower.contains("xinput")) {
      return InputDeviceType.XBOX;
    }
    return InputDeviceType.GENERIC_GAMEPAD;
  }

  public static InputDeviceType fromSteamHint(String hint) {
    if (hint == null || hint.isBlank()) {
      return InputDeviceType.GENERIC_GAMEPAD;
    }
    return switch (hint.trim().toUpperCase(Locale.ROOT)) {
      case "STEAM_DECK" -> InputDeviceType.STEAM_DECK;
      case "PLAYSTATION" -> InputDeviceType.PLAYSTATION;
      case "SWITCH" -> InputDeviceType.SWITCH;
      case "XBOX" -> InputDeviceType.XBOX;
      default -> InputDeviceType.GENERIC_GAMEPAD;
    };
  }
}
