package com.example.ember.model

enum class GameMode {
    MENU,
    CUTSCENE_INTRO,
    CUTSCENE_BOSS,
    FLY_IN,
    PLAYING,
    PAUSED,
    CHOICE,
    DEAD,
    CODEX,
    OPTIONS
}

enum class ArenaType(
    val label: String,
    val subtitle: String,
    val accentHex: Long
) {
    OPEN_ABYSS(
        "Otwarta Otchłań",
        "Zimna mgła katakumb i wolna przestrzeń do szybkich zrywów",
        0xFFE89B3C
    ),
    CATHEDRAL(
        "Katedra Dzwonu",
        "Monumentalne łuki, sztandary, światło pustki i wielki pogłos",
        0xFFC77DFF
    ),
    ECLIPSE_ALTAR(
        "Ołtarz Zaćmienia",
        "4 pylony mocy przyspieszające ULT pod krwawym zaćmieniem",
        0xFFE83340
    )
}

enum class QualityPreset(
    val label: String,
    val autoScale: Float,
    val shadowSize: Int,
    val parallaxSteps: Int,
    val bloomPasses: Int,
    val fxaa: Boolean,
    val maxParticles: Int,
    val textureSize: Int,
    val anisoTarget: Float
) {
    LOW("Low", 0.72f, 0, 1, 0, false, 180, 256, 2f),
    MEDIUM("Medium", 0.85f, 512, 2, 2, false, 360, 512, 4f),
    HIGH("High", 1.0f, 1024, 4, 3, true, 640, 512, 8f),
    ULTRA("Ultra", 1.0f, 2048, 6, 4, true, 960, 512, 16f)
}

enum class FpsCap(val label: String, val fps: Int) {
    FPS_30("30", 30),
    FPS_60("60", 60),
    FPS_90("90", 90),
    FPS_120("120", 120),
    MAX("MAX", 0)
}

enum class DifficultyTier(
    val title: String,
    val subtitle: String,
    val enemySpeedMult: Float,
    val enemyHpMult: Float,
    val attackRateMult: Float,
    val bonusShield: Float,
    val shardMult: Float,
    val colorHex: Long
) {
    ACOLYTE(
        "Łagodny",
        "+2 tarcze startowe, wolniejsi wrogowie, częstsze leczenie",
        0.78f, 0.80f, 0.78f, 2f, 0.90f, 0xFF39D2C0
    ),
    WANDERER(
        "Normalny",
        "+1 tarcza startowa, zrównoważone tempo fal i sprawiedliwy start",
        0.95f, 0.96f, 0.94f, 1f, 1.0f, 0xFFE89B3C
    ),
    ABYSSAL(
        "Otchłań",
        "Bez tarczy startowej, +24% HP wrogów i +35% Odłamków Popiołu",
        1.14f, 1.24f, 1.16f, 0f, 1.35f, 0xFFE83340
    )
}

enum class WeaponDef(
    val id: Int,
    val title: String,
    val subtitle: String,
    val fireRate: Float,
    val damage: Float,
    val projectileSpeed: Float,
    val pelletCount: Int,
    val spread: Float,
    val altFireName: String,
    val altFireDesc: String,
    val altFireCooldown: Float,
    val colorHex: Long
) {
    RELIC_RIFLE(
        0, "Karabin Relikwii", "Precyzyjny ogień żaru",
        0.132f, 25f, 46f, 1, 0.011f,
        "Salwa Żaru", "Potrójna przeszywająca wiązka ognia i odłamków", 4.4f, 0xFFE89B3C
    ),
    VOID_LANCE(
        1, "Lanca Próżni", "Przebijające pociski dużego kalibru",
        0.23f, 46f, 60f, 1, 0.003f,
        "Promień Pustki", "Skupiony strzał przebijający cały szereg wrogów (2.2× kryt)", 5.0f, 0xFF2DCAD9
    ),
    SAWED_REAPER(
        2, "Żniwiarz Popiołu", "Dwulufowa strzelba rozpryskowa",
        0.39f, 17f, 40f, 5, 0.072f,
        "Grzmot Kartacza", "Potężny wystrzał 10 odłamków odrzucający hordę", 4.8f, 0xFFE83340
    ),
    BELL_CANTOR(
        3, "Kanon Dzwonu", "Rezonator fal dźwiękowych",
        0.185f, 30f, 43f, 2, 0.024f,
        "Fala Rezonansu", "Ogłusza i spowalnia wrogów wokół gracza", 5.8f, 0xFF9D4EDD
    ),
    SUNBURST_CARBINE(
        4, "Karabinek Zaćmienia", "Szybkie złote serie gwiezdne",
        0.092f, 18f, 50f, 1, 0.016f,
        "Gwiezdne Groty", "5 samonaprowadzających pocisków piętnujących cele", 4.6f, 0xFFFFC86B
    ),
    BLOOD_MORTAR(
        5, "Krwawy Moździerz", "Ciężkie runiczne pociski pokuty",
        0.27f, 56f, 48f, 1, 0.007f,
        "Kula Pokuty", "Eksplodująca kula krwi raniąca obszarowo", 5.4f, 0xFFD92638
    ),
    BASTION_STAFF(
        6, "Laska Bastionu", "Podwójne runy bazaltowe",
        0.165f, 27f, 44f, 2, 0.020f,
        "Egida Progu", "Czyści wrogie pociski z przodu, odpycha i regeneruje tarczę", 6.2f, 0xFF39D2C0
    ),
    STORM_GLAIVE(
        7, "Glewia Burzy", "Szybkie piorunowe groty przebijające",
        0.175f, 34f, 64f, 1, 0.008f,
        "Łuk Gromu", "Przeskakujący piorun ogłuszający do 6 celów w pobliżu", 4.9f, 0xFF56CFE1
    ),
    ASH_CENSER(
        8, "Kadzielnica Popiołu", "Podwójne fale rozżarzonego kadzidła",
        0.22f, 23f, 38f, 2, 0.048f,
        "Krąg Kadzidła", "Spowalniający i palący pierścień popiołu wokół postaci", 5.2f, 0xFFFF8C42
    ),
    ECLIPSE_SCYTHE(
        9, "Kosa Zaćmienia", "Szerokie ostrza półksiężyca pustki",
        0.29f, 48f, 49f, 1, 0.012f,
        "Żniwo Zaćmienia", "3 szerokie półksiężyce przebijające i piętnujące hordę", 4.7f, 0xFFC77DFF
    ),
    AETHER_COMPASS(
        10, "Kompas Eteru", "Runiczny kompas: +30% obrażeń w powietrzu",
        0.18f, 31f, 48f, 1, 0.012f,
        "Trzy Kierunki", "Trzy zbiegające się odłamki eteru (1.65× obrażeń)", 4.8f, 0xFF78DCCC
    ),
    FROST_HOURGLASS(
        11, "Klepsydra Szronu", "Kryształy mrozu spowalniają na 1.8 s",
        0.34f, 42f, 36f, 1, 0.015f,
        "Strefa Zimy", "Strefa mrozu w punkcie celowania; promień 5.5 i spowolnienie 3.2 s", 5.6f, 0xFF91C9FF
    ),
    IMPALE_REPEATER(
        12, "Palownik Katedry", "Ciężkie żelazne harpuny łamiące pancerz",
        0.25f, 44f, 62f, 1, 0.006f,
        "Salwa Kotwic", "5 ciężkich harpunów przebijających i wywołujących Przełamanie tarcz", 5.1f, 0xFFE07A5F
    ),
    RIME_CONDUIT(
        13, "Relikwiarz Mrozu", "Kryształowe odłamki mrożące hordę",
        0.16f, 28f, 48f, 1, 0.015f,
        "Lodowa Lawina", "Mrożący wybuch i wieniec 10 odłamków lodu wokół celu", 5.3f, 0xFF72EFDD
    ),
    PRISM_SPLITTER(
        14, "Rozszczepiacz Zaćmienia", "Pryzmatyczne kule odbijające się od kolumn",
        0.145f, 24f, 46f, 1, 0.012f,
        "Wiązka Pryzmatu", "7 rykoszetujących kul piętnujących cele po drodze", 4.8f, 0xFFFFD166
    ),
    PENANCE_RIPPER(
        15, "Piła Pokutna", "Wirujące zębate ostrza tnące całe szeregi",
        0.30f, 38f, 41f, 1, 0.014f,
        "Wicher Ostrzy", "5 odbijających się krwawych pił przebijających i krwawiących wrogów", 5.0f, 0xFFF72585
    );

    val visualKind: Int
        get() = when (this) {
            VOID_LANCE, STORM_GLAIVE -> 2
            PENANCE_RIPPER -> 3
            BLOOD_MORTAR, ASH_CENSER -> 4
            IMPALE_REPEATER -> 5
            RIME_CONDUIT, FROST_HOURGLASS -> 6
            PRISM_SPLITTER, BASTION_STAFF, AETHER_COMPASS -> 7
            BELL_CANTOR -> 8
            ECLIPSE_SCYTHE -> 1
            else -> 0
        }

    val hitStyle: Int
        get() = when (this) {
            BLOOD_MORTAR, PENANCE_RIPPER -> 1
            RIME_CONDUIT, FROST_HOURGLASS -> 2
            VOID_LANCE, STORM_GLAIVE, BASTION_STAFF, AETHER_COMPASS -> 3
            ECLIPSE_SCYTHE, BELL_CANTOR -> 4
            IMPALE_REPEATER, SAWED_REAPER -> 5
            SUNBURST_CARBINE, PRISM_SPLITTER -> 6
            else -> 0
        }

    val projectileStyleLabel: String
        get() = when (visualKind) {
            1 -> "Sierp Próżni"
            2 -> "Iglica / Grot"
            3 -> "Zębata Piła"
            4 -> "Pocisk Wybuchowy"
            5 -> "Żelazny Harpun"
            6 -> "Kryształ Mrozu"
            7 -> "Sfera Pryzmatu"
            8 -> "Pierścień Echa"
            else -> "Bełt Żaru"
        }

    val hitStyleLabel: String
        get() = when (hitStyle) {
            1 -> "Krwawy Rozbryzg"
            2 -> "Odłamki Lodu"
            3 -> "Łuk Błyskawic"
            4 -> "Fala Pustki"
            5 -> "Iskry Stali (Przełamanie)"
            6 -> "Rozbłysk Pryzmatu"
            else -> "Detonacja Żaru"
        }

    companion object {
        fun byId(id: Int): WeaponDef = entries.firstOrNull { it.id == id } ?: RELIC_RIFLE
    }
}

enum class PlayerClass(
    val displayName: String,
    val ultName: String,
    val tagline: String,
    val passiveTitle: String,
    val passiveDesc: String,
    val defaultWeapon: WeaponDef,
    val moveSpeed: Float,
    val maxShield: Float,
    val colorHex: Long
) {
    WANDERER(
        "Wędrowiec", "Rozłam Żaru", "Zrównoważony ogień i szybki zryw",
        "Płomień Szlaku", "Zryw ładuje się szybciej, Żar Serii rośnie +25%",
        WeaponDef.RELIC_RIFLE, 8.8f, 2f, 0xFFE89B3C
    ),
    LANCER(
        "Kustosz Lancy", "Przebicie Pustki", "Szybka lanca przebijająca wrogów",
        "Ostrze Próżni", "Startuje z 2 przebiciami; 2× kryt w naznaczone cele",
        WeaponDef.VOID_LANCE, 8.4f, 2f, 0xFF2DCAD9
    ),
    REAPER(
        "Żniwiarz Popiołu", "Wir Sierpa", "Rozproszona salwa na krótki dystans",
        "Żniwo Bliskości", "Co 12 zabójstw z bliska regeneruje +1 tarczę",
        WeaponDef.SAWED_REAPER, 9.2f, 2f, 0xFFE83340
    ),
    CANTOR(
        "Kantor Dzwonu", "Rezonans Katedry", "Fale dźwiękowe spowalniają hordę",
        "Liturgia Echa", "Dzwon ładuje się +30% szybciej i leczy +1 tarczę",
        WeaponDef.BELL_CANTOR, 8.5f, 3f, 0xFF9D4EDD
    ),
    ORACLE_HUNTER(
        "Łowca Gwiazd", "Piętno Zaćmienia", "Szybkie serie wzmacniające klejnoty",
        "Rozbłysk Piętna", "Naznaczeni wrogowie wybuchają odłamkami po śmierci",
        WeaponDef.SUNBURST_CARBINE, 8.9f, 2f, 0xFFFFC86B
    ),
    PENITENT(
        "Pokutnik", "Krwawy Wyrok", "Potężne obrażenia, ryzykowna tarcza",
        "Krawędź Zagłady", "+45% obrażeń i +15% tempa przy 1 tarczy",
        WeaponDef.BLOOD_MORTAR, 9.5f, 1f, 0xFFD92638
    ),
    WARDEN(
        "Strażnik Progu", "Bastion Bazaltu", "Wyższa tarcza i kontrola krawędzi",
        "Mur Otchłani", "Potężna tarcza i szersza fala uderzeniowa Dzwonu",
        WeaponDef.BASTION_STAFF, 8.1f, 4f, 0xFF39D2C0
    );

    val weaponModelId: Int get() = defaultWeapon.id
    val fireRate: Float get() = defaultWeapon.fireRate
    val damage: Float get() = defaultWeapon.damage
    val projectileSpeed: Float get() = defaultWeapon.projectileSpeed
    val pelletCount: Int get() = defaultWeapon.pelletCount
    val spread: Float get() = defaultWeapon.spread
}

