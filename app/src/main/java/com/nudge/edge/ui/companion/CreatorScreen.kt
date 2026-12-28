package com.nudge.edge.ui.companion

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nudge.edge.ui.theme.LocalNudgeColors

private const val BUY_ME_A_COFFEE_URL = "https://buymeacoffee.com/amaterasu_106"

private data class CoffeeTier(
    val coffees: Int,
    val label: String,
    val tag: String
)

private data class BuilderHighlight(
    val icon: ImageVector,
    val tag: String,
    val title: String,
    val detail: String
)

private val COFFEE_TIERS = listOf(
    CoffeeTier(1, "Single Espresso", "Quick Boost"),
    CoffeeTier(3, "Late-Night Brew", "Popular"),
    CoffeeTier(5, "Developer Fuel", "Supporter"),
    CoffeeTier(10, "Open-Source Patron", "Legend")
)

private val BUILDER_HIGHLIGHTS = listOf(
    BuilderHighlight(
        icon = Icons.Rounded.Code,
        tag = "01 / STACK",
        title = "Full-Stack & Android",
        detail = "Kotlin, Jetpack Compose, modular React & Vite interfaces backed by Node.js, Express, MongoDB Atlas, and Python."
    ),
    BuilderHighlight(
        icon = Icons.Rounded.Layers,
        tag = "02 / OPEN SOURCE",
        title = "Focused Utility Apps",
        detail = "Maintains BLEND and FinTrack engineered for pure OLED contrast, fast state handling, and zero bloat."
    ),
    BuilderHighlight(
        icon = Icons.Rounded.Memory,
        tag = "03 / ENVIRONMENT",
        title = "Linux & UI Craft",
        detail = "Built on Arch Linux with Wayland compositors, keyboard-driven shell workflows, and responsive monochrome surfaces."
    )
)

