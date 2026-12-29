package com.example.froddom.domain

import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Session 74: Froddom's second endgame, apart from the Shattered Crown Rifts: the Star Chart. Where a Rift is a fast, random run opened at the
 * Rift Stone with a [RiftCrest], a Vision is a *fixed place*: its name, tileset, winding layout and Guardian never change, and it is opened at the
 * Starlight Astrolabe with a [StarLens] made for it. Felling its Guardian lights its star, which opens the stars it is joined to. There is
 * nothing to buy or spend on the chart, and there must never be: **no points, no upgrades**. The two feed each other: Rifts drop Star-Lenses,
 * Visions drop Rift Crests. Session 98: a hero who has lit enough of it may attune up to three lit stars, whose lenses turn up more often ([AttunedStars]). Session 97: up to three [StarOffering]s, found and used up like the lens itself, sweeten one Vision.
 */
enum class VisionBiome(val displayName: String, val flavor: String) {
  MOSS_HOLLOW("Briar Hollow", "Root and moss, and something that hunts between them"),
  BONECRYPT("Sunken Abbey", "Drowned aisles where the candles never went out"),
  COPPERMILL("Coppermill Foundry", "Slag-warm stone and the grind of brass teeth"),
  HIGHROAD("King's Highroad", "Cobbles the hedges have been swallowing for years"),
  FUNGAL_GROTTO("Fungal Wilds", "Damp earth lit by whatever grows on it"),
  CRYSTAL_GALLERY("Crystal Galleries", "Violet stone that hums when you stand still"),
  ROOT_VAULT("Petrified Root-Vaults", "Resin, bark and pillars that were once alive"),
  SUNSTONE_TERRACE("Sunstone Approach", "Warm terraces above the clouds"),
  SUNSTONE_BELFRY("Clockwork Belfry", "Gilded floors that tick underfoot"),
  SPIRE_SUMMIT("Sunstone Summit", "Pale stone bleached by a sun too close"),
  STARFALL_SANCTUM("Starfall Sanctum", "Midnight marble, still warm from the fall"),
  ASTRAL_CAUSEWAY("Astral Causeway", "A road laid over nothing at all"),
  STAR_CROWN("Star-Crown Observatory", "White marble under every star there is"),
  /** Session 99: the Vision Realms' own tilesets, with [STARFALL_SANCTUM]. Those above are for hand-laid Visions now. */
  WHISPERING_GLADE("Whispering Glade", "Mossy ruins that lean in to listen"),
  TIDEWORN_COAST("Tideworn Coast", "Sea-stone and wet sand, and a tide that keeps what it takes"),
  SUNKEN_ROOT("Sunken Root-Vault", "Roots drink the dark here, and glow with it"),
  CLOCKWORK_BELFRY("Clockwork Belfry", "Lantern-lit brass that has never once been late"),
  SUNSTONE_SPIRE("Sunstone Spire", "Marble terraces where noon does not end"),
  /** Session 103: the end of the chart ([Apex]). */
  CELESTIAL_APEX("Celestial Apex", "Gold and obsidian, with nothing above it");

  /** Session 99: the realm a Vision in this tileset lies in, unless it says otherwise. */
  val realm: VisionRealm get() = when (this) {
    MOSS_HOLLOW, HIGHROAD, WHISPERING_GLADE -> VisionRealm.WHISPERING_GLADE
    BONECRYPT, TIDEWORN_COAST -> VisionRealm.TIDEWORN_COAST
    FUNGAL_GROTTO, CRYSTAL_GALLERY, ROOT_VAULT, SUNKEN_ROOT -> VisionRealm.SUNKEN_ROOT_VAULT
    COPPERMILL, SUNSTONE_BELFRY, CLOCKWORK_BELFRY -> VisionRealm.CLOCKWORK_BELFRY
    SUNSTONE_TERRACE, SPIRE_SUMMIT, SUNSTONE_SPIRE -> VisionRealm.SUNSTONE_SPIRE
    STARFALL_SANCTUM, ASTRAL_CAUSEWAY, STAR_CROWN, CELESTIAL_APEX -> VisionRealm.STARFALL_SANCTUM
  }
}

/**
 * Session 99: the six realms the chart's stars open on. A realm is a Vision's ground ([tileset]), its light and air, its four creatures (`engine/VisionCast`) and
 * the [guardian] whose home it is.
 */
enum class VisionRealm(val displayName: String, val flavor: String) {
  WHISPERING_GLADE("Whispering Glade", "Mossy ruins in green and gold, and something counting your steps"),
  TIDEWORN_COAST("Tideworn Coast", "Drowned crews still work this shore, and they are short of hands"),
  SUNKEN_ROOT_VAULT("Sunken Root-Vault", "Glowing caverns where the spores drift up, never down"),
  CLOCKWORK_BELFRY("Clockwork Belfry", "Brass floors that tick, and wait for you to miss a beat"),
  SUNSTONE_SPIRE("Sunstone Spire", "Marble terraces under a noon that never moves on"),
  STARFALL_SANCTUM("Starfall Sanctum", "Obsidian bridges over nothing, by the light of what fell");

  val tileset: VisionBiome get() = when (this) {
    WHISPERING_GLADE -> VisionBiome.WHISPERING_GLADE
    TIDEWORN_COAST -> VisionBiome.TIDEWORN_COAST
    SUNKEN_ROOT_VAULT -> VisionBiome.SUNKEN_ROOT
    CLOCKWORK_BELFRY -> VisionBiome.CLOCKWORK_BELFRY
    SUNSTONE_SPIRE -> VisionBiome.SUNSTONE_SPIRE
    STARFALL_SANCTUM -> VisionBiome.STARFALL_SANCTUM
  }
  val guardian: VisionGuardian get() = when (this) {
    WHISPERING_GLADE -> VisionGuardian.BRAMBLEHEART
    TIDEWORN_COAST -> VisionGuardian.THALASSOR
    SUNKEN_ROOT_VAULT -> VisionGuardian.MYCELIA
    CLOCKWORK_BELFRY -> VisionGuardian.VESPER_IX
    SUNSTONE_SPIRE -> VisionGuardian.PYRRHUS
    STARFALL_SANCTUM -> VisionGuardian.NYX_VAEL
  }
}

