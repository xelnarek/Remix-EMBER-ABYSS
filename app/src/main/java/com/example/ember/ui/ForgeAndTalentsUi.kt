package com.example.ember.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ember.model.ClassTalent
import com.example.ember.model.ForgedRune
import com.example.ember.model.MetaUpgrade
import com.example.ember.model.PlayerClass
import com.example.ember.model.UserProfile
import com.example.ember.model.WeaponSkin
import com.example.ember.model.costForRank
import com.example.ember.model.statPreviewLine
import com.example.ui.theme.AshBorder
import com.example.ui.theme.AshText
import com.example.ui.theme.BellAmethystBright
import com.example.ui.theme.BoneText
import com.example.ui.theme.EmberCopper
import com.example.ui.theme.EmberGold
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ShieldCyan
import com.example.ui.theme.ThreatCrimson

@Composable
fun ForgeAltarSection(
    profile: UserProfile,
    onPurchaseMeta: (MetaUpgrade) -> Result<Unit>,
    onRespecMeta: () -> Result<Unit>,
    onUnlockTalent: (ClassTalent) -> Result<Unit>,
    onToggleTalent: (ClassTalent) -> Result<Unit>,
    onForgeRune: (ForgedRune) -> Result<Unit>,
    onPurchaseSkin: (WeaponSkin) -> Result<Unit>,
    onStatusMessage: (String) -> Unit
) {
    var subTab by remember { mutableIntStateOf(0) }
    var selectedTalentClass by remember { mutableStateOf(profile.settings.selectedClass) }

    val subTabLabels = listOf(
        stringResource(R.string.altar_tab_blessings),
        stringResource(R.string.altar_tab_talents),
        stringResource(R.string.altar_tab_relics)
    )

    // Header Card with Ash Shards + 100% Respec CTA when points invested
    val investedTotal = profile.totalInvestedMetaShards()
    GothicPanel(topAccent = BellAmethystBright, bottomAccent = EmberGold, contentPadding = 12.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "OŁTARZ POPIOŁU I KUŹNIA",
                        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold),
                        color = EmberGold
                    )
                    Text(
                        text = "Stałe błogosławieństwa, talenty 7 klas oraz relikty i skórki broni.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                        color = AshText
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                BadgeChip("✦ ${profile.ashShards}", EmberGold)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                subTabLabels.forEachIndexed { idx, label ->
                    val sel = subTab == idx
                    Surface(
                        onClick = { subTab = idx },
                        color = if (sel) EmberCopper.copy(alpha = 0.28f) else ObsidianSurface,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, if (sel) EmberGold else AshBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("altar_subtab_$idx")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                            Text(
                                text = label.uppercase(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (sel) EmberGold else BoneText.copy(alpha = 0.80f)
                            )
                        }
                    }
                }
            }
        }
    }

    when (subTab) {
        0 -> {
            // Respec Bar (100% shard refund for meta upgrades)
            GothicPanel(topAccent = ShieldCyan, bottomAccent = BellAmethystBright, contentPadding = 10.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ZWROT BŁOGOSŁAWIEŃSTW (100%)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = ShieldCyan
                        )
                        Text(
                            text = if (investedTotal > 0) {
                                "Zainwestowano ✦ $investedTotal · reset zwraca wszystkie Odłamki bez kary."
                            } else {
                                "Brak zainwestowanych rang do zwrotu."
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.sp),
                            color = AshText
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        onClick = {
                            onStatusMessage(
                                onRespecMeta().fold(
                                    onSuccess = { "Zwrócono wszystkie Odłamki Popiołu ($investedTotal ✦)." },
                                    onFailure = { it.message ?: "Brak rang do zwrotu." }
                                )
                            )
                        },
                        enabled = investedTotal > 0,
                        color = if (investedTotal > 0) ShieldCyan.copy(alpha = 0.22f) else ObsidianSurface,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, if (investedTotal > 0) ShieldCyan else AshBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .widthIn(min = 108.dp)
                            .testTag("altar_respec_button")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                            Text(
                                text = stringResource(R.string.altar_respec).uppercase(),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                                color = if (investedTotal > 0) ShieldCyan else AshText
                            )
                        }
                    }
                }
            }

            MetaUpgrade.entries.forEach { u ->
                val rank = profile.metaRank(u)
                val maxed = rank >= u.maxRank
                val cost = u.costForRank(rank)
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
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.5.sp),
                                color = AshText
                            )
                            val (beforeStat, afterStat) = u.statPreviewLine(rank)
                            Text(
                                text = if (maxed) "Aktualnie: $beforeStat (MAKS.)" else "$beforeStat  →  $afterStat",
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = if (maxed) EmberGold else ShieldCyan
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
                                onStatusMessage(
                                    onPurchaseMeta(u).fold(
                                        onSuccess = { "Ulepszono: ${u.title} (poz. ${rank + 1}/${u.maxRank})." },
                                        onFailure = { it.message ?: "Nie można ulepszyć." }
                                    )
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
        }

        1 -> {
            // Class Talents sub-tab: 7 classes x 3 talents (max 2 active per class)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PlayerClass.entries.forEach { pc ->
                    val sel = selectedTalentClass == pc
                    val cCol = Color(pc.colorHex)
                    val equippedCount = profile.equippedTalentsFor(pc).size
                    Surface(
                        onClick = { selectedTalentClass = pc },
                        color = if (sel) cCol.copy(alpha = 0.24f) else ObsidianSurface,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.2.dp, if (sel) cCol else AshBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("talent_class_${pc.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = pc.displayName,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (sel) cCol else BoneText
                            )
                            Text(
                                text = "Poz. ${profile.masteryLevel(pc)} · $equippedCount/${ClassTalent.MAX_EQUIPPED_PER_CLASS}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                color = AshText
                            )
                        }
                    }
                }
            }

            val masteryLv = profile.masteryLevel(selectedTalentClass)
            val equippedList = profile.equippedTalentsFor(selectedTalentClass)
            val classTalents = ClassTalent.forClass(selectedTalentClass)

            GothicPanel(
                topAccent = Color(selectedTalentClass.colorHex),
                bottomAccent = BellAmethystBright,
                contentPadding = 10.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selectedTalentClass.displayName.uppercase()} · MISTRZOSTWO $masteryLv",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(selectedTalentClass.colorHex)
                    )
                    BadgeChip(
                        "AKTYWNE: ${equippedList.size}/${ClassTalent.MAX_EQUIPPED_PER_CLASS}",
                        if (equippedList.size == ClassTalent.MAX_EQUIPPED_PER_CLASS) EmberGold else ShieldCyan
                    )
                }
            }

            classTalents.forEach { talent ->
                val unlocked = profile.isTalentUnlocked(talent)
                val equipped = profile.isTalentEquipped(talent)
                val masteryOk = masteryLv >= talent.requiredMastery
                val canUnlock = !unlocked && masteryOk && profile.ashShards >= talent.cost
                val canEquip = unlocked && (equipped || equippedList.size < ClassTalent.MAX_EQUIPPED_PER_CLASS)
                val branchCol = Color(talent.branch.accentHex)

                GothicPanel(
                    topAccent = if (equipped) EmberGold else branchCol,
                    bottomAccent = if (unlocked) branchCol else AshBorder,
                    contentPadding = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BadgeChip(talent.branch.title.uppercase(), branchCol)
                                if (!unlocked) {
                                    BadgeChip(
                                        "MISTRZ. ${talent.requiredMastery}",
                                        if (masteryOk) ShieldCyan else ThreatCrimson
                                    )
                                }
                            }
                            Text(
                                text = talent.title.uppercase(),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (equipped) EmberGold else BoneText
                            )
                            Text(
                                text = talent.desc,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.5.sp),
                                color = AshText
                            )
                        }

                        Surface(
                            onClick = {
                                val res = if (!unlocked) onUnlockTalent(talent) else onToggleTalent(talent)
                                onStatusMessage(
                                    res.fold(
                                        onSuccess = {
                                            when {
                                                !unlocked -> "Odblokowano i założono: ${talent.title}."
                                                equipped -> "Zdjęto talent: ${talent.title}."
                                                else -> "Założono talent: ${talent.title}."
                                            }
                                        },
                                        onFailure = { it.message ?: "Nie można zmienić talentu." }
                                    )
                                )
                            },
                            enabled = if (!unlocked) canUnlock else canEquip,
                            color = when {
                                equipped -> EmberGold.copy(alpha = 0.22f)
                                unlocked && canEquip -> branchCol.copy(alpha = 0.24f)
                                canUnlock -> branchCol.copy(alpha = 0.28f)
                                else -> ObsidianSurface
                            },
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(
                                1.dp,
                                when {
                                    equipped -> EmberGold
                                    canUnlock || canEquip -> branchCol
                                    else -> AshBorder
                                }
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .widthIn(min = 92.dp)
                                .testTag("talent_${talent.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                Text(
                                    text = when {
                                        equipped -> "AKTYWNY"
                                        unlocked && canEquip -> "ZAŁÓŻ"
                                        unlocked -> "LIMIT 2/2"
                                        !masteryOk -> "POZ. ${talent.requiredMastery}"
                                        else -> "✦ ${talent.cost}"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = when {
                                        equipped -> EmberGold
                                        canUnlock || canEquip -> BoneText
                                        else -> AshText
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        else -> {
            // Weapon Skins + Forged Relics sub-tab
            GothicPanel(topAccent = EmberCopper, bottomAccent = EmberGold, contentPadding = 12.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "SKÓRKI BRONI (WYGLĄD 3D)",
                        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold),
                        color = EmberGold
                    )
                    Text(
                        text = "Odblokuj mroczne wykończenia metalu, kości i krwi dla wszystkich broni w widoku FPP.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                        color = AshText
                    )
                }
            }

            WeaponSkin.entries.forEach { skin ->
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
                                onStatusMessage(
                                    onPurchaseSkin(skin).fold(
                                        onSuccess = {
                                            if (owned) "Założono skórkę: ${skin.title}."
                                            else "Odblokowano i założono: ${skin.title}."
                                        },
                                        onFailure = { it.message ?: "Brak Odłamków." }
                                    )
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
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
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

            GothicPanel(topAccent = ShieldCyan, bottomAccent = BellAmethystBright, contentPadding = 12.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "KUŹNIA RELIKTÓW (RUNY BRONI)",
                        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold),
                        color = ShieldCyan
                    )
                    Text(
                        text = "Przekuj stałe runy wzmacniające konkretne bronie i ich synergie.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                        color = AshText
                    )
                }
            }

            ForgedRune.entries.forEach { rune ->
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
                                onStatusMessage(
                                    onForgeRune(rune).fold(
                                        onSuccess = { "Przekuto: ${rune.title}." },
                                        onFailure = { it.message ?: "Nie można przekuć runy." }
                                    )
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
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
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
    }
}
