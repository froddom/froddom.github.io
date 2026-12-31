package com.example.froddom.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.froddom.domain.ChaseUnique
import com.example.froddom.domain.CrownRune
import com.example.froddom.domain.Rarity
import com.example.froddom.domain.HeroClass
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.ShrineKind
import com.example.froddom.engine.SpriteAnimation
import com.example.froddom.engine.SpriteFrame
import com.example.froddom.engine.SpriteMotion
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.BossPose
import com.example.froddom.engine.CorvusPose
import com.example.froddom.engine.KragPose
import com.example.froddom.engine.AeliraPose
import com.example.froddom.engine.AurelionPose
import com.example.froddom.engine.MalakorPose
import com.example.froddom.engine.SolariusPose
import com.example.froddom.engine.VesperaPose
import com.example.froddom.engine.VesperPose
import com.example.froddom.engine.HrungarPose
import com.example.froddom.engine.GorrathPose
import com.example.froddom.engine.GuardianStance
import com.example.froddom.engine.ApexPose
import com.example.froddom.engine.GuardianPose
import com.example.froddom.engine.AurekPose
import com.example.froddom.engine.YsoldePose
import com.example.froddom.engine.sentinelStrikes
import com.example.froddom.engine.Zone
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.example.froddom.resources.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap

/**
 * The hand-inked 2-frame characters (4 frames for the heroes, Session 26) sliced from raw_sprites/ by tools/slice_sprites.py. [heightTiles]
 * is how tall the idle body stands in world tiles; the action frame uses the same pixel scale so the
 * two line up (the slicer registers their feet anchors).
 */