/** Who waits at a Vision's far end. Only bosses with a full set of poses of their own (see DESIGN_STANDARDS.md). */
enum class VisionGuardian(val displayName: String, /** Session 99: what is left of the name once a place is added to it. */ val shortName: String = displayName) {
  GRIMFANG("Grimfang"),
  HOLLOWBONE("Abbot Hollowbone"),
  IRONWHISKER("Foreman Ironwhisker"),
  VANE("High Inquisitor Vane"),
  KRAG("Krag"),
  CORVUS("Belfry Master Corvus"),
  SOLARIUS("Archon Solarius"),
  AELIRA("Star-Seer Aelira"),
  MALAKOR("Lord Malakor"),
  AURELION("Sovereign Aurelion"),
  // Session 99: the six realms' own.
  BRAMBLEHEART("Thorn-Warden Brambleheart", "Brambleheart"),
  THALASSOR("Thalassor, the Tideworn Kraken", "Thalassor"),
  MYCELIA("Mycelia, Broodmother", "Mycelia"),
  VESPER_IX("Grand Automaton Vesper-IX", "Vesper-IX"),
  PYRRHUS("Sol-Archon Pyrrhus", "Pyrrhus"),
  NYX_VAEL("Nyx-Vael, Herald of the Rift", "Nyx-Vael"),
  /** Session 103: no star's Guardian: he waits at the [Apex]. */
  AETHERION("Aetherion, the Celestial Apex", "Aetherion"),
}

/** The overall lie of a Vision's ground (how `engine/OrganicGen` lays out its hollows before it wears them natural). */
enum class VisionShape { WINDING, RING, FORK, CAVERNS, SPIRAL, ISLES }

/**
 * One star of the chart. [id] is saved: append, never rename. [x] runs along the tiers (1–15) and [y] across the chart (0–4), with the drift that
 * makes it a constellation and not a grid. [seed] grows the Vision's layout and never changes, so a named Vision is always the same place.
 */
class Vision(
  val id: String, val name: String, val tier: Int, val lane: Float, realm: VisionRealm, guardian: VisionGuardian, val shape: VisionShape,
  /** Session 77: laid by hand instead of grown from [seed], and then in the tileset and under the Guardian it says. */
  val blueprint: VisionBlueprint? = null,
) {
  /** Session 99: which of the six realms it opens on; a blueprint may name one, and else has its tileset's. */
  val realm: VisionRealm = if (blueprint == null) realm else blueprint.realm
  val biome: VisionBiome = blueprint?.biome ?: realm.tileset
  val guardian: VisionGuardian = blueprint?.guardian ?: guardian
  /** Session 101: two islands with nothing but a pair of Waystone Pads between them ([StarChart.TWIN_ISLES]). A hand-laid Vision never says so of itself. */
  val twinIsle: Boolean = blueprint == null && id in StarChart.TWIN_ISLES
  /** Its realm as every subtitle has it: "Tideworn Coast · Twin-Isle". */
  val realmLine: String get() = this.realm.displayName + if (twinIsle) " · $TWIN_ISLE" else ""
  /** The same star, its Vision laid by [blueprint]. */
  fun laid(blueprint: VisionBlueprint?): Vision = if (blueprint == null) this else Vision(id, name, tier, lane, realm, guardian, shape, blueprint)

  /** FNV-1a of the id, written out so every platform agrees. */
  val seed: Long = id.fold(2166136261L) { h, c -> ((h xor c.code.toLong()) * 16777619L) and 0xFFFFFFFFL }
  val x: Float = tier + ((seed ushr 5) % 100 - 50) / 50f * 0.24f
  val y: Float = lane + 0.62f * sin(tier * 0.62f) + ((seed ushr 13) % 100 - 50) / 50f * 0.2f
  val guardianName: String get() = "${guardian.shortName}, Keeper of ${if (name.startsWith("The ")) name.replaceFirst("The", "the") else name}"

  companion object { const val TWIN_ISLE = "Twin-Isle" }
}

/** The chart itself: every Vision and the constellation lines between them. Pure data. */
object StarChart {
  const val TIERS = 15

  /** Session 101: the twelve stars whose Vision is a Twin-Isle, two in each realm. All the others are one landmass without a single pad: it is a rare sight, and should stay one. */
  val TWIN_ISLES: Set<String> = setOf(
    "thornwood_dell", "zenith_sanctum", "drowned_cloister", "last_horizon", "mycelium_deeps", "void_rift_narrows",
    "slagworks_sump", "thousand_cog_nave", "inquisitors_approach", "scorched_parapet", "amethyst_hollow", "violet_abyss",
  )

  private fun tier(tier: Int, vararg rows: Vision4): List<Vision> = rows.mapIndexed { i, r ->
    Vision(r.id, r.name, tier, if (rows.size == 5) i.toFloat() else i + 0.5f, r.realm, r.guardian, r.shape)
  }
  private class Vision4(val id: String, val name: String, val realm: VisionRealm, val guardian: VisionGuardian, val shape: VisionShape)
  private fun v(id: String, name: String, realm: VisionRealm, shape: VisionShape, guardian: VisionGuardian = realm.guardian) = Vision4(id, name, realm, guardian, shape)

