package com.example.ember.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ember.game.GameInput
import com.example.ember.model.Artifact
import com.example.ember.model.CampaignStage
import com.example.ember.model.ChoiceKind
import com.example.ember.model.DifficultyTier
import com.example.ember.model.GameModeType
import com.example.ember.model.HudSnapshot
import com.example.ember.model.PlayerClass
import com.example.ember.model.RunModifier
import com.example.ember.model.RunResult
import com.example.ember.model.SynergyDef
import com.example.ember.model.UpgradeOption
import com.example.ember.model.UserProfile
import com.example.ember.model.WeaponDef
import com.example.ember.model.critRating
import com.example.ember.model.rangeRating
import com.example.ember.model.roleTag
import com.example.ui.theme.AbyssVoid
import com.example.ui.theme.AshBorder
import com.example.ui.theme.AshText
import com.example.ui.theme.BellAmethyst
import com.example.ui.theme.BellAmethystBright
import com.example.ui.theme.BoneText
import com.example.ui.theme.EmberCopper
import com.example.ui.theme.EmberGold
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.ShieldCyan
import com.example.ui.theme.ThreatCrimson

private fun masteryRoman(level: Int): String = when (level) {
    1 -> "I"
    2 -> "II"
    3 -> "III"
    4 -> "IV"
    else -> "V"
}

private enum class ArmoryTab { NONE, CLASSES, WEAPONS }