enum class SpriteId(val base: String, val heightTiles: Float, val hasRunAndHurt: Boolean = false, val single: Boolean = false) {
  // Session 26: every hero has a 4-frame sheet (idle, run, action, hurt).
  CAT_PALADIN("sprite_cat_paladin", 1.45f, hasRunAndHurt = true),
  MOLE_WARLOCK("sprite_mole_warlock", 1.45f, hasRunAndHurt = true),
  TEDDY_GUARDIAN("sprite_teddy_guardian", 1.5f, hasRunAndHurt = true),
  /** Session 21: a 4-frame sheet (idle, action = Twin-Dirk Slash, run = Run/Dash, hurt = Smoke/Hurt). */
  WEASEL_SKIRMISHER("sprite_weasel_skirmisher", 1.4f, hasRunAndHurt = true),
  THORNRAT("sprite_thornrat", 0.78f),
  BRISTLEBOAR("sprite_bristleboar", 1.2f),
  RAT_KNIGHT("sprite_rat_knight", 1.25f),
  CANDLE_WRAITH("sprite_candle_wraith", 1.45f),
  STONE_GARGOYLE("sprite_stone_gargoyle", 1.55f),
  RAT_SAPPER("sprite_rat_sapper", 1.1f),
  CINDER_ELEMENTAL("sprite_cinder_elemental", 1.55f),
  // Session 28: one pose each (the squash, hop and lean of SpriteAnimation do the moving).
  SPITTOAD("sprite_spittoad", 1.0f, single = true),
  BRASS_AUTOMATON("sprite_brass_automaton", 1.75f, single = true),
  SMELTER_GOLEM("sprite_smelter_golem", 1.95f, single = true),
  HEDGE_KNIGHT("sprite_hedge_knight", 1.5f, single = true),
  OWL_MAGUS("sprite_owl_magus", 1.25f, single = true),
  DREAD_BADGER("sprite_dread_badger", 1.8f, single = true),
  // Session 34: the Wing Wardens, one pose each, before their 1.35x (the Foundry's height takes in his chimney's steam).
  WARDEN_BRIAR("sprite_warden_briar", 1.45f, single = true),
  WARDEN_ABBEY("sprite_warden_abbey", 1.6f, single = true),
  WARDEN_FOUNDRY("sprite_warden_foundry", 1.7f, single = true),
  WARDEN_HIGHROAD("sprite_warden_highroad", 1.65f, single = true),
  // Session 35: the Woodland Wanderers, one pose each (the moth hovers).
  WANDERER_MOLE("sprite_wanderer_mole", 1.6f, single = true),
  WANDERER_MOTH("sprite_wanderer_moth", 1.5f, single = true),
  WANDERER_SCARAB("sprite_wanderer_scarab", 1.45f, single = true),
  WANDERER_STAG("sprite_wanderer_stag", 1.75f, single = true),
  GRIMFANG("sprite_grimfang", 2.0f),
  ABBOT_HOLLOWBONE("sprite_abbot_hollowbone", 2.3f),
  FOREMAN_IRONWHISKER("sprite_foreman_ironwhisker", 2.5f),
  INQUISITOR_VANE("sprite_inquisitor_vane", 2.5f),
  ELDER_ALDOUS("sprite_elder_aldous", 1.55f),
  QUARTERMASTER_BRAMWELL("sprite_quartermaster_bramwell", 1.6f),
  GARRICK("sprite_garrick", 1.65f),
  // Session 8 town props (row 0 resting, row 1 lit): the heights are the idle silhouettes in tiles.
  CAMPFIRE("sprite_campfire", 1.75f),
  STASH_CHEST("sprite_stash_chest", 0.95f),
  WAYSTONE("sprite_waystone", 2.45f),
  /** Session 26 portals, one frame each, saved under the bare name: the carved arch of the permanent lair portals ... */
  STONE_PORTAL("sprite_waystone_portal", 2.45f, single = true),
  /** ... and the smaller freestanding vortex of the temporary ones (a slain boss's Town Portal, a Rift's exits). */
  TOWN_PORTAL("sprite_town_portal", 1.85f, single = true),
  // Session 27 world props, one frame each. Frames of one sheet share its scale, so each pair's heights keep the sheet's ratio.
  EXIT_STAIRS("sprite_exit_stairs", 2.35f, single = true),
  CRYPT_ENTRANCE("sprite_crypt_entrance", 3.0f, single = true),
  /** The stone arch of a sealed lair portal: the same size as [STONE_PORTAL], with nothing in it. */
  WAYSTONE_ARCH_EMPTY("sprite_waystone_arch_empty", 2.45f, single = true),
  RIFT_STONE_DORMANT("sprite_rift_stone_dormant", 2.6f, single = true),
  RIFT_STONE_ACTIVE("sprite_rift_stone_active", 2.6f, single = true),
  SLUICE_GATE_CHAINED("sprite_sluice_gate_chained", 3.1f, single = true),
  SLUICE_GATE_OPEN("sprite_sluice_gate_open", 3.1f, single = true),
  RUBBLE("sprite_prop_rubble", 0.72f, single = true),
  TOMBSTONE("sprite_prop_tombstone", 0.95f, single = true),
  BARREL("sprite_prop_barrel", 0.98f, single = true),
  BARREL_BURST("sprite_prop_barrel_burst", 0.85f, single = true),
  BARREL_BROKEN("sprite_prop_barrel_broken", 0.72f, single = true),
  CRATE("sprite_prop_crate", 0.86f, single = true),
  CRATE_BURST("sprite_prop_crate_burst", 0.85f, single = true),
  CRATE_BROKEN("sprite_prop_crate_broken", 0.7f, single = true),
  SHRINE_HASTE("sprite_shrine_haste", 1.95f, single = true),
  SHRINE_POWER("sprite_shrine_power", 1.95f, single = true),
  SHRINE_RENEWAL("sprite_shrine_renewal", 1.95f, single = true),
  SHRINE_SPENT("sprite_shrine_spent", 1.61f, single = true),
  // Session 28: the woods (drawn at a size set by each trunk's radius) and Oakhaven's buildings.
  TREE_OAK("sprite_tree_oak", 1f, single = true),
  TREE_PINE("sprite_tree_pine", 1f, single = true),
  TREE_AUTUMN("sprite_tree_autumn", 1f, single = true),
  BUSH_BERRY("sprite_bush_berry", 1f, single = true),
  VILLAGE_COTTAGE("sprite_village_cottage", 2.3f, single = true),
  VILLAGE_SMITHY("sprite_village_smithy", 2.2f, single = true),
  VILLAGE_STALL("sprite_village_stall", 2.25f, single = true),
  VILLAGE_WELL("sprite_village_well", 1.7f, single = true),
  SMITHY_ANVIL("sprite_smithy_anvil", 0.92f, single = true),
  SMITHY_FURNACE("sprite_smithy_furnace", 1.9f, single = true),
  // Session 32: standing stonework, the Foundry's columns and the fire braziers. The ruin's pixels keep the whole pillar's scale.
  PILLAR_ABBEY("sprite_pillar_abbey", 2.5f, single = true),
  PILLAR_RUINED("sprite_pillar_ruined", 1.85f, single = true),
  PILLAR_FOUNDRY("sprite_pillar_foundry", 2.55f, single = true),
  BRAZIER("sprite_brazier", 1.3f, single = true),
  // Session 40: ground hazards seen from above, drawn flat and sized by width (HazardArt.drawDecal), never by height.
  POOL_MOLTEN("sprite_pool_molten", 1f, single = true),
  GRATE_EMBER("sprite_grate_ember", 1f, single = true),
  POOL_BLIGHT("sprite_pool_blight", 1f, single = true),
  POOL_VOID("sprite_pool_void", 1f, single = true),
  // Session 41: the Trial traps (raw_sprites/trial_traps.png): the spike grate's three states and the Guillotine Cleaver's blade.
  // The grates lie flat and are stretched over their square (drawDecalRect); the blade hangs on its chains over its slot.
  TRAP_SPIKES_RETRACTED("sprite_trap_spikes_retracted", 1f, single = true),
  TRAP_SPIKES_WARN("sprite_trap_spikes_warn", 1f, single = true),
  TRAP_SPIKES_EXTENDED("sprite_trap_spikes_extended", 1f, single = true),
  TRAP_CLEAVER("sprite_trap_cleaver", 1f, single = true),
  // Session 33: the hedgerows (HedgePart), all at one scale of about 60 sheet px a tile; the round bush is drawn finer.
  HEDGE_H("sprite_hedge_h", 1.2f, single = true),
  HEDGE_V("sprite_hedge_v", 2.05f, single = true),
  HEDGE_DIAG_A("sprite_hedge_diag_a", 1.52f, single = true),
  HEDGE_DIAG_B("sprite_hedge_diag_b", 1.7f, single = true),
  HEDGE_BUSH("sprite_hedge_bush", 1.27f, single = true),
  HEDGE_BLIGHT("sprite_hedge_blight", 1.23f, single = true),
  HEDGE_POST("sprite_hedge_post", 1.34f, single = true),
  HEDGE_POST_ANGLED("sprite_hedge_post_angled", 1.46f, single = true),
  // Session 31: the palisade (heights: PalisadePart).
  PALISADE_H("sprite_palisade_h", 1.55f, single = true),
  PALISADE_V("sprite_palisade_v", 2.45f, single = true),
  PALISADE_TOWER("sprite_palisade_tower", 3.4f, single = true),
  PALISADE_GATE_N("sprite_palisade_gate_n", 3.87f, single = true),
  PALISADE_GATE_E("sprite_palisade_gate_e", 4.85f, single = true),
  // Session 45: Act II's cavern folk, creatures and props (raw_sprites/act2_cavern_creatures.png and act2_cavern_props.png).
  LAMPLIGHTER("sprite_npc_lamplighter", 1.55f, single = true),
  CAVE_NEWT("sprite_enemy_cave_newt", 1.45f, single = true),
  CRYSTAL_BEETLE("sprite_enemy_crystal_beetle", 1.25f, single = true),
  SPORE_BAT("sprite_enemy_spore_bat", 1.2f, single = true),
  GLOW_MUSHROOMS("sprite_prop_glow_mushrooms", 1.7f, single = true),
  CRYSTAL_SPIRE("sprite_prop_crystal_spire", 2.1f, single = true),
  MINE_CART("sprite_prop_mine_cart", 1.5f, single = true),
  BLIGHT_GEODE("sprite_prop_blight_geode", 1.7f, single = true),
  // Session 49: the chained portcullis, and Act II's finale (raw_sprites/sealed_gate.png and act2_finale_boss.png).
  SEALED_GATE("sprite_prop_sealed_gate", 1.5f, single = true),
  VESPERA("sprite_boss_vespera", 3.3f, single = true),
  /** Session 52: her two action poses ([com.example.froddom.engine.VesperaPose]), sized so that her crown and coils keep the idle pose's size. */
  VESPERA_CAST("sprite_boss_vespera_cast", 3.75f, single = true),
  VESPERA_LUNGE("sprite_boss_vespera_lunge", 2.8f, single = true),
  VOID_TENDRIL("sprite_prop_void_tendril", 2.4f, single = true),
  SLUICE_VALVE("sprite_prop_sluice_valve", 1.7f, single = true),
  /** Session 51: the same valve once turned, its wheel drawn at the shut one's size. */
  SLUICE_VALVE_OPEN("sprite_prop_sluice_valve_open", 2.1f, single = true),
  CRYSTAL_SALAMANDER("sprite_enemy_crystal_salamander", 1.8f, single = true),
  // Session 50: the mine workings in the caverns' north walls (raw_sprites/cavern_wall_props.png; heights: WallPropKind).
  BOARDED_SHAFT("sprite_prop_boarded_shaft", 2.3f, single = true),
  WALL_BRACE("sprite_prop_wall_brace", 2.35f, single = true),
  /** Session 79: the lantern niche of every dungeon wall, seen straight on (it was an angled one). */
  WALL_LANTERN("sprite_prop_wall_lantern_front", 1.9f, single = true),
  PICKAXE_RUBBLE("sprite_prop_pickaxe_rubble", 1.02f, single = true),
  // Session 52: the Petrified Root-Vaults (raw_sprites/petrified_root_vaults.png).
  AMBER_CHRYSALIS("sprite_prop_amber_chrysalis", 2.2f, single = true),
  BROODGUARD("sprite_enemy_broodguard", 2.0f, single = true),
  SPORE_STALKER("sprite_enemy_spore_stalker", 1.6f, single = true),
  PETRIFIED_ARCH("sprite_prop_petrified_arch", 3.1f, single = true),
  // Session 54: the four Crown-Rune jewels (raw_sprites/crown_runes.png), icons drawn by drawRune, never standing in the world.
  RUNE_CRIMSON_VALOR("sprite_rune_crimson_valor", 0.6f, single = true),
  RUNE_EMERALD_GALE("sprite_rune_emerald_gale", 0.6f, single = true),
  RUNE_SAPPHIRE_LANTERN("sprite_rune_sapphire_lantern", 0.6f, single = true),
  RUNE_AMETHYST_VOID("sprite_rune_amethyst_void", 0.6f, single = true),
  // Session 56: the Rift Crests of Tiers 5-8 and the six chase Uniques, icons as well.
  CREST_TIER5("sprite_crest_tier5", 0.6f, single = true),
  CREST_TIER6("sprite_crest_tier6", 0.6f, single = true),
  CREST_TIER7("sprite_crest_tier7", 0.6f, single = true),
  CREST_TIER8("sprite_crest_tier8", 0.6f, single = true),
  // Sessions 65 and 66: Tiers 9-12, hand-inked too (sheet_rift_crests_9_12.png).
  CREST_TIER9("sprite_crest_tier9", 0.6f, single = true),
  CREST_TIER10("sprite_crest_tier10", 0.6f, single = true),
  CREST_TIER11("sprite_crest_tier11", 0.6f, single = true),
  CREST_TIER12("sprite_crest_tier12", 0.6f, single = true),
  // Session 69: Tiers 13-15, recut in star-silver from the three above (stand-ins: slice_sprites.py's RECOLOURS).
  CREST_TIER13("sprite_crest_tier13", 0.6f, single = true),
  CREST_TIER14("sprite_crest_tier14", 0.6f, single = true),
  CREST_TIER15("sprite_crest_tier15", 0.6f, single = true),
  UNIQUE_GEODE_MAUL("sprite_unique_geode_maul", 0.6f, single = true),
  UNIQUE_VENOM_STAFF("sprite_unique_venom_staff", 0.6f, single = true),
  UNIQUE_CHITIN_AEGIS("sprite_unique_chitin_aegis", 0.6f, single = true),
  UNIQUE_STRIDER_BOOTS("sprite_unique_strider_boots", 0.6f, single = true),
  UNIQUE_SUN_LANTERN("sprite_unique_sun_lantern", 0.6f, single = true),
  UNIQUE_CROWN_SIGNET("sprite_unique_crown_signet", 0.6f, single = true),
  // Session 67: the pinnacle Uniques (tools/make_pinnacle_icons.py).
  UNIQUE_DAYBREAK_STAFF("sprite_unique_daybreak_staff", 0.6f, single = true),
  UNIQUE_MIDNIGHT_ESCAPEMENT("sprite_unique_midnight_escapement", 0.6f, single = true),
  UNIQUE_DAWNPLATE("sprite_unique_dawnplate", 0.6f, single = true),
  UNIQUE_ASTRAL_CROWN("sprite_unique_astral_crown", 0.6f, single = true),
  // Session 60: Act III's garrison and beacon (raw_sprites/act3_spire_enemies.png), then the track traps, banner and lift (act3_track_props.png), sized in SpireArt.
  SUN_FALCONER("sprite_enemy_sun_falconer", 1.75f, single = true),
  BELL_WARDEN("sprite_enemy_bell_warden", 2.1f, single = true),
  HIGHREACH_CROSSBOW("sprite_enemy_highreach_crossbow", 1.6f, single = true),
  SUNSTONE_BEACON("sprite_prop_sunstone_beacon", 2.9f, single = true),
  /** Session 79: Krag's runed blades. */
  DWARVEN_SAWBLADE("sprite_trap_dwarven_sawblade", 1f, single = true),
  GEODE_WHEEL("sprite_trap_geode_wheel", 1f, single = true),
  SUN_PENDULUM("sprite_trap_sun_pendulum", 1f, single = true),
  /** Session 108: the pendulums' blade, face on and at a slant; of the sprite above only the bracket and the chain are still used. */
  PENDULUM_SIDE("pendulum_blade_side", 1f, single = true),
  PENDULUM_DEPTH("pendulum_depth_bottom", 1f, single = true),
  /** Session 88: the archways the pendulums hang from (tools/make_sun_archway.py). */
  SUN_LINTEL("sprite_prop_sun_lintel", 1f, single = true),
  SUN_POST("sprite_prop_sun_post", 2.8f, single = true),
  SUN_BEAM("sprite_prop_sun_beam", 1f, single = true),
  SUN_BANNER("sprite_prop_sun_banner", 1f, single = true),
  SUNSTONE_LIFT("sprite_prop_sunstone_lift", 1f, single = true),
  // Session 61: the Belfry's bells (off the Bell-Warden's hammer), sized in SpireArt.
  CHIME_BELL("sprite_prop_chime_bell", 1f, single = true),
  /**
   * Session 66: Archon Solarius's four poses ([SolariusPose]) and his Sentinels' two. A sheet's cells share one scale, so each height here is its frame's
   * bodyHeight times the same factor: he never grows or shrinks as he changes pose (Session66Test).
   */
  ARCHON_SOLARIUS("sprite_boss_solarius", 2.35f, single = true),
  SOLARIUS_SWEEP("sprite_boss_solarius_sweep", 2.267f, single = true),
  SOLARIUS_CHANNEL("sprite_boss_solarius_channel", 2.433f, single = true),
  SOLARIUS_PHASE_TWO("sprite_boss_solarius_phase2", 2.333f, single = true),
  CLOCKWORK_SENTINEL("sprite_enemy_clockwork_sentinel", 2.1f, single = true),
  SENTINEL_STRIKE("sprite_enemy_clockwork_sentinel_strike", 1.715f, single = true),
  /** Session 68: Krag's four poses ([KragPose]) and Corvus's ([CorvusPose]), sized like the Archon's (Session68Test). */
  KRAG("sprite_boss_krag", 2.3f, single = true),
  KRAG_SLAM("sprite_boss_krag_slam", 2.418f, single = true),
  KRAG_CHARGE("sprite_boss_krag_charge", 2.035f, single = true),
  KRAG_ENRAGED("sprite_boss_krag_phase2", 2.615f, single = true),
  CORVUS("sprite_boss_corvus", 1.9f, single = true),
  CORVUS_DASH("sprite_boss_corvus_dash", 1.481f, single = true),
  CORVUS_TOLL("sprite_boss_corvus_toll", 2.237f, single = true),
  CORVUS_SHADOW_FLOCK("sprite_boss_corvus_phase2", 2.095f, single = true),
  /** Session 69: Star-Seer Aelira's four poses ([AeliraPose], sheet_aelira.png), sized likewise (Session69Test). */
  AELIRA("sprite_boss_aelira", 2.499f, single = true),
  AELIRA_SWEEP("sprite_boss_aelira_sweep", 2.168f, single = true),
  AELIRA_CHANNEL("sprite_boss_aelira_channel", 2.414f, single = true),
  AELIRA_AWAKENED("sprite_boss_aelira_phase2", 2.448f, single = true),
  /** Session 70: Lord Malakor's four ([MalakorPose], sheet_malakor.png), likewise (Session70Test). */
  MALAKOR("sprite_boss_malakor", 2.6f, single = true),
  MALAKOR_CLEAVE("sprite_boss_malakor_cleave", 2.312f, single = true),
  MALAKOR_CHANNEL("sprite_boss_malakor_channel", 2.767f, single = true),
  MALAKOR_SHATTERED("sprite_boss_malakor_phase2", 2.786f, single = true),
  /** Session 71: Celestial Sovereign Aurelion's four ([AurelionPose], sheet_act4_finale_boss.png), likewise (Session71Test). */
  AURELION("sprite_boss_aurelion", 2.75f, single = true),
  AURELION_LANCE("sprite_boss_aurelion_star_lance", 2.713f, single = true),
  AURELION_NOVA("sprite_boss_aurelion_nova", 2.954f, single = true),
  AURELION_PHASE_TWO("sprite_boss_aurelion_phase2", 2.889f, single = true),
  /** Session 69: Act IV's creatures (Session 70: in their own art, sheet_act4_enemies.png; the Stargazer's height is its staff's). */
  STARFALL_STARGAZER("sprite_enemy_starfall_stargazer", 1.95f, single = true),
  ASTRAL_GOLEM("sprite_enemy_astral_golem", 2.15f, single = true),
  OWL_KNIGHT("sprite_enemy_owl_knight", 1.75f, single = true),
  /** Its astronomer and furnishings (Session 71: in their own art, sheet_act4_npc_props.png). */
  ASTRONOMER("sprite_npc_astronomer", 1.55f, single = true),
  STAR_CRYSTAL("sprite_prop_star_crystal", 2.1f, single = true),
  STAR_BANNER("sprite_prop_star_banner", 1f, single = true),
  STARLIGHT_LIFT("sprite_prop_starlight_lift", 1f, single = true),
  /** Session 80: the five minibosses' four poses each (MinibossPoses.kt), every sheet at one scale (Session80Test). A height takes in what is held aloft. */
  VESPER("sprite_miniboss_vesper", 1.95f, single = true),
  VESPER_SWEEP("sprite_miniboss_vesper_attack", 1.446f, single = true),
  VESPER_LANTERN("sprite_miniboss_vesper_cast", 1.69f, single = true),
  VESPER_UNHOODED("sprite_miniboss_vesper_phase2", 1.92f, single = true),
  HRUNGAR("sprite_miniboss_hrungar", 2.15f, single = true),
  HRUNGAR_SLAM("sprite_miniboss_hrungar_attack", 2.04f, single = true),
  HRUNGAR_LIFT("sprite_miniboss_hrungar_cast", 2.32f, single = true),
  HRUNGAR_MOLTEN("sprite_miniboss_hrungar_phase2", 2.209f, single = true),
  GORRATH("sprite_miniboss_gorrath", 2.3f, single = true),
  GORRATH_SHIELD_SLAM("sprite_miniboss_gorrath_attack", 2.182f, single = true),
  GORRATH_AXE_RAISED("sprite_miniboss_gorrath_cast", 2.436f, single = true),
  GORRATH_UNSEALED("sprite_miniboss_gorrath_phase2", 2.245f, single = true),
  AUREK("sprite_miniboss_aurek", 2.45f, single = true),
  AUREK_SWING("sprite_miniboss_aurek_attack", 1.854f, single = true),
  AUREK_LIFT("sprite_miniboss_aurek_cast", 2.543f, single = true),
  AUREK_UNWOUND("sprite_miniboss_aurek_phase2", 1.984f, single = true),
  YSOLDE("sprite_miniboss_ysolde", 1.95f, single = true),
  YSOLDE_TWIN_CUT("sprite_miniboss_ysolde_attack", 1.866f, single = true),
  YSOLDE_FALCON_CALL("sprite_miniboss_ysolde_cast", 2.042f, single = true),
  YSOLDE_SUNLIT("sprite_miniboss_ysolde_phase2", 1.973f, single = true),
  // Session 99: the six Vision Guardians, each pose at the height that keeps its body one size (measured on the sheet), and their realms' creatures.
  GUARDIAN_BRAMBLEHEART("sprite_guardian_brambleheart", 2.15f, single = true),
  GUARDIAN_BRAMBLEHEART_ATTACK("sprite_guardian_brambleheart_attack", 1.971f, single = true),
  GUARDIAN_BRAMBLEHEART_SLAM("sprite_guardian_brambleheart_slam", 2.104f, single = true),
  GUARDIAN_BRAMBLEHEART_HURT("sprite_guardian_brambleheart_hurt", 2.069f, single = true),
  GUARDIAN_THALASSOR("sprite_guardian_thalassor", 1.75f, single = true),
  GUARDIAN_THALASSOR_ATTACK("sprite_guardian_thalassor_attack", 1.944f, single = true),
  GUARDIAN_THALASSOR_SLAM("sprite_guardian_thalassor_slam", 1.903f, single = true),
  GUARDIAN_THALASSOR_HURT("sprite_guardian_thalassor_hurt", 1.75f, single = true),
  GUARDIAN_MYCELIA("sprite_guardian_mycelia", 1.75f, single = true),
  GUARDIAN_MYCELIA_ATTACK("sprite_guardian_mycelia_attack", 1.96f, single = true),
  GUARDIAN_MYCELIA_SLAM("sprite_guardian_mycelia_slam", 1.948f, single = true),
  GUARDIAN_MYCELIA_HURT("sprite_guardian_mycelia_hurt", 1.812f, single = true),
  GUARDIAN_VESPER_IX("sprite_guardian_vesper_ix", 2.1f, single = true),
  GUARDIAN_VESPER_IX_ATTACK("sprite_guardian_vesper_ix_attack", 2.187f, single = true),
  GUARDIAN_VESPER_IX_SLAM("sprite_guardian_vesper_ix_slam", 2.06f, single = true),
  GUARDIAN_VESPER_IX_HURT("sprite_guardian_vesper_ix_hurt", 2.181f, single = true),
  GUARDIAN_PYRRHUS("sprite_guardian_pyrrhus", 2.15f, single = true),
  GUARDIAN_PYRRHUS_ATTACK("sprite_guardian_pyrrhus_attack", 1.871f, single = true),
  GUARDIAN_PYRRHUS_SLAM("sprite_guardian_pyrrhus_slam", 2.167f, single = true),
  GUARDIAN_PYRRHUS_HURT("sprite_guardian_pyrrhus_hurt", 1.779f, single = true),
  GUARDIAN_NYX_VAEL("sprite_guardian_nyx_vael", 2.1f, single = true),
  GUARDIAN_NYX_VAEL_ATTACK("sprite_guardian_nyx_vael_attack", 2.298f, single = true),
  GUARDIAN_NYX_VAEL_SLAM("sprite_guardian_nyx_vael_slam", 2.057f, single = true),
  GUARDIAN_NYX_VAEL_HURT("sprite_guardian_nyx_vael_hurt", 2.106f, single = true),
  REALM_BRIAR_WOLF("sprite_realm_briar_wolf", 1.3f, single = true),
  REALM_THORN_SPRITE("sprite_realm_thorn_sprite", 1.5f, single = true),
  REALM_BRIAR_HEDGE_KNIGHT("sprite_realm_briar_hedge_knight", 1.75f, single = true),
  REALM_SAPLING_TREANT("sprite_realm_sapling_treant", 2.2f, single = true),
  REALM_BARNACLE_CORSAIR("sprite_realm_barnacle_corsair", 1.7f, single = true),
  REALM_SALT_WRAITH("sprite_realm_salt_wraith", 1.65f, single = true),
  REALM_ANCHOR_BRUTE("sprite_realm_anchor_brute", 2.05f, single = true),
  REALM_TIDE_GUNNER("sprite_realm_tide_gunner", 1.65f, single = true),
  REALM_CHITIN_SCARAB("sprite_realm_chitin_scarab", 1.15f, single = true),
  REALM_SPORE_WEAVER("sprite_realm_spore_weaver", 1.6f, single = true),
  REALM_ROOT_CRAWLER("sprite_realm_root_crawler", 1.2f, single = true),
  REALM_CAVERN_GOLEM("sprite_realm_cavern_golem", 2.1f, single = true),
  REALM_CLOCKWORK_HOUND("sprite_realm_clockwork_hound", 1.4f, single = true),
  REALM_RUNE_AUTOMATON("sprite_realm_rune_automaton", 1.7f, single = true),
  REALM_GEAR_SENTINEL("sprite_realm_gear_sentinel", 1.85f, single = true),
  REALM_STEAM_JUGGERNAUT("sprite_realm_steam_juggernaut", 2.15f, single = true),
  REALM_SUN_ACOLYTE("sprite_realm_sun_acolyte", 1.65f, single = true),
  REALM_EMBER_DRAKE("sprite_realm_ember_drake", 1.6f, single = true),
  REALM_DAWN_BLADE("sprite_realm_dawn_blade", 1.75f, single = true),
  REALM_SUN_CONSTRUCT("sprite_realm_sun_construct", 2.2f, single = true),
  REALM_VOID_STALKER("sprite_realm_void_stalker", 1.25f, single = true),
  REALM_STAR_WRAITH("sprite_realm_star_wraith", 1.65f, single = true),
  REALM_ECLIPSED_KNIGHT("sprite_realm_eclipsed_knight", 1.8f, single = true),
  REALM_ASTRAL_TITAN("sprite_realm_astral_titan", 2.15f, single = true),
  // Session 103: the Celestial Apex: its Vanguard, and Aetherion's four poses, each as tall as keeps him one size.
  APEX_SERAPH_HOUND("sprite_apex_seraph_hound", 1.5f, single = true),
  APEX_STAR_WEAVER("sprite_apex_star_weaver", 1.8f, single = true),
  APEX_SUN_WARDEN("sprite_apex_sun_warden", 2.1f, single = true),
  APEX_ECLIPSE_HERALD("sprite_apex_eclipse_herald", 1.85f, single = true),
  AETHERION("sprite_boss_aetherion", 2.6f, single = true),
  AETHERION_BEAM("sprite_boss_aetherion_beam", 2.626f, single = true),
  AETHERION_SLAM("sprite_boss_aetherion_slam", 2.48f, single = true),
  AETHERION_ECLIPSED("sprite_boss_aetherion_eclipsed", 2.541f, single = true),
  ;

