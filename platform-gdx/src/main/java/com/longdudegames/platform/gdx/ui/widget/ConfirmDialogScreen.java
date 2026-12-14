package com.longdudegames.platform.gdx.ui.widget;

import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.longdudegames.platform.core.PlatformContext;
import com.longdudegames.platform.gdx.input.InputActions;
import com.longdudegames.platform.gdx.input.InputContext;
import com.longdudegames.platform.gdx.ui.StageScreen;
import java.util.List;
import java.util.Objects;

/** Focus-trapped modal confirmation dialog operable with gamepad, keyboard, or mouse. */
public final class ConfirmDialogScreen extends StageScreen {
  private final Label messageLabel;
  private final Runnable onCancel;
  private final Runnable onTick;
  private final ButtonPromptBar promptBar;

  public ConfirmDialogScreen(
      PlatformContext context,
      String title,
      String message,
      String confirmText,
      String cancelText,
      Runnable onConfirm,
      Runnable onCancel) {
    this(context, title, message, confirmText, cancelText, onConfirm, onCancel, null);
  }

  public ConfirmDialogScreen(
      PlatformContext context,
      String title,
      String message,
      String confirmText,
      String cancelText,
      Runnable onConfirm,
      Runnable onCancel,
      Runnable onTick) {
    super(context);
    Objects.requireNonNull(onConfirm, "onConfirm");
    this.onCancel = onCancel != null ? onCancel : () -> screens.popModal();
    this.onTick = onTick;

    root.setBackground(skin.drawable("overlay"));

    Table dialog = new Table();
    dialog.setBackground(skin.drawable("panel"));
    dialog.pad(28f);

    Label titleLabel = new Label(title, skin.labelStyle("title"));
    this.messageLabel = new Label(message, skin.labelStyle("default"));
    this.messageLabel.setWrap(true);

    MenuButton confirmButton =
        new MenuButton(
            confirmText,
            skin,
            focusScope,
            input,
            () -> {
              screens.popModal();
              onConfirm.run();
            });
    MenuButton cancelButton =
        new MenuButton(
            cancelText,
            skin,
            focusScope,
            input,
            () -> {
              screens.popModal();
              this.onCancel.run();
            });
    focusScope.add(confirmButton);
    focusScope.add(cancelButton);

    Table buttons = new Table();
    buttons.add(confirmButton).minWidth(160f).padRight(16f);
    buttons.add(cancelButton).minWidth(160f);

    this.promptBar = new ButtonPromptBar(input, context.events(), skin);
    this.promptBar.setPrompts(
        List.of(
            new ButtonPromptBar.Prompt(
                InputActions.UI_ACCEPT, context.strings().get("dialog.confirm")),
            new ButtonPromptBar.Prompt(
                InputActions.UI_BACK, context.strings().get("dialog.cancel"))));

    dialog.add(titleLabel).padBottom(16f).row();
    dialog.add(messageLabel).width(540f).padBottom(24f).row();
    dialog.add(buttons).padBottom(16f).row();
    dialog.add(promptBar).fillX();

    root.add(dialog).center();
  }

  public void setMessage(String message) {
    messageLabel.setText(message);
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
  public void update(float deltaSeconds) {
    if (onTick != null) {
      onTick.run();
    }
    super.update(deltaSeconds);
  }

  @Override
  public boolean onBackRequested() {
    screens.popModal();
    onCancel.run();
    return true;
  }

  @Override
  public void dispose() {
    promptBar.dispose();
    super.dispose();
  }
}
