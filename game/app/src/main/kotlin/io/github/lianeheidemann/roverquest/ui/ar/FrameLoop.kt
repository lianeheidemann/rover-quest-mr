package io.github.lianeheidemann.roverquest.ui.ar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import io.github.lianeheidemann.roverquest.core.nav.RoutePlan

/** Longest time slice, in seconds, given to one frame: a stall does not make things jump. */
private const val MAX_FRAME_SECONDS = 0.1f

/**
 * Calls [onFrame] with the seconds since the previous frame, once per frame, while [active] and
 * until it returns `false`. Drives the rover, the greeting and the dance.
 */
@Composable
internal fun RunEachFrame(active: Boolean, onFrame: (seconds: Float) -> Boolean) {
    val latest by rememberUpdatedState(onFrame)
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        var last = 0L
        var keepGoing = true
        while (keepGoing) {
            withFrameNanos { now ->
                val seconds = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(MAX_FRAME_SECONDS)
                last = now
                keepGoing = latest(seconds)
            }
        }
    }
}

/**
 * Plays the rover's motion along [route], its greeting and its victory dance, one frame at a time.
 * Everything waits while [tracking] (camera and floor anchor) is lost.
 */
@Composable
internal fun RunRoverAnimations(game: GameState, route: RoutePlan?, tracking: Boolean) {
    RunEachFrame(game.motion.isRunning) { seconds -> game.stepMotion(seconds, tracking, route is RoutePlan.Route) }
    RunEachFrame(game.greeting != null) { seconds -> game.stepGreeting(seconds, tracking) }
    RunEachFrame(game.dance != null) { seconds -> game.stepDance(seconds, tracking) }
}
