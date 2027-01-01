package com.example.ember.game

import com.example.ember.audio.AudioEngine3D
import com.example.ember.model.ArenaLayout
import com.example.ember.model.ArenaMutator
import com.example.ember.model.ArenaType
import com.example.ember.model.Artifact
import com.example.ember.model.BloodSplatterHud
import com.example.ember.model.BossIntroSpec
import com.example.ember.model.BossRushCatalog
import com.example.ember.model.CampaignStage
import com.example.ember.model.ChoiceKind
import com.example.ember.model.ClassTalent
import com.example.ember.model.DailyChallengeConfig
import com.example.ember.model.DailyChallengeGenerator
import com.example.ember.model.DamageNumberHud
import com.example.ember.model.EliteAffix
import com.example.ember.model.EnemyKind
import com.example.ember.model.EnemyMarkerHud
import com.example.ember.model.ForgedRune
import com.example.ember.model.GameMode
import com.example.ember.model.GameModeType
import com.example.ember.model.GameSettings
import com.example.ember.model.HudSnapshot
import com.example.ember.model.MetaUpgrade
import com.example.ember.model.PlayerClass
import com.example.ember.model.PsycheResolve
import com.example.ember.model.RadarBlipHud
import com.example.ember.model.RunModifier
import com.example.ember.model.RunResult
import com.example.ember.model.StageObjectiveType
import com.example.ember.model.StatusFlags
import com.example.ember.model.SynergyDef
import com.example.ember.model.UpgradeOption
import com.example.ember.model.UpgradeRarity
import com.example.ember.model.WeaponDef
import com.example.ember.model.bossIntroSpec
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

class GameInput {
    @Volatile var moveX = 0f
    @Volatile var moveY = 0f // +1 forward, -1 backward
    @Volatile var firing = false
    @Volatile var pendingYawDelta = 0f
    @Volatile var pendingPitchDelta = 0f
    @Volatile var jumpPressed = false
    @Volatile var dashPressed = false
    @Volatile var ultPressed = false
    @Volatile var bellPressed = false
    @Volatile var altFirePressed = false
    @Volatile var codexDragYaw = 0f
    @Volatile var codexDragPitch = 0f
    @Volatile var menuParallaxX = 0f
    @Volatile var menuParallaxY = 0f
}

class GameSimulation(
    private val audio: AudioEngine3D,
    private val onRunFinished: (RunResult) -> Unit,
    private val onNarrate: (String, Boolean) -> Unit = { _, _ -> }
) {
    companion object {
        const val ARENA_RADIUS = ArenaLayout.ARENA_RADIUS // 42-unit zoned dark-horror arena
        const val PLAYER_EYE_HEIGHT = 1.92f
        const val MAX_ENEMIES = 72
        const val MAX_PHANTOMS = 6
        const val MAX_BLOOD_SPLATTERS = 18
        const val MAX_TOTEMS = 4
        const val MAX_URNS = 6
        const val MAX_PROJ = 240
        const val MAX_GEMS = 160
        const val MAX_RELICS = 3
        const val MAX_PARTICLES = 960
        const val MAX_RIPPLES = 4
        const val MAX_DECALS = 16
        const val MAX_DMG_NUMS = 24
        const val MAX_HAZARDS = 8
        const val FIXED_DT = 1f / 60f
        const val FLY_IN_DURATION = 1.15f
        const val INTRO_CUTSCENE_DURATION = 9.0f
        const val BOSS_CUTSCENE_DURATION = 3.2f
        const val MINIBOSS_CUTSCENE_DURATION = 2.3f
        private const val GRAVITY = 24.5f
        const val COMBO_WINDOW_BASE = 2.4f
    }

    val input = GameInput()

    @Volatile var settings = GameSettings()
    @Volatile var mode = GameMode.MENU
    @Volatile var codexKind = EnemyKind.SQUID
    @Volatile var bestTimeSec = 0f
    @Volatile var metaRanks: Map<String, Int> = emptyMap()
    @Volatile var bestiaryKills: Map<String, Int> = emptyMap()
    @Volatile var forgedRunes: Set<String> = emptySet()
    @Volatile var equippedClassTalents: Map<String, Set<String>> = emptyMap()

    private fun bestiaryTier(k: EnemyKind): Int = k.bestiaryTierFor(bestiaryKills[k.name] ?: 0)
    private fun hasForgedRune(rune: ForgedRune): Boolean = rune.name in forgedRunes
    private fun hasTalent(t: ClassTalent): Boolean =
        t.name in (equippedClassTalents[settings.selectedClass.name].orEmpty())
    private val runKillsByKind = IntArray(EnemyKind.entries.size)

    // Player state
    var px = 0f
    var py = 0f
    var pz = 11f
    var vx = 0f
    var vy = 0f
    var vz = 0f
    var yaw = 0f   // radians, 0 looks toward -Z
    var pitch = 0f // radians
    var grounded = true
    var jumpsRemaining = 2
    var maxJumps = 2
    var coyoteTimer = 0f
    var jumpBufferTimer = 0f
    var dashBufferTimer = 0f
    var dashTimer = 0f
    var dashCooldown = 0f
    var dashCooldownBase = 1.12f
    var dashDirX = 0f
    var dashDirZ = 0f

    var shield = 2f
    var maxShield = 2f
    var invulnTimer = 0f
    var ultCharge = 0f
    var ultActiveTimer = 0f
    var bellCharge = 1f
    var altFireCharge = 1f
    var fireTimer = 0f
    var hitstopTimer = 0f
    var slowMoTimer = 0f
    var closeKillsCounter = 0
    var leechKillsCounter = 0
    var frenzyTimer = 0f
    private var relicSpawnTimer = 14f
    private var airSlamArmed = false
    private var burnAuraTimer = 0f

    // Roguelike Shrine / Artifact Chest on arena
    var shrineActive = false
    var shrineX = 0f
    var shrineZ = 0f
    var shrineKind = 0 // 0 = Artifact Chest, 1 = Blood Shrine, 2 = Sanctuary Blessing
    private var shrineSpawnTimer = 19f

    // Destructible Ossuary Totems (bone & iron ritual objectives)
    val totemActive = BooleanArray(MAX_TOTEMS)
    val totemX = FloatArray(MAX_TOTEMS)
    val totemY = FloatArray(MAX_TOTEMS)
    val totemZ = FloatArray(MAX_TOTEMS)
    val totemHp = FloatArray(MAX_TOTEMS)
    val totemMaxHp = FloatArray(MAX_TOTEMS)
    val totemHitFlash = FloatArray(MAX_TOTEMS)

    // Destructible Volatile Blood Urns (explode on shot for AoE damage + sanity/vitality orbs)
    val urnActive = BooleanArray(MAX_URNS)
    val urnX = FloatArray(MAX_URNS)
    val urnY = FloatArray(MAX_URNS)
    val urnZ = FloatArray(MAX_URNS)
    val urnHp = FloatArray(MAX_URNS)
    val urnMaxHp = FloatArray(MAX_URNS)
    val urnHitFlash = FloatArray(MAX_URNS)

    // Campaign Acts & Stages progression state
    var activeStage: CampaignStage = CampaignStage.ACT1_NAVE
    var stageEndless: Boolean = false
    var stageCleared: Boolean = false
    var stageStarsEarned: Int = 0
    var stageRewardShards: Int = 0
    private var stagePyreTimer: Float = 0f
    private var stageBossSpawned: Boolean = false
    private var totemsDestroyedCount: Int = 0
    private var totemsTotalCount: Int = 0
    private var damageTakenThisStage: Int = 0
    private var tutorialElapsed: Float = 0f
    private var dashUsedInRun: Boolean = false
    private var bellUsedInRun: Boolean = false
    private var altUsedInRun: Boolean = false
    var activeModeType: GameModeType = GameModeType.CAMPAIGN
        private set
    private var activeModifiers: Set<RunModifier> = emptySet()
    var bossRushIndex: Int = 0
        private set
    private var bossRushNextTimer: Float = 0f
    private var dailyConfig: DailyChallengeConfig? = null
    private var reaperUltShieldCd: Float = 0f
    private var lancerDashFrenzyTimer: Float = 0f
    private var wardenAegisActive: Boolean = false

    // Dynamic camera & weapon feel
    var fovDeg = 76f
    var strafeTilt = 0f
    var landingDip = 0f
    var weaponRecoil = 0f
    var weaponTriggerPull = 0f
    var weaponBoltSlide = 0f
    var weaponChamberGlow = 0f
    var dashWeaponTilt = 0f
    var recoilPitchOffset = 0f
    var recoilRollOffset = 0f
    var weaponSwayX = 0f
    var weaponSwayY = 0f
    var shakeMag = 0f
    var walkBobPhase = 0f
    var bloodEmber = 0f
    var tempoMultiplier = 1f
    var maxTempoReached = 1f
    var adrenalineActive = false
    var pylonBoostActive = false
    var lastFlashR = 0.91f
    var lastFlashG = 0.61f
    var lastFlashB = 0.24f
    var lastFlashStrength = 0f
    var speedPulse = 0f
    var shockwaveDistort = 0f
    var chromaticAberration = 0f
    var heavyDamageDistort = 0f
    var criticalHealthIntensity = 0f
    var weaponImpactIntensity = 0f
    var weaponImpactX = 0f
    var weaponImpactY = 1.2f
    var weaponImpactZ = 0f
    var weaponImpactColorR = 1.4f
    var weaponImpactColorG = 0.55f
    var weaponImpactColorB = 0.25f
    var weaponImpactAge = 0f
    var weaponFirePulse = 0f
    var weaponFireAberration = 0f
    var weaponFireColorR = 1.4f
    var weaponFireColorG = 0.72f
    var weaponFireColorB = 0.28f
    var perfectDashFlash = 0f
    var parryFlash = 0f

    // Menu, fly-in & cutscene cameras
    var flyInTimer = 0f
    var menuOrbitTime = 0f
    var cutsceneTimer = 0f
    var cutsceneAct = 0
    var cutsceneTitle = ""
    var cutsceneSubtitle = ""
    var cutsceneClassification = ""
    var bossCutsceneFocusIdx = -1
    var bossCutsceneKind: EnemyKind? = null
    var bossCutsceneDuration = BOSS_CUTSCENE_DURATION
    var bossCutsceneFovOffset = 0f
    var bossCutsceneShake = 0f
    private val seenBossIntros = mutableSetOf<EnemyKind>()
    private var pendingRunAfterIntro = false
    var camX = 0f
    var camY = 6.5f
    var camZ = 18f
    var camYaw = 0f
    var camPitch = -0.25f

    // Codex turntable
    var codexYaw = 0.45f
    var codexPitch = 0.12f

    // Run progression
    var runTime = 0f
    var wave = 1
    var gems = 0
    var xp = 0f
    var xpToNext = 7f
    var level = 1
    var streak = 0
    var streakTimer = 0f
    var maxStreak = 0
    var comboHits = 0
    var comboTimer = 0f
    var maxCombo = 0
    private var lastComboMilestone = 0
    var kills = 0
    var elitesKilled = 0
    var bossesKilled = 0
    var perfectDashes = 0
    var parries = 0
    var eliteSeed = 0L
    var spawnTimer = 0f
    var bellCooldownSec = 13f
    var atmosphereArc = 0f
    var activeBossSlot = -1
    var activeMiniBossSlot = -1
    var lastBossWave = 0
    var lastMiniBossWave = 0
    var rerollsRemaining = 2
    var currentMutator = ArenaMutator.NONE
    private var currentChoicePoolMode = ChoiceKind.EVOLUTION

    // Active modifiers from Evolutions, Pacts, Synergies, Artifacts & Meta Altar
    private var dmgMult = 1f
    private var fireRateMult = 1f
    private var moveMult = 1f

    fun comboDamageMultiplier(): Float = when {
        comboHits >= 50 -> 2.00f
        comboHits >= 35 -> 1.60f
        comboHits >= 20 -> 1.38f
        comboHits >= 10 -> 1.22f
        comboHits >= 5 -> 1.10f
        else -> 1.00f
    }

    fun comboTierTitle(hits: Int = comboHits): String = when {
        hits >= 50 -> "APOKALIPSA"
        hits >= 35 -> "OTCHŁAŃ"
        hits >= 20 -> "POŻOGA"
        hits >= 10 -> "PŁOMIEŃ"
        hits >= 5 -> "ŻAR"
        else -> "ISKRA"
    }
    private var gemMagnetBonus = 0f
    private var pierceCount = 0
    private var critBonusMult = 0f
    private var altFireCdMult = 1f
    private var altFireDmgMult = 1f
    private var altFireNova = false
    private var slowOnHit = false
    private var markOnHit = false
    private var bloodPact = false
    private var whisperPact = false
    private var shadowPact = false
    private var twinBolts = false
    private var executeLowHp = false
    private var chainSpark = false
    private var eclipseXpBoost = false
    private var bellShieldBurst = false
    private var sunBurnAura = false
    private var vitalLeechPerk = false
    private var titanSlayer = false
    private var parryBoost = false
    private var berserkTempo = false
    private var ultSurge = false
    private var frostNovaPerk = false
    private var bloodNovaPerk = false
    private var ricochetPerk = false
    private var altEchoPerk = false
    private var synBloodLance = false
    private var synBellJudgment = false
    private var synEmberStorm = false
    private var synNightEclipse = false
    private var synAlchemistJudgment = false
    private var synGoldenVampire = false
    private var synImmortalBastion = false
    private var synShardStorm = false
    private var synPrismRicochet = false
    private var synFrostCataclysm = false
    private var synBloodEcho = false
    private var synOracleHeart = false
    private var synEternalLoop = false
    private var synPhantomFlight = false
    private var shatterCorePerk = false
    private var frostSealPerk = false
    private var thunderSpearPerk = false
    private var executionJudgmentPerk = false
    private var ashIncensePerk = false
    private var eclipseCrescentPerk = false
    private var goldenRipostePerk = false
    private var synShatterStorm = false
    private var synThunderSentence = false
    private var synAshReliquary = false
    private var synEclipseReaper = false
    private var synSolarRiposte = false
    private var shieldBreakerPerk = false
    private var frostBreathPerk = false
    private var aetherVectorPerk = false
    private var synIronBreaker = false
    private var synRimeShatter = false
    private var synUrnPyromancy = false
    private var synAetherAscension = false
    private var synWinterJudgment = false
    private var inNovaBurst = false
    private var inShatterBurst = false
    private var counterWindowTimer = 0f
    private var shotCounter = 0
    private var lastStreakMilestone = 0
    private var critChance = 0f
    var runWeaponLevel = 1
    private var vitalityDropCounter = 0

    // Wave Contracts ("Kontrakt Fali")
    private var contractKind = 0 // 0 = kills, 1 = crits, 2 = alt/bell hits
    private var contractProgress = 0
    private var contractTarget = 6
    private var contractDone = false
    private var contractsCompleted = 0
    private var contractShardsBonus = 0

    val activeEvolutions = mutableListOf<String>()
    val activePacts = mutableListOf<String>()
    val activeSynergies = mutableListOf<String>()
    val activeArtifacts = mutableListOf<Artifact>()

    // Feedback, subtitles & offline Narrator
    var hitMarker = 0f
    var damageFlash = 0f
    var threatArcAngle = 0f
    var threatArcStrength = 0f
    private var subtitleText = ""
    private var subtitleTimer = 0f
    private var narratorBanner = ""
    private var narratorBannerTimer = 0f

    private var lastAdrenalineMilestone = 0
    private var lowShieldNarrated = false

    // Darkest Dungeon Sanity & Iron Crown Resolve system
    var sanity = 100f
    var psycheResolve = PsycheResolve.LUCID
    var madnessIntensity = 0f
    var phantomPulse = 0f
    private var resolveTested = false
    private var whisperText = ""
    private var whisperTimer = 0f
    private var whisperCooldown = 4.5f
    private var dreadEchoCooldown = 5.2f
    private var paranoiaStingerCooldown = 7.5f
    private var phantomSpawnTimer = 3.8f
    private var lastSanityWhisperNarrateTime = -99f
    val phActive = BooleanArray(MAX_PHANTOMS)
    val phKind = IntArray(MAX_PHANTOMS)
    val phX = FloatArray(MAX_PHANTOMS)
    val phY = FloatArray(MAX_PHANTOMS)
    val phZ = FloatArray(MAX_PHANTOMS)
    val phYaw = FloatArray(MAX_PHANTOMS)
    val phLife = FloatArray(MAX_PHANTOMS)
    val phMaxLife = FloatArray(MAX_PHANTOMS)
    val phPhase = FloatArray(MAX_PHANTOMS)
    val phDissolving = BooleanArray(MAX_PHANTOMS)
    val phDissolveProg = FloatArray(MAX_PHANTOMS)
    var activePhantomCount = 0

    // Dynamic screen-space blood splatters & directional damage/madness vignette state (zero-GC)
    var bloodVignetteIntensity = 0f
    var damageHitBiasX = 0f
    var damageHitBiasY = 0f
    private var madnessSplatTimer = 1.8f
    val bsActive = BooleanArray(MAX_BLOOD_SPLATTERS)
    val bsX = FloatArray(MAX_BLOOD_SPLATTERS)
    val bsY = FloatArray(MAX_BLOOD_SPLATTERS)
    val bsRadius = FloatArray(MAX_BLOOD_SPLATTERS)
    val bsAngle = FloatArray(MAX_BLOOD_SPLATTERS)
    val bsStreak = FloatArray(MAX_BLOOD_SPLATTERS)
    val bsLife = FloatArray(MAX_BLOOD_SPLATTERS)
    val bsMaxLife = FloatArray(MAX_BLOOD_SPLATTERS)
    val bsDripSpeed = FloatArray(MAX_BLOOD_SPLATTERS)
    val bsSeed = FloatArray(MAX_BLOOD_SPLATTERS)
    val bsMadness = BooleanArray(MAX_BLOOD_SPLATTERS)
    private var bsCursor = 0

    private val sanityWhispers = arrayOf(
        "Korona czuwa pod twoją czaszką...",
        "Słyszysz je? One już są w środku...",
        "Twoja tarcza to tylko cienkie szkło...",
        "Cień za tobą oddycha w twoim rytmie...",
        "Żadne żelazo nie rozetnie tego, co w umyśle...",
        "Katedra liczy każde uderzenie twego serca...",
        "Nikt stąd nie wychodzi o zdrowych zmysłach...",
        "Spójrz w boki... znowu tam stoi...",
        "Szepty spod krypty wołają cię po imieniu...",
        "Nie ma ratunku. Została tylko pokuta...",
        "Twoje kroki rozbrzmiewają w pustej głowie...",
        "Oko zaćmienia widzi drżenie twoich dłoni...",
        "Krew na ostrzu stygnie szybciej niż strach...",
        "Dlaczego wciąż ufasz własnym oczom?",
        "Spiż dzwonu nie zagłuszy tego, co nadchodzi...",
        "Jeden błąd i mrok zamknie się nad tobą..."
    )

    private var activeChoices: List<UpgradeOption> = emptyList()
    private var lastResult: RunResult? = null
    private var accumulator = 0f
    private var rngState = 0x9E3779B97F4A7C15UL
    private var eliteRngState = 0xD1B54A32D192ED03UL
    private var resultSent = false
    private var lastSnapshotMs = 0L

    // Enemies pool (primitive arrays — zero GC!)
    val eActive = BooleanArray(MAX_ENEMIES)
    val eKind = IntArray(MAX_ENEMIES)
    val eElite = IntArray(MAX_ENEMIES)
    val eStatus = IntArray(MAX_ENEMIES)
    val eX = FloatArray(MAX_ENEMIES)
    val eY = FloatArray(MAX_ENEMIES)
    val eZ = FloatArray(MAX_ENEMIES)
    val eVx = FloatArray(MAX_ENEMIES)
    val eVz = FloatArray(MAX_ENEMIES)
    val eYaw = FloatArray(MAX_ENEMIES)
    val eHp = FloatArray(MAX_ENEMIES)
    val eMaxHp = FloatArray(MAX_ENEMIES)
    val eHitFlash = FloatArray(MAX_ENEMIES)
    val eDissolve = FloatArray(MAX_ENEMIES)
    val eAttackTimer = FloatArray(MAX_ENEMIES)
    val eTelegraph = FloatArray(MAX_ENEMIES)
    val eStunTimer = FloatArray(MAX_ENEMIES)
    val eSlowTimer = FloatArray(MAX_ENEMIES)
    val eMarkTimer = FloatArray(MAX_ENEMIES)
    val eShatterCd = FloatArray(MAX_ENEMIES)
    val ePulsePhase = FloatArray(MAX_ENEMIES)
    val eBossPhase = IntArray(MAX_ENEMIES)
    val eDeathTiltDir = FloatArray(MAX_ENEMIES)
    val eMovePhase = FloatArray(MAX_ENEMIES)
    val eAttackRecoil = FloatArray(MAX_ENEMIES)
    var activeEnemyCount = 0

    // Projectiles pool
    val pActive = BooleanArray(MAX_PROJ)
    val pFriendly = BooleanArray(MAX_PROJ)
    val pHoming = BooleanArray(MAX_PROJ)
    val pExplosive = FloatArray(MAX_PROJ)
    val pX = FloatArray(MAX_PROJ)
    val pY = FloatArray(MAX_PROJ)
    val pZ = FloatArray(MAX_PROJ)
    val pVx = FloatArray(MAX_PROJ)
    val pVy = FloatArray(MAX_PROJ)
    val pVz = FloatArray(MAX_PROJ)
    val pLife = FloatArray(MAX_PROJ)
    val pDmg = FloatArray(MAX_PROJ)
    val pPierce = IntArray(MAX_PROJ)
    val pRadius = FloatArray(MAX_PROJ)
    val pColorR = FloatArray(MAX_PROJ)
    val pColorG = FloatArray(MAX_PROJ)
    val pColorB = FloatArray(MAX_PROJ)
    val pLastHit = IntArray(MAX_PROJ)
    val pVisualKind = IntArray(MAX_PROJ)
    val pHitStyle = IntArray(MAX_PROJ)
    val pGravity = FloatArray(MAX_PROJ)
    val pBounce = IntArray(MAX_PROJ)
    val pBoomerang = FloatArray(MAX_PROJ)
    val pHazardType = IntArray(MAX_PROJ)
    val pSlowSeconds = FloatArray(MAX_PROJ)

    // XP Gems pool (gValue == 99 denotes Crimson Blood Vitality Orb!)
    val gActive = BooleanArray(MAX_GEMS)
    val gX = FloatArray(MAX_GEMS)
    val gY = FloatArray(MAX_GEMS)
    val gZ = FloatArray(MAX_GEMS)
    val gVy = FloatArray(MAX_GEMS)
    val gLife = FloatArray(MAX_GEMS)
    val gValue = IntArray(MAX_GEMS)
    val gPhase = FloatArray(MAX_GEMS)

    // Floating Ritual Relics (0 = Fury, 1 = Blood, 2 = Storm)
    val relActive = BooleanArray(MAX_RELICS)
    val relX = FloatArray(MAX_RELICS)
    val relZ = FloatArray(MAX_RELICS)
    val relKind = IntArray(MAX_RELICS)
    val relLife = FloatArray(MAX_RELICS)

    // Arena hazard pylons & telegraphs
    val hActive = BooleanArray(MAX_HAZARDS)
    val hTimer = FloatArray(MAX_HAZARDS)
    val hAngle = FloatArray(MAX_HAZARDS)
    val hX = FloatArray(MAX_HAZARDS)
    val hZ = FloatArray(MAX_HAZARDS)
    val hRadius = FloatArray(MAX_HAZARDS)
    val hType = IntArray(MAX_HAZARDS)

    var worldEventLabel: String = ""
    var worldEventProgress: Float = 0f

    // Floating 3D damage numbers pool
    val dnActive = BooleanArray(MAX_DMG_NUMS)
    val dnX = FloatArray(MAX_DMG_NUMS)
    val dnY = FloatArray(MAX_DMG_NUMS)
    val dnZ = FloatArray(MAX_DMG_NUMS)
    val dnVy = FloatArray(MAX_DMG_NUMS)
    val dnAmount = IntArray(MAX_DMG_NUMS)
    val dnCrit = BooleanArray(MAX_DMG_NUMS)
    val dnLife = FloatArray(MAX_DMG_NUMS)
    val dnMaxLife = FloatArray(MAX_DMG_NUMS)
    private var dnCursor = 0

    // Particles pool
    val ptActive = BooleanArray(MAX_PARTICLES)
    val ptX = FloatArray(MAX_PARTICLES)
    val ptY = FloatArray(MAX_PARTICLES)
    val ptZ = FloatArray(MAX_PARTICLES)
    val ptVx = FloatArray(MAX_PARTICLES)
    val ptVy = FloatArray(MAX_PARTICLES)
    val ptVz = FloatArray(MAX_PARTICLES)
    val ptLife = FloatArray(MAX_PARTICLES)
    val ptMaxLife = FloatArray(MAX_PARTICLES)
    val ptSize = FloatArray(MAX_PARTICLES)
    val ptR = FloatArray(MAX_PARTICLES)
    val ptG = FloatArray(MAX_PARTICLES)
    val ptB = FloatArray(MAX_PARTICLES)
    // 0 = spark/ember, 1 = blood droplet, 2 = bone shard, 3 = iron flake, 4 = ash puff,
    // 5 = ice crystal splinter, 6 = lightning/void streak, 7 = expanding impact ring
    val ptKind = ByteArray(MAX_PARTICLES)
    private var ptCursor = 0

    // Floor reactive ripples
    val ripX = FloatArray(MAX_RIPPLES)
    val ripZ = FloatArray(MAX_RIPPLES)
    val ripRadius = FloatArray(MAX_RIPPLES)
    val ripStrength = FloatArray(MAX_RIPPLES)
    val ripColorR = FloatArray(MAX_RIPPLES)
    val ripColorG = FloatArray(MAX_RIPPLES)
    val ripColorB = FloatArray(MAX_RIPPLES)
    private var ripCursor = 0

    // Floor scorch / elite death decals ring buffer
    val decX = FloatArray(MAX_DECALS)
    val decZ = FloatArray(MAX_DECALS)
    val decRadius = FloatArray(MAX_DECALS)
    val decAlpha = FloatArray(MAX_DECALS)
    val decKind = FloatArray(MAX_DECALS)
    private var decCursor = 0

    val pylonAngles = floatArrayOf(0.785f, 2.356f, 3.927f, 5.498f)
    val pylonRadius = 11.5f

    init {
        seedAmbientAsh()
    }

    private fun metaRank(u: MetaUpgrade): Int = (metaRanks[u.name] ?: 0).coerceIn(0, u.maxRank)
    private fun hasArtifact(a: Artifact): Boolean = activeArtifacts.contains(a)

    private fun narrate(line: String, urgent: Boolean = false, duration: Float = 3.8f) {
        narratorBanner = line
        narratorBannerTimer = duration
        onNarrate(line, urgent)
    }

    fun startIntroCutscene(launchRunAfter: Boolean) {
        pendingRunAfterIntro = launchRunAfter
        cutsceneTimer = 0f
        cutsceneAct = 0
        cutsceneTitle = "ZAĆMIENIE OTCHŁANI"
        cutsceneSubtitle = "Gdy zgasło ostatnie słońce, Otchłań otworzyła oko."
        mode = GameMode.CUTSCENE_INTRO
        audio.setPaused(false)
        audio.playCutsceneChord(1.0f)
        narrate("Gdy zgasło ostatnie słońce, Otchłań otworzyła swoje oko.", urgent = true, duration = 3.2f)
    }

    fun skipCutscene() {
        when (mode) {
            GameMode.CUTSCENE_INTRO -> {
                if (pendingRunAfterIntro) {
                    pendingRunAfterIntro = false
                    startRun(instant = false)
                } else {
                    mode = GameMode.MENU
                }
            }
            GameMode.CUTSCENE_BOSS -> {
                val finishedSpec = bossCutsceneKind?.bossIntroSpec()
                mode = GameMode.PLAYING
                bossCutsceneFovOffset = 0f
                bossCutsceneShake = 0f
                invulnTimer = max(invulnTimer, 1.0f)
                syncPlayerCamera()
                if (finishedSpec != null) {
                    showSubtitle(finishedSpec.title, 2.0f)
                }
                audio.playBossRoar(finishedSpec?.roarPitch ?: 1f)
            }
            else -> Unit
        }
    }

    fun startRun(instant: Boolean = false) {
        val pc = settings.selectedClass
        val wep = settings.effectiveWeapon()
        activeStage = settings.effectiveStage()
        activeModeType = settings.effectiveModeType()
        stageEndless = activeModeType == GameModeType.ENDLESS || settings.endlessMode
        stageCleared = false
        stageStarsEarned = 0
        stageRewardShards = 0
        stagePyreTimer = 0f
        stageBossSpawned = false
        totemsDestroyedCount = 0
        totemsTotalCount = 0
        damageTakenThisStage = 0
        tutorialElapsed = 0f
        dashUsedInRun = false
        bellUsedInRun = false
        altUsedInRun = false
        bossRushIndex = 0
        bossRushNextTimer = 0f
        reaperUltShieldCd = 0f
        lancerDashFrenzyTimer = 0f
        wardenAegisActive = false

        if (activeModeType == GameModeType.DAILY_GAUNTLET) {
            val cfg = DailyChallengeGenerator.forEpochDay(DailyChallengeGenerator.currentEpochDay())
            dailyConfig = cfg
            activeModifiers = (cfg.modifiers + RunModifier.parseSet(settings.activeRunModifiers)).toSet()
        } else {
            dailyConfig = null
            activeModifiers = RunModifier.parseSet(settings.activeRunModifiers).toSet()
        }

        resetPools()
        px = 0f; pz = 18.5f
        py = ArenaLayout.groundHeightAt(px, pz)
        vx = 0f; vy = 0f; vz = 0f
        yaw = 0f; pitch = -0.02f
        grounded = true
        maxJumps = if (hasTalent(ClassTalent.ORACLE_VEIL_STEP)) 3 else 2
        jumpsRemaining = maxJumps
        coyoteTimer = 0f
        jumpBufferTimer = 0f
        dashBufferTimer = 0f
        dashTimer = 0f
        dashCooldown = 0f
        val wraithTier = bestiaryTier(EnemyKind.WRAITH)
        dashCooldownBase = (if (pc == PlayerClass.WANDERER) 0.88f else 1.12f) *
            (1f - wraithTier * 0.06f) *
            (if (hasTalent(ClassTalent.WANDERER_PILGRIM_STRIDE)) 0.85f else 1f) *
            (if (RunModifier.OVERCHARGED_BELL in activeModifiers) 0.70f else 1f)

        val shellRank = metaRank(MetaUpgrade.WARD_SHELL)
        val bonusShield = (if (shellRank >= 3) 1f else 0f) + (if (shellRank >= 5) 1f else 0f) +
            (if (hasTalent(ClassTalent.WARDEN_IRON_STANCE)) 1f else 0f)
        val glassDelta = if (RunModifier.GLASS_CANNON in activeModifiers) 1f else 0f
        maxShield = max(1f, pc.maxShield + bonusShield + settings.difficulty.bonusShield - glassDelta)
        shield = maxShield
        invulnTimer = 1.6f
        ultCharge = (if (activeModeType == GameModeType.TRAINING_FORGE) 1f else (0.20f + metaRank(MetaUpgrade.ECLIPSE_WILL) * 0.12f)).coerceAtMost(1f)
        ultActiveTimer = 0f
        bellCharge = 1f
        altFireCharge = 1f
        fireTimer = 0f
        hitstopTimer = 0f
        slowMoTimer = 0f
        closeKillsCounter = 0
        leechKillsCounter = 0
        frenzyTimer = 0f
        relicSpawnTimer = 14f
        shrineActive = false
        shrineSpawnTimer = 16f
        airSlamArmed = false
        burnAuraTimer = 0f

        fovDeg = 76f
        strafeTilt = 0f
        landingDip = 0f
        weaponRecoil = 0f
        weaponTriggerPull = 0f
        weaponBoltSlide = 0f
        weaponChamberGlow = 0f
        dashWeaponTilt = 0f
        recoilPitchOffset = 0f
        recoilRollOffset = 0f
        shakeMag = 0f
        bloodEmber = 0f
        tempoMultiplier = 1f
        maxTempoReached = 1f
        adrenalineActive = false
        pylonBoostActive = false
        lastFlashStrength = 0f
        speedPulse = 0f
        shockwaveDistort = 0f
        chromaticAberration = 0f
        heavyDamageDistort = 0f
        criticalHealthIntensity = 0f
        weaponImpactIntensity = 0f
        weaponImpactX = 0f
        weaponImpactY = 1.2f
        weaponImpactZ = 0f
        weaponImpactColorR = 1.4f
        weaponImpactColorG = 0.55f
        weaponImpactColorB = 0.25f
        weaponImpactAge = 0f
        weaponFirePulse = 0f
        weaponFireAberration = 0f
        weaponFireColorR = 1.4f
        weaponFireColorG = 0.72f
        weaponFireColorB = 0.28f
        perfectDashFlash = 0f
        parryFlash = 0f
        sanity = 100f
        psycheResolve = PsycheResolve.LUCID
        madnessIntensity = 0f
        phantomPulse = 0f
        resolveTested = false
        whisperText = ""
        whisperTimer = 0f
        whisperCooldown = 4.5f
        dreadEchoCooldown = 5.2f
        paranoiaStingerCooldown = 7.5f
        phantomSpawnTimer = 3.8f
        lastSanityWhisperNarrateTime = -99f
        phActive.fill(false)
        phDissolving.fill(false)
        phDissolveProg.fill(0f)
        activePhantomCount = 0
        bloodVignetteIntensity = 0f
        damageHitBiasX = 0f
        damageHitBiasY = 0f
        madnessSplatTimer = 1.8f
        bsActive.fill(false)
        bsCursor = 0

        runTime = 0f
        wave = 1
        gems = 0
        xp = 0f
        xpToNext = 7f
        level = 1
        streak = 0
        streakTimer = 0f
        maxStreak = 0
        comboHits = 0
        comboTimer = 0f
        maxCombo = 0
        lastComboMilestone = 0
        kills = 0
        elitesKilled = 0
        bossesKilled = 0
        runKillsByKind.fill(0)
        perfectDashes = 0
        parries = 0
        lastAdrenalineMilestone = 0
        lowShieldNarrated = false
        activeBossSlot = -1
        activeMiniBossSlot = -1
        bossCutsceneFocusIdx = -1
        bossCutsceneKind = null
        bossCutsceneDuration = BOSS_CUTSCENE_DURATION
        bossCutsceneFovOffset = 0f
        bossCutsceneShake = 0f
        cutsceneClassification = ""
        seenBossIntros.clear()
        lastBossWave = 0
        lastMiniBossWave = 0
        val greedRank = metaRank(MetaUpgrade.GREED_SHARDS)
        rerollsRemaining = if (activeModeType == GameModeType.TRAINING_FORGE) 9 else {
            2 + (if (greedRank >= 3) 1 else 0) + (if (greedRank >= 5) 1 else 0)
        }
        currentMutator = ArenaMutator.NONE
        eliteSeed = dailyConfig?.seed ?: ((System.nanoTime() xor 0x5A5A3C3CL) and 0x7FFFFFFFL)
        rngState = (eliteSeed.toULong() shl 1) xor 0x9E3779B97F4A7C15UL
        eliteRngState = (eliteSeed.toULong() shl 17) xor 0x9E3779B97F4A7C15UL
        spawnTimer = 1.05f

        val bellBase = if (pc == PlayerClass.CANTOR) 9.8f else 13f
        val cultistBellBonus = bestiaryTier(EnemyKind.CULTIST) * 0.6f
        bellCooldownSec = max(
            4.2f,
            (bellBase - metaRank(MetaUpgrade.BELL_ECHO) * 1.1f - cultistBellBonus) *
                (if (hasTalent(ClassTalent.CANTOR_BELL_CONVERGENCE)) 0.80f else 1f) *
                (if (RunModifier.OVERCHARGED_BELL in activeModifiers) 0.70f else 1f)
        )
        atmosphereArc = 0f

        val critRank = metaRank(MetaUpgrade.CRIT_MASTERY)
        val altRank = metaRank(MetaUpgrade.ALCHEMIST_ALT)
        dmgMult = (1f + metaRank(MetaUpgrade.EMBER_POWER) * 0.06f) *
            (if (RunModifier.GLASS_CANNON in activeModifiers) 1.35f else 1f) *
            (if (hasTalent(ClassTalent.WANDERER_EMBER_EDGE)) 1.14f else 1f) *
            (if (hasTalent(ClassTalent.REAPER_GORE_HARVEST)) 1.18f else 1f) *
            (if (hasTalent(ClassTalent.CANTOR_RESONANT_HYMN)) 1.16f else 1f) *
            (if (hasTalent(ClassTalent.PENITENT_BLOOD_FERVOR)) 1.12f else 1f) *
            (if (hasTalent(ClassTalent.WARDEN_BASTION_CALIBRE)) 1.15f else 1f)
        fireRateMult = 1f + metaRank(MetaUpgrade.RITUAL_HASTE) * 0.05f
        moveMult = (1f + bestiaryTier(EnemyKind.WRAITH) * 0.05f) *
            (if (hasTalent(ClassTalent.WANDERER_PILGRIM_STRIDE)) 1.12f else 1f) *
            (if (hasTalent(ClassTalent.REAPER_SCYTHE_GALE)) 1.08f else 1f)
        gemMagnetBonus = metaRank(MetaUpgrade.SOUL_MAGNET) * 2.0f + bestiaryTier(EnemyKind.SENTINEL) * 1.5f +
            (if (RunModifier.ASH_GREED in activeModifiers) -2.0f else 0f)
        pierceCount = (if (pc == PlayerClass.LANCER) 2 else 0) +
            (if (hasTalent(ClassTalent.LANCER_PIERCING_STAR)) 1 else 0)
        critChance = (critRank * 0.06f +
            (if (hasTalent(ClassTalent.WANDERER_EMBER_EDGE)) 0.08f else 0f) +
            (if (hasTalent(ClassTalent.ORACLE_TWIN_STAR)) 0.12f else 0f)).coerceAtMost(0.75f)
        critBonusMult = critRank * 0.06f +
            (if (hasTalent(ClassTalent.LANCER_PIERCING_STAR)) 0.18f else 0f)
        altFireCdMult = (1f - bestiaryTier(EnemyKind.SERAPH) * 0.07f - altRank * 0.07f).coerceAtLeast(0.50f)
        altFireDmgMult = (1f + altRank * 0.10f) *
            (if (hasTalent(ClassTalent.LANCER_SOLAR_SPEAR)) 1.25f else 1f)
        altFireNova = false
        slowOnHit = pc == PlayerClass.CANTOR
        markOnHit = pc == PlayerClass.ORACLE_HUNTER
        bloodPact = false
        whisperPact = false
        shadowPact = false
        twinBolts = false
        executeLowHp = false
        chainSpark = false
        eclipseXpBoost = false
        bellShieldBurst = false
        sunBurnAura = false
        vitalLeechPerk = false
        titanSlayer = false
        parryBoost = false
        berserkTempo = false
        ultSurge = false
        frostNovaPerk = false
        bloodNovaPerk = false
        ricochetPerk = false
        altEchoPerk = false
        synBloodLance = false
        synBellJudgment = false
        synEmberStorm = false
        synNightEclipse = false
        synAlchemistJudgment = false
        synGoldenVampire = false
        synImmortalBastion = false
        synShardStorm = false
        synPrismRicochet = false
        synFrostCataclysm = false
        synBloodEcho = false
        synOracleHeart = false
        synEternalLoop = false
        synPhantomFlight = false
        shatterCorePerk = false
        frostSealPerk = false
        thunderSpearPerk = false
        executionJudgmentPerk = false
        ashIncensePerk = false
        eclipseCrescentPerk = false
        goldenRipostePerk = false
        synShatterStorm = false
        synThunderSentence = false
        synAshReliquary = false
        synEclipseReaper = false
        synSolarRiposte = false
        shieldBreakerPerk = false
        frostBreathPerk = false
        aetherVectorPerk = false
        synIronBreaker = false
        synRimeShatter = false
        synUrnPyromancy = false
        synAetherAscension = false
        synWinterJudgment = false
        inNovaBurst = false
        inShatterBurst = false
        counterWindowTimer = 0f
        shotCounter = 0
        lastStreakMilestone = 0
        runWeaponLevel = 1
        vitalityDropCounter = 0
        eShatterCd.fill(0f)

        // Forged Rune weapon-start bonuses
        if (wep == WeaponDef.VOID_LANCE && hasForgedRune(ForgedRune.BLOOD_LANCE)) {
            dmgMult *= 1.15f
        }
        if (wep == WeaponDef.BELL_CANTOR && hasForgedRune(ForgedRune.BELL_RESONANCE)) {
            bellCooldownSec = max(4.2f, bellCooldownSec - 1.5f)
        }
        if (wep == WeaponDef.RELIC_RIFLE && hasForgedRune(ForgedRune.EMBER_TYPHOON)) {
            bloodEmber = 0.45f
        }
        if (wep == WeaponDef.STORM_GLAIVE && hasForgedRune(ForgedRune.STORM_CONDUIT)) {
            dmgMult *= 1.18f
            fireRateMult *= 1.12f
            chainSpark = true
        }
        if (wep == WeaponDef.ASH_CENSER && hasForgedRune(ForgedRune.ASH_INCENSE)) {
            ashIncensePerk = true
            slowOnHit = true
        }
        if (wep == WeaponDef.ECLIPSE_SCYTHE && hasForgedRune(ForgedRune.ECLIPSE_HARVEST)) {
            pierceCount += 1
            dmgMult *= 1.15f
        }
        if (wep == WeaponDef.IMPALE_REPEATER && hasForgedRune(ForgedRune.IMPALE_ANCHOR)) {
            dmgMult *= 1.18f
            pierceCount += 1
        }
        if (wep == WeaponDef.RIME_CONDUIT && hasForgedRune(ForgedRune.RIME_CRYSTAL)) {
            dmgMult *= 1.16f
            slowOnHit = true
        }
        if (wep == WeaponDef.PRISM_SPLITTER && hasForgedRune(ForgedRune.PRISM_REFLECTION)) {
            ricochetPerk = true
            critChance = min(0.85f, critChance + 0.08f)
        }
        if (wep == WeaponDef.PENANCE_RIPPER && hasForgedRune(ForgedRune.RIPPER_BLEED)) {
            pierceCount += 1
            dmgMult *= 1.14f
        }
        contractsCompleted = 0
        contractShardsBonus = 0
        rollWaveContract(wave = 1)
        activeEvolutions.clear()
        activePacts.clear()
        activeSynergies.clear()
        activeArtifacts.clear()
        activeChoices = emptyList()
        lastResult = null
        resultSent = false
        hitMarker = 0f
        damageFlash = 0f
        threatArcStrength = 0f
        subtitleText = ""
        subtitleTimer = 0f
        narratorBanner = ""
        narratorBannerTimer = 0f

        input.firing = false
        input.moveX = 0f
        input.moveY = 0f
        input.pendingYawDelta = 0f
        input.pendingPitchDelta = 0f
        input.jumpPressed = false
        input.dashPressed = false
        input.ultPressed = false
        input.bellPressed = false
        input.altFirePressed = false

        seedAmbientAsh()
        spawnArenaUrns(resetAll = true)
        if (activeModeType == GameModeType.CAMPAIGN && activeStage.totemCount > 0) {
            spawnStageTotems(activeStage.totemCount)
        }
        if (activeModeType == GameModeType.BOSS_RUSH) {
            bossRushNextTimer = 0.6f
        } else {
            spawnWaveOpening()
        }

        if (instant) {
            mode = GameMode.PLAYING
            flyInTimer = FLY_IN_DURATION
            syncPlayerCamera()
        } else {
            mode = GameMode.FLY_IN
            flyInTimer = 0f
            val entryLine = when (activeModeType) {
                GameModeType.DAILY_GAUNTLET -> dailyConfig?.dayLabel?.uppercase() ?: "PRÓBA DNIA"
                GameModeType.BOSS_RUSH -> "SĄD BOSSÓW · 6 PRÓB"
                GameModeType.TRAINING_FORGE -> "KUŹNIA PRÓB · ARENA TRENINGOWA"
                else -> when (settings.arena) {
                    ArenaType.OPEN_ABYSS -> "OTCHŁAŃ ROZSTĘPUJE SIĘ"
                    ArenaType.CATHEDRAL -> "KATEDRA DZWONU PRZEBUDZA SIĘ"
                    ArenaType.ECLIPSE_ALTAR -> "ZAĆMIENIE POCHŁANIA OŁTARZ"
                }
            }
            showSubtitle(entryLine, 2.2f)
            narrate("${pc.displayName} wkracza z bronią: ${wep.title}. Niech rozpocznie się próba.", urgent = true)
        }
        audio.setPaused(false)
        audio.playCathedralVoice()
    }

    fun selectChoice(option: UpgradeOption) {
        if (option.id.startsWith("art_")) {
            val artName = option.id.removePrefix("art_")
            val art = Artifact.entries.firstOrNull { it.name == artName }
            if (art != null) grantArtifact(art)
        } else {
            when (option.id) {
                "evo_lance" -> { pierceCount += 2; dmgMult *= 1.18f; activeEvolutions.add("Lanca") }
                "evo_sickle" -> { slowOnHit = true; fireRateMult *= 1.12f; activeEvolutions.add("Sierp") }
                "evo_star" -> { markOnHit = true; gemMagnetBonus += 5f; activeEvolutions.add("Gwiazda") }
                "evo_aegis" -> { maxShield += 1f; shield = min(maxShield, shield + 1.5f); activeEvolutions.add("Tarcza Fazowa") }
                "evo_ember" -> { fireRateMult *= 1.24f; bloodEmber = max(bloodEmber, 0.55f); activeEvolutions.add("Żar Serii") }
                "evo_bell" -> { bellCooldownSec = max(4.8f, bellCooldownSec - 2.6f); bellCharge = 1f; activeEvolutions.add("Echo Dzwonu") }
                "evo_twin" -> { twinBolts = true; dmgMult *= 1.08f; activeEvolutions.add("Bliźniacze Strzały") }
                "evo_venom" -> { executeLowHp = true; dmgMult *= 1.12f; activeEvolutions.add("Żądło Pustki") }
                "evo_spark" -> { chainSpark = true; fireRateMult *= 1.08f; activeEvolutions.add("Grzmot Serii") }
                "evo_eclipse" -> { eclipseXpBoost = true; gemMagnetBonus += 6f; activeEvolutions.add("Sfera Zaćmienia") }
                "evo_bastion" -> { bellShieldBurst = true; maxShield += 1f; shield = min(maxShield, shield + 1f); activeEvolutions.add("Korona Bazaltu") }
                "evo_alt_cd" -> { altFireCdMult *= 0.72f; altFireDmgMult *= 1.22f; altFireCharge = 1f; activeEvolutions.add("Rytm Alchemii") }
                "evo_alt_nova" -> { altFireNova = true; altFireDmgMult *= 1.15f; activeEvolutions.add("Odłamek Relikwii") }
                "evo_pierce_crit" -> { pierceCount += 1; critBonusMult += 0.25f; activeEvolutions.add("Grot Zaćmienia") }
                "evo_wind_step" -> { moveMult *= 1.14f; dashCooldownBase *= 0.85f; activeEvolutions.add("Krok Cienia") }
                "evo_titan_slayer" -> { titanSlayer = true; dmgMult *= 1.10f; activeEvolutions.add("Zguba Kolosów") }
                "evo_vital_leech" -> { vitalLeechPerk = true; activeEvolutions.add("Krwiopijca") }
                "evo_sun_aura" -> { sunBurnAura = true; activeEvolutions.add("Płomień Katedry") }
                "evo_glass_burst" -> { twinBolts = true; dmgMult *= 1.18f; activeEvolutions.add("Kryształowa Fala") }
                "evo_parry_god" -> { parryBoost = true; bellCooldownSec = max(4.4f, bellCooldownSec - 1.2f); activeEvolutions.add("Mistrz Dzwonu") }
                "evo_acrobat" -> { maxJumps = max(maxJumps, 3); jumpsRemaining = maxJumps; moveMult *= 1.06f; activeEvolutions.add("Taniec Pustki") }
                "evo_ult_surge" -> { ultSurge = true; ultCharge = min(1f, ultCharge + 0.35f); activeEvolutions.add("Pętla Zaćmienia") }
                "evo_magnet_gold" -> { eclipseXpBoost = true; gemMagnetBonus += 8f; activeEvolutions.add("Złoty Relikwiarz") }
                "evo_berserk" -> { berserkTempo = true; fireRateMult *= 1.10f; activeEvolutions.add("Furia Krawędzi") }
                "evo_ricochet" -> { ricochetPerk = true; pierceCount += 1; dmgMult *= 1.12f; activeEvolutions.add("Odbicie Pustki") }
                "evo_frost_nova" -> { frostNovaPerk = true; slowOnHit = true; activeEvolutions.add("Mroźna Nova") }
                "evo_alt_echo" -> { altEchoPerk = true; altFireDmgMult *= 1.28f; activeEvolutions.add("Pogłos Relikwii") }
                "evo_crit_surge" -> { critChance = min(0.75f, critChance + 0.14f); critBonusMult += 0.22f; activeEvolutions.add("Oko Zagłady") }
                "evo_blood_nova" -> { bloodNovaPerk = true; dmgMult *= 1.08f; activeEvolutions.add("Rozbłysk Krwi") }
                "evo_cascade" -> { fireRateMult *= 1.18f; bloodEmber = max(bloodEmber, 0.45f); activeEvolutions.add("Kaskada Żaru") }
                "evo_shatter_core" -> { shatterCorePerk = true; dmgMult *= 1.10f; activeEvolutions.add("Rdzeń Rozłamu") }
                "evo_frost_seal" -> { frostSealPerk = true; slowOnHit = true; activeEvolutions.add("Pieczęć Mrozu") }
                "evo_thunder_spear" -> { thunderSpearPerk = true; chainSpark = true; fireRateMult *= 1.08f; activeEvolutions.add("Włócznia Gromu") }
                "evo_judgment" -> { executionJudgmentPerk = true; critBonusMult += 0.18f; activeEvolutions.add("Sąd Katowski") }
                "evo_ash_incense" -> { ashIncensePerk = true; slowOnHit = true; activeEvolutions.add("Kadzidło Popiołu") }
                "evo_crescent_blade" -> { eclipseCrescentPerk = true; pierceCount += 1; activeEvolutions.add("Ostrze Półksiężyca") }
                "evo_solar_riposte" -> { goldenRipostePerk = true; critChance = min(0.80f, critChance + 0.08f); activeEvolutions.add("Złota Riposta") }
                "evo_storm_stride" -> { moveMult *= 1.10f; dashCooldownBase *= 0.88f; chainSpark = true; activeEvolutions.add("Krok Burzy") }
                "evo_ember_brand" -> { markOnHit = true; dmgMult *= 1.12f; activeEvolutions.add("Żelazne Piętno") }
                "evo_bell_shatter" -> { bellCooldownSec = max(4.2f, bellCooldownSec - 1.6f); shatterCorePerk = true; activeEvolutions.add("Pęknięcie Spiżu") }
                "evo_shield_breaker" -> { shieldBreakerPerk = true; dmgMult *= 1.10f; activeEvolutions.add("Pogromca Tarcz") }
                "evo_frost_breath" -> { frostBreathPerk = true; slowOnHit = true; critChance = min(0.85f, critChance + 0.10f); activeEvolutions.add("Lodowy Oddech") }
                "evo_aether_vector" -> { aetherVectorPerk = true; activeEvolutions.add("Wektor Eteru") }
                "pact_blood" -> { bloodPact = true; dmgMult *= 1.48f; maxShield = max(1f, maxShield - 1f); shield = min(shield, maxShield); activePacts.add("Pakt Krwi") }
                "pact_whisper" -> { whisperPact = true; moveMult *= 1.22f; ultCharge = min(1f, ultCharge + 0.45f); activePacts.add("Pakt Szeptu") }
                "pact_shadow" -> { shadowPact = true; fireRateMult *= 1.32f; gemMagnetBonus += 7f; activePacts.add("Pakt Cienia") }
                "pact_glass" -> { dmgMult *= 1.55f; maxShield = max(1f, maxShield - 1f); shield = min(shield, maxShield); activePacts.add("Pakt Szkła") }
                "pact_ash" -> { dmgMult *= 1.35f; gemMagnetBonus = max(-2f, gemMagnetBonus - 2f); ashIncensePerk = true; slowOnHit = true; activePacts.add("Pakt Popiołu") }
                "pact_shadow_mark" -> { critChance = min(0.85f, critChance + 0.20f); markOnHit = true; maxShield = max(1f, maxShield - 1f); shield = min(shield, maxShield); activePacts.add("Piętno Cienia") }
                "pact_chaos" -> {
                    activePacts.add("Pakt Chaosu")
                    fireRateMult *= 1.22f
                    val avail = Artifact.entries.filter { !activeArtifacts.contains(it) }
                    if (avail.isNotEmpty()) grantArtifact(avail[(randFloat() * avail.size).toInt().coerceIn(0, avail.size - 1)])
                }
            }
            evaluateSynergies()
            runWeaponLevel = (1 + activeEvolutions.size / 2).coerceIn(1, 4)
        }
        activeChoices = emptyList()
        mode = GameMode.PLAYING
        adjustSanity(14f)
        triggerRipple(px, pz, 0.78f, 0.42f, 1.0f, 1.1f)
        audio.setPaused(false)
        audio.playUpgrade()
        showSubtitle(option.title.uppercase(), 1.8f)
    }

    fun rerollChoices() {
        if (mode != GameMode.CHOICE || rerollsRemaining <= 0) return
        rerollsRemaining--
        audio.playUpgrade()
        when (currentChoicePoolMode) {
            ChoiceKind.ARTIFACT -> presentArtifactChoices(keepMode = true)
            ChoiceKind.PACT -> presentChoices(forcePact = true)
            else -> presentChoices(forcePact = false)
        }
    }

    private fun grantArtifact(art: Artifact) {
        if (activeArtifacts.contains(art)) return
        activeArtifacts.add(art)
        when (art) {
            Artifact.BASALT_HEART -> { maxShield += 1f; shield = min(maxShield, shield + 1f) }
            Artifact.VOID_PENDULUM -> { altFireCdMult *= 0.82f; dashCooldownBase *= 0.82f; bellCooldownSec = max(4.2f, bellCooldownSec * 0.84f) }
            Artifact.SHADOW_FEATHER -> { maxJumps = max(maxJumps, 3); jumpsRemaining = maxJumps }
            Artifact.GLASS_LANCE -> { dmgMult *= 1.32f; pierceCount += 1 }
            Artifact.ALCHEMIST_ORB -> { eclipseXpBoost = true; gemMagnetBonus += 5f }
            Artifact.SHATTER_PRISM -> { critChance = min(0.85f, critChance + 0.12f) }
            Artifact.THUNDER_RELIQUARY -> { chainSpark = true }
            Artifact.ABYSS_THORN -> { markOnHit = true }
            Artifact.SUN_DIADEM -> { goldenRipostePerk = true }
            Artifact.CRYO_RELIQUARY -> { slowOnHit = true; frostSealPerk = true }
            Artifact.BLOOD_URN_SEAL -> { dmgMult *= 1.08f }
            else -> Unit
        }
        narrate("Artefakt przebudzony: ${art.title}.", urgent = false)
    }

    private fun evaluateSynergies() {
        for (syn in SynergyDef.entries) {
            if (activeSynergies.contains(syn.title) || !syn.matches(activeEvolutions, activePacts)) continue
            activeSynergies.add(syn.title)
            when (syn) {
                SynergyDef.BLOOD_LANCE -> {
                    synBloodLance = true
                    dmgMult *= 1.28f
                    pierceCount += 1
                }
                SynergyDef.BELL_JUDGMENT -> {
                    synBellJudgment = true
                    bellCooldownSec = max(4.2f, bellCooldownSec - 1.5f)
                    shield = maxShield
                }
                SynergyDef.EMBER_STORM -> {
                    synEmberStorm = true
                    fireRateMult *= 1.20f
                }
                SynergyDef.NIGHT_ECLIPSE -> {
                    synNightEclipse = true
                    gemMagnetBonus += 8f
                    moveMult *= 1.12f
                }
                SynergyDef.ALCHEMIST_JUDGMENT -> {
                    synAlchemistJudgment = true
                    altFireCdMult *= 0.78f
                    altFireDmgMult *= 1.25f
                }
                SynergyDef.GOLDEN_VAMPIRE -> {
                    synGoldenVampire = true
                    dmgMult *= 1.18f
                    shield = min(maxShield, shield + 1f)
                }
                SynergyDef.IMMORTAL_BASTION -> {
                    synImmortalBastion = true
                    maxShield += 1f
                    shield = maxShield
                }
                SynergyDef.SHARD_STORM -> {
                    synShardStorm = true
                    dmgMult *= 1.22f
                }
                SynergyDef.PRISM_RICOCHET -> {
                    synPrismRicochet = true
                    critBonusMult += 0.20f
                }
                SynergyDef.FROST_CATACLYSM -> {
                    synFrostCataclysm = true
                    dmgMult *= 1.18f
                }
                SynergyDef.BLOOD_ECHO -> {
                    synBloodEcho = true
                }
                SynergyDef.ORACLE_HEART -> {
                    synOracleHeart = true
                    critChance = min(0.80f, critChance + 0.10f)
                }
                SynergyDef.ETERNAL_LOOP -> {
                    synEternalLoop = true
                    fireRateMult *= 1.15f
                }
                SynergyDef.PHANTOM_FLIGHT -> {
                    synPhantomFlight = true
                    moveMult *= 1.12f
                }
                SynergyDef.SHATTER_STORM -> {
                    synShatterStorm = true
                    shatterCorePerk = true
                }
                SynergyDef.THUNDER_SENTENCE -> {
                    synThunderSentence = true
                    critBonusMult += 0.15f
                }
                SynergyDef.ASH_RELIQUARY -> {
                    synAshReliquary = true
                    ashIncensePerk = true
                    slowOnHit = true
                    markOnHit = true
                }
                SynergyDef.ECLIPSE_REAPER -> {
                    synEclipseReaper = true
                    dmgMult *= 1.20f
                }
                SynergyDef.SOLAR_RIPOSTE -> {
                    synSolarRiposte = true
                    critBonusMult += 0.25f
                }
                SynergyDef.IRON_BREAKER -> {
                    synIronBreaker = true
                    dmgMult *= 1.22f
                }
                SynergyDef.RIME_SHATTER -> {
                    synRimeShatter = true
                    slowOnHit = true
                    critChance = min(0.85f, critChance + 0.14f)
                }
                SynergyDef.URN_PYROMANCY -> {
                    synUrnPyromancy = true
                }
                SynergyDef.AETHER_ASCENSION -> {
                    synAetherAscension = true
                }
                SynergyDef.WINTER_JUDGMENT -> {
                    synWinterJudgment = true
                }
            }
            showSubtitle("SYNERGIA: ${syn.title.uppercase()}", 2.6f)
            narrate("Przebudzono synergię: ${syn.title}!", urgent = false)
            audio.playBell()
        }
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        menuOrbitTime += dt

        if (mode == GameMode.CODEX) {
            codexYaw += input.codexDragYaw * 0.0085f + dt * 0.45f
            codexPitch = (codexPitch + input.codexDragPitch * 0.005f).coerceIn(-0.45f, 0.65f)
            input.codexDragYaw = 0f
            input.codexDragPitch = 0f
            updateParticlesOnly(dt * 0.7f)
            return
        }

        if (mode == GameMode.CUTSCENE_INTRO) {
            cutsceneTimer += dt
            val prevAct = cutsceneAct
            val act = when {
                cutsceneTimer < 3.1f -> 0
                cutsceneTimer < 6.2f -> 1
                else -> 2
            }
            cutsceneAct = act
            if (act != prevAct) {
                when (act) {
                    1 -> {
                        cutsceneTitle = "KATEDRA DZWONU"
                        cutsceneSubtitle = "Kto uderzy w brąz, rozbije mrok i odbije gniew bóstw."
                        audio.playBell()
                        narrate("Kto uderzy w brązowy dzwon, ten odbije gniew dawnych bóstw.", urgent = true)
                    }
                    2 -> {
                        cutsceneTitle = "WEJŚCIE W OTCHŁAŃ"
                        cutsceneSubtitle = "Przyspieszaj rytm. Nie daj się dogonić zaćmieniu."
                        audio.playCutsceneChord(1.26f)
                        narrate("Przyspieszaj krok i nie pozwól, by dogoniło cię zaćmienie.", urgent = true)
                    }
                }
            }
            camX = sin(cutsceneTimer * 0.35f) * 18f
            camZ = cos(cutsceneTimer * 0.35f) * 18f
            camY = 8.5f - (cutsceneTimer / INTRO_CUTSCENE_DURATION) * 3.2f
            camYaw = atan2(-camX, -camZ)
            camPitch = -0.28f
            atmosphereArc = (cutsceneTimer / INTRO_CUTSCENE_DURATION) * 0.65f
            updateParticlesOnly(dt)
            if (cutsceneTimer >= INTRO_CUTSCENE_DURATION) {
                skipCutscene()
            }
            return
        }

        if (mode == GameMode.CUTSCENE_BOSS) {
            cutsceneTimer += dt
            val bIdx = bossCutsceneFocusIdx
            val spec = bossCutsceneKind?.bossIntroSpec()
            val dur = bossCutsceneDuration.coerceAtLeast(0.5f)
            val u = (cutsceneTimer / dur).coerceIn(0f, 1f)
            cutsceneAct = when {
                u < 0.42f -> 0
                u < 0.85f -> 1
                else -> 2
            }
            if (bIdx in 0 until MAX_ENEMIES && eActive[bIdx] && spec != null) {
                updateBossCutsceneCamera(u, spec, eX[bIdx], eY[bIdx], eZ[bIdx])
            }
            updateRipplesAndDecals(dt)
            updateParticlesOnly(dt)
            if (cutsceneTimer >= dur || bIdx !in 0 until MAX_ENEMIES || !eActive[bIdx]) {
                mode = GameMode.PLAYING
                bossCutsceneFovOffset = 0f
                bossCutsceneShake = 0f
                invulnTimer = max(invulnTimer, 1.0f)
                syncPlayerCamera()
                showSubtitle(spec?.title ?: "ARCHON ZAĆMIENIA", 2.2f)
            }
            return
        }

        if (mode == GameMode.MENU || mode == GameMode.OPTIONS) {
            val parX = input.menuParallaxX * 1.8f
            val parY = input.menuParallaxY * 0.9f
            camX = sin(menuOrbitTime * 0.18f) * 24.5f + parX
            camZ = cos(menuOrbitTime * 0.18f) * 24.5f
            camY = 8.4f + sin(menuOrbitTime * 0.30f) * 1.2f + parY
            camYaw = atan2(-camX, -camZ)
            camPitch = -0.24f
            atmosphereArc = if (settings.arena == ArenaType.ECLIPSE_ALTAR) 0.72f else 0.14f + sin(menuOrbitTime * 0.12f) * 0.08f
            criticalHealthIntensity = 0f
            heavyDamageDistort = 0f
            weaponImpactIntensity = 0f
            weaponFirePulse = 0f
            weaponFireAberration = 0f
            weaponBoltSlide = 0f
            weaponChamberGlow = 0f
            dashWeaponTilt = 0f
            recoilPitchOffset = 0f
            recoilRollOffset = 0f
            madnessIntensity = 0f
            phantomPulse = 0f
            whisperTimer = 0f
            dreadEchoCooldown = 5.2f
            paranoiaStingerCooldown = 7.5f
            phActive.fill(false)
            phDissolving.fill(false)
            phDissolveProg.fill(0f)
            activePhantomCount = 0
            bloodVignetteIntensity = 0f
            damageHitBiasX = 0f
            damageHitBiasY = 0f
            bsActive.fill(false)
            updateRipplesAndDecals(dt)
            updateParticlesOnly(dt)
            audio.setPaused(false)
            audio.updateMix(
                settings.sfxVolume, settings.droneVolume, settings.cathedralVoices,
                settings.arena, 0.1f, 0f, false, 1f, false, 0f
            )
            return
        }

        if (mode == GameMode.PAUSED || mode == GameMode.CHOICE) {
            audio.setPaused(true)
            return
        }

        if (mode == GameMode.DEAD) {
            updateRipplesAndDecals(dt)
            updateBloodSplatters(dt * 0.65f)
            updateParticlesOnly(dt * 0.5f)
            damageFlash = max(0f, damageFlash - dt * 1.4f)
            chromaticAberration = max(0f, chromaticAberration - dt * 1.1f)
            heavyDamageDistort = max(0f, heavyDamageDistort - dt * 0.9f)
            shockwaveDistort = max(0f, shockwaveDistort - dt * 1.4f)
            weaponImpactIntensity = max(0f, weaponImpactIntensity - dt * 2.5f)
            weaponImpactAge += dt
            weaponFirePulse = max(0f, weaponFirePulse - dt * 4.5f)
            weaponFireAberration = max(0f, weaponFireAberration - dt * 5.2f)
            criticalHealthIntensity += (0.45f - criticalHealthIntensity) * min(1f, dt * 2.5f)
            bloodVignetteIntensity += (0.55f - bloodVignetteIntensity) * min(1f, dt * 1.8f)
            phantomPulse = max(0f, phantomPulse - dt * 1.4f)
            whisperTimer = max(0f, whisperTimer - dt * 2.0f)
            if (narratorBannerTimer > 0f) narratorBannerTimer = max(0f, narratorBannerTimer - dt)
            audio.updateMix(
                settings.sfxVolume, settings.droneVolume, settings.cathedralVoices,
                settings.arena, atmosphereArc, 0f, true, 1f, false, madnessIntensity * 0.4f
            )
            return
        }

        if (mode == GameMode.FLY_IN) {
            flyInTimer += dt
            val interrupt = input.firing || abs(input.moveX) > 0.1f || abs(input.moveY) > 0.1f
            val u = (flyInTimer / FLY_IN_DURATION).coerceIn(0f, 1f)
            val ease = 1f - (1f - u) * (1f - u) * (1f - u)
            val startX = sin(menuOrbitTime * 0.22f) * 15.5f
            val startZ = cos(menuOrbitTime * 0.22f) * 15.5f
            val startY = 8.4f
            val targetX = px
            val targetY = py + PLAYER_EYE_HEIGHT
            val targetZ = pz
            camX = startX + (targetX - startX) * ease
            camY = startY + (targetY - startY) * ease
            camZ = startZ + (targetZ - startZ) * ease
            val lookX = 0f
            val lookZ = -2f * ease + (-4f) * (1f - ease)
            camYaw = atan2(-(lookX - camX), -(lookZ - camZ))
            camPitch = (-0.24f) * (1f - ease)
            updateRipplesAndDecals(dt)
            updateParticlesOnly(dt)
            if (u >= 1f || interrupt) {
                mode = GameMode.PLAYING
                syncPlayerCamera()
            }
            return
        }

        updateDamageNumbers(dt)

        val timeScale = if (slowMoTimer > 0f) {
            slowMoTimer = max(0f, slowMoTimer - dt)
            0.38f
        } else 1f
        accumulator += dt * timeScale
        var substeps = 0
        while (accumulator >= FIXED_DT && substeps < 4) {
            fixedUpdate(FIXED_DT)
            accumulator -= FIXED_DT
            substeps++
        }
    }

    private fun fixedUpdate(dt: Float) {
        if (hitstopTimer > 0f) {
            hitstopTimer = max(0f, hitstopTimer - dt)
            return
        }

        runTime += dt
        if (reaperUltShieldCd > 0f) reaperUltShieldCd = max(0f, reaperUltShieldCd - dt)
        if (lancerDashFrenzyTimer > 0f) lancerDashFrenzyTimer = max(0f, lancerDashFrenzyTimer - dt)

        val waveLen = if (whisperPact) 16f else 18f
        val newWave = 1 + (runTime / waveLen).toInt()
        if (newWave > wave && activeModeType != GameModeType.BOSS_RUSH && activeModeType != GameModeType.TRAINING_FORGE) {
            wave = newWave
            if (wave % 2 == 0) {
                rerollsRemaining = min(4, rerollsRemaining + 1)
            }
            // Roll random Roguelike Wave Mutator starting Wave 2!
            val mutList = ArenaMutator.entries
            currentMutator = if (wave >= 2 && randFloat() < 0.78f) {
                mutList[1 + nextEliteRandInt(mutList.size - 1)]
            } else ArenaMutator.NONE

            val mutNote = if (currentMutator != ArenaMutator.NONE) " · ${currentMutator.shortBadge}" else ""
            showSubtitle("FALA $wave$mutNote", 2.2f)
            audio.playCathedralVoice()
            rollWaveContract(wave = wave)
            spawnArenaUrns(resetAll = false)
            spawnWaveOpening()

            // Spawn Main Boss every 3rd wave (alternating Archon and Gatekeeper)
            if (wave >= 3 && wave % 3 == 0 && activeBossSlot == -1 && wave != lastBossWave) {
                lastBossWave = wave
                val bossCycle = ((wave / 3) - 1).coerceAtLeast(0)
                val bossKind = if (bossCycle % 2 == 0) EnemyKind.ARCHON else EnemyKind.GATEKEEPER
                spawnMainBoss(bossKind)
            } else if ((wave == 2 || (wave >= 4 && wave % 3 != 0)) && activeMiniBossSlot == -1 && wave != lastMiniBossWave) {
                // Spawn Mini-Boss on non-Boss escalation waves!
                lastMiniBossWave = wave
                spawnMiniBossForWave()
            } else if (currentMutator != ArenaMutator.NONE) {
                narrate("Fala $wave. ${currentMutator.title}.", urgent = false)
            }
        }

        // Accelerating Action Tempo
        val targetTempo = (1f + runTime / 145f * 0.42f + (streak / 35f) * 0.35f + if (adrenalineActive) 0.16f else 0f).coerceIn(1f, 1.88f)
        tempoMultiplier += (targetTempo - tempoMultiplier) * min(1f, dt * 1.8f)
        maxTempoReached = max(maxTempoReached, tempoMultiplier)

        atmosphereArc = ((runTime / 140f) + (if (settings.arena == ArenaType.ECLIPSE_ALTAR) 0.35f else 0f) + (if (activeBossSlot != -1) 0.25f else 0f)).coerceIn(0f, 1f)

        pylonBoostActive = false
        if (settings.arena == ArenaType.ECLIPSE_ALTAR) {
            for (a in pylonAngles) {
                val pzx = cos(a) * pylonRadius
                val pzz = sin(a) * pylonRadius
                if (hypot(px - pzx, pz - pzz) < 3.6f) {
                    pylonBoostActive = true
                    break
                }
            }
        }

        // Look input + optional soft aim assist
        val sens = 0.0042f * settings.sensitivity
        yaw -= input.pendingYawDelta * sens
        pitch = (pitch - input.pendingPitchDelta * sens).coerceIn(-1.15f, 1.15f)
        input.pendingYawDelta = 0f
        input.pendingPitchDelta = 0f

        val autoFireActive = settings.autoFire || settings.simpleMobileControls
        val wantFire = input.firing || (autoFireActive && hasAutoFireTarget())
        if ((settings.aimAssist || settings.simpleMobileControls) && wantFire) {
            applySoftAimAssist(dt)
        }

        // Input buffers
        if (input.jumpPressed) { jumpBufferTimer = 0.15f; input.jumpPressed = false }
        if (input.dashPressed) { dashBufferTimer = 0.15f; input.dashPressed = false }
        if (input.ultPressed) { tryTriggerUlt(); input.ultPressed = false }
        if (input.bellPressed) { tryRingBell(); input.bellPressed = false }
        if (input.altFirePressed) { tryAltFire(); input.altFirePressed = false }

        val mutatorCdFactor = if (currentMutator == ArenaMutator.ECLIPSE_HASTE) 1.32f else 1f
        val artCdFactor = if (hasArtifact(Artifact.VOID_PENDULUM)) 1.22f else 1f
        val pylonRate = if (pylonBoostActive) 1.9f else 1f
        val activeWep = settings.effectiveWeapon()

        if (jumpBufferTimer > 0f) jumpBufferTimer -= dt
        if (dashBufferTimer > 0f) dashBufferTimer -= dt
        if (dashCooldown > 0f) dashCooldown = max(0f, dashCooldown - dt * mutatorCdFactor * (if (adrenalineActive) 1.25f else 1f))
        if (invulnTimer > 0f) invulnTimer = max(0f, invulnTimer - dt)
        if (ultActiveTimer > 0f) ultActiveTimer = max(0f, ultActiveTimer - dt)
        if (frenzyTimer > 0f) frenzyTimer = max(0f, frenzyTimer - dt)
        if (counterWindowTimer > 0f) counterWindowTimer = max(0f, counterWindowTimer - dt)

        val modeCdFactor = if (activeModeType == GameModeType.TRAINING_FORGE) 2.2f else 1f
        bellCharge = min(1f, bellCharge + dt * pylonRate * artCdFactor * modeCdFactor / bellCooldownSec)
        val altCdSec = max(1.6f, activeWep.altFireCooldown * altFireCdMult)
        altFireCharge = min(1f, altFireCharge + dt * pylonRate * mutatorCdFactor * modeCdFactor * (if (synSolarRiposte && counterWindowTimer > 0f) 1.55f else 1f) / altCdSec)
        val ultRate = (if (whisperPact) 0.036f else 0.022f) *
            (if (ultSurge) 1.35f else 1f) *
            (if (hasTalent(ClassTalent.LANCER_SOLAR_SPEAR)) 1.18f else 1f) *
            modeCdFactor
        ultCharge = min(1f, ultCharge + dt * pylonRate * ultRate)

        val fwdX = -sin(yaw)
        val fwdZ = -cos(yaw)
        val rightX = cos(yaw)
        val rightZ = -sin(yaw)

        val wishX = rightX * input.moveX + fwdX * input.moveY
        val wishZ = rightZ * input.moveX + fwdZ * input.moveY
        val wishLen = hypot(wishX, wishZ)
        val normWishX = if (wishLen > 0.001f) wishX / max(1f, wishLen) else 0f
        val normWishZ = if (wishLen > 0.001f) wishZ / max(1f, wishLen) else 0f

        val penitentHaste = if (settings.selectedClass == PlayerClass.PENITENT && shield <= 1f) 1.15f else 1f
        val riposteHaste = if (counterWindowTimer > 0f && hasArtifact(Artifact.SUN_DIADEM)) 1.20f else 1f
        val resolveSpd = when (psycheResolve) {
            PsycheResolve.AFFLICTED_PARANOID -> 1.15f
            PsycheResolve.AFFLICTED_HOPELESS -> 0.90f
            else -> 1f
        }
        val speed = settings.selectedClass.moveSpeed * moveMult * penitentHaste * riposteHaste * resolveSpd *
            (1f + (tempoMultiplier - 1f) * 0.25f) *
            (if (ultActiveTimer > 0f) 1.25f else 1f) *
            (if (frenzyTimer > 0f) 1.20f else 1f)

        if (dashBufferTimer > 0f && dashCooldown <= 0f) {
            dashBufferTimer = 0f
            dashTimer = 0.19f
            dashCooldown = dashCooldownBase
            dashUsedInRun = true
            invulnTimer = max(invulnTimer, if (hasTalent(ClassTalent.LANCER_TEMPEST_LUNGE)) 0.36f else 0.28f)
            if (hasTalent(ClassTalent.LANCER_TEMPEST_LUNGE)) {
                lancerDashFrenzyTimer = 2.0f
            }
            if (wishLen > 0.05f) {
                dashDirX = wishX / wishLen
                dashDirZ = wishZ / wishLen
            } else {
                dashDirX = fwdX
                dashDirZ = fwdZ
            }
            if (!grounded && (py > 1.3f || pitch < -0.45f)) {
                vy = -26f
                airSlamArmed = true
                showSubtitle("MIAŻDŻĄCY ZRYW!", 1.0f)
            }
            speedPulse = 1f
            audio.playDash()
            checkPerfectDash()
            if (frostNovaPerk || synPhantomFlight) {
                val r = if (synPhantomFlight) 8.5f else 7.8f
                triggerRipple(px, pz, 0.25f, 0.85f, 1.35f, 1.0f)
                for (i in 0 until MAX_ENEMIES) {
                    if (!eActive[i] || eDissolve[i] > 0f) continue
                    if (hypot(eX[i] - px, eZ[i] - pz) < r) {
                        if (frostNovaPerk) {
                            eSlowTimer[i] = max(eSlowTimer[i], 3.2f)
                            eStatus[i] = eStatus[i] or StatusFlags.SLOWED.bit
                        }
                        if (synPhantomFlight) {
                            damageEnemy(i, 34f * effectiveDamageMult(), isCrit = false)
                        }
                    }
                }
            }
        }

        if (dashTimer > 0f) {
            dashTimer -= dt
            vx = dashDirX * 24f
            vz = dashDirZ * 24f
        } else if (!grounded && settings.momentumFlow) {
            val airVel = floatArrayOf(vx, vz)
            MomentumFlow.accelerate(airVel, normWishX, normWishZ, speed, dt)
            vx = airVel[0]
            vz = airVel[1]
        } else {
            val accel = if (grounded) 15f else 7.5f
            vx += (normWishX * speed - vx) * min(1f, accel * dt)
            vz += (normWishZ * speed - vz) * min(1f, accel * dt)
        }

        if (grounded) {
            coyoteTimer = 0.13f
            jumpsRemaining = maxJumps
        } else {
            coyoteTimer = max(0f, coyoteTimer - dt)
        }
        if (jumpBufferTimer > 0f && (coyoteTimer > 0f || jumpsRemaining > 0)) {
            val isDouble = coyoteTimer <= 0f
            val gravJumpBoost = if (currentMutator == ArenaMutator.LOW_GRAVITY) 1.14f else 1f
            vy = (if (isDouble) 8.9f else 9.6f) * gravJumpBoost
            grounded = false
            coyoteTimer = 0f
            jumpsRemaining = max(0, jumpsRemaining - 1)
            jumpBufferTimer = 0f
            if (isDouble) {
                spawnBurst(px, py + 0.2f, pz, 10, 0.78f, 0.42f, 1.4f, 6f)
                audio.playDash()
            }
        }

        val wasGrounded = grounded
        val activeGravity = (if (currentMutator == ArenaMutator.LOW_GRAVITY) GRAVITY * 0.68f else GRAVITY) *
            (if (hasTalent(ClassTalent.ORACLE_VEIL_STEP)) 0.88f else 1f)
        vy -= activeGravity * dt
        val prevPx = px
        val prevPz = pz
        px += vx * dt
        py += vy * dt
        pz += vz * dt

        // Resolve height-aware stone/iron cover collisions so walls & pillars block grounded movement while allowing vaults over low cover
        resolveCoverCollision(0.72f, py).let { (rx, rz) ->
            if (rx != px || rz != pz) {
                px = rx
                pz = rz
                // Damp velocity into cover
                if (abs(px - prevPx) < 0.002f) vx *= 0.25f
                if (abs(pz - prevPz) < 0.002f) vz *= 0.25f
            }
        }

        val baseGroundY = ArenaLayout.groundHeightAt(px, pz)
        val coverTopY = ArenaLayout.coverTopAt(px, py, pz, 0.45f)
        val groundY = max(baseGroundY, coverTopY)
        if (py <= groundY) {
            if (airSlamArmed) {
                airSlamArmed = false
                triggerAirSlam(px, pz)
                landingDip = 0.34f
            } else if (!wasGrounded && vy < -4.5f) {
                landingDip = min(0.32f, abs(vy) * 0.022f)
                if (vy < -12f) {
                    triggerRipple(px, pz, 0.9f, 0.55f, 0.25f, 0.45f)
                }
            }
            py = groundY
            vy = 0f
            grounded = true
        } else if (wasGrounded && py - groundY < 0.55f && vy <= 0f) {
            // Smoothly hug downward ramp/trench slope while walking
            py = groundY
            vy = 0f
            grounded = true
        } else {
            grounded = false
        }

        val distFromCenter = hypot(px, pz)
        if (distFromCenter > ARENA_RADIUS - 0.85f) {
            val scale = (ARENA_RADIUS - 0.85f) / distFromCenter
            px *= scale
            pz *= scale
            damageFlash = max(damageFlash, 0.22f)
            if (settings.selectedClass == PlayerClass.WARDEN) {
                triggerRipple(px, pz, 0.22f, 0.82f, 0.78f, 0.4f)
            }
        }

        // Crown of Ash / Sun Burn Aura / Ash Censer Incense periodic damage & status application
        if (sunBurnAura || ashIncensePerk || hasArtifact(Artifact.CROWN_OF_ASH)) {
            burnAuraTimer += dt
            if (burnAuraTimer >= 0.92f) {
                burnAuraTimer = 0f
                val auraR = when {
                    hasArtifact(Artifact.CROWN_OF_ASH) && sunBurnAura -> 7.8f
                    ashIncensePerk -> 6.8f
                    else -> 5.8f
                }
                val auraDmg = (18f + wave * 3f) * dmgMult * (if (ashIncensePerk) 1.2f else 1f)
                for (i in 0 until MAX_ENEMIES) {
                    if (!eActive[i] || eDissolve[i] > 0f) continue
                    if (hypot(eX[i] - px, eZ[i] - pz) < auraR) {
                        val k = EnemyKind.entries.getOrElse(eKind[i]) { EnemyKind.SQUID }
                        val isAuraCrit = synShardStorm && (eElite[i] != 0 || k.isBoss || k.isMiniBoss)
                        if (ashIncensePerk || synAshReliquary) {
                            eSlowTimer[i] = max(eSlowTimer[i], 2.2f)
                            eStatus[i] = eStatus[i] or StatusFlags.SLOWED.bit
                        }
                        if (hasArtifact(Artifact.ABYSS_THORN) || synAshReliquary) {
                            eMarkTimer[i] = max(eMarkTimer[i], 2.8f)
                            eStatus[i] = eStatus[i] or StatusFlags.MARKED.bit
                        }
                        damageEnemy(i, auraDmg, isCrit = isAuraCrit)
                    }
                }
            }
        }

        // Camera & weapon polish
        val shakeScale = if (settings.reducedShake) 0.25f else 1.0f
        val targetFov = 76f + (tempoMultiplier - 1f) * 8f + (if (dashTimer > 0f) 10f else 0f) + (if (ultActiveTimer > 0f) 6f else 0f)
        fovDeg += (targetFov - fovDeg) * min(1f, dt * 10f)
        val targetTilt = -input.moveX * 0.052f * shakeScale
        strafeTilt += (targetTilt - strafeTilt) * min(1f, dt * 10f)
        landingDip *= (1f - min(1f, dt * 10f))
        weaponRecoil *= (1f - min(1f, dt * 10.5f))
        weaponTriggerPull = max(0f, weaponTriggerPull - dt * 6.4f)
        weaponBoltSlide = max(0f, weaponBoltSlide - dt * 7.2f)
        weaponChamberGlow = max(0f, weaponChamberGlow - dt * 4.5f)
        val targetDashTilt = if (dashTimer > 0f) {
            if (abs(input.moveX) > 0.1f) -input.moveX else -0.85f
        } else 0f
        dashWeaponTilt += (targetDashTilt - dashWeaponTilt) * min(1f, dt * 13f)
        recoilPitchOffset *= (1f - min(1f, dt * 15.5f))
        recoilRollOffset *= (1f - min(1f, dt * 14.0f))
        weaponSwayX += ((-input.moveX * 0.05f) - weaponSwayX) * min(1f, dt * 8f)
        weaponSwayY += ((if (grounded) sin(walkBobPhase) * 0.017f else 0.024f) - weaponSwayY) * min(1f, dt * 8f)
        walkBobPhase += dt * hypot(vx, vz) * (if (grounded) 1.45f else 0.2f)
        shakeMag = max(0f, shakeMag - dt * 2.8f)
        lastFlashStrength = max(0f, lastFlashStrength - dt * 5.2f)
        speedPulse = max(0f, speedPulse - dt * 2.6f)
        shockwaveDistort = max(0f, shockwaveDistort - dt * 2.1f)
        chromaticAberration = max(0f, chromaticAberration - dt * 2.1f)
        heavyDamageDistort = max(0f, heavyDamageDistort - dt * 1.45f)
        weaponImpactIntensity = max(0f, weaponImpactIntensity - dt * 2.9f)
        weaponImpactAge += dt
        weaponFirePulse = max(0f, weaponFirePulse - dt * 6.0f)
        weaponFireAberration = max(0f, weaponFireAberration - dt * 7.2f)
        val targetCrit = when {
            shield <= 1f -> 1f
            maxShield >= 4f && shield <= 1.5f -> 0.55f
            else -> 0f
        }
        val critRate = if (targetCrit > criticalHealthIntensity) 5.0f else 2.4f
        criticalHealthIntensity += (targetCrit - criticalHealthIntensity) * min(1f, dt * critRate)
        perfectDashFlash = max(0f, perfectDashFlash - dt * 2.5f)
        parryFlash = max(0f, parryFlash - dt * 2.4f)
        hitMarker = max(0f, hitMarker - dt * 5.0f)
        damageFlash = max(0f, damageFlash - dt * 2.0f)
        updateBloodSplatters(dt)
        damageHitBiasX *= (1f - min(1f, dt * 2.4f))
        damageHitBiasY *= (1f - min(1f, dt * 2.4f))
        val targetBloodVignette = max(
            criticalHealthIntensity * 0.65f,
            madnessIntensity * (if (psycheResolve.isVirtue) 0.14f else 0.44f)
        )
        bloodVignetteIntensity = if (bloodVignetteIntensity > targetBloodVignette) {
            max(targetBloodVignette, bloodVignetteIntensity - dt * 0.58f)
        } else {
            bloodVignetteIntensity + (targetBloodVignette - bloodVignetteIntensity) * min(1f, dt * 3.8f)
        }
        if (subtitleTimer > 0f) subtitleTimer = max(0f, subtitleTimer - dt)
        if (narratorBannerTimer > 0f) narratorBannerTimer = max(0f, narratorBannerTimer - dt)

        // Streak & Blood Ember crescendo + Combat Combo decay
        if (streakTimer > 0f) {
            streakTimer -= dt
            if (streakTimer <= 0f) {
                streak = 0
                adrenalineActive = false
                lastAdrenalineMilestone = 0
            }
        }
        if (comboTimer > 0f) {
            comboTimer -= dt
            if (comboTimer <= 0f) {
                comboTimer = 0f
                comboHits = 0
                lastComboMilestone = 0
            }
        }
        val emberGain = if (settings.selectedClass == PlayerClass.WANDERER) 1.25f else 1f
        val targetEmber = max(streak * emberGain / 20f, comboHits * emberGain / 30f).coerceIn(0f, 1f)
        bloodEmber += (targetEmber - bloodEmber) * min(1f, dt * 3.5f)
        adrenalineActive = streak >= 10 || comboHits >= 15

        if (streak >= 10 && lastAdrenalineMilestone < 10) {
            lastAdrenalineMilestone = 10
            showSubtitle("SZAŁ ŻARU ×10  ·  PRZYSPIESZENIE", 2.0f)
            speedPulse = 1f
            audio.playUpgrade()
        } else if (streak >= 25 && lastAdrenalineMilestone < 25) {
            lastAdrenalineMilestone = 25
            showSubtitle("FURIA OTCHŁANI ×25", 2.2f)
            shockwaveDistort = 0.6f
            audio.playCutsceneChord(1.33f)
            narrate("Furia ogarnia arenę. Tempo osiąga szczyt.", urgent = false)
        } else if (streak >= 45 && lastAdrenalineMilestone < 45) {
            lastAdrenalineMilestone = 45
            showSubtitle("BOSKI GNIEW ×45", 2.4f)
            shockwaveDistort = 0.8f
            audio.playBell()
        }

        // Weapon fire
        fireTimer = max(0f, fireTimer - dt)
        if (wantFire && fireTimer <= 0f) {
            fireWeapon()
        }

        // Accelerating enemy, relic & Roguelike Shrine spawning
        val hasteSpawnFactor = if (RunModifier.HASTE_HORDE in activeModifiers) 1.15f else 1f
        spawnTimer -= dt * tempoMultiplier * hasteSpawnFactor
        val maxActiveForWave = when (activeModeType) {
            GameModeType.TRAINING_FORGE -> 6
            GameModeType.BOSS_RUSH -> if (activeBossSlot != -1 || activeMiniBossSlot != -1) 3 else 0
            else -> min(MAX_ENEMIES - 6, 11 + wave * 4)
        }
        if (spawnTimer <= 0f && activeEnemyCount < maxActiveForWave) {
            val rate = when (activeModeType) {
                GameModeType.TRAINING_FORGE -> 1.8f
                GameModeType.BOSS_RUSH -> 4.2f
                else -> max(0.36f, 1.72f - wave * 0.13f)
            }
            spawnTimer = rate
            val baseEliteChance = (0.12f + wave * 0.022f).coerceAtMost(0.38f)
            val swarmBoost = (if (currentMutator == ArenaMutator.ELITE_SWARM) 0.18f else 0f) +
                (if (RunModifier.IRON_SWARM in activeModifiers) 0.22f else 0f)
            val eliteChance = (baseEliteChance + swarmBoost).coerceAtMost(0.62f)
            spawnRandomEnemy(forceElite = (randFloat() < eliteChance))
        }
        relicSpawnTimer -= dt * tempoMultiplier
        if (relicSpawnTimer <= 0f) {
            relicSpawnTimer = 15f + randFloat() * 6f
            spawnRandomRelic()
        }
        if (!shrineActive) {
            shrineSpawnTimer -= dt
            if (shrineSpawnTimer <= 0f) {
                spawnShrine()
                shrineSpawnTimer = 26f + randFloat() * 8f
            }
        } else {
            updateShrineProximity()
        }

        updateEnemies(dt)
        updateProjectiles(dt)
        updateHazards(dt)
        updateUrns(dt)
        updateGems(dt)
        updateRelics(dt)
        updateTotemsAndCampaign(dt)
        updateSanitySystem(dt)
        updatePhantoms(dt)
        updateRipplesAndDecals(dt)
        updateParticlesOnly(dt)
        syncPlayerCamera()

        audio.updateMix(
            settings.sfxVolume,
            settings.droneVolume,
            settings.cathedralVoices,
            settings.arena,
            atmosphereArc,
            if (shield <= 1f) 1f else 0f,
            false,
            tempoMultiplier,
            activeBossSlot != -1 || activeMiniBossSlot != -1,
            madnessIntensity
        )
    }

    private fun checkPerfectDash() {
        val spiderTier = bestiaryTier(EnemyKind.SPIDER)
        val rangeBonus = spiderTier * 0.35f + if (hasArtifact(Artifact.ECLIPSE_CLOCK)) 0.7f else 0f
        val ultGain = (0.24f + spiderTier * 0.04f).coerceAtMost(0.42f)
        var nearDanger = false
        for (i in 0 until MAX_PROJ) {
            if (!pActive[i] || pFriendly[i]) continue
            if (hypot(pX[i] - px, pZ[i] - pz) < 3.4f + rangeBonus && abs(pY[i] - (py + 1.2f)) < 2.2f) {
                nearDanger = true
                break
            }
        }
        if (!nearDanger) {
            for (i in 0 until MAX_ENEMIES) {
                if (!eActive[i] || eDissolve[i] > 0f) continue
                if (hypot(eX[i] - px, eZ[i] - pz) < 3.2f + rangeBonus && eTelegraph[i] > 0.25f) {
                    nearDanger = true
                    break
                }
            }
        }
        if (nearDanger) {
            perfectDashes++
            slowMoTimer = if (hasArtifact(Artifact.ECLIPSE_CLOCK)) 0.40f else 0.22f
            perfectDashFlash = 1f
            counterWindowTimer = max(counterWindowTimer, if (hasArtifact(Artifact.SUN_DIADEM)) 4.6f else 2.6f)
            ultCharge = min(1f, ultCharge + ultGain)
            dashCooldown = dashCooldownBase * 0.4f
            chromaticAberration = 0.48f
            showSubtitle("IDEALNY ZRYW · RIPOSTA! +${(ultGain * 100f).toInt()}% ULT", 1.6f)
            audio.playPerfectDash()
            triggerRipple(px, pz, 0.18f, 0.85f, 0.92f, 0.95f)
            if (hasTalent(ClassTalent.PENITENT_FLAGELLANT_DASH)) {
                adjustSanity(10f)
                triggerRipple(px, pz, 2.0f, 0.45f, 0.18f, 1.15f)
                for (i in 0 until MAX_ENEMIES) {
                    if (eActive[i] && eDissolve[i] <= 0f && hypot(eX[i] - px, eZ[i] - pz) < 7.5f) {
                        damageEnemy(i, 28f * dmgMult, isCrit = false)
                    }
                }
            }
            if (hasArtifact(Artifact.ECLIPSE_CLOCK)) {
                for (i in 0 until MAX_ENEMIES) {
                    if (eActive[i] && eDissolve[i] <= 0f && hypot(eX[i] - px, eZ[i] - pz) < 7.5f) {
                        damageEnemy(i, 32f * dmgMult, isCrit = true)
                    }
                }
            }
        }
    }

    private fun syncPlayerCamera() {
        val shakeScale = if (settings.reducedShake) 0.2f else 1.0f
        val sx = (randFloat() - 0.5f) * shakeMag * 0.24f * shakeScale
        val sy = (randFloat() - 0.5f) * shakeMag * 0.24f * shakeScale
        camX = px + sx
        camY = py + PLAYER_EYE_HEIGHT - landingDip * shakeScale + sy
        camZ = pz
        camYaw = yaw
        camPitch = (pitch + recoilPitchOffset).coerceIn(-1.45f, 1.45f)
    }

    internal fun computeAimDistance(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): Float {
        var bestT = 28f
        val dirLenSq = dx * dx + dy * dy + dz * dz
        if (dirLenSq < 0.0001f) return bestT
        val invLen = 1f / sqrt(dirLenSq)
        val ndx = dx * invLen
        val ndy = dy * invLen
        val ndz = dz * invLen
        for (i in 0 until MAX_ENEMIES) {
            if (!eActive[i] || eDissolve[i] > 0f) continue
            val kind = EnemyKind.entries.getOrElse(eKind[i]) { EnemyKind.SQUID }
            val r = kind.radius * 1.15f
            val tx = ox - eX[i]
            val ty = oy - eY[i]
            val tz = oz - eZ[i]
            val b = tx * ndx + ty * ndy + tz * ndz
            val c = tx * tx + ty * ty + tz * tz - r * r
            val disc = b * b - c
            if (disc >= 0f) {
                val tHit = -b - sqrt(disc)
                if (tHit in 2.2f..bestT) bestT = tHit
            }
        }
        for (i in 0 until MAX_TOTEMS) {
            if (!totemActive[i]) continue
            val r = 1.55f
            val tx = ox - totemX[i]
            val ty = oy - (totemY[i] + 2.2f)
            val tz = oz - totemZ[i]
            val b = tx * ndx + ty * ndy + tz * ndz
            val c = tx * tx + ty * ty + tz * tz - r * r
            val disc = b * b - c
            if (disc >= 0f) {
                val tHit = -b - sqrt(disc)
                if (tHit in 2.2f..bestT) bestT = tHit
            }
        }
        val marchMax = min(bestT, 34f)
        var t = 3.0f
        while (t < marchMax) {
            val sx = ox + ndx * t
            val sy = oy + ndy * t
            val sz = oz + ndz * t
            if (sy <= ArenaLayout.groundHeightAt(sx, sz) || ArenaLayout.hitsSolidCover(sx, sy, sz, 0.22f)) {
                bestT = t
                break
            }
            t += 1.5f
        }
        return bestT.coerceIn(3.5f, 42f)
    }

    private fun effectiveDamageMult(): Float {
        val pc = settings.selectedClass
        val penitentBase = if (pc == PlayerClass.PENITENT && shield <= 1f) 1.45f else 1f
        val penitentTalent = if (hasTalent(ClassTalent.PENITENT_BLOOD_FERVOR) && shield <= 1f) 1.20f else 1f
        val chaliceBonus = if (hasArtifact(Artifact.BLOOD_CHALICE) && shield <= 1f) 1.38f else 1f
        val berserkBonus = if (berserkTempo) 1f + (tempoMultiplier - 1f) * 0.40f else 1f
        val mutatorBonus = if (currentMutator == ArenaMutator.BLOOD_FRENZY) 1.25f else 1f
        val leechSwarmBonus = 1f + bestiaryTier(EnemyKind.LEECH) * 0.04f
        val riposteBonus = if (counterWindowTimer > 0f) {
            1.25f + (if (hasArtifact(Artifact.SUN_DIADEM)) 0.18f else 0f) + (if (goldenRipostePerk) 0.12f else 0f)
        } else 1f
        val resolveDmg = when (psycheResolve) {
            PsycheResolve.AFFLICTED_RAGE -> 1.26f
            PsycheResolve.VIRTUOUS_STALWART -> 1.20f
            else -> 1f
        }
        return dmgMult * penitentBase * penitentTalent * chaliceBonus * berserkBonus * mutatorBonus * leechSwarmBonus * riposteBonus * resolveDmg
    }

    private fun fireWeapon() {
        val wep = settings.effectiveWeapon()
        val ultRoF = if (ultActiveTimer > 0f) 1.48f else 1f
        val frenzyRoF = if (frenzyTimer > 0f) 1.45f else 1f
        val dashLungeRoF = if (lancerDashFrenzyTimer > 0f) 1.22f else 1f
        val pylonRoF = if (pylonBoostActive) 1.28f else 1f
        val emberRoF = 1f + bloodEmber * 0.22f
        val tempoRoF = 1f + (tempoMultiplier - 1f) * 0.25f
        val leechRoF = 1f + bestiaryTier(EnemyKind.LEECH) * 0.04f
        fireTimer = wep.fireRate / (fireRateMult * ultRoF * frenzyRoF * dashLungeRoF * pylonRoF * emberRoF * tempoRoF * leechRoF)
        val fireWeight = when (wep) {
            WeaponDef.BLOOD_MORTAR -> 0.94f
            WeaponDef.ECLIPSE_SCYTHE -> 0.92f
            WeaponDef.SAWED_REAPER -> 0.90f
            WeaponDef.PENANCE_RIPPER -> 0.86f
            WeaponDef.IMPALE_REPEATER -> 0.84f
            WeaponDef.VOID_LANCE, WeaponDef.FROST_HOURGLASS -> 0.78f
            WeaponDef.STORM_GLAIVE -> 0.72f
            WeaponDef.BELL_CANTOR -> 0.66f
            WeaponDef.ASH_CENSER -> 0.62f
            WeaponDef.BASTION_STAFF -> 0.60f
            WeaponDef.RIME_CONDUIT -> 0.56f
            WeaponDef.PRISM_SPLITTER -> 0.54f
            WeaponDef.SUNBURST_CARBINE -> 0.52f
            WeaponDef.AETHER_COMPASS -> 0.50f
            WeaponDef.RELIC_RIFLE -> 0.48f
        }
        val kickScale = if (settings.reducedShake) 0.32f else 1.0f
        weaponRecoil = (0.70f + fireWeight * 0.72f).coerceAtMost(1.42f)
        weaponTriggerPull = 1f
        weaponBoltSlide = 1f
        weaponChamberGlow = 1f
        val pitchKick = when (wep) {
            WeaponDef.SAWED_REAPER, WeaponDef.BLOOD_MORTAR, WeaponDef.ECLIPSE_SCYTHE, WeaponDef.PENANCE_RIPPER -> 0.026f
            WeaponDef.VOID_LANCE, WeaponDef.IMPALE_REPEATER, WeaponDef.STORM_GLAIVE, WeaponDef.BELL_CANTOR -> 0.019f
            else -> 0.013f
        }
        val rollKickSign = if (shotCounter % 2 == 0) 1f else -1f
        recoilPitchOffset = (recoilPitchOffset + pitchKick * kickScale).coerceAtMost(0.062f)
        recoilRollOffset = (recoilRollOffset + rollKickSign * (0.008f + fireWeight * 0.009f) * kickScale).coerceIn(-0.028f, 0.028f)
        lastFlashR = ((wep.colorHex shr 16) and 0xFF) / 255f
        lastFlashG = ((wep.colorHex shr 8) and 0xFF) / 255f
        lastFlashB = (wep.colorHex and 0xFF) / 255f
        lastFlashStrength = 0.9f
        shakeMag = max(shakeMag, 0.14f + fireWeight * 0.12f)

        val effPitch = camPitch
        val fwdX = -sin(yaw) * cos(effPitch)
        val fwdY = sin(effPitch)
        val fwdZ = -cos(yaw) * cos(effPitch)
        val rX = cos(yaw)
        val rZ = -sin(yaw)

        val wepOverdriveDmg = 1f + (runWeaponLevel - 1) * 0.08f
        val airBonus = if (!grounded) {
            (if (wep == WeaponDef.AETHER_COMPASS) 1.30f else 1f) *
                (if (aetherVectorPerk) 1.15f else 1f) *
                (if (synAetherAscension) 1.20f else 1f)
        } else 1f
        val dmg = wep.damage * effectiveDamageMult() * wepOverdriveDmg * airBonus * (1f + bloodEmber * 0.25f) * (if (ultActiveTimer > 0f) 1.38f else 1f)
        val pellets = (if (ultActiveTimer > 0f) wep.pelletCount + 1 else wep.pelletCount) + (if (twinBolts) 1 else 0)
        // Spawn projectiles from the right-lower weapon barrel converging dynamically onto the crosshair ray hit
        val aimDist = computeAimDistance(camX, camY, camZ, fwdX, fwdY, fwdZ)
        val muzzleX = camX + fwdX * 0.95f + rX * 0.16f
        val muzzleY = camY + fwdY * 0.95f - 0.16f
        val muzzleZ = camZ + fwdZ * 0.95f + rZ * 0.16f
        val aimTargetX = camX + fwdX * aimDist
        val aimTargetY = camY + fwdY * aimDist
        val aimTargetZ = camZ + fwdZ * aimDist
        val baseDirX = aimTargetX - muzzleX
        val baseDirY = aimTargetY - muzzleY
        val baseDirZ = aimTargetZ - muzzleZ
        val baseLen = sqrt(baseDirX * baseDirX + baseDirY * baseDirY + baseDirZ * baseDirZ).coerceAtLeast(0.001f)
        val convX = baseDirX / baseLen
        val convY = baseDirY / baseLen
        val convZ = baseDirZ / baseLen
        shotCounter++
        val baseRadius = when (wep) {
            WeaponDef.ECLIPSE_SCYTHE -> 0.48f
            WeaponDef.PENANCE_RIPPER -> 0.44f
            WeaponDef.BLOOD_MORTAR, WeaponDef.FROST_HOURGLASS -> 0.36f
            WeaponDef.ASH_CENSER, WeaponDef.IMPALE_REPEATER -> 0.34f
            WeaponDef.PRISM_SPLITTER, WeaponDef.RIME_CONDUIT -> 0.31f
            else -> 0.28f
        }
        val extraPierce = when (wep) {
            WeaponDef.IMPALE_REPEATER, WeaponDef.PENANCE_RIPPER -> 2
            WeaponDef.STORM_GLAIVE, WeaponDef.ECLIPSE_SCYTHE -> 1
            else -> 0
        }
        val baseBounce = when (wep) {
            WeaponDef.PRISM_SPLITTER -> 2 + (if (hasForgedRune(ForgedRune.PRISM_REFLECTION)) 1 else 0)
            WeaponDef.PENANCE_RIPPER -> 1
            else -> 0
        }
        val runeGrav = if (wep == WeaponDef.BLOOD_MORTAR) 2.2f else 0f
        for (i in 0 until pellets) {
            val spreadScale = if (twinBolts && pellets > 1) wep.spread + 0.025f else wep.spread
            val spX = (randFloat() - 0.5f) * spreadScale * 2f
            val spY = (randFloat() - 0.5f) * spreadScale * 2f
            val dirX = convX + rX * spX
            val dirY = convY + spY
            val dirZ = convZ + rZ * spX
            val len = sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ).coerceAtLeast(0.001f)
            val projSpeedScale = if (hasTalent(ClassTalent.ORACLE_TWIN_STAR)) 1.18f else 1f
            spawnProjectile(
                friendly = true,
                x = muzzleX,
                y = muzzleY,
                z = muzzleZ,
                vx = (dirX / len) * wep.projectileSpeed * projSpeedScale,
                vy = (dirY / len) * wep.projectileSpeed * projSpeedScale,
                vz = (dirZ / len) * wep.projectileSpeed * projSpeedScale,
                dmg = dmg,
                pierce = pierceCount + extraPierce,
                radius = baseRadius,
                life = when (wep) {
                    WeaponDef.ASH_CENSER -> 1.15f
                    WeaponDef.PRISM_SPLITTER, WeaponDef.PENANCE_RIPPER -> 2.1f
                    else -> 1.6f
                },
                cr = 1.45f * lastFlashR,
                cg = 1.45f * lastFlashG,
                cb = 1.45f * lastFlashB,
                visualKind = wep.visualKind,
                hitStyle = wep.hitStyle,
                gravity = runeGrav,
                bounce = baseBounce,
                slowSeconds = if (wep == WeaponDef.FROST_HOURGLASS) 1.8f else 0f
            )
        }
        if (hasArtifact(Artifact.THUNDER_RELIQUARY) && shotCounter % 4 == 0) {
            spawnProjectile(
                friendly = true,
                x = muzzleX, y = muzzleY, z = muzzleZ,
                vx = convX * 56f, vy = convY * 56f, vz = convZ * 56f,
                dmg = dmg * 1.1f, pierce = pierceCount + 1,
                radius = 0.34f, life = 1.8f,
                cr = 0.55f, cg = 2.15f, cb = 2.45f,
                homing = true,
                visualKind = 2,
                hitStyle = 3
            )
        }
        if ((eclipseCrescentPerk || synEclipseReaper) && shotCounter % 5 == 0) {
            spawnProjectile(
                friendly = true,
                x = muzzleX, y = muzzleY, z = muzzleZ,
                vx = convX * 48f, vy = convY * 48f, vz = convZ * 48f,
                dmg = dmg * 1.45f, pierce = pierceCount + 3,
                radius = 0.56f, life = 1.7f,
                cr = 1.65f, cg = 0.65f, cb = 2.55f,
                visualKind = 1,
                hitStyle = 4
            )
        }
        val surge = (if (ultActiveTimer > 0f) 1.24f else 1f) * (1f + bloodEmber * 0.22f)
        triggerWeaponFire(
            intensity = fireWeight * surge,
            r = 1.65f * lastFlashR,
            g = 1.65f * lastFlashG,
            b = 1.65f * lastFlashB
        )
        val pitchTone = (0.98f - fireWeight * 0.14f) + randFloat() * 0.14f
        audio.playFire(pitchTone.coerceIn(0.75f, 1.20f))
    }

    private fun tryAltFire() {
        if (altFireCharge < 1f) return
        altFireCharge = 0f
        altUsedInRun = true
        val wep = settings.effectiveWeapon()
        weaponRecoil = 1.38f
        weaponTriggerPull = 1.15f
        weaponBoltSlide = 1.22f
        weaponChamberGlow = 1.2f
        val altKickScale = if (settings.reducedShake) 0.32f else 1.0f
        recoilPitchOffset = (recoilPitchOffset + 0.034f * altKickScale).coerceAtMost(0.072f)
        recoilRollOffset = (recoilRollOffset + 0.020f * altKickScale).coerceIn(-0.032f, 0.032f)
        shakeMag = max(shakeMag, 0.42f)
        lastFlashR = ((wep.colorHex shr 16) and 0xFF) / 255f
        lastFlashG = ((wep.colorHex shr 8) and 0xFF) / 255f
        lastFlashB = (wep.colorHex and 0xFF) / 255f
        lastFlashStrength = 1.6f

        val effPitch = camPitch
        val fwdX = -sin(yaw) * cos(effPitch)
        val fwdY = sin(effPitch)
        val fwdZ = -cos(yaw) * cos(effPitch)
        val rX = cos(yaw)
        val rZ = -sin(yaw)
        val aimDist = computeAimDistance(camX, camY, camZ, fwdX, fwdY, fwdZ)
        val muzzleX = camX + fwdX * 0.92f + rX * 0.16f
        val muzzleY = camY + fwdY * 0.92f - 0.14f
        val muzzleZ = camZ + fwdZ * 0.92f + rZ * 0.16f
        val bdx = (camX + fwdX * aimDist) - muzzleX
        val bdy = (camY + fwdY * aimDist) - muzzleY
        val bdz = (camZ + fwdZ * aimDist) - muzzleZ
        val bLen = sqrt(bdx * bdx + bdy * bdy + bdz * bdz).coerceAtLeast(0.001f)
        val convX = bdx / bLen
        val convY = bdy / bLen
        val convZ = bdz / bLen
        val baseAltDmg = wep.damage * effectiveDamageMult() * altFireDmgMult

        when (wep) {
            WeaponDef.RELIC_RIFLE -> {
                for (k in -1..1) {
                    val dirX = convX + rX * (k * 0.06f)
                    val dirZ = convZ + rZ * (k * 0.06f)
                    val len = sqrt(dirX * dirX + convY * convY + dirZ * dirZ).coerceAtLeast(0.01f)
                    spawnProjectile(
                        friendly = true,
                        x = muzzleX, y = muzzleY, z = muzzleZ,
                        vx = (dirX / len) * 62f, vy = (convY / len) * 62f, vz = (dirZ / len) * 62f,
                        dmg = baseAltDmg * 2.0f, pierce = pierceCount + 3,
                        radius = 0.46f, life = 1.8f, cr = 2.4f, cg = 1.2f, cb = 0.25f,
                        explosiveRadius = if (altFireNova) 3.2f else 0f,
                        visualKind = 0, hitStyle = 0
                    )
                }
                triggerWeaponFire(1.18f, 2.4f, 1.25f, 0.28f)
                triggerWeaponImpact(camX + fwdX * 7f, camY + fwdY * 7f, camZ + fwdZ * 7f, 0.82f, 2.4f, 1.2f, 0.28f)
                audio.playUlt()
            }
            WeaponDef.VOID_LANCE -> {
                spawnProjectile(
                    friendly = true,
                    x = muzzleX, y = muzzleY, z = muzzleZ,
                    vx = convX * 115f, vy = convY * 115f, vz = convZ * 115f,
                    dmg = baseAltDmg * 2.65f, pierce = 14,
                    radius = 0.52f, life = 1.0f, cr = 0.35f, cg = 2.45f, cb = 2.6f,
                    explosiveRadius = if (altFireNova) 3.6f else 0f,
                    visualKind = 2, hitStyle = 3
                )
                chromaticAberration = max(chromaticAberration, 0.52f)
                triggerWeaponFire(1.32f, 0.38f, 2.35f, 2.6f)
                triggerWeaponImpact(camX + fwdX * 6f, camY + fwdY * 6f, camZ + fwdZ * 6f, 0.96f, 0.35f, 2.2f, 2.5f)
                audio.playParry()
            }
            WeaponDef.SAWED_REAPER -> {
                for (k in 0 until 10) {
                    val spX = (randFloat() - 0.5f) * 0.26f
                    val spY = (randFloat() - 0.5f) * 0.18f
                    val dx = convX + rX * spX
                    val dy = convY + spY
                    val dz = convZ + rZ * spX
                    val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
                    spawnProjectile(
                        friendly = true,
                        x = muzzleX, y = muzzleY, z = muzzleZ,
                        vx = (dx / len) * 44f, vy = (dy / len) * 44f, vz = (dz / len) * 44f,
                        dmg = baseAltDmg * 1.35f, pierce = pierceCount + 1,
                        radius = 0.40f, life = 0.95f, cr = 2.4f, cg = 0.32f, cb = 0.35f,
                        visualKind = 0, hitStyle = 5
                    )
                }
                for (i in 0 until MAX_ENEMIES) {
                    if (!eActive[i] || eDissolve[i] > 0f) continue
                    val dx = eX[i] - px; val dz = eZ[i] - pz
                    val d = hypot(dx, dz)
                    if (d < 8.5f && d > 0.05f && eKind[i] != EnemyKind.ARCHON.id) {
                        eVx[i] += (dx / d) * 18f
                        eVz[i] += (dz / d) * 18f
                    }
                }
                triggerWeaponFire(1.38f, 2.45f, 0.36f, 0.32f)
                triggerWeaponImpact(camX + fwdX * 4.5f, camY + fwdY * 4.5f, camZ + fwdZ * 4.5f, 0.94f, 2.4f, 0.35f, 0.38f)
                audio.playEnemyDeath(0f, true)
            }
            WeaponDef.BELL_CANTOR -> {
                triggerRipple(px, pz, 0.78f, 0.38f, 1.95f, 1.45f)
                shockwaveDistort = max(shockwaveDistort, 0.72f)
                triggerWeaponFire(1.22f, 0.82f, 0.42f, 2.15f)
                triggerWeaponImpact(px + fwdX * 4f, camY, pz + fwdZ * 4f, 1.02f, 0.78f, 0.38f, 1.95f)
                for (i in 0 until MAX_ENEMIES) {
                    if (!eActive[i] || eDissolve[i] > 0f) continue
                    val d = hypot(eX[i] - px, eZ[i] - pz)
                    if (d < 13.5f) {
                        eSlowTimer[i] = 3.5f
                        eStunTimer[i] = max(eStunTimer[i], if (eKind[i] == EnemyKind.ARCHON.id) 0.4f else 1.5f)
                        eStatus[i] = eStatus[i] or StatusFlags.SLOWED.bit or StatusFlags.STUNNED.bit
                        damageEnemy(i, baseAltDmg * 1.65f, isCrit = true)
                    }
                }
                audio.playBell()
            }
            WeaponDef.SUNBURST_CARBINE -> {
                for (k in -2..2) {
                    val dx = convX + rX * (k * 0.16f)
                    val dy = convY + 0.12f
                    val dz = convZ + rZ * (k * 0.16f)
                    val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
                    spawnProjectile(
                        friendly = true,
                        x = muzzleX, y = muzzleY, z = muzzleZ,
                        vx = (dx / len) * 34f, vy = (dy / len) * 34f, vz = (dz / len) * 34f,
                        dmg = baseAltDmg * 1.45f, pierce = pierceCount,
                        radius = 0.40f, life = 2.6f, cr = 2.4f, cg = 1.85f, cb = 0.45f,
                        homing = true,
                        visualKind = 7, hitStyle = 6
                    )
                }
                triggerWeaponFire(1.12f, 2.45f, 1.85f, 0.48f)
                triggerWeaponImpact(camX + fwdX * 6f, camY + fwdY * 6f, camZ + fwdZ * 6f, 0.72f, 2.4f, 1.85f, 0.45f)
                audio.playPerfectDash()
            }
            WeaponDef.BLOOD_MORTAR -> {
                spawnProjectile(
                    friendly = true,
                    x = muzzleX, y = muzzleY, z = muzzleZ,
                    vx = convX * 36f, vy = convY * 36f + 1.4f, vz = convZ * 36f,
                    dmg = baseAltDmg * 2.1f, pierce = 0,
                    radius = 0.68f, life = 2.2f, cr = 2.5f, cg = 0.22f, cb = 0.28f,
                    explosiveRadius = if (altFireNova) 7.4f else 5.6f,
                    visualKind = 4, hitStyle = 1, gravity = 8.5f
                )
                triggerWeaponFire(1.36f, 2.55f, 0.24f, 0.34f)
                triggerWeaponImpact(camX + fwdX * 4f, camY + fwdY * 4f, camZ + fwdZ * 4f, 0.86f, 2.5f, 0.22f, 0.28f)
                audio.playUlt()
            }
            WeaponDef.BASTION_STAFF -> {
                triggerRipple(px, pz, 0.25f, 1.9f, 2.2f, 1.35f)
                var cleared = 0
                for (i in 0 until MAX_PROJ) {
                    if (pActive[i] && !pFriendly[i] && hypot(pX[i] - px, pZ[i] - pz) < 13f) {
                        pActive[i] = false
                        spawnBurst(pX[i], pY[i], pZ[i], 4, 0.35f, 1.8f, 2.2f, 5f)
                        cleared++
                    }
                }
                for (i in 0 until MAX_ENEMIES) {
                    if (!eActive[i] || eDissolve[i] > 0f) continue
                    val dx = eX[i] - px; val dz = eZ[i] - pz
                    val d = hypot(dx, dz)
                    if (d < 10.5f && d > 0.05f) {
                        damageEnemy(i, baseAltDmg * 1.45f, isCrit = cleared > 0)
                        if (eKind[i] != EnemyKind.ARCHON.id) {
                            eVx[i] += (dx / d) * 16f
                            eVz[i] += (dz / d) * 16f
                        }
                    }
                }
                shield = min(maxShield, shield + 0.5f)
                triggerWeaponFire(1.08f, 0.35f, 1.95f, 2.35f)
                triggerWeaponImpact(px + fwdX * 3.5f, camY, pz + fwdZ * 3.5f, 0.78f + cleared * 0.08f, 0.32f, 1.95f, 2.3f)
                audio.playParry()
            }
            WeaponDef.STORM_GLAIVE -> {
                triggerRipple(px, pz, 0.42f, 1.65f, 2.45f, 1.35f)
                chromaticAberration = max(chromaticAberration, 0.55f)
                var struck = 0
                for (i in 0 until MAX_ENEMIES) {
                    if (!eActive[i] || eDissolve[i] > 0f) continue
                    if (hypot(eX[i] - px, eZ[i] - pz) < 16.5f) {
                        val isBoss = EnemyKind.entries.getOrElse(eKind[i]) { EnemyKind.SQUID }.isBoss
                        eStunTimer[i] = max(eStunTimer[i], if (isBoss) 0.5f else 1.7f)
                        eStatus[i] = eStatus[i] or StatusFlags.STUNNED.bit
                        damageEnemy(i, baseAltDmg * 1.75f, isCrit = true)
                        spawnHitEffects(eX[i], eY[i], eZ[i], hitStyle = 3, isCrit = true)
                        struck++
                        if (struck >= 6) break
                    }
                }
                triggerWeaponFire(1.28f, 0.55f, 2.15f, 2.55f)
                triggerWeaponImpact(px + fwdX * 5f, camY, pz + fwdZ * 5f, 0.96f, 0.55f, 2.1f, 2.5f)
                audio.playParry()
            }
            WeaponDef.ASH_CENSER -> {
                triggerRipple(px, pz, 2.1f, 0.85f, 0.28f, 1.55f)
                shockwaveDistort = max(shockwaveDistort, 0.64f)
                for (i in 0 until MAX_ENEMIES) {
                    if (!eActive[i] || eDissolve[i] > 0f) continue
                    if (hypot(eX[i] - px, eZ[i] - pz) < 12.5f) {
                        eSlowTimer[i] = max(eSlowTimer[i], 4.2f)
                        eStatus[i] = eStatus[i] or StatusFlags.SLOWED.bit
                        if (hasArtifact(Artifact.ABYSS_THORN) || synAshReliquary) {
                            eMarkTimer[i] = max(eMarkTimer[i], 4.0f)
                            eStatus[i] = eStatus[i] or StatusFlags.MARKED.bit
                        }
                        damageEnemy(i, baseAltDmg * 1.55f, isCrit = false)
                        spawnBurst(eX[i], eY[i], eZ[i], 8, 2.3f, 0.95f, 0.28f, 6.5f)
                    }
                }
                triggerWeaponFire(1.18f, 2.4f, 0.92f, 0.25f)
                triggerWeaponImpact(px, camY, pz, 0.88f, 2.3f, 0.85f, 0.22f)
                audio.playUlt()
            }
            WeaponDef.ECLIPSE_SCYTHE -> {
                for (k in -1..1) {
                    val dirX = convX + rX * (k * 0.22f)
                    val dirZ = convZ + rZ * (k * 0.22f)
                    val len = sqrt(dirX * dirX + convY * convY + dirZ * dirZ).coerceAtLeast(0.01f)
                    spawnProjectile(
                        friendly = true,
                        x = muzzleX, y = muzzleY, z = muzzleZ,
                        vx = (dirX / len) * 46f, vy = (convY / len) * 46f, vz = (dirZ / len) * 46f,
                        dmg = baseAltDmg * 1.85f, pierce = pierceCount + 6,
                        radius = 0.68f, life = 1.6f, cr = 1.75f, cg = 0.68f, cb = 2.6f,
                        homing = false, explosiveRadius = if (altFireNova) 3.4f else 0f,
                        visualKind = 1, hitStyle = 4
                    )
                }
                for (i in 0 until MAX_ENEMIES) {
                    if (!eActive[i] || eDissolve[i] > 0f) continue
                    if (hypot(eX[i] - px, eZ[i] - pz) < 13.5f) {
                        eMarkTimer[i] = max(eMarkTimer[i], 4.2f)
                        eStatus[i] = eStatus[i] or StatusFlags.MARKED.bit
                    }
                }
                triggerWeaponFire(1.30f, 1.85f, 0.68f, 2.55f)
                triggerWeaponImpact(camX + fwdX * 6f, camY + fwdY * 6f, camZ + fwdZ * 6f, 0.95f, 1.7f, 0.62f, 2.5f)
                audio.playEnemyDeath(0f, true)
            }
            WeaponDef.AETHER_COMPASS -> {
                val convergence = (aimDist - 0.95f).coerceIn(3.0f, 30f)
                for (side in -1..1) {
                    val offset = side * 0.23f
                    val sx = muzzleX + rX * offset
                    val sz = muzzleZ + rZ * offset
                    val dx = convX - rX * offset / convergence
                    val dz = convZ - rZ * offset / convergence
                    val length = sqrt(dx * dx + convY * convY + dz * dz).coerceAtLeast(0.01f)
                    spawnProjectile(
                        friendly = true, x = sx, y = muzzleY, z = sz,
                        vx = dx / length * 48f, vy = convY / length * 48f, vz = dz / length * 48f,
                        dmg = baseAltDmg * 1.65f, pierce = pierceCount,
                        radius = 0.32f, life = 1.6f, cr = 0.65f, cg = 1.65f, cb = 1.45f,
                        visualKind = 7, hitStyle = 3
                    )
                }
                triggerWeaponFire(0.96f, 0.65f, 1.65f, 1.45f)
                triggerWeaponImpact(camX + fwdX * 5f, camY + fwdY * 5f, camZ + fwdZ * 5f, 0.82f, 0.65f, 1.65f, 1.45f)
                audio.playParry()
            }
            WeaponDef.FROST_HOURGLASS -> {
                val distance = aimDist.coerceIn(3.5f, 28f)
                val cx = camX + fwdX * distance
                val cy = camY + fwdY * distance
                val cz = camZ + fwdZ * distance
                triggerRipple(cx, cz, 0.46f, 1.05f, 1.85f, 1.25f)
                triggerWeaponImpact(cx, cy, cz, 0.95f, 0.46f, 1.05f, 1.85f)
                triggerWeaponFire(0.95f, 0.46f, 1.05f, 1.85f)
                spawnHitEffects(cx, cy, cz, hitStyle = 2, isCrit = true)
                for (i in 0 until MAX_ENEMIES) {
                    if (!eActive[i] || eDissolve[i] > 0f) continue
                    val dx = eX[i] - cx; val dy = eY[i] - cy; val dz = eZ[i] - cz
                    if (dx * dx + dy * dy + dz * dz > 5.5f * 5.5f) continue
                    val length = sqrt(dx * dx + dy * dy + dz * dz)
                    val steps = max(1, (length / 0.4f).toInt() + 1)
                    var blocked = false
                    for (step in 1 until steps) {
                        val t = step.toFloat() / steps
                        if (ArenaLayout.hitsSolidCover(cx + dx * t, cy + dy * t, cz + dz * t, 0.15f)) { blocked = true; break }
                    }
                    if (blocked) continue
                    damageEnemy(i, baseAltDmg * 1.5f, isCrit = false)
                    eSlowTimer[i] = max(eSlowTimer[i], 3.2f)
                    eStatus[i] = eStatus[i] or StatusFlags.SLOWED.bit
                    spawnBurst(eX[i], eY[i], eZ[i], 6, 0.46f, 1.05f, 1.85f, 5f)
                }
                audio.playBell()
            }
            WeaponDef.IMPALE_REPEATER -> {
                // 5 heavy iron harpoons triggering shield Guard-Break
                for (k in -2..2) {
                    val dirX = convX + rX * (k * 0.08f)
                    val dirZ = convZ + rZ * (k * 0.08f)
                    val len = sqrt(dirX * dirX + convY * convY + dirZ * dirZ).coerceAtLeast(0.01f)
                    spawnProjectile(
                        friendly = true,
                        x = muzzleX, y = muzzleY, z = muzzleZ,
                        vx = (dirX / len) * 68f, vy = (convY / len) * 68f, vz = (dirZ / len) * 68f,
                        dmg = baseAltDmg * 1.55f, pierce = pierceCount + 4,
                        radius = 0.40f, life = 1.6f, cr = 2.25f, cg = 1.15f, cb = 0.72f,
                        visualKind = 5, hitStyle = 5
                    )
                }
                triggerWeaponFire(1.32f, 2.25f, 1.15f, 0.68f)
                triggerWeaponImpact(camX + fwdX * 6f, camY + fwdY * 6f, camZ + fwdZ * 6f, 0.92f, 2.2f, 1.1f, 0.65f)
                audio.playParry()
            }
            WeaponDef.RIME_CONDUIT -> {
                // Frost Avalanche: heavy freeze explosion + 10 radial ice crystals
                val cryX = camX + fwdX * min(aimDist, 14f)
                val cryZ = camZ + fwdZ * min(aimDist, 14f)
                val cryY = max(ArenaLayout.groundHeightAt(cryX, cryZ) + 1.2f, camY + fwdY * min(aimDist, 14f))
                triggerRipple(cryX, cryZ, 0.65f, 2.3f, 2.4f, 1.55f)
                spawnHitEffects(cryX, cryY, cryZ, hitStyle = 2, isCrit = true)
                for (k in 0 until 10) {
                    val a = (k / 10f) * PI.toFloat() * 2f
                    spawnProjectile(
                        friendly = true,
                        x = cryX, y = cryY, z = cryZ,
                        vx = cos(a) * 32f, vy = 1.2f, vz = sin(a) * 32f,
                        dmg = baseAltDmg * 1.25f, pierce = pierceCount + 2,
                        radius = 0.36f, life = 1.2f, cr = 0.75f, cg = 2.35f, cb = 2.45f,
                        visualKind = 6, hitStyle = 2
                    )
                }
                for (i in 0 until MAX_ENEMIES) {
                    if (!eActive[i] || eDissolve[i] > 0f) continue
                    if (hypot(eX[i] - cryX, eZ[i] - cryZ) < 9.5f) {
                        eSlowTimer[i] = max(eSlowTimer[i], 4.5f)
                        eStatus[i] = eStatus[i] or StatusFlags.SLOWED.bit
                        damageEnemy(i, baseAltDmg * 1.5f, isCrit = true)
                    }
                }
                triggerWeaponFire(1.20f, 0.75f, 2.35f, 2.45f)
                triggerWeaponImpact(cryX, cryY, cryZ, 0.94f, 0.75f, 2.35f, 2.45f)
                audio.playPerfectDash()
            }
            WeaponDef.PRISM_SPLITTER -> {
                // 7 high-bounce prismatic spheres marking enemies on hit
                for (k in -3..3) {
                    val dirX = convX + rX * (k * 0.14f)
                    val dirZ = convZ + rZ * (k * 0.14f)
                    val len = sqrt(dirX * dirX + convY * convY + dirZ * dirZ).coerceAtLeast(0.01f)
                    spawnProjectile(
                        friendly = true,
                        x = muzzleX, y = muzzleY, z = muzzleZ,
                        vx = (dirX / len) * 44f, vy = (convY / len) * 44f, vz = (dirZ / len) * 44f,
                        dmg = baseAltDmg * 1.32f, pierce = pierceCount + 1,
                        radius = 0.38f, life = 2.4f, cr = 2.45f, cg = 2.0f, cb = 0.72f,
                        visualKind = 7, hitStyle = 6, bounce = 4
                    )
                }
                triggerWeaponFire(1.18f, 2.45f, 2.0f, 0.72f)
                triggerWeaponImpact(camX + fwdX * 6f, camY + fwdY * 6f, camZ + fwdZ * 6f, 0.86f, 2.45f, 2.0f, 0.72f)
                audio.playUpgrade()
            }
            WeaponDef.PENANCE_RIPPER -> {
                // 5 heavy ricocheting blood sawblades shredding ranks
                for (k in -2..2) {
                    val dirX = convX + rX * (k * 0.15f)
                    val dirZ = convZ + rZ * (k * 0.15f)
                    val len = sqrt(dirX * dirX + convY * convY + dirZ * dirZ).coerceAtLeast(0.01f)
                    spawnProjectile(
                        friendly = true,
                        x = muzzleX, y = muzzleY, z = muzzleZ,
                        vx = (dirX / len) * 42f, vy = (convY / len) * 42f, vz = (dirZ / len) * 42f,
                        dmg = baseAltDmg * 1.65f, pierce = pierceCount + 5,
                        radius = 0.54f, life = 2.2f, cr = 2.45f, cg = 0.30f, cb = 0.95f,
                        visualKind = 3, hitStyle = 1, bounce = 3
                    )
                }
                triggerWeaponFire(1.34f, 2.45f, 0.30f, 0.95f)
                triggerWeaponImpact(camX + fwdX * 5f, camY + fwdY * 5f, camZ + fwdZ * 5f, 0.95f, 2.45f, 0.30f, 0.95f)
                audio.playEnemyDeath(0f, true)
            }
        }
        if (synAlchemistJudgment) {
            for (side in -1..1 step 2) {
                val dx = convX + rX * (side * 0.14f)
                val dz = convZ + rZ * (side * 0.14f)
                val len = sqrt(dx * dx + convY * convY + dz * dz).coerceAtLeast(0.01f)
                spawnProjectile(
                    friendly = true,
                    x = muzzleX, y = muzzleY, z = muzzleZ,
                    vx = (dx / len) * 38f, vy = (convY / len) * 38f + 1.0f, vz = (dz / len) * 38f,
                    dmg = baseAltDmg * 1.15f, pierce = pierceCount,
                    radius = 0.36f, life = 2.4f, cr = 2.4f, cg = 1.65f, cb = 0.35f,
                    homing = true, visualKind = 7, hitStyle = 6
                )
            }
        }
        if (synBloodEcho) {
            for (i in 0 until MAX_ENEMIES) {
                if (!eActive[i] || eDissolve[i] > 0f) continue
                if (hypot(eX[i] - px, eZ[i] - pz) < 12f) {
                    eMarkTimer[i] = max(eMarkTimer[i], 4.5f)
                    eStatus[i] = eStatus[i] or StatusFlags.MARKED.bit
                }
            }
        }
        if (altEchoPerk) {
            altFireCharge = max(altFireCharge, 0.18f)
        }
        if (hasTalent(ClassTalent.ORACLE_OMEN_CONDUIT)) {
            ultCharge = min(1f, ultCharge + 0.12f)
        }
        advanceContract(kind = 2, amount = 1)
        showSubtitle("ALT: ${wep.altFireName.uppercase()}", 1.35f)
    }

    private fun tryTriggerUlt() {
        if (ultCharge < 1f) return
        ultCharge = 0f
        ultActiveTimer = if (ultSurge) 7.3f else 5.8f
        if (hasTalent(ClassTalent.PENITENT_MARTYR_PYRE)) {
            shield = min(maxShield, shield + 1f)
            invulnTimer = max(invulnTimer, 2.5f)
        }
        if (hasTalent(ClassTalent.REAPER_BLACK_OFFERING) && reaperUltShieldCd <= 0f) {
            shield = min(maxShield, shield + 1f)
            reaperUltShieldCd = 20f
        }
        val pc = settings.selectedClass
        lastFlashR = ((pc.colorHex shr 16) and 0xFF) / 255f
        lastFlashG = ((pc.colorHex shr 8) and 0xFF) / 255f
        lastFlashB = (pc.colorHex and 0xFF) / 255f
        lastFlashStrength = 1.7f
        shockwaveDistort = 0.95f
        chromaticAberration = 0.78f
        speedPulse = 1.0f
        triggerWeaponImpact(px, camY, pz, 1.15f, lastFlashR * 1.7f, lastFlashG * 1.7f, lastFlashB * 1.7f)
        shakeMag = max(shakeMag, 0.8f)
        triggerRipple(px, pz, lastFlashR, lastFlashG, lastFlashB, 1.4f)
        spawnDecal(px, pz, 5.6f, 2f)

        val ultRange = if (hasTalent(ClassTalent.REAPER_BLACK_OFFERING)) 21.25f else 17f
        val ultDmgMult = if (hasTalent(ClassTalent.CANTOR_BELL_CONVERGENCE)) 1.22f else 1f
        for (i in 0 until MAX_ENEMIES) {
            if (!eActive[i] || eDissolve[i] > 0f) continue
            val dx = eX[i] - px
            val dz = eZ[i] - pz
            val d = hypot(dx, dz)
            if (d < ultRange) {
                damageEnemy(i, 78f * effectiveDamageMult() * ultDmgMult, isCrit = true)
                if (d > 0.01f && eKind[i] != EnemyKind.ARCHON.id) {
                    eVx[i] += (dx / d) * 15f
                    eVz[i] += (dz / d) * 15f
                }
                eStunTimer[i] = max(eStunTimer[i], if (eKind[i] == EnemyKind.ARCHON.id) 0.5f else 1.2f)
            }
        }
        spawnBurst(px, 1.2f, pz, 38, lastFlashR * 1.7f, lastFlashG * 1.7f, lastFlashB * 1.7f, 12f)
        showSubtitle("ULT: ${pc.ultName.uppercase()}", 2.2f)
        audio.playUlt()
    }

    private fun tryRingBell() {
        if (bellCharge < 1f) return
        bellCharge = 0f
        bellUsedInRun = true
        lastFlashR = 0.68f
        lastFlashG = 0.34f
        lastFlashB = 0.96f
        lastFlashStrength = 2.0f
        shockwaveDistort = 1.0f
        chromaticAberration = 0.9f
        triggerWeaponImpact(px, camY + 0.6f, pz, 1.08f, 0.85f, 0.42f, 1.85f)
        shakeMag = max(shakeMag, 0.95f)
        val bellRange = (if (settings.selectedClass == PlayerClass.WARDEN) 28f else 21f) *
            (if (hasTalent(ClassTalent.CANTOR_ECHO_WARD)) 1.28f else 1f)
        triggerRipple(0f, 0f, 0.68f, 0.34f, 0.96f, 1.6f)
        spawnDecal(px, pz, 4.4f, 1f)

        val parryMult = (1f + (if (parryBoost) 0.65f else 0f) + bestiaryTier(EnemyKind.INQUISITOR) * 0.08f)
        var reflected = 0
        for (i in 0 until MAX_PROJ) {
            if (pActive[i] && !pFriendly[i]) {
                val dist = hypot(pX[i] - px, pZ[i] - pz)
                if (dist < bellRange) {
                    pFriendly[i] = true
                    pVx[i] = -pVx[i] * 2.2f
                    pVy[i] = -pVy[i] * 1.2f
                    pVz[i] = -pVz[i] * 2.2f
                    pDmg[i] = 68f * dmgMult * parryMult
                    pPierce[i] = 1
                    pLife[i] = 2.2f
                    pColorR[i] = 1.3f; pColorG[i] = 0.55f; pColorB[i] = 2.2f
                    reflected++
                } else {
                    pActive[i] = false
                }
            }
        }
        if (reflected > 0) {
            parries += reflected
            parryFlash = 1f
            counterWindowTimer = max(counterWindowTimer, if (hasArtifact(Artifact.SUN_DIADEM)) 4.8f else 2.8f)
            audio.playParry()
        }

        val matriarchBonus = 1f + bestiaryTier(EnemyKind.MATRIARCH) * 0.06f
        val bellStunMult = if (currentMutator == ArenaMutator.IRON_AEGIS) 1.45f else 1f
        val bellHits = if (synBellJudgment) 2 else 1
        repeat(bellHits) {
            for (i in 0 until MAX_ENEMIES) {
                if (!eActive[i] || eDissolve[i] > 0f) continue
                if (hypot(eX[i] - px, eZ[i] - pz) > bellRange) continue
                val isBoss = eKind[i] == EnemyKind.ARCHON.id || eKind[i] == EnemyKind.GATEKEEPER.id
                val breakShieldOrTelegraph = eKind[i] == EnemyKind.IRON_PHALANX.id || eTelegraph[i] > 0.25f
                eStunTimer[i] = max(eStunTimer[i], (if (isBoss) 0.7f else 2.4f) * bellStunMult)
                eStatus[i] = eStatus[i] or StatusFlags.STUNNED.bit
                if (frostNovaPerk && hypot(eX[i] - px, eZ[i] - pz) < 12f) {
                    eSlowTimer[i] = max(eSlowTimer[i], 3.5f)
                    eStatus[i] = eStatus[i] or StatusFlags.SLOWED.bit
                }
                if (hasArtifact(Artifact.ABYSS_THORN)) {
                    eMarkTimer[i] = max(eMarkTimer[i], 3.6f)
                    eStatus[i] = eStatus[i] or StatusFlags.MARKED.bit
                }
                if (breakShieldOrTelegraph && !isBoss) {
                    triggerGuardBreak(i, 24f * dmgMult * matriarchBonus)
                }
                damageEnemy(i, 42f * dmgMult * matriarchBonus, isCrit = reflected > 0)
            }
        }
        if (synImmortalBastion && reflected > 0) {
            altFireCharge = min(1f, altFireCharge + 0.50f)
        }
        if (hasTalent(ClassTalent.WANDERER_VESPERS)) {
            adjustSanity(15f)
            ultCharge = min(1f, ultCharge + 0.14f)
        }
        if (hasTalent(ClassTalent.WARDEN_CATHEDRAL_AEGIS)) {
            wardenAegisActive = true
            dashCooldown = max(0f, dashCooldown - dashCooldownBase * 0.30f)
        }
        val healAmt = (if (settings.selectedClass == PlayerClass.CANTOR || bellShieldBurst) 1.0f else 0.5f) +
            (if (parryBoost && reflected > 0) 0.5f else 0f)
        shield = min(maxShield, shield + healAmt)
        adjustSanity(18f)
        var banishedPhantoms = 0
        for (p in 0 until MAX_PHANTOMS) {
            if (!phActive[p]) continue
            phActive[p] = false
            phDissolving[p] = false
            phDissolveProg[p] = 0f
            banishedPhantoms++
            spawnBurst(phX[p], phY[p], phZ[p], 10, 0.78f, 0.42f, 1.85f, 6.2f)
        }
        if (banishedPhantoms > 0) activePhantomCount = 0
        phantomPulse = 0f
        whisperTimer = min(whisperTimer, 0.35f)
        dreadEchoCooldown = max(dreadEchoCooldown, 8.5f)
        paranoiaStingerCooldown = max(paranoiaStingerCooldown, 10.0f)
        advanceContract(kind = 2, amount = 1)
        showSubtitle(
            if (reflected > 0) "DZWON ODBIŁ $reflected POCISKI!" else "DZWON POD KATEDRĄ",
            2.1f
        )
        audio.playBell()
    }

    private fun spawnWaveOpening() {
        val count = min(6, 2 + wave / 2)
        for (i in 0 until count) {
            spawnRandomEnemy(forceElite = (i == 0 && wave >= 2 && wave % 2 == 0))
        }
    }

    private fun spawnMiniBossForWave() {
        val mbKinds = arrayOf(EnemyKind.HERALD, EnemyKind.MATRIARCH, EnemyKind.INQUISITOR, EnemyKind.EXECUTIONER)
        val kind = mbKinds[((wave - 2).coerceAtLeast(0)) % mbKinds.size]
        spawnMiniBoss(kind)
    }

    internal fun spawnMiniBoss(kind: EnemyKind): Int? {
        val slot = allocateEnemySlot() ?: return null
        val angle = randFloat() * (PI.toFloat() * 2f)
        val sx = cos(angle) * 16.5f
        val sz = sin(angle) * 16.5f
        val modHpScale = if (RunModifier.BLOOD_ECLIPSE in activeModifiers) 1.25f else 1f
        val hp = kind.baseHp * (1f + (wave - 2).coerceAtLeast(0) * 0.22f) * settings.difficulty.enemyHpMult * modHpScale

        eActive[slot] = true
        eKind[slot] = kind.id
        eElite[slot] = EliteAffix.BLOOD.ordinal
        eStatus[slot] = 0
        eX[slot] = sx
        eY[slot] = when (kind) {
            EnemyKind.MATRIARCH -> 1.05f
            EnemyKind.EXECUTIONER -> 1.55f
            else -> 2.4f
        }
        eZ[slot] = sz
        eVx[slot] = 0f; eVz[slot] = 0f
        eYaw[slot] = atan2(px - sx, pz - sz)
        eHp[slot] = hp; eMaxHp[slot] = hp
        eHitFlash[slot] = 0f; eDissolve[slot] = 0f
        eAttackTimer[slot] = 2.0f
        eTelegraph[slot] = 0f
        eStunTimer[slot] = 0f; eSlowTimer[slot] = 0f; eMarkTimer[slot] = 0f
        ePulsePhase[slot] = 0f; eBossPhase[slot] = 1
        eMovePhase[slot] = 0f; eAttackRecoil[slot] = 0f
        activeMiniBossSlot = slot

        val spec = kind.bossIntroSpec()
        triggerRipple(
            sx, sz,
            when (kind) {
                EnemyKind.INQUISITOR -> 1.15f
                EnemyKind.EXECUTIONER -> 2.05f
                else -> 1.85f
            },
            when (kind) {
                EnemyKind.INQUISITOR -> 0.42f
                EnemyKind.EXECUTIONER -> 0.22f
                else -> 0.78f
            },
            when (kind) {
                EnemyKind.MATRIARCH -> 0.28f
                EnemyKind.INQUISITOR -> 1.65f
                EnemyKind.EXECUTIONER -> 1.35f
                else -> 0.22f
            },
            1.45f
        )
        spawnDecal(sx, sz, 4.8f, 1f)
        spawnBurst(sx, eY[slot], sz, 32, 2.2f, 1.1f, 0.25f, 9f)
        if (!triggerBossIntro(slot, kind)) {
            showSubtitle("MINI-BOSS: ${kind.title.uppercase()}", 2.6f)
            audio.playBossRoar(spec?.roarPitch ?: 1.18f)
            if (spec != null) narrate(spec.narratorCue, urgent = true)
        }
        return slot
    }

    internal fun spawnMainBoss(kind: EnemyKind): Int {
        val slot = allocateEnemySlot() ?: 0
        val bossTier = ((wave / 3) - 1).coerceAtLeast(0)
        val modHpScale = if (RunModifier.BLOOD_ECLIPSE in activeModifiers) 1.25f else 1f
        val hp = kind.baseHp * (1f + bossTier * 0.55f) * settings.difficulty.enemyHpMult * modHpScale
        val spawnY = if (kind == EnemyKind.GATEKEEPER) 3.8f else 5.4f
        eActive[slot] = true
        eKind[slot] = kind.id
        eElite[slot] = EliteAffix.BLOOD.ordinal
        eStatus[slot] = 0
        eX[slot] = 0f
        eY[slot] = spawnY
        eZ[slot] = -12f
        eVx[slot] = 0f
        eVz[slot] = 0f
        eYaw[slot] = 0f
        eHp[slot] = hp
        eMaxHp[slot] = hp
        eHitFlash[slot] = 0f
        eDissolve[slot] = 0f
        eAttackTimer[slot] = 2.0f
        eTelegraph[slot] = 0f
        eStunTimer[slot] = 0f
        eSlowTimer[slot] = 0f
        eMarkTimer[slot] = 0f
        ePulsePhase[slot] = 0f
        eBossPhase[slot] = 1
        eMovePhase[slot] = 0f
        eAttackRecoil[slot] = 0f
        activeBossSlot = slot

        val spec = kind.bossIntroSpec()
        if (kind == EnemyKind.GATEKEEPER) {
            triggerRipple(0f, -12f, 0.35f, 1.45f, 1.85f, 1.65f)
            spawnBurst(0f, spawnY, -12f, 45, 0.45f, 1.65f, 2.15f, 11f)
        } else {
            triggerRipple(0f, -12f, 1.4f, 0.25f, 0.28f, 1.6f)
            spawnBurst(0f, spawnY, -12f, 45, 1.8f, 0.55f, 0.25f, 11f)
        }
        spawnDecal(0f, -12f, 6.2f, 1f)

        if (!triggerBossIntro(slot, kind)) {
            showSubtitle("${kind.title.uppercase()} POWRACA", 2.4f)
            audio.playBossRoar(spec?.roarPitch ?: 0.94f)
            if (spec != null) narrate(spec.narratorCue, urgent = true)
        }
        return slot
    }

    private fun triggerBossIntro(slot: Int, kind: EnemyKind): Boolean {
        val spec = kind.bossIntroSpec() ?: return false
        if (!seenBossIntros.add(kind)) return false
        bossCutsceneFocusIdx = slot
        bossCutsceneKind = kind
        bossCutsceneDuration = spec.durationSec
        cutsceneTimer = 0f
        cutsceneAct = 0
        cutsceneTitle = spec.title
        cutsceneSubtitle = spec.epithet
        cutsceneClassification = "${spec.classificationPrefix}  ·  FALA $wave"
        mode = GameMode.CUTSCENE_BOSS
        updateBossCutsceneCamera(0f, spec, eX[slot], eY[slot], eZ[slot])
        audio.playCutsceneChord(spec.chordPitch)
        audio.playBossRoar(spec.roarPitch)
        narrate(spec.narratorCue, urgent = true)
        return true
    }

    private fun updateBossCutsceneCamera(
        rawU: Float,
        spec: BossIntroSpec,
        bx: Float,
        by: Float,
        bz: Float
    ) {
        val u = rawU.coerceIn(0f, 1f)
        // Orient the orbital arc toward the arena interior so edge-spawned mini-bosses never clip behind pillars
        val baseAngle = atan2(-bx, -bz)
        val orbitOffset: Float
        val dist: Float
        val camTargetY: Float
        val fovOffset: Float

        when {
            u < 0.42f -> {
                val t = smoothstep(u / 0.42f)
                orbitOffset = lerp( -0.78f, -0.15f, t )
                dist = lerp(spec.camMaxDist, spec.camMinDist, t)
                camTargetY = lerp(spec.camLowY, by + 0.18f, t)
                fovOffset = lerp(0f, -9.0f, t)
            }
            u < 0.85f -> {
                val t = smoothstep((u - 0.42f) / 0.43f)
                orbitOffset = lerp(-0.15f, 0.52f, t)
                dist = lerp(spec.camMinDist, spec.camMaxDist * 0.96f, t)
                camTargetY = lerp(by + 0.18f, spec.camHighY, t)
                fovOffset = lerp(-9.0f, -6.0f, t)
            }
            else -> {
                val t = smoothstep((u - 0.85f) / 0.15f)
                orbitOffset = lerp(0.52f, 0.78f, t)
                dist = lerp(spec.camMaxDist * 0.96f, spec.camMaxDist * 1.18f, t)
                camTargetY = lerp(spec.camHighY, max(2.2f, py + PLAYER_EYE_HEIGHT), t)
                fovOffset = lerp(-6.0f, 0f, t)
            }
        }

        // Dramatic micro-shake right as the title slams into focus (u ~ 0.18..0.38)
        val shakeScale = if (settings.reducedShake) 0.22f else 1f
        val shakePulse = if (u in 0.18f..0.38f) {
            val s = 1f - ((u - 0.18f) / 0.20f)
            s * s * (if (spec.isMiniBoss) 0.12f else 0.20f) * shakeScale
        } else 0f
        bossCutsceneShake = shakePulse
        val shakeX = sin(u * 195f) * shakePulse
        val shakeY = cos(u * 240f) * shakePulse * 0.75f

        val angle = baseAngle + orbitOffset
        var targetX = bx + sin(angle) * dist + shakeX
        var targetZ = bz + cos(angle) * dist
        // Keep camera safely inside cathedral pillar perimeter
        val radialDist = hypot(targetX, targetZ)
        val maxCamR = ARENA_RADIUS - 2.2f
        if (radialDist > maxCamR) {
            val clampScale = maxCamR / radialDist
            targetX *= clampScale
            targetZ *= clampScale
        }

        camX = targetX
        camZ = targetZ
        camY = max(0.95f, camTargetY + shakeY)
        val lookY = by + spec.lookYOffset
        camYaw = atan2(-(bx - camX), -(bz - camZ))
        camPitch = atan2(lookY - camY, hypot(bx - camX, bz - camZ).coerceAtLeast(0.5f))
        bossCutsceneFovOffset = fovOffset
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
    private fun smoothstep(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    private fun allocateEnemySlot(): Int? {
        for (i in 0 until MAX_ENEMIES) {
            if (!eActive[i]) return i
        }
        return null
    }

    internal fun spawnRandomEnemy(forceElite: Boolean, forcedKind: EnemyKind? = null): Int? {
        val slot = allocateEnemySlot() ?: return null
        val isSafeOpening = wave == 1 && runTime < 4.5f

        val kind = forcedKind ?: run {
            val r = randFloat()
            if (isSafeOpening) {
                when {
                    r > 0.70f -> EnemyKind.CULTIST
                    r > 0.42f -> EnemyKind.ORACLE
                    r > 0.20f -> EnemyKind.CINDER_MITE
                    else -> EnemyKind.SQUID
                }
            } else {
                when {
                    wave >= 4 && r > 0.94f -> EnemyKind.IRON_PHALANX
                    wave >= 4 && r > 0.88f -> EnemyKind.PLAGUE_CENSER
                    wave >= 3 && r > 0.82f -> EnemyKind.JUGGERNAUT
                    wave >= 3 && r > 0.76f -> EnemyKind.MORTAR
                    wave >= 3 && r > 0.70f -> EnemyKind.RIFTWEAVER
                    wave >= 3 && r > 0.64f -> EnemyKind.SENTINEL
                    wave >= 2 && r > 0.58f -> EnemyKind.SERAPH
                    wave >= 2 && r > 0.52f -> EnemyKind.HARPOONER
                    wave >= 2 && r > 0.46f -> EnemyKind.ASH_MARKSMAN
                    wave >= 2 && r > 0.40f -> EnemyKind.SAPPER
                    wave >= 2 && r > 0.34f -> EnemyKind.WRAITH
                    wave >= 2 && r > 0.28f -> EnemyKind.ORACLE
                    r > 0.22f -> EnemyKind.CULTIST
                    r > 0.14f -> EnemyKind.LEECH
                    r > 0.08f -> EnemyKind.SPIDER
                    r > 0.03f -> EnemyKind.CINDER_MITE
                    else -> EnemyKind.SQUID
                }
            }
        }
        val eliteAffix = if (forceElite && kind != EnemyKind.CINDER_MITE) {
            val eRoll = nextEliteRandInt(3)
            when (eRoll) {
                0 -> EliteAffix.ARMORED
                1 -> EliteAffix.FRENZIED
                else -> EliteAffix.BLOOD
            }
        } else EliteAffix.NONE

        // Ensure spawns stay safely >= 14.5 units from the player, and bias Wave 1 into forward view cone
        var sx = 0f
        var sz = 0f
        var found = false
        for (attempt in 0 until 10) {
            val angle = if (isSafeOpening) {
                val fwdAngle = atan2(-cos(yaw), -sin(yaw))
                fwdAngle + (randFloat() - 0.5f) * 2.2f
            } else {
                randFloat() * (PI.toFloat() * 2f)
            }
            val dist = if (isSafeOpening) 18.0f + randFloat() * 3.5f else 16.5f + randFloat() * 5.2f
            val tx = cos(angle) * dist
            val tz = sin(angle) * dist
            if (hypot(tx - px, tz - pz) >= 14.5f) {
                sx = tx
                sz = tz
                found = true
                break
            }
        }
        if (!found) {
            val away = atan2(-pz, -px) + (randFloat() - 0.5f) * 0.8f
            sx = cos(away) * 20.5f
            sz = sin(away) * 20.5f
        }

        val modHpScale = if (RunModifier.BLOOD_ECLIPSE in activeModifiers) 1.25f else 1f
        val hpScale = (1f + (wave - 1) * 0.20f) * settings.difficulty.enemyHpMult * modHpScale * when (eliteAffix) {
            EliteAffix.ARMORED -> 2.1f
            EliteAffix.FRENZIED -> 1.5f
            EliteAffix.BLOOD -> 1.85f
            EliteAffix.NONE -> 1.0f
        }
        val hp = kind.baseHp * hpScale
        val spawnGround = ArenaLayout.groundHeightAt(sx, sz)

        eActive[slot] = true
        eKind[slot] = kind.id
        eElite[slot] = eliteAffix.ordinal
        eStatus[slot] = 0
        eX[slot] = sx
        eY[slot] = spawnGround + when (kind) {
            EnemyKind.SQUID -> 2.3f + randFloat() * 1.1f
            EnemyKind.SPIDER -> 0.75f
            EnemyKind.ORACLE -> 3.0f + randFloat() * 0.9f
            EnemyKind.CULTIST -> 1.45f
            EnemyKind.WRAITH -> 1.35f
            EnemyKind.JUGGERNAUT -> 1.55f
            EnemyKind.LEECH -> 0.48f
            EnemyKind.SERAPH -> 3.3f + randFloat() * 0.8f
            EnemyKind.SENTINEL -> 1.85f
            EnemyKind.HERALD -> 2.6f
            EnemyKind.MATRIARCH -> 1.05f
            EnemyKind.INQUISITOR -> 1.85f
            EnemyKind.ARCHON -> 5.4f
            EnemyKind.SAPPER -> 1.05f
            EnemyKind.MORTAR -> 1.05f
            EnemyKind.RIFTWEAVER -> 2.1f + randFloat() * 0.5f
            EnemyKind.HARPOONER -> 1.15f
            EnemyKind.GATEKEEPER -> 4.4f
            EnemyKind.CINDER_MITE -> 0.42f
            EnemyKind.ASH_MARKSMAN -> 1.55f
            EnemyKind.IRON_PHALANX -> 1.45f
            EnemyKind.PLAGUE_CENSER -> 2.35f + randFloat() * 0.4f
            EnemyKind.EXECUTIONER -> 1.55f
        }
        eZ[slot] = sz
        eVx[slot] = 0f
        eVz[slot] = 0f
        eYaw[slot] = atan2(px - sx, pz - sz)
        eHp[slot] = hp
        eMaxHp[slot] = hp
        eHitFlash[slot] = 0f
        eDissolve[slot] = 0f
        val baseCd = if (isSafeOpening) 2.2f + randFloat() * 1.0f else 1.45f + randFloat() * 1.3f
        eAttackTimer[slot] = baseCd / settings.difficulty.attackRateMult.coerceAtLeast(0.5f)
        eTelegraph[slot] = 0f
        eStunTimer[slot] = 0f
        eSlowTimer[slot] = 0f
        eMarkTimer[slot] = 0f
        ePulsePhase[slot] = randFloat() * 6.28f
        eBossPhase[slot] = 1
        eMovePhase[slot] = randFloat() * 6.28f
        eAttackRecoil[slot] = 0f

        spawnBurst(sx, eY[slot], sz, 10, 0.9f, 0.35f, 1.2f, 5f)
        if (eliteAffix != EliteAffix.NONE) {
            showSubtitle("ELITA: ${eliteAffix.label.uppercase()} ${kind.title.uppercase()}", 2.0f)
        }
        // Cinder Mites naturally spawn as a pair swarm when summoned randomly
        if (forcedKind == null && kind == EnemyKind.CINDER_MITE && activeEnemyCount < MAX_ENEMIES - 6) {
            spawnRandomEnemy(forceElite = false, forcedKind = EnemyKind.CINDER_MITE)
        }
        return slot
    }

    private fun updateEnemies(dt: Float) {
        var count = 0
        var strongestThreat = 0f
        var strongestAngle = 0f
        var bossFound = -1
        var miniBossFound = -1

        for (i in 0 until MAX_ENEMIES) {
            if (!eActive[i]) continue
            if (eDissolve[i] > 0f) {
                val dissolveRate = when (eKind[i]) {
                    EnemyKind.ARCHON.id, EnemyKind.GATEKEEPER.id -> 0.52f
                    EnemyKind.HERALD.id, EnemyKind.MATRIARCH.id, EnemyKind.INQUISITOR.id, EnemyKind.EXECUTIONER.id -> 0.72f
                    else -> 1.08f
                }
                eDissolve[i] += dt * dissolveRate
                if (eDissolve[i] >= 1f) {
                    eActive[i] = false
                    if (activeBossSlot == i) activeBossSlot = -1
                    if (activeMiniBossSlot == i) activeMiniBossSlot = -1
                }
                continue
            }
            count++
            val kind = EnemyKind.entries.getOrElse(eKind[i]) { EnemyKind.SQUID }
            if (kind.isBoss) bossFound = i
            if (kind.isMiniBoss) miniBossFound = i

            ePulsePhase[i] += dt * 3.1f * tempoMultiplier
            eHitFlash[i] = max(0f, eHitFlash[i] - dt * 6.5f)
            eAttackRecoil[i] = max(0f, eAttackRecoil[i] - dt * 3.8f)
            if (eShatterCd[i] > 0f) eShatterCd[i] = max(0f, eShatterCd[i] - dt)
            if (eSlowTimer[i] > 0f) {
                eSlowTimer[i] -= dt
                if (eSlowTimer[i] <= 0f) eStatus[i] = eStatus[i] and StatusFlags.SLOWED.bit.inv()
            }
            if (eMarkTimer[i] > 0f) {
                eMarkTimer[i] -= dt
                if (eMarkTimer[i] <= 0f) eStatus[i] = eStatus[i] and StatusFlags.MARKED.bit.inv()
            }
            if (eStunTimer[i] > 0f) {
                eStunTimer[i] -= dt
                if (eStunTimer[i] <= 0f) eStatus[i] = eStatus[i] and StatusFlags.STUNNED.bit.inv()
                eVx[i] *= 0.88f
                eVz[i] *= 0.88f
                continue
            }

            val elite = EliteAffix.entries[eElite[i]]
            val dx = px - eX[i]
            val dz = pz - eZ[i]
            val dist = hypot(dx, dz).coerceAtLeast(0.01f)
            val dirX = dx / dist
            val dirZ = dz / dist
            eYaw[i] = atan2(dx, dz)

            if ((kind == EnemyKind.ARCHON || kind == EnemyKind.GATEKEEPER) && eBossPhase[i] == 1 && eHp[i] < eMaxHp[i] * 0.5f) {
                eBossPhase[i] = 2
                if (kind == EnemyKind.GATEKEEPER) {
                    triggerRipple(eX[i], eZ[i], 0.32f, 1.65f, 2.05f, 1.55f)
                    showSubtitle("ODŹWIERNY II FAZA  ·  WYŁOM PRÓŻNI", 2.4f)
                    audio.playBossRoar(0.80f)
                    narrate("Druga faza Odźwiernego! Brama próżni otwiera się na oścież.", urgent = true)
                } else {
                    triggerRipple(eX[i], eZ[i], 1.8f, 0.25f, 0.22f, 1.5f)
                    showSubtitle("ARCHON II FAZA  ·  ZAĆMIENIE KRWI", 2.4f)
                    audio.playBossRoar(0.94f)
                    narrate("Druga faza Archona! Krew spływa z niebios.", urgent = true)
                }
                shockwaveDistort = 0.8f
                shakeMag = 0.9f
                spawnRandomEnemy(forceElite = false)
                spawnRandomEnemy(forceElite = false)
            }

            var sepX = 0f
            var sepZ = 0f
            for (j in 0 until MAX_ENEMIES) {
                if (j == i || !eActive[j] || eDissolve[j] > 0f) continue
                val otherKind = EnemyKind.entries.getOrElse(eKind[j]) { EnemyKind.SQUID }
                val sdx = eX[i] - eX[j]
                val sdz = eZ[i] - eZ[j]
                val sd = hypot(sdx, sdz)
                val minSep = (kind.radius + otherKind.radius) * 0.96f +
                    (if (kind.isBoss || otherKind.isBoss) 0.85f else if (kind.isMiniBoss || otherKind.isMiniBoss) 0.35f else 0f)
                if (sd in 0.001f..minSep) {
                    val push = (minSep - sd) / minSep
                    sepX += (sdx / sd) * push * 5.8f
                    sepZ += (sdz / sd) * push * 5.8f
                }
            }

            val slowFactor = if (eSlowTimer[i] > 0f) 0.55f else 1f
            val mutatorSpd = (if (currentMutator == ArenaMutator.BLOOD_FRENZY) 1.25f else 1f) *
                (if (RunModifier.HASTE_HORDE in activeModifiers) 1.22f else 1f)
            val waveSpeedRamp = when (wave) {
                1 -> 0.80f
                2 -> 0.90f
                else -> 1.0f
            }
            val frenzy = (if (elite == EliteAffix.FRENZIED) 1.38f else 1f) * mutatorSpd * (1f + (tempoMultiplier - 1f) * 0.45f)
            val desiredSpeed = kind.speed * slowFactor * frenzy * waveSpeedRamp * settings.difficulty.enemySpeedMult

            val moveWeight = when (kind) {
                EnemyKind.SQUID -> if (dist < 7f) -0.25f else 1f
                EnemyKind.SPIDER -> 1.18f
                EnemyKind.ORACLE -> if (dist < 11f) -0.35f else 0.7f
                EnemyKind.CULTIST -> if (dist < 10f) -0.30f else 0.85f
                EnemyKind.WRAITH -> 1.24f
                EnemyKind.JUGGERNAUT -> 0.86f
                EnemyKind.LEECH -> 1.32f
                EnemyKind.SERAPH -> if (dist < 12f) -0.3f else 0.9f
                EnemyKind.SENTINEL -> if (dist < 8f) 0f else 0.45f
                EnemyKind.HERALD -> 1.05f
                EnemyKind.MATRIARCH -> if (dist < 8.5f) -0.15f else 0.85f
                EnemyKind.INQUISITOR -> if (dist < 10f) -0.25f else 0.92f
                EnemyKind.ARCHON -> if (dist < 9f) -0.2f else 0.75f
                EnemyKind.SAPPER -> 1.35f
                EnemyKind.MORTAR -> if (dist < 14f) -0.2f else 0.45f
                EnemyKind.RIFTWEAVER -> 1.15f
                EnemyKind.HARPOONER -> if (dist < 9f) -0.1f else 1.05f
                EnemyKind.GATEKEEPER -> if (dist < 10f) -0.2f else 0.70f
                EnemyKind.CINDER_MITE -> 1.38f
                EnemyKind.ASH_MARKSMAN -> when {
                    dist < 16f -> -0.55f
                    dist > 26f -> 0.95f
                    else -> 0.12f
                }
                EnemyKind.IRON_PHALANX -> if (dist < 4.5f) 0.35f else 0.85f
                EnemyKind.PLAGUE_CENSER -> if (dist < 11f) -0.3f else 0.82f
                EnemyKind.EXECUTIONER -> 1.12f
            }
            val zigStrafe = if (kind == EnemyKind.CINDER_MITE) sin(ePulsePhase[i] * 2.4f) * desiredSpeed * 0.65f else 0f
            val targetVx = dirX * desiredSpeed * moveWeight - dirZ * zigStrafe + sepX
            val targetVz = dirZ * desiredSpeed * moveWeight + dirX * zigStrafe + sepZ
            eVx[i] += (targetVx - eVx[i]) * min(1f, dt * 4.5f)
            eVz[i] += (targetVz - eVz[i]) * min(1f, dt * 4.5f)
            eX[i] += eVx[i] * dt
            eZ[i] += eVz[i] * dt
            eMovePhase[i] += hypot(eVx[i], eVz[i]) * dt * 2.2f

            val eGround = ArenaLayout.groundHeightAt(eX[i], eZ[i])
            when (kind) {
                EnemyKind.SQUID -> eY[i] = eGround + 2.2f + sin(ePulsePhase[i]) * 0.35f
                EnemyKind.ORACLE -> eY[i] = eGround + 3.1f + sin(ePulsePhase[i]) * 0.4f
                EnemyKind.WRAITH -> eY[i] = eGround + 1.35f + sin(ePulsePhase[i] * 1.4f) * 0.25f
                EnemyKind.SERAPH -> eY[i] = eGround + 3.4f + sin(ePulsePhase[i] * 1.1f) * 0.45f
                EnemyKind.SENTINEL -> eY[i] = eGround + 1.85f + sin(ePulsePhase[i] * 0.8f) * 0.18f
                EnemyKind.HERALD -> eY[i] = eGround + 2.5f + sin(ePulsePhase[i] * 0.9f) * 0.45f
                EnemyKind.INQUISITOR -> eY[i] = eGround + 1.85f + sin(ePulsePhase[i] * 0.7f) * 0.22f
                EnemyKind.ARCHON -> eY[i] = eGround + 4.6f + sin(ePulsePhase[i] * 0.5f) * 0.65f
                EnemyKind.RIFTWEAVER -> eY[i] = eGround + 2.2f + sin(ePulsePhase[i] * 1.3f) * 0.32f
                EnemyKind.GATEKEEPER -> eY[i] = eGround + 4.2f + sin(ePulsePhase[i] * 0.6f) * 0.42f
                EnemyKind.PLAGUE_CENSER -> eY[i] = eGround + 2.35f + sin(ePulsePhase[i] * 1.1f) * 0.30f
                EnemyKind.SPIDER -> eY[i] = eGround + 0.75f
                EnemyKind.CULTIST -> eY[i] = eGround + 1.45f
                EnemyKind.JUGGERNAUT -> eY[i] = eGround + 1.55f
                EnemyKind.LEECH -> eY[i] = eGround + 0.48f
                EnemyKind.MATRIARCH -> eY[i] = eGround + 1.05f
                EnemyKind.SAPPER -> eY[i] = eGround + 1.05f
                EnemyKind.MORTAR -> eY[i] = eGround + 1.05f
                EnemyKind.HARPOONER -> eY[i] = eGround + 1.15f
                EnemyKind.CINDER_MITE -> eY[i] = eGround + 0.42f + abs(sin(ePulsePhase[i] * 2.5f)) * 0.14f
                EnemyKind.ASH_MARKSMAN -> eY[i] = eGround + 1.55f
                EnemyKind.IRON_PHALANX -> eY[i] = eGround + 1.45f
                EnemyKind.EXECUTIONER -> eY[i] = eGround + 1.55f
            }

            // Grounded and low-hovering enemies navigate solidly around pillars, monoliths & cover
            if (kind != EnemyKind.ARCHON) {
                val effCoverCheckY = max(eGround, eY[i] - kind.radius * 0.55f)
                resolvePointOutOfCover(eX[i], effCoverCheckY, eZ[i], kind.radius * 0.85f).let { (nx, nz) ->
                    eX[i] = nx
                    eZ[i] = nz
                }
            }

            val r = hypot(eX[i], eZ[i])
            if (r > ARENA_RADIUS - 1.4f) {
                eX[i] *= (ARENA_RADIUS - 1.4f) / r
                eZ[i] *= (ARENA_RADIUS - 1.4f) / r
            }

            eAttackTimer[i] -= dt * frenzy * settings.difficulty.attackRateMult
            if (eAttackTimer[i] < 0.78f && eAttackTimer[i] > 0f) {
                val prevT = eTelegraph[i]
                eTelegraph[i] = (1f - eAttackTimer[i] / 0.78f).coerceIn(0f, 1f)
                if (prevT <= 0.05f) {
                    audio.playTelegraph(kind.id, stereoPan(eX[i], eZ[i]))
                }
            } else if (eAttackTimer[i] <= 0f) {
                eTelegraph[i] = 0f
                eAttackRecoil[i] = 1.0f
                when (kind) {
                    EnemyKind.SQUID -> {
                        eAttackTimer[i] = 2.5f + randFloat() * 1.1f
                        fireEnemyProjectile(eX[i], eY[i], eZ[i], 14.2f, 0f, 0.38f, 2.2f, 0.2f, 0.26f)
                        if (elite != EliteAffix.NONE) {
                            fireEnemyProjectile(eX[i], eY[i], eZ[i], 13.4f, 0.16f, 0.36f, 2.2f, 0.2f, 0.26f)
                            fireEnemyProjectile(eX[i], eY[i], eZ[i], 13.4f, -0.16f, 0.36f, 2.2f, 0.2f, 0.26f)
                        }
                    }
                    EnemyKind.SPIDER -> {
                        eAttackTimer[i] = 2.1f + randFloat() * 0.7f
                        eVx[i] += dirX * 16.5f; eVz[i] += dirZ * 16.5f
                    }
                    EnemyKind.LEECH -> {
                        eAttackTimer[i] = 1.6f + randFloat() * 0.6f
                        eVx[i] += dirX * 18.5f; eVz[i] += dirZ * 18.5f
                    }
                    EnemyKind.ORACLE -> {
                        eAttackTimer[i] = 3.6f + randFloat() * 1.0f
                        val ringCount = if (elite != EliteAffix.NONE) 8 else 5
                        for (k in 0 until ringCount) {
                            val a = (k.toFloat() / ringCount) * PI.toFloat() * 2f + ePulsePhase[i]
                            spawnProjectile(
                                friendly = false, x = eX[i], y = eY[i] * 0.65f, z = eZ[i],
                                vx = cos(a) * 10.2f, vy = -0.25f, vz = sin(a) * 10.2f,
                                dmg = 1f, pierce = 0, radius = 0.42f, life = 4.0f, cr = 2.2f, cg = 0.22f, cb = 0.28f
                            )
                        }
                    }
                    EnemyKind.CULTIST -> {
                        eAttackTimer[i] = 2.75f + randFloat() * 0.9f
                        fireEnemyProjectile(eX[i], eY[i] + 0.3f, eZ[i], 15.0f, -0.18f, 0.36f, 1.4f, 0.38f, 2.2f)
                        fireEnemyProjectile(eX[i], eY[i] + 0.3f, eZ[i], 15.0f, 0f, 0.36f, 1.4f, 0.38f, 2.2f)
                        fireEnemyProjectile(eX[i], eY[i] + 0.3f, eZ[i], 15.0f, 0.18f, 0.36f, 1.4f, 0.38f, 2.2f)
                    }
                    EnemyKind.WRAITH -> {
                        eAttackTimer[i] = 2.4f + randFloat() * 0.9f
                        if (dist > 4.2f) {
                            val sideAngle = yaw + (if (randFloat() > 0.5f) 1.05f else -1.05f)
                            val bx = px - sin(sideAngle) * 5.6f
                            val bz = pz - cos(sideAngle) * 5.6f
                            val br = hypot(bx, bz)
                            val scaleB = if (br > ARENA_RADIUS - 2f) (ARENA_RADIUS - 2f) / br else 1f
                            val (safeBx, safeBz) = resolvePointOutOfCover(bx * scaleB, eY[i] - kind.radius * 0.5f, bz * scaleB, kind.radius * 0.9f)
                            eX[i] = safeBx; eZ[i] = safeBz
                            spawnBurst(eX[i], eY[i], eZ[i], 12, 0.36f, 1.55f, 1.85f, 6.5f)
                            fireEnemyProjectile(eX[i], eY[i], eZ[i], 16.2f, 0f, 0.35f, 0.38f, 1.85f, 2.2f)
                        } else {
                            eVx[i] += dirX * 15f; eVz[i] += dirZ * 15f
                        }
                    }
                    EnemyKind.JUGGERNAUT -> {
                        eAttackTimer[i] = 3.2f + randFloat() * 0.8f
                        triggerRipple(eX[i], eZ[i], 1.85f, 0.78f, 0.22f, 1.25f)
                        spawnDecal(eX[i], eZ[i], 3.2f, 0f)
                        for (k in 0 until 6) {
                            val a = (k / 6f) * PI.toFloat() * 2f + ePulsePhase[i] * 0.4f
                            spawnProjectile(
                                friendly = false, x = eX[i], y = 0.75f, z = eZ[i],
                                vx = cos(a) * 9.5f, vy = 0.05f, vz = sin(a) * 9.5f,
                                dmg = 1f, pierce = 0, radius = 0.44f, life = 3.6f, cr = 2.1f, cg = 0.75f, cb = 0.22f
                            )
                        }
                        if (py < 0.7f && dist < 6.2f) hurtPlayer(eX[i], eZ[i], heavy = true)
                    }
                    EnemyKind.SERAPH -> {
                        eAttackTimer[i] = 2.4f + randFloat() * 0.8f
                        fireEnemyProjectile(eX[i], eY[i], eZ[i], 17.5f, -0.09f, 0.35f, 2.3f, 1.75f, 0.38f)
                        fireEnemyProjectile(eX[i], eY[i], eZ[i], 17.5f, 0.09f, 0.35f, 2.3f, 1.75f, 0.38f)
                    }
                    EnemyKind.SENTINEL -> {
                        eAttackTimer[i] = 2.1f + randFloat() * 0.6f
                        for (k in 0 until 4) {
                            val a = (k / 4f) * PI.toFloat() * 2f + ePulsePhase[i] * 0.35f
                            spawnProjectile(
                                friendly = false, x = eX[i], y = 1.45f, z = eZ[i],
                                vx = cos(a) * 11.5f, vy = -0.1f, vz = sin(a) * 11.5f,
                                dmg = 1f, pierce = 0, radius = 0.38f, life = 3.8f, cr = 2.1f, cg = 1.0f, cb = 0.24f
                            )
                        }
                    }
                    EnemyKind.HERALD -> {
                        eAttackTimer[i] = 2.6f
                        eVx[i] += dirX * 14f; eVz[i] += dirZ * 14f
                        triggerRipple(eX[i], eZ[i], 2.0f, 0.85f, 0.22f, 1.35f)
                        for (k in 0 until 8) {
                            val a = (k / 8f) * PI.toFloat() * 2f + ePulsePhase[i] * 0.5f
                            spawnProjectile(
                                friendly = false, x = eX[i], y = 1.8f, z = eZ[i],
                                vx = cos(a) * 11.2f, vy = -0.2f, vz = sin(a) * 11.2f,
                                dmg = 1f, pierce = 0, radius = 0.45f, life = 4.0f, cr = 2.4f, cg = 0.95f, cb = 0.20f
                            )
                        }
                        fireEnemyProjectile(eX[i], eY[i], eZ[i], 15.8f, 0f, 0.46f, 2.4f, 0.32f, 0.22f)
                    }
                    EnemyKind.MATRIARCH -> {
                        eAttackTimer[i] = 3.0f
                        for (s in -2..2) {
                            fireEnemyProjectile(eX[i], 1.15f, eZ[i], 13.8f, s * 0.16f, 0.40f, 2.1f, 0.24f, 0.72f)
                        }
                        if (activeEnemyCount < MAX_ENEMIES - 10) {
                            spawnRandomEnemy(forceElite = false, forcedKind = EnemyKind.LEECH)
                            spawnRandomEnemy(forceElite = false, forcedKind = EnemyKind.LEECH)
                        }
                    }
                    EnemyKind.INQUISITOR -> {
                        eAttackTimer[i] = 2.55f
                        val sideAngle = yaw + (if (randFloat() > 0.5f) 1.4f else -1.4f)
                        val bx = px - sin(sideAngle) * 10.5f
                        val bz = pz - cos(sideAngle) * 10.5f
                        val br = hypot(bx, bz)
                        val sc = if (br > ARENA_RADIUS - 2f) (ARENA_RADIUS - 2f) / br else 1f
                        val (safeBx, safeBz) = resolvePointOutOfCover(bx * sc, eY[i] - kind.radius * 0.5f, bz * sc, kind.radius * 0.9f)
                        eX[i] = safeBx; eZ[i] = safeBz
                        spawnBurst(eX[i], eY[i], eZ[i], 16, 1.5f, 0.45f, 2.2f, 7f)
                        for (k in 0 until 6) {
                            val a = (k / 6f) * PI.toFloat() * 2f + ePulsePhase[i]
                            spawnProjectile(
                                friendly = false, x = eX[i], y = 1.65f, z = eZ[i],
                                vx = cos(a) * 11.8f, vy = -0.15f, vz = sin(a) * 11.8f,
                                dmg = 1f, pierce = 0, radius = 0.44f, life = 4.2f, cr = 1.6f, cg = 0.45f, cb = 2.4f
                            )
                        }
                    }
                    EnemyKind.ARCHON -> {
                        val phase2 = eBossPhase[i] == 2
                        eAttackTimer[i] = if (phase2) 2.25f else 3.0f
                        val spiralCount = if (phase2) 12 else 8
                        for (k in 0 until spiralCount) {
                            val a = (k.toFloat() / spiralCount) * PI.toFloat() * 2f + ePulsePhase[i] * 0.7f
                            spawnProjectile(
                                friendly = false, x = eX[i], y = eY[i] - 1.2f, z = eZ[i],
                                vx = cos(a) * (if (phase2) 12.2f else 10.4f),
                                vy = -0.8f,
                                vz = sin(a) * (if (phase2) 12.2f else 10.4f),
                                dmg = 1f, pierce = 0, radius = 0.48f, life = 4.6f,
                                cr = if (phase2) 2.4f else 1.9f,
                                cg = if (phase2) 0.28f else 0.72f,
                                cb = if (phase2) 0.25f else 0.18f
                            )
                        }
                        fireEnemyProjectile(eX[i], eY[i] - 0.6f, eZ[i], 16.5f, 0f, 0.50f, 2.4f, 1.2f, 0.2f)
                        if (phase2 && activeEnemyCount < 16) {
                            spawnRandomEnemy(forceElite = false)
                        }
                    }
                    EnemyKind.SAPPER -> {
                        eAttackTimer[i] = 1.8f
                        if (dist < 3.8f) {
                            spawnBurst(eX[i], eY[i], eZ[i], 20, 2.2f, 0.45f, 0.2f, 8f)
                            hurtPlayer(eX[i], eZ[i], heavy = true)
                            eHp[i] = 0f
                            eDissolve[i] = 0.2f
                        }
                    }
                    EnemyKind.MORTAR -> {
                        eAttackTimer[i] = 3.5f + randFloat() * 0.6f
                        val flightT = 1.35f
                        val mx = (px - eX[i]) / flightT
                        val mz = (pz - eZ[i]) / flightT
                        val my = ((py + 0.4f - (eY[i] + 0.8f)) + 0.5f * 20f * flightT * flightT) / flightT
                        spawnProjectile(
                            friendly = false, x = eX[i], y = eY[i] + 0.8f, z = eZ[i],
                            vx = mx, vy = my, vz = mz,
                            dmg = 1f, pierce = 0, radius = 0.54f, life = 3.2f,
                            cr = 2.4f, cg = 0.72f, cb = 0.20f,
                            visualKind = 4, gravity = 20f, hazardType = 1
                        )
                    }
                    EnemyKind.RIFTWEAVER -> {
                        eAttackTimer[i] = 2.7f + randFloat() * 0.6f
                        fireEnemyProjectile(eX[i], eY[i], eZ[i], 14.5f, -0.14f, 0.36f, 1.3f, 0.35f, 2.5f, visualKind = 2)
                        fireEnemyProjectile(eX[i], eY[i], eZ[i], 14.5f, 0.14f, 0.36f, 1.3f, 0.35f, 2.5f, visualKind = 2)
                    }
                    EnemyKind.HARPOONER -> {
                        eAttackTimer[i] = 2.35f
                        fireEnemyProjectile(eX[i], eY[i], eZ[i], 19.2f, 0f, 0.36f, 0.72f, 1.85f, 2.25f, visualKind = 5)
                    }
                    EnemyKind.GATEKEEPER -> {
                        val phase2 = eBossPhase[i] == 2
                        eAttackTimer[i] = if (phase2) 2.4f else 3.2f
                        val count = if (phase2) 10 else 6
                        for (k in 0 until count) {
                            val a = (k.toFloat() / count) * PI.toFloat() * 2f + ePulsePhase[i]
                            spawnProjectile(
                                friendly = false, x = eX[i], y = eY[i] - 0.5f, z = eZ[i],
                                vx = cos(a) * 11f, vy = -0.4f, vz = sin(a) * 11f,
                                dmg = 1f, pierce = 0, radius = 0.45f, life = 4.2f,
                                cr = 0.4f, cg = 1.9f, cb = 2.5f, visualKind = 7
                            )
                        }
                    }
                    EnemyKind.CINDER_MITE -> {
                        eAttackTimer[i] = 1.35f
                        eVx[i] += dirX * 18.5f; eVz[i] += dirZ * 18.5f
                        if (dist < 2.2f) {
                            spawnHitEffects(eX[i], eY[i], eZ[i], hitStyle = 0, isCrit = false)
                            hurtPlayer(eX[i], eZ[i], heavy = false)
                            eHp[i] = 0f
                            eDissolve[i] = 0.25f
                        }
                    }
                    EnemyKind.ASH_MARKSMAN -> {
                        eAttackTimer[i] = 3.25f + randFloat() * 0.6f
                        fireEnemyProjectile(eX[i], eY[i] + 0.3f, eZ[i], 38f, 0f, 0.24f, 2.45f, 0.35f, 0.28f, visualKind = 2)
                    }
                    EnemyKind.IRON_PHALANX -> {
                        eAttackTimer[i] = 2.85f
                        eVx[i] += dirX * 17f; eVz[i] += dirZ * 17f
                        triggerRipple(eX[i], eZ[i], 1.75f, 0.85f, 0.45f, 1.1f)
                        for (s in -1..1) {
                            fireEnemyProjectile(eX[i], eY[i] + 0.2f, eZ[i], 13.5f, s * 0.24f, 0.40f, 2.1f, 0.95f, 0.35f, visualKind = 4)
                        }
                    }
                    EnemyKind.PLAGUE_CENSER -> {
                        eAttackTimer[i] = 3.3f + randFloat() * 0.6f
                        val flightT = 1.25f
                        val vxLob = (px - eX[i]) / flightT
                        val vzLob = (pz - eZ[i]) / flightT
                        val vyLob = ((py + 0.2f - eY[i]) + 0.5f * 18f * flightT * flightT) / flightT
                        spawnProjectile(
                            friendly = false, x = eX[i], y = eY[i], z = eZ[i],
                            vx = vxLob, vy = vyLob, vz = vzLob,
                            dmg = 1f, pierce = 0, radius = 0.42f, life = 3.0f,
                            cr = 1.65f, cg = 0.35f, cb = 2.25f,
                            visualKind = 4, gravity = 18f, hazardType = 2
                        )
                    }
                    EnemyKind.EXECUTIONER -> {
                        eAttackTimer[i] = 2.65f
                        eVx[i] += dirX * 15.5f; eVz[i] += dirZ * 15.5f
                        for (s in -1..1 step 2) {
                            val angle = atan2(px - eX[i], pz - eZ[i]) + s * 0.24f
                            spawnProjectile(
                                friendly = false, x = eX[i], y = eY[i] + 0.25f, z = eZ[i],
                                vx = sin(angle) * 19.5f, vy = 0f, vz = cos(angle) * 19.5f,
                                dmg = 1f, pierce = 0, radius = 0.54f, life = 2.8f,
                                cr = 2.35f, cg = 0.28f, cb = 1.25f,
                                visualKind = 1, boomerang = 1f
                            )
                        }
                    }
                }
            }

            val toEnemyYaw = atan2(-(eX[i] - px), -(eZ[i] - pz))
            val relAngle = wrapAngle(toEnemyYaw - yaw)
            if (abs(relAngle) > 1.05f && dist < 13.5f) {
                val strength = ((13.5f - dist) / 13.5f * (0.65f + eTelegraph[i] * 0.6f)).coerceIn(0f, 1f)
                if (strength > strongestThreat) {
                    strongestThreat = strength
                    strongestAngle = relAngle
                }
            }

            // Soft crowd push & light contact knockback so hero and monsters never clip into each other
            val playerColR = 0.68f
            val enemyColR = kind.radius * 0.88f
            val minBodyDist = playerColR + enemyColR
            val vertGap = abs((py + 1.0f) - eY[i])
            if (dist < minBodyDist && vertGap < (if (kind.isBoss) 4.2f else 2.1f)) {
                val sepNx: Float
                val sepNz: Float
                if (dist > 0.001f) {
                    sepNx = (px - eX[i]) / dist
                    sepNz = (pz - eZ[i]) / dist
                } else {
                    sepNx = cos(i * 1.17f)
                    sepNz = sin(i * 1.17f)
                }
                if (dashTimer <= 0f) {
                    val overlap = minBodyDist - dist
                    val playerPush = min(overlap * 0.65f, 0.38f)
                    px += sepNx * playerPush
                    pz += sepNz * playerPush
                    val enemyShare = if (kind.isBoss) 0.12f else if (kind.isMiniBoss) 0.25f else 0.42f
                    eX[i] -= sepNx * overlap * enemyShare
                    eZ[i] -= sepNz * overlap * enemyShare

                    // Light directional contact knockback impulse
                    val isHeavyBody = kind.isBoss || kind.isMiniBoss || kind == EnemyKind.JUGGERNAUT
                    val targetKb = if (isHeavyBody) 8.8f else 6.0f
                    val curOutVel = vx * sepNx + vz * sepNz
                    if (curOutVel < targetKb) {
                        val deltaKb = (targetKb - curOutVel) * 0.72f
                        vx += sepNx * deltaKb
                        vz += sepNz * deltaKb
                    }
                    if (!kind.isBoss) {
                        eVx[i] -= sepNx * 3.6f
                        eVz[i] -= sepNz * 3.6f
                    }
                }
                val isHeavyContact = kind.isBoss || kind.isMiniBoss || eElite[i] > 0 || kind == EnemyKind.JUGGERNAUT
                hurtPlayer(eX[i], eZ[i], heavy = isHeavyContact)
            }
        }
        // Keep hero cleanly outside cover and arena bounds after crowd push
        resolveCoverCollision(0.72f, py).let { (rx, rz) -> px = rx; pz = rz }
        val rAfterPush = hypot(px, pz)
        if (rAfterPush > ARENA_RADIUS - 0.85f) {
            val sc = (ARENA_RADIUS - 0.85f) / rAfterPush
            px *= sc; pz *= sc
        }
        activeEnemyCount = count
        activeBossSlot = bossFound
        activeMiniBossSlot = miniBossFound
        threatArcStrength += (strongestThreat - threatArcStrength) * min(1f, dt * 8f)
        threatArcAngle = strongestAngle
    }

    private fun fireEnemyProjectile(
        sx: Float, sy: Float, sz: Float, speed: Float,
        yawOffset: Float, radius: Float, cr: Float, cg: Float, cb: Float,
        visualKind: Int = 0
    ) {
        val dx = px - sx
        val dy = (py + 1.25f) - sy
        val dz = pz - sz
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
        val baseX = dx / len; val baseY = dy / len; val baseZ = dz / len
        val c = cos(yawOffset); val s = sin(yawOffset)
        spawnProjectile(
            friendly = false, x = sx, y = sy, z = sz,
            vx = (baseX * c - baseZ * s) * speed,
            vy = baseY * speed,
            vz = (baseX * s + baseZ * c) * speed,
            dmg = 1f, pierce = 0, radius = radius, life = 4.2f,
            cr = cr, cg = cg, cb = cb, visualKind = visualKind
        )
    }

    private fun updateProjectiles(dt: Float) {
        for (i in 0 until MAX_PROJ) {
            if (!pActive[i]) continue
            pLife[i] -= dt
            if (pLife[i] <= 0f) {
                pActive[i] = false
                continue
            }

            if (pGravity[i] > 0f) {
                pVy[i] -= pGravity[i] * dt
            }
            if (pBoomerang[i] != 0f) {
                // Reverse / curve horizontally back toward player after outward arc
                val toPx = px - pX[i]
                val toPz = pz - pZ[i]
                val toLen = hypot(toPx, toPz).coerceAtLeast(0.01f)
                val pull = 19.5f * pBoomerang[i]
                pVx[i] += (toPx / toLen) * pull * dt
                pVz[i] += (toPz / toLen) * pull * dt
            }

            // Homing steering for Starburst Alt-Fire
            if (pFriendly[i] && pHoming[i]) {
                var bestIdx = -1
                var bestD = 18f
                for (e in 0 until MAX_ENEMIES) {
                    if (!eActive[e] || eDissolve[e] > 0f || pLastHit[i] == e) continue
                    val d = hypot(eX[e] - pX[i], eZ[e] - pZ[i])
                    if (d < bestD) { bestD = d; bestIdx = e }
                }
                if (bestIdx != -1) {
                    val spd = sqrt(pVx[i] * pVx[i] + pVy[i] * pVy[i] + pVz[i] * pVz[i]).coerceAtLeast(1f)
                    val tx = eX[bestIdx] - pX[i]
                    val ty = eY[bestIdx] - pY[i]
                    val tz = eZ[bestIdx] - pZ[i]
                    val tl = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(0.01f)
                    val blend = min(1f, dt * 8.5f)
                    val nvx = pVx[i] + ((tx / tl) * spd - pVx[i]) * blend
                    val nvy = pVy[i] + ((ty / tl) * spd - pVy[i]) * blend
                    val nvz = pVz[i] + ((tz / tl) * spd - pVz[i]) * blend
                    val nl = sqrt(nvx * nvx + nvy * nvy + nvz * nvz).coerceAtLeast(0.01f)
                    pVx[i] = (nvx / nl) * spd
                    pVy[i] = (nvy / nl) * spd
                    pVz[i] = (nvz / nl) * spd
                }
            }

            val ox = pX[i]
            val oy = pY[i]
            val oz = pZ[i]
            val nx = ox + pVx[i] * dt
            val ny = oy + pVy[i] * dt
            val nz = oz + pVz[i] * dt

            // Swept continuous segment collision against ground, solid cover & arena rim
            val segDx = nx - ox
            val segDy = ny - oy
            val segDz = nz - oz
            val segLen = sqrt(segDx * segDx + segDy * segDy + segDz * segDz)
            val coverSteps = max(1, (segLen / 0.36f).toInt() + 1).coerceAtMost(12)
            var hitStatic = false
            var hitFloor = false
            var hitX = nx
            var hitY = ny
            var hitZ = nz
            var hitGround = ny
            for (s in 1..coverSteps) {
                val t = s.toFloat() / coverSteps.toFloat()
                val sx = ox + segDx * t
                val sy = oy + segDy * t
                val sz = oz + segDz * t
                val sg = ArenaLayout.groundHeightAt(sx, sz)
                val cover = ArenaLayout.hitsSolidCover(sx, sy, sz, pRadius[i] * 0.72f)
                if (sy <= sg + 0.08f || cover || hypot(sx, sz) > ARENA_RADIUS + 4f) {
                    hitStatic = true
                    hitFloor = sy <= sg + 0.08f
                    hitX = sx; hitY = sy; hitZ = sz; hitGround = sg
                    break
                }
            }
            pX[i] = hitX
            pY[i] = hitY
            pZ[i] = hitZ

            if (hitStatic) {
                if (pBounce[i] > 0 && hypot(hitX, hitZ) < ARENA_RADIUS + 3f) {
                    pBounce[i]--
                    if (hitFloor && pVy[i] < 0f) {
                        pVy[i] = abs(pVy[i]) * 0.85f + 1.2f
                        pY[i] = hitGround + 0.16f
                    } else {
                        // Reflect horizontally off cover/wall
                        pVx[i] = -pVx[i] * 0.92f
                        pVz[i] = -pVz[i] * 0.92f
                        pX[i] = ox
                        pZ[i] = oz
                    }
                    pLastHit[i] = -1
                    spawnHitEffects(hitX, max(hitGround + 0.2f, hitY), hitZ, pHitStyle[i], isCrit = false)
                    continue
                }
                if (pFriendly[i] && pExplosive[i] > 0f) {
                    detonateProjectile(hitX, max(hitGround + 0.3f, hitY), hitZ, pExplosive[i], pDmg[i])
                } else if (!pFriendly[i] && pHazardType[i] == 1) {
                    // Mortar AoE blast on impact
                    triggerRipple(hitX, hitZ, 2.2f, 0.55f, 0.20f, 1.2f)
                    spawnHitEffects(hitX, max(hitGround + 0.2f, hitY), hitZ, hitStyle = 0, isCrit = false)
                    if (hypot(px - hitX, pz - hitZ) < 3.0f && py < hitGround + 2.0f) {
                        hurtPlayer(hitX, hitZ, heavy = true)
                    }
                } else if (!pFriendly[i] && pHazardType[i] == 2) {
                    // Plague Censer spawns a caustic toxic crimson-violet floor hazard
                    spawnHazard(hitX, hitZ, radius = 3.6f, duration = 5.4f, type = 2)
                    triggerRipple(hitX, hitZ, 1.65f, 0.28f, 2.15f, 1.15f)
                    spawnHitEffects(hitX, max(hitGround + 0.2f, hitY), hitZ, hitStyle = 4, isCrit = false)
                }
                if (hitY <= hitGround + 0.12f) spawnDecal(hitX, hitZ, 0.9f, 0f)
                spawnBurst(hitX, max(hitGround + 0.2f, hitY), hitZ, 4, pColorR[i], pColorG[i], pColorB[i], 4f)
                pActive[i] = false
                continue
            }

            if (pFriendly[i]) {
                // Destructible heavy enemy orbs along swept segment
                var hitOrb = false
                for (o in 0 until MAX_PROJ) {
                    if (!pActive[o] || pFriendly[o] || pRadius[o] < 0.40f) continue
                    val hitOrbR = pRadius[i] + pRadius[o] + 0.18f
                    val dSq = distSqPointToSegment(pX[o], pY[o], pZ[o], ox, oy, oz, pX[i], pY[i], pZ[i])
                    if (dSq <= hitOrbR * hitOrbR) {
                        pActive[o] = false
                        spawnBurst(pX[o], pY[o], pZ[o], 9, 2.2f, 1.0f, 0.3f, 6.5f)
                        triggerWeaponImpact(pX[o], pY[o], pZ[o], 0.62f, 2.2f, 0.95f, 0.35f)
                        ultCharge = min(1f, ultCharge + 0.02f)
                        hitMarker = max(hitMarker, 0.65f)
                        if (pPierce[i] > 0) pPierce[i]-- else pActive[i] = false
                        hitOrb = true
                        break
                    }
                }
                if (hitOrb && !pActive[i]) continue

                // Destructible Volatile Blood Urns along swept segment
                var hitUrn = false
                for (u in 0 until MAX_URNS) {
                    if (!urnActive[u]) continue
                    val uHitR = 0.95f + pRadius[i]
                    val dSq = distSqPointToSegment(urnX[u], urnY[u] + 0.9f, urnZ[u], ox, oy, oz, pX[i], pY[i], pZ[i])
                    if (dSq <= uHitR * uHitR) {
                        damageUrn(u, pDmg[i])
                        if (pPierce[i] > 0) pPierce[i]-- else pActive[i] = false
                        hitUrn = true
                        break
                    }
                }
                if (hitUrn && !pActive[i]) continue

                // Destructible Ossuary Totems along swept segment (test closest point on vertical capsule core)
                var hitTotem = false
                for (t in 0 until MAX_TOTEMS) {
                    if (!totemActive[t]) continue
                    val midY = (totemY[t] + 2.2f).coerceIn(totemY[t] - 0.3f, totemY[t] + 4.4f)
                    val tHit = closestTAlongSegment(totemX[t], midY, totemZ[t], ox, oy, oz, pX[i], pY[i], pZ[i])
                    val cx = ox + (pX[i] - ox) * tHit
                    val cy = oy + (pY[i] - oy) * tHit
                    val cz = oz + (pZ[i] - oz) * tHit
                    val tdx = cx - totemX[t]
                    val tdz = cz - totemZ[t]
                    val tHitR = 1.38f + pRadius[i]
                    if (tdx * tdx + tdz * tdz < tHitR * tHitR && cy in (totemY[t] - 0.5f)..(totemY[t] + 4.8f)) {
                        damageTotem(t, pDmg[i])
                        if (pPierce[i] > 0) pPierce[i]-- else pActive[i] = false
                        hitTotem = true
                        break
                    }
                }
                if (hitTotem && !pActive[i]) continue

                // Shooting a hallucination dispels the apparition immediately with smoke and sanity relief
                var hitPhantom = false
                for (p in 0 until MAX_PHANTOMS) {
                    if (!phActive[p] || phDissolving[p]) continue
                    val pHitR = 0.95f + pRadius[i]
                    val dSq = distSqPointToSegment(phX[p], phY[p], phZ[p], ox, oy, oz, pX[i], pY[i], pZ[i])
                    if (dSq <= pHitR * pHitR) {
                        phDissolving[p] = true
                        phDissolveProg[p] = 0.25f
                        spawnShadowSmokeBurst(phX[p], phY[p], phZ[p], 16)
                        adjustSanity(2.2f)
                        hitMarker = max(hitMarker, 0.48f)
                        val pan = stereoPan(phX[p], phZ[p])
                        audio.playSanityWhisper(pan, 0.45f)
                        if (pPierce[i] > 0) pPierce[i]-- else pActive[i] = false
                        hitPhantom = true
                        break
                    }
                }
                if (hitPhantom && !pActive[i]) continue

                // Swept segment vs enemies: order-accurate closest hit along segment so fast shots never tunnel
                var bestEnemy = -1
                var bestT = 2f
                for (e in 0 until MAX_ENEMIES) {
                    if (!eActive[e] || eDissolve[e] > 0f || pLastHit[i] == e) continue
                    val kind = EnemyKind.entries.getOrElse(eKind[e]) { EnemyKind.SQUID }
                    val hitR = kind.radius + pRadius[i]
                    val segT = closestTAlongSegment(eX[e], eY[e], eZ[e], ox, oy, oz, pX[i], pY[i], pZ[i])
                    val cx = ox + (pX[i] - ox) * segT
                    val cy = oy + (pY[i] - oy) * segT
                    val cz = oz + (pZ[i] - oz) * segT
                    val dx = cx - eX[e]
                    val dy = cy - eY[e]
                    val dz = cz - eZ[e]
                    if (dx * dx + dy * dy + dz * dz <= hitR * hitR && segT < bestT) {
                        bestT = segT
                        bestEnemy = e
                    }
                }
                if (bestEnemy != -1) {
                    val e = bestEnemy
                    val kind = EnemyKind.entries.getOrElse(eKind[e]) { EnemyKind.SQUID }
                    val ix = ox + (pX[i] - ox) * bestT
                    val iy = oy + (pY[i] - oy) * bestT
                    val iz = oz + (pZ[i] - oz) * bestT
                    if (pExplosive[i] > 0f) {
                        detonateProjectile(ix, iy, iz, pExplosive[i], pDmg[i])
                        pActive[i] = false
                        continue
                    }
                    val isWeakspot = iy - eY[e] > kind.radius * 0.28f
                    val effCritChance = critChance +
                        (if (counterWindowTimer > 0f) 0.35f else 0f) +
                        (if (currentMutator == ArenaMutator.IRON_AEGIS) 0.15f else 0f) +
                        (if (hasForgedRune(ForgedRune.PRISM_REFLECTION) && pHitStyle[i] == 6) 0.10f else 0f)
                    val isCrit = eMarkTimer[e] > 0f || isWeakspot || (effCritChance > 0f && randFloat() < effCritChance)
                    var dealtDmg = pDmg[i]

                    // IRON_PHALANX frontal tower-shield deflection & Guard-Break mechanic
                    val isShieldedPhalanx = kind == EnemyKind.IRON_PHALANX && eStunTimer[e] <= 0f
                    if (isShieldedPhalanx) {
                        val toAtkX = ox - eX[e]
                        val toAtkZ = oz - eZ[e]
                        val toLen = hypot(toAtkX, toAtkZ).coerceAtLeast(0.01f)
                        val frontDot = sin(eYaw[e]) * (toAtkX / toLen) + cos(eYaw[e]) * (toAtkZ / toLen)
                        if (frontDot > 0.25f) {
                            val canBreak = pHitStyle[i] == 5 || pPierce[i] >= 3 ||
                                (hasForgedRune(ForgedRune.IMPALE_ANCHOR) && shotCounter % 3 == 0)
                            if (canBreak) {
                                triggerGuardBreak(e, dealtDmg * 0.45f)
                            } else {
                                dealtDmg *= 0.45f
                                spawnDebrisBurst(ix, iy, iz, 7, kind = 3, speed = 7.4f)
                            }
                        }
                    } else if (eTelegraph[e] > 0.45f && (pHitStyle[i] == 5 || isCrit)) {
                        triggerGuardBreak(e, dealtDmg * 0.32f)
                    }

                    damageEnemy(e, dealtDmg, isCrit = isCrit)
                    spawnHitEffects(ix, iy, iz, pHitStyle[i], isCrit = isCrit)

                    if ((chainSpark || thunderSpearPerk || hasArtifact(Artifact.STORM_EYE) || currentMutator == ArenaMutator.STORM_SURGE) && isCrit) {
                        spawnChainSpark(e, dealtDmg * (if (thunderSpearPerk) 0.62f else 0.45f))
                    }
                    if (slowOnHit || pHitStyle[i] == 2 || pSlowSeconds[i] > 0f) {
                        val slowMult = if (hasArtifact(Artifact.CRYO_RELIQUARY)) 1.30f else 1f
                        val slowDur = max(pSlowSeconds[i], 2.4f + bestiaryTier(EnemyKind.PLAGUE_CENSER) * 0.22f) * slowMult
                        eSlowTimer[e] = max(eSlowTimer[e], slowDur)
                        eStatus[e] = eStatus[e] or StatusFlags.SLOWED.bit
                    }
                    if ((frostBreathPerk || synRimeShatter) && isCrit) {
                        for (j in 0 until MAX_ENEMIES) {
                            if (!eActive[j] || eDissolve[j] > 0f) continue
                            if (hypot(eX[j] - ix, eZ[j] - iz) < 5.5f) {
                                eSlowTimer[j] = max(eSlowTimer[j], 2.5f)
                                eStatus[j] = eStatus[j] or StatusFlags.SLOWED.bit
                            }
                        }
                    }
                    if (markOnHit || pHoming[i] || pHitStyle[i] == 6) {
                        eMarkTimer[e] = max(eMarkTimer[e], 3.8f)
                        eStatus[e] = eStatus[e] or StatusFlags.MARKED.bit
                    }
                    if ((ricochetPerk || synPrismRicochet) && !pHoming[i] && pLife[i] > 0.75f && (pPierce[i] > 0 || (synPrismRicochet && isCrit))) {
                        spawnRicochetBolt(e, ix, iy, iz, dealtDmg * 0.55f, pColorR[i], pColorG[i], pColorB[i])
                    }
                    if (pPierce[i] > 0) {
                        pPierce[i]--
                        pLastHit[i] = e
                        eStatus[e] = eStatus[e] or StatusFlags.PIERCED.bit
                    } else {
                        pActive[i] = false
                    }
                }
            } else {
                val hitR = 0.72f + pRadius[i]
                val dSq = distSqPointToSegment(px, py + 1.25f, pz, ox, oy, oz, pX[i], pY[i], pZ[i])
                if (dSq <= hitR * hitR) {
                    pActive[i] = false
                    if (pHazardType[i] == 2) {
                        spawnHazard(pX[i], pZ[i], radius = 3.2f, duration = 4.6f, type = 2)
                    }
                    hurtPlayer(pX[i], pZ[i], heavy = pRadius[i] >= 0.42f)
                }
            }
        }
    }

    private fun closestTAlongSegment(
        px: Float, py: Float, pz: Float,
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float
    ): Float {
        val abx = bx - ax
        val aby = by - ay
        val abz = bz - az
        val lenSq = abx * abx + aby * aby + abz * abz
        if (lenSq <= 0.000001f) return 0f
        val apx = px - ax
        val apy = py - ay
        val apz = pz - az
        return ((apx * abx + apy * aby + apz * abz) / lenSq).coerceIn(0f, 1f)
    }

    private fun distSqPointToSegment(
        px: Float, py: Float, pz: Float,
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float
    ): Float {
        val t = closestTAlongSegment(px, py, pz, ax, ay, az, bx, by, bz)
        val cx = ax + (bx - ax) * t
        val cy = ay + (by - ay) * t
        val cz = az + (bz - az) * t
        val dx = px - cx
        val dy = py - cy
        val dz = pz - cz
        return dx * dx + dy * dy + dz * dz
    }

    private fun triggerWeaponFire(intensity: Float, r: Float, g: Float, b: Float) {
        val clamped = intensity.coerceIn(0f, 1.5f)
        if (clamped >= weaponFirePulse * 0.72f) {
            weaponFireColorR = r.coerceIn(0.15f, 2.6f)
            weaponFireColorG = g.coerceIn(0.12f, 2.6f)
            weaponFireColorB = b.coerceIn(0.12f, 2.6f)
        }
        weaponFirePulse = max(weaponFirePulse, clamped)
        weaponFireAberration = max(weaponFireAberration, (clamped * 0.68f).coerceAtMost(1.25f))
    }

    private fun triggerWeaponImpact(x: Float, y: Float, z: Float, strength: Float, r: Float, g: Float, b: Float) {
        val clamped = strength.coerceIn(0f, 1.4f)
        if (clamped >= weaponImpactIntensity * 0.78f) {
            weaponImpactX = x
            weaponImpactY = y
            weaponImpactZ = z
            weaponImpactColorR = r.coerceIn(0.15f, 2.6f)
            weaponImpactColorG = g.coerceIn(0.12f, 2.6f)
            weaponImpactColorB = b.coerceIn(0.12f, 2.6f)
            weaponImpactAge = 0f
        }
        weaponImpactIntensity = max(weaponImpactIntensity, clamped)
        chromaticAberration = max(chromaticAberration, clamped * 0.66f)
    }

    private fun detonateProjectile(cx: Float, cy: Float, cz: Float, radius: Float, dmg: Float) {
        triggerRipple(cx, cz, 2.1f, 0.32f, 0.28f, 1.35f)
        spawnDecal(cx, cz, radius * 0.65f, 0f)
        spawnBurst(cx, cy, cz, 24, 2.4f, 0.48f, 0.25f, 9.5f)
        triggerWeaponImpact(cx, cy, cz, 1.05f, 2.3f, 0.36f, 0.42f)
        shockwaveDistort = max(shockwaveDistort, 0.72f)
        audio.playEnemyDeath(stereoPan(cx, cz), true)
        for (j in 0 until MAX_ENEMIES) {
            if (!eActive[j] || eDissolve[j] > 0f) continue
            if (hypot(eX[j] - cx, eZ[j] - cz) <= radius) {
                damageEnemy(j, dmg, isCrit = true)
            }
        }
    }

    private fun spawnRicochetBolt(originIdx: Int, x: Float, y: Float, z: Float, dmg: Float, cr: Float, cg: Float, cb: Float) {
        var targetIdx = -1
        var bestD = 12f
        for (j in 0 until MAX_ENEMIES) {
            if (j == originIdx || !eActive[j] || eDissolve[j] > 0f) continue
            val d = hypot(eX[j] - x, eZ[j] - z)
            if (d < bestD) { bestD = d; targetIdx = j }
        }
        if (targetIdx == -1) return
        val dx = eX[targetIdx] - x
        val dy = (eY[targetIdx] + 0.4f) - y
        val dz = eZ[targetIdx] - z
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
        spawnProjectile(
            friendly = true,
            x = x, y = y, z = z,
            vx = (dx / len) * 52f, vy = (dy / len) * 52f, vz = (dz / len) * 52f,
            dmg = dmg, pierce = 0, radius = 0.24f, life = 0.65f,
            cr = cr * 1.15f, cg = cg * 1.15f, cb = cb * 1.15f
        )
    }

    private fun spawnChainSpark(originIdx: Int, dmg: Float) {
        val ox = eX[originIdx]; val oz = eZ[originIdx]
        var hits = 0
        val maxHops = if (synEmberStorm) 4 else 2
        for (j in 0 until MAX_ENEMIES) {
            if (j == originIdx || !eActive[j] || eDissolve[j] > 0f) continue
            if (hypot(eX[j] - ox, eZ[j] - oz) < 7.5f) {
                damageEnemy(j, dmg, isCrit = false)
                hits++
                if (hits >= maxHops) break
            }
        }
    }

    internal fun damageEnemy(idx: Int, baseAmount: Float, isCrit: Boolean) {
        val kindId = eKind[idx]
        val kindObj = EnemyKind.entries.getOrElse(kindId) { EnemyKind.SQUID }
        val isBossTarget = kindObj.isBoss
        val isMiniBossTarget = kindObj.isMiniBoss
        val isEliteTarget = eElite[idx] != 0 || isMiniBossTarget || isBossTarget
        val isFlyer = kindObj == EnemyKind.SQUID || kindObj == EnemyKind.ORACLE || kindObj == EnemyKind.SERAPH || kindObj == EnemyKind.PLAGUE_CENSER || isBossTarget

        val squidBonus = if (isFlyer) 1f + bestiaryTier(EnemyKind.SQUID) * 0.05f else 1f
        val juggBonus = if (isEliteTarget || kindObj == EnemyKind.IRON_PHALANX) 1f + bestiaryTier(EnemyKind.JUGGERNAUT) * 0.06f else 1f
        val heraldBonus = if (isMiniBossTarget) 1f + bestiaryTier(EnemyKind.HERALD) * 0.08f + bestiaryTier(EnemyKind.EXECUTIONER) * 0.07f else 1f
        val archonBonus = if (isBossTarget) 1f + bestiaryTier(EnemyKind.ARCHON) * 0.07f + bestiaryTier(EnemyKind.GATEKEEPER) * 0.08f else 1f
        val titanBonus = if ((isEliteTarget || kindObj == EnemyKind.IRON_PHALANX) &&
            (titanSlayer || shieldBreakerPerk || hasTalent(ClassTalent.REAPER_GORE_HARVEST) || hasTalent(ClassTalent.CANTOR_RESONANT_HYMN))
        ) 1.28f else 1f
        val execMarkBonus = if (isEliteTarget && hasArtifact(Artifact.EXECUTIONER_MARK)) 1.25f else 1f
        val frostBonus = if (synFrostCataclysm && eSlowTimer[idx] > 0f) 1.28f else 1f
        val oracleCritBonus = bestiaryTier(EnemyKind.ORACLE) * 0.05f + bestiaryTier(EnemyKind.EXECUTIONER) * 0.04f + critBonusMult

        val riposteCritMult = if (isCrit && counterWindowTimer > 0f && synSolarRiposte) 1.25f else 1f
        val critMult = if (isCrit) {
            ((if (settings.selectedClass == PlayerClass.LANCER) 2.0f else 1.38f) + oracleCritBonus) * riposteCritMult
        } else 1f
        if (isCrit && synOracleHeart) {
            altFireCharge = min(1f, altFireCharge + 0.05f)
        }
        val execMult = if (executeLowHp && eHp[idx] < eMaxHp[idx] * 0.22f) 1.55f else 1f
        val isJudgment = isCrit && eStunTimer[idx] > 0f
        val shatterComboMult = (1f + (if (hasArtifact(Artifact.SHATTER_PRISM)) 0.55f else 0f) +
            (if (currentMutator == ArenaMutator.SHATTER_RIFT) 0.60f else 0f) +
            (if (shatterCorePerk) 0.35f else 0f))
        val judgmentMult = if (isJudgment) {
            (if (executionJudgmentPerk) 1.65f else 1.45f) * shatterComboMult
        } else 1f
        val winterBonus = if (synWinterJudgment && eSlowTimer[idx] > 0f) 1.12f else 1f
        val comboMult = registerComboHit(eX[idx], eY[idx] + 0.9f, eZ[idx], isCrit)
        val finalDmg = baseAmount * critMult * execMult * judgmentMult * comboMult * squidBonus * juggBonus * heraldBonus * archonBonus * titanBonus * execMarkBonus * frostBonus * winterBonus
        eHp[idx] -= finalDmg
        eHitFlash[idx] = 1f
        hitMarker = 1f
        // Physical hit knockback impulse for tactile combat weight
        if (!isBossTarget) {
            val kdx = eX[idx] - px
            val kdz = eZ[idx] - pz
            val kd = hypot(kdx, kdz).coerceAtLeast(0.05f)
            val kb = when {
                isMiniBossTarget -> 1.15f
                isCrit || isJudgment -> 4.6f
                else -> 2.4f
            } * (if (hasTalent(ClassTalent.WARDEN_BASTION_CALIBRE)) 1.22f else 1f)
            eVx[idx] += (kdx / kd) * kb
            eVz[idx] += (kdz / kd) * kb
        }
        spawnDamageNumber(
            x = eX[idx] + (randFloat() - 0.5f) * 0.65f,
            y = eY[idx] + (if (isBossTarget) 2.4f else 1.35f) + (randFloat() - 0.5f) * 0.35f,
            z = eZ[idx] + (randFloat() - 0.5f) * 0.65f,
            amount = max(1, finalDmg.toInt()),
            isCrit = isCrit || execMult > 1.1f || isJudgment || comboHits >= 10
        )
        if (isJudgment) {
            hitstopTimer = max(hitstopTimer, 0.040f)
            triggerRipple(eX[idx], eZ[idx], 2.2f, 1.85f, 0.55f, 0.95f)
            showSubtitle("WYROK!", 0.85f)
            if (synThunderSentence) {
                spawnChainSpark(idx, 36f * dmgMult)
            }
        }
        if (isCrit || execMult > 1.1f || isJudgment) {
            advanceContract(kind = 1, amount = 1)
            hitstopTimer = max(hitstopTimer, 0.018f)
            shakeMag = max(shakeMag, 0.22f)
            triggerWeaponImpact(
                eX[idx], eY[idx], eZ[idx],
                strength = if (isBossTarget || isMiniBossTarget || isJudgment) 0.94f else 0.68f,
                r = lastFlashR * 1.65f, g = lastFlashG * 1.65f, b = lastFlashB * 1.65f
            )
            // Restrained core impact spark + dark blood & bone splinters
            spawnBurst(eX[idx], eY[idx], eZ[idx], 4, 2.2f, 1.85f, 1.15f, 7.6f)
            spawnDebrisBurst(eX[idx], eY[idx], eZ[idx], 5, kind = 1, speed = 6.2f)
            spawnDebrisBurst(eX[idx], eY[idx], eZ[idx], 3, kind = 2, speed = 5.4f)
        } else {
            triggerWeaponImpact(
                eX[idx], eY[idx], eZ[idx],
                strength = if (isBossTarget || isMiniBossTarget) 0.34f else 0.24f,
                r = lastFlashR * 1.3f, g = lastFlashG * 1.3f, b = lastFlashB * 1.3f
            )
            spawnBurst(eX[idx], eY[idx], eZ[idx], 2, 1.85f, 1.45f, 0.95f, 5.8f)
            spawnDebrisBurst(eX[idx], eY[idx], eZ[idx], 3, kind = 1, speed = 4.6f)
        }
        audio.playHit(stereoPan(eX[idx], eZ[idx]))

        // ROZŁAM (Shatter Combo): SLOWED + MARKED explodes into cyan-gold AoE shards
        if (!inShatterBurst && eSlowTimer[idx] > 0f && eMarkTimer[idx] > 0f && eShatterCd[idx] <= 0f) {
            inShatterBurst = true
            eShatterCd[idx] = 1.6f
            val shatterRadius = if (synShatterStorm) 9.0f else 5.5f
            val shatterDmg = 42f * dmgMult * shatterComboMult
            triggerRipple(eX[idx], eZ[idx], 0.55f, 2.15f, 2.35f, 1.45f)
            spawnBurst(eX[idx], eY[idx], eZ[idx], 16, 0.55f, 2.25f, 2.55f, 10.5f)
            spawnBurst(eX[idx], eY[idx], eZ[idx], 8, 2.5f, 1.95f, 0.55f, 9.2f)
            showSubtitle("ROZŁAM!", 0.95f)
            for (j in 0 until MAX_ENEMIES) {
                if (j == idx || !eActive[j] || eDissolve[j] > 0f) continue
                if (hypot(eX[j] - eX[idx], eZ[j] - eZ[idx]) <= shatterRadius) {
                    if (synShatterStorm || frostSealPerk) {
                        eSlowTimer[j] = max(eSlowTimer[j], 2.4f)
                        eStatus[j] = eStatus[j] or StatusFlags.SLOWED.bit
                    }
                    damageEnemy(j, shatterDmg, isCrit = false)
                }
            }
            inShatterBurst = false
        }

        if (eHp[idx] <= 0f && eDissolve[idx] == 0f) {
            eDissolve[idx] = 0.01f
            eDeathTiltDir[idx] = if (randFloat() >= 0.5f) 1f else -1f
            val isBoss = isBossTarget
            val isMiniBoss = isMiniBossTarget
            val isElite = eElite[idx] != 0 && !isBoss && !isMiniBoss
            val wasMarked = eMarkTimer[idx] > 0f
            val wasPierced = (eStatus[idx] and StatusFlags.PIERCED.bit) != 0
            val closeRange = hypot(eX[idx] - px, eZ[idx] - pz) < 7.5f
            kills++
            if (hasTalent(ClassTalent.REAPER_SCYTHE_GALE)) {
                dashCooldown = max(0f, dashCooldown - 0.35f)
            }
            advanceContract(kind = 0, amount = 1)
            vitalityDropCounter++
            val vitReq = if (settings.difficulty == com.example.ember.model.DifficultyTier.ABYSSAL) 22 else 15
            if (vitalityDropCounter >= vitReq) {
                vitalityDropCounter = 0
                spawnGem(eX[idx], max(0.7f, eY[idx]), eZ[idx], 99)
            }
            if (kindId in runKillsByKind.indices) {
                runKillsByKind[kindId]++
            }

            if (settings.selectedClass == PlayerClass.REAPER && closeRange) {
                closeKillsCounter++
                if (closeKillsCounter >= 12) {
                    closeKillsCounter = 0
                    shield = min(maxShield, shield + 1f)
                    showSubtitle("ŻNIWO BLISKOŚCI: +1 TARCZA", 1.5f)
                }
            }

            if (vitalLeechPerk || synGoldenVampire || hasArtifact(Artifact.VAMPIRE_FANG)) {
                leechKillsCounter++
                val req = when {
                    synGoldenVampire -> 12
                    hasArtifact(Artifact.VAMPIRE_FANG) -> 15
                    else -> 18
                }
                if (leechKillsCounter >= req) {
                    leechKillsCounter = 0
                    shield = min(maxShield, shield + 1f)
                    showSubtitle("KRWIOPIJCA: +1 TARCZA", 1.4f)
                }
            }

            if (settings.selectedClass == PlayerClass.ORACLE_HUNTER && wasMarked) {
                spawnChainSpark(idx, 24f * dmgMult)
            }
            if (synNightEclipse && wasMarked) {
                ultCharge = min(1f, ultCharge + 0.025f)
            }
            if (synEternalLoop && (isElite || isMiniBoss || isBoss) && ultActiveTimer > 0f) {
                ultActiveTimer += 1.2f
            }
            val triggerBloodNova = (synBloodLance && wasPierced) ||
                (bloodNovaPerk && (isCrit || closeRange)) ||
                (synBloodEcho && wasMarked)
            if (triggerBloodNova && !inNovaBurst) {
                inNovaBurst = true
                triggerRipple(eX[idx], eZ[idx], 1.85f, 0.25f, 0.28f, 0.9f)
                spawnBurst(eX[idx], eY[idx], eZ[idx], 14, 2.2f, 0.28f, 0.32f, 7.5f)
                for (j in 0 until MAX_ENEMIES) {
                    if (j == idx || !eActive[j] || eDissolve[j] > 0f) continue
                    if (hypot(eX[j] - eX[idx], eZ[j] - eZ[idx]) < 5.2f) {
                        damageEnemy(j, 24f * dmgMult, isCrit = false)
                    }
                }
                inNovaBurst = false
            }

            if (isBoss) {
                bossesKilled++
                hitstopTimer = 0.11f
                slowMoTimer = 0.36f
                shakeMag = 1.35f
                weaponRecoil = 1.0f
                fovDeg = min(98f, fovDeg + 4.5f)
                shockwaveDistort = 1.0f
                triggerWeaponImpact(eX[idx], eY[idx], eZ[idx], 1.35f, 2.1f, 0.55f, 0.24f)
                maxShield += 1f
                shield = maxShield
                triggerRipple(eX[idx], eZ[idx], 1.4f, 0.35f, 0.22f, 1.8f)
                spawnDecal(eX[idx], eZ[idx], 6.8f, 2f)
                spawnBurst(eX[idx], eY[idx], eZ[idx], 22, 1.75f, 0.65f, 0.22f, 11.5f)
                spawnDebrisBurst(eX[idx], eY[idx], eZ[idx], 24, kind = 2, speed = 10.5f)
                spawnDebrisBurst(eX[idx], eY[idx], eZ[idx], 20, kind = 3, speed = 9.5f)
                spawnDebrisBurst(eX[idx], eY[idx], eZ[idx], 28, kind = 1, speed = 9.0f)
                spawnDebrisBurst(eX[idx], eY[idx], eZ[idx], 14, kind = 4, speed = 4.2f)
                showSubtitle("${kindObj.title.uppercase()} POKONANY! +1 MAKS. TARCZA", 2.8f)
                narrate("${kindObj.title} upadł. Wybierz zaginiony artefakt Otchłani.", urgent = true)
                audio.playBossDeath()
                for (g in 0 until 7) {
                    spawnGem(
                        eX[idx] + (randFloat() - 0.5f) * 3.2f,
                        max(1.0f, eY[idx] * 0.5f),
                        eZ[idx] + (randFloat() - 0.5f) * 3.2f,
                        if (g == 0) 99 else 3
                    )
                }
                presentArtifactChoices()
            } else if (isMiniBoss) {
                elitesKilled++
                hitstopTimer = 0.075f
                slowMoTimer = 0.24f
                shakeMag = 1.05f
                weaponRecoil = 1.0f
                shockwaveDistort = 0.72f
                triggerWeaponImpact(eX[idx], eY[idx], eZ[idx], 1.08f, 1.9f, 0.40f, 0.26f)
                triggerRipple(eX[idx], eZ[idx], 1.6f, 0.45f, 0.20f, 1.5f)
                spawnDecal(eX[idx], eZ[idx], 4.8f, 1f)
                spawnBurst(eX[idx], eY[idx], eZ[idx], 12, 1.65f, 0.52f, 0.18f, 9.2f)
                spawnDebrisBurst(eX[idx], eY[idx], eZ[idx], 16, kind = 2, speed = 8.8f)
                spawnDebrisBurst(eX[idx], eY[idx], eZ[idx], 12, kind = 3, speed = 7.6f)
                spawnDebrisBurst(eX[idx], eY[idx], eZ[idx], 18, kind = 1, speed = 7.2f)
                spawnDebrisBurst(eX[idx], eY[idx], eZ[idx], 8, kind = 4, speed = 3.4f)
                showSubtitle("${kindObj.title.uppercase()} POKONANY! ARTEFAKT", 2.4f)
                narrate("${kindObj.title} został obalony. Weź swój łup.", urgent = false)
                audio.playEnemyDeath(stereoPan(eX[idx], eZ[idx]), true)
                spawnGem(eX[idx], max(0.8f, eY[idx]), eZ[idx], 99)
                for (g in 0 until 4) {
                    spawnGem(
                        eX[idx] + (randFloat() - 0.5f) * 1.6f,
                        max(0.7f, eY[idx]),
                        eZ[idx] + (randFloat() - 0.5f) * 1.6f,
                        2
                    )
                }
                presentArtifactChoices()
            } else if (isElite) {
                elitesKilled++
                hitstopTimer = max(hitstopTimer, 0.052f)
                shakeMag = max(shakeMag, 0.78f)
                weaponRecoil = max(weaponRecoil, 1.0f)
                fovDeg = min(96f, fovDeg + 3.0f)
                triggerWeaponImpact(eX[idx], eY[idx], eZ[idx], 0.82f, 1.75f, 0.36f, 0.22f)
                spawnDecal(eX[idx], eZ[idx], 3.4f, 1f)
                spawnBurst(eX[idx], eY[idx], eZ[idx], 8, 1.55f, 0.42f, 0.16f, 7.6f)
                spawnDebrisBurst(eX[idx], eY[idx], eZ[idx], 11, kind = 2, speed = 7.6f)
                spawnDebrisBurst(eX[idx], eY[idx], eZ[idx], 9, kind = 3, speed = 6.8f)
                spawnDebrisBurst(eX[idx], eY[idx], eZ[idx], 12, kind = 1, speed = 6.4f)
                spawnGem(eX[idx], max(0.7f, eY[idx]), eZ[idx], 99)
                for (g in 0 until 3) {
                    spawnGem(
                        eX[idx] + (randFloat() - 0.5f) * 1.1f,
                        max(0.6f, eY[idx]),
                        eZ[idx] + (randFloat() - 0.5f) * 1.1f,
                        2
                    )
                }
                audio.playEnemyDeath(stereoPan(eX[idx], eZ[idx]), true)
            } else {
                hitstopTimer = max(hitstopTimer, 0.028f)
                weaponRecoil = max(weaponRecoil, 0.96f)
                shakeMag = max(shakeMag, 0.34f)
                fovDeg = min(94f, fovDeg + 2.0f)
                audio.playEnemyDeath(stereoPan(eX[idx], eZ[idx]), false)
                spawnDecal(eX[idx], eZ[idx], 1.9f, 0f)
                spawnBurst(eX[idx], eY[idx], eZ[idx], 5, 1.45f, 0.36f, 0.14f, 6.2f)
                spawnDebrisBurst(eX[idx], eY[idx], eZ[idx], 7, kind = 2, speed = 6.8f)
                spawnDebrisBurst(eX[idx], eY[idx], eZ[idx], 5, kind = 3, speed = 6.0f)
                spawnDebrisBurst(eX[idx], eY[idx], eZ[idx], 9, kind = 1, speed = 5.6f)
                val gemCount = when (kindObj) {
                    EnemyKind.JUGGERNAUT, EnemyKind.SENTINEL, EnemyKind.IRON_PHALANX -> 3
                    EnemyKind.ORACLE, EnemyKind.CULTIST, EnemyKind.WRAITH, EnemyKind.SERAPH, EnemyKind.PLAGUE_CENSER, EnemyKind.ASH_MARKSMAN, EnemyKind.MORTAR, EnemyKind.RIFTWEAVER, EnemyKind.HARPOONER -> 2
                    else -> 1
                } + if (currentMutator == ArenaMutator.ELITE_SWARM) 1 else 0
                if (kindObj == EnemyKind.CINDER_MITE) {
                    spawnHitEffects(eX[idx], eY[idx], eZ[idx], hitStyle = 0, isCrit = false)
                    if (hypot(px - eX[idx], pz - eZ[idx]) < 2.6f) {
                        hurtPlayer(eX[idx], eZ[idx], heavy = false)
                    }
                }
                for (g in 0 until gemCount) {
                    spawnGem(
                        eX[idx] + (randFloat() - 0.5f) * 0.8f,
                        max(0.6f, eY[idx]),
                        eZ[idx] + (randFloat() - 0.5f) * 0.8f,
                        1
                    )
                }
            }
            val sanityGain = when {
                isBoss -> 30f
                isMiniBoss -> 16f
                isElite -> 6f
                else -> 0.7f
            }
            adjustSanity(sanityGain)
            ultCharge = min(1f, ultCharge + if (isBoss) 0.55f else if (isMiniBoss) 0.35f else if (isElite) 0.18f else 0.055f)
            streak++
            streakTimer = 4.6f
            maxStreak = max(maxStreak, streak)
            val isMilestone = (streak == 15 || streak == 30 || streak == 50 || streak == 75 || (streak >= 100 && streak % 25 == 0))
            if (isMilestone && streak > lastStreakMilestone) {
                lastStreakMilestone = streak
                ultCharge = min(1f, ultCharge + 0.10f)
                triggerRipple(px, pz, 2.2f, 1.75f, 0.45f, 1.35f)
                showSubtitle("SERIA ×$streak: +10% ULT!", 1.8f)
            }
            if (streak % 18 == 0 && shield < maxShield) {
                shield = min(maxShield, shield + 1f)
                showSubtitle("SERIA ×$streak: +1 TARCZA", 1.5f)
            }
        }
    }

    private fun spawnDamageNumber(x: Float, y: Float, z: Float, amount: Int, isCrit: Boolean) {
        val slot = dnCursor
        dnCursor = (dnCursor + 1) % MAX_DMG_NUMS
        dnActive[slot] = true
        dnX[slot] = x
        dnY[slot] = y
        dnZ[slot] = z
        dnVy[slot] = if (isCrit) 2.6f else 1.9f
        dnAmount[slot] = amount
        dnCrit[slot] = isCrit
        val maxL = if (isCrit) 0.92f else 0.68f
        dnLife[slot] = maxL
        dnMaxLife[slot] = maxL
    }

    private fun updateDamageNumbers(dt: Float) {
        for (i in 0 until MAX_DMG_NUMS) {
            if (!dnActive[i]) continue
            dnLife[i] -= dt
            if (dnLife[i] <= 0f) {
                dnActive[i] = false
                continue
            }
            dnY[i] += dnVy[i] * dt
            dnVy[i] *= (1f - min(1f, dt * 3.0f))
        }
    }

    internal fun hurtPlayer(srcX: Float, srcZ: Float, heavy: Boolean = false) {
        if (invulnTimer > 0f || mode != GameMode.PLAYING) return
        if (wardenAegisActive) {
            wardenAegisActive = false
            invulnTimer = 0.85f
            parryFlash = 1f
            triggerRipple(px, pz, 0.25f, 1.85f, 2.2f, 1.25f)
            audio.playParry()
            showSubtitle("EGIDA KATEDRY POCHŁONĘŁA CIOS!", 1.4f)
            return
        }
        shield -= 1f
        damageTakenThisStage++
        if (comboHits > 0) {
            comboHits = max(0, comboHits / 2)
            comboTimer = min(comboTimer, 1.2f)
        }
        if (activeModeType == GameModeType.TRAINING_FORGE && shield <= 0f) {
            shield = maxShield
            invulnTimer = 1.0f
            showSubtitle("KUŹNIA PRÓB: TARCZA ODNOWIONA", 1.2f)
            return
        }
        invulnTimer = 0.95f
        val isCriticalHit = heavy || shield <= 1f
        val hDx = srcX - px
        val hDz = srcZ - pz
        val hLen = hypot(hDx, hDz)
        val biasX: Float
        val biasY: Float
        if (hLen > 0.01f) {
            val nx = hDx / hLen
            val nz = hDz / hLen
            biasX = (nx * cos(yaw) - nz * sin(yaw)).coerceIn(-1f, 1f)
            biasY = (nx * (-sin(yaw)) + nz * (-cos(yaw))).coerceIn(-1f, 1f)
        } else {
            biasX = (randFloat() - 0.5f) * 1.4f
            biasY = -0.35f
        }
        damageHitBiasX = (damageHitBiasX * 0.35f + biasX * 0.85f).coerceIn(-1f, 1f)
        damageHitBiasY = (damageHitBiasY * 0.35f + biasY * 0.85f).coerceIn(-1f, 1f)
        bloodVignetteIntensity = max(bloodVignetteIntensity, if (isCriticalHit) 1.0f else 0.78f)
        spawnBloodSplatters(
            count = if (isCriticalHit) 7 else 4,
            biasX = biasX,
            biasY = biasY,
            heavy = isCriticalHit,
            madnessTint = false
        )
        damageFlash = 1.0f
        chromaticAberration = max(chromaticAberration, if (isCriticalHit) 1.0f else 0.80f)
        heavyDamageDistort = max(heavyDamageDistort, if (isCriticalHit) 1.0f else 0.72f)
        shockwaveDistort = max(shockwaveDistort, if (isCriticalHit) 0.92f else 0.56f)
        shakeMag = max(shakeMag, if (isCriticalHit) 1.0f else 0.84f)
        audio.playHurt(stereoPan(srcX, srcZ))

        // Basalt Heart thorns or Martyr Seal shield-break stun
        if (hasArtifact(Artifact.BASALT_HEART) || hasArtifact(Artifact.MARTYR_SEAL)) {
            triggerRipple(px, pz, 2.0f, 0.35f, 0.30f, 1.2f)
            for (i in 0 until MAX_ENEMIES) {
                if (eActive[i] && eDissolve[i] <= 0f && hypot(eX[i] - px, eZ[i] - pz) < 9.5f) {
                    damageEnemy(i, 36f * dmgMult, isCrit = true)
                    if (hasArtifact(Artifact.MARTYR_SEAL) && eKind[i] != EnemyKind.ARCHON.id) {
                        eStunTimer[i] = max(eStunTimer[i], 2.0f)
                    }
                }
            }
        }

        if (shield <= 0f) {
            mode = GameMode.DEAD
            narrate("Otchłań pochłonęła kolejnego wędrowca. Powstań ponownie.", urgent = true, duration = 4.2f)
            val archonBonusShards = bossesKilled * bestiaryTier(EnemyKind.ARCHON) * 12
            val cultistShardMult = 1f + bestiaryTier(EnemyKind.CULTIST) * 0.06f
            val greedShardMult = 1f + metaRank(MetaUpgrade.GREED_SHARDS) * 0.12f
            val modShardMult = RunModifier.totalShardMultiplier(activeModeType, activeModifiers.map { it.name })
            val baseShards = (kills * 2 + elitesKilled * 14 + bossesKilled * 60 + wave * 6 + (maxStreak / 2) + contractShardsBonus).coerceAtLeast(10)
            val shardsEarned = if (activeModeType == GameModeType.TRAINING_FORGE) 0 else {
                ((baseShards + archonBonusShards) * cultistShardMult * greedShardMult * settings.difficulty.shardMult * modShardMult).toInt()
            }

            val runKillsMap = mutableMapOf<String, Int>()
            val newTiers = mutableListOf<String>()
            for (k in EnemyKind.entries) {
                val gained = runKillsByKind[k.id]
                if (gained > 0) {
                    runKillsMap[k.name] = gained
                    val prevTotal = bestiaryKills[k.name] ?: 0
                    val prevTier = k.bestiaryTierFor(prevTotal)
                    val nextTier = k.bestiaryTierFor(prevTotal + gained)
                    if (nextTier > prevTier) {
                        val roman = when (nextTier) {
                            1 -> "I"
                            2 -> "II"
                            else -> "III"
                        }
                        newTiers.add("${k.title.uppercase()} $roman")
                    }
                }
            }

            val isNewPb = runTime > bestTimeSec
            val res = RunResult(
                timeSec = runTime,
                previousBestSec = bestTimeSec,
                isNewPb = isNewPb,
                kills = kills,
                elitesKilled = elitesKilled,
                bossesKilled = bossesKilled,
                maxStreak = maxStreak,
                waveReached = wave,
                eliteSeed = eliteSeed,
                playerClass = settings.selectedClass,
                arena = settings.arena,
                ashShardsEarned = shardsEarned,
                perfectDashes = perfectDashes,
                parries = parries,
                maxTempo = maxTempoReached,
                killsByKind = runKillsMap,
                newBestiaryTiers = newTiers,
                artifactsCollected = activeArtifacts.map { it.title },
                weaponUsed = settings.effectiveWeapon().title,
                difficultyTitle = settings.difficulty.title,
                contractsCompleted = contractsCompleted,
                gameModeType = activeModeType,
                activeModifiers = activeModifiers.map { it.title },
                dailyScore = if (activeModeType == GameModeType.DAILY_GAUNTLET) computeDailyScore() else 0,
                maxCombo = maxCombo
            )
            lastResult = res
            if (!resultSent) {
                resultSent = true
                onRunFinished(res)
            }
        } else {
            adjustSanity(if (isCriticalHit) -16f else -10f)
            if (sanity < 62f) {
                phantomPulse = max(phantomPulse, 0.48f)
                if (randFloat() < 0.60f) spawnPhantomHallucination(forceNear = false)
            }
            showSubtitle("TARCZA OSŁABŁA", 1.3f)
            if (shield <= 1f && !lowShieldNarrated) {
                lowShieldNarrated = true
                narrate("Ostatnia tarcza drży na krawędzi.", urgent = false)
            }
        }
    }

    private fun updateGems(dt: Float) {
        val magnetRange = 6.5f + gemMagnetBonus + bloodEmber * 2.8f + (if (pylonBoostActive) 3.5f else 0f)
        for (i in 0 until MAX_GEMS) {
            if (!gActive[i]) continue
            gLife[i] -= dt
            gPhase[i] += dt * 4.5f
            if (gLife[i] <= 0f) { gActive[i] = false; continue }

            val dx = px - gX[i]
            val dz = pz - gZ[i]
            val d = hypot(dx, dz)
            if (d < magnetRange && d > 0.01f) {
                val pull = 13f + (magnetRange - d) * 2.6f
                gX[i] += (dx / d) * pull * dt
                gZ[i] += (dz / d) * pull * dt
                gY[i] += (1.1f - gY[i]) * min(1f, dt * 6f)
            } else {
                gVy[i] -= 12f * dt
                gY[i] += gVy[i] * dt
                if (gY[i] < 0.45f) { gY[i] = 0.45f; gVy[i] = 0f }
            }

            if (d < 1.25f) {
                val v = gValue[i]
                gActive[i] = false
                if (v == 99) {
                    adjustSanity(6f)
                    if (shield < maxShield) {
                        shield = min(maxShield, shield + 1f)
                        showSubtitle("KRWAWY KLEJNOT: +1 TARCZA", 1.4f)
                    } else {
                        ultCharge = min(1f, ultCharge + 0.30f)
                        showSubtitle("KRWAWY KLEJNOT: +30% ULT", 1.4f)
                    }
                    audio.playUpgrade()
                } else {
                    adjustSanity(0.9f)
                    gems += v
                    val xpMult = (if (eclipseXpBoost) 1.35f else 1f) *
                        (if (hasArtifact(Artifact.ALCHEMIST_ORB)) 1.25f else 1f) *
                        (if (RunModifier.ASH_GREED in activeModifiers) 1.25f else 1f)
                    xp += v * xpMult
                    streak++
                    streakTimer = 4.6f
                    maxStreak = max(maxStreak, streak)
                    lastFlashR = 0.96f; lastFlashG = 0.72f; lastFlashB = 0.28f
                    lastFlashStrength = max(lastFlashStrength, 0.35f)
                    audio.playGem(streak, stereoPan(gX[i], gZ[i]))
                    if (xp >= xpToNext) {
                        xp -= xpToNext
                        level++
                        xpToNext = 7f + level * 4.2f
                        presentChoices(forcePact = (level % 3 == 0))
                    }
                }
            }
        }
    }

    private fun presentArtifactChoices(keepMode: Boolean = false) {
        val avail = Artifact.entries.filter { !activeArtifacts.contains(it) }
        if (avail.isEmpty()) {
            if (!keepMode) presentChoices(forcePact = false)
            return
        }
        currentChoicePoolMode = ChoiceKind.ARTIFACT
        activeChoices = avail.shuffled().take(3).map { art ->
            UpgradeOption(
                id = "art_${art.name}",
                kind = ChoiceKind.ARTIFACT,
                branch = "ARTEFAKT",
                title = art.title,
                description = art.desc,
                accentHex = art.accentHex,
                rarity = UpgradeRarity.EPIC
            )
        }
        mode = GameMode.CHOICE
        audio.setPaused(true)
    }

    private fun presentChoices(forcePact: Boolean) {
        currentChoicePoolMode = if (forcePact) ChoiceKind.PACT else ChoiceKind.EVOLUTION
        val pool = if (forcePact) {
            listOf(
                UpgradeOption("pact_blood", ChoiceKind.PACT, "PAKT KRWI", "Krwawy Dar", "+48% obrażeń · −1 tarcza", 0xFFE83340, UpgradeRarity.CURSED),
                UpgradeOption("pact_whisper", ChoiceKind.PACT, "PAKT SZEPTU", "Szept Otchłani", "+22% prędkość · szybkie ULT i fale", 0xFFC77DFF, UpgradeRarity.CURSED),
                UpgradeOption("pact_shadow", ChoiceKind.PACT, "PAKT CIENIA", "Zasłona Cienia", "+32% szybkostrzelność · +7 j. magnes", 0xFF2DCAD9, UpgradeRarity.CURSED),
                UpgradeOption("pact_glass", ChoiceKind.PACT, "PAKT SZKŁA", "Ostrze Ze Szkła", "+55% obrażeń · −1 maks. tarcza", 0xFFFFCF75, UpgradeRarity.CURSED),
                UpgradeOption("pact_ash", ChoiceKind.PACT, "PAKT POPIOŁU", "Kadzidło Mroku", "+35% obr. · aura spowalnia · −2 j. magnesu", 0xFFFF8C42, UpgradeRarity.CURSED),
                UpgradeOption("pact_shadow_mark", ChoiceKind.PACT, "PAKT PIĘTNA", "Piętno Cienia", "+20% kryta · piętno · −1 maks. tarcza", 0xFFC77DFF, UpgradeRarity.CURSED),
                UpgradeOption("pact_chaos", ChoiceKind.PACT, "PAKT CHAOSU", "Losowy Dar", "+22% szybkostrzelność + losowy Artefakt", 0xFFC77DFF, UpgradeRarity.CURSED)
            )
        } else {
            listOf(
                UpgradeOption("evo_lance", ChoiceKind.EVOLUTION, "EWOLUCJA", "Lanca", "+2 przebicia · +18% obrażeń", 0xFF2DCAD9, UpgradeRarity.RARE),
                UpgradeOption("evo_sickle", ChoiceKind.EVOLUTION, "EWOLUCJA", "Sierp", "Spowalnia wrogów · +12% tempo", 0xFFE83340, UpgradeRarity.COMMON),
                UpgradeOption("evo_star", ChoiceKind.EVOLUTION, "EWOLUCJA", "Gwiazda", "Piętnuje cele (kryty) · magnes", 0xFFFFC86B, UpgradeRarity.RARE),
                UpgradeOption("evo_aegis", ChoiceKind.EVOLUTION, "EWOLUCJA", "Tarcza Fazowa", "+1 maks. tarcza i odnowienie", 0xFF2DCAD9, UpgradeRarity.RARE),
                UpgradeOption("evo_ember", ChoiceKind.EVOLUTION, "EWOLUCJA", "Żar Serii", "+24% szybkostrzelność · moc Żaru", 0xFFE89B3C, UpgradeRarity.RARE),
                UpgradeOption("evo_bell", ChoiceKind.EVOLUTION, "EWOLUCJA", "Echo Dzwonu", "Szybsze odnowienie Dzwonu", 0xFFC77DFF, UpgradeRarity.COMMON),
                UpgradeOption("evo_twin", ChoiceKind.EVOLUTION, "EWOLUCJA", "Bliźniacze Strzały", "+1 pocisk w salwie · +8% obrażeń", 0xFFFFCF75, UpgradeRarity.EPIC),
                UpgradeOption("evo_venom", ChoiceKind.EVOLUTION, "EWOLUCJA", "Żądło Pustki", "Egzekucja (+55% poniżej 22% HP)", 0xFFE83340, UpgradeRarity.RARE),
                UpgradeOption("evo_spark", ChoiceKind.EVOLUTION, "EWOLUCJA", "Grzmot Serii", "Łańcuchowy przeskok iskry przy krycie", 0xFF39D2C0, UpgradeRarity.RARE),
                UpgradeOption("evo_eclipse", ChoiceKind.EVOLUTION, "EWOLUCJA", "Sfera Zaćmienia", "+35% XP z klejnotów · +6 j. magnes", 0xFFC77DFF, UpgradeRarity.COMMON),
                UpgradeOption("evo_bastion", ChoiceKind.EVOLUTION, "EWOLUCJA", "Korona Bazaltu", "Dzwon odnawia +1 tarczę · +1 maks.", 0xFF2DCAD9, UpgradeRarity.EPIC),
                UpgradeOption("evo_alt_cd", ChoiceKind.EVOLUTION, "ALT-OGIEŃ", "Rytm Alchemii", "−28% odnowienia Alt-Ognia · +22% obr. Alt", 0xFFE89B3C, UpgradeRarity.RARE),
                UpgradeOption("evo_alt_nova", ChoiceKind.EVOLUTION, "ALT-OGIEŃ", "Odłamek Relikwii", "Alt-Ogień wywołuje dodatkowy wybuch AoE", 0xFFFFB703, UpgradeRarity.EPIC),
                UpgradeOption("evo_pierce_crit", ChoiceKind.EVOLUTION, "PRECYZJA", "Grot Zaćmienia", "+1 przebicie · +25% obrażeń krytycznych", 0xFF2DCAD9, UpgradeRarity.RARE),
                UpgradeOption("evo_wind_step", ChoiceKind.EVOLUTION, "MOBILNOŚĆ", "Krok Cienia", "+14% prędkości ruchu · krótszy Zryw", 0xFF39D2C0, UpgradeRarity.COMMON),
                UpgradeOption("evo_titan_slayer", ChoiceKind.EVOLUTION, "ŁOWCA", "Zguba Kolosów", "+28% obr. w elity, mini-bossy i bossy", 0xFFE83340, UpgradeRarity.RARE),
                UpgradeOption("evo_vital_leech", ChoiceKind.EVOLUTION, "WAMPIRYZM", "Krwiopijca", "Co 18 zabójstw odnawia +1 tarczę", 0xFFD92638, UpgradeRarity.EPIC),
                UpgradeOption("evo_sun_aura", ChoiceKind.EVOLUTION, "AURA", "Płomień Katedry", "Pali wrogów wokół gracza co sekundę", 0xFFE89B3C, UpgradeRarity.RARE),
                UpgradeOption("evo_glass_burst", ChoiceKind.EVOLUTION, "SALWA", "Kryształowa Fala", "+1 pocisk w salwie · +18% obrażeń", 0xFFFFCF75, UpgradeRarity.EPIC),
                UpgradeOption("evo_parry_god", ChoiceKind.EVOLUTION, "DZWON", "Mistrz Dzwonu", "+65% obr. parowanych pocisków · szybszy Dzwon", 0xFFC77DFF, UpgradeRarity.RARE),
                UpgradeOption("evo_acrobat", ChoiceKind.EVOLUTION, "MOBILNOŚĆ", "Taniec Pustki", "+1 skok w powietrzu (potrójny skok)", 0xFF39D2C0, UpgradeRarity.COMMON),
                UpgradeOption("evo_ult_surge", ChoiceKind.EVOLUTION, "ZAĆMIENIE", "Pętla Zaćmienia", "+35% ładowania ULT · dłuższe działanie", 0xFFC77DFF, UpgradeRarity.RARE),
                UpgradeOption("evo_magnet_gold", ChoiceKind.EVOLUTION, "RELIKWIARZ", "Złoty Relikwiarz", "+35% XP · +8 j. zasięgu klejnotów", 0xFFFFC86B, UpgradeRarity.COMMON),
                UpgradeOption("evo_berserk", ChoiceKind.EVOLUTION, "TEMPO", "Furia Krawędzi", "Tempo zwiększa obrażenia aż do +35%", 0xFFE83340, UpgradeRarity.EPIC),
                UpgradeOption("evo_ricochet", ChoiceKind.EVOLUTION, "RYKOSZET", "Odbicie Pustki", "+1 przebicie · +12% obrażeń · rykoszet", 0xFF2DCAD9, UpgradeRarity.RARE),
                UpgradeOption("evo_frost_nova", ChoiceKind.EVOLUTION, "MRÓZ", "Mroźna Nova", "Zryw i Dzwon spowalniają wrogów wokół", 0xFF39D2C0, UpgradeRarity.RARE),
                UpgradeOption("evo_alt_echo", ChoiceKind.EVOLUTION, "ALT-OGIEŃ", "Pogłos Relikwii", "+28% obr. Alt-Ognia · zwraca +18% ładunku", 0xFFFFB703, UpgradeRarity.EPIC),
                UpgradeOption("evo_crit_surge", ChoiceKind.EVOLUTION, "PRECYZJA", "Oko Zagłady", "+14% szansy kryta · +22% mocy kryta", 0xFFFFC86B, UpgradeRarity.EPIC),
                UpgradeOption("evo_blood_nova", ChoiceKind.EVOLUTION, "KREW", "Rozbłysk Krwi", "Zabójstwa z bliska lub krytem tworzą falę AoE", 0xFFE83340, UpgradeRarity.RARE),
                UpgradeOption("evo_cascade", ChoiceKind.EVOLUTION, "TEMPO", "Kaskada Żaru", "+18% szybkostrzelności · szybszy Żar", 0xFFE89B3C, UpgradeRarity.RARE),
                UpgradeOption("evo_shatter_core", ChoiceKind.EVOLUTION, "KOMBO", "Rdzeń Rozłamu", "+35% obr. Rozłamu i Wyroku · +10% obr.", 0xFF56CFE1, UpgradeRarity.EPIC),
                UpgradeOption("evo_frost_seal", ChoiceKind.EVOLUTION, "MRÓZ", "Pieczęć Mrozu", "Spowolnienie na trafienie · ROZŁAM spowalnia", 0xFF39D2C0, UpgradeRarity.RARE),
                UpgradeOption("evo_thunder_spear", ChoiceKind.EVOLUTION, "BURZA", "Włócznia Gromu", "Mocniejsze łańcuchy błyskawic · +8% tempa", 0xFFFFD166, UpgradeRarity.RARE),
                UpgradeOption("evo_judgment", ChoiceKind.EVOLUTION, "KOMBO", "Sąd Katowski", "WYROK w ogłuszone cele zadaje 1.65× obr.", 0xFFFF9F1C, UpgradeRarity.EPIC),
                UpgradeOption("evo_ash_incense", ChoiceKind.EVOLUTION, "AURA", "Kadzidło Popiołu", "Paląca aura spowalnia wrogów wokół postaci", 0xFFFF8C42, UpgradeRarity.RARE),
                UpgradeOption("evo_crescent_blade", ChoiceKind.EVOLUTION, "SALWA", "Ostrze Półksiężyca", "+1 przebicie · co 5. strzał wielki półksiężyc", 0xFFC77DFF, UpgradeRarity.EPIC),
                UpgradeOption("evo_solar_riposte", ChoiceKind.EVOLUTION, "RIPOSTA", "Złota Riposta", "Riposta daje +12% obr. · +8% szansy kryta", 0xFFFF9F1C, UpgradeRarity.RARE),
                UpgradeOption("evo_storm_stride", ChoiceKind.EVOLUTION, "MOBILNOŚĆ", "Krok Burzy", "+10% prędkości · szybszy Zryw · iskry", 0xFF56CFE1, UpgradeRarity.RARE),
                UpgradeOption("evo_ember_brand", ChoiceKind.EVOLUTION, "PRECYZJA", "Żelazne Piętno", "Piętno na trafienie · +12% obrażeń", 0xFFE89B3C, UpgradeRarity.RARE),
                UpgradeOption("evo_bell_shatter", ChoiceKind.EVOLUTION, "DZWON", "Pęknięcie Spiżu", "−1.6 s CD Dzwonu · +35% obr. Rozłamu", 0xFFC77DFF, UpgradeRarity.EPIC),
                UpgradeOption("evo_shield_breaker", ChoiceKind.EVOLUTION, "PRZEŁAMANIE", "Pogromca Tarcz", "+28% obr. w opancerzonych · +50% obr. Przełamania", 0xFFE07A5F, UpgradeRarity.RARE),
                UpgradeOption("evo_frost_breath", ChoiceKind.EVOLUTION, "MRÓZ", "Lodowy Oddech", "Krytyki spowalniają obszarowo · +10% szansy kryta", 0xFF72EFDD, UpgradeRarity.EPIC),
                UpgradeOption("evo_aether_vector", ChoiceKind.EVOLUTION, "MOBILNOŚĆ", "Wektor Eteru", "+15% obrażeń podstawowych w powietrzu", 0xFF78DCCC, UpgradeRarity.RARE)
            )
        }
        activeChoices = pool.shuffled().take(3)
        mode = GameMode.CHOICE
        audio.setPaused(true)
    }

    private fun spawnShrine() {
        val a = randFloat() * (PI.toFloat() * 2f)
        val r = 6.5f + randFloat() * 11f
        shrineActive = true
        shrineX = cos(a) * r
        shrineZ = sin(a) * r
        shrineKind = nextEliteRandInt(3)
        triggerRipple(shrineX, shrineZ, 1.4f, 1.1f, 0.35f, 1.0f)
        spawnBurst(shrineX, 1.5f, shrineZ, 16, 2.2f, 1.6f, 0.4f, 6f)
        val name = when (shrineKind) {
            0 -> "Relikwiarz Artefaktu"
            1 -> "Krwawy Ołtarz"
            else -> "Kapliczka Sanktuarium"
        }
        showSubtitle("POJAWIŁ SIĘ $name!", 2.2f)
        narrate("Na arenie wyłonił się $name.", urgent = false)
    }

    private fun updateShrineProximity() {
        if (!shrineActive) return
        val d = hypot(px - shrineX, pz - shrineZ)
        if (d < 2.2f) {
            shrineActive = false
            val kind = shrineKind
            triggerRipple(shrineX, shrineZ, 2.1f, 1.4f, 0.4f, 1.5f)
            audio.playUpgrade()
            when (kind) {
                0 -> {
                    narrate("Otwierasz Relikwiarz Artefaktu.", urgent = true)
                    presentArtifactChoices()
                }
                1 -> {
                    adjustSanity(-14f)
                    if (shield > 1f) {
                        shield = max(1f, shield - 1f)
                        dmgMult *= 1.25f
                        showSubtitle("KRWAWY OŁTARZ: −1 TARCZA · +25% OBRAŻEŃ", 2.4f)
                        narrate("Oddajesz tarczę za krwawą siłę.", urgent = false)
                    } else {
                        ultCharge = 1f
                        showSubtitle("KRWAWY OŁTARZ: PEŁNE ULT!", 2.2f)
                    }
                }
                else -> {
                    adjustSanity(24f)
                    shield = maxShield
                    bellCharge = 1f
                    altFireCharge = 1f
                    showSubtitle("SANKTUARIUM: PEŁNA TARCZA I ZDOLNOŚCI", 2.3f)
                    narrate("Sanktuarium odnawia twoją tarczę i broń.", urgent = false)
                }
            }
        }
    }

    private fun applySoftAimAssist(dt: Float) {
        val simple = settings.simpleMobileControls
        var bestAngle = if (simple) 0.36f else 0.24f
        var bestYawDelta = 0f
        for (i in 0 until MAX_ENEMIES) {
            if (!eActive[i] || eDissolve[i] > 0f) continue
            val targetYaw = atan2(-(eX[i] - px), -(eZ[i] - pz))
            val dYaw = wrapAngle(targetYaw - yaw)
            if (abs(dYaw) < bestAngle) {
                bestAngle = abs(dYaw)
                bestYawDelta = dYaw
            }
        }
        val pullRate = if (simple) 6.6f else 4.4f
        yaw += bestYawDelta * min(1f, dt * pullRate)
    }

    internal fun adjustSanity(delta: Float) {
        val prev = sanity
        sanity = (sanity + delta).coerceIn(0f, 100f)
        if (delta <= -12f && mode == GameMode.PLAYING) {
            audio.playParanoiaStinger(pan = (randFloat() - 0.5f) * 1.4f, intensity = 0.85f)
        }
    }

    private fun updateSanitySystem(dt: Float) {
        phantomPulse = max(0f, phantomPulse - dt * 1.15f)
        if (whisperTimer > 0f) whisperTimer = max(0f, whisperTimer - dt)

        // Passive dread drain from arena oppression & nearby eldritch monsters
        var nearHorrors = 0
        for (i in 0 until MAX_ENEMIES) {
            if (!eActive[i] || eDissolve[i] > 0f) continue
            if (hypot(eX[i] - px, eZ[i] - pz) < 8.5f) nearHorrors++
        }
        val baseDrain = 0.58f + (wave - 1) * 0.06f + (if (activeBossSlot != -1) 0.55f else 0f)
        val diffMult = when (settings.difficulty) {
            com.example.ember.model.DifficultyTier.ACOLYTE -> 0.72f
            com.example.ember.model.DifficultyTier.WANDERER -> 1.0f
            com.example.ember.model.DifficultyTier.ABYSSAL -> 1.25f
        } * (if (RunModifier.OVERCHARGED_BELL in activeModifiers) 1.35f else 1f) *
            (if (hasTalent(ClassTalent.WARDEN_IRON_STANCE)) 0.80f else 1f)
        val pactDrain = (if (whisperPact) 0.25f else 0f) + (if (shadowPact) 0.25f else 0f)
        val rageDrain = if (psycheResolve == PsycheResolve.AFFLICTED_RAGE) 0.38f else 0f
        val horrorDrain = min(3, nearHorrors) * 0.32f
        val virtueRegen = if (psycheResolve.isVirtue) 0.45f else 0f

        val netRate = (baseDrain + horrorDrain + pactDrain + rageDrain) * diffMult - virtueRegen
        adjustSanity(-netRate * dt)

        // Darkest Dungeon Iron Crown Resolve Test at 25% sanity threshold
        if (sanity <= 25f && !resolveTested) {
            resolveTested = true
            val virtueChance = 0.25f + (if (streak >= 10) 0.10f else 0f) + (if (shield >= 3f) 0.10f else 0f)
            if (randFloat() < virtueChance) {
                psycheResolve = PsycheResolve.VIRTUOUS_STALWART
                sanity = 60f
                shield = min(maxShield, shield + 1f)
                phantomPulse = 0.35f
                showSubtitle("PRÓBA DUCHA: NIEZŁOMNOŚĆ!", 2.8f)
                narrate("Niezłomna wola rozprasza mrok i ucisza szepty.", urgent = true)
                audio.playBell()
            } else {
                val afflictions = arrayOf(
                    PsycheResolve.AFFLICTED_PARANOID,
                    PsycheResolve.AFFLICTED_RAGE,
                    PsycheResolve.AFFLICTED_HOPELESS
                )
                psycheResolve = afflictions[nextEliteRandInt(afflictions.size)]
                phantomPulse = 1.0f
                bloodVignetteIntensity = max(bloodVignetteIntensity, 0.82f)
                spawnBloodSplatters(count = 4, biasX = 0f, biasY = 0f, heavy = true, madnessTint = true)
                chromaticAberration = max(chromaticAberration, 0.78f)
                val line = sanityWhispers[nextEliteRandInt(sanityWhispers.size)]
                whisperText = line
                whisperTimer = 3.6f
                audio.playSanityWhisper(0f, 0.95f)
                audio.playParanoiaStinger(0f, 0.98f)
                audio.playDreadEcho(0f, 0.92f)
                spawnPhantomHallucination(forceNear = true)
                showSubtitle("ZŁAMANIE PSYCHIKI: ${psycheResolve.title.uppercase()}", 2.8f)
                narrate("Umysł pęka pod ciężarem Żelaznej Korony: ${psycheResolve.title}.", urgent = true)
            }
        } else if (psycheResolve.isAffliction && sanity >= 75f) {
            psycheResolve = PsycheResolve.LUCID
            resolveTested = false
            showSubtitle("UMYSŁ OCZYSZCZONY", 2.0f)
        } else if (!psycheResolve.isAffliction && !psycheResolve.isVirtue) {
            psycheResolve = if (sanity >= 65f) PsycheResolve.LUCID else PsycheResolve.UNEASY
        }

        val targetMadness = if (psycheResolve.isVirtue) {
            ((45f - sanity) / 45f).coerceIn(0f, 1f) * 0.28f
        } else {
            val base = ((65f - sanity) / 55f).coerceIn(0f, 1f)
            (base + if (psycheResolve.isAffliction) 0.16f else 0f).coerceIn(0f, 1f)
        }
        madnessIntensity += (targetMadness - madnessIntensity) * min(1f, dt * 3.0f)

        // Curated Polish Whispers & stereo spatial hallucination audio
        if (sanity < 62f) {
            whisperCooldown -= dt
            if (whisperCooldown <= 0f) {
                val line = sanityWhispers[nextEliteRandInt(sanityWhispers.size)]
                whisperText = line
                whisperTimer = 2.6f + madnessIntensity * 1.1f
                whisperCooldown = (7.2f - madnessIntensity * 3.8f).coerceAtLeast(2.6f)
                val pan = (randFloat() - 0.5f) * 1.8f
                audio.playSanityWhisper(pan = pan, intensity = madnessIntensity.coerceAtLeast(0.35f))
                if (sanity < 45f) {
                    audio.playDreadEcho(pan = -pan * 0.85f, intensity = (madnessIntensity * 0.85f).coerceAtLeast(0.40f))
                }
                if (sanity < 25f && runTime - lastSanityWhisperNarrateTime > 16f) {
                    lastSanityWhisperNarrateTime = runTime
                    onNarrate(line, false)
                }
            }
        }

        // Ambient cavernous dread echoes echoing down the crypt at low sanity
        if (sanity < 52f && !psycheResolve.isVirtue) {
            dreadEchoCooldown -= dt
            if (dreadEchoCooldown <= 0f) {
                dreadEchoCooldown = (8.5f - madnessIntensity * 4.6f).coerceAtLeast(2.8f)
                val echoPan = (randFloat() - 0.5f) * 1.8f
                audio.playDreadEcho(pan = echoPan, intensity = madnessIntensity.coerceAtLeast(0.42f))
            }
        }

        // High-tension paranoia stingers (bone scrapes / sudden fear jolts)
        if (sanity < 32f && !psycheResolve.isVirtue) {
            paranoiaStingerCooldown -= dt
            if (paranoiaStingerCooldown <= 0f) {
                paranoiaStingerCooldown = (11.0f - madnessIntensity * 5.8f).coerceAtLeast(4.0f)
                val stingerPan = (randFloat() - 0.5f) * 1.6f
                audio.playParanoiaStinger(pan = stingerPan, intensity = madnessIntensity.coerceAtLeast(0.6f))
            }
        }
        if (madnessIntensity > 0.52f && !psycheResolve.isVirtue) {
            madnessSplatTimer -= dt
            if (madnessSplatTimer <= 0f) {
                madnessSplatTimer = (3.8f - madnessIntensity * 1.5f).coerceAtLeast(1.8f)
                val sideBias = (randFloat() - 0.5f) * 1.6f
                spawnBloodSplatters(count = 2, biasX = sideBias, biasY = (randFloat() - 0.5f), heavy = false, madnessTint = true)
            }
        }
    }

    private fun spawnPhantomHallucination(forceNear: Boolean = false) {
        for (p in 0 until MAX_PHANTOMS) {
            if (!phActive[p]) {
                val side = if (randFloat() >= 0.5f) 1f else -1f
                val angleOffset = side * (0.85f + randFloat() * 1.15f)
                val spawnYaw = yaw + angleOffset
                val dist = if (forceNear) 7.5f + randFloat() * 2.5f else 9.5f + randFloat() * 4.5f
                var sx = px - sin(spawnYaw) * dist
                var sz = pz - cos(spawnYaw) * dist
                val r = hypot(sx, sz)
                if (r > ARENA_RADIUS - 2.2f) {
                    val sc = (ARENA_RADIUS - 2.2f) / r
                    sx *= sc; sz *= sc
                }
                val phKinds = intArrayOf(
                    EnemyKind.CULTIST.id,
                    EnemyKind.SQUID.id,
                    EnemyKind.SPIDER.id,
                    EnemyKind.INQUISITOR.id,
                    EnemyKind.WRAITH.id,
                    EnemyKind.HERALD.id,
                    EnemyKind.MATRIARCH.id,
                    EnemyKind.GATEKEEPER.id,
                    EnemyKind.ARCHON.id,
                    EnemyKind.SERAPH.id
                )
                phActive[p] = true
                phDissolving[p] = false
                phDissolveProg[p] = 0f
                phKind[p] = phKinds[nextEliteRandInt(phKinds.size)]
                phX[p] = sx
                phZ[p] = sz
                phY[p] = ArenaLayout.groundHeightAt(sx, sz) + 1.45f + randFloat() * 0.6f
                phYaw[p] = atan2(px - sx, pz - sz)
                val maxL = 2.8f + randFloat() * 1.8f
                phLife[p] = maxL
                phMaxLife[p] = maxL
                phPhase[p] = randFloat() * 6.28f
                audio.playDreadEcho(stereoPan(sx, sz), intensity = 0.72f)
                return
            }
        }
    }

    private fun updatePhantoms(dt: Float) {
        if (sanity < 55f && !psycheResolve.isVirtue) {
            phantomSpawnTimer -= dt
            if (phantomSpawnTimer <= 0f) {
                val desiredCount = when {
                    sanity < 25f -> 4
                    sanity < 40f -> 3
                    else -> 2
                }
                if (activePhantomCount < desiredCount) {
                    spawnPhantomHallucination(forceNear = false)
                }
                phantomSpawnTimer = (3.4f - madnessIntensity * 1.9f).coerceAtLeast(1.1f)
            }
        }
        var count = 0
        val curPitch = camPitch
        val camFwdX = -sin(yaw) * cos(curPitch)
        val camFwdY = sin(curPitch)
        val camFwdZ = -cos(yaw) * cos(curPitch)

        for (p in 0 until MAX_PHANTOMS) {
            if (!phActive[p]) continue

            // If phantom is actively dissolving into shadow smoke upon direct gaze or gunshot
            if (phDissolving[p]) {
                phDissolveProg[p] += dt * 4.8f
                if (randFloat() < 0.65f) {
                    spawnBurst(phX[p], phY[p], phZ[p], 2, 0.08f, 0.03f, 0.12f, 2.2f)
                }
                if (phDissolveProg[p] >= 1.0f) {
                    phActive[p] = false
                    phDissolving[p] = false
                    phDissolveProg[p] = 0f
                }
                continue
            }

            phLife[p] -= dt
            if (phLife[p] <= 0f) {
                phActive[p] = false
                continue
            }
            count++
            phPhase[p] += dt * 4.2f
            val dx = px - phX[p]
            val dz = pz - phZ[p]
            val dist = hypot(dx, dz).coerceAtLeast(0.01f)
            phYaw[p] = atan2(dx, dz)
            val glideSpeed = 5.4f + madnessIntensity * 3.8f
            val strafe = sin(phPhase[p]) * 1.6f
            phX[p] += ((dx / dist) * glideSpeed - (dz / dist) * strafe) * dt
            phZ[p] += ((dz / dist) * glideSpeed + (dx / dist) * strafe) * dt
            phY[p] = ArenaLayout.groundHeightAt(phX[p], phZ[p]) + 1.35f + sin(phPhase[p] * 1.3f) * 0.28f

            if (dist < 2.2f) {
                phActive[p] = false
                phDissolving[p] = false
                phDissolveProg[p] = 0f
                count--
                phantomPulse = max(phantomPulse, 0.78f)
                bloodVignetteIntensity = max(bloodVignetteIntensity, 0.62f)
                spawnBloodSplatters(
                    count = 3,
                    biasX = stereoPan(phX[p], phZ[p]),
                    biasY = 0.25f,
                    heavy = false,
                    madnessTint = true
                )
                chromaticAberration = max(chromaticAberration, 0.45f)
                val pan = stereoPan(phX[p], phZ[p])
                audio.playSanityWhisper(pan, 0.85f)
                audio.playParanoiaStinger(pan, 0.90f)
                continue
            }

            // Direct gaze detection: looking directly at the phantom from >2.2m vaporizes it into shadow smoke
            val toCamX = phX[p] - camX
            val toCamY = phY[p] - camY
            val toCamZ = phZ[p] - camZ
            val distToCam = sqrt(toCamX * toCamX + toCamY * toCamY + toCamZ * toCamZ)
            if (distToCam in 2.2f..32f) {
                val dot = (toCamX * camFwdX + toCamY * camFwdY + toCamZ * camFwdZ) / distToCam
                if (dot > 0.88f) { // Direct eye contact dissolves the phantom!
                    phDissolving[p] = true
                    phDissolveProg[p] = 0f
                    spawnShadowSmokeBurst(phX[p], phY[p], phZ[p], 14)
                    val pan = stereoPan(phX[p], phZ[p])
                    audio.playSanityWhisper(pan, 0.45f)
                    adjustSanity(1.5f)
                    phantomPulse = max(phantomPulse, 0.32f)
                    continue
                }
            }
        }
        activePhantomCount = count
    }

    private fun spawnBloodSplatters(
        count: Int,
        biasX: Float,
        biasY: Float,
        heavy: Boolean,
        madnessTint: Boolean
    ) {
        val hasBias = hypot(biasX, biasY) > 0.14f
        val baseAngle = atan2(-biasY, biasX)
        for (k in 0 until count) {
            val slot = bsCursor
            bsCursor = (bsCursor + 1) % MAX_BLOOD_SPLATTERS
            val ang = if (hasBias && k < count - 1) {
                baseAngle + (randFloat() - 0.5f) * 1.55f
            } else {
                randFloat() * PI.toFloat() * 2f
            }
            val radial = 0.34f + randFloat() * 0.15f
            val sx = (0.5f + cos(ang) * radial).coerceIn(0.03f, 0.97f)
            val sy = (0.5f + sin(ang) * radial * 0.94f).coerceIn(0.03f, 0.94f)
            val maxL = (if (madnessTint) 1.45f else 2.05f) + randFloat() * 1.10f
            bsActive[slot] = true
            bsX[slot] = sx
            bsY[slot] = sy
            bsRadius[slot] = (if (heavy) 0.036f else 0.026f) + randFloat() * (if (heavy) 0.048f else 0.034f)
            bsAngle[slot] = ang + (randFloat() - 0.5f) * 0.42f
            bsStreak[slot] = (if (heavy) 0.052f else 0.030f) + randFloat() * 0.065f
            bsLife[slot] = maxL
            bsMaxLife[slot] = maxL
            bsDripSpeed[slot] = 0.014f + randFloat() * 0.026f
            bsSeed[slot] = randFloat() * 100f
            bsMadness[slot] = madnessTint
        }
    }

    private fun updateBloodSplatters(dt: Float) {
        for (i in 0 until MAX_BLOOD_SPLATTERS) {
            if (!bsActive[i]) continue
            bsLife[i] -= dt
            if (bsLife[i] <= 0f) {
                bsActive[i] = false
                continue
            }
            bsY[i] = (bsY[i] + bsDripSpeed[i] * dt).coerceAtMost(1.04f)
        }
    }

    private fun updateRipplesAndDecals(dt: Float) {
        for (i in 0 until MAX_RIPPLES) {
            if (ripStrength[i] > 0f) {
                ripRadius[i] += dt * 24f
                ripStrength[i] = max(0f, ripStrength[i] - dt * 0.72f)
            }
        }
        for (i in 0 until MAX_DECALS) {
            if (decAlpha[i] > 0f) {
                decAlpha[i] = max(0f, decAlpha[i] - dt * 0.08f)
            }
        }
    }

    private fun updateParticlesOnly(dt: Float) {
        for (i in 0 until MAX_PARTICLES) {
            if (!ptActive[i]) continue
            ptLife[i] -= dt
            if (ptLife[i] <= 0f) {
                if (i < 96) {
                    respawnAmbientAsh(i)
                } else {
                    ptActive[i] = false
                }
                continue
            }
            ptX[i] += ptVx[i] * dt
            ptY[i] += ptVy[i] * dt
            ptZ[i] += ptVz[i] * dt
            if (i >= 96) {
                when (ptKind[i].toInt()) {
                    1 -> ptVy[i] -= 14.5f * dt // dried blood droplets
                    2, 3 -> ptVy[i] -= 18.0f * dt // heavy bone shards & rusted iron flakes
                    4 -> {
                        ptVy[i] += 0.85f * dt // rising dark ash puff
                        ptVx[i] *= (1f - dt * 1.4f).coerceAtLeast(0f)
                        ptVz[i] *= (1f - dt * 1.4f).coerceAtLeast(0f)
                    }
                    5 -> ptVy[i] -= 11.5f * dt // ice crystal shards
                    6, 7 -> { // lightning streak & expanding shock ring
                        ptVx[i] *= (1f - dt * 2.5f).coerceAtLeast(0f)
                        ptVz[i] *= (1f - dt * 2.5f).coerceAtLeast(0f)
                    }
                    8 -> { // fiery rising ember cinder
                        ptVy[i] += 1.45f * dt
                        val convection = sin(ptLife[i] * 18f + i * 2.3f) * 2.4f * dt
                        ptVx[i] += convection
                        ptVz[i] += cos(ptLife[i] * 18f + i * 2.3f) * 2.4f * dt
                        ptVx[i] *= (1f - dt * 1.1f).coerceAtLeast(0f)
                        ptVz[i] *= (1f - dt * 1.1f).coerceAtLeast(0f)
                    }
                    else -> ptVy[i] -= 7.8f * dt
                }
                val kind = ptKind[i].toInt()
                if (kind in 1..3) {
                    val floorY = ArenaLayout.groundHeightAt(ptX[i], ptZ[i]) + 0.06f
                    if (ptY[i] < floorY && ptVy[i] < 0f) {
                        ptY[i] = floorY
                        val bounce = if (kind == 1) -0.18f else -0.34f
                        ptVy[i] *= bounce
                        ptVx[i] *= 0.56f
                        ptVz[i] *= 0.56f
                    }
                }
            }
        }
    }

    private fun seedAmbientAsh() {
        for (i in 0 until 96) {
            respawnAmbientAsh(i)
        }
    }

    private fun respawnAmbientAsh(i: Int) {
        ptActive[i] = true
        val a = randFloat() * 6.28318f
        val r = sqrt(randFloat()) * 40f
        ptX[i] = cos(a) * r
        ptY[i] = 0.20f + randFloat() * 4.2f
        ptZ[i] = sin(a) * r
        ptVx[i] = (randFloat() - 0.5f) * 0.65f
        ptVy[i] = 0.08f + randFloat() * 0.24f
        ptVz[i] = (randFloat() - 0.5f) * 0.65f
        ptMaxLife[i] = 4.5f + randFloat() * 5.5f
        ptLife[i] = ptMaxLife[i]
        ptSize[i] = 0.035f + randFloat() * 0.065f
        if (i % 5 == 0) {
            // Faint dying ash cinder near the floor
            ptR[i] = 0.42f; ptG[i] = 0.14f; ptB[i] = 0.09f
        } else {
            // Cold catacomb dust mote
            val shade = 0.24f + randFloat() * 0.14f
            ptR[i] = shade; ptG[i] = shade * 1.06f; ptB[i] = shade * 1.18f
        }
    }

    private fun spawnBurst(x: Float, y: Float, z: Float, count: Int, r: Float, g: Float, b: Float, speed: Float) {
        val cap = settings.quality.maxParticles
        for (n in 0 until count) {
            val slot = 96 + (ptCursor % (cap - 96).coerceAtLeast(32))
            ptCursor++
            ptActive[slot] = true
            ptKind[slot] = 0
            ptX[slot] = x; ptY[slot] = y; ptZ[slot] = z
            ptVx[slot] = (randFloat() - 0.5f) * speed * 2f
            ptVy[slot] = (randFloat() * 0.9f + 0.15f) * speed
            ptVz[slot] = (randFloat() - 0.5f) * speed * 2f
            ptMaxLife[slot] = 0.35f + randFloat() * 0.48f
            ptLife[slot] = ptMaxLife[slot]
            ptSize[slot] = 0.10f + randFloat() * 0.15f
            ptR[slot] = r; ptG[slot] = g; ptB[slot] = b
        }
    }

    fun spawnComboEmberBurst(x: Float, y: Float, z: Float, combo: Int, multiplier: Float, isCrit: Boolean) {
        val cap = settings.quality.maxParticles
        val count = (if (isCrit) 6 else 4) + (combo / 4).coerceAtMost(16)
        val speed = 3.2f + (multiplier - 1f) * 4.2f
        val (cr, cg, cb) = when {
            combo >= 35 -> Triple(3.0f, 1.6f, 0.45f)
            combo >= 20 -> Triple(2.9f, 1.2f, 0.25f)
            combo >= 10 -> Triple(2.7f, 1.35f, 0.30f)
            combo >= 5 -> Triple(2.4f, 1.15f, 0.22f)
            else -> Triple(1.95f, 0.85f, 0.20f)
        }
        for (n in 0 until count) {
            val slot = 96 + (ptCursor % (cap - 96).coerceAtLeast(32))
            ptCursor++
            ptActive[slot] = true
            ptKind[slot] = 8 // fiery rising ember cinder
            ptX[slot] = x + (randFloat() - 0.5f) * 0.35f
            ptY[slot] = y + (randFloat() - 0.5f) * 0.35f
            ptZ[slot] = z + (randFloat() - 0.5f) * 0.35f
            ptVx[slot] = (randFloat() - 0.5f) * speed * 1.6f
            ptVy[slot] = (randFloat() * 0.75f + 0.35f) * speed
            ptVz[slot] = (randFloat() - 0.5f) * speed * 1.6f
            ptMaxLife[slot] = 0.45f + randFloat() * 0.55f
            ptLife[slot] = ptMaxLife[slot]
            ptSize[slot] = 0.08f + randFloat() * (0.12f + (multiplier - 1f) * 0.10f)
            val jitter = 0.85f + randFloat() * 0.3f
            ptR[slot] = cr * jitter
            ptG[slot] = cg * jitter
            ptB[slot] = cb * jitter
        }
    }

    internal fun registerComboHit(hitX: Float, hitY: Float, hitZ: Float, isCrit: Boolean): Float {
        comboHits++
        maxCombo = max(maxCombo, comboHits)
        comboTimer = COMBO_WINDOW_BASE
        val mult = comboDamageMultiplier()
        spawnComboEmberBurst(hitX, hitY, hitZ, comboHits, mult, isCrit)
        val isMilestone = comboHits in listOf(5, 10, 20, 35, 50, 75, 100)
        if (isMilestone && comboHits > lastComboMilestone) {
            lastComboMilestone = comboHits
            val title = comboTierTitle(comboHits)
            val bonusPct = ((mult - 1f) * 100).toInt()
            showSubtitle("KOMBO ×$comboHits · $title (+${bonusPct}% OBR!)", 1.5f)
            audio.playGem(comboHits, stereoPan(hitX, hitZ))
            triggerWeaponImpact(
                hitX, hitY, hitZ,
                strength = (0.65f + (mult - 1f) * 0.45f).coerceAtMost(1.35f),
                r = 2.4f, g = 1.2f, b = 0.3f
            )
            bloodEmber = min(1f, bloodEmber + 0.08f)
        }
        return mult
    }

    internal fun spawnShadowSmokeBurst(x: Float, y: Float, z: Float, count: Int = 16) {
        val cap = settings.quality.maxParticles
        for (n in 0 until count) {
            val slot = 96 + (ptCursor % (cap - 96).coerceAtLeast(32))
            ptCursor++
            ptActive[slot] = true
            ptKind[slot] = 0
            ptX[slot] = x + (randFloat() - 0.5f) * 0.45f
            ptY[slot] = y + (randFloat() - 0.3f) * 0.55f
            ptZ[slot] = z + (randFloat() - 0.5f) * 0.45f
            ptVx[slot] = (randFloat() - 0.5f) * 2.4f
            ptVy[slot] = 0.8f + randFloat() * 2.2f
            ptVz[slot] = (randFloat() - 0.5f) * 2.4f
            ptMaxLife[slot] = 0.45f + randFloat() * 0.42f
            ptLife[slot] = ptMaxLife[slot]
            ptSize[slot] = 0.16f + randFloat() * 0.22f
            if (n % 2 == 0) {
                ptR[slot] = 0.05f; ptG[slot] = 0.02f; ptB[slot] = 0.09f
            } else {
                ptR[slot] = 0.09f; ptG[slot] = 0.01f; ptB[slot] = 0.04f
            }
        }
    }

    internal fun spawnDebrisBurst(x: Float, y: Float, z: Float, count: Int, kind: Int, speed: Float) {
        val cap = settings.quality.maxParticles
        for (n in 0 until count) {
            val slot = 96 + (ptCursor % (cap - 96).coerceAtLeast(32))
            ptCursor++
            ptActive[slot] = true
            ptKind[slot] = kind.toByte()
            ptX[slot] = x + (randFloat() - 0.5f) * 0.35f
            ptY[slot] = y + (randFloat() - 0.3f) * 0.45f
            ptZ[slot] = z + (randFloat() - 0.5f) * 0.35f
            val spread = if (kind == 4) speed * 0.7f else speed * 1.65f
            ptVx[slot] = (randFloat() - 0.5f) * spread
            ptVy[slot] = when (kind) {
                4 -> 1.1f + randFloat() * 1.8f
                2, 3 -> (randFloat() * 0.95f + 0.35f) * speed * 0.95f
                else -> (randFloat() * 0.75f + 0.25f) * speed * 0.85f
            }
            ptVz[slot] = (randFloat() - 0.5f) * spread
            ptMaxLife[slot] = when (kind) {
                2, 3 -> 1.05f + randFloat() * 0.95f
                4 -> 0.95f + randFloat() * 0.85f
                else -> 0.60f + randFloat() * 0.55f
            }
            ptLife[slot] = ptMaxLife[slot]
            when (kind) {
                1 -> { // coagulated dark blood droplet
                    ptSize[slot] = 0.09f + randFloat() * 0.11f
                    ptR[slot] = 0.46f + randFloat() * 0.18f
                    ptG[slot] = 0.04f + randFloat() * 0.03f
                    ptB[slot] = 0.04f + randFloat() * 0.03f
                }
                2 -> { // weathered bone shard
                    ptSize[slot] = 0.12f + randFloat() * 0.16f
                    ptR[slot] = 0.74f + randFloat() * 0.14f
                    ptG[slot] = 0.68f + randFloat() * 0.12f
                    ptB[slot] = 0.54f + randFloat() * 0.10f
                }
                3 -> { // rusted iron flake
                    ptSize[slot] = 0.11f + randFloat() * 0.14f
                    ptR[slot] = 0.34f + randFloat() * 0.14f
                    ptG[slot] = 0.16f + randFloat() * 0.08f
                    ptB[slot] = 0.11f + randFloat() * 0.06f
                }
                else -> { // dark ash puff
                    ptSize[slot] = 0.22f + randFloat() * 0.26f
                    ptR[slot] = 0.12f; ptG[slot] = 0.11f; ptB[slot] = 0.12f
                }
            }
        }
    }

    private fun spawnProjectile(
        friendly: Boolean, x: Float, y: Float, z: Float,
        vx: Float, vy: Float, vz: Float, dmg: Float,
        pierce: Int, radius: Float, life: Float,
        cr: Float, cg: Float, cb: Float,
        homing: Boolean = false, explosiveRadius: Float = 0f,
        visualKind: Int = 0, hitStyle: Int = 0,
        gravity: Float = 0f, bounce: Int = 0,
        boomerang: Float = 0f, hazardType: Int = 0,
        slowSeconds: Float = 0f
    ) {
        for (i in 0 until MAX_PROJ) {
            if (!pActive[i]) {
                pActive[i] = true
                pFriendly[i] = friendly
                pHoming[i] = homing
                pExplosive[i] = explosiveRadius
                pX[i] = x; pY[i] = y; pZ[i] = z
                pVx[i] = vx; pVy[i] = vy; pVz[i] = vz
                pDmg[i] = dmg; pPierce[i] = pierce
                pRadius[i] = radius; pLife[i] = life
                pColorR[i] = cr; pColorG[i] = cg; pColorB[i] = cb
                pLastHit[i] = -1
                pVisualKind[i] = visualKind
                pHitStyle[i] = hitStyle
                pGravity[i] = gravity
                pBounce[i] = bounce
                pBoomerang[i] = boomerang
                pHazardType[i] = hazardType
                pSlowSeconds[i] = slowSeconds
                return
            }
        }
    }

    internal fun spawnHitEffects(x: Float, y: Float, z: Float, hitStyle: Int, isCrit: Boolean) {
        val cap = settings.quality.maxParticles
        val countScale = if (isCrit) 1.5f else 1f
        fun emit(kind: Int, n: Int, r: Float, g: Float, b: Float, spd: Float, sizeMin: Float, sizeSpan: Float, life: Float) {
            repeat(n) {
                val slot = 96 + (ptCursor % (cap - 96).coerceAtLeast(32))
                ptCursor++
                ptActive[slot] = true
                ptKind[slot] = kind.toByte()
                ptX[slot] = x; ptY[slot] = y; ptZ[slot] = z
                if (kind == 7) {
                    ptVx[slot] = 0f; ptVy[slot] = 0f; ptVz[slot] = 0f
                } else {
                    ptVx[slot] = (randFloat() - 0.5f) * spd * 2f
                    ptVy[slot] = (randFloat() * 0.85f + 0.12f) * spd
                    ptVz[slot] = (randFloat() - 0.5f) * spd * 2f
                }
                ptMaxLife[slot] = life
                ptLife[slot] = life
                ptSize[slot] = sizeMin + randFloat() * sizeSpan
                ptR[slot] = r; ptG[slot] = g; ptB[slot] = b
            }
        }
        when (hitStyle) {
            1 -> { // Blood burst + heavy crimson ring
                emit(1, (6 * countScale).toInt(), 0.72f, 0.06f, 0.08f, 7.5f, 0.11f, 0.12f, 0.58f)
                if (isCrit) emit(7, 1, 2.2f, 0.24f, 0.35f, 0f, 1.3f, 0.2f, 0.32f)
            }
            2 -> { // Frost splinters + cyan mist ring
                emit(5, (7 * countScale).toInt(), 0.68f, 2.25f, 2.45f, 7.8f, 0.14f, 0.14f, 0.64f)
                emit(7, 1, 0.48f, 1.95f, 2.35f, 0f, 1.15f, 0.25f, 0.34f)
            }
            3 -> { // Lightning arcs + sparks
                emit(6, (6 * countScale).toInt(), 0.45f, 2.05f, 2.55f, 12.5f, 0.14f, 0.15f, 0.26f)
                emit(0, 3, 1.85f, 2.35f, 2.55f, 8.5f, 0.09f, 0.08f, 0.30f)
            }
            4 -> { // Void pulse ring + dark ash
                emit(7, 1, 1.75f, 0.45f, 2.45f, 0f, 1.45f, 0.25f, 0.36f)
                emit(4, (4 * countScale).toInt(), 0.24f, 0.08f, 0.38f, 4.2f, 0.22f, 0.18f, 0.62f)
            }
            5 -> { // Iron armor-shatter sparks + metal flakes + ring
                emit(3, (6 * countScale).toInt(), 0.72f, 0.42f, 0.22f, 8.8f, 0.12f, 0.13f, 0.68f)
                emit(0, 5, 2.4f, 1.55f, 0.55f, 10.2f, 0.10f, 0.10f, 0.34f)
                if (isCrit) emit(7, 1, 2.45f, 1.35f, 0.38f, 0f, 1.6f, 0.2f, 0.30f)
            }
            6 -> { // Prism gold-amethyst scatter
                emit(6, (5 * countScale).toInt(), 2.45f, 1.95f, 0.55f, 10.5f, 0.12f, 0.12f, 0.32f)
                emit(7, 1, 2.35f, 1.85f, 0.65f, 0f, 1.15f, 0.2f, 0.28f)
            }
            else -> { // Classic fiery ember detonation
                emit(0, (5 * countScale).toInt(), 2.35f, 1.25f, 0.32f, 7.6f, 0.11f, 0.11f, 0.42f)
            }
        }
    }

    internal fun triggerGuardBreak(idx: Int, bonusDmg: Float) {
        if (idx !in 0 until MAX_ENEMIES || !eActive[idx] || eDissolve[idx] > 0f) return
        val wasBroken = eStunTimer[idx] > 1.0f
        eStunTimer[idx] = max(eStunTimer[idx], 2.4f)
        eTelegraph[idx] = 0f
        eStatus[idx] = eStatus[idx] or StatusFlags.STUNNED.bit
        val phalanxMult = 1f + bestiaryTier(EnemyKind.IRON_PHALANX) * 0.15f
        val perkMult = (if (shieldBreakerPerk) 1.5f else 1f) * (if (synIronBreaker) 1.45f else 1f)
        val totalDmg = bonusDmg * phalanxMult * perkMult
        if (!wasBroken) {
            altFireCharge = min(1f, altFireCharge + if (synIronBreaker) 0.25f else 0.12f)
            adjustSanity(4f)
            audio.playParry()
        }
        spawnHitEffects(eX[idx], eY[idx], eZ[idx], hitStyle = 5, isCrit = true)
        triggerRipple(eX[idx], eZ[idx], 2.35f, 1.45f, 0.42f, 1.15f)
        if (hasArtifact(Artifact.CRYO_RELIQUARY)) {
            spawnHitEffects(eX[idx], eY[idx], eZ[idx], hitStyle = 2, isCrit = true)
            for (j in 0 until MAX_ENEMIES) {
                if (!eActive[j] || eDissolve[j] > 0f) continue
                if (hypot(eX[j] - eX[idx], eZ[j] - eZ[idx]) < 7.2f) {
                    eSlowTimer[j] = max(eSlowTimer[j], 3.4f)
                    eStatus[j] = eStatus[j] or StatusFlags.SLOWED.bit
                }
            }
        }
        if (synIronBreaker) {
            for (j in 0 until MAX_ENEMIES) {
                if (j == idx || !eActive[j] || eDissolve[j] > 0f) continue
                if (hypot(eX[j] - eX[idx], eZ[j] - eZ[idx]) < 6.5f) {
                    damageEnemy(j, totalDmg * 0.85f, isCrit = true)
                }
            }
        }
        damageEnemy(idx, totalDmg, isCrit = true)
        if (!wasBroken && eDissolve[idx] == 0f) {
            showSubtitle("PRZEŁAMANIE!", 1.2f)
        }
    }

    internal fun spawnHazard(x: Float, z: Float, radius: Float, duration: Float, type: Int) {
        var slot = -1
        for (i in 0 until MAX_HAZARDS) {
            if (!hActive[i]) { slot = i; break }
        }
        if (slot == -1) slot = nextEliteRandInt(MAX_HAZARDS)
        hActive[slot] = true
        hX[slot] = x
        hZ[slot] = z
        hRadius[slot] = radius
        hTimer[slot] = duration
        hAngle[slot] = randFloat() * 6.28f
        hType[slot] = type
    }

    private fun updateHazards(dt: Float) {
        for (i in 0 until MAX_HAZARDS) {
            if (!hActive[i]) continue
            hTimer[i] -= dt
            if (hTimer[i] <= 0f) {
                hActive[i] = false
                continue
            }
            if (hypot(px - hX[i], pz - hZ[i]) < hRadius[i] && py < ArenaLayout.groundHeightAt(hX[i], hZ[i]) + 0.9f) {
                if (dashTimer <= 0f) {
                    hurtPlayer(hX[i], hZ[i], heavy = false)
                }
            }
        }
    }

    internal fun spawnArenaUrns(resetAll: Boolean) {
        val spots = listOf(
            -21f to -8f,
            21f to -8f,
            -13f to 22f,
            13f to 22f,
            -25f to 4f,
            25f to 4f
        )
        var spawnedOnWave = 0
        for (u in 0 until min(MAX_URNS, spots.size)) {
            if (!resetAll && urnActive[u]) continue
            if (!resetAll && spawnedOnWave >= 2) break
            val (rawX, rawZ) = spots[u]
            val (ux, uz) = resolvePointOutOfCover(rawX, 0f, rawZ, 0.9f)
            urnActive[u] = true
            urnX[u] = ux
            urnZ[u] = uz
            urnY[u] = ArenaLayout.groundHeightAt(ux, uz)
            urnMaxHp[u] = 40f
            urnHp[u] = 40f
            urnHitFlash[u] = 0f
            spawnedOnWave++
        }
    }

    private fun updateUrns(dt: Float) {
        for (u in 0 until MAX_URNS) {
            if (urnHitFlash[u] > 0f) urnHitFlash[u] = max(0f, urnHitFlash[u] - dt * 5f)
        }
    }

    internal fun damageUrn(idx: Int, dmg: Float) {
        if (idx !in 0 until MAX_URNS || !urnActive[idx]) return
        urnHp[idx] -= dmg
        urnHitFlash[idx] = 1f
        hitMarker = max(hitMarker, 0.55f)
        spawnDebrisBurst(urnX[idx], urnY[idx] + 0.8f, urnZ[idx], 4, kind = 3, speed = 5.2f)
        if (urnHp[idx] <= 0f) {
            urnActive[idx] = false
            val sealActive = hasArtifact(Artifact.BLOOD_URN_SEAL)
            val miteBonus = 1f + bestiaryTier(EnemyKind.CINDER_MITE) * 0.06f
            val baseRad = 8.2f * miteBonus * (if (sealActive) 1.4f else 1f)
            val blastDmg = (92f + wave * 18f) * dmgMult * (if (sealActive) 1.4f else 1f) * (if (synUrnPyromancy) 2f else 1f)
            triggerRipple(urnX[idx], urnZ[idx], 2.25f, 0.35f, 0.25f, 1.45f)
            spawnDecal(urnX[idx], urnZ[idx], 3.2f, 1f)
            spawnHitEffects(urnX[idx], urnY[idx] + 0.9f, urnZ[idx], hitStyle = 1, isCrit = true)
            spawnHitEffects(urnX[idx], urnY[idx] + 0.9f, urnZ[idx], hitStyle = 0, isCrit = true)
            audio.playEnemyDeath(stereoPan(urnX[idx], urnZ[idx]), true)
            for (e in 0 until MAX_ENEMIES) {
                if (!eActive[e] || eDissolve[e] > 0f) continue
                if (hypot(eX[e] - urnX[idx], eZ[e] - urnZ[idx]) <= baseRad) {
                    if (synUrnPyromancy) {
                        eMarkTimer[e] = max(eMarkTimer[e], 4.5f)
                        eStatus[e] = eStatus[e] or StatusFlags.MARKED.bit
                    }
                    damageEnemy(e, blastDmg, isCrit = true)
                }
            }
            adjustSanity(if (sealActive) 14f else 6f)
            if (synUrnPyromancy) ultCharge = min(1f, ultCharge + 0.10f)
            spawnGem(urnX[idx], urnY[idx] + 0.8f, urnZ[idx], 99)
            showSubtitle("URNA KRWI ROZBITA!", 1.35f)
        }
    }

    private fun spawnGem(x: Float, y: Float, z: Float, value: Int) {
        for (i in 0 until MAX_GEMS) {
            if (!gActive[i]) {
                gActive[i] = true
                gX[i] = x; gY[i] = y; gZ[i] = z
                gVy[i] = 4.4f
                gLife[i] = 16f
                gValue[i] = value
                gPhase[i] = randFloat() * 6.28f
                return
            }
        }
    }

    private fun triggerRipple(x: Float, z: Float, r: Float, g: Float, b: Float, strength: Float) {
        val idx = ripCursor % MAX_RIPPLES
        ripCursor++
        ripX[idx] = x; ripZ[idx] = z
        ripRadius[idx] = 0.5f
        ripStrength[idx] = strength
        ripColorR[idx] = r; ripColorG[idx] = g; ripColorB[idx] = b
    }

    private fun spawnDecal(x: Float, z: Float, radius: Float, kind: Float) {
        val idx = decCursor % MAX_DECALS
        decCursor++
        decX[idx] = x; decZ[idx] = z
        decRadius[idx] = radius
        decAlpha[idx] = 0.9f
        decKind[idx] = kind
    }

    private fun showSubtitle(text: String, duration: Float) {
        subtitleText = text
        subtitleTimer = duration
    }

    private fun rollWaveContract(wave: Int) {
        contractKind = (wave - 1 + nextEliteRandInt(3)) % 3
        contractProgress = 0
        contractDone = false
        contractTarget = when (contractKind) {
            0 -> (5 + wave * 2).coerceAtMost(20)
            1 -> (4 + wave).coerceAtMost(14)
            else -> (2 + wave / 3).coerceAtMost(5)
        }
    }

    private fun contractLabel(): String = when (contractKind) {
        0 -> "KONTRAKT: ZABIJ $contractProgress/$contractTarget"
        1 -> "KONTRAKT: KRYTY $contractProgress/$contractTarget"
        else -> "KONTRAKT: ALT/DZWON $contractProgress/$contractTarget"
    }

    private fun advanceContract(kind: Int, amount: Int) {
        if (contractDone || contractKind != kind) return
        contractProgress = min(contractTarget, contractProgress + amount)
        if (contractProgress >= contractTarget) {
            contractDone = true
            contractsCompleted++
            contractShardsBonus += 12
            if (shield < maxShield) {
                shield = min(maxShield, shield + 1f)
                showSubtitle("KONTRAKT UKOŃCZONY! +12 ✦ · +1 TARCZA", 2.1f)
            } else {
                ultCharge = min(1f, ultCharge + 0.30f)
                showSubtitle("KONTRAKT UKOŃCZONY! +12 ✦ · +30% ULT", 2.1f)
            }
            xp += 4.0f
            audio.playUpgrade()
            narrate("Kontrakt fali wypełniony. Odbierz łup popiołu.", urgent = false)
        }
    }

    private fun resetPools() {
        eActive.fill(false)
        eMovePhase.fill(0f)
        eAttackRecoil.fill(0f)
        pActive.fill(false)
        gActive.fill(false)
        relActive.fill(false)
        dnActive.fill(false)
        ripStrength.fill(0f)
        decAlpha.fill(0f)
        hActive.fill(false)
        totemActive.fill(false)
        urnActive.fill(false)
        phActive.fill(false)
        activePhantomCount = 0
        worldEventLabel = ""
        worldEventProgress = 0f
        activeEnemyCount = 0
        activeBossSlot = -1
        activeMiniBossSlot = -1
        for (i in 96 until MAX_PARTICLES) ptActive[i] = false
    }

    private fun hasAutoFireTarget(): Boolean {
        val fwdX = -sin(yaw) * cos(pitch)
        val fwdY = sin(pitch)
        val fwdZ = -cos(yaw) * cos(pitch)
        val minDot = if (settings.simpleMobileControls) 0.64f else 0.78f
        val maxRange = if (settings.simpleMobileControls) 35f else 30f
        for (i in 0 until MAX_ENEMIES) {
            if (!eActive[i] || eDissolve[i] > 0f) continue
            val dx = eX[i] - camX
            val dy = eY[i] - camY
            val dz = eZ[i] - camZ
            val dist = sqrt(dx * dx + dy * dy + dz * dz)
            if (dist < (if (settings.simpleMobileControls) 9.5f else 7.5f)) return true
            if (dist <= maxRange && dist > 0.01f) {
                val dot = (dx * fwdX + dy * fwdY + dz * fwdZ) / dist
                if (dot >= minDot) return true
            }
        }
        return false
    }

    private fun triggerAirSlam(cx: Float, cz: Float) {
        triggerRipple(cx, cz, 1.8f, 0.72f, 0.22f, 1.4f)
        spawnDecal(cx, cz, 4.2f, 1f)
        spawnBurst(cx, 0.6f, cz, 26, 2.0f, 0.85f, 0.25f, 10f)
        shakeMag = max(shakeMag, 0.72f)
        chromaticAberration = max(chromaticAberration, 0.42f)
        shockwaveDistort = max(shockwaveDistort, 0.55f)
        audio.playEnemyDeath(0f, true)
        val slamMult = 1f + bestiaryTier(EnemyKind.MATRIARCH) * 0.06f
        for (i in 0 until MAX_ENEMIES) {
            if (!eActive[i] || eDissolve[i] > 0f) continue
            val dx = eX[i] - cx
            val dz = eZ[i] - cz
            val d = hypot(dx, dz)
            if (d < 7.5f) {
                damageEnemy(i, 38f * dmgMult * slamMult, isCrit = true)
                eStunTimer[i] = max(eStunTimer[i], 0.9f)
                if (d > 0.05f && eKind[i] != EnemyKind.ARCHON.id) {
                    eVx[i] += (dx / d) * 14f
                    eVz[i] += (dz / d) * 14f
                }
            }
        }
    }

    private fun spawnRandomRelic() {
        for (i in 0 until MAX_RELICS) {
            if (!relActive[i]) {
                val a = randFloat() * (PI.toFloat() * 2f)
                val r = 6f + randFloat() * 12f
                relActive[i] = true
                relX[i] = cos(a) * r
                relZ[i] = sin(a) * r
                relKind[i] = nextEliteRandInt(3)
                relLife[i] = 16f
                spawnBurst(relX[i], 1.2f, relZ[i], 10, 2.2f, 1.5f, 0.4f, 5.5f)
                return
            }
        }
    }

    private fun updateRelics(dt: Float) {
        for (i in 0 until MAX_RELICS) {
            if (!relActive[i]) continue
            relLife[i] -= dt
            if (relLife[i] <= 0f) {
                relActive[i] = false
                continue
            }
            if (hypot(px - relX[i], pz - relZ[i]) < 2.2f) {
                val kind = relKind[i]
                relActive[i] = false
                audio.playUpgrade()
                when (kind) {
                    0 -> {
                        frenzyTimer = 6.5f
                        speedPulse = 1f
                        triggerRipple(relX[i], relZ[i], 2.1f, 1.15f, 0.22f, 1.2f)
                        showSubtitle("RELIKWIA FURII: +45% TEMPA OGNIA", 2.0f)
                    }
                    1 -> {
                        shield = min(maxShield, shield + 1f)
                        ultCharge = min(1f, ultCharge + 0.25f)
                        triggerRipple(relX[i], relZ[i], 2.2f, 0.22f, 0.28f, 1.2f)
                        showSubtitle("RELIKWIA KRWI: +1 TARCZA · +25% ULT", 2.0f)
                    }
                    else -> {
                        bellCharge = 1f
                        altFireCharge = 1f
                        dashCooldown = 0f
                        triggerRipple(relX[i], relZ[i], 0.28f, 1.85f, 2.2f, 1.2f)
                        showSubtitle("RELIKWIA BURZY: GOTOWE ZDOLNOŚCI", 2.0f)
                    }
                }
            }
        }
    }

    fun shouldPublishSnapshot(): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastSnapshotMs >= 42L) {
            lastSnapshotMs = now
            return true
        }
        return false
    }

    private fun computeRadarBlips(): List<RadarBlipHud> {
        if (mode != GameMode.PLAYING) return emptyList()
        val maxRange = ArenaLayout.ARENA_RADIUS
        val fwdX = -sin(yaw)
        val fwdZ = -cos(yaw)
        val rightX = cos(yaw)
        val rightZ = -sin(yaw)
        val candidates = ArrayList<Pair<Float, RadarBlipHud>>(18)
        for (t in 0 until MAX_TOTEMS) {
            if (!totemActive[t]) continue
            val dx = totemX[t] - px
            val dz = totemZ[t] - pz
            val dist = hypot(dx, dz)
            val relAngle = atan2(dx * rightX + dz * rightZ, dx * fwdX + dz * fwdZ)
            candidates.add(
                -1f to RadarBlipHud(relAngle, (dist / maxRange).coerceIn(0.08f, 1f), true, totemX[t], totemZ[t], kindCode = 2)
            )
        }
        if (shrineActive) {
            val dx = shrineX - px
            val dz = shrineZ - pz
            val dist = hypot(dx, dz)
            val relAngle = atan2(dx * rightX + dz * rightZ, dx * fwdX + dz * fwdZ)
            candidates.add(
                -0.5f to RadarBlipHud(relAngle, (dist / maxRange).coerceIn(0.08f, 1f), true, shrineX, shrineZ, kindCode = 3)
            )
        }
        for (i in 0 until MAX_ENEMIES) {
            if (!eActive[i] || eDissolve[i] > 0f) continue
            val dx = eX[i] - px
            val dz = eZ[i] - pz
            val dist = hypot(dx, dz)
            if (dist < 0.4f) continue
            val fwdDot = dx * fwdX + dz * fwdZ
            val rightDot = dx * rightX + dz * rightZ
            val relAngle = atan2(rightDot, fwdDot)
            val kindObj = EnemyKind.entries.getOrElse(eKind[i]) { EnemyKind.SQUID }
            val isPriority = eElite[i] != 0 || kindObj.isBoss || kindObj.isMiniBoss
            candidates.add(
                dist to RadarBlipHud(
                    relAngle,
                    (dist / maxRange).coerceIn(0.10f, 1f),
                    isPriority,
                    eX[i],
                    eZ[i],
                    kindCode = if (isPriority) 1 else 0
                )
            )
        }
        if (candidates.isEmpty()) return emptyList()
        candidates.sortBy { it.first }
        return candidates.take(16).map { it.second }
    }

    fun buildSnapshot(
        fpsEstimate: Int,
        hdrActive: Boolean,
        damageNumbers: List<DamageNumberHud> = emptyList(),
        enemyMarkers: List<EnemyMarkerHud> = emptyList()
    ): HudSnapshot {
        val bIdx = activeBossSlot
        val bValid = bIdx in 0 until MAX_ENEMIES && eActive[bIdx] && eDissolve[bIdx] <= 0f
        val bKind = if (bValid) EnemyKind.entries.getOrElse(eKind[bIdx]) { EnemyKind.ARCHON } else null
        val mbIdx = activeMiniBossSlot
        val mbValid = mbIdx in 0 until MAX_ENEMIES && eActive[mbIdx] && eDissolve[mbIdx] <= 0f
        val mbKind = if (mbValid) EnemyKind.entries.getOrElse(eKind[mbIdx]) { EnemyKind.HERALD } else null
        val cutSpec = if (mode == GameMode.CUTSCENE_BOSS) bossCutsceneKind?.bossIntroSpec() else null
        val cutDur = if (mode == GameMode.CUTSCENE_BOSS) bossCutsceneDuration.coerceAtLeast(0.5f) else INTRO_CUTSCENE_DURATION
        val activeWep = settings.effectiveWeapon()

        val shrinePromptText = if (shrineActive && hypot(px - shrineX, pz - shrineZ) < 7.2f) {
            when (shrineKind) {
                0 -> "ZBLIŻ SIĘ DO RELIKWIARZA ARTEFAKTU"
                1 -> "KRWAWY OŁTARZ: −1 TARCZA ZA +25% OBR."
                else -> "SANKTUARIUM: WEJDŹ ABY ODNOWIĆ SIŁY"
            }
        } else ""

        val pc = settings.selectedClass
        val effDmgMult = effectiveDamageMult()
        val overdriveMult = 1f + (runWeaponLevel - 1) * 0.08f
        val ultRoF = if (ultActiveTimer > 0f) 1.48f else 1f
        val frenzyRoF = if (frenzyTimer > 0f) 1.45f else 1f
        val pylonRoF = if (pylonBoostActive) 1.28f else 1f
        val emberRoF = 1f + bloodEmber * 0.22f
        val tempoRoF = 1f + (tempoMultiplier - 1f) * 0.25f
        val leechRoF = 1f + bestiaryTier(EnemyKind.LEECH) * 0.04f
        val shotsPerSec = (fireRateMult * ultRoF * frenzyRoF * pylonRoF * emberRoF * tempoRoF * leechRoF) / activeWep.fireRate
        val effCritChance = critChance.coerceIn(0f, 1f)
        val effCritMult = (if (pc == PlayerClass.LANCER) 2.0f else 1.38f) + bestiaryTier(EnemyKind.ORACLE) * 0.05f + critBonusMult
        val effPellets = activeWep.pelletCount + (if (twinBolts) 1 else 0) + (if (ultActiveTimer > 0f) 1 else 0)
        val avgCritFactor = 1f + effCritChance * (effCritMult - 1f)
        val estDps = activeWep.damage * effDmgMult * overdriveMult * (1f + bloodEmber * 0.25f) *
            (if (ultActiveTimer > 0f) 1.38f else 1f) * effPellets * shotsPerSec * avgCritFactor
        val penitentHaste = if (pc == PlayerClass.PENITENT && shield <= 1f) 1.15f else 1f
        val effMoveSpeed = pc.moveSpeed * moveMult * penitentHaste *
            (1f + (tempoMultiplier - 1f) * 0.25f) *
            (if (ultActiveTimer > 0f) 1.25f else 1f) *
            (if (frenzyTimer > 0f) 1.20f else 1f)
        val effAltCd = max(1.6f, activeWep.altFireCooldown * altFireCdMult)
        val effMagnetRange = 6.5f + gemMagnetBonus + bloodEmber * 2.8f + (if (pylonBoostActive) 3.5f else 0f)

        val hints = ArrayList<String>(4)
        for (syn in SynergyDef.entries) {
            if (activeSynergies.contains(syn.title)) continue
            val hasA = activeEvolutions.contains(syn.partA) || activePacts.contains(syn.partA)
            val hasB = activeEvolutions.contains(syn.partB) || activePacts.contains(syn.partB)
            if (hasA && !hasB) {
                hints.add("${syn.title}: masz ${syn.partA} + brakuje ${syn.partB}")
            } else if (hasB && !hasA) {
                hints.add("${syn.title}: masz ${syn.partB} + brakuje ${syn.partA}")
            }
            if (hints.size >= 4) break
        }

        return HudSnapshot(
            mode = mode,
            timeSec = runTime,
            wave = wave,
            gems = gems,
            xpProgress = (xp / xpToNext).coerceIn(0f, 1f),
            level = level,
            streak = streak,
            bloodEmber = bloodEmber,
            tempoMultiplier = tempoMultiplier,
            adrenalineActive = adrenalineActive,
            pylonBoostActive = pylonBoostActive,
            jumpsRemaining = jumpsRemaining,
            maxJumps = maxJumps,
            shield = shield,
            maxShield = maxShield,
            ultCharge = ultCharge,
            bellCharge = bellCharge,
            dashCharge = (1f - dashCooldown / dashCooldownBase).coerceIn(0f, 1f),
            altFireCharge = altFireCharge,
            altFireName = activeWep.altFireName,
            activeWeaponName = activeWep.title,
            kills = kills,
            elitesKilled = elitesKilled,
            bossesKilled = bossesKilled,
            enemyCount = activeEnemyCount,
            eliteSeed = eliteSeed,
            hitMarker = hitMarker,
            damageFlash = damageFlash,
            perfectDashFlash = perfectDashFlash,
            parryFlash = parryFlash,
            threatArcAngleRad = threatArcAngle,
            threatArcStrength = if (settings.threatArc) threatArcStrength else 0f,
            bossActive = bValid,
            bossName = if (bValid && bKind != null) "${bKind.title.uppercase()} · FAZA ${eBossPhase[bIdx]}" else "",
            bossHpRatio = if (bValid) (eHp[bIdx] / max(1f, eMaxHp[bIdx])).coerceIn(0f, 1f) else 0f,
            bossPhase = if (bValid) eBossPhase[bIdx] else 1,
            miniBossActive = mbValid && !bValid,
            miniBossName = mbKind?.title?.uppercase() ?: "",
            miniBossHpRatio = if (mbValid) (eHp[mbIdx] / max(1f, eMaxHp[mbIdx])).coerceIn(0f, 1f) else 0f,
            subtitleText = subtitleText,
            subtitleAlpha = (subtitleTimer / 0.5f).coerceIn(0f, 1f),
            narratorLine = narratorBanner,
            narratorAlpha = (narratorBannerTimer / 0.6f).coerceIn(0f, 1f),
            runMutatorBadge = currentMutator.shortBadge,
            shrinePrompt = shrinePromptText,
            contractText = if (contractDone) "KONTRAKT UKOŃCZONY ✓" else contractLabel(),
            contractProgress = if (contractTarget > 0) (contractProgress.toFloat() / contractTarget.toFloat()).coerceIn(0f, 1f) else 0f,
            runWeaponLevel = runWeaponLevel,
            difficultyLabel = settings.difficulty.title,
            rerollsRemaining = rerollsRemaining,
            cutsceneProgress = (cutsceneTimer / cutDur).coerceIn(0f, 1f),
            cutsceneAct = cutsceneAct,
            cutsceneTitle = cutsceneTitle,
            cutsceneSubtitle = cutsceneSubtitle,
            choices = activeChoices,
            result = lastResult,
            activeEvolutions = activeEvolutions.toList(),
            activePacts = activePacts.toList(),
            activeSynergies = activeSynergies.toList(),
            activeArtifacts = activeArtifacts.map { it.title },
            codexKind = codexKind,
            fpsEstimate = fpsEstimate,
            hdrActive = hdrActive,
            autoFireEnabled = settings.autoFire || settings.simpleMobileControls,
            simpleMobileControls = settings.simpleMobileControls,
            frenzyActive = frenzyTimer > 0f,
            className = pc.displayName,
            classPassiveTitle = pc.passiveTitle,
            classPassiveDesc = pc.passiveDesc,
            altFireDesc = activeWep.altFireDesc,
            altFireDescription = activeWep.altFireDesc,
            worldEventLabel = worldEventLabel,
            worldEventProgress = worldEventProgress,
            activeWeaponColorHex = activeWep.colorHex,
            dmgMultEffective = effDmgMult * overdriveMult * comboDamageMultiplier(),
            shotsPerSecEffective = shotsPerSec,
            moveSpeedEffective = effMoveSpeed,
            critChanceEffective = effCritChance,
            critMultEffective = effCritMult,
            pierceTotal = pierceCount,
            altCooldownSec = effAltCd,
            bellCooldownEffectiveSec = bellCooldownSec,
            magnetRangeEffective = effMagnetRange,
            estimatedDps = estDps * comboDamageMultiplier(),
            nearSynergyHints = hints,
            damageNumbers = damageNumbers,
            enemyMarkers = enemyMarkers,
            radarBlips = computeRadarBlips(),
            cutsceneBossKind = bossCutsceneKind,
            cutsceneIsMiniBoss = cutSpec?.isMiniBoss ?: false,
            cutscenePrimaryHex = cutSpec?.primaryHex ?: 0xFFFFCF75,
            cutsceneSecondaryHex = cutSpec?.secondaryHex ?: 0xFFE83340,
            cutsceneDurationSec = cutDur,
            cutsceneClassification = cutsceneClassification,
            zoneName = ArenaLayout.zoneNameAt(px, pz),
            playerWorldX = px,
            playerWorldZ = pz,
            playerYawRad = yaw,
            stageId = activeStage.id,
            stageTitle = if (stageEndless) "OTCHŁAŃ NIESKOŃCZONA" else "${activeStage.codeLabel} · ${activeStage.title}",
            stageActLabel = if (stageEndless) "TRYB PRZETRWANIA" else activeStage.actTitle,
            stageObjectiveText = currentStageObjectiveText(),
            stageProgress = currentStageProgress(),
            stageEndless = stageEndless,
            stageCleared = stageCleared,
            stageStarsEarned = stageStarsEarned,
            stageRewardShards = stageRewardShards,
            tutorialHintText = currentTutorialHint(),
            totemsRemaining = totemsTotalCount - totemsDestroyedCount,
            totemsTotal = totemsTotalCount,
            sanity = sanity,
            madnessIntensity = madnessIntensity,
            psycheResolve = psycheResolve,
            whisperText = whisperText,
            whisperAlpha = (whisperTimer / 0.55f).coerceIn(0f, 1f),
            phantomPulse = phantomPulse,
            activePhantomCount = activePhantomCount,
            bloodVignetteIntensity = bloodVignetteIntensity,
            damageBiasX = damageHitBiasX,
            damageBiasY = damageHitBiasY,
            bloodSplatters = buildBloodSplattersHud(),
            gameModeType = activeModeType,
            activeModifierBadges = activeModifiers.map { it.title },
            compactHud = settings.compactHud,
            bossRushIndex = bossRushIndex,
            bossRushTotal = BossRushCatalog.bosses.size,
            dailyScore = computeDailyScore(),
            comboHits = comboHits,
            comboMultiplier = comboDamageMultiplier(),
            comboTimerNorm = (comboTimer / COMBO_WINDOW_BASE).coerceIn(0f, 1f),
            maxCombo = maxCombo
        )
    }

    private fun computeDailyScore(): Int =
        kills * 12 + elitesKilled * 45 + bossesKilled * 180 + (runTime * 4f).toInt()

    private fun buildBloodSplattersHud(): List<BloodSplatterHud> {
        var list: ArrayList<BloodSplatterHud>? = null
        for (i in 0 until MAX_BLOOD_SPLATTERS) {
            if (!bsActive[i]) continue
            if (list == null) list = ArrayList(8)
            val normLife = (bsLife[i] / max(0.1f, bsMaxLife[i])).coerceIn(0f, 1f)
            val visAlpha = (normLife * 1.15f).coerceIn(0f, 0.94f)
            list.add(
                BloodSplatterHud(
                    xNorm = bsX[i],
                    yNorm = bsY[i],
                    radiusNorm = bsRadius[i],
                    angleRad = bsAngle[i],
                    streakLen = bsStreak[i],
                    alpha = visAlpha,
                    seed = bsSeed[i],
                    isMadnessTint = bsMadness[i]
                )
            )
        }
        return list ?: emptyList()
    }

    private fun resolveCoverCollision(radius: Float, cy: Float = 0f): Pair<Float, Float> =
        resolvePointOutOfCover(px, cy, pz, radius)

    private fun resolvePointOutOfCover(cx: Float, cz: Float, radius: Float): Pair<Float, Float> =
        resolvePointOutOfCover(cx, 0f, cz, radius)

    private fun resolvePointOutOfCover(cx: Float, cy: Float, cz: Float, radius: Float): Pair<Float, Float> {
        var rx = cx
        var rz = cz
        for (o in ArenaLayout.obstacles) {
            val baseH = ArenaLayout.groundHeightAt(o.x, o.z)
            if (cy >= baseH + o.height - 0.28f) continue
            if (o.isCircle) {
                val dx = rx - o.x
                val dz = rz - o.z
                val minD = o.radius + radius
                val dSq = dx * dx + dz * dz
                if (dSq < minD * minD) {
                    val d = sqrt(dSq).coerceAtLeast(0.001f)
                    rx = o.x + (dx / d) * minD
                    rz = o.z + (dz / d) * minD
                }
            } else {
                val minX = o.x - (o.halfW + radius)
                val maxX = o.x + (o.halfW + radius)
                val minZ = o.z - (o.halfD + radius)
                val maxZ = o.z + (o.halfD + radius)
                if (rx > minX && rx < maxX && rz > minZ && rz < maxZ) {
                    val pushL = rx - minX
                    val pushR = maxX - rx
                    val pushT = rz - minZ
                    val pushB = maxZ - rz
                    val m = minOf(pushL, pushR, pushT, pushB)
                    when (m) {
                        pushL -> rx = minX
                        pushR -> rx = maxX
                        pushT -> rz = minZ
                        else -> rz = maxZ
                    }
                }
            }
        }
        return rx to rz
    }

    internal fun spawnStageTotems(count: Int) {
        val spots = ArenaLayout.totemSpawnSpots
        val n = count.coerceIn(0, min(MAX_TOTEMS, spots.size))
        totemsTotalCount = n
        totemsDestroyedCount = 0
        val hp = 210f * activeStage.hpScale * settings.difficulty.enemyHpMult
        for (i in 0 until MAX_TOTEMS) {
            if (i < n) {
                val (tx, tz) = spots[i]
                totemActive[i] = true
                totemX[i] = tx
                totemZ[i] = tz
                totemY[i] = ArenaLayout.groundHeightAt(tx, tz)
                totemMaxHp[i] = hp
                totemHp[i] = hp
                totemHitFlash[i] = 0f
            } else {
                totemActive[i] = false
            }
        }
    }

    internal fun damageTotem(idx: Int, dmg: Float) {
        if (idx !in 0 until MAX_TOTEMS || !totemActive[idx]) return
        totemHp[idx] -= dmg
        totemHitFlash[idx] = 1f
        hitMarker = max(hitMarker, 0.72f)
        spawnBurst(totemX[idx], totemY[idx] + 2.2f, totemZ[idx], 8, 1.8f, 0.35f, 0.25f, 5.5f)
        if (totemHp[idx] <= 0f) {
            totemActive[idx] = false
            totemsDestroyedCount++
            triggerRipple(totemX[idx], totemZ[idx], 1.75f, 0.45f, 0.25f, 1.25f)
            spawnDecal(totemX[idx], totemZ[idx], 3.4f, 1f)
            spawnBurst(totemX[idx], totemY[idx] + 2.2f, totemZ[idx], 32, 2.0f, 0.55f, 0.25f, 10f)
            audio.playEnemyDeath(stereoPan(totemX[idx], totemZ[idx]), true)
            showSubtitle("TOTEM KOSTNICY ZNISZCZONY ($totemsDestroyedCount/$totemsTotalCount)", 2.0f)
            spawnGem(totemX[idx], totemY[idx] + 1.1f, totemZ[idx], 99)
            spawnGem(totemX[idx] + 0.9f, totemY[idx] + 1.1f, totemZ[idx], 3)
            spawnGem(totemX[idx] - 0.9f, totemY[idx] + 1.1f, totemZ[idx], 3)
            ultCharge = min(1f, ultCharge + 0.16f)
        }
    }

    private fun updateTotemsAndCampaign(dt: Float) {
        tutorialElapsed += dt
        for (t in 0 until MAX_TOTEMS) {
            if (totemHitFlash[t] > 0f) totemHitFlash[t] = max(0f, totemHitFlash[t] - dt * 4.5f)
        }
        if (stageCleared || mode != GameMode.PLAYING) return

        if (activeModeType == GameModeType.BOSS_RUSH) {
            updateBossRush(dt)
            return
        }
        if (activeModeType == GameModeType.DAILY_GAUNTLET || activeModeType == GameModeType.TRAINING_FORGE || stageEndless) {
            return
        }

        // Spawn stage totems on first tick of campaign level
        if (totemsTotalCount == 0 && activeStage.totemCount > 0) {
            spawnStageTotems(activeStage.totemCount)
        }

        // Track HOLD_PYRE progress inside Sanktuarium Dzwonu or fighting on the arena
        if (activeStage.objectiveType == StageObjectiveType.HOLD_PYRE) {
            val inCenter = hypot(px, pz) <= ArenaLayout.DAIS_RADIUS + 4.5f
            stagePyreTimer += dt * (if (inCenter) 1.35f else 0.72f)
        }

        // Spawn stage boss once prerequisite totems are broken (or immediately if totemCount == 0)
        val bossKind = activeStage.bossKind
        if (bossKind != null && !stageBossSpawned && totemsDestroyedCount >= totemsTotalCount && runTime >= 2.2f) {
            stageBossSpawned = true
            if (bossKind.isMiniBoss) {
                spawnMiniBoss(bossKind)
            } else {
                spawnMainBoss(bossKind)
            }
        }

        if (currentStageProgress() >= 0.999f) {
            completeCurrentStage()
        }
    }

    private fun updateBossRush(dt: Float) {
        if (activeBossSlot != -1 || activeMiniBossSlot != -1) return
        val bosses = BossRushCatalog.bosses
        if (bossRushIndex >= bosses.size) {
            completeBossRush()
            return
        }
        bossRushNextTimer -= dt
        if (bossRushNextTimer <= 0f) {
            val nextBoss = bosses[bossRushIndex]
            bossRushIndex++
            wave = bossRushIndex
            bossRushNextTimer = 1.1f
            if (nextBoss.isMiniBoss) {
                spawnMiniBoss(nextBoss)
            } else {
                spawnMainBoss(nextBoss)
            }
        }
    }

    private fun completeBossRush() {
        if (stageCleared) return
        stageCleared = true
        stageStarsEarned = 3
        val modMult = RunModifier.totalShardMultiplier(GameModeType.BOSS_RUSH, activeModifiers.map { it.name })
        stageRewardShards = (160 * modMult * settings.difficulty.shardMult).toInt()
        audio.playUpgrade()
        audio.playBell()
        showSubtitle("SĄD BOSSÓW UKOŃCZONY! +$stageRewardShards ODŁAMKÓW", 4.0f)
        narrate("Wszyscy Władcy Otchłani zostali pokonani.", urgent = true)
        mode = GameMode.PAUSED

        val runKillsMap = HashMap<String, Int>()
        EnemyKind.entries.forEach { k ->
            val c = runKillsByKind[k.id]
            if (c > 0) runKillsMap[k.name] = c
        }
        val res = RunResult(
            timeSec = runTime,
            previousBestSec = bestTimeSec,
            isNewPb = runTime > bestTimeSec,
            kills = kills,
            elitesKilled = elitesKilled,
            bossesKilled = bossesKilled,
            maxStreak = maxStreak,
            waveReached = BossRushCatalog.bosses.size,
            eliteSeed = eliteSeed,
            playerClass = settings.selectedClass,
            arena = settings.arena,
            ashShardsEarned = stageRewardShards,
            perfectDashes = perfectDashes,
            parries = parries,
            maxTempo = maxTempoReached,
            killsByKind = runKillsMap,
            artifactsCollected = activeArtifacts.map { it.title },
            weaponUsed = settings.effectiveWeapon().title,
            difficultyTitle = settings.difficulty.title,
            contractsCompleted = contractsCompleted,
            gameModeType = GameModeType.BOSS_RUSH,
            activeModifiers = activeModifiers.map { it.title },
            maxCombo = maxCombo
        )
        lastResult = res
        if (!resultSent) {
            resultSent = true
            onRunFinished(res)
        }
    }

    private fun completeCurrentStage() {
        if (stageCleared) return
        stageCleared = true
        val shieldRatio = if (maxShield > 0f) shield / maxShield else 0f
        stageStarsEarned = when {
            damageTakenThisStage == 0 || (shieldRatio >= 0.75f && runTime < 150f) -> 3
            shieldRatio >= 0.4f -> 2
            else -> 1
        }
        val modMult = RunModifier.totalShardMultiplier(activeModeType, activeModifiers.map { it.name })
        stageRewardShards = ((activeStage.shardReward + stageStarsEarned * 15) * modMult).toInt()
        audio.playUpgrade()
        audio.playBell()
        showSubtitle("POZIOM UKOŃCZONY! ${"★".repeat(stageStarsEarned)}  +${stageRewardShards} ODŁAMKÓW", 4.0f)
        narrate("Cel został spełniony. Ołtarz zapisał twoje zwycięstwo.", urgent = true)
        mode = GameMode.PAUSED

        val runKillsMap = HashMap<String, Int>()
        EnemyKind.entries.forEach { k ->
            val c = runKillsByKind[k.id]
            if (c > 0) runKillsMap[k.name] = c
        }
        val res = RunResult(
            timeSec = runTime,
            previousBestSec = bestTimeSec,
            isNewPb = runTime > bestTimeSec,
            kills = kills,
            elitesKilled = elitesKilled,
            bossesKilled = bossesKilled,
            maxStreak = maxStreak,
            waveReached = wave,
            eliteSeed = eliteSeed,
            playerClass = settings.selectedClass,
            arena = settings.arena,
            ashShardsEarned = stageRewardShards,
            perfectDashes = perfectDashes,
            parries = parries,
            maxTempo = maxTempoReached,
            killsByKind = runKillsMap,
            artifactsCollected = activeArtifacts.map { it.title },
            weaponUsed = settings.effectiveWeapon().title,
            difficultyTitle = settings.difficulty.title,
            contractsCompleted = contractsCompleted,
            gameModeType = activeModeType,
            activeModifiers = activeModifiers.map { it.title },
            maxCombo = maxCombo
        )
        lastResult = res
        if (!resultSent) {
            resultSent = true
            onRunFinished(res)
        }
    }

    fun currentStageProgress(): Float {
        when (activeModeType) {
            GameModeType.BOSS_RUSH -> return (bossRushIndex.toFloat() / BossRushCatalog.bosses.size.toFloat()).coerceIn(0f, 1f)
            GameModeType.DAILY_GAUNTLET -> return ((runTime % 60f) / 60f).coerceIn(0f, 1f)
            GameModeType.TRAINING_FORGE -> return 0f
            GameModeType.ENDLESS -> return ((runTime % 60f) / 60f).coerceIn(0f, 1f)
            GameModeType.CAMPAIGN -> if (stageEndless) return ((runTime % 60f) / 60f).coerceIn(0f, 1f)
        }
        return when (activeStage.objectiveType) {
            StageObjectiveType.PURGE -> {
                if (activeStage.targetKills <= 0) 1f
                else (kills.toFloat() / activeStage.targetKills.toFloat()).coerceIn(0f, 1f)
            }
            StageObjectiveType.TOTEMS -> {
                val totemPart = if (activeStage.totemCount > 0) totemsDestroyedCount.toFloat() / activeStage.totemCount else 1f
                if (activeStage.targetKills > 0) {
                    val killPart = (kills.toFloat() / activeStage.targetKills).coerceIn(0f, 1f)
                    (totemPart * 0.6f + killPart * 0.4f).coerceIn(0f, 1f)
                } else totemPart.coerceIn(0f, 1f)
            }
            StageObjectiveType.HOLD_PYRE -> {
                val timePart = (stagePyreTimer / activeStage.holdSeconds.coerceAtLeast(1f)).coerceIn(0f, 1f)
                val killPart = if (activeStage.targetKills > 0) (kills.toFloat() / activeStage.targetKills).coerceIn(0f, 1f) else 1f
                (timePart * 0.7f + killPart * 0.3f).coerceIn(0f, 1f)
            }
            StageObjectiveType.BOSS -> {
                val totemFrac = if (activeStage.totemCount > 0) totemsDestroyedCount.toFloat() / activeStage.totemCount else 1f
                if (!stageBossSpawned) {
                    (totemFrac * 0.45f).coerceIn(0f, 0.45f)
                } else {
                    val bIdx = if (activeStage.bossKind?.isMiniBoss == true) activeMiniBossSlot else activeBossSlot
                    val alive = bIdx in 0 until MAX_ENEMIES && eActive[bIdx] && eDissolve[bIdx] <= 0f
                    if (!alive && (bossesKilled > 0 || elitesKilled > 0)) 1f
                    else if (alive) {
                        val hpDone = 1f - (eHp[bIdx] / max(1f, eMaxHp[bIdx])).coerceIn(0f, 1f)
                        (0.45f + hpDone * 0.55f).coerceIn(0.45f, 0.99f)
                    } else 0.5f
                }
            }
        }
    }

    private fun currentStageObjectiveText(): String {
        when (activeModeType) {
            GameModeType.BOSS_RUSH -> {
                val total = BossRushCatalog.bosses.size
                val cur = bossRushIndex.coerceIn(1, total)
                return "Sąd Bossów: $cur / $total"
            }
            GameModeType.DAILY_GAUNTLET -> return "Próba Dnia · Wynik ${computeDailyScore()}"
            GameModeType.TRAINING_FORGE -> return "Kuźnia Prób · Szybkie odnowienie i testy"
            GameModeType.ENDLESS -> return "Przetrwaj kolejne fale · Fala $wave"
            GameModeType.CAMPAIGN -> if (stageEndless) return "Przetrwaj kolejne fale · Fala $wave"
        }
        return when (activeStage.objectiveType) {
            StageObjectiveType.PURGE -> "Plugawcy: $kills / ${activeStage.targetKills}"
            StageObjectiveType.TOTEMS -> {
                if (activeStage.targetKills > 0) "Totemy $totemsDestroyedCount/${activeStage.totemCount} · Wrogowie $kills/${activeStage.targetKills}"
                else "Totemy Kostnicy: $totemsDestroyedCount / ${activeStage.totemCount}"
            }
            StageObjectiveType.HOLD_PYRE -> "Stos Krwi: ${stagePyreTimer.toInt().coerceAtMost(activeStage.holdSeconds.toInt())}/${activeStage.holdSeconds.toInt()} s · $kills/${activeStage.targetKills}"
            StageObjectiveType.BOSS -> {
                if (totemsDestroyedCount < activeStage.totemCount) {
                    "Rozbij totemy: $totemsDestroyedCount/${activeStage.totemCount} przed bossem"
                } else {
                    "Pokonaj: ${activeStage.bossKind?.title ?: "Boss"}"
                }
            }
        }
    }

    private fun currentTutorialHint(): String {
        if (!settings.tutorialHints || mode != GameMode.PLAYING || stageEndless || activeModeType != GameModeType.CAMPAIGN) return ""
        if (tutorialElapsed > 26f) return ""
        return when {
            tutorialElapsed < 6f -> "Ruch i wzrok: lewa gałka + prawy ekran"
            !dashUsedInRun && tutorialElapsed < 14f -> "Unik: ZRYW tuż przed atakiem = spowolnienie czasu"
            !altUsedInRun && tutorialElapsed < 20f -> "ALT-OGIEŃ: ciężki strzał nakłada Piętno lub Spowolnienie"
            !bellUsedInRun && tutorialElapsed < 26f -> "DZWON: odbija wrogie pociski i ogłusza hordę"
            else -> ""
        }
    }

    fun advanceToNextStage() {
        val nextId = (activeStage.id + 1).coerceAtMost(CampaignStage.entries.lastIndex)
        settings = settings.copy(selectedStageId = nextId, endlessMode = false)
        startRun(instant = true)
    }

    private fun stereoPan(worldX: Float, worldZ: Float): Float {
        val dx = worldX - px
        val dz = worldZ - pz
        val len = hypot(dx, dz).coerceAtLeast(0.01f)
        val rX = cos(yaw); val rZ = -sin(yaw)
        return ((dx * rX + dz * rZ) / len).coerceIn(-1f, 1f)
    }

    private fun wrapAngle(a: Float): Float {
        var r = a
        while (r > PI.toFloat()) r -= (PI * 2.0).toFloat()
        while (r < -PI.toFloat()) r += (PI * 2.0).toFloat()
        return r
    }

    private fun randFloat(): Float {
        rngState = rngState * 6364136223846793005UL + 1442695040888963407UL
        return ((rngState shr 40).toLong() and 0xFFFFFFL).toFloat() / 0x1000000L.toFloat()
    }

    private fun nextEliteRandInt(bound: Int): Int {
        eliteRngState = eliteRngState * 6364136223846793005UL + 1442695040888963407UL
        return (((eliteRngState shr 33).toLong() and 0x7FFFFFFFL) % bound).toInt()
    }
}
