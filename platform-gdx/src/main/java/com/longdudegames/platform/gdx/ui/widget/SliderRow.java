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
import java.util.function.Function;

/** Focusable numeric slider row adjusted with Left/Right (pad/keyboard) or clicks. */
public final class SliderRow extends Table implements Focusable {
  private final PlatformSkin skin;
  private final float min;
  private final float max;
  private final float step;
  private final Function<Float, String> formatter;
  private final Consumer<Float> onChange;
  private final Label valueLabel;
  private float value;
  private boolean focused;

  public SliderRow(
      String labelText,
      float min,
      float max,
      float step,
      float initialValue,
      Function<Float, String> formatter,
      PlatformSkin skin,
      FocusScope scope,
      InputService input,
      Consumer<Float> onChange) {
    this.skin = Objects.requireNonNull(skin, "skin");
    this.min = min;
    this.max = max;
    this.step = Math.max(0.001f, step);
    this.formatter = Objects.requireNonNull(formatter, "formatter");
    this.onChange = Objects.requireNonNull(onChange, "onChange");
    this.value = clamp(initialValue);

    Label nameLabel = new Label(labelText, skin.labelStyle("default"));
    this.valueLabel = new Label(formatValue(), skin.labelStyle("accent"));

    pad(10f, 16f, 10f, 16f);
    add(nameLabel).expandX().left();
    add(valueLabel).right().minWidth(120f);
    refreshVisuals();

    addListener(
        new ClickListener() {
          @Override
          public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
            if (pointer == -1 && scope != null) {
              scope.onPointerHover(SliderRow.this, input);
            }
          }

          @Override
          public void clicked(InputEvent event, float x, float y) {
            if (x >= getWidth() * 0.65f) {
              adjust(1);
            } else if (x >= getWidth() * 0.45f) {
              adjust(-1);
            }
          }
        });
  }

  public float value() {
    return value;
  }

  public void setValue(float next) {
    float clamped = clamp(next);
    if (Math.abs(clamped - value) > 1e-5f) {
      value = clamped;
      valueLabel.setText(formatValue());
    }
  }

  public void adjust(int steps) {
    float next = clamp(value + steps * step);
    if (Math.abs(next - value) > 1e-5f) {
      value = next;
      valueLabel.setText(formatValue());
      onChange.accept(value);
    }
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
    adjust(1);
  }

  @Override
  public boolean onAdjust(Direction direction) {
    if (direction == Direction.LEFT) {
      adjust(-1);
      return true;
    }
    if (direction == Direction.RIGHT) {
      adjust(1);
      return true;
    }
    return false;
  }

  private float clamp(float v) {
    return Math.max(min, Math.min(max, v));
  }

  private String formatValue() {
    return "< " + formatter.apply(value) + " >";
  }

  private void refreshVisuals() {
    setBackground(skin.drawable(focused ? "control-focused" : "control"));
  }
}