  /** 68 stars: five in every odd tier, four in every even one. Session 99: each in one of the six realms, no tier with fewer than four of them, under its realm's Guardian but for ten that keep an old one. As they are grown; [visions] has the hand-laid ones. */
  internal val grown: List<Vision> = listOf(
    tier(1,
      v("moss_vault", "Moss-Vault", VisionRealm.SUNKEN_ROOT_VAULT, VisionShape.WINDING),
      v("old_quarry", "Old Quarry", VisionRealm.CLOCKWORK_BELFRY, VisionShape.CAVERNS),
      v("pilgrims_ossuary", "Pilgrim's Ossuary", VisionRealm.TIDEWORN_COAST, VisionShape.FORK),
      v("thornwood_dell", "Thornwood Dell", VisionRealm.WHISPERING_GLADE, VisionShape.RING),
      v("hedge_knights_rest", "Hedge-Knight's Rest", VisionRealm.WHISPERING_GLADE, VisionShape.WINDING)),
    tier(2,
      v("drowned_cloister", "Drowned Cloister", VisionRealm.TIDEWORN_COAST, VisionShape.RING),
      v("cinder_sluice", "Cinder Sluice", VisionRealm.SUNSTONE_SPIRE, VisionShape.WINDING),
      v("briar_labyrinth", "Briar Labyrinth", VisionRealm.WHISPERING_GLADE, VisionShape.CAVERNS),
      v("milestone_barrows", "Milestone Barrows", VisionRealm.STARFALL_SANCTUM, VisionShape.FORK)),
    tier(3,
      v("candlewick_crypt", "Candlewick Crypt", VisionRealm.SUNSTONE_SPIRE, VisionShape.SPIRAL),
      v("slagworks_sump", "Slagworks Sump", VisionRealm.CLOCKWORK_BELFRY, VisionShape.ISLES),
      v("sporelight_grotto", "Sporelight Grotto", VisionRealm.SUNKEN_ROOT_VAULT, VisionShape.CAVERNS),
      v("grimfangs_run", "Grimfang's Run", VisionRealm.WHISPERING_GLADE, VisionShape.FORK, VisionGuardian.GRIMFANG),
      v("gallows_crossroads", "Gallows Crossroads", VisionRealm.STARFALL_SANCTUM, VisionShape.RING)),
    tier(4,
      v("abbots_undercroft", "Abbot's Undercroft", VisionRealm.TIDEWORN_COAST, VisionShape.FORK, VisionGuardian.HOLLOWBONE),
      v("broken_millrace", "Broken Millrace", VisionRealm.CLOCKWORK_BELFRY, VisionShape.RING),
      v("toadstool_warren", "Toadstool Warren", VisionRealm.SUNKEN_ROOT_VAULT, VisionShape.SPIRAL),
      v("inquisitors_approach", "Inquisitor's Approach", VisionRealm.SUNSTONE_SPIRE, VisionShape.WINDING, VisionGuardian.VANE)),
    tier(5,
      v("weeping_catacomb", "Weeping Catacomb", VisionRealm.TIDEWORN_COAST, VisionShape.CAVERNS),
      v("boilermans_folly", "Boilerman's Folly", VisionRealm.CLOCKWORK_BELFRY, VisionShape.SPIRAL, VisionGuardian.IRONWHISKER),
      v("glowcap_warrens", "Glowcap Warrens", VisionRealm.SUNKEN_ROOT_VAULT, VisionShape.WINDING),
      v("amethyst_hollow", "Amethyst Hollow", VisionRealm.STARFALL_SANCTUM, VisionShape.ISLES),
      v("rootbound_stair", "Rootbound Stair", VisionRealm.WHISPERING_GLADE, VisionShape.FORK)),
    tier(6,
      v("blighted_toll_road", "Blighted Toll-Road", VisionRealm.TIDEWORN_COAST, VisionShape.WINDING),
      v("lantern_moth_cavern", "Lantern-Moth Cavern", VisionRealm.SUNKEN_ROOT_VAULT, VisionShape.RING),
      v("shardfall_gallery", "Shardfall Gallery", VisionRealm.STARFALL_SANCTUM, VisionShape.FORK),
      v("petrified_arbor", "Petrified Arbor", VisionRealm.WHISPERING_GLADE, VisionShape.CAVERNS)),
    tier(7,
      v("black_thorn_court", "Black-Thorn Court", VisionRealm.WHISPERING_GLADE, VisionShape.RING),
      v("mycelium_deeps", "Mycelium Deeps", VisionRealm.SUNKEN_ROOT_VAULT, VisionShape.ISLES),
      v("geode_cathedral", "Geode Cathedral", VisionRealm.STARFALL_SANCTUM, VisionShape.SPIRAL),
      v("resin_vault", "Resin Vault", VisionRealm.SUNSTONE_SPIRE, VisionShape.WINDING),
      v("colossus_burrow", "Colossus Burrow", VisionRealm.SUNKEN_ROOT_VAULT, VisionShape.CAVERNS, VisionGuardian.KRAG)),
    tier(8,
      v("sunken_spore_canal", "Sunken Spore-Canal", VisionRealm.TIDEWORN_COAST, VisionShape.FORK),
      v("singing_crystal_mine", "Singing Crystal Mine", VisionRealm.CLOCKWORK_BELFRY, VisionShape.WINDING),
      v("hollow_root_maze", "Hollow-Root Maze", VisionRealm.SUNKEN_ROOT_VAULT, VisionShape.CAVERNS),
      v("dawnlit_terrace", "Dawnlit Terrace", VisionRealm.SUNSTONE_SPIRE, VisionShape.RING)),
    tier(9,
      v("violet_abyss", "Violet Abyss", VisionRealm.STARFALL_SANCTUM, VisionShape.ISLES),
      v("amber_root_hall", "Amber Root-Hall", VisionRealm.WHISPERING_GLADE, VisionShape.RING),
      v("sunstone_steps", "Sunstone Steps", VisionRealm.SUNSTONE_SPIRE, VisionShape.WINDING),
      v("falconers_ledge", "Falconer's Ledge", VisionRealm.TIDEWORN_COAST, VisionShape.FORK),
      v("rusted_clockyard", "Rusted Clockyard", VisionRealm.CLOCKWORK_BELFRY, VisionShape.CAVERNS)),
    tier(10,
      v("beacon_cliffs", "Beacon Cliffs", VisionRealm.TIDEWORN_COAST, VisionShape.CAVERNS),
      v("sunstone_belfry", "Sunstone Belfry", VisionRealm.CLOCKWORK_BELFRY, VisionShape.SPIRAL),
      v("pendulum_halls", "Pendulum Halls", VisionRealm.SUNKEN_ROOT_VAULT, VisionShape.FORK),
      v("scorched_parapet", "Scorched Parapet", VisionRealm.SUNSTONE_SPIRE, VisionShape.WINDING)),
    tier(11,
      v("skyward_bridge", "Skyward Bridge", VisionRealm.STARFALL_SANCTUM, VisionShape.WINDING),
      v("bellringers_rest", "Bellringer's Rest", VisionRealm.CLOCKWORK_BELFRY, VisionShape.RING, VisionGuardian.CORVUS),
      v("thousand_cog_nave", "Thousand-Cog Nave", VisionRealm.CLOCKWORK_BELFRY, VisionShape.ISLES),
      v("noonday_spire", "Noonday Spire", VisionRealm.SUNSTONE_SPIRE, VisionShape.SPIRAL),
      v("gilded_aerie", "Gilded Aerie", VisionRealm.WHISPERING_GLADE, VisionShape.CAVERNS)),
    tier(12,
      v("archons_causeway", "Archon's Causeway", VisionRealm.SUNSTONE_SPIRE, VisionShape.FORK, VisionGuardian.SOLARIUS),
      v("zenith_sanctum", "Zenith Sanctum", VisionRealm.WHISPERING_GLADE, VisionShape.RING),
      v("fallen_star_crater", "Fallen Star Crater", VisionRealm.STARFALL_SANCTUM, VisionShape.CAVERNS),
      v("moonwell_cloister", "Moonwell Cloister", VisionRealm.SUNKEN_ROOT_VAULT, VisionShape.WINDING)),
    tier(13,
      v("starfall_sanctum", "Starfall Sanctum", VisionRealm.STARFALL_SANCTUM, VisionShape.RING),
      v("comets_grave", "Comet's Grave", VisionRealm.STARFALL_SANCTUM, VisionShape.FORK),
      v("astral_drift", "Astral Drift", VisionRealm.TIDEWORN_COAST, VisionShape.ISLES),
      v("stargazers_walk", "Stargazer's Walk", VisionRealm.WHISPERING_GLADE, VisionShape.WINDING),
      v("silver_orrery", "Silver Orrery", VisionRealm.CLOCKWORK_BELFRY, VisionShape.SPIRAL)),
    tier(14,
      v("aeliras_mirror", "Aelira's Mirror", VisionRealm.STARFALL_SANCTUM, VisionShape.ISLES, VisionGuardian.AELIRA),
      v("shattered_star_road", "Shattered Star-Road", VisionRealm.SUNSTONE_SPIRE, VisionShape.FORK),
      v("void_rift_narrows", "Void-Rift Narrows", VisionRealm.SUNKEN_ROOT_VAULT, VisionShape.CAVERNS),
      v("constellation_court", "Constellation Court", VisionRealm.CLOCKWORK_BELFRY, VisionShape.RING)),
    tier(15,
      v("crown_of_night", "Crown of Night", VisionRealm.STARFALL_SANCTUM, VisionShape.SPIRAL),
      v("eclipse_throne", "Eclipse Throne", VisionRealm.SUNSTONE_SPIRE, VisionShape.RING, VisionGuardian.MALAKOR),
      v("star_crown_observatory", "Star-Crown Observatory", VisionRealm.STARFALL_SANCTUM, VisionShape.WINDING, VisionGuardian.AURELION),
      v("heavens_anvil", "Heaven's Anvil", VisionRealm.CLOCKWORK_BELFRY, VisionShape.CAVERNS),
      v("last_horizon", "The Last Horizon", VisionRealm.TIDEWORN_COAST, VisionShape.ISLES)),
  ).flatten()
  /** Session 77: every star, those with a blueprint built into the game laid by it. */
  val visions: List<Vision> = grown.map { it.laid(VisionBlueprints.of(it.id)) }

