package com.longdudegames.platform.gdx.ui.screen;

import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.longdudegames.platform.core.PlatformContext;
import com.longdudegames.platform.gdx.input.InputContext;
import com.longdudegames.platform.gdx.ui.StageScreen;
import com.longdudegames.platform.gdx.ui.widget.MenuButton;

/** Transparent modal shown when an active controller disconnects during gameplay. */
public final class ControllerDisconnectedScreen extends StageScreen {

  public ControllerDisconnectedScreen(PlatformContext context, String controllerName) {
    super(context);
    root.setBackground(skin.drawable("overlay"));

    Table panel = new Table();
    panel.setBackground(skin.drawable("panel"));
    panel.pad(28f);

    Label title = new Label("Controller Disconnected", skin.labelStyle("accent"));
    String deviceText =
        controllerName == null || controllerName.isBlank() ? "Controller" : controllerName;
    Label body =
        new Label(
            deviceText
                + " was disconnected. Reconnect your controller or press Resume to continue with"
                + " keyboard & mouse.",
            skin.labelStyle("default"));
    body.setWrap(true);

    MenuButton resume =
        new MenuButton(
            context.strings().get("menu.resume"), skin, focusScope, input, screens::popModal);
    focusScope.add(resume);

    panel.add(title).padBottom(14f).row();
    panel.add(body).width(520f).padBottom(24f).row();
    panel.add(resume).minWidth(180f);

    root.add(panel).center();
  }

  @Override
  public InputContext inputContext() {
    return InputContext.DIALOG;
  }

  @Override
  public boolean isTransparent() {
    return true;
  }

  @Override
  public boolean onBackRequested() {
    screens.popModal();
    return true;
  }
}
