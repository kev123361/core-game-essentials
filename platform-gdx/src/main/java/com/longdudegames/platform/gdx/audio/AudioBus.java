package com.longdudegames.platform.gdx.audio;

/** Audio mixer buses. Effective volume for any child bus is {@code master * bus * clip}. */
public enum AudioBus {
  MASTER,
  MUSIC,
  SFX,
  UI
}
