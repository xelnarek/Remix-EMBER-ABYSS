package com.example.ember.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AbyssVoid
import com.example.ui.theme.BellAmethyst
import com.example.ui.theme.BellAmethystBright
import com.example.ui.theme.BoneText
import com.example.ui.theme.EmberCopper
import com.example.ui.theme.EmberGold
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.VelvetPlum

/** Beveled gothic polygon shape with crisp diagonal chamfered corners. */
fun chamferShape(cutPx: Float = 22f): Shape = GenericShape { size, _ ->
    val c = cutPx.coerceAtMost(minOf(size.width, size.height) * 0.25f)
    moveTo(c, 0f)
    lineTo(size.width - c, 0f)
    lineTo(size.width, c)
    lineTo(size.width, size.height - c)
    lineTo(size.width - c, size.height)
    lineTo(c, size.height)
    lineTo(0f, size.height - c)
    lineTo(0f, c)
    close()
}

/** Velvet obsidian panel framed with amethyst-to-gold gradient edge and engraved diamond corner filigree. */
@Composable
fun GothicPanel(
    modifier: Modifier = Modifier,
    topAccent: Color = BellAmethyst,
    bottomAccent: Color = EmberCopper,
    containerColor: Color = ObsidianGlass,
    cutDp: Dp = 10.dp,
    contentPadding: Dp = 14.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val cutPx = with(androidx.compose.ui.platform.LocalDensity.current) { cutDp.toPx() }
    val shape = remember(cutPx) { chamferShape(cutPx) }
    val interaction = remember { MutableInteractionSource() }

    val clickMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interaction,
            indication = ripple(color = bottomAccent.copy(alpha = 0.45f)),
            onClick = onClick
        )
    } else Modifier

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        VelvetPlum.copy(alpha = 0.72f),
                        containerColor,
                        AbyssVoid.copy(alpha = 0.90f)
                    )
                )
            )
            .then(clickMod)
            .drawBehind {
                val c = cutPx.coerceAtMost(minOf(size.width, size.height) * 0.25f)
                val path = Path().apply {
                    moveTo(c, 0.5f)
                    lineTo(size.width - c, 0.5f)
                    lineTo(size.width - 0.5f, c)
                    lineTo(size.width - 0.5f, size.height - c)
                    lineTo(size.width - c, size.height - 0.5f)
                    lineTo(c, size.height - 0.5f)
                    lineTo(0.5f, size.height - c)
                    lineTo(0.5f, c)
                    close()
                }
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(
                        listOf(
                            topAccent.copy(alpha = 0.72f),
                            Color.White.copy(alpha = 0.14f),
                            bottomAccent.copy(alpha = 0.75f)
                        )
                    ),
                    style = Stroke(width = 1.4.dp.toPx())
                )
                // Inner delicate hairline ornament
                val inset = 4.dp.toPx()
                val ci = (c * 0.7f)
                val inner = Path().apply {
                    moveTo(inset + ci, inset)
                    lineTo(size.width - inset - ci, inset)
                    lineTo(size.width - inset, inset + ci)
                    lineTo(size.width - inset, size.height - inset - ci)
                    lineTo(size.width - inset - ci, size.height - inset)
                    lineTo(inset + ci, size.height - inset)
                    lineTo(inset, size.height - inset - ci)
                    lineTo(inset, inset + ci)
                    close()
                }
                drawPath(
                    path = inner,
                    color = topAccent.copy(alpha = 0.18f),
                    style = Stroke(width = 0.75.dp.toPx())
                )
                // Corner diamond flourishes on top edge
                val d = 3.dp.toPx()
                drawCircle(EmberGold.copy(alpha = 0.8f), radius = d * 0.55f, center = Offset(c, inset))
                drawCircle(EmberGold.copy(alpha = 0.8f), radius = d * 0.55f, center = Offset(size.width - c, inset))
            }
            .padding(contentPadding),
        content = content
    )
}

/** Ornamental horizontal gold/amethyst hairline divider with central diamond sigil. */
@Composable
fun GothicDivider(
    modifier: Modifier = Modifier,
    color: Color = EmberGold
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
    ) {
        val cy = size.height * 0.5f
        val cx = size.width * 0.5f
        val gap = 10.dp.toPx()
        drawLine(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, BellAmethystBright.copy(alpha = 0.65f), color)),
            start = Offset(0f, cy),
            end = Offset(cx - gap, cy),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            brush = Brush.horizontalGradient(listOf(color, BellAmethystBright.copy(alpha = 0.65f), Color.Transparent)),
            start = Offset(cx + gap, cy),
            end = Offset(size.width, cy),
            strokeWidth = 1.dp.toPx()
        )
        val r = 4.dp.toPx()
        val diamond = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + r, cy)
            lineTo(cx, cy + r)
            lineTo(cx - r, cy)
            close()
        }
        drawPath(diamond, color = color.copy(alpha = 0.92f))
    }
}

