package com.longdudegames.platform.core.settings;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.longdudegames.platform.core.Service;
import com.longdudegames.platform.core.event.EventBus;
import com.longdudegames.platform.core.io.AtomicFileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Central store for declarative settings with validation/clamping, unknown-key preservation,
 * pending-edit sessions, debounced persistence, and explicit {@link #flush()} on shutdown.
 */
public final class SettingsStore implements Service {
  public static final Duration DEFAULT_DEBOUNCE = Duration.ofMillis(500);
  private static final Logger LOG = LoggerFactory.getLogger(SettingsStore.class);

  private final Path settingsFile;
  private final Clock clock;
  private final Duration debounceDuration;
  private final AtomicFileWriter writer;
  private final EventBus eventBus;
  private final ObjectMapper mapper;

  private final Map<String, SettingDefinition<?>> definitions = new LinkedHashMap<>();
  private final Map<String, Object> values = new LinkedHashMap<>();
  private final Map<String, JsonNode> unknownKeys = new LinkedHashMap<>();

  private boolean dirty;
  private Instant lastModifiedAt;

  public SettingsStore(Path settingsFile, Clock clock, EventBus eventBus) {
    this(settingsFile, clock, DEFAULT_DEBOUNCE, new AtomicFileWriter(), eventBus);
  }

  public SettingsStore(
      Path settingsFile,
      Clock clock,
      Duration debounceDuration,
      AtomicFileWriter writer,
      EventBus eventBus) {
    this.settingsFile = Objects.requireNonNull(settingsFile, "settingsFile");
    this.clock = Objects.requireNonNull(clock, "clock");
    this.debounceDuration = Objects.requireNonNull(debounceDuration, "debounceDuration");
    if (debounceDuration.isNegative()) {
      throw new IllegalArgumentException("debounceDuration must not be negative");
    }
    this.writer = Objects.requireNonNull(writer, "writer");
    this.eventBus = eventBus;
    this.mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
  }

  public <T> void register(SettingDefinition<T> definition) {
    Objects.requireNonNull(definition, "definition");
    if (definitions.containsKey(definition.id())) {
      throw new IllegalStateException("Duplicate setting definition: " + definition.id());
    }
    definitions.put(definition.id(), definition);
    values.put(definition.id(), definition.defaultValue());
  }

  public Collection<SettingDefinition<?>> definitions() {
    return Collections.unmodifiableCollection(definitions.values());
  }

  public List<String> categories(SettingVisibilityContext visibility) {
    Objects.requireNonNull(visibility, "visibility");
    Set<String> ordered = new LinkedHashSet<>();
    for (SettingDefinition<?> def : definitions.values()) {
      if (def.isVisible(visibility)) {
        ordered.add(def.category());
      }
    }
    return List.copyOf(ordered);
  }

  public List<SettingDefinition<?>> definitionsInCategory(
      String category, SettingVisibilityContext visibility) {
    Objects.requireNonNull(category, "category");
    Objects.requireNonNull(visibility, "visibility");
    List<SettingDefinition<?>> result = new ArrayList<>();
    for (SettingDefinition<?> def : definitions.values()) {
      if (def.category().equals(category) && def.isVisible(visibility)) {
        result.add(def);
      }
    }
    return Collections.unmodifiableList(result);
  }

  public <T> T get(SettingDefinition<T> definition) {
    requireRegistered(definition);
    Object value = values.get(definition.id());
    return definition.valueType().cast(value);
  }

  public <T> void set(SettingDefinition<T> definition, T value) {
    requireRegistered(definition);
    T sanitized = definition.sanitize(value);
    Object previous = values.get(definition.id());
    if (Objects.equals(previous, sanitized)) {
      return;
    }
    values.put(definition.id(), sanitized);
    definition.apply(sanitized);
    publishChange(definition.id(), previous, sanitized);
    markDirty();
  }

  public void resetCategory(String category) {
    Objects.requireNonNull(category, "category");
    for (SettingDefinition<?> def : definitions.values()) {
      if (def.category().equals(category)) {
        applyReset(def);
      }
    }
  }

  public void resetAll() {
    for (SettingDefinition<?> def : definitions.values()) {
      applyReset(def);
    }
  }

  private void applyReset(SettingDefinition<?> def) {
    Object previous = values.get(def.id());
    Object defaultVal = def.defaultValue();
    if (!Objects.equals(previous, defaultVal)) {
      values.put(def.id(), defaultVal);
      def.applyRaw(defaultVal);
      publishChange(def.id(), previous, defaultVal);
      markDirty();
    }
  }

  public SettingsSnapshot snapshot() {
    return new SettingsSnapshot(values);
  }

  /** Restores all registered settings from a previous {@link SettingsSnapshot}. */
  public void restore(SettingsSnapshot snapshot) {
    Objects.requireNonNull(snapshot, "snapshot");
    for (SettingDefinition<?> def : definitions.values()) {
      Object target = def.sanitizeRaw(snapshot.values().get(def.id()));
      Object previous = values.get(def.id());
      if (!Objects.equals(previous, target)) {
        values.put(def.id(), target);
        def.applyRaw(target);
        publishChange(def.id(), previous, target);
        markDirty();
      }
    }
  }

  /** Opens a pending-edit session for a settings UI screen. */
  public SettingsSession beginEdit() {
    return new SettingsSession(this, new LinkedHashMap<>(values));
  }

  /**
   * Loads settings from {@code settings.json}, falling back to {@code settings.json.bak} on
   * corruption, and finally to defaults. Preserves unknown JSON keys and applies all definitions.
   */
  public SettingsLoadResult load() {
    unknownKeys.clear();
    resetInMemoryToDefaults();

    Path backupFile = AtomicFileWriter.backupPathOf(settingsFile);
    boolean primaryExists = Files.exists(settingsFile);
    boolean backupExists = Files.exists(backupFile);

    if (!primaryExists && !backupExists) {
      applyAllDefinitions();
      return SettingsLoadResult.USED_DEFAULTS_NEW_FILE;
    }

    if (primaryExists) {
      ObjectNode root = tryParseObject(settingsFile);
      if (root != null) {
        populateFromJson(root);
        applyAllDefinitions();
        return SettingsLoadResult.LOADED_PRIMARY;
      }
      LOG.warn("Settings file '{}' is corrupt or unreadable; attempting backup.", settingsFile);
    }

    if (backupExists) {
      ObjectNode backupRoot = tryParseObject(backupFile);
      if (backupRoot != null) {
        populateFromJson(backupRoot);
        applyAllDefinitions();
        return SettingsLoadResult.RECOVERED_FROM_BACKUP;
      }
      LOG.warn("Settings backup '{}' is also corrupt; falling back to defaults.", backupFile);
    }

    applyAllDefinitions();
    return SettingsLoadResult.USED_DEFAULTS_CORRUPT;
  }

  /**
   * Persists pending changes once the debounce window has elapsed since the most recent edit.
   *
   * @return {@code true} if settings were written to disk on this tick
   */
  public boolean tick() throws IOException {
    if (!dirty || lastModifiedAt == null) {
      return false;
    }
    Duration elapsed = Duration.between(lastModifiedAt, clock.instant());
    if (elapsed.compareTo(debounceDuration) >= 0) {
      flush();
      return true;
    }
    return false;
  }

  /** Immediately writes pending changes to disk if dirty (intended for shutdown hooks). */
  public void flush() throws IOException {
    if (!dirty) {
      return;
    }
    saveNow();
  }

  /** Unconditionally writes the current settings (plus preserved unknown keys) to disk. */
  public void saveNow() throws IOException {
    ObjectNode root = mapper.createObjectNode();
    for (SettingDefinition<?> def : definitions.values()) {
      root.set(def.id(), def.writeToJson(values.get(def.id()), mapper));
    }
    for (Map.Entry<String, JsonNode> unknown : unknownKeys.entrySet()) {
      if (!root.has(unknown.getKey())) {
        root.set(unknown.getKey(), unknown.getValue().deepCopy());
      }
    }
    byte[] bytes = mapper.writeValueAsBytes(root);
    writer.write(settingsFile, bytes);
    dirty = false;
    lastModifiedAt = null;
  }

  public boolean isDirty() {
    return dirty;
  }

  public Map<String, JsonNode> unknownKeys() {
    return Collections.unmodifiableMap(unknownKeys);
  }

  private void resetInMemoryToDefaults() {
    for (SettingDefinition<?> def : definitions.values()) {
      values.put(def.id(), def.defaultValue());
    }
    dirty = false;
    lastModifiedAt = null;
  }

  private void populateFromJson(ObjectNode root) {
    for (Map.Entry<String, JsonNode> entry : root.properties()) {
      String key = entry.getKey();
      JsonNode node = entry.getValue();
      SettingDefinition<?> def = definitions.get(key);
      if (def != null) {
        values.put(key, def.readFromJson(node, mapper));
      } else {
        unknownKeys.put(key, node.deepCopy());
      }
    }
  }

  private void applyAllDefinitions() {
    for (SettingDefinition<?> def : definitions.values()) {
      def.applyRaw(values.get(def.id()));
    }
  }

  private ObjectNode tryParseObject(Path file) {
    try {
      byte[] raw = Files.readAllBytes(file);
      JsonNode tree = mapper.readTree(raw);
      if (tree != null && tree.isObject()) {
        return (ObjectNode) tree;
      }
      return null;
    } catch (Exception e) {
      return null;
    }
  }

  private void publishChange(String id, Object oldValue, Object newValue) {
    if (eventBus != null) {
      eventBus.publish(new SettingChangedEvent(id, oldValue, newValue));
    }
  }

  private void markDirty() {
    dirty = true;
    lastModifiedAt = clock.instant();
  }

  private void requireRegistered(SettingDefinition<?> definition) {
    Objects.requireNonNull(definition, "definition");
    if (!definitions.containsKey(definition.id())) {
      throw new NoSuchElementException("Setting not registered: " + definition.id());
    }
  }

  SettingsSnapshot commitPending(Map<String, Object> pendingValues) {
    SettingsSnapshot previousSnapshot = snapshot();
    for (SettingDefinition<?> def : definitions.values()) {
      Object next = def.sanitizeRaw(pendingValues.get(def.id()));
      Object prev = values.get(def.id());
      if (!Objects.equals(prev, next)) {
        values.put(def.id(), next);
        def.applyRaw(next);
        publishChange(def.id(), prev, next);
        markDirty();
      }
    }
    return previousSnapshot;
  }

  /** Pending-edit buffer for settings UI screens supporting preview, reset, commit, and discard. */
  public static final class SettingsSession {
    private final SettingsStore store;
    private final Map<String, Object> pending;
    private boolean closed;

    SettingsSession(SettingsStore store, Map<String, Object> pending) {
      this.store = store;
      this.pending = pending;
    }

    public <T> T get(SettingDefinition<T> definition) {
      ensureOpen();
      store.requireRegistered(definition);
      return definition.valueType().cast(pending.get(definition.id()));
    }

    public <T> void set(SettingDefinition<T> definition, T value) {
      ensureOpen();
      store.requireRegistered(definition);
      pending.put(definition.id(), definition.sanitize(value));
    }

    public void resetCategory(String category) {
      ensureOpen();
      Objects.requireNonNull(category, "category");
      for (SettingDefinition<?> def : store.definitions.values()) {
        if (def.category().equals(category)) {
          pending.put(def.id(), def.defaultValue());
        }
      }
    }

    public void resetAll() {
      ensureOpen();
      for (SettingDefinition<?> def : store.definitions.values()) {
        pending.put(def.id(), def.defaultValue());
      }
    }

    public boolean hasUnsavedChanges() {
      ensureOpen();
      for (SettingDefinition<?> def : store.definitions.values()) {
        if (!Objects.equals(store.values.get(def.id()), pending.get(def.id()))) {
          return true;
        }
      }
      return false;
    }

    public boolean hasConfirmRequiredChanges() {
      ensureOpen();
      for (SettingDefinition<?> def : store.definitions.values()) {
        if (def.requiresConfirm()
            && !Objects.equals(store.values.get(def.id()), pending.get(def.id()))) {
          return true;
        }
      }
      return false;
    }

    /**
     * Commits pending values to the store and returns a snapshot of the previous committed values
     * (used to drive {@link DisplayChangeConfirmation} when confirm-required settings changed).
     */
    public SettingsSnapshot commit() {
      ensureOpen();
      closed = true;
      return store.commitPending(pending);
    }

    public void discard() {
      closed = true;
    }

    private void ensureOpen() {
      if (closed) {
        throw new IllegalStateException("SettingsSession is already closed");
      }
    }
  }
}
