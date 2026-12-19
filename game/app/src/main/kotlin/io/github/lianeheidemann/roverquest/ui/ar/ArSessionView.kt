package io.github.lianeheidemann.roverquest.ui.ar

import android.util.Log
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.google.ar.core.Config
import com.google.ar.core.HitResult
import com.google.ar.core.Plane
import com.google.ar.core.Pose
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState
import io.github.lianeheidemann.roverquest.core.floor.SetupPhase
import io.github.lianeheidemann.roverquest.core.startup.DepthSupport
import io.github.sceneview.ar.ARSceneScope
import io.github.sceneview.ar.ARSceneView
import io.github.sceneview.rememberOnGestureListener
import kotlin.math.abs

/** What ARCore reports about the running session. Written by [ArSessionView], read by the screen. */
@Stable
internal class ArSessionState {
    var trackingState by mutableStateOf(TrackingState.PAUSED)
    var failureReason by mutableStateOf<TrackingFailureReason?>(null)

    /** A floor surface is tracked right now. */
    var floorDetected by mutableStateOf(false)

    /** Where the placement reticle hits the floor, or `null` when it does not. */
    var reticleHit by mutableStateOf<HitResult?>(null)
    var viewSize by mutableStateOf(IntSize.Zero)

    /** World pose of the floor anchor while it tracks, or `null` without one. */
    var anchorPose by mutableStateOf<Pose?>(null)
        private set

    /** Bumped to start a brand-new AR session, which forgets every detected floor. */
    var generation by mutableIntStateOf(0)
        private set

    val cameraTracking: Boolean get() = trackingState == TrackingState.TRACKING

    /** A new session starts with no planes and no tracking yet. */
    fun forget() {
        floorDetected = false
        reticleHit = null
        trackingState = TrackingState.PAUSED
        failureReason = null
        anchorPose = null
    }

    /**
     * Follows the floor anchor. Its pose drifts a little every frame; changes too small to see are
     * ignored so the 3D scene is not recomposed for nothing.
     */
    fun followAnchor(pose: Pose?) {
        val last = anchorPose
        if (pose == null || last == null || moved(last, pose)) anchorPose = pose
    }

    fun startNewSession() {
        generation++
    }
}

/** Pose changes below this, in meters or quaternion units (about 0.1°), are not visible. */
private const val POSE_EPSILON = 0.001f

private fun moved(a: Pose, b: Pose): Boolean =
    abs(a.tx() - b.tx()) > POSE_EPSILON || abs(a.ty() - b.ty()) > POSE_EPSILON || abs(a.tz() - b.tz()) > POSE_EPSILON ||
        abs(a.qx() - b.qx()) > POSE_EPSILON || abs(a.qy() - b.qy()) > POSE_EPSILON ||
        abs(a.qz() - b.qz()) > POSE_EPSILON || abs(a.qw() - b.qw()) > POSE_EPSILON

@Composable
internal fun rememberArSessionState(): ArSessionState = remember { ArSessionState() }

/**
 * The AR camera view and its session: configures ARCore, records what it reports into [state],
 * feeds each frame to [depth] and [recordings], and forwards taps to [game]. [content] draws the
 * 3D scene.
 */
@Composable
internal fun ArSessionView(
    state: ArSessionState,
    game: GameState,
    depth: DepthMapper,
    recordings: SessionRecordings,
    diagnosticOn: Boolean,
    showMap: Boolean,
    torchOn: Boolean,
    onPlaybackFailed: () -> Unit,
    onSessionFailed: (String) -> Unit,
    content: @Composable ARSceneScope.() -> Unit,
) {
    // The session callbacks may outlive this composition: they must read the latest values.
    val diagnostics by rememberUpdatedState(diagnosticOn)
    val mapShown by rememberUpdatedState(showMap)
    val playbackFailed by rememberUpdatedState(onPlaybackFailed)
    val sessionFailed by rememberUpdatedState(onSessionFailed)
    // A new session is needed to switch between live camera and a recorded session, and to
    // forget the detected floor ("Resetar jogo"): ARCore cannot drop planes otherwise.
    key(recordings.playback, state.generation) {
        ARSceneView(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { state.viewSize = it },
            planeFindingMode = Config.PlaneFindingMode.HORIZONTAL,
            // Floor dots show where the rover can go; hide them once both are placed.
            planeRenderer = game.setup.phase != SetupPhase.READY,
            onSessionCreated = { session ->
                val support = DepthSupport.from(
                    automatic = session.isDepthModeSupported(Config.DepthMode.AUTOMATIC),
                    raw = session.isDepthModeSupported(Config.DepthMode.RAW_DEPTH_ONLY),
                )
                depth.support = support
                Log.i(TAG, "Depth support: $support")
            },
            playbackDataset = recordings.playback,
            onPlaybackFailed = { exception ->
                Log.e(TAG, "Playback failed", exception)
                playbackFailed()
            },
            // Depth feeds the obstacle map (Part 5) and the diagnostics (Part 4).
            // ARSceneView downgrades it to DISABLED where it is not supported.
            depthMode = Config.DepthMode.AUTOMATIC,
            // ARCore silently keeps the torch off on devices that cannot drive it.
            flashMode = if (torchOn) Config.FlashMode.TORCH else Config.FlashMode.OFF,
            onSessionUpdated = { session, frame ->
                recordings.record(session)
                frame.camera.pose.getTranslation(game.cameraPosition, 0)
                val anchor = game.floorAnchor
                if (anchor != null && anchor.trackingState != game.anchorState) game.anchorState = anchor.trackingState
                when {
                    anchor == null -> state.followAnchor(null)
                    anchor.trackingState == TrackingState.TRACKING -> state.followAnchor(anchor.pose)
                    // Not tracking: keep the last pose; the scene hides the rover until it tracks again.
                }
                if (diagnostics || anchor != null) depth.update(frame, anchor, diagnostics, mapShown)
                val tracking = frame.camera.trackingState
                if (tracking != state.trackingState) state.trackingState = tracking
                // Live, not latched: in a dark room ARCore can see the floor for a moment and
                // lose it again, and the player must not be asked to aim at a floor that is gone.
                val floorNow = session.getAllTrackables(Plane::class.java).any {
                    it.type == Plane.Type.HORIZONTAL_UPWARD_FACING &&
                        it.trackingState == TrackingState.TRACKING
                }
                if (floorNow != state.floorDetected) state.floorDetected = floorNow
            },
            onTrackingFailureChanged = { state.failureReason = it },
            onSessionFailed = { exception ->
                Log.e(TAG, "AR session failed", exception)
                sessionFailed(exception.message ?: exception::class.java.simpleName)
            },
            onGestureListener = rememberOnGestureListener(
                onSingleTapConfirmed = { _, _ ->
                    game.onTap(state.reticleHit, cameraTracking = state.cameraTracking)
                },
            ),
            content = content,
        )
    }
}
