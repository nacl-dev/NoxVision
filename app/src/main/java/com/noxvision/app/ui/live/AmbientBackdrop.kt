package com.noxvision.app.ui.live

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import com.noxvision.app.ui.theme.NoxTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds

/** Tiny sample size: PixelCopy scales the frame down for us, and the blur hides the pixels. */
private const val SAMPLE_WIDTH = 32
private const val SAMPLE_HEIGHT = 24

/** About 8 updates per second: smooth enough for a blurred backdrop, negligible cost. */
private val SAMPLE_INTERVAL = 125.milliseconds

/** Maps any palette to red luminance only, so the backdrop keeps night vision in red-light mode. */
private val RedLuminance = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.30f, 0.59f, 0.11f, 0f, 0f,
            0f, 0f, 0f, 0f, 0f,
            0f, 0f, 0f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

/**
 * "Image bleed" behind the letterboxed video: a blurred, enlarged, dimmed copy of the live
 * frame fills the black bars, so the picture appears to extend over the whole screen while the
 * real video keeps its aspect ratio and is neither stretched nor cropped.
 *
 * Frames are sampled from the video [surfaceView] with [PixelCopy] into a 32×24 bitmap.
 */
@Composable
internal fun AmbientBackdrop(surfaceView: SurfaceView?, modifier: Modifier = Modifier) {
    var frame by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(surfaceView) {
        val view = surfaceView ?: return@LaunchedEffect
        val handler = Handler(Looper.getMainLooper())
        // Double buffer: PixelCopy writes into the bitmap that is not on screen.
        val buffers = arrayOf(
            createBitmap(SAMPLE_WIDTH, SAMPLE_HEIGHT, Bitmap.Config.ARGB_8888),
            createBitmap(SAMPLE_WIDTH, SAMPLE_HEIGHT, Bitmap.Config.ARGB_8888)
        )
        var back = 0
        while (isActive) {
            delay(SAMPLE_INTERVAL)
            if (!view.holder.surface.isValid || view.width <= 0) continue
            val target = buffers[back]
            val copied = suspendCancellableCoroutine { cont ->
                try {
                    PixelCopy.request(
                        view.holder.surface,
                        target,
                        { result -> if (cont.isActive) cont.resume(result == PixelCopy.SUCCESS) },
                        handler
                    )
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(false)
                }
            }
            if (copied) {
                frame = target.asImageBitmap()
                back = 1 - back
            }
        }
        // Bitmaps are left to the GC: a late PixelCopy may still write into one after cancel.
    }

    frame?.let { AmbientBackdropImage(it, modifier) }
}

/** Draws the backdrop for a given frame. Separate from sampling so it can be previewed and tested. */
@Composable
internal fun AmbientBackdropImage(frame: ImageBitmap, modifier: Modifier = Modifier) {
    val redLight = NoxTheme.colors.isRedLight
    Box(modifier.fillMaxSize()) {
        Image(
            bitmap = frame,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            // Bilinear upscaling of the tiny sample is already soft on devices without blur.
            filterQuality = FilterQuality.High,
            colorFilter = if (redLight) RedLuminance else null,
            modifier = Modifier
                .fillMaxSize()
                // Slight zoom so the blurred edges do not show a darker rim.
                .graphicsLayer {
                    scaleX = 1.2f
                    scaleY = 1.2f
                }
                // Real blur on Android 12+; ignored on older versions.
                .blur(40.dp, BlurredEdgeTreatment.Unbounded)
                .alpha(if (redLight) 0.4f else 0.7f)
        )
        // Darker towards top and bottom so HUD text and buttons stay readable.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.5f),
                        0.22f to Color.Transparent,
                        0.74f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.65f)
                    )
                )
        )
    }
}

/**
 * Soft edges on the video so it melts into the backdrop instead of ending in a hard line.
 * Drawn above the video surface; only the outer [width] on the letterboxed sides is darkened.
 */
@Composable
internal fun VideoEdgeFeather(isLandscape: Boolean, modifier: Modifier = Modifier, width: Dp = 28.dp) {
    val edge = Color.Black.copy(alpha = 0.55f)
    Box(modifier.fillMaxSize()) {
        if (isLandscape) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(width)
                    .background(Brush.horizontalGradient(listOf(edge, Color.Transparent)))
            )
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(width)
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, edge)))
            )
        } else {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(width)
                    .background(Brush.verticalGradient(listOf(edge, Color.Transparent)))
            )
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(width)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, edge)))
            )
        }
    }
}
