package com.example.ember.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DisplaySettings
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.HdrOn
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ember.model.ArenaType
import com.example.ember.model.FpsCap
import com.example.ember.model.GameSettings
import com.example.ember.model.MetaUpgrade
import com.example.ember.model.PlayerClass
import com.example.ember.model.QualityPreset
import com.example.ember.model.UserProfile
import com.example.ui.theme.AbyssVoid
import com.example.ui.theme.AshBorder
import com.example.ui.theme.AshText
import com.example.ui.theme.BellAmethyst
import com.example.ui.theme.BellAmethystBright
import com.example.ui.theme.BoneText
import com.example.ui.theme.EmberCopper
import com.example.ui.theme.EmberGold
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ShieldCyan
import com.example.ui.theme.ThreatCrimson

private fun arenaArt(arena: ArenaType): Int = when (arena) {
    ArenaType.OPEN_ABYSS -> EmberArt.introEclipse
    ArenaType.CATHEDRAL -> EmberArt.arenaCathedral
    ArenaType.ECLIPSE_ALTAR -> EmberArt.bossLeviathan
}

private fun romanLevel(level: Int): String = when (level) {
    1 -> "I"
    2 -> "II"
    3 -> "III"
    4 -> "IV"
    else -> "V"
}

@Composable
fun OptionsOverlay(
    profile: UserProfile,
    hasGyro: Boolean,
    checksum: String,
    hasBackup: Boolean,
    onUpdateSettings: (GameSettings) -> Unit,
    onAutoDetect: () -> String,
    onPurchaseMeta: (MetaUpgrade) -> Result<Unit>,
    onForgeRune: (com.example.ember.model.ForgedRune) -> Result<Unit>,
    onPurchaseSkin: (com.example.ember.model.WeaponSkin) -> Result<Unit>,
    onExportEmber1: () -> String,
    onImportEmber1: (String) -> Result<Unit>,
    onRestoreBackup: () -> Result<Unit>,
    onBack: () -> Unit
) {
    val settings = profile.settings
    var tab by remember { mutableIntStateOf(0) }
    var importText by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xEE0B0816),
                        AbyssVoid.copy(alpha = 0.94f),
                        Color(0xF509080F)
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .align(Alignment.Center)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .background(ObsidianSurface, RoundedCornerShape(6.dp))
                            .testTag("options_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = EmberGold
                        )
                    }
                    Text(
                        text = stringResource(R.string.menu_options),
                        style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 2.4.sp),
                        color = EmberGold
                    )
                }
                BadgeChip("✦ ${profile.ashShards}", EmberGold)
            }

            GothicDivider(color = EmberGold)

            // Ornamental 5-Tab Bar including Ash Altar meta-progression
            val tabs = listOf(
                stringResource(R.string.opt_tab_graphics),
                "GRA",
                stringResource(R.string.opt_tab_audio),
                "OŁTARZ",
                stringResource(R.string.opt_tab_profile)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tabs.forEachIndexed { idx, title ->
                    val sel = tab == idx
                    Surface(
                        onClick = { tab = idx },
                        color = if (sel) BellAmethyst.copy(alpha = 0.28f) else ObsidianSurface,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(
                            width = if (sel) 1.5.dp else 1.dp,
                            color = if (sel) EmberGold else if (idx == 3) BellAmethyst.copy(alpha = 0.55f) else AshBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("opt_tab_$idx")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 2.dp)) {
                            Text(
                                text = title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (sel) EmberGold else if (idx == 3) BellAmethystBright else AshText
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (tab) {
                    0 -> {
                        SectionLabel(stringResource(R.string.opt_quality))
                        val presets = QualityPreset.entries
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (row in 0..1) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    for (col in 0..1) {
                                        val p = presets[row * 2 + col]
                                        PresetSummaryCard(
                                            preset = p,
                                            selected = settings.quality == p,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("quality_${p.name.lowercase()}"),
                                            onClick = { onUpdateSettings(settings.copy(quality = p)) }
                                        )
                                    }
                                }
                            }
                        }

                        GothicPanel(
                            topAccent = ShieldCyan,
                            bottomAccent = BellAmethyst,
                            contentPadding = 12.dp,
                            onClick = { statusMsg = onAutoDetect() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hw_detect_button")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Outlined.Memory, contentDescription = null, tint = ShieldCyan, modifier = Modifier.size(22.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.opt_hw_detect),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ShieldCyan
                                    )
                                    Text(
                                        text = profile.hardwareNote,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AshText
                                    )
                                }
                            }
                        }

                        Text(
                            text = "↓ Przewiń niżej: wybór areny, limit FPS, gęstość mgły i czytelność wrogów",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp),
                            color = AshText.copy(alpha = 0.78f),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )

                        SectionLabel(stringResource(R.string.opt_arena))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            ArenaType.entries.forEach { a ->
                                val sel = settings.arena == a
                                val accent = Color(a.accentHex)
                                GothicPanel(
                                    topAccent = if (sel) accent else AshBorder,
                                    bottomAccent = if (sel) EmberGold else AshBorder,
                                    contentPadding = 8.dp,
                                    onClick = { onUpdateSettings(settings.copy(arena = a)) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("arena_${a.name.lowercase()}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        EmberArtImage(
                                            resId = arenaArt(a),
                                            contentDescription = a.label,
                                            alpha = if (sel) 1f else 0.72f,
                                            modifier = Modifier
                                                .width(84.dp)
                                                .height(52.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = a.label.uppercase(),
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                    color = if (sel) EmberGold else BoneText
                                                )
                                                if (sel) {
                                                    BadgeChip("AKTYWNA", accent)
                                                }
                                            }
                                            Text(
                                                text = a.subtitle,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp, lineHeight = 14.sp),
                                                color = AshText,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        SectionLabel(stringResource(R.string.opt_fps_limit))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            FpsCap.entries.forEach { cap ->
                                OptionChip(
                                    label = cap.label,
                                    selected = settings.fpsCap == cap,
                                    modifier = Modifier.weight(1f).testTag("fps_${cap.label.lowercase()}"),
                                    onClick = { onUpdateSettings(settings.copy(fpsCap = cap)) }
                                )
                            }
                        }

                        IconToggleRow(Icons.Outlined.HdrOn, stringResource(R.string.opt_hdr), settings.hdrEnabled, "toggle_hdr") {
                            onUpdateSettings(settings.copy(hdrEnabled = it))
                        }
                        IconToggleRow(
                            Icons.Outlined.DisplaySettings,
                            if (settings.autoResolution) "${stringResource(R.string.opt_res_scale)}: AUTO" else "${stringResource(R.string.opt_res_scale)}: NATYWNA",
                            settings.autoResolution,
                            "toggle_auto_res"
                        ) {
                            onUpdateSettings(settings.copy(autoResolution = it))
                        }
                        IconToggleRow(Icons.Outlined.Contrast, stringResource(R.string.opt_grayscale), settings.grayscaleDebug, "toggle_grayscale") {
                            onUpdateSettings(settings.copy(grayscaleDebug = it))
                        }

                        GothicPanel(topAccent = ShieldCyan, bottomAccent = ThreatCrimson, contentPadding = 12.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Gęstość mgły i mroku",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = BoneText
                                        )
                                        Text(
                                            "${(settings.fogDensity * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = EmberGold
                                        )
                                    }
                                    Slider(
                                        value = settings.fogDensity,
                                        onValueChange = { onUpdateSettings(settings.copy(fogDensity = it)) },
                                        valueRange = 0.25f..1.25f,
                                        modifier = Modifier.testTag("slider_fog_density"),
                                        colors = SliderDefaults.colors(thumbColor = EmberGold, activeTrackColor = EmberCopper)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Czytelność konturów wrogów",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = BoneText
                                        )
                                        Text(
                                            "${(settings.enemyOutlineBoost * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = ShieldCyan
                                        )
                                    }
                                    Slider(
                                        value = settings.enemyOutlineBoost,
                                        onValueChange = { onUpdateSettings(settings.copy(enemyOutlineBoost = it)) },
                                        valueRange = 0.0f..1.0f,
                                        modifier = Modifier.testTag("slider_enemy_outline"),
                                        colors = SliderDefaults.colors(thumbColor = ShieldCyan, activeTrackColor = ShieldCyan.copy(alpha = 0.65f))
                                    )
                                }
                            }
                        }

                        GothicDivider(color = BellAmethyst)
                        SectionLabel(stringResource(R.string.opt_postprocess_section))
                        Text(
                            text = stringResource(R.string.opt_postprocess_desc),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                            color = AshText
                        )

                        // 1. Film Grain
                        IconToggleRow(
                            Icons.Outlined.DisplaySettings,
                            stringResource(R.string.opt_film_grain),
                            settings.filmGrainEnabled,
                            "toggle_film_grain"
                        ) {
                            onUpdateSettings(settings.copy(filmGrainEnabled = it))
                        }
                        if (settings.filmGrainEnabled) {
                            GothicPanel(topAccent = EmberGold, bottomAccent = EmberCopper, contentPadding = 12.dp) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            stringResource(R.string.opt_film_grain_intensity),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = EmberGold
                                        )
                                        Text(
                                            "${(settings.filmGrainIntensity * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = EmberGold
                                        )
                                    }
                                    Slider(
                                        value = settings.filmGrainIntensity,
                                        onValueChange = { onUpdateSettings(settings.copy(filmGrainIntensity = it)) },
                                        valueRange = 0.0f..1.5f,
                                        modifier = Modifier.testTag("slider_film_grain"),
                                        colors = SliderDefaults.colors(thumbColor = EmberGold, activeTrackColor = EmberCopper)
                                    )
                                }
                            }
                        }

                        // 2. Chromatic Aberration
                        IconToggleRow(
                            Icons.Outlined.CenterFocusStrong,
                            stringResource(R.string.opt_chromatic_aberration),
                            settings.chromaticAberrationEnabled,
                            "toggle_chromatic"
                        ) {
                            onUpdateSettings(settings.copy(chromaticAberrationEnabled = it))
                        }
                        if (settings.chromaticAberrationEnabled) {
                            GothicPanel(topAccent = BellAmethystBright, bottomAccent = ShieldCyan, contentPadding = 12.dp) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            stringResource(R.string.opt_chromatic_intensity),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = BellAmethystBright
                                        )
                                        Text(
                                            "${"%.2f".format(settings.chromaticIntensity)}×",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = BellAmethystBright
                                        )
                                    }
                                    Slider(
                                        value = settings.chromaticIntensity,
                                        onValueChange = { onUpdateSettings(settings.copy(chromaticIntensity = it)) },
                                        valueRange = 0.2f..2.5f,
                                        modifier = Modifier.testTag("slider_chromatic"),
                                        colors = SliderDefaults.colors(thumbColor = BellAmethystBright, activeTrackColor = BellAmethyst)
                                    )
                                }
                            }
                        }

                        // 3. Motion Blur
                        IconToggleRow(
                            Icons.Outlined.DisplaySettings,
                            stringResource(R.string.opt_motion_blur),
                            settings.motionBlurEnabled,
                            "toggle_motion_blur"
                        ) {
                            onUpdateSettings(settings.copy(motionBlurEnabled = it))
                        }
                        if (settings.motionBlurEnabled) {
                            GothicPanel(topAccent = ShieldCyan, bottomAccent = BellAmethyst, contentPadding = 12.dp) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            stringResource(R.string.opt_motion_blur_intensity),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ShieldCyan
                                        )
                                        Text(
                                            "${(settings.motionBlurIntensity * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = ShieldCyan
                                        )
                                    }
                                    Slider(
                                        value = settings.motionBlurIntensity,
                                        onValueChange = { onUpdateSettings(settings.copy(motionBlurIntensity = it)) },
                                        valueRange = 0.1f..1.2f,
                                        modifier = Modifier.testTag("slider_motion_blur"),
                                        colors = SliderDefaults.colors(thumbColor = ShieldCyan, activeTrackColor = ShieldCyan.copy(alpha = 0.6f))
                                    )
                                }
                            }
                        }

                        // 4. ACES Tonemapping Parameters
                        GothicPanel(topAccent = EmberGold, bottomAccent = BellAmethystBright, contentPadding = 12.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            stringResource(R.string.opt_aces_exposure),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = EmberGold
                                        )
                                        Text(
                                            "${"%.2f".format(settings.acesExposure)}×",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = EmberGold
                                        )
                                    }
                                    Slider(
                                        value = settings.acesExposure,
                                        onValueChange = { onUpdateSettings(settings.copy(acesExposure = it)) },
                                        valueRange = 0.5f..1.8f,
                                        modifier = Modifier.testTag("slider_aces_exposure"),
                                        colors = SliderDefaults.colors(thumbColor = EmberGold, activeTrackColor = EmberCopper)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            stringResource(R.string.opt_aces_contrast),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = EmberGold
                                        )
                                        Text(
                                            "${"%.2f".format(settings.acesContrast)}×",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = EmberGold
                                        )
                                    }
                                    Slider(
                                        value = settings.acesContrast,
                                        onValueChange = { onUpdateSettings(settings.copy(acesContrast = it)) },
                                        valueRange = 0.6f..1.5f,
                                        modifier = Modifier.testTag("slider_aces_contrast"),
                                        colors = SliderDefaults.colors(thumbColor = EmberGold, activeTrackColor = EmberCopper)
                                    )
                                }
                            }
                        }

                        GothicSecondaryButton(
                            text = stringResource(R.string.opt_reset_postprocess),
                            accent = EmberCopper,
                            tag = "btn_reset_postprocess",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                onUpdateSettings(
                                    settings.copy(
                                        filmGrainEnabled = true,
                                        filmGrainIntensity = 0.50f,
                                        chromaticAberrationEnabled = true,
                                        chromaticIntensity = 1.0f,
                                        motionBlurEnabled = false,
                                        motionBlurIntensity = 0.50f,
                                        acesExposure = 1.0f,
                                        acesContrast = 1.0f
                                    )
                                )
                            }
                        )
                    }

                    1 -> {
                        SectionLabel("POZIOM TRUDNOŚCI")
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            com.example.ember.model.DifficultyTier.entries.forEach { diff ->
                                val sel = settings.difficulty == diff
                                val dCol = Color(diff.colorHex)
                                Surface(
                                    onClick = { onUpdateSettings(settings.copy(difficulty = diff)) },
                                    color = if (sel) dCol.copy(alpha = 0.22f) else ObsidianSurface,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(if (sel) 1.5.dp else 1.dp, if (sel) dCol else AshBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("opt_diff_${diff.name.lowercase()}")
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                        Text(
                                            text = diff.title.uppercase(),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 10.sp
                                            ),
                                            color = if (sel) dCol else BoneText.copy(alpha = 0.8f)
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = settings.difficulty.subtitle,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                            color = AshText
                        )

                        IconToggleRow(Icons.Outlined.Vibration, stringResource(R.string.opt_reduced_shake), settings.reducedShake, "toggle_shake") {
                            onUpdateSettings(settings.copy(reducedShake = it))
                        }
                        IconToggleRow(Icons.Outlined.CenterFocusStrong, stringResource(R.string.opt_aim_assist), settings.aimAssist, "toggle_aim_assist") {
                            onUpdateSettings(settings.copy(aimAssist = it))
                        }
                        IconToggleRow(Icons.Outlined.TrackChanges, "Auto-ogień (celownik automatyczny)", settings.autoFire, "toggle_autofire") {
                            onUpdateSettings(settings.copy(autoFire = it))
                        }
                        IconToggleRow(Icons.Outlined.CenterFocusStrong, "Uproszczone sterowanie mobilne (większe przyciski + auto-cel)", settings.simpleMobileControls, "toggle_simple_mobile") {
                            onUpdateSettings(
                                settings.copy(
                                    simpleMobileControls = it,
                                    autoFire = if (it) true else settings.autoFire,
                                    aimAssist = if (it) true else settings.aimAssist
                                )
                            )
                        }
                        IconToggleRow(Icons.Outlined.TrackChanges, stringResource(R.string.opt_momentum_flow), settings.momentumFlow, "toggle_momentum_flow") {
                            onUpdateSettings(settings.copy(momentumFlow = it))
                        }
                        IconToggleRow(Icons.Outlined.TrackChanges, stringResource(R.string.opt_threat_arc), settings.threatArc, "toggle_threat_arc") {
                            onUpdateSettings(settings.copy(threatArc = it))
                        }
                        IconToggleRow(Icons.Outlined.CenterFocusStrong, "Wskazówki startowe na ekranie", settings.tutorialHints, "toggle_tutorial_hints") {
                            onUpdateSettings(settings.copy(tutorialHints = it))
                        }
                        GothicPanel(topAccent = EmberGold, bottomAccent = EmberCopper, contentPadding = 14.dp) {
                            Column {
                                SectionLabel("KĄT WIDZENIA (FOV): ${settings.baseFovDeg.toInt()}°")
                                Slider(
                                    value = settings.baseFovDeg,
                                    onValueChange = { onUpdateSettings(settings.copy(baseFovDeg = it)) },
                                    valueRange = 88f..120f,
                                    modifier = Modifier.testTag("slider_fov"),
                                    colors = SliderDefaults.colors(thumbColor = EmberGold, activeTrackColor = EmberCopper)
                                )
                            }
                        }
                        GothicPanel(topAccent = EmberCopper, bottomAccent = BellAmethyst, contentPadding = 14.dp) {
                            Column {
                                SectionLabel("${stringResource(R.string.opt_sensitivity)}: ${"%.2f".format(settings.sensitivity)}×")
                                Slider(
                                    value = settings.sensitivity,
                                    onValueChange = { onUpdateSettings(settings.copy(sensitivity = it)) },
                                    valueRange = 0.4f..2.2f,
                                    colors = SliderDefaults.colors(thumbColor = EmberGold, activeTrackColor = EmberCopper)
                                )
                            }
                        }

                        IconToggleRow(
                            icon = Icons.Outlined.ScreenRotation,
                            label = if (hasGyro) "Celowanie żyroskopem" else "Celowanie żyroskopem (Brak żyroskopu w urządzeniu)",
                            checked = hasGyro && settings.gyroEnabled,
                            tag = "toggle_gyro",
                            enabled = hasGyro
                        ) {
                            if (hasGyro) onUpdateSettings(settings.copy(gyroEnabled = it))
                        }

                        if (hasGyro && settings.gyroEnabled) {
                            GothicPanel(topAccent = ShieldCyan, bottomAccent = EmberGold, contentPadding = 14.dp) {
                                Column {
                                    SectionLabel("CZUŁOŚĆ ŻYROSKOPU: ${"%.2f".format(settings.gyroSensitivity)}×")
                                    Slider(
                                        value = settings.gyroSensitivity,
                                        onValueChange = { onUpdateSettings(settings.copy(gyroSensitivity = it)) },
                                        valueRange = 0.35f..2.2f,
                                        colors = SliderDefaults.colors(thumbColor = ShieldCyan, activeTrackColor = EmberGold)
                                    )
                                }
                            }
                        }
                    }

                    2 -> {
                        IconToggleRow(
                            Icons.Outlined.RecordVoiceOver,
                            "${stringResource(R.string.opt_voices)} (napisy zawsze widoczne)",
                            settings.cathedralVoices,
                            "toggle_voices"
                        ) {
                            onUpdateSettings(settings.copy(cathedralVoices = it))
                        }
                        IconToggleRow(
                            Icons.Outlined.RecordVoiceOver,
                            "Narrator (polski głos TTS offline)",
                            settings.narratorEnabled,
                            "toggle_narrator"
                        ) {
                            onUpdateSettings(settings.copy(narratorEnabled = it))
                        }
                        GothicPanel(topAccent = EmberGold, bottomAccent = EmberCopper, contentPadding = 14.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionLabel("${stringResource(R.string.opt_sfx_vol)}: ${(settings.sfxVolume * 100).toInt()}%")
                                Slider(
                                    value = settings.sfxVolume,
                                    onValueChange = { onUpdateSettings(settings.copy(sfxVolume = it)) },
                                    valueRange = 0f..1f,
                                    colors = SliderDefaults.colors(thumbColor = EmberGold, activeTrackColor = EmberCopper)
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Outlined.GraphicEq, contentDescription = null, tint = BellAmethystBright, modifier = Modifier.size(18.dp))
                                    SectionLabel("${stringResource(R.string.opt_drone_vol)}: ${(settings.droneVolume * 100).toInt()}%")
                                }
                                Slider(
                                    value = settings.droneVolume,
                                    onValueChange = { onUpdateSettings(settings.copy(droneVolume = it)) },
                                    valueRange = 0f..1f,
                                    colors = SliderDefaults.colors(thumbColor = BellAmethystBright, activeTrackColor = BellAmethyst)
                                )
                            }
                        }
                    }

                    3 -> {
                        // Ash Altar permanent meta-progression tab
                        GothicPanel(topAccent = BellAmethystBright, bottomAccent = EmberGold, contentPadding = 14.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    SectionLabel("OŁTARZ POPIOŁU")
                                    Text(
                                        text = "Stałe błogosławieństwa dla wszystkich 7 klas. Zdobywaj odłamki za fale, elity i bossy.",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                        color = AshText
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                BadgeChip("✦ ${profile.ashShards}", EmberGold)
                            }
                        }

                        MetaUpgrade.entries.forEach { u ->
                            val rank = profile.metaRank(u)
                            val maxed = rank >= u.maxRank
                            val cost = u.baseCost + rank * u.costStep
                            val canBuy = !maxed && profile.ashShards >= cost
                            val accent = Color(u.accentHex)
                            val frac = rank.toFloat() / u.maxRank.toFloat()

                            GothicPanel(
                                topAccent = if (maxed) EmberGold else accent,
                                bottomAccent = if (canBuy) EmberGold else AshBorder,
                                contentPadding = 12.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = u.title.uppercase(),
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = BoneText
                                            )
                                            Text(
                                                text = "$rank / ${u.maxRank}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = accent
                                            )
                                        }
                                        Text(
                                            text = u.desc,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                            color = AshText
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(3.dp))
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .fillMaxWidth(frac.coerceIn(0f, 1f))
                                                    .background(
                                                        Brush.horizontalGradient(listOf(accent.copy(alpha = 0.7f), accent)),
                                                        RoundedCornerShape(3.dp)
                                                    )
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = {
                                            statusMsg = onPurchaseMeta(u).fold(
                                                onSuccess = { "Ulepszono: ${u.title} (poz. ${rank + 1}/${u.maxRank})." },
                                                onFailure = { it.message ?: "Nie można ulepszyć." }
                                            )
                                        },
                                        enabled = canBuy,
                                        color = if (maxed) {
                                            EmberGold.copy(alpha = 0.18f)
                                        } else if (canBuy) {
                                            accent.copy(alpha = 0.28f)
                                        } else {
                                            ObsidianSurface
                                        },
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (maxed) EmberGold else if (canBuy) accent else AshBorder
                                        ),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .widthIn(min = 82.dp)
                                            .testTag("meta_${u.name.lowercase()}")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 10.dp)
                                        ) {
                                            Text(
                                                text = if (maxed) "MAKS." else "✦ $cost",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = if (maxed) EmberGold else if (canBuy) BoneText else AshText
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Weapon Skins shop (live 3D FPP weapon finish)
                        GothicPanel(topAccent = EmberCopper, bottomAccent = EmberGold, contentPadding = 14.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                SectionLabel("SKÓRKI BRONI (WYGLĄD 3D)")
                                Text(
                                    text = "Odblokuj mroczne wykończenia metalu, kości i krwi dla wszystkich broni w widoku FPP.",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                    color = AshText
                                )
                            }
                        }

                        com.example.ember.model.WeaponSkin.entries.forEach { skin ->
                            val owned = profile.ownsWeaponSkin(skin)
                            val equipped = profile.settings.selectedWeaponSkin == skin.name
                            val canAfford = owned || profile.ashShards >= skin.cost
                            val accent = Color(skin.accentHex)
                            GothicPanel(
                                topAccent = if (equipped) EmberGold else accent,
                                bottomAccent = if (equipped) EmberGold else if (owned) accent else AshBorder,
                                contentPadding = 12.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .background(accent, RoundedCornerShape(6.dp))
                                            .border(1.dp, if (equipped) EmberGold else BoneText.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = skin.title.uppercase(),
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = if (equipped) EmberGold else BoneText
                                        )
                                        Text(
                                            text = skin.description,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                            color = AshText
                                        )
                                    }
                                    Surface(
                                        onClick = {
                                            statusMsg = onPurchaseSkin(skin).fold(
                                                onSuccess = {
                                                    if (owned) "Założono skórkę: ${skin.title}."
                                                    else "Odblokowano i założono: ${skin.title}."
                                                },
                                                onFailure = { it.message ?: "Brak Odłamków." }
                                            )
                                        },
                                        enabled = !equipped && canAfford,
                                        color = when {
                                            equipped -> EmberGold.copy(alpha = 0.22f)
                                            owned -> accent.copy(alpha = 0.22f)
                                            canAfford -> accent.copy(alpha = 0.28f)
                                            else -> ObsidianSurface
                                        },
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (equipped) EmberGold else if (canAfford) accent else AshBorder
                                        ),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .widthIn(min = 92.dp)
                                            .testTag("skin_${skin.name.lowercase()}")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 10.dp)
                                        ) {
                                            Text(
                                                text = when {
                                                    equipped -> "AKTYWNA"
                                                    owned -> "ZAŁÓŻ"
                                                    else -> "✦ ${skin.cost}"
                                                },
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = if (equipped) EmberGold else if (canAfford) BoneText else AshText
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Relic Forge (ForgedRune crafting)
                        GothicPanel(topAccent = ShieldCyan, bottomAccent = BellAmethystBright, contentPadding = 14.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                SectionLabel("KUŹNIA RELIKTÓW (RUNY BRONI)")
                                Text(
                                    text = "Przekuj stałe runy wzmacniające konkretne bronie i ich synergie.",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                    color = AshText
                                )
                            }
                        }

                        com.example.ember.model.ForgedRune.entries.forEach { rune ->
                            val forged = profile.isRuneForged(rune)
                            val canForge = !forged && profile.ashShards >= rune.cost
                            val accent = Color(rune.accentHex)
                            GothicPanel(
                                topAccent = if (forged) EmberGold else accent,
                                bottomAccent = if (canForge) accent else AshBorder,
                                contentPadding = 12.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = rune.title.uppercase(),
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = if (forged) EmberGold else BoneText,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = rune.targetWeapon.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = accent
                                            )
                                        }
                                        Text(
                                            text = rune.bonusDesc,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                            color = AshText
                                        )
                                    }
                                    Surface(
                                        onClick = {
                                            statusMsg = onForgeRune(rune).fold(
                                                onSuccess = { "Przekuto: ${rune.title}." },
                                                onFailure = { it.message ?: "Nie można przekuć runy." }
                                            )
                                        },
                                        enabled = canForge,
                                        color = if (forged) EmberGold.copy(alpha = 0.20f) else if (canForge) accent.copy(alpha = 0.28f) else ObsidianSurface,
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(1.dp, if (forged) EmberGold else if (canForge) accent else AshBorder),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .widthIn(min = 92.dp)
                                            .testTag("rune_${rune.name.lowercase()}")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 10.dp)
                                        ) {
                                            Text(
                                                text = if (forged) "PRZEKUTA" else "✦ ${rune.cost}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = if (forged) EmberGold else if (canForge) BoneText else AshText
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    4 -> {
                        // Overall records banner
                        GothicPanel(topAccent = EmberGold, bottomAccent = BellAmethystBright, contentPadding = 14.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionLabel("KRONIKA REKORDÓW")
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    ProfileMetric("REKORD PB", formatRunTime(profile.bestTimeSec), EmberGold)
                                    ProfileMetric("ZABÓJSTWA", "${profile.bestKills}", BoneText)
                                    ProfileMetric("BOSSY", "${profile.bossesSlain}", ThreatCrimson)
                                    ProfileMetric("SERIA", "×${profile.bestStreak}", BellAmethystBright)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    ProfileMetric("BIEGI", "${profile.totalRuns}", ShieldCyan)
                                    ProfileMetric("ODŁAMKI", "✦ ${profile.ashShards}", EmberGold)
                                }
                            }
                        }

                        // Per-class records, mastery level & progress bars for all 7 classes
                        GothicPanel(topAccent = BellAmethystBright, bottomAccent = EmberCopper, contentPadding = 14.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionLabel("POSTĘP, MISTRZOSTWO I REKORDY KLAS")
                                val maxTime = profile.bestTimeSec.coerceAtLeast(30f)
                                PlayerClass.entries.forEach { pc ->
                                    val best = profile.bestPerClass[pc.name] ?: 0f
                                    val frac = (best / maxTime).coerceIn(0f, 1f)
                                    val masteryLv = profile.masteryLevel(pc)
                                    val masteryXp = profile.masteryXp(pc)
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${pc.displayName}  ·  Poz. ${romanLevel(masteryLv)} ($masteryXp XP)",
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = FontWeight.Medium,
                                                    fontSize = 12.sp
                                                ),
                                                color = BoneText
                                            )
                                            Text(
                                                text = if (best > 0f) formatRunTime(best) else "—",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (best > 0f) Color(pc.colorHex) else AshText
                                            )
                                        }
                                        GothicStatBar("", frac, Color(pc.colorHex))
                                    }
                                }
                            }
                        }

                        // EMBER1. Export / Import card
                        GothicPanel(topAccent = ShieldCyan, bottomAccent = EmberCopper, contentPadding = 14.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SectionLabel("ZAPIS PRZENOŚNY EMBER1.")
                                    BadgeChip("SHA #$checksum", ShieldCyan)
                                }
                                GothicRitualButton(
                                    text = stringResource(R.string.opt_export),
                                    tag = "export_ember1_button",
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    val exported = onExportEmber1()
                                    clipboard.setText(AnnotatedString(exported))
                                    importText = exported
                                    statusMsg = "Skopiowano kod EMBER1. do schowka."
                                }
                                OutlinedTextField(
                                    value = importText,
                                    onValueChange = { importText = it },
                                    label = { Text("EMBER1.<SUMA>.<DANE>", style = MaterialTheme.typography.labelMedium) },
                                    maxLines = 4,
                                    modifier = Modifier.fillMaxWidth().testTag("import_ember1_input")
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    GothicSecondaryButton(
                                        text = stringResource(R.string.opt_import),
                                        accent = EmberCopper,
                                        tag = "import_ember1_button",
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        statusMsg = onImportEmber1(importText).fold(
                                            onSuccess = { "Profil EMBER1. zaimportowany pomyślnie." },
                                            onFailure = { it.message ?: "Błąd importu EMBER1." }
                                        )
                                    }
                                    GothicSecondaryButton(
                                        text = "POPRZEDNI",
                                        accent = BellAmethystBright,
                                        tag = "restore_backup_button",
                                        enabled = hasBackup,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        statusMsg = onRestoreBackup().fold(
                                            onSuccess = { "Przywrócono „Poprzedni profil”." },
                                            onFailure = { it.message ?: "Brak kopii zapasowej." }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (statusMsg.isNotEmpty()) {
                    GothicPanel(topAccent = ShieldCyan, bottomAccent = ShieldCyan, contentPadding = 12.dp, modifier = Modifier.fillMaxWidth()) {
                        Text(statusMsg, style = MaterialTheme.typography.bodyMedium, color = BoneText)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun PresetSummaryCard(
    preset: QualityPreset,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bloomLabel = when {
        preset.bloomPasses <= 0 -> "Prosta poświata"
        preset.bloomPasses <= 2 -> "Rozmycie szybkie"
        preset.bloomPasses == 3 -> "Rozmycie zrównoważone"
        else -> "Rozmycie kinowe"
    }
    val summary = buildString {
        append(if (preset.shadowSize > 0) "Cień ${preset.shadowSize}" else "Bez cienia")
        append(" · Głębia ×${preset.parallaxSteps}")
        append("\n")
        append(bloomLabel)
        append(if (preset.fxaa) " · Wygładzanie" else "")
    }
    GothicPanel(
        topAccent = if (selected) EmberGold else AshBorder,
        bottomAccent = if (selected) EmberCopper else AshBorder,
        contentPadding = 10.dp,
        onClick = onClick,
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = preset.label.uppercase(),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) EmberGold else BoneText
                )
                Text(
                    text = "${(preset.autoScale * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) EmberGold else AshText
                )
            }
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.sp, lineHeight = 14.sp),
                color = if (selected) BoneText.copy(alpha = 0.86f) else AshText
            )
        }
    }
}

@Composable
private fun ProfileMetric(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = color)
        Text(label, style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp), color = AshText)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text = text, style = MaterialTheme.typography.labelLarge, color = EmberGold)
}

@Composable
private fun OptionChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (selected) BellAmethyst.copy(alpha = 0.28f) else ObsidianSurface,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, if (selected) EmberGold else AshBorder),
        modifier = modifier.height(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) EmberGold else BoneText
            )
        }
    }
}

@Composable
private fun IconToggleRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    tag: String,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, if (checked && enabled) BellAmethyst.copy(alpha = 0.55f) else AshBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked && enabled) EmberGold else AshText,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) BoneText else AshText,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(tag),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = AbyssVoid,
                    checkedTrackColor = EmberCopper
                )
            )
        }
    }
}
