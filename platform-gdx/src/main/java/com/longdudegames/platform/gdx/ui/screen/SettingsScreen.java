package com.longdudegames.platform.gdx.ui.screen;

import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.longdudegames.platform.core.PlatformContext;
import com.longdudegames.platform.core.platform.PlatformServices;
import com.longdudegames.platform.core.settings.DisplayChangeConfirmation;
import com.longdudegames.platform.core.settings.InputBinding;
import com.longdudegames.platform.core.settings.PlatformSettings;
import com.longdudegames.platform.core.settings.Resolution;
import com.longdudegames.platform.core.settings.SettingDefinition;
import com.longdudegames.platform.core.settings.SettingVisibilityContext;
import com.longdudegames.platform.core.settings.SettingsSnapshot;
import com.longdudegames.platform.core.settings.SettingsStore;
import com.longdudegames.platform.gdx.display.DisplayService;
import com.longdudegames.platform.gdx.input.InputActions;
import com.longdudegames.platform.gdx.ui.StageScreen;
import com.longdudegames.platform.gdx.ui.widget.ButtonPromptBar;
import com.longdudegames.platform.gdx.ui.widget.ChoiceRow;
import com.longdudegames.platform.gdx.ui.widget.ConfirmDialogScreen;
import com.longdudegames.platform.gdx.ui.widget.KeybindRow;
import com.longdudegames.platform.gdx.ui.widget.MenuButton;
import com.longdudegames.platform.gdx.ui.widget.ResolutionPicker;
import com.longdudegames.platform.gdx.ui.widget.ScrollList;
import com.longdudegames.platform.gdx.ui.widget.SliderRow;
import com.longdudegames.platform.gdx.ui.widget.ToggleRow;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Tabbed settings screen auto-generated from {@link SettingsStore} definitions. Supports pending
 * edits, category reset, Steam Deck visibility rules, unsaved-change prompt, and 15-second display
 * revert confirmation.
 */
public final class SettingsScreen extends StageScreen {
  private final SettingsStore settings;
  private final DisplayService display;
  private final SettingVisibilityContext visibility;
  private final boolean modal;

  private final List<String> categories;
  private int selectedCategoryIndex;
  private SettingsStore.SettingsSession session;

  private final Table tabBar = new Table();
  private final ScrollList rowsScroll;
  private final Table actionBar = new Table();
  private final ButtonPromptBar promptBar;

  public SettingsScreen(PlatformContext context, boolean modal) {
    super(context);
    this.settings = context.services().get(SettingsStore.class);
    this.display = context.services().get(DisplayService.class);
    PlatformServices platform = context.services().get(PlatformServices.class);
    this.visibility =
        new SettingVisibilityContext(platform.isSteamDeck(), platform.isSteamRunning());
    this.modal = modal;
    this.categories = settings.categories(visibility);
    this.session = settings.beginEdit();

    if (modal) {
      root.setBackground(skin.drawable("overlay"));
    }

    Table panel = new Table();
    panel.setBackground(skin.drawable("panel"));
    panel.pad(24f);

    Label header = new Label(context.strings().get("settings.title"), skin.labelStyle("title"));
    this.rowsScroll = new ScrollList(skin);
    this.promptBar = new ButtonPromptBar(input, context.events(), skin);
    this.promptBar.setPrompts(
        List.of(
            new ButtonPromptBar.Prompt(InputActions.UI_TAB_LEFT, "Prev Tab"),
            new ButtonPromptBar.Prompt(InputActions.UI_TAB_RIGHT, "Next Tab"),
            new ButtonPromptBar.Prompt(
                InputActions.UI_ACCEPT, context.strings().get("dialog.confirm")),
            new ButtonPromptBar.Prompt(
                InputActions.UI_BACK, context.strings().get("dialog.back"))));

    panel.add(header).left().padBottom(12f).row();
    panel.add(tabBar).fillX().padBottom(14f).row();
    panel.add(rowsScroll).expand().fill().minHeight(340f).padBottom(14f).row();
    panel.add(actionBar).fillX().padBottom(10f).row();
    panel.add(promptBar).fillX();

    root.pad(32f);
    root.add(panel).expand().fill().maxWidth(920f);

    rebuildCategoryView();
  }

