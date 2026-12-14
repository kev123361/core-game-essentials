package com.longdudegames.platform.steam;

import com.codedisaster.steamworks.SteamController;
import java.util.Optional;

/**
 * Maps {@code steamworks4j}'s legacy {@link SteamController.InputType} plus Deck detection into
 * platform glyph-family hints.
 *
 * <p>Because {@code steamworks4j}'s {@code InputType} enum stops at {@code PS5Controller}, a Steam
 * Deck reports {@code Unknown}; Deck detection therefore takes precedence via {@code
 * SteamUtils.isSteamRunningOnSteamDeck()}.
 */
public final class SteamInputTypeMapper {

  private SteamInputTypeMapper() {}

  public static Optional<String> toDeviceHint(
      SteamController.InputType inputType, boolean runningOnSteamDeck) {
    if (inputType != null) {
      switch (inputType) {
        case PS3Controller, PS4Controller, PS5Controller -> {
          return Optional.of("PLAYSTATION");
        }
        case SwitchProController, SwitchJoyConPair, SwitchJoyConSingle -> {
          return Optional.of("SWITCH");
        }
        case XBox360Controller, XBoxOneController -> {
          return Optional.of("XBOX");
        }
        case SteamController -> {
          return Optional.of("STEAM_DECK");
        }
        default -> {}
      }
    }
    if (runningOnSteamDeck) {
      return Optional.of("STEAM_DECK");
    }
    return Optional.empty();
  }
}