@Composable
fun MainMenuOverlay(
    profile: UserProfile,
    input: GameInput,
    onSelectClass: (PlayerClass) -> Unit,
    onSelectWeapon: (Int) -> Unit,
    onSelectDifficulty: (DifficultyTier) -> Unit = {},
    onSelectStage: (CampaignStage) -> Unit = {},
    onToggleEndless: (Boolean) -> Unit = {},
    onSelectModeType: (GameModeType) -> Unit = { mode ->
        onToggleEndless(mode == GameModeType.ENDLESS)
    },
    onToggleRunModifier: (RunModifier) -> Unit = {},
    onPlay: () -> Unit,
    onPlayIntro: () -> Unit,
    onOpenCodex: () -> Unit,
    onOpenOptions: () -> Unit
) {
    val settings = profile.settings
    val pc = settings.selectedClass
    val activeWep = settings.effectiveWeapon()
    val activeStage = settings.effectiveStage()
    val classBest = profile.bestPerClass[pc.name] ?: 0f
    val masteryLv = profile.masteryLevel(pc)
    var showGuide by remember { mutableStateOf(false) }
    var showStagePicker by remember { mutableStateOf(false) }
    var armoryTab by remember { mutableStateOf(ArmoryTab.NONE) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        AbyssVoid.copy(alpha = 0.52f),
                        Color.Transparent,
                        AbyssVoid.copy(alpha = 0.34f),
                        AbyssVoid.copy(alpha = 0.92f)
                    )
                )
            )
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        input.menuParallaxX = 0f
                        input.menuParallaxY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        input.menuParallaxX = (input.menuParallaxX + dragAmount.x * 0.004f).coerceIn(-1f, 1f)
                        input.menuParallaxY = (input.menuParallaxY + dragAmount.y * 0.004f).coerceIn(-1f, 1f)
                    }
                )
            }
    ) {
        val isWide = maxWidth > maxHeight && maxWidth >= 560.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: concise arena + shard telemetry on left, clear Guide & Intro triggers on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    BadgeChip(settings.arena.label.uppercase(), Color(settings.arena.accentHex))
                    BadgeChip("✦ ${profile.ashShards}", EmberGold)
                    if (isWide) {
                        BadgeChip(settings.quality.label.uppercase(), EmberCopper)
                    }
                    if (profile.bestTimeSec > 0f && isWide) {
                        BadgeChip("PB ${formatRunTime(profile.bestTimeSec)}", ShieldCyan)
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { showGuide = true },
                        color = ObsidianGlass,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, EmberGold.copy(alpha = 0.72f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("guide_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                                contentDescription = stringResource(R.string.menu_guide),
                                tint = EmberGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.menu_guide),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = EmberGold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Surface(
                        onClick = onPlayIntro,
                        color = ObsidianGlass,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, BellAmethystBright.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("replay_intro_button")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Text(
                                text = "INTRO ▶",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = BellAmethystBright,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // Left panel: Title, Difficulty selection, Primary PLAY button, Codex & Options
            val titleAndActions: @Composable (Modifier) -> Unit = { mod ->
                Column(
                    modifier = mod,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GothicCrest(modifier = Modifier.size(if (isWide) 36.dp else 44.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = if (isWide) 20.sp else 26.sp,
                                    letterSpacing = if (isWide) 2.2.sp else 3.2.sp
                                ),
                                color = EmberGold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.subtitle_tagline).uppercase(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 9.sp,
                                    letterSpacing = 1.4.sp
                                ),
                                color = BellAmethystBright.copy(alpha = 0.88f),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    GothicDivider(color = EmberGold)

                    // Compact Game Mode / Stage / Mutator Selector Card
                    val activeMode = settings.effectiveModeType()
                    val earnedStars = profile.starsForStage(activeStage)
                    val mutatorBonusPct = if (activeMode == GameModeType.DAILY_GAUNTLET) 40
                    else RunModifier.totalShardBonusPct(settings.activeRunModifiers)
                    val modeBorder = Color(activeMode.accentHex)
                    val modeHeading = when (activeMode) {
                        GameModeType.CAMPAIGN -> "AKT ${activeStage.actNumber} · ${activeStage.codeLabel} ${activeStage.title.uppercase()}"
                        GameModeType.ENDLESS -> "TRYB NIESKOŃCZONY · OTCHŁAŃ"
                        GameModeType.DAILY_GAUNTLET -> "PRÓBA DNIA · WYZWANIE"
                        GameModeType.BOSS_RUSH -> "SĄD BOSSÓW · 6 ARCYWROGÓW"
                        GameModeType.TRAINING_FORGE -> "KUŹNIA PRÓB · POLIGON"
                    }
                    val modeSubline = when (activeMode) {
                        GameModeType.CAMPAIGN -> activeStage.objectiveLabel
                        GameModeType.ENDLESS -> "Fale bez końca · bossowie i rekord PB"
                        GameModeType.DAILY_GAUNTLET -> "Dzisiejszy seed i mutatory · +40% ✦"
                        GameModeType.BOSS_RUSH -> if (profile.bossRushBestSec > 0f) "Rekord: ${formatRunTime(profile.bossRushBestSec)}" else "6 bossów pod rząd bez litości"
                        GameModeType.TRAINING_FORGE -> "Nieśmiertelność · test broni i talentów"
                    }
                    Surface(
                        onClick = { showStagePicker = true },
                        color = ObsidianGlass.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(5.dp),
                        border = BorderStroke(1.2.dp, modeBorder.copy(alpha = 0.80f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("stage_selector_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = modeHeading,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = modeBorder,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = modeSubline,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 9.sp),
                                    color = BoneText.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                if (mutatorBonusPct > 0) {
                                    Text(
                                        text = "+$mutatorBonusPct% ✦",
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                        color = EmberGold
                                    )
                                } else if (activeMode == GameModeType.CAMPAIGN && earnedStars > 0) {
                                    Text(
                                        text = "★".repeat(earnedStars) + "☆".repeat((3 - earnedStars).coerceAtLeast(0)),
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp),
                                        color = EmberGold
                                    )
                                }
                                Text(
                                    text = "TRYB / MUTATORY ▾",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 8.2.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = ShieldCyan
                                )
                            }
                        }
                    }

                    // Difficulty Selector Pills with clear 1-word label + accurate effect hint
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DifficultyTier.entries.forEach { diff ->
                            val sel = settings.difficulty == diff
                            val dCol = Color(diff.colorHex)
                            val subHint = when (diff) {
                                DifficultyTier.ACOLYTE -> "+2 Tarcze"
                                DifficultyTier.WANDERER -> "+1 Tarcza"
                                DifficultyTier.ABYSSAL -> "+35% Łup"
                            }
                            Surface(
                                onClick = { onSelectDifficulty(diff) },
                                color = if (sel) dCol.copy(alpha = 0.24f) else ObsidianGlass,
                                shape = RoundedCornerShape(5.dp),
                                border = BorderStroke(if (sel) 1.5.dp else 1.dp, if (sel) dCol else AshBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("menu_diff_${diff.name.lowercase()}")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                ) {
                                    Text(
                                        text = diff.title.uppercase(),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (sel) dCol else BoneText.copy(alpha = 0.84f)
                                    )
                                    Text(
                                        text = subHint,
                                        maxLines = 1,
                                        softWrap = false,
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 8.sp),
                                        color = if (sel) BoneText.copy(alpha = 0.90f) else AshText
                                    )
                                }
                            }
                        }
                    }

                    // Primary Start Button (always above fold!)
                    GothicRitualButton(
                        text = stringResource(R.string.menu_play),
                        tag = "play_button",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        onClick = onPlay
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GothicSecondaryButton(
                            text = stringResource(R.string.menu_codex),
                            accent = BellAmethystBright,
                            tag = "codex_button",
                            modifier = Modifier.weight(1.15f),
                            onClick = onOpenCodex
                        )
                        GothicSecondaryButton(
                            text = stringResource(R.string.menu_options),
                            accent = EmberCopper,
                            tag = "options_button",
                            modifier = Modifier.weight(0.85f),
                            onClick = onOpenOptions
                        )
                    }
                }
            }

            // Right panel: Spacious Selected Champion + Weapon & Alt-Fire Summary + Direct Armory Pickers
            val altarCard: @Composable (Modifier) -> Unit = { mod ->
                GothicPanel(
                    topAccent = Color(pc.colorHex),
                    bottomAccent = Color(activeWep.colorHex),
                    contentPadding = 0.dp,
                    modifier = mod
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        EmberArtImage(
                            resId = EmberArt.menuAltar,
                            contentDescription = "Relikwiarz Ołtarza",
                            alpha = 0.14f,
                            modifier = Modifier.matchParentSize()
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Champion Identity Row + Quick Prev/Next Steppers
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EmberArtImage(
                                    resId = EmberArt.classPortrait(pc),
                                    contentDescription = pc.displayName,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(1.5.dp, Color(pc.colorHex), RoundedCornerShape(6.dp))
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = pc.displayName.uppercase(),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = BoneText,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        BadgeChip("MISTRZ. ${masteryRoman(masteryLv)}", BellAmethystBright)
                                    }
                                    Text(
                                        text = "◆ ${pc.passiveTitle}: ${pc.passiveDesc}",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 10.sp,
                                            lineHeight = 12.5.sp
                                        ),
                                        color = BoneText.copy(alpha = 0.88f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "ULT: ${pc.ultName}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color(pc.colorHex),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "🛡 ${pc.maxShield.toInt()} · ⚡ ${"%.1f".format(pc.moveSpeed)}" +
                                            if (classBest > 0f) " · PB ${formatRunTime(classBest)}" else "",
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp),
                                        color = AshText,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                // Quick Prev/Next Champion cycling buttons (full 48.dp touch target)
                                IconButton(
                                    onClick = {
                                        val entries = PlayerClass.entries
                                        val idx = entries.indexOf(pc)
                                        onSelectClass(entries[(idx - 1 + entries.size) % entries.size])
                                    },
                                    modifier = Modifier.testTag("class_prev_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                                        contentDescription = "Poprzednia klasa",
                                        tint = EmberGold
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val entries = PlayerClass.entries
                                        val idx = entries.indexOf(pc)
                                        onSelectClass(entries[(idx + 1) % entries.size])
                                    },
                                    modifier = Modifier.testTag("class_next_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                        contentDescription = "Następna klasa",
                                        tint = EmberGold
                                    )
                                }
                            }

                            // Active Weapon & Alt-Fire card (weight prevents text squishing!)
                            Surface(
                                onClick = { armoryTab = ArmoryTab.WEAPONS },
                                color = ObsidianGlass.copy(alpha = 0.86f),
                                shape = RoundedCornerShape(5.dp),
                                border = BorderStroke(1.dp, Color(activeWep.colorHex).copy(alpha = 0.58f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("weapon_card_trigger")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "BROŃ: ${activeWep.title.uppercase()}",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Color(activeWep.colorHex),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "ALT: ${activeWep.altFireName}",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = EmberGold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Text(
                                        text = activeWep.altFireDesc,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 10.sp,
                                            lineHeight = 12.5.sp
                                        ),
                                        color = AshText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            val dmgFrac = ((activeWep.damage * activeWep.pelletCount) / 85f).coerceIn(0.2f, 1f)
                            val rofFrac = (1f - (activeWep.fireRate - 0.085f) / 0.36f).coerceIn(0.2f, 1f)
                            val rngFrac = activeWep.rangeRating.coerceIn(0.15f, 1f)
                            val crtFrac = activeWep.critRating.coerceIn(0.15f, 1f)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GothicStatBar("OBR", dmgFrac, ThreatCrimson, Modifier.weight(1f))
                                GothicStatBar("SZYB", rofFrac, EmberGold, Modifier.weight(1f))
                                GothicStatBar("ZASIĘG", rngFrac, ShieldCyan, Modifier.weight(1f))
                                GothicStatBar("KRYT", crtFrac, BellAmethystBright, Modifier.weight(1f))
                            }

                            // Intuitive 2-Button Armory Triggers
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    onClick = { armoryTab = ArmoryTab.CLASSES },
                                    color = Color(pc.colorHex).copy(alpha = 0.20f),
                                    shape = RoundedCornerShape(5.dp),
                                    border = BorderStroke(1.2.dp, Color(pc.colorHex).copy(alpha = 0.85f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("open_class_armory_button")
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    ) {
                                        Text(
                                            text = "ZMIEŃ KLASĘ ▾",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = BoneText,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            text = pc.roleTag,
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 8.sp),
                                            color = Color(pc.colorHex),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                val isDefaultWep = settings.selectedWeaponId !in 0 until WeaponDef.entries.size
                                Surface(
                                    onClick = { armoryTab = ArmoryTab.WEAPONS },
                                    color = Color(activeWep.colorHex).copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(5.dp),
                                    border = BorderStroke(1.2.dp, Color(activeWep.colorHex).copy(alpha = 0.85f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("open_weapon_armory_button")
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    ) {
                                        Text(
                                            text = "ARSENAŁ (${WeaponDef.entries.size} BRONI) ▾",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = BoneText,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            text = if (isDefaultWep) "Domyślna: ${activeWep.title}" else activeWep.title,
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 8.sp),
                                            color = Color(activeWep.colorHex),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    titleAndActions(
                        Modifier
                            .weight(0.44f)
                            .verticalScroll(rememberScrollState())
                    )
                    altarCard(
                        Modifier
                            .weight(0.56f)
                            .verticalScroll(rememberScrollState())
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    altarCard(Modifier.fillMaxWidth())
                    titleAndActions(Modifier.fillMaxWidth())
                }
            }
        }

        if (armoryTab != ArmoryTab.NONE) {
            ArmorySelectorOverlay(
                initialTab = armoryTab,
                profile = profile,
                onSelectClass = { onSelectClass(it) },
                onSelectWeapon = { onSelectWeapon(it) },
                onClose = { armoryTab = ArmoryTab.NONE }
            )
        }

        if (showStagePicker) {
            StageSelectorOverlay(
                profile = profile,
                onSelectStage = { stage ->
                    onSelectStage(stage)
                    showStagePicker = false
                },
                onSelectModeType = { mode ->
                    onSelectModeType(mode)
                    if (mode != GameModeType.CAMPAIGN) {
                        showStagePicker = false
                    }
                },
                onToggleRunModifier = onToggleRunModifier,
                onClose = { showStagePicker = false }
            )
        }

        if (showGuide) {
            InstructionsDialogOverlay(onClose = { showGuide = false })
        }
    }
}

@Composable
private fun StageSelectorOverlay(
    profile: UserProfile,
    onSelectStage: (CampaignStage) -> Unit,
    onSelectModeType: (GameModeType) -> Unit,
    onToggleRunModifier: (RunModifier) -> Unit,
    onClose: () -> Unit
) {
    val settings = profile.settings
    val acts = listOf(1, 2, 3)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssVoid.copy(alpha = 0.92f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        val isWide = maxWidth > maxHeight && maxWidth >= 560.dp
        GothicPanel(
            topAccent = EmberGold,
            bottomAccent = ThreatCrimson,
            contentPadding = 14.dp,
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .widthIn(max = if (isWide) 800.dp else 540.dp)
                .fillMaxWidth()
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "KAMPANIA · AKTY I POZIOMY",
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 18.sp, letterSpacing = 1.6.sp),
                            color = EmberGold
                        )
                        Text(
                            text = "Ukończ cele, by odblokować kolejne poziomy i zdobywać Odłamki Popiołu.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.sp),
                            color = AshText
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("stage_picker_close")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_back), tint = EmberGold)
                    }
                }

                GothicDivider(color = EmberGold)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModeAndMutatorSection(
                        profile = profile,
                        onSelectModeType = onSelectModeType,
                        onToggleRunModifier = onToggleRunModifier
                    )
                    GothicDivider(color = EmberCopper)
                    acts.forEach { actNum ->
                        val actStages = CampaignStage.entries.filter { it.actNumber == actNum }
                        val actTitle = actStages.firstOrNull()?.actTitle ?: "Akt $actNum"
                        Text(
                            text = actTitle.uppercase(),
                            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold),
                            color = EmberCopper
                        )
                        val rows = if (isWide) actStages.chunked(3) else actStages.chunked(1)
                        rows.forEach { group ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                group.forEach { st ->
                                    val unlocked = profile.isStageUnlocked(st)
                                    val selected = !settings.endlessMode && settings.selectedStageId == st.id
                                    val stars = profile.starsForStage(st)
                                    val accent = when {
                                        selected -> EmberGold
                                        !unlocked -> AshBorder
                                        st.bossKind != null -> ThreatCrimson
                                        else -> ShieldCyan
                                    }
                                    Surface(
                                        onClick = { if (unlocked) onSelectStage(st) },
                                        enabled = unlocked,
                                        color = when {
                                            selected -> EmberGold.copy(alpha = 0.20f)
                                            unlocked -> ObsidianGlass
                                            else -> AbyssVoid.copy(alpha = 0.55f)
                                        },
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(if (selected) 1.6.dp else 1.dp, accent),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("stage_card_${st.id}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${st.codeLabel} · ${st.title.uppercase()}",
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.sp
                                                    ),
                                                    color = if (unlocked) (if (selected) EmberGold else BoneText) else AshText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (!unlocked) {
                                                    BadgeChip("BLOK.", AshText)
                                                } else if (st.bossKind != null) {
                                                    BadgeChip("BOSS", ThreatCrimson)
                                                }
                                            }
                                            Text(
                                                text = st.objectiveLabel,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.sp, lineHeight = 13.sp),
                                                color = if (unlocked) AshText else AshText.copy(alpha = 0.55f),
                                                maxLines = 2
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "★".repeat(stars) + "☆".repeat((3 - stars).coerceAtLeast(0)),
                                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                                    color = if (stars > 0) EmberGold else AshText.copy(alpha = 0.5f)
                                                )
                                                Text(
                                                    text = "✦ +${st.shardReward}",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp),
                                                    color = if (unlocked) EmberGold.copy(alpha = 0.9f) else AshText.copy(alpha = 0.5f)
                                                )
                                            }
                                        }
                                    }
                                }
                                if (isWide && group.size < 3) {
                                    repeat(3 - group.size) { Spacer(modifier = Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArmorySelectorOverlay(
    initialTab: ArmoryTab,
    profile: UserProfile,
    onSelectClass: (PlayerClass) -> Unit,
    onSelectWeapon: (Int) -> Unit,
    onClose: () -> Unit
) {
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    val settings = profile.settings
    val selectedPc = settings.selectedClass

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssVoid.copy(alpha = 0.90f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        val isWide = maxWidth > maxHeight && maxWidth >= 560.dp

        GothicPanel(
            topAccent = EmberGold,
            bottomAccent = BellAmethystBright,
            contentPadding = 14.dp,
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .widthIn(max = if (isWide) 820.dp else 540.dp)
                .fillMaxWidth()
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = { activeTab = ArmoryTab.CLASSES },
                            color = if (activeTab == ArmoryTab.CLASSES) EmberGold.copy(alpha = 0.22f) else ObsidianGlass,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.2.dp, if (activeTab == ArmoryTab.CLASSES) EmberGold else AshBorder),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("armory_tab_classes")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                Text(
                                    text = "KLASY (${PlayerClass.entries.size})",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                    color = if (activeTab == ArmoryTab.CLASSES) EmberGold else AshText
                                )
                            }
                        }
                        Surface(
                            onClick = { activeTab = ArmoryTab.WEAPONS },
                            color = if (activeTab == ArmoryTab.WEAPONS) ShieldCyan.copy(alpha = 0.22f) else ObsidianGlass,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.2.dp, if (activeTab == ArmoryTab.WEAPONS) ShieldCyan else AshBorder),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("armory_tab_weapons")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                Text(
                                    text = "ARSENAŁ (${WeaponDef.entries.size} BRONI)",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                    color = if (activeTab == ArmoryTab.WEAPONS) ShieldCyan else AshText
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("armory_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = EmberGold
                        )
                    }
                }

                GothicDivider(color = if (activeTab == ArmoryTab.CLASSES) EmberGold else ShieldCyan)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeTab == ArmoryTab.CLASSES) {
                        val rows = if (isWide) PlayerClass.entries.chunked(2) else PlayerClass.entries.chunked(1)
                        rows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { pcItem ->
                                    val sel = pcItem == selectedPc
                                    val col = Color(pcItem.colorHex)
                                    val mLv = profile.masteryLevel(pcItem)
                                    val pb = profile.bestPerClass[pcItem.name] ?: 0f
                                    Surface(
                                        onClick = { onSelectClass(pcItem) },
                                        color = if (sel) col.copy(alpha = 0.20f) else ObsidianGlass,
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(if (sel) 1.6.dp else 1.dp, if (sel) col else AshBorder),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("class_${pcItem.name.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            EmberArtImage(
                                                resId = EmberArt.classPortrait(pcItem),
                                                contentDescription = pcItem.displayName,
                                                modifier = Modifier
                                                    .size(58.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .border(1.5.dp, col, RoundedCornerShape(6.dp))
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = pcItem.displayName.uppercase(),
                                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                                        color = if (sel) col else BoneText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    BadgeChip(if (sel) "WYBRANA" else "MISTRZ. ${masteryRoman(mLv)}", if (sel) col else AshText)
                                                }
                                                Text(
                                                    text = "${pcItem.tagline}  ·  🛡 ${pcItem.maxShield.toInt()}  ·  ⚡ ${pcItem.moveSpeed}",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp),
                                                    color = EmberGold
                                                )
                                                Text(
                                                    text = "◆ ${pcItem.passiveTitle}: ${pcItem.passiveDesc}",
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.5.sp, lineHeight = 13.sp),
                                                    color = BoneText.copy(alpha = 0.88f)
                                                )
                                                Text(
                                                    text = "ULT: ${pcItem.ultName} · Broń: ${pcItem.defaultWeapon.title}" +
                                                        if (pb > 0f) " · PB ${formatRunTime(pb)}" else "",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp),
                                                    color = AshText
                                                )
                                            }
                                        }
                                    }
                                }
                                if (isWide && pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        val isDefault = settings.selectedWeaponId !in 0 until WeaponDef.entries.size
                        Surface(
                            onClick = { onSelectWeapon(-1) },
                            color = if (isDefault) EmberGold.copy(alpha = 0.22f) else ObsidianGlass,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(if (isDefault) 1.5.dp else 1.dp, if (isDefault) EmberGold else AshBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("weapon_default")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "DOMYŚLNA BROŃ KLASY (${selectedPc.defaultWeapon.title.uppercase()})",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (isDefault) EmberGold else BoneText
                                    )
                                    Text(
                                        text = "Automatycznie dopasowuje sygnowaną broń aktualnego czempiona.",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.5.sp),
                                        color = AshText
                                    )
                                }
                                if (isDefault) BadgeChip("AKTYWNA", EmberGold)
                            }
                        }

                        val wepRows = if (isWide) WeaponDef.entries.chunked(2) else WeaponDef.entries.chunked(1)
                        wepRows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { wep ->
                                    val sel = settings.selectedWeaponId == wep.id
                                    val wCol = Color(wep.colorHex)
                                    Surface(
                                        onClick = { onSelectWeapon(wep.id) },
                                        color = if (sel) wCol.copy(alpha = 0.20f) else ObsidianGlass,
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(if (sel) 1.6.dp else 1.dp, if (sel) wCol else AshBorder),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("weapon_${wep.id}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = wep.title.uppercase(),
                                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                                    color = wCol,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                BadgeChip(
                                                    text = if (sel) "ZAŁOŻONA" else "${wep.damage.toInt()}×${wep.pelletCount} OBR",
                                                    accent = if (sel) wCol else EmberGold
                                                )
                                            }
                                            Text(
                                                text = wep.subtitle,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.5.sp),
                                                color = BoneText.copy(alpha = 0.85f)
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                BadgeChip(
                                                    text = wep.projectileStyleLabel,
                                                    accent = wCol.copy(alpha = 0.92f)
                                                )
                                                BadgeChip(
                                                    text = wep.hitStyleLabel,
                                                    accent = EmberGold.copy(alpha = 0.92f)
                                                )
                                            }
                                            Text(
                                                text = "ALT (${wep.altFireCooldown}s): ${wep.altFireName} — ${wep.altFireDesc}",
                                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.5.sp, lineHeight = 13.sp),
                                                color = ShieldCyan.copy(alpha = 0.92f)
                                            )
                                            val wDmg = ((wep.damage * wep.pelletCount) / 85f).coerceIn(0.2f, 1f)
                                            val wRof = (1f - (wep.fireRate - 0.085f) / 0.36f).coerceIn(0.2f, 1f)
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                GothicStatBar("OBR", wDmg, ThreatCrimson, Modifier.weight(1f))
                                                GothicStatBar("SZYB", wRof, EmberGold, Modifier.weight(1f))
                                                GothicStatBar("ZASIĘG", wep.rangeRating.coerceIn(0.15f, 1f), ShieldCyan, Modifier.weight(1f))
                                                GothicStatBar("KRYT", wep.critRating.coerceIn(0.15f, 1f), BellAmethystBright, Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                                if (isWide && pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                GothicRitualButton(
                    text = "ZATWIERDŹ WYBÓR",
                    tag = "armory_confirm_button",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    onClick = onClose
                )
            }
        }
    }
}