enum class EnemyKind(
    val id: Int,
    val title: String,
    val subtitle: String,
    val baseHp: Float,
    val radius: Float,
    val speed: Float,
    val isMiniBoss: Boolean,
    val isBoss: Boolean,
    val threatDesc: String,
    val counterDesc: String,
    val loreClassification: String,
    val omenQuote: String,
    val loreText: String
) {
    SQUID(
        0, "Squid", "Zwiastun Pustki",
        55f, 0.92f, 4.3f, false, false,
        "Lewitująca głowonoga sylwetka z mackami. Wystrzeliwuje zsynchronizowane szkarłatne pociski po krótkim rozbłysku.",
        "Przerywaj ładowanie trafieniami lub odbij pociski Dzwonem jako kontrę.",
        "KLASYFIKACJA I · PŁÓD BEZGWIEZDNY",
        "„Gdy dzwon milczy zbyt długo, woda pod posadzką zaczyna śnić o mackach.”",
        "Pierwsze ze stworzeń, które przecisnęły się przez pękniętą kopułę Zaćmienia. Nie posiada kości ani wzroku — orientuje się wyłącznie po biciu serca ofiary i drganiach żaru w powietrzu."
    ),
    SPIDER(
        1, "Spider", "Tkacz Bazaltu",
        85f, 1.08f, 6.4f, false, false,
        "Agresywny łowca pędzący po mokrym bazalcie. Przyczaja się i wykonuje błyskawiczną szarżę.",
        "Wykonaj Idealny Zryw tuż przed szarżą, aby spowolnić czas i zyskać +25% ULT.",
        "KLASYFIKACJA II · CHITYNA PROGU",
        "„Słychać go wcześniej niż widać: sześć odnóży skrobiących zastygłą lawę.”",
        "Obsydianowe pająki wykluwają się w szczelinach pękających płyt areny. Ich pancerz składa się ze stopionego popiołu i nerwów byłych pielgrzymów, dzięki czemu reagują ułamkiem sekundy na każdy ruch."
    ),
    ORACLE(
        2, "Oracle", "Oko Otchłani",
        145f, 1.25f, 2.7f, false, false,
        "Lewitujący obelisk z okiem. Rzuca wirujący pierścień ognia i kontroluje przestrzeń.",
        "Zniszcz Lancą lub ULT. Jego rdzeń pęka żarem wraz ze spadkiem zdrowia.",
        "KLASYFIKACJA III · ŚWIADEK ZAĆMIENIA",
        "„Nie patrz w źrenicę obelisku, bo zapamiętasz imiona swoich poprzednich wcieleń.”",
        "Kamienna kolumna wyrwana z dawnego obserwatorium Katedry, ożywiona przez czarną gwiazdę. Wewnątrz kamiennej skorupy płonie płynne słońce, które wyznacza rytm krwawych pierścieni."
    ),
    CULTIST(
        3, "Kultysta", "Kapłan Progu",
        98f, 0.96f, 3.8f, false, false,
        "Zakapturzony heretyk niosący kadzidło pustki. Posyła potrójną salwę ametystowych sigili.",
        "Szybko wyeliminuj zanim ustawi kąt ognia lub odbij jego salwę Dzwonem.",
        "KLASYFIKACJA IV · CHÓR POPĘKANYCH UST",
        "„Modlitwa bez głosu pali gardło lepiej niż żar; zostaje tylko fioletowy dym.”",
        "Dawni akolici Wielkiego Dzwonu, którzy dobrowolnie wypalili oczy woskiem zaćmienia. Zamiast litanii śpiewają geometryczne klątwy, materializujące w powietrzu ostre ametystowe pieczęcie."
    ),
    WRAITH(
        4, "Cień Otchłani", "Skrytobójca Pustki",
        74f, 0.88f, 5.6f, false, false,
        "Widmowa zjawa z podwójnymi kosami. Przenika przestrzeń i pojawia się z boku gracza przed cięciem.",
        "Śledź kompas-radar wokół celownika i wykonaj Zryw w bok, gdy pojawi się znak „!”.",
        "KLASYFIKACJA V · FAŁDA PRZESTRZENI",
        "„Każdy skok przez pustkę zostawia za tobą cień. Ten cień w końcu po ciebie wraca.”",
        "Echa zrywów, których nie udało się dokończyć. Cień nie biega po podłodze — składa czasoprzestrzeń w wąską szczelinę i wyskakuje dokładnie tam, gdzie gracz odwrócił wzrok."
    ),
    JUGGERNAUT(
        5, "Kolos Bazaltu", "Opancerzony Tytan",
        245f, 1.48f, 2.35f, false, false,
        "Masywny strażnik z obsydianu i żaru. Uderza w ziemię, wywołując falę uderzeniową na bazalcie.",
        "Trzymaj dystans i celuj w żarzący rdzeń głowy (trafienia krytyczne) lub ogłusz Dzwonem.",
        "KLASYFIKACJA VI · ŻYWA KATAPULTA",
        "„Filary katedry nie runęły ze starości. Część z nich po prostu wstała.”",
        "Zlepione magmą bloki katedralnych przypór, spięte brązowymi obręczami pokuty. Każdy jego krok wywołuje sejsmiczny wstrząs, a jedynym czułym punktem pozostaje odsłonięty piec na szczycie korpusu."
    ),
    LEECH(
        6, "Pijawka Krwi", "Krwiożerczy Rój",
        42f, 0.72f, 7.2f, false, false,
        "Błyskawiczny pasożyt sunący tuż nad płytami. Atakuje całymi stadami i wysysa tarczę z bliska.",
        "Rozbij rój Żniwiarzem lub Alt-Ogniem zanim otoczy cię na krawędzi.",
        "KLASYFIKACJA VII · SZEPT ŻYŁ",
        "„Jedna jest tylko ukłuciem. Dwanaście potrafi zgasić tarczę zanim zdążysz nabrać tchu.”",
        "Larwalna forma krwawego zaćmienia, przyciągana przez samą obecność naładowanej tarczy. Pijawki komunikują się dźwiękiem o częstotliwości tętna, synchronizując okrążenie ofiary."
    ),
    SERAPH(
        7, "Upadły Serafin", "Skrzydlaty Sędzia",
        125f, 1.12f, 3.5f, false, false,
        "Złocisty anioł o pękniętej aureoli. Unosi się wysoko i wystrzeliwuje zbieżne bliźniacze promienie.",
        "Celuj w świetlistą koronę i zrywaj w bok w momencie rozbłysku skrzydeł.",
        "KLASYFIKACJA VIII · ZŁAMANA AUREOLA",
        "„Kiedy niebo pękło na pół, jego posłańcy zachowali skrzydła, ale zapomnieli litości.”",
        "Posągowy konstrukt z pozłacanego brązu i spalonych piór. Jego aureola obraca się jak celownik słoneczny, skupiając dwa krzyżujące się promienie nad głową heretyka."
    ),
    SENTINEL(
        8, "Wieża Żaru", "Strażnik Obelisku",
        180f, 1.18f, 1.45f, false, false,
        "Ciężka pływająca wieżyczka z brązu i obsydianu. Miota rotacyjne krzyżowe salwy ognia.",
        "Idealny cel dla Lancy Próżni i Alt-Ognia – nie ma dużego tempa ucieczki.",
        "KLASYFIKACJA IX · LATARNIA OBLĘŻENIA",
        "„Obraca się wolniej niż wiatr, lecz nigdy nie zasypia i nie przerywa ognia.”",
        "Starożytna maszyna strażnicza Katedry, przeprogramowana przez puls Archona. W jej mosiężnym wnętrzu krąży niewygasły żagiew z pierwszego dnia zaćmienia."
    ),
    HERALD(
        9, "Herold Popiołu", "Mini-Boss · Zwiastun Żaru",
        480f, 1.65f, 4.1f, true, false,
        "Skrzydlaty czempion o ognistej koronie. Doskakuje nad gracza i zasypuje arenę meteorytowym pierścieniem.",
        "Skocz nad falą uderzeniową lub wykonaj Miażdżący Zryw; pokonanie daje Artefakt.",
        "CZEMPION PROGU · KORONA POPIOŁU",
        "„Jego przybycie zwiastuje deszcz iskier i zapach spalonego mosiądzu.”",
        "Najwyższy generał płonących zastępów, wywyższony podczas upadku zewnętrznych murów. Nosi na skroniach rozżarzoną obręcz Dzwonu, która zamienia każdy upadek z wysokości w krąg ognia."
    ),
    MATRIARCH(
        10, "Matka Pająków", "Mini-Boss · Pani Gniazda",
        560f, 1.78f, 3.6f, true, false,
        "Masywna pajęcza królowa o szkarłatnym odwłoku. Przywołuje Pijawki i pluje wachlarzem jadowitych kul.",
        "Priorytetowo niszcz ją Alt-Ogniem i Dzwonem zanim zapełni arenę rojem.",
        "CZEMPION PROGU · MATKA ROJU",
        "„Pod bazaltową płytą kryją się setki kokonów. Wszystkie biją w jednym rytmie.”",
        "Prastary organizm gnieżdżący się w podziemnych katakumbach pod Katedrą. Jej szkarłatny odwłok przechowuje krew setek poległych wędrowców, zasilając kolejne mioty Pijawek."
    ),
    INQUISITOR(
        11, "Arcyinkwizytor", "Mini-Boss · Sędzia Katedry",
        520f, 1.56f, 3.9f, true, false,
        "Wysoki kardynał pustki z rogatym pastorałem. Teleportuje się po arenie i posyła ametystową gwiazdę.",
        "Odbij jego gwiazdę Dzwonem – każde parowanie zadaje mu ogromne obrażenia krytyczne.",
        "CZEMPION PROGU · SĘDZIA WIECZNOŚCI",
        "„Wyrok zapadł zanim otwarto bramy. My jesteśmy jedynie echem pieczęci.”",
        "Ostatni żywy hierarcha starego zakonu, który zawarł przymierze z Zaćmieniem w zamian za nieśmiertelność z popiołu. Jego rogaty pastorał otwiera krótkie tunele między filarami."
    ),
    ARCHON(
        12, "Archon", "Archon Zaćmienia",
        980f, 2.25f, 2.6f, false, true,
        "Tytaniczna istota z płonącym okiem i wirującymi pierścieniami. W II fazie przywołuje burzę pocisków i sługi.",
        "Korzystaj z Pylonów, Idealnego Zrywu i parowania Dzwonem. Pokonanie daje +1 maks. tarczę i Artefakt.",
        "BYT NAJWYŻSZY · WŁADCA PĘKNIĘTEGO NIEBA",
        "„Nie jest bogiem. Jest blizną na niebie, która nauczyła się patrzeć w dół.”",
        "Suweren Zaćmienia uwięziony dokładnie nad Wielkim Dzwonem Katedry. Dwa koncentryczne pierścienie mosiądzu i płonąca źrenica kierują grawitacją całej areny. Gdy jego pancerz pęka w II fazie, sam horyzont zaczyna krwawić."
    ),
    SAPPER(
        13, "Saper Otchłani", "Żywy Ładunek Pustki",
        68f, 0.95f, 6.8f, false, false,
        "Szybki biegacz z pulsującym rdzeniem niestabilnego żaru. Doskakuje i detonuje w pobliżu.",
        "Zestrzel go z dystansu lub wykonaj zryw tuż przed wybuchem, by zniwelować falę uderzeniową.",
        "KLASYFIKACJA X · ZARZEWIE MINY",
        "„Nie szukają przetrwania. Szukają jedynie momentu, by pęknąć razem z tobą.”",
        "Zmutowane konstrukty akolitów niosące w piersiach stopioną rudę Zaćmienia, która reaguje eksplozją na bliskość żaru wędrowca."
    ),
    MORTAR(
        14, "Moździerz Bazaltu", "Artyleria Przymierza",
        210f, 1.35f, 1.8f, false, false,
        "Ciężka stacjonarna wieża miotająca moździerzowe kule ognia po stromym łuku paraboli.",
        "Obserwuj czerwone cienie uderzeń na posadzce i nie stój w miejscu.",
        "KLASYFIKACJA XI · KANONADA PROGU",
        "„Kiedy niebo grzmi podwójnie, drugi strzał już spada na arenę.”",
        "Starożytne machiny oblężnicze zakotwiczone w płytach bazaltu, zasilane krystalicznym popiołem."
    ),
    RIFTWEAVER(
        15, "Tkacz Szczelin", "Manipulator Przestrzeni",
        135f, 1.15f, 3.6f, false, false,
        "Lewitujący pająk szczelinowy otwierający tunele czasoprzestrzenne i posyłający zakrzywione igły.",
        "Przerwij tkanie szczelin salwą z broni lub użyj fali Dzwonu, aby zamknąć jego portale.",
        "KLASYFIKACJA XII · PRZĘDZA CZARNEJ GWIAZDY",
        "„Przestrzeń wokół niego marszczy się jak tafla wody przed uderzeniem pioruna.”",
        "Byt żerujący na pęknięciach kontinuum wywołanych biciem Wielkiego Dzwonu."
    ),
    HARPOONER(
        16, "Harpunnik Cienia", "Łowca Krwawego Haka",
        110f, 1.05f, 5.2f, false, false,
        "Zwinny łowca miotający ściągające harpuny z cienia, ograniczając swobodę zrywu.",
        "Wykonaj Idealny Zryw w bok przy rozbłysku lin, aby uniknąć przyciągnięcia w tłum.",
        "KLASYFIKACJA XIII · KOTWICA PUSTKI",
        "„Żelazny łańcuch nie dzwoni, dopóki hak nie wbije się w pancerz.”",
        "Strażnik katedralnych fos uzbrojony w cierniste kotwice odlane z popiołu poległych pielgrzymów."
    ),
    GATEKEEPER(
        17, "Odźwierny Progu", "Boss Bramy Zaćmienia",
        1250f, 2.45f, 2.4f, false, true,
        "Kolosalny strażnik wrót Zaćmienia. Włada błękitną plazmą pustki i przywołuje pancerne obeliski.",
        "Niszcz pylonowe klatki, wykonuj zrywy przez promienie i paruj Dzwonem jego fale uderzeniowe.",
        "BYT NAJWYŻSZY · KLUCZNIK CZARNEJ GWIAZDY",
        "„Za jego plecami nie ma już powrotu do światła — jest tylko brama, która nigdy się nie zamyka.”",
        "Pierwotny tytan powołany do strzeżenia wrót między wymiarami. W II fazie otwiera bezpośredni wyłom w próżni."
    ),
    CINDER_MITE(
        18, "Iskrownik Żaru", "Drobny Rój Zapalny",
        28f, 0.56f, 7.9f, false, false,
        "Malutki, błyskawiczny żuk z rozżarzonego popiołu. Pędzi zygzakiem w roju i pęka ogniem tuż przy ofierze lub po śmierci.",
        "Zdejmuj z dystansu seriami lub mroź Relikwiarzem Mrozu, by zdusić wybuch iskier.",
        "KLASYFIKACJA XIV · ISKRA ROZSYPANA",
        "„Kiedy posadzka zaczyna trzaskać pod butami, to nie pęka kamień — budzą się iskrowniki.”",
        "Najmniejsze z wynaturzeń nawy, wylęgające się ze skamieniałych węgielków kadzidła. Ich drobne pancerzyki mieszczą zaskakująco niestabilny żar."
    ),
    ASH_MARKSMAN(
        19, "Strzelec Popiołu", "Dalekosiężny Snajper Nawy",
        92f, 0.78f, 3.2f, false, false,
        "Wysoki, kościsty strzelec utrzymujący duży dystans. Po długim czerwonym telegrafie posyła błyskawiczną igłę przebijającą.",
        "Zryw w bok tuż przed końcem linii celowania lub natychmiastowe Przełamanie celowania trafieniem.",
        "KLASYFIKACJA XV · IGŁA Z WIEŻY",
        "„Nie słyszysz cięciwy. Słyszysz jedynie gwizd kości przecinającej powietrze na pół.”",
        "Dawni kusznicy dzwonnicy Katedry, zrośnięci ze swoimi długimi kościanymi lufami. Nawet bez oczu potrafią namierzyć puls pielgrzyma z drugiego końca sali."
    ),
    IRON_PHALANX(
        20, "Tarczownik Katedry", "Opancerzony Bastion Progu",
        290f, 1.62f, 2.6f, false, false,
        "Szeroki, ciężki strażnik niosący ogromną żelazną pawęż. Tłumi ataki od frontu (55%) i szarżuje z falą uderzeniową.",
        "Oflankuj, uderz Palownikiem Katedry lub użyj Alt-Ognia / Dzwonu, aby wywołać PRZEŁAMANIE tarczy!",
        "KLASYFIKACJA XVI · ŻELAZNA ŚCIANA",
        "„Jego pawęż pamięta setki bełtów, ale nie przetrwa uderzenia kotwicy ani głosu Dzwonu.”",
        "Ciężkozbrojni gwardziści progu, wtopieni w swoje spiżowe pawęże. Dopóki stoją twarzą do napastnika, zwykły żar odbija się od nich gęstą chmurą iskier."
    ),
    PLAGUE_CENSER(
        21, "Dzwonnik Zarazy", "Alchemik Krwawej Mgły",
        155f, 1.24f, 3.1f, false, false,
        "Lewitujący kapłan-alchemik ciskający po łuku paraboli kolby krwawej zarazy, które rozlewają żrące strefy na podłodze.",
        "Omijaj krwawe kałuże na posadzce i przerywaj rzut kolb serią krytów.",
        "KLASYFIKACJA XVII · TRUCICIEL KRYPT",
        "„Kadzidło w jego klatce nie pachnie mirrą — dymi gotowaną krwią i siarką.”",
        "Wygnańcy krypt alchemicznych, którzy noszą własne organy w miedzianych trybularzach. Każdy ich rzut zatruwa płytę areny na kilka cennych sekund."
    ),
    EXECUTIONER(
        22, "Kat Zaćmienia", "Mini-Boss · Egzekutor Nawy",
        610f, 1.72f, 4.25f, true, false,
        "Kolosalny oprawca z bliźniaczymi kosami. Doskakuje znad posadzki i ciska wielkie wirujące bumerangi półksiężyca, które wracają po łuku.",
        "Uważaj na powracające sierpy po uniku! Używaj Przełamania podczas jego zamachu, by zyskać czas.",
        "CZEMPION PROGU · OPRAWCA ZMIERZCHU",
        "„Pierwszy świst ostrza ostrzega. Drugi wraca zza twoich pleców.”",
        "Wykonawca najcięższych wyroków sprzed Zaćmienia, obdarzony żelaznymi łańcuchami i zakrzywionymi piłami, które tną powietrze dwukrotnie przy jednym rzucie."
    );

    val categoryLabel: String
        get() = when {
            isBoss -> "BOSS"
            isMiniBoss -> "MINI-BOSS"
            else -> "ZWYKŁY"
        }

    val sizeClassLabel: String
        get() = when {
            isBoss || radius >= 1.7f -> "KOLOS"
            radius >= 1.24f -> "DUŻY"
            radius <= 0.78f -> "MAŁY"
            else -> "ŚREDNI"
        }

    val attackFormLabel: String
        get() = when (this) {
            SQUID -> "Salwa pocisków"
            SPIDER -> "Szybka szarża"
            ORACLE -> "Krąg ognia"
            CULTIST -> "Potrójne sigile"
            WRAITH -> "Teleport + cięcie"
            JUGGERNAUT -> "Fala sejsmiczna"
            LEECH -> "Rój kontaktowy"
            SERAPH -> "Podwójny promień"
            SENTINEL -> "Krzyżowa wieża"
            HERALD -> "Doskok + deszcz kul"
            MATRIARCH -> "Przywołanie + wachlarz"
            INQUISITOR -> "Teleport + gwiazda"
            ARCHON -> "Pierścienie + burza"
            SAPPER -> "Wybuch samobójczy"
            MORTAR -> "Ostrzał paraboliczny"
            RIFTWEAVER -> "Zakrzywione igły"
            HARPOONER -> "Hak ściągający"
            GATEKEEPER -> "Plazma + wyłom"
            CINDER_MITE -> "Zygzak + detonacja"
            ASH_MARKSMAN -> "Snajperska igła"
            IRON_PHALANX -> "Tarcza + szarża"
            PLAGUE_CENSER -> "Kolby z trującą strefą"
            EXECUTIONER -> "Bumerang sierpowy"
        }

    val bestiaryThresholds: IntArray
        get() = when {
            isBoss -> intArrayOf(1, 3, 7)
            isMiniBoss -> intArrayOf(2, 5, 12)
            this == CULTIST || this == JUGGERNAUT || this == SENTINEL || this == SERAPH || this == IRON_PHALANX || this == PLAGUE_CENSER -> intArrayOf(10, 30, 70)
            else -> intArrayOf(15, 45, 100)
        }

    fun bestiaryTierFor(kills: Int): Int {
        val t = bestiaryThresholds
        return when {
            kills >= t[2] -> 3
            kills >= t[1] -> 2
            kills >= t[0] -> 1
            else -> 0
        }
    }

    fun bestiaryNextTargetFor(kills: Int): Int {
        val t = bestiaryThresholds
        return when {
            kills < t[0] -> t[0]
            kills < t[1] -> t[1]
            kills < t[2] -> t[2]
            else -> t[2]
        }
    }

    fun bestiaryBonusLabel(tier: Int): String {
        val lv = tier.coerceIn(0, 3)
        val eff = if (lv == 0) 1 else lv
        val prefix = if (lv == 0) "Próg I: " else ""
        return when (this) {
            SQUID -> "${prefix}+${eff * 5}% obr. przeciw latającym"
            SPIDER -> "${prefix}+${String.format(java.util.Locale.US, "%.2f", eff * 0.35f)} j. okna Idealnego Zrywu, +${eff * 4}% ULT"
            ORACLE -> "${prefix}+${eff * 5}% obr. krytycznych"
            CULTIST -> "${prefix}−${String.format(java.util.Locale.US, "%.1f", eff * 0.6f)} s Dzwonu, +${eff * 6}% Odłamków"
            WRAITH -> "${prefix}+${eff * 5}% szybkości ruchu i krótszy Zryw"
            JUGGERNAUT -> "${prefix}+${eff * 6}% obr. przeciw elitom i opancerzonym"
            LEECH -> "${prefix}+${eff * 4}% szybkostrzelności przeciw rojom"
            SERAPH -> "${prefix}−${eff * 7}% odnowienia Alt-Ognia"
            SENTINEL -> "${prefix}+${eff * 1.5f} j. zasięgu magnesu klejnotów"
            HERALD -> "${prefix}+${eff * 8}% obrażeń przeciw Mini-Bossom"
            MATRIARCH -> "${prefix}+${eff * 6}% obrażeń od strefy Dzwonu i Zrywu"
            INQUISITOR -> "${prefix}+${eff * 8}% obrażeń odbitych parowaniem"
            ARCHON -> "${prefix}+${eff * 7}% obr. w bossów, +${eff * 12} Odłamków za Archona"
            SAPPER -> "${prefix}+${eff * 5}% odporności na wybuchy i rozszczepienia"
            MORTAR -> "${prefix}+${eff * 6}% szybkości pocisków i zasięgu"
            RIFTWEAVER -> "${prefix}+${eff * 6}% szansy na krytyk w fazie zrywu"
            HARPOONER -> "${prefix}+${eff * 5}% obr. od broni na dystans"
            GATEKEEPER -> "${prefix}+${eff * 8}% obr. w bossów, +${eff * 15} Odłamków za Gatekeepera"
            CINDER_MITE -> "${prefix}+${eff * 6}% zasięgu detonacji Krwawych Urn"
            ASH_MARKSMAN -> "${prefix}+${eff * 5}% obrażeń na dużym dystansie"
            IRON_PHALANX -> "${prefix}+${eff * 15}% obrażeń od Przełamania tarcz"
            PLAGUE_CENSER -> "${prefix}+${eff * 6}% czasu trwania spowolnienia wrogów"
            EXECUTIONER -> "${prefix}+${eff * 7}% obr. przeciw Mini-Bossom i +${eff * 4}% mocy kryta"
        }
    }
}

