package com.longdudegames.platform.gdx.screen;

import com.longdudegames.platform.core.Service;
import com.longdudegames.platform.core.event.EventBus;
import com.longdudegames.platform.gdx.input.InputContext;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Manages a stack of {@link PlatformScreen}s, an independent modal dialog stack, screen fade
 * transitions, and active {@link InputContext} routing.
 */
public final class ScreenManager implements Service {
  private final EventBus eventBus;
  private final Deque<PlatformScreen> screenStack = new ArrayDeque<>();
  private final Deque<PlatformScreen> modalStack = new ArrayDeque<>();
  private final ScreenTransition transition = new ScreenTransition();
  private int viewportWidth;
  private int viewportHeight;

  public ScreenManager(EventBus eventBus) {
    this.eventBus = eventBus;
  }

  public void push(PlatformScreen screen) {
    Objects.requireNonNull(screen, "screen");
    PlatformScreen current = screenStack.peek();
    if (current != null) {
      current.onPause();
    }
    screenStack.push(screen);
    enterScreen(screen, false);
  }

  public void pushWithFade(PlatformScreen screen, float totalDurationSeconds) {
    Objects.requireNonNull(screen, "screen");
    transition.start(totalDurationSeconds, () -> push(screen));
  }

  public void replace(PlatformScreen screen) {
    Objects.requireNonNull(screen, "screen");
    PlatformScreen previous = screenStack.poll();
    if (previous != null) {
      previous.onExit();
      previous.dispose();
    }
    screenStack.push(screen);
    enterScreen(screen, false);
  }

  public void replaceWithFade(PlatformScreen screen, float totalDurationSeconds) {
    Objects.requireNonNull(screen, "screen");
    transition.start(totalDurationSeconds, () -> replace(screen));
  }

  public void clearAndPush(PlatformScreen screen) {
    Objects.requireNonNull(screen, "screen");
    clearModals();
    while (!screenStack.isEmpty()) {
      PlatformScreen old = screenStack.pop();
      old.onExit();
      old.dispose();
    }
    screenStack.push(screen);
    enterScreen(screen, false);
  }

  public Optional<PlatformScreen> pop() {
    PlatformScreen removed = screenStack.poll();
    if (removed == null) {
      return Optional.empty();
    }
    removed.onExit();
    removed.dispose();
    PlatformScreen next = screenStack.peek();
    if (next != null) {
      next.onResume();
      resizeIfKnown(next);
      publishChange(next, false);
    }
    return Optional.of(removed);
  }

  public void pushModal(PlatformScreen modal) {
    Objects.requireNonNull(modal, "modal");
    PlatformScreen underlying = activeScreen().orElse(null);
    if (underlying != null) {
      underlying.onPause();
    }
    modalStack.push(modal);
    enterScreen(modal, true);
  }

  public Optional<PlatformScreen> popModal() {
    PlatformScreen removed = modalStack.poll();
    if (removed == null) {
      return Optional.empty();
    }
    removed.onExit();
    removed.dispose();
    PlatformScreen next = activeScreen().orElse(null);
    if (next != null) {
      next.onResume();
      resizeIfKnown(next);
      publishChange(next, !modalStack.isEmpty());
    }
    return Optional.of(removed);
  }

  public void clearModals() {
    while (!modalStack.isEmpty()) {
      PlatformScreen modal = modalStack.pop();
      modal.onExit();
      modal.dispose();
    }
  }

  public boolean hasModal() {
    return !modalStack.isEmpty();
  }

  public int screenDepth() {
    return screenStack.size();
  }

  public int modalDepth() {
    return modalStack.size();
  }

  public Optional<PlatformScreen> activeScreen() {
    if (!modalStack.isEmpty()) {
      return Optional.of(modalStack.peek());
    }
    return Optional.ofNullable(screenStack.peek());
  }

  public InputContext activeInputContext() {
    if (!modalStack.isEmpty()) {
      return InputContext.DIALOG;
    }
    PlatformScreen top = screenStack.peek();
    return top != null ? top.inputContext() : InputContext.UI;
  }

  public ScreenTransition transition() {
    return transition;
  }

  public boolean handleBack() {
    PlatformScreen active = activeScreen().orElse(null);
    if (active == null) {
      return false;
    }
    if (active.onBackRequested()) {
      return true;
    }
    if (!modalStack.isEmpty()) {
      popModal();
      return true;
    }
    if (screenStack.size() > 1) {
      pop();
      return true;
    }
    return false;
  }

  public void update(float deltaSeconds) {
    transition.update(deltaSeconds);
    PlatformScreen active = activeScreen().orElse(null);
    if (active != null) {
      active.update(deltaSeconds);
    }
  }

  public void render(float deltaSeconds) {
    List<PlatformScreen> toRender = collectRenderChain();
    for (PlatformScreen screen : toRender) {
      screen.render(deltaSeconds);
    }
  }

  public void resize(int width, int height) {
    this.viewportWidth = width;
    this.viewportHeight = height;
    for (PlatformScreen screen : screenStack) {
      screen.resize(width, height);
    }
    for (PlatformScreen modal : modalStack) {
      modal.resize(width, height);
    }
  }

  public void disposeAll() {
    clearModals();
    while (!screenStack.isEmpty()) {
      PlatformScreen screen = screenStack.pop();
      screen.onExit();
      screen.dispose();
    }
  }

  private List<PlatformScreen> collectRenderChain() {
    List<PlatformScreen> combinedTopDown = new ArrayList<>();
    combinedTopDown.addAll(modalStack);
    combinedTopDown.addAll(screenStack);
    if (combinedTopDown.isEmpty()) {
      return List.of();
    }
    List<PlatformScreen> bottomUp = new ArrayList<>();
    for (PlatformScreen screen : combinedTopDown) {
      bottomUp.add(0, screen);
      if (!screen.isTransparent()) {
        break;
      }
    }
    return bottomUp;
  }

  private void enterScreen(PlatformScreen screen, boolean modal) {
    screen.onEnter();
    resizeIfKnown(screen);
    publishChange(screen, modal);
  }

  private void resizeIfKnown(PlatformScreen screen) {
    if (viewportWidth > 0 && viewportHeight > 0) {
      screen.resize(viewportWidth, viewportHeight);
    }
  }

  private void publishChange(PlatformScreen screen, boolean modal) {
    if (eventBus != null) {
      eventBus.publish(
          new ScreenChangedEvent(
              screen.name(), modal ? InputContext.DIALOG : screen.inputContext(), modal));
    }
  }
}