@Composable
private fun InstructionsDialogOverlay(onClose: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("STEROWANIE", "KLASY & BRONIE", "WALKA & SIGILE", "ROGUELIKE")

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssVoid.copy(alpha = 0.90f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        val isWide = maxWidth > maxHeight && maxWidth >= 560.dp

        GothicPanel(
            topAccent = EmberGold,
            bottomAccent = BellAmethystBright,
            contentPadding = 14.dp,
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .widthIn(max = if (isWide) 780.dp else 520.dp)
                .fillMaxWidth()
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "KSIĘGA INSTRUKCJI",
                        style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 2.0.sp, fontWeight = FontWeight.Bold),
                        color = EmberGold
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("guide_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = EmberGold
                        )
                    }
                }

                // Clear 4-Tab Bar so every manual topic fits cleanly without tiny cramped scrolling
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tabs.forEachIndexed { idx, label ->
                        val sel = tab == idx
                        Surface(
                            onClick = { tab = idx },
                            color = if (sel) EmberGold.copy(alpha = 0.22f) else ObsidianGlass,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, if (sel) EmberGold else AshBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("guide_tab_$idx")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 9.5.sp,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (sel) EmberGold else AshText,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                GothicDivider(color = EmberGold)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (tab) {
                        0 -> {
                            GuideSection(
                                title = "STEROWANIE NA TELEFONIE (DOTYK & ŻYROSKOP)",
                                accent = ShieldCyan,
                                body = "• LEWY DRĄŻEK: płynne poruszanie się i uniki.\n" +
                                    "• CELOWANIE + OGIEŃ: przesuń palcem po ekranie (lub przycisku OGIEŃ), aby obracać kamerę 360° i jednocześnie strzelać.\n" +
                                    "• AUTO-OGIEŃ: przycisk w górnym rogu automatycznie oddaje strzał, gdy celownik mija wroga.\n" +
                                    "• ALT / DZWON / ULT / SKOK ×2 / ZRYW: przyciski umiejętności po prawej stronie.\n" +
                                    "• ŻYROSKOP: włącz w Opcjach → Gra do precyzyjnego docelowywania ruchem telefonu."
                            )
                            GuideSection(
                                title = "STEROWANIE NA WINDOWS / PC",
                                accent = EmberGold,
                                body = "• W A S D / Strzałki: ruch i skręt.\n" +
                                    "• MYSZ: obrót kamery 360°.\n" +
                                    "• LPM: strzał główny  |  PPM / C / V: Alt-Ogień.\n" +
                                    "• SHIFT / ŚPM: Zryw  |  SPACJA: Podwójny / Potrójny Skok.\n" +
                                    "• Q: Dzwon (parowanie)  |  E / R: ULT  |  F: Auto-Ogień  |  P / ESC: Pauza."
                            )
                        }
                        1 -> {
                            GuideSection(
                                title = "7 KLAS POSTACI I 16 BRONI",
                                accent = EmberGold,
                                body = "• KLASY: Każda z 7 klas (od szybkiego Wędrowca po pancernego Strażnika Progu) ma inną liczbę tarcz, prędkość, moc ULT i umiejętność pasywną.\n" +
                                    "• SWOBODA WYBORU: W ekranie ARSENAŁ możesz połączyć DOWOLNĄ klasę z dowolną z 16 broni (w tym Kompas Eteru, Klepsydra Szronu, Palownik Katedry, Relikwiarz Mrozu, Rozszczepiacz Zaćmienia i Piła Pokutna).\n" +
                                    "• POCISKI I TRAFIENIA: Każda broń ma unikalny pocisk (kolce, rykoszetujące pryzmy, piły, bomby łukowe) oraz własny efekt trafienia (lód, błyskawice, krwawe odłamki, fale uderzeniowe).\n" +
                                    "• ALT-OGIEŃ: Każda broń ma strzał alternatywny (np. Łuk Gromu, Strefa Zimy, Grad Pryzmatów, Wicher Ostrzy).\n" +
                                    "• PRZECIĄŻENIE (I–IV): Co 2 ewolucje w trakcie biegu broń zyskuje trwały bonus do obrażeń."
                            )
                            GuideSection(
                                title = "POZIOMY TRUDNOŚCI",
                                accent = ThreatCrimson,
                                body = "• ŁAGODNY: +2 tarcze startowe, wolniejsi wrogowie, częstsze dropy serc.\n" +
                                    "• NORMALNY: +1 tarcza startowa, sprawiedliwy start fali i zbalansowane tempo.\n" +
                                    "• OTCHŁAŃ: Bez tarczy startowej, +24% HP wrogów i +35% Odłamków Popiołu."
                            )
                        }
                        2 -> {
                            GuideSection(
                                title = "IDEALNY ZRYW, DZWON, URNY I PRZEŁAMANIE",
                                accent = ThreatCrimson,
                                body = "• IDEALNY ZRYW: Zryw tuż obok lecącego pocisku lub szarży daje chwilowe spowolnienie czasu i +25% ULT.\n" +
                                    "• DZWON POD KATEDRĄ (Q): Ogłusza hordę wokół, odbija wrogie pociski z ogromnymi obrażeniami i regeneruje tarczę.\n" +
                                    "• PRZEŁAMANIE TARCZY: Dzwon lub ciężkie/przebijające trafienia z przodu rozbijają żelazny pawęż Żelaznego Tarczownika (PRZEŁAMANIE!), ogłuszając go falą uderzeniową.\n" +
                                    "• KRWAWE URNY: Rozbijaj żarzące się Urny Krwi na obrzeżach areny — wybuch rani pobliskich wrogów, koi poczytalność i zostawia kulę witalności."
                            )
                            GuideSection(
                                title = "SIGILE, PASKI HP I TELEGRY ATAKÓW",
                                accent = ShieldCyan,
                                body = "• KONTEKSTOWE PASKI HP: Nad Bossami, Mini-Bossami i Elitami pasek HP pojawia się tylko wtedy, gdy wróg jest ranny lub masz go na celowniku.\n" +
                                    "• SIGILE ZAGROŻENIA: Korona Słońca (Archon + próg fazy 50%), Rogata Aureola (Mini-Bossowie w tym Kat Krwawej Pieczęci), oraz herby afiksów Elit.\n" +
                                    "• TELEGRY ATAKU: Rozszerzający się pierścień ze znakiem „!” i żarzący się rdzeń modelu ostrzegają tuż przed ciosem — trafienie krytyczne przerywa cios!"
                            )
                        }
                        else -> {
                            GuideSection(
                                title = "ROGUELIKE, KONTRAKTY FALI I ARTEFAKTY",
                                accent = BellAmethystBright,
                                body = "• KONTRAKTY FALI: Każda fala wyznacza cel (np. zabójstwa, kryty, Alt/Dzwon) — nagradza +12✦ Popiołu, +1 tarczą i XP.\n" +
                                    "• MINI-BOSSOWIE I KAPLICZKI: Pokonanie Herolda, Matki Pająków, Arcyinkwizytora, Kata Krwawej Pieczęci lub Archona daje potężne Artefakty.\n" +
                                    "• PRZELOSOWANIE: Użyj PRZELOSUJ przy awansie, by szukać Epickich i Przeklętych kart oraz Synergii.\n" +
                                    "• OŁTARZ POPIOŁU I BESTIARIUSZ: Wydawaj Odłamki Popiołu na 9 stałych ulepszeń i odblokowuj progi na 23 bytach Otchłani."
                            )
                        }
                    }
                }

                GothicRitualButton(
                    text = "POWRÓT DO MENU",
                    tag = "guide_done_button",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    onClick = onClose
                )
            }
        }
    }
}

