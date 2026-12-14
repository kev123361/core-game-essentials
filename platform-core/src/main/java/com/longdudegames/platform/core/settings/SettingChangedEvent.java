package com.longdudegames.platform.core.settings;

/** Published on {@link com.longdudegames.platform.core.event.EventBus} when a setting changes. */
public record SettingChangedEvent(String settingId, Object oldValue, Object newValue) {}
