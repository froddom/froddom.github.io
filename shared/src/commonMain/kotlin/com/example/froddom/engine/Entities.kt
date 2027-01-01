package com.example.froddom.engine

import com.example.froddom.domain.Apex
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.CraftOrb
import com.example.froddom.domain.Item
import com.example.froddom.domain.SealKey
import com.example.froddom.domain.SideQuest
import com.example.froddom.domain.StarOffering
import kotlin.math.roundToInt

/**
 * Every creature. [windup] is the telegraph time before an attack lands; [attackRange] is how close
 * they want to be ([ranged] ones keep their distance and shoot from it). [level] is the creature's
 * area level: it sets the item level of what it drops and drives Level-Gap scaling (Session 4).
 * [zone] is the quest region a kill counts for (the bosses keep their region's zone even though they
 * live in their own lairs). [armour] mitigates the hero's hits exactly as hero armour does (Session 4).
 *
 * Session 8: [baseHp] / [baseDamage] are the table values; [maxHp] / [damage] add the steeper level
 * curve ([CombatEngine.levelHpScale], [CombatEngine.levelDamageScale]). [wardenKey] marks a Wing Warden
 * (a named side-wing mini-boss holding a Lair Seal Key), drawn with the [art] of an existing creature.
 */
enum class EnemyType(
  val displayName: String,
  val baseHp: Int,
  val baseDamage: Int,
  val speed: Float,
  val radius: Float,
  val aggroRange: Float,
  val attackRange: Float,
  val attackCooldown: Float,
  val windup: Float,
  val xp: Int,
  val lootChance: Float,
  val level: Int,
  val zone: Zone,
  val isBoss: Boolean = false,
  val ranged: Boolean = false,
  val armour: Int = 0,
  /** Session 8: a Wing Warden carries this Lair Seal Key. */
  val wardenKey: SealKey? = null,
  private val artOf: EnemyType? = null,
  /** Session 13: a named mini-boss (Gatekeeper Vesper): always a Named Rare, like the Wardens, but holds no key. */
  val miniBoss: Boolean = false,
  /** Session 35: one of the four ultra-rare Woodland Wanderers ([Wanderers]). */
  val isWanderer: Boolean = false,
  /**
   * Session 64: how much tougher and harder-hitting than its table line this one is. [might] covers everything it does, the attacks sized on the hero's
   * Max HP too ([Enemy.might]). The table values stay as they were, so a Rift that borrows the creature sizes it as before.
   */
  private val ownToughness: Float = 1f,
  private val ownMight: Float = 1f,
) {
  BRIAR_RAT("Briar Thornrat", 34, 5, 3.4f, 0.36f, 6.5f, 0.95f, 1.1f, 0.3f, 12, 0.2f, 2, Zone.BRIAR_HOLLOW),
  BRIAR_TOAD("Briar Spittoad", 26, 7, 2.2f, 0.42f, 8.5f, 6.0f, 2.1f, 0.5f, 15, 0.25f, 3, Zone.BRIAR_HOLLOW, ranged = true),
  BRIAR_BOAR("Briar Bristleboar", 100, 15, 2.1f, 0.62f, 5.5f, 1.35f, 2.4f, 0.75f, 32, 0.45f, 4, Zone.BRIAR_HOLLOW),
  GRIMFANG("Grimfang the Blighted Stoat", 700, 11, 2.7f, 0.8f, 9f, 1.5f, 1.3f, 0.4f, 200, 1f, 6, Zone.BRIAR_HOLLOW, isBoss = true),

  // Session 4 rebalance: the Abbey hits harder, soaks more and wears armour. Session 11 (ActPacing): Lv 7–11, Abbot 13.
  ABBEY_RAT_KNIGHT("Abbey Rat-Knight", 250, 22, 3.1f, 0.45f, 7f, 1.1f, 1.25f, 0.4f, 70, 0.3f, 7, Zone.SUNKEN_CRYPTS, armour = 40),
  CANDLE_WRAITH("Candle-Wraith", 170, 25, 2.5f, 0.42f, 9f, 6.5f, 2.0f, 0.55f, 80, 0.3f, 9, Zone.SUNKEN_CRYPTS, ranged = true, armour = 12),
  STONE_GARGOYLE("Stone Gargoyle", 500, 40, 1.9f, 0.65f, 5f, 1.5f, 2.6f, 0.8f, 130, 0.5f, 11, Zone.SUNKEN_CRYPTS, armour = 90),
  ABBOT_HOLLOWBONE("Abbot Hollowbone", 3600, 27, 2.5f, 0.85f, 10f, 1.6f, 1.4f, 0.45f, 1100, 1f, 13, Zone.SUNKEN_CRYPTS, isBoss = true, armour = 60),

  // ---- Zone 3: The Coppermill Foundry (Session 11: Lv 11–15, Foreman 16) ----
  CLOCKWORK_SAPPER("Clockwork Rat-Sapper", 320, 28, 3.7f, 0.4f, 7.5f, 1.0f, 1.15f, 0.35f, 160, 0.3f, 11, Zone.COPPERMILL_FOUNDRY, armour = 70),
  CINDER_ELEMENTAL("Furnace Cinder-Elemental", 260, 34, 2.4f, 0.46f, 9.5f, 6.8f, 2.0f, 0.5f, 180, 0.3f, 13, Zone.COPPERMILL_FOUNDRY, ranged = true, armour = 25),
  BRASS_AUTOMATON("Brass Automaton", 760, 50, 1.8f, 0.7f, 5.5f, 1.6f, 2.6f, 0.8f, 280, 0.5f, 15, Zone.COPPERMILL_FOUNDRY, armour = 170),
  FOREMAN_IRONWHISKER("Foreman Ironwhisker", 5880, 36, 2.6f, 0.9f, 10f, 1.6f, 1.3f, 0.45f, 2600, 1f, 16, Zone.COPPERMILL_FOUNDRY, isBoss = true, armour = 120),

  // ---- Zone 4: King's Blighted Highroad (Session 11: Lv 15–20, Vane 21) ----
  HEDGE_KNIGHT("Blighted Hedge-Knight", 640, 46, 3.0f, 0.5f, 7.5f, 1.2f, 1.3f, 0.4f, 320, 0.3f, 15, Zone.KINGS_HIGHROAD, armour = 150),
  OWL_MAGUS("Cursed Owl-Magus", 450, 52, 2.6f, 0.46f, 10f, 7.0f, 2.0f, 0.5f, 350, 0.35f, 17, Zone.KINGS_HIGHROAD, ranged = true, armour = 35),
  DREAD_BADGER("Dread Badger", 1150, 66, 2.3f, 0.72f, 6f, 1.5f, 2.4f, 0.75f, 480, 0.5f, 19, Zone.KINGS_HIGHROAD, armour = 220),
  INQUISITOR_VANE("High Inquisitor Vane", 9975, 48, 2.7f, 0.85f, 10f, 1.7f, 1.3f, 0.45f, 5500, 1f, 21, Zone.KINGS_HIGHROAD, isBoss = true, armour = 160),

  // ---- Session 8: Wing Wardens, one per region, always Named Rares, each holding its Lair Seal Key ----
  THORNHIDE_WARDEN(
    "Old Thornhide, Warden of the Fen", 160, 16, 2.4f, 0.78f, 6.5f, 1.45f, 2.1f, 0.7f, 140, 1f, 5, Zone.BRIAR_HOLLOW,
    wardenKey = SealKey.ROOT_DEN, artOf = BRIAR_BOAR, // Briar creatures stay unarmoured
  ),
  GRAVEKNELL_WARDEN(
    "Sexton Graveknell, Warden of the Cloister", 300, 26, 3.0f, 0.55f, 7.5f, 1.2f, 1.25f, 0.4f, 420, 1f, 11, Zone.SUNKEN_CRYPTS,
    armour = 70, wardenKey = SealKey.OSSUARY, artOf = ABBEY_RAT_KNIGHT,
  ),
  COGSWORTH_WARDEN(
    "Overseer Cogsworth, Warden of the Vault", 380, 32, 3.4f, 0.5f, 7.5f, 1.05f, 1.15f, 0.35f, 700, 1f, 15, Zone.COPPERMILL_FOUNDRY,
    armour = 110, wardenKey = SealKey.WORKS, artOf = CLOCKWORK_SAPPER,
  ),
  BRIARMAW_WARDEN(
    "Castellan Briarmaw, Warden of the Keep", 700, 54, 3.0f, 0.62f, 7.5f, 1.3f, 1.3f, 0.4f, 1300, 1f, 20, Zone.KINGS_HIGHROAD,
    armour = 200, wardenKey = SealKey.COURT, artOf = HEDGE_KNIGHT,
  ),

  // ---- Session 13: the Abbey Causeway (Lv 5–6), the bridge from Act I to the Sunken Abbey ----
  FEN_LURKER("Fen Lurker", 72, 10, 3.5f, 0.38f, 6.5f, 0.95f, 1.1f, 0.3f, 40, 0.22f, 5, Zone.ABBEY_CAUSEWAY, artOf = BRIAR_RAT),
  BOG_SPITTER("Bog Spitter", 56, 13, 2.3f, 0.44f, 8.5f, 6.0f, 2.0f, 0.5f, 44, 0.25f, 5, Zone.ABBEY_CAUSEWAY, ranged = true, artOf = BRIAR_TOAD),
  RUIN_TUSKER("Ruin Tusker", 190, 21, 2.2f, 0.64f, 5.5f, 1.35f, 2.3f, 0.75f, 78, 0.45f, 6, Zone.ABBEY_CAUSEWAY, armour = 10, artOf = BRIAR_BOAR),
  /** The Causeway's mini-boss: always a Named Rare (under its own name), guarding the Abbey postern. */
  GATEKEEPER_VESPER(
    "Gatekeeper Vesper", 250, 16, 2.9f, 0.6f, 8f, 1.2f, 1.2f, 0.45f, 150, 1f, 6, Zone.ABBEY_CAUSEWAY,
    armour = 20, artOf = ABBEY_RAT_KNIGHT, miniBoss = true,
  ),
  /**
   * Session 13: one of High Inquisitor Vane's translucent violet Shadow Clones (summoned at 65% and 35% HP):
   * a fraction of his health, keeps its distance and casts weaker shadow bolts. A summon (no loot or quest credit).
   */
  VANE_SHADOW("Shadow of Vane", 700, 30, 2.6f, 0.8f, 14f, 7.0f, 2.2f, 0.5f, 300, 0f, 19, Zone.KINGS_HIGHROAD, ranged = true, armour = 60, artOf = INQUISITOR_VANE),
  /**
   * Session 13: the form an idle Shattered Crown Rift pool slot holds between Rifts (it is never alive as one):
   * each Rift re-forms the pool into its biome's creatures, and a collapsed Rift turns them back into this.
   */
  RIFT_SHADE("Rift Shade", 300, 30, 3f, 0.5f, 8f, 1.2f, 1.4f, 0.5f, 0, 0f, 20, Zone.SHATTERED_RIFT, artOf = CANDLE_WRAITH),

  // ---- Session 35: the Woodland Wanderers, one ultra-rare visitor per Quest region ----
  GILDED_NIFFLER_MOLE("Gilded Niffler-Mole", 260, 11, 3.0f, 0.55f, 6.5f, 1.15f, 1.5f, 0.45f, 130, 1f, 5, Zone.BRIAR_HOLLOW, isWanderer = true),
  LUNAR_SILKMOTH(
    "Lunar Silkmoth", 700, 26, 2.8f, 0.5f, 9f, 6.5f, 1.8f, 0.5f, 380, 1f, 11, Zone.SUNKEN_CRYPTS, ranged = true, armour = 30, isWanderer = true,
  ),
  CLOCKWORK_RELIC_SCARAB("Clockwork Relic-Scarab", 1100, 42, 3.0f, 0.62f, 7f, 1.3f, 1.35f, 0.45f, 650, 1f, 15, Zone.COPPERMILL_FOUNDRY, armour = 130, isWanderer = true),
  MOSS_STAG_BEETLE("Ancient Moss-Stag Beetle", 2100, 64, 2.2f, 0.78f, 6.5f, 1.5f, 2.3f, 0.75f, 1150, 1f, 19, Zone.KINGS_HIGHROAD, armour = 260, isWanderer = true),

  // ---- Session 39: High Inquisitor Vane's court (summons: no loot, no quest credit, no Bestiary page) ----
  /**
   * One of the three robed Inquisitor Acolytes who channel Vane's Blight-Shield Ward from the corners of his Court in Phase 1. They
   * stand their ground (speed 0) and cast slow bolts; slay all three and the ward shatters, stunning Vane.
   */
  INQUISITOR_ACOLYTE(
    "Inquisitor Acolyte", 820, 30, 0f, 0.5f, 30f, 11f, 2.8f, 0.6f, 300, 0f, 20, Zone.KINGS_HIGHROAD, ranged = true, armour = 40, artOf = OWL_MAGUS,
  ),
  /** One of Vane's two stationary Mirror Projections (Phase 3, and a Rift Guardian Vane's Twin Mirrors): slow criss-crossing bolts. */
  VANE_MIRROR("Mirror Projection", 1100, 30, 0f, 0.8f, 40f, 40f, 2.6f, 0.4f, 300, 0f, 20, Zone.KINGS_HIGHROAD, ranged = true, armour = 60, artOf = INQUISITOR_VANE),

  // ---- Session 42: the Abbey Causeway's dog-leg bridge ----
  /**
   * One of the two Inquisition Sentries Vane posted on the stone landing at the corner of the Causeway's gauntlet: a Lv 6 knight in
   * the Hedge-Knight's armour (and attacks), there to keep a hero standing on the landing while the bridge's wave runs on.
   */
  INQUISITION_SENTRY(
    "Inquisition Sentry", 200, 19, 2.4f, 0.5f, 6.5f, 1.2f, 1.5f, 0.45f, 80, 0.4f, 6, Zone.ABBEY_CAUSEWAY, armour = 16, artOf = HEDGE_KNIGHT,
  ),

  // ---- Session 45: Act II, the Glow-Root Depths (Lv 21–25) ----
  /** An agile flint-spear newt: it circles to the hero's flank, then dashes in with a spear thrust (a short telegraphed lunge). */
  CAVE_NEWT("Cave-Newt Skirmisher", 560, 50, 3.6f, 0.44f, 8f, 1.3f, 1.6f, 0.4f, 520, 0.35f, 21, Zone.FUNGAL_WILDS, armour = 70),
  /** Slow and heavily armoured: every blow that lands on its crystal shell may throw a brief splinter of crystal back at the hero. */
  CRYSTAL_BEETLE("Crystal-Shell Beetle", 1250, 62, 1.8f, 0.68f, 6f, 1.4f, 2.3f, 0.7f, 640, 0.5f, 22, Zone.FUNGAL_WILDS, armour = 360),
  /** A fast swooping flyer that strafes past the hero and drops lingering puffs of toxic spores where it turns. */
  SPORE_BAT("Spore-Wing Cavern Bat", 420, 44, 4.4f, 0.42f, 9f, 1.1f, 1.4f, 0.3f, 480, 0.3f, 21, Zone.FUNGAL_WILDS, armour = 30),
  /** One of the three Corrupted Blight-Geode Totems that ward Krag: inert crystal, it can only be shattered. */
  BLIGHT_GEODE("Corrupted Blight-Geode", 1500, 0, 0f, 0.9f, 0f, 0f, 99f, 0f, 400, 0f, 24, Zone.CRYSTAL_GALLERIES, armour = 120),
  /** Krag, the Geode Colossus: an oversized Crystal-Shell Beetle, invulnerable while any Blight-Geode stands; his fall opens the deep gate. */
  KRAG(
    "Krag, the Geode Colossus", 2600, 70, 2.0f, 1.15f, 9f, 2.0f, 2.2f, 0.7f, 6800, 1f, 25, Zone.CRYSTAL_GALLERIES, armour = 300,
    artOf = CRYSTAL_BEETLE, miniBoss = true, ownToughness = 1.6f, ownMight = 1f,
  ),

  // ---- Session 49: Act II's finale (Lv 26–30) ----
  /**
   * A halberd-and-tower-shield guard. Its shield turns aside most of any blow from the front, but it turns slowly and lowers the shield to
   * thrust: a straight halberd lane, thrust together with whoever stands beside it.
   */
  CRYSTAL_SALAMANDER("Crystal Salamander", 1500, 74, 2.1f, 0.62f, 8f, 2.6f, 2.2f, 0.75f, 900, 0.5f, 27, Zone.SUNKEN_MYCELIUM, armour = 260),
  /** One of the three Void-Root Tendril Totems that ward Vespera: rooted and harmless, it can only be severed. */
  VOID_TENDRIL("Void-Root Tendril Totem", 1700, 0, 0f, 0.8f, 0f, 0f, 99f, 0f, 700, 0f, 28, Zone.HOLLOW_THRONE, armour = 100),
  /** Act II's boss, in three phases ([GameEngine.vesperaPhase]); untouchable while any Tendril stands. */
  VESPERA("Matriarch Vespera, the Glow-Queen", 10400, 60, 2.7f, 1.1f, 18f, 2.3f, 1.7f, 0.5f, 14000, 1f, 30, Zone.HOLLOW_THRONE, isBoss = true, armour = 240, ownToughness = 2f, ownMight = 1.2f),

  // ---- Session 52: the Petrified Root-Vaults (Lv 27–29) and the Hollow Throne's guards ----
  /** A stag-beetle in plate behind a spiked tower shield: it cuts with its axe, and slams the shield to throw the hero back. */
  BROODGUARD("Glow-Queen Broodguard", 1600, 72, 2.2f, 0.68f, 8f, 1.5f, 2.0f, 0.55f, 960, 0.5f, 28, Zone.PETRIFIED_VAULTS, armour = 340),
  /** A hooded toad with a blowpipe: it keeps its distance, sidling about, and its venom darts slow whoever they hit. */
  SPORE_STALKER("Spore-Mire Stalker", 780, 54, 3.0f, 0.5f, 10f, 7.5f, 2.1f, 0.6f, 820, 0.4f, 27, Zone.PETRIFIED_VAULTS, ranged = true, armour = 90),
  /** The Elite who keeps the Vaults: a Broodguard a head taller, always a Named Rare. Session 89: he walks them ([Deepdelve.WARDEN_ROUND]) with the Relic Key. */
  ROOT_WARDEN(
    "Gorrath, the Root-Vault Warden", 2300, 80, 2.3f, 0.85f, 10f, 1.7f, 1.8f, 0.55f, 4200, 1f, 29, Zone.PETRIFIED_VAULTS, armour = 360,
    artOf = BROODGUARD, miniBoss = true,
  ),
  /** One of the three Amber-Resin Chrysalis Seals that used to hold the archway to the Hollow Throne. Retired in Session 89 (none stands anywhere); its name stays, for saves tally kills by it. */
  AMBER_CHRYSALIS("Amber-Resin Chrysalis Seal", 1600, 0, 0f, 0.85f, 0f, 0f, 99f, 0f, 700, 0f, 28, Zone.PETRIFIED_VAULTS, armour = 100),

  // ---- Session 60: Act III, the Sunstone Approach (Lv 31–34) ----
  /** A disciplined marksman: it holds its distance and draws a long line before each arbalest bolt, which passes through whatever it strikes. */
  HIGHREACH_CROSSBOW("Highreach Crossbow Sentinel", 980, 74, 2.8f, 0.5f, 11.5f, 9.5f, 2.4f, 0.9f, 1150, 0.4f, 31, Zone.SUNSTONE_APPROACH, ranged = true, armour = 130),
  /** A quick skirmisher: it dashes in for a double scimitar slash, and calls its falcon down on the hero in a glint of sun. */
  SUN_FALCONER("Sun-Crested Falconer", 1250, 62, 3.7f, 0.5f, 10f, 1.5f, 1.5f, 0.35f, 1250, 0.45f, 32, Zone.SUNSTONE_APPROACH, armour = 170),
  /** A badger in clockwork plate: slow, heavily armoured and never knocked back; its bell-hammer rings out a shockwave after a full second's wind-up. */
  BELL_WARDEN("Clockwork Bell-Warden", 2300, 88, 1.8f, 0.78f, 8f, 1.7f, 2.2f, 0.6f, 1700, 0.6f, 33, Zone.SUNSTONE_APPROACH, armour = 420),
  /** Quest X's quarry: the Bell-Warden who keeps the Watchtower gate, always a Named Rare. */
  GATE_CAPTAIN(
    "Aurek, the Watchtower Gate Captain", 3600, 92, 2.1f, 0.95f, 11f, 1.9f, 1.8f, 0.55f, 8000, 1f, 34, Zone.SUNSTONE_APPROACH, armour = 440,
    artOf = BELL_WARDEN, miniBoss = true,
  ),
  // ---- Session 61: the Clockwork Belfry (Lv 34–37): the garrison above, three levels higher, and its master ----
  /** Quest XI's quarry: an armoured peregrine who weaves runs of talon-dashes with timed bell-chimes ([CorvusFight]), always a Named Rare. */
  BELFRY_MASTER(
    "Belfry Master Corvus", 4300, 84, 3.4f, 0.72f, 13f, 1.7f, 1.7f, 0.4f, 9000, 1f, 37, Zone.CLOCKWORK_BELFRY, armour = 320,
    artOf = SUN_FALCONER, miniBoss = true, ownToughness = 1.17f, ownMight = 1.25f, // Session 89: 60,010 HP (it was 2×, 102,582); his blows and timings are as they were
  ),
  // ---- Session 65: the Sunstone Spire Summit (Lv 37–40): the same garrison, six levels higher, and Act III's last boss ----
  /** Quest XII's quarry ([SolariusFight]). */
  ARCHON_SOLARIUS(
    "Archon Solarius, Warden of the Highreach", 62000, 94, 2.9f, 0.95f, 17f, 2.4f, 1.35f, 0.5f, 26000, 1f, 40, Zone.SUNSTONE_SUMMIT, isBoss = true, armour = 340,
  ),
  /** The brass guards he calls to the throne: summons (no loot, no quest credit). */
  CLOCKWORK_SENTINEL("Clockwork Sentinel", 1300, 70, 2.5f, 0.7f, 20f, 1.6f, 2.4f, 0.8f, 700, 0f, 40, Zone.SUNSTONE_SUMMIT, armour = 260, artOf = BRASS_AUTOMATON),
  // ---- Session 69: Act IV, the Starfall Sanctum (Lv 41–44) ----
  /** An owl who throws bolts of starlight from range, and blinks away when cornered. */
  STARFALL_STARGAZER("Starfall Stargazer", 1700, 98, 2.9f, 0.5f, 13f, 10.5f, 1.9f, 0.6f, 1900, 0.4f, 41, Zone.STARFALL_SANCTUM, ranged = true, armour = 170),
  /** An owl in void-touched mail, the quickest thing on the terraces: it circles to the hero's flank and dashes in from there. */
  VOID_OWL_KNIGHT("Void-Touched Owl-Knight", 2150, 80, 4.1f, 0.5f, 10.5f, 1.5f, 1.4f, 0.35f, 2050, 0.45f, 42, Zone.STARFALL_SANCTUM, armour = 220),
  /** Star-metal walking: slow, never knocked back; it brings both fists down and the ground round it jumps. */
  ASTRAL_GOLEM("Astral Golem", 3900, 110, 1.7f, 0.8f, 8f, 1.8f, 2.3f, 0.65f, 2700, 0.6f, 43, Zone.STARFALL_SANCTUM, armour = 480),
  /** Quest XIII's quarry ([AeliraFight]). */
  STAR_SEER_AELIRA("Star-Seer Aelira", 88000, 106, 3.1f, 0.85f, 18f, 2.3f, 1.3f, 0.45f, 34000, 1f, 44, Zone.STARFALL_SANCTUM, isBoss = true, armour = 360),
  /** Session 70: Quest XIV's quarry ([MalakorFight]), Lv 47. The rest of the Astral Causeway's garrison is the Sanctum's, some levels higher. */
  LORD_MALAKOR("Lord Malakor, the Void-Shattered Warden", 86700, 108, 3.2f, 0.95f, 18f, 2.4f, 1.3f, 0.5f, 40000, 1f, 47, Zone.ASTRAL_CAUSEWAY, isBoss = true, armour = 390),
  // ---- Session 71: the Star-Crown Observatory (Lv 48–50): the same garrison, seven levels on, and Act IV's last boss ----
  /** Quest XV's quarry ([AurelionFight]). */
  SOVEREIGN_AURELION(
    "Celestial Sovereign Aurelion, the Star-Forged Weaver", 92000, 115, 3.2f, 1f, 20f, 2.4f, 1.3f, 0.5f, 52000, 1f, 50, Zone.STAR_CROWN_OBSERVATORY, isBoss = true, armour = 410,
  ),
  /** The starlight he calls up to serve him: summons (no loot, no quest credit), each of which gives back a Flask charge as it goes out. */
  ASTRAL_MINION("Astral Minion", 1300, 62, 3.3f, 0.4f, 24f, 1.4f, 1.8f, 0.5f, 700, 0f, 48, Zone.STAR_CROWN_OBSERVATORY, armour = 150, artOf = VOID_OWL_KNIGHT),
  // ---- Session 79: the two mid-Act chapters ----
  /** What the dwarves left to mind the Runesaw Halls: a brass guard in the Foundry's pattern, its runes still hot. It strikes as they do. */
  RUNEBOUND_AUTOMATON("Runebound Automaton", 1450, 70, 2.3f, 0.66f, 8f, 1.6f, 1.9f, 0.6f, 820, 0.45f, 26, Zone.RUNESAW_HALLS, armour = 280, artOf = BRASS_AUTOMATON),
  /** Quest VII's quarry: the great smelter-golem who keeps the mill's fires, always a Named Rare. His maul rings the floor like a Bell-Warden's hammer. */
  LAST_SMELTER(
    "Hrungar, the Last Smelter", 3400, 78, 2.1f, 1.0f, 11f, 1.9f, 1.8f, 0.6f, 6000, 1f, 27, Zone.RUNESAW_HALLS, armour = 340,
    artOf = BRASS_AUTOMATON, miniBoss = true, ownToughness = 1.8f, ownMight = 1.15f,
  ),
  /** Quest XIII's quarry: she fights as her Falconers do, faster, harder and with a bird that seldom misses; always a Named Rare. */
  FALCON_MARSHAL(
    "Ysolde, the Falcon-Marshal", 4200, 80, 3.9f, 0.6f, 12f, 1.6f, 1.3f, 0.35f, 9000, 1f, 38, Zone.GILDED_MEWS, armour = 300,
    artOf = SUN_FALCONER, miniBoss = true, ownToughness = 2f, ownMight = 1.2f,
  ),
  // ---- Session 99: the six Vision Realms: four creatures each and a Guardian. They are found in Visions only, which size them by tier, so only their proportions count here. ----
  /** The Whispering Glade. */
  BRIAR_WOLF("Briar-Wolf", 520, 50, 3.9f, 0.5f, 9.5f, 1.35f, 1.5f, 0.38f, 480, 0.4f, 20, Zone.STAR_VISION, armour = 60),
  THORN_SPRITE("Thorn-Sprite", 360, 46, 3.1f, 0.4f, 10f, 7.5f, 2.0f, 0.55f, 480, 0.4f, 20, Zone.STAR_VISION, ranged = true, armour = 40),
  GLADE_HEDGE_KNIGHT("Hedge-Knight", 860, 60, 2.6f, 0.56f, 8.5f, 1.5f, 1.8f, 0.5f, 480, 0.4f, 20, Zone.STAR_VISION, armour = 210),
  SAPLING_TREANT("Sapling-Treant", 1450, 76, 1.7f, 0.78f, 8f, 1.8f, 2.3f, 0.65f, 480, 0.4f, 20, Zone.STAR_VISION, armour = 260),
  /** The Tideworn Coast. */
  BARNACLE_CORSAIR("Barnacle-Corsair", 640, 54, 3.2f, 0.52f, 8.5f, 1.35f, 1.4f, 0.4f, 480, 0.4f, 20, Zone.STAR_VISION, armour = 110),
  SALT_WRAITH("Salt-Wraith Buccaneer", 470, 52, 2.9f, 0.5f, 11.5f, 9f, 2.0f, 0.6f, 480, 0.4f, 20, Zone.STAR_VISION, ranged = true, armour = 60),
  ANCHOR_BRUTE("Anchor-Brute", 1500, 78, 1.8f, 0.8f, 8f, 1.9f, 2.4f, 0.7f, 480, 0.4f, 20, Zone.STAR_VISION, armour = 250),
  TIDE_GUNNER("Tide-Gunner", 520, 56, 2.7f, 0.5f, 11.5f, 9f, 2.5f, 0.9f, 480, 0.4f, 20, Zone.STAR_VISION, ranged = true, armour = 80),
  /** The Sunken Root-Vault. */
  CHITIN_SCARAB("Chitin Scarab", 560, 48, 3.1f, 0.5f, 8f, 1.2f, 1.3f, 0.4f, 480, 0.4f, 20, Zone.STAR_VISION, armour = 170),
  SPORE_WEAVER("Spore-Weaver", 430, 46, 2.9f, 0.5f, 10f, 7.5f, 2.1f, 0.6f, 480, 0.4f, 20, Zone.STAR_VISION, ranged = true, armour = 50),
  ROOT_CRAWLER("Root-Crawler", 600, 52, 3.6f, 0.5f, 9f, 1.3f, 1.6f, 0.4f, 480, 0.4f, 20, Zone.STAR_VISION, armour = 90),
  CAVERN_GOLEM("Mycelial Cavern-Golem", 1550, 76, 1.6f, 0.82f, 8f, 1.8f, 2.4f, 0.7f, 480, 0.4f, 20, Zone.STAR_VISION, armour = 280),
  /** The Clockwork Belfry. */
  CLOCKWORK_HOUND("Clockwork Hound", 540, 50, 4.0f, 0.48f, 9.5f, 1.35f, 1.5f, 0.36f, 480, 0.4f, 20, Zone.STAR_VISION, armour = 120),
  RUNE_AUTOMATON("Rune-Automaton", 620, 52, 2.4f, 0.52f, 10f, 7f, 2.0f, 0.55f, 480, 0.4f, 20, Zone.STAR_VISION, ranged = true, armour = 150),
  GEAR_SENTINEL("Gear-Sentinel", 900, 62, 2.4f, 0.62f, 8.5f, 1.6f, 1.9f, 0.6f, 480, 0.4f, 20, Zone.STAR_VISION, armour = 240),
  STEAM_JUGGERNAUT("Steam-Juggernaut", 1600, 80, 1.7f, 0.82f, 8f, 1.8f, 2.3f, 0.65f, 480, 0.4f, 20, Zone.STAR_VISION, armour = 330),
  /** The Sunstone Spire. */
  SUN_ACOLYTE("Sun-Acolyte", 440, 52, 2.7f, 0.46f, 10f, 7.2f, 2.0f, 0.55f, 480, 0.4f, 20, Zone.STAR_VISION, ranged = true, armour = 50),
  EMBER_DRAKE("Ember-Drake", 580, 56, 3.0f, 0.56f, 10f, 6.6f, 2.1f, 0.5f, 480, 0.4f, 20, Zone.STAR_VISION, ranged = true, armour = 90),
  DAWN_BLADE("Dawn-Blade", 820, 60, 2.9f, 0.54f, 8.5f, 1.5f, 1.7f, 0.45f, 480, 0.4f, 20, Zone.STAR_VISION, armour = 200),
  RADIANT_CONSTRUCT("Radiant Sun-Construct", 1550, 78, 1.7f, 0.82f, 8f, 1.8f, 2.3f, 0.65f, 480, 0.4f, 20, Zone.STAR_VISION, armour = 300),
  /** The Starfall Sanctum. */
  VOID_STALKER("Void-Stalker", 560, 54, 4.0f, 0.5f, 10f, 1.4f, 1.4f, 0.35f, 480, 0.4f, 20, Zone.STAR_VISION, armour = 80),
  STAR_WRAITH("Star-Wraith", 460, 54, 2.9f, 0.5f, 12f, 9.5f, 1.9f, 0.6f, 480, 0.4f, 20, Zone.STAR_VISION, ranged = true, armour = 60),
  ECLIPSED_KNIGHT("Eclipsed Knight", 900, 64, 2.8f, 0.56f, 9f, 1.5f, 1.7f, 0.5f, 480, 0.4f, 20, Zone.STAR_VISION, armour = 230),
  ASTRAL_TITAN("Astral Titan", 1700, 82, 1.7f, 0.84f, 8f, 1.9f, 2.4f, 0.7f, 480, 0.4f, 20, Zone.STAR_VISION, armour = 320),
  /** The realms' Guardians ([VisionGuardianFight]). */
  BRAMBLEHEART("Thorn-Warden Brambleheart", 9000, 70, 2.7f, 1.0f, 16f, 2.4f, 1.4f, 0.5f, 9000, 1f, 20, Zone.STAR_VISION, isBoss = true, armour = 260),
  THALASSOR("Thalassor, the Tideworn Kraken", 9000, 70, 2.5f, 1.1f, 16f, 2.4f, 1.4f, 0.5f, 9000, 1f, 20, Zone.STAR_VISION, isBoss = true, armour = 260),
  MYCELIA("Mycelia, Broodmother", 9000, 70, 2.4f, 1.1f, 16f, 2.4f, 1.4f, 0.5f, 9000, 1f, 20, Zone.STAR_VISION, isBoss = true, armour = 260),
  VESPER_IX("Grand Automaton Vesper-IX", 9000, 70, 2.6f, 1.0f, 16f, 2.4f, 1.4f, 0.5f, 9000, 1f, 20, Zone.STAR_VISION, isBoss = true, armour = 260),
  PYRRHUS("Sol-Archon Pyrrhus", 9000, 70, 3.0f, 0.95f, 16f, 2.4f, 1.4f, 0.5f, 9000, 1f, 20, Zone.STAR_VISION, isBoss = true, armour = 260),
  NYX_VAEL("Nyx-Vael, Herald of the Rift", 9000, 70, 3.0f, 0.95f, 16f, 2.4f, 1.4f, 0.5f, 9000, 1f, 20, Zone.STAR_VISION, isBoss = true, armour = 260),
  /** Session 103: the Celestial Apex's Vanguard, and who they go before ([ApexFight]). */
  SERAPH_HOUND("Astral Seraph-Hound", 580, 56, 4.1f, 0.52f, 10f, 1.4f, 1.4f, 0.35f, 480, 0.4f, 20, Zone.STAR_VISION, armour = 100),
  ZENITH_WEAVER("Zenith Star-Weaver", 480, 56, 2.9f, 0.5f, 12f, 9.5f, 1.9f, 0.6f, 480, 0.4f, 20, Zone.STAR_VISION, ranged = true, armour = 70),
  SUN_WARDEN("Apex Sun-Warden", 1500, 78, 1.9f, 0.8f, 9f, 1.8f, 2.2f, 0.65f, 480, 0.4f, 20, Zone.STAR_VISION, armour = 330),
  ECLIPSE_HERALD("Eclipse Herald", 860, 66, 2.9f, 0.56f, 10f, 1.5f, 1.7f, 0.5f, 480, 0.4f, 20, Zone.STAR_VISION, armour = 240),
  AETHERION("Aetherion, the Celestial Apex", 9000, 70, 3.0f, 1.1f, 18f, 2.4f, 1.4f, 0.5f, 9000, 1f, 20, Zone.STAR_VISION, isBoss = true, armour = 280),
  ;

  /** Session 52: a rooted objective (Blight-Geode, Tendril Totem, Chrysalis Seal): it never acts, and is never made a champion. */
  val isTotem: Boolean get() = this == BLIGHT_GEODE || this == VOID_TENDRIL || this == AMBER_CHRYSALIS

  /** Session 60: too heavy for any blow, pull or flare of the hero's to move. */
  val immovable: Boolean get() = art == BELL_WARDEN || this == ASTRAL_GOLEM || this == LAST_SMELTER || RealmKin.of(this).let { it == ASTRAL_GOLEM || it == BELL_WARDEN }

  /** Effective Max HP: the table value on the Session 8 level curve. */
  /** [ownToughness] and [ownMight] under its Act's [ActPressure] (Session 79). */
  val toughness: Float get() = ownToughness * ActPressure.of(zone).toughness
  val might: Float get() = ownMight * ActPressure.of(zone).let { if (isBoss) it.bosses else it.might }
  val slamMight: Float get() = ownMight * ActPressure.of(zone).slams
  val maxHp: Int get() = (baseHp * toughness * CombatEngine.levelHpScale(level)).roundToInt()
  /** Effective damage per blow: the table value on the Session 8 level curve. */
  val damage: Int get() = (baseDamage * might * CombatEngine.levelDamageScale(level)).roundToInt()
  val isWarden: Boolean get() = wardenKey != null
  /** Always rolled as a Named Rare under its own name: the Wing Wardens and the Session 13 mini-bosses. */
  val alwaysNamed: Boolean get() = isWarden || miniBoss
  /**
   * The creature this one is kin to: it attacks like it, counts as it for token quests and, unless CreatureArt gives it a
   * look of its own (Session 34: the Wardens and Vesper), wears its sprite. Itself for most.
   */
  val art: EnemyType get() = artOf ?: this
}

