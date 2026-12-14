package com.longdudegames.platform.core.save;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Immutable in-memory representation of a save file, holding typed sections plus any unrecognized
 * sections preserved verbatim for forward/mod compatibility.
 */
public final class SaveDocument {
  private final SaveMetadata metadata;
  private final Map<String, Object> sections;
  private final Map<String, RawSection> unknownSections;

  public SaveDocument(
      SaveMetadata metadata,
      Map<String, Object> sections,
      Map<String, RawSection> unknownSections) {
    this.metadata = Objects.requireNonNull(metadata, "metadata");
    this.sections =
        sections == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(sections));
    this.unknownSections =
        unknownSections == null
            ? Map.of()
            : Collections.unmodifiableMap(deepCopyRaw(unknownSections));
  }

  public static Builder builder(SaveMetadata metadata) {
    return new Builder(metadata);
  }

  public SaveMetadata metadata() {
    return metadata;
  }

  public SaveDocument withMetadata(SaveMetadata updated) {
    return new SaveDocument(updated, sections, unknownSections);
  }

  public <T> T section(SaveSection<T> definition) {
    Objects.requireNonNull(definition, "definition");
    Object value = sections.get(definition.id());
    if (value == null) {
      throw new NoSuchElementException("SaveDocument has no section '" + definition.id() + "'");
    }
    return definition.dataType().cast(value);
  }

  public boolean hasSection(SaveSection<?> definition) {
    Objects.requireNonNull(definition, "definition");
    return sections.containsKey(definition.id());
  }

  public Map<String, Object> sections() {
    return sections;
  }

  public Map<String, RawSection> unknownSections() {
    return unknownSections;
  }

  public Builder toBuilder() {
    Builder builder = new Builder(metadata);
    builder.sections.putAll(sections);
    builder.unknownSections.putAll(deepCopyRaw(unknownSections));
    return builder;
  }

  private static Map<String, RawSection> deepCopyRaw(Map<String, RawSection> source) {
    Map<String, RawSection> copy = new LinkedHashMap<>();
    for (Map.Entry<String, RawSection> entry : source.entrySet()) {
      RawSection raw = entry.getValue();
      copy.put(entry.getKey(), new RawSection(raw.version(), raw.data().deepCopy()));
    }
    return copy;
  }

  /** Preserved raw section belonging to an unloaded mod or unknown subsystem. */
  public record RawSection(int version, JsonNode data) {
    public RawSection {
      if (version < 1) {
        throw new IllegalArgumentException("RawSection version must be >= 1");
      }
      Objects.requireNonNull(data, "data");
    }
  }

  public static final class Builder {
    private SaveMetadata metadata;
    private final Map<String, Object> sections = new LinkedHashMap<>();
    private final Map<String, RawSection> unknownSections = new LinkedHashMap<>();

    Builder(SaveMetadata metadata) {
      this.metadata = Objects.requireNonNull(metadata, "metadata");
    }

    public Builder metadata(SaveMetadata metadata) {
      this.metadata = Objects.requireNonNull(metadata, "metadata");
      return this;
    }

    public <T> Builder section(SaveSection<T> definition, T value) {
      Objects.requireNonNull(definition, "definition");
      Objects.requireNonNull(value, "value");
      if (!definition.dataType().isInstance(value)) {
        throw new IllegalArgumentException(
            "Section '" + definition.id() + "' expects " + definition.dataType().getName());
      }
      sections.put(definition.id(), value);
      return this;
    }

    public Builder unknownSection(String id, RawSection rawSection) {
      if (id == null || id.isBlank()) {
        throw new IllegalArgumentException("Unknown section id must not be blank");
      }
      Objects.requireNonNull(rawSection, "rawSection");
      unknownSections.put(id, new RawSection(rawSection.version(), rawSection.data().deepCopy()));
      return this;
    }

    public SaveDocument build() {
      return new SaveDocument(metadata, sections, unknownSections);
    }
  }
}