  private val byId: Map<String, Vision> = visions.associateBy { it.id }
  fun vision(id: String?): Vision? = byId[id]
  fun ofTier(tier: Int): List<Vision> = visions.filter { it.tier == tier }

  /**
   * The constellation lines. Every star is half a lane from two of the next tier: it always keeps one of them, chosen so that no star is left
   * without a way in or out, and about half keep both; where a tier has gaps, neighbours in it are joined instead.
   */
  val links: List<Pair<String, String>> = buildList {
    for (t in 1 until TIERS) {
      val here = ofTier(t)
      val next = ofTier(t + 1)
      for (a in here) {
        val ahead = next.filter { abs(it.lane - a.lane) < 0.6f }
        val keep = ahead[(a.seed % ahead.size).toInt()]
        for (b in ahead) if (b === keep || (a.seed xor b.seed) % 5 < 2) add(a.id to b.id)
      }
      for (b in next) if (none { it.second == b.id }) add(here.filter { abs(it.lane - b.lane) < 0.6f }.let { it[(b.seed % it.size).toInt()] }.id to b.id)
    }
    for (t in 1..TIERS) ofTier(t).zipWithNext { a, b -> if ((a.seed xor b.seed) % 10 < 4) add(a.id to b.id) }
  }

  private val neighbours: Map<String, List<Vision>> =
    visions.associate { v -> v.id to links.mapNotNull { (a, b) -> if (a == v.id) byId[b] else if (b == v.id) byId[a] else null } }
  private val places: Map<String, Int> = visions.withIndex().associate { (i, v) -> v.id to i }
  /** Session 98: where [v] stands in [visions], which is how [HeroState.attunedStars] names it. Saves go by its id. */
  fun index(v: Vision): Int = places.getValue(v.id)
  /** The stars joined to [v] by a line. */
  fun linked(v: Vision): List<Vision> = neighbours.getValue(v.id)

