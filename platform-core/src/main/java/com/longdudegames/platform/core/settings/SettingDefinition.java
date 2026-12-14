package com.longdudegames.platform.core.settings;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * Declarative definition of a single setting. Used both for persistence/validation in {@link
 * SettingsStore} and for automatic settings UI generation.
 */
public final class SettingDefinition<T> {
  private final String id;
  private final SettingType type;
  private final Class<T> valueType;
  private final T defaultValue;
  private final String category;
  private final String labelKey;
  private final String descriptionKey;
  private final boolean requiresConfirm;
  private final boolean requiresRestart;
  private final Predicate<SettingVisibilityContext> visibleWhen;
  private final UnaryOperator<T> sanitizer;
  private final Consumer<T> onApply;
  private final Number min;
  private final Number max;
  private final Number step;
  private final List<T> choices;

  private SettingDefinition(Builder<T> builder) {
    this.id = builder.id;
    this.type = builder.type;
    this.valueType = builder.valueType;
    this.defaultValue = Objects.requireNonNull(builder.defaultValue, "defaultValue for " + id);
    this.category = Objects.requireNonNull(builder.category, "category for " + id);
    this.labelKey = builder.labelKey != null ? builder.labelKey : "settings." + id;
    this.descriptionKey = builder.descriptionKey;
    this.requiresConfirm = builder.requiresConfirm;
    this.requiresRestart = builder.requiresRestart;
    this.visibleWhen = builder.visibleWhen;
    this.sanitizer = builder.sanitizer;
    this.onApply = builder.onApply;
    this.min = builder.min;
    this.max = builder.max;
    this.step = builder.step;
    this.choices =
        builder.choices == null ? List.of() : Collections.unmodifiableList(builder.choices);
  }

  public static Builder<Boolean> boolSetting(String id) {
    return new Builder<>(id, SettingType.BOOLEAN, Boolean.class);
  }

  public static IntBuilder intSetting(String id) {
    return new IntBuilder(id);
  }

  public static FloatBuilder floatSetting(String id) {
    return new FloatBuilder(id);
  }

  public static <E extends Enum<E>> Builder<E> enumSetting(String id, Class<E> enumClass) {
    Objects.requireNonNull(enumClass, "enumClass");
    Builder<E> builder = new Builder<>(id, SettingType.ENUM, enumClass);
    builder.choices = Arrays.asList(enumClass.getEnumConstants());
    return builder;
  }

  public static Builder<String> stringSetting(String id) {
    return new Builder<>(id, SettingType.STRING, String.class);
  }

  public static Builder<Resolution> resolutionSetting(String id) {
    return new Builder<>(id, SettingType.RESOLUTION, Resolution.class);
  }

  public static Builder<InputBinding> bindingSetting(String id) {
    return new Builder<>(id, SettingType.BINDING, InputBinding.class);
  }

  public String id() {
    return id;
  }

  public SettingType type() {
    return type;
  }

  public Class<T> valueType() {
    return valueType;
  }

  public T defaultValue() {
    return defaultValue;
  }

  public String category() {
    return category;
  }

  public String labelKey() {
    return labelKey;
  }

  public String descriptionKey() {
    return descriptionKey;
  }

  public boolean requiresConfirm() {
    return requiresConfirm;
  }

  public boolean requiresRestart() {
    return requiresRestart;
  }

  public boolean isVisible(SettingVisibilityContext context) {
    Objects.requireNonNull(context, "context");
    return visibleWhen.test(context);
  }

  public Number min() {
    return min;
  }

  public Number max() {
    return max;
  }

  public Number step() {
    return step;
  }

  public List<T> choices() {
    return choices;
  }

  /** Validates and clamps {@code candidate}, falling back to {@link #defaultValue()} if invalid. */
  public T sanitize(T candidate) {
    if (candidate == null) {
      return defaultValue;
    }
    T sanitized = sanitizer.apply(candidate);
    return sanitized == null ? defaultValue : sanitized;
  }

  /** Invokes the {@code onApply} hook if present. */
  public void apply(T value) {
    if (onApply != null) {
      onApply.accept(value);
    }
  }

  @SuppressWarnings("unchecked")
  void applyRaw(Object value) {
    apply((T) value);
  }

  @SuppressWarnings("unchecked")
  T sanitizeRaw(Object candidate) {
    if (!valueType.isInstance(candidate)) {
      return defaultValue;
    }
    return sanitize((T) candidate);
  }

  /**
   * Deserializes and sanitizes a JSON value, returning {@link #defaultValue()} on type mismatch.
   */
  @SuppressWarnings("unchecked")
  public T readFromJson(JsonNode node, ObjectMapper mapper) {
    if (node == null || node.isNull()) {
      return defaultValue;
    }
    try {
      T parsed =
          switch (type) {
            case BOOLEAN -> node.isBoolean() ? (T) Boolean.valueOf(node.booleanValue()) : null;
            case INT -> node.isIntegralNumber() ? (T) Integer.valueOf(node.intValue()) : null;
            case FLOAT -> {
              if (!node.isNumber()) {
                yield null;
              }
              float f = node.floatValue();
              yield Float.isFinite(f) ? (T) Float.valueOf(f) : null;
            }
            case STRING -> node.isTextual() ? (T) node.textValue() : null;
            case ENUM -> parseEnum(node);
            case RESOLUTION -> (T) parseResolution(node, mapper);
            case BINDING ->
                node.isObject() ? (T) mapper.treeToValue(node, InputBinding.class) : null;
          };
      return sanitize(parsed);
    } catch (Exception e) {
      return defaultValue;
    }
  }

