package com.longdudegames.platform.gdx.ui.screen;

import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.longdudegames.platform.core.PlatformContext;
import com.longdudegames.platform.core.save.SaveMetadata;
import com.longdudegames.platform.core.save.SlotId;
import com.longdudegames.platform.core.save.SlotStore;
import com.longdudegames.platform.core.save.SlotSummary;
import com.longdudegames.platform.gdx.input.InputActions;
import com.longdudegames.platform.gdx.ui.StageScreen;
import com.longdudegames.platform.gdx.ui.widget.ButtonPromptBar;
import com.longdudegames.platform.gdx.ui.widget.ConfirmDialogScreen;
import com.longdudegames.platform.gdx.ui.widget.MenuButton;
import com.longdudegames.platform.gdx.ui.widget.ScrollList;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Load Game screen listing slots from lightweight headers, with delete confirmation & corrupt
 * markers.
 */
public final class LoadGameScreen extends StageScreen {
  private static final Logger LOG = LoggerFactory.getLogger(LoadGameScreen.class);

  private final SlotStore slotStore;
  private final Consumer<SlotId> onLoadSlot;
  private final ScrollList slotList;
  private final ButtonPromptBar promptBar;

  public LoadGameScreen(PlatformContext context, Consumer<SlotId> onLoadSlot) {
    super(context);
    this.slotStore = context.services().get(SlotStore.class);
    this.onLoadSlot = Objects.requireNonNull(onLoadSlot, "onLoadSlot");

    Table panel = new Table();
    panel.setBackground(skin.drawable("panel"));
    panel.pad(24f);

    Label title = new Label(context.strings().get("menu.load"), skin.labelStyle("title"));
    this.slotList = new ScrollList(skin);
    this.promptBar = new ButtonPromptBar(input, context.events(), skin);
    this.promptBar.setPrompts(
        List.of(
            new ButtonPromptBar.Prompt(
                InputActions.UI_ACCEPT, context.strings().get("dialog.confirm")),
            new ButtonPromptBar.Prompt(
                InputActions.UI_BACK, context.strings().get("dialog.back"))));

    panel.add(title).left().padBottom(16f).row();
    panel.add(slotList).expand().fill().minHeight(360f).padBottom(14f).row();
    panel.add(promptBar).fillX();

    root.pad(32f);
    root.add(panel).expand().fill().maxWidth(860f);

    rebuildList();
  }

  public void rebuildList() {
    focusScope.clear();
    slotList.content().clearChildren();

    List<SlotSummary> slots;
    try {
      slots = slotStore.listSlots();
    } catch (IOException e) {
      LOG.error("Failed to list save slots", e);
      slots = List.of();
    }

    if (slots.isEmpty()) {
      slotList
          .content()
          .add(new Label("No saved games found.", skin.labelStyle("muted")))
          .pad(16f)
          .row();
    } else {
      for (SlotSummary summary : slots) {
        Table row = new Table();
        row.setBackground(skin.drawable("control"));
        row.pad(10f, 14f, 10f, 14f);

        if (summary.isValid()) {
          SaveMetadata meta = summary.metadata();
          String info =
              summary.slotId().value()
                  + "  |  "
                  + meta.summary()
                  + "  |  "
                  + formatPlaytime(meta.playtimeSeconds());
          MenuButton loadBtn =
              new MenuButton(
                  info, skin, focusScope, input, () -> onLoadSlot.accept(summary.slotId()));
          MenuButton deleteBtn =
              new MenuButton(
                  "Delete", skin, focusScope, input, () -> confirmDelete(summary.slotId()));
          focusScope.add(loadBtn);
          focusScope.add(deleteBtn);
          row.add(loadBtn).expandX().fillX().padRight(10f);
          row.add(deleteBtn).minWidth(110f);
        } else {
          Label corruptLabel =
              new Label(
                  "[CORRUPT] " + summary.slotId().value() + " — file unreadable",
                  skin.labelStyle("danger"));
          MenuButton deleteBtn =
              new MenuButton(
                  "Delete", skin, focusScope, input, () -> confirmDelete(summary.slotId()));
          focusScope.add(deleteBtn);
          row.add(corruptLabel).expandX().left().padRight(10f);
          row.add(deleteBtn).minWidth(110f);
        }
        slotList.content().add(row).fillX().row();
      }
    }

    MenuButton backBtn =
        new MenuButton(context.strings().get("dialog.back"), skin, focusScope, input, screens::pop);
    focusScope.add(backBtn);
    slotList.content().add(backBtn).padTop(12f).minWidth(160f).left().row();
    focusScope.focusFirstEnabled();
  }

  private void confirmDelete(SlotId slotId) {
    screens.pushModal(
        new ConfirmDialogScreen(
            context,
            "Delete Save?",
            "Permanently delete '" + slotId.value() + "'?",
            "Delete",
            context.strings().get("dialog.cancel"),
            () -> {
              try {
                slotStore.delete(slotId);
              } catch (IOException e) {
                LOG.error("Failed to delete slot {}", slotId, e);
              }
              rebuildList();
            },
            () -> {}));
  }

  public static String formatPlaytime(long seconds) {
    long h = seconds / 3600;
    long m = (seconds % 3600) / 60;
    long s = seconds % 60;
    return h > 0 ? String.format("%dh %02dm", h, m) : String.format("%dm %02ds", m, s);
  }

  @Override
  public void dispose() {
    promptBar.dispose();
    super.dispose();
  }
}
