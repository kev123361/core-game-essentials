# Integration Guide — Using Core Game Essentials in Your Game

This guide shows how to build a game (such as **Hexalite**) on top of **Core Game Essentials** (Long Dude Games).

## 1. Adding Core Game Essentials to Your Gradle Build

### Option A: Local Development (Gradle Composite Build — Recommended)

Clone `core-game-essentials` alongside your game repo and include it in your game's `settings.gradle.kts`:

```kotlin
rootProject.name = "hexalite"

include("core", "desktop")
includeBuild("../core-game-essentials")
```

Then declare dependencies using the platform's Maven coordinates (Gradle automatically substitutes the local composite build):

```kotlin
// core/build.gradle.kts
dependencies {
    implementation("com.github.kev123361.core-game-essentials:platform-gdx:0.1.0-SNAPSHOT")
    testImplementation("com.github.kev123361.core-game-essentials:platform-testkit:0.1.0-SNAPSHOT")
}

// desktop/build.gradle.kts
dependencies {
    implementation(project(":core"))
    implementation("com.github.kev123361.core-game-essentials:platform-desktop:0.1.0-SNAPSHOT")
    // Optional: include Steamworks support
    implementation("com.github.kev123361.core-game-essentials:platform-steam:0.1.0-SNAPSHOT")
}
```

### Option B: Pinned Releases via JitPack

Add JitPack to your repositories and pin a release tag `v0.x.y`:

```kotlin
repositories {
    mavenCentral()
    maven("https://jitpack.io")
}

dependencies {
    implementation("com.github.kev123361.core-game-essentials:platform-gdx:v0.1.0")
    implementation("com.github.kev123361.core-game-essentials:platform-desktop:v0.1.0")
}
```

## 2. Implementing `GameModule`

Your game plugs into the platform by implementing `GameModule`:

```java
public final class HexaliteModule implements GameModule {
  @Override public String id() { return "hexalite"; }
  @Override public String displayName() { return "Hexalite"; }
  @Override public String version() { return "0.1.0"; }
  @Override public boolean compressSaves() { return true; }

  @Override
  public void register(PlatformContext ctx) {
    // 1. Register game-specific strings (overrides or extends platform defaults).
    ctx.strings().loadResource("/hexalite_en.properties", getClass().getClassLoader());

    // 2. Register game-specific settings (automatically appear in SettingsScreen!).
    ctx.services().get(SettingsStore.class).register(CONFIRM_END_TURN);

    // 3. Register custom input actions (persisted in settings & rebindable).
    ctx.services().get(InputService.class).registerAction(
        new InputActions.ActionDefinition(
            "game.end_turn", InputContext.GAMEPLAY, "input.action.end_turn",
            new InputBinding("SPACE", "Y")));

    // 4. Register typed save sections with schema versions and migrations.
    ctx.services().get(SaveSectionRegistry.class).register(RUN_SAVE_SECTION);

    // 5. Register mod-ready content registries (frozen automatically after register()).
    Registry<CardDef> cards = ctx.registries().create(CARDS_KEY);
    cards.register(ResourceId.base("farm"), new CardDef("Farm"));
  }
}
```

## 3. Adding a Custom Setting

```java
public static final SettingDefinition<Boolean> CONFIRM_END_TURN =
    SettingDefinition.boolSetting("gameplay.confirm_end_turn")
        .defaultValue(true)
        .category(SettingCategories.GAMEPLAY)
        .labelKey("settings.gameplay.confirm_end_turn")
        .build();
```

`SettingsScreen` generates the row automatically and handles pending edits, clamping, debounce, reset, and shutdown flushing.

## 4. Defining a Versioned Save Section & Migration Chain

```java
public static final SaveSection<RunState> RUN_SAVE_SECTION =
    SaveSection.builder("hexalite.run", RunState.class)
        .currentVersion(2)
        .defaultValue(RunState::initial)
        .migration(SectionMigration.step(1, node -> {
          // Mutate the Jackson ObjectNode in-place to upgrade v1 -> v2.
          node.put("influence", 0);
        }))
        .build();
```

- Embed `GameRandom.Snapshot` in your run record for deterministic save/reload.
- Resolve saved `ResourceId`s with `MissingContent.resolve(registry, id)` so removed mod content never crashes a run.
- Always enqueue runtime writes through `SaveQueue` (`saveQueue.enqueueSlot(slotStore, SlotId.AUTOSAVE, doc)`).

## 5. Customizing the Title Screen & Launching on Desktop

Build a `TitleConfig` (see `sample-game/core/.../SampleGameModule.java`) and launch via `DesktopBootstrap.bootAndLaunch(...)`:

```java
public final class HexaliteDesktopLauncher {
  public static void main(String[] args) {
    PlatformServices steam = new SteamPlatformServices(new SteamConfig(YOUR_APP_ID, true));
    DesktopBootstrap.bootAndLaunch(
        new HexaliteModule(), args, steam, HexaliteModule::createTitleScreen);
  }
}
```

`DesktopBootstrap` handles the required pre-window boot order:
1. OS user-data directory resolution (`--data-dir` override supported) + rolling file logging.
2. Global `CrashHandler` (crash log + LWJGL `tinyfd` dialog).
3. Pre-window display settings read via `SettingsBootstrap`.
4. `SteamAPI.restartAppIfNecessary` + `SteamAPI.init` **before** OpenGL window creation.
5. JVM `SIGTERM` shutdown hook flushing settings and draining `SaveQueue`.

## 6. Testing Without OpenGL

Use `platform-testkit` (`FakeClock`, `TestPlatform`) to test save migrations, RNG determinism, settings validation, and gameplay logic in milliseconds without creating a window. For CI smoke testing on Linux, run with `--smoke-test` under `xvfb-run` (see `.github/workflows/ci.yml`).
