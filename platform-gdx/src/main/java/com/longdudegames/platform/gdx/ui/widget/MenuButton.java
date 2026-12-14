package com.longdudegames.platform.gdx.ui.widget;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.longdudegames.platform.gdx.input.InputService;
import com.longdudegames.platform.gdx.ui.PlatformSkin;
import com.longdudegames.platform.gdx.ui.focus.FocusScope;
import com.longdudegames.platform.gdx.ui.focus.Focusable;
import java.util.Objects;

/** Controller-, keyboard-, and mouse-friendly button with visible focus ring. */
public final class MenuButton extends Table implements Focusable {
  private final PlatformSkin skin;
  private final Label label;
  private final Runnable onActivate;
  private boolean enabled = true;
  private boolean focused;

  public MenuButton(
      String text, PlatformSkin skin, FocusScope scope, InputService input, Runnable onActivate) {
    this.skin = Objects.requireNonNull(skin, "skin");
    this.onActivate = Objects.requireNonNull(onActivate, "onActivate");
    this.label = new Label(text, skin.labelStyle("default"));
    pad(12f, 24f, 12f, 24f);
    add(label).center();
    refreshVisuals();

    addListener(
        new ClickListener() {
          @Override
          public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
            if (pointer == -1 && scope != null) {
              scope.onPointerHover(MenuButton.this, input);
            }
          }

          @Override
          public void clicked(InputEvent event, float x, float y) {
            if (enabled) {
              onActivate();
            }
          }
        });
  }

  public void setText(String text) {
    label.setText(text);
  }

  public String text() {
    return label.getText().toString();
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
    if (!enabled) {
      this.focused = false;
    }
    refreshVisuals();
  }

  @Override
  public Actor asActor() {
    return this;
  }

  @Override
  public boolean isFocusEnabled() {
    return enabled && isVisible();
  }

  @Override
  public void setFocused(boolean focused) {
    this.focused = focused && enabled;
    refreshVisuals();
  }

  public boolean isFocused() {
    return focused;
  }

  @Override
  public void onActivate() {
    if (enabled) {
      onActivate.run();
    }
  }

  private void refreshVisuals() {
    if (!enabled) {
      setBackground(skin.drawable("control-disabled"));
      label.setStyle(skin.labelStyle("disabled"));
    } else if (focused) {
      setBackground(skin.drawable("control-focused"));
      label.setStyle(skin.labelStyle("accent"));
    } else {
      setBackground(skin.drawable("control"));
      label.setStyle(skin.labelStyle("default"));
    }
  }
}
