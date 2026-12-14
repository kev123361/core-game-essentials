package com.longdudegames.platform.gdx.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.viewport.ExtendViewport;
import com.longdudegames.platform.core.PlatformContext;
import com.longdudegames.platform.gdx.input.InputActions;
import com.longdudegames.platform.gdx.input.InputContext;
import com.longdudegames.platform.gdx.input.InputService;
import com.longdudegames.platform.gdx.screen.PlatformScreen;
import com.longdudegames.platform.gdx.screen.ScreenManager;
import com.longdudegames.platform.gdx.ui.focus.FocusScope;
import java.util.Objects;

/**
 * Base class for Scene2D-backed {@link PlatformScreen}s with built-in {@link Stage}, {@link
 * FocusScope}, {@link PlatformSkin}, and Back/navigation handling.
 */
public abstract class StageScreen implements PlatformScreen {
  public static final float VIRTUAL_WIDTH = 1280f;
  public static final float VIRTUAL_HEIGHT = 720f;

  protected final PlatformContext context;
  protected final PlatformSkin skin;
  protected final InputService input;
  protected final ScreenManager screens;
  protected final FocusScope focusScope = new FocusScope();
  protected final Stage stage;
  protected final Table root;

  protected StageScreen(PlatformContext context) {
    this.context = Objects.requireNonNull(context, "context");
    this.skin = context.services().get(PlatformSkin.class);
    this.input = context.services().get(InputService.class);
    this.screens = context.services().get(ScreenManager.class);
    this.stage = new Stage(new ExtendViewport(VIRTUAL_WIDTH, VIRTUAL_HEIGHT));
    this.root = new Table();
    this.root.setFillParent(true);
    this.stage.addActor(root);
  }

  public FocusScope focusScope() {
    return focusScope;
  }

  @Override
  public InputContext inputContext() {
    return InputContext.UI;
  }

  @Override
  public void onEnter() {
    if (Gdx.input != null) {
      Gdx.input.setInputProcessor(stage);
    }
    focusScope.focusFirstEnabled();
  }

  @Override
  public void onResume() {
    if (Gdx.input != null) {
      Gdx.input.setInputProcessor(stage);
    }
  }

  @Override
  public void update(float deltaSeconds) {
    stage.act(deltaSeconds);
    if (input.isJustPressed(InputActions.UI_BACK)) {
      screens.handleBack();
      return;
    }
    focusScope.handleInput(input);
  }

  @Override
  public void render(float deltaSeconds) {
    stage.draw();
  }

  @Override
  public void resize(int width, int height) {
    stage.getViewport().update(width, height, true);
  }

  @Override
  public void dispose() {
    stage.dispose();
  }
}