  fun frameName(pose: SpritePose): String = if (single) base else when (pose) {
    SpritePose.IDLE -> "${base}_idle"
    SpritePose.ACTION -> "${base}_action"
    // Session 21: only 4-frame sheets have these; a 2-frame sprite shows its action frame instead.
    SpritePose.RUN -> if (hasRunAndHurt) "${base}_run" else "${base}_action"
    SpritePose.HURT -> if (hasRunAndHurt) "${base}_hurt" else "${base}_idle"
  }

  companion object {
    fun of(c: HeroClass): SpriteId = when (c) {
      HeroClass.PALADIN -> CAT_PALADIN
      HeroClass.WARLOCK -> MOLE_WARLOCK
      HeroClass.TEDDY_GUARDIAN -> TEDDY_GUARDIAN
      HeroClass.WEASEL_SKIRMISHER -> WEASEL_SKIRMISHER
    }

    /** Session 54: each Crown-Rune's jewel. */
    /** Session 56: a Rift Crest's icon by its tier. */
    fun crest(tier: Int): SpriteId = when {
      tier <= 5 -> CREST_TIER5
      tier == 6 -> CREST_TIER6
      tier == 7 -> CREST_TIER7
      tier == 8 -> CREST_TIER8
      tier == 9 -> CREST_TIER9
      tier == 10 -> CREST_TIER10
      tier == 11 -> CREST_TIER11
      tier == 12 -> CREST_TIER12
      tier == 13 -> CREST_TIER13
      tier == 14 -> CREST_TIER14
      else -> CREST_TIER15
    }
    fun unique(u: ChaseUnique): SpriteId = when (u) {
      ChaseUnique.GEODE_BREAKER_MAUL -> UNIQUE_GEODE_MAUL
      ChaseUnique.VENOM_SPIRE_STAFF -> UNIQUE_VENOM_STAFF
      ChaseUnique.CHITIN_AEGIS -> UNIQUE_CHITIN_AEGIS
      ChaseUnique.STRIDER_BOOTS -> UNIQUE_STRIDER_BOOTS
      ChaseUnique.SUN_LANTERN -> UNIQUE_SUN_LANTERN
      ChaseUnique.CROWN_SIGNET -> UNIQUE_CROWN_SIGNET
      ChaseUnique.DAYBREAK_STAFF -> UNIQUE_DAYBREAK_STAFF
      ChaseUnique.MIDNIGHT_ESCAPEMENT -> UNIQUE_MIDNIGHT_ESCAPEMENT
      ChaseUnique.DAWNPLATE -> UNIQUE_DAWNPLATE
      ChaseUnique.ASTRAL_CROWN -> UNIQUE_ASTRAL_CROWN
    }
    fun rune(r: CrownRune): SpriteId = when (r) {
      CrownRune.CRIMSON_VALOR -> RUNE_CRIMSON_VALOR
      CrownRune.EMERALD_GALE -> RUNE_EMERALD_GALE
      CrownRune.SAPPHIRE_LANTERN -> RUNE_SAPPHIRE_LANTERN
      CrownRune.AMETHYST_VOID -> RUNE_AMETHYST_VOID
    }

    /** Session 27: each Combat Shrine's gem: cyan for Haste, crimson for Smiting, emerald for Fortune; grey once spent. */
    fun shrine(k: ShrineKind, active: Boolean): SpriteId = if (!active) SHRINE_SPENT else when (k) {
      ShrineKind.HASTE -> SHRINE_HASTE
      ShrineKind.SMITING -> SHRINE_POWER
      ShrineKind.FORTUNE -> SHRINE_RENEWAL
    }

    /** Session 51: a Sluice-Valve, shut or [turned] (which is saved with the hero, so a loaded game shows it right away). */
    fun valve(turned: Boolean): SpriteId = if (turned) SLUICE_VALVE_OPEN else SLUICE_VALVE

    /** Session 52: Matriarch Vespera at rest, casting, or lunging. */
    fun vespera(pose: VesperaPose): SpriteId = when (pose) {
      VesperaPose.IDLE -> VESPERA
      VesperaPose.CAST -> VESPERA_CAST
      VesperaPose.LUNGE -> VESPERA_LUNGE
    }

    /** Session 99: one of the six Vision Guardians, standing, at either of its attacks, or badly hurt. */
    private fun realmGuardian(p: GuardianPose): SpriteId = when (p.boss) {
      EnemyType.BRAMBLEHEART -> when (p.stance) { GuardianStance.IDLE -> GUARDIAN_BRAMBLEHEART; GuardianStance.ATTACK -> GUARDIAN_BRAMBLEHEART_ATTACK; GuardianStance.SLAM -> GUARDIAN_BRAMBLEHEART_SLAM; GuardianStance.HURT -> GUARDIAN_BRAMBLEHEART_HURT }
      EnemyType.THALASSOR -> when (p.stance) { GuardianStance.IDLE -> GUARDIAN_THALASSOR; GuardianStance.ATTACK -> GUARDIAN_THALASSOR_ATTACK; GuardianStance.SLAM -> GUARDIAN_THALASSOR_SLAM; GuardianStance.HURT -> GUARDIAN_THALASSOR_HURT }
      EnemyType.MYCELIA -> when (p.stance) { GuardianStance.IDLE -> GUARDIAN_MYCELIA; GuardianStance.ATTACK -> GUARDIAN_MYCELIA_ATTACK; GuardianStance.SLAM -> GUARDIAN_MYCELIA_SLAM; GuardianStance.HURT -> GUARDIAN_MYCELIA_HURT }
      EnemyType.VESPER_IX -> when (p.stance) { GuardianStance.IDLE -> GUARDIAN_VESPER_IX; GuardianStance.ATTACK -> GUARDIAN_VESPER_IX_ATTACK; GuardianStance.SLAM -> GUARDIAN_VESPER_IX_SLAM; GuardianStance.HURT -> GUARDIAN_VESPER_IX_HURT }
      EnemyType.PYRRHUS -> when (p.stance) { GuardianStance.IDLE -> GUARDIAN_PYRRHUS; GuardianStance.ATTACK -> GUARDIAN_PYRRHUS_ATTACK; GuardianStance.SLAM -> GUARDIAN_PYRRHUS_SLAM; GuardianStance.HURT -> GUARDIAN_PYRRHUS_HURT }
      EnemyType.NYX_VAEL -> when (p.stance) { GuardianStance.IDLE -> GUARDIAN_NYX_VAEL; GuardianStance.ATTACK -> GUARDIAN_NYX_VAEL_ATTACK; GuardianStance.SLAM -> GUARDIAN_NYX_VAEL_SLAM; GuardianStance.HURT -> GUARDIAN_NYX_VAEL_HURT }
      else -> error("${p.boss} is no realm's Guardian")
    }

    /** Session 68: the sprite of a many-posed boss's [pose]. */
    fun boss(pose: BossPose): SpriteId = when (pose) {
      is GuardianPose -> realmGuardian(pose)
      is ApexPose -> when (pose) { ApexPose.IDLE -> AETHERION; ApexPose.BEAM -> AETHERION_BEAM; ApexPose.SLAM -> AETHERION_SLAM; ApexPose.ECLIPSED -> AETHERION_ECLIPSED }
      is SolariusPose -> solarius(pose)
      is KragPose -> when (pose) {
        KragPose.IDLE -> KRAG
        KragPose.SLAM -> KRAG_SLAM
        KragPose.CHARGE -> KRAG_CHARGE
        KragPose.ENRAGED -> KRAG_ENRAGED
      }
      is CorvusPose -> when (pose) {
        CorvusPose.IDLE -> CORVUS
        CorvusPose.DASH -> CORVUS_DASH
        CorvusPose.TOLL -> CORVUS_TOLL
        CorvusPose.SHADOW_FLOCK -> CORVUS_SHADOW_FLOCK
      }
      is AeliraPose -> when (pose) {
        AeliraPose.IDLE -> AELIRA
        AeliraPose.SWEEP -> AELIRA_SWEEP
        AeliraPose.CHANNEL -> AELIRA_CHANNEL
        AeliraPose.AWAKENED -> AELIRA_AWAKENED
      }
      is MalakorPose -> when (pose) {
        MalakorPose.IDLE -> MALAKOR
        MalakorPose.CLEAVE -> MALAKOR_CLEAVE
        MalakorPose.CHANNEL -> MALAKOR_CHANNEL
        MalakorPose.SHATTERED -> MALAKOR_SHATTERED
      }
      is AurelionPose -> when (pose) {
        AurelionPose.IDLE -> AURELION
        AurelionPose.STAR_LANCE -> AURELION_LANCE
        AurelionPose.NOVA -> AURELION_NOVA
        AurelionPose.PHASE_TWO -> AURELION_PHASE_TWO
      }
      is VesperPose -> when (pose) {
        VesperPose.IDLE -> VESPER
        VesperPose.SWEEP -> VESPER_SWEEP
        VesperPose.LANTERN -> VESPER_LANTERN
        VesperPose.UNHOODED -> VESPER_UNHOODED
      }
      is HrungarPose -> when (pose) {
        HrungarPose.IDLE -> HRUNGAR
        HrungarPose.SLAM -> HRUNGAR_SLAM
        HrungarPose.LIFT -> HRUNGAR_LIFT
        HrungarPose.MOLTEN -> HRUNGAR_MOLTEN
      }
      is GorrathPose -> when (pose) {
        GorrathPose.IDLE -> GORRATH
        GorrathPose.SHIELD_SLAM -> GORRATH_SHIELD_SLAM
        GorrathPose.AXE_RAISED -> GORRATH_AXE_RAISED
        GorrathPose.UNSEALED -> GORRATH_UNSEALED
      }
      is AurekPose -> when (pose) {
        AurekPose.IDLE -> AUREK
        AurekPose.SWING -> AUREK_SWING
        AurekPose.LIFT -> AUREK_LIFT
        AurekPose.UNWOUND -> AUREK_UNWOUND
      }
      is YsoldePose -> when (pose) {
        YsoldePose.IDLE -> YSOLDE
        YsoldePose.TWIN_CUT -> YSOLDE_TWIN_CUT
        YsoldePose.FALCON_CALL -> YSOLDE_FALCON_CALL
        YsoldePose.SUNLIT -> YSOLDE_SUNLIT
      }
    }

    /** Session 66: Archon Solarius at rest, sweeping, channelling his lances and Sun-Ring, or burning in his second phase. */
    fun solarius(pose: SolariusPose): SpriteId = when (pose) {
      SolariusPose.IDLE -> ARCHON_SOLARIUS
      SolariusPose.SWEEP -> SOLARIUS_SWEEP
      SolariusPose.CHANNEL -> SOLARIUS_CHANNEL
      SolariusPose.PHASE_TWO -> SOLARIUS_PHASE_TWO
    }

    fun of(k: NpcKind): SpriteId? = when (k) {
      NpcKind.ELDER -> ELDER_ALDOUS
      NpcKind.QUARTERMASTER -> QUARTERMASTER_BRAMWELL
      NpcKind.BLACKSMITH -> GARRICK
      NpcKind.PIP, NpcKind.JUNIPER -> LAMPLIGHTER // Session 60: cousins (Juniper in a warmer coat)
      NpcKind.ASTRONOMER -> ASTRONOMER
      else -> null
    }

    /** Session 8: the hand-inked props (their two frames are states, not an animation). Portals are drawn by drawStonePortal / drawVortexPortal. */
    fun prop(k: NpcKind): SpriteId? = when (k) {
      NpcKind.CAMPFIRE -> CAMPFIRE
      NpcKind.STASH, NpcKind.TREASURE_CHEST -> STASH_CHEST
      NpcKind.WAYSTONE -> WAYSTONE
      else -> null
    }
  }
}

