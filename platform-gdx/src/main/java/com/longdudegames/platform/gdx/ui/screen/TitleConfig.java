package com.longdudegames.platform.gdx.ui.screen;

import com.longdudegames.platform.core.PlatformContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Config-driven specification for {@link TitleScreen} so any game injects its own title & menu
 * entries.
 */
public final class TitleConfig {

  public record Entry(
      String labelKey, Predicate<PlatformContext> enabledWhen, Consumer<PlatformContext> action) {
    public Entry {
      if (labelKey == null || labelKey.isBlank()) {
        throw new IllegalArgumentException("labelKey must not be blank");
      }
      Objects.requireNonNull(enabledWhen, "enabledWhen");
      Objects.requireNonNull(action, "action");
    }
  }

  private final String title;
  private final String subtitle;
  private final String versionText;
  private final List<Entry> entries;
  private final boolean confirmQuitOnBack;

  private TitleConfig(Builder builder) {
    this.title = builder.title;
    this.subtitle = builder.subtitle;
    this.versionText = builder.versionText;
    this.entries = List.copyOf(builder.entries);
    this.confirmQuitOnBack = builder.confirmQuitOnBack;
  }

  public static Builder builder(String title) {
    return new Builder(title);
  }

  public String title() {
    return title;
  }

  public String subtitle() {
    return subtitle;
  }

  public String versionText() {
    return versionText;
  }

  public List<Entry> entries() {
    return entries;
  }

  public boolean confirmQuitOnBack() {
    return confirmQuitOnBack;
  }

  public static final class Builder {
    private final String title;
    private String subtitle = "";
    private String versionText = "";
    private final List<Entry> entries = new ArrayList<>();
    private boolean confirmQuitOnBack = true;

    Builder(String title) {
      this.title = Objects.requireNonNull(title, "title");
    }

    public Builder subtitle(String subtitle) {
      this.subtitle = subtitle == null ? "" : subtitle;
      return this;
    }

    public Builder versionText(String versionText) {
      this.versionText = versionText == null ? "" : versionText;
      return this;
    }

    public Builder entry(
        String labelKey, Predicate<PlatformContext> enabledWhen, Consumer<PlatformContext> action) {
      entries.add(new Entry(labelKey, enabledWhen, action));
      return this;
    }

    public Builder entry(String labelKey, Consumer<PlatformContext> action) {
      return entry(labelKey, ctx -> true, action);
    }

    public Builder confirmQuitOnBack(boolean confirm) {
      this.confirmQuitOnBack = confirm;
      return this;
    }

    public TitleConfig build() {
      return new TitleConfig(this);
    }
  }
}