  /** Session 75: the pinnacle: the Astrolabe wakes when Aurelion falls, with Rift Tiers 5–15 (it was with the Rift Stone). */
  fun awake(h: HeroState): Boolean = Rifts.pastGate(h)

  /** The creatures of a Vision: Lv 45 in Tier 1 to Lv 55 in Tier 15, a little above a Rift's of the same tier. */
  fun monsterLevel(tier: Int): Int = FIRST_LEVEL + ((tier.coerceIn(1, TIERS) - 1) * (LAST_LEVEL - FIRST_LEVEL) + (TIERS - 1) / 2) / (TIERS - 1)
  const val FIRST_LEVEL = 45
  const val LAST_LEVEL = 55

  /** Can the hero reach [v]: a first star, or one joined to a star they have lit? */
  fun open(chart: ChartState, v: Vision): Boolean = v.tier == 1 || v.id in chart.lit || linked(v).any { it.id in chart.lit }

  /** The highest tier the hero has a way to (and may enter): no Star-Lens is found past it. */
  fun reach(h: HeroState): Int =
    visions.filter { open(h.chart, it) }.maxOf { it.tier }

  /** Why the hero can't open [v] with [item], or null if they can. */
  fun blocker(h: HeroState, v: Vision, item: Item?): String? = when {
    !awake(h) -> COLD
    !open(h.chart, v) -> "No lit star leads to ${v.name} yet. Light one it is joined to."
    item?.lens == null || h.bag.none { it.id == item.id } -> "Needs a ${StarLenses.name(v)}."
    item.lens.visionId != v.id -> "That lens shows ${item.lens.vision.name}, not ${v.name}."
    else -> null
  }
  const val COLD = "The Astrolabe is dark. It turns when Aurelion falls, at the end of ${Act4State.ACT_NUMERAL}."

  /** Session 97: why [offerings] can't go into the tray with a lens, or null if they can. */
  fun trayBlocker(h: HeroState, offerings: Set<StarOffering>): String? = when {
    offerings.size > StarOffering.SOCKETS -> "The tray holds ${StarOffering.SOCKETS} Star-Offerings."
    else -> offerings.firstOrNull { h.offerings(it) <= 0 }?.let { "You have no ${it.displayName}." }
  }

  /** The run [item] opens, with [offerings] in the tray. Its seed is the Vision's own, never rolled. */
  fun plan(item: Item, ceiling: Int, offerings: Set<StarOffering> = emptySet()): RiftPlan? {
    val lens = item.lens ?: return null
    return RiftPlan(lens.vision.tier, RiftBiome.THORNWILD, lens.mods, lens.vision.seed, itemCeiling = ceiling, lens = lens, lensRarity = item.rarity, offerings = offerings)
  }

  /** [h] with [v]'s star lit (and one more Vision cleared), and what a lens of [rarity] completes ([StarTier]). */
  fun light(h: HeroState, v: Vision, rarity: Rarity = Rarity.NORMAL): HeroState = h.copy(chart = h.chart.completed(v, StarTier.of(rarity)))

  /** The stars that lighting [v] would open for the first time. */
  fun opens(chart: ChartState, v: Vision): List<Vision> = if (v.id in chart.lit) emptyList() else linked(v).filter { !open(chart, it) }
}

/**
 * Session 96: how a star has been completed, by the rarity of the lens that opened its Vision. A higher one counts for those below it, so a star's three pips fill
 * from the left: a Rare lens completes all three at once.
 */
enum class StarTier(val label: String) {
  PLAIN("Plain"), MAGIC("Magic"), RARE("Rare");

  companion object {
    /** Session 97: the completion a star of [tier] needs before it adds to the map drops ([ChartState.mapBonus]). */
    fun forMaps(tier: Int): StarTier = if (tier <= 3) PLAIN else if (tier <= 7) MAGIC else RARE
    fun of(r: Rarity): StarTier = if (r == Rarity.NORMAL) PLAIN else if (r == Rarity.MAGIC) MAGIC else RARE
  }
}

/** Session 99: what a star still wants of the hero: [badge] on every lens that leads to it, [line] on the lens's card. A star completed at Rare wants nothing. */
enum class StarTodo(val badge: String, val line: String) {
  UNLIT("NEW ★", "Unlit Star — Clear to light"),
  NEEDS_RARE("★+", "Needs Rare clear for full Atlas bonus"),
}

/** Session 96: what the stars completed at Magic and Rare add to every Vision, in tenths of a percent: more loot, and larger packs. Earned by playing; there is nothing to spend. */
data class ChartBonus(val quantityTenths: Int = 0, val packTenths: Int = 0) {
  val quantityScale: Float get() = 1f + quantityTenths / 1000f
  val packPct: Float get() = packTenths / 10f
  /** "+1.4% Items · +0.6% Packs". */
  val line: String get() = "+${pct(quantityTenths)}% Items" + if (packTenths > 0) " · +${pct(packTenths)}% Packs" else ""
  private fun pct(tenths: Int) = "${tenths / 10}.${tenths % 10}"

  companion object {
    /** Tenths of a percent a star: all 68 at Rare come to +13.6% Item Quantity and +6.8% Pack Size. */
    const val MAGIC_QUANTITY = 1
    const val RARE_QUANTITY = 1
    const val RARE_PACK = 1
    /** Session 97: and what a star completed as its tier asks ([StarTier.forMaps]) adds to the odds of every Rift Crest, Star-Lens and Star-Offering, in Rifts and Visions alike: all 68, +54.4%. */
    const val MAP_DROPS = 8
  }
}

