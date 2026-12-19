# AGENTS.md

## Project
RoverQuest is a fun-focused Android AR game (Kotlin). A virtual rover uses A* to avoid real-world obstacles detected through the ARCore Depth API. Test device: Galaxy S23 Ultra.

The official plan is `docs/step-by-step.md`. Read it before implementing and follow the stages in order.

All game code is located in `game/` (a Gradle project with the `:app` and `:core` modules).

## Git
- Work on the `develop` branch. Do not create other branches unless explicitly requested.
- `main` receives changes only by merging `develop` through a pull request.
- Make small commits in English, using the `type: description` format (`feat`, `fix`, `docs`, `test`, `chore`).

## Working Guidelines
- Implement **one stage of the plan at a time**; do not work ahead or create empty folders.
- Do not implement anything outside the MVP scope (see plan) unless explicitly requested.
- After finishing a stage, check the corresponding boxes in `docs/step-by-step.md`.
- A change is ready only when the project compiles and relevant tests pass.
- Anything relying on the camera or ARCore can only be validated on a physical device: say it has not been tested rather than claiming it works.
- For details not specified in the plan, follow the existing code and conventions.

## Modularity
- Before each implementation, determine where the new code belongs: in the existing file and package with the same responsibility (`ui/ar`, `ui/panels`, `ui/components`, `core/<domain>`), or in a new file.
- Do not add an unrelated responsibility to an existing file.
- Inform the author before implementing if you believe modularization is needed. Examples:
  - a file grows beyond approximately 300 lines;
  - a function or composable mixes several tasks;
  - logic is duplicated;
  - game rules appear outside `:core`.
- Propose the split and carry it out only when the author requests it.
- Modularization must reorganize code without changing behavior: the app must still compile and all tests must still pass. Explain which code was moved and where.

## Technical Rules
- No Unity, C#, AR Foundation, or game engines.
- The grid, A*, and depth projection belong in the pure Kotlin `:core` module, without Android imports.
- `:core` receives prepared data (depth, taps, time) and must never access ARCore or Android directly.
- Game positions (rover, destination, path, obstacles) are relative to the floor anchor, not world coordinates.
- The UI only displays state and dispatches actions; game rules do not belong in UI code.
- If depth fails, warn the player and retain the manual obstacle; never claim real obstacles were detected.
- Pin dependency versions; SceneView evolves quickly, so consult the documentation/`llms.txt` for the installed version rather than generic internet examples.
- Write code, identifiers, and documentation in English.

## Commands
Run from `game/`:
- Logic tests: `./gradlew :core:test`
- Build APK: `./gradlew :app:assembleDebug`
- Install on phone: `./gradlew :app:installDebug` (or `adb install -r app/build/outputs/apk/debug/app-debug.apk`)
- App logs: `adb logcat -s RoverQuest`

Versions are defined in `game/gradle/libs.versions.toml`; `compileSdk`/`minSdk` are in `game/app/build.gradle.kts`.

## README Badges
Whenever a technology or its version is changed, added, removed, or replaced, update the badges in `README.md` in the same commit so they always reflect the actual versions used in the code.
