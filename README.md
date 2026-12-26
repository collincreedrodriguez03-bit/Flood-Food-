# Flood Food

**Current Version:** `Build 1.0.23` (`versionName = "1.0.23"`, `versionCode = 1023`)

Flood Food is a private fan prototype 2D flat top-down pixel RTS survival game built with **original pixel art** and a **$0 budget**.

- **Claude HTML track:** browser/HTML prototype reference.
- **Gemini Android track (this repo):** native Android Kotlin + Jetpack Compose Canvas (`sensorLandscape`, edge-to-edge).

## Gameplay & Controls

Planet and Space share unified RTS controls; only the layer and unit types differ.

### Planet / Ring (3200 × 3200 non-wrapping Box Arena)
- **Select:** Tap a unit/building, drag a box in **Box** mode, or use **Army**, **Civs**, **G1**, **G2**.
- **Move / Attack / Claim / Staff:** Tap terrain to move, tap Flood to attack, tap neutral colony structures to claim, or tap player buildings with civilians selected to staff (or use **Staff**).
- **Contextual Commands (shown when units selected):** **Attack**, **Hold**, **Patrol**, **Escort**, **Claim**, **Embark** (when a Pelican transport is on planet), **+G1**, **+G2**, **Clear**.
- **Orbital Salvo (Bug 44, separate from Embark):** Always accessible from the primary dock even with **no unit selected** when a fleet is in orbit. Displays a targeting banner, pulsing blast reticle (`150r [PH]`), countdown (`10s [PH]` auto-cancel), explicit **Cancel** button, cooldown label (`Orb Xs`), and invalid-tap feedback (out-of-bounds / cooldown / no fleet).
- **Embark / Pelican / Orbit (Bug 44, separate from Orbital Salvo):** Order selected civilians, infantry, or vehicles to a **Pelican** transport (capacity `4 slots [PH]`: infantry/civ = 1, vehicle = 2). Select the Pelican to inspect its **Cargo List**, toggle **Dock / Hover**, **Unload**, or **To Orbit** (transfers real carried units into Space). In Space, select a transport and tap **Land** to return cargo to the planet surface.
- **Base Building:** Open **BUILD** to place HQ, Habitat, Mine, Reactor, Barracks, Vehicle Factory, Airpad, Turret, or Wall with ghost validation and confirm/cancel. Capital space ships are blocked from Airpad and require an **Orbital Dock `[PH]`** chain.
- **Save / Continue & Stability (Build 1.0.16):** Full multi-sector versioned JSON save (`Pause → SAVE GAME`, `Menu → CONTINUE SAVE`), fixed-timestep simulation (`30 Hz [PH]`), fresh random seed per new game, capped lists, and Developer Mode telemetry (`S<seed>`, `E<entities>`, tick `ms`, FPS). Ring renders a distinct metallic/conduit deck biome (not a Jungle clone); Frozen/Desert are marked `[PH BIOME]`.
- **Camera & Navigation:** Pinch zoom, `+` / `−` / Reset zoom, drag to pan, collapsible **MAP** minimap (tap-to-jump + HQ / Colony / Nest buttons), collapsible **LOG** event drawer.

### Space (1800 × 1080 wrapped 4-World Strategic Layer)
- **Viewing & Switching:** Switch **SPACE** / **PLANET** anytime regardless of fleet presence.
- **Control:** Starting UNSC Escort (`Paris`) + Transport (`Phoenix`) orbit Jungle Planet so fleet control is immediately available.
- **Unified Fleet Orders:** Tap/box-select ships, **Move**, **Attack**, **Hold**, **Patrol**, **Escort**, **Dock**, **G1** / **G2**, **+G1** / **+G2**, **Clear**, and world rally pins.
- **Strategic Destinations:** 4 spread-out destinations only — **Frozen**, **Desert**, **Jungle** planets + **Ring Installation**. **Travel / Land (Bug 27):** requires a ship physically at the destination (otherwise orders the fleet to fly there first with **SEND FLEET**), shows the real embarked cargo manifest, and transitions with a 2-second fade.