/**
 * What a hero has done on the Star Chart: the stars [lit], how many Visions they have [cleared] in all, and (Session 96) the stars completed with a Magic or better lens and
 * with a Rare one. Nothing else: there is nothing to spend.
 */
data class ChartState(val lit: Set<String> = emptySet(), val cleared: Int = 0, val magic: Set<String> = emptySet(), val rare: Set<String> = emptySet()) {
  /** The highest tier [id] has been completed at, or null while it is dark. */
  fun tier(id: String): StarTier? = if (id in rare) StarTier.RARE else if (id in magic) StarTier.MAGIC else if (id in lit) StarTier.PLAIN else null
  fun has(id: String, t: StarTier): Boolean = (tier(id) ?: return false) >= t

  /** Session 99: what is left to do at the star [id], or null once it is completed at Rare. */
  fun todo(id: String): StarTodo? = when (tier(id)) {
    null -> StarTodo.UNLIT
    StarTier.RARE -> null
    else -> StarTodo.NEEDS_RARE
  }

  fun completed(v: Vision, t: StarTier): ChartState = copy(
    lit = lit + v.id, cleared = cleared + 1, magic = if (t >= StarTier.MAGIC) magic + v.id else magic, rare = if (t >= StarTier.RARE) rare + v.id else rare,
  )

  /** Session 97: the stars completed well enough for their tier to add to the map drops. */
  val mapStars: Int get() = lit.count { id -> StarChart.vision(id)?.let { has(id, StarTier.forMaps(it.tier)) } == true }
  /** Session 97: how much likelier that makes a Rift Crest, a Star-Lens or a Star-Offering, in Rifts and Visions: 0 to 0.544. */
  val mapBonus: Float get() = mapStars * ChartBonus.MAP_DROPS / 1000f
  /** "+4.0% Map Drops". */
  val mapLine: String get() = (mapStars * ChartBonus.MAP_DROPS).let { "+${it / 10}.${it % 10}% Map Drops" }

  val bonus: ChartBonus get() = ChartBonus(magic.size * ChartBonus.MAGIC_QUANTITY + rare.size * ChartBonus.RARE_QUANTITY, rare.size * ChartBonus.RARE_PACK)

  /** The last field is written only by a hero with a Magic or Rare completion: a letter a star, `moss_vault:M`. */
  fun encode(): String = "$cleared;${lit.sorted().joinToString(",")}" +
    (if (magic.isEmpty() && rare.isEmpty()) "" else ";" + (magic + rare).sorted().joinToString(",") { "$it:${if (it in rare) "R" else "M"}" })

  companion object {
    fun decode(s: String?): ChartState {
      if (s == null) return ChartState()
      val fields = s.split(';')
      // A star lit before Session 96 was completed at Plain, whatever its lens was: nobody wrote that down.
      val worked = fields.getOrElse(2) { "" }.split(',').filter { StarChart.vision(it.substringBefore(':')) != null }
      val rare = worked.filter { it.endsWith(":R") }.map { it.substringBefore(':') }.toSet()
      val magic = worked.filter { it.endsWith(":M") }.map { it.substringBefore(':') }.toSet() + rare
      val lit = fields.getOrElse(1) { "" }.split(',').filter { StarChart.vision(it) != null }.toSet() + magic
      return ChartState(lit, maxOf(fields[0].toIntOrNull() ?: 0, lit.size), magic, rare)
    }
  }
}

/**
 * Session 98: the Attuned Stars: up to three lit stars a hero favours, whose lenses are then found more often ([StarLenses.weight]). [HeroState.attunedStars] has them by their
 * [StarChart.index], in the order they were picked; they can be changed at will and cost nothing. Pure.
 */
object AttunedStars {
  /** The numbers of lit stars that open the slots. */
  val UNLOCKED_AT = listOf(20, 40, 60)
  fun slots(chart: ChartState): Int = UNLOCKED_AT.count { chart.lit.size >= it }
  /** What opens the next slot, or null with all of them open. */
  fun nextAt(chart: ChartState): Int? = UNLOCKED_AT.firstOrNull { chart.lit.size < it }
  fun of(h: HeroState): List<Vision> = h.attunedStars.map { StarChart.visions[it] }
  fun has(h: HeroState, v: Vision): Boolean = StarChart.index(v) in h.attunedStars

  /** Why [v] can't be attuned (one that is can always be let go), or null if it can. */
  fun blocker(h: HeroState, v: Vision): String? = when {
    has(h, v) -> null
    v.id !in h.chart.lit -> "Only a lit star can be attuned."
    h.attunedStars.size < slots(h.chart) -> null
    slots(h.chart) == 0 -> "The first slot opens at ${UNLOCKED_AT.first()} lit stars."
    else -> "Every slot is taken: let another star go first."
  }
  /** [h] with [v] attuned, or let go if it was; null if it can't be. */
  fun toggled(h: HeroState, v: Vision): HeroState? =
    if (blocker(h, v) != null) null else StarChart.index(v).let { h.copy(attunedStars = if (it in h.attunedStars) h.attunedStars - it else h.attunedStars + it) }

  /** By id, so a star added to the chart later moves nobody's. */
  fun encode(stars: List<Int>): String = stars.joinToString(",") { StarChart.visions[it].id }
  fun decode(s: String?, chart: ChartState): List<Int> =
    s.orEmpty().split(',').filter { it in chart.lit }.mapNotNull { StarChart.vision(it) }.map { StarChart.index(it) }.distinct().take(slots(chart))
}