  public JsonNode writeToJson(Object value, ObjectMapper mapper) {
    return mapper.valueToTree(value);
  }

  @SuppressWarnings({"unchecked", "rawtypes"})
  private T parseEnum(JsonNode node) {
    if (!node.isTextual()) {
      return null;
    }
    String raw = node.textValue().trim();
    Class<? extends Enum> enumClass = (Class<? extends Enum>) valueType;
    for (Enum<?> constant : enumClass.getEnumConstants()) {
      if (constant.name().equalsIgnoreCase(raw)) {
        return (T) constant;
      }
    }
    return null;
  }

  private Resolution parseResolution(JsonNode node, ObjectMapper mapper) throws Exception {
    if (node.isTextual()) {
      return Resolution.parse(node.textValue());
    }
    if (node.isObject() && node.has("width") && node.has("height")) {
      JsonNode w = node.get("width");
      JsonNode h = node.get("height");
      if (w.isIntegralNumber() && h.isIntegralNumber()) {
        return new Resolution(w.intValue(), h.intValue());
      }
    }
    return null;
  }

  public static class Builder<T> {
    private final String id;
    private final SettingType type;
    private final Class<T> valueType;
    private T defaultValue;
    private String category;
    private String labelKey;
    private String descriptionKey;
    private boolean requiresConfirm;
    private boolean requiresRestart;
    private Predicate<SettingVisibilityContext> visibleWhen = ctx -> true;
    private UnaryOperator<T> sanitizer = UnaryOperator.identity();
    private Consumer<T> onApply;
    protected Number min;
    protected Number max;
    protected Number step;
    protected List<T> choices;

    Builder(String id, SettingType type, Class<T> valueType) {
      if (id == null || id.isBlank()) {
        throw new IllegalArgumentException("Setting id must not be blank");
      }
      this.id = id.trim().toLowerCase(Locale.ROOT);
      this.type = Objects.requireNonNull(type, "type");
      this.valueType = Objects.requireNonNull(valueType, "valueType");
    }

    public Builder<T> defaultValue(T defaultValue) {
      this.defaultValue = Objects.requireNonNull(defaultValue, "defaultValue");
      return this;
    }

    public Builder<T> category(String category) {
      if (category == null || category.isBlank()) {
        throw new IllegalArgumentException("Setting category must not be blank");
      }
      this.category = category;
      return this;
    }

    public Builder<T> labelKey(String labelKey) {
      this.labelKey = Objects.requireNonNull(labelKey, "labelKey");
      return this;
    }

    public Builder<T> descriptionKey(String descriptionKey) {
      this.descriptionKey = descriptionKey;
      return this;
    }

    public Builder<T> requiresConfirm(boolean requiresConfirm) {
      this.requiresConfirm = requiresConfirm;
      return this;
    }

    public Builder<T> requiresRestart(boolean requiresRestart) {
      this.requiresRestart = requiresRestart;
      return this;
    }

    public Builder<T> visibleWhen(Predicate<SettingVisibilityContext> visibleWhen) {
      this.visibleWhen = Objects.requireNonNull(visibleWhen, "visibleWhen");
      return this;
    }

    public Builder<T> sanitizer(UnaryOperator<T> sanitizer) {
      this.sanitizer = Objects.requireNonNull(sanitizer, "sanitizer");
      return this;
    }

    public Builder<T> onApply(Consumer<T> onApply) {
      this.onApply = Objects.requireNonNull(onApply, "onApply");
      return this;
    }

    public SettingDefinition<T> build() {
      return new SettingDefinition<>(this);
    }
  }

  public static final class IntBuilder extends Builder<Integer> {
    IntBuilder(String id) {
      super(id, SettingType.INT, Integer.class);
    }

    public IntBuilder range(int min, int max) {
      if (min > max) {
        throw new IllegalArgumentException("min (" + min + ") must be <= max (" + max + ")");
      }
      this.min = min;
      this.max = max;
      sanitizer(v -> Math.max(min, Math.min(max, v)));
      return this;
    }

    public IntBuilder step(int step) {
      if (step <= 0) {
        throw new IllegalArgumentException("step must be positive");
      }
      this.step = step;
      return this;
    }
  }

  public static final class FloatBuilder extends Builder<Float> {
    FloatBuilder(String id) {
      super(id, SettingType.FLOAT, Float.class);
    }

    public FloatBuilder range(float min, float max) {
      if (!Float.isFinite(min) || !Float.isFinite(max) || min > max) {
        throw new IllegalArgumentException("Invalid float range: [" + min + ", " + max + "]");
      }
      this.min = min;
      this.max = max;
      sanitizer(v -> !Float.isFinite(v) ? null : Math.max(min, Math.min(max, v)));
      return this;
    }

    public FloatBuilder step(float step) {
      if (!Float.isFinite(step) || step <= 0f) {
        throw new IllegalArgumentException("step must be positive");
      }
      this.step = step;
      return this;
    }
  }
}