### HUD & Accessibility
- **Slim Top Bar:** Resources in strict order (`SUP` builds structures & basic units, `CR*` elites/special/HQ `[PH]`, `L.PWR` local `Used/Cap`, `CIV current/cap • idle idle • work work`, `SPN*` spawn time `[PH]`, `GLB`, `LOC`, `ARMY`/`FLEET`), **LOG** toggle (closed by default), **SPACE/PLANET** switch, Settings, Pause.
- **Simple Economy & Demolish (Build 1.0.21):** Select any player building → **DEMOLISH** → **CONFIRM** (`50% Supply [PH]`, `50% Credit [PH]` only if building cost Credit; staff become idle local civilians; only HQ cannot be demolished). Local Power is `Used/Cap` only (never negative); placement blocked with `NEED REACTOR +X`; over-cap pauses lowest priority only (`Airpad > Vehicle Factory > Barracks > Mine`). Tap **Staff −** unassigns with `30s HOLD [PH]` keeping `AUTO ON`; long-press **Staff −** (or explicit `OFF`) sets `AUTO OFF`; **Staff +** restores `AUTO ON`.
- **Infestation Clarity:** **Global %** (mean across all 4 worlds), **Local %** (active sector), **Flood Mass** (wave trigger pool earned strictly from consumption/hits), and **Stage Third** (`0–33%` Feral · `34–66%` Hive / Pods · `67–100%` Flood Planet) are labeled separately. Tap the `GLB` / `LOC` pills or the infestation meter for a live breakdown popup, and see **How to Play**.
- **Accessibility:** Minimum **48.dp** touch targets on primary dock, contextual commands, filter chips, build cards, and corner toggles; icon + label + border/check selected indicators (never color-only); content descriptions on icons, previews, and minimap.
- **Developer Mode (Default OFF):** Coordinates, touch points, arena grid, FPS readout, and raw `[TAG]`/timestamp event-log annotations are hidden behind **Settings → Developer Mode**.

## Locked Rules Summary
- **Map Wrap Rule:** Planet/Ring surfaces are **non-wrapping Box Arenas** with visible boundaries. Only the 4-destination Space layer wraps.
- **Start State (Bug 41 / Build 1.0.14):** Player starts on a clean **Jungle Planet** (HQ/Mine/Reactor, idle Marines, working civilians, Escort+Transport in orbit, passive colony with civilians & military patrol — **0 Flood**). Flood starts **hidden & small/feral on the Ring** (grows slowly ONLY by actual consumption/attacks, stage-gated by **Mass + consumed hosts `[PH]`**, Pure Forms & Space pod launches **Hive+ only `[PH]`**; objective/HUD mask `"Ring"`/`"Flood"`/`"purge"` and unscanned `?%` until detected by relay/fleet/scouting).
- **Flood Progression:** Starting `floodMass` is **0**. **No idle wave timers** and **no idle Flood Mass gain** — waves launch strictly from consumption and successful Flood attacks.
- **Pure Forms:** Zero Pure Forms at start; unlocked only after Hive/Coordinated Mass escalation.
- **Sprites:** 54 original locked silhouettes + 9 buildable UNSC base structures (63 total), displayed uncropped with crisp nearest-neighbor pixel rendering.
- **Victory / Defeat:** Victory triggers **only** when **all** Flood bodies and nests across all global destinations are destroyed. Defeat *(proposed)* does not trigger while a valid rebuild path remains.
- **Global Infestation % Thirds:** `0–33%` Feral · `34–66%` Hive / Pods · `67–100%` Flood Planet / carriers / space spread.
- **Tuning:** Numeric stats, costs, credits, and cooldowns remain explicitly labeled **PLACEHOLDER** / **PROPOSED**.

## Build & Test Commands

Run from the repository root:

```bash
# Compile debug APK
./gradlew :app:assembleDebug

# Run local JVM & Robolectric unit tests
./gradlew :app:testDebugUnitTest
```

## Crash & Log Capture Instructions (Bug 44)

`GameViewModel` wraps the simulation tick loop, tap/order handlers, and 2-second travel transitions in safe `try/catch/finally` guards logged under tag **`FloodFoodCrashGuard`**. If a freeze, close, or recovery banner appears on a device or emulator:

```bash
# Live filter for Flood Food recovery logs & uncaught crashes
adb logcat -s FloodFoodCrashGuard AndroidRuntime FATAL

# Save a crash/freeze snapshot to file while reproducing
adb logcat -d -s FloodFoodCrashGuard AndroidRuntime FATAL *:E > flood_food_bug44_logcat.txt
```

Include: Build version (`Build 1.0.21`), steps before issue (Orbital / Embark / Orbit / Land / Travel / Build / Demolish / Staff / Save / Continue), and `flood_food_bug44_logcat.txt` (or Android Studio **Logcat** filtered to `FloodFoodCrashGuard`).

## GitHub Workflow

1. Create a focused branch for each build or bugfix batch (never mix unrequested features or balance changes).
2. Keep `PlaceholderTuning.BUILD_VERSION`, `app/build.gradle.kts` (`versionName` / `versionCode`), `strings.xml`, `MainMenuScreen.kt`, and `metadata.json` synced to the build number.
3. Run `./gradlew :app:assembleDebug` and `./gradlew :app:testDebugUnitTest` before committing.
4. Commit with a clear build + bug ID message, e.g.:
   ```text
   Build 1.0.21 — Simple economy, building demolish, local Power cap & partial pause, power-deadlock rebalance, Staff − hold vs AUTO OFF, Space box-select fix
   ```
5. Push the branch, open a PR with the changed-files table and recording gate checklist, and verify on-device / emulator recording before marking bugs resolved.