enum class AttackKind {
  BITE, SPIT, GORE, BLIGHT_SLAM, LUNGE, SLASH, WISP, STONE_SWIPE, BONE_NOVA, SHADOW_SLAM,
  // Session 4 bosses: Ironwhisker vents steam up close and lobs slag from range; Vane novas and calls Judgement.
  STEAM_VENT, SLAG_BARRAGE, RADIANT_NOVA, JUDGEMENT,
  // Session 11: Ironwhisker's Collapsing Scrap-Vortex (ScrapVortex) replaces his Steam Vent nova.
  SCRAP_VORTEX,
  // Session 13: Grimfang's recurring straight-line charge across the arena (a 0.65 s ground-lane telegraph).
  CHARGE,
  /** Session 45: a Cave-Newt's flint-spear dash: a short telegraphed lunge from the hero's flank. */
  SPEAR_DASH,
  /** Session 49: a Crystal Salamander's straight halberd thrust. */
  HALBERD_THRUST,
  /** Session 49: Matriarch Vespera: a wide lance sweep, a spore nova and its outer ring, a fan of crystal, and a chain of lunges. */
  VENOM_LANCE, SPORE_NOVA, SHARD_BARRAGE, SERPENT_LUNGE,
  /** Session 50: Krag's Geode Slam: a wide frontal arc that throws the hero back. */
  GEODE_SLAM,
  /** Session 52: a Broodguard's shield-slam (a short frontal arc that throws the hero back), and a Stalker's slowing dart. */
  SHIELD_SLAM, VENOM_DART,
  /** Session 58: Krag's Geode Bull-Charge ([KragFight]): a long telegraphed run that ends in a stagger if it meets a wall. */
  BULL_CHARGE,
  /** Session 60: the Falconer's dash into two cuts, the same two standing, and its falcon's dive; the Bell-Warden's ring; the Sentinel's piercing bolt. */
  FALCON_DASH, TWIN_SLASH, SUN_DIVE, BELL_SHOCKWAVE, ARBALEST_BOLT,
  /** Session 61: Corvus's dash, his chime, and the Great Bell's answer to it: a ring with a safe middle. */
  TALON_DASH, BELL_CHIME, CHIME_ECHO,
  /** Session 65: Archon Solarius: a volley of beams, his staff's sweep, a burning ring with a safe middle, and its fall into that middle. */
  SOLAR_LANCE, SUN_SWEEP, SUN_RING, SUN_COLLAPSE,
  /** Session 69: the Stargazer's bolt, the Astral Golem's ring; Star-Seer Aelira's glaive, her call for falling stars, and her ring with a safe middle. */
  ASTRAL_BOLT, STAR_QUAKE, CRESCENT_SWEEP, METEOR_CALL, ASTRAL_NOVA,
  /** Session 70: Lord Malakor's crescent, the rift he opens under the hero, and from half health his lightning. */
  VOID_CLEAVE, ASTRAL_RIFT, VOID_LIGHTNING,
  /** Session 71: Aurelion's overhead slam, and the beam he sweeps. */
  HEAVEN_TOUCH, STAR_LANCE,
  /** Session 99: the six realm Guardians' two each ([VisionGuardianFight]): Brambleheart, Thalassor, Mycelia, Vesper-IX, Pyrrhus, Nyx-Vael. */
  THORN_VOLLEY, BRIAR_RING, TIDAL_LASH, BRINE_GEYSER, SPORE_MORTAR, BROOD_CALL, BRASS_BEAM, WINDUP_MINES, SOLAR_PILLARS, BLAZING_DASH, VOID_NOVA, STARFALL_METEORS,
  /** Session 103: Aetherion's three ([ApexFight]); the last is the Astral Nova. */
  PRISM_BEAM, CROWN_SLAM, ECLIPSE_NOVA,
}

