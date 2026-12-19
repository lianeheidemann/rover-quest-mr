package io.github.lianeheidemann.roverquest.ui.ar

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.ar.core.TrackingState
import io.github.lianeheidemann.roverquest.core.depth.depthNotice
import io.github.lianeheidemann.roverquest.core.floor.SetupHint
import io.github.lianeheidemann.roverquest.core.floor.SetupPhase
import io.github.lianeheidemann.roverquest.core.floor.setupHint
import io.github.lianeheidemann.roverquest.core.nav.MotionStatus
import io.github.lianeheidemann.roverquest.core.nav.RoutePlan
import io.github.lianeheidemann.roverquest.core.nav.canStart
import io.github.lianeheidemann.roverquest.ui.depthLabel
import io.github.lianeheidemann.roverquest.ui.depthNoticeLabel
import io.github.lianeheidemann.roverquest.ui.floorEstimateLabel
import io.github.lianeheidemann.roverquest.ui.hintLabel
import io.github.lianeheidemann.roverquest.ui.panels.DepthOverlay
import io.github.lianeheidemann.roverquest.ui.panels.DiagnosticPanel
import io.github.lianeheidemann.roverquest.ui.panels.SetupPanel
import io.github.lianeheidemann.roverquest.ui.panels.StatusBar
import io.github.lianeheidemann.roverquest.ui.rejectionLabel
import io.github.lianeheidemann.roverquest.ui.trackingLabel

/**
 * The game screen: the AR session, the 3D scene and the panels. It wires the state holders
 * ([GameState], [DepthMapper], [SessionRecordings], [ArSessionState]) to the scene and the panels.
 */
