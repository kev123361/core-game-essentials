package com.longdudegames.platform.gdx.ui.widget;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.longdudegames.platform.gdx.input.InputService;
import com.longdudegames.platform.gdx.ui.PlatformSkin;
import com.longdudegames.platform.gdx.ui.focus.Direction;
import com.longdudegames.platform.gdx.ui.focus.FocusScope;
import com.longdudegames.platform.gdx.ui.focus.Focusable;
import java.util.Objects;
import java.util.function.Consumer;

/** Focusable boolean toggle row operated via Enter/A, Left/Right, or click. */
public final class ToggleRow extends Table implements Focusable {
  private final PlatformSkin skin;
  private final Consumer<Boolean> onChange;
  private final Label stateLabel;
  private boolean value;
  private boolean focused;

  public ToggleRow(
      String labelText,
      boolean initialValue,
      PlatformSkin skin,
      FocusScope scope,
      InputService input,
      Consumer<Boolean> onChange) {
    this.skin = Objects.requireNonNull(skin, "skin");
    this.onChange = Objects.requireNonNull(onChange, "onChange");
    this.value = initialValue;

    Label nameLabel = new Label(labelText, skin.labelStyle("default"));
    this.stateLabel = new Label(stateText(), skin.labelStyle("accent"));

    pad(10f, 16f, 10f, 16f);
    add(nameLabel).expandX().left();
    add(stateLabel).right().minWidth(90f);
    refreshVisuals();

    addListener(
        new ClickListener() {
          @Override
          public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
            if (pointer == -1 && scope != null) {
              scope.onPointerHover(ToggleRow.this, input);
            }
          }

          @Override
          public void clicked(InputEvent event, float x, float y) {
            toggle();
          }
        });
  }

  public boolean value() {
    return value;
  }

  public void setValue(boolean next) {
    if (this.value != next) {
      this.value = next;
      stateLabel.setText(stateText());
    }
  }

  public void toggle() {
    value = !value;
    stateLabel.setText(stateText());
    onChange.accept(value);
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
    refreshVisuals();
  }

  @Override
  public void onActivate() {
    toggle();
  }

  @Override
  public boolean onAdjust(Direction direction) {
    if (direction == Direction.LEFT || direction == Direction.RIGHT) {
      toggle();
      return true;
    }
    return false;
  }

  private String stateText() {
    return value ? "[ ON ]" : "[ OFF ]";
  }

  private void refreshVisuals() {
    setBackground(skin.drawable(focused ? "control-focused" : "control"));
  }
}
