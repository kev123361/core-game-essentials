package com.longdudegames.platform.gdx.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.TextTooltip;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Disposable;
import com.longdudegames.platform.core.Service;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimal custom Scene2D theme using bundled Liberation Sans FreeType fonts and high-contrast focus
 * rings sized for Steam Deck legibility at 1280x800.
 */
public final class PlatformSkin implements Service, Disposable {
  public static final int MIN_DECK_BODY_FONT_PX = 16;

  public static final Color BG_PANEL = new Color(0.11f, 0.13f, 0.17f, 0.96f);
  public static final Color BG_OVERLAY = new Color(0.03f, 0.04f, 0.06f, 0.78f);
  public static final Color BG_CONTROL = new Color(0.17f, 0.20f, 0.26f, 1f);
  public static final Color BG_CONTROL_FOCUSED = new Color(0.24f, 0.30f, 0.42f, 1f);
  public static final Color BG_CONTROL_DISABLED = new Color(0.13f, 0.14f, 0.17f, 0.7f);
  public static final Color BORDER_SUBTLE = new Color(0.30f, 0.35f, 0.44f, 1f);
  public static final Color BORDER_FOCUS = new Color(0.95f, 0.78f, 0.28f, 1f);
  public static final Color TEXT_PRIMARY = new Color(0.95f, 0.96f, 0.98f, 1f);
  public static final Color TEXT_MUTED = new Color(0.66f, 0.70f, 0.78f, 1f);
  public static final Color TEXT_DISABLED = new Color(0.45f, 0.48f, 0.54f, 1f);
  public static final Color TEXT_ACCENT = new Color(0.95f, 0.78f, 0.28f, 1f);
  public static final Color TEXT_DANGER = new Color(0.93f, 0.38f, 0.38f, 1f);

  private final Skin skin = new Skin();
  private final List<Texture> ownedTextures = new ArrayList<>();
  private final List<BitmapFont> ownedFonts = new ArrayList<>();
  private final float uiScale;

  public PlatformSkin(float uiScale) {
    this.uiScale = Math.max(0.75f, Math.min(2.0f, uiScale));
    buildTheme();
  }

  public Skin skin() {
    return skin;
  }

  public float uiScale() {
    return uiScale;
  }

  public Drawable drawable(String name) {
    return skin.getDrawable(name);
  }

  public Label.LabelStyle labelStyle(String name) {
    return skin.get(name, Label.LabelStyle.class);
  }

  public ScrollPane.ScrollPaneStyle scrollPaneStyle() {
    return skin.get("default", ScrollPane.ScrollPaneStyle.class);
  }

  public TextTooltip.TextTooltipStyle tooltipStyle() {
    return skin.get("default", TextTooltip.TextTooltipStyle.class);
  }

