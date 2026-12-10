package com.example.data.i18n

import androidx.compose.runtime.Immutable
import com.example.data.model.StorySection

enum class GlossaryCategory {
    CHARACTER,
    PLACE,
    WEAPON,
    POTION,
    KEY_RELIC,
    ENEMY,
    BOSS,
}

@Immutable
data class GlossaryTerm(
    val id: String,
    val category: GlossaryCategory,
    val en: String,
    val es: String,
    val ptBr: String,
) {
    fun forLanguage(lang: AppLanguage): String = when (lang) {
        AppLanguage.EN -> en
        AppLanguage.ES -> es
        AppLanguage.PT_BR -> ptBr
    }
}

@Immutable
data class GlossaryViolation(
    val sectionId: Int,
    val language: AppLanguage,
    val foundVariant: String,
    val canonicalTerm: String,
)

/**
 * Single source of truth for every proper noun in Chronicles of Valdris (Book I & Book II):
 * characters, places, weapons, potions, key relics, enemies, and bosses across EN / ES / PT-BR.
 *
 * Also validates story sections to prevent future books or edits from introducing divergent translations.
 */
object OfficialGlossary {

    val terms: List<GlossaryTerm> = listOf(
        // --- CHARACTERS ---
        GlossaryTerm("char_aldric", GlossaryCategory.CHARACTER, "Aldric", "Aldric", "Aldric"),
        GlossaryTerm("char_elder_bram", GlossaryCategory.CHARACTER, "Elder Bram", "Anciano Bram", "Ancião Bram"),
        GlossaryTerm("char_maren", GlossaryCategory.CHARACTER, "Maren", "Maren", "Maren"),
        GlossaryTerm("char_torin", GlossaryCategory.CHARACTER, "Torin", "Torin", "Torin"),
        GlossaryTerm("char_arch_acolytes", GlossaryCategory.CHARACTER, "Arch-Acolytes", "Archiacólitos", "Arquiacólitos"),
        GlossaryTerm("char_ashen_conclave", GlossaryCategory.CHARACTER, "Ashen Conclave", "Cónclave de Ceniza", "Conclave das Cinzas"),

        // --- PLACES ---
        GlossaryTerm("place_valdris", GlossaryCategory.PLACE, "Valdris", "Valdris", "Valdris"),
        GlossaryTerm("place_oakhaven", GlossaryCategory.PLACE, "Oakhaven", "Valroble", "Valecarvalho"),
        GlossaryTerm("place_felgrims_peak", GlossaryCategory.PLACE, "Felgrim's Peak", "Pico Felgrim", "Pico Felgrim"),
        GlossaryTerm("place_khaz_felgrim", GlossaryCategory.PLACE, "Khaz-Felgrim", "Khaz-Felgrim", "Khaz-Felgrim"),
        GlossaryTerm("place_khaz_varek", GlossaryCategory.PLACE, "Khaz-Varek", "Khaz-Varek", "Khaz-Varek"),
        GlossaryTerm("place_st_aldous", GlossaryCategory.PLACE, "St. Aldous", "San Aldous", "São Aldous"),
        GlossaryTerm("place_howling_crags", GlossaryCategory.PLACE, "The Howling Crags", "Los Riscos Aullantes", "Os Penhascos Uivantes"),
        GlossaryTerm("place_cursed_gatehouse", GlossaryCategory.PLACE, "The Cursed Gatehouse", "La Puerta Maldita", "A Portaria Amaldiçoada"),
        GlossaryTerm("place_sanctum", GlossaryCategory.PLACE, "Sanctum", "Santuario", "Santuário"),
        GlossaryTerm("place_obsidian_spire", GlossaryCategory.PLACE, "Obsidian Spire", "Aguja de Obsidiana", "Torre de Obsidiana"),

        // --- WEAPONS ---
        GlossaryTerm("basic_sword", GlossaryCategory.WEAPON, "Basic Sword", "Espada Básica", "Espada Básica"),
        GlossaryTerm("dwarven_runeblade", GlossaryCategory.WEAPON, "Dwarven Runeblade (+1)", "Hoja Rúnica Enana (+1)", "Lâmina Rúnica Anã (+1)"),
        GlossaryTerm("sunforged_blade", GlossaryCategory.WEAPON, "Sunforged Broadsword (+2)", "Espada Forjada al Sol (+2)", "Espada Forjada ao Sol (+2)"),

        // --- POTIONS ---
        GlossaryTerm("health_potion", GlossaryCategory.POTION, "Health Potion", "Poción de Vida", "Poção de Vida"),
        GlossaryTerm("luck_potion", GlossaryCategory.POTION, "Luck Potion", "Poción de Suerte", "Poção de Sorte"),

        // --- KEY RELICS (Book I + Book II Prologue) ---
        GlossaryTerm("village_signet", GlossaryCategory.KEY_RELIC, "Oakhaven Signet", "Sello de Valroble", "Sinete de Valecarvalho"),
        GlossaryTerm("rope_and_grapple", GlossaryCategory.KEY_RELIC, "Rope & Grapple", "Cuerda y Garfio", "Corda e Arpéu"),
        GlossaryTerm("dwarven_lantern", GlossaryCategory.KEY_RELIC, "Dwarven Storm-Lantern", "Linterna Enana", "Lanterna Anã"),
        GlossaryTerm("herbal_salve", GlossaryCategory.KEY_RELIC, "Silver-Leaf Salve", "Ungüento de Hoja de Plata", "Pomada Folha-de-Prata"),
        GlossaryTerm("sewer_grate_key", GlossaryCategory.KEY_RELIC, "Sewer Grate Key", "Llave de la Reja de Alcantarilla", "Chave da Grade do Esgoto"),
        GlossaryTerm("crypt_map", GlossaryCategory.KEY_RELIC, "Scout's Crypt Map", "Mapa de la Cripta", "Mapa da Cripta"),
        GlossaryTerm("silver_dagger", GlossaryCategory.KEY_RELIC, "Silver Dagger", "Daga de Plata", "Adaga de Prata"),
        GlossaryTerm("blessed_oil", GlossaryCategory.KEY_RELIC, "Blessed Oil", "Aceite Bendito", "Óleo Abençoado"),
        GlossaryTerm("iron_gate_key", GlossaryCategory.KEY_RELIC, "Iron Gatehouse Key", "Llave de Hierro de la Puerta", "Chave de Ferro da Portaria"),
        GlossaryTerm("silver_moon_amulet", GlossaryCategory.KEY_RELIC, "Silver Moon Amulet", "Amuleto de Luna de Plata", "Amuleto da Lua de Prata"),
        GlossaryTerm("wolf_pelt_cloak", GlossaryCategory.KEY_RELIC, "Wolf-Pelt Cloak", "Capa de Piel de Lobo", "Manto de Pele de Lobo"),
        GlossaryTerm("sentinel_shield", GlossaryCategory.KEY_RELIC, "Sentinel Shield", "Escudo Centinela", "Escudo Sentinela"),
        GlossaryTerm("amulet_of_dawn", GlossaryCategory.KEY_RELIC, "Amulet of Dawn", "Amuleto del Alba", "Amuleto da Aurora"),
        GlossaryTerm("starlight_prism", GlossaryCategory.KEY_RELIC, "Starlight Prism", "Prisma Estelar", "Prisma Estelar"),
        GlossaryTerm("obsidian_seal", GlossaryCategory.KEY_RELIC, "Obsidian Seal", "Sello de Obsidiana", "Selo de Obsidiana"),
        GlossaryTerm("ancient_grimoire", GlossaryCategory.KEY_RELIC, "Ancient Grimoire", "Grimorio Antiguo", "Grimório Antigo"),
        GlossaryTerm("bone_ward_charm", GlossaryCategory.KEY_RELIC, "Bone Ward Charm", "Talismán de Hueso", "Amuleto de Osso"),
        GlossaryTerm("ember_heirloom", GlossaryCategory.KEY_RELIC, "Dawn-Ember Crest", "Blasón de Brasa del Alba", "Brasão da Brasa da Aurora"),
        GlossaryTerm("khaz_varek_seal", GlossaryCategory.KEY_RELIC, "Khaz-Varek Gate Seal", "Sello del Portón de Khaz-Varek", "Selo do Portão de Khaz-Varek"),

        // --- BOSSES ---
        GlossaryTerm("boss_malakor", GlossaryCategory.BOSS, "Sorcerer Malakor", "Hechicero Malakor", "Feiticeiro Malakor"),
        GlossaryTerm("boss_bone_general", GlossaryCategory.BOSS, "The Bone General", "El General de Hueso", "O General de Osso"),
        GlossaryTerm("boss_cave_troll", GlossaryCategory.BOSS, "Branded Cave Troll", "Trol de Caverna Marcado", "Troll das Cavernas Marcado"),
        GlossaryTerm("boss_rock_troll", GlossaryCategory.BOSS, "Ash-Covered Rock Troll", "Trol de Roca Cenicienta", "Troll de Rocha Cinzenta"),

        // --- ENEMIES (Book I & Book II Prologue) ---
        GlossaryTerm("enemy_alchemical_golem", GlossaryCategory.ENEMY, "Alchemical Brass Golem", "Gólem Alquímico de Latón", "Golem Alquímico de Latão"),
        GlossaryTerm("enemy_blight_fire_elemental", GlossaryCategory.ENEMY, "Blight-Fire Elemental", "Elemental de Fuego Marchito", "Elemental de Fogo Corrompido"),
        GlossaryTerm("enemy_blighted_dire_wolf", GlossaryCategory.ENEMY, "Blighted Dire Wolf", "Lobo Huargo Marchito", "Lobo Atroz Corrompido"),
        GlossaryTerm("enemy_blighted_timber_wolf", GlossaryCategory.ENEMY, "Blighted Timber Wolf", "Lobo de Bosque Marchito", "Lobo da Floresta Corrompido"),
        GlossaryTerm("enemy_blighted_war_hound", GlossaryCategory.ENEMY, "Blighted War-Hound", "Mastín de Guerra Marchito", "Mastim de Guerra Corrompido"),
        GlossaryTerm("enemy_blood_robed_cultist", GlossaryCategory.ENEMY, "Blood-Robed Cultist", "Cultista de Túnica Roja", "Cultista de Manto Vermelho"),
        GlossaryTerm("enemy_bog_goblin", GlossaryCategory.ENEMY, "Bog Goblin Ambush-Scout", "Trasgo Emboscador", "Goblin Emboscador"),
        GlossaryTerm("enemy_briar_stalker", GlossaryCategory.ENEMY, "Briar-Thorn Stalker", "Acechador de Zarzas", "Espreitador dos Espinhos"),
        GlossaryTerm("enemy_crag_goblin_captain", GlossaryCategory.ENEMY, "Crag Goblin Captain", "Capitán Trasgo del Risco", "Capitão Goblin do Penhasco"),
        GlossaryTerm("enemy_crimson_acolyte", GlossaryCategory.ENEMY, "Crimson Cultist Acolyte", "Acólito de la Luna Carmesí", "Acólito da Lua Carmesim"),
        GlossaryTerm("enemy_crypt_jailer", GlossaryCategory.ENEMY, "Crypt Jailer", "Carcelero de la Cripta", "Carcereiro da Cripta"),
        GlossaryTerm("enemy_crypt_revenant", GlossaryCategory.ENEMY, "Crypt Revenant", "Aparecido de la Cripta", "Revenã da Cripta"),
        GlossaryTerm("enemy_cursed_garrison_knight", GlossaryCategory.ENEMY, "Cursed Garrison Knight", "Caballero Maldito", "Cavaleiro Amaldiçoado"),
        GlossaryTerm("enemy_librarian_shade", GlossaryCategory.ENEMY, "Cursed Librarian Shade", "Espectro Bibliotecario", "Espectro Bibliotecário"),
        GlossaryTerm("enemy_deserter_cutthroat", GlossaryCategory.ENEMY, "Deserter Cutthroat", "Desertor Degollador", "Desertor Salteador"),
        GlossaryTerm("enemy_frost_hound", GlossaryCategory.ENEMY, "Frost-Hide Crag Hound", "Sabueso de Escarcha", "Cão da Geada"),
        GlossaryTerm("enemy_homunculus", GlossaryCategory.ENEMY, "Fume-Born Homunculus", "Homúnculo de Humo", "Homúnculo de Fumaça"),
        GlossaryTerm("enemy_goblin_skirmisher", GlossaryCategory.ENEMY, "Goblin Skirmisher", "Hostigador Trasgo", "Escaramuçador Goblin"),
        GlossaryTerm("enemy_high_blood_acolyte", GlossaryCategory.ENEMY, "High Blood-Acolyte", "Sumo Acólito Carmesí", "Sumo Acólito Carmesim"),
        GlossaryTerm("enemy_mine_kobold", GlossaryCategory.ENEMY, "Mine-Shaft Kobold", "Kóbold de la Mina", "Kobold da Mina"),
        GlossaryTerm("enemy_obsidian_sentinel", GlossaryCategory.ENEMY, "Obsidian Sentinel", "Centinela de Obsidiana", "Sentinela de Obsidiana"),
        GlossaryTerm("enemy_plague_crow_swarm", GlossaryCategory.ENEMY, "Plague-Crow Swarm", "Bandada de Cuervos de Plaga", "Bando de Corvos da Praga"),
        GlossaryTerm("enemy_runic_construct", GlossaryCategory.ENEMY, "Runic Iron Construct", "Constructo Rúnico", "Construto de Ferro Rúnico"),
        GlossaryTerm("enemy_seared_wraith", GlossaryCategory.ENEMY, "Seared Shadow Wraith", "Espectro Abrasado", "Espectro Queimado"),
        GlossaryTerm("enemy_shadow_wraith", GlossaryCategory.ENEMY, "Shadow Wraith", "Espectro de Sombra", "Espectro Sombrio"),
        GlossaryTerm("enemy_shadow_assassin", GlossaryCategory.ENEMY, "Shadow-Cloaked Assassin", "Asesino de Sombras", "Assassino das Sombras"),
        GlossaryTerm("enemy_skeletal_footman", GlossaryCategory.ENEMY, "Skeletal Footman", "Infante Esquelético", "Soldado Esquelético"),
        GlossaryTerm("enemy_skeletal_halberdier", GlossaryCategory.ENEMY, "Skeletal Halberdier", "Alabardero Esquelético", "Alabardeiro Esquelético"),
        GlossaryTerm("enemy_skeletal_sergeant", GlossaryCategory.ENEMY, "Skeletal Sergeant", "Sargento Esquelético", "Sargento Esquelético"),
        GlossaryTerm("enemy_sleet_harpy", GlossaryCategory.ENEMY, "Sleet-Winged Harpy", "Arpía del Aguanieve", "Harpia do Granizo"),
        GlossaryTerm("enemy_spectral_knight", GlossaryCategory.ENEMY, "Spectral Tower Knight", "Caballero Espectral", "Cavaleiro Espectral"),
        GlossaryTerm("enemy_stone_gargoyle", GlossaryCategory.ENEMY, "Stone Gargoyle", "Gárgola de Piedra", "Gárgula de Pedra"),
        GlossaryTerm("enemy_storm_harpy", GlossaryCategory.ENEMY, "Storm Harpy", "Arpía de la Tormenta", "Harpia da Tempestade"),
        GlossaryTerm("enemy_tunnel_ghoul", GlossaryCategory.ENEMY, "Tunnel Ghoul", "Necrófago del Túnel", "Carniçal do Túnel"),
        GlossaryTerm("enemy_ashen_acolyte", GlossaryCategory.ENEMY, "Ashen Acolyte", "Acólito de Ceniza", "Acólito das Cinzas"),
        GlossaryTerm("enemy_ember_sentinel", GlossaryCategory.ENEMY, "Ember-Forged Sentinel", "Centinela Forjado en Brasa", "Sentinela Forjada em Brasa"),
    )