@Composable
fun CreatorScreen(
    onBack: () -> Unit,
    onTickHaptic: () -> Unit
) {
    val c = LocalNudgeColors.current
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var selectedCoffees by remember { mutableIntStateOf(3) }
    var customCoffeesText by remember { mutableStateOf("") }

    val customCount = customCoffeesText.trim().toIntOrNull()?.takeIf { it >= 1 }
    val activeCoffees = customCount ?: selectedCoffees
    val checkoutUrl = "$BUY_ME_A_COFFEE_URL?coffees=$activeCoffees"

    fun openCoffeeUrl() {
        onTickHaptic()
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(checkoutUrl))
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Unable to open browser", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(c.pill)
                    .border(1.dp, c.border, CircleShape)
                    .clickable { onTickHaptic(); onBack() }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = c.text, modifier = Modifier.size(15.dp))
                Text("Setup", color = c.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(c.card)
                    .border(1.dp, c.border, CircleShape)
                    .padding(horizontal = 11.dp, vertical = 6.dp)
            ) {
                Text(
                    "@amaterasu_106",
                    color = c.muted,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // HERO SHOWCASE CARD (Strict Pure Black & White OLED)
        SurfaceCard {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.bg)
                    .border(1.dp, c.border, RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val step = 18.dp.toPx()
                    var x = step * 0.5f
                    while (x < size.width) {
                        var y = step * 0.5f
                        while (y < size.height) {
                            drawCircle(
                                color = c.text.copy(alpha = 0.06f),
                                radius = 1.dp.toPx(),
                                center = Offset(x, y)
                            )
                            y += step
                        }
                        x += step
                    }
                    drawCircle(
                        color = c.text.copy(alpha = 0.14f),
                        radius = size.minDimension * 0.42f,
                        center = Offset(size.width * 0.88f, size.height * 0.25f),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(c.accent)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.Shield, null, tint = c.accentFg, modifier = Modifier.size(11.dp))
                            Text(
                                "CREATOR STUDIO",
                                color = c.accentFg,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp
                            )
                        }
                        Text(
                            "@amaterasu_106",
                            color = c.muted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(c.card)
                                .border(1.5.dp, c.accent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "AM",
                                color = c.text,
                                fontSize = 18.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "BLEND & FinTrack Builder",
                                color = c.text,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Open-source developer crafting lightweight tools — fuel future updates with a coffee.",
                                color = c.muted,
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Kotlin", "Jetpack Compose", "React", "Node & Express", "Arch Linux").forEach { tech ->
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(c.card)
                                    .border(1.dp, c.border, CircleShape)
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    tech,
                                    color = c.text,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Quick Fuel Banner (Inverted Accent)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.accent)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "BUY ME A COFFEE",
                        color = c.accentFg.copy(alpha = 0.72f),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.9.sp
                    )
                    Icon(Icons.Rounded.Coffee, null, tint = c.accentFg, modifier = Modifier.size(16.dp))
                }
                Text(
                    "Fuel Open-Source Releases",
                    color = c.accentFg,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "buymeacoffee.com/amaterasu_106",
                    color = c.accentFg.copy(alpha = 0.75f),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(c.accentFg)
                        .clickable { openCoffeeUrl() }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Coffee, null, tint = c.accent, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        "Buy $activeCoffees ${if (activeCoffees == 1) "Coffee" else "Coffees"}",
                        color = c.accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.width(5.dp))
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = c.accent, modifier = Modifier.size(13.dp))
                }
            }
        }

        // ABOUT THE BUILDER (3-Card Craft Grid)
        SurfaceCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(Icons.Rounded.Terminal, null, tint = c.text, modifier = Modifier.size(16.dp))
                    Text("About the Builder", color = c.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(c.pill)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        "CODE ONLY",
                        color = c.muted,
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BUILDER_HIGHLIGHTS.forEach { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.bg)
                            .border(1.dp, c.border, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                item.tag,
                                color = c.muted,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(c.accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(item.icon, null, tint = c.accentFg, modifier = Modifier.size(14.dp))
                            }
                        }
                        Text(item.title, color = c.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(item.detail, color = c.muted, fontSize = 11.5.sp, lineHeight = 15.5.sp)
                    }
                }
            }
        }

        // BUY ME A COFFEE TIER SELECTOR
        SurfaceCard {
            CardHeaderRow("Buy Me a Coffee", "$activeCoffees ${if (activeCoffees == 1) "Coffee" else "Coffees"}")
            Text(
                "Voluntary tip for open-source work (no app features unlocked)",
                color = c.muted,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(10.dp))

            // 2x2 Tier Grid
            COFFEE_TIERS.chunked(2).forEachIndexed { rowIdx, pair ->
                if (rowIdx > 0) Spacer(Modifier.height(7.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    pair.forEach { tier ->
                        val isSel = customCount == null && selectedCoffees == tier.coffees
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSel) c.accent else c.bg)
                                .border(1.dp, if (isSel) c.accent else c.border, RoundedCornerShape(14.dp))
                                .clickable {
                                    onTickHaptic()
                                    selectedCoffees = tier.coffees
                                    customCoffeesText = ""
                                }
                                .padding(11.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                tier.tag.uppercase(),
                                color = if (isSel) c.accentFg.copy(alpha = 0.7f) else c.muted,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp
                            )
                            Text(
                                "${tier.coffees} ${if (tier.coffees == 1) "Coffee" else "Coffees"}",
                                color = if (isSel) c.accentFg else c.text,
                                fontSize = 14.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                tier.label,
                                color = if (isSel) c.accentFg.copy(alpha = 0.85f) else c.muted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text("CUSTOM COFFEE COUNT", color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.bg)
                    .border(1.dp, c.border, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = customCoffeesText,
                    onValueChange = { raw -> customCoffeesText = raw.filter { it.isDigit() }.take(3) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    cursorBrush = SolidColor(c.text),
                    textStyle = TextStyle(color = c.text, fontSize = 13.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold),
                    decorationBox = { inner ->
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                            if (customCoffeesText.isEmpty()) Text("e.g., 7", color = c.muted, fontSize = 12.5.sp)
                            inner()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(c.accent)
                        .clickable { openCoffeeUrl() }
                        .padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Coffee, null, tint = c.accentFg, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Continue ($activeCoffees ${if (activeCoffees == 1) "Coffee" else "Coffees"})",
                        color = c.accentFg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(c.pill)
                        .border(1.dp, c.border, CircleShape)
                        .clickable {
                            onTickHaptic()
                            clipboard.setText(AnnotatedString(checkoutUrl))
                            Toast.makeText(context, "Buy Me a Coffee URL copied", Toast.LENGTH_SHORT).show()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.ContentCopy, "Copy URL", tint = c.text, modifier = Modifier.size(16.dp))
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}
