package com.longdudegames.platform.gdx.input;

import com.longdudegames.platform.core.settings.InputBinding;
import java.util.List;
import java.util.Objects;

/** Standard platform input action IDs and default bindings. */
public final class InputActions {
  public static final String UI_UP = "ui.up";
  public static final String UI_DOWN = "ui.down";
  public static final String UI_LEFT = "ui.left";
  public static final String UI_RIGHT = "ui.right";
  public static final String UI_ACCEPT = "ui.accept";
  public static final String UI_BACK = "ui.back";
  public static final String UI_TAB_LEFT = "ui.tab_left";
  public static final String UI_TAB_RIGHT = "ui.tab_right";
  public static final String GAME_PAUSE = "game.pause";

  public record ActionDefinition(
      String id, InputContext context, String labelKey, InputBinding defaultBinding) {
    public ActionDefinition {
      if (id == null || id.isBlank()) {
        throw new IllegalArgumentException("Action id must not be blank");
      }
      Objects.requireNonNull(context, "context");
      labelKey = labelKey == null || labelKey.isBlank() ? "input.action." + id : labelKey;
      defaultBinding = defaultBinding == null ? InputBinding.UNBOUND : defaultBinding;
    }
  }

  public static final List<ActionDefinition> PLATFORM_DEFAULTS =
      List.of(
          new ActionDefinition(
              UI_UP, InputContext.UI, "input.action.ui.up", new InputBinding("UP", "DPAD_UP")),
          new ActionDefinition(
              UI_DOWN,
              InputContext.UI,
              "input.action.ui.down",
              new InputBinding("DOWN", "DPAD_DOWN")),
          new ActionDefinition(
              UI_LEFT,
              InputContext.UI,
              "input.action.ui.left",
              new InputBinding("LEFT", "DPAD_LEFT")),
          new ActionDefinition(
              UI_RIGHT,
              InputContext.UI,
              "input.action.ui.right",
              new InputBinding("RIGHT", "DPAD_RIGHT")),
          new ActionDefinition(
              UI_ACCEPT, InputContext.UI, "input.action.ui.accept", new InputBinding("ENTER", "A")),
          new ActionDefinition(
              UI_BACK, InputContext.UI, "input.action.ui.back", new InputBinding("ESCAPE", "B")),
          new ActionDefinition(
              UI_TAB_LEFT,
              InputContext.UI,
              "input.action.ui.tab_left",
              new InputBinding("Q", "LB")),
          new ActionDefinition(
              UI_TAB_RIGHT,
              InputContext.UI,
              "input.action.ui.tab_right",
              new InputBinding("E", "RB")),
          new ActionDefinition(
              GAME_PAUSE,
              InputContext.GAMEPLAY,
              "input.action.game.pause",
              new InputBinding("ESCAPE", "START")));

  private InputActions() {}
}
