package com.longdudegames.platform.gdx.ui.focus;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FocusNavigatorTest {

  @Test
  void navigatesVerticalColumnSkippingDisabledItems() {
    // libGDX Y-up: Continue is highest (y=300), NewGame (y=200), Settings (y=100), Quit (y=0).
    List<FocusNavigator.Candidate<String>> menu =
        List.of(
            new FocusNavigator.Candidate<>("Continue", new FocusRect(100, 300, 200, 50), false),
            new FocusNavigator.Candidate<>("NewGame", new FocusRect(100, 200, 200, 50), true),
            new FocusNavigator.Candidate<>("Settings", new FocusRect(100, 100, 200, 50), true),
            new FocusNavigator.Candidate<>("Quit", new FocusRect(100, 0, 200, 50), true));

    // Initial focus picks first enabled item (NewGame).
    assertThat(FocusNavigator.findNext(null, Direction.DOWN, menu, Map.of())).contains("NewGame");
    assertThat(FocusNavigator.findNext("NewGame", Direction.DOWN, menu, Map.of()))
        .contains("Settings");
    assertThat(FocusNavigator.findNext("Settings", Direction.DOWN, menu, Map.of()))
        .contains("Quit");
    assertThat(FocusNavigator.findNext("Quit", Direction.DOWN, menu, Map.of())).isEmpty();
    assertThat(FocusNavigator.findNext("NewGame", Direction.UP, menu, Map.of())).isEmpty();
  }

  @Test
  void prefersAlignedItemsIn2DGridAndHonorsExplicitOverrides() {
    List<FocusNavigator.Candidate<String>> grid =
        List.of(
            new FocusNavigator.Candidate<>("TopLeft", new FocusRect(0, 200, 100, 50), true),
            new FocusNavigator.Candidate<>("TopRight", new FocusRect(200, 200, 100, 50), true),
            new FocusNavigator.Candidate<>("BotLeft", new FocusRect(0, 0, 100, 50), true),
            new FocusNavigator.Candidate<>("BotRight", new FocusRect(200, 0, 100, 50), true));

    assertThat(FocusNavigator.findNext("TopLeft", Direction.RIGHT, grid, Map.of()))
        .contains("TopRight");
    assertThat(FocusNavigator.findNext("TopLeft", Direction.DOWN, grid, Map.of()))
        .contains("BotLeft");
    assertThat(FocusNavigator.findNext("BotRight", Direction.UP, grid, Map.of()))
        .contains("TopRight");
    assertThat(FocusNavigator.findNext("BotRight", Direction.LEFT, grid, Map.of()))
        .contains("BotLeft");

    // Explicit wrap-around override.
    Map<FocusNavigator.OverrideKey<String>, String> overrides =
        Map.of(new FocusNavigator.OverrideKey<>("BotLeft", Direction.DOWN), "TopLeft");
    assertThat(FocusNavigator.findNext("BotLeft", Direction.DOWN, grid, overrides))
        .contains("TopLeft");
  }
}
