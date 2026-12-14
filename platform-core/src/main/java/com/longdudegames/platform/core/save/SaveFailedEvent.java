package com.longdudegames.platform.core.save;

/** Published on {@link com.longdudegames.platform.core.event.EventBus} when an async save fails. */
public record SaveFailedEvent(String targetKey, Throwable error) {}
