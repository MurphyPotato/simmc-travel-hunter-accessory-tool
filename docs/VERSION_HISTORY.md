# Version History

This repository is an import of the surviving source archive. The original workspace was not a valid Git repository, so no historical commit graph was available to preserve. Historical tags retain that transparent import baseline rather than reconstructing fictional development dates.

| Tag | Package date | Build command | Main behavior |
| --- | --- | --- | --- |
| `v1` | 2026-06-25 | `npm run build:v1` | Basic four-piece comparison tool |
| `v2` | 2026-06-25 | `npm run build:v2` / `npm run build:android` | First-run graphical tutorial; Windows and historical debug Android packages share one Release |
| `v3-old` | 2026-07-02 | `npm run build:v3-old` | Warehouse workflow without persistence |
| `v3` | 2026-07-02 | `npm run build:v3` | Warehouse workflow with directory persistence |
| `v4` | 2026-07-18 | `npm run build:v4` / `npm run build:android:v4` | Dual-font OCR, structured confidence review and persistent warehouse on Windows and debug Android |
| `v5` | 2026-07-26 | `npm run package:win:v5` / `npm run package:android:v5:release` | Tooltip-only persistence, local security hardening, bounded OCR workers and production-signed Android |

The source tree keeps version-specific entry points and packaging scripts. v5 adds `android-capacitor-v5/` without modifying the v4 Android project. Older Release assets remain unchanged.

The isolated `fabric-mc1.21.8-rc1` branch adds a local-only v5 Fabric client candidate. It is not a new public tag or Release and does not alter the v5 Windows/Android assets.

The isolated `fabric-mc1.21.8-rc2` branch lowers the Fabric Loader runtime floor to `0.17.3` after compiling and testing against that version. Its `>=0.17.3` metadata remains compatible with Loader `0.19.3` and newer compatible releases. RC1 remains unchanged.

The isolated `fabric-mc1.21.8-rc3` branch replaces Minecraft's single-frame global screen blur with a local translucent background in both tool screens. This fixes `Can only blur once per frame` crashes in modded render chains while preserving RC2 Loader compatibility and behavior.

The isolated `fabric-mc1.21.8-rc4` branch preserves the original handled screen while the tool is open, safely restores it when the handler identity and sync ID remain valid, and highlights matching recommended slots after return. It also adds context-sensitive Shapley affix scores, ten-attack volatility warnings, an optional stable-output plan within 95% of the best expected damage, and a manually opened four-step help page. RC1-RC3 remain unchanged.

The isolated `fabric-mc1.21.8-rc5` branch fixes fully transparent custom text, reattaches the open-key and highlight callbacks after returning to a container, replaces native destructive confirmations, parses all supported named numeric property rows, and adds a grouped affix dropdown. It also adds per-variant loadout scores, effective-affix totals, visible volatility thresholds, and an offline/privacy and Issues page. RC1-RC4 remain unchanged.

The isolated `fabric-mc1.21.8-rc6` branch requires an explicit accessory slot marker before accepting an item, scans the visible container and full player inventory together, and makes repeated scans idempotent unless the library gains a genuinely new accessory. It sanitizes source labels, recognizes server presets 1-3, and adds session-only guidance that re-highlights the selected loadout across reopened containers and manually switched preset pages. RC1-RC5 remain unchanged.

The isolated `fabric-mc1.21.8-rc7` branch adds structured percent units, safe icon snapshots for cross-subserver rendering, optional salted local container coordinates, and per-record recent-source verification. It replaces append-only source labels, adds explicit duplicate-source confirmation, and centers the guidance text independently from its stop button. RC1-RC6 remain unchanged.

The `fabric-mc1.21.8` branch promotes the player-validated RC7 source to the formal `5.0.0-fabric` release without changing calculation, parsing, storage, privacy, or container-guidance behavior. The formal JAR is rebuilt from source without an `-rc` suffix; RC1-RC7 remain available as immutable development records.

Fabric v6 changes only the public major version, embedded mod metadata and artifact naming to distinguish the native mod from Windows/Android v5. It keeps the RC7 behavior and the existing `accessories-v5-fabric.json` storage unchanged; the short-lived Fabric v5 release remains available as a superseded archive.

v5 Windows and Android use separate storage locations but the same `travel-hunter-accessory-tool:v5/accessories` schema. Neither platform migrates v4 data.

The original v1/v2 source referenced local tooltip screenshots for example buttons. Those screenshots are intentionally absent from the public source archive. Generated web assets, APKs, Gradle caches, SDK paths, OCR binaries, release keystores and passwords are excluded because they are build outputs or machine-local secrets.
