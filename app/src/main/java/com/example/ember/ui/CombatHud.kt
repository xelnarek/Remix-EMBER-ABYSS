package com.example.ember.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ember.game.GameInput
import com.example.ember.model.ArenaLayout
import com.example.ember.model.HudSnapshot
import com.example.ember.model.ObstacleKind
import com.example.ember.model.PsycheResolve
import com.example.ui.theme.BellAmethystBright
import com.example.ui.theme.BoneText
import com.example.ui.theme.EmberCopper
import com.example.ui.theme.EmberGold
import com.example.ui.theme.ShieldCyan
import com.example.ui.theme.ThreatCrimson
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

private val HudObsidianDark = Color(0xE00A0709)
private val HudObsidianMid = Color(0xCC171012)
private val HudIronBorder = Color(0xFF3E2D24)
private val HudBrassHighlight = Color(0xFFAA7A3E)

private enum class EngravedGlyph {
    ALT_FIRE,
    BELL,
    ECLIPSE_ULT,
    DOUBLE_JUMP,
    DASH_WING
}

@Composable
fun CombatHud(
    snap: HudSnapshot,
    input: GameInput,
    onToggleAutoFire: () -> Unit,
    onPause: () -> Unit,
    onOpenBuild: () -> Unit = onPause
) {
    var stickKnob by remember { mutableStateOf(Offset.Zero) }
    var desktopActive by remember { mutableStateOf(false) }
    val cdMoveStick = stringResource(R.string.cd_move_stick)
    val focusRequester = remember { FocusRequester() }
    // Key hold states: 0=W, 1=S, 2=A, 3=D, 4=Up, 5=Down, 6=Left, 7=Right
    val held = remember { BooleanArray(8) }

    fun syncKeyboardMove() {
        val fwd = (if (held[0] || held[4]) 1f else 0f) - (if (held[1] || held[5]) 1f else 0f)
        val strafe = (if (held[3]) 1f else 0f) - (if (held[2]) 1f else 0f)
        input.moveY = fwd
        input.moveX = strafe
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        var prevNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (prevNs != 0L) {
                    val dtScale = ((ns - prevNs) / 16_666_667f).coerceIn(0.2f, 2.5f)
                    val yawKey = (if (held[7]) 1f else 0f) - (if (held[6]) 1f else 0f)
                    if (yawKey != 0f) {
                        input.pendingYawDelta += yawKey * 13.5f * dtScale
                    }
                }
                prevNs = ns
            }
        }
    }

    val dmgFillPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
    }
    val dmgStrokePaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            style = android.graphics.Paint.Style.STROKE
            color = android.graphics.Color.BLACK
        }
    }
    val labelPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { ev ->
                val down = ev.type == KeyEventType.KeyDown
                val up = ev.type == KeyEventType.KeyUp
                if (!down && !up) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.W -> { held[0] = down; desktopActive = true; syncKeyboardMove(); true }
                    Key.S -> { held[1] = down; desktopActive = true; syncKeyboardMove(); true }
                    Key.A -> { held[2] = down; desktopActive = true; syncKeyboardMove(); true }
                    Key.D -> { held[3] = down; desktopActive = true; syncKeyboardMove(); true }
                    Key.DirectionUp -> { held[4] = down; desktopActive = true; syncKeyboardMove(); true }
                    Key.DirectionDown -> { held[5] = down; desktopActive = true; syncKeyboardMove(); true }
                    Key.DirectionLeft -> { held[6] = down; desktopActive = true; true }
                    Key.DirectionRight -> { held[7] = down; desktopActive = true; true }
                    Key.Spacebar -> {
                        desktopActive = true
                        if (down) input.jumpPressed = true
                        true
                    }
                    Key.ShiftLeft, Key.ShiftRight -> {
                        desktopActive = true
                        if (down) input.dashPressed = true
                        true
                    }
                    Key.Q -> {
                        desktopActive = true
                        if (down) input.bellPressed = true
                        true
                    }
                    Key.C, Key.V -> {
                        desktopActive = true
                        if (down) input.altFirePressed = true
                        true
                    }
                    Key.E, Key.R -> {
                        desktopActive = true
                        if (down) input.ultPressed = true
                        true
                    }
                    Key.F -> {
                        desktopActive = true
                        if (down) onToggleAutoFire()
                        true
                    }
                    Key.Escape, Key.P -> {
                        desktopActive = true
                        if (down) onPause()
                        true
                    }
                    else -> false
                }
            }
    ) {
        val isLandscape = maxWidth > maxHeight
        val baseUiScale = if (isLandscape) {
            (min(maxWidth.value, maxHeight.value) / 415f).coerceIn(0.78f, 1.02f)
        } else {
            (min(maxWidth.value, maxHeight.value) / 390f).coerceIn(0.84f, 1.16f)
        }
        val uiScale = if (snap.simpleMobileControls) (baseUiScale * 1.12f).coerceAtMost(1.24f) else baseUiScale

        // Full-screen look pad behind controls (supports Touch drag AND Windows Mouse look + LMB fire + RMB alt-fire + MMB dash)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    var lastMousePos: Offset? = null
                    var mousePrimaryDown = false
                    var mouseSecondaryDown = false
                    var mouseTertiaryDown = false
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val first = event.changes.firstOrNull() ?: continue
                            if (first.type == PointerType.Mouse) {
                                desktopActive = true
                                val pos = first.position
                                if (event.type == PointerEventType.Exit) {
                                    lastMousePos = null
                                } else {
                                    val prev = lastMousePos
                                    if (prev != null) {
                                        val dx = pos.x - prev.x
                                        val dy = pos.y - prev.y
                                        if (hypot(dx, dy) < 220f) {
                                            input.pendingYawDelta += dx * 1.15f
                                            input.pendingPitchDelta += dy * 1.15f
                                        }
                                    }
                                    lastMousePos = pos
                                }
                                val pri = event.buttons.isPrimaryPressed
                                if (pri != mousePrimaryDown) {
                                    mousePrimaryDown = pri
                                    input.firing = pri
                                }
                                val sec = event.buttons.isSecondaryPressed
                                if (sec && !mouseSecondaryDown) {
                                    input.altFirePressed = true
                                }
                                mouseSecondaryDown = sec
                                val ter = event.buttons.isTertiaryPressed
                                if (ter && !mouseTertiaryDown) {
                                    input.dashPressed = true
                                }
                                mouseTertiaryDown = ter
                            } else {
                                for (ch in event.changes) {
                                    if (ch.pressed && !ch.isConsumed) {
                                        val d = ch.positionChange()
                                        if (d.x != 0f || d.y != 0f) {
                                            input.pendingYawDelta += d.x
                                            input.pendingPitchDelta += d.y
                                            ch.consume()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
        )

        // Blood Ember reticle, compass-radar, projected elite HP bars, telegraph sigils & floating damage numbers
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val pulse = 1f + snap.bloodEmber * 0.42f
            val gap = 9.dp.toPx() * pulse
            val arm = 7.dp.toPx()
            val crossColor = when {
                snap.perfectDashFlash > 0.1f -> ShieldCyan
                snap.adrenalineActive -> EmberGold
                snap.bloodEmber > 0.35f -> EmberGold.copy(alpha = 0.88f)
                else -> BoneText.copy(alpha = 0.86f)
            }

            // Crisp dark halo under reticle lines guarantees visibility over bright fire
            val shadowCol = Color.Black.copy(alpha = 0.65f)
            val sw = 2.dp.toPx()
            drawLine(shadowCol, Offset(cx - gap - arm, cy), Offset(cx - gap, cy), strokeWidth = sw + 2f, cap = StrokeCap.Round)
            drawLine(shadowCol, Offset(cx + gap, cy), Offset(cx + gap + arm, cy), strokeWidth = sw + 2f, cap = StrokeCap.Round)
            drawLine(shadowCol, Offset(cx, cy - gap - arm), Offset(cx, cy - gap), strokeWidth = sw + 2f, cap = StrokeCap.Round)
            drawLine(shadowCol, Offset(cx, cy + gap), Offset(cx, cy + gap + arm), strokeWidth = sw + 2f, cap = StrokeCap.Round)

            drawLine(crossColor, Offset(cx - gap - arm, cy), Offset(cx - gap, cy), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(crossColor, Offset(cx + gap, cy), Offset(cx + gap + arm, cy), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(crossColor, Offset(cx, cy - gap - arm), Offset(cx, cy - gap), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(crossColor, Offset(cx, cy + gap), Offset(cx, cy + gap + arm), strokeWidth = sw, cap = StrokeCap.Round)
            drawCircle(crossColor, radius = 1.7.dp.toPx(), center = Offset(cx, cy))

            // Subtle radial compass-radar ticks around the crosshair (enemies, totems & shrine)
            if (snap.radarBlips.isNotEmpty()) {
                val rBase = min(w, h) * 0.135f
                drawCircle(
                    color = BoneText.copy(alpha = 0.14f),
                    radius = rBase,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx())
                )
                for (blip in snap.radarBlips) {
                    // angleRad = 0 is directly ahead (top = -PI/2 on screen)
                    val a = blip.angleRad - (PI.toFloat() * 0.5f)
                    val cosA = cos(a)
                    val sinA = sin(a)
                    val proximity = 1f - blip.distNorm
                    val tickLen = when {
                        blip.kindCode == 2 -> 9.dp.toPx() + proximity * 3.dp.toPx()
                        blip.kindCode == 3 -> 7.5.dp.toPx()
                        blip.isPriority -> 8.dp.toPx() + proximity * 4.dp.toPx()
                        else -> 4.5.dp.toPx() + proximity * 2.5.dp.toPx()
                    }
                    val tickW = if (blip.isPriority || blip.kindCode == 2) 3.0.dp.toPx() else 2.0.dp.toPx()
                    val alpha = (0.45f + proximity * 0.5f).coerceIn(0.35f, 0.95f)
                    val tickCol = when (blip.kindCode) {
                        2 -> Color(0xFFFF6D3A).copy(alpha = 0.95f)
                        3 -> ShieldCyan.copy(alpha = 0.92f)
                        1 -> ThreatCrimson.copy(alpha = alpha)
                        else -> EmberGold.copy(alpha = alpha * 0.85f)
                    }
                    val p0 = Offset(cx + cosA * rBase, cy + sinA * rBase)
                    val p1 = Offset(cx + cosA * (rBase + tickLen), cy + sinA * (rBase + tickLen))
                    drawLine(shadowCol, p0, p1, strokeWidth = tickW + 2f, cap = StrokeCap.Round)
                    drawLine(tickCol, p0, p1, strokeWidth = tickW, cap = StrokeCap.Round)
                }
            }

            if (snap.hitMarker > 0.05f) {
                val hmCol = ThreatCrimson.copy(alpha = snap.hitMarker)
                val d = 6.dp.toPx()
                val l = 13.dp.toPx()
                drawLine(hmCol, Offset(cx - l, cy - l), Offset(cx - d, cy - d), strokeWidth = 2.5.dp.toPx())
                drawLine(hmCol, Offset(cx + d, cy - d), Offset(cx + l, cy - l), strokeWidth = 2.5.dp.toPx())
                drawLine(hmCol, Offset(cx - l, cy + l), Offset(cx - d, cy + d), strokeWidth = 2.5.dp.toPx())
                drawLine(hmCol, Offset(cx + d, cy + d), Offset(cx + l, cy + l), strokeWidth = 2.5.dp.toPx())
            }

            if (snap.threatArcStrength > 0.08f) {
                val arcR = min(w, h) * 0.21f
                val angleDeg = (snap.threatArcAngleRad * 180f / PI.toFloat()) - 90f
                drawArc(
                    color = ThreatCrimson.copy(alpha = snap.threatArcStrength * 0.88f),
                    startAngle = angleDeg - 26f,
                    sweepAngle = 52f,
                    useCenter = false,
                    topLeft = Offset(cx - arcR, cy - arcR),
                    size = Size(arcR * 2f, arcR * 2f),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Dynamic blood splatters & dripping streaks reacting to damage taken and madness state
            val mad = snap.madnessIntensity.coerceIn(0f, 1f)
            val pulseHalo = snap.phantomPulse.coerceIn(0f, 1f)
            val bloodVig = maxOf(
                snap.bloodVignetteIntensity,
                snap.damageFlash * 0.90f,
                if (snap.shield <= 1f) 0.45f else 0f
            ).coerceIn(0f, 1.15f)
            if (bloodVig > 0.06f || mad > 0.10f) {
                val frameAlpha = (bloodVig * 0.34f + mad * 0.24f + pulseHalo * 0.20f).coerceIn(0f, 0.62f)
                val biasCx = cx + snap.damageBiasX * w * 0.18f
                val biasCy = cy - snap.damageBiasY * h * 0.18f
                val innerR = min(w, h) * (0.44f - bloodVig * 0.09f - mad * 0.07f).coerceAtLeast(0.24f)
                val outerR = maxOf(w, h) * 0.78f
                val edgeTint = when {
                    bloodVig >= mad -> Color(0xFF7A0912).copy(alpha = frameAlpha)
                    snap.psycheResolve.isVirtue -> Color(0xFF754E1A).copy(alpha = frameAlpha * 0.6f)
                    else -> Color(0xFF420A2E).copy(alpha = frameAlpha)
                }
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to Color.Transparent,
                        (innerR / outerR).coerceIn(0.25f, 0.85f) to Color.Transparent,
                        0.82f to edgeTint.copy(alpha = frameAlpha * 0.55f),
                        1.0f to edgeTint,
                        center = Offset(biasCx, biasCy),
                        radius = outerR
                    ),
                    size = Size(w, h)
                )
            }

            if (snap.bloodSplatters.isNotEmpty()) {
                val minDim = min(w, h)
                for (splat in snap.bloodSplatters) {
                    val sx = splat.xNorm * w
                    val sy = splat.yNorm * h
                    val rPx = (splat.radiusNorm * minDim).coerceAtLeast(6f)
                    val a = splat.alpha.coerceIn(0f, 0.94f)
                    if (a <= 0.02f) continue

                    val clotCol = (if (splat.isMadnessTint) Color(0xFF280520) else Color(0xFF330408)).copy(alpha = a * 0.92f)
                    val coreCol = (if (splat.isMadnessTint) Color(0xFF8C144A) else Color(0xFF9C0E18)).copy(alpha = a * 0.86f)
                    val wetCol = (if (splat.isMadnessTint) Color(0xFFD14B8C) else Color(0xFFE04848)).copy(alpha = (a - 0.35f).coerceIn(0f, 0.52f))

                    // Central jagged multi-lobe blotch
                    drawCircle(color = clotCol, radius = rPx * 1.12f, center = Offset(sx, sy))
                    drawCircle(color = coreCol, radius = rPx * 0.86f, center = Offset(sx, sy))
                    val lobes = 5
                    for (lb in 0 until lobes) {
                        val la = splat.angleRad + lb * (2f * PI.toFloat() / lobes) + sin(splat.seed + lb * 2.1f) * 0.45f
                        val lDist = rPx * (0.48f + 0.34f * abs(cos(splat.seed * 0.7f + lb)))
                        val lRad = rPx * (0.36f + 0.24f * abs(sin(splat.seed + lb * 1.7f)))
                        val lx = sx + cos(la) * lDist
                        val ly = sy + sin(la) * lDist
                        drawCircle(color = clotCol, radius = lRad * 1.08f, center = Offset(lx, ly))
                        drawCircle(color = coreCol, radius = lRad * 0.80f, center = Offset(lx, ly))
                    }

                    // Viscous gravity blood drip running down the screen edge
                    val dripLen = splat.streakLen * minDim * (1.25f - a * 0.35f)
                    if (dripLen > 4f) {
                        val dripW = (rPx * 0.26f).coerceIn(2f, 9f)
                        val dripEndY = (sy + dripLen).coerceAtMost(h + 12f)
                        drawLine(
                            color = clotCol,
                            start = Offset(sx, sy + rPx * 0.35f),
                            end = Offset(sx, dripEndY),
                            strokeWidth = dripW * 1.25f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = coreCol,
                            start = Offset(sx, sy + rPx * 0.35f),
                            end = Offset(sx, dripEndY),
                            strokeWidth = dripW * 0.78f,
                            cap = StrokeCap.Round
                        )
                        drawCircle(color = coreCol, radius = dripW * 0.72f, center = Offset(sx, dripEndY))
                    }

                    // Directional satellite spray droplets
                    for (sp in 0 until 3) {
                        val sAng = splat.angleRad + (sp - 1) * 0.36f + sin(splat.seed + sp) * 0.18f
                        val sDist = rPx * (1.45f + sp * 0.62f)
                        val sRad = (rPx * (0.24f - sp * 0.04f)).coerceAtLeast(2.2f)
                        val pxS = sx + cos(sAng) * sDist
                        val pyS = sy + sin(sAng) * sDist
                        drawCircle(color = clotCol, radius = sRad, center = Offset(pxS, pyS))
                        drawCircle(color = coreCol, radius = sRad * 0.68f, center = Offset(pxS, pyS))
                    }

                    if (wetCol.alpha > 0.04f) {
                        drawCircle(
                            color = wetCol,
                            radius = rPx * 0.24f,
                            center = Offset(sx - rPx * 0.22f, sy - rPx * 0.22f)
                        )
                    }
                }
            }

            // Darkest Dungeon creeping sanity tendrils & Iron Crown hallucination overlay
            if (mad > 0.08f || pulseHalo > 0.06f || bloodVig > 0.22f) {
                val tendrilAlpha = (mad * 0.52f + pulseHalo * 0.38f + bloodVig * 0.22f).coerceIn(0f, 0.84f)
                val tendrilCol = Color(0xFF120612).copy(alpha = tendrilAlpha)
                val veinCol = when {
                    bloodVig > mad + 0.18f -> Color(0xFF9C101C).copy(alpha = tendrilAlpha * 0.82f)
                    snap.psycheResolve.isVirtue -> EmberGold.copy(alpha = tendrilAlpha * 0.72f)
                    else -> Color(0xFF8A1838).copy(alpha = tendrilAlpha * 0.76f)
                }
                val reach = min(w, h) * (0.10f + mad * 0.18f + pulseHalo * 0.10f + bloodVig * 0.07f)
                val corners = arrayOf(
                    Offset(0f, 0f) to Offset(1f, 1f),
                    Offset(w, 0f) to Offset(-1f, 1f),
                    Offset(0f, h) to Offset(1f, -1f),
                    Offset(w, h) to Offset(-1f, -1f)
                )
                for (cIdx in corners.indices) {
                    val (origin, dir) = corners[cIdx]
                    val maxT = if (mad > 0.35f || pulseHalo > 0.12f) 3 else 2
                    for (t in 0..maxT) {
                        val sway = sin(snap.timeSec * (2.6f + t * 0.9f) + cIdx * 1.4f + t) * 18.dp.toPx() * (0.4f + mad + bloodVig * 0.3f)
                        val lenScale = (0.70f + t * 0.25f) * reach
                        val endX = origin.x + dir.x * lenScale * (if (t % 2 == 1) 1.15f else 0.82f)
                        val endY = origin.y + dir.y * lenScale * (if (t % 2 == 0) 1.15f else 0.82f)
                        val ctrlX = (origin.x + endX) * 0.5f + sway * dir.y
                        val ctrlY = (origin.y + endY) * 0.5f - sway * dir.x
                        val tendril = Path().apply {
                            moveTo(origin.x, origin.y)
                            quadraticTo(ctrlX, ctrlY, endX, endY)
                        }
                        drawPath(tendril, color = tendrilCol, style = Stroke(width = (7.5f - t * 1.5f).dp.toPx(), cap = StrokeCap.Round))
                        drawPath(tendril, color = veinCol, style = Stroke(width = (2.2f - t * 0.35f).dp.toPx(), cap = StrokeCap.Round))
                    }
                }

                // Deep pulsating inky shadow lobes along top and bottom edges at high madness
                if (mad > 0.26f || pulseHalo > 0.08f) {
                    val shadowEdgeAlpha = (mad * 0.44f + pulseHalo * 0.38f).coerceIn(0f, 0.72f)
                    val inkyPulse = sin(snap.timeSec * 3.4f) * 0.5f + 0.5f
                    val lobeReach = 20.dp.toPx() * (1f + inkyPulse * 0.55f) * (mad + pulseHalo)
                    val inkyShadowBrushTop = Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = shadowEdgeAlpha),
                        1.0f to Color.Transparent,
                        startY = 0f,
                        endY = lobeReach * 2.6f
                    )
                    drawRect(brush = inkyShadowBrushTop, size = Size(w, lobeReach * 2.6f))
                    val inkyShadowBrushBottom = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = shadowEdgeAlpha),
                        startY = h - lobeReach * 2.6f,
                        endY = h
                    )
                    drawRect(
                        brush = inkyShadowBrushBottom,
                        topLeft = Offset(0f, h - lobeReach * 2.6f),
                        size = Size(w, lobeReach * 2.6f)
                    )
                }
            }

            if (pulseHalo > 0.12f || snap.psycheResolve.isAffliction) {
                val crownAlpha = maxOf(
                    pulseHalo * 0.72f,
                    if (snap.psycheResolve.isAffliction) (0.20f + 0.10f * sin(snap.timeSec * 3.4f)) else 0f
                ).coerceIn(0f, 0.78f)
                val crownCol = (if (snap.psycheResolve.isVirtue) EmberGold else Color(0xFFB3244A)).copy(alpha = crownAlpha)
                val crownY = h * 0.22f
                val crownW = 54.dp.toPx() * (1f + pulseHalo * 0.12f)
                val crownH = 26.dp.toPx()
                val crownArc = Path().apply {
                    moveTo(cx - crownW, crownY + crownH * 0.35f)
                    quadraticTo(cx, crownY + crownH * 0.70f, cx + crownW, crownY + crownH * 0.35f)
                }
                drawPath(crownArc, color = Color.Black.copy(alpha = crownAlpha * 0.5f), style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))
                drawPath(crownArc, color = crownCol, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                val spikes = 5
                for (s in 0 until spikes) {
                    val f = (s / (spikes - 1).toFloat()) * 2f - 1f // -1..1
                    val bx = cx + f * crownW * 0.85f
                    val by = crownY + (1f - f * f) * crownH * 0.52f + crownH * 0.08f
                    val spikeH = crownH * (1.25f - abs(f) * 0.42f)
                    val tipX = cx + f * crownW * 1.12f
                    val tipY = by - spikeH
                    val spike = Path().apply {
                        moveTo(bx - 4.5.dp.toPx(), by)
                        lineTo(tipX, tipY)
                        lineTo(bx + 4.5.dp.toPx(), by)
                    }
                    drawPath(spike, color = crownCol, style = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }

            val nativeCanvas = drawContext.canvas.nativeCanvas

            // Contextual Boss / Mini-Boss / Elite overhead HP bars, tier-distinct glowing sigils & expanding attack telegraphs
            if (snap.enemyMarkers.isNotEmpty()) {
                val sigilPulse = 0.78f + 0.22f * sin(snap.timeSec * 20f)
                val px1 = 1.dp.toPx()
                for (m in snap.enemyMarkers) {
                    val mx = m.xNorm * w
                    val my = m.yNorm * h
                    if (mx < -60f || mx > w + 60f || my < -60f || my > h + 60f) continue

                    val tierCol = if (m.affixColorHex != 0L) Color(m.affixColorHex) else ThreatCrimson
                    var topAnchorY = my

                    if (m.showHpBar) {
                        val barW = when {
                            m.isBoss -> 100.dp.toPx()
                            m.isMiniBoss -> 76.dp.toPx()
                            else -> 58.dp.toPx()
                        }
                        val barH = when {
                            m.isBoss -> 8.5.dp.toPx()
                            m.isMiniBoss -> 6.5.dp.toPx()
                            else -> 5.5.dp.toPx()
                        }
                        val left = mx - barW * 0.5f
                        val top = my - barH * 0.5f

                        // Multi-pass soft outer glow halo behind the obsidian frame
                        drawRect(
                            color = tierCol.copy(alpha = 0.20f),
                            topLeft = Offset(left - 4f * px1, top - 3f * px1),
                            size = Size(barW + 8f * px1, barH + 6f * px1)
                        )
                        drawRect(
                            color = HudObsidianDark,
                            topLeft = Offset(left - 1.5f * px1, top - 1.5f * px1),
                            size = Size(barW + 3f * px1, barH + 3f * px1)
                        )
                        val fillRatio = m.hpRatio.coerceIn(0f, 1f)
                        val fillBrush = when {
                            m.isBoss && m.bossPhase == 2 -> Brush.horizontalGradient(
                                listOf(Color(0xFF6B0812), ThreatCrimson, Color(0xFFFF7A45))
                            )
                            m.isBoss -> Brush.horizontalGradient(
                                listOf(Color(0xFF5E0D1B), ThreatCrimson, EmberGold)
                            )
                            m.isMiniBoss -> Brush.horizontalGradient(
                                listOf(ThreatCrimson, EmberCopper, EmberGold)
                            )
                            else -> Brush.horizontalGradient(
                                listOf(tierCol.copy(alpha = 0.78f), tierCol)
                            )
                        }
                        drawRect(
                            brush = fillBrush,
                            topLeft = Offset(left, top),
                            size = Size(barW * fillRatio, barH)
                        )
                        // Sharp border frame
                        drawRect(
                            color = tierCol.copy(alpha = 0.94f),
                            topLeft = Offset(left - 1.2f * px1, top - 1.2f * px1),
                            size = Size(barW + 2.4f * px1, barH + 2.4f * px1),
                            style = Stroke(width = if (m.isBoss) 1.5f * px1 else 1.1f * px1)
                        )
                        // Archon Boss 50% phase threshold diamond notch
                        if (m.isBoss) {
                            val midX = mx
                            val midY = top + barH * 0.5f
                            val nw = 3.2f * px1
                            val nh = barH * 0.85f
                            val notch = Path().apply {
                                moveTo(midX, midY - nh)
                                lineTo(midX + nw, midY)
                                lineTo(midX, midY + nh)
                                lineTo(midX - nw, midY)
                                close()
                            }
                            drawPath(notch, color = BoneText.copy(alpha = 0.92f))
                        }

                        // Name / Affix label above bar
                        var labelBottomY = top - 3.5f * px1
                        if (m.affixLabel.isNotEmpty()) {
                            val tSize = when {
                                m.isBoss -> 10.5f * px1
                                m.isMiniBoss -> 9.5f * px1
                                else -> 8.8f * px1
                            }
                            labelPaint.textSize = tSize
                            labelPaint.color = android.graphics.Color.BLACK
                            nativeCanvas.drawText(m.affixLabel.uppercase(), mx + 1f, labelBottomY + 1f, labelPaint)
                            labelPaint.color = tierCol.toArgb()
                            nativeCanvas.drawText(m.affixLabel.uppercase(), mx, labelBottomY, labelPaint)
                            labelBottomY -= tSize + 1.5f * px1
                        }

                        // Tier-distinct glowing sigil floating above the label
                        val sigilCy = labelBottomY - 6.5f * px1
                        drawThreatSigil(
                            cx = mx,
                            cy = sigilCy,
                            isBoss = m.isBoss,
                            isMiniBoss = m.isMiniBoss,
                            affixOrdinal = m.affixOrdinal,
                            color = tierCol,
                            pulse = sigilPulse,
                            px = px1
                        )
                        topAnchorY = sigilCy - 14f * px1
                    }

                    // Multi-stage Attack Telegraph Indicator: expanding charge ring + warning rune
                    if (m.telegraphing) {
                        val tg = m.telegraphProgress.coerceIn(0f, 1f)
                        val sy = if (m.showHpBar) topAnchorY - 8f * px1 else my - 10f * px1
                        val baseR = (7.5f + tg * 6.5f) * px1
                        val outerR = baseR + (1f - tg) * 8.5f * px1
                        val warnCol = if (tg > 0.65f) ThreatCrimson else Color(0xFFFFB703)

                        // Soft radial glow behind warning rune
                        drawCircle(
                            color = warnCol.copy(alpha = 0.22f + tg * 0.26f),
                            radius = baseR + 4f * px1,
                            center = Offset(mx, sy)
                        )
                        // Expanding outer shock ring contracting/pulsing toward release
                        drawCircle(
                            color = warnCol.copy(alpha = (0.35f + tg * 0.55f) * (1f - tg * 0.3f)),
                            radius = outerR,
                            center = Offset(mx, sy),
                            style = Stroke(width = 1.4f * px1)
                        )
                        // Dark ring backing + sweeping charge arc (0° -> 360° * tg)
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.78f),
                            radius = baseR,
                            center = Offset(mx, sy)
                        )
                        drawArc(
                            color = warnCol.copy(alpha = 0.96f),
                            startAngle = -90f,
                            sweepAngle = 360f * tg,
                            useCenter = false,
                            topLeft = Offset(mx - baseR, sy - baseR),
                            size = Size(baseR * 2f, baseR * 2f),
                            style = Stroke(width = 2.6f * px1, cap = StrokeCap.Round)
                        )
                        // Inner warning diamond rune + exclamation mark
                        val dR = 6.2f * px1 * sigilPulse
                        val rune = Path().apply {
                            moveTo(mx, sy - dR)
                            lineTo(mx + dR, sy)
                            lineTo(mx, sy + dR)
                            lineTo(mx - dR, sy)
                            close()
                        }
                        drawPath(rune, color = warnCol.copy(alpha = 0.90f), style = Stroke(width = 1.2f * px1))
                        labelPaint.textSize = (10.5f + tg * 2.5f) * px1
                        labelPaint.color = android.graphics.Color.BLACK
                        nativeCanvas.drawText("!", mx + 1f, sy + 4f * px1 + 1f, labelPaint)
                        labelPaint.color = if (tg > 0.7f) BoneText.toArgb() else EmberGold.toArgb()
                        nativeCanvas.drawText("!", mx, sy + 4f * px1, labelPaint)
                    }
                }
            }

            // Projected 3D floating damage & crit numbers
            if (snap.damageNumbers.isNotEmpty()) {
                for (dn in snap.damageNumbers) {
                    val dx = dn.xNorm * w
                    val dy = dn.yNorm * h
                    if (dx < -40f || dx > w + 40f || dy < -40f || dy > h + 40f) continue
                    val text = if (dn.isCrit) "${dn.amount}!" else "${dn.amount}"
                    val tSize = if (dn.isCrit) 19.dp.toPx() else 13.5.dp.toPx()
                    val alphaInt = (dn.alpha.coerceIn(0f, 1f) * 255f).toInt()
                    val baseCol = if (dn.isCrit) EmberGold else BoneText
                    dmgStrokePaint.textSize = tSize
                    dmgStrokePaint.strokeWidth = if (dn.isCrit) 4.5f else 3.2f
                    dmgStrokePaint.alpha = alphaInt
                    dmgFillPaint.textSize = tSize
                    dmgFillPaint.color = baseCol.toArgb()
                    dmgFillPaint.alpha = alphaInt
                    nativeCanvas.drawText(text, dx, dy, dmgStrokePaint)
                    nativeCanvas.drawText(text, dx, dy, dmgFillPaint)
                }
            }
        }

        // Safe-area HUD chrome
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: High-contrast obsidian telemetry plaques + Boss HP Bar + Engraved Pause
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = HudObsidianDark,
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, HudIronBorder)
                            ) {
                                Text(
                                    text = formatRunTime(snap.timeSec),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = MaterialTheme.typography.labelLarge.fontFamily,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = BoneText,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Surface(
                                color = HudObsidianDark,
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, EmberCopper.copy(alpha = 0.72f))
                            ) {
                                Text(
                                    text = "FALA ${snap.wave}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = EmberGold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            if (snap.tempoMultiplier > 1.05f) {
                                val tCol = if (snap.adrenalineActive) ThreatCrimson else EmberCopper
                                Surface(
                                    color = HudObsidianDark,
                                    shape = RoundedCornerShape(4.dp),
                                    border = BorderStroke(1.dp, tCol)
                                ) {
                                    Text(
                                        text = "${"%.2f".format(snap.tempoMultiplier)}×",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (snap.adrenalineActive) EmberGold else tCol,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // Compact Zone + Campaign Stage Objective tracker
                        if (snap.stageObjectiveText.isNotEmpty() || snap.zoneName.isNotEmpty()) {
                            Surface(
                                color = HudObsidianDark.copy(alpha = 0.88f),
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(0.9.dp, if (snap.stageEndless) BellAmethystBright.copy(alpha = 0.6f) else HudBrassHighlight.copy(alpha = 0.72f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .widthIn(max = 228.dp)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (snap.stageEndless) "OTCHŁAŃ" else snap.stageTitle.uppercase(),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.6.sp
                                            ),
                                            color = if (snap.stageEndless) BellAmethystBright else EmberGold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (snap.zoneName.isNotEmpty()) {
                                            Text(
                                                text = "· ${snap.zoneName}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 8.sp),
                                                color = BoneText.copy(alpha = 0.68f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (snap.stageObjectiveText.isNotEmpty()) {
                                        Text(
                                            text = snap.stageObjectiveText,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = BoneText.copy(alpha = 0.90f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!snap.stageEndless) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(2.5.dp)
                                                    .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(2.dp))
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxHeight()
                                                        .fillMaxWidth(snap.stageProgress.coerceIn(0f, 1f))
                                                        .background(
                                                            Brush.horizontalGradient(listOf(EmberCopper, EmberGold)),
                                                            RoundedCornerShape(2.dp)
                                                        )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Shield diamonds + gems + streak inside dark backing
                        Surface(
                            color = HudObsidianDark,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, HudIronBorder.copy(alpha = 0.85f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                val maxS = snap.maxShield.toInt().coerceAtLeast(1)
                                for (i in 0 until maxS) {
                                    val active = snap.shield >= i + 0.5f
                                    Box(
                                        modifier = Modifier
                                            .width(16.dp)
                                            .height(6.dp)
                                            .background(
                                                if (active) ShieldCyan else Color.White.copy(alpha = 0.14f),
                                                RoundedCornerShape(1.5.dp)
                                            )
                                            .border(
                                                0.6.dp,
                                                if (active) BoneText.copy(alpha = 0.5f) else HudIronBorder,
                                                RoundedCornerShape(1.5.dp)
                                            )
                                    )
                                }
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("◆ ${snap.gems}", style = MaterialTheme.typography.labelMedium, color = EmberGold)
                                if (snap.streak >= 3) {
                                    Text(
                                        text = "×${snap.streak}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (snap.adrenalineActive) EmberGold else ThreatCrimson
                                    )
                                }
                                if (snap.pylonBoostActive) {
                                    BadgeChip("PYLON +ULT", EmberGold)
                                }
                                if (snap.frenzyActive) {
                                    BadgeChip("FURIA ×1.45", ThreatCrimson)
                                }
                            }
                        }

                        // Engraved XP bar
                        Box(
                            modifier = Modifier
                                .width(156.dp)
                                .height(4.dp)
                                .background(HudObsidianDark, RoundedCornerShape(2.dp))
                                .border(0.6.dp, HudIronBorder, RoundedCornerShape(2.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(snap.xpProgress.coerceIn(0f, 1f))
                                    .background(
                                        Brush.horizontalGradient(listOf(ThreatCrimson, EmberCopper, EmberGold)),
                                        RoundedCornerShape(2.dp)
                                    )
                            )
                        }

                        // Darkest Dungeon Sanity & Iron Crown Resolve plaque
                        val resolveCol = Color(snap.psycheResolve.colorHex)
                        Surface(
                            color = HudObsidianDark.copy(alpha = 0.90f),
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(
                                width = if (snap.psycheResolve.isAffliction || snap.sanity < 35f) 1.2.dp else 0.8.dp,
                                color = resolveCol.copy(alpha = if (snap.psycheResolve.isAffliction) 0.92f else 0.58f)
                            ),
                            modifier = Modifier.testTag("sanity_hud_plaque")
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(172.dp)
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalArrangement = Arrangement.spacedBy(2.5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Canvas(modifier = Modifier.size(12.dp)) {
                                            val cw = size.width
                                            val ch = size.height
                                            val p = Path().apply {
                                                moveTo(cw * 0.10f, ch * 0.82f)
                                                lineTo(cw * 0.18f, ch * 0.28f)
                                                lineTo(cw * 0.36f, ch * 0.58f)
                                                lineTo(cw * 0.50f, ch * 0.14f)
                                                lineTo(cw * 0.64f, ch * 0.58f)
                                                lineTo(cw * 0.82f, ch * 0.28f)
                                                lineTo(cw * 0.90f, ch * 0.82f)
                                                close()
                                            }
                                            drawPath(p, color = resolveCol.copy(alpha = 0.35f))
                                            drawPath(p, color = resolveCol, style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Round))
                                        }
                                        Text(
                                            text = snap.psycheResolve.title.uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.2.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.5.sp
                                            ),
                                            color = resolveCol,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "${snap.sanity.toInt()}%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (snap.sanity <= 25f) ThreatCrimson else BoneText.copy(alpha = 0.90f)
                                    )
                                }
                                // 10 Darkest Dungeon segmented sanity pips
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    val filledPips = ((snap.sanity + 4.9f) / 10f).toInt().coerceIn(0, 10)
                                    for (pip in 0 until 10) {
                                        val isLit = pip < filledPips
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(3.5.dp)
                                                .background(
                                                    color = if (isLit) resolveCol else Color.White.copy(alpha = 0.12f),
                                                    shape = RoundedCornerShape(1.dp)
                                                )
                                        )
                                    }
                                }
                            }
                        }

                        if (snap.difficultyLabel.isNotEmpty() || snap.runWeaponLevel > 1 || snap.runMutatorBadge.isNotEmpty() || snap.activeSynergies.isNotEmpty() || snap.activePacts.isNotEmpty() || snap.activeArtifacts.isNotEmpty() || snap.worldEventLabel.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (snap.difficultyLabel.isNotEmpty()) {
                                    BadgeChip(snap.difficultyLabel.uppercase(), EmberCopper)
                                }
                                if (snap.runWeaponLevel > 1) {
                                    val roman = when (snap.runWeaponLevel) {
                                        2 -> "II"
                                        3 -> "III"
                                        else -> "IV"
                                    }
                                    BadgeChip("BR. $roman", EmberGold)
                                }
                                if (snap.runMutatorBadge.isNotEmpty()) {
                                    BadgeChip(snap.runMutatorBadge, BellAmethystBright)
                                }
                                if (snap.activeArtifacts.isNotEmpty()) {
                                    BadgeChip("❖ ${snap.activeArtifacts.size}", ShieldCyan)
                                }
                                snap.activeSynergies.take(1).forEach {
                                    BadgeChip("★ $it", EmberGold)
                                }
                                snap.activePacts.take(1).forEach {
                                    BadgeChip(it, ThreatCrimson)
                                }
                                if (snap.worldEventLabel.isNotEmpty()) {
                                    BadgeChip(snap.worldEventLabel, ThreatCrimson)
                                }
                            }
                        }

                        // Compact active event timer; the red telegraphs are reflected by this live progress strip.
                        if (snap.worldEventLabel.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "WYDARZENIE · ${snap.worldEventLabel}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                                    color = ThreatCrimson
                                )
                                Box(
                                    modifier = Modifier
                                        .width(112.dp)
                                        .height(2.5.dp)
                                        .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(2.dp))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(snap.worldEventProgress.coerceIn(0f, 1f))
                                            .background(ThreatCrimson, RoundedCornerShape(2.dp))
                                    )
                                }
                            }
                        }

                        // Live effective combat stats pill (DMG mult, estimated DPS, Crit, Synergies)
                        Surface(
                            color = HudObsidianDark.copy(alpha = 0.86f),
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(0.8.dp, HudIronBorder.copy(alpha = 0.9f))
                        ) {
                            val statsLine = buildString {
                                append("OBR ${"%.2f".format(snap.dmgMultEffective)}×")
                                append(" · DPS ${snap.estimatedDps.toInt()}")
                                if (snap.critChanceEffective > 0.01f) {
                                    append(" · KRYT ${(snap.critChanceEffective * 100).toInt()}%")
                                }
                                if (snap.activeSynergies.isNotEmpty()) {
                                    append(" · ★${snap.activeSynergies.size}")
                                }
                            }
                            Text(
                                text = statsLine,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 8.8.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = BoneText.copy(alpha = 0.88f),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                            )
                        }

                        // Compact Wave Contract Tracker
                        if (snap.contractText.isNotEmpty()) {
                            Surface(
                                color = HudObsidianDark.copy(alpha = 0.86f),
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(
                                    0.8.dp,
                                    if (snap.contractProgress >= 1f) EmberGold else ShieldCyan.copy(alpha = 0.55f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = snap.contractText,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (snap.contractProgress >= 1f) EmberGold else ShieldCyan
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(120.dp)
                                            .height(2.5.dp)
                                            .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(2.dp))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(snap.contractProgress.coerceIn(0f, 1f))
                                                .background(
                                                    if (snap.contractProgress >= 1f) EmberGold else ShieldCyan,
                                                    RoundedCornerShape(2.dp)
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // 1-tap Active Build Summary trigger (min 48.dp touch target)
                            Surface(
                                onClick = onOpenBuild,
                                color = HudObsidianDark,
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (snap.activeSynergies.isNotEmpty()) ShieldCyan else HudIronBorder
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("hud_build_button")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 9.dp)
                                ) {
                                    val modCount = snap.activeEvolutions.size + snap.activePacts.size + snap.activeArtifacts.size
                                    Text(
                                        text = if (modCount > 0) "BUILD ($modCount)" else "BUILD",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (snap.activeSynergies.isNotEmpty()) ShieldCyan else EmberGold
                                    )
                                }
                            }

                            // 1-tap optional Auto-Fire toggle plaque (min 48.dp touch target)
                            Surface(
                                onClick = onToggleAutoFire,
                                color = if (snap.autoFireEnabled) EmberCopper.copy(alpha = 0.24f) else HudObsidianDark,
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, if (snap.autoFireEnabled) EmberGold else HudIronBorder),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("hud_autofire_toggle")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Text(
                                        text = if (snap.autoFireEnabled) "AUTO: WŁ" else "AUTO: WYŁ",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (snap.autoFireEnabled) EmberGold else BoneText.copy(alpha = 0.65f)
                                    )
                                }
                            }

                            // Dark-backed crisp telemetry pill (never unreadable against sky!)
                            Surface(
                                color = HudObsidianDark,
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, HudIronBorder)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${snap.fpsEstimate} FPS",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = BoneText.copy(alpha = 0.90f)
                                    )
                                    if (snap.hdrActive) {
                                        Text(
                                            text = "HDR",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = EmberGold
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = onPause,
                                modifier = Modifier
                                    .testTag("pause_button")
                                    .background(HudObsidianDark, CircleShape)
                                    .border(1.5.dp, HudBrassHighlight.copy(alpha = 0.78f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Pause,
                                    contentDescription = stringResource(R.string.cd_pause),
                                    tint = EmberGold,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        // Compact Tactical Minimap (cover obstacles, central dais, player cone, totems, shrine & threats)
                        TacticalMinimap(
                            snap = snap,
                            modifier = Modifier.size(if (isLandscape) 82.dp else 76.dp)
                        )
                    }
                }

                // Epic Archon Boss HP Bar
                androidx.compose.animation.AnimatedVisibility(
                    visible = snap.bossActive,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = snap.bossName,
                            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.4.sp),
                            color = if (snap.bossPhase == 2) ThreatCrimson else EmberGold
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(11.dp)
                                .background(HudObsidianDark, RoundedCornerShape(3.dp))
                                .border(
                                    1.2.dp,
                                    if (snap.bossPhase == 2) ThreatCrimson else HudBrassHighlight,
                                    RoundedCornerShape(3.dp)
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(snap.bossHpRatio.coerceIn(0f, 1f))
                                    .background(
                                        Brush.horizontalGradient(
                                            if (snap.bossPhase == 2) {
                                                listOf(Color(0xFF7B0C16), ThreatCrimson, EmberGold)
                                            } else {
                                                listOf(Color(0xFF5E0D1B), ThreatCrimson, EmberGold)
                                            }
                                        ),
                                        RoundedCornerShape(2.dp)
                                    )
                            )
                        }
                    }
                }

                // Mini-Boss HP Bar
                androidx.compose.animation.AnimatedVisibility(
                    visible = snap.miniBossActive,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "MINI-BOSS · ${snap.miniBossName}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                letterSpacing = 1.8.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = EmberCopper
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .background(HudObsidianDark, RoundedCornerShape(3.dp))
                                .border(1.dp, EmberCopper, RoundedCornerShape(3.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(snap.miniBossHpRatio.coerceIn(0f, 1f))
                                    .background(
                                        Brush.horizontalGradient(listOf(ThreatCrimson, EmberCopper, EmberGold)),
                                        RoundedCornerShape(2.dp)
                                    )
                            )
                        }
                    }
                }
                // Top-anchored Ritual Subtitles, Shrine Prompt & Narrator Chronicle (never blocks crosshair!)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = snap.shrinePrompt.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            color = HudObsidianDark,
                            shape = chamferShape(10f),
                            border = BorderStroke(1.2.dp, ShieldCyan)
                        ) {
                            Text(
                                text = "❖  ${snap.shrinePrompt}  ❖",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    letterSpacing = 1.2.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                color = ShieldCyan,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = snap.subtitleAlpha > 0.05f && snap.subtitleText.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            color = HudObsidianDark,
                            shape = chamferShape(10f),
                            border = BorderStroke(
                                width = 1.dp,
                                brush = Brush.horizontalGradient(
                                    listOf(HudIronBorder, EmberCopper, HudBrassHighlight, EmberCopper, HudIronBorder)
                                )
                            )
                        ) {
                            Text(
                                text = "◆  ${snap.subtitleText}  ◆",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    letterSpacing = 1.4.sp,
                                    fontSize = 10.5.sp
                                ),
                                color = EmberGold.copy(alpha = snap.subtitleAlpha.coerceIn(0.45f, 1f)),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                            )
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = snap.narratorAlpha > 0.05f && snap.narratorLine.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            color = HudObsidianDark.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(0.9.dp, BellAmethystBright.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = "„${snap.narratorLine}”",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = BoneText.copy(alpha = snap.narratorAlpha.coerceIn(0.55f, 1f)),
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .widthIn(max = 360.dp)
                                    .padding(horizontal = 12.dp, vertical = 3.dp)
                            )
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = snap.tutorialHintText.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            color = HudObsidianDark.copy(alpha = 0.82f),
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(0.8.dp, ShieldCyan.copy(alpha = 0.52f))
                        ) {
                            Text(
                                text = snap.tutorialHintText,
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp),
                                color = ShieldCyan.copy(alpha = 0.94f),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.5.dp)
                            )
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = snap.whisperAlpha > 0.04f && snap.whisperText.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        val jitterPx = sin(snap.timeSec * 36f) * (1.4f + snap.madnessIntensity * 2.8f)
                        Surface(
                            color = Color(0xD8120710),
                            shape = chamferShape(8f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = Color(0xFF8B224B).copy(alpha = (snap.whisperAlpha * 0.85f).coerceIn(0.3f, 0.95f))
                            ),
                            modifier = Modifier
                                .testTag("whisper_overlay")
                                .graphicsLayer { translationX = jitterPx }
                        ) {
                            Text(
                                text = "„${snap.whisperText}”",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 10.5.sp,
                                    fontStyle = FontStyle.Italic,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.6.sp
                                ),
                                color = Color(0xFFD6B4DA).copy(alpha = snap.whisperAlpha.coerceIn(0.4f, 0.96f)),
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .widthIn(max = 330.dp)
                                    .padding(horizontal = 14.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Bottom Controls: Engraved Compass Thumbstick | Desktop Hint | Engraved Action Icon Cluster
            val stickDp = (if (isLandscape) 104f else 114f).times(uiScale).dp
            val fireDp = (if (isLandscape) 74f else 80f).times(uiScale * if (snap.simpleMobileControls) 1.08f else 1.0f).dp
            val btnW = (if (isLandscape) 72f else 76f).times(uiScale).dp
            val btnH = (48f * uiScale).coerceAtLeast(48f).dp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // Carved Antique Obsidian Compass Thumbstick
                Box(
                    modifier = Modifier
                        .size(stickDp)
                        .semantics { contentDescription = cdMoveStick }
                        .testTag("move_thumbstick")
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(listOf(HudObsidianMid, HudObsidianDark))
                        )
                        .border(2.dp, HudIronBorder, CircleShape)
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragEnd = {
                                    stickKnob = Offset.Zero
                                    input.moveX = 0f
                                    input.moveY = 0f
                                },
                                onDragCancel = {
                                    stickKnob = Offset.Zero
                                    input.moveX = 0f
                                    input.moveY = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val maxR = 40.dp.toPx() * uiScale
                                    val next = stickKnob + dragAmount
                                    val len = hypot(next.x, next.y)
                                    val clamped = if (len > maxR) {
                                        val angle = atan2(next.y, next.x)
                                        Offset(cos(angle) * maxR, sin(angle) * maxR)
                                    } else next
                                    stickKnob = clamped
                                    input.moveX = (clamped.x / maxR).coerceIn(-1f, 1f)
                                    input.moveY = (-clamped.y / maxR).coerceIn(-1f, 1f)
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val c = Offset(size.width * 0.5f, size.height * 0.5f)
                        val rOuter = size.minDimension * 0.44f
                        val rInner = size.minDimension * 0.30f
                        // Carved brass inner bezel ring
                        drawCircle(
                            color = HudBrassHighlight.copy(alpha = 0.55f),
                            radius = rOuter,
                            center = c,
                            style = Stroke(width = 1.dp.toPx())
                        )
                        drawCircle(
                            color = EmberCopper.copy(alpha = 0.25f),
                            radius = rInner,
                            center = c,
                            style = Stroke(width = 1.dp.toPx())
                        )
                        // Cardinal engraved compass ticks
                        for (i in 0 until 4) {
                            val a = i * (PI.toFloat() * 0.5f)
                            val p0 = Offset(c.x + cos(a) * (rOuter - 5.dp.toPx()), c.y + sin(a) * (rOuter - 5.dp.toPx()))
                            val p1 = Offset(c.x + cos(a) * rOuter, c.y + sin(a) * rOuter)
                            drawLine(EmberGold.copy(alpha = 0.7f), p0, p1, strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
                        }
                        // Dark obsidian rimmed ember knob
                        val knobPos = c + stickKnob
                        val knobCol = if (snap.adrenalineActive) EmberGold else EmberCopper
                        drawCircle(Color.Black.copy(alpha = 0.7f), radius = 21.dp.toPx(), center = knobPos)
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(knobCol, Color(0xFF452010)),
                                center = knobPos,
                                radius = 19.dp.toPx()
                            ),
                            radius = 19.dp.toPx(),
                            center = knobPos
                        )
                        drawCircle(
                            color = EmberGold.copy(alpha = 0.78f),
                            radius = 19.dp.toPx(),
                            center = knobPos,
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                    }
                }

                if (desktopActive) {
                    Surface(
                        color = HudObsidianDark,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, HudIronBorder)
                    ) {
                        Text(
                            text = "WASD RUCH · MYSZ CEL · LPM OGIEŃ · PPM/C ALT · SHIFT ZRYW · Q DZWON · E ULT · F AUTO",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp),
                            color = BoneText.copy(alpha = 0.78f),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Right Engraved Combat Action Cluster
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val topBtnW = (66f * uiScale).dp
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EngravedActionButton(
                            label = stringResource(R.string.btn_alt),
                            glyph = EngravedGlyph.ALT_FIRE,
                            charge = snap.altFireCharge,
                            accent = ShieldCyan,
                            readyTint = EmberCopper,
                            tag = "alt_fire_button",
                            cd = stringResource(R.string.cd_alt),
                            btnW = topBtnW,
                            btnH = btnH,
                            onClick = { input.altFirePressed = true }
                        )
                        EngravedActionButton(
                            label = stringResource(R.string.btn_bell),
                            glyph = EngravedGlyph.BELL,
                            charge = snap.bellCharge,
                            accent = EmberGold,
                            readyTint = BellAmethystBright,
                            tag = "bell_button",
                            cd = stringResource(R.string.cd_bell),
                            btnW = topBtnW,
                            btnH = btnH,
                            onClick = { input.bellPressed = true }
                        )
                        EngravedActionButton(
                            label = stringResource(R.string.btn_ult),
                            glyph = EngravedGlyph.ECLIPSE_ULT,
                            charge = snap.ultCharge,
                            accent = EmberGold,
                            readyTint = ThreatCrimson,
                            tag = "ult_button",
                            cd = stringResource(R.string.cd_ult),
                            btnW = topBtnW,
                            btnH = btnH,
                            onClick = { input.ultPressed = true }
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            EngravedActionButton(
                                label = "SKOK ×${snap.jumpsRemaining}",
                                glyph = EngravedGlyph.DOUBLE_JUMP,
                                charge = (snap.jumpsRemaining.toFloat() / snap.maxJumps.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f),
                                accent = BoneText,
                                readyTint = EmberCopper,
                                pips = snap.jumpsRemaining,
                                maxPips = snap.maxJumps,
                                tag = "jump_button",
                                cd = stringResource(R.string.cd_jump),
                                btnW = btnW,
                                btnH = btnH,
                                onClick = { input.jumpPressed = true }
                            )
                            EngravedActionButton(
                                label = stringResource(R.string.btn_dash),
                                glyph = EngravedGlyph.DASH_WING,
                                charge = snap.dashCharge,
                                accent = ShieldCyan,
                                readyTint = ShieldCyan,
                                tag = "dash_button",
                                cd = stringResource(R.string.cd_dash),
                                btnW = btnW,
                                btnH = btnH,
                                onClick = { input.dashPressed = true }
                            )
                        }

                        // Large Ornate Engraved Blood-Crimson Fire Medallion (also allows drag-to-aim while firing!)
                        val fireCd = stringResource(R.string.cd_fire)
                        val fireRim = if (snap.adrenalineActive) EmberGold else HudBrassHighlight
                        Box(
                            modifier = Modifier
                                .size(fireDp)
                                .testTag("fire_button")
                                .semantics { contentDescription = fireCd }
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(Color(0xFF8C141A), Color(0xFF2B070B), HudObsidianDark)
                                    )
                                )
                                .border(2.2.dp, fireRim, CircleShape)
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        input.firing = true
                                        var prevPos = down.position
                                        while (true) {
                                            val ev = awaitPointerEvent()
                                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!ch.pressed) break
                                            val delta = ch.position - prevPos
                                            prevPos = ch.position
                                            if (delta.x != 0f || delta.y != 0f) {
                                                input.pendingYawDelta += delta.x
                                                input.pendingPitchDelta += delta.y
                                            }
                                            ch.consume()
                                        }
                                        input.firing = false
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val c = Offset(size.width * 0.5f, size.height * 0.5f)
                                val r = size.minDimension * 0.39f
                                // Inner forged dark ring
                                drawCircle(
                                    color = Color.Black.copy(alpha = 0.72f),
                                    radius = r + 3.dp.toPx(),
                                    center = c,
                                    style = Stroke(width = 2.dp.toPx())
                                )
                                // Engraved brass cardinal reticle spikes
                                drawCircle(
                                    color = fireRim.copy(alpha = 0.65f),
                                    radius = r,
                                    center = c,
                                    style = Stroke(width = 1.dp.toPx())
                                )
                                for (i in 0 until 4) {
                                    val a = i * (PI.toFloat() * 0.5f)
                                    val p0 = Offset(c.x + cos(a) * (r - 6.dp.toPx()), c.y + sin(a) * (r - 6.dp.toPx()))
                                    val p1 = Offset(c.x + cos(a) * (r + 5.dp.toPx()), c.y + sin(a) * (r + 5.dp.toPx()))
                                    drawLine(EmberGold.copy(alpha = 0.85f), p0, p1, strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
                                }
                            }
                            Text(
                                text = stringResource(R.string.btn_fire),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.0.sp,
                                    fontSize = 10.5.sp
                                ),
                                color = EmberGold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EngravedActionButton(
    label: String,
    glyph: EngravedGlyph,
    charge: Float,
    accent: Color,
    readyTint: Color,
    tag: String,
    cd: String,
    pips: Int = -1,
    maxPips: Int = 2,
    btnW: androidx.compose.ui.unit.Dp = 78.dp,
    btnH: androidx.compose.ui.unit.Dp = 50.dp,
    onClick: () -> Unit
) {
    val clamped = charge.coerceIn(0f, 1f)
    val ready = clamped >= 0.99f
    val shape = remember { chamferShape(12f) }
    val interaction = remember { MutableInteractionSource() }
    val borderColor = if (ready) accent.copy(alpha = 0.92f) else HudIronBorder
    val iconCol = if (ready) accent else BoneText.copy(alpha = 0.42f)

    Box(
        modifier = Modifier
            .size(width = btnW, height = btnH)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    if (ready) {
                        listOf(readyTint.copy(alpha = 0.22f), HudObsidianDark, Color(0xF2080507))
                    } else {
                        listOf(HudObsidianMid, HudObsidianDark)
                    }
                )
            )
            .border(1.4.dp, borderColor, shape)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = accent.copy(alpha = 0.45f)),
                onClick = onClick
            )
            .testTag(tag)
            .semantics { contentDescription = cd }
    ) {
        // Inner carved double-border & corner rivets
        Canvas(modifier = Modifier.fillMaxSize()) {
            val ins = 3.dp.toPx()
            drawRect(
                color = if (ready) HudBrassHighlight.copy(alpha = 0.42f) else Color.Black.copy(alpha = 0.5f),
                topLeft = Offset(ins, ins),
                size = Size(size.width - ins * 2f, size.height - ins * 2f),
                style = Stroke(width = 0.8.dp.toPx())
            )
            // Corner brass rivets
            val rr = 1.3.dp.toPx()
            val rivCol = if (ready) EmberGold else HudIronBorder
            drawCircle(rivCol, radius = rr, center = Offset(6.dp.toPx(), 6.dp.toPx()))
            drawCircle(rivCol, radius = rr, center = Offset(size.width - 6.dp.toPx(), 6.dp.toPx()))
        }

        // Bottom engraved charge bar
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(3.dp)
                .background(Color.Black.copy(alpha = 0.72f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(clamped)
                    .background(
                        Brush.horizontalGradient(listOf(accent.copy(alpha = 0.7f), accent))
                    )
            )
        }

        // Rich engraved vector glyph + crisp high-contrast label
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Canvas(modifier = Modifier.size(18.dp)) {
                    drawEngravedGlyph(glyph, iconCol, ready)
                }
                if (pips >= 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (i in (maxPips - 1) downTo 0) {
                            val lit = pips > i
                            Box(
                                modifier = Modifier
                                    .size(if (maxPips > 2) 4.dp else 5.dp)
                                    .background(
                                        if (lit) EmberGold else Color.White.copy(alpha = 0.14f),
                                        CircleShape
                                    )
                            )
                        }
                    }
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 9.sp,
                    letterSpacing = 0.8.sp,
                    fontWeight = if (ready) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (ready) BoneText else BoneText.copy(alpha = 0.56f),
                maxLines = 1
            )
        }
    }
}