@Composable
private fun GuideSection(title: String, accent: Color, body: String) {
    Surface(
        color = ObsidianGlass,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp, lineHeight = 15.5.sp),
                color = BoneText.copy(alpha = 0.90f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PauseOverlay(
    snap: HudSnapshot = HudSnapshot(),
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onMenu: () -> Unit
) {
    val wepColor = Color(snap.activeWeaponColorHex)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssVoid.copy(alpha = 0.80f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        val isWide = maxWidth > maxHeight && maxWidth >= 560.dp

        GothicPanel(
            topAccent = BellAmethystBright,
            bottomAccent = EmberGold,
            contentPadding = if (isWide) 16.dp else 14.dp,
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .widthIn(max = if (isWide) 900.dp else 440.dp)
                .heightIn(max = maxHeight - 16.dp)
                .fillMaxWidth()
        ) {
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Left column: Pause header, Class & Weapon summary, and Actions
                    Column(
                        modifier = Modifier
                            .width(248.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.pause_title),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                letterSpacing = 2.6.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = EmberGold
                        )
                        Text(
                            text = "FALA ${snap.wave} · POZ. ${snap.level} · ${snap.kills} ZAB.",
                            style = MaterialTheme.typography.labelMedium,
                            color = AshText
                        )
                        PauseIdentityCard(snap = snap, wepColor = wepColor)
                        GothicDivider()
                        GothicRitualButton(
                            text = stringResource(R.string.pause_resume),
                            tag = "resume_button",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onResume
                        )
                        GothicSecondaryButton(
                            text = stringResource(R.string.pause_restart),
                            accent = EmberCopper,
                            tag = "pause_restart_button",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onRestart
                        )
                        GothicSecondaryButton(
                            text = stringResource(R.string.pause_menu),
                            accent = BellAmethystBright,
                            tag = "pause_menu_button",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onMenu
                        )
                    }

                    // Vertical divider
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(AshBorder.copy(alpha = 0.55f))
                    )

                    // Right column: Live Combat Stats + Synergies + Hints + Evolutions/Pacts/Artifacts
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ActiveBuildSummaryBody(snap = snap, wepColor = wepColor)
                    }
                }
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.pause_title),
                        style = MaterialTheme.typography.displayMedium.copy(letterSpacing = 3.sp),
                        color = EmberGold
                    )
                    Text(
                        text = "FALA ${snap.wave} · POZ. ${snap.level} · ${snap.kills} ZABÓJSTW",
                        style = MaterialTheme.typography.labelMedium,
                        color = AshText
                    )
                    PauseIdentityCard(snap = snap, wepColor = wepColor)
                    ActiveBuildSummaryBody(snap = snap, wepColor = wepColor)
                    GothicDivider()
                    GothicRitualButton(
                        text = stringResource(R.string.pause_resume),
                        tag = "resume_button",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onResume
                    )
                    GothicSecondaryButton(
                        text = stringResource(R.string.pause_restart),
                        accent = EmberCopper,
                        tag = "pause_restart_button",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onRestart
                    )
                    GothicSecondaryButton(
                        text = stringResource(R.string.pause_menu),
                        accent = BellAmethystBright,
                        tag = "pause_menu_button",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onMenu
                    )
                }
            }
        }
    }
}