enum class AiState { IDLE, CHASE, WINDUP, LUNGING, RETURN, DEAD }

/** A telegraphed attack zone shown on the ground before it lands. */
sealed interface Telegraph {
  val progress: Float
  data class Circle(val center: Vec2, val radius: Float, override val progress: Float) : Telegraph
  /** Session 61: a ring with a safe middle. */
  data class Ring(val center: Vec2, val inner: Float, val outer: Float, override val progress: Float) : Telegraph
  /**
   * [charge] marks Grimfang's Session 13 line charge (drawn as a chevron lane); [dust] Krag's Session 58 Bull-Charge (amber light and dust),
   * [locked] once it no longer follows the hero.
   */
  data class Line(
    val from: Vec2, val to: Vec2, val width: Float, override val progress: Float, val charge: Boolean = false, val dust: Boolean = false, val locked: Boolean = false,
  ) : Telegraph
  /** Session 65: several beams at once from one spot, each to where a wall stops it. */
  data class Rays(val from: Vec2, val ends: List<Vec2>, val width: Float, override val progress: Float) : Telegraph
  data class Arc(val center: Vec2, val facing: Float, val radius: Float, val arc: Float, override val progress: Float) : Telegraph
}

class Enemy(val id: Int, type: EnemyType, home: Vec2) {
  /** What it is. Session 13: a var, so the pooled Shattered Crown Rift creatures can take any form per Rift. */
  var type: EnemyType = type
  /** Where it lives. Elite camps (Session 4) move their homes when the zones are re-dressed. */
  var home: Vec2 = home
  var pos: Vec2 = home
  var hp: Float = type.maxHp.toFloat()
  /** Champion status (Magic pack member or Named Rare), rolled on every (re)spawn. */
  var rank: MonsterRank = MonsterRank.NORMAL
    private set
  var mods: List<MonsterMod> = emptyList()
    private set
  /** A Named Rare's generated title, e.g. "Snotwhisker the Molten". */
  var title: String? = null
    private set
  var trailTimer = 0f
  var orbTimer = 2f
  var state: AiState = AiState.IDLE
  var facing: Float = 0f
  var attackTimer = 0.6f
  var windupTimer = 0f
  var pendingAttack: AttackKind? = null
  var pendingTarget: Vec2 = Vec2.ZERO
  var stunTimer = 0f
  var slowTimer = 0f
  var hitFlash = 0f
  /** Session 26: the hero's last direct hit on it ([GameEngine.time], direction, crit), for the renderer's impact arc. */
  var impactAt = -9f
  var impactAngle = 0f
  var impactCrit = false
  var wanderTarget: Vec2 = home
  var wanderTimer = 0f
  var respawnTimer = 0f
  var specialTimer = 4f
  var specialToggle = false
  var lungeLeft = 0f
  var lungeDir: Vec2 = Vec2.ZERO
  var lungeHit = false
  var animTime = 0f
  /** Session 7 sprites: seconds since its last attack landed (the action frame holds 0.22 s). */
  var sinceAction = 99f
  /** Session 66: a many-posed boss's poses as they change ([BossPose]). */
  val poses = PoseTrack(BossPose.resting(type) ?: SolariusPose.IDLE)
  /** Session 68: Krag's last move was a lunge step, no blow ([KragPose]). */
  var stepped = false
  /** Session 7 sprites: did it move last frame (drives the 2-frame walk)? */
  var moving = false
  var returnTimer = 0f
  /**
   * Session 6 leash regen: seconds since this creature disengaged (went home) or was last hit. It only
   * regenerates ([GameEngine.LEASH_REGEN_PCT] of Max HP a second) once this passes
   * [GameEngine.LEASH_REGEN_DELAY].
   */
  var calmTimer = 0f
  /**
   * Session 8: one of Grimfang's summoned Thornrats (a fixed pool that starts dismissed): it never
   * respawns on its own, drops no loot and counts for no quest.
   */
  var minion = false
  /** Session 29: one of the mini-events' ambushers (a fixed pool, down until an event calls it). It dies and drops like anyone. */
  var ambusher = false
  /** Session 43: one of the Trap Proving Ground's slow patrol guards (a pool of two, stood up whenever the hero enters it). */
  var proving = false
  /** Session 45: one of Quest V's escort ambushers (a pool that springs out of the Fungal Wilds' dark around Pip). */
  var escortAmbusher = false
  /** Session 45: seconds to a Spore-Bat's next spore puff, or to a Crystal-Shell Beetle's next splinter volley. */
  var sporeTimer = 0f
  var shardTimer = 0f
  /** Session 45: which flank a Cave-Newt circles to (+1 / −1), and how long it has circled. */
  var flankSide = 1f
  /** Session 51: Krag's hunt: his lunge step (which way, how far still to go, seconds to the next), and the route he is walking round a corner. */
  var stepDir: Vec2 = Vec2.ZERO
  var stepLeft = 0f
  var lungeStepTimer = 0f
  var route: List<Vec2> = emptyList()
  var routeTimer = 0f
  /** Where he means to stand, from the hero ([KragTactics.flank]). */
  var flankSpot: Vec2? = null
  /** Session 51: its stun is the Lantern Flare's (golden sparks over its head until it ends). */
  var dazzled = false
  var flankTimer = 0f
  /** Session 43: a beat this creature walks there and back while idle (the Proving Ground's guards), or null. */
  var patrolBeat: List<Vec2>? = null
  /** Session 89: a round this creature walks while idle, stop after stop and over again, and which it is headed for (Gorrath in his Vaults), or null. Its home goes with it. */
  var round: List<Vec2>? = null
    set(v) { field = v; roundStop = 0 }
  var roundStop = 0
  /** Belongs to a pool that is called up, not to the wilds: never reset, re-homed, promoted or respawned with them. */
  val pooled: Boolean get() = minion || rift || ambusher || isWanderer || proving || escortAmbusher
  /** Session 35: a Woodland Wanderer (a pool of four, away until their region's roll brings them). */
  val isWanderer: Boolean get() = type.isWanderer
  /** Session 8 boss mechanics: Grimfang's summon clock and HP thresholds crossed; the Abbot's ring clock. */
  var summonTimer = 0f
  val thresholdsCrossed = mutableSetOf<Int>()
  var ringTimer = 0f
  /** Session 11: Scrap-Vortex casts this fight (the first comes sooner). */
  var vortexCasts = 0
  /** Session 13: seconds to Grimfang's next line charge (NaN until the fight's first clock is rolled). */
  var chargeTimer = Float.NaN
  /** Session 13: seconds to Vane's next Shadow-Step (NaN until rolled), and his 0.5 s veil between the two spots. */
  var stepTimer = Float.NaN
  var veilTimer = 0f
  var veilTarget: Vec2 = Vec2.ZERO

