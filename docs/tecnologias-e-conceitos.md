# RoverQuest Technologies and Concepts

**RoverQuest** is an Android game where a virtual rover is placed on the floor, given a destination, and tasked with finding a route. The idea behind **mixed reality** is that its path must account for the physical environment, including a real box blocking its way, rather than just virtual objects displayed on the screen.

To understand the project, follow the processing pipeline: **track the phone's location, determine where the player tapped, anchor the rover in space, interpret obstacles, and calculate a route**.

## 1. Core Mixed Reality Concepts

### Spatial Tracking and SLAM

To keep a virtual object in the same place as you walk around a room, the app must estimate **where the phone is and which direction it is facing**. ARCore combines camera images and motion sensors to update this estimate continuously. This form of localization and environmental mapping is related to **SLAM** (*Simultaneous Localization and Mapping*).

An object's position and orientation together form its **pose**. AR tracking uses six degrees of freedom (**6DoF**): three positional axes (x, y, z) and three rotational axes. When tracking is lost, virtual object placement becomes unreliable.

### Plane Detection

ARCore searches for regions corresponding to approximately flat surfaces, such as floors, tables, and walls. RoverQuest uses **upward-facing horizontal planes** to select where the rover can be placed.

Detecting a plane **does not mean semantically recognizing the floor** or guaranteeing that the surface is clear: a box might be sitting on the detected plane.

### Hit Tests (Raycasting): Turning a Screen Tap into a Floor Position