/** Session 74: what a Star-Lens carries: the one Vision it shows, and its modifiers. Saved on the [Item] as `vision_id:MOD.MOD`, and (Session 98) `vision_id:MOD.MOD:FATE` once Star-Sealed. */
data class StarLens(val visionId: String, val mods: List<RiftModifier> = emptyList(), val fate: StarfallFate? = null) {
  /** Session 103: the Apex's own plan has a lens too, which is never an item: [decode] knows only the chart's. */
  val vision: Vision get() = if (visionId == Apex.ID) Apex.vision else StarChart.vision(visionId)!!
  val juice: RiftJuice get() = fate?.juice(mods) ?: RiftJuice.of(mods)
  val starSealed: Boolean get() = fate != null
  fun encode(): String = "$visionId:${mods.joinToString(".") { it.name }}" + (fate?.let { ":${it.name}" } ?: "")

  companion object {
    /** Unknown and repeated modifiers are skipped; a Vision that isn't on the chart is null. */
    fun decode(s: String?): StarLens? {
      val v = StarChart.vision(s?.substringBefore(':')) ?: return null
      val parts = s!!.split(':')
      val fate = StarfallFate.of(parts.getOrNull(2))
      val mods = parts.getOrElse(1) { "" }.split('.').mapNotNull { n -> RiftModifier.saved(n) }
      return StarLens(v.id, mods.distinct().take(RiftCrests.cap(fate)), fate)
    }
  }
}

/**
 * Star-Lenses: items in [Slot.STAR_LENS], each named for its Vision and used up when it opens it. Worked with the same orbs, the same modifiers
 * and the same rules as a [RiftCrest] ([RiftCrests.restriction]), and like one without Forging Potential.
 */
object StarLenses {
  const val NOT_WORN = "Set it in the Starlight Astrolabe"
  /** The item level written on a lens: the ceiling of the loot it leads to. */
  fun itemLevel(v: Vision): Int = Rifts.lootLevel(StarChart.monsterLevel(v.tier), LootGenerator.STARFALL_ITEM_LEVEL)
  fun name(v: Vision): String = "Tier ${v.tier} ${v.name} Vision Lens"

  fun of(v: Vision, mods: List<RiftModifier>, id: Long): Item {
    require(mods.size <= RiftCrests.MAX_MODS)
    val rarity = if (mods.isEmpty()) Rarity.NORMAL else if (mods.size <= 2) Rarity.MAGIC else Rarity.RARE
    return Item(
      id, name(v), Slot.STAR_LENS, rarity, itemLevel(v), Stats.ZERO, emptyList(), name(v), lens = StarLens(v.id, mods),
    )
  }

  /** A lens off the ground: Normal, Magic or Rare at a Crest's odds. */
  fun rollDrop(v: Vision, id: Long, random: Random): Item = of(v, RiftCrests.rollMods(random), id)

  // ---- odds ----
  // Session 97: the Guardians' are before Map Juice, tier and Star Chart ([RiftCrests.mapOdds]).
  const val RIFT_GUARDIAN_CHANCE = 0.28f
  const val VISION_GUARDIAN_CHANCE = 0.34f
  const val NAMED_CHANCE = 0.05f
  const val MAGIC_CHANCE = 0.01f
  const val BOSS_CHANCE = 0.6f
  const val MAX_CHANCE = 0.85f
  /** A Vision Guardian's odds at a Rift Crest: more than a Rift's own, so the chart keeps the Rift Stone supplied. */
  const val CREST_CHANCE = 0.24f
  const val MAX_CREST_CHANCE = 0.80f
  const val CREST_NAMED_CHANCE = 0.02f

  /** The odds of a Star-Lens at [base] in the open map ([RiftCrests.mapOdds]). */
  fun chance(base: Float, plan: RiftPlan, atlas: Float = 0f): Float = RiftCrests.mapOdds(base, plan, atlas, MAX_CHANCE)
  /** The odds of a Rift Crest at [base] in a Vision. */
  fun crestChance(base: Float, plan: RiftPlan, atlas: Float = 0f): Float = RiftCrests.mapOdds(base, plan, atlas, MAX_CREST_CHANCE)

  /** Session 97: a star still dark is this much likelier to be shown than one already lit, and one that is joined to the Vision being walked as much again. */
  const val DARK_WEIGHT = 3
  const val JOINED_WEIGHT = 3
  /** Session 98: and one the hero has attuned this much likelier, on top of all that. */
  const val ATTUNED_WEIGHT = 3
  fun weight(h: HeroState, v: Vision, inside: Vision?): Int =
    (if (v.id in h.chart.lit) 1 else if (inside != null && StarChart.linked(inside).any { it.id == v.id }) DARK_WEIGHT * JOINED_WEIGHT else DARK_WEIGHT) *
      (if (AttunedStars.has(h, v)) ATTUNED_WEIGHT else 1)

  /**
   * Which Vision a lens found at [tier] shows: of that tier, never past what the hero's lit stars lead to ([StarChart.reach]), and always a star they can open
   * ([weight]). [inside] is the Vision it is found in.
   */
  fun pick(h: HeroState, tier: Int, random: Random, inside: Vision? = null): Vision {
    val top = tier.coerceIn(1, StarChart.reach(h))
    val open = StarChart.visions.filter { it.tier <= top && StarChart.open(h.chart, it) }
    val best = open.maxOf { it.tier }
    return open.filter { it.tier == best }.flatMap { v -> List(weight(h, v, inside)) { v } }.random(random)
  }

  /** The Rift Crest a Vision pays: about its own tier, never past the first or the last there is. */
  fun crestTier(plan: RiftPlan, random: Random): Int = RiftCrests.foundTier(plan, random).coerceIn(RiftCrests.TIERS)
}

/**
 * Session 97: the Star-Offerings: scarce things found in the endgame and burned, up to [SOCKETS] different ones at a time, beside the Star-Lens that opens a Vision. They
 * are counted in a pouch of their own ([HeroState.starOfferings]), never in the bag. Names are saved: append, never rename.
 */