    val byId: Map<String, GlossaryTerm> = terms.associateBy { it.id }

    fun nameOf(id: String, lang: AppLanguage): String = byId[id]?.forLanguage(lang) ?: id

    private data class ForbiddenRule(
        val regex: Regex,
        val canonical: String,
    )

    private val forbiddenByLanguage: Map<AppLanguage, List<ForbiddenRule>> = mapOf(
        AppLanguage.PT_BR to listOf(
            ForbiddenRule(Regex("""\bSanto Aldous\b"""), "São Aldous"),
            ForbiddenRule(Regex("""\b[Ss]anctum\b"""), "Santuário"),
            ForbiddenRule(Regex("""\bOakhaven\b"""), "Valecarvalho"),
            ForbiddenRule(Regex("""\bFelgrim's Peak\b"""), "Pico Felgrim"),
            ForbiddenRule(Regex("""\bcorda (?:com|e) arpéu\b"""), "Corda e Arpéu"),
            ForbiddenRule(Regex("""\blanterna anã\b"""), "Lanterna Anã"),
            ForbiddenRule(Regex("""\bpoção de vida\b"""), "Poção de Vida"),
            ForbiddenRule(Regex("""\bselo de obsidiana\b"""), "Selo de Obsidiana"),
            ForbiddenRule(Regex("""\bsinete de Valecarvalho\b"""), "Sinete de Valecarvalho"),
            ForbiddenRule(Regex("""\bfeiticeiro Malakor\b"""), "Feiticeiro Malakor"),
            ForbiddenRule(Regex("""\bAmuleto Lua de Prata\b"""), "Amuleto da Lua de Prata"),
            ForbiddenRule(Regex("""\bChave de Ferro\b(?! da Portaria)"""), "Chave de Ferro da Portaria"),
        ),
        AppLanguage.ES to listOf(
            ForbiddenRule(Regex("""\bSanto Aldous\b"""), "San Aldous"),
            ForbiddenRule(Regex("""\b[Ss]anctum\b"""), "Santuario"),
            ForbiddenRule(Regex("""\bOakhaven\b"""), "Valroble"),
            ForbiddenRule(Regex("""\bFelgrim's Peak\b"""), "Pico Felgrim"),
            ForbiddenRule(Regex("""\bpoción de vida\b"""), "Poción de Vida"),
            ForbiddenRule(Regex("""\bsello de Valroble\b"""), "Sello de Valroble"),
            ForbiddenRule(Regex("""\bhechicero Malakor\b"""), "Hechicero Malakor"),
            ForbiddenRule(Regex("""\bAmuleto Luna de Plata\b"""), "Amuleto de Luna de Plata"),
            ForbiddenRule(Regex("""\bLlave de Hierro\b(?! de la Puerta)"""), "Llave de Hierro de la Puerta"),
        ),
        AppLanguage.EN to listOf(
            ForbiddenRule(Regex("""\b[Dd]warven [Ll]antern\b"""), "Dwarven Storm-Lantern"),
            ForbiddenRule(Regex("""\bvillage signet\b"""), "Oakhaven Signet"),
            ForbiddenRule(Regex("""\bsorcerer Malakor\b"""), "Sorcerer Malakor"),
            ForbiddenRule(Regex("""\bsanctum\b"""), "Sanctum"),
            ForbiddenRule(Regex("""\bValecarvalho\b"""), "Oakhaven"),
            ForbiddenRule(Regex("""\bValroble\b"""), "Oakhaven"),
        ),
    )