/**
 * The hand-inked art a creature wears. Session 28: every creature art has its own sheet;
 * [hover] lifts a flier's dangling feet that many tiles off its shadow.
 */
class CreatureLook(val sprite: SpriteId, val hover: Float = 0f)

private const val SOLARIUS_HOVER = 0.18f

object CreatureArt {
  private val looks: Map<EnemyType, CreatureLook> = mapOf(
    EnemyType.BRIAR_RAT to CreatureLook(SpriteId.THORNRAT),
    EnemyType.BRIAR_TOAD to CreatureLook(SpriteId.SPITTOAD),
    EnemyType.BRIAR_BOAR to CreatureLook(SpriteId.BRISTLEBOAR),
    EnemyType.GRIMFANG to CreatureLook(SpriteId.GRIMFANG),
    EnemyType.ABBEY_RAT_KNIGHT to CreatureLook(SpriteId.RAT_KNIGHT),
    EnemyType.CANDLE_WRAITH to CreatureLook(SpriteId.CANDLE_WRAITH),
    EnemyType.STONE_GARGOYLE to CreatureLook(SpriteId.STONE_GARGOYLE),
    EnemyType.ABBOT_HOLLOWBONE to CreatureLook(SpriteId.ABBOT_HOLLOWBONE),
    EnemyType.CLOCKWORK_SAPPER to CreatureLook(SpriteId.RAT_SAPPER),
    EnemyType.CINDER_ELEMENTAL to CreatureLook(SpriteId.CINDER_ELEMENTAL),
    EnemyType.BRASS_AUTOMATON to CreatureLook(SpriteId.BRASS_AUTOMATON),
    EnemyType.FOREMAN_IRONWHISKER to CreatureLook(SpriteId.FOREMAN_IRONWHISKER),
    EnemyType.HEDGE_KNIGHT to CreatureLook(SpriteId.HEDGE_KNIGHT),
    EnemyType.OWL_MAGUS to CreatureLook(SpriteId.OWL_MAGUS, hover = 0.35f),
    EnemyType.DREAD_BADGER to CreatureLook(SpriteId.DREAD_BADGER),
    EnemyType.INQUISITOR_VANE to CreatureLook(SpriteId.INQUISITOR_VANE),
    // Session 34: the key-bearers no longer borrow their kin's art.
    EnemyType.THORNHIDE_WARDEN to CreatureLook(SpriteId.WARDEN_BRIAR),
    EnemyType.GRAVEKNELL_WARDEN to CreatureLook(SpriteId.WARDEN_ABBEY),
    EnemyType.COGSWORTH_WARDEN to CreatureLook(SpriteId.WARDEN_FOUNDRY),
    EnemyType.BRIARMAW_WARDEN to CreatureLook(SpriteId.WARDEN_HIGHROAD),
    EnemyType.GILDED_NIFFLER_MOLE to CreatureLook(SpriteId.WANDERER_MOLE),
    EnemyType.LUNAR_SILKMOTH to CreatureLook(SpriteId.WANDERER_MOTH, hover = 0.5f),
    EnemyType.CLOCKWORK_RELIC_SCARAB to CreatureLook(SpriteId.WANDERER_SCARAB),
    EnemyType.MOSS_STAG_BEETLE to CreatureLook(SpriteId.WANDERER_STAG),
    // Session 45: Act II, the geodes in their own crystal; Session 68: Krag in his own art.
    EnemyType.CAVE_NEWT to CreatureLook(SpriteId.CAVE_NEWT),
    EnemyType.CRYSTAL_BEETLE to CreatureLook(SpriteId.CRYSTAL_BEETLE),
    EnemyType.SPORE_BAT to CreatureLook(SpriteId.SPORE_BAT, hover = 0.55f),
    EnemyType.BLIGHT_GEODE to CreatureLook(SpriteId.BLIGHT_GEODE),
    EnemyType.KRAG to CreatureLook(SpriteId.KRAG),
    // Session 49: Act II's finale.
    EnemyType.CRYSTAL_SALAMANDER to CreatureLook(SpriteId.CRYSTAL_SALAMANDER),
    EnemyType.VOID_TENDRIL to CreatureLook(SpriteId.VOID_TENDRIL),
    EnemyType.VESPERA to CreatureLook(SpriteId.VESPERA),
    EnemyType.BROODGUARD to CreatureLook(SpriteId.BROODGUARD),
    EnemyType.SPORE_STALKER to CreatureLook(SpriteId.SPORE_STALKER),
    // Session 60: Act III's garrison.
    EnemyType.SUN_FALCONER to CreatureLook(SpriteId.SUN_FALCONER),
    EnemyType.HIGHREACH_CROSSBOW to CreatureLook(SpriteId.HIGHREACH_CROSSBOW),
    EnemyType.BELL_WARDEN to CreatureLook(SpriteId.BELL_WARDEN),
    // Session 80: the five minibosses, in their own art.
    EnemyType.GATEKEEPER_VESPER to CreatureLook(SpriteId.VESPER),
    EnemyType.LAST_SMELTER to CreatureLook(SpriteId.HRUNGAR),
    EnemyType.ROOT_WARDEN to CreatureLook(SpriteId.GORRATH),
    EnemyType.GATE_CAPTAIN to CreatureLook(SpriteId.AUREK),
    EnemyType.FALCON_MARSHAL to CreatureLook(SpriteId.YSOLDE),
    EnemyType.BELFRY_MASTER to CreatureLook(SpriteId.CORVUS), // Session 68: in his own art
    // Session 65: the Archon, hovering on his wings, and his Sentinels (Session 66: in their own art).
    EnemyType.ARCHON_SOLARIUS to CreatureLook(SpriteId.ARCHON_SOLARIUS, hover = SOLARIUS_HOVER),
    EnemyType.CLOCKWORK_SENTINEL to CreatureLook(SpriteId.CLOCKWORK_SENTINEL),
    EnemyType.AMBER_CHRYSALIS to CreatureLook(SpriteId.AMBER_CHRYSALIS),
    // Session 69: the Starfall Sanctum.
    EnemyType.STARFALL_STARGAZER to CreatureLook(SpriteId.STARFALL_STARGAZER),
    EnemyType.VOID_OWL_KNIGHT to CreatureLook(SpriteId.OWL_KNIGHT),
    EnemyType.ASTRAL_GOLEM to CreatureLook(SpriteId.ASTRAL_GOLEM),
    EnemyType.STAR_SEER_AELIRA to CreatureLook(SpriteId.AELIRA),
    EnemyType.LORD_MALAKOR to CreatureLook(SpriteId.MALAKOR), // Session 70
    EnemyType.SOVEREIGN_AURELION to CreatureLook(SpriteId.AURELION), // Session 71
    // Session 99: the six Vision Realms.
    EnemyType.BRIAR_WOLF to CreatureLook(SpriteId.REALM_BRIAR_WOLF),
    EnemyType.THORN_SPRITE to CreatureLook(SpriteId.REALM_THORN_SPRITE, hover = 0.12f),
    EnemyType.GLADE_HEDGE_KNIGHT to CreatureLook(SpriteId.REALM_BRIAR_HEDGE_KNIGHT),
    EnemyType.SAPLING_TREANT to CreatureLook(SpriteId.REALM_SAPLING_TREANT),
    EnemyType.BARNACLE_CORSAIR to CreatureLook(SpriteId.REALM_BARNACLE_CORSAIR),
    EnemyType.SALT_WRAITH to CreatureLook(SpriteId.REALM_SALT_WRAITH, hover = 0.15f),
    EnemyType.ANCHOR_BRUTE to CreatureLook(SpriteId.REALM_ANCHOR_BRUTE),
    EnemyType.TIDE_GUNNER to CreatureLook(SpriteId.REALM_TIDE_GUNNER),
    EnemyType.CHITIN_SCARAB to CreatureLook(SpriteId.REALM_CHITIN_SCARAB),
    EnemyType.SPORE_WEAVER to CreatureLook(SpriteId.REALM_SPORE_WEAVER),
    EnemyType.ROOT_CRAWLER to CreatureLook(SpriteId.REALM_ROOT_CRAWLER),
    EnemyType.CAVERN_GOLEM to CreatureLook(SpriteId.REALM_CAVERN_GOLEM),
    EnemyType.CLOCKWORK_HOUND to CreatureLook(SpriteId.REALM_CLOCKWORK_HOUND),
    EnemyType.RUNE_AUTOMATON to CreatureLook(SpriteId.REALM_RUNE_AUTOMATON),
    EnemyType.GEAR_SENTINEL to CreatureLook(SpriteId.REALM_GEAR_SENTINEL),
    EnemyType.STEAM_JUGGERNAUT to CreatureLook(SpriteId.REALM_STEAM_JUGGERNAUT),
    EnemyType.SUN_ACOLYTE to CreatureLook(SpriteId.REALM_SUN_ACOLYTE),
    EnemyType.EMBER_DRAKE to CreatureLook(SpriteId.REALM_EMBER_DRAKE, hover = 0.2f),
    EnemyType.DAWN_BLADE to CreatureLook(SpriteId.REALM_DAWN_BLADE),
    EnemyType.RADIANT_CONSTRUCT to CreatureLook(SpriteId.REALM_SUN_CONSTRUCT),
    EnemyType.VOID_STALKER to CreatureLook(SpriteId.REALM_VOID_STALKER),
    EnemyType.STAR_WRAITH to CreatureLook(SpriteId.REALM_STAR_WRAITH, hover = 0.18f),
    EnemyType.ECLIPSED_KNIGHT to CreatureLook(SpriteId.REALM_ECLIPSED_KNIGHT),
    EnemyType.ASTRAL_TITAN to CreatureLook(SpriteId.REALM_ASTRAL_TITAN),
    EnemyType.BRAMBLEHEART to CreatureLook(SpriteId.GUARDIAN_BRAMBLEHEART),
    EnemyType.THALASSOR to CreatureLook(SpriteId.GUARDIAN_THALASSOR),
    EnemyType.MYCELIA to CreatureLook(SpriteId.GUARDIAN_MYCELIA),
    EnemyType.VESPER_IX to CreatureLook(SpriteId.GUARDIAN_VESPER_IX),
    EnemyType.PYRRHUS to CreatureLook(SpriteId.GUARDIAN_PYRRHUS),
    EnemyType.NYX_VAEL to CreatureLook(SpriteId.GUARDIAN_NYX_VAEL),
    // Session 103: the Celestial Apex.
    EnemyType.SERAPH_HOUND to CreatureLook(SpriteId.APEX_SERAPH_HOUND),
    EnemyType.ZENITH_WEAVER to CreatureLook(SpriteId.APEX_STAR_WEAVER, hover = 0.14f),
    EnemyType.SUN_WARDEN to CreatureLook(SpriteId.APEX_SUN_WARDEN),
    EnemyType.ECLIPSE_HERALD to CreatureLook(SpriteId.APEX_ECLIPSE_HERALD),
    EnemyType.AETHERION to CreatureLook(SpriteId.AETHERION),
  )
  private val vesperaLooks = VesperaPose.entries.map { CreatureLook(SpriteId.vespera(it)) }
  /** Session 66: the bosses that have their poses on a sheet (Session 68: Krag and Corvus too). */
  private val posedLooks: Map<BossPose, CreatureLook> =
    (SolariusPose.entries + KragPose.entries + CorvusPose.entries + AeliraPose.entries + MalakorPose.entries + AurelionPose.entries +
      VesperPose.entries + HrungarPose.entries + GorrathPose.entries + AurekPose.entries + YsoldePose.entries + GuardianPose.entries + ApexPose.entries).associateWith { CreatureLook(SpriteId.boss(it), hover = if (it is SolariusPose) SOLARIUS_HOVER else 0f) }
  private val SentinelStrike = CreatureLook(SpriteId.SENTINEL_STRIKE)