enum class Artifact(
    val title: String,
    val desc: String,
    val accentHex: Long,
    val archiveCode: String,
    val originSource: String,
    val omenQuote: String,
    val loreText: String,
    val synergyHint: String
) {
    BASALT_HEART(
        "Serce Bazaltu",
        "+1 maks. tarcza i wybuch kolców przy ciosie",
        0xFF2DCAD9,
        "RELIKT I · KATEDRALNY",
        "Relikwiarz Areny · Mini-Bossy · Archon",
        "„Kamień nauczył się bić w chwili, gdy wchłonął pierwsze pęknięcie tarczy.”",
        "Skrystalizowany rdzeń wyrwany z piersi pierwotnego Kolosa. Kiedy tarcza posiadacza ulega naruszeniu, bazaltowe igły wystrzeliwują promieniście, przebijając napastników zanim cofną się w cień.",
        "Najmocniejsze ze Strażnikiem Progu (bazowo 4 tarcze) i ewolucją Odwetu Cierni."
    ),
    CROWN_OF_ASH(
        "Korona Żaru",
        "Płonąca aura pali pobliskich wrogów co sekundę",
        0xFFE89B3C,
        "RELIKT II · OFIARNY",
        "Herold Popiołu · Relikwiarz Areny",
        "„Kto wkłada obręcz żaru, nie potrzebuje pochodni — sam staje się pożogą.”",
        "Pęknięta diadema stopiona z brązu koksowników Otchłani. Unosi się tuż nad hełmem wędrowca, wypalając roje Pijawek i Pająków samym zbliżeniem.",
        "Tworzy niszczący pierścień ognia ze Żniwiarzem Popiołu i agresywnym Zrywem."
    ),
    VOID_PENDULUM(
        "Wahadło Pustki",
        "−18% czasu odnowienia Alt-Ognia, Dzwonu i Zrywu",
        0xFFC77DFF,
        "RELIKT III · CHRONO-OKKULT",
        "Arcyinkwizytor · Relikwiarz Areny",
        "„W katedrze bez słońca czas odmierza tylko drżenie mosiądzu.”",
        "Ciężarek wyrzeźbiony z czarnego szkliwa wahający się wbrew grawitacji. Jego ciche tykanie przyspiesza ładowanie wszystkich zaklęć i skraca czas między zrywami.",
        "Kluczowy relikt dla Kantora Dzwonu i taktyk opartych na ciągłym parowaniu Dzwonem."
    ),
    VAMPIRE_FANG(
        "Kieł Wampira",
        "Co 15 zabójstw regeneruje +1 tarczę",
        0xFFE83340,
        "RELIKT IV · KRWAWY",
        "Kapliczka Krwi · Matka Pająków",
        "„Każda zgaszona iskra wroga przedłuża oddech twojej tarczy o jedną sekundę.”",
        "Złamany kieł pradawnej bestii spod katakumb, wciąż ciepły w dotyku. Wchłania resztki esencji z pokonanych rojem sług, spajając pęknięcia w pancerzu.",
        "Kumuluje się z pasywką Żniwiarza Popiołu i perkiem Krwiożercy podczas fal Pijawek."
    ),
    STORM_EYE(
        "Oko Burzy",
        "Trafienia krytyczne wywołują łańcuchową błyskawicę",
        0xFF39D2C0,
        "RELIKT V · AETHERYCZNY",
        "Relikwiarz Areny · Archon Zaćmienia",
        "„Gdy źrenica pęka na ułamek sekundy, wyładowanie szuka najbliższego serca.”",
        "Szklana soczewka ze szczytu Wyroczni, zamknięta w srebrnej oprawie. Każdy krytyczny cios otwiera wyładowanie łukowe przeskakujące po stłoczonych wrogach.",
        "Dewastujące w połączeniu z Kustoszem Lancy (2× kryt) i Ołtarzem Alchemika."
    ),
    BLOOD_CHALICE(
        "Krwawy Kielich",
        "+38% obrażeń gdy posiadasz ≤ 1 tarczę",
        0xFFD92638,
        "RELIKT VI · POKUTNY",
        "Kapliczka Krwi · Mini-Bossy",
        "„Im cieńsza ściana między życiem a nicością, tym ostrzejsza stal.”",
        "Rytualny kielich z ciemnego brązu, który napełnia się jedynie w obliczu agonii. Kiedy zostaje ostatnia tarcza, broń wibruje karmazynowym ogniem.",
        "Stworzony dla Pokutnika (pasywka przy 1 tarczy daje łącznie ponad +80% obrażeń)."
    ),
    SHADOW_FEATHER(
        "Pióro Cienia",
        "+1 dodatkowy skok w powietrzu (potrójny skok)",
        0xFF9D4EDD,
        "RELIKT VII · ETAPOWY",
        "Relikwiarz Areny · Serafini",
        "„Upadłe anioły nie spadały z nieba — schodziły po niewidzialnych stopniach.”",
        "Zwęglona lotka Upadłego Serafina zachowująca ułamek dawnej lewitacji. Pozwala zmienić kierunek wysoko nad falami uderzeniowymi Archona i Kolosa.",
        "Daje pełne bezpieczeństwo nad falami Herolda i umożliwia ataki z góry Moździerzem."
    ),
    GLASS_LANCE(
        "Szklana Lanca",
        "+32% obrażeń i +1 przebicie",
        0xFFFFCF75,
        "RELIKT VIII · PRYZMATYCZNY",
        "Relikwiarz Areny · Wybory Artefaktów",
        "„Ostrze tak cienkie, że przecina cień zanim dotrze do ciała.”",
        "Kruchliwy odłamek pryzmatu Zaćmienia o krawędzi ostrej jak promień. Zwiększa surową moc każdego strzału i pozwala kulom przechodzić na wylot przez szeregi.",
        "Wzmacnia zarówno pojedyncze strzały Lancy Próżni, jak i grad pocisków Żniwiarza."
    ),
    ECLIPSE_CLOCK(
        "Zegar Zaćmienia",
        "Idealny Zryw dłużej spowalnia czas i rani wrogów",
        0xFFE89B3C,
        "RELIKT IX · TEMPORALNY",
        "Relikwiarz Areny · Pylony Zaćmienia",
        "„Kto uciekł przed ciosem o szerokość włosa, kradnie wrogom całe uderzenie serca.”",
        "Zatrzymany zegar słoneczny ze wskazówkami z kości słoniowej. Rozszerza okno Idealnego Zrywu i uwalnia rozbłysk raniący ścigające cię cienie.",
        "Znakomite z Wędrowcem oraz przy walce z Pająkami i Arcyinkwizytorem."
    ),
    MARTYR_SEAL(
        "Pieczęć Męczennika",
        "Pęknięcie tarczy wywołuje falę ogłuszającą wrogów",
        0xFFE83340,
        "RELIKT X · OBRONNY",
        "Kapliczka Krwi · Strażnicy Katedry",
        "„Upadek na kolana bywa tylko sygnałem do kontrofensywy.”",
        "Żelazny sygnet noszony przez obrońców dolnej nawy. W chwili utraty tarczy uwalnia czystą falę dźwiękową, dając bezcenne półtorej sekundy na odskok.",
        "Ratuje życie w trybie Otchłań i pozwala natychmiast przejść do kontrataku Alt-Ogniem."
    ),
    ALCHEMIST_ORB(
        "Sfera Alchemika",
        "+40% XP z klejnotów i +5 j. magnesu",
        0xFF2DCAD9,
        "RELIKT XI · ALCHEMICZNY",
        "Relikwiarz Areny · Wieże Żaru",
        "„Popiół i kryształ duszy przyciągają się jak żelazo i magnes Dzwonu.”",
        "Wirująca szklana kula z płynnym złotem i rtęcią. Rozciąga pole magnetyczne wokół postaci i destyluje więcej wiedzy z każdego upuszczonego klejnotu.",
        "Pozwala błyskawicznie zdobywać wyższe poziomy Ewolucji i Paktów we wczesnych falach."
    ),
    EXECUTIONER_MARK(
        "Piętno Kata",
        "+25% obrażeń przeciw elitom, mini-bossom i bossom",
        0xFFFFB703,
        "RELIKT XII · SUWERENNY",
        "Archon Zaćmienia · Mini-Bossy",
        "„Znak wypalony w brązie oznacza cele zbyt potężne, by zginąć przypadkiem.”",
        "Starożytna pieczęć katedralnych egzekutorów, reagująca na aurę elit i władców Otchłani. Kieruje pełen impet pocisków prosto w najgroźniejsze byty na arenie.",
        "Obowiązkowe wzmocnienie na fazy Archona Zaćmienia oraz fale Pancernej i Krwawej Elity."
    ),
    SHATTER_PRISM(
        "Pryzmat Rozłamu",
        "+55% obr. Rozłamu i Wyroku, +12% szansy kryta",
        0xFF56CFE1,
        "RELIKT XIII · KRYSTALICZNY",
        "Relikwiarz Areny · Wyrwa Rozłamu",
        "„Gdy mróz spotka piętno, skorupa pęka z hukiem rozbitego witrażu.”",
        "Trójścienny kryształ wycięty z północnego okna Katedry. Skupia sprzeczne klątwy — spowolnienie i naznaczenie — w jedną niszczycielską detonację światła.",
        "Kluczowy artefakt pod kombinację ROZŁAM (Spowolnienie + Piętno) oraz WYROK (Kryt w ogłuszenie)."
    ),
    THUNDER_RELIQUARY(
        "Relikwiarz Gromu",
        "Co 4. strzał uwalnia dodatkowy łańcuch błyskawic",
        0xFFFFD166,
        "RELIKT XIV · BURZOWY",
        "Kapliczka Relikwii · Mini-Bossy",
        "„Kość świętego alchemika wciąż pamięta smak pioruna.”",
        "Miedziana kasetka okuta w runy przewodnictwa. Każda czwarta salwa ładuje powietrze łukiem elektrycznym, który automatycznie szuka kolejnych wrogów.",
        "Niesamowicie wzmacnia szybkostrzelne bronie: Karabinek Zaćmienia, Karabin Relikwii i Glewię Burzy."
    ),
    ABYSS_THORN(
        "Cierń Otchłani",
        "Trafieni przez Dzwon i wrogowie w aurze otrzymują Piętno",
        0xFFC77DFF,
        "RELIKT XV · CIERNIOWY",
        "Odźwierny Progu · Kapliczka Krwi",
        "„Nawet dotknięcie dźwięku zostawia ranę, którą widzi ostrze.”",
        "Czarny kolec wyrwany z bramy zewnętrznej nawy. Naznacza każdego wroga objętego falą Dzwonu lub płonącą aurą, ułatwiając wywoływanie Rozłamu.",
        "Idealnie współgra z Kantorem Dzwonu, Kadzielnicą Popiołu i Ewolucją Płomień Katedry."
    ),
    SUN_DIADEM(
        "Diadem Słońca",
        "Riposta trwa +2 s dłużej i daje +18% obr. oraz +20% prędkości",
        0xFFFF9F1C,
        "RELIKT XVI · SOLARNY",
        "Relikwiarz Areny · Parowania",
        "„Złoty krąg pamięta sekundę, w której nie dałeś się złamać.”",
        "Fragment dawnej korony słonecznej odnaleziony pod popiołem ołtarza. Po każdym Idealnym Zrywie lub Parowaniu Dzwonem utrzymuje żar kontrataku.",
        "Nagradza agresywną grę w uniki i parowanie — zamienia obronę w serię niszczycielskich krytów."
    ),
    CRYO_RELIQUARY(
        "Kryształ Wiecznego Szronu",
        "+30% czasu spowolnienia i eksplozja sopli lodu przy Przełamaniu",
        0xFF72EFDD,
        "RELIKT XVII · MROŹNY",
        "Relikwiarz Areny · Kat Zaćmienia",
        "„Nawet ogień pod posadzką Katedry milknie, gdy dotknie go szron pustki.”",
        "Szklany odłamek zachowany w północnej nawie. Wydłuża każde spowolnienie na wrogach i rozrzuca wachlarz lodowych igieł przy każdym Przełamaniu pancerza.",
        "Genialny z Relikwiarzem Mrozu, Palownikiem Katedry oraz synergią Wieczna Zima."
    ),
    BLOOD_URN_SEAL(
        "Pieczęć Krwawych Urn",
        "+40% zasięgu i obr. detonacji Urn Areny oraz leczenie poczytalności",
        0xFFE83340,
        "RELIKT XVIII · OFIARNY",
        "Relikwiarz Areny · Mini-Bossy",
        "„Stare naczynia nie pękają na darmo — każde rozbicie budzi głód samej areny.”",
        "Sygnet strażników relikwiarzy, podsycający niestabilny żar w glinianych urnach rozstawionych wokół nawy. Ich rozbicie oczyszcza umysł i podpala hordę.",
        "Współgra ze wszystkimi broniami obszarowymi oraz synergią Alchemia Urn."
    )
}

