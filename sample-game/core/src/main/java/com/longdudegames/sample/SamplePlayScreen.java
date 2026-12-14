package com.longdudegames.sample;

import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.longdudegames.platform.core.PlatformContext;
import com.longdudegames.platform.core.random.GameRandom;
import com.longdudegames.platform.core.save.ModRecord;
import com.longdudegames.platform.core.save.SaveDocument;
import com.longdudegames.platform.core.save.SaveMetadata;
import com.longdudegames.platform.core.save.SaveQueue;
import com.longdudegames.platform.core.save.SlotId;
import com.longdudegames.platform.core.save.SlotStore;
import com.longdudegames.platform.gdx.input.InputActions;
import com.longdudegames.platform.gdx.input.InputContext;
import com.longdudegames.platform.gdx.ui.StageScreen;
import com.longdudegames.platform.gdx.ui.screen.PauseScreen;
import com.longdudegames.platform.gdx.ui.widget.ButtonPromptBar;
import com.longdudegames.platform.gdx.ui.widget.MenuButton;
import java.util.List;

/** Interactive demo play screen exercising saves, autosave, RNG, and PauseScreen. */
public final class SamplePlayScreen extends StageScreen {
  private final SlotStore slotStore;
  private final SaveQueue saveQueue;
  private final GameRandom rng;
  private int counter;
  private int lastRoll;
  private float playtimeSeconds;

  private final Label counterLabel;
  private final Label rollLabel;
  private final Label statusLabel;
  private final ButtonPromptBar promptBar;

  public SamplePlayScreen(PlatformContext context, SampleRunState initial, long initialPlaytime) {
    super(context);
    this.slotStore = context.services().get(SlotStore.class);
    this.saveQueue = context.services().get(SaveQueue.class);
    this.counter = initial.counter();
    this.lastRoll = initial.lastRoll();
    this.rng = GameRandom.restore(initial.rng());
    this.playtimeSeconds = initialPlaytime;

    Table panel = new Table();
    panel.setBackground(skin.drawable("panel"));
    panel.pad(28f);

    Label title = new Label("Sample Play Session", skin.labelStyle("title"));
    this.counterLabel = new Label("", skin.labelStyle("default"));
    this.rollLabel = new Label("", skin.labelStyle("accent"));
    this.statusLabel = new Label("Ready", skin.labelStyle("muted"));

    MenuButton incBtn =
        new MenuButton(
            "Increment Counter (+1)",
            skin,
            focusScope,
            input,
            () -> {
              counter++;
              refreshLabels();
            });
    MenuButton rollBtn =
        new MenuButton(
            "Roll Deterministic D100",
            skin,
            focusScope,
            input,
            () -> {
              lastRoll = rng.nextInt(1, 101);
              refreshLabels();
            });
    MenuButton saveSlotBtn =
        new MenuButton(
            "Save to Slot 1", skin, focusScope, input, () -> enqueueSave(SlotId.manual(1)));
    MenuButton pauseBtn =
        new MenuButton("Pause Menu", skin, focusScope, input, this::openPauseMenu);

    focusScope.add(incBtn);
    focusScope.add(rollBtn);
    focusScope.add(saveSlotBtn);
    focusScope.add(pauseBtn);

    this.promptBar = new ButtonPromptBar(input, context.events(), skin);
    this.promptBar.setPrompts(
        List.of(
            new ButtonPromptBar.Prompt(
                InputActions.UI_ACCEPT, context.strings().get("dialog.confirm")),
            new ButtonPromptBar.Prompt(InputActions.GAME_PAUSE, "Pause")));

    panel.defaults().minWidth(320f).padBottom(10f);
    panel.add(title).padBottom(12f).row();
    panel.add(counterLabel).row();
    panel.add(rollLabel).padBottom(16f).row();
    panel.add(incBtn).row();
    panel.add(rollBtn).row();
    panel.add(saveSlotBtn).row();
    panel.add(pauseBtn).padBottom(12f).row();
    panel.add(statusLabel).padBottom(12f).row();
    panel.add(promptBar).fillX();

    root.add(panel).center();
    refreshLabels();
  }

  @Override
  public InputContext inputContext() {
    return InputContext.GAMEPLAY;
  }

  @Override
  public void update(float deltaSeconds) {
    playtimeSeconds += deltaSeconds;
    if (input.isJustPressed(InputActions.GAME_PAUSE)) {
      openPauseMenu();
      return;
    }
    super.update(deltaSeconds);
  }

  @Override
  public boolean onBackRequested() {
    openPauseMenu();
    return true;
  }

  private void openPauseMenu() {
    screens.pushModal(
        new PauseScreen(
            context,
            () -> {
              enqueueSave(SlotId.AUTOSAVE);
              screens.pop();
            }));
  }

  private void enqueueSave(SlotId slotId) {
    SampleRunState state = new SampleRunState(counter, lastRoll, rng.snapshot());
    SaveMetadata meta =
        SaveMetadata.create(
            context.gameModule().id(),
            context.gameModule().version(),
            context.clock().instant(),
            (long) playtimeSeconds,
            "Counter=" + counter + ", Roll=" + lastRoll,
            List.of(ModRecord.base(context.gameModule().version())));
    SaveDocument doc = SaveDocument.builder(meta).section(SampleRunState.SECTION, state).build();
    saveQueue.enqueueSlot(slotStore, slotId, doc);
    statusLabel.setText("Saved to " + slotId.value());
  }

  private void refreshLabels() {
    counterLabel.setText("Counter: " + counter);
    rollLabel.setText("Last D100 Roll: " + (lastRoll == 0 ? "-" : lastRoll));
  }

  @Override
  public void dispose() {
    promptBar.dispose();
    super.dispose();
  }
}
