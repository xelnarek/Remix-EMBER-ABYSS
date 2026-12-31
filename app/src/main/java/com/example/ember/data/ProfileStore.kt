package com.example.ember.data

import android.app.ActivityManager
import android.content.Context
import android.util.Base64
import com.example.ember.model.ArenaType
import com.example.ember.model.Artifact
import com.example.ember.model.ClassTalent
import com.example.ember.model.DifficultyTier
import com.example.ember.model.FpsCap
import com.example.ember.model.GameModeType
import com.example.ember.model.GameSettings
import com.example.ember.model.MetaUpgrade
import com.example.ember.model.PlayerClass
import com.example.ember.model.QualityPreset
import com.example.ember.model.RunResult
import com.example.ember.model.UserProfile
import com.example.ember.model.totalInvestedUpTo
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

class ProfileStore(private val context: Context) {

    private val profileFile = File(context.filesDir, "ember_profile.json")
    private val backupFile = File(context.filesDir, "ember_profile_prev.json")
    private val tmpFile = File(context.filesDir, "ember_profile.tmp")

    fun loadOrDetect(persistIfNew: Boolean = true): UserProfile {
        if (!profileFile.exists()) {
            val detected = detectHardwarePreset()
            val fresh = UserProfile(
                hardwareNote = detected.second,
                settings = GameSettings(
                    quality = QualityPreset.ULTRA,
                    arena = ArenaType.CATHEDRAL,
                    hdrEnabled = true,
                    autoResolution = false,
                    fpsCap = FpsCap.FPS_120,
                    filmGrainEnabled = true,
                    chromaticAberrationEnabled = true,
                    motionBlurEnabled = false,
                    dofEnabled = true
                )
            )
            if (persistIfNew) {
                save(fresh, keepBackup = false)
            }
            return fresh
        }
        return runCatching {
            decodeJson(profileFile.readText(Charsets.UTF_8))
        }.getOrElse {
            if (backupFile.exists()) {
                runCatching { decodeJson(backupFile.readText(Charsets.UTF_8)) }
                    .getOrDefault(UserProfile())
            } else {
                UserProfile()
            }
        }
    }