enum class LoreChapter(
    val romanNumeral: String,
    val title: String,
    val classification: String,
    val epigraph: String,
    val chronicle: String,
    val fieldNote: String,
    val accentHex: Long,
    val artPlateOrdinal: Int
) {
    ECLIPSE_OVER_CATHEDRAL(
        "I",
        "Zaćmienie Nad Katedrą",
        "KSIĘGA POCZĄTKU · ARCHIWUM KATEDRY",
        "„Nie słońce zgasło tamtego wieczoru — to czarna źrenica otworzyła się nad iglicami i wypiła kolory świata.”",
        "Przed Zaćmieniem Zatopiona Katedra była jedynie latarnią żeglarzy na krawędzi bazaltowego morza. Gdy niebo rozdarł purpurowy horyzont, kamienne łuki stężały w bezczasie, a koksowniki zaczęły płonąć ogniem karmionym popiołem dawnych modlitw. Od tamtej pory każdy, kto przekroczy Próg, słyszy jedynie wiatr niosący echa dawnych chórów.",
        "Zwróć uwagę na arenę Katedra Dzwonu: łuki i sztandary nadają kierunek orientacji podczas szybkich Zrywów.",
        0xFFC77DFF,
        0
    ),
    GREAT_BELL_OF_VOID(
        "II",
        "Wielki Dzwon Próżni",
        "LITURGIA ODRZUTU · KSIĘGA DŹWIĘKU",
        "„Spiż nie słucha modlitw. Spiż pamięta tylko uderzenie, które łamie wrogie pociski w locie.”",
        "Zawieszony piętnaście sążni ponad środkiem areny Dzwon odlano z przetopionych mieczy i dzwonków pokutnych. Jego dźwięk nie rozchodzi się w powietrzu — rozcina czasoprzestrzeń koncentryczną falą, odwracając pęd wystrzelonych przeciw wędrowcowi sigili i zamieniając gniew wrogów w broń przeciw nim samym.",
        "Uderzenie Dzwonem w chwili lotu ametystowej gwiazdy Arcyinkwizytora lub salwy Kultystów odbija je ze zwielokrotnioną mocą krytyczną.",
        0xFFE89B3C,
        1
    ),
    CANON_OF_SEVEN_ASHES(
        "III",
        "Siedmiu Wybrańców Progu",
        "REJESTR ZBROJOWNI · ZAPIS KLAS",
        "„Każdy przyszedł z innym orężem i innym grzechem, lecz wszyscy płacą tym samym popiołem.”",
        "W kronikach przetrwały imiona siedmiu archetypów: od Wędrowca i Kustosza Lancy przez Kantora Dzwonu aż po Pokutnika igrającego ze śmiercią na jednej tarczy. Każdy może chwycić dowolną z szesnastu relikwiowych broni w Zbrojowni, łącząc własną pasywkę i ULT z unikalnym strzałem alternatywnym.",
        "Eksperymentuj z zamianą broni w menu: np. Strażnik Progu z Lancą Próżni lub Pokutnik z Krwawym Moździerzem zmieniają tempo całej wyprawy.",
        0xFF2DCAD9,
        3
    ),
    BLOOD_PYLONS_AND_SHARDS(
        "IV",
        "Pylony i Cykl Popiołu",
        "TRAKTAT OŁTARZOWY · MECHANIKA PYLONU",
        "„Krew wsiąka w bazalt, lecz żar z niej wydobyty karmi odłamki dla następnego wcielenia.”",
        "Na Ołtarzu Zaćmienia cztery starożytne pylony pulsują karmazynowym światłem. Zbliżenie się do nich przyspiesza regenerację superumiejętności, lecz przyciąga elitarną straż. Po śmierci śmiertelna powłoka rozpada się w popiół, a zebrane Odłamki Popiołu pozostają na Ołtarzu ulepszeń na zawsze.",
        "Odwiedzaj zakładkę OŁTARZ w Opcjach po każdym biegu, by na stałe wzmacniać moc, szybkostrzelność i dodatkowe Przelosowania.",
        0xFFE83340,
        2
    ),
    ANATOMY_OF_ARCHON(
        "V",
        "Anatomia Archona",
        "RAPORT NAJWYŻSZY · BYT XII",
        "„Gdy pierwsza skorupa pęka, niebo otwiera się szerzej — i wtedy zaczyna się prawdziwy sąd.”",
        "Archon Zaćmienia nie jest zwykłym władcą hordy: jest żywą pieczęcią utrzymującą wyrwę nad bazaltową platformą. W pierwszej fazie bada intruza precyzyjnymi salwami; poniżej połowy zdrowia przechodzi w stan wściekłości, otaczając platformę wirującymi pierścieniami ognia i wzywając posiłki.",
        "Obserwuj pierścienie telegrafowania ataku nad głowami Mini-Bossów i Archona — rosnący czerwony sigil daje dokładny czas na Zryw.",
        0xFFFFB703,
        2
    ),
    FORGOTTEN_RELIQUARY(
        "VI",
        "Przymierza i Przeobrażenia",
        "KODEKS HERETYCKI · EWOLUCJE I PAKTY",
        "„Zwykła stal rdzewieje w popiele. Dopiero pakt ze strachem daje broni głos.”",
        "Zebrane z pokonanych wrogów klejnoty budzą w broni ukryte ścieżki: od błyskawic łańcuchowych po Pakt Cienia przyspieszający serie. Najsilniejsze Relikty drzemią jednak w kapliczkach areny oraz w ciałach Mini-Bossów — ich zdobycie potrafi całkowicie odwrócić losy beznadziejnej fali.",
        "Kontrakty fal i kapliczki pojawiające się na arenie przyspieszają zdobywanie Odłamków oraz rzadkich Artefaktów.",
        0xFF39D2C0,
        0
    ),
    KEEPER_OF_BLACK_GATE(
        "VII",
        "Odźwierny Czarnej Bramy",
        "RAPORT PROGU · STRAŻNIK WYŁOMU",
        "„Nie strzeże wejścia przed tobą. Strzeże Otchłani przed tym, by nie wylała się na ostatni bastion.”",
        "Kiedy pękła pierwsza pieczęć Archona, spoza progu wyłonił się Odźwierny Progu — kolos zakuty w kluczowe płyty bramy z łańcuchami z ciemnego brązu. W przeciwieństwie do latającego Archona nie cofa się przed ogniem: przywołuje plazmę pustki i ściska arenę falami uderzeniowymi.",
        "Jego druga faza zwiększa tempo salw i otwiera wyłomy — trzymaj w zapasie Dzwon do parowania ciężkich kul.",
        0xFF2DCAD9,
        2
    ),
    ALCHEMY_OF_STORM(
        "VIII",
        "Alchemia Burzy i Żaru",
        "TRAKTAT ISKIER · KUŹNIA GLEWII",
        "„Piorun zamknięty w brązie nie pyta o cel — szuka najbliższego serca pełnego popiołu.”",
        "Dawni inżynierowie nawy wpletli w Glewii Burzy przewody z rtęciowej miedzi, by chwytać wyładowania krążące wokół iglic Zaćmienia. Każda iskra wywołana na arenie wzmacnia kolejne uderzenie łańcuchowe, a krytyczne trafienie w ogłuszonego wroga otwiera złotą ranę Wyroku.",
        "Łącz Glewię Burzy z Relikwiarzem Gromu i Mutatorem Burza Wyładowań, aby zalać hordę piorunami.",
        0xFF56CFE1,
        3
    ),
    ORDER_OF_ASH_CENSER(
        "IX",
        "Zakon Kadzielnicy Popiołu",
        "KRONIKA DYMU · RYTY OŁTARZOWE",
        "„Dym nie gasi ognia. Dym uczy płomień, jak dusić tych, którzy zapomnieli oddychać.”",
        "Mnisi z dolnych krypt nosili ciężkie kadzielnice z kutego żelaza zamiast tarcz. Rozżarzony popiół unoszący się wokół nich oblepiał pancerze demonów, spowalniając ich krok i odsłaniając szczeliny pod kolejne ciosy.",
        "Krąg Kadzidła świetnie kontroluje szybkie roje i przygotowuje wrogów pod natychmiastowy ROZŁAM.",
        0xFFFF8C42,
        1
    ),
    RITUAL_OF_SHATTER(
        "X",
        "Rytuał Rozłamu i Wyroku",
        "KSIĘGA TAKTYKI · KOMBINACJE STATUSÓW",
        "„Kto spowolni cień, a potem naznaczy go krwią, ten rozbije nawet granitowy pancerz.”",
        "Kronikarze odkryli dwie święte reakcje w walce przeciw mrokowi. ROZŁAM następuje, gdy wróg jest jednocześnie spowolniony i naznaczony piętnem — energia eksploduje błękitno-złotym odłamkiem raniącym całą okolicę. WYROK spada na ogłuszone ofiary, mnożąc siłę trafień krytycznych.",
        "Po Idealnym Zrywie lub Parowaniu zyskujesz krótką Ripostę (+35% kryta i +25% obr.) — wykorzystaj ją!",
        0xFFFFD166,
        0
    ),
    FALL_OF_OUTER_NAVE(
        "XI",
        "Upadek Zewnętrznej Nawy",
        "ŚWIADECTWO POPIOŁU · ARCHIWUM WOJNY",
        "„Najpierw pękły witraże. Potem zamilkły organy. Na końcu zaczął mówić sam kamień.”",
        "Saperzy, Moździerze i Rozpruwacze Wyrw należały niegdyś do oblężniczej gwardii Katedry. Po dotknięciu czarnego światła ich pancerze stopiły się z brązem koksowników, a każdy oddech zamienił w dymiącą żywicę. Nadal jednak poruszają się w szyku, jakby oczekiwały rozkazu, który nigdy nie nadejdzie.",
        "Uważaj na krzyżowy ogień Saperów i Harpunników — wykorzystuj kolumny Katedry i potrójny skok.",
        0xFFE83340,
        1
    ),
    LITANY_OF_SHATTERED_SUN(
        "XII",
        "Litania Pękniętego Słońca",
        "OSTATNI ZWÓJ · PIEŚŃ PROGU",
        "„Dopóki bije jeden dzwon i jedna tarcza trwa, noc nie zamknie ostatniej bramy.”",
        "Najstarszy zwój znaleziony w fundamentach ołtarza kończy się bez ostatniego wersu. Wedle legendy ma go dopisać ten, kto przejdzie przez wszystkie kręgi fal, odkuje dziesięć broni z popiołu i uciszy zarówno Archona, jak i Odźwiernego w jednej nieprzerwanej próbie.",
        "Każdy nowy rekord serii (15, 30, 50, 75...) nagradza Cię zastrzykiem energii ULT i falą oczyszczenia.",
        0xFFFF9F1C,
        2
    )
}

