package com.longdudegames.platform.gdx.input;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.controllers.Controller;
import com.badlogic.gdx.controllers.ControllerAdapter;
import com.badlogic.gdx.controllers.ControllerMapping;
import com.badlogic.gdx.controllers.Controllers;
import com.longdudegames.platform.core.Service;
import com.longdudegames.platform.core.event.EventBus;
import com.longdudegames.platform.core.platform.PlatformServices;
import com.longdudegames.platform.core.settings.GlyphStyle;
import com.longdudegames.platform.core.settings.InputBinding;
import com.longdudegames.platform.core.settings.PlatformSettings;
import com.longdudegames.platform.core.settings.SettingCategories;
import com.longdudegames.platform.core.settings.SettingDefinition;
import com.longdudegames.platform.core.settings.SettingsStore;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Action-based input service unifying keyboard/mouse and {@code gdx-controllers} gamepads.
 *
 * <p>Handles binding persistence via {@link SettingsStore}, conflict detection, physical-vs-Steam
 * controller deduplication, last-used device tracking, cursor auto-hide, mouse-move detection, and
 * hold-to-repeat directional actions.
 */
public final class InputService implements Service {
  private static final Logger LOG = LoggerFactory.getLogger(InputService.class);

  private final SettingsStore settings;
  private final EventBus eventBus;
  private final PlatformServices platformServices;
  private final GlyphProvider glyphProvider = new GlyphProvider();

  private final Map<String, InputActions.ActionDefinition> actions = new LinkedHashMap<>();
  private final Map<String, SettingDefinition<InputBinding>> bindingSettings =
      new LinkedHashMap<>();
  private final Map<String, RepeatTimer> repeatTimers = new HashMap<>();

  private final Set<String> heldActions = new HashSet<>();
  private final Set<String> prevHeldActions = new HashSet<>();
  private final Set<String> repeatedActions = new HashSet<>();
  private final Set<String> syntheticPressedActions = new HashSet<>();

  private InputDeviceType lastUsedDevice = InputDeviceType.KEYBOARD_MOUSE;
  private boolean cursorHidden;
  private int lastMouseX = Integer.MIN_VALUE;
  private int lastMouseY = Integer.MIN_VALUE;
  private boolean mouseMovedThisFrame;
  private boolean controllersAttached;

  private final ControllerAdapter controllerListener =
      new ControllerAdapter() {
        @Override
        public void connected(Controller controller) {
          LOG.info("Controller connected: {}", controller.getName());
        }

        @Override
        public void disconnected(Controller controller) {
          LOG.info("Controller disconnected: {}", controller.getName());
          if (eventBus != null && lastUsedDevice.isGamepad()) {
            eventBus.publish(new ControllerDisconnectedEvent(controller.getName()));
          }
        }
      };

  public InputService(
      SettingsStore settings, EventBus eventBus, PlatformServices platformServices) {
    this.settings = Objects.requireNonNull(settings, "settings");
    this.eventBus = eventBus;
    this.platformServices = Objects.requireNonNull(platformServices, "platformServices");
    for (InputActions.ActionDefinition def : InputActions.PLATFORM_DEFAULTS) {
      registerAction(def);
    }
    if (platformServices.isSteamDeck()) {
      this.lastUsedDevice = InputDeviceType.STEAM_DECK;
    }
  }

  public void registerAction(InputActions.ActionDefinition definition) {
    Objects.requireNonNull(definition, "definition");
    if (actions.containsKey(definition.id())) {
      throw new IllegalStateException("Duplicate input action: " + definition.id());
    }
    actions.put(definition.id(), definition);
    SettingDefinition<InputBinding> setting =
        SettingDefinition.bindingSetting("input.bind." + definition.id())
            .defaultValue(definition.defaultBinding())
            .category(SettingCategories.INPUT)
            .labelKey(definition.labelKey())
            .build();
    bindingSettings.put(definition.id(), setting);
    settings.register(setting);
    repeatTimers.put(definition.id(), new RepeatTimer());
  }

  public void attachControllers() {
    if (controllersAttached || Gdx.app == null) {
      return;
    }
    try {
      Controllers.addListener(controllerListener);
      controllersAttached = true;
    } catch (Throwable t) {
      LOG.warn("Unable to initialize gdx-controllers listener: {}", t.getMessage());
    }
  }

  public void detachControllers() {
    if (!controllersAttached) {
      return;
    }
    try {
      Controllers.removeListener(controllerListener);
    } catch (Throwable ignored) {
    }
    controllersAttached = false;
  }

  public Collection<InputActions.ActionDefinition> actions() {
    return Collections.unmodifiableCollection(actions.values());
  }

  public InputBinding binding(String actionId) {
    SettingDefinition<InputBinding> def = bindingSettings.get(actionId);
    if (def == null) {
      throw new IllegalArgumentException("Unknown input action: " + actionId);
    }
    return settings.get(def);
  }