  @Override
  public boolean isTransparent() {
    return modal;
  }

  @Override
  public void update(float deltaSeconds) {
    if (!categories.isEmpty()) {
      if (input.isJustPressed(InputActions.UI_TAB_LEFT)) {
        selectCategory(Math.floorMod(selectedCategoryIndex - 1, categories.size()));
        return;
      }
      if (input.isJustPressed(InputActions.UI_TAB_RIGHT)) {
        selectCategory(Math.floorMod(selectedCategoryIndex + 1, categories.size()));
        return;
      }
    }
    super.update(deltaSeconds);
  }

  @Override
  public boolean onBackRequested() {
    if (session.hasUnsavedChanges()) {
      screens.pushModal(
          new ConfirmDialogScreen(
              context,
              "Discard Unsaved Changes?",
              "You have unapplied settings changes. Discard them and go back?",
              "Discard",
              context.strings().get("dialog.cancel"),
              () -> {
                session.discard();
                closeSelf();
              },
              () -> {}));
      return true;
    }
    session.discard();
    closeSelf();
    return true;
  }

  @Override
  public void dispose() {
    promptBar.dispose();
    super.dispose();
  }

  private void selectCategory(int index) {
    if (index != selectedCategoryIndex) {
      selectedCategoryIndex = index;
      rebuildCategoryView();
    }
  }

  private void rebuildCategoryView() {
    focusScope.clear();
    tabBar.clearChildren();
    rowsScroll.content().clearChildren();
    actionBar.clearChildren();

    for (int i = 0; i < categories.size(); i++) {
      int idx = i;
      String cat = categories.get(i);
      String label = context.strings().get("settings.category." + cat);
      String text = idx == selectedCategoryIndex ? "[ " + label + " ]" : label;
      MenuButton tabBtn = new MenuButton(text, skin, focusScope, input, () -> selectCategory(idx));
      tabBar.add(tabBtn).padRight(8f);
    }

    if (!categories.isEmpty()) {
      String activeCategory = categories.get(selectedCategoryIndex);
      for (SettingDefinition<?> def : settings.definitionsInCategory(activeCategory, visibility)) {
        addSettingRow(def);
      }
    }

    MenuButton applyBtn = new MenuButton("Apply", skin, focusScope, input, this::applyPending);
    MenuButton resetBtn =
        new MenuButton(
            context.strings().get("settings.reset_category"),
            skin,
            focusScope,
            input,
            () -> {
              if (!categories.isEmpty()) {
                session.resetCategory(categories.get(selectedCategoryIndex));
                rebuildCategoryView();
              }
            });
    MenuButton backBtn =
        new MenuButton(
            context.strings().get("dialog.back"), skin, focusScope, input, this::onBackRequested);

    focusScope.add(applyBtn);
    focusScope.add(resetBtn);
    focusScope.add(backBtn);

    actionBar.add(applyBtn).minWidth(140f).padRight(12f);
    actionBar.add(resetBtn).minWidth(180f).padRight(12f);
    actionBar.add(backBtn).minWidth(140f).expandX().right();

    focusScope.focusFirstEnabled();
  }

