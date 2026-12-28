# Paratelevore

**Current Version:** `Build 1.0.28` (`versionName = "1.0.28"`, `versionCode = 1031` — monotonic install code)

> **Version History Note:** 1.0.28 Part 1 originally shipped with HUD faults; interim 1.0.29/1.0.30 fix builds corrected errors; completion build returns display to 1.0.28 with monotonic versionCode. History preserved, not erased.
>
> - Previous display versions: `1.0.28` (original Part 1) → `1.0.29` (HUD fixes + Paratelevore rename) → `1.0.30` (menu title overlay fix, `versionCode = 1030`).
> - Completion build display version: `Build 1.0.28` (`versionName = "1.0.28"`).
> - Android `versionCode`: `1031` (`1030 + 1`) so device installs always upgrade monotonically without going backwards.

Paratelevore is a private fan prototype 2D flat top-down pixel RTS survival game built with **original pixel art** and a **$0 budget**.

*Protect the food. Starve the Paratelevore.*

- **Claude HTML track:** browser/HTML prototype reference.
- **Gemini Android track (this repo):** native Android Kotlin + Jetpack Compose Canvas (`sensorLandscape`, edge-to-edge).

## Gameplay & Controls

Planet and Space share unified RTS controls; only the layer and unit types differ.

### Planet / The Feeding Ring (3200 × 3200 non-wrapping Box Arena)
- **Select:** Tap a unit/building, drag a box in **Box** mode, or use **Army**, **Civs**, **G1**, **G2**.
- **Move / Attack / Claim / Staff:** Tap terrain to move, tap The Paratelevore to attack, tap neutral colony structures to claim, or tap player buildings with civilians selected to staff (or use **Staff**).
- **Contextual Commands (shown when units selected):** **Attack**, **Hold**, **Patrol**, **Escort**, **Claim**, **Embark** (when a Dropship transport is on planet), **+G1**, **+G2**, **Clear**.
- **Orbital Salvo (Bug 44, separate from Embark):** Always accessible from the primary dock even with **no unit selected** when a fleet is in orbit. Displays a targeting banner, pulsing blast reticle (`150r [PH]`), countdown (`10s [PH]` auto-cancel), explicit **Cancel** button, cooldown label (`Orb Xs`), and invalid-tap feedback (out-of-bounds / cooldown / no fleet).
- **Embark / Dropship / Orbit (Bug 44, separate from Orbital Salvo):** Order selected civilians, infantry, or vehicles to a **Dropship** transport (capacity `4 slots [PH]`: infantry/civ = 1, vehicle = 2). Select the Dropship to inspect its **Cargo List**, toggle **Dock / Hover**, **Unload**, or **To Orbit** (transfers real carried units into Space). In Space, select a transport and tap **Land** to return cargo to the planet surface.
- **Base Building:** Open **BUILD** to place HQ, Habitat, Mine, Reactor, Barracks, Vehicle Factory, Airpad, Turret, or Wall with ghost validation and confirm/cancel. Capital space ships are blocked from Airpad and require an **Orbital Dock `[PH]`** chain.
- **Save / Continue & Stability (Build 1.0.16):** Full multi-sector versioned JSON save (`Pause → SAVE GAME`, `Menu → CONTINUE SAVE`), fixed-timestep simulation (`30 Hz [PH]`), fresh random seed per new game, capped lists, and Developer Mode telemetry (`S<seed>`, `E<entities>`, tick `ms`, FPS). The Feeding Ring renders a distinct metallic/conduit deck biome (not a Jungle clone); Frozen/Desert are marked `[PH BIOME]`.
- **Camera & Navigation:** Pinch zoom, `+` / `−` / Reset zoom, drag to pan, collapsible **MAP** minimap (tap-to-jump + HQ / Colony / Nest buttons), collapsible **LOG** event drawer.

### Space (1800 × 1080 wrapped 4-World Strategic Layer)
- **Viewing & Switching:** Switch **SPACE** / **PLANET** anytime regardless of fleet presence.
- **Control:** Starting Colonial Defense Force (CDF) Escort (**Escort Frigate**) + Transport (**Colony Support Ship**) orbit Jungle Planet so fleet control is immediately available.
- **Unified Fleet Orders:** Tap/box-select ships, **Move**, **Attack**, **Hold**, **Patrol**, **Escort**, **Dock**, **G1** / **G2**, **+G1** / **+G2**, **Clear**, and world rally pins.
- **Strategic Destinations:** 4 spread-out destinations only — **Frozen**, **Desert**, **Jungle** planets + **The Feeding Ring**. **Travel / Land (Bug 27):** requires a ship physically at the destination (otherwise orders the fleet to fly there first with **SEND FLEET**), shows the real embarked cargo manifest, and transitions with a 2-second fade.

