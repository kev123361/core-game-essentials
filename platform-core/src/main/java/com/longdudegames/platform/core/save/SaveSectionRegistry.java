package com.longdudegames.platform.core.save;

import com.longdudegames.platform.core.Service;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Registry of {@link SaveSection} definitions owned by the platform, game, or mods. */
public final class SaveSectionRegistry implements Service {
  private final Map<String, SaveSection<?>> sections = new LinkedHashMap<>();

  public <T> void register(SaveSection<T> section) {
    Objects.requireNonNull(section, "section");
    if (sections.containsKey(section.id())) {
      throw new IllegalStateException("Duplicate save section: " + section.id());
    }
    sections.put(section.id(), section);
  }

  public Optional<SaveSection<?>> find(String id) {
    Objects.requireNonNull(id, "id");
    return Optional.ofNullable(sections.get(id));
  }

  public Collection<SaveSection<?>> all() {
    return Collections.unmodifiableCollection(sections.values());
  }
}
