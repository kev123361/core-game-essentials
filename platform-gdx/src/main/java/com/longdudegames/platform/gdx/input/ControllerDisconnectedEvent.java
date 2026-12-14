package com.longdudegames.platform.gdx.input;

/** Published when an active gamepad disconnects (triggers pause prompt in Gameplay context). */
public record ControllerDisconnectedEvent(String controllerName) {}
