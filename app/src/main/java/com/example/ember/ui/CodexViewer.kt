package com.example.ember.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Pets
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ember.game.GameInput
import com.example.ember.model.Artifact
import com.example.ember.model.EnemyKind
import com.example.ember.model.LoreChapter
import com.example.ember.model.UserProfile
import com.example.ember.model.materialArchetype
import com.example.ember.model.threatStars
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
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun Codex3DOverlay(
    selectedKind: EnemyKind,
    profile: UserProfile,
    input: GameInput,
    onSelectKind: (EnemyKind) -> Unit,
    onBack: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) }
    var selectedArtifact by remember { mutableStateOf(Artifact.BASALT_HEART) }
    var selectedLore by remember { mutableStateOf(LoreChapter.ECLIPSE_OVER_CATHEDRAL) }

    val backdropAlpha = if (activeTab == 0) 0f else 0.86f

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssVoid.copy(alpha = backdropAlpha))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val isWide = maxWidth > maxHeight && maxWidth >= 560.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Persistent Top Bar with Back, Title & 3 Codex Sections
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .background(ObsidianGlass, RoundedCornerShape(6.dp))
                        .border(1.dp, EmberGold.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .testTag("codex_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = EmberGold
                    )
                }

                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = stringResource(R.string.codex_title),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = if (isWide) 18.sp else 20.sp,
                            letterSpacing = 1.8.sp
                        ),
                        color = EmberGold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isWide) {
                        Text(
                            text = stringResource(R.string.codex_subtitle),
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                            color = BellAmethystBright.copy(alpha = 0.88f),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                val tabDefs = listOf(
                    Triple("BYTY (${EnemyKind.entries.size})", Icons.Outlined.Pets, BellAmethystBright),
                    Triple("ARTEFAKTY (${Artifact.entries.size})", Icons.Outlined.AutoAwesome, EmberGold),
                    Triple("KRONIKI (${LoreChapter.entries.size})", Icons.AutoMirrored.Outlined.MenuBook, ShieldCyan)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabDefs.forEachIndexed { idx, (label, icon, accent) ->
                        val selected = activeTab == idx
                        Surface(
                            onClick = { activeTab = idx },
                            color = if (selected) accent.copy(alpha = 0.24f) else ObsidianGlass,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) accent else AshBorder
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("codex_tab_$idx")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = if (isWide) 10.dp else 8.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (selected) accent else AshText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = if (isWide) 10.5.sp else 9.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) BoneText else AshText,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // Active Codex Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (activeTab) {
                    0 -> EntitiesBestiaryView(
                        isWide = isWide,
                        selectedKind = selectedKind,
                        profile = profile,
                        input = input,
                        onSelectKind = onSelectKind
                    )
                    1 -> ArtifactsReliquaryView(
                        isWide = isWide,
                        selected = selectedArtifact,
                        profile = profile,
                        onSelect = { selectedArtifact = it }
                    )
                    else -> ChroniclesLoreView(
                        isWide = isWide,
                        selected = selectedLore,
                        onSelect = { selectedLore = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun EntitiesBestiaryView(
    isWide: Boolean,
    selectedKind: EnemyKind,
    profile: UserProfile,
    input: GameInput,
    onSelectKind: (EnemyKind) -> Unit
) {
    var filterIdx by remember { mutableIntStateOf(0) }
    val filteredEntries = remember(filterIdx) {
        when (filterIdx) {
            1 -> EnemyKind.entries.filter { !it.isMiniBoss && !it.isBoss }
            2 -> EnemyKind.entries.filter { it.isMiniBoss }
            3 -> EnemyKind.entries.filter { it.isBoss }
            else -> EnemyKind.entries.toList()
        }
    }
    val topAccent = when {
        selectedKind.isBoss -> ThreatCrimson
        selectedKind.isMiniBoss -> EmberGold
        else -> BellAmethystBright
    }
    val bottomAccent = when {
        selectedKind.isBoss -> EmberGold
        selectedKind.isMiniBoss -> ThreatCrimson
        else -> EmberCopper
    }

    val pedestalStage: @Composable (Modifier) -> Unit = { mod ->
        Box(
            modifier = mod.pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    input.codexDragYaw += dragAmount.x
                    input.codexDragPitch += dragAmount.y
                }
            }
        ) {
            // Subtle bottom-left floating entity badge over the unobstructed 3D model viewport
            Surface(
                color = ObsidianGlass.copy(alpha = 0.78f),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, topAccent.copy(alpha = 0.55f)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedKind.title.uppercase(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = topAccent,
                            maxLines = 1,
                            softWrap = false
                        )
                        BadgeChip(selectedKind.categoryLabel, topAccent)
                    }
                    Text(
                        text = stringResource(R.string.codex_hint),
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp),
                        color = AshText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }

    val dossierPanel: @Composable (Modifier) -> Unit = { mod ->
        GothicPanel(
            topAccent = topAccent,
            bottomAccent = bottomAccent,
            contentPadding = 12.dp,
            modifier = mod
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                // Category filter chips over all bestiary entries
                val regularCount = EnemyKind.entries.count { !it.isMiniBoss && !it.isBoss }
                val miniBossCount = EnemyKind.entries.count { it.isMiniBoss }
                val bossCount = EnemyKind.entries.count { it.isBoss }
                val filterLabels = listOf(
                    "WSZYSCY (${EnemyKind.entries.size})",
                    "ZWYKLI ($regularCount)",
                    "MINI-BOSSY ($miniBossCount)",
                    "BOSSY ($bossCount)"
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filterLabels.size) { idx ->
                        val active = filterIdx == idx
                        Surface(
                            onClick = {
                                filterIdx = idx
                                val first = when (idx) {
                                    1 -> EnemyKind.entries.first { !it.isMiniBoss && !it.isBoss }
                                    2 -> EnemyKind.entries.first { it.isMiniBoss }
                                    3 -> EnemyKind.entries.first { it.isBoss }
                                    else -> selectedKind
                                }
                                if (!when (idx) {
                                        1 -> !selectedKind.isMiniBoss && !selectedKind.isBoss
                                        2 -> selectedKind.isMiniBoss
                                        3 -> selectedKind.isBoss
                                        else -> true
                                    }
                                ) {
                                    onSelectKind(first)
                                }
                            },
                            color = if (active) EmberGold.copy(alpha = 0.22f) else ObsidianSurface,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (active) EmberGold else AshBorder),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("codex_filter_$idx")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Text(
                                    text = filterLabels[idx],
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 10.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (active) EmberGold else AshText,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredEntries) { k ->
                        val sel = k == selectedKind
                        val borderCol = when {
                            sel && k.isBoss -> ThreatCrimson
                            sel -> EmberGold
                            k.isBoss -> ThreatCrimson.copy(alpha = 0.55f)
                            k.isMiniBoss -> EmberCopper.copy(alpha = 0.60f)
                            else -> AshBorder
                        }
                        Surface(
                            onClick = { onSelectKind(k) },
                            color = if (sel) {
                                when {
                                    k.isBoss -> ThreatCrimson.copy(alpha = 0.28f)
                                    k.isMiniBoss -> EmberCopper.copy(alpha = 0.28f)
                                    else -> BellAmethyst.copy(alpha = 0.28f)
                                }
                            } else {
                                ObsidianSurface
                            },
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, borderCol),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("codex_${k.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                val prefix = when {
                                    k.isBoss -> "★ "
                                    k.isMiniBoss -> "◈ "
                                    else -> ""
                                }
                                Text(
                                    text = "$prefix${k.title.uppercase()}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = when {
                                        sel -> EmberGold
                                        k.isBoss -> ThreatCrimson
                                        k.isMiniBoss -> EmberCopper
                                        else -> BoneText
                                    },
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                GothicDivider(color = topAccent)

                // Scrollable Cosmic-Horror Entity Monograph
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (selectedKind.isBoss || selectedKind.isMiniBoss) {
                            EmberArtImage(
                                resId = if (selectedKind.isBoss) EmberArt.bossLeviathan else EmberArt.introEclipse,
                                contentDescription = selectedKind.subtitle,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .border(1.dp, topAccent.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = selectedKind.loreClassification,
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp),
                                color = topAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = selectedKind.subtitle,
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp),
                                color = BoneText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                BadgeChip("HP ${selectedKind.baseHp.toInt()}", ThreatCrimson)
                                BadgeChip("TEMPO ${selectedKind.speed}", EmberGold)
                                val stars = selectedKind.threatStars.coerceIn(1, 5)
                                BadgeChip("GROZA ${"★".repeat(stars)}", ThreatCrimson)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                BadgeChip(selectedKind.sizeClassLabel, ShieldCyan)
                                BadgeChip(selectedKind.attackFormLabel, BellAmethystBright)
                            }
                            if (selectedKind.materialArchetype.isNotBlank()) {
                                Text(
                                    text = "Struktura: ${selectedKind.materialArchetype}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp),
                                    color = BoneText.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Eldritch Epigraph + Cosmic-Horror Lore
                    Surface(
                        color = AbyssVoid.copy(alpha = 0.68f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, topAccent.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = selectedKind.omenQuote,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontStyle = FontStyle.Italic,
                                    fontSize = 11.sp
                                ),
                                color = EmberGold.copy(alpha = 0.92f)
                            )
                            Text(
                                text = selectedKind.loreText,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp
                                ),
                                color = BoneText.copy(alpha = 0.92f)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "WZORZEC ATAKU",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                            color = ThreatCrimson
                        )
                        Text(
                            text = selectedKind.threatDesc,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                            color = AshText
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "KONTRA I SŁABOŚĆ",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                            color = ShieldCyan
                        )
                        Text(
                            text = selectedKind.counterDesc,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                            color = ShieldCyan.copy(alpha = 0.94f)
                        )
                    }

                    val bKills = profile.bestiaryCount(selectedKind)
                    val bTier = profile.bestiaryTier(selectedKind)
                    val bNext = profile.bestiaryNextTarget(selectedKind)
                    val bFrac = if (bTier >= 3) 1f else (bKills.toFloat() / bNext.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val bBadge = when (bTier) {
                        1 -> "PRÓG I"
                        2 -> "PRÓG II"
                        3 -> "PRÓG III · MAKS."
                        else -> "NIEODKRYTY"
                    }
                    Surface(
                        color = ObsidianSurface,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, if (bTier > 0) EmberGold.copy(alpha = 0.72f) else AshBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "BESTIARIUSZ · $bKills / $bNext",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (bTier > 0) EmberGold else BoneText
                                )
                                BadgeChip(bBadge, if (bTier > 0) EmberGold else AshText)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(3.dp))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(bFrac)
                                        .background(
                                            Brush.horizontalGradient(listOf(ThreatCrimson, EmberCopper, EmberGold)),
                                            RoundedCornerShape(3.dp)
                                        )
                                )
                            }
                            Text(
                                text = selectedKind.bestiaryBonusLabel(bTier),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                color = if (bTier > 0) EmberGold else AshText
                            )
                        }
                    }
                }
            }
        }
    }

    if (isWide) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            pedestalStage(
                Modifier
                    .weight(0.42f)
                    .fillMaxHeight()
            )
            dossierPanel(
                Modifier
                    .weight(0.58f)
                    .fillMaxHeight()
            )
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            pedestalStage(
                Modifier
                    .weight(0.35f)
                    .fillMaxWidth()
            )
            dossierPanel(
                Modifier
                    .weight(0.65f)
                    .fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ArtifactsReliquaryView(
    isWide: Boolean,
    selected: Artifact,
    profile: UserProfile,
    onSelect: (Artifact) -> Unit
) {
    val discoveredCount = Artifact.entries.count { profile.isArtifactDiscovered(it) }

    val detailCard: @Composable (Modifier) -> Unit = { mod ->
        val accent = Color(selected.accentHex)
        val isFound = profile.isArtifactDiscovered(selected)
        GothicPanel(
            topAccent = accent,
            bottomAccent = EmberGold,
            contentPadding = 14.dp,
            modifier = mod
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArtifactSigilEmblem(
                        artifact = selected,
                        modifier = Modifier
                            .size(62.dp)
                            .background(AbyssVoid.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                            .border(1.5.dp, accent.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selected.archiveCode,
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            BadgeChip(
                                text = if (isFound) "ODKRYTO" else "ARCHIWUM ($discoveredCount/${Artifact.entries.size})",
                                accent = if (isFound) ShieldCyan else EmberGold
                            )
                        }
                        Text(
                            text = selected.title.uppercase(),
                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 19.sp, letterSpacing = 1.4.sp),
                            color = BoneText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Źródło: ${selected.originSource}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.5.sp),
                            color = AshText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Mechanical Effect Banner
                Surface(
                    color = accent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.2.dp, accent.copy(alpha = 0.72f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "MOC RELIKTU",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                            color = accent
                        )
                        Text(
                            text = selected.desc,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp),
                            color = BoneText
                        )
                    }
                }

                // Cosmic-Horror Lore Monograph
                Surface(
                    color = AbyssVoid.copy(alpha = 0.68f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, AshBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = selected.omenQuote,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontStyle = FontStyle.Italic,
                                fontSize = 11.5.sp
                            ),
                            color = EmberGold
                        )
                        Text(
                            text = selected.loreText,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp
                            ),
                            color = BoneText.copy(alpha = 0.92f)
                        )
                    }
                }

                // Synergy & Build Insight
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, ShieldCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "RYTUAŁ I SYNERGIA",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                            color = ShieldCyan
                        )
                        Text(
                            text = selected.synergyHint,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                            color = BoneText.copy(alpha = 0.90f)
                        )
                    }
                }
            }
        }
    }

    if (isWide) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GothicPanel(
                topAccent = EmberGold,
                bottomAccent = BellAmethystBright,
                contentPadding = 10.dp,
                modifier = Modifier
                    .weight(0.39f)
                    .fillMaxHeight()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "RELIKWIARZ OTCHŁANI",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmberGold
                        )
                        BadgeChip("$discoveredCount/${Artifact.entries.size}", ShieldCyan)
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(Artifact.entries) { art ->
                            val isSel = art == selected
                            val acc = Color(art.accentHex)
                            val found = profile.isArtifactDiscovered(art)
                            Surface(
                                onClick = { onSelect(art) },
                                color = if (isSel) acc.copy(alpha = 0.20f) else ObsidianSurface,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(
                                    width = if (isSel) 1.5.dp else 1.dp,
                                    color = if (isSel) acc else AshBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("codex_artifact_${art.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ArtifactSigilEmblem(
                                        artifact = art,
                                        modifier = Modifier.size(30.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = art.title,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (isSel) acc else BoneText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = art.archiveCode,
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 8.5.sp),
                                            color = AshText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (found) {
                                        BadgeChip("✓", ShieldCyan)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            detailCard(
                Modifier
                    .weight(0.61f)
                    .fillMaxHeight()
            )
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(Artifact.entries) { art ->
                    val isSel = art == selected
                    val acc = Color(art.accentHex)
                    Surface(
                        onClick = { onSelect(art) },
                        color = if (isSel) acc.copy(alpha = 0.24f) else ObsidianSurface,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, if (isSel) acc else AshBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("codex_artifact_${art.name.lowercase()}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            ArtifactSigilEmblem(artifact = art, modifier = Modifier.size(20.dp))
                            Text(
                                text = art.title.uppercase(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 10.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSel) acc else BoneText,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
            detailCard(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ChroniclesLoreView(
    isWide: Boolean,
    selected: LoreChapter,
    onSelect: (LoreChapter) -> Unit
) {
    val plateRes = when (selected.artPlateOrdinal) {
        1 -> EmberArt.arenaCathedral
        2 -> EmberArt.bossLeviathan
        3 -> EmberArt.menuAltar
        else -> EmberArt.introEclipse
    }

    val chapterReader: @Composable (Modifier) -> Unit = { mod ->
        val accent = Color(selected.accentHex)
        GothicPanel(
            topAccent = accent,
            bottomAccent = EmberGold,
            contentPadding = 14.dp,
            modifier = mod
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Cosmic-Horror Illustrated Plate Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isWide) 104.dp else 118.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                ) {
                    EmberArtImage(
                        resId = plateRes,
                        contentDescription = selected.title,
                        alpha = 0.72f,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        AbyssVoid.copy(alpha = 0.25f),
                                        AbyssVoid.copy(alpha = 0.92f)
                                    )
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .background(ObsidianGlass, RoundedCornerShape(6.dp))
                                .border(1.2.dp, EmberGold, RoundedCornerShape(6.dp))
                        ) {
                            Text(
                                text = selected.romanNumeral,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = EmberGold
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selected.classification,
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp),
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = selected.title.uppercase(),
                                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 18.sp, letterSpacing = 1.5.sp),
                                color = BoneText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Scripture Epigraph
                Text(
                    text = selected.epigraph,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontStyle = FontStyle.Italic,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    ),
                    color = EmberGold.copy(alpha = 0.95f)
                )

                GothicDivider(color = accent)

                // World Lore Narrative
                Text(
                    text = selected.chronicle,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 13.sp,
                        lineHeight = 19.5.sp
                    ),
                    color = BoneText.copy(alpha = 0.94f)
                )

                // Chronicler's Tactical Field Note
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "NOTATKA KRONIKARZA PROGU",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                            color = accent
                        )
                        Text(
                            text = selected.fieldNote,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp, lineHeight = 16.5.sp),
                            color = AshText
                        )
                    }
                }
            }
        }
    }

    if (isWide) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GothicPanel(
                topAccent = ShieldCyan,
                bottomAccent = BellAmethystBright,
                contentPadding = 10.dp,
                modifier = Modifier
                    .weight(0.38f)
                    .fillMaxHeight()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "KSIĘGI KATEDRY",
                        style = MaterialTheme.typography.labelLarge,
                        color = ShieldCyan
                    )
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(LoreChapter.entries) { ch ->
                            val isSel = ch == selected
                            val acc = Color(ch.accentHex)
                            Surface(
                                onClick = { onSelect(ch) },
                                color = if (isSel) acc.copy(alpha = 0.20f) else ObsidianSurface,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(
                                    width = if (isSel) 1.5.dp else 1.dp,
                                    color = if (isSel) acc else AshBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("codex_lore_${ch.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .background(AbyssVoid, RoundedCornerShape(4.dp))
                                            .border(1.dp, acc.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                                    ) {
                                        Text(
                                            text = ch.romanNumeral,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = acc
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ch.title,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (isSel) acc else BoneText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = ch.classification,
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 8.5.sp),
                                            color = AshText,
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

            chapterReader(
                Modifier
                    .weight(0.62f)
                    .fillMaxHeight()
            )
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(LoreChapter.entries) { ch ->
                    val isSel = ch == selected
                    val acc = Color(ch.accentHex)
                    Surface(
                        onClick = { onSelect(ch) },
                        color = if (isSel) acc.copy(alpha = 0.24f) else ObsidianSurface,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, if (isSel) acc else AshBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("codex_lore_${ch.name.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Text(
                                text = "${ch.romanNumeral}. ${ch.title.uppercase()}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 10.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSel) acc else BoneText,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
            chapterReader(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        }
    }
}

/** Procedural cosmic-horror geometric vector emblem unique to each of the 12 Artifacts. */
@Composable
private fun ArtifactSigilEmblem(
    artifact: Artifact,
    modifier: Modifier = Modifier
) {
    val accent = Color(artifact.accentHex)
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val r = size.minDimension * 0.44f
        val strokeThin = (r * 0.14f).coerceAtLeast(1.2f)

        // Ambient halo
        drawCircle(
            brush = Brush.radialGradient(
                listOf(accent.copy(alpha = 0.34f), Color.Transparent),
                center = Offset(cx, cy),
                radius = r * 1.15f
            ),
            radius = r * 1.15f,
            center = Offset(cx, cy)
        )

        when (artifact) {
            Artifact.BASALT_HEART -> {
                val p = Path().apply {
                    moveTo(cx, cy - r * 0.85f)
                    lineTo(cx + r * 0.72f, cy - r * 0.12f)
                    lineTo(cx + r * 0.36f, cy + r * 0.78f)
                    lineTo(cx, cy + r * 0.95f)
                    lineTo(cx - r * 0.36f, cy + r * 0.78f)
                    lineTo(cx - r * 0.72f, cy - r * 0.12f)
                    close()
                }
                drawPath(p, color = accent.copy(alpha = 0.25f))
                drawPath(p, color = accent, style = Stroke(width = strokeThin))
                drawLine(accent, Offset(cx, cy - r * 0.5f), Offset(cx, cy + r * 0.55f), strokeWidth = strokeThin)
            }
            Artifact.CROWN_OF_ASH -> {
                val p = Path().apply {
                    moveTo(cx - r * 0.78f, cy + r * 0.5f)
                    lineTo(cx - r * 0.65f, cy - r * 0.35f)
                    lineTo(cx - r * 0.28f, cy + r * 0.1f)
                    lineTo(cx, cy - r * 0.82f)
                    lineTo(cx + r * 0.28f, cy + r * 0.1f)
                    lineTo(cx + r * 0.65f, cy - r * 0.35f)
                    lineTo(cx + r * 0.78f, cy + r * 0.5f)
                    close()
                }
                drawPath(p, color = accent, style = Stroke(width = strokeThin))
                drawCircle(EmberGold, radius = r * 0.16f, center = Offset(cx, cy - r * 0.82f))
            }
            Artifact.VOID_PENDULUM -> {
                drawLine(accent, Offset(cx, cy - r * 0.9f), Offset(cx, cy + r * 0.25f), strokeWidth = strokeThin)
                drawCircle(accent, radius = r * 0.82f, center = Offset(cx, cy), style = Stroke(width = strokeThin * 0.75f))
                val bob = Path().apply {
                    moveTo(cx, cy - r * 0.05f)
                    lineTo(cx + r * 0.38f, cy + r * 0.42f)
                    lineTo(cx, cy + r * 0.88f)
                    lineTo(cx - r * 0.38f, cy + r * 0.42f)
                    close()
                }
                drawPath(bob, color = accent.copy(alpha = 0.35f))
                drawPath(bob, color = accent, style = Stroke(width = strokeThin))
            }
            Artifact.VAMPIRE_FANG -> {
                val fang = Path().apply {
                    moveTo(cx - r * 0.38f, cy - r * 0.82f)
                    lineTo(cx + r * 0.45f, cy - r * 0.52f)
                    lineTo(cx + r * 0.08f, cy + r * 0.90f)
                    close()
                }
                drawPath(fang, color = accent.copy(alpha = 0.28f))
                drawPath(fang, color = accent, style = Stroke(width = strokeThin))
                drawCircle(EmberGold, radius = r * 0.14f, center = Offset(cx + r * 0.08f, cy + r * 0.90f))
            }
            Artifact.STORM_EYE -> {
                drawCircle(accent, radius = r * 0.78f, center = Offset(cx, cy), style = Stroke(width = strokeThin))
                drawCircle(EmberGold, radius = r * 0.24f, center = Offset(cx, cy))
                for (k in 0 until 4) {
                    val a = k * 1.5708f
                    drawLine(
                        accent,
                        Offset(cx + cos(a) * r * 0.38f, cy + sin(a) * r * 0.38f),
                        Offset(cx + cos(a) * r * 1.02f, cy + sin(a) * r * 1.02f),
                        strokeWidth = strokeThin
                    )
                }
            }
            Artifact.BLOOD_CHALICE -> {
                val cup = Path().apply {
                    moveTo(cx - r * 0.65f, cy - r * 0.72f)
                    lineTo(cx + r * 0.65f, cy - r * 0.72f)
                    lineTo(cx + r * 0.22f, cy + r * 0.18f)
                    lineTo(cx - r * 0.22f, cy + r * 0.18f)
                    close()
                }
                drawPath(cup, color = accent.copy(alpha = 0.32f))
                drawPath(cup, color = accent, style = Stroke(width = strokeThin))
                drawLine(accent, Offset(cx, cy + r * 0.18f), Offset(cx, cy + r * 0.78f), strokeWidth = strokeThin)
                drawLine(accent, Offset(cx - r * 0.45f, cy + r * 0.78f), Offset(cx + r * 0.45f, cy + r * 0.78f), strokeWidth = strokeThin)
            }
            Artifact.SHADOW_FEATHER -> {
                val plume = Path().apply {
                    moveTo(cx - r * 0.55f, cy + r * 0.80f)
                    lineTo(cx - r * 0.18f, cy - r * 0.42f)
                    lineTo(cx + r * 0.68f, cy - r * 0.85f)
                    lineTo(cx + r * 0.24f, cy + r * 0.22f)
                    close()
                }
                drawPath(plume, color = accent.copy(alpha = 0.28f))
                drawPath(plume, color = accent, style = Stroke(width = strokeThin))
                drawLine(BoneText, Offset(cx - r * 0.62f, cy + r * 0.85f), Offset(cx + r * 0.58f, cy - r * 0.72f), strokeWidth = strokeThin * 0.8f)
            }
            Artifact.GLASS_LANCE -> {
                val lance = Path().apply {
                    moveTo(cx, cy - r * 0.96f)
                    lineTo(cx + r * 0.34f, cy)
                    lineTo(cx, cy + r * 0.96f)
                    lineTo(cx - r * 0.34f, cy)
                    close()
                }
                drawPath(lance, color = accent.copy(alpha = 0.30f))
                drawPath(lance, color = accent, style = Stroke(width = strokeThin))
                drawLine(BoneText, Offset(cx - r * 0.55f, cy), Offset(cx + r * 0.55f, cy), strokeWidth = strokeThin * 0.8f)
            }
            Artifact.ECLIPSE_CLOCK -> {
                drawCircle(accent, radius = r * 0.84f, center = Offset(cx, cy), style = Stroke(width = strokeThin))
                drawCircle(AbyssVoid, radius = r * 0.32f, center = Offset(cx + r * 0.18f, cy - r * 0.12f))
                drawLine(EmberGold, Offset(cx, cy), Offset(cx, cy - r * 0.62f), strokeWidth = strokeThin)
                drawLine(EmberGold, Offset(cx, cy), Offset(cx + r * 0.45f, cy + r * 0.28f), strokeWidth = strokeThin)
            }
            Artifact.MARTYR_SEAL -> {
                val shield = Path().apply {
                    moveTo(cx - r * 0.66f, cy - r * 0.72f)
                    lineTo(cx + r * 0.66f, cy - r * 0.72f)
                    lineTo(cx + r * 0.66f, cy + r * 0.08f)
                    lineTo(cx, cy + r * 0.90f)
                    lineTo(cx - r * 0.66f, cy + r * 0.08f)
                    close()
                }
                drawPath(shield, color = accent.copy(alpha = 0.24f))
                drawPath(shield, color = accent, style = Stroke(width = strokeThin))
                drawLine(EmberGold, Offset(cx, cy - r * 0.42f), Offset(cx, cy + r * 0.45f), strokeWidth = strokeThin)
                drawLine(EmberGold, Offset(cx - r * 0.34f, cy - r * 0.10f), Offset(cx + r * 0.34f, cy - r * 0.10f), strokeWidth = strokeThin)
            }
            Artifact.ALCHEMIST_ORB -> {
                drawCircle(accent.copy(alpha = 0.24f), radius = r * 0.72f, center = Offset(cx, cy))
                drawCircle(accent, radius = r * 0.72f, center = Offset(cx, cy), style = Stroke(width = strokeThin))
                val tri = Path().apply {
                    moveTo(cx, cy - r * 0.50f)
                    lineTo(cx + r * 0.48f, cy + r * 0.38f)
                    lineTo(cx - r * 0.48f, cy + r * 0.38f)
                    close()
                }
                drawPath(tri, color = EmberGold, style = Stroke(width = strokeThin * 0.85f))
            }
            Artifact.EXECUTIONER_MARK -> {
                for (k in 0 until 6) {
                    val a = k * 1.0472f
                    drawLine(
                        accent,
                        Offset(cx, cy),
                        Offset(cx + cos(a) * r * 0.86f, cy + sin(a) * r * 0.86f),
                        strokeWidth = strokeThin * 0.9f
                    )
                }
                drawCircle(ThreatCrimson, radius = r * 0.34f, center = Offset(cx, cy), style = Stroke(width = strokeThin))
                drawCircle(EmberGold, radius = r * 0.14f, center = Offset(cx, cy))
            }
            Artifact.SHATTER_PRISM -> {
                val prism = Path().apply {
                    moveTo(cx, cy - r * 0.88f)
                    lineTo(cx + r * 0.78f, cy + r * 0.56f)
                    lineTo(cx - r * 0.78f, cy + r * 0.56f)
                    close()
                }
                drawPath(prism, color = accent.copy(alpha = 0.22f))
                drawPath(prism, color = accent, style = Stroke(width = strokeThin))
                drawLine(EmberGold, Offset(cx, cy - r * 0.88f), Offset(cx, cy + r * 0.56f), strokeWidth = strokeThin * 0.8f)
                drawLine(accent, Offset(cx - r * 0.38f, cy - r * 0.14f), Offset(cx + r * 0.44f, cy + r * 0.18f), strokeWidth = strokeThin * 0.75f)
            }
            Artifact.THUNDER_RELIQUARY -> {
                val bolt = Path().apply {
                    moveTo(cx + r * 0.16f, cy - r * 0.88f)
                    lineTo(cx - r * 0.42f, cy + r * 0.04f)
                    lineTo(cx + r * 0.06f, cy + r * 0.04f)
                    lineTo(cx - r * 0.22f, cy + r * 0.88f)
                    lineTo(cx + r * 0.48f, cy - r * 0.12f)
                    lineTo(cx - r * 0.02f, cy - r * 0.12f)
                    close()
                }
                drawCircle(accent.copy(alpha = 0.16f), radius = r * 0.78f, center = Offset(cx, cy))
                drawCircle(accent, radius = r * 0.78f, center = Offset(cx, cy), style = Stroke(width = strokeThin * 0.7f))
                drawPath(bolt, color = EmberGold)
            }
            Artifact.ABYSS_THORN -> {
                val thorn = Path().apply {
                    moveTo(cx, cy - r * 0.92f)
                    lineTo(cx + r * 0.32f, cy - r * 0.08f)
                    lineTo(cx + r * 0.68f, cy + r * 0.24f)
                    lineTo(cx + r * 0.18f, cy + r * 0.34f)
                    lineTo(cx, cy + r * 0.92f)
                    lineTo(cx - r * 0.18f, cy + r * 0.34f)
                    lineTo(cx - r * 0.68f, cy + r * 0.24f)
                    lineTo(cx - r * 0.32f, cy - r * 0.08f)
                    close()
                }
                drawPath(thorn, color = accent.copy(alpha = 0.28f))
                drawPath(thorn, color = accent, style = Stroke(width = strokeThin))
                drawCircle(EmberGold, radius = r * 0.14f, center = Offset(cx, cy + r * 0.05f))
            }
            Artifact.SUN_DIADEM -> {
                drawArc(
                    color = accent,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 0.76f, cy - r * 0.36f),
                    size = androidx.compose.ui.geometry.Size(r * 1.52f, r * 1.12f),
                    style = Stroke(width = strokeThin * 1.15f)
                )
                for (k in -2..2) {
                    val ang = (-90f + k * 28f) * (Math.PI / 180.0)
                    drawLine(
                        EmberGold,
                        Offset(cx + (cos(ang) * r * 0.50f).toFloat(), cy + (sin(ang) * r * 0.50f).toFloat()),
                        Offset(cx + (cos(ang) * r * 0.90f).toFloat(), cy + (sin(ang) * r * 0.90f).toFloat()),
                        strokeWidth = strokeThin * 0.8f
                    )
                }
                drawCircle(accent, radius = r * 0.20f, center = Offset(cx, cy + r * 0.16f))
            }
            Artifact.CRYO_RELIQUARY -> {
                for (k in 0 until 6) {
                    val ang = k * (Math.PI / 3.0)
                    drawLine(
                        accent,
                        Offset(cx, cy),
                        Offset(cx + (cos(ang) * r * 0.86f).toFloat(), cy + (sin(ang) * r * 0.86f).toFloat()),
                        strokeWidth = strokeThin
                    )
                }
                drawCircle(accent.copy(alpha = 0.22f), radius = r * 0.42f, center = Offset(cx, cy))
                drawCircle(BoneText, radius = r * 0.16f, center = Offset(cx, cy))
            }
            Artifact.BLOOD_URN_SEAL -> {
                val urn = Path().apply {
                    moveTo(cx - r * 0.36f, cy - r * 0.78f)
                    lineTo(cx + r * 0.36f, cy - r * 0.78f)
                    lineTo(cx + r * 0.62f, cy - r * 0.05f)
                    lineTo(cx + r * 0.42f, cy + r * 0.82f)
                    lineTo(cx - r * 0.42f, cy + r * 0.82f)
                    lineTo(cx - r * 0.62f, cy - r * 0.05f)
                    close()
                }
                drawPath(urn, color = accent.copy(alpha = 0.28f))
                drawPath(urn, color = accent, style = Stroke(width = strokeThin))
                drawCircle(EmberGold, radius = r * 0.18f, center = Offset(cx, cy - r * 0.05f))
            }
        }
    }
}
