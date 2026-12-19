# RoverQuest — Step-by-Step Implementation Guide

> **Status:** Stages 1–5 have been validated on the test device; **MVP validated** (the rover navigated around a real box and reached its destination). The tracking-loss pause in Stage 6 still needs validation.  
> **Platform:** Android, tested on a physical Galaxy S23 Ultra (the "test device" mentioned throughout this guide).  
> **Goal:** build a fun mobile AR game with spatial interaction: a virtual rover plans routes around physical obstacles identified using depth data.  
> **MVP:** place the rover on the floor, set a destination, and have it navigate around **one stationary real-world box** using a local occupancy map.

## 1. Technical Decisions

| Component | Technology | Responsibility |
| --- | --- | --- |
| Language and build | Kotlin, Gradle | Native app, logic, and tests |
| Editor | VS Code/Cursor + terminal; Android Studio optional | LLM-assisted development |
| UI | Jetpack Compose | Controls, state, and panels |
| Spatial tracking | Google ARCore SDK for Android | Camera, planes, poses, hit tests, and anchors |
| Rendering | SceneView (ARSceneView) + Google Filament | Render the rover, markers, and path in 3D |
| Depth | ARCore Depth API | Detect obstacles |
| Navigation | 2D grid and A* in pure Kotlin | Calculate routes |
| Quality | JUnit, Gradle, adb, and on-device tests | Logic tests and AR-session validation |

- **No Unity, C#, URP, or AR Foundation.** No headset, game engine, or physical robot.
- Test AR on a real phone, not an emulator.
- Pin dependency versions. SceneView changes quickly: consult the `llms.txt` and documentation for the installed version.
- Outside the MVP scope: mapping an entire home, moving objects, multiplayer, semantic recognition, a physical robot, and a custom SLAM implementation.

**Strategy:** first validate a route around a **manual obstacle**; then integrate an obstacle **detected** from depth.

## 2. Implementation Stages

### Stage 1 — Minimum App ✅

- [x] Kotlin/Compose project with two modules: `:app` (Android) and `:core` (pure Kotlin).
- [x] Working camera-based AR session on the test device.
- [x] Check ARCore depth support on the device and record the result.
  - **Result (test device):** depth supported, **including Raw Depth**; active tracking and detected floor.
- [x] Clear messages for denied permission and unavailable AR (implemented; unavailable AR cannot be tested on the test device).
- [x] Build/test commands in `AGENTS.md` and CI that builds and runs tests for every PR to `main` and after each merge into it, with Gradle caching.

**Done when:** the APK installs through `adb`, opens an AR session on the device, and depth support is documented.

### Stage 2 — Floor, Rover, and Destination ✅

- [x] Detect the floor and indicate valid placement areas.
- [x] Tap to place the rover (simple placeholder shape) and destination.
- [x] Keep both anchored to the floor as the phone moves.
- [x] Show a warning when tracking is lost.
  - **Validated on the test device:** floor detected; rover and destination placed by touch and kept
    in place while walking around and viewing them from different angles. The rover creates the floor
    anchor, and the destination is relative to it; placement rules and warnings are in `:core`
    (`core/floor/FloorSetup.kt`).

**Done when:** the rover and destination stay aligned with the floor as the phone moves.

### Stage 3 — A* Route ✅

- [x] Local grid with free, occupied, and unknown cells.
- [x] Manual obstacle for testing.
- [x] A* in `:core`, including cases where no route exists.
- [x] Draw the path over the floor.
- [x] JUnit tests for the logic.
  - **Validated on the test device:** the dotted route goes around the virtual obstacle and remains
    fixed to the floor from multiple angles. A 5 cm grid in a 5 × 5 m area centered on the rover
    (`core/nav/`); A* with eight neighbors and no corner cutting. The manual obstacle is a 30 cm
    virtual box, inflated by the rover radius on the grid. Without depth, unknown cells are
    treated as traversable; only the manual obstacle blocks movement.

**Done when:** the route avoids the manual obstacle and the tests run without a camera or ARCore.

