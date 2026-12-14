package com.longdudegames.platform.steam;

import com.codedisaster.steamworks.SteamLibraryLoader;
import com.longdudegames.platform.core.OperatingSystem;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Extracts and loads the Steamworks native libraries bundled inside {@code steamworks4j} for
 * Windows x64 and Linux x64 without requiring libGDX or LWJGL on {@code platform-steam}'s
 * classpath.
 */
public final class BundledSteamLibraryLoader implements SteamLibraryLoader {
  private static final Logger LOG = LoggerFactory.getLogger(BundledSteamLibraryLoader.class);

  private Path extractDir;

  @Override
  public boolean loadLibrary(String libraryName) {
    OperatingSystem os = OperatingSystem.detect();
    String resourceName = resolveResourceName(libraryName, os);
    if (resourceName == null) {
      LOG.warn("Unsupported OS {} for Steam native library '{}'", os, libraryName);
      return false;
    }

    try (InputStream stream = getClass().getClassLoader().getResourceAsStream(resourceName)) {
      if (stream == null) {
        LOG.warn("Bundled Steam native '{}' not found on classpath", resourceName);
        return false;
      }
      Path dir = ensureExtractDir();
      Path target = dir.resolve(resourceName);
      Files.copy(stream, target, StandardCopyOption.REPLACE_EXISTING);
      System.load(target.toAbsolutePath().toString());
      return true;
    } catch (Throwable t) {
      LOG.warn("Failed to load Steam native library '{}': {}", resourceName, t.getMessage());
      return false;
    }
  }

  static String resolveResourceName(String libraryName, OperatingSystem os) {
    if (libraryName == null || libraryName.isBlank()) {
      return null;
    }
    return switch (os) {
      case WINDOWS -> libraryName + "64.dll";
      case LINUX -> "lib" + libraryName + ".so";
      default -> null;
    };
  }

  private synchronized Path ensureExtractDir() throws IOException {
    if (extractDir == null) {
      extractDir = Files.createTempDirectory("cge-steamworks-");
      extractDir.toFile().deleteOnExit();
    }
    return extractDir;
  }
}