  // ---- Session 39: High Inquisitor Vane's three phases ([GameEngine.vanePhase]) ----
  /** His Blight-Shield Ward (Phase 1, his Court only): halves every hit and holds him at 65% until the Acolytes fall. */
  var wardUp = false
  /** The Acolytes have been called this fight; the phase last announced; the Mirror Projections have come. */
  var acolytesCalled = false
  var phaseSeen = 0
  var mirrorsCalled = false
  /** Seconds to the next Sanctified Judgment Circles and Void-Lantern Wave. */
  var circleTimer = 0f
  var waveTimer = 0f
  /** Movement multiplier (Vane's Phase 3 haste). */
  var hasteMul = 1f
  /** Session 49: Vespera's fight has begun (every Tendril severed), and the lunges left in her current chain. */
  var awake = false
  var chain = 0
  /** Session 52: the attack it last landed or loosed (which of Vespera's poses to hold for a moment after, [VesperaPose]). */
  var lastAttack: AttackKind? = null
  /** Session 52: seconds to a Broodguard's next shield-slam. */
  var slamTimer = SHIELD_SLAM_FIRST
  /** Session 52: the stone island it holds and never steps off (the Hollow Throne's spike hall), or null. */
  var post: Area? = null
  /** Session 52: which Void-Root Tendril it guards (−1: none), and its [VoidSurge] stacks: one for every Tendril severed so far. */
  var guardOf = -1
  var surge = 0
  /** Session 58: Krag's Bull-Charge: where the run began, and whether his stun is the stagger of running into a wall. */
  var laneFrom: Vec2 = Vec2.ZERO
  var staggered = false
  /** Session 60: seconds to a Falconer's next dive, and to the second cut of the pair it is in the middle of (0: none). */
  var diveTimer = firstDive()
  /** Session 69: a Stargazer (whose blink this times) is ready to be gone from the start. */
  private fun firstDive(): Float = if (RealmKin.of(type) == EnemyType.STARFALL_STARGAZER) 0f else DIVE_FIRST
  var secondCut = 0f
  var springTimer = 0f
  /** Session 61: Corvus is past the first dash of his run (it winds up faster). */
  var chained = false
  /** Session 65: Archon Solarius: how many attacks into his phase he is, where his lances were aimed, and where the volley in hand ends. */
  var beat = 0
  var lanceAim = 0f
  /** Session 71: Aurelion is weaving the Astral Tempest, and next to nothing reaches him. */
  var storming = false
  /** Session 71: seconds until a late boss can strike at arm's length again ([CloseBlow]). */
  var closeTimer = 0f
  /** Session 115: one of the attacks its [Untouched] feat forbids has struck the hero in this fight. */
  var struck = false
  var rays: List<Vec2> = emptyList()
  /** Session 58: share of its usual health (Krag's called beetles, [KragFight.BROOD_HP]). */
  var hpShare = 1f
  /** Session 90: and of the usual force of its [damage], and of its slams ([might]): the Sunsworn's, [StandardHold]. */
  var blowShare = 1f
  var slamShare = 1f
  /** Session 39: a side-cellar creature's extra levels ([Cellar.LEVEL_BONUS]); its HP, damage and drops scale with them. */
  var levelBonus = 0
  val inCellar: Boolean get() = levelBonus > 0 && !type.zone.isLateAct // Session 52: the Throne's guards stand a level higher too (Session 61: and the Belfry's)

