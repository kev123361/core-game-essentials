package com.longdudegames.platform.gdx.ui.focus;

/** Stage-coordinate bounding rectangle (libGDX Y-up space) used for directional focus search. */
public record FocusRect(float x, float y, float width, float height) {

  public float centerX() {
    return x + width * 0.5f;
  }

  public float centerY() {
    return y + height * 0.5f;
  }
}
