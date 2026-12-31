package com.example.ember.model

import kotlin.math.abs

enum class GameModeType(
    val title: String,
    val subtitle: String,
    val shardMultiplier: Float,
    val accentHex: Long
) {
    CAMPAIGN(
        title = "KAMPANIA",
        subtitle = "Akty i misje fabularne z celami i gwiazdkami",
        shardMultiplier = 1.0f,
        accentHex = 0xFFE89B3C
    ),
    ENDLESS(
        title = "OTCHŁAŃ",
        subtitle = "Nieskończone fale bez limitu · rekord PB i farma",
        shardMultiplier = 1.15f,
        accentHex = 0xFFC77DFF
    ),
    DAILY_GAUNTLET(
        title = "PRÓBA DNIA",
        subtitle = "Ustalony seed dnia i narzucone mutatory · +40% łupu",
        shardMultiplier = 1.40f,
        accentHex = 0xFF2DCAD9
    ),
    BOSS_RUSH(
        title = "SĄD BOSSÓW",
        subtitle = "6 kolejnych bossów z wyborem artefaktów · +50% łupu",
        shardMultiplier = 1.50f,
        accentHex = 0xFFE83340
    ),
    TRAINING_FORGE(
        title = "KUŹNIA PRÓB",
        subtitle = "Arena treningowa do testowania broni i talentów",
        shardMultiplier = 0.0f,
        accentHex = 0xFF39D2C0
    );

    companion object {
        fun byName(name: String): GameModeType =
            entries.firstOrNull { it.name == name } ?: CAMPAIGN
    }
}

enum class RunModifier(
    val title: String,
    val desc: String,
    val shardBonusPct: Int,
    val colorHex: Long
) {
    GLASS_CANNON(
        title = "Kruchy Sąd",
        desc = "+35% obrażeń gracza, ale −1 maks. tarcza (min. 1).",
        shardBonusPct = 25,
        colorHex = 0xFFE83340
    ),
    BLOOD_ECLIPSE(
        title = "Krwawe Zaćmienie",
        desc = "Wrogowie mają +25% PŻ, lecz upuszczają +45% odłamków.",
        shardBonusPct = 20,
        colorHex = 0xFFD92638
    ),
    HASTE_HORDE(
        title = "Gorączka Otchłani",
        desc = "+22% szybkości wrogów i +15% tempa fal.",
        shardBonusPct = 20,
        colorHex = 0xFFE89B3C
    ),
    OVERCHARGED_BELL(
        title = "Przeciążony Dzwon",
        desc = "−30% odnowienia Dzwonu i Zrywu, ale +35% drenażu poczytalności.",
        shardBonusPct = 15,
        colorHex = 0xFFC77DFF
    ),
    IRON_SWARM(
        title = "Żelazna Fala",
        desc = "Więcej elit i tarcz wrogów · +30% łupu odłamków.",
        shardBonusPct = 30,
        colorHex = 0xFF2DCAD9
    ),
    ASH_GREED(
        title = "Chciwość Popiołu",
        desc = "−30% zasięgu magnesu, lecz +25% PD i +25% odłamków.",
        shardBonusPct = 25,
        colorHex = 0xFFFFCF75
    );

    companion object {
        fun parseSet(names: Collection<String>): List<RunModifier> =
            entries.filter { it.name in names }

        fun totalShardBonusPct(names: Collection<String>): Int =
            parseSet(names).sumOf { it.shardBonusPct }

        fun totalShardMultiplier(mode: GameModeType, names: Collection<String>): Float {
            if (mode == GameModeType.TRAINING_FORGE) return 0f
            val bonusFrac = totalShardBonusPct(names) / 100f
            return mode.shardMultiplier * (1f + bonusFrac)
        }
    }
}

data class DailyChallengeConfig(
    val epochDay: Long,
    val dayLabel: String,
    val seed: Long,
    val arena: ArenaType,
    val modifiers: List<RunModifier>,
    val featuredClass: PlayerClass
)

object DailyChallengeGenerator {
    fun currentEpochDay(nowMillis: Long = System.currentTimeMillis()): Long =
        (nowMillis / 86_400_000L).coerceAtLeast(1L)

    fun forEpochDay(epochDay: Long): DailyChallengeConfig {
        var state = epochDay * 6364136223846793005L + 1442695040888963407L
        fun nextInt(bound: Int): Int {
            state = state * 2862933555777941757L + 3037000493L
            val bits = ((state ushr 16) and 0x7FFFFFFFL).toInt()
            return abs(bits) % bound
        }

        val arenas = ArenaType.entries
        val arena = arenas[nextInt(arenas.size)]

        val mods = RunModifier.entries
        val firstIdx = nextInt(mods.size)
        var secondIdx = nextInt(mods.size)
        if (secondIdx == firstIdx) {
            secondIdx = (firstIdx + 1) % mods.size
        }
        val pickedMods = listOf(mods[firstIdx], mods[secondIdx])

        val classes = PlayerClass.entries
        val featured = classes[nextInt(classes.size)]
        val seed = (epochDay * 0x9E3779B97F4A7C15UL.toLong()) xor 0x4E6D6272L

        return DailyChallengeConfig(
            epochDay = epochDay,
            dayLabel = "Próba Dnia #${(epochDay % 10000L)}",
            seed = seed,
            arena = arena,
            modifiers = pickedMods,
            featuredClass = featured
        )
    }
}

