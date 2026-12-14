package com.longdudegames.platform.gdx.ui.focus;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.longdudegames.platform.gdx.input.InputActions;
import com.longdudegames.platform.gdx.input.InputService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Manages focusable widgets within a single screen or modal dialog: directional search, neighbor
 * overrides, scroll-into-view inside {@link ScrollPane}, and focus save/restore across modals.
 */
public final class FocusScope {
  private final List<Focusable> items = new ArrayList<>();
  private final Map<FocusNavigator.OverrideKey<Focusable>, Focusable> overrides = new HashMap<>();
  private Focusable focused;

  public void add(Focusable focusable) {
    Objects.requireNonNull(focusable, "focusable");
    if (!items.contains(focusable)) {
      items.add(focusable);
    }
  }

  public void remove(Focusable focusable) {
    if (items.remove(focusable) && focused == focusable) {
      focusable.setFocused(false);
      focused = null;
      focusFirstEnabled();
    }
  }

  public void clear() {
    if (focused != null) {
      focused.setFocused(false);
      focused = null;
    }
    items.clear();
    overrides.clear();
  }

  public void setNeighborOverride(Focusable from, Direction direction, Focusable to) {
    overrides.put(new FocusNavigator.OverrideKey<>(from, direction), to);
  }

  public Optional<Focusable> focused() {
    return Optional.ofNullable(focused);
  }

  public void focus(Focusable target) {
    if (target == focused) {
      return;
    }
    if (target != null && !target.isFocusEnabled()) {
      return;
    }
    if (focused != null) {
      focused.setFocused(false);
    }
    focused = target;
    if (focused != null) {
      focused.setFocused(true);
      scrollIntoView(focused.asActor());
    }
  }

  public void focusFirstEnabled() {
    for (Focusable item : items) {
      if (item.isFocusEnabled()) {
        focus(item);
        return;
      }
    }
    focus(null);
  }

  /** Moves focus on mouse hover ONLY if the mouse actually moved this frame (R14). */
  public void onPointerHover(Focusable target, InputService input) {
    if (input != null && input.mouseMovedThisFrame() && target != null && target.isFocusEnabled()) {
      focus(target);
    }
  }

  /** Processes directional navigation and Accept from {@link InputService}. */
  public void handleInput(InputService input) {
    Objects.requireNonNull(input, "input");
    if (focused == null || !focused.isFocusEnabled()) {
      focusFirstEnabled();
    }
    if (input.isJustPressed(InputActions.UI_ACCEPT) && focused != null) {
      focused.onActivate();
      return;
    }
    if (input.isRepeated(InputActions.UI_UP)) {
      navigate(Direction.UP);
    } else if (input.isRepeated(InputActions.UI_DOWN)) {
      navigate(Direction.DOWN);
    } else if (input.isRepeated(InputActions.UI_LEFT)) {
      navigate(Direction.LEFT);
    } else if (input.isRepeated(InputActions.UI_RIGHT)) {
      navigate(Direction.RIGHT);
    }
  }

  public boolean navigate(Direction direction) {
    if (focused != null && focused.onAdjust(direction)) {
      return true;
    }
    List<FocusNavigator.Candidate<Focusable>> candidates = new ArrayList<>(items.size());
    for (Focusable item : items) {
      candidates.add(
          new FocusNavigator.Candidate<>(
              item, stageBoundsOf(item.asActor()), item.isFocusEnabled()));
    }
    Optional<Focusable> next = FocusNavigator.findNext(focused, direction, candidates, overrides);
    if (next.isPresent()) {
      focus(next.get());
      return true;
    }
    return false;
  }

  private static FocusRect stageBoundsOf(Actor actor) {
    Vector2 origin = actor.localToStageCoordinates(new Vector2(0f, 0f));
    return new FocusRect(origin.x, origin.y, actor.getWidth(), actor.getHeight());
  }

  private static void scrollIntoView(Actor actor) {
    if (actor == null) {
      return;
    }
    Actor current = actor.getParent();
    while (current != null) {
      if (current instanceof ScrollPane pane) {
        Actor content = pane.getActor();
        if (content != null) {
          Vector2 pos = actor.localToAscendantCoordinates(content, new Vector2(0f, 0f));
          pane.scrollTo(pos.x, pos.y, actor.getWidth(), actor.getHeight());
        }
        return;
      }
      current = current.getParent();
    }
  }
}