  public void rebindKeyboard(String actionId, String keyToken) {
    SettingDefinition<InputBinding> def = requireBindingSetting(actionId);
    InputBinding current = settings.get(def);
    settings.set(def, new InputBinding(keyToken, current.gamepad()));
  }

  public void rebindGamepad(String actionId, String buttonToken) {
    SettingDefinition<InputBinding> def = requireBindingSetting(actionId);
    InputBinding current = settings.get(def);
    settings.set(def, new InputBinding(current.keyboard(), buttonToken));
  }

  /**
   * Returns another action in the same {@link InputContext} already bound to {@code token}, if any.
   */
  public Optional<String> findConflictingAction(String actionId, String token, boolean gamepad) {
    if (token == null || token.isBlank()) {
      return Optional.empty();
    }
    InputActions.ActionDefinition target = actions.get(actionId);
    if (target == null) {
      return Optional.empty();
    }
    String normalized = token.trim().toUpperCase(Locale.ROOT);
    for (InputActions.ActionDefinition other : actions.values()) {
      if (other.id().equals(actionId) || other.context() != target.context()) {
        continue;
      }
      InputBinding b = binding(other.id());
      String existing = gamepad ? b.gamepad() : b.keyboard();
      if (existing.equalsIgnoreCase(normalized)) {
        return Optional.of(other.id());
      }
    }
    return Optional.empty();
  }

  public GlyphProvider glyphs() {
    return glyphProvider;
  }

  public String promptFor(String actionId) {
    GlyphStyle style = settings.get(PlatformSettings.INPUT_GLYPH_STYLE);
    return glyphProvider.glyphFor(binding(actionId), lastUsedDevice, style);
  }

  public InputDeviceType lastUsedDevice() {
    return lastUsedDevice;
  }

  public boolean isCursorHidden() {
    return cursorHidden;
  }

  public boolean mouseMovedThisFrame() {
    return mouseMovedThisFrame;
  }

  /** Programmatically injects an active action (for deterministic unit/UI testing). */
  public void setSyntheticActionHeld(String actionId, boolean held, InputDeviceType device) {
    if (held) {
      syntheticPressedActions.add(actionId);
      switchDevice(device);
    } else {
      syntheticPressedActions.remove(actionId);
    }
  }

  /** Polls devices and updates action states + repeat timers once per frame. */
  public void update(float deltaSeconds, InputContext activeContext) {
    prevHeldActions.clear();
    prevHeldActions.addAll(heldActions);
    heldActions.clear();
    repeatedActions.clear();
    mouseMovedThisFrame = false;

    // Pause gameplay input while the Steam overlay is open.
    if (platformServices.isOverlayActive() && activeContext == InputContext.GAMEPLAY) {
      resetRepeatTimers();
      return;
    }

    pollMouseMovement();
    List<Controller> activeControllers = collectDeduplicatedControllers();
    float deadzone = settings.get(PlatformSettings.INPUT_DEADZONE);

    for (InputActions.ActionDefinition def : actions.values()) {
      boolean pressed = syntheticPressedActions.contains(def.id());
      InputBinding bind = binding(def.id());

      if (!pressed && Gdx.input != null && isKeyboardTokenPressed(bind.keyboard())) {
        pressed = true;
        switchDevice(InputDeviceType.KEYBOARD_MOUSE);
      }
      if (!pressed && !activeControllers.isEmpty() && bind.hasGamepad()) {
        for (Controller controller : activeControllers) {
          if (isGamepadTokenPressed(controller, bind.gamepad(), deadzone)) {
            pressed = true;
            switchDevice(resolveGamepadDeviceType(controller));
            break;
          }
        }
      }

      if (pressed) {
        heldActions.add(def.id());
      }
      if (repeatTimers.get(def.id()).update(pressed, deltaSeconds)) {
        repeatedActions.add(def.id());
      }
    }
  }

  public boolean isHeld(String actionId) {
    return heldActions.contains(actionId);
  }

  public boolean isJustPressed(String actionId) {
    return heldActions.contains(actionId) && !prevHeldActions.contains(actionId);
  }

  /** True on initial press and on each subsequent hold-to-repeat tick. */
  public boolean isRepeated(String actionId) {
    return repeatedActions.contains(actionId);
  }

  public void switchDevice(InputDeviceType next) {
    Objects.requireNonNull(next, "next");
    if (lastUsedDevice != next) {
      InputDeviceType prev = lastUsedDevice;
      lastUsedDevice = next;
      updateCursorVisibility();
      if (eventBus != null) {
        eventBus.publish(new InputDeviceChangedEvent(prev, next));
      }
    }
  }

  private void updateCursorVisibility() {
    boolean shouldHide =
        lastUsedDevice.isGamepad() && settings.get(PlatformSettings.INPUT_HIDE_CURSOR_ON_GAMEPAD);
    if (cursorHidden != shouldHide) {
      cursorHidden = shouldHide;
      if (Gdx.input != null) {
        Gdx.input.setCursorCatched(false);
      }
    }
  }