  // ---- Session 13: Shattered Crown Rift creatures (a fixed pool, re-formed for every Rift) ----
  /** One of the Rift pool: never respawns, never counts for quests, collapses with its Rift. */
  var rift = false
  /** The Rift Guardian (spawned at 100% progress). */
  var riftGuardian = false
  /** Session 74: one of a Vision's creatures. ([rift] is set too: it is sized, looted and cleared away by the open map's rules, not its table's.) */
  var vision = false
  /** The creature's level inside a Rift (0 = its table level), and its Rift scaling on table HP / damage / speed. */
  var riftLevel = 0
  var riftHpMul = 1f
  var riftDamageMul = 1f
  var riftSpeedMul = 1f
  /** Session 84: what a Rift's or Vision's tier adds on top ([MapPressure]); it counts only while [riftLevel] does. */
  var pressure = MapPressure.NONE
  /** Progress the Rift gains when this one dies. */
  var riftPoints = 0

  // ---- Session 21: the Weasel Skirmisher's Venom and graded slows ----
  /** Venom stacks (0..[GameEngine.VENOM_MAX_STACKS]), the seconds left on them, damage per stack per second, tick clock. */
  var venomStacks = 0
  var venomTimer = 0f
  var venomDps = 0f
  var venomTick = 0f
  /** Movement multiplier while [slowTimer] runs (Bramble Hex 0.5; Fan of Thorns 0.7; the smoke cloud 0.6). */
  var slowFactor = 0.5f
  /** Session 43: seconds left on a Bramble Hex's damage over time (topped up while it stands in the rune). */
  var hexTimer = 0f

  /**
   * Session 43: the status effects on it now, as the pips drawn under its health bar: Poison (one per Venom stack), Hex (a damage over time)
   * and Chill (slowed). Empty when it has none, or is dead.
   */
  val statusPips: List<StatusPip>
    get() = if (!alive) emptyList() else buildList {
      if (venomStacks > 0) add(StatusPip(StatusKind.POISON, venomStacks))
      if (hexTimer > 0f) add(StatusPip(StatusKind.HEX, 1))
      if (slowTimer > 0f) add(StatusPip(StatusKind.CHILL, 1))
    }
  /** Session 43: afflicted by anything (above all a damage over time): it then always wears its health bar and pips. */
  val hasStatus: Boolean get() = alive && (venomStacks > 0 || hexTimer > 0f || slowTimer > 0f)
  /** Session 43: taking damage over time (Venom or a Hex) right now. */
  val takingDot: Boolean get() = alive && (venomStacks > 0 || hexTimer > 0f)

  val alive: Boolean get() = state != AiState.DEAD
  /** Level for Level-Gap scaling: the creature's area level (Session 13: its Rift level inside a Rift). */
  val level: Int get() = if (riftLevel > 0) riftLevel else type.level + levelBonus
  val enraged: Boolean get() = type.isBoss && hp < maxHp * 0.5f
  val maxHp: Float
    get() = (
      when {
        riftLevel > 0 -> type.baseHp * CombatEngine.levelHpScale(riftLevel) * riftHpMul * pressure.toughness
        levelBonus > 0 -> type.baseHp * type.toughness * CombatEngine.levelHpScale(type.level + levelBonus)
        else -> type.maxHp.toFloat()
      }
      ) * rank.hpMultiplier * hpShare
  val damage: Float
    get() = (
      when {
        riftLevel > 0 -> type.baseDamage * CombatEngine.levelDamageScale(riftLevel) * riftDamageMul * pressure.might
        levelBonus > 0 -> type.baseDamage * type.might * CombatEngine.levelDamageScale(type.level + levelBonus)
        else -> type.damage.toFloat()
      }
      ) * rank.damageMultiplier * blowShare * VoidSurge.damage(surge)
  /** Session 100: [damage] in an attack told beforehand ([MapPressure.feats]): the same, but for a high Vision's Guardian. */
  val feat: Float get() = damage * pressure.feats
  /** Session 64: the same extra force on what is sized by the hero's Max HP instead of [damage]: slams, novas, rockfalls, fissures, wall slams. */
  val might: Float get() = (if (riftLevel > 0) pressure.slams else type.slamMight) * slamShare
  /** Rift creatures give [RIFT_XP_PER_LEVEL] × their Rift level (a Guardian ×[RIFT_GUARDIAN_XP]) instead of their table XP. */
  val xp: Int
    get() = ((if (riftLevel > 0) RIFT_XP_PER_LEVEL * riftLevel * (if (riftGuardian) RIFT_GUARDIAN_XP else 1f) else type.xp.toFloat()) *
      rank.xpMultiplier).toInt()
  fun has(mod: MonsterMod) = mod in mods
  /** Vane mid-Shadow-Step: gone from the world for [veilTimer] seconds (untargetable, harmless). */
  val veiled: Boolean get() = veilTimer > 0f
  val speedMultiplier: Float get() = (if (has(MonsterMod.EXTRA_FAST)) MonsterMod.FAST_MOVE else 1f) * riftSpeedMul * VoidSurge.speed(surge)
  val cooldownMultiplier: Float get() = (if (has(MonsterMod.EXTRA_FAST)) MonsterMod.FAST_COOLDOWN else 1f) / VoidSurge.speed(surge)
  val isChampion: Boolean get() = rank != MonsterRank.NORMAL
  /** Session 34: a high-threat encounter (Wing Warden, Gatekeeper Vesper, any Named Rare): it stands in a golden-crimson ring. */
  val isElite: Boolean get() = (rank == MonsterRank.RARE || type.alwaysNamed) && !type.isBoss && !minion
  /** Session 36: does it carry a floating name tag? Champions, Wanderers and, whatever their rank, the Wing Wardens and Vesper. */
  val showsNameTag: Boolean get() = alive && (isChampion || isWanderer || type.alwaysNamed)
  /**
   * Session 11: does this creature wear an overhead health bar? Every living Magic and Named Rare champion
   * (and Wing Warden) always does, even at full health; a plain creature once wounded. Bosses use the
   * HUD's boss bar instead.
   */
  val showsHealthBar: Boolean get() = alive && !type.isBoss && (showsNameTag || hp < maxHp || hasStatus)
  /**
   * Session 40: does a plain creature (no champion plate) wear a compact name label over its health bar? Whenever the bar shows, so
   * no monster in a fight goes nameless; champions, Wanderers, Wardens and Vesper keep their own plates.
   */
  val showsNameLabel: Boolean get() = showsHealthBar && !showsNameTag
  /** What the nameplate and boss bar say. */
  val displayName: String
    get() = title ?: if (rank == MonsterRank.MAGIC && mods.isNotEmpty()) "${mods.first().displayName} ${type.displayName}" else type.displayName

  /** Makes this creature a champion of [rank] with [mods] (full health), or a plain one with [MonsterRank.NORMAL]. */
  fun promote(rank: MonsterRank, mods: List<MonsterMod> = emptyList(), title: String? = null) {
    this.rank = rank
    this.mods = mods
    this.title = title
    hp = maxHp
  }

  fun telegraph(): Telegraph? {
    if (state != AiState.WINDUP) return null
    val total = windupTotal()
    val p = (1f - windupTimer / total).coerceIn(0f, 1f)
    return when (pendingAttack) {
      AttackKind.BLIGHT_SLAM -> Telegraph.Circle(pos, BOSS_SLAM_RADIUS, p)
      AttackKind.LUNGE -> Telegraph.Line(pos, pos + (pendingTarget - pos).normalized() * BOSS_LUNGE_LENGTH, 1.5f, p)
      // Session 13: the charge's lane is already clipped at the walls (pendingTarget is its far end).
      AttackKind.CHARGE -> Telegraph.Line(pos, pendingTarget, CHARGE_WIDTH, p, charge = true)
      AttackKind.BULL_CHARGE -> Telegraph.Line(pos, pendingTarget, KragFight.WIDTH, p, dust = true, locked = windupTimer <= KragFight.LOCK)
      AttackKind.SPEAR_DASH -> Telegraph.Line(pos, pos + (pendingTarget - pos).normalized() * SPEAR_DASH_LENGTH, 0.9f, p)
      AttackKind.HALBERD_THRUST -> Telegraph.Line(pos, pos + Vec2.fromAngle(facing, THRUST_LENGTH), THRUST_WIDTH, p)
      AttackKind.VENOM_LANCE -> Telegraph.Arc(pos, facing, LANCE_SWEEP_RADIUS, LANCE_SWEEP_ARC, p)
      AttackKind.GEODE_SLAM -> Telegraph.Arc(pos, facing, GEODE_SLAM_RADIUS, GEODE_SLAM_ARC, p)
      AttackKind.SHIELD_SLAM -> Telegraph.Arc(pos, facing, SHIELD_SLAM_RADIUS, SHIELD_SLAM_ARC, p)
      AttackKind.SPORE_NOVA -> Telegraph.Circle(pos, SPORE_NOVA_RADIUS, p)
      AttackKind.SHARD_BARRAGE -> Telegraph.Arc(pos, facing, BARRAGE_SHOWN, BARRAGE_ARC, p)
      AttackKind.SERPENT_LUNGE -> Telegraph.Line(pos, pendingTarget, 1.6f, p)
      AttackKind.FALCON_DASH -> Telegraph.Line(pos, pendingTarget, 1f, p)
      AttackKind.TALON_DASH -> Telegraph.Line(pos, pendingTarget, CorvusFight.DASH_WIDTH, p)
      AttackKind.BELL_CHIME -> Telegraph.Circle(pos, CorvusFight.CHIME_RADIUS, p)
      AttackKind.CHIME_ECHO -> Telegraph.Ring(pos, CorvusFight.ECHO_INNER, CorvusFight.ECHO_OUTER, p)
      AttackKind.SOLAR_LANCE -> Telegraph.Rays(pos, rays, SolariusFight.LANCE_WIDTH, p)
      AttackKind.SUN_SWEEP -> Telegraph.Arc(pos, facing, SolariusFight.SWEEP_RADIUS, SolariusFight.SWEEP_ARC, p)
      AttackKind.SUN_RING -> Telegraph.Ring(pos, SolariusFight.RING_INNER, SolariusFight.RING_OUTER, p)
      AttackKind.SUN_COLLAPSE -> Telegraph.Circle(pos, SolariusFight.CORE_RADIUS, p)
      AttackKind.CRESCENT_SWEEP -> Telegraph.Arc(pos, facing, AeliraFight.SWEEP_RADIUS, AeliraFight.SWEEP_ARC, p)
      AttackKind.ASTRAL_NOVA -> Telegraph.Ring(pos, AeliraFight.RING_INNER, AeliraFight.RING_OUTER, p)
      AttackKind.VOID_CLEAVE -> Telegraph.Arc(pos, facing, MalakorFight.CLEAVE_RADIUS, MalakorFight.CLEAVE_ARC, p)
      AttackKind.ASTRAL_RIFT -> Telegraph.Circle(pendingTarget, MalakorFight.RIFT_RADIUS, p)
      AttackKind.HEAVEN_TOUCH -> Telegraph.Circle(pendingTarget, AurelionFight.TOUCH_RADIUS, p)
      AttackKind.STAR_LANCE -> Telegraph.Arc(pos, facing, AurelionFight.LANCE_LENGTH, AurelionFight.LANCE_ARC, p)
      AttackKind.STAR_QUAKE -> Telegraph.Circle(pos, QUAKE_RADIUS, p)
      AttackKind.THORN_VOLLEY -> Telegraph.Arc(pos, facing, VisionGuardianFight.VOLLEY_SHOWN, VisionGuardianFight.VOLLEY_ARC, p)
      AttackKind.TIDAL_LASH -> Telegraph.Rays(pos, rays, VisionGuardianFight.LASH_WIDTH, p)
      AttackKind.BRASS_BEAM -> Telegraph.Rays(pos, rays, VisionGuardianFight.BEAM_WIDTH, p)
      AttackKind.BLAZING_DASH -> Telegraph.Line(pos, pendingTarget, VisionGuardianFight.DASH_WIDTH, p)
      AttackKind.PRISM_BEAM -> Telegraph.Rays(pos, rays, ApexFight.BEAM_WIDTH, p)
      AttackKind.ECLIPSE_NOVA -> Telegraph.Ring(pos, ApexFight.NOVA_INNER, ApexFight.NOVA_OUTER, p)
      AttackKind.VOID_NOVA -> Telegraph.Ring(pos, VisionGuardianFight.NOVA_INNER, VisionGuardianFight.NOVA_OUTER, p)
      AttackKind.SUN_DIVE -> Telegraph.Circle(pendingTarget, SUN_DIVE_RADIUS, p)
      AttackKind.BELL_SHOCKWAVE -> Telegraph.Circle(pos, BELL_RADIUS, p)
      AttackKind.ARBALEST_BOLT -> Telegraph.Line(pos, pendingTarget, BOLT_LANE_WIDTH, p)
      AttackKind.GORE -> Telegraph.Arc(pos, facing, BOAR_GORE_RADIUS, 2.2f, p)
      AttackKind.STONE_SWIPE -> Telegraph.Arc(pos, facing, GARGOYLE_SWIPE_RADIUS, GARGOYLE_SWIPE_ARC, p)
      AttackKind.BONE_NOVA -> Telegraph.Circle(pos, BONE_NOVA_RADIUS, p)
      AttackKind.SHADOW_SLAM -> Telegraph.Circle(pendingTarget, SHADOW_SLAM_RADIUS, p)
      AttackKind.STEAM_VENT -> Telegraph.Circle(pos, STEAM_VENT_RADIUS, p)
      AttackKind.SLAG_BARRAGE -> Telegraph.Circle(pendingTarget, SLAG_RADIUS, p)
      AttackKind.RADIANT_NOVA -> Telegraph.Circle(pos, RADIANT_NOVA_RADIUS, p)
      AttackKind.JUDGEMENT -> Telegraph.Circle(pendingTarget, JUDGEMENT_RADIUS, p)
      else -> null
    }
  }

