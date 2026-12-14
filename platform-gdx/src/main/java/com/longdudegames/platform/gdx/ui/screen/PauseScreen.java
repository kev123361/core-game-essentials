package com.longdudegames.platform.gdx.ui.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.longdudegames.platform.core.PlatformContext;
import com.longdudegames.platform.gdx.input.InputActions;
import com.longdudegames.platform.gdx.input.InputContext;
import com.longdudegames.platform.gdx.ui.StageScreen;
import com.longdudegames.platform.gdx.ui.widget.ButtonPromptBar;
import com.longdudegames.platform.gdx.ui.widget.ConfirmDialogScreen;
import com.longdudegames.platform.gdx.ui.widget.MenuButton;
import java.util.List;
import java.util.Objects;

/** Transparent modal pause menu reusing platform SettingsScreen and ConfirmDialogScreen. */
public final class PauseScreen extends StageScreen {
  private final Runnable onSaveAndQuitToTitle;
  private final ButtonPromptBar promptBar;

  public PauseScreen(PlatformContext context, Runnable onSaveAndQuitToTitle) {
    super(context);
    this.onSaveAndQuitToTitle =
        Objects.requireNonNull(onSaveAndQuitToTitle, "onSaveAndQuitToTitle");

    root.setBackground(skin.drawable("overlay"));

    Table panel = new Table();
    panel.setBackground(skin.drawable("panel"));
    panel.pad(28f);
    panel.defaults().minWidth(280f).padBottom(10f);

    Label title = new Label("Paused", skin.labelStyle("title"));
    MenuButton resume =
        new MenuButton(
            context.strings().get("menu.resume"), skin, focusScope, input, screens::popModal);
    MenuButton settingsBtn =
        new MenuButton(
            context.strings().get("menu.settings"),
            skin,
            focusScope,
            input,
            () -> screens.pushModal(new SettingsScreen(context, true)));
    MenuButton saveQuitTitle =
        new MenuButton(
            context.strings().get("menu.save_and_quit"),
            skin,
            focusScope,
            input,
            () -> {
              screens.popModal();
              this.onSaveAndQuitToTitle.run();
            });
    MenuButton quitDesktop =
        new MenuButton(
            context.strings().get("menu.quit_desktop"),
            skin,
            focusScope,
            input,
            () ->
                screens.pushModal(
                    new ConfirmDialogScreen(
                        context,
                        context.strings().get("dialog.quit.title"),
                        context.strings().get("dialog.quit.message"),
                        context.strings().get("menu.quit"),
                        context.strings().get("dialog.cancel"),
                        () -> {
                          if (Gdx.app != null) {
                            Gdx.app.exit();
                          }
                        },
                        () -> {})));

    focusScope.add(resume);
    focusScope.add(settingsBtn);
    focusScope.add(saveQuitTitle);
    focusScope.add(quitDesktop);

    this.promptBar = new ButtonPromptBar(input, context.events(), skin);
    this.promptBar.setPrompts(
        List.of(
            new ButtonPromptBar.Prompt(
                InputActions.UI_ACCEPT, context.strings().get("dialog.confirm")),
            new ButtonPromptBar.Prompt(
                InputActions.UI_BACK, context.strings().get("menu.resume"))));

    panel.add(title).padBottom(18f).row();
    panel.add(resume).row();
    panel.add(settingsBtn).row();
    panel.add(saveQuitTitle).row();
    panel.add(quitDesktop).padBottom(16f).row();
    panel.add(promptBar).fillX();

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

  @Override
  public void dispose() {
    promptBar.dispose();
    super.dispose();
  }
}
