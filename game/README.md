# RoverQuest — Game Code

An Android project written in Kotlin with two Gradle modules. See the [main README](../README.md) for a game overview and [docs/step-by-step.md](../docs/step-by-step.md) for the implementation plan and status.

| Module | Contents |
| --- | --- |
| `:app` | Android application: AR session (ARCore + SceneView), 3D scene, and Jetpack Compose UI |
| `:core` | Pure Kotlin game logic, independent of Android, with JUnit tests |

Dependencies flow in only one direction: `:app` depends on `:core`. Dependency versions are pinned in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

## Requirements

- JDK 17+
- Android SDK with the required `compileSdk` platform (`app/build.gradle.kts`), configured through `ANDROID_HOME` or `local.properties`
- An ARCore-compatible phone (tested on the Galaxy S23 Ultra); the emulator is not supported

## Commands

Run from `game/`:

```bash
./gradlew :core:test                # run logic tests
./gradlew :app:compileDebugKotlin   # verify that the app compiles
./gradlew :app:assembleDebug        # generate app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:installDebug         # install on the phone through adb
adb logcat -s RoverQuest            # app logs
```

Prebuilt APKs are available under [Releases](https://github.com/lianeheidemann/rover-quest-mr/releases): one for each merge into `main` and a [`develop` test APK](https://github.com/lianeheidemann/rover-quest-mr/releases/download/test-develop/RoverQuest-develop.apk) (**Actions → Test APK → Run workflow**, for any branch).

## Architecture

```mermaid
flowchart LR
    subgraph app [":app · Android"]
        direction TB
        Ar("ar/ArScreen") --> Game("ar/GameState")
        Ar --> Session("ar/ArSessionView")
        Ar --> Route("ar/RouteState")
        Ar --> Depth("ar/DepthMapper")
        Ar --> Scene("ar/ArSceneContent")
        Ar --> Panels("panels/*")
    end
    subgraph core [":core · Pure Kotlin"]
        direction TB
        floor("floor") ~~~ depth("depth") ~~~ nav("nav")
    end
    Game --> floor
    Game --> nav
    Route --> nav
    Depth --> depth
    Depth --> nav

    classDef android fill:#3DDC8433,stroke:#3DDC84,stroke-width:2px
    classDef kotlin fill:#7F52FF33,stroke:#7F52FF,stroke-width:2px
    class Ar,Session,Route,Game,Depth,Scene,Panels android
    class floor,depth,nav kotlin
```

### `:app` — `io.github.lianeheidemann.roverquest.ui`

| File | Responsibility |
| --- | --- |
| `RoverQuestApp.kt` | Camera permission, ARCore availability check, and screen selection |
| `ar/ArScreen.kt` | Game screen: connects the AR session, state, scene, and panels |
| `ar/ArSessionView.kt` | ARCore session setup and what it reports (tracking, floor, reticle, floor anchor pose) |
| `ar/RouteState.kt` | Route, debug map overlay, and route dots planned with `:core`; replanning while driving |
| `ar/GameState.kt` | Game state (including the chosen rover speed) and player actions forwarded to `:core` |
| `ar/DepthMapper.kt` | ARCore depth data at 10 Hz → obstacle map and diagnostics |
| `ar/SessionRecordings.kt` | Records and replays ARCore sessions |
| `ar/FrameLoop.kt` | Per-frame update loop for the rover, greeting, and dance |
| `ar/ArSceneContent.kt`, `ar/MapOverlay.kt` | 3D nodes (rover, flag, obstacle, path, reticle) and map grid; a node that follows the floor anchor keeps the rover and flag models in the scene across restarts |
| `panels/` | Status bar, instructions panel, and depth diagnostics |
| `components/`, `Labels.kt` | Reusable buttons and UI strings |

### `:core` — `io.github.lianeheidemann.roverquest.core`

| Package | Responsibility |
| --- | --- |
| `startup` | Content shown before AR starts and depth support levels |
| `floor` | Rover, destination, and obstacle placement on the floor; validation and hints (`FloorSetup`, `setupHint`) |
| `depth` | Depth input, projection onto the floor, and floor-level estimation (`FloorLevel`) |
| `nav` | 5 cm grid, obstacle map with hysteresis, A*, path planning, movement and speed, and rover animations |

### Principles

- Game positions are relative to the **floor anchor**, created where the rover is placed.
- Game rules belong in `:core`; the UI only displays state and dispatches actions.
- Depth-processing pipeline: `DepthMapper` → `projectToFloor` → `FloorLevel` → `ObstacleMap` → `planRoute`.
- If depth is unavailable, the game warns the player; only the manually placed obstacle blocks the path.

## 3D Models

The game loads the optimized models in `app/src/main/assets/models/` (`rover-mini-lite.glb`, `destination-flag-lite.glb`). The original AI-generated models (`rover.glb`, `rover-mini.glb`, `destination-flag.glb`) are kept in `models-src/`, outside the APK, and the optimized ones are prepared from them outside the build. From `game/`:

```bash
npx gltfpack@1.3.0 -i models-src/rover-mini.glb -o app/src/main/assets/models/rover-mini-lite.glb -si 0.05 -cc -noq
npx gltfpack@1.3.0 -i models-src/destination-flag.glb -o app/src/main/assets/models/destination-flag-lite.glb -si 0.06 -cc -noq
```

The textures were then reduced from 4096 to 1024 px. The `-noq` option preserves floating-point positions, which SceneView needs to calculate model scaling.
