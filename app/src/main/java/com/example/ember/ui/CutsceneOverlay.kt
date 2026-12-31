package com.example.ember.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ember.model.BossCrestStyle
import com.example.ember.model.HudSnapshot
import com.example.ember.model.PlayerClass
import com.example.ember.model.bossIntroSpec
import com.example.ui.theme.AbyssVoid
import com.example.ui.theme.BellAmethystBright
import com.example.ui.theme.BoneText
import com.example.ui.theme.EmberGold
import com.example.ui.theme.ObsidianGlass
import kotlin.math.sin

object EmberArt {
    val introEclipse: Int = R.drawable.img_intro_eclipse_1798644534917
    val arenaCathedral: Int = R.drawable.img_arena_cathedral_1798644535282
    val bossLeviathan: Int = R.drawable.img_boss_leviathan_1798644536231
    val menuAltar: Int = R.drawable.img_menu_altar_1798644534977

    val classWanderer: Int = R.drawable.img_class_wanderer_1798660729275
    val classLancer: Int = R.drawable.img_class_lancer_1798660729352
    val classReaper: Int = R.drawable.img_class_reaper_1798660729667
    val classCantor: Int = R.drawable.img_class_cantor_1798660729629
    val classPenitent: Int = R.drawable.img_class_penitent_1798660729723

    fun classPortrait(pc: PlayerClass): Int = when (pc) {
        PlayerClass.WANDERER -> classWanderer
        PlayerClass.LANCER -> classLancer
        PlayerClass.REAPER -> classReaper
        PlayerClass.CANTOR -> classCantor
        PlayerClass.ORACLE_HUNTER -> introEclipse
        PlayerClass.PENITENT -> classPenitent
        PlayerClass.WARDEN -> arenaCathedral
    }
}

@Composable
fun EmberArtImage(
    resId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    alpha: Float = 1f,
    scale: Float = 1f
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
    AsyncImage(
        model = resId,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Crop,
        alpha = alpha,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    )
}

@Composable
fun IntroCutsceneOverlay(
    snap: HudSnapshot,
    onSkip: () -> Unit
) {
    val inf = rememberInfiniteTransition(label = "introEmbers")
    val drift by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing)),
        label = "drift"
    )
    val zoom = 1.04f + (snap.cutsceneProgress * 0.14f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onSkip)
    ) {
        // Crossfaded cinematic art acts — Act 2 dissolves into the live 3D arena!
        Crossfade(targetState = snap.cutsceneAct, animationSpec = tween(700), label = "introAct") { act ->
            when (act) {
                0 -> EmberArtImage(
                    resId = EmberArt.introEclipse,
                    contentDescription = "Zaćmienie nad Katedrą",
                    modifier = Modifier.fillMaxSize(),
                    alpha = 0.94f,
                    scale = zoom
                )
                1 -> EmberArtImage(
                    resId = EmberArt.arenaCathedral,
                    contentDescription = "Zatopiona Katedra Dzwonu",
                    modifier = Modifier.fillMaxSize(),
                    alpha = 0.92f,
                    scale = zoom + 0.03f
                )
                else -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(Color.Transparent, AbyssVoid.copy(alpha = 0.72f))
                            )
                        )
                )
            }
        }

        // Floating golden/amethyst ash embers overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            for (i in 0 until 26) {
                val seed = i * 37.3f
                val px = ((seed * 19.7f + drift * 90f) % size.width)
                val py = size.height - ((seed * 29.1f + drift * size.height * 1.15f) % size.height)
                val r = (1.5f + (i % 3) * 1.1f).dp.toPx()
                val twinkle = 0.35f + 0.45f * sin(drift * 12f + i).toFloat().coerceAtLeast(0f)
                val col = if (i % 3 == 0) BellAmethystBright else EmberGold
                drawCircle(col.copy(alpha = twinkle), radius = r, center = Offset(px, py))
            }
        }

        // Widescreen 2.39:1 cinematic letterbox bars
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.14f)
                .align(Alignment.TopCenter)
                .background(Color.Black)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.18f)
                .align(Alignment.BottomCenter)
                .background(Color.Black)
        )

        // Subtle vignette for razor-sharp subtitle legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.35f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.52f)
                        )
                    )
                )
        )

        // Dramatic skip control
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BadgeChip("AKT ${snap.cutsceneAct + 1} / 3", BellAmethystBright)
            Surface(
                onClick = onSkip,
                color = ObsidianGlass,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, EmberGold.copy(alpha = 0.7f)),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("skip_cutscene_button")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = "POMIŃ ▶",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmberGold
                    )
                }
            }
        }

        // Dramatic cinematic title + Polish subtitle inside bottom bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = snap.cutsceneTitle,
                style = MaterialTheme.typography.displayMedium.copy(
                    letterSpacing = 4.sp,
                    fontSize = 24.sp
                ),
                color = EmberGold,
                textAlign = TextAlign.Center
            )
            GothicDivider(color = BellAmethystBright)
            Text(
                text = snap.cutsceneSubtitle,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.sp),
                color = BoneText.copy(alpha = 0.92f),
                textAlign = TextAlign.Center
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .height(3.dp)
                    .background(Color.White.copy(alpha = 0.16f), RoundedCornerShape(2.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(snap.cutsceneProgress.coerceIn(0f, 1f))
                        .background(
                            Brush.horizontalGradient(listOf(BellAmethystBright, EmberGold)),
                            RoundedCornerShape(2.dp)
                        )
                )
            }
        }
    }
}