enum class StarOffering(
  val displayName: String, val short: String, val weight: Int, val color: Long, val effect: String,
  val packSize: Int = 0, val quantity: Int = 0, val rarity: Int = 0, val mapJuice: Int = 0,
) {
  BRAMBLE_WAX("Bramble-Wax Seal", "Wax", 35, 0xFFFF8A6A, "+30% Pack Size and 2 more champion packs", packSize = 30),
  GILDED_ACORN("Gilded Acorn-Relic", "Acorn", 25, 0xFFFFCB5C, "+40% Item Quantity, +35% Loot Rarity, and one more Rare or better item from the Guardian", quantity = 40, rarity = 35),
  SUNSTONE_PRISM("Sunstone Prism", "Prism", 20, 0xFFFFE9A0, "+35% Map Juice, and Crests and Lenses found have a 15% chance to be one tier higher", mapJuice = 35),
  OWL_INCENSE("Owl-Feather Incense", "Incense", 12, 0xFFC9A0FF, "Twice the odds of Crown-Runes and Set pieces from the Guardian and of Set pieces from Named Rares, and +25% Forge Shards"),
  STARLIGHT_COMPASS("Starlight Compass", "Compass", 8, 0xFF8FC4FF, "The Guardian has a 50% base chance of a second Star-Lens, and leaves one more Crafting Orb"),
  ;

  companion object {
    /** Beside the one for the Star-Lens; never two alike. */
    const val SOCKETS = 3
    const val EXTRA_PACKS = 2
    const val PRISM_CLIMB = 0.15f
    const val INCENSE_SCALE = 2f
    const val INCENSE_CAP = 0.95f
    const val INCENSE_SHARDS = 1.25f
    const val COMPASS_CHANCE = 0.50f

    // ---- odds ----
    const val VISION_GUARDIAN_CHANCE = 0.14f
    const val MAX_VISION_CHANCE = 0.35f
    const val RIFT_GUARDIAN_CHANCE = 0.08f
    const val MAX_RIFT_CHANCE = 0.22f
    const val NAMED_CHANCE = 0.012f
    /** Aelira, Malakor and, after his first fall, Aurelion: flat. */
    const val BOSS_CHANCE = 0.15f

    /** The Map Juice that counts here is the lens's or Crest's own: a Sunstone Prism works on maps alone. */
    private fun odds(base: Float, plan: RiftPlan, atlas: Float): Float = base * (1f + plan.juice.crests / 100f) * (1f + atlas)

    /** A map's Guardian's; none in the free Rift Tiers 1–4. */
    fun guardianChance(plan: RiftPlan, atlas: Float = 0f): Float = when {
      plan.lens != null -> odds(VISION_GUARDIAN_CHANCE, plan, atlas).coerceAtMost(MAX_VISION_CHANCE)
      plan.tier > Rifts.GATE_TIER -> odds(RIFT_GUARDIAN_CHANCE * (if (plan.empowered) RiftCrests.EMPOWERED_SCALE else 1f), plan, atlas).coerceAtMost(MAX_RIFT_CHANCE)
      else -> 0f
    }
    fun namedChance(plan: RiftPlan, atlas: Float = 0f): Float = if (plan.lens != null || plan.tier > Rifts.GATE_TIER) odds(NAMED_CHANCE, plan, atlas) else 0f

    fun roll(random: Random): StarOffering {
      var r = random.nextInt(entries.sumOf { it.weight })
      return entries.first { r -= it.weight; r < 0 }
    }

    /** Session 98: what the [burned] ones add to a Vision, in one line, [short] where there is little room; empty without any. */
    fun summary(burned: Set<StarOffering>, short: Boolean = false): String = listOfNotNull(
      burned.sumOf { it.packSize }.takeIf { it > 0 }?.let { "+$it% " + if (short) "Packs" else "Pack Size" },
      burned.sumOf { it.quantity }.takeIf { it > 0 }?.let { "+$it% " + if (short) "Items" else "Item Quantity" },
      burned.sumOf { it.rarity }.takeIf { it > 0 }?.let { "+$it% " + if (short) "Rarity" else "Loot Rarity" },
      burned.sumOf { it.mapJuice }.takeIf { it > 0 }?.let { "+$it% " + if (short) "J" else "Map Juice (J)" },
      if (OWL_INCENSE in burned) (if (short) "2× Rune/Set" else "2× Crown-Rune/Set") else null,
      if (STARLIGHT_COMPASS in burned) (if (short) "Extra Lens" else "Extra Guardian Lens") else null,
    ).joinToString(" · ")

    /** "BRAMBLE_WAX:2,OWL_INCENSE:1" */
    fun encode(m: Map<StarOffering, Int>): String = entries.filter { (m[it] ?: 0) > 0 }.joinToString(",") { "${it.name}:${m[it]}" }
    fun decode(s: String?): Map<StarOffering, Int> = s.orEmpty().split(',').mapNotNull { part ->
      val o = entries.firstOrNull { it.name == part.substringBefore(':') } ?: return@mapNotNull null
      part.substringAfter(':', "").toIntOrNull()?.takeIf { it > 0 }?.let { o to it }
    }.toMap()
  }
}

/** Session 97: everything a Vision will pay, its lens, its offerings and the Star Chart together, in percent more: what the tray says before it is opened. */
data class VisionSummary(val packSize: Float, val quantity: Float, val rarity: Int, val mapJuice: Int) {
  companion object {
    fun of(plan: RiftPlan, bonus: ChartBonus): VisionSummary =
      VisionSummary(plan.packPct + bonus.packPct, (plan.juice.quantityScale * bonus.quantityScale - 1f) * 100f, plan.lootRarity, plan.mapJuice)
  }
}
