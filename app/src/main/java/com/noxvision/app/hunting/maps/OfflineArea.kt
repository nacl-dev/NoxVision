package com.noxvision.app.hunting.maps

import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.floor
import kotlin.math.tan

/** Map tile address (Web Mercator). */
data class Tile(val zoom: Int, val x: Int, val y: Int)

/** The tiles needed to use an area of the map without a connection. */
class OfflineArea private constructor(val maxZoom: Int, private val ranges: List<ZoomRange>) {

    private class ZoomRange(val zoom: Int, val xs: IntRange, val ys: IntRange) {
        val count: Long get() = xs.count().toLong() * ys.count()
    }

    val tileCount: Int = ranges.sumOf { it.count }.toInt()

    fun tiles(): Sequence<Tile> = ranges.asSequence().flatMap { range ->
        range.xs.asSequence().flatMap { x -> range.ys.asSequence().map { y -> Tile(range.zoom, x, y) } }
    }

    companion object {
        const val MIN_ZOOM = 8

        /** Paths and hides are readable from here on; a save with less detail is refused. */
        const val USEFUL_ZOOM = 15
        const val MAX_ZOOM = 17

        /** Keeps a single save small (roughly 50 MB) and fair to the public server. */
        const val MAX_TILES = 2_500

        /**
         * Plans the given area with as much detail as [MAX_TILES] permits, or returns null if the
         * area is too large to be saved with useful detail.
         */
        fun plan(north: Double, south: Double, west: Double, east: Double): OfflineArea? {
            // West beyond east means the view crosses the date line; not a hunting ground.
            if (north <= south || east <= west) return null
            val ranges = mutableListOf<ZoomRange>()
            var total = 0L
            for (zoom in MIN_ZOOM..MAX_ZOOM) {
                val range = ZoomRange(
                    zoom,
                    xs = tileX(west, zoom)..tileX(east, zoom),
                    ys = tileY(north, zoom)..tileY(south, zoom)
                )
                if (total + range.count > MAX_TILES) break
                total += range.count
                ranges += range
            }
            val maxZoom = ranges.lastOrNull()?.zoom ?: return null
            return if (maxZoom < USEFUL_ZOOM) null else OfflineArea(maxZoom, ranges)
        }

        internal fun tileX(longitude: Double, zoom: Int): Int {
            val n = 1 shl zoom
            return floor((longitude + 180.0) / 360.0 * n).toInt().coerceIn(0, n - 1)
        }

        internal fun tileY(latitude: Double, zoom: Int): Int {
            val n = 1 shl zoom
            val rad = Math.toRadians(latitude.coerceIn(-85.05112878, 85.05112878))
            return floor((1.0 - asinh(tan(rad)) / PI) / 2.0 * n).toInt().coerceIn(0, n - 1)
        }
    }
}