  /** The heavy smelter automaton: what a champion Brass Automaton (Magic or Named Rare) looks like. */
  private val SmelterGolem = CreatureLook(SpriteId.SMELTER_GOLEM)

  fun of(t: EnemyType, champion: Boolean = false): CreatureLook =
    if (champion && t == EnemyType.BRASS_AUTOMATON) SmelterGolem
    else looks[t] ?: looks[t.art] ?: error("$t has no art: give it an artOf or a look") // Session28Test covers every EnemyType

  /** Session 34: the Wing Warden whose look suits the Named Rares of [zone]'s creatures. */
  fun wardenOf(zone: Zone): EnemyType? = when (zone) {
    Zone.BRIAR_HOLLOW, Zone.ABBEY_CAUSEWAY -> EnemyType.THORNHIDE_WARDEN
    Zone.SUNKEN_CRYPTS -> EnemyType.GRAVEKNELL_WARDEN
    Zone.COPPERMILL_FOUNDRY -> EnemyType.COGSWORTH_WARDEN
    Zone.KINGS_HIGHROAD -> EnemyType.BRIARMAW_WARDEN
    else -> null
  }

  /**
   * What [e] looks like. Session 34: a Named Rare on the Abbey Causeway or in a Shattered Crown Rift wears the Warden's
   * look of its creatures' region. In the four quest regions that look is kept for the key-bearer itself.
   */
  fun of(e: Enemy): CreatureLook {
    if (e.type == EnemyType.VESPERA) return vesperaLooks[VesperaPose.of(e).ordinal]
    BossPose.of(e)?.let { return posedLooks.getValue(it) }
    if (e.type == EnemyType.CLOCKWORK_SENTINEL && sentinelStrikes(e)) return SentinelStrike
    val elite = e.isElite && !e.type.alwaysNamed && (e.rift || e.type.zone == Zone.ABBEY_CAUSEWAY)
    return of((if (elite) wardenOf(e.type.zone) else null) ?: e.type, e.isChampion)
  }
}