@Composable
fun BossCutsceneOverlay(
    snap: HudSnapshot,
    onSkip: () -> Unit
) {
    val u = snap.cutsceneProgress.coerceIn(0f, 1f)
    val primary = Color(snap.cutscenePrimaryHex)
    val secondary = Color(snap.cutsceneSecondaryHex)
    val spec = snap.cutsceneBossKind?.bossIntroSpec()
    val crestStyle = spec?.crestStyle ?: BossCrestStyle.ECLIPSE_EYE
    val badgeText = snap.cutsceneClassification.ifBlank {
        if (snap.cutsceneIsMiniBoss) "MINI-BOSS  ·  FALA ${snap.wave}" else "BOSS GŁÓWNY  ·  FALA ${snap.wave}"
    }

    // Smooth enter (0 -> 0.14) and exit (0.88 -> 1.0) envelope for letterbox bars & HUD chrome
    val barIn = (u / 0.14f).coerceIn(0f, 1f)
    val barOut = ((1f - u) / 0.12f).coerceIn(0f, 1f)
    val barEase = (minOf(barIn, barOut)).let { t -> t * t * (3f - 2f * t) }

    // Staggered kinetic reveals: crest -> title -> divider -> subtitle
    val crestReveal = ((u - 0.06f) / 0.24f).coerceIn(0f, 1f).let { t -> 1f - (1f - t) * (1f - t) * (1f - t) }
    val titleReveal = ((u - 0.15f) / 0.20f).coerceIn(0f, 1f).let { t -> 1f - (1f - t) * (1f - t) * (1f - t) }
    val subReveal = ((u - 0.27f) / 0.18f).coerceIn(0f, 1f).let { t -> t * t * (3f - 2f * t) }
    val contentFade = (minOf(1f, ((1f - u) / 0.13f).coerceIn(0f, 1f)))

    // Brief flare pulse right as title slams in (u ~ 0.18..0.38)
    val slamFlash = if (u in 0.15f..0.40f) {
        val f = 1f - ((u - 0.15f) / 0.25f)
        (f * f).coerceIn(0f, 1f)
    } else 0f

    val inf = rememberInfiniteTransition(label = "bossIntroEmbers")
    val drift by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing)),
        label = "bossDrift"
    )

    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onSkip)
            .testTag("boss_cutscene_overlay")
    ) {
        val isLandscape = maxWidth > maxHeight
        val topBarFrac = if (isLandscape) 0.13f else 0.11f
        val bottomBarFrac = if (isLandscape) 0.21f else 0.19f
        val titleSize = if (isLandscape) {
            if (snap.cutsceneTitle.length >= 15) 26.sp else 32.sp
        } else {
            if (snap.cutsceneTitle.length >= 15) 22.sp else 28.sp
        }
        val crestSize = if (isLandscape) 66.dp else 88.dp
        val letterSpacingSp = (2.4f + (1f - titleReveal) * 4.8f + u * 0.6f).sp

        // Edge-only radial vignette — center corridor remains crystal-clear for the live 3D boss!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.0f to Color.Transparent,
                        0.48f to Color.Transparent,
                        0.82f to AbyssVoid.copy(alpha = 0.34f * barEase),
                        1.0f to secondary.copy(alpha = (0.28f + 0.24f * slamFlash) * barEase)
                    )
                )
        )

        // Subtle drifting ember motes restricted near left/right outer thirds so boss stays unobstructed
        Canvas(modifier = Modifier.fillMaxSize()) {
            for (i in 0 until 20) {
                val seed = i * 43.7f
                val onLeft = i % 2 == 0
                val lane = ((seed * 13.1f + drift * 22f) % (size.width * 0.24f))
                val px = if (onLeft) lane else size.width - lane
                val py = size.height - ((seed * 31.3f + drift * size.height * 1.1f) % size.height)
                val rad = (1.2f + (i % 3) * 0.9f).dp.toPx()
                val twinkle = (0.28f + 0.45f * sin(drift * 10f + i).toFloat().coerceAtLeast(0f)) * barEase
                val col = if (i % 3 == 0) primary else secondary
                drawCircle(col.copy(alpha = twinkle), radius = rad, center = Offset(px, py))
            }
        }

        // Animated top & bottom obsidian widescreen bars with crisp accent hairline edges
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(topBarFrac * barEase)
                .align(Alignment.TopCenter)
                .background(AbyssVoid.copy(alpha = 0.94f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, secondary.copy(alpha = 0.65f), primary.copy(alpha = 0.85f), secondary.copy(alpha = 0.65f), Color.Transparent)
                        )
                    )
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(bottomBarFrac * barEase)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            AbyssVoid.copy(alpha = 0.88f),
                            AbyssVoid.copy(alpha = 0.98f)
                        )
                    )
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, secondary.copy(alpha = 0.7f), primary.copy(alpha = 0.9f), secondary.copy(alpha = 0.7f), Color.Transparent)
                        )
                    )
            )
        }

        // Top bar chrome: Classification badge + 48dp chamfered skip chip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 18.dp, vertical = 8.dp)
                .graphicsLayer { alpha = barEase },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BadgeChip(
                text = badgeText,
                accent = if (snap.cutsceneIsMiniBoss) primary else secondary
            )
            Surface(
                onClick = onSkip,
                color = ObsidianGlass,
                shape = chamferShape(14f),
                border = BorderStroke(1.dp, primary.copy(alpha = 0.78f)),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("skip_boss_cutscene_button")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = "POMIŃ ▶",
                        style = MaterialTheme.typography.labelLarge,
                        color = primary
                    )
                }
            }
        }

        // Lower-third monumental crest + title card (keeps central 3D boss spotlight unobstructed!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = if (isLandscape) 8.dp else 14.dp)
                .graphicsLayer { alpha = contentFade },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 3.dp else 6.dp)
        ) {
            // Crest hovers gracefully straddling the top edge of the lower widescreen bar
            BossGothicCrest(
                style = crestStyle,
                primary = primary,
                secondary = secondary,
                reveal = crestReveal,
                contentDesc = "Herb: ${snap.cutsceneTitle}",
                modifier = Modifier
                    .size(crestSize)
                    .graphicsLayer {
                        val s = 0.80f + 0.20f * crestReveal + 0.06f * slamFlash
                        scaleX = s
                        scaleY = s
                        alpha = crestReveal
                        translationY = (1f - crestReveal) * 18f
                    }
            )

            Text(
                text = snap.cutsceneTitle,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = titleSize,
                    lineHeight = titleSize * 1.12f,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = letterSpacingSp
                ),
                color = primary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.graphicsLayer {
                    alpha = titleReveal
                    translationY = (1f - titleReveal) * 14f
                    val s = 1.0f + 0.05f * slamFlash
                    scaleX = s
                    scaleY = s
                }
            )

            GothicDivider(
                color = primary,
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.46f else 0.72f)
                    .graphicsLayer {
                        scaleX = subReveal
                        alpha = subReveal
                    }
            )

            Text(
                text = snap.cutsceneSubtitle,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = if (isLandscape) 12.5.sp else 13.5.sp
                ),
                color = BoneText.copy(alpha = 0.92f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                modifier = Modifier.graphicsLayer {
                    alpha = subReveal
                    translationY = (1f - subReveal) * 8f
                }
            )

            // Crisp hairline progress bar matching the boss's accent pair
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .fillMaxWidth(if (isLandscape) 0.36f else 0.58f)
                    .height(2.5.dp)
                    .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(2.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(u)
                        .background(
                            Brush.horizontalGradient(listOf(secondary, primary)),
                            RoundedCornerShape(2.dp)
                        )
                )
            }
        }
    }
}

