package com.example.ember.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ember.model.BossCrestStyle
import com.example.ui.theme.AbyssVoid
import kotlin.math.cos
import kotlin.math.sin

/** Procedural liturgical vector crests tailored to each main boss and mini-boss. */
@Composable
fun BossGothicCrest(
    style: BossCrestStyle,
    primary: Color,
    secondary: Color,
    reveal: Float,
    contentDesc: String,
    modifier: Modifier = Modifier
) {
    val t = reveal.coerceIn(0f, 1f)
    Canvas(
        modifier = modifier.semantics { contentDescription = contentDesc }
    ) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val r = size.minDimension * 0.44f
        val center = Offset(cx, cy)

        // Atmospheric radial back-glow keeps crest razor-clear over live 3D bloom
        drawCircle(
            brush = Brush.radialGradient(
                listOf(
                    secondary.copy(alpha = 0.34f * t),
                    primary.copy(alpha = 0.14f * t),
                    Color.Transparent
                ),
                center = center,
                radius = r * 1.45f
            ),
            radius = r * 1.45f,
            center = center
        )

        val scaleR = r * (0.76f + 0.24f * t)
        val thinStroke = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
        val boldStroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)

        when (style) {
            BossCrestStyle.ECLIPSE_EYE -> drawEclipseEye(center, scaleR, primary, secondary, t, thinStroke, boldStroke)
            BossCrestStyle.THRESHOLD_GATE -> drawThresholdGate(center, scaleR, primary, secondary, t, thinStroke, boldStroke)
            BossCrestStyle.ASH_WINGS -> drawAshWings(center, scaleR, primary, secondary, t, thinStroke, boldStroke)
            BossCrestStyle.BROOD_CROWN -> drawBroodCrown(center, scaleR, primary, secondary, t, thinStroke, boldStroke)
            BossCrestStyle.VOID_CROZIER -> drawVoidCrozier(center, scaleR, primary, secondary, t, thinStroke, boldStroke)
        }
    }
}

private fun DrawScope.drawEclipseEye(
    c: Offset,
    r: Float,
    primary: Color,
    secondary: Color,
    t: Float,
    thin: Stroke,
    bold: Stroke
) {
    // Outer brass/gold ticks around eclipse halo
    val tickCount = 12
    for (i in 0 until tickCount) {
        val a = (i / tickCount.toFloat()) * (Math.PI * 2.0)
        val inner = if (i % 3 == 0) r * 0.78f else r * 0.88f
        val outer = r * (0.98f + 0.10f * t)
        drawLine(
            color = primary.copy(alpha = (if (i % 3 == 0) 0.92f else 0.52f) * t),
            start = Offset(c.x + cos(a).toFloat() * inner, c.y + sin(a).toFloat() * inner),
            end = Offset(c.x + cos(a).toFloat() * outer, c.y + sin(a).toFloat() * outer),
            strokeWidth = (if (i % 3 == 0) 2.dp else 1.dp).toPx()
        )
    }

    // Dual concentric eclipse rings
    drawCircle(primary.copy(alpha = 0.88f * t), radius = r * 0.76f, center = c, style = thin)
    drawCircle(secondary.copy(alpha = 0.78f * t), radius = r * 0.62f, center = c, style = bold)
    drawCircle(AbyssVoid.copy(alpha = 0.86f * t), radius = r * 0.52f, center = c)

    // Almond eye silhouette
    val eyeW = r * 0.92f * t
    val eyeH = r * 0.36f * t
    val eyePath = Path().apply {
        moveTo(c.x - eyeW, c.y)
        quadraticTo(c.x, c.y - eyeH * 1.45f, c.x + eyeW, c.y)
        quadraticTo(c.x, c.y + eyeH * 1.45f, c.x - eyeW, c.y)
        close()
    }
    drawPath(eyePath, color = primary.copy(alpha = 0.92f * t), style = bold)

    // Vertical crimson slit pupil
    val slit = Path().apply {
        moveTo(c.x, c.y - eyeH * 0.92f)
        lineTo(c.x + r * 0.13f * t, c.y)
        lineTo(c.x, c.y + eyeH * 0.92f)
        lineTo(c.x - r * 0.13f * t, c.y)
        close()
    }
    drawPath(slit, color = secondary.copy(alpha = 0.96f * t))
    drawCircle(primary.copy(alpha = t), radius = 2.6.dp.toPx(), center = c)
}

