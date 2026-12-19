package io.github.lianeheidemann.roverquest.ui.ar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize
import com.google.ar.core.HitResult
import com.google.ar.core.Plane
import com.google.ar.core.Pose
import io.github.lianeheidemann.roverquest.core.floor.FloorPoint
import io.github.lianeheidemann.roverquest.core.floor.FloorSetup
import io.github.lianeheidemann.roverquest.core.nav.ROUTE_CELL_SIZE
import io.github.lianeheidemann.roverquest.core.nav.RoverPose
import io.github.sceneview.ar.ARSceneScope
import io.github.sceneview.ar.arcore.position
import io.github.sceneview.ar.arcore.rotation
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Size
import io.github.sceneview.rememberModelInstance

private val FLOOR = setOf(Plane.Type.HORIZONTAL_UPWARD_FACING)

/** Lightweight rover model; generated from `models-src/rover-mini.glb` (see game/README.md). */
private const val ROVER_MODEL_ASSET = "models/rover-mini-lite.glb"

/** The model's largest side, in meters; its footprint then fits the rover's 10 cm radius. */
private const val ROVER_MODEL_SIZE = 0.2f

/** Turn around the vertical axis so the model's front (its +X side, seen on the phone) faces -Z. */
private const val ROVER_MODEL_YAW = 90f

/** Destination flag; generated from `models-src/destination-flag.glb` (see game/README.md). */
private const val DESTINATION_MODEL_ASSET = "models/destination-flag-lite.glb"

/** Height of the destination flag, in meters. */
private const val DESTINATION_MODEL_SIZE = 0.3f

/** The debug map overlay: one color per cell of a square grid. */
internal class MapOverlayData(val colors: IntArray, val gridSize: Int)

/**
 * The 3D scene: the placement reticle and, on the floor anchor, the rover, the destination flag,
 * the manual obstacle, the route dots and the debug map. Only draws; the state comes from outside.
 *
 * The rover and flag models stay in the scene for the whole AR session and are only hidden:
 * SceneView destroys a model's entities together with its node, and a model reloaded into the same
 * scene came back too small or out of place after a restart. So the scene follows the anchor's pose
 * with a plain node that never leaves, instead of an `AnchorNode`, which is rebuilt for each anchor.
 *
 * @param anchorPose world pose of the floor anchor, or `null` without one.
 * @param anchorTracking the floor anchor is tracking; everything on it is hidden otherwise.
 * @param roverLift how high the rover is off the floor (its victory hops), in meters.
 * @param hiddenDots dots the rover already drove over, from the start of [routeDots].
 */