  fun windupTotal(): Float {
    val base = when (pendingAttack) {
      AttackKind.BLIGHT_SLAM -> 1.2f
      AttackKind.LUNGE -> 0.9f
      AttackKind.BONE_NOVA -> 1.4f
      AttackKind.SHADOW_SLAM -> 1.1f
      AttackKind.STEAM_VENT -> 1.2f
      AttackKind.SLAG_BARRAGE -> 1.0f
      AttackKind.RADIANT_NOVA -> 1.3f
      AttackKind.JUDGEMENT -> 1.0f
      // Session 13: always a full 0.65 s, enraged or not, so the charge stays readable.
      AttackKind.CHARGE -> return CHARGE_WINDUP
      AttackKind.BULL_CHARGE -> return KragFight.WINDUP
      AttackKind.SPEAR_DASH -> return SPEAR_DASH_WINDUP
      // Session 49: Vespera's telegraphs keep their length however angry she is.
      AttackKind.VENOM_LANCE, AttackKind.GEODE_SLAM -> return 1.1f
      AttackKind.SPORE_NOVA -> return 1.2f
      AttackKind.SHARD_BARRAGE -> return 0.9f
      AttackKind.SERPENT_LUNGE -> return 0.6f
      AttackKind.FALCON_DASH -> return FALCON_DASH_WINDUP
      AttackKind.SUN_DIVE -> return SUN_DIVE_WINDUP
      AttackKind.TALON_DASH -> return if (chained) CorvusFight.CHAINED_WINDUP else CorvusFight.DASH_WINDUP
      AttackKind.BELL_CHIME -> return CorvusFight.CHIME_WINDUP
      AttackKind.CHIME_ECHO -> return CorvusFight.ECHO_WINDUP
      AttackKind.BELL_SHOCKWAVE -> return BELL_WINDUP
      // Session 65: Solarius's telegraphs keep their length too.
      AttackKind.SOLAR_LANCE -> return if (chained) SolariusFight.SECOND_WINDUP else SolariusFight.LANCE_WINDUP
      AttackKind.SUN_SWEEP -> return SolariusFight.SWEEP_WINDUP
      AttackKind.SUN_RING -> return SolariusFight.RING_WINDUP
      AttackKind.SUN_COLLAPSE -> return SolariusFight.CORE_WINDUP
      // Session 69: Aelira's too; only her call quickens, from half health.
      AttackKind.CRESCENT_SWEEP -> return AeliraFight.SWEEP_WINDUP
      AttackKind.METEOR_CALL -> return AeliraFight.CALL_WINDUP * (if (phaseSeen >= 2) AeliraFight.HASTE else 1f)
      AttackKind.ASTRAL_NOVA -> return AeliraFight.RING_WINDUP
      // Session 70: Malakor's; only the cleave quickens, from half health.
      AttackKind.VOID_CLEAVE -> return MalakorFight.cleaveWindup(phaseSeen >= 2)
      AttackKind.ASTRAL_RIFT -> return MalakorFight.RIFT_WINDUP
      AttackKind.VOID_LIGHTNING -> return MalakorFight.BOLT_WINDUP
      // Session 71: Aurelion's never quicken: only the rest between them does.
      AttackKind.HEAVEN_TOUCH -> return AurelionFight.TOUCH_WINDUP
      AttackKind.STAR_LANCE -> return AurelionFight.LANCE_WINDUP
      AttackKind.STAR_QUAKE -> return QUAKE_WINDUP
      in ApexFight.ATTACKS -> return ApexFight.windup(pendingAttack!!, phaseSeen >= 2)
      in VisionGuardianFight.ATTACKS -> return if (pendingAttack == AttackKind.TIDAL_LASH && chained) VisionGuardianFight.SECOND_LASH else VisionGuardianFight.windup(pendingAttack!!)
      AttackKind.SHIELD_SLAM -> return SHIELD_SLAM_WINDUP // always readable, surging or not
      else -> type.windup
    }
    return if (enraged) base * 0.75f else base
  }

  fun reset() {
    round?.let { home = it.first(); roundStop = 0 }
    pos = home; hp = maxHp; state = AiState.IDLE; stunTimer = 0f; slowTimer = 0f; trailTimer = 0f; orbTimer = 2f
    pendingAttack = null; attackTimer = 0.6f; specialTimer = 4f; lungeLeft = 0f; returnTimer = 0f; calmTimer = 0f
    summonTimer = 0f; ringTimer = 0f; vortexCasts = 0; thresholdsCrossed.clear()
    chargeTimer = Float.NaN; stepTimer = Float.NaN; veilTimer = 0f
    wardUp = false; acolytesCalled = false; phaseSeen = 0; mirrorsCalled = false; circleTimer = 0f; waveTimer = 0f; hasteMul = 1f
    hexTimer = 0f
    sporeTimer = 0f; shardTimer = 0f; flankTimer = 0f; awake = false; chain = 0
    stepLeft = 0f; lungeStepTimer = 0f; route = emptyList(); routeTimer = 0f; flankSpot = null; dazzled = false; staggered = false
    poses.reset()
    stepped = false
    lastAttack = null; slamTimer = SHIELD_SLAM_FIRST; diveTimer = firstDive(); secondCut = 0f; springTimer = 0f; chained = false
    beat = 0; rays = emptyList(); storming = false; closeTimer = CloseBlow.EVERY; struck = false
    clearVenom()
  }

  /** Session 21: washes off every Venom stack. */
  fun clearVenom() {
    venomStacks = 0; venomTimer = 0f; venomDps = 0f; venomTick = 0f
  }

  /** Session 6: stuck on the way home, it pops back to its home spot, keeping its wounds (no free full heal). */
  fun snapHome() {
    pos = home; state = AiState.IDLE; pendingAttack = null; lungeLeft = 0f; returnTimer = 0f
  }

  companion object {
    const val BOSS_SLAM_RADIUS = 3.2f
    /** Session 45: a Cave-Newt's spear dash: its length (tiles), wind-up and hit (× its damage). */
    const val SPEAR_DASH_LENGTH = 4.2f
    const val SPEAR_DASH_WINDUP = 0.5f
    const val SPEAR_DASH_HIT = 1.35f
    const val BOSS_LUNGE_LENGTH = 7.5f
    /** Session 49: the Salamander's thrust lane; Vespera's sweep, nova, crystal fan and lunge. */
    const val THRUST_LENGTH = 3.6f
    const val THRUST_WIDTH = 0.9f
    const val LANCE_SWEEP_RADIUS = 5f
    const val LANCE_SWEEP_ARC = 2.5f
    const val SPORE_NOVA_RADIUS = 3.4f
    /** Session 50: Krag's Geode Slam (radians across). */
    const val GEODE_SLAM_RADIUS = 4.2f
    const val GEODE_SLAM_ARC = 2.1f
    /** Session 52: a Broodguard's shield-slam: reach and width (radians), wind-up, hit (× its damage), and the seconds between two. */
    const val SHIELD_SLAM_RADIUS = 2.9f
    const val SHIELD_SLAM_ARC = 1.9f
    const val SHIELD_SLAM_WINDUP = 0.8f
    const val SHIELD_SLAM_HIT = 1.15f
    const val SHIELD_SLAM_INTERVAL = 5f
    const val SHIELD_SLAM_FIRST = 0.8f
    const val BARRAGE_SHOWN = 6f
    const val BARRAGE_ARC = 1.75f
    const val SERPENT_LUNGE_LENGTH = 8f
    const val BOAR_GORE_RADIUS = 2.0f
    const val GARGOYLE_SWIPE_RADIUS = 2.4f
    const val GARGOYLE_SWIPE_ARC = 2.4f
    const val BONE_NOVA_RADIUS = 4.2f
    const val SHADOW_SLAM_RADIUS = 2.3f
    /** Bone shards flung outward when the bone-nova lands. */
    const val BONE_SHARDS = 12
    const val STEAM_VENT_RADIUS = 3.4f
    const val SLAG_RADIUS = 2.0f
    /** A landed slag glob leaves a burning pool this long. */
    const val SLAG_POOL_SECONDS = 4.5f
    const val RADIANT_NOVA_RADIUS = 4.0f
    const val JUDGEMENT_RADIUS = 2.5f
    /** Session 13: Grimfang's line charge: telegraph, lane width, how far he runs and how fast. */
    const val CHARGE_WINDUP = 0.65f
    const val CHARGE_WIDTH = 1.7f
    const val CHARGE_LENGTH = 12f
    // ---- Session 60: Act III's garrison ----
    const val FALCON_DASH_LENGTH = 4.6f
    const val FALCON_DASH_WINDUP = 0.4f
    /** Each of the Falconer's two cuts (× its damage), and the beat between them. */
    const val TWIN_CUT = 0.65f
    const val CUT_GAP = 0.2f
    const val SPRING_REACH = 3.4f
    const val SUN_DIVE_RADIUS = 1.6f
    const val SUN_DIVE_WINDUP = 0.8f
    const val SUN_DIVE_HIT = 1.3f
    const val DIVE_FIRST = 2.5f
    const val DIVE_INTERVAL = 7f
    const val BELL_RADIUS = 4f
    const val BELL_WINDUP = 1f
    const val BELL_INTERVAL = 6f
    // ---- Session 69: Act IV's: the Golem's quake, and how near a Stargazer lets the hero come before it blinks, how far it goes and how often. ----
    const val QUAKE_RADIUS = 4.2f
    const val QUAKE_WINDUP = 1.1f
    const val QUAKE_INTERVAL = 6.5f
    const val CORNERED = 3.2f
    const val BLINK_LENGTH = 6f
    const val BLINK_INTERVAL = 6f
    const val BOLT_LANE = 12f
    const val BOLT_LANE_WIDTH = 0.7f
    const val RIFT_XP_PER_LEVEL = 16f
    const val RIFT_GUARDIAN_XP = 14f
  }
}

