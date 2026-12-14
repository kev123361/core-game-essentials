# Steam Setup & Auto-Cloud Layout

This document tracks the Steamworks configuration conventions for games built on **Core Game Essentials** (Long Dude Games).

## 1. User Data Directory Layout

Device-local files (display resolution, window mode, logs) are kept separate from cloud-synced saves so per-machine graphics settings never roam between a desktop PC and a Steam Deck.

| Data Class | Windows Path | Linux / Steam Deck Path | Synced? |
|---|---|---|---|
| Settings (`settings.json`) | `%LOCALAPPDATA%\Long Dude Games\<gameId>\` | `$XDG_CONFIG_HOME/<gameId>/` (default `~/.config/<gameId>/`) | **Never** |
| Logs (`logs\*.log`) | `%LOCALAPPDATA%\Long Dude Games\<gameId>\logs\` | `$XDG_CONFIG_HOME/<gameId>/logs/` | **Never** |
| Profile (`profile.sav`) | `%APPDATA%\Long Dude Games\<gameId>\` | `$XDG_DATA_HOME/<gameId>/` (default `~/.local/share/<gameId>/`) | **Yes** |
| Save slots (`saves\*.sav`, `saves\*.meta.json`) | `%APPDATA%\Long Dude Games\<gameId>\saves\` | `$XDG_DATA_HOME/<gameId>/saves/` | **Yes** |

## 2. Steam Auto-Cloud Rules (Steamworks Dashboard)

Configure **two** Auto-Cloud patterns plus **one** Linux root override so Windows and Steam Deck saves synchronize seamlessly:

1. **Root (Windows):** `WinAppDataRoaming`
   - **Subdirectory:** `Long Dude Games/<gameId>`
   - **Pattern 1:** `profile.sav` (non-recursive)
   - **Pattern 2:** `saves/*.sav` (non-recursive)
   - **Pattern 3:** `saves/*.meta.json` (non-recursive)
2. **Root Override (Linux / SteamOS):**
   - **Original Root:** `WinAppDataRoaming`
   - **OS:** Linux
   - **New Root:** `LinuxXdgDataHome`
   - **Add/Replace Path:** replace `Long Dude Games/<gameId>` with `<gameId>`
3. **Excluded / Never Synced:**
   - Do **not** include `*.tmp` or `*.bak` in any Auto-Cloud pattern (transient write files and local rollback backups remain local).
   - Never sync `settings.json` or `logs/`.

## 3. Clean Exit Guarantee

On Steam Deck, selecting **Exit game** from the Steam menu sends `SIGTERM`. The platform's shutdown hook and `dispose()` path call `SettingsStore.flush()` and `SaveQueue.close(Duration.ofSeconds(3))` so all in-flight writes complete before the process exits and Steam Auto-Cloud uploads the directory.

## 4. Steam Input & Depots (Populated in P9/P10)

- Steam Input opt-in settings, controller configuration, and `steamcmd` depot templates will be added during phases P9 and P10 once an App ID is registered.
