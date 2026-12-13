package com.longdudegames.platform.core.i18n;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * String table backed by {@code strings_en.properties} (English-only in v0.1).
 *
 * <p>All UI text flows through string keys so localization can be added later without touching
 * screen code. Missing keys log a single warning and render as {@code !key!}.
 */
public final class Strings {
  public static final String DEFAULT_RESOURCE = "/strings_en.properties";
  private static final Logger LOG = LoggerFactory.getLogger(Strings.class);

  private final Map<String, String> entries = new LinkedHashMap<>();
  private final Set<String> loggedMissing = ConcurrentHashMap.newKeySet();

  public Strings() {}

  /** Loads the platform default {@value #DEFAULT_RESOURCE} from the classpath. */
  public static Strings loadDefault() {
    Strings strings = new Strings();
    strings.loadResource(DEFAULT_RESOURCE, Strings.class.getClassLoader());
    return strings;
  }

  /**
   * Loads UTF-8 {@code .properties} entries from a classpath resource, overriding any existing keys
   * with the same name.
   */
  public void loadResource(String resourcePath, ClassLoader classLoader) {
    Objects.requireNonNull(resourcePath, "resourcePath");
    Objects.requireNonNull(classLoader, "classLoader");
    String normalized = resourcePath.startsWith("/") ? resourcePath.substring(1) : resourcePath;
    try (InputStream stream = classLoader.getResourceAsStream(normalized)) {
      if (stream == null) {
        throw new IllegalArgumentException("Strings resource not found: " + resourcePath);
      }
      load(stream);
    } catch (IOException e) {
      throw new IllegalStateException("Failed to load strings resource: " + resourcePath, e);
    }
  }

  public void load(InputStream stream) throws IOException {
    Objects.requireNonNull(stream, "stream");
    Properties props = new Properties();
    try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
      props.load(reader);
    }
    for (String name : props.stringPropertyNames()) {
      entries.put(name, props.getProperty(name));
      loggedMissing.remove(name);
    }
  }

  public void put(String key, String value) {
    Objects.requireNonNull(key, "key");
    Objects.requireNonNull(value, "value");
    entries.put(key, value);
    loggedMissing.remove(key);
  }

  public void putAll(Map<String, String> overrides) {
    Objects.requireNonNull(overrides, "overrides");
    overrides.forEach(this::put);
  }

  public boolean has(String key) {
    Objects.requireNonNull(key, "key");
    return entries.containsKey(key);
  }

  public String get(String key) {
    Objects.requireNonNull(key, "key");
    String value = entries.get(key);
    if (value == null) {
      if (loggedMissing.add(key)) {
        LOG.warn("Missing string key: '{}'", key);
      }
      return "!" + key + "!";
    }
    return value;
  }

  public String format(String key, Object... args) {
    Objects.requireNonNull(key, "key");
    String template = entries.get(key);
    if (template == null) {
      return get(key);
    }
    MessageFormat fmt = new MessageFormat(template, Locale.ROOT);
    return fmt.format(args == null ? new Object[0] : args);
  }

  public Map<String, String> entries() {
    return Collections.unmodifiableMap(entries);
  }
}
