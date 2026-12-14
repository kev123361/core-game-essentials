package com.longdudegames.platform.gdx.ui.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.longdudegames.platform.core.PlatformContext;
import com.longdudegames.platform.gdx.input.InputActions;
import com.longdudegames.platform.gdx.ui.StageScreen;
import com.longdudegames.platform.gdx.ui.widget.ButtonPromptBar;
import com.longdudegames.platform.gdx.ui.widget.ConfirmDialogScreen;
import com.longdudegames.platform.gdx.ui.widget.MenuButton;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Config-driven title screen with dynamic enabled states, focus navigation, and quit confirmation.
 */
public final class TitleScreen extends StageScreen {
  private final TitleConfig config;
  private final List<MenuButton> buttons = new ArrayList<>();
  private final ButtonPromptBar promptBar;

  public TitleScreen(PlatformContext context, TitleConfig config) {
    super(context);
    this.config = Objects.requireNonNull(config, "config");

    Label titleLabel = new Label(config.title(), skin.labelStyle("title"));
    Label subtitleLabel = new Label(config.subtitle(), skin.labelStyle("muted"));

    Table menuTable = new Table();
    menuTable.defaults().minWidth(280f).padBottom(10f);

    for (TitleConfig.Entry entry : config.entries()) {
      String label = context.strings().get(entry.labelKey());
      MenuButton btn =
          new MenuButton(label, skin, focusScope, input, () -> entry.action().accept(context));
      buttons.add(btn);
      focusScope.add(btn);
      menuTable.add(btn).row();
    }

    Table footer = new Table();
    Label versionLabel = new Label(config.versionText(), skin.labelStyle("muted"));
    this.promptBar = new ButtonPromptBar(input, context.events(), skin);
    this.promptBar.setPrompts(
        List.of(
            new ButtonPromptBar.Prompt(
                InputActions.UI_ACCEPT, context.strings().get("dialog.confirm")),
            new ButtonPromptBar.Prompt(InputActions.UI_BACK, context.strings().get("menu.quit"))));
    footer.add(versionLabel).left().padLeft(20f);
    footer.add(promptBar).expandX().right();

    root.pad(32f);
    root.add(titleLabel).padTop(48f).padBottom(8f).row();
    if (!config.subtitle().isBlank()) {
      root.add(subtitleLabel).padBottom(36f).row();
    } else {
      root.add().height(28f).row();
    }
    root.add(menuTable).expand().center().row();
    root.add(footer).fillX().bottom();

    refreshEntryStates();
  }

  public void refreshEntryStates() {
    List<TitleConfig.Entry> entries = config.entries();
    for (int i = 0; i < entries.size(); i++) {
      boolean enabled = entries.get(i).enabledWhen().test(context);
      buttons.get(i).setEnabled(enabled);
    }
    focusScope.focusFirstEnabled();
  }

  @Override
  public void onEnter() {
    refreshEntryStates();
    super.onEnter();
  }

  @Override
  public void onResume() {
    refreshEntryStates();
    super.onResume();
  }

  @Override
  public boolean onBackRequested() {
    if (!config.confirmQuitOnBack()) {
      return false;
    }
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
            () -> {}));
    return true;
  }

  @Override
  public void dispose() {
    promptBar.dispose();
    super.dispose();
  }
}