enum class ArenaMutator(
    val title: String,
    val shortBadge: String,
    val desc: String
) {
    NONE("Cisza przed Burzą", "", "Standardowe prawa Otchłani"),
    BLOOD_FRENZY("Krwawy Przypływ", "KRWAWA FALA", "+25% tempa wrogów i +25% twoich obrażeń"),
    LOW_GRAVITY("Niska Grawitacja", "NISKA GRAW.", "Wyższe skoki i dłuższy czas w powietrzu"),
    STORM_SURGE("Burza Wyładowań", "BURZA ISKIER", "Krytyki częściej przeskakują między wrogami"),
    ELITE_SWARM("Rój Elit", "RÓJ ELIT", "Więcej elit oraz obfitsze dropy klejnotów"),
    ECLIPSE_HASTE("Pośpiech Zaćmienia", "POŚPIECH", "−25% czasu odnowienia Alt-Ognia i Zrywu"),
    SHATTER_RIFT("Wyrwa Rozłamu", "ROZŁAM +60%", "Efekty Rozłamu i Wyroku zadają +60% obrażeń"),
    IRON_AEGIS("Żelazna Egida", "EGIDA", "Dzwon i Riposta dają dłuższe ogłuszenie oraz +15% kryta")
}

enum class UpgradeRarity(val label: String, val accentHex: Long) {
    COMMON("ZWYKŁY", 0xFFD9CDBA),
    RARE("RZADKI", 0xFF2DCAD9),
    EPIC("EPICKI", 0xFFC77DFF),
    CURSED("PRZEKLĘTY", 0xFFE83340)
}

enum class EliteAffix(val label: String, val colorHex: Long) {
    NONE("", 0x00000000),
    ARMORED("Pancerna", 0xFF2DCAD9),
    FRENZIED("Szalona", 0xFFFFB703),
    BLOOD("Krwawa", 0xFFE83340)
}

enum class StatusFlags(val bit: Int) {
    PIERCED(1),
    SLOWED(2),
    MARKED(4),
    STUNNED(8)
}

enum class ChoiceKind {
    EVOLUTION,
    PACT,
    SYNERGY,
    ARTIFACT
}

enum class SynergyDef(
    val title: String,
    val partA: String,
    val partB: String,
    val effectSummary: String,
    val accentHex: Long
) {
    BLOOD_LANCE(
        "Krwawa Lanca",
        "Lanca",
        "Pakt Krwi",
        "+28% obr. · +1 przebicie · zabójstwa przebiciem wywołują Krwawy Wybuch AoE",
        0xFFE83340
    ),
    BELL_JUDGMENT(
        "Sąd Dzwonu",
        "Echo Dzwonu",
        "Korona Bazaltu",
        "−1.5 s odnowienia Dzwonu · Dzwon uderza podwójnie i odnawia pełną tarczę",
        0xFFC77DFF
    ),
    EMBER_STORM(
        "Burza Żaru",
        "Żar Serii",
        "Grzmot Serii",
        "+20% szybkostrzelności · iskry łańcuchowe skaczą aż na 4 wrogów",
        0xFFFFB703
    ),
    NIGHT_ECLIPSE(
        "Nocne Zaćmienie",
        "Gwiazda",
        "Pakt Cienia",
        "+8 j. magnesu · +12% szybkości · piętnowani wrogowie dają +2.5% ULT",
        0xFF2DCAD9
    ),
    ALCHEMIST_JUDGMENT(
        "Sąd Alchemika",
        "Rytm Alchemii",
        "Odłamek Relikwii",
        "−22% CD Alt-Ognia · +25% obr. Alt · Alt-Ogień wypuszcza 2 pociski tropiące",
        0xFFFFCF75
    ),
    GOLDEN_VAMPIRE(
        "Złoty Krwiopijca",
        "Krwiopijca",
        "Furia Krawędzi",
        "+18% obr. · odnawia tarczę co 12 zabójstw (+1 tarcza natychmiast)",
        0xFFD92638
    ),
    IMMORTAL_BASTION(
        "Nieśmiertelny Bastion",
        "Tarcza Fazowa",
        "Mistrz Dzwonu",
        "+1 maks. tarcza · parowanie Dzwonem skraca CD Alt-Ognia o 50%",
        0xFF2DCAD9
    ),
    SHARD_STORM(
        "Burza Odłamków",
        "Płomień Katedry",
        "Zguba Kolosów",
        "+22% obr. · aura Płomienia Katedry zadaje kryty elity i bossom",
        0xFFE89B3C
    ),
    PRISM_RICOCHET(
        "Pryzmat Odbicia",
        "Odbicie Pustki",
        "Grot Zaćmienia",
        "+20% mocy krytów · przebijający strzał rozszczepia rykoszetujący pocisk",
        0xFF2DCAD9
    ),
    FROST_CATACLYSM(
        "Lodowy Kataklizm",
        "Mroźna Nova",
        "Sierp",
        "+18% obr. · spowolnieni wrogowie otrzymują +28% dodatkowych obrażeń",
        0xFF39D2C0
    ),
    BLOOD_ECHO(
        "Krwawy Pogłos",
        "Pogłos Relikwii",
        "Rozbłysk Krwi",
        "Alt-Ogień piętnuje trafionych · zabicie piętnowanego wywołuje Krwawą Novę",
        0xFFE83340
    ),
    ORACLE_HEART(
        "Serce Wyroczni",
        "Oko Zagłady",
        "Bliźniacze Strzały",
        "+10% szansy kryta · każde trafienie krytyczne ładuje +5% Alt-Ognia",
        0xFFFFC86B
    ),
    ETERNAL_LOOP(
        "Pętla Wieczności",
        "Pętla Zaćmienia",
        "Kaskada Żaru",
        "+15% szybkostrzelności · zabicie Elity lub Bossa wydłuża ULT o +1.2 s",
        0xFFC77DFF
    ),
    PHANTOM_FLIGHT(
        "Widmowy Lot",
        "Krok Cienia",
        "Taniec Pustki",
        "+12% prędkości ruchu · Zryw uwalnia raniącą falę próżni",
        0xFF39D2C0
    ),
    SHATTER_STORM(
        "Burza Rozłamu",
        "Rdzeń Rozłamu",
        "Pieczęć Mrozu",
        "ROZŁAM ma większy zasięg (+3.5 j.) i spowalnia trafione cele",
        0xFF56CFE1
    ),
    THUNDER_SENTENCE(
        "Wyrok Gromu",
        "Włócznia Gromu",
        "Sąd Katowski",
        "+15% mocy kryta · WYROK uwalnia dodatkowo błyskawicę łańcuchową",
        0xFFFFD166
    ),
    ASH_RELIQUARY(
        "Relikwiarz Popiołu",
        "Kadzidło Popiołu",
        "Pakt Popiołu",
        "Aura spowalnia i piętnuje wrogów, ułatwiając seryjny ROZŁAM",
        0xFFFF8C42
    ),
    ECLIPSE_REAPER(
        "Żniwiarz Zaćmienia",
        "Ostrze Półksiężyca",
        "Piętno Cienia",
        "+20% obr. · co 5. strzał wysyła przebijający półksiężyc pustki",
        0xFFC77DFF
    ),
    SOLAR_RIPOSTE(
        "Słoneczna Riposta",
        "Złota Riposta",
        "Odłamek Relikwii",
        "Riposta skraca CD Alt-Ognia i wzmacnia każdy kryt o +25%",
        0xFFFF9F1C
    ),
    IRON_BREAKER(
        "Młot Przełamania",
        "Pogromca Tarcz",
        "Sąd Katowski",
        "+22% obr. · Przełamanie zadaje +45% obr. AoE i odnawia +25% Alt-Ognia",
        0xFFE07A5F
    ),
    RIME_SHATTER(
        "Wieczna Zima",
        "Lodowy Oddech",
        "Pieczęć Mrozu",
        "+14% szansy kryta · trafienia krytyczne zamrażają i spowalniają obszarowo",
        0xFF72EFDD
    ),
    URN_PYROMANCY(
        "Alchemia Urn",
        "Płomień Katedry",
        "Rozbłysk Krwi",
        "Rozbite Urny zadają 2× obr., piętnują wrogów i ładują +10% ULT",
        0xFFE83340
    ),
    AETHER_ASCENSION(
        "Wzniesienie Eteru",
        "Wektor Eteru",
        "Taniec Pustki",
        "+20% dodatkowych obrażeń podstawowych w powietrzu",
        0xFF78DCCC
    ),
    WINTER_JUDGMENT(
        "Wyrok Zimy",
        "Echo Klepsydry",
        "Pieczęć Mrozu",
        "+12% obrażeń przeciw już spowolnionym wrogom",
        0xFF91C9FF
    );

    fun matches(evolutions: Collection<String>, pacts: Collection<String>): Boolean {
        val hasA = evolutions.contains(partA) || pacts.contains(partA)
        val hasB = evolutions.contains(partB) || pacts.contains(partB)
        return hasA && hasB
    }

    companion object {
        fun byTitle(title: String): SynergyDef? = entries.firstOrNull { it.title == title }
    }
}

enum class MetaUpgrade(
    val title: String,
    val desc: String,
    val baseCost: Int,
    val costStep: Int,
    val maxRank: Int,
    val accentHex: Long
) {
    EMBER_POWER("Żar Ofiary", "+6% obrażeń za poziom", 40, 35, 5, 0xFFE83340),
    RITUAL_HASTE("Rytm Rytuału", "+5% szybkostrzelności za poziom", 45, 40, 5, 0xFFE89B3C),
    WARD_SHELL("Pancerz Bazaltu", "+1 maks. tarcza (poz. 3 i 5)", 90, 90, 5, 0xFF2DCAD9),
    SOUL_MAGNET("Przyciąganie Popiołu", "+2 j. zasięgu klejnotów", 35, 30, 5, 0xFFFFCF75),
    BELL_ECHO("Głos Dzwonu", "−1.1 s odnowienia Dzwonu", 55, 45, 5, 0xFFC77DFF),
    ECLIPSE_WILL("Wola Zaćmienia", "+12% startowego ULT", 40, 35, 5, 0xFF39D2C0),
    CRIT_MASTERY("Oko Kata", "+6% szansy i mocy trafień krytycznych", 45, 40, 5, 0xFFFFB703),
    ALCHEMIST_ALT("Alchemia Strzału", "−8% odnowienia i +10% obr. Alt-Ognia", 50, 45, 5, 0xFF2DCAD9),
    GREED_SHARDS("Relikwia Popiołu", "+12% Odłamków Popiołu (poz. 3: +1 Przelosowanie)", 65, 55, 5, 0xFFC77DFF)
}

