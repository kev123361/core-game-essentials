package com.longdudegames.platform.gdx.ui.screen;

import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.longdudegames.platform.core.PlatformContext;
import com.longdudegames.platform.gdx.input.InputContext;
import com.longdudegames.platform.gdx.ui.StageScreen;
import com.longdudegames.platform.gdx.ui.widget.MenuButton;
import java.util.Objects;

/** Recoverable error screen displayed when settings or profile files were corrupt on boot. */
public final class RecoveryErrorScreen extends StageScreen {
  private final Runnable onContinue;

  public RecoveryErrorScreen(
      PlatformContext context, String title, String details, Runnable onContinue) {
    super(context);
    this.onContinue = Objects.requireNonNull(onContinue, "onContinue");

    root.setBackground(skin.drawable("overlay"));
    Table panel = new Table();
    panel.setBackground(skin.drawable("panel"));
    panel.pad(28f);

    Label header = new Label(title, skin.labelStyle("danger"));
    Label body = new Label(details, skin.labelStyle("default"));
    body.setWrap(true);

    MenuButton ok =
        new MenuButton(
            context.strings().get("dialog.ok"),
            skin,
            focusScope,
            input,
            () -> {
              screens.popModal();
              this.onContinue.run();
            });
    focusScope.add(ok);

    panel.add(header).padBottom(14f).row();
    panel.add(body).width(540f).padBottom(24f).row();
    panel.add(ok).minWidth(180f);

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
    onContinue.run();
    return true;
  }
}