  private void pollMouseMovement() {
    if (Gdx.input == null) {
      return;
    }
    int mx = Gdx.input.getX();
    int my = Gdx.input.getY();
    if (lastMouseX != Integer.MIN_VALUE && (mx != lastMouseX || my != lastMouseY)) {
      mouseMovedThisFrame = true;
      switchDevice(InputDeviceType.KEYBOARD_MOUSE);
    }
    lastMouseX = mx;
    lastMouseY = my;
  }

  private List<Controller> collectDeduplicatedControllers() {
    if (!controllersAttached || Gdx.app == null) {
      return List.of();
    }
    var raw = Controllers.getControllers();
    if (raw == null || raw.isEmpty()) {
      return List.of();
    }
    List<String> names = new ArrayList<>(raw.size);
    for (int i = 0; i < raw.size; i++) {
      names.add(raw.get(i).getName());
    }
    List<Controller> filtered = new ArrayList<>(raw.size);
    boolean steam = platformServices.isSteamRunning();
    for (int i = 0; i < raw.size; i++) {
      Controller c = raw.get(i);
      if (!ControllerDeduplicator.shouldSuppressDuplicate(c.getName(), names, steam)) {
        filtered.add(c);
      }
    }
    return filtered;
  }

  private InputDeviceType resolveGamepadDeviceType(Controller controller) {
    if (platformServices.isSteamDeck()) {
      return InputDeviceType.STEAM_DECK;
    }
    Optional<String> hint = platformServices.activeControllerTypeHint();
    if (hint.isPresent()) {
      InputDeviceType fromHint = ControllerDeduplicator.fromSteamHint(hint.get());
      if (fromHint != InputDeviceType.GENERIC_GAMEPAD) {
        return fromHint;
      }
    }
    return ControllerDeduplicator.detectDeviceTypeFromName(controller.getName());
  }

  private void resetRepeatTimers() {
    heldActions.clear();
    repeatedActions.clear();
    for (RepeatTimer timer : repeatTimers.values()) {
      timer.reset();
    }
  }

  private SettingDefinition<InputBinding> requireBindingSetting(String actionId) {
    SettingDefinition<InputBinding> def = bindingSettings.get(actionId);
    if (def == null) {
      throw new IllegalArgumentException("Unknown input action: " + actionId);
    }
    return def;
  }

  public static boolean isKeyboardTokenPressed(String token) {
    if (token == null || token.isBlank() || Gdx.input == null) {
      return false;
    }
    int keycode = parseKeycode(token);
    return keycode >= 0 && Gdx.input.isKeyPressed(keycode);
  }

  public static int parseKeycode(String token) {
    if (token == null || token.isBlank()) {
      return -1;
    }
    return switch (token.trim().toUpperCase(Locale.ROOT)) {
      case "ENTER" -> Input.Keys.ENTER;
      case "ESCAPE", "ESC" -> Input.Keys.ESCAPE;
      case "SPACE" -> Input.Keys.SPACE;
      case "UP" -> Input.Keys.UP;
      case "DOWN" -> Input.Keys.DOWN;
      case "LEFT" -> Input.Keys.LEFT;
      case "RIGHT" -> Input.Keys.RIGHT;
      case "TAB" -> Input.Keys.TAB;
      case "BACKSPACE" -> Input.Keys.BACKSPACE;
      default -> Input.Keys.valueOf(token.trim().toUpperCase(Locale.ROOT));
    };
  }

  private static boolean isGamepadTokenPressed(
      Controller controller, String token, float deadzone) {
    ControllerMapping m = controller.getMapping();
    if (m == null) {
      return false;
    }
    return switch (token.trim().toUpperCase(Locale.ROOT)) {
      case "A" -> controller.getButton(m.buttonA);
      case "B" -> controller.getButton(m.buttonB);
      case "X" -> controller.getButton(m.buttonX);
      case "Y" -> controller.getButton(m.buttonY);
      case "LB" -> controller.getButton(m.buttonL1);
      case "RB" -> controller.getButton(m.buttonR1);
      case "START" -> controller.getButton(m.buttonStart);
      case "BACK" -> controller.getButton(m.buttonBack);
      case "DPAD_UP" ->
          controller.getButton(m.buttonDpadUp) || controller.getAxis(m.axisLeftY) < -deadzone;
      case "DPAD_DOWN" ->
          controller.getButton(m.buttonDpadDown) || controller.getAxis(m.axisLeftY) > deadzone;
      case "DPAD_LEFT" ->
          controller.getButton(m.buttonDpadLeft) || controller.getAxis(m.axisLeftX) < -deadzone;
      case "DPAD_RIGHT" ->
          controller.getButton(m.buttonDpadRight) || controller.getAxis(m.axisLeftX) > deadzone;
      default -> false;
    };
  }
}
