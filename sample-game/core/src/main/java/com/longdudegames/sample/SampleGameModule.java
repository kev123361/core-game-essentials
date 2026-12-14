package com.longdudegames.sample;

import com.badlogic.gdx.Gdx;
import com.longdudegames.platform.core.GameModule;
import com.longdudegames.platform.core.PlatformContext;
import com.longdudegames.platform.core.random.GameRandom;
import com.longdudegames.platform.core.save.SaveLoadResult;
import com.longdudegames.platform.core.save.SaveSectionRegistry;
import com.longdudegames.platform.core.save.SlotId;
import com.longdudegames.platform.core.save.SlotStore;
import com.longdudegames.platform.core.save.SlotSummary;
import com.longdudegames.platform.gdx.screen.PlatformScreen;
import com.longdudegames.platform.gdx.screen.ScreenManager;
import com.longdudegames.platform.gdx.ui.screen.CreditsScreen;
import com.longdudegames.platform.gdx.ui.screen.LoadGameScreen;
import com.longdudegames.platform.gdx.ui.screen.SettingsScreen;
import com.longdudegames.platform.gdx.ui.screen.TitleConfig;
import com.longdudegames.platform.gdx.ui.screen.TitleScreen;
import java.io.IOException;
import java.util.List;

/** Sample game module wiring all Core Game Essentials screens, saves, and settings. */
public final class SampleGameModule implements GameModule {

  @Override
  public String id() {
    return "sample-game";
  }

  @Override
  public String displayName() {
    return "Core Game Essentials — Sample Game";
  }

  @Override
  public void register(PlatformContext context) {
    context.services().get(SaveSectionRegistry.class).register(SampleRunState.SECTION);
  }

  public static PlatformScreen createInitialScreen(PlatformContext context) {
    TitleConfig config =
        TitleConfig.builder(context.gameModule().displayName())
            .subtitle("Long Dude Games — Platform Showcase")
            .versionText("v" + context.gameModule().version())
            .entry(
                "menu.continue", SampleGameModule::hasValidSave, SampleGameModule::continueLatest)
            .entry(
                "menu.new_game",
                ctx ->
                    ctx.services()
                        .get(ScreenManager.class)
                        .push(
                            new SamplePlayScreen(
                                ctx,
                                new SampleRunState(
                                    0, 0, GameRandom.fromSeed(ctx.clock().millis()).snapshot()),
                                0L)))
            .entry(
                "menu.load",
                SampleGameModule::hasValidSave,
                ctx ->
                    ctx.services()
                        .get(ScreenManager.class)
                        .push(new LoadGameScreen(ctx, slot -> loadAndPlay(ctx, slot))))
            .entry(
                "menu.settings",
                ctx -> ctx.services().get(ScreenManager.class).push(new SettingsScreen(ctx, false)))
            .entry(
                "menu.credits",
                ctx ->
                    ctx.services().get(ScreenManager.class).push(new CreditsScreen(ctx, List.of())))
            .entry(
                "menu.quit",
                ctx -> {
                  if (Gdx.app != null) {
                    Gdx.app.exit();
                  }
                })
            .build();
    return new TitleScreen(context, config);
  }

  private static boolean hasValidSave(PlatformContext ctx) {
    try {
      return ctx.services().get(SlotStore.class).hasAnyValidSave();
    } catch (IOException e) {
      return false;
    }
  }

  private static void continueLatest(PlatformContext ctx) {
    try {
      List<SlotSummary> slots = ctx.services().get(SlotStore.class).listSlots();
      for (SlotSummary summary : slots) {
        if (summary.isValid()) {
          loadAndPlay(ctx, summary.slotId());
          return;
        }
      }
    } catch (IOException ignored) {
    }
  }

  private static void loadAndPlay(PlatformContext ctx, SlotId slotId) {
    SaveLoadResult result = ctx.services().get(SlotStore.class).load(slotId);
    if (result.isSuccess()) {
      var doc = result.requireDocument();
      SampleRunState state = doc.section(SampleRunState.SECTION);
      ctx.services()
          .get(ScreenManager.class)
          .push(new SamplePlayScreen(ctx, state, doc.metadata().playtimeSeconds()));
    }
  }
}
