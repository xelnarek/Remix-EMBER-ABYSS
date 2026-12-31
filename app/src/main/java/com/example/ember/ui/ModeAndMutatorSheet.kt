package com.example.ember.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ember.model.DailyChallengeGenerator
import com.example.ember.model.GameModeType
import com.example.ember.model.RunModifier
import com.example.ember.model.UserProfile
import com.example.ui.theme.AshBorder
import com.example.ui.theme.AshText
import com.example.ui.theme.BellAmethystBright
import com.example.ui.theme.BoneText
import com.example.ui.theme.EmberCopper
import com.example.ui.theme.EmberGold
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ShieldCyan
import com.example.ui.theme.ThreatCrimson

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModeAndMutatorSection(
    profile: UserProfile,
    onSelectModeType: (GameModeType) -> Unit,
    onToggleRunModifier: (RunModifier) -> Unit
) {
    val settings = profile.settings
    val activeMode = settings.effectiveModeType()
    val daily = remember {
        DailyChallengeGenerator.forEpochDay(DailyChallengeGenerator.currentEpochDay())
    }
    val activeMods = settings.activeRunModifiers.mapNotNull { name ->
        RunModifier.entries.firstOrNull { it.name == name }
    }
    val shardBonusPct = RunModifier.totalShardBonusPct(settings.activeRunModifiers)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "TRYB ROZGRYWKI",
            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold),
            color = EmberGold
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GameModeType.entries.forEach { mode ->
                val sel = activeMode == mode
                val mCol = Color(mode.accentHex)
                Surface(
                    onClick = { onSelectModeType(mode) },
                    color = if (sel) mCol.copy(alpha = 0.24f) else ObsidianGlass,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(if (sel) 1.5.dp else 1.dp, if (sel) mCol else AshBorder),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(if (mode == GameModeType.ENDLESS) "toggle_endless_mode" else "mode_${mode.name.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = mode.title.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (sel) mCol else BoneText,
                            maxLines = 1
                        )
                        Text(
                            text = mode.subtitle,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                            color = if (sel) BoneText.copy(alpha = 0.88f) else AshText,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Mode-specific context summary card
        when (activeMode) {
            GameModeType.DAILY_GAUNTLET -> {
                val clearedToday = profile.dailyCompletedDay == daily.epochDay
                GothicPanel(topAccent = ShieldCyan, bottomAccent = EmberGold, contentPadding = 10.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PRÓBA DNIA · SEED #${daily.seed % 100000}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = ShieldCyan
                            )
                            if (clearedToday) {
                                BadgeChip("UKOŃCZONO · ${profile.dailyBestScore} PKT", EmberGold)
                            } else {
                                BadgeChip("+40% ✦ NAGRODA", EmberGold)
                            }
                        }
                        Text(
                            text = "Arena: ${daily.arena.label} · Klasa dnia: ${daily.featuredClass.displayName} · Mutatory: ${daily.modifiers.joinToString(" + ") { it.title }}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.sp),
                            color = BoneText.copy(alpha = 0.88f)
                        )
                    }
                }
            }

            GameModeType.BOSS_RUSH -> {
                GothicPanel(topAccent = ThreatCrimson, bottomAccent = EmberGold, contentPadding = 10.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SĄD BOSSÓW · 6 ARCYWROGÓW Z RZĘDU",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = ThreatCrimson
                            )
                            Text(
                                text = "Każdy pokonany boss daje wybór wzmocnienia i przywraca tarczę oraz poczytalność.",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.sp),
                                color = AshText
                            )
                        }
                        if (profile.bossRushBestSec > 0f) {
                            Spacer(modifier = Modifier.width(8.dp))
                            BadgeChip("REKORD ${formatRunTime(profile.bossRushBestSec)}", EmberGold)
                        }
                    }
                }
            }

            GameModeType.TRAINING_FORGE -> {
                GothicPanel(topAccent = EmberCopper, bottomAccent = ShieldCyan, contentPadding = 10.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "KUŹNIA PRÓB · POLIGON BEZ ŚMIERCI",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = EmberCopper
                        )
                        Text(
                            text = "Nieśmiertelność (tarcza >= 1), skrócone odnowienia 2.2× i szybki test broni, mutatorów oraz talentów.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.sp),
                            color = AshText
                        )
                    }
                }
            }

            GameModeType.ENDLESS -> {
                GothicPanel(topAccent = BellAmethystBright, bottomAccent = EmberGold, contentPadding = 10.dp) {
                    Text(
                        text = "Nieskończone fale o rosnącej skali. Idealne do bicia rekordu czasu i zbierania Odłamków Popiołu.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.sp),
                        color = AshText
                    )
                }
            }

            GameModeType.CAMPAIGN -> Unit
        }

        // Stackable Run Mutators
        val mutatorsLockedByMode = activeMode == GameModeType.DAILY_GAUNTLET
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "MUTATORY RUNU (${activeMods.size}/${RunModifier.entries.size})",
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold),
                color = BellAmethystBright
            )
            BadgeChip(
                text = when {
                    mutatorsLockedByMode -> "USTAWIANE PRZEZ PRÓBĘ DNIA"
                    shardBonusPct > 0 -> "+$shardBonusPct% ✦ ODŁAMKÓW"
                    else -> "+0% BONUS"
                },
                accent = if (shardBonusPct > 0 && !mutatorsLockedByMode) EmberGold else AshText
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RunModifier.entries.forEach { mod ->
                val enabled = !mutatorsLockedByMode && settings.activeRunModifiers.contains(mod.name)
                val accent = Color(mod.colorHex)
                Surface(
                    onClick = { if (!mutatorsLockedByMode) onToggleRunModifier(mod) },
                    enabled = !mutatorsLockedByMode,
                    color = if (enabled) accent.copy(alpha = 0.22f) else ObsidianSurface,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(
                        if (enabled) 1.4.dp else 0.9.dp,
                        if (enabled) accent else AshBorder.copy(alpha = if (mutatorsLockedByMode) 0.45f else 0.85f)
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("mutator_${mod.name.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = mod.title.uppercase(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (enabled) accent else BoneText.copy(alpha = if (mutatorsLockedByMode) 0.45f else 0.86f),
                                maxLines = 1
                            )
                            Text(
                                text = "+${mod.shardBonusPct}% ✦",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (enabled) EmberGold else AshText
                            )
                        }
                        Text(
                            text = mod.desc,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.2.sp),
                            color = if (enabled) BoneText.copy(alpha = 0.84f) else AshText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
