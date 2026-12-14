package com.longdudegames.platform.core.settings;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Immutable snapshot of committed setting values used for reverting display changes. */
public final class SettingsSnapshot {
  private final Map<String, Object> values;

  public SettingsSnapshot(Map<String, Object> values) {
    Objects.requireNonNull(values, "values");
    this.values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
  }

  public Map<String, Object> values() {
    return values;
  }

  public <T> T get(SettingDefinition<T> definition) {
    Objects.requireNonNull(definition, "definition");
    Object value = values.get(definition.id());
    if (value == null) {
      return definition.defaultValue();
    }
    return definition.valueType().cast(value);
  }
}