data class UpgradeOption(
    val id: String,
    val kind: ChoiceKind,
    val branch: String,
    val title: String,
    val description: String,
    val accentHex: Long,
    val rarity: UpgradeRarity = UpgradeRarity.COMMON
)

enum class ForgedRune(
    val title: String,
    val subtitle: String,
    val cost: Int,
    val targetWeapon: WeaponDef,
    val synergyName: String,
    val bonusDesc: String,
    val accentHex: Long
) {
    BLOOD_LANCE(
        "Runa Krwawej Lancy", "Katalizator Lancy i Pustki",
        75, WeaponDef.VOID_LANCE, "Lanca Przeznaczenia",
        "+15% startowych obrażeń Lancy i faworyzacja ewolucji Przebicia",
        0xFF2DCAD9
    ),
    BELL_RESONANCE(
        "Runa Rezonansu Dzwonu", "Katalizator Fal Dźwiękowych",
        85, WeaponDef.BELL_CANTOR, "Sąd Dzwonu",
        "+20% obszaru fali Dzwonu i startowe odnowienie −1.5 s",
        0xFFC77DFF
    ),
    EMBER_TYPHOON(
        "Runa Burzy Żaru", "Katalizator Relikwii Płomienia",
        70, WeaponDef.RELIC_RIFLE, "Płomień Szlaku",
        "+1 pocisk na serię i natychmiastowy bonus do Żaru Serii",
        0xFFE89B3C
    ),
    ECLIPSE_NOVA(
        "Runa Zaćmienia Gwiazd", "Katalizator Złotych Promieni",
        80, WeaponDef.SUNBURST_CARBINE, "Nocne Zaćmienie",
        "+2 samonaprowadzające groty przy wystrzale Alt-Ognia",
        0xFFFFC86B
    ),
    MORTAR_PENITENCE(
        "Runa Pokuty Moździerza", "Katalizator Ciężkiego Wybuchu",
        90, WeaponDef.BLOOD_MORTAR, "Krwawy Zmierzch",
        "+35% promienia wybuchu pocisków i spowolnienie trafionych wrogów",
        0xFFE83340
    ),
    BASTION_AEGIS(
        "Runa Egidy Bastionu", "Katalizator Tarczy Bazaltu",
        85, WeaponDef.BASTION_STAFF, "Nieśmiertelny Bastion",
        "Pociski Alt-Egidy odbijają 100% wrogiego ognia i natychmiast ładują tarczę",
        0xFF39D2C0
    ),
    STORM_CONDUIT(
        "Runa Przewodnika Burzy", "Katalizator Glewii Gromu",
        85, WeaponDef.STORM_GLAIVE, "Wyrok Gromu",
        "+18% szybkości i mocy piorunów Glewii Burzy oraz startowe łańcuchy",
        0xFF56CFE1
    ),
    ASH_INCENSE(
        "Runa Kadzidła Popiołu", "Katalizator Kadzielnicy Ognia",
        80, WeaponDef.ASH_CENSER, "Relikwiarz Popiołu",
        "Startowa aura żaru i silniejsze spowolnienie dymem Kadzielnicy",
        0xFFFF8C42
    ),
    ECLIPSE_HARVEST(
        "Runa Żniwa Zaćmienia", "Katalizator Kosy Półksiężyca",
        90, WeaponDef.ECLIPSE_SCYTHE, "Żniwiarz Zaćmienia",
        "+1 przebicie i +15% obrażeń półksiężyców Kosy Zaćmienia",
        0xFFC77DFF
    ),
    IMPALE_ANCHOR(
        "Runa Kotwicy Katedry", "Katalizator Palownika i Przełamania",
        85, WeaponDef.IMPALE_REPEATER, "Młot Przełamania",
        "+18% obr. harpunów i gwarantowane Przełamanie tarcz co 3. strzał",
        0xFFE07A5F
    ),
    RIME_CRYSTAL(
        "Runa Wiecznego Szronu", "Katalizator Relikwiarza Mrozu",
        85, WeaponDef.RIME_CONDUIT, "Wieczna Zima",
        "Odłamki lodu zadają +16% obr. i wyzwalają mrożący krąg przy trafieniu",
        0xFF72EFDD
    ),
    PRISM_REFLECTION(
        "Runa Odbicia Pryzmatu", "Katalizator Rozszczepiacza",
        90, WeaponDef.PRISM_SPLITTER, "Pryzmat Odbicia",
        "+1 odbicie od ścian/kolumn dla kul Rozszczepiacza Zaćmienia",
        0xFFFFD166
    ),
    RIPPER_BLEED(
        "Runa Krwawej Piły", "Katalizator Piły Pokutnej",
        95, WeaponDef.PENANCE_RIPPER, "Żniwiarz Zaćmienia",
        "+1 przebicie i szersze odbicia ostrzy Piły Pokutnej",
        0xFFF72585
    )
}

enum class WeaponSkin(
    val title: String,
    val description: String,
    val cost: Int,
    val accentHex: Long,
    val tintR: Float,
    val tintG: Float,
    val tintB: Float,
    val glowR: Float,
    val glowG: Float,
    val glowB: Float,
    val metallicBoost: Float,
    val glowScale: Float
) {
    BLACKENED_IRON(
        "Czernione Żelazo", "Kute w sadzy i oleju — surowy standard Otchłani.",
        0, 0xFF8E8D96,
        1.00f, 1.00f, 1.00f,
        1.00f, 0.90f, 0.78f,
        0.00f, 1.00f
    ),
    BONE_RELIQUARY(
        "Kościany Relikwiarz", "Bielona kość katakumb oprawiona w matowy mosiądz.",
        90, 0xFFD9CDB8,
        1.68f, 1.54f, 1.28f,
        1.15f, 1.05f, 0.86f,
        -0.18f, 0.85f
    ),
    FORGE_RUST(
        "Rdza Kuźni", "Spieczone żelazo i miedziana patyna spod kowadła.",
        110, 0xFFB85A34,
        1.42f, 0.78f, 0.56f,
        1.35f, 0.56f, 0.24f,
        0.22f, 1.10f
    ),
    COAGULATED_BLOOD(
        "Skrzepła Krew", "Ciemna emalia zakrzepłej posoki i zimnej stali.",
        140, 0xFFA6262E,
        1.32f, 0.44f, 0.46f,
        1.65f, 0.22f, 0.24f,
        0.18f, 1.22f
    ),
    ECLIPSE_ASH(
        "Popiół Zaćmienia", "Obsydianowy szlif ze srebrzystą krawędzią księżyca.",
        180, 0xFF9FB4C9,
        0.72f, 0.80f, 0.92f,
        0.82f, 1.08f, 1.38f,
        0.32f, 1.18f
    );

    companion object {
        fun byName(name: String): WeaponSkin =
            entries.firstOrNull { it.name == name } ?: BLACKENED_IRON
    }
}

data class GameSettings(
    val quality: QualityPreset = QualityPreset.ULTRA,
    val arena: ArenaType = ArenaType.CATHEDRAL,
    val hdrEnabled: Boolean = true,
    val autoResolution: Boolean = false,
    val fpsCap: FpsCap = FpsCap.FPS_120,
    val grayscaleDebug: Boolean = false,
    val reducedShake: Boolean = false,
    val aimAssist: Boolean = true,
    val threatArc: Boolean = true,
    val sensitivity: Float = 1.0f,
    val baseFovDeg: Float = 104f,
    val autoFire: Boolean = true,
    val gyroEnabled: Boolean = false,
    val gyroSensitivity: Float = 1.0f,
    val cathedralVoices: Boolean = true,
    val narratorEnabled: Boolean = true,
    val sfxVolume: Float = 0.85f,
    val droneVolume: Float = 0.55f,
    val selectedClass: PlayerClass = PlayerClass.WANDERER,
    val selectedWeaponId: Int = -1,
    val difficulty: DifficultyTier = DifficultyTier.WANDERER,
    val filmGrainEnabled: Boolean = true,
    val filmGrainIntensity: Float = 0.50f,
    val chromaticAberrationEnabled: Boolean = true,
    val chromaticIntensity: Float = 1.0f,
    val motionBlurEnabled: Boolean = false,
    val motionBlurIntensity: Float = 0.50f,
    val acesExposure: Float = 1.0f,
    val acesContrast: Float = 1.0f,
    val dofEnabled: Boolean = true,
    val dofStrength: Float = 0.50f,
    val hudButtonScale: Float = 1.0f,
    val stickScale: Float = 1.0f,
    val fireButtonOffsetDp: Float = 0f,
    val actionButtonsOffsetDp: Float = 0f,
    val fogDensity: Float = 0.72f,
    val enemyOutlineBoost: Float = 0.30f,
    val tutorialHints: Boolean = true,
    val selectedStageId: Int = 0,
    val endlessMode: Boolean = false,
    val simpleMobileControls: Boolean = false,
    val momentumFlow: Boolean = true,
    val selectedWeaponSkin: String = WeaponSkin.BLACKENED_IRON.name,
    val gameModeType: GameModeType = GameModeType.CAMPAIGN,
    val activeRunModifiers: Set<String> = emptySet(),
    val compactHud: Boolean = false
) {
    fun effectiveWeapon(): WeaponDef =
        if (selectedWeaponId in 0 until WeaponDef.entries.size) {
            WeaponDef.byId(selectedWeaponId)
        } else {
            selectedClass.defaultWeapon
        }

    fun effectiveStage(): CampaignStage = CampaignStage.byId(selectedStageId)
    fun effectiveWeaponSkin(): WeaponSkin = WeaponSkin.byName(selectedWeaponSkin)
    fun effectiveModeType(): GameModeType =
        if (endlessMode && gameModeType == GameModeType.CAMPAIGN) GameModeType.ENDLESS else gameModeType
}

data class UserProfile(
    val bestTimeSec: Float = 0f,
    val bestKills: Int = 0,
    val bestStreak: Int = 0,
    val totalRuns: Int = 0,
    val lastSeed: Long = 0L,
    val hardwareNote: String = "Nie wykryto",
    val settings: GameSettings = GameSettings(),
    val bestPerClass: Map<String, Float> = emptyMap(),
    val ashShards: Int = 0,
    val bossesSlain: Int = 0,
    val metaRanks: Map<String, Int> = emptyMap(),
    val introSeen: Boolean = false,
    val classMastery: Map<String, Int> = emptyMap(),
    val bestiaryKills: Map<String, Int> = emptyMap(),
    val discoveredArtifacts: Set<String> = emptySet(),
    val forgedRunes: Set<String> = emptySet(),
    val stageStars: Map<String, Int> = emptyMap(),
    val unlockedStageIdx: Int = 0,
    val ownedWeaponSkins: Set<String> = setOf(WeaponSkin.BLACKENED_IRON.name),
    val unlockedClassTalents: Set<String> = emptySet(),
    val equippedClassTalents: Map<String, Set<String>> = emptyMap(),
    val dailyCompletedDay: Long = -1L,
    val dailyBestScore: Int = 0,
    val bossRushBestSec: Float = 0f
) {
    fun metaRank(u: MetaUpgrade): Int = (metaRanks[u.name] ?: 0).coerceIn(0, u.maxRank)
    fun masteryXp(pc: PlayerClass): Int = classMastery[pc.name] ?: 0
    fun masteryLevel(pc: PlayerClass): Int = (1 + masteryXp(pc) / 120).coerceIn(1, 5)
    fun bestiaryCount(k: EnemyKind): Int = bestiaryKills[k.name] ?: 0
    fun bestiaryTier(k: EnemyKind): Int = k.bestiaryTierFor(bestiaryCount(k))
    fun bestiaryNextTarget(k: EnemyKind): Int = k.bestiaryNextTargetFor(bestiaryCount(k))
    fun isArtifactDiscovered(a: Artifact): Boolean = a.name in discoveredArtifacts || a.title in discoveredArtifacts
    fun isRuneForged(r: ForgedRune): Boolean = r.name in forgedRunes
    fun ownsWeaponSkin(skin: WeaponSkin): Boolean = skin == WeaponSkin.BLACKENED_IRON || skin.name in ownedWeaponSkins
    fun starsForStage(stage: CampaignStage): Int = (stageStars[stage.name] ?: 0).coerceIn(0, 3)
    fun isStageUnlocked(stage: CampaignStage): Boolean = stage.id <= unlockedStageIdx
    fun isTalentUnlocked(t: ClassTalent): Boolean = t.name in unlockedClassTalents
    fun equippedTalentsFor(pc: PlayerClass): Set<String> = equippedClassTalents[pc.name].orEmpty()
    fun isTalentEquipped(t: ClassTalent): Boolean = t.name in equippedTalentsFor(t.playerClass)
    fun totalInvestedMetaShards(): Int = MetaUpgrade.entries.sumOf { it.totalInvestedUpTo(metaRank(it)) }
}

data class DamageNumberHud(
    val xNorm: Float,
    val yNorm: Float,
    val amount: Int,
    val isCrit: Boolean,
    val alpha: Float
)

data class EnemyMarkerHud(
    val xNorm: Float,
    val yNorm: Float,
    val hpRatio: Float,
    val isElite: Boolean,
    val isMiniBoss: Boolean = false,
    val isBoss: Boolean,
    val showHpBar: Boolean = false,
    val affixOrdinal: Int = 0,
    val affixLabel: String,
    val affixColorHex: Long,
    val telegraphing: Boolean,
    val telegraphProgress: Float = 0f,
    val bossPhase: Int = 1
)

data class RadarBlipHud(
    val angleRad: Float,
    val distNorm: Float,
    val isPriority: Boolean,
    val worldX: Float = 0f,
    val worldZ: Float = 0f,
    val kindCode: Int = 0 // 0 enemy, 1 priority/elite/boss, 2 totem, 3 shrine
)

data class RunResult(
    val timeSec: Float,
    val previousBestSec: Float,
    val isNewPb: Boolean,
    val kills: Int,
    val elitesKilled: Int,
    val bossesKilled: Int = 0,
    val maxStreak: Int,
    val waveReached: Int,
    val eliteSeed: Long,
    val playerClass: PlayerClass,
    val arena: ArenaType,
    val ashShardsEarned: Int = 0,
    val perfectDashes: Int = 0,
    val parries: Int = 0,
    val maxTempo: Float = 1f,
    val killsByKind: Map<String, Int> = emptyMap(),
    val newBestiaryTiers: List<String> = emptyList(),
    val artifactsCollected: List<String> = emptyList(),
    val weaponUsed: String = "",
    val difficultyTitle: String = "",
    val contractsCompleted: Int = 0,
    val gameModeType: GameModeType = GameModeType.CAMPAIGN,
    val activeModifiers: List<String> = emptyList(),
    val dailyScore: Int = 0,
    val maxCombo: Int = 0
)