A tap happens at a **2D screen coordinate**, but the rover needs a **3D position in the environment**. A **[hit test](https://developers.google.com/ar/develop/hit-test)** bridges that gap: ARCore casts a ray from the camera in the direction associated with the tapped pixel and looks for intersections with known geometry.

An intersection result (*hit result*) includes the **pose of the hit point**. RoverQuest is interested in results on the **floor plane**. This is how a tap specifies where to place the rover or its destination instead of merely drawing an object at a screen coordinate.

ARCore can also return results from **feature points** or **depth points**, when available. These are different ways of finding a spatial position; **a hit test is not collision detection or obstacle recognition**.

A **reticle** is the visual marker showing the estimated placement location before the player confirms an action.

![Hit-test diagram: screen tap, projected ray, floor plane, and anchor creation.](images/hit-test.svg)

### Anchors, Coordinates, and Orientation

A hit-test position is expressed in ARCore's estimated **3D world space**. An **[anchor](https://developers.google.com/ar/develop/anchors)** keeps virtual content associated with that spatial reference even when ARCore refines its understanding of the environment.

In RoverQuest, an anchor is created when the player places the rover on the floor. The destination, route, and virtual obstacles use **coordinates relative to the same anchor**. For example, "50 cm in front of the rover" remains the same point in the local coordinate system even after the phone moves. Anchors reduce apparent drift but cannot eliminate tracking errors.

**In sequence:** ARCore detects a plane → the reticle indicates a possible placement point → the player taps → a hit test finds the 3D point → the app creates an anchor → virtual elements are rendered relative to it.

![Anchor and local coordinate diagram: the rover and route remain aligned with the environment as the phone moves.](images/ancora-coordenadas.svg)

## 2. How Does a Real Object Become an Obstacle on the Map?

Detecting the floor is not enough to identify a box sitting on it. RoverQuest therefore uses the **ARCore Depth API**, which estimates camera-to-scene distances across an image. **Raw Depth** provides less-processed measurements and a confidence map that helps assess measurement quality.

Each pixel with valid depth can be converted to a **3D point** using the camera's intrinsic parameters (the *pinhole* model). That point is then transformed into the floor anchor's coordinate system, allowing the app to estimate **height relative to the floor** rather than just distance from the phone.

In the implemented logic, points close to floor level (±3 cm) indicate free space, while points **5–40 cm above the floor** can indicate obstacles. The environment is represented by a **5 × 5 m occupancy grid** divided into 5 cm cells. Each cell can be **free, occupied, or unknown**.

![Diagram of the pipeline from camera image to depth map and occupancy grid.](images/profundidade-mapa.svg)

A single depth reading can be inaccurate. The map therefore accumulates evidence and requires **three net votes** before changing a cell's state. This stability mechanism, known as **hysteresis**, prevents obstacles from appearing and disappearing from one frame to the next. Areas the camera has not yet observed remain unknown; they are not automatically considered safe.

**Limitation:** glass, reflections, low-texture surfaces, and poor lighting can distort depth estimates. The app does not semantically identify a "chair" or a "box"; it estimates which regions of space are occupied.

## 3. How Does the Rover Find a Route?

After constructing the grid, the app decides which cells the rover can traverse. First, it applies **obstacle inflation**: blocked regions are expanded according to the rover's radius. This is necessary because a path safe for a mathematical point is not necessarily safe for a robot with physical width.

Next, the **A\* (*A-star*) algorithm** searches for a low-cost path from the starting point to the destination. It allows movement in eight directions but forbids diagonal moves that would cut through obstacle corners. The result is a sequence of positions subsequently drawn over the floor.

![A* path-planning diagram: the rover's route around an occupied region.](images/rota-obstaculo.svg)

With the depth map enabled, navigation uses only cells observed as free and may prompt the player to point the camera toward unknown areas. The player can also place a **manual obstacle** to test pathfinding without depth. In this test mode, the route may pass through unknown cells; this **does not confirm that the real floor is unobstructed**.

## 4. When Does This Become Mixed Reality?

**Augmented reality (AR)** overlays virtual content onto a view of the physical world. **Mixed reality (MR)** emphasizes spatial integration and interaction between the physical and virtual worlds. These terms can overlap; they are not entirely separate technologies.

In RoverQuest, **hit tests** give screen interactions real-world spatial meaning, and **anchors** keep the rover at its chosen location. **Depth** makes it possible to estimate whether a real object occupies part of the route. The goal is for that information to change the path calculated by **A\***. This responsiveness of virtual content to the physical environment is what makes RoverQuest a mixed reality concept.

Two related concepts help distinguish the different functions:

- **Occlusion:** a physical object appears in front of a virtual one, hiding the part behind it. This requires depth data and visual handling; **it is not the same as obstacle avoidance**.
- **Collision or physical interaction:** a virtual element responds to the presence of a physical surface or obstacle. In RoverQuest, the intended interaction is **path-planning-based avoidance**, not a full physics simulation.

The rover is not a physical robot. **Real-world obstacle detection** already has an implementation, but still requires on-device validation; **automatic movement** along the route is described here as a future step.

## 5. The Role of Each Technology

| Technology | Role in the project |
| --- | --- |
| **Kotlin** | Implements the Android app and positioning, mapping, and navigation algorithms. |
| **Gradle** | Builds the project and separates the Android app (`:app`) from Android-independent logic (`:core`). |
| **Jetpack Compose** | Displays controls, instructions, and session information over the camera feed. |
| **ARCore + Depth API** | Provide tracking, plane detection, anchors, and depth estimates. |
| **SceneView + Filament** | Integrate the AR session with rendering of 3D objects and paths. |
| **JUnit** | Tests algorithms in `:core` without needing a camera. |
| **GitHub Actions** | Automates tests, builds, and APK distribution. |

The module boundary is intentional: **`:app` receives ARCore data and renders the scene; `:core` turns coordinates into decisions**, such as classifying cells or calculating a route. This makes it possible to test algorithms independently.

**Project status (as recorded in this document):** floor placement, pathfinding around a virtual obstacle, and depth measurements have been validated on a phone. The real-obstacle map has been implemented but **still needs on-device validation**. Automatic rover movement along the path is described as a future step. Session recording and playback have not yet been validated on a device.

For implementation stages and technical details, see the [step-by-step guide](step-by-step.md) and [code README](../game/README.md). Library versions are listed in [`game/gradle/libs.versions.toml`](../game/gradle/libs.versions.toml).
