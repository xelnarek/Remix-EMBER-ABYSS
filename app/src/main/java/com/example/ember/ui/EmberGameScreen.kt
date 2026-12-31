package com.example.ember.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ember.audio.AudioEngine3D
import com.example.ember.audio.NarratorEngine
import com.example.ember.data.ProfileStore
import com.example.ember.game.GameSimulation
import com.example.ember.game.GyroscopeController
import com.example.ember.gfx.EmberRenderer
import com.example.ember.gfx.EmberTextureView
import com.example.ember.model.ClassTalent
import com.example.ember.model.DailyChallengeGenerator
import com.example.ember.model.GameMode
import com.example.ember.model.GameModeType
import com.example.ember.model.GameSettings
import com.example.ember.model.HudSnapshot
import com.example.ember.model.MetaUpgrade
import com.example.ember.model.RunModifier

@Composable
fun EmberGameScreen() {
    val context = LocalContext.current
    val profileStore = remember { ProfileStore(context) }
    var profile by remember { mutableStateOf(profileStore.loadOrDetect(persistIfNew = false)) }
    var snap by remember { mutableStateOf(HudSnapshot()) }

    val audio = remember { AudioEngine3D() }
    val narrator = remember {
        NarratorEngine(context).apply {
            enabled = profile.settings.narratorEnabled
        }
    }
    val sim = remember {
        var self: GameSimulation? = null
        GameSimulation(
            audio = audio,
            onRunFinished = { result ->
                val afterRun = profileStore.recordRun(profile, result)
                val simRef = self
                val updated = when {
                    result.gameModeType == GameModeType.DAILY_GAUNTLET -> {
                        val day = DailyChallengeGenerator.currentEpochDay()
                        if (result.dailyScore > 0) {
                            profileStore.recordDailyClear(
                                current = afterRun,
                                epochDay = day,
                                score = result.dailyScore,
                                bonusShards = 0
                            )
                        } else afterRun
                    }
                    result.gameModeType == GameModeType.BOSS_RUSH && simRef != null && simRef.stageCleared -> {
                        profileStore.recordBossRushClear(
                            current = afterRun,
                            clearTimeSec = result.timeSec,
                            bonusShards = 0
                        )
                    }
                    simRef != null && simRef.stageCleared && !simRef.stageEndless -> {
                        profileStore.recordStageClear(
                            current = afterRun,
                            stage = simRef.activeStage,
                            stars = simRef.stageStarsEarned,
                            shardBonus = 0
                        )
                    }
                    else -> afterRun
                }
                profile = updated
                self?.bestTimeSec = updated.bestTimeSec
                self?.bestiaryKills = updated.bestiaryKills
            },
            onNarrate = { line, urgent ->
                narrator.speak(line, urgent)
            }
        ).apply {
            self = this
            settings = profile.settings
            bestTimeSec = profile.bestTimeSec
            metaRanks = profile.metaRanks
            bestiaryKills = profile.bestiaryKills
            forgedRunes = profile.forgedRunes
            equippedClassTalents = profile.equippedClassTalents
        }
    }
    val gyroController = remember { GyroscopeController(context, sim) }

    val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    val renderer = remember {
        EmberRenderer(sim) { latest ->
            mainHandler.post { snap = latest }
        }
    }

    val glViewHolder = remember {
        object {
            var view: EmberTextureView? = null
            var wasPaused = false
        }
    }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(180L)
        audio.setPaused(glViewHolder.wasPaused || sim.mode == GameMode.PAUSED || sim.mode == GameMode.CHOICE)
        audio.start()
        if (!glViewHolder.wasPaused && profile.settings.gyroEnabled && gyroController.hasGyro) {
            gyroController.start()
        }
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val file = java.io.File(context.filesDir, "ember_profile.json")
            if (!file.exists()) {
                profileStore.save(profile, keepBackup = false)
            }
        }
        kotlinx.coroutines.delay(350L)
        narrator.warmUp()
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                    if (glViewHolder.wasPaused) {
                        glViewHolder.wasPaused = false
                        glViewHolder.view?.onResume()
                    }
                    audio.setPaused(sim.mode == GameMode.PAUSED || sim.mode == GameMode.CHOICE)
                    if (sim.settings.gyroEnabled && gyroController.hasGyro) {
                        gyroController.start()
                    }
                }
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> {
                    glViewHolder.wasPaused = true
                    glViewHolder.view?.onPause()
                    audio.setPaused(true)
                    narrator.stopSpeaking()
                    gyroController.stop()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            gyroController.stop()
            narrator.shutdown()
            audio.stop()
            glViewHolder.view?.shutdown()
        }
    }

    fun applySettings(updated: GameSettings) {
        profile = profile.copy(settings = updated)
        profileStore.save(profile)
        sim.settings = updated
        narrator.enabled = updated.narratorEnabled
        if (!updated.narratorEnabled) narrator.stopSpeaking()
        if (updated.gyroEnabled && gyroController.hasGyro) {
            gyroController.start()
        } else {
            gyroController.stop()
        }
    }

    fun applyMetaPurchase(upgrade: MetaUpgrade): Result<Unit> {
        return profileStore.purchaseMetaUpgrade(profile, upgrade).map { updated ->
            profile = updated
            sim.metaRanks = updated.metaRanks
            audio.playUpgrade()
        }
    }

    fun applyRespecMeta(): Result<Unit> {
        return profileStore.respecMetaUpgrades(profile).map { updated ->
            profile = updated
            sim.metaRanks = updated.metaRanks
            audio.playUpgrade()
        }
    }

    fun applyUnlockTalent(talent: ClassTalent): Result<Unit> {
        return profileStore.unlockClassTalent(profile, talent).map { updated ->
            profile = updated
            sim.equippedClassTalents = updated.equippedClassTalents
            audio.playUpgrade()
        }
    }

    fun applyToggleTalent(talent: ClassTalent): Result<Unit> {
        return profileStore.toggleEquipClassTalent(profile, talent).map { updated ->
            profile = updated
            sim.equippedClassTalents = updated.equippedClassTalents
            audio.playUpgrade()
        }
    }

    fun applyRuneForge(rune: com.example.ember.model.ForgedRune): Result<Unit> {
        return profileStore.forgeRune(profile, rune).map { updated ->
            profile = updated
            sim.forgedRunes = updated.forgedRunes
            audio.playUpgrade()
        }
    }

    fun applySkinPurchase(skin: com.example.ember.model.WeaponSkin): Result<Unit> {
        return profileStore.purchaseWeaponSkin(profile, skin).map { updated ->
            profile = updated
            sim.settings = updated.settings
            audio.playUpgrade()
        }
    }

    // Back navigation handling for all secondary modes
    BackHandler(enabled = snap.mode != GameMode.MENU) {
        when (snap.mode) {
            GameMode.CUTSCENE_INTRO, GameMode.CUTSCENE_BOSS -> {
                sim.skipCutscene()
            }
            GameMode.PLAYING, GameMode.FLY_IN -> {
                sim.mode = GameMode.PAUSED
                audio.setPaused(true)
            }
            GameMode.PAUSED -> {
                sim.mode = GameMode.PLAYING
                audio.setPaused(false)
            }
            GameMode.CODEX, GameMode.OPTIONS, GameMode.DEAD -> {
                sim.mode = GameMode.MENU
                audio.setPaused(false)
            }
            GameMode.CHOICE, GameMode.MENU -> Unit
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                EmberTextureView(ctx, renderer).also {
                    glViewHolder.view = it
                }
            },
            update = { view ->
                glViewHolder.view = view
            }
        )

        when (snap.mode) {
            GameMode.MENU -> MainMenuOverlay(
                profile = profile,
                input = sim.input,
                onSelectClass = { pc -> applySettings(profile.settings.copy(selectedClass = pc)) },
                onSelectWeapon = { wid -> applySettings(profile.settings.copy(selectedWeaponId = wid)) },
                onSelectDifficulty = { diff -> applySettings(profile.settings.copy(difficulty = diff)) },
                onSelectStage = { stage ->
                    applySettings(
                        profile.settings.copy(
                            selectedStageId = stage.id,
                            arena = stage.arenaType,
                            endlessMode = false,
                            gameModeType = GameModeType.CAMPAIGN
                        )
                    )
                },
                onToggleEndless = { enabled ->
                    applySettings(
                        profile.settings.copy(
                            endlessMode = enabled,
                            gameModeType = if (enabled) GameModeType.ENDLESS else GameModeType.CAMPAIGN
                        )
                    )
                },
                onSelectModeType = { mode ->
                    applySettings(
                        profile.settings.copy(
                            gameModeType = mode,
                            endlessMode = mode == GameModeType.ENDLESS
                        )
                    )
                },
                onToggleRunModifier = { mod ->
                    val curr = profile.settings.activeRunModifiers.toMutableSet()
                    if (!curr.add(mod.name)) curr.remove(mod.name)
                    applySettings(profile.settings.copy(activeRunModifiers = curr))
                },
                onPlay = {
                    if (!profile.introSeen) {
                        profile = profileStore.markIntroSeen(profile)
                        sim.startIntroCutscene(launchRunAfter = true)
                    } else {
                        sim.startRun(instant = false)
                    }
                },
                onPlayIntro = { sim.startIntroCutscene(launchRunAfter = false) },
                onOpenCodex = { sim.mode = GameMode.CODEX },
                onOpenOptions = { sim.mode = GameMode.OPTIONS }
            )

            GameMode.CUTSCENE_INTRO -> IntroCutsceneOverlay(
                snap = snap,
                onSkip = { sim.skipCutscene() }
            )

            GameMode.CUTSCENE_BOSS -> BossCutsceneOverlay(
                snap = snap,
                onSkip = { sim.skipCutscene() }
            )

            GameMode.FLY_IN, GameMode.PLAYING -> CombatHud(
                snap = snap,
                input = sim.input,
                onToggleAutoFire = {
                    applySettings(profile.settings.copy(autoFire = !profile.settings.autoFire))
                },
                onPause = {
                    sim.mode = GameMode.PAUSED
                    audio.setPaused(true)
                },
                onOpenBuild = {
                    sim.mode = GameMode.PAUSED
                    audio.setPaused(true)
                }
            )

            GameMode.PAUSED -> if (snap.stageCleared) {
                StageClearOverlay(
                    snap = snap,
                    onNextStage = {
                        sim.advanceToNextStage()
                        applySettings(sim.settings)
                    },
                    onReplay = { sim.startRun(instant = true) },
                    onMenu = {
                        sim.mode = GameMode.MENU
                        audio.setPaused(false)
                    }
                )
            } else {
                PauseOverlay(
                    snap = snap,
                    onResume = {
                        sim.mode = GameMode.PLAYING
                        audio.setPaused(false)
                    },
                    onRestart = { sim.startRun(instant = true) },
                    onMenu = {
                        sim.mode = GameMode.MENU
                        audio.setPaused(false)
                    }
                )
            }

            GameMode.CHOICE -> ChoiceOverlay(
                snap = snap,
                onSelect = { opt -> sim.selectChoice(opt) },
                onReroll = { sim.rerollChoices() }
            )

            GameMode.DEAD -> snap.result?.let { res ->
                ResultCardOverlay(
                    result = res,
                    onRematch = { sim.startRun(instant = true) },
                    onMenu = { sim.mode = GameMode.MENU }
                )
            }

            GameMode.CODEX -> Codex3DOverlay(
                selectedKind = sim.codexKind,
                profile = profile,
                input = sim.input,
                onSelectKind = { kind -> sim.codexKind = kind },
                onBack = { sim.mode = GameMode.MENU }
            )

            GameMode.OPTIONS -> OptionsOverlay(
                profile = profile,
                hasGyro = gyroController.hasGyro,
                checksum = profileStore.checksumPreview(profile),
                hasBackup = profileStore.hasPreviousBackup(),
                onUpdateSettings = ::applySettings,
                onAutoDetect = {
                    val (preset, note) = profileStore.detectHardwarePreset()
                    profile = profile.copy(hardwareNote = note, settings = profile.settings.copy(quality = preset))
                    profileStore.save(profile)
                    sim.settings = profile.settings
                    "Wykryto: $note"
                },
                onPurchaseMeta = ::applyMetaPurchase,
                onRespecMeta = ::applyRespecMeta,
                onUnlockTalent = ::applyUnlockTalent,
                onToggleTalent = ::applyToggleTalent,
                onForgeRune = ::applyRuneForge,
                onPurchaseSkin = ::applySkinPurchase,
                onExportEmber1 = { profileStore.exportEmber1(profile) },
                onImportEmber1 = { code ->
                    profileStore.importEmber1(code).map { imported ->
                        profile = imported
                        sim.settings = imported.settings
                        sim.bestTimeSec = imported.bestTimeSec
                        sim.metaRanks = imported.metaRanks
                        sim.bestiaryKills = imported.bestiaryKills
                        sim.forgedRunes = imported.forgedRunes
                        sim.equippedClassTalents = imported.equippedClassTalents
                        narrator.enabled = imported.settings.narratorEnabled
                        if (imported.settings.gyroEnabled && gyroController.hasGyro) {
                            gyroController.start()
                        } else {
                            gyroController.stop()
                        }
                    }
                },
                onRestoreBackup = {
                    profileStore.restorePreviousProfile().map { restored ->
                        profile = restored
                        sim.settings = restored.settings
                        sim.bestTimeSec = restored.bestTimeSec
                        sim.metaRanks = restored.metaRanks
                        sim.bestiaryKills = restored.bestiaryKills
                        sim.forgedRunes = restored.forgedRunes
                        sim.equippedClassTalents = restored.equippedClassTalents
                        narrator.enabled = restored.settings.narratorEnabled
                        if (restored.settings.gyroEnabled && gyroController.hasGyro) {
                            gyroController.start()
                        } else {
                            gyroController.stop()
                        }
                    }
                },
                onBack = { sim.mode = GameMode.MENU }
            )
        }
    }
}