enum class TalentBranch(val title: String, val accentHex: Long) {
    OFFENSE("OFENSYWA", 0xFFE83340),
    MOBILITY("RUCH I ZRYW", 0xFF2DCAD9),
    RITUAL("RYTUAŁ I ULT", 0xFFC77DFF)
}

enum class ClassTalent(
    val playerClass: PlayerClass,
    val branch: TalentBranch,
    val title: String,
    val desc: String,
    val requiredMastery: Int,
    val cost: Int
) {
    // 1. WANDERER
    WANDERER_EMBER_EDGE(
        PlayerClass.WANDERER, TalentBranch.OFFENSE,
        "Żar Włóczęgi",
        "+14% obrażeń broni i +8% szansy na trafienie krytyczne.",
        1, 40
    ),
    WANDERER_PILGRIM_STRIDE(
        PlayerClass.WANDERER, TalentBranch.MOBILITY,
        "Krok Pielgrzyma",
        "+12% szybkości ruchu i −15% odnowienia Zrywu.",
        2, 75
    ),
    WANDERER_VESPERS(
        PlayerClass.WANDERER, TalentBranch.RITUAL,
        "Nieszpory Dzwonu",
        "Uderzenie w Dzwon przywraca +15 poczytalności i ładuje +14% ULT.",
        3, 110
    ),

    // 2. LANCER
    LANCER_PIERCING_STAR(
        PlayerClass.LANCER, TalentBranch.OFFENSE,
        "Gwiezdny Grot",
        "+1 przebicie pocisków i +18% obrażeń trafień krytycznych.",
        1, 40
    ),
    LANCER_TEMPEST_LUNGE(
        PlayerClass.LANCER, TalentBranch.MOBILITY,
        "Burzowy Wypad",
        "Zryw daje impet +22% szybkostrzelności na 2 s.",
        2, 75
    ),
    LANCER_SOLAR_SPEAR(
        PlayerClass.LANCER, TalentBranch.RITUAL,
        "Włócznia Słońca",
        "ALT broni zadaje +25% obrażeń i przyspiesza ładowanie ULT o +18%.",
        3, 110
    ),

    // 3. REAPER
    REAPER_GORE_HARVEST(
        PlayerClass.REAPER, TalentBranch.OFFENSE,
        "Krwawe Żniwo",
        "+18% obrażeń i +15% siły przełamu pancerza na bliskim dystansie.",
        1, 40
    ),
    REAPER_SCYTHE_GALE(
        PlayerClass.REAPER, TalentBranch.MOBILITY,
        "Wichura Kosy",
        "Zabójstwo skraca odnowienie Zrywu o 0.35 s i dodaje +8% ruchu.",
        2, 75
    ),
    REAPER_BLACK_OFFERING(
        PlayerClass.REAPER, TalentBranch.RITUAL,
        "Czarna Ofiara",
        "ULT ma +25% zasięgu wybuchu i przywraca +1 tarczę (raz na 20 s).",
        3, 110
    ),

    // 4. CANTOR
    CANTOR_RESONANT_HYMN(
        PlayerClass.CANTOR, TalentBranch.OFFENSE,
        "Donośny Hymn",
        "+16% obrażeń broni i wzmocnione bicie przeciw elitom.",
        1, 40
    ),
    CANTOR_ECHO_WARD(
        PlayerClass.CANTOR, TalentBranch.MOBILITY,
        "Tarcza Echa",
        "Dzwon i parowanie mają +28% większy promień fali.",
        2, 75
    ),
    CANTOR_BELL_CONVERGENCE(
        PlayerClass.CANTOR, TalentBranch.RITUAL,
        "Konwergencja Dzwonów",
        "−20% odnowienia Dzwonu i +22% obrażeń zdolności ULT.",
        3, 110
    ),

    // 5. ORACLE_HUNTER
    ORACLE_TWIN_STAR(
        PlayerClass.ORACLE_HUNTER, TalentBranch.OFFENSE,
        "Bliźniacza Gwiazda",
        "+12% szansy na krytyk i +18% szybkości pocisków.",
        1, 40
    ),
    ORACLE_VEIL_STEP(
        PlayerClass.ORACLE_HUNTER, TalentBranch.MOBILITY,
        "Krok za Zasłoną",
        "+1 dodatkowy skok w powietrzu i łagodniejsze opadanie.",
        2, 75
    ),
    ORACLE_OMEN_CONDUIT(
        PlayerClass.ORACLE_HUNTER, TalentBranch.RITUAL,
        "Przewód Omenu",
        "Każde użycie ALT ładuje +12% ULT i odświeża celność.",
        3, 110
    ),

    // 6. PENITENT
    PENITENT_BLOOD_FERVOR(
        PlayerClass.PENITENT, TalentBranch.OFFENSE,
        "Gorliwość Krwi",
        "+12% bazowych obrażeń i dodatkowe +20% przy jednej tarczy.",
        1, 40
    ),
    PENITENT_FLAGELLANT_DASH(
        PlayerClass.PENITENT, TalentBranch.MOBILITY,
        "Biczowniczy Zryw",
        "Idealny Zryw przywraca 10 poczytalności i podpala pobliskich wrogów.",
        2, 75
    ),
    PENITENT_MARTYR_PYRE(
        PlayerClass.PENITENT, TalentBranch.RITUAL,
        "Stos Męczennika",
        "Użycie ULT przywraca +1 tarczę i wydłuża nietykalność o 1.2 s.",
        3, 110
    ),

    // 7. WARDEN
    WARDEN_BASTION_CALIBRE(
        PlayerClass.WARDEN, TalentBranch.OFFENSE,
        "Kaliber Bastionu",
        "+15% obrażeń i +22% odrzutu przy trafieniu.",
        1, 40
    ),
    WARDEN_IRON_STANCE(
        PlayerClass.WARDEN, TalentBranch.MOBILITY,
        "Żelazna Postawa",
        "+1 maksymalna tarcza na starcie i −20% drenażu poczytalności.",
        2, 75
    ),
    WARDEN_CATHEDRAL_AEGIS(
        PlayerClass.WARDEN, TalentBranch.RITUAL,
        "Egida Katedry",
        "Dzwon natychmiast oczyszcza pociski i przyspiesza Zryw o 30%.",
        3, 110
    );

    companion object {
        const val MAX_EQUIPPED_PER_CLASS = 2

        fun forClass(pc: PlayerClass): List<ClassTalent> =
            entries.filter { it.playerClass == pc }

        fun byName(name: String): ClassTalent? =
            entries.firstOrNull { it.name == name }
    }
}