### HUD & Accessibility
- **Slim Top Bar:** Resources in strict order (`SUP` builds structures & basic units, `CR*` elites/special/HQ `[PH]`, `L.PWR` local `Used/Cap`, `CIV current/cap • idle idle • work work`, `SPN*` spawn time `[PH]`, `GLB`, `LOC`, `ARMY`/`FLEET`), **LOG** toggle (closed by default), **SPACE/PLANET** switch, Settings, Pause.
- **Simple Economy & Demolish (Build 1.0.21):** Select any player building → **DEMOLISH** → **CONFIRM** (`50% Supply [PH]`, `50% Credit [PH]` only if building cost Credit; staff become idle local civilians; only HQ cannot be demolished). Local Power is `Used/Cap` only (never negative); placement blocked with `NEED REACTOR +X`; over-cap pauses lowest priority only (`Airpad > Vehicle Factory > Barracks > Mine`). Tap **Staff −** unassigns with `30s HOLD [PH]` keeping `AUTO ON`; long-press **Staff −** (or explicit `OFF`) sets `AUTO OFF`; **Staff +** restores `AUTO ON`.
- **Infestation Clarity:** **Global %** (mean across all 4 worlds), **Local %** (active sector), **Hunger Mass** (wave trigger pool earned strictly from consumption/hits), and **Stage Third** (`0–33%` Feral · `34–66%` Hive / Pods · `67–100%` Hunger World) are labeled separately. Tap the `GLB` / `LOC` pills or the infestation meter for a live breakdown popup, and see **How to Play**.
- **Accessibility:** Minimum **48.dp** touch targets on primary dock, contextual commands, filter chips, build cards, and corner toggles; icon + label + border/check selected indicators (never color-only); content descriptions on icons, previews, and minimap.
- **Developer Mode (Default OFF):** Coordinates, touch points, arena grid, FPS readout, and raw `[TAG]`/timestamp event-log annotations are hidden behind **Settings → Developer Mode**.

## Locked Rules Summary
- **Map Wrap Rule:** Planet/The Feeding Ring surfaces are **non-wrapping Box Arenas** with visible boundaries. Only the 4-destination Space layer wraps.
- **Start State (Bug 41 / Build 1.0.14):** Player starts on a clean **Jungle Planet** (HQ/Mine/Reactor, idle Rifle Squads, working civilians, Escort+Transport in orbit, passive colony with civilians & military patrol — **0 Paratelevore**). The Paratelevore starts **hidden & small/feral on The Feeding Ring** (grows slowly ONLY by actual consumption/attacks, stage-gated by **Mass + consumed hosts `[PH]`**, Evolved Forms & Space pod launches **Hive+ only `[PH]`**; objective/HUD mask `"Ring"`/`"Paratelevore"`/`"purge"` and unscanned `?%` until detected by relay/fleet/scouting).
- **Paratelevore Progression:** Starting Mass is **0**. **No idle wave timers** and **no idle Mass gain** — waves launch strictly from consumption and successful Paratelevore attacks.
- **Evolved Forms:** Zero Evolved Forms at start; unlocked only after Hive/Coordinated Mass escalation.
- **Sprites:** 54 original locked silhouettes + 9 buildable CDF base structures (63 total), displayed uncropped with crisp nearest-neighbor pixel rendering.
- **Victory / Defeat:** Victory triggers **only** when **all** Paratelevore bodies and nests across all global destinations (including Space) are destroyed. Defeat *(proposed)* does not trigger while a valid rebuild path remains.
- **Global Infestation % Thirds:** `0–33%` Feral · `34–66%` Hive / Pods · `67–100%` Paratelevore World / carriers / space spread.
- **Tuning:** Numeric stats, costs, credits, and cooldowns remain explicitly labeled **PLACEHOLDER** / **PROPOSED**.

## Original Naming Notes
- Display identity uses **Paratelevore**, **Colonial Defense Force (CDF)**, **The Paratelevore**, **Hivemind**, **The Feeding Ring**, and original unit/ship/enemy labels throughout player-facing UI, Unit Index, How to Play, alerts, and logs.
- Internal enum keys, save file names (`flood_food_save_v1.json`, `flood_food_autosave_v1.json`), save JSON schema fields, package `namespace`, and `applicationId` remain unchanged for save compatibility.

## Build & Test Commands

Run from the repository root:

```bash
# Compile debug APK
./gradlew :app:assembleDebug

# Run local JVM & Robolectric unit tests
./gradlew :app:testDebugUnitTest
```

## Crash & Log Capture Instructions (Bug 44)

`GameViewModel` wraps the simulation tick loop, tap/order handlers, and 2-second travel transitions in safe `try/catch/finally` guards logged under tag **`FloodFoodCrashGuard`** (internal log tag retained for compatibility). If a freeze, close, or recovery banner appears on a device or emulator:

```bash
# Live filter for Paratelevore recovery logs & uncaught crashes
adb logcat -s FloodFoodCrashGuard AndroidRuntime FATAL

# Save a crash/freeze snapshot to file while reproducing
adb logcat -d -s FloodFoodCrashGuard AndroidRuntime FATAL *:E > paratelevore_logcat.txt
```

Include: Build version (`Build 1.0.28`, `versionCode = 1031`), steps before issue (Orbital / Embark / Orbit / Land / Travel / Build / Demolish / Staff / Save / Continue), and `paratelevore_logcat.txt` (or Android Studio **Logcat** filtered to `FloodFoodCrashGuard`).

## GitHub Workflow

1. Create a focused branch for each build or bugfix batch (never mix unrequested features or balance changes).
2. Keep `PlaceholderTuning.BUILD_VERSION`, `app/build.gradle.kts` (`versionName` / `versionCode`), `strings.xml`, `MainMenuScreen.kt`, and `metadata.json` synced to the build number.
3. Run `./gradlew :app:assembleDebug` and `./gradlew :app:testDebugUnitTest` before committing.
4. Commit with a clear build + bug ID message, e.g.:
   ```text
   Build 1.0.28 (versionCode 1031) — Mobile HUD Part 1 completion fix: clean transitions, clipped drawer rows, panel/zoom exclusion, TRAVEL tap feedback, Space label hierarchy
   ```
5. Push the branch, open a PR with the changed-files table and recording gate checklist, and verify on-device / emulator recording before marking bugs resolved.