  @SuppressWarnings("unchecked")
  private void addSettingRow(SettingDefinition<?> rawDef) {
    String label = context.strings().get(rawDef.labelKey());
    switch (rawDef.type()) {
      case BOOLEAN -> {
        SettingDefinition<Boolean> def = (SettingDefinition<Boolean>) rawDef;
        ToggleRow row =
            new ToggleRow(
                label, session.get(def), skin, focusScope, input, v -> session.set(def, v));
        focusScope.add(row);
        rowsScroll.content().add(row).row();
      }
      case FLOAT -> {
        SettingDefinition<Float> def = (SettingDefinition<Float>) rawDef;
        float min = def.min() != null ? def.min().floatValue() : 0f;
        float max = def.max() != null ? def.max().floatValue() : 1f;
        float step = def.step() != null ? def.step().floatValue() : 0.05f;
        SliderRow row =
            new SliderRow(
                label,
                min,
                max,
                step,
                session.get(def),
                v ->
                    max <= 1.0f
                        ? Math.round(v * 100f) + "%"
                        : String.format(Locale.ROOT, "%.2fx", v),
                skin,
                focusScope,
                input,
                v -> session.set(def, v));
        focusScope.add(row);
        rowsScroll.content().add(row).row();
      }
      case INT -> {
        SettingDefinition<Integer> def = (SettingDefinition<Integer>) rawDef;
        int min = def.min() != null ? def.min().intValue() : 0;
        int max = def.max() != null ? def.max().intValue() : 100;
        int step = def.step() != null ? def.step().intValue() : 1;
        SliderRow row =
            new SliderRow(
                label,
                min,
                max,
                step,
                session.get(def),
                v -> {
                  int iv = Math.round(v);
                  if (def.id().equals(PlatformSettings.DISPLAY_FPS_CAP.id()) && iv == 0) {
                    return "Uncapped";
                  }
                  return Integer.toString(iv);
                },
                skin,
                focusScope,
                input,
                v -> session.set(def, Math.round(v)));
        focusScope.add(row);
        rowsScroll.content().add(row).row();
      }
      case ENUM -> {
        SettingDefinition<Enum<?>> def = (SettingDefinition<Enum<?>>) rawDef;
        ChoiceRow<Enum<?>> row =
            new ChoiceRow<>(
                label,
                def.choices(),
                session.get(def),
                Enum::name,
                skin,
                focusScope,
                input,
                v -> session.set(def, v));
        focusScope.add(row);
        rowsScroll.content().add(row).row();
      }
      case RESOLUTION -> {
        SettingDefinition<Resolution> def = (SettingDefinition<Resolution>) rawDef;
        int monitorIdx = session.get(PlatformSettings.DISPLAY_MONITOR);
        List<Resolution> modes = display.availableResolutions(monitorIdx);
        ResolutionPicker row =
            new ResolutionPicker(
                label, modes, session.get(def), skin, focusScope, input, v -> session.set(def, v));
        focusScope.add(row);
        rowsScroll.content().add(row).row();
      }
      case BINDING -> {
        SettingDefinition<InputBinding> def = (SettingDefinition<InputBinding>) rawDef;
        String actionId =
            def.id().startsWith("input.bind.")
                ? def.id().substring("input.bind.".length())
                : def.id();
        KeybindRow row =
            new KeybindRow(
                actionId,
                label,
                session.get(def),
                skin,
                focusScope,
                input,
                v -> session.set(def, v));
        focusScope.add(row);
        rowsScroll.content().add(row).row();
      }
      case STRING -> {
        SettingDefinition<String> def = (SettingDefinition<String>) rawDef;
        Label info = new Label(label + ": " + session.get(def), skin.labelStyle("muted"));
        rowsScroll.content().add(info).left().row();
      }
    }
  }

  private void applyPending() {
    boolean needsConfirm = session.hasConfirmRequiredChanges() && !display.isSteamDeck();
    SettingsSnapshot previous = session.commit();
    session = settings.beginEdit();

    if (needsConfirm) {
      display.applyWithConfirmation(previous);
      DisplayChangeConfirmation conf = display.confirmation();
      AtomicReference<ConfirmDialogScreen> dialogRef = new AtomicReference<>();
      ConfirmDialogScreen dialog =
          new ConfirmDialogScreen(
              context,
              context.strings().get("settings.display.confirm_title"),
              context.strings().format("settings.display.confirm_message", conf.remainingSeconds()),
              context.strings().get("dialog.confirm"),
              "Revert",
              conf::confirm,
              () -> {
                conf.revert();
                session.discard();
                session = settings.beginEdit();
                rebuildCategoryView();
              },
              () -> {
                if (!conf.isPending()) {
                  if (screens.activeScreen().orElse(null) == dialogRef.get()) {
                    screens.popModal();
                  }
                  session.discard();
                  session = settings.beginEdit();
                  rebuildCategoryView();
                } else if (dialogRef.get() != null) {
                  dialogRef
                      .get()
                      .setMessage(
                          context
                              .strings()
                              .format("settings.display.confirm_message", conf.remainingSeconds()));
                }
              });
      dialogRef.set(dialog);
      screens.pushModal(dialog);
    } else {
      display.applyFromSettings();
    }
  }

  private void closeSelf() {
    if (modal) {
      screens.popModal();
    } else {
      screens.pop();
    }
  }
}
