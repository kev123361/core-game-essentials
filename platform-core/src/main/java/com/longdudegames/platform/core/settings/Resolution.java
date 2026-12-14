package com.longdudegames.platform.core.settings;

/** Screen resolution in physical pixels. */
public record Resolution(int width, int height) {

  public static final int MIN_DIMENSION = 320;
  public static final int MAX_DIMENSION = 16384;

  public Resolution {
    if (width < MIN_DIMENSION
        || height < MIN_DIMENSION
        || width > MAX_DIMENSION
        || height > MAX_DIMENSION) {
      throw new IllegalArgumentException("Resolution out of range: " + width + "x" + height);
    }
  }

  public static Resolution parse(String raw) {
    if (raw == null || raw.isBlank()) {
      throw new IllegalArgumentException("Resolution string must not be blank");
    }
    String[] parts = raw.trim().toLowerCase(java.util.Locale.ROOT).split("x");
    if (parts.length != 2) {
      throw new IllegalArgumentException("Invalid resolution string: '" + raw + "'");
    }
    try {
      return new Resolution(Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim()));
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException("Invalid resolution string: '" + raw + "'", e);
    }
  }

  @Override
  public String toString() {
    return width + "x" + height;
  }
}