### Stage 4 — Read Depth ✅

- [x] Read and visualize depth in a diagnostic mode.
- [x] Warn when measurements are unavailable or uncertain.
- [x] Record an ARCore session to replay tests without repositioning the phone.
  - **Validated on the test device:** reliable floor measurements at 0.68 m, 0.92 m, and 1.26 m
    (82–94% confidence, 100% coverage), correctly oriented colors, and uncertain measurements
    flagged (2.09 m at 0% confidence). Observed limitation: reflections on a glossy floor
    are interpreted as being "far away". Session recording and replay **have not yet been
    tested on the device**.
    The "Depth" button enables the (automatic) Depth API, displays a color-coded depth overlay
    (red = near, blue = far), and shows the distance at the center of the screen together with
    Raw Depth confidence. A measurement is flagged as uncertain if coverage is low, no data
    is available at the center, confidence is low, or distance falls outside 0.3–5 m
    (`core/depth/`). "Record session" saves an ARCore MP4 in the app's private storage;
    "Replay recording" reopens the session from it.

**Done when:** the app shows estimated depth for the floor, a box, and a wall.

### Stage 5 — Obstacle Map ✅

- [x] Convert depth into occupied and free cells with stable results.
- [x] Account for rover size when marking obstacles.
- [x] Unobserved cells remain unknown, never free.
- [x] Visual grid overlay for debugging.
- [x] Manual obstacle remains available.

**How it works**
- Depth measurements become points in the floor anchor's coordinate frame
  (`core/depth/DepthProjection.kt`), up to 2.5 m from the camera.
- For each reading, the game fits a plane to the visible floor (most common height +
  least squares, excluding boxes, furniture, and reflections) and measures point heights
  relative to that plane, rather than to the anchor (`core/depth/FloorLevel.kt`).
  Highly tilted planes or planes with too few points are ignored.
- Points 5–40 cm above the floor vote "obstacle"; points at floor level (±3 cm) vote
  "free"; reflections below the floor and surfaces above 40 cm cast no vote.
  A cell changes only after three net votes, with hysteresis
  (`core/nav/ObstacleMap.kt`).
- Real obstacles are inflated by the rover radius. A* only traverses observed free
  floor; if part of the route has not been scanned, the player is prompted to
  point the camera at it.
- When the destination is close to furniture, the route leads to the nearest
  reachable free floor between 22 and 40 cm from the flag rather than rejecting
  the destination (`core/nav/RoutePlanner.kt`).
- The "Map" icon enables an overlay: green = free, red = observed obstacle,
  orange = rover clearance or virtual obstacle, no color = unobserved.
  Without depth support, only the virtual obstacle blocks the route, with a warning.
  If depth images stop arriving for more than 1.5 s, the player is warned as well
  (`core/depth/DepthReport.kt`, `depthNotice`).

**On the test device**
- ✅ After floor estimation, free floor is green even far from the rover; sofas and chairs appear red.
- ⚠️ Small uncolored gaps within green areas sometimes delay route calculation ("Point the camera at the path").
- ✅ A real milk carton (about 7 cm wide), without a virtual obstacle, appeared red with orange
  clearance; the surrounding floor appeared green, and the route avoided it.
- ⚠️ On one occasion, the entire floor became red before correcting itself (likely reflections on
  the smooth floor). **Fixed, pending device validation:** floor level now uses the most common
  height near the anchor (lower reflections and higher boxes do not shift it), the search stays
  within ±10 cm of the anchor, the accepted slope was reduced to about 2°, and each reading
  adjusts the estimate by only 20%. With "Depth" enabled, the panel shows
  "floor ±x cm · slope y%" for verification on the phone.

**Done when:** a real box is consistently marked as blocked and A* calculates a detour.

### Stage 6 — Rover Navigation

- [x] Rover follows the path with smooth movement.
- [ ] Stops when tracking or map reliability is too low.
- [x] Replans when the map changes consistently.

**How it works** (`core/nav/RoverMotion.kt`)
- The "Go" button starts movement; "Stop" interrupts it. The rover travels at
  15 cm/s, rotates in place when it needs to turn more than 20°, and passes
  exactly through the path's corners.