enum class PsycheResolve(
    val title: String,
    val desc: String,
    val colorHex: Long,
    val isAffliction: Boolean,
    val isVirtue: Boolean
) {
    LUCID(
        "Jasny Umysł",
        "Umysł utrzymuje ostrość pośród ciemności.",
        0xFF39D2C0,
        isAffliction = false,
        isVirtue = false
    ),
    UNEASY(
        "Niepokój",
        "Cienie na skraju wzroku zaczynają szeptać.",
        0xFFE89B3C,
        isAffliction = false,
        isVirtue = false
    ),
    AFFLICTED_PARANOID(
        "Paranoja",
        "Nasilone widma i szepty · +15% szybkości ruchu.",
        0xFFE83340,
        isAffliction = true,
        isVirtue = false
    ),
    AFFLICTED_RAGE(
        "Szał Pokuty",
        "+26% obrażeń kosztem szybszego spadku poczytalności.",
        0xFFD92638,
        isAffliction = true,
        isVirtue = false
    ),
    AFFLICTED_HOPELESS(
        "Rozpacz",
        "−10% szybkości ruchu · ciężkie, przytłaczające majaki.",
        0xFF9D4EDD,
        isAffliction = true,
        isVirtue = false
    ),
    VIRTUOUS_STALWART(
        "Niezłomność",
        "Próba Ducha: +20% obrażeń i odporność na majaki.",
        0xFFFFCF75,
        isAffliction = false,
        isVirtue = true
    )
}

data class HudSnapshot(
    val mode: GameMode = GameMode.MENU,
    val timeSec: Float = 0f,
    val wave: Int = 1,
    val gems: Int = 0,
    val xpProgress: Float = 0f,
    val level: Int = 1,
    val streak: Int = 0,
    val bloodEmber: Float = 0f,
    val tempoMultiplier: Float = 1f,
    val adrenalineActive: Boolean = false,
    val pylonBoostActive: Boolean = false,
    val jumpsRemaining: Int = 2,
    val maxJumps: Int = 2,
    val shield: Float = 2f,
    val maxShield: Float = 2f,
    val ultCharge: Float = 0f,
    val bellCharge: Float = 1f,
    val dashCharge: Float = 1f,
    val altFireCharge: Float = 1f,
    val altFireName: String = "ALT",
    val activeWeaponName: String = "",
    val kills: Int = 0,
    val elitesKilled: Int = 0,
    val bossesKilled: Int = 0,
    val enemyCount: Int = 0,
    val eliteSeed: Long = 0L,
    val hitMarker: Float = 0f,
    val damageFlash: Float = 0f,
    val perfectDashFlash: Float = 0f,
    val parryFlash: Float = 0f,
    val threatArcAngleRad: Float = 0f,
    val threatArcStrength: Float = 0f,
    val bossActive: Boolean = false,
    val bossName: String = "",
    val bossHpRatio: Float = 0f,
    val bossPhase: Int = 1,
    val miniBossActive: Boolean = false,
    val miniBossName: String = "",
    val miniBossHpRatio: Float = 0f,
    val subtitleText: String = "",
    val subtitleAlpha: Float = 0f,
    val narratorLine: String = "",
    val narratorAlpha: Float = 0f,
    val runMutatorBadge: String = "",
    val shrinePrompt: String = "",
    val contractText: String = "",
    val contractProgress: Float = 0f,
    val runWeaponLevel: Int = 1,
    val difficultyLabel: String = "",
    val rerollsRemaining: Int = 2,
    val cutsceneProgress: Float = 0f,
    val cutsceneAct: Int = 0,
    val cutsceneTitle: String = "",
    val cutsceneSubtitle: String = "",
    val choices: List<UpgradeOption> = emptyList(),
    val result: RunResult? = null,
    val activeEvolutions: List<String> = emptyList(),
    val activePacts: List<String> = emptyList(),
    val activeSynergies: List<String> = emptyList(),
    val activeArtifacts: List<String> = emptyList(),
    val codexKind: EnemyKind = EnemyKind.SQUID,
    val fpsEstimate: Int = 60,
    val hdrActive: Boolean = false,
    val autoFireEnabled: Boolean = true,
    val frenzyActive: Boolean = false,
    val className: String = "",
    val classPassiveTitle: String = "",
    val classPassiveDesc: String = "",
    val altFireDesc: String = "",
    val altFireDescription: String = "",
    val worldEventLabel: String = "",
    val worldEventProgress: Float = 0f,
    val isInspecting: Boolean = false,
    val inspectProgress: Float = 0f,
    val activeWeaponColorHex: Long = 0xFFE89B3C,
    val dmgMultEffective: Float = 1f,
    val shotsPerSecEffective: Float = 1f,
    val moveSpeedEffective: Float = 9.8f,
    val critChanceEffective: Float = 0f,
    val critMultEffective: Float = 1.38f,
    val pierceTotal: Int = 0,
    val altCooldownSec: Float = 4f,
    val bellCooldownEffectiveSec: Float = 13f,
    val magnetRangeEffective: Float = 6.5f,
    val estimatedDps: Float = 0f,
    val nearSynergyHints: List<String> = emptyList(),
    val damageNumbers: List<DamageNumberHud> = emptyList(),
    val enemyMarkers: List<EnemyMarkerHud> = emptyList(),
    val radarBlips: List<RadarBlipHud> = emptyList(),
    val cutsceneBossKind: EnemyKind? = null,
    val cutsceneIsMiniBoss: Boolean = false,
    val cutscenePrimaryHex: Long = 0xFFFFCF75,
    val cutsceneSecondaryHex: Long = 0xFFE83340,
    val cutsceneDurationSec: Float = 3.2f,
    val cutsceneClassification: String = "",
    val zoneName: String = "Sanktuarium Dzwonu",
    val playerWorldX: Float = 0f,
    val playerWorldZ: Float = 18f,
    val playerYawRad: Float = 0f,
    val stageId: Int = 0,
    val stageTitle: String = "",
    val stageActLabel: String = "",
    val stageObjectiveText: String = "",
    val stageProgress: Float = 0f,
    val stageEndless: Boolean = false,
    val stageCleared: Boolean = false,
    val stageStarsEarned: Int = 0,
    val stageRewardShards: Int = 0,
    val tutorialHintText: String = "",
    val totemsRemaining: Int = 0,
    val totemsTotal: Int = 0,
    val simpleMobileControls: Boolean = false,
    val sanity: Float = 100f,
    val madnessIntensity: Float = 0f,
    val psycheResolve: PsycheResolve = PsycheResolve.LUCID,
    val whisperText: String = "",
    val whisperAlpha: Float = 0f,
    val phantomPulse: Float = 0f,
    val activePhantomCount: Int = 0,
    val bloodVignetteIntensity: Float = 0f,
    val damageBiasX: Float = 0f,
    val damageBiasY: Float = 0f,
    val bloodSplatters: List<BloodSplatterHud> = emptyList(),
    val gameModeType: GameModeType = GameModeType.CAMPAIGN,
    val activeModifierBadges: List<String> = emptyList(),
    val compactHud: Boolean = false,
    val bossRushIndex: Int = 0,
    val bossRushTotal: Int = 0,
    val dailyScore: Int = 0,
    val comboHits: Int = 0,
    val comboMultiplier: Float = 1.0f,
    val comboTimerNorm: Float = 0f,
    val maxCombo: Int = 0
)

data class BloodSplatterHud(
    val xNorm: Float,
    val yNorm: Float,
    val radiusNorm: Float,
    val angleRad: Float,
    val streakLen: Float,
    val alpha: Float,
    val seed: Float,
    val isMadnessTint: Boolean = false
)

enum class BossCrestStyle {
    ECLIPSE_EYE,
    THRESHOLD_GATE,
    ASH_WINGS,
    BROOD_CROWN,
    VOID_CROZIER
}

data class BossIntroSpec(
    val kind: EnemyKind,
    val title: String,
    val classificationPrefix: String,
    val epithet: String,
    val narratorCue: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val durationSec: Float,
    val camMinDist: Float,
    val camMaxDist: Float,
    val camLowY: Float,
    val camHighY: Float,
    val lookYOffset: Float,
    val isMiniBoss: Boolean,
    val roarPitch: Float,
    val chordPitch: Float,
    val crestStyle: BossCrestStyle
)

fun EnemyKind.bossIntroSpec(): BossIntroSpec? = when (this) {
    EnemyKind.ARCHON -> BossIntroSpec(
        kind = EnemyKind.ARCHON,
        title = "ARCHON ZAĆMIENIA",
        classificationPrefix = "BOSS GŁÓWNY",
        epithet = "Władca Pękniętego Oka zstępuje nad Wielki Dzwon.",
        narratorCue = "Archon Zaćmienia rozrywa niebo. Zbliża się sąd ostateczny.",
        primaryHex = 0xFFFFCF75,
        secondaryHex = 0xFFE83340,
        durationSec = 3.2f,
        camMinDist = 8.4f,
        camMaxDist = 12.8f,
        camLowY = 1.6f,
        camHighY = 6.3f,
        lookYOffset = 0.2f,
        isMiniBoss = false,
        roarPitch = 0.94f,
        chordPitch = 0.88f,
        crestStyle = BossCrestStyle.ECLIPSE_EYE
    )
    EnemyKind.GATEKEEPER -> BossIntroSpec(
        kind = EnemyKind.GATEKEEPER,
        title = "ODŹWIERNY PROGU",
        classificationPrefix = "BOSS GŁÓWNY",
        epithet = "Klucznik Czarnej Gwiazdy otwiera wyłom w próżni.",
        narratorCue = "Odźwierny Progu staje w bramie Zaćmienia. Strzeż się plazmy pustki.",
        primaryHex = 0xFF2DCAD9,
        secondaryHex = 0xFFE89B3C,
        durationSec = 3.2f,
        camMinDist = 9.0f,
        camMaxDist = 13.4f,
        camLowY = 1.45f,
        camHighY = 6.1f,
        lookYOffset = 0.35f,
        isMiniBoss = false,
        roarPitch = 0.80f,
        chordPitch = 0.78f,
        crestStyle = BossCrestStyle.THRESHOLD_GATE
    )
    EnemyKind.HERALD -> BossIntroSpec(
        kind = EnemyKind.HERALD,
        title = "HEROLD POPIOŁU",
        classificationPrefix = "MINI-BOSS",
        epithet = "Skrzydlaty zwiastun żaru spada w deszczu iskier.",
        narratorCue = "Herold Popiołu rozpościera skrzydła. Strzeż się ognia.",
        primaryHex = 0xFFFFCF75,
        secondaryHex = 0xFFE89B3C,
        durationSec = 2.3f,
        camMinDist = 6.4f,
        camMaxDist = 10.0f,
        camLowY = 1.05f,
        camHighY = 4.2f,
        lookYOffset = 0.25f,
        isMiniBoss = true,
        roarPitch = 1.18f,
        chordPitch = 1.12f,
        crestStyle = BossCrestStyle.ASH_WINGS
    )
    EnemyKind.MATRIARCH -> BossIntroSpec(
        kind = EnemyKind.MATRIARCH,
        title = "MATKA PAJĄKÓW",
        classificationPrefix = "MINI-BOSS",
        epithet = "Pani Gniazda budzi szkarłatny rój spod bazaltu.",
        narratorCue = "Matka Pająków budzi gniazdo pod bazaltem.",
        primaryHex = 0xFFE83340,
        secondaryHex = 0xFFFFCF75,
        durationSec = 2.3f,
        camMinDist = 6.6f,
        camMaxDist = 10.2f,
        camLowY = 0.95f,
        camHighY = 3.5f,
        lookYOffset = 0.15f,
        isMiniBoss = true,
        roarPitch = 1.24f,
        chordPitch = 1.04f,
        crestStyle = BossCrestStyle.BROOD_CROWN
    )
    EnemyKind.INQUISITOR -> BossIntroSpec(
        kind = EnemyKind.INQUISITOR,
        title = "ARCYINKWIZYTOR",
        classificationPrefix = "MINI-BOSS",
        epithet = "Sędzia Katedry niesie wyrok w świetle pustki.",
        narratorCue = "Arcyinkwizytor wstępuje na próg Katedry.",
        primaryHex = 0xFFC77DFF,
        secondaryHex = 0xFF9D4EDD,
        durationSec = 2.3f,
        camMinDist = 6.2f,
        camMaxDist = 9.6f,
        camLowY = 1.0f,
        camHighY = 4.3f,
        lookYOffset = 0.25f,
        isMiniBoss = true,
        roarPitch = 1.14f,
        chordPitch = 1.22f,
        crestStyle = BossCrestStyle.VOID_CROZIER
    )
    EnemyKind.EXECUTIONER -> BossIntroSpec(
        kind = EnemyKind.EXECUTIONER,
        title = "KAT ZAĆMIENIA",
        classificationPrefix = "MINI-BOSS",
        epithet = "Oprawca Nawy rzuca powracające sierpy zagłady.",
        narratorCue = "Kat Zaćmienia zstępuje z łańcuchami. Uważaj na powracające ostrza!",
        primaryHex = 0xFFF72585,
        secondaryHex = 0xFFE89B3C,
        durationSec = 2.3f,
        camMinDist = 6.5f,
        camMaxDist = 10.0f,
        camLowY = 1.05f,
        camHighY = 4.4f,
        lookYOffset = 0.25f,
        isMiniBoss = true,
        roarPitch = 0.98f,
        chordPitch = 0.92f,
        crestStyle = BossCrestStyle.VOID_CROZIER
    )
    else -> null
}

enum class ObstacleKind {
    PILLAR,
    SARCOPHAGUS,
    IRON_BARRIER,
    MONOLITH
}

data class ArenaObstacle(
    val id: String,
    val kind: ObstacleKind,
    val x: Float,
    val z: Float,
    val halfW: Float,
    val halfD: Float,
    val height: Float,
    val radius: Float = 0f
) {
    val isCircle: Boolean get() = radius > 0f
}

object ArenaLayout {
    const val ARENA_RADIUS = 42.0f
    const val DAIS_RADIUS = 9.0f
    const val DAIS_HEIGHT = 1.4f
    const val RAMP_OUTER_RADIUS = 13.4f
    const val RAMP_HALF_WIDTH = 3.1f

