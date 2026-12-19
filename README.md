<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/readme/roverquest-rover-and-flag.png">
    <source media="(prefers-color-scheme: light)" srcset="assets/readme/roverquest-app-icon-ligth.png">
    <img src="assets/readme/roverquest-app-icon-ligth.png" alt="RoverQuest app icon" width="30%">
  </picture>
</p>

<h1 align="center">RoverQuest</h1>

<p align="center">
  <img src="assets/badge/badge_em-construcao-azul-v1.svg" alt="Under development">
  <a href="https://github.com/lianeheidemann/rover-quest-mr/releases/latest"><img src="assets/badge/badge_download-apk-demo-v1.svg" alt="Download the demo APK"></a>
  <a href="https://github.com/lianeheidemann/rover-quest-mr/actions/workflows/ci.yml"><img src="https://raw.githubusercontent.com/lianeheidemann/rover-quest-mr/badges/ci.svg" alt="CI"></a>
  <br>
  <br><img width="100%" alt="Caution banner" src="assets/fun/caution-tape/caution-tape-larga-v4.svg" />
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.4.21">
  <img src="https://img.shields.io/badge/Android-minSdk%2024%20%7C%20compileSdk%2037.2-3DDC84?logo=android&logoColor=white" alt="Android minSdk 24, compileSdk 37.2">
  <img src="https://img.shields.io/badge/ARCore-1.57.0-4285F4?logo=google&logoColor=white" alt="ARCore 1.57.0">
  <img src="https://img.shields.io/badge/SceneView-4.64.0-00897B" alt="SceneView 4.64.0"><br>
  <img src="https://img.shields.io/badge/Jetpack%20Compose-BOM%202026.09.00-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose BOM 2026.09.00">
  <img src="https://img.shields.io/badge/Gradle-9.8.2-02303A?logo=gradle&logoColor=white" alt="Gradle 9.8.2">
  <img src="https://img.shields.io/badge/AGP-9.5.0-3DDC84?logo=android&logoColor=white" alt="Android Gradle Plugin 9.5.0">
</p>

<p align="center">
  A mixed reality game for Android where you guide a little virtual rover around your home: it senses real-world objects and finds its own way around them.
</p>

## The game

Your home becomes the game level. Real boxes, books, and cushions turn into obstacles for a little virtual rover that perceives its surroundings and finds its own path.

| Mode | How to play | What makes it special |
| --- | --- | --- |
| 🧱 **Build a Maze** | Arrange real objects to make the rover's path as long as possible without blocking it completely. The longer the route, the more points you earn. | You design the level, and every round is different. |
| 🔋 **Collection** | Batteries and crystals appear on the floor. Choose the collection order and beat the clock. | Fast-paced strategy: the rover follows your commands, but you make the decisions. |
| 👀 **Hide and Seek** | Items hide behind your furniture and only become visible when you move around it. | Virtual objects hide behind real ones, as though they were actually there. |

**The rover has a personality:** it gets curious while exploring, startles at obstacles, and celebrates when it reaches its destination.

> 🚧 Under development: the modes above are planned gameplay concepts and have not yet been implemented.

## Beta version

<p align="center">
  <img width="30%" src="https://github.com/lianeheidemann/readme-components/blob/develop/material/my-creations/image/cute-bunny-v1.png" ><img src="assets/interface/interface-v2.webp" alt="RoverQuest beta: detected floor, placed rover and destination, and a route around a virtual obstacle" width="40%">
</p>

> **Already working:** floor detection, tap-to-place rover and destination, A* pathfinding, real-world obstacles detected through the camera (depth), and the rover driving around them to the flag, with a choice of speed (1x, 1.5x, 2x).  
> **In development:** gameplay modes.

## Requirements

| Item | Requirement |
| --- | --- |
| Android | 7.0 or later |
| ARCore | Required: your device must appear on the [supported devices list](https://developers.google.com/ar/devices) |
| App | [Google Play Services for AR](https://play.google.com/store/apps/details?id=com.google.ar.core) must be installed |

Tested on the Galaxy S23 Ultra. To install, download the APK from [Releases](https://github.com/lianeheidemann/rover-quest-mr/releases/latest) and allow installation from unknown sources.

## Where to play

> [!IMPORTANT]
> The rover perceives its surroundings through your phone's camera. Choose a suitable place to help it track the environment reliably.

| ✅ Recommended | ❌ Avoid |
| --- | --- |
| A well-lit room, in daylight or with the lights on | Dim lighting, backlighting, or strong sunlight shining directly into the camera |
| A textured floor (wood, carpet, or patterned tiles) | Smooth, solid-colored, shiny, or reflective floors |
| An open area of about 2 × 2 m, with room to walk around | Narrow hallways or corners where you cannot move around |
| Large, opaque obstacles: boxes, stacked books, cushions | Glass, mirrors, thin objects (chair legs, cables), or very small objects |
| A mostly static scene while playing | People or pets moving in front of the camera |

**Tips:** before placing the rover, slowly point and move your phone over the floor until white tracking dots appear. Keep your phone approximately 0.5–3 m from obstacles. If a tracking-lost warning appears, slowly aim the camera back at the floor.

## License

Distributed under the [MIT License](LICENSE). Interface icons are from [Material Design](https://fonts.google.com/icons) ([Apache 2.0](https://www.apache.org/licenses/LICENSE-2.0)).