/**
 * Decoded sprite frames, loaded once off the main thread ([load]). Until they arrive (or if a drawable
 * is missing) every draw call reports false and the caller falls back to its vector art (creatures: a shade). [images] is
 * Compose state, so canvases and portraits redraw when the bank fills.
 */
object SpriteBank {
  val images: Map<String, ImageBitmap> get() = held ?: loadedImages
  private var loadedImages by mutableStateOf<Map<String, ImageBitmap>>(emptyMap())
  private var held: Map<String, ImageBitmap>? = null

  /** Session 112: [draw]s with the state read just once: a frame of the world asks for hundreds of pictures, and each asking of a Compose state has a price in a browser. */
  internal inline fun held(draw: () -> Unit) {
    held = loadedImages
    try { draw() } finally { held = null }
  }

  /** A sprite's frame as it is drawn: its picture, its measures and its idle body's height (which sets the scale). */
  internal class Posed(val image: ImageBitmap, val meta: SpriteFrameMeta, val idleBody: Int)

  private val posed = arrayOfNulls<Posed>(SpriteId.entries.size * SpritePose.entries.size)
  private var posedFrom: Map<String, ImageBitmap>? = null

  /** Session 112: [frameFor]'s picture, looked up by name once and then by number (a string's hash is worked out anew each time in JavaScript). */
  internal fun posed(id: SpriteId, pose: SpritePose): Posed? {
    val now = images
    if (now !== posedFrom) { posed.fill(null); posedFrom = now }
    val at = id.ordinal * SpritePose.entries.size + pose.ordinal
    posed[at]?.let { return it }
    val idle = SpriteManifest.frames[id.frameName(SpritePose.IDLE)] ?: return null
    val name = frameFor(id, pose, now.keys) ?: return null
    return Posed(now[name] ?: return null, SpriteManifest.frames[name] ?: return null, idle.bodyHeight).also { posed[at] = it }
  }