object BossRushCatalog {
    val bosses: List<EnemyKind> = listOf(
        EnemyKind.HERALD,
        EnemyKind.MATRIARCH,
        EnemyKind.INQUISITOR,
        EnemyKind.EXECUTIONER,
        EnemyKind.GATEKEEPER,
        EnemyKind.ARCHON
    )
}

fun MetaUpgrade.costForRank(currentRank: Int): Int =
    baseCost + currentRank * costStep

fun MetaUpgrade.totalInvestedUpTo(rank: Int): Int {
    val clamped = rank.coerceIn(0, maxRank)
    var sum = 0
    for (i in 0 until clamped) {
        sum += costForRank(i)
    }
    return sum
}

fun MetaUpgrade.statPreviewLine(rank: Int): Pair<String, String> {
    val r = rank.coerceIn(0, maxRank)
    val next = (r + 1).coerceAtMost(maxRank)
    return when (this) {
        MetaUpgrade.EMBER_POWER -> "+${r * 6}% obr." to "+${next * 6}% obr."
        MetaUpgrade.RITUAL_HASTE -> "+${r * 5}% szybk." to "+${next * 5}% szybk."
        MetaUpgrade.WARD_SHELL -> {
            val curShield = (if (r >= 3) 1 else 0) + (if (r >= 5) 1 else 0)
            val nxtShield = (if (next >= 3) 1 else 0) + (if (next >= 5) 1 else 0)
            "+$curShield tarcz" to "+$nxtShield tarcz"
        }
        MetaUpgrade.SOUL_MAGNET -> "+${r * 2} j. zas." to "+${next * 2} j. zas."
        MetaUpgrade.BELL_ECHO -> "−${"%.1f".format(r * 1.1f)} s CD" to "−${"%.1f".format(next * 1.1f)} s CD"
        MetaUpgrade.ECLIPSE_WILL -> "+${r * 12}% ULT" to "+${next * 12}% ULT"
        MetaUpgrade.CRIT_MASTERY -> "+${r * 6}% kryt" to "+${next * 6}% kryt"
        MetaUpgrade.ALCHEMIST_ALT -> "−${r * 8}% CD / +${r * 10}% ALT" to "−${next * 8}% CD / +${next * 10}% ALT"
        MetaUpgrade.GREED_SHARDS -> "+${r * 12}% łupu" to "+${next * 12}% łupu"
    }
}