    fun detectHardwarePreset(): Pair<QualityPreset, String> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        val totalRamGb = if (info.totalMem > 0) info.totalMem / (1024.0 * 1024.0 * 1024.0) else 4.0
        val cores = Runtime.getRuntime().availableProcessors()
        val preset = when {
            totalRamGb >= 7.5 && cores >= 8 -> QualityPreset.ULTRA
            totalRamGb >= 5.0 && cores >= 6 -> QualityPreset.HIGH
            totalRamGb >= 3.2 -> QualityPreset.MEDIUM
            else -> QualityPreset.LOW
        }
        val note = String.format(java.util.Locale.US, "%.1f GB RAM / %d rdzeni → %s", totalRamGb, cores, preset.label)
        return preset to note
    }

    fun save(profile: UserProfile, keepBackup: Boolean = true) {
        val json = encodeJson(profile)
        if (keepBackup && profileFile.exists()) {
            runCatching { profileFile.copyTo(backupFile, overwrite = true) }
        }
        tmpFile.writeText(json, Charsets.UTF_8)
        if (!tmpFile.renameTo(profileFile)) {
            profileFile.writeText(json, Charsets.UTF_8)
            tmpFile.delete()
        }
    }

    fun recordRun(current: UserProfile, result: RunResult): UserProfile {
        val classKey = result.playerClass.name
        val prevClassBest = current.bestPerClass[classKey] ?: 0f
        val newPerClass = current.bestPerClass.toMutableMap()
        if (result.timeSec > prevClassBest) {
            newPerClass[classKey] = result.timeSec
        }
        val newMastery = current.classMastery.toMutableMap()
        val masteryGain = (result.kills + result.elitesKilled * 8 + result.bossesKilled * 35 + (result.timeSec / 2f).toInt())
        newMastery[classKey] = (newMastery[classKey] ?: 0) + masteryGain

        val newBestiary = current.bestiaryKills.toMutableMap()
        result.killsByKind.forEach { (kindKey, count) ->
            if (count > 0) newBestiary[kindKey] = (newBestiary[kindKey] ?: 0) + count
        }

        val newlyDiscovered = Artifact.entries
            .filter { it.title in result.artifactsCollected || it.name in result.artifactsCollected }
            .map { it.name }
        val mergedArtifacts = current.discoveredArtifacts + newlyDiscovered

        val updated = current.copy(
            bestTimeSec = maxOf(current.bestTimeSec, result.timeSec),
            bestKills = maxOf(current.bestKills, result.kills),
            bestStreak = maxOf(current.bestStreak, result.maxStreak),
            totalRuns = current.totalRuns + 1,
            lastSeed = result.eliteSeed,
            bestPerClass = newPerClass,
            ashShards = current.ashShards + result.ashShardsEarned,
            bossesSlain = current.bossesSlain + result.bossesKilled,
            classMastery = newMastery,
            bestiaryKills = newBestiary,
            discoveredArtifacts = mergedArtifacts,
            introSeen = true
        )
        save(updated, keepBackup = true)
        return updated
    }

    fun recordStageClear(
        current: UserProfile,
        stage: com.example.ember.model.CampaignStage,
        stars: Int,
        shardBonus: Int
    ): UserProfile {
        val clampedStars = stars.coerceIn(1, 3)
        val newStars = current.stageStars.toMutableMap()
        val prev = newStars[stage.name] ?: 0
        if (clampedStars > prev) newStars[stage.name] = clampedStars
        val nextUnlock = maxOf(
            current.unlockedStageIdx,
            (stage.id + 1).coerceAtMost(com.example.ember.model.CampaignStage.entries.lastIndex)
        )
        val updated = current.copy(
            ashShards = current.ashShards + shardBonus.coerceAtLeast(0),
            stageStars = newStars,
            unlockedStageIdx = nextUnlock
        )
        save(updated, keepBackup = true)
        return updated
    }

    fun markIntroSeen(current: UserProfile): UserProfile {
        if (current.introSeen) return current
        val updated = current.copy(introSeen = true)
        save(updated, keepBackup = false)
        return updated
    }

    fun purchaseMetaUpgrade(current: UserProfile, upgrade: MetaUpgrade): Result<UserProfile> {
        val rank = current.metaRank(upgrade)
        if (rank >= upgrade.maxRank) {
            return Result.failure(IllegalStateException("Osiągnięto maksymalny poziom."))
        }
        val cost = upgrade.baseCost + rank * upgrade.costStep
        if (current.ashShards < cost) {
            return Result.failure(IllegalStateException("Potrzeba $cost Odłamków Popiołu."))
        }
        val newRanks = current.metaRanks.toMutableMap()
        newRanks[upgrade.name] = rank + 1
        val updated = current.copy(
            ashShards = current.ashShards - cost,
            metaRanks = newRanks
        )
        save(updated, keepBackup = true)
        return Result.success(updated)
    }

    fun forgeRune(current: UserProfile, rune: com.example.ember.model.ForgedRune): Result<UserProfile> {
        if (rune.name in current.forgedRunes) {
            return Result.failure(IllegalStateException("Runa została już przekuta."))
        }
        if (current.ashShards < rune.cost) {
            return Result.failure(IllegalStateException("Potrzeba ${rune.cost} Odłamków Popiołu."))
        }
        val updated = current.copy(
            ashShards = current.ashShards - rune.cost,
            forgedRunes = current.forgedRunes + rune.name
        )
        save(updated, keepBackup = true)
        return Result.success(updated)
    }

    fun purchaseWeaponSkin(current: UserProfile, skin: com.example.ember.model.WeaponSkin): Result<UserProfile> {
        if (current.ownsWeaponSkin(skin)) {
            val equipped = current.copy(settings = current.settings.copy(selectedWeaponSkin = skin.name))
            save(equipped, keepBackup = false)
            return Result.success(equipped)
        }
        if (current.ashShards < skin.cost) {
            return Result.failure(IllegalStateException("Potrzeba ${skin.cost} Odłamków Popiołu."))
        }
        val updated = current.copy(
            ashShards = current.ashShards - skin.cost,
            ownedWeaponSkins = current.ownedWeaponSkins + skin.name,
            settings = current.settings.copy(selectedWeaponSkin = skin.name)
        )
        save(updated, keepBackup = true)
        return Result.success(updated)
    }

    fun respecMetaUpgrades(current: UserProfile): Result<UserProfile> {
        val refund = current.totalInvestedMetaShards()
        if (refund <= 0) {
            return Result.failure(IllegalStateException("Brak wykupionych błogosławieństw do zwrotu."))
        }
        val updated = current.copy(
            ashShards = current.ashShards + refund,
            metaRanks = emptyMap()
        )
        save(updated, keepBackup = true)
        return Result.success(updated)
    }

    fun unlockClassTalent(current: UserProfile, talent: ClassTalent): Result<UserProfile> {
        if (current.isTalentUnlocked(talent)) {
            return toggleEquipClassTalent(current, talent)
        }
        val masteryLv = current.masteryLevel(talent.playerClass)
        if (masteryLv < talent.requiredMastery) {
            return Result.failure(
                IllegalStateException("Wymagany Mistrz. poz. ${talent.requiredMastery} klasy ${talent.playerClass.displayName}.")
            )
        }
        if (current.ashShards < talent.cost) {
            return Result.failure(IllegalStateException("Potrzeba ${talent.cost} Odłamków Popiołu."))
        }
        val pcName = talent.playerClass.name
        val currentEquipped = current.equippedClassTalents[pcName].orEmpty()
        val nextEquipped = if (currentEquipped.size < ClassTalent.MAX_EQUIPPED_PER_CLASS) {
            current.equippedClassTalents + (pcName to (currentEquipped + talent.name))
        } else {
            current.equippedClassTalents
        }
        val updated = current.copy(
            ashShards = current.ashShards - talent.cost,
            unlockedClassTalents = current.unlockedClassTalents + talent.name,
            equippedClassTalents = nextEquipped
        )
        save(updated, keepBackup = true)
        return Result.success(updated)
    }

    fun toggleEquipClassTalent(current: UserProfile, talent: ClassTalent): Result<UserProfile> {
        if (!current.isTalentUnlocked(talent)) {
            return Result.failure(IllegalStateException("Najpierw odblokuj talent: ${talent.title}."))
        }
        val pcName = talent.playerClass.name
        val currentSet = current.equippedClassTalents[pcName].orEmpty()
        val nextSet = if (talent.name in currentSet) {
            currentSet - talent.name
        } else if (currentSet.size < ClassTalent.MAX_EQUIPPED_PER_CLASS) {
            currentSet + talent.name
        } else {
            return Result.failure(
                IllegalStateException("Możesz aktywować maksymalnie ${ClassTalent.MAX_EQUIPPED_PER_CLASS} talenty na klasę.")
            )
        }
        val updated = current.copy(
            equippedClassTalents = current.equippedClassTalents + (pcName to nextSet)
        )
        save(updated, keepBackup = false)
        return Result.success(updated)
    }

    fun recordDailyClear(current: UserProfile, epochDay: Long, score: Int, bonusShards: Int): UserProfile {
        val updated = current.copy(
            ashShards = current.ashShards + bonusShards.coerceAtLeast(0),
            dailyCompletedDay = maxOf(current.dailyCompletedDay, epochDay),
            dailyBestScore = maxOf(current.dailyBestScore, score.coerceAtLeast(0))
        )
        save(updated, keepBackup = true)
        return updated
    }

    fun recordBossRushClear(current: UserProfile, clearTimeSec: Float, bonusShards: Int): UserProfile {
        val prevBest = current.bossRushBestSec
        val nextBest = if (prevBest <= 0f || clearTimeSec < prevBest) clearTimeSec else prevBest
        val updated = current.copy(
            ashShards = current.ashShards + bonusShards.coerceAtLeast(0),
            bossRushBestSec = nextBest
        )
        save(updated, keepBackup = true)
        return updated
    }

    fun hasPreviousBackup(): Boolean = backupFile.exists()

    fun restorePreviousProfile(): Result<UserProfile> {
        if (!backupFile.exists()) {
            return Result.failure(IllegalStateException("Brak kopii „Poprzedni profil”."))
        }
        return runCatching {
            val restored = decodeJson(backupFile.readText(Charsets.UTF_8))
            save(restored, keepBackup = false)
            restored
        }
    }

    fun exportEmber1(profile: UserProfile): String {
        val payload = encodeJson(profile)
        val b64 = Base64.encodeToString(payload.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val sum = sha256Short(payload)
        return "EMBER1.$sum.$b64"
    }

    fun importEmber1(code: String): Result<UserProfile> {
        val trimmed = code.trim()
        val parts = trimmed.split(".")
        if (parts.size != 3 || parts[0] != "EMBER1") {
            return Result.failure(IllegalArgumentException("Nieprawidłowy nagłówek EMBER1."))
        }
        return runCatching {
            val expectedSum = parts[1]
            val decodedBytes = Base64.decode(parts[2], Base64.DEFAULT)
            val jsonStr = String(decodedBytes, Charsets.UTF_8)
            val actualSum = sha256Short(jsonStr)
            if (!actualSum.equals(expectedSum, ignoreCase = true)) {
                error("Niezgodna suma kontrolna ($actualSum ≠ $expectedSum).")
            }
            val parsed = decodeJson(jsonStr)
            save(parsed, keepBackup = true)
            parsed
        }
    }

    fun checksumPreview(profile: UserProfile): String = sha256Short(encodeJson(profile))

    private fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(4).joinToString("") { "%02X".format(it) }
    }

    private fun encodeJson(profile: UserProfile): String {
        val s = profile.settings
        val perClass = JSONObject()
        profile.bestPerClass.forEach { (k, v) -> perClass.put(k, v.toDouble()) }
        val metaJson = JSONObject()
        profile.metaRanks.forEach { (k, v) -> metaJson.put(k, v) }
        val masteryJson = JSONObject()
        profile.classMastery.forEach { (k, v) -> masteryJson.put(k, v) }
        val bestiaryJson = JSONObject()
        profile.bestiaryKills.forEach { (k, v) -> bestiaryJson.put(k, v) }
        val artifactsJson = JSONArray()
        profile.discoveredArtifacts.forEach { artifactsJson.put(it) }

        val unlockedTalentsJson = JSONArray()
        profile.unlockedClassTalents.forEach { unlockedTalentsJson.put(it) }
        val equippedTalentsJson = JSONObject()
        profile.equippedClassTalents.forEach { (k, set) ->
            val arr = JSONArray()
            set.forEach { arr.put(it) }
            equippedTalentsJson.put(k, arr)
        }
        val activeRunModsJson = JSONArray()
        s.activeRunModifiers.forEach { activeRunModsJson.put(it) }

        return JSONObject().apply {
            put("v", 4)
            put("bestTimeSec", profile.bestTimeSec.toDouble())
            put("bestKills", profile.bestKills)
            val forgedRunesJson = JSONArray()
            profile.forgedRunes.forEach { forgedRunesJson.put(it) }
            val ownedSkinsJson = JSONArray()
            (profile.ownedWeaponSkins + com.example.ember.model.WeaponSkin.BLACKENED_IRON.name).forEach { ownedSkinsJson.put(it) }
            put("bestStreak", profile.bestStreak)
            put("totalRuns", profile.totalRuns)
            put("lastSeed", profile.lastSeed)
            put("hardwareNote", profile.hardwareNote)
            put("bestPerClass", perClass)
            put("ashShards", profile.ashShards)
            put("bossesSlain", profile.bossesSlain)
            put("metaRanks", metaJson)
            put("introSeen", profile.introSeen)
            put("classMastery", masteryJson)
            put("bestiaryKills", bestiaryJson)
            put("discoveredArtifacts", artifactsJson)
            put("forgedRunes", forgedRunesJson)
            put("ownedWeaponSkins", ownedSkinsJson)
            put("unlockedClassTalents", unlockedTalentsJson)
            put("equippedClassTalents", equippedTalentsJson)
            put("dailyCompletedDay", profile.dailyCompletedDay)
            put("dailyBestScore", profile.dailyBestScore)
            put("bossRushBestSec", profile.bossRushBestSec.toDouble())
            val stageStarsJson = JSONObject()
            profile.stageStars.forEach { (k, v) -> stageStarsJson.put(k, v) }
            put("stageStars", stageStarsJson)
            put("unlockedStageIdx", profile.unlockedStageIdx)
            put("settings", JSONObject().apply {
                put("quality", s.quality.name)
                put("arena", s.arena.name)
                put("hdrEnabled", s.hdrEnabled)
                put("autoResolution", s.autoResolution)
                put("fpsCap", s.fpsCap.name)
                put("grayscaleDebug", s.grayscaleDebug)
                put("reducedShake", s.reducedShake)
                put("aimAssist", s.aimAssist)
                put("threatArc", s.threatArc)
                put("sensitivity", s.sensitivity.toDouble())
                put("baseFovDeg", s.baseFovDeg.toDouble())
                put("autoFire", s.autoFire)
                put("gyroEnabled", s.gyroEnabled)
                put("gyroSensitivity", s.gyroSensitivity.toDouble())
                put("cathedralVoices", s.cathedralVoices)
                put("narratorEnabled", s.narratorEnabled)
                put("sfxVolume", s.sfxVolume.toDouble())
                put("droneVolume", s.droneVolume.toDouble())
                put("selectedClass", s.selectedClass.name)
                put("selectedWeaponId", s.selectedWeaponId)
                put("difficulty", s.difficulty.name)
                put("filmGrainEnabled", s.filmGrainEnabled)
                put("filmGrainIntensity", s.filmGrainIntensity.toDouble())
                put("chromaticAberrationEnabled", s.chromaticAberrationEnabled)
                put("chromaticIntensity", s.chromaticIntensity.toDouble())
                put("motionBlurEnabled", s.motionBlurEnabled)
                put("motionBlurIntensity", s.motionBlurIntensity.toDouble())
                put("acesExposure", s.acesExposure.toDouble())
                put("acesContrast", s.acesContrast.toDouble())
                put("dofEnabled", s.dofEnabled)
                put("dofStrength", s.dofStrength.toDouble())
                put("hudButtonScale", s.hudButtonScale.toDouble())
                put("stickScale", s.stickScale.toDouble())
                put("fireButtonOffsetDp", s.fireButtonOffsetDp.toDouble())
                put("actionButtonsOffsetDp", s.actionButtonsOffsetDp.toDouble())
                put("fogDensity", s.fogDensity.toDouble())
                put("enemyOutlineBoost", s.enemyOutlineBoost.toDouble())
                put("tutorialHints", s.tutorialHints)
                put("selectedStageId", s.selectedStageId)
                put("endlessMode", s.endlessMode)
                put("simpleMobileControls", s.simpleMobileControls)
                put("momentumFlow", s.momentumFlow)
                put("selectedWeaponSkin", s.selectedWeaponSkin)
                put("gameModeType", s.gameModeType.name)
                put("activeRunModifiers", activeRunModsJson)
                put("compactHud", s.compactHud)
            })
        }.toString()
    }

    private fun decodeJson(raw: String): UserProfile {
        val root = JSONObject(raw)
        val perClassObj = root.optJSONObject("bestPerClass")
        val perClassMap = mutableMapOf<String, Float>()
        if (perClassObj != null) {
            val keys = perClassObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                perClassMap[k] = perClassObj.optDouble(k, 0.0).toFloat()
            }
        }
        val metaObj = root.optJSONObject("metaRanks")
        val metaMap = mutableMapOf<String, Int>()
        if (metaObj != null) {
            val keys = metaObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                metaMap[k] = metaObj.optInt(k, 0)
            }
        }
        val masteryObj = root.optJSONObject("classMastery")
        val masteryMap = mutableMapOf<String, Int>()
        if (masteryObj != null) {
            val keys = masteryObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                masteryMap[k] = masteryObj.optInt(k, 0)
            }
        }
        val bestiaryObj = root.optJSONObject("bestiaryKills")
        val bestiaryMap = mutableMapOf<String, Int>()
        if (bestiaryObj != null) {
            val keys = bestiaryObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                bestiaryMap[k] = bestiaryObj.optInt(k, 0)
            }
        }
        val sObj = root.optJSONObject("settings")
        val settings = if (sObj != null) {
            GameSettings(
                quality = enumOr(sObj.optString("quality"), QualityPreset.HIGH),
                arena = enumOr(sObj.optString("arena"), ArenaType.CATHEDRAL),
                hdrEnabled = sObj.optBoolean("hdrEnabled", true),
                autoResolution = sObj.optBoolean("autoResolution", true),
                fpsCap = enumOr(sObj.optString("fpsCap"), FpsCap.FPS_60),
                grayscaleDebug = sObj.optBoolean("grayscaleDebug", false),
                reducedShake = sObj.optBoolean("reducedShake", false),
                aimAssist = sObj.optBoolean("aimAssist", true),
                threatArc = sObj.optBoolean("threatArc", true),
                sensitivity = sObj.optDouble("sensitivity", 1.0).toFloat().coerceIn(0.35f, 2.5f),
                baseFovDeg = sObj.optDouble("baseFovDeg", 104.0).toFloat().coerceIn(85f, 120f),
                autoFire = sObj.optBoolean("autoFire", true),
                gyroEnabled = sObj.optBoolean("gyroEnabled", false),
                gyroSensitivity = sObj.optDouble("gyroSensitivity", 1.0).toFloat().coerceIn(0.3f, 2.5f),
                cathedralVoices = sObj.optBoolean("cathedralVoices", true),
                narratorEnabled = sObj.optBoolean("narratorEnabled", true),
                sfxVolume = sObj.optDouble("sfxVolume", 0.85).toFloat().coerceIn(0f, 1f),
                droneVolume = sObj.optDouble("droneVolume", 0.55).toFloat().coerceIn(0f, 1f),
                selectedClass = enumOr(sObj.optString("selectedClass"), PlayerClass.WANDERER),
                selectedWeaponId = sObj.optInt("selectedWeaponId", -1).coerceIn(-1, com.example.ember.model.WeaponDef.entries.lastIndex),
                difficulty = enumOr(sObj.optString("difficulty"), DifficultyTier.WANDERER),
                filmGrainEnabled = sObj.optBoolean("filmGrainEnabled", true),
                filmGrainIntensity = sObj.optDouble("filmGrainIntensity", 0.50).toFloat().coerceIn(0f, 2.0f),
                chromaticAberrationEnabled = sObj.optBoolean("chromaticAberrationEnabled", true),
                chromaticIntensity = sObj.optDouble("chromaticIntensity", 1.0).toFloat().coerceIn(0f, 2.5f),
                motionBlurEnabled = sObj.optBoolean("motionBlurEnabled", false),
                motionBlurIntensity = sObj.optDouble("motionBlurIntensity", 0.50).toFloat().coerceIn(0f, 1.5f),
                acesExposure = sObj.optDouble("acesExposure", 1.0).toFloat().coerceIn(0.4f, 2.5f),
                acesContrast = sObj.optDouble("acesContrast", 1.0).toFloat().coerceIn(0.5f, 2.0f),
                dofEnabled = sObj.optBoolean("dofEnabled", true),
                dofStrength = sObj.optDouble("dofStrength", 0.50).toFloat().coerceIn(0f, 1.5f),
                hudButtonScale = sObj.optDouble("hudButtonScale", 1.0).toFloat().coerceIn(0.75f, 1.4f),
                stickScale = sObj.optDouble("stickScale", 1.0).toFloat().coerceIn(0.75f, 1.4f),
                fireButtonOffsetDp = sObj.optDouble("fireButtonOffsetDp", 0.0).toFloat().coerceIn(-50f, 50f),
                actionButtonsOffsetDp = sObj.optDouble("actionButtonsOffsetDp", 0.0).toFloat().coerceIn(-50f, 50f),
                fogDensity = sObj.optDouble("fogDensity", 0.65).toFloat().coerceIn(0.1f, 1.4f),
                enemyOutlineBoost = sObj.optDouble("enemyOutlineBoost", 0.25).toFloat().coerceIn(0f, 1.0f),
                tutorialHints = sObj.optBoolean("tutorialHints", true),
                selectedStageId = sObj.optInt("selectedStageId", 0).coerceIn(0, com.example.ember.model.CampaignStage.entries.lastIndex),
                endlessMode = sObj.optBoolean("endlessMode", false),
                simpleMobileControls = sObj.optBoolean("simpleMobileControls", false),
                momentumFlow = sObj.optBoolean("momentumFlow", true),
                selectedWeaponSkin = com.example.ember.model.WeaponSkin.byName(
                    sObj.optString("selectedWeaponSkin", com.example.ember.model.WeaponSkin.BLACKENED_IRON.name)
                ).name,
                gameModeType = run {
                    val rawMode = sObj.optString("gameModeType", "")
                    if (rawMode.isNotBlank()) {
                        enumOr(rawMode, GameModeType.CAMPAIGN)
                    } else if (sObj.optBoolean("endlessMode", false)) {
                        GameModeType.ENDLESS
                    } else {
                        GameModeType.CAMPAIGN
                    }
                },
                activeRunModifiers = run {
                    val modsArr = sObj.optJSONArray("activeRunModifiers")
                    val set = mutableSetOf<String>()
                    if (modsArr != null) {
                        for (idx in 0 until modsArr.length()) {
                            val item = modsArr.optString(idx, "")
                            if (item.isNotBlank()) set.add(item)
                        }
                    }
                    set
                },
                compactHud = sObj.optBoolean("compactHud", false)
            )
        } else {
            GameSettings()
        }
        val artifactsArr = root.optJSONArray("discoveredArtifacts")
        val discoveredSet = mutableSetOf<String>()
        if (artifactsArr != null) {
            for (idx in 0 until artifactsArr.length()) {
                val item = artifactsArr.optString(idx, "")
                if (item.isNotBlank()) discoveredSet.add(item)
            }
        }
        val runesArr = root.optJSONArray("forgedRunes")
        val forgedSet = mutableSetOf<String>()
        if (runesArr != null) {
            for (idx in 0 until runesArr.length()) {
                val item = runesArr.optString(idx, "")
                if (item.isNotBlank()) forgedSet.add(item)
            }
        }
        val skinsArr = root.optJSONArray("ownedWeaponSkins")
        val ownedSkinsSet = mutableSetOf(com.example.ember.model.WeaponSkin.BLACKENED_IRON.name)
        if (skinsArr != null) {
            for (idx in 0 until skinsArr.length()) {
                val item = skinsArr.optString(idx, "")
                if (item.isNotBlank()) ownedSkinsSet.add(item)
            }
        }
        val unlockedTalentsArr = root.optJSONArray("unlockedClassTalents")
        val unlockedTalentsSet = mutableSetOf<String>()
        if (unlockedTalentsArr != null) {
            for (idx in 0 until unlockedTalentsArr.length()) {
                val item = unlockedTalentsArr.optString(idx, "")
                if (item.isNotBlank()) unlockedTalentsSet.add(item)
            }
        }
        val equippedTalentsObj = root.optJSONObject("equippedClassTalents")
        val equippedTalentsMap = mutableMapOf<String, Set<String>>()
        if (equippedTalentsObj != null) {
            val keys = equippedTalentsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val arr = equippedTalentsObj.optJSONArray(k)
                val set = mutableSetOf<String>()
                if (arr != null) {
                    for (idx in 0 until arr.length()) {
                        val item = arr.optString(idx, "")
                        if (item.isNotBlank()) set.add(item)
                    }
                }
                equippedTalentsMap[k] = set
            }
        }
        val stageStarsObj = root.optJSONObject("stageStars")
        val stageStarsMap = mutableMapOf<String, Int>()
        if (stageStarsObj != null) {
            val keys = stageStarsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                stageStarsMap[k] = stageStarsObj.optInt(k, 0).coerceIn(0, 3)
            }
        }
        return UserProfile(
            bestTimeSec = root.optDouble("bestTimeSec", 0.0).toFloat(),
            bestKills = root.optInt("bestKills", 0),
            bestStreak = root.optInt("bestStreak", 0),
            totalRuns = root.optInt("totalRuns", 0),
            lastSeed = root.optLong("lastSeed", 0L),
            hardwareNote = root.optString("hardwareNote", "Nie wykryto"),
            settings = settings,
            bestPerClass = perClassMap,
            ashShards = root.optInt("ashShards", 0),
            bossesSlain = root.optInt("bossesSlain", 0),
            metaRanks = metaMap,
            introSeen = root.optBoolean("introSeen", false),
            classMastery = masteryMap,
            bestiaryKills = bestiaryMap,
            discoveredArtifacts = discoveredSet,
            forgedRunes = forgedSet,
            stageStars = stageStarsMap,
            unlockedStageIdx = root.optInt("unlockedStageIdx", 0).coerceIn(0, com.example.ember.model.CampaignStage.entries.lastIndex),
            ownedWeaponSkins = ownedSkinsSet,
            unlockedClassTalents = unlockedTalentsSet,
            equippedClassTalents = equippedTalentsMap,
            dailyCompletedDay = root.optLong("dailyCompletedDay", -1L),
            dailyBestScore = root.optInt("dailyBestScore", 0),
            bossRushBestSec = root.optDouble("bossRushBestSec", 0.0).toFloat()
        )
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: fallback
}
