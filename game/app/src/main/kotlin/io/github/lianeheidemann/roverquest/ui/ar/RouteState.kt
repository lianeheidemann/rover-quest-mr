package io.github.lianeheidemann.roverquest.ui.ar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import io.github.lianeheidemann.roverquest.core.floor.FloorPoint
import io.github.lianeheidemann.roverquest.core.nav.MotionStatus
import io.github.lianeheidemann.roverquest.core.nav.OccupancyGrid
import io.github.lianeheidemann.roverquest.core.nav.RoutePlan
import io.github.lianeheidemann.roverquest.core.nav.buildGrid
import io.github.lianeheidemann.roverquest.core.nav.gridColors
import io.github.lianeheidemann.roverquest.core.nav.planRoute
import io.github.lianeheidemann.roverquest.core.nav.samplePoints

/** Distance between the dots that draw the route on the floor. */
private const val ROUTE_DOT_SPACING = 0.08f

/**
 * The planned route and what is drawn of it.
 *
 * @param overlay the debug map, or `null` while it is hidden.
 * @param hiddenDots dots the rover already drove over, from the start of [routeDots].
 */
internal class RouteState(
    val route: RoutePlan?,
    val overlay: MapOverlayData?,
    val routeDots: List<FloorPoint>,
    val hiddenDots: Int,
)

/** One planning grid and the route planned on it, built together so the grid is built once. */
private class Planned(val grid: OccupancyGrid?, val route: RoutePlan?)

/**
 * Plans the route with `:core` from the game and the depth map, keeps planning from where the
 * rover is, and makes a driving rover follow each replanned route.
 */
@Composable
internal fun rememberRouteState(game: GameState, depth: DepthMapper, showMap: Boolean): RouteState {
    val setup = game.setup
    val motion = game.motion
    val map = depth.obstacleMap.takeIf { depth.mapping }

    // The grid is needed for a route (both placed) or for the debug map.
    val planned = remember(setup, depth.mapVersion, depth.mapping, game.routeStart, showMap) {
        val routable = setup.roverPlaced && setup.destination != null
        val grid = if (routable || showMap) buildGrid(setup, map, game.routeStart) else null
        val route = if (routable && grid != null) planRoute(setup, grid, map, game.routeStart) else null
        Planned(grid, route)
    }
    val route = planned.route

    // Rebuilt when the rover stops somewhere new too; while it drives, the map's own refresh
    // (at most once per second) is enough and keeps the many quads from being rebuilt every frame.
    val overlayStart = game.routeStart.takeUnless { motion.isRunning }
    val overlay = remember(setup, depth.overlayVersion, depth.mapping, showMap, overlayStart) {
        planned.grid?.takeIf { showMap }?.let { MapOverlayData(gridColors(it, map), it.size) }
    }

    // No dots once arrived: the rover stops just short of the flag, with nothing left to drive.
    val arrived = motion.status == MotionStatus.ARRIVED
    val routeDots = remember(route, arrived) {
        if (arrived) emptyList()
        else (route as? RoutePlan.Route)?.let { samplePoints(it.points, ROUTE_DOT_SPACING) }.orEmpty()
    }
    // Dots the rover already drove over are hidden; dot i sits (i + 1) spacings along the route.
    val hiddenDots = if (motion.isRunning) (motion.progress / ROUTE_DOT_SPACING).toInt() else 0

    // Keep planning from the rover, and follow replanned routes while driving.
    LaunchedEffect(motion.status) { game.onMotionStatusChanged() }
    LaunchedEffect(setup, depth.mapVersion) { game.onPlanInputsChanged() }
    LaunchedEffect(route) { game.onRouteChanged(route) }

    return RouteState(route, overlay, routeDots, hiddenDots)
}