@Composable
private fun PauseIdentityCard(snap: HudSnapshot, wepColor: Color) {
    val overdriveRoman = when (snap.runWeaponLevel) {
        1 -> "I"
        2 -> "II"
        3 -> "III"
        else -> "IV"
    }
    Surface(
        color = ObsidianGlass,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, wepColor.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = snap.className.ifEmpty { "Wędrowiec" }.uppercase(),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = EmberGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "PRZECIĄŻ. $overdriveRoman",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = wepColor
                )
            }
            if (snap.classPassiveTitle.isNotEmpty()) {
                Text(
                    text = "PASYW: ${snap.classPassiveTitle} — ${snap.classPassiveDesc}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp, lineHeight = 14.sp),
                    color = BoneText.copy(alpha = 0.85f)
                )
            }
            if (snap.activeWeaponName.isNotEmpty()) {
                Text(
                    text = "BROŃ: ${snap.activeWeaponName.uppercase()} (${snap.altFireName})",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = wepColor
                )
            }
            if (snap.altFireDesc.isNotEmpty()) {
                Text(
                    text = snap.altFireDesc,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, lineHeight = 13.5.sp),
                    color = AshText
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveBuildSummaryBody(snap: HudSnapshot, wepColor: Color) {
    Text(
        text = "AKTYWNY BUILD I STATYSTYKI BOJOWE",
        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold),
        color = EmberGold
    )

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        BuildStatTile("SZAC. DPS", "${snap.estimatedDps.toInt()}", EmberGold)
        BuildStatTile("MNOŻNIK OBR.", "${"%.2f".format(snap.dmgMultEffective)}×", ThreatCrimson)
        BuildStatTile("SZYBKOŚĆ", "${"%.1f".format(snap.shotsPerSecEffective)}/s", wepColor)
        BuildStatTile("KRYTYK", "${(snap.critChanceEffective * 100).toInt()}% (${"%.2f".format(snap.critMultEffective)}×)", EmberGold)
        BuildStatTile("PRZEBICIE", "${snap.pierceTotal}", ShieldCyan)
        BuildStatTile("PRĘDKOŚĆ", "${"%.1f".format(snap.moveSpeedEffective)} j/s", ShieldCyan)
        BuildStatTile("ALT / DZWON", "${"%.1f".format(snap.altCooldownSec)}s / ${"%.1f".format(snap.bellCooldownEffectiveSec)}s", BellAmethystBright)
        BuildStatTile("MAGNES", "${"%.1f".format(snap.magnetRangeEffective)} j.", BoneText)
    }

    // Awakened Synergies
    Text(
        text = "PRZEBUDZONE SYNERGIE (${snap.activeSynergies.size}/${SynergyDef.entries.size})",
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = ShieldCyan
    )
    if (snap.activeSynergies.isEmpty()) {
        Text(
            text = "Połącz pasujące Ewolucje lub Pakty, aby przebudzić potężną Synergię.",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = AshText
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            snap.activeSynergies.forEach { title ->
                val def = SynergyDef.byTitle(title)
                val accent = if (def != null) Color(def.accentHex) else ShieldCyan
                Surface(
                    color = accent.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(5.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)) {
                        Text(
                            text = "★ ${title.uppercase()}" + if (def != null) " (${def.partA} + ${def.partB})" else "",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = accent
                        )
                        if (def != null) {
                            Text(
                                text = def.effectSummary,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                                color = BoneText.copy(alpha = 0.90f)
                            )
                        }
                    }
                }
            }
        }
    }

    // Near-Synergy Recipe Hints
    if (snap.nearSynergyHints.isNotEmpty()) {
        Text(
            text = "BLISKIE RECEPTURY",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = EmberCopper
        )
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            snap.nearSynergyHints.forEach { hint ->
                Text(
                    text = "◈ $hint",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                    color = EmberGold.copy(alpha = 0.88f)
                )
            }
        }
    }

    // Active Evolutions, Pacts & Artifacts
    if (snap.activeEvolutions.isNotEmpty() || snap.activePacts.isNotEmpty() || snap.activeArtifacts.isNotEmpty()) {
        Text(
            text = "EWOLUCJE, PAKTY I ARTEFAKTY",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = BoneText
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            snap.activeEvolutions.forEach { evo ->
                BuildTagChip(text = evo, accent = ShieldCyan)
            }
            snap.activePacts.forEach { pact ->
                BuildTagChip(text = pact, accent = ThreatCrimson)
            }
            snap.activeArtifacts.forEach { artTitle ->
                val art = Artifact.entries.firstOrNull { it.title == artTitle }
                val col = if (art != null) Color(art.accentHex) else EmberGold
                BuildTagChip(text = "❖ $artTitle", accent = col)
            }
        }
    }
}