private fun DrawScope.drawEngravedGlyph(glyph: EngravedGlyph, color: Color, ready: Boolean) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

    when (glyph) {
        EngravedGlyph.ALT_FIRE -> {
            // Arcane tri-sigil burst for Alt-Fire
            val diamond = Path().apply {
                moveTo(cx, h * 0.10f)
                lineTo(w * 0.86f, cy)
                lineTo(cx, h * 0.90f)
                lineTo(w * 0.14f, cy)
                close()
            }
            if (ready) drawPath(diamond, color.copy(alpha = 0.24f))
            drawPath(diamond, color, style = stroke)
            drawCircle(color, radius = 2.4.dp.toPx(), center = Offset(cx, cy))
        }

        EngravedGlyph.BELL -> {
            val bell = Path().apply {
                moveTo(cx, h * 0.14f)
                quadraticTo(w * 0.22f, h * 0.18f, w * 0.24f, h * 0.58f)
                lineTo(w * 0.14f, h * 0.78f)
                lineTo(w * 0.86f, h * 0.78f)
                lineTo(w * 0.76f, h * 0.58f)
                quadraticTo(w * 0.78f, h * 0.18f, cx, h * 0.14f)
                close()
            }
            if (ready) drawPath(bell, color.copy(alpha = 0.24f))
            drawPath(bell, color, style = stroke)
            drawCircle(color, radius = 1.7.dp.toPx(), center = Offset(cx, h * 0.86f))
        }

        EngravedGlyph.ECLIPSE_ULT -> {
            val r = w * 0.34f
            if (ready) drawCircle(Color.Black, radius = r, center = Offset(cx, cy))
            drawCircle(color, radius = r, center = Offset(cx, cy), style = stroke)
            // Vertical eclipse slit + 4 cardinal crown rays
            drawLine(color, Offset(cx, h * 0.26f), Offset(cx, h * 0.74f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
            drawLine(color, Offset(cx, 0f), Offset(cx, h * 0.14f), strokeWidth = 1.3.dp.toPx(), cap = StrokeCap.Round)
            drawLine(color, Offset(cx, h * 0.86f), Offset(cx, h), strokeWidth = 1.3.dp.toPx(), cap = StrokeCap.Round)
            drawLine(color, Offset(0f, cy), Offset(w * 0.14f, cy), strokeWidth = 1.3.dp.toPx(), cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.86f, cy), Offset(w, cy), strokeWidth = 1.3.dp.toPx(), cap = StrokeCap.Round)
        }

        EngravedGlyph.DOUBLE_JUMP -> {
            val c1 = Path().apply {
                moveTo(w * 0.20f, h * 0.52f)
                lineTo(cx, h * 0.22f)
                lineTo(w * 0.80f, h * 0.52f)
            }
            val c2 = Path().apply {
                moveTo(w * 0.20f, h * 0.82f)
                lineTo(cx, h * 0.52f)
                lineTo(w * 0.80f, h * 0.82f)
            }
            drawPath(c1, color, style = stroke)
            drawPath(c2, color.copy(alpha = if (ready) 0.9f else 0.45f), style = stroke)
        }

        EngravedGlyph.DASH_WING -> {
            val wing = Path().apply {
                moveTo(w * 0.14f, h * 0.52f)
                lineTo(w * 0.56f, h * 0.18f)
                lineTo(w * 0.46f, h * 0.48f)
                lineTo(w * 0.86f, h * 0.48f)
                lineTo(w * 0.44f, h * 0.84f)
                lineTo(w * 0.54f, h * 0.54f)
                close()
            }
            if (ready) drawPath(wing, color.copy(alpha = 0.28f))
            drawPath(wing, color, style = stroke)
        }
    }
}