@Composable
fun ArScreen(onSessionFailed: (String) -> Unit) {
    val game = rememberGameState()
    val depth = rememberDepthMapper()
    val recordings = rememberSessionRecordings()
    val session = rememberArSessionState()

    // Screen options.
    var diagnosticOn by remember { mutableStateOf(false) }
    var showMap by remember { mutableStateOf(false) }
    // Phone torch, for playing in dim rooms: more light also helps tracking and depth.
    var torchOn by remember { mutableStateOf(false) }

    val setup = game.setup
    val motion = game.motion
    val planned = rememberRouteState(game, depth, showMap)
    val route = planned.route

    val tracking = session.cameraTracking && game.anchorState == TrackingState.TRACKING
    RunRoverAnimations(game, route, tracking)

    fun restart() {
        game.restart()
        depth.resetMap()
    }

    fun setDiagnostic(on: Boolean) {
        if (!on) recordings.stop()
        diagnosticOn = on
        depth.clearReport()
    }

    // A new AR session starts with no planes and no anchors, so everything tied to the old
    // session (floor, rover, destination, depth) starts over.
    fun forgetSession() {
        recordings.stop()
        game.newGame()
        depth.resetMap()
        session.forget()
        depth.clearReport()
    }

    fun leavePlayback() {
        forgetSession()
        recordings.playback = null
    }

    fun toggleReplay() {
        if (recordings.playback != null) {
            leavePlayback()
        } else {
            val file = recordings.last ?: return
            forgetSession()
            recordings.playback = file
        }
    }

    /** Drops every detected floor and starts scanning again, for when ARCore picked a bad area. */
    fun chooseNewArea() {
        forgetSession()
        session.startNewSession()
        Log.i(TAG, "Scanning a new area")
    }

    val hint = setupHint(
        setup = setup,
        cameraTracking = session.cameraTracking,
        anchorStopped = game.anchorState == TrackingState.STOPPED,
        floorDetected = session.floorDetected,
        aimingAtFloor = session.reticleHit != null,
        routeBlocked = route is RoutePlan.Blocked,
        routeNeedsScan = route is RoutePlan.NeedsScan,
        driving = motion.isRunning,
        arrived = motion.status == MotionStatus.ARRIVED,
        greeting = game.greeting != null,
    )

    Box(modifier = Modifier.fillMaxSize()) {
        ArSessionView(
            state = session,
            game = game,
            depth = depth,
            recordings = recordings,
            diagnosticOn = diagnosticOn,
            showMap = showMap,
            torchOn = torchOn,
            onPlaybackFailed = ::leavePlayback,
            onSessionFailed = onSessionFailed,
        ) {
            ArSceneContent(
                viewSize = session.viewSize,
                onReticleHit = { session.reticleHit = it },
                anchorPose = session.anchorPose,
                anchorTracking = game.anchorState == TrackingState.TRACKING,
                roverPose = game.roverPose(route),
                roverLift = game.dance?.lift ?: 0f,
                setup = setup,
                routeDots = planned.routeDots,
                hiddenDots = planned.hiddenDots,
                overlay = planned.overlay,
            )
        }

        if (diagnosticOn) {
            depth.colored?.let { DepthOverlay(it) }
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StatusBar(
                tracking = session.cameraTracking,
                trackingText = trackingLabel(session.trackingState, session.failureReason),
                // Before the area is accepted only the torch is offered: it helps find the floor.
                // While replaying, the depth switch stays: its panel is the way back to the live camera.
                showGameTools = setup.areaConfirmed || recordings.playback != null,
                diagnosticOn = diagnosticOn,
                onToggleDiagnostic = { setDiagnostic(!diagnosticOn) },
                torchOn = torchOn,
                onToggleTorch = { torchOn = !torchOn },
                showMap = showMap,
                onToggleMap = {
                    showMap = !showMap
                    depth.refreshOverlay()
                },
                canChooseNewArea = recordings.playback == null,
                onNewArea = ::chooseNewArea,
                speed = game.speed,
                onSpeedChange = { game.speed = it },
            )
            // A replay starts over at the area question: the panel must stay to go back to live.
            if (diagnosticOn && (setup.areaConfirmed || recordings.playback != null)) {
                DiagnosticPanel(
                    report = depth.report,
                    // Floor estimate from depth, to see on the phone whether it stays steady.
                    supportText = depthLabel(depth.support) +
                        if (game.floorAnchor != null && depth.mapping) " · " + floorEstimateLabel(depth.floorLevel) else "",
                    recording = recordings.recording,
                    recordingError = recordings.error,
                    playingBack = recordings.playback != null,
                    canReplay = recordings.last != null,
                    onToggleRecording = recordings::toggle,
                    onToggleReplay = ::toggleReplay,
                )
            }
        }

        SetupPanel(
            hintText = hintLabel(hint, (route as? RoutePlan.Blocked)?.reason),
            warning = hint == SetupHint.TRACKING_LOST || hint == SetupHint.ANCHOR_LOST,
            rejectionText = game.rejection?.let(::rejectionLabel),
            noteText = depthNoticeLabel(depthNotice(depth.support, depth.receiving, setup.roverPlaced)),
            searching = hint == SetupHint.SCAN_FLOOR,
            confirmingArea = hint == SetupHint.CONFIRM_AREA,
            // Only an area the circle is on can be accepted.
            canConfirm = session.reticleHit != null,
            // Until the rover is placed there is always a way back to scanning.
            showNewArea = setup.phase == SetupPhase.PLACE_ROVER && recordings.playback == null,
            onConfirmArea = game::confirmArea,
            onNewArea = ::chooseNewArea,
            tapMode = game.tapMode.takeIf { setup.roverPlaced && game.greeting == null },
            onTapModeChange = game::selectTapMode,
            hasObstacle = setup.obstacle != null,
            onRemoveObstacle = game::removeObstacle,
            // A lost anchor never comes back, so a greeting would wait forever: ↻ must still show.
            showRestart = setup.roverPlaced && (game.greeting == null || hint == SetupHint.ANCHOR_LOST),
            onRestart = ::restart,
            canGo = canStart(setup, route, motion),
            driving = motion.isRunning,
            onGo = { game.go(route) },
            onStop = game::stop,
            // The area question is the one decision on screen: centered, so it is not missed.
            modifier = Modifier.align(if (hint == SetupHint.CONFIRM_AREA) Alignment.Center else Alignment.BottomCenter),
        )
    }
}
