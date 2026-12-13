package com.longdudegames.platform.core.registry;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Namespaced content identifier in {@code namespace:path} form (e.g. {@code base:farm}, {@code
 * mymod:units/knight}).
 */
public record ResourceId(String namespace, String path) implements Comparable<ResourceId> {

  public static final String BASE_NAMESPACE = "base";

  private static final Pattern NAMESPACE_PATTERN = Pattern.compile("^[a-z0-9][a-z0-9_-]*$");
  private static final Pattern PATH_PATTERN = Pattern.compile("^[a-z0-9][a-z0-9_./-]*$");

  public ResourceId {
    Objects.requireNonNull(namespace, "namespace");
    Objects.requireNonNull(path, "path");
    if (!NAMESPACE_PATTERN.matcher(namespace).matches()) {
      throw new IllegalArgumentException("Invalid ResourceId namespace: '" + namespace + "'");
    }
    if (!isValidPath(path)) {
      throw new IllegalArgumentException("Invalid ResourceId path: '" + path + "'");
    }
  }

  public static ResourceId base(String path) {
    return new ResourceId(BASE_NAMESPACE, path);
  }

  @JsonCreator
  public static ResourceId parse(String raw) {
    Objects.requireNonNull(raw, "raw");
    int colon = raw.indexOf(':');
    if (colon <= 0 || colon == raw.length() - 1 || raw.indexOf(':', colon + 1) >= 0) {
      throw new IllegalArgumentException(
          "ResourceId must have 'namespace:path' form: '" + raw + "'");
    }
    return new ResourceId(raw.substring(0, colon), raw.substring(colon + 1));
  }

  private static boolean isValidPath(String path) {
    if (!PATH_PATTERN.matcher(path).matches()) {
      return false;
    }
    if (path.endsWith("/") || path.endsWith(".") || path.contains("//") || path.contains("..")) {
      return false;
    }
    return true;
  }

  @Override
  public int compareTo(ResourceId other) {
    int ns = this.namespace.compareTo(other.namespace);
    return ns != 0 ? ns : this.path.compareTo(other.path);
  }

  @JsonValue
  @Override
  public String toString() {
    return namespace + ":" + path;
  }
}
