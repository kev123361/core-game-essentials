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
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/** Focusable selector cycling through a list of choices (enums, resolutions, monitors). */
public class ChoiceRow<T> extends Table implements Focusable {
  private final PlatformSkin skin;
  private final List<T> choices;
  private final Function<T, String> labeler;
  private final Consumer<T> onChange;
  private final Label valueLabel;
  private int index;
  private boolean focused;

  public ChoiceRow(
      String labelText,
      List<T> choices,
      T initialValue,
      Function<T, String> labeler,
      PlatformSkin skin,
      FocusScope scope,
      InputService input,
      Consumer<T> onChange) {
    this.skin = Objects.requireNonNull(skin, "skin");
    this.choices = List.copyOf(Objects.requireNonNull(choices, "choices"));
    if (this.choices.isEmpty()) {
      throw new IllegalArgumentException("choices must not be empty");
    }
    this.labeler = Objects.requireNonNull(labeler, "labeler");
    this.onChange = Objects.requireNonNull(onChange, "onChange");
    int found = this.choices.indexOf(initialValue);
    this.index = Math.max(0, found);

    Label nameLabel = new Label(labelText, skin.labelStyle("default"));
    this.valueLabel = new Label(displayText(), skin.labelStyle("accent"));

    pad(10f, 16f, 10f, 16f);
    add(nameLabel).expandX().left();
    add(valueLabel).right().minWidth(160f);
    refreshVisuals();

    addListener(
        new ClickListener() {
          @Override
          public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
            if (pointer == -1 && scope != null) {
              scope.onPointerHover(ChoiceRow.this, input);
            }
          }

          @Override
          public void clicked(InputEvent event, float x, float y) {
            cycle(1);
          }
        });
  }

  public T selected() {
    return choices.get(index);
  }

  public void setSelected(T value) {
    int found = choices.indexOf(value);
    if (found >= 0 && found != index) {
      index = found;
      valueLabel.setText(displayText());
    }
  }

  public void cycle(int delta) {
    if (choices.size() <= 1) {
      return;
    }
    index = Math.floorMod(index + delta, choices.size());
    valueLabel.setText(displayText());
    onChange.accept(selected());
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
    cycle(1);
  }

  @Override
  public boolean onAdjust(Direction direction) {
    if (direction == Direction.LEFT) {
      cycle(-1);
      return true;
    }
    if (direction == Direction.RIGHT) {
      cycle(1);
      return true;
    }
    return false;
  }

  private String displayText() {
    return "< " + labeler.apply(selected()) + " >";
  }

  private void refreshVisuals() {
    setBackground(skin.drawable(focused ? "control-focused" : "control"));
  }
}
