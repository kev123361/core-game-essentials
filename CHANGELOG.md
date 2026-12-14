# Changelog

All notable changes to **Core Game Essentials** are documented in this file.
Versioning follows [SemVer](https://semver.org/). Prior to `1.0.0`, minor releases may introduce breaking API changes.

## [0.1.0-SNAPSHOT] — 2026-12-14

Initial platform implementation covering phases P0 through P11:

### `platform-core`
- Core wiring: `GameModule`, `PlatformContext`, `Service`, `ServiceRegistry`, `QueuedMainThreadExecutor`, `EventBus`, `UserDataPaths` (Windows `%LOCALAPPDATA%`/`%APPDATA%`, Linux XDG, `--data-dir`), `OperatingSystem`.
- Deterministic serializable RNG: `SplitMix64` + `GameRandom` (`xoshiro256**`, isolated named sub-streams, Jackson `Snapshot`).
- Mod-ready content registries: `ResourceId`, `RegistryKey`, freezable `Registry<T>`, `Registries`, `MissingContent`.
- English string table (`Strings` + `strings_en.properties`) with `!key!` missing-key fallback.
- Crash-safe `AtomicFileWriter` (`.tmp` + `fsync`, rolling `.bak`, Windows `AccessDeniedException` backoff retries, Linux parent directory `fsync`).
- Declarative settings: `SettingDefinition`, `PlatformSettings` (with Steam Deck visibility rules), `SettingsStore` (pending/commit sessions, clamping, unknown-key retention, backup recovery, 500ms debounce, `flush()`), `DisplayChangeConfirmation` (15s revert), `SettingsBootstrap`.
- Save system: `SaveCodec` (`CGE1 sha256:` framing, gzip/plain magic-byte autodetection, full-stream gzip CRC verification), `SaveSection` + `SectionMigration` chains, `SaveDocument` (unknown-section preservation), `ProfileStore`, `SlotStore` (drift-detecting self-rebuilding `.meta.json` headers), coalescing `SaveQueue` with shutdown `drain(timeout)`, golden v1 fixtures.
- `PlatformServices`, `NoopPlatformServices`, `Achievements`, `CloudStorage`.

### `platform-gdx`
- `PlatformApplication` lifecycle, `ScreenManager` (stack, transparent modal layer, `ScreenTransition`), `AssetService`, `LoadingScreen`.
- `DisplayService` + `GdxDisplayBackend` (windowed, undecorated borderless, fullscreen, Gamescope/Deck override, UI scaling).
- `AudioService` (Master/Music/SFX/UI buses, perceptual curve, live loop/music updates, focus mute) + `MusicPlayer` (crossfade, playlists).
- `InputService` (actions, contexts, persisted rebinding, conflict detection, `ControllerDeduplicator`, `GlyphProvider`, `RepeatTimer`, mouse-move-only hover).
- Pure geometry `FocusNavigator` + `FocusScope`, `PlatformSkin` (bundled Liberation Sans FreeType fonts sized for Steam Deck legibility), controller-first widgets, and reusable screens (`TitleScreen`, `SettingsScreen`, `LoadGameScreen`, `PauseScreen`, `CreditsScreen`, `RecoveryErrorScreen`, `ControllerDisconnectedScreen`).

### `platform-desktop`, `platform-steam`, `platform-testkit`, `sample-game`
- `DesktopBootstrap` split pre-window boot, `DesktopLogging`, `CrashHandler` (LWJGL `tinyfd`), Linux `SIGTERM` shutdown-flush test.
- `SteamPlatformServices` (`steamworks4j` Path A adapter, `BundledSteamLibraryLoader`, `SteamInputTypeMapper`, `SteamAchievements`, floating keyboard, overlay tracking).
- `sample-game` interactive showcase with Construo Linux x64 / Windows x64 jlink packaging, SteamPipe VDF templates, CI LWJGL3 `xvfb-run` smoke test, and `docs/integration-guide.md` + `docs/steam-setup.md`.