    private val canonicalEnemiesByLang: Map<AppLanguage, Set<String>> = AppLanguage.entries.associateWith { lang ->
        terms
            .filter { it.category == GlossaryCategory.ENEMY || it.category == GlossaryCategory.BOSS }
            .map { it.forLanguage(lang) }
            .toSet()
    }

    /**
     * Validates a collection of [StorySection]s against the official glossary rules,
     * rejecting any forbidden/drifted translation variants or unregistered enemy names.
     */
    fun validateBookSections(
        language: AppLanguage,
        sections: Collection<StorySection>,
    ): List<GlossaryViolation> {
        val rules = forbiddenByLanguage[language].orEmpty()
        val allowedEnemies = canonicalEnemiesByLang[language].orEmpty()
        val violations = mutableListOf<GlossaryViolation>()

        for (sec in sections) {
            val fields = buildList {
                add(sec.location)
                add(sec.title)
                add(sec.narrative)
                sec.choices.forEach { add(it.label) }
                sec.luckTest?.let { add(it.prompt) }
            }
            for (text in fields) {
                for (rule in rules) {
                    val m = rule.regex.find(text)
                    if (m != null) {
                        violations += GlossaryViolation(
                            sectionId = sec.id,
                            language = language,
                            foundVariant = m.value,
                            canonicalTerm = rule.canonical,
                        )
                    }
                }
            }
            sec.combat?.enemies?.forEach { enemy ->
                if (enemy.name !in allowedEnemies) {
                    violations += GlossaryViolation(
                        sectionId = sec.id,
                        language = language,
                        foundVariant = enemy.name,
                        canonicalTerm = "Registered Glossary Enemy",
                    )
                }
            }
        }
        return violations
    }
}
