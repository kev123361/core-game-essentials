# Steam Setup, Steam Input & Auto-Cloud Guide

This document covers the Steamworks Dashboard settings and local dev setup for games built on **Core Game Essentials** (Long Dude Games).

## 1. User Data Directory Layout

Device-local files (display resolution, window mode, logs) are kept separate from cloud-synced saves so per-machine graphics settings never roam between a desktop PC and a Steam Deck.

| Data Class | Windows Path | Linux / Steam Deck Path | Synced? |
|---|---|---|---|
| Settings (`settings.json`) | `%LOCALAPPDATA%\Long Dude Games\<gameId>\` | `$XDG_CONFIG_HOME/<gameId>/` (default `~/.config/<gameId>/`) | **Never** |
| Logs (`logs\*.log`) | `%LOCALAPPDATA%\Long Dude Games\<gameId>\logs\` | `$XDG_CONFIG_HOME/<gameId>/logs/` | **Never** |
| Profile (`profile.sav`) | `%APPDATA%\Long Dude Games\<gameId>\` | `$XDG_DATA_HOME/<gameId>/` (default `~/.local/share/<gameId>/`) | **Yes** |
| Save slots (`saves\*.sav`, `saves\*.meta.json`) | `%APPDATA%\Long Dude Games\<gameId>\saves\` | `$XDG_DATA_HOME/<gameId>/saves/` | **Yes** |

## 2. Steam Auto-Cloud Rules (Steamworks Dashboard)

Configure **three** Auto-Cloud patterns plus **one** Linux root override so Windows and Steam Deck saves synchronize seamlessly:

1. **Root (Windows):** `WinAppDataRoaming`
   - **Subdirectory:** `Long Dude Games/<gameId>`
   - **Pattern 1:** `profile.sav` (non-recursive)
   - **Pattern 2:** `saves/*.sav` (non-recursive)
   - **Pattern 3:** `saves/*.meta.json` (non-recursive)
2. **Root Override (Linux / SteamOS):**
   - **Original Root:** `WinAppDataRoaming`
   - **OS:** Linux
   - **New Root:** `LinuxXdgDataHome`
   - **Replace Path:** `Long Dude Games/<gameId>` → `<gameId>`
3. **Excluded / Never Synced:**
   - Never match `*.tmp` or `*.bak` in Auto-Cloud patterns.
   - Never sync `settings.json` or `logs/`.

## 3. Steam Input Configuration (Path A — Gamepad Emulation)

Core Game Essentials uses **Steam Input Gamepad Emulation + `gdx-controllers`**, plus device-type detection via `SteamPlatformServices`:

- In Steamworks Dashboard → **Application → Steam Input**:
  - Enable Steam Input opt-in for **PlayStation**, **Nintendo Switch**, and **Generic** controllers (and optionally Xbox).
  - Select the **Gamepad** default template so Steam maps controllers onto standard Xbox/SDL gamepad buttons (`A/B/X/Y`, `LB/RB`, `Start/Back`, D-Pad, Left Stick).
- **Double-input protection:** When launching through Steam, Steam sets `SDL_GAMECONTROLLER_IGNORE_DEVICES` automatically. As a second layer, `ControllerDeduplicator` suppresses raw physical PlayStation/Switch pads whenever a Steam virtual gamepad is simultaneously present.
- **Steam Deck detection:** `steamworks4j`'s legacy `SteamController.InputType` enum stops at `PS5Controller`, so Steam Deck reports `Unknown`. `SteamPlatformServices` detects the Deck via `SteamUtils.isSteamRunningOnSteamDeck()` (and `Gamescope`/`SteamDeck` env vars offline), automatically forcing fullscreen, hiding desktop mode/resolution rows, and displaying Steam Deck button prompts.

## 4. Local Development (`steam_appid.txt`)

- For local testing without launching from Steam, create a `steam_appid.txt` containing `480` (Spacewar test App ID) or your real App ID in the working directory.
- `steam_appid.txt` is in `.gitignore` and **must never** be included in packaged Steam depots (`packaging/steam/` excludes it).
- In release builds, pass `new SteamConfig(YOUR_APP_ID, true)` so `DesktopBootstrap` runs `SteamAPI.restartAppIfNecessary(YOUR_APP_ID)` **before** creating the OpenGL window (ensuring the Steam overlay hooks properly).

## 5. Clean Exit Guarantee

On Steam Deck, selecting **Exit game** from the Steam menu sends `SIGTERM`. `DesktopBootstrap` installs a JVM shutdown hook calling `PlatformApplication.shutdown(Duration.ofSeconds(3))`, which flushes `SettingsStore` and drains `SaveQueue` before process exit so Steam Auto-Cloud uploads complete saves.

## 6. Steam Deck Verified Checklist

Before submitting for Steam Deck review, verify:
- [ ] Launches natively on Linux x64 via Steam Linux Runtime with zero external launcher window.
- [ ] Defaults to fullscreen on Deck; window mode/monitor/resolution rows hidden.
- [ ] All menus, dialogs, settings, and gameplay operable using Deck controls alone.
- [ ] Button prompts show Steam Deck glyphs (`[A]`, `[B]`, `[L1]`, `[R1]`, `[Menu]`).
- [ ] Minimum body text size (`>= 16px` at 1280×800) is legible at arm's length.
- [ ] Text inputs invoke `PlatformServices.showOnScreenKeyboard(...)` on Deck/Big Picture.
- [ ] Steam overlay renders cleanly and pauses gameplay input while open.
- [ ] Exiting via Steam menu preserves in-flight autosaves and syncs to Windows via Auto-Cloud.