  /**
   * Session 24: decodes every frame from the shared Compose resources (`composeResources/drawable/<name>.webp`), the same
   * bytes on Android and on the web. Session 27: a frame that fails (one dropped request among the web's 71) is fetched
   * again, after a longer wait each time. Losing it for good used to leave the Abbot without his idle frame, flickering
   * between his action sprite and the vector art.
   */
  suspend fun load() {
    if (images.isNotEmpty()) return
    for (attempt in 0 until LOAD_ATTEMPTS) {
      val missing = SpriteManifest.frames.keys + GROUND - images.keys
      if (missing.isEmpty()) return
      if (attempt > 0) delay(500L shl (attempt - 1))
      // Session 28: several at a time, each batch shown as it lands, so a phone on a slow link sees the town fill in.
      for (batch in missing.chunked(LOAD_BATCH)) {
        val loaded = withContext(Dispatchers.Default) { batch.map { name -> async { decode(name)?.let { name to it } } }.awaitAll() }
        loadedImages = loadedImages + loaded.filterNotNull()
      }
    }
  }

  @OptIn(ExperimentalResourceApi::class)
  private suspend fun decode(name: String): ImageBitmap? =
    runCatching { Res.readBytes("drawable/$name.webp").decodeToImageBitmap() }.getOrNull()

