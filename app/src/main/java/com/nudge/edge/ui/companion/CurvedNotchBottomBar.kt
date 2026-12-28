package com.nudge.edge.ui.companion

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nudge.edge.ui.theme.LocalNudgeColors
import kotlin.math.roundToInt

data class NotchNavItem(
    val label: String,
    val icon: ImageVector
)

/**
 * Pure B&W curved-notch floating bottom navigation bar.
 * Matches the concave U-cutout sliding bar with a raised floating circular active icon.
 */
@Composable
fun CurvedNotchBottomBar(
    items: List<NotchNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalNudgeColors.current
    val density = LocalDensity.current
    val count = items.size.coerceAtLeast(1)

    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(stiffness = 380f, dampingRatio = 0.78f),
        label = "notchNavSlide"
    )

    val barTopOffsetDp = 24.dp
    val barHeightDp = 62.dp
    val totalHeightDp = barTopOffsetDp + barHeightDp
    val fabSizeDp = 50.dp

    val barBg = if (c.isDark) Color(0xFF141417) else Color(0xFFF2F2F5)
    val barStroke = if (c.isDark) Color(0x28FFFFFF) else Color(0x22000000)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(totalHeightDp)
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val totalHPx = with(density) { totalHeightDp.toPx() }
        val topYPx = with(density) { barTopOffsetDp.toPx() }
        val cornerPx = with(density) { 26.dp.toPx() }
        val notchHalfW = with(density) { 42.dp.toPx() }
        val notchDepth = with(density) { 32.dp.toPx() }
        val fabPx = with(density) { fabSizeDp.toPx() }

        val slotW = widthPx / count.toFloat()
        val cx = (slotW * (animatedIndex + 0.5f)).coerceIn(notchHalfW + 8f, widthPx - notchHalfW - 8f)

        // Concave U-cutout bar background + hairline border
        Canvas(modifier = Modifier.fillMaxSize()) {
            val path = Path().apply {
                // Start top-left rounded corner
                moveTo(0f, topYPx + cornerPx)
                quadraticTo(0f, topYPx, cornerPx, topYPx)

                // Flat top rim up to notch left lip
                val nl = (cx - notchHalfW).coerceAtLeast(cornerPx)
                val nr = (cx + notchHalfW).coerceAtMost(widthPx - cornerPx)
                lineTo(nl, topYPx)

                // Smooth concave cubic-bezier U-cutout cradling the active circular FAB
                cubicTo(
                    nl + notchHalfW * 0.38f, topYPx,
                    cx - notchHalfW * 0.56f, topYPx + notchDepth,
                    cx, topYPx + notchDepth
                )
                cubicTo(
                    cx + notchHalfW * 0.56f, topYPx + notchDepth,
                    nr - notchHalfW * 0.38f, topYPx,
                    nr, topYPx
                )

                // Flat top rim to top-right rounded corner
                lineTo(widthPx - cornerPx, topYPx)
                quadraticTo(widthPx, topYPx, widthPx, topYPx + cornerPx)

                // Down right side, rounded bottom corners, back up left
                lineTo(widthPx, totalHPx - cornerPx)
                quadraticTo(widthPx, totalHPx, widthPx - cornerPx, totalHPx)
                lineTo(cornerPx, totalHPx)
                quadraticTo(0f, totalHPx, 0f, totalHPx - cornerPx)
                close()
            }
            drawPath(path = path, color = barBg)
            drawPath(path = path, color = barStroke, style = Stroke(width = 1.dp.toPx()))
        }

        // Raised floating circular active icon cradled inside the concave notch
        val activeItem = items.getOrElse(selectedIndex) { items.first() }
        val fabX = (cx - fabPx * 0.5f).roundToInt()
        val fabY = with(density) { (barTopOffsetDp - 22.dp).toPx() }.roundToInt()

        Box(
            modifier = Modifier
                .offset { IntOffset(fabX, fabY) }
                .size(fabSizeDp)
                .shadow(elevation = 10.dp, shape = CircleShape, clip = false)
                .clip(CircleShape)
                .background(c.accent)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onSelect(selectedIndex) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = activeItem.icon,
                contentDescription = activeItem.label,
                tint = c.accentFg,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        scaleX = 1.08f
                        scaleY = 1.08f
                    }
            )
        }

        // Tab hit targets + inactive icons / active subtle label
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeightDp)
                .align(Alignment.BottomCenter)
        ) {
            items.forEachIndexed { idx, item ->
                val isActive = idx == selectedIndex
                val labelAlpha by animateFloatAsState(
                    targetValue = if (isActive) 1f else 0.58f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "navLabelAlpha"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(barHeightDp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(idx) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isActive) {
                        Text(
                            text = item.label,
                            color = c.text.copy(alpha = labelAlpha),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .offset(y = (-8).dp)
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = c.muted,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = item.label,
                                color = c.muted,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
