package com.longdudegames.platform.gdx.input;

/** Published when the player switches between keyboard/mouse and gamepad families. */
public record InputDeviceChangedEvent(InputDeviceType previous, InputDeviceType current) {}
