package com.longdudegames.platform.gdx.ui.screen;

import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.longdudegames.platform.core.PlatformContext;
import com.longdudegames.platform.core.PlatformInfo;
import com.longdudegames.platform.gdx.input.InputActions;
import com.longdudegames.platform.gdx.ui.StageScreen;
import com.longdudegames.platform.gdx.ui.widget.ButtonPromptBar;
import com.longdudegames.platform.gdx.ui.widget.MenuButton;
import com.longdudegames.platform.gdx.ui.widget.ScrollList;
import java.util.List;

/** Credits screen rendering lines from a game-supplied list or platform defaults. */
public final class CreditsScreen extends StageScreen {
  private final ButtonPromptBar promptBar;

  public CreditsScreen(PlatformContext context, List<String> lines) {
    super(context);
    List<String> contentLines =
        lines == null || lines.isEmpty()
            ? List.of(
                context.gameModule().displayName(),
                "Built by " + context.gameModule().studioName(),
                "",
                "Powered by " + PlatformInfo.PLATFORM_NAME,
                "Framework: libGDX (Apache 2.0)",
                "Fonts: Liberation Sans (SIL Open Font License 1.1)")
            : lines;

    Table panel = new Table();
    panel.setBackground(skin.drawable("panel"));
    panel.pad(28f);

    Label title = new Label(context.strings().get("menu.credits"), skin.labelStyle("title"));
    ScrollList scroll = new ScrollList(skin);
    for (String line : contentLines) {
      Label lbl = new Label(line, skin.labelStyle(line.isBlank() ? "muted" : "default"));
      lbl.setWrap(true);
      scroll.content().add(lbl).left().row();
    }

    MenuButton back =
        new MenuButton(context.strings().get("dialog.back"), skin, focusScope, input, screens::pop);
    focusScope.add(back);

    this.promptBar = new ButtonPromptBar(input, context.events(), skin);
    this.promptBar.setPrompts(
        List.of(
            new ButtonPromptBar.Prompt(
                InputActions.UI_BACK, context.strings().get("dialog.back"))));

    panel.add(title).left().padBottom(16f).row();
    panel.add(scroll).expand().fill().minHeight(320f).padBottom(16f).row();
    panel.add(back).left().minWidth(160f).padBottom(10f).row();
    panel.add(promptBar).fillX();

    root.pad(32f);
    root.add(panel).expand().fill().maxWidth(760f);
  }

  @Override
  public void dispose() {
    promptBar.dispose();
    super.dispose();
  }
}