/** What a projectile looks like (Session 6: the Paladin's golden crescent wave; Session 21: the Weasel's briar-knives). */
/** Session 43: the status effects a creature can carry, drawn as pips under its health bar (one per Poison stack). */
enum class StatusKind { POISON, HEX, CHILL }

/** One kind of status on a creature and how many stacks of it (the renderer draws that many pips, at most [MAX_SHOWN]). */
data class StatusPip(val kind: StatusKind, val stacks: Int) {
  companion object { const val MAX_SHOWN = 5 }
}

/** Session 38: [SHOCKWAVE] is Twin Volley's melee wave. */
enum class ProjectileKind { NORMAL, CRESCENT, SHADOW, THORN_KNIFE, SHOCKWAVE,
  /** Session 45: a splinter a Crystal-Shell Beetle (or Krag) throws back at whoever strikes its shell. */
  CRYSTAL_SHARD,
  /** Session 52: a Spore-Mire Stalker's dart: whoever it wounds is slowed ([GameEngine.TOXIN_SECONDS]). */
  VENOM_DART,
  /** Session 60: a Highreach Sentinel's arbalest bolt: it flies on through the hero (and strikes once). */
  ARBALEST_BOLT,
  /** Session 69: a Starfall Stargazer's bolt of starlight. */
  ASTRAL_BOLT,
  /** Session 99: one thorn of Brambleheart's volley. */
  BRIAR_THORN,
}

/**
 * Session 52: every Void-Root Tendril severed drives the guards of those still standing wilder: a stack each of +25% damage and +15% move
 * and attack speed (two at most: by the third there is nothing left to guard).
 */
object VoidSurge {
  const val MAX = 2
  const val DAMAGE = 0.25f
  const val SPEED = 0.15f
  fun damage(stacks: Int): Float = 1f + DAMAGE * stacks
  fun speed(stacks: Int): Float = 1f + SPEED * stacks
}

/** Session 52: which of her three sprites Matriarch Vespera wears. */
enum class VesperaPose {
  IDLE, CAST, LUNGE;

  companion object {
    /** How long a pose is held after its attack lands. */
    const val HOLD = 0.35f

    fun of(e: Enemy): VesperaPose {
      val kind = if (e.state == AiState.WINDUP || e.state == AiState.LUNGING) e.pendingAttack else e.lastAttack.takeIf { e.sinceAction < HOLD }
      return when (kind) {
        AttackKind.VENOM_LANCE, AttackKind.SPORE_NOVA, AttackKind.SHARD_BARRAGE -> CAST
        AttackKind.SERPENT_LUNGE -> LUNGE
        else -> IDLE
      }
    }
  }
}

/**
 * Session 68: a pose of one of the bosses with a sheet of their own: which sprite they wear ([com.example.froddom.ui.SpriteId.boss]), read off what they are doing.
 * [PoseTrack] melts one into the next.
 */
sealed interface BossPose {
  companion object {
    /** How long a pose is held after its attack lands, as Vespera's is; and how long one pose takes to melt into the next. */
    const val HOLD = VesperaPose.HOLD
    const val BLEND = 0.14f

    /** What [e] is in the middle of, or landed a moment ago. */
    internal fun attackOf(e: Enemy): AttackKind? =
      if (e.state == AiState.WINDUP || e.state == AiState.LUNGING) e.pendingAttack ?: e.lastAttack else e.lastAttack.takeIf { e.sinceAction < HOLD && !e.stepped }

    /** The pose [t] has before anything happens, or null for a creature without poses. */
    fun resting(t: EnemyType): BossPose? = when (t) {
      EnemyType.KRAG -> KragPose.IDLE
      EnemyType.BELFRY_MASTER -> CorvusPose.IDLE
      EnemyType.ARCHON_SOLARIUS -> SolariusPose.IDLE
      EnemyType.STAR_SEER_AELIRA -> AeliraPose.IDLE
      EnemyType.LORD_MALAKOR -> MalakorPose.IDLE
      EnemyType.SOVEREIGN_AURELION -> AurelionPose.IDLE
      EnemyType.GATEKEEPER_VESPER -> VesperPose.IDLE
      EnemyType.LAST_SMELTER -> HrungarPose.IDLE
      EnemyType.ROOT_WARDEN -> GorrathPose.IDLE
      EnemyType.GATE_CAPTAIN -> AurekPose.IDLE
      EnemyType.FALCON_MARSHAL -> YsoldePose.IDLE
      EnemyType.AETHERION -> ApexPose.IDLE
      in VisionGuardianFight.TYPES -> GuardianPose.of(t)
      else -> null
    }

    fun of(e: Enemy): BossPose? = when (e.type) {
      EnemyType.KRAG -> KragPose.of(e)
      EnemyType.BELFRY_MASTER -> CorvusPose.of(e)
      EnemyType.ARCHON_SOLARIUS -> SolariusPose.of(e)
      EnemyType.STAR_SEER_AELIRA -> AeliraPose.of(e)
      EnemyType.LORD_MALAKOR -> MalakorPose.of(e)
      EnemyType.SOVEREIGN_AURELION -> AurelionPose.of(e)
      EnemyType.GATEKEEPER_VESPER -> VesperPose.of(e)
      EnemyType.LAST_SMELTER -> HrungarPose.of(e)
      EnemyType.ROOT_WARDEN -> GorrathPose.of(e)
      EnemyType.GATE_CAPTAIN -> AurekPose.of(e)
      EnemyType.FALCON_MARSHAL -> YsoldePose.of(e)
      EnemyType.AETHERION -> ApexPose.of(e)
      else -> if (e.type.isBoss && e.type.zone == Zone.STAR_VISION) GuardianPose.of(e) else null
    }
  }
}

/** Session 68: Krag on all his fists, hammering the floor (his slam, or calling his brood), head down in a Bull-Charge, or from half health reared up and molten. */
enum class KragPose : BossPose {
  IDLE, SLAM, CHARGE, ENRAGED;

  companion object {
    fun of(e: Enemy): KragPose = when {
      BossPose.attackOf(e) == AttackKind.BULL_CHARGE -> CHARGE
      e.state == AiState.WINDUP || e.sinceAction < BossPose.HOLD && !e.stepped -> SLAM
      e.hp <= e.maxHp * KragFight.CHARGE_AT -> ENRAGED
      else -> IDLE
    }
  }
}

/** Session 68: Corvus with his blade up, behind it in a talon-dash, tolling the Great Bell (his chime and its echo), or from half health with his wings spread. */
enum class CorvusPose : BossPose {
  IDLE, DASH, TOLL, SHADOW_FLOCK;

  companion object {
    fun of(e: Enemy): CorvusPose = when (BossPose.attackOf(e)) {
      AttackKind.TALON_DASH -> DASH
      AttackKind.BELL_CHIME, AttackKind.CHIME_ECHO -> TOLL
      else -> if (e.hp <= e.maxHp * CorvusFight.HURT) SHADOW_FLOCK else IDLE
    }
  }
}

/** Session 66: which of his four sprites Archon Solarius wears. At rest he is [IDLE], or from half health [PHASE_TWO]: crest and wings spread. */
enum class SolariusPose : BossPose {
  IDLE, SWEEP, CHANNEL, PHASE_TWO;

  companion object {
    const val HOLD = BossPose.HOLD
    const val BLEND = BossPose.BLEND

    fun of(e: Enemy): SolariusPose = when (BossPose.attackOf(e)) {
      AttackKind.SOLAR_LANCE, AttackKind.SUN_RING, AttackKind.SUN_COLLAPSE -> CHANNEL
      AttackKind.SUN_SWEEP -> SWEEP
      else -> if (e.phaseSeen >= 2) PHASE_TWO else IDLE
    }
  }
}

/** Session 69: Star-Seer Aelira with her glaive at rest, behind its half-moon sweep, calling a star down (her nova too), or from half health awakened, wings and halo spread. */
enum class AeliraPose : BossPose {
  IDLE, SWEEP, CHANNEL, AWAKENED;

  companion object {
    fun of(e: Enemy): AeliraPose = when (BossPose.attackOf(e)) {
      AttackKind.CRESCENT_SWEEP -> SWEEP
      AttackKind.METEOR_CALL, AttackKind.ASTRAL_NOVA -> CHANNEL
      else -> if (e.phaseSeen >= 2) AWAKENED else IDLE
    }
  }
}

/** Session 70: Lord Malakor with his blade lowered, behind its crescent, a rift turning over his open hand (his lightning too), or from half health shattered: wings spread, the void burning through. */
enum class MalakorPose : BossPose {
  IDLE, CLEAVE, CHANNEL, SHATTERED;

  companion object {
    fun of(e: Enemy): MalakorPose = when (BossPose.attackOf(e)) {
      AttackKind.VOID_CLEAVE -> CLEAVE
      AttackKind.ASTRAL_RIFT, AttackKind.VOID_LIGHTNING -> CHANNEL
      else -> if (e.phaseSeen >= 2) SHATTERED else IDLE
    }
  }
}

/**
 * Session 71: Aurelion with his staff at rest, behind the Star-Lance, both hands lifted under a turning constellation (the Touch of the Heavens, and all through the Astral
 * Tempest), or from half health star-forged: wings and crown spread.
 */
enum class AurelionPose : BossPose {
  IDLE, STAR_LANCE, NOVA, PHASE_TWO;

  companion object {
    fun of(e: Enemy): AurelionPose = if (e.storming) NOVA else when (BossPose.attackOf(e)) {
      AttackKind.STAR_LANCE -> STAR_LANCE
      AttackKind.HEAVEN_TOUCH -> NOVA
      else -> if (e.phaseSeen >= 2) PHASE_TWO else IDLE
    }
  }
}

/** Session 66: is a Clockwork Sentinel levelling its glaive or striking (its second sprite), not on patrol? */
fun sentinelStrikes(e: Enemy): Boolean = e.state == AiState.WINDUP || e.sinceAction < SolariusPose.HOLD

/** Session 66: the pose a many-posed boss last wore, so the renderer can melt it into the next. It is only looked at, never acted on. */
class PoseTrack(private val rest: BossPose = SolariusPose.IDLE) {
  var now: BossPose = rest
    private set
  var before: BossPose = rest
    private set
  /** 0 as a pose begins, 1 once the last one is gone. */
  var blend = 1f
    private set

  fun step(pose: BossPose, dt: Float) {
    if (pose != now) { before = now; now = pose; blend = 0f } else blend = (blend + dt / BossPose.BLEND).coerceAtMost(1f)
  }

  fun reset() { now = rest; before = rest; blend = 1f }
}

class Projectile(
  var pos: Vec2,
  val vel: Vec2,
  var range: Float,
  val radius: Float,
  val damage: Float,
  val fromHero: Boolean,
  val crit: Boolean = false,
  val source: Enemy? = null,
  val kind: ProjectileKind = ProjectileKind.NORMAL,
  /** Session 21: a hero projectile that stops at the first creature it hits (the briar-knives); others pierce. */
  val pierce: Boolean = true,
  /** Session 21: Venom damage per stack per second it applies on hit (0 = none), and the slow multiplier (1 = none). */
  val venomDps: Float = 0f,
  val slowFactor: Float = 1f,
  /** Session 38 (Attacks Pierce): it hits [GameEngine.PIERCE_RAMP] harder for every foe already passed through. */
  val ramps: Boolean = false,
  /** Session 63: which skill loosed it, for the [CombatLog]. */
  val origin: String = Origin.OTHER,
) {
  val hitIds = mutableSetOf<Int>()
  var dead = false
}

