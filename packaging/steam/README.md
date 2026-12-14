# Steam Packaging & Upload Guide

Steam uploads are run manually via `steamcmd` so Steam credentials are never stored in CI.

## 1. Build Packages Locally (or Download from GitHub Release)

```bash
./gradlew :sample-game:desktop:packageLinuxX64 :sample-game:desktop:packageWinX64
```

This produces self-contained ZIPs with a jlinked JDK 21 runtime (no system Java required) under:
`sample-game/desktop/build/construo/dist/`

## 2. Stage Depot Folders

Extract each archive into:
- `packaging/steam/content/winX64/`
- `packaging/steam/content/linuxX64/`

Verify that **no `steam_appid.txt`** is present in either directory (the VDF templates also exclude it as a safeguard).

## 3. Configure IDs & Upload to Beta Branch

Replace `REPLACE_WITH_YOUR_APP_ID`, `REPLACE_WITH_WINDOWS_DEPOT_ID`, and `REPLACE_WITH_LINUX_DEPOT_ID` in `app_build.vdf`, `depot_build_windows.vdf`, and `depot_build_linux.vdf`, then run:

```bash
steamcmd +login <steam_builder_account> +run_app_build "$(pwd)/packaging/steam/app_build.vdf" +quit
```

## 4. Steamworks Launch Options

- **Windows:** `sample-game.exe` (Windows x64)
- **Linux / Steam Deck:** `sample-game` (Linux x64, native Steam Linux Runtime — no Proton required)
