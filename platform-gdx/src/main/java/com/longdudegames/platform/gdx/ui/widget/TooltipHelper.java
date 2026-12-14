package com.longdudegames.platform.gdx.ui.widget;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.TextTooltip;
import com.longdudegames.platform.gdx.ui.PlatformSkin;
import java.util.Objects;

/** Attaches consistently styled {@link TextTooltip} overlays to Scene2D actors. */
public final class TooltipHelper {

  private TooltipHelper() {}

  public static TextTooltip attach(Actor actor, String text, PlatformSkin skin) {
    Objects.requireNonNull(actor, "actor");
    Objects.requireNonNull(skin, "skin");
    TextTooltip tooltip = new TextTooltip(text == null ? "" : text, skin.tooltipStyle());
    tooltip.setInstant(false);
    actor.addListener(tooltip);
    return tooltip;
  }
}