    val obstacles: List<ArenaObstacle> = listOf(
        // Krypta Kości (NW)
        ArenaObstacle("crypt_p1", ObstacleKind.PILLAR, -18f, -14f, 1.55f, 1.55f, 5.6f, radius = 1.55f),
        ArenaObstacle("crypt_p2", ObstacleKind.PILLAR, -27f, -21f, 1.65f, 1.65f, 6.8f, radius = 1.65f),
        ArenaObstacle("crypt_s1", ObstacleKind.SARCOPHAGUS, -16f, -24.5f, 3.4f, 1.05f, 1.85f),
        ArenaObstacle("crypt_s2", ObstacleKind.SARCOPHAGUS, -28.5f, -9f, 1.05f, 3.2f, 1.85f),
        // Kuźnia Rdzy (NE)
        ArenaObstacle("forge_b1", ObstacleKind.IRON_BARRIER, 18f, -14f, 3.2f, 0.85f, 2.45f),
        ArenaObstacle("forge_b2", ObstacleKind.IRON_BARRIER, 27.5f, -19f, 0.85f, 3.2f, 2.65f),
        ArenaObstacle("forge_p1", ObstacleKind.PILLAR, 16f, -25f, 1.55f, 1.55f, 5.8f, radius = 1.55f),
        ArenaObstacle("forge_p2", ObstacleKind.PILLAR, 29f, -8f, 1.55f, 1.55f, 4.9f, radius = 1.55f),
        // Rów Krwi (S) — flanking central sightline
        ArenaObstacle("trench_m1", ObstacleKind.MONOLITH, -16f, 17f, 1.45f, 1.45f, 6.2f, radius = 1.45f),
        ArenaObstacle("trench_m2", ObstacleKind.MONOLITH, 16f, 17f, 1.45f, 1.45f, 6.2f, radius = 1.45f),
        ArenaObstacle("trench_s1", ObstacleKind.SARCOPHAGUS, -25f, 22f, 3.2f, 1.0f, 1.9f),
        ArenaObstacle("trench_b1", ObstacleKind.IRON_BARRIER, 25f, 22f, 3.2f, 0.85f, 2.3f)
    )

    val totemSpawnSpots: List<Pair<Float, Float>> = listOf(
        -22f to -19f,
        22f to -19f,
        -21f to 16f,
        21f to 16f
    )

    fun groundHeightAt(x: Float, z: Float): Float {
        val r = kotlin.math.sqrt(x * x + z * z)
        // Central raised Sanktuarium Dzwonu dais with 4 wide smooth ramps along X and Z axes
        if (r <= DAIS_RADIUS) return DAIS_HEIGHT
        if (r <= RAMP_OUTER_RADIUS) {
            val onRampX = kotlin.math.abs(z) <= RAMP_HALF_WIDTH
            val onRampZ = kotlin.math.abs(x) <= RAMP_HALF_WIDTH
            if (onRampX || onRampZ) {
                val t = ((r - DAIS_RADIUS) / (RAMP_OUTER_RADIUS - DAIS_RADIUS)).coerceIn(0f, 1f)
                // Smoothstep slope for natural footwork
                val s = t * t * (3f - 2f * t)
                return DAIS_HEIGHT * (1f - s)
            }
            val edgeT = ((r - DAIS_RADIUS) / 1.15f).coerceIn(0f, 1f)
            return DAIS_HEIGHT * (1f - edgeT)
        }
        // Subtle sunken southern Rów Krwi trench
        if (z > 10f && r in 15.5f..31f) {
            val zFade = ((z - 10f) / 6f).coerceIn(0f, 1f)
            val rMid = 1f - kotlin.math.abs((r - 23.25f) / 7.75f).coerceIn(0f, 1f)
            return -0.34f * zFade * rMid
        }
        return 0f
    }

    fun zoneNameAt(x: Float, z: Float): String {
        val r = kotlin.math.sqrt(x * x + z * z)
        return when {
            r <= DAIS_RADIUS + 2.2f -> "Sanktuarium Dzwonu"
            z >= 10f -> "Rów Krwi"
            x < 0f && z < 10f -> "Krypta Kości"
            else -> "Kuźnia Rdzy"
        }
    }

    fun isPointInsideObstacle(x: Float, z: Float, margin: Float = 0f): Boolean {
        for (o in obstacles) {
            if (o.isCircle) {
                val dx = x - o.x
                val dz = z - o.z
                val lim = o.radius + margin
                if (dx * dx + dz * dz < lim * lim) return true
            } else {
                if (kotlin.math.abs(x - o.x) < o.halfW + margin &&
                    kotlin.math.abs(z - o.z) < o.halfD + margin
                ) return true
            }
        }
        return false
    }

    fun coverTopAt(x: Float, y: Float, z: Float, radius: Float = 0.45f): Float {
        var bestTop = -999f
        for (o in obstacles) {
            val top = groundHeightAt(o.x, o.z) + o.height
            if (y < top - 0.34f) continue
            val inside = if (o.isCircle) {
                val dx = x - o.x
                val dz = z - o.z
                val lim = o.radius + radius
                dx * dx + dz * dz < lim * lim
            } else {
                kotlin.math.abs(x - o.x) < o.halfW + radius &&
                    kotlin.math.abs(z - o.z) < o.halfD + radius
            }
            if (inside && top > bestTop) bestTop = top
        }
        return bestTop
    }

    fun hitsSolidCover(x: Float, y: Float, z: Float, radius: Float = 0.25f): Boolean {
        for (o in obstacles) {
            val baseH = groundHeightAt(o.x, o.z)
            if (y > baseH + o.height + radius) continue
            if (o.isCircle) {
                val dx = x - o.x
                val dz = z - o.z
                val lim = o.radius + radius
                if (dx * dx + dz * dz < lim * lim) return true
            } else {
                if (kotlin.math.abs(x - o.x) < o.halfW + radius &&
                    kotlin.math.abs(z - o.z) < o.halfD + radius
                ) return true
            }
        }
        return false
    }
}

enum class StageObjectiveType {
    PURGE,
    TOTEMS,
    HOLD_PYRE,
    BOSS
}

enum class CampaignStage(
    val id: Int,
    val actNumber: Int,
    val actTitle: String,
    val codeLabel: String,
    val title: String,
    val objectiveType: StageObjectiveType,
    val objectiveLabel: String,
    val targetKills: Int,
    val totemCount: Int,
    val holdSeconds: Float,
    val bossKind: EnemyKind?,
    val arenaType: ArenaType,
    val shardReward: Int,
    val hpScale: Float,
    val speedScale: Float
) {
    ACT1_NAVE(
        0, 1, "Akt I · Przebudzenie Naw", "I-1", "Przebudzenie Naw",
        StageObjectiveType.PURGE, "Oczyść nawę: pokonaj 16 plugawców",
        16, 0, 0f, null, ArenaType.CATHEDRAL, 45, 0.90f, 0.92f
    ),
    ACT1_CRYPT(
        1, 1, "Akt I · Przebudzenie Naw", "I-2", "Krypta Kości",
        StageObjectiveType.TOTEMS, "Zniszcz 3 Totemy Kostnicy w krypcie",
        0, 3, 0f, null, ArenaType.CATHEDRAL, 60, 0.98f, 0.96f
    ),
    ACT1_HERALD(
        2, 1, "Akt I · Przebudzenie Naw", "I-3", "Brama Herolda",
        StageObjectiveType.BOSS, "Zgładź Herolda Popiołu",
        0, 0, 0f, EnemyKind.HERALD, ArenaType.OPEN_ABYSS, 95, 1.04f, 1.00f
    ),
    ACT2_RAMPART(
        3, 2, "Akt II · Kuźnia Krwi", "II-1", "Szaniec Saperów",
        StageObjectiveType.HOLD_PYRE, "Utrzymaj stos krwi przez 32 s",
        14, 0, 32f, null, ArenaType.OPEN_ABYSS, 80, 1.12f, 1.04f
    ),
    ACT2_NEST(
        4, 2, "Akt II · Kuźnia Krwi", "II-2", "Gniazdo Matki",
        StageObjectiveType.BOSS, "Rozbij 2 totemy i pokonaj Matkę Pająków",
        0, 2, 0f, EnemyKind.MATRIARCH, ArenaType.ECLIPSE_ALTAR, 115, 1.18f, 1.06f
    ),
    ACT2_GATE(
        5, 2, "Akt II · Kuźnia Krwi", "II-3", "Ołtarz Odźwiernego",
        StageObjectiveType.BOSS, "Obal Odźwiernego Progu",
        0, 0, 0f, EnemyKind.GATEKEEPER, ArenaType.ECLIPSE_ALTAR, 150, 1.24f, 1.08f
    ),
    ACT3_CHOIR(
        6, 3, "Akt III · Sąd Zaćmienia", "III-1", "Ostatni Chór",
        StageObjectiveType.TOTEMS, "Zniszcz 4 Totemy Kostnicy i 18 wrogów",
        18, 4, 0f, null, ArenaType.CATHEDRAL, 130, 1.28f, 1.10f
    ),
    ACT3_INQUISITOR(
        7, 3, "Akt III · Sąd Zaćmienia", "III-2", "Sąd Arcyinkwizytora",
        StageObjectiveType.BOSS, "Zniszcz 3 totemy i zgładź Arcyinkwizytora",
        0, 3, 0f, EnemyKind.INQUISITOR, ArenaType.CATHEDRAL, 170, 1.34f, 1.12f
    ),
    ACT3_ARCHON(
        8, 3, "Akt III · Sąd Zaćmienia", "III-3", "Upadek Archona",
        StageObjectiveType.BOSS, "Złam Archona Zaćmienia i zakończ sąd",
        0, 2, 0f, EnemyKind.ARCHON, ArenaType.ECLIPSE_ALTAR, 240, 1.42f, 1.15f
    );

    companion object {
        fun byId(id: Int): CampaignStage = entries.firstOrNull { it.id == id } ?: ACT1_NAVE
    }
}

val PlayerClass.roleTag: String
    get() = when (this) {
        PlayerClass.WANDERER -> "UNIWERSALNY"
        PlayerClass.LANCER -> "PRECYZJA"
        PlayerClass.REAPER -> "Z BLISKA"
        PlayerClass.CANTOR -> "KONTROLA"
        PlayerClass.ORACLE_HUNTER -> "SZYBKIE SERIE"
        PlayerClass.PENITENT -> "RYZYKO / DPS"
        PlayerClass.WARDEN -> "OBRONA"
    }

val WeaponDef.rangeRating: Float
    get() = when (this) {
        WeaponDef.VOID_LANCE -> 1.0f
        WeaponDef.IMPALE_REPEATER -> 0.96f
        WeaponDef.STORM_GLAIVE -> 0.94f
        WeaponDef.PRISM_SPLITTER -> 0.88f
        WeaponDef.RELIC_RIFLE -> 0.84f
        WeaponDef.AETHER_COMPASS, WeaponDef.RIME_CONDUIT -> 0.82f
        WeaponDef.SUNBURST_CARBINE -> 0.80f
        WeaponDef.BLOOD_MORTAR -> 0.78f
        WeaponDef.ECLIPSE_SCYTHE -> 0.74f
        WeaponDef.BASTION_STAFF -> 0.72f
        WeaponDef.PENANCE_RIPPER -> 0.70f
        WeaponDef.BELL_CANTOR -> 0.66f
        WeaponDef.FROST_HOURGLASS -> 0.64f
        WeaponDef.ASH_CENSER -> 0.56f
        WeaponDef.SAWED_REAPER -> 0.36f
    }

val WeaponDef.critRating: Float
    get() = when (this) {
        WeaponDef.VOID_LANCE -> 0.96f
        WeaponDef.IMPALE_REPEATER -> 0.90f
        WeaponDef.ECLIPSE_SCYTHE -> 0.88f
        WeaponDef.STORM_GLAIVE -> 0.85f
        WeaponDef.PRISM_SPLITTER -> 0.78f
        WeaponDef.BLOOD_MORTAR -> 0.76f
        WeaponDef.PENANCE_RIPPER -> 0.74f
        WeaponDef.AETHER_COMPASS -> 0.72f
        WeaponDef.RELIC_RIFLE -> 0.68f
        WeaponDef.RIME_CONDUIT -> 0.66f
        WeaponDef.SUNBURST_CARBINE -> 0.62f
        WeaponDef.FROST_HOURGLASS, WeaponDef.BELL_CANTOR -> 0.56f
        WeaponDef.BASTION_STAFF -> 0.54f
        WeaponDef.ASH_CENSER -> 0.50f
        WeaponDef.SAWED_REAPER -> 0.48f
    }

val EnemyKind.materialArchetype: String
    get() = when (this) {
        EnemyKind.SPIDER, EnemyKind.LEECH, EnemyKind.MATRIARCH, EnemyKind.PLAGUE_CENSER -> "Kość i skrzepła krew"
        EnemyKind.JUGGERNAUT, EnemyKind.SENTINEL, EnemyKind.MORTAR, EnemyKind.GATEKEEPER, EnemyKind.IRON_PHALANX, EnemyKind.EXECUTIONER -> "Czernione żelazo i rdza"
        EnemyKind.CULTIST, EnemyKind.INQUISITOR, EnemyKind.WRAITH, EnemyKind.HARPOONER, EnemyKind.ASH_MARKSMAN -> "Żółta kość i popiół"
        EnemyKind.SERAPH, EnemyKind.HERALD, EnemyKind.ORACLE, EnemyKind.ARCHON, EnemyKind.CINDER_MITE -> "Spalony mosiądz i żar"
        EnemyKind.SQUID, EnemyKind.SAPPER, EnemyKind.RIFTWEAVER -> "Ciemny bazalt i żyła krwi"
    }

val EnemyKind.threatStars: Int
    get() = when {
        isBoss -> 5
        isMiniBoss -> 4
        this == EnemyKind.JUGGERNAUT || this == EnemyKind.MORTAR || this == EnemyKind.SENTINEL || this == EnemyKind.RIFTWEAVER || this == EnemyKind.IRON_PHALANX || this == EnemyKind.PLAGUE_CENSER -> 3
        this == EnemyKind.SPIDER || this == EnemyKind.CULTIST || this == EnemyKind.WRAITH || this == EnemyKind.SERAPH || this == EnemyKind.HARPOONER || this == EnemyKind.SAPPER || this == EnemyKind.ASH_MARKSMAN -> 2
        else -> 1
    }