@Composable
internal fun ARSceneScope.ArSceneContent(
    viewSize: IntSize,
    onReticleHit: (HitResult?) -> Unit,
    anchorPose: Pose?,
    anchorTracking: Boolean,
    roverPose: RoverPose,
    roverLift: Float,
    setup: FloorSetup,
    routeDots: List<FloorPoint>,
    hiddenDots: Int,
    overlay: MapOverlayData?,
) {
    val roverBody = remember(materialLoader) {
        materialLoader.createColorInstance(Color(0xFFF5A623), roughness = 0.5f)
    }
    val roverEye = remember(materialLoader) {
        materialLoader.createColorInstance(Color(0xFF263238), roughness = 0.3f)
    }
    val destinationMark = remember(materialLoader) {
        materialLoader.createColorInstance(Color(0xFF00C853), roughness = 0.6f)
    }
    val obstacleMark = remember(materialLoader) {
        materialLoader.createColorInstance(Color(0xFFE53935).copy(alpha = 0.7f), roughness = 0.8f)
    }
    val routeMark = remember(materialLoader) {
        materialLoader.createUnlitColorInstance(Color(0xFF29B6F6))
    }
    val reticleMark = remember(materialLoader) {
        materialLoader.createUnlitColorInstance(Color.White.copy(alpha = 0.8f))
    }
    val roverModel = rememberModelInstance(modelLoader, ROVER_MODEL_ASSET)
    val destinationModel = rememberModelInstance(modelLoader, DESTINATION_MODEL_ASSET)
    // Kept while the flag is hidden, so its node does not leave the scene with the destination.
    var flagAt by remember { mutableStateOf(FloorPoint.ORIGIN) }
    setup.destination?.let { flagAt = it }

    // Always on: after both are placed, a tap moves the destination or the obstacle.
    if (viewSize != IntSize.Zero) {
        ReticleNode(
            xPx = viewSize.width / 2f,
            yPx = viewSize.height / 2f,
            planeTypes = FLOOR,
            onHitResultChanged = onReticleHit,
        ) {
            CylinderNode(radius = 0.05f, height = 0.002f, materialInstance = reticleMark)
        }
    }

    Node(
        position = anchorPose?.position ?: Position(),
        rotation = anchorPose?.rotation ?: Rotation(),
        isVisible = anchorPose != null && anchorTracking,
    ) {
        val model = roverModel
        // The rover turns to face where it will go: the route, or the destination.
        Node(
            position = Position(x = roverPose.position.x, y = roverLift, z = roverPose.position.z),
            rotation = Rotation(y = roverPose.heading),
            isVisible = setup.roverPlaced,
        ) {
            if (model != null) {
                // Standing on the floor at the anchor origin, facing -Z.
                ModelNode(
                    modelInstance = model,
                    scaleToUnits = ROVER_MODEL_SIZE,
                    centerOrigin = Position(0f, -1f, 0f),
                    rotation = Rotation(y = ROVER_MODEL_YAW),
                )
            } else {
                // Simple rover while the model loads (or if it fails); the sphere marks its front (-Z).
                CubeNode(
                    size = Size(0.12f, 0.06f, 0.16f),
                    center = Position(y = 0.03f),
                    materialInstance = roverBody,
                )
                SphereNode(
                    radius = 0.02f,
                    position = Position(y = 0.05f, z = -0.07f),
                    materialInstance = roverEye,
                )
            }
        }
        setup.obstacle?.let { obstacle ->
            // Virtual stand-in for a real box, for testing without depth.
            CubeNode(
                size = Size(FloorSetup.OBSTACLE_SIZE, 0.20f, FloorSetup.OBSTACLE_SIZE),
                center = Position(y = 0.10f),
                position = Position(x = obstacle.x, z = obstacle.z),
                materialInstance = obstacleMark,
            )
        }
        overlay?.let {
            MapOverlay(
                colors = it.colors,
                gridSize = it.gridSize,
                cellSize = ROUTE_CELL_SIZE,
                halfSize = FloorSetup.PLAY_AREA_HALF_SIZE,
            )
        }
        routeDots.forEachIndexed { index, dot ->
            if (index >= hiddenDots) key(dot) {
                CylinderNode(
                    radius = 0.015f,
                    height = 0.003f,
                    position = Position(x = dot.x, y = 0.002f, z = dot.z),
                    materialInstance = routeMark,
                )
            }
        }
        val flag = destinationModel
        if (flag != null) {
            // Standing on the floor at the destination; hidden, not removed, without one.
            ModelNode(
                modelInstance = flag,
                scaleToUnits = DESTINATION_MODEL_SIZE,
                centerOrigin = Position(0f, -1f, 0f),
                position = Position(x = flagAt.x, z = flagAt.z),
                isVisible = setup.destination != null,
            )
        } else {
            setup.destination?.let { destination ->
                // Simple marker while the model loads (or if it fails).
                CylinderNode(
                    radius = 0.08f,
                    height = 0.004f,
                    position = Position(x = destination.x, y = 0.002f, z = destination.z),
                    materialInstance = destinationMark,
                )
                CylinderNode(
                    radius = 0.006f,
                    height = 0.25f,
                    position = Position(x = destination.x, y = 0.125f, z = destination.z),
                    materialInstance = destinationMark,
                )
            }
        }
    }
}