- Speed can be set to 1x, 1.5x, or 2x from the ⋮ menu (`RoverSpeed`): driving and
  turning both scale, the route stays the same. The choice is kept across restarts (↻)
  and resets to 1x when the app is closed.
- Movement pauses if camera or anchor tracking is lost, or if there is no path
  through observed free floor, and resumes automatically. When the map,
  destination, or obstacle changes, the path is recalculated from the rover's
  current position.
- The rover stops 22 cm from the flag center the first time it comes within
  that distance anywhere along the path, never directly on top of it.
  The destination must be at least 30 cm from the rover.

**On the test device**
- ✅ The rover followed a path around a virtual obstacle and reached its destination.
- ✅ **MVP achieved:** the rover went around a real box (detected using depth only) and reached the flag.
- ✅ The route was automatically recalculated when the map changed.
- ⏳ Remaining: validate pausing when tracking is lost.

**Done when:** the rover reaches its destination while navigating around a real box. **(MVP)**

### Extra Game Features (Requested by the Author)

Outside the original plan; animations implemented purely in `:core` without affecting gameplay rules.

| Extra | Location | On test device |
| --- | --- | --- |
| Greeting: when placed, the rover turns around, approaches the phone, greets the player, and returns | `core/nav/RoverGreeting.kt` | ⏳ Not tested |
| Victory dance: turns toward the player, sways, spins, and performs two little hops facing the screen | `core/nav/RoverDance.kt` | ⏳ Not tested |
| Optimized 3D rover and finish-flag models | `app/src/main/assets/models/` | ✅ Appear in game |
| Confirm play area, flashlight, automatic Destination → Obstacle switch, spinning icon while searching for the floor | `app/.../ui/ar/`, `ui/panels/` | ✅ Confirm play area and flashlight; ⏳ Others |
| Rover speed choice (1x, 1.5x, 2x) in the ⋮ menu | `core/nav/RoverMotion.kt` (`RoverSpeed`), `ui/panels/StatusBar.kt` | ⏳ Not tested |
| ↻ restart keeps the rover and flag models in the scene (they were coming back too small or out of place) | `app/.../ui/ar/ArSceneContent.kt` | ⏳ Not tested |

### Stage 7 — Gameplay

- [ ] Define the core gameplay mechanic before starting this stage.
- [ ] Minimum controls and end-of-game flow.

**Done when:** someone can play without understanding ARCore or algorithms.

### Stage 8 — Validate and Release

- [ ] Test under poor lighting and tracking conditions.
- [ ] Measure performance on the device and fix freezes.
- [ ] Document versions, installation, and limitations in the README.

**Done when:** the APK can be installed and demonstrated reproducibly.

## 3. Milestones

| Milestone | Stages | Outcome |
| --- | --- | --- |
| M1 — Android/AR Foundation ✅ | 1–2 | Rover and destination on the real floor |
| M2 — Navigation ✅ | 3 | A* and manual obstacle with tests |
| M3 — Spatial Perception ✅ | 4–5 | Depth-derived obstacle map |
| **M4 — MVP ✅** | **6** | **Rover avoids a real box** |
| M5 — Complete Game | 7–8 | Gameplay, validation, and documentation |

## 4. Project Structure

All code is in `game/`, with two modules: `:app` (Android, AR, and UI) and `:core` (pure Kotlin). Internal directories are added as development progresses.

## 5. Limitations

- **Depth is an estimate.** Reflective, small, transparent, textureless, or poorly lit surfaces can cause errors.
- Detecting a plane does not mean identifying a "table", "box", or "chair".
- The navigation area is small, static, and scanned beforehand.
- If depth fails, warn the player and provide the manual obstacle; do not claim obstacles were detected.
- The rover is **simulated**.

## 6. References

See [references.md](references.md).

> **Next action:** validate pausing on tracking loss (Stage 6) and define the core gameplay mechanic for Stage 7. Do not implement all stages at once.