private fun DrawScope.drawThreatSigil(
    cx: Float,
    cy: Float,
    isBoss: Boolean,
    isMiniBoss: Boolean,
    affixOrdinal: Int,
    color: Color,
    pulse: Float,
    px: Float
) {
    val glowR = (if (isBoss) 14f else if (isMiniBoss) 11f else 8.5f) * px * pulse
    drawCircle(
        brush = Brush.radialGradient(
            listOf(color.copy(alpha = 0.42f), Color.Transparent),
            center = Offset(cx, cy),
            radius = glowR
        ),
        radius = glowR,
        center = Offset(cx, cy)
    )
    val strokeW = (if (isBoss) 1.6f else 1.25f) * px
    when {
        isBoss -> {
            // Archon Solar Crown: wide radiant 3-pointed crown with solar core pip
            val crown = Path().apply {
                moveTo(cx - 10f * px, cy + 4.5f * px)
                lineTo(cx - 11.5f * px, cy - 3.5f * px)
                lineTo(cx - 5f * px, cy + 0.5f * px)
                lineTo(cx, cy - 8f * px)
                lineTo(cx + 5f * px, cy + 0.5f * px)
                lineTo(cx + 11.5f * px, cy - 3.5f * px)
                lineTo(cx + 10f * px, cy + 4.5f * px)
                close()
            }
            drawPath(crown, Color.Black.copy(alpha = 0.7f))
            drawPath(crown, color.copy(alpha = 0.35f))
            drawPath(crown, color, style = Stroke(width = strokeW, join = StrokeJoin.Round))
            drawCircle(BoneText, radius = 1.9f * px, center = Offset(cx, cy - 0.2f * px))
        }
        isMiniBoss -> {
            // Horned Ember Halo: flanking crescent horns + glowing diamond core
            val horns = Path().apply {
                moveTo(cx - 8.5f * px, cy - 5.5f * px)
                quadraticTo(cx - 5f * px, cy + 3.5f * px, cx, cy + 4.5f * px)
                quadraticTo(cx + 5f * px, cy + 3.5f * px, cx + 8.5f * px, cy - 5.5f * px)
            }
            drawPath(horns, Color.Black.copy(alpha = 0.7f), style = Stroke(width = strokeW + 2f, cap = StrokeCap.Round))
            drawPath(horns, color, style = Stroke(width = strokeW, cap = StrokeCap.Round))
            val d = Path().apply {
                moveTo(cx, cy - 6.5f * px)
                lineTo(cx + 4f * px, cy - 1f * px)
                lineTo(cx, cy + 4.2f * px)
                lineTo(cx - 4f * px, cy - 1f * px)
                close()
            }
            drawPath(d, color.copy(alpha = 0.45f))
            drawPath(d, BoneText.copy(alpha = 0.9f), style = Stroke(width = 1.1f * px))
        }
        affixOrdinal == 1 -> {
            // Elite Armored ("Pancerna"): Shield Crest pentagon
            val shield = Path().apply {
                moveTo(cx, cy - 6f * px)
                lineTo(cx + 5.5f * px, cy - 3.5f * px)
                lineTo(cx + 4.2f * px, cy + 2.5f * px)
                lineTo(cx, cy + 6f * px)
                lineTo(cx - 4.2f * px, cy + 2.5f * px)
                lineTo(cx - 5.5f * px, cy - 3.5f * px)
                close()
            }
            drawPath(shield, Color.Black.copy(alpha = 0.7f))
            drawPath(shield, color.copy(alpha = 0.34f))
            drawPath(shield, color, style = Stroke(width = strokeW, join = StrokeJoin.Round))
            drawCircle(BoneText.copy(alpha = 0.85f), radius = 1.4f * px, center = Offset(cx, cy))
        }
        affixOrdinal == 2 -> {
            // Elite Frenzied ("Szalona"): Twin Fangs V-blades
            val f1 = Path().apply {
                moveTo(cx - 6f * px, cy - 5f * px)
                lineTo(cx, cy + 5f * px)
                lineTo(cx + 6f * px, cy - 5f * px)
            }
            val f2 = Path().apply {
                moveTo(cx - 3.5f * px, cy - 5.5f * px)
                lineTo(cx, cy + 0.5f * px)
                lineTo(cx + 3.5f * px, cy - 5.5f * px)
            }
            drawPath(f1, Color.Black.copy(alpha = 0.75f), style = Stroke(width = strokeW + 2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(f1, color, style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(f2, EmberGold, style = Stroke(width = 1.1f * px, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        else -> {
            // Elite Blood ("Krwawa"): Crimson Drop / Chalice sigil
            val drop = Path().apply {
                moveTo(cx, cy - 6.5f * px)
                quadraticTo(cx + 5.8f * px, cy + 0.5f * px, cx, cy + 5.5f * px)
                quadraticTo(cx - 5.8f * px, cy + 0.5f * px, cx, cy - 6.5f * px)
                close()
            }
            drawPath(drop, Color.Black.copy(alpha = 0.72f))
            drawPath(drop, color.copy(alpha = 0.55f))
            drawPath(drop, color, style = Stroke(width = strokeW, join = StrokeJoin.Round))
            drawCircle(BoneText.copy(alpha = 0.9f), radius = 1.3f * px, center = Offset(cx, cy + 0.8f * px))
        }
    }
}

fun formatRunTime(sec: Float): String {
    val totalTenths = (sec.coerceAtLeast(0f) * 10f).toInt()
    val tenths = totalTenths % 10
    val totalSec = totalTenths / 10
    val mins = totalSec / 60
    val secs = totalSec % 60
    return if (mins > 0) {
        String.format(java.util.Locale.US, "%d:%02d.%d", mins, secs, tenths)
    } else {
        String.format(java.util.Locale.US, "%02d.%d s", secs, tenths)
    }
}

@Composable
private fun TacticalMinimap(
    snap: HudSnapshot,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(HudObsidianDark.copy(alpha = 0.82f))
            .border(1.2.dp, HudBrassHighlight.copy(alpha = 0.65f), CircleShape)
            .testTag("tactical_minimap")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val mapR = min(w, h) * 0.46f
            val scale = mapR / ArenaLayout.ARENA_RADIUS

            // Outer arena boundary ring
            drawCircle(
                color = BoneText.copy(alpha = 0.14f),
                radius = mapR,
                center = Offset(cx, cy),
                style = Stroke(width = 0.8.dp.toPx())
            )
            // Raised central dais ring
            drawCircle(
                color = EmberGold.copy(alpha = 0.22f),
                radius = ArenaLayout.DAIS_RADIUS * scale,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = EmberGold.copy(alpha = 0.45f),
                radius = ArenaLayout.DAIS_RADIUS * scale,
                center = Offset(cx, cy),
                style = Stroke(width = 0.9.dp.toPx())
            )

            // Solid cover walls, pillars & monoliths
            for (ob in ArenaLayout.obstacles) {
                val ox = cx + ob.x * scale
                val oz = cy + ob.z * scale
                val fillCol = when (ob.kind) {
                    ObstacleKind.PILLAR -> Color(0xFF7D746A)
                    ObstacleKind.SARCOPHAGUS -> Color(0xFF8C7A68)
                    ObstacleKind.IRON_BARRIER -> Color(0xFF6B4D3E)
                    ObstacleKind.MONOLITH -> Color(0xFF8F3438)
                }.copy(alpha = 0.82f)
                if (ob.isCircle) {
                    drawCircle(
                        color = fillCol,
                        radius = (ob.radius * scale).coerceAtLeast(1.8.dp.toPx()),
                        center = Offset(ox, oz)
                    )
                } else {
                    val hw = (ob.halfW * scale).coerceAtLeast(1.6.dp.toPx())
                    val hd = (ob.halfD * scale).coerceAtLeast(1.6.dp.toPx())
                    drawRect(
                        color = fillCol,
                        topLeft = Offset(ox - hw, oz - hd),
                        size = Size(hw * 2f, hd * 2f)
                    )
                }
            }

            // Enemies, totems and shrine projected in world coordinates
            for (blip in snap.radarBlips) {
                val bx = cx + blip.worldX * scale
                val bz = cy + blip.worldZ * scale
                when (blip.kindCode) {
                    2 -> {
                        val s = 3.2.dp.toPx()
                        val d = Path().apply {
                            moveTo(bx, bz - s)
                            lineTo(bx + s, bz)
                            lineTo(bx, bz + s)
                            lineTo(bx - s, bz)
                            close()
                        }
                        drawPath(d, Color(0xFFFF6D3A))
                    }
                    3 -> {
                        drawCircle(ShieldCyan, radius = 2.6.dp.toPx(), center = Offset(bx, bz))
                    }
                    1 -> {
                        drawCircle(ThreatCrimson, radius = 2.8.dp.toPx(), center = Offset(bx, bz))
                    }
                    else -> {
                        drawCircle(EmberGold.copy(alpha = 0.85f), radius = 1.9.dp.toPx(), center = Offset(bx, bz))
                    }
                }
            }

            // Player marker + forward heading cone
            val px = cx + snap.playerWorldX * scale
            val pz = cy + snap.playerWorldZ * scale
            val fwdX = -sin(snap.playerYawRad)
            val fwdZ = -cos(snap.playerYawRad)
            val rightX = cos(snap.playerYawRad)
            val rightZ = -sin(snap.playerYawRad)
            val tipLen = 6.5.dp.toPx()
            val sideW = 2.8.dp.toPx()
            val arrow = Path().apply {
                moveTo(px + fwdX * tipLen, pz + fwdZ * tipLen)
                lineTo(px - fwdX * 2.5.dp.toPx() + rightX * sideW, pz - fwdZ * 2.5.dp.toPx() + rightZ * sideW)
                lineTo(px - fwdX * 2.5.dp.toPx() - rightX * sideW, pz - fwdZ * 2.5.dp.toPx() - rightZ * sideW)
                close()
            }
            drawPath(arrow, Color(0xFFF5F2EC))
        }
    }
}

@Composable
fun StageClearOverlay(
    snap: HudSnapshot,
    onNextStage: () -> Unit,
    onReplay: () -> Unit,
    onMenu: () -> Unit
) {
    val stars = snap.stageStarsEarned.coerceIn(1, 3)
    val hasNextStage = snap.stageId < com.example.ember.model.CampaignStage.entries.lastIndex
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD608070B))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        GothicPanel(
            topAccent = EmberGold,
            bottomAccent = ThreatCrimson,
            contentPadding = 18.dp,
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = snap.stageActLabel.uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.6.sp),
                    color = EmberCopper
                )
                Text(
                    text = "POZIOM UKOŃCZONY",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.0.sp
                    ),
                    color = EmberGold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = snap.stageTitle.uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = BoneText
                )
                Text(
                    text = "★".repeat(stars) + "☆".repeat((3 - stars).coerceAtLeast(0)),
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp, letterSpacing = 6.sp),
                    color = EmberGold
                )
                Surface(
                    color = HudObsidianDark,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, EmberGold.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = "+${snap.stageRewardShards} ODŁAMKÓW POPIOŁU  ·  ${formatRunTime(snap.timeSec)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = EmberGold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
                if (hasNextStage) {
                    GothicRitualButton(
                        text = "NASTĘPNY POZIOM",
                        tag = "stage_next_button",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        onClick = onNextStage
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GothicSecondaryButton(
                        text = "POWTÓRZ",
                        accent = ShieldCyan,
                        tag = "stage_replay_button",
                        modifier = Modifier.weight(1f),
                        onClick = onReplay
                    )
                    GothicSecondaryButton(
                        text = "MENU",
                        accent = EmberCopper,
                        tag = "stage_menu_button",
                        modifier = Modifier.weight(1f),
                        onClick = onMenu
                    )
                }
            }
        }
    }
}

