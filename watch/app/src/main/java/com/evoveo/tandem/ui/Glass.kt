package com.evoveo.tandem.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * "Liquid glass" surfaces for the watch — translucent white gradient over the
 * dark canvas plus a specular highlight along the top edge, in the spirit of
 * the latest iOS glass material. Translucency + edge light sells the effect
 * without real backdrop blur on the GPU-light watch.
 */
object Glass {

    /** Frosted body — brightens slightly toward the top like a lit pane. */
    private fun body(tint: Color, alpha: Float): Brush =
        Brush.verticalGradient(
            colors = listOf(
                tint.copy(alpha = alpha + 0.07f),
                tint.copy(alpha = alpha),
                tint.copy(alpha = (alpha - 0.05f).coerceAtLeast(0f))
            )
        )

    /** Specular rim — strongest at the top-left, fading around the bottom. */
    private fun rim(alpha: Float): Brush =
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = alpha),
                Color.White.copy(alpha = alpha * 0.35f),
                Color.White.copy(alpha = 0.04f)
            )
        )

    /** Frosted panel. `tint` lets callers bias the glass toward a hue. */
    fun Modifier.pane(
        corner: Dp = 18.dp,
        tint: Color = Color.White,
        alpha: Float = 0.10f,
        rimAlpha: Float = 0.38f
    ): Modifier {
        val shape: Shape = RoundedCornerShape(corner)
        return clip(shape)
            .background(body(tint, alpha))
            .border(1.dp, rim(rimAlpha), shape)
    }

    /** Fully-rounded control (chips, round buttons). */
    fun Modifier.pill(
        tint: Color = Color.White,
        alpha: Float = 0.12f,
        rimAlpha: Float = 0.45f
    ): Modifier = pane(corner = 100.dp, tint = tint, alpha = alpha, rimAlpha = rimAlpha)

    /** Accent-tinted glass for the primary action. */
    fun Modifier.accent(corner: Dp = 100.dp, alpha: Float = 0.26f): Modifier =
        pane(corner = corner, tint = TandemColors.Accent, alpha = alpha, rimAlpha = 0.5f)
}

/** Frosted container used for list cards across screens. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    corner: Dp = 18.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = with(Glass) { modifier.pane(corner).padding(contentPadding) },
        content = content
    )
}
