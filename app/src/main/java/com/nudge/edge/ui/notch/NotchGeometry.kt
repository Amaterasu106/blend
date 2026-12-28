package com.nudge.edge.ui.notch

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.nudge.edge.data.CapsuleStyle
import com.nudge.edge.data.EdgeSide
import kotlin.math.min

enum class NotchStage(val index: Int) {
    COLLAPSED(0),
    SOUND_MODE(1),
    APPS(2),
    CONTROLS(3),
    ACTIONS(4),
    AI(5)
}

data class NotchTargetMetrics(
    val depthDp: Float,
    val halfBodyDp: Float,
    val filletDp: Float,
    val innerRadiusDp: Float
)

object NotchGeometry {

    fun targetMetrics(
        stage: NotchStage,
        capsuleStyle: CapsuleStyle,
        widthScale: Float,
        heightScale: Float,
        radiusDp: Float,
        filletSweepDp: Float
    ): NotchTargetMetrics {
        if (stage == NotchStage.COLLAPSED) {
            return NotchTargetMetrics(0f, 28f, 16f, 12f)
        }
        // Apps stage is intentionally larger (74dp x 208dp) than Sound Mode (50dp x 116dp) for crisp visibility.
        val (baseDepth, baseHalfBody) = when (stage) {
            NotchStage.SOUND_MODE -> 50f to 58f
            NotchStage.APPS -> 74f to 104f
            NotchStage.CONTROLS -> 74f to 106f
            NotchStage.ACTIONS -> 56f to 76f
            NotchStage.AI -> 66f to 74f
            NotchStage.COLLAPSED -> 0f to 28f
        }
        val fillet = when (capsuleStyle) {
            CapsuleStyle.ROUNDED -> filletSweepDp.coerceIn(14f, 62f)
            CapsuleStyle.FLAT -> (filletSweepDp * 0.42f).coerceIn(8f, 22f)
            CapsuleStyle.PILL, CapsuleStyle.CIRCLE -> 0f
        }
        return NotchTargetMetrics(
            depthDp = baseDepth * widthScale.coerceIn(0.78f, 1.50f),
            halfBodyDp = baseHalfBody * heightScale.coerceIn(0.78f, 1.40f),
            filletDp = fillet,
            innerRadiusDp = radiusDp.coerceIn(6f, 42f)
        )
    }

    fun buildCapsulePath(
        size: Size,
        side: EdgeSide,
        style: CapsuleStyle,
        centerYPx: Float,
        depthPx: Float,
        halfBodyPx: Float,
        filletPx: Float,
        radiusPx: Float,
        pillInsetPx: Float = 0f
    ): Path {
        val path = Path()
        if (depthPx < 0.8f || size.width <= 0f || size.height <= 0f) return path

        if (style == CapsuleStyle.PILL || style == CapsuleStyle.CIRCLE) {
            val top = centerYPx - halfBodyPx
            val bottom = centerYPx + halfBodyPx
            val left = if (side == EdgeSide.RIGHT) {
                (size.width - depthPx - pillInsetPx).coerceAtLeast(0f)
            } else {
                pillInsetPx.coerceAtMost(size.width - depthPx)
            }
            val right = (left + depthPx).coerceAtMost(size.width)
            val rEff = if (style == CapsuleStyle.CIRCLE) {
                min(depthPx * 0.5f, halfBodyPx)
            } else {
                min(radiusPx, min(depthPx * 0.5f, halfBodyPx))
            }
            path.addRoundRect(
                RoundRect(
                    left = left,
                    top = top,
                    right = right,
                    bottom = bottom,
                    cornerRadius = CornerRadius(rEff, rEff)
                )
            )
            return path
        }

        val rEff = min(radiusPx, min(depthPx * 0.78f, halfBodyPx * 0.92f))
        val yTopStart = centerYPx - halfBodyPx - filletPx
        val yBotEnd = centerYPx + halfBodyPx + filletPx
        val yInnerTop = centerYPx - halfBodyPx + rEff
        val yInnerBot = centerYPx + halfBodyPx - rEff

        val topTension = if (style == CapsuleStyle.FLAT) 0.22f else 0.36f
        val innerTension = if (style == CapsuleStyle.FLAT) 0.08f else 0.14f

        val c1y = centerYPx - halfBodyPx - filletPx * topTension
        val c2y = centerYPx - halfBodyPx - filletPx * innerTension
        val bc1y = centerYPx + halfBodyPx + filletPx * innerTension
        val bc2y = centerYPx + halfBodyPx + filletPx * topTension

        if (side == EdgeSide.RIGHT) {
            val xEdge = size.width
            val xIn = (size.width - depthPx).coerceAtLeast(0f)
            path.moveTo(xEdge + 8f, yTopStart)
            path.lineTo(xEdge, yTopStart)
            path.cubicTo(xEdge, c1y, xIn, c2y, xIn, yInnerTop)
            path.lineTo(xIn, yInnerBot)
            path.cubicTo(xIn, bc1y, xEdge, bc2y, xEdge, yBotEnd)
            path.lineTo(xEdge + 8f, yBotEnd)
            path.close()
        } else {
            val xEdge = 0f
            val xIn = depthPx.coerceAtMost(size.width)
            path.moveTo(-8f, yTopStart)
            path.lineTo(xEdge, yTopStart)
            path.cubicTo(xEdge, c1y, xIn, c2y, xIn, yInnerTop)
            path.lineTo(xIn, yInnerBot)
            path.cubicTo(xIn, bc1y, xEdge, bc2y, xEdge, yBotEnd)
            path.lineTo(-8f, yBotEnd)
            path.close()
        }
        return path
    }
}

class NotchClipShape(
    private val side: EdgeSide,
    private val style: CapsuleStyle,
    private val centerYPx: Float,
    private val depthPx: Float,
    private val halfBodyPx: Float,
    private val filletPx: Float,
    private val radiusPx: Float,
    private val pillInsetPx: Float = 0f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline = Outline.Generic(
        NotchGeometry.buildCapsulePath(
            size = size,
            side = side,
            style = style,
            centerYPx = centerYPx,
            depthPx = depthPx,
            halfBodyPx = halfBodyPx,
            filletPx = filletPx,
            radiusPx = radiusPx,
            pillInsetPx = pillInsetPx
        )
    )
}
