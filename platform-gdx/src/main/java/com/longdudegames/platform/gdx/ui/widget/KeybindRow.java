package com.longdudegames.platform.gdx.ui.widget;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.longdudegames.platform.core.settings.GlyphStyle;
import com.longdudegames.platform.core.settings.InputBinding;
import com.longdudegames.platform.gdx.input.GlyphProvider;
import com.longdudegames.platform.gdx.input.InputDeviceType;
import com.longdudegames.platform.gdx.input.InputService;
import com.longdudegames.platform.gdx.ui.PlatformSkin;
import com.longdudegames.platform.gdx.ui.focus.FocusScope;
import com.longdudegames.platform.gdx.ui.focus.Focusable;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Focusable key/gamepad binding row supporting capture mode ("Press key or button..."), cancel, and
 * conflict warning display.
 */
public final class KeybindRow extends Table implements Focusable {
  private final String actionId;
  private final PlatformSkin skin;
  private final InputService input;
  private final Consumer<InputBinding> onChange;
  private final Label bindingLabel;
  private final Label warningLabel;

  private InputBinding binding;
  private boolean focused;
  private boolean capturing;

  public KeybindRow(
      String actionId,
      String labelText,
      InputBinding initialBinding,
      PlatformSkin skin,
      FocusScope scope,
      InputService input,
      Consumer<InputBinding> onChange) {
    this.actionId = Objects.requireNonNull(actionId, "actionId");
    this.skin = Objects.requireNonNull(skin, "skin");
    this.input = Objects.requireNonNull(input, "input");
    this.onChange = Objects.requireNonNull(onChange, "onChange");
    this.binding = Objects.requireNonNull(initialBinding, "initialBinding");

    Label nameLabel = new Label(labelText, skin.labelStyle("default"));
    this.bindingLabel = new Label(formatBinding(), skin.labelStyle("accent"));
    this.warningLabel = new Label("", skin.labelStyle("danger"));

    pad(10f, 16f, 10f, 16f);
    add(nameLabel).expandX().left();
    add(warningLabel).padRight(12f);
    add(bindingLabel).right().minWidth(180f);
    refreshVisuals();

    addListener(
        new ClickListener() {
          @Override
          public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
            if (pointer == -1 && scope != null) {
              scope.onPointerHover(KeybindRow.this, input);
            }
          }

          @Override
          public void clicked(InputEvent event, float x, float y) {
            onActivate();
          }
        });
  }

  public boolean isCapturing() {
    return capturing;
  }

  public void beginCapture() {
    capturing = true;
    warningLabel.setText("");
    bindingLabel.setText("Press key or button...");
    refreshVisuals();
  }

  public void cancelCapture() {
    capturing = false;
    bindingLabel.setText(formatBinding());
    refreshVisuals();
  }

  /** Completes capture with a new keyboard key or gamepad button token, checking conflicts. */
  public void applyCapturedToken(String token, boolean gamepad) {
    capturing = false;
    Optional<String> conflict = input.findConflictingAction(actionId, token, gamepad);
    if (conflict.isPresent()) {
      warningLabel.setText("Conflicts with " + conflict.get());
    } else {
      warningLabel.setText("");
    }
    binding =
        gamepad
            ? new InputBinding(binding.keyboard(), token)
            : new InputBinding(token, binding.gamepad());
    bindingLabel.setText(formatBinding());
    onChange.accept(binding);
    refreshVisuals();
  }

  public void setBinding(InputBinding next) {
    this.binding = Objects.requireNonNull(next, "next");
    this.capturing = false;
    this.warningLabel.setText("");
    this.bindingLabel.setText(formatBinding());
  }

  public String conflictWarning() {
    return warningLabel.getText().toString();
  }

  @Override
  public Actor asActor() {
    return this;
  }

  @Override
  public boolean isFocusEnabled() {
    return isVisible();
  }

  @Override
  public void setFocused(boolean focused) {
    this.focused = focused;
    if (!focused && capturing) {
      cancelCapture();
    }
    refreshVisuals();
  }

  @Override
  public void onActivate() {
    if (capturing) {
      cancelCapture();
    } else {
      beginCapture();
    }
  }

  private String formatBinding() {
    String kb = GlyphProvider.formatKeyboardToken(binding.keyboard());
    InputDeviceType pad =
        input.lastUsedDevice().isGamepad() ? input.lastUsedDevice() : InputDeviceType.XBOX;
    String gp = input.glyphs().glyphFor(binding, pad, GlyphStyle.AUTO);
    return kb + " / " + gp;
  }

  private void refreshVisuals() {
    setBackground(skin.drawable(focused || capturing ? "control-focused" : "control"));
  }
}
