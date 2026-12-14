package com.longdudegames.platform.gdx.ui.widget;

import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.longdudegames.platform.gdx.ui.PlatformSkin;

/**
 * Scrollable vertical list container integrated with {@link
 * com.longdudegames.platform.gdx.ui.focus.FocusScope}.
 */
public final class ScrollList extends ScrollPane {
  private final Table content;

  public ScrollList(PlatformSkin skin) {
    super(new Table(), skin.scrollPaneStyle());
    this.content = (Table) getActor();
    this.content.top().defaults().fillX().expandX().padBottom(8f);
    setFadeScrollBars(false);
    setScrollingDisabled(true, false);
    setOverscroll(false, false);
  }

  public Table content() {
    return content;
  }
}
