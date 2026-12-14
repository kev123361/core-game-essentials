package com.longdudegames.platform.core.save;

/**
 * Published on {@link com.longdudegames.platform.core.event.EventBus} when an async save finishes.
 */
public record SaveCompletedEvent(String targetKey, SaveMetadata metadata) {}