@Composable
private fun BuildStatTile(label: String, value: String, accent: Color) {
    Surface(
        color = ObsidianGlass,
        shape = RoundedCornerShape(5.dp),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.42f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, letterSpacing = 0.6.sp),
                color = AshText
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                color = accent
            )
        }
    }
}

@Composable
private fun BuildTagChip(text: String, accent: Color) {
    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.60f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
            color = accent,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun ChoiceOverlay(
    snap: HudSnapshot,
    onSelect: (UpgradeOption) -> Unit,
    onReroll: () -> Unit = {}
) {
    val firstKind = snap.choices.firstOrNull()?.kind ?: ChoiceKind.EVOLUTION
    val headerTitle = when (firstKind) {
        ChoiceKind.SYNERGY -> "PRZEBUDŹ SYNERGIĘ"
        ChoiceKind.PACT -> "WYBIERZ PAKT"
        ChoiceKind.ARTIFACT -> "WYBIERZ ARTEFAKT"
        ChoiceKind.EVOLUTION -> "EWOLUCJA BRONI"
    }
    val headerColor = when (firstKind) {
        ChoiceKind.SYNERGY -> ShieldCyan
        ChoiceKind.PACT -> BellAmethystBright
        ChoiceKind.ARTIFACT -> EmberGold
        ChoiceKind.EVOLUTION -> EmberGold
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        headerColor.copy(alpha = 0.14f),
                        AbyssVoid.copy(alpha = 0.88f),
                        AbyssVoid.copy(alpha = 0.95f)
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        val isWide = maxWidth > maxHeight && maxWidth >= 560.dp

        Column(
            modifier = Modifier
                .widthIn(max = if (isWide) 840.dp else 460.dp)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = headerTitle,
                style = MaterialTheme.typography.displaySmall.copy(letterSpacing = 2.4.sp, fontWeight = FontWeight.Bold),
                color = headerColor,
                textAlign = TextAlign.Center
            )
            GothicDivider(color = headerColor)

            if (isWide && snap.choices.size in 2..3) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    snap.choices.forEach { opt ->
                        ChoiceOptionCard(
                            opt = opt,
                            onSelect = onSelect,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    snap.choices.forEach { opt ->
                        ChoiceOptionCard(
                            opt = opt,
                            onSelect = onSelect,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            GothicSecondaryButton(
                text = if (snap.rerollsRemaining > 0) "PRZELOSUJ (${snap.rerollsRemaining})" else "BRAK PRZELOSOWAŃ",
                accent = ShieldCyan,
                tag = "reroll_button",
                enabled = snap.rerollsRemaining > 0,
                modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth(),
                onClick = onReroll
            )
        }
    }
}

@Composable
private fun ChoiceOptionCard(
    opt: UpgradeOption,
    onSelect: (UpgradeOption) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(opt.accentHex)
    val botAccent = when (opt.kind) {
        ChoiceKind.SYNERGY -> ShieldCyan
        ChoiceKind.PACT -> BellAmethyst
        ChoiceKind.ARTIFACT -> EmberGold
        ChoiceKind.EVOLUTION -> EmberCopper
    }
    val kindLabel = when (opt.kind) {
        ChoiceKind.SYNERGY -> "SYNERGIA"
        ChoiceKind.PACT -> "PAKT"
        ChoiceKind.ARTIFACT -> "ARTEFAKT"
        ChoiceKind.EVOLUTION -> "EWOLUCJA"
    }
    GothicPanel(
        topAccent = accent,
        bottomAccent = botAccent,
        contentPadding = 12.dp,
        onClick = { onSelect(opt) },
        modifier = modifier.testTag("choice_${opt.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.Start),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BadgeChip(opt.branch, accent, modifier = Modifier.weight(1f, fill = false))
                Spacer(modifier = Modifier.weight(1f))
                BadgeChip(opt.rarity.label, Color(opt.rarity.accentHex))
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(accent.copy(alpha = 0.55f), botAccent.copy(alpha = 0.12f))
                        )
                    )
            )
            Text(
                text = kindLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp, letterSpacing = 1.4.sp),
                color = botAccent.copy(alpha = 0.88f)
            )
            Text(
                text = opt.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = BoneText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = opt.description,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                color = AshText
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResultCardOverlay(
    result: RunResult,
    onRematch: () -> Unit,
    onMenu: () -> Unit
) {
    val delta = result.timeSec - result.previousBestSec
    val deltaText = if (result.previousBestSec <= 0f) {
        "PIERWSZY WYNIK"
    } else if (delta >= 0f) {
        "+${formatRunTime(delta)} do PB"
    } else {
        "${formatRunTime(delta)} do PB"
    }
    val topCol = if (result.isNewPb) EmberGold else ThreatCrimson

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssVoid.copy(alpha = 0.86f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        val isWide = maxWidth > maxHeight && maxWidth >= 560.dp

        EmberArtImage(
            resId = EmberArt.menuAltar,
            contentDescription = "Tło relikwiarza",
            alpha = 0.22f,
            scale = 1.05f,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(AbyssVoid.copy(alpha = 0.45f), AbyssVoid.copy(alpha = 0.90f))
                    )
                )
        )

        GothicPanel(
            topAccent = topCol,
            bottomAccent = BellAmethystBright,
            contentPadding = 16.dp,
            modifier = Modifier
                .padding(14.dp)
                .widthIn(max = if (isWide) 640.dp else 430.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isWide) Arrangement.SpaceBetween else Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (result.isNewPb) stringResource(R.string.result_new_pb) else stringResource(R.string.result_title),
                        style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 2.4.sp, fontWeight = FontWeight.Bold),
                        color = topCol,
                        textAlign = TextAlign.Center
                    )
                    if (isWide) {
                        Text(
                            text = formatRunTime(result.timeSec),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = MaterialTheme.typography.labelLarge.fontFamily,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = BoneText
                        )
                    }
                }
                if (!isWide) {
                    Text(
                        text = formatRunTime(result.timeSec),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = MaterialTheme.typography.labelLarge.fontFamily,
                            fontSize = 36.sp
                        ),
                        color = BoneText
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BadgeChip(result.gameModeType.title.uppercase(), Color(result.gameModeType.accentHex))
                    BadgeChip(deltaText, if (result.isNewPb) EmberGold else AshText)
                    BadgeChip("+${result.ashShardsEarned} ✦ POPIOŁU", BellAmethystBright)
                    if (result.dailyScore > 0) {
                        BadgeChip("WYNIK DNIA: ${result.dailyScore}", ShieldCyan)
                    }
                    if (result.difficultyTitle.isNotBlank()) {
                        BadgeChip(result.difficultyTitle.uppercase(), EmberCopper)
                    }
                    if (result.contractsCompleted > 0) {
                        BadgeChip("KONTRAKTY: ${result.contractsCompleted}", ShieldCyan)
                    }
                    result.activeModifiers.take(3).forEach { modName ->
                        RunModifier.entries.firstOrNull { it.name == modName }?.let { mod ->
                            BadgeChip(mod.title.uppercase(), Color(mod.colorHex))
                        }
                    }
                }

                if (result.newBestiaryTiers.isNotEmpty() || result.artifactsCollected.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        result.newBestiaryTiers.take(2).forEach { tierLabel ->
                            BadgeChip("BESTIARIUSZ: $tierLabel", EmberGold)
                        }
                        result.artifactsCollected.take(3).forEach { artName ->
                            BadgeChip("❖ $artName", ShieldCyan)
                        }
                    }
                }

                GothicDivider(color = topCol)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ResultStat("FALA", "${result.waveReached}", EmberGold)
                    ResultStat("ZABÓJSTWA", "${result.kills}", BoneText)
                    ResultStat("BOSSY", "${result.bossesKilled}", ThreatCrimson)
                    ResultStat("ELITY", "${result.elitesKilled}", EmberCopper)
                    if (isWide) {
                        ResultStat("SERIA", "×${result.maxStreak}", BellAmethystBright)
                        ResultStat("KOMBO", "×${result.maxCombo}", EmberGold)
                        ResultStat("ID. ZRYW", "${result.perfectDashes}", ShieldCyan)
                        ResultStat("PAROW.", "${result.parries}", EmberGold)
                        ResultStat("TEMPO", "${"%.2f".format(result.maxTempo)}×", ThreatCrimson)
                    }
                }

                if (!isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        ResultStat("SERIA", "×${result.maxStreak}", BellAmethystBright)
                        ResultStat("KOMBO", "×${result.maxCombo}", EmberGold)
                        ResultStat("ID. ZRYW", "${result.perfectDashes}", ShieldCyan)
                        ResultStat("PAROW.", "${result.parries}", EmberGold)
                        ResultStat("TEMPO", "${"%.2f".format(result.maxTempo)}×", ThreatCrimson)
                    }
                }

                val wepPart = if (result.weaponUsed.isNotBlank()) "  ·  ${result.weaponUsed}" else ""
                Text(
                    text = "${result.playerClass.displayName}$wepPart  ·  ${result.arena.label}  ·  SEED #${result.eliteSeed % 100000}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AshText,
                    textAlign = TextAlign.Center
                )

                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GothicRitualButton(
                            text = stringResource(R.string.result_rematch),
                            tag = "rematch_button",
                            modifier = Modifier.weight(1.3f).height(48.dp),
                            onClick = onRematch
                        )
                        GothicSecondaryButton(
                            text = stringResource(R.string.pause_menu),
                            accent = BellAmethystBright,
                            tag = "result_menu_button",
                            modifier = Modifier.weight(1f),
                            onClick = onMenu
                        )
                    }
                } else {
                    GothicRitualButton(
                        text = stringResource(R.string.result_rematch),
                        tag = "rematch_button",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onRematch
                    )
                    GothicSecondaryButton(
                        text = stringResource(R.string.pause_menu),
                        accent = BellAmethystBright,
                        tag = "result_menu_button",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onMenu
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = color)
        Text(label, style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp), color = AshText)
    }
}
