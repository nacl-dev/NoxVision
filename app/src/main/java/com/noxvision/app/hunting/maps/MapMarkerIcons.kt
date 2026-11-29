package com.noxvision.app.hunting.maps

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import androidx.core.graphics.createBitmap

/**
 * Map symbols for hunting stands and waypoints, drawn in code so they follow the app accent
 * (amber or red light). They grow with the zoom level: osmdroid's default marker keeps a fixed
 * pixel size, so it looked smaller and smaller against the map the closer one zoomed in.
 */
object MapMarkerIcons {

    private const val MIN_DP = 26f
    private const val MAX_DP = 46f
    private const val MIN_SIZE_ZOOM = 12.0
    private const val MAX_SIZE_ZOOM = 18.0

    /** Icon edge length in dp for a zoom level, rounded to whole levels to limit redraws. */
    fun sizeDpFor(zoom: Double): Float {
        val z = zoom.toInt().toDouble().coerceIn(MIN_SIZE_ZOOM, MAX_SIZE_ZOOM)
        val t = ((z - MIN_SIZE_ZOOM) / (MAX_SIZE_ZOOM - MIN_SIZE_ZOOM)).toFloat()
        return MIN_DP + (MAX_DP - MIN_DP) * t
    }

    /** Round badge with a raised-hide silhouette: roof, cabin, two legs. */
    fun stand(resources: Resources, accent: Int, onAccent: Int, sizeDp: Float): BitmapDrawable {
        val size = (sizeDp * resources.displayMetrics.density).toInt().coerceAtLeast(8)
        val bmp = createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val s = size.toFloat()
        badge(c, s, accent, onAccent)

        val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = onAccent }
        // Roof
        val roof = Path().apply {
            moveTo(s * 0.30f, s * 0.38f)
            lineTo(s * 0.50f, s * 0.24f)
            lineTo(s * 0.70f, s * 0.38f)
            close()
        }
        c.drawPath(roof, glyph)
        // Cabin
        c.drawRect(s * 0.35f, s * 0.38f, s * 0.65f, s * 0.52f, glyph)
        // Legs, spread towards the ground
        glyph.strokeWidth = s * 0.055f
        glyph.strokeCap = Paint.Cap.ROUND
        c.drawLine(s * 0.39f, s * 0.52f, s * 0.33f, s * 0.76f, glyph)
        c.drawLine(s * 0.61f, s * 0.52f, s * 0.67f, s * 0.76f, glyph)
        // Rung
        c.drawLine(s * 0.37f, s * 0.64f, s * 0.63f, s * 0.64f, glyph)
        return BitmapDrawable(resources, bmp)
    }

    /** Smaller dot for tracking waypoints, so stands stay the dominant symbol. */
    fun waypoint(resources: Resources, accent: Int, onAccent: Int, sizeDp: Float): BitmapDrawable {
        val size = (sizeDp * 0.7f * resources.displayMetrics.density).toInt().coerceAtLeast(6)
        val bmp = createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val s = size.toFloat()
        badge(c, s, accent, onAccent)
        c.drawCircle(s / 2, s / 2, s * 0.14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = onAccent })
        return BitmapDrawable(resources, bmp)
    }

    private fun badge(c: Canvas, s: Float, accent: Int, ring: Int) {
        val r = s / 2
        // Dark halo so the badge stands out on light map tiles.
        c.drawCircle(r, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 })
        c.drawCircle(r, r, r * 0.90f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ring })
        c.drawCircle(r, r, r * 0.80f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
    }
}
