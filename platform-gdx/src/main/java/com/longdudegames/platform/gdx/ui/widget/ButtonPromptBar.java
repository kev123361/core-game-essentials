package com.longdudegames.platform.gdx.ui.widget;

import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.longdudegames.platform.core.event.EventBus;
import com.longdudegames.platform.core.event.Subscription;
import com.longdudegames.platform.gdx.input.InputDeviceChangedEvent;
import com.longdudegames.platform.gdx.input.InputService;
import com.longdudegames.platform.gdx.ui.PlatformSkin;
import java.util.List;
import java.util.Objects;

/**
 * Bottom-bar prompt widget displaying action glyphs that switch automatically with input device.
 */
public final class ButtonPromptBar extends Table {

  public record Prompt(String actionId, String label) {}

  private final InputService input;
  private final PlatformSkin skin;
  private final Label promptLabel;
  private List<Prompt> prompts = List.of();
  private Subscription subscription;

  public ButtonPromptBar(InputService input, EventBus eventBus, PlatformSkin skin) {
    this.input = Objects.requireNonNull(input, "input");
    this.skin = Objects.requireNonNull(skin, "skin");
    this.promptLabel = new Label("", skin.labelStyle("muted"));
    pad(8f, 16f, 8f, 16f);
    add(promptLabel).right().expandX();

    if (eventBus != null) {
      subscription = eventBus.subscribe(InputDeviceChangedEvent.class, ignored -> refresh());
    }
  }

  public void setPrompts(List<Prompt> prompts) {
    this.prompts = List.copyOf(Objects.requireNonNull(prompts, "prompts"));
    refresh();
  }

  public void refresh() {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < prompts.size(); i++) {
      Prompt p = prompts.get(i);
      if (i > 0) {
        sb.append("    ");
      }
      sb.append(input.promptFor(p.actionId())).append(' ').append(p.label());
    }
    promptLabel.setText(sb.toString());
  }

  public String text() {
    return promptLabel.getText().toString();
  }

  public void dispose() {
    if (subscription != null) {
      subscription.unsubscribe();
      subscription = null;
    }
  }
}