private fun DrawScope.drawThresholdGate(
    c: Offset,
    r: Float,
    primary: Color,
    secondary: Color,
    t: Float,
    thin: Stroke,
    bold: Stroke
) {
    // Pointed gothic cathedral portal arch
    val archW = r * 0.64f
    val topY = c.y - r * 0.92f
    val botY = c.y + r * 0.78f
    val arch = Path().apply {
        moveTo(c.x - archW, botY)
        lineTo(c.x - archW, c.y - r * 0.08f)
        quadraticTo(c.x - archW * 0.85f, c.y - r * 0.65f, c.x, topY)
        quadraticTo(c.x + archW * 0.85f, c.y - r * 0.65f, c.x + archW, c.y - r * 0.08f)
        lineTo(c.x + archW, botY)
        close()
    }
    drawPath(arch, color = AbyssVoid.copy(alpha = 0.72f * t))
    drawPath(arch, color = primary.copy(alpha = 0.94f * t), style = bold)

    // Inner nested arch
    val innerArch = Path().apply {
        val iw = archW * 0.72f
        moveTo(c.x - iw, botY - r * 0.12f)
        lineTo(c.x - iw, c.y - r * 0.04f)
        quadraticTo(c.x - iw * 0.8f, c.y - r * 0.48f, c.x, topY + r * 0.22f)
        quadraticTo(c.x + iw * 0.8f, c.y - r * 0.48f, c.x + iw, c.y - r * 0.04f)
        lineTo(c.x + iw, botY - r * 0.12f)
    }
    drawPath(innerArch, color = secondary.copy(alpha = 0.78f * t), style = thin)

    // Horizontal threshold beam & diamond lock
    val beamHalf = r * 1.06f * t
    drawLine(
        color = primary.copy(alpha = 0.7f * t),
        start = Offset(c.x - beamHalf, c.y + r * 0.06f),
        end = Offset(c.x + beamHalf, c.y + r * 0.06f),
        strokeWidth = 1.6.dp.toPx()
    )
    rotate(45f, pivot = c) {
        val s = r * 0.46f * t
        drawRect(
            color = AbyssVoid.copy(alpha = 0.9f * t),
            topLeft = Offset(c.x - s * 0.5f, c.y - s * 0.5f),
            size = Size(s, s)
        )
        drawRect(
            color = primary.copy(alpha = t),
            topLeft = Offset(c.x - s * 0.5f, c.y - s * 0.5f),
            size = Size(s, s),
            style = bold
        )
    }
    // Vertical rift keyhole line
    drawLine(
        brush = Brush.verticalGradient(listOf(primary, secondary, primary)),
        start = Offset(c.x, c.y - r * 0.58f),
        end = Offset(c.x, c.y + r * 0.62f),
        strokeWidth = 2.2.dp.toPx()
    )
}

private fun DrawScope.drawAshWings(
    c: Offset,
    r: Float,
    primary: Color,
    secondary: Color,
    t: Float,
    thin: Stroke,
    bold: Stroke
) {
    // Symmetrical angular pinions (3 feathered layers per side)
    val spread = 0.45f + 0.55f * t
    for (side in -1..1 step 2) {
        val sx = side.toFloat()
        for (layer in 0 until 3) {
            val lScale = 1f - layer * 0.22f
            val yOff = layer * r * 0.22f
            val wing = Path().apply {
                moveTo(c.x + sx * r * 0.22f, c.y + yOff - r * 0.06f)
                lineTo(c.x + sx * r * (1.28f * lScale * spread), c.y - r * (0.62f - layer * 0.20f))
                lineTo(c.x + sx * r * (0.95f * lScale * spread), c.y + yOff + r * 0.14f)
                lineTo(c.x + sx * r * 0.30f, c.y + yOff + r * 0.28f)
                close()
            }
            drawPath(wing, color = secondary.copy(alpha = (0.34f - layer * 0.07f) * t))
            drawPath(
                wing,
                color = (if (layer == 0) primary else secondary).copy(alpha = 0.88f * t),
                style = if (layer == 0) bold else thin
            )
        }
    }

    // Central crown halo + blazing diamond ember
    drawCircle(primary.copy(alpha = 0.85f * t), radius = r * 0.42f, center = Offset(c.x, c.y - r * 0.06f), style = thin)
    val spire = Path().apply {
        moveTo(c.x, c.y - r * 0.86f * t)
        lineTo(c.x + r * 0.26f, c.y)
        lineTo(c.x, c.y + r * 0.62f * t)
        lineTo(c.x - r * 0.26f, c.y)
        close()
    }
    drawPath(spire, color = AbyssVoid.copy(alpha = 0.85f * t))
    drawPath(spire, color = primary.copy(alpha = t), style = bold)
    drawCircle(secondary.copy(alpha = t), radius = 3.2.dp.toPx(), center = c)
}