  /** Session 74: the tileable ground textures (tools/make_ground_textures.py), which have no feet to stand on and so no manifest entry. */
  internal val GROUND = listOf("flags", "cobbles", "earth", "marble", "rock", "face_rough", "face_brick", "scatter", "wall_bricks", "grass", "meadow").map { "ground_$it" } + listOf("star_lens", "astrolabe_rings", "star_offerings", "apex_key", "apex_trophy", FISSURE_SHEET, FISSURE_VEIN)

  private const val LOAD_ATTEMPTS = 7
  private const val LOAD_BATCH = 12

  /** Session 27: the loaded frame nearest to [id]'s [pose]: its own, else the idle one, else any other of the same sprite. */
  fun frameFor(id: SpriteId, pose: SpritePose, loaded: Set<String> = images.keys): String? =
    id.frameName(pose).takeIf { it in loaded } ?: SpritePose.entries.firstNotNullOfOrNull { p -> id.frameName(p).takeIf { it in loaded } }

  fun has(id: SpriteId): Boolean = frameFor(id, SpritePose.IDLE) != null
}

/**
 * Draws [id] posed as [f] with its feet at [feet]. [unit] is screen px per world tile; [sizeMul] scales
 * the whole sprite (champions, portraits). Returns false, drawing nothing, if the frames aren't loaded.
 */
fun DrawScope.drawSprite(
  id: SpriteId, f: SpriteFrame, feet: Offset, unit: Float, sizeMul: Float = 1f, flashColor: Color = Color.White, alpha: Float = 1f,
  colorFilter: ColorFilter? = null, blendMode: BlendMode = BlendMode.SrcOver,
): Boolean {
  val posed = SpriteBank.posed(id, f.pose) ?: return false
  val img = posed.image
  val meta = posed.meta
  // Screen px per sheet px, fixed by the idle body so both frames share one scale.
  val s = id.heightTiles * sizeMul * unit / posed.idleBody
  val dstOffset = IntOffset((-meta.anchorX * s).roundToInt(), (-meta.anchorY * s).roundToInt())
  val dstSize = IntSize((meta.width * s).roundToInt().coerceAtLeast(1), (meta.height * s).roundToInt().coerceAtLeast(1))
  val src = IntSize(img.width, img.height)
  withTransform({
    translate(feet.x + f.offsetX * unit, feet.y + f.offsetY * unit)
    rotate(if (f.facingRight) f.tiltDeg else -f.tiltDeg, pivot = Offset.Zero)
    scale(if (f.facingRight) f.scaleX else -f.scaleX, f.scaleY, pivot = Offset.Zero)
  }) {
    drawImage(
      img, IntOffset.Zero, src, dstOffset, dstSize, alpha = alpha, colorFilter = colorFilter, blendMode = blendMode,
      filterQuality = FilterQuality.Medium,
    )
    if (f.flash > 0f) {
      drawImage(
        img, IntOffset.Zero, src, dstOffset, dstSize, alpha = alpha,
        colorFilter = ColorFilter.tint(flashColor.copy(alpha = 0.8f * f.flash), BlendMode.SrcAtop), filterQuality = FilterQuality.Medium,
      )
    }
  }
  return true
}

/**
 * An animated sprite for menus (title save slots, hero creation, the Hero Sheet, NPC dialogs): idle
 * breathing, plus an action flourish of [flourishSecs] every [flourishEvery] seconds (offset by
 * [phase] so a row of cards doesn't move in lockstep). [feetY] and [bodyFraction] frame it: feet at that
 * fraction of the height, body [bodyFraction] of the height tall. Session 26: [fitWidth] centres the whole idle frame
 * instead of its feet and shrinks it if need be, so a wide pose (a raised sword, a hammer) isn't cut off at the sides. Falls back to [fallback] (vector art).
 * Session 85: it steps 15 times a second, or by [clock] (the HUD's portrait: the world's time, so it stands still when the world does).
 */
@Composable
fun SpriteFigure(
  id: SpriteId,
  modifier: Modifier,
  feetY: Float = 0.94f,
  bodyFraction: Float = 0.86f,
  feetX: Float = 0.5f,
  phase: Float = 0f,
  flourishEvery: Float = 4f,
  flourishSecs: Float = 0.45f,
  forceAction: Boolean = false,
  fitWidth: Boolean = false,
  clock: (() -> Float)? = null,
  fallback: DrawScope.() -> Unit = {},
) {
  val time = clock ?: rememberAmbientClock().let { t -> { t.value } }
  Canvas(modifier) {
    val t = time() + phase
    val cycle = if (flourishEvery > 0f) t % flourishEvery else Float.MAX_VALUE
    val since = if (forceAction) 0.05f else if (cycle < flourishSecs) cycle * SpriteAnimation.ACTION_HOLD / flourishSecs else Float.MAX_VALUE
    val f = SpriteAnimation.frame(SpriteMotion(time = t, moving = false, facingRight = true, sinceAction = since))
    // Menus hold the action pose for the whole flourish, but keep the snappy stretch easing.
    val posed = if (forceAction || cycle < flourishSecs) f.copy(pose = SpritePose.ACTION) else f
    var unit = size.height * bodyFraction / id.heightTiles
    var x = size.width * feetX
    val idle = SpriteManifest.frames[id.frameName(SpritePose.IDLE)]
    if (fitWidth && idle != null) {
      unit = minOf(unit, size.width * 0.96f * idle.bodyHeight / (idle.width * id.heightTiles))
      x = size.width / 2f + (idle.anchorX - idle.width / 2f) * id.heightTiles * unit / idle.bodyHeight
    }
    if (!drawSprite(id, posed, Offset(x, size.height * feetY), unit)) fallback()
  }
}

/** An item's icon sprite centred on [c], fitted into a square [size] px wide (a soft disc of [tint] until it has loaded). */
private fun DrawScope.drawItemIcon(id: SpriteId, c: Offset, size: Float, tint: Color, alpha: Float = 1f) {
  val img = SpriteBank.images[id.base]
  val meta = SpriteManifest.frames[id.base]
  if (img == null || meta == null) {
    drawCircle(tint.copy(alpha = 0.8f * alpha), size * 0.35f, c)
    return
  }
  val k = size / maxOf(meta.width, meta.height)
  val w = meta.width * k
  val h = meta.height * k
  drawImage(
    img, IntOffset.Zero, IntSize(meta.width, meta.height), IntOffset((c.x - w / 2f).roundToInt(), (c.y - h / 2f).roundToInt()),
    IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)), alpha = alpha, filterQuality = FilterQuality.Medium,
  )
}

/** Session 54: [rune]'s jewel centred on [c], [height] px tall. */
fun DrawScope.drawRune(rune: CrownRune, c: Offset, height: Float, alpha: Float = 1f) = drawItemIcon(SpriteId.rune(rune), c, height, Color(rune.color), alpha)

/** Session 55: a Rift Crest of [tier] centred on [c], [height] px tall, in its tier's glow (Session 56: each tier has its own crest). */
fun DrawScope.drawCrest(tier: Int, c: Offset, height: Float) {
  val tint = crestTint(tier)
  drawGlowOval(c, height * 0.6f, height * 0.6f, tint, 0.4f)
  drawItemIcon(SpriteId.crest(tier), c, height, tint)
}

/** Session 56: a chase Unique's own art centred on [c], [height] px tall. */
fun DrawScope.drawUnique(u: ChaseUnique, c: Offset, height: Float) = drawItemIcon(SpriteId.unique(u), c, height, Color(Rarity.RELIC.color))

fun crestTint(tier: Int): Color = when {
  tier <= 5 -> Color(0xFF5FC8F0)
  tier == 6 -> Color(0xFF5FD88A)
  tier == 7 -> Color(0xFFB07CFF)
  else -> Color(0xFFFF5A4A)
}

@Composable
fun CrestIcon(tier: Int, modifier: Modifier) {
  Canvas(modifier) { drawCrest(tier, Offset(size.width / 2f, size.height / 2f), size.height) }
}

@Composable
fun UniqueIcon(unique: ChaseUnique, modifier: Modifier) {
  Canvas(modifier) { drawUnique(unique, Offset(size.width / 2f, size.height / 2f), size.height) }
}

/** Session 54: [rune]'s jewel filling a small canvas. */
@Composable
fun RuneIcon(rune: CrownRune, modifier: Modifier) {
  Canvas(modifier) { drawRune(rune, Offset(size.width / 2f, size.height / 2f), size.height * 0.94f) }
}
