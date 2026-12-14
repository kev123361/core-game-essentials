# Core Game Essentials

A reusable Java 21 + libGDX foundation for desktop Steam games with full controller support, built by **Long Dude Games**.

## Scope

Core Game Essentials provides the shared non-gameplay plumbing every game needs:

- **Save system** — versioned envelopes, schema migrations, atomic writes with backup recovery, profile/slot/autosave stores, deterministic serializable RNG
- **Settings** — declarative schema, audio/display/input/accessibility settings, display-change confirmation with automatic revert
- **Controller-first UI** — action-based input, last-used device tracking, button glyphs, Scene2D focus navigation, title/settings/load/pause screens
- **Steam integration** — optional Steamworks adapter, controller detection, Steam Deck ergonomics, Auto-Cloud-ready save paths
- **Mod-ready registries** — namespaced `ResourceId` registries and mod metadata tracking in saves

Target platforms: **Windows x64** and **Linux x64 (Steam Deck)**. English only for v0.1.

## Modules

| Module | Purpose |
|---|---|
| `platform-core` | Pure Java 21 core (no libGDX or Steam imports): saves, settings, RNG, registries, events, strings |
| `platform-gdx` | libGDX adapter: application shell, screens, display, audio buses, input, focus navigation, widgets |
| `platform-desktop` | LWJGL3 desktop bootstrap (pre-window settings/Steam init, window configuration, crash dialog, logging) |
| `platform-steam` | Optional Steamworks adapter via `steamworks4j` |
| `platform-testkit` | Test fakes and helpers (fake clock, in-memory FS, mocked GL20 helpers) |
| `sample-game:core` / `sample-game:desktop` | Minimal demo game exercising the platform (not published) |

## Requirements

- **JDK 21** (LTS)

## Building & Running

```bash
# Compile, format-check (Spotless), and run all tests
./gradlew check

# Auto-format Java sources
./gradlew spotlessApply

# Launch the sample game window
./gradlew :sample-game:desktop:run

# Build self-contained native distributions (bundled JRE via Construo + jlink)
./gradlew :sample-game:desktop:packageLinuxX64 :sample-game:desktop:packageWinX64
```

## Consuming from a Game

### Local development (Gradle composite build)

In your game's `settings.gradle.kts`:

```kotlin
includeBuild("../core-game-essentials")
```

Then depend on modules using their Maven coordinates:

```kotlin
implementation("com.github.kev123361.core-game-essentials:platform-gdx:0.1.0-SNAPSHOT")
implementation("com.github.kev123361.core-game-essentials:platform-desktop:0.1.0-SNAPSHOT")
```

### Pinned releases (JitPack)

Add the JitPack repository and pin a tagged release `v0.x.y`:

```kotlin
repositories {
    maven("https://jitpack.io")
}

dependencies {
    implementation("com.github.kev123361.core-game-essentials:platform-gdx:v0.1.0")
    implementation("com.github.kev123361.core-game-essentials:platform-desktop:v0.1.0")
}
```

## Documentation

- [Integration Guide](docs/integration-guide.md) — wiring `GameModule`, settings, versioned save sections, title screens, and desktop launch
- [Steamworks & Auto-Cloud Setup](docs/steam-setup.md) — App ID setup, Auto-Cloud root configuration, Steam Deck ergonomics, and controller guidelines
- [SteamPipe Packaging Templates](packaging/steam/README.md) — VDF build/depot scripts for Windows and Linux
- [Changelog](CHANGELOG.md)

## License

Licensed under the [Apache License 2.0](LICENSE).