private fun DrawScope.drawBroodCrown(
    c: Offset,
    r: Float,
    primary: Color,
    secondary: Color,
    t: Float,
    thin: Stroke,
    bold: Stroke
) {
    // 6 curved arachnid-scythe arcs fanning symmetrically around the core
    for (side in -1..1 step 2) {
        val sx = side.toFloat()
        for (idx in 0 until 3) {
            val baseY = c.y - r * 0.18f + idx * r * 0.22f
            val tipX = c.x + sx * r * (0.95f + (1 - idx) * 0.14f) * (0.5f + 0.5f * t)
            val tipY = baseY + (idx - 1) * r * 0.42f
            val leg = Path().apply {
                moveTo(c.x + sx * r * 0.26f, baseY)
                quadraticTo(
                    c.x + sx * r * 0.72f,
                    baseY - r * 0.36f,
                    tipX,
                    tipY
                )
            }
            drawPath(leg, color = primary.copy(alpha = (0.92f - idx * 0.12f) * t), style = bold)
        }
    }

    // Upper spiked crown ridge
    val crown = Path().apply {
        moveTo(c.x - r * 0.46f, c.y - r * 0.28f)
        lineTo(c.x - r * 0.30f, c.y - r * 0.74f * t)
        lineTo(c.x - r * 0.12f, c.y - r * 0.44f)
        lineTo(c.x, c.y - r * 0.92f * t)
        lineTo(c.x + r * 0.12f, c.y - r * 0.44f)
        lineTo(c.x + r * 0.30f, c.y - r * 0.74f * t)
        lineTo(c.x + r * 0.46f, c.y - r * 0.28f)
    }
    drawPath(crown, color = secondary.copy(alpha = 0.92f * t), style = thin)

    // Crimson hourglass venom emblem inside obsidian shield
    val hourglass = Path().apply {
        moveTo(c.x - r * 0.26f, c.y - r * 0.34f)
        lineTo(c.x + r * 0.26f, c.y - r * 0.34f)
        lineTo(c.x + r * 0.08f, c.y)
        lineTo(c.x + r * 0.26f, c.y + r * 0.44f)
        lineTo(c.x - r * 0.26f, c.y + r * 0.44f)
        lineTo(c.x - r * 0.08f, c.y)
        close()
    }
    drawPath(hourglass, color = primary.copy(alpha = 0.90f * t))
    drawPath(hourglass, color = secondary.copy(alpha = 0.85f * t), style = thin)
}

private fun DrawScope.drawVoidCrozier(
    c: Offset,
    r: Float,
    primary: Color,
    secondary: Color,
    t: Float,
    thin: Stroke,
    bold: Stroke
) {
    // Amethyst cathedral rose-window ring + radial spokes
    val roseCenter = Offset(c.x, c.y - r * 0.16f)
    val roseR = r * 0.56f
    drawCircle(secondary.copy(alpha = 0.26f * t), radius = roseR, center = roseCenter)
    drawCircle(primary.copy(alpha = 0.92f * t), radius = roseR, center = roseCenter, style = bold)
    for (i in 0 until 8) {
        val a = (i / 8.0) * Math.PI * 2.0
        drawLine(
            color = primary.copy(alpha = 0.48f * t),
            start = roseCenter,
            end = Offset(
                roseCenter.x + cos(a).toFloat() * roseR,
                roseCenter.y + sin(a).toFloat() * roseR
            ),
            strokeWidth = 1.dp.toPx()
        )
    }

    // Twin crescent horns rising past the rose window
    for (side in -1..1 step 2) {
        val sx = side.toFloat()
        val horn = Path().apply {
            moveTo(c.x + sx * r * 0.18f, c.y + r * 0.18f)
            quadraticTo(c.x + sx * r * 0.82f, c.y - r * 0.12f, c.x + sx * r * 0.54f, c.y - r * 0.92f * t)
            quadraticTo(c.x + sx * r * 0.46f, c.y - r * 0.34f, c.x + sx * r * 0.12f, c.y - r * 0.08f)
        }
        drawPath(horn, color = primary.copy(alpha = 0.92f * t), style = bold)
    }

    // Tall central liturgical staff & horizontal cross-bar
    drawLine(
        color = primary.copy(alpha = t),
        start = Offset(c.x, c.y - r * 0.96f * t),
        end = Offset(c.x, c.y + r * 0.86f * t),
        strokeWidth = 2.4.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawLine(
        color = secondary.copy(alpha = 0.95f * t),
        start = Offset(c.x - r * 0.44f * t, c.y - r * 0.16f),
        end = Offset(c.x + r * 0.44f * t, c.y - r * 0.16f),
        strokeWidth = 2.0.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawCircle(AbyssVoid.copy(alpha = 0.9f * t), radius = r * 0.14f, center = roseCenter)
    drawCircle(primary.copy(alpha = t), radius = r * 0.14f, center = roseCenter, style = thin)
}