/** Sacred geometric obsidian diamond + amethyst halo crest matching the EMBER ABYSS icon. */
@Composable
fun GothicCrest(modifier: Modifier = Modifier.size(56.dp)) {
    val inf = rememberInfiniteTransition(label = "crestPulse")
    val pulse by inf.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "crestGlow"
    )
    Canvas(modifier = modifier) {
        val c = Offset(size.width * 0.5f, size.height * 0.5f)
        val r = size.minDimension * 0.44f
        drawCircle(
            brush = Brush.radialGradient(
                listOf(BellAmethyst.copy(alpha = 0.38f * pulse), Color.Transparent),
                center = c,
                radius = r * 1.35f
            ),
            radius = r * 1.35f,
            center = c
        )
        drawCircle(
            color = BellAmethystBright.copy(alpha = 0.72f * pulse),
            radius = r * 0.86f,
            center = c,
            style = Stroke(width = 1.4.dp.toPx())
        )
        rotate(degrees = 45f, pivot = c) {
            val s = r * 0.78f
            val path = Path().apply {
                moveTo(c.x - s * 0.5f, c.y - s * 0.5f)
                lineTo(c.x + s * 0.5f, c.y - s * 0.5f)
                lineTo(c.x + s * 0.5f, c.y + s * 0.5f)
                lineTo(c.x - s * 0.5f, c.y + s * 0.5f)
                close()
            }
            drawPath(path, color = AbyssVoid)
            drawPath(path, color = EmberGold, style = Stroke(width = 1.6.dp.toPx()))
        }
        // Molten ember crack line inside crest
        drawLine(
            brush = Brush.verticalGradient(listOf(EmberGold, EmberCopper, BellAmethystBright)),
            start = Offset(c.x, c.y - r * 0.58f),
            end = Offset(c.x, c.y + r * 0.58f),
            strokeWidth = 2.2.dp.toPx()
        )
    }
}

/** Primary ritual gold button with chamfered obsidian silhouette and breathing ember rim. */
@Composable
fun GothicRitualButton(
    text: String,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val inf = rememberInfiniteTransition(label = "btnGlow")
    val glow by inf.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glow"
    )
    val shape = remember { chamferShape(26f) }
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .heightIn(min = 54.dp)
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(EmberCopper, EmberGold.copy(alpha = glow), EmberCopper)
                )
            )
            .border(1.5.dp, BoneText.copy(alpha = 0.55f), shape)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = AbyssVoid.copy(alpha = 0.3f)),
                onClick = onClick
            )
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("◆", color = AbyssVoid.copy(alpha = 0.7f), fontSize = 11.sp)
            Text(
                text = text,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 3.2.sp
                ),
                color = AbyssVoid
            )
            Text("◆", color = AbyssVoid.copy(alpha = 0.7f), fontSize = 11.sp)
        }
    }
}

/** Secondary chamfered obsidian button framed in amethyst/gold. */
@Composable
fun GothicSecondaryButton(
    text: String,
    accent: Color,
    tag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = remember { chamferShape(18f) }
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        if (enabled) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.04f),
                        ObsidianGlass
                    )
                )
            )
            .border(1.dp, if (enabled) accent.copy(alpha = 0.68f) else Color.White.copy(alpha = 0.14f), shape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = ripple(color = accent.copy(alpha = 0.4f)),
                onClick = onClick
            )
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 11.5.sp,
                letterSpacing = 1.0.sp
            ),
            color = if (enabled) BoneText else BoneText.copy(alpha = 0.35f),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
    }
}

/** Sleek horizontal micro stat bar for weapon Damage / Tempo / Shield & class PB progress. */
@Composable
fun GothicStatBar(
    label: String,
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val f = fraction.coerceIn(0f, 1f)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp),
            color = BoneText.copy(alpha = 0.72f)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(4.dp)
                .background(Color.White.copy(alpha = 0.11f), RoundedCornerShape(2.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(f)
                    .background(
                        Brush.horizontalGradient(listOf(color.copy(alpha = 0.75f), color)),
                        RoundedCornerShape(2.dp)
                    )
            )
        }
    }
}

@Composable
fun BadgeChip(text: String, accent: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(accent.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
            .border(1.dp, accent.copy(alpha = 0.56f), RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp, letterSpacing = 0.6.sp),
            color = accent,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