/** Bramble Hex rune on the ground: slows and ticks damage to enemies inside. */
class HexField(val pos: Vec2, val radius: Float, var timeLeft: Float, val tickDamage: Float) {
  var tickTimer = 0f
}

/**
 * Session 6: the Paladin's Sanctuary Ward, consecrated ground that pulses [tickDamage] holy damage at
 * every creature inside and lightly heals the hero while they stand in it.
 */
class SanctuaryWard(val pos: Vec2, val radius: Float, var timeLeft: Float, val tickDamage: Float) {
  val total = timeLeft
  var tickTimer = 0f
  fun contains(p: Vec2, margin: Float = 0f) = pos.dist(p) <= radius + margin
}

/**
 * Session 21: the Weasel Skirmisher's Smoke & Cloak cloud: creatures inside move at [GameEngine.SMOKE_SLOW].
 */
class SmokeCloud(val pos: Vec2, val radius: Float, var timeLeft: Float) {
  val total = timeLeft
  fun contains(p: Vec2, margin: Float = 0f) = pos.dist(p) <= radius + margin
}

/** Session 56: a Void-Root Snare, left where the Void-Root Striders' wearer sprang from: creatures in it crawl ([GameEngine.SNARE_SLOW]). */
class VoidSnare(val pos: Vec2, val radius: Float, var timeLeft: Float) {
  val total = timeLeft
  fun contains(p: Vec2, margin: Float = 0f) = pos.dist(p) <= radius + margin
}

/** Session 38: an Ember-Step's burning trail, from where the movement skill began to where it has got to. */
class EmberTrail(val from: Vec2, var to: Vec2, var timeLeft: Float, val tickDamage: Float) {
  val total = timeLeft
  var tickTimer = 0f
}

enum class FxKind {
  CLEAVE, SLAM, NOVA, DASH, BLINK, LEVEL_UP, HEAL, BOSS_SLAM, DEATH_PUFF,
  BASH, CYCLONE, STITCH, BELLY_FLOP, BONE_NOVA, SHADOW_SLAM,
  STEAM, JUDGEMENT, SHRINE, SMASH,
  // Session 6: Judgment Lance's beam ([Fx.radius] = its length), Sanctuary Ward's pulse, Stuffing Roar.
  LANCE, WARD_PULSE, ROAR,
  // Session 13: Vane's violet Shadow-Step smoke (departure and arrival), and a Rift opening / Guardian arrival burst.
  SHADOW_STEP, RIFT_BURST,
  // Session 21: the Weasel's twin-dirk Viper Slash, the Shadow-Step Lunge streak ([Fx.radius] = its length), a smoke puff.
  VIPER, LUNGE, SMOKE,
  // Session 56: Krag's Geode-Breaker's amber shockwave, and the Chitin Aegis' burst of spores.
  GEODE_QUAKE, SPORE_PULSE,
  // Session 58: dust and amber chips where Krag's charge pounds the floor, meets a wall, or a beetle digs out.
  RAM_DUST,
  // Session 67: the Daybreak Staff's sunlance, the Clockwork Shade waiting and then striking, and the Dawnplate's Last Light.
  SUNLANCE, SHADE_WAIT, SHADE_STRIKE, LAST_LIGHT,
  // Session 99: one lane of Thalassor's Tidal Lash ([Fx.radius] = its length).
  TIDE,
}

/** A short-lived visual effect; the renderer draws it from [kind], [progress] and the geometry. */
class Fx(val kind: FxKind, val pos: Vec2, val angle: Float, val radius: Float, val duration: Float) {
  var age = 0f
  val progress: Float get() = (age / duration).coerceIn(0f, 1f)
}

enum class FloatKind {
  DAMAGE, CRIT, HURT, HEAL, XP, GOLD, INFO, SHARDS, SHIELD, ORB, VENOM,
  // Session 32 combat callouts: "CRIT!", "DODGE" and "LEVEL UP!" ("BLOCKED" is a SHIELD float).
  CALLOUT, DODGE, LEVEL;

  /** Blows are tossed up and fall back a little; everything else just floats upward. */
  val tossed: Boolean get() = this == DAMAGE || this == CRIT || this == HURT || this == VENOM || this == CALLOUT
  /** Inked twice over, so the word reads at a glance. */
  val shouted: Boolean get() = this == CRIT || this == CALLOUT || this == DODGE || this == LEVEL
}

/**
 * A number or word over the fray. Session 32: its path, fade and pop all follow from [age] alone: it leaves [origin] fast, arcs
 * over toward [drift] (tiles sideways by the end) and fades through the last stretch of its [duration]. [angle] is the way the
 * blow behind it was going (radians; NaN when there is none), which the screen-shake kicks along.
 */
class FloatingText(
  val text: String, val origin: Vec2, val kind: FloatKind, val duration: Float = 1.0f, val drift: Float = 0f, val angle: Float = Float.NaN,
) {
  var age = 0f
  val progress: Float get() = (age / duration).coerceIn(0f, 1f)
  val done: Boolean get() = age >= duration

  val pos: Vec2 get() {
    val p = progress
    val up = if (kind.tossed) ((p - PEAK) / PEAK).let { 1f - it * it } else 1f - (1f - p) * (1f - p)
    return origin + Vec2(drift * p, -RISE * up)
  }

  /** Solid for the first [FADE_FROM] of its life, then a smooth fade to nothing. */
  val alpha: Float get() = if (progress <= FADE_FROM) 1f else 1f - ((progress - FADE_FROM) / (1f - FADE_FROM)).let { it * it * (3f - 2f * it) }

  /** Crits and callouts land oversized and snap down to size. */
  val scale: Float get() {
    val pop = when (kind) { FloatKind.CRIT -> 0.45f; FloatKind.CALLOUT, FloatKind.LEVEL -> 0.7f; else -> return 1f }
    val k = (1f - age / POP_TIME).coerceIn(0f, 1f)
    return 1f + pop * k * k
  }

  companion object {
    const val RISE = 0.95f
    /** When a tossed number is at its highest, as a share of its life. */
    const val PEAK = 0.62f
    const val FADE_FROM = 0.5f
    const val POP_TIME = 0.16f
  }
}

/**
 * Something lying on the ground: a gear piece, a pile of gold, a few Forge Shards, a Crafting Orb, or
 * (Session 8) a side quest's [token]. Everything but gear is currency: the magnet pulls it in.
 */
class LootDrop(
  val id: Int, pos: Vec2, val item: Item?, val gold: Int = 0, val shards: Int = 0, val orb: CraftOrb? = null, val token: SideQuest? = null,
  /** Session 97: a Star-Offering for the pouch. */
  val offering: StarOffering? = null,
  /** Session 103: an Apex Star-Key. */
  val apexKey: Boolean = false,
) {
  var pos: Vec2 = pos
  var age = 0f
  /** Gold, shards, orbs and quest tokens are vacuumed up; gear waits for the Loot button. */
  val isCurrency: Boolean get() = item == null

  /** Session 55: a jackpot, shown by a golden-crimson pillar, a name plate and a chime: a Starlight Exalt, (Session 98) an Orb of Starfall, a Crown-Rune, a Rift Crest, a Star-Lens, (Session 97) a Star-Offering or (Session 56) any Unique. */
  val isChase: Boolean get() = orb == CraftOrb.EXALT || orb == CraftOrb.STARFALL || item?.rune != null || item?.isMap == true || offering != null || apexKey || item?.rarity == Rarity.RELIC
  val chaseName: String get() = item?.name ?: orb?.displayName ?: offering?.displayName ?: if (apexKey) Apex.KEY else ""
  /** The colour of its name plate: the item's rarity, or the Exalt's own. */
  val chaseColor: Long get() = item?.rarity?.color ?: orb?.color ?: offering?.color ?: if (apexKey) Apex.COLOR else 0xFFFFFFFF
}

/**
 * Session 8 adds [BONE_RING]: Abbot Hollowbone's floor explosion, a ring that swells for
 * [GameEngine.RING_FUSE] seconds, bursts, then fades out over the rest of its life. Session 11 adds
 * [SCRAP_RING]: Foreman Ironwhisker's Collapsing Scrap-Vortex ([ScrapVortex]), centred where he cast
 * it, its first safe gap at [Hazard.angle]; [Hazard.tick] flags that it has already struck.
 */
enum class HazardKind {
  FLAME_TRAIL, MOLTEN_NOVA, ARCANE_ORB, SLAG_POOL, BONE_RING, SCRAP_RING,
  // Session 39: Vane's Sanctified Judgment Circles (a 1.5 s glow, then they erupt) and Void-Lantern Waves (a lantern-line sweeping his Court).
  JUDGMENT_CIRCLE, VOID_WAVE,
  /** Session 45: a lingering puff of toxic spores a Spore-Wing Cavern Bat drops as it swoops (burns [Hazard.damage] per second). */
  SPORE_PUFF,
  /** Session 49: Vespera's spore-nova ring (a bloom of glowing spores that bursts), and a chunk of cavern ceiling about to land. */
  SPORE_BLOOM, ROCKFALL,
  /** Session 51: the glowing rift Krag's Geode Slam leaves over its whole arc ([Hazard.angle] its middle): it burns [Hazard.damage] per second. */
  SEISMIC_FISSURE,
  /** Session 52: a standing Void-Root Tendril's pulse: light gathers for [Hazard.fuse] seconds, then bursts, throwing back and slowing the hero. */
  VOID_PULSE,
  /** Session 69: one of Aelira's stars about to land, and a Pulsing Astral Well gathering its light: both burst after [Hazard.fuse] seconds. */
  STARFALL, ASTRAL_WELL,
  /** Session 70: a crack across the Astral Causeway ([Hazard.angle] its way, [Hazard.radius] half its length), Malakor's rift (it drags the hero in, then bursts) and one of his bolts. */
  VOID_FISSURE, VOID_RIFT, VOID_BOLT,
  /** Session 71: Aurelion's Star-Lance crossing its half-moon ([Hazard.angle] where it began, [Hazard.way] which way it turns), and a fist of the heavens about to land on the Sanctuary Dome. */
  STAR_BEAM, HEAVEN_FIST,
  /**
   * Session 99: the realm Guardians' ([VisionGuardianFight]). Five burst once after [Hazard.fuse] seconds: thorns out of the ground, a geyser, a mine, a pillar of sun, a meteor.
   * A spore pod lands after [VisionGuardianFight.CLOUD_FUSE] seconds and hangs as a cloud; the Brass Beam turns from [Hazard.angle] towards [Hazard.way].
   */
  BRIAR_BURST, BRINE_SPOUT, WIND_MINE, SUN_PILLAR, RIFT_METEOR, SPORE_CLOUD, BRASS_BEAM,
  /** Session 103: Aetherion's ([ApexFight]): the Star-Beam turning from [Hazard.angle] towards [Hazard.way] for [Hazard.fuse] seconds, a pillar of the Crown Meteor Slam, and the Astral Nova's ring running out. */
  PRISM_BEAM, CROWN_PILLAR, ECLIPSE_RING,
}

/**
 * A champion's ground hazard. A [HazardKind.FLAME_TRAIL] patch burns [damage] per second while the
 * hero stands in it; a [HazardKind.MOLTEN_NOVA] is a telegraphed blast that lands once when its
 * fuse runs out; an [HazardKind.ARCANE_ORB] drifts after the hero and bursts on
 * touch for [damage], once (Session 92), or on a wall, or fades with its time; a [HazardKind.SLAG_POOL] (Foreman Ironwhisker's barrage) burns like a
 * flame trail. [level] is the caster's level, for Level-Gap scaling.
 */
class Hazard(
  val kind: HazardKind, var pos: Vec2, val radius: Float, var timeLeft: Float, val damage: Float, val level: Int = 0, val angle: Float = 0f,
  /** Session 39: a [HazardKind.VOID_WAVE]'s sweep. */
  val sweep: VoidWave.Sweep? = null,
  /** Session 71: which way a [HazardKind.STAR_BEAM] turns (+1 or −1). */
  val way: Float = 1f,
) {
  val age: Float get() = total - timeLeft
  val total = timeLeft
  var tick = 0f
  /** Session 49: seconds of warning before a [HazardKind.SPORE_BLOOM] or [HazardKind.ROCKFALL] lands (the rest is the fade). */
  val fuse: Float get() = total - GameEngine.BLOOM_AFTER
  val progress: Float get() = (1f - timeLeft / total).coerceIn(0f, 1f)
}