  private void buildTheme() {
    int bodyPx = Math.max(MIN_DECK_BODY_FONT_PX, Math.round(20f * uiScale));
    int smallPx = Math.max(MIN_DECK_BODY_FONT_PX, Math.round(16f * uiScale));
    int titlePx = Math.max(28, Math.round(36f * uiScale));

    BitmapFont bodyFont = generateFont("fonts/LiberationSans-Regular.ttf", bodyPx);
    BitmapFont smallFont = generateFont("fonts/LiberationSans-Regular.ttf", smallPx);
    BitmapFont titleFont = generateFont("fonts/LiberationSans-Bold.ttf", titlePx);

    skin.add("font-body", bodyFont, BitmapFont.class);
    skin.add("font-small", smallFont, BitmapFont.class);
    skin.add("font-title", titleFont, BitmapFont.class);

    skin.add("default", new Label.LabelStyle(bodyFont, TEXT_PRIMARY));
    skin.add("muted", new Label.LabelStyle(smallFont, TEXT_MUTED));
    skin.add("disabled", new Label.LabelStyle(bodyFont, TEXT_DISABLED));
    skin.add("accent", new Label.LabelStyle(bodyFont, TEXT_ACCENT));
    skin.add("danger", new Label.LabelStyle(bodyFont, TEXT_DANGER));
    skin.add("title", new Label.LabelStyle(titleFont, TEXT_PRIMARY));

    skin.add("panel", borderedDrawable(BG_PANEL, BORDER_SUBTLE, 2), Drawable.class);
    skin.add("overlay", solidDrawable(BG_OVERLAY), Drawable.class);
    skin.add("control", borderedDrawable(BG_CONTROL, BORDER_SUBTLE, 2), Drawable.class);
    skin.add(
        "control-focused", borderedDrawable(BG_CONTROL_FOCUSED, BORDER_FOCUS, 3), Drawable.class);
    skin.add(
        "control-disabled",
        borderedDrawable(BG_CONTROL_DISABLED, BORDER_SUBTLE, 1),
        Drawable.class);
    skin.add("bar-track", solidDrawable(new Color(0.22f, 0.25f, 0.32f, 1f)), Drawable.class);
    skin.add("bar-fill", solidDrawable(BORDER_FOCUS), Drawable.class);
    skin.add("scroll-knob", solidDrawable(BORDER_SUBTLE), Drawable.class);

    ScrollPane.ScrollPaneStyle scrollStyle = new ScrollPane.ScrollPaneStyle();
    scrollStyle.vScroll = drawable("bar-track");
    scrollStyle.vScrollKnob = drawable("scroll-knob");
    skin.add("default", scrollStyle);

    TextTooltip.TextTooltipStyle tooltipStyle =
        new TextTooltip.TextTooltipStyle(labelStyle("muted"), drawable("panel"));
    skin.add("default", tooltipStyle);
  }

  private BitmapFont generateFont(String classpathPath, int sizePx) {
    try {
      if (Gdx.files != null && Gdx.files.classpath(classpathPath).exists()) {
        FreeTypeFontGenerator generator =
            new FreeTypeFontGenerator(Gdx.files.classpath(classpathPath));
        try {
          FreeTypeFontGenerator.FreeTypeFontParameter params =
              new FreeTypeFontGenerator.FreeTypeFontParameter();
          params.size = sizePx;
          params.color = Color.WHITE;
          params.minFilter = Texture.TextureFilter.Linear;
          params.magFilter = Texture.TextureFilter.Linear;
          BitmapFont font = generator.generateFont(params);
          ownedFonts.add(font);
          return font;
        } finally {
          generator.dispose();
        }
      }
    } catch (Throwable ignored) {
      // Fallback to default BitmapFont in environments without FreeType native support.
    }
    BitmapFont fallback = new BitmapFont();
    ownedFonts.add(fallback);
    return fallback;
  }

  private Drawable solidDrawable(Color color) {
    Pixmap pixmap = new Pixmap(4, 4, Pixmap.Format.RGBA8888);
    pixmap.setColor(color);
    pixmap.fill();
    Texture texture = new Texture(pixmap);
    pixmap.dispose();
    ownedTextures.add(texture);
    return new TextureRegionDrawable(new TextureRegion(texture));
  }

  private Drawable borderedDrawable(Color fill, Color border, int borderPx) {
    int size = 16;
    Pixmap pixmap = new Pixmap(size, size, Pixmap.Format.RGBA8888);
    pixmap.setColor(border);
    pixmap.fill();
    pixmap.setColor(fill);
    pixmap.fillRectangle(borderPx, borderPx, size - 2 * borderPx, size - 2 * borderPx);
    Texture texture = new Texture(pixmap);
    pixmap.dispose();
    ownedTextures.add(texture);
    int pad = Math.max(borderPx + 1, 4);
    return new NinePatchDrawable(new NinePatch(texture, pad, pad, pad, pad));
  }

  @Override
  public void dispose() {
    for (BitmapFont font : ownedFonts) {
      font.dispose();
    }
    ownedFonts.clear();
    for (Texture texture : ownedTextures) {
      texture.dispose();
    }
    ownedTextures.clear();
    skin.dispose();
  }
}
