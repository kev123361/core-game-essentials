package com.longdudegames.platform.gdx.screen;

import com.longdudegames.platform.gdx.input.InputContext;

/**
 * Published on {@link com.longdudegames.platform.core.event.EventBus} when the active screen
 * changes.
 */
public record ScreenChangedEvent(String screenName, InputContext inputContext, boolean modal) {}
