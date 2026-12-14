package com.longdudegames.platform.core.save;

import com.longdudegames.platform.core.registry.Registry;
import com.longdudegames.platform.core.registry.ResourceId;
import java.util.Objects;

/** Placeholder describing a content {@link ResourceId} that was not found in a registry on load. */
public record MissingContent(ResourceId id, ResourceId registryId, String reason) {

  public MissingContent {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(registryId, "registryId");
    reason = reason == null || reason.isBlank() ? "Unregistered content id" : reason;
  }

  /**
   * Resolves {@code id} from {@code registry}, returning a {@link ResolvedContent.Missing}
   * placeholder instead of throwing if the content (for example from a removed mod) is absent.
   */
  public static <T> ResolvedContent<T> resolve(Registry<T> registry, ResourceId id) {
    Objects.requireNonNull(registry, "registry");
    Objects.requireNonNull(id, "id");
    return registry
        .get(id)
        .<ResolvedContent<T>>map(value -> new ResolvedContent.Present<>(id, value))
        .orElseGet(() ->
            new ResolvedContent.Missing<>(
                new MissingContent(id, registry.id(), "Not present in registry")));
  }

  /** Result of resolving a saved {@link ResourceId} against a runtime {@link Registry}. */
  public sealed interface ResolvedContent<T>
      permits ResolvedContent.Present, ResolvedContent.Missing {

    ResourceId id();

    boolean isPresent();

    record Present<T>(ResourceId id, T value) implements ResolvedContent<T> {
      public Present {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(value, "value");
      }

      @Override
      public boolean isPresent() {
        return true;
      }
    }

    record Missing<T>(MissingContent missing) implements ResolvedContent<T> {
      public Missing {
        Objects.requireNonNull(missing, "missing");
      }

      @Override
      public ResourceId id() {
        return missing.id();
      }

      @Override
      public boolean isPresent() {
        return false;
      }
    }
  }
}
