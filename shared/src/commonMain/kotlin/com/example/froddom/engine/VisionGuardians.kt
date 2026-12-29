package com.example.froddom.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Session 99: the 24 creatures of the six Vision Realms fight as creatures of the campaign do: each is [kin] to one, and has its habits (how it closes, what it
 * throws, when it slams), but its own look, name and page.
 */
object RealmKin {
  private val KIN: Map<EnemyType, EnemyType> = mapOf(
    // Pouncers: round to the flank, then in.
    EnemyType.BRIAR_WOLF to EnemyType.CAVE_NEWT, EnemyType.ROOT_CRAWLER to EnemyType.CAVE_NEWT, EnemyType.CLOCKWORK_HOUND to EnemyType.CAVE_NEWT, EnemyType.VOID_STALKER to EnemyType.VOID_OWL_KNIGHT,
    // Marksmen, and those who are gone when cornered.
    EnemyType.THORN_SPRITE to EnemyType.SPORE_STALKER, EnemyType.SPORE_WEAVER to EnemyType.SPORE_STALKER, EnemyType.TIDE_GUNNER to EnemyType.HIGHREACH_CROSSBOW,
    EnemyType.SALT_WRAITH to EnemyType.STARFALL_STARGAZER, EnemyType.STAR_WRAITH to EnemyType.STARFALL_STARGAZER, EnemyType.RUNE_AUTOMATON to EnemyType.OWL_MAGUS,
    EnemyType.SUN_ACOLYTE to EnemyType.OWL_MAGUS, EnemyType.EMBER_DRAKE to EnemyType.CINDER_ELEMENTAL,
    // Shields and long blades.
    EnemyType.GLADE_HEDGE_KNIGHT to EnemyType.BROODGUARD, EnemyType.DAWN_BLADE to EnemyType.BROODGUARD,
    // The heavy ones.
    EnemyType.SAPLING_TREANT to EnemyType.ASTRAL_GOLEM, EnemyType.ANCHOR_BRUTE to EnemyType.ASTRAL_GOLEM, EnemyType.CAVERN_GOLEM to EnemyType.ASTRAL_GOLEM,
    EnemyType.RADIANT_CONSTRUCT to EnemyType.ASTRAL_GOLEM, EnemyType.ASTRAL_TITAN to EnemyType.ASTRAL_GOLEM, EnemyType.STEAM_JUGGERNAUT to EnemyType.BELL_WARDEN,
    // Session 103: the Apex Vanguard.
    EnemyType.SERAPH_HOUND to EnemyType.CAVE_NEWT, EnemyType.ZENITH_WEAVER to EnemyType.STARFALL_STARGAZER, EnemyType.SUN_WARDEN to EnemyType.BROODGUARD, EnemyType.ECLIPSE_HERALD to EnemyType.VOID_OWL_KNIGHT,
  )

  /** Whose habits [t] has: its own, for any creature of the campaign. */
  fun of(t: EnemyType): EnemyType = if (t.zone != Zone.STAR_VISION) t else KIN[t] ?: t
}

/** Session 99: what a Vision Guardian is about: standing, its first attack, its second, or badly hurt. */
enum class GuardianStance { IDLE, ATTACK, SLAM, HURT }

/** Session 99: one of the four sprites of one of the six Vision Guardians. */
data class GuardianPose(val boss: EnemyType, val stance: GuardianStance) : BossPose {
  companion object {
    private val ALL: Map<EnemyType, List<GuardianPose>> = VisionGuardianFight.TYPES.associateWith { t -> GuardianStance.entries.map { GuardianPose(t, it) } }
    val entries: List<GuardianPose> = ALL.values.flatten()

    fun of(t: EnemyType, s: GuardianStance = GuardianStance.IDLE): GuardianPose = ALL.getValue(t)[s.ordinal]
    fun of(e: Enemy): GuardianPose = of(
      e.type,
      // The Grand Automaton holds its beam-pose for as long as the beam turns ([Enemy.secondCut]).
      if (e.type == EnemyType.VESPER_IX && e.secondCut > 0f) GuardianStance.ATTACK else when (BossPose.attackOf(e)) {
        VisionGuardianFight.first(e.type) -> GuardianStance.ATTACK
        VisionGuardianFight.second(e.type) -> GuardianStance.SLAM
        else -> if (e.hp <= e.maxHp * VisionGuardianFight.HURT_AT) GuardianStance.HURT else GuardianStance.IDLE
      },
    )
  }
}

/**
 * Session 99: the six Guardians of the Vision Realms. Each has two great attacks, told on the ground before they land, taken by turns, and between them the late bosses' [CloseBlow]. From half
 * health ([Enemy.phaseSeen] 2) they rest less between them. Every size, wait and pattern is here; `GameEngine` only plays them.
 *
 *  - **Brambleheart**: a **Thorn-Volley** fanned at the hero, and the **Briar-Ring**, three rings of thorns that break out of the ground one after another: step in once the inner one is spent.
 *  - **Thalassor**: the **Tidal Lash**, lanes of water struck out from him, then again down the gaps between; and **Brine Geysers** under the hero and round them.
 *  - **Mycelia**: **Spore-Cloud** mortars that hang where they burst; and from half health the **Brood Call**, Chitin Swarmers out of the ground.
 *  - **Vesper-IX**: the **Brass Beam**, turned through most of a circle; and **Wind-Up Mines** thrown about the hall.
 *  - **Pyrrhus**: **Solar Pillars** that strike a moment after they are marked; and the **Blazing Dash**, whose lane burns behind him.
 *  - **Nyx-Vael**: the **Void Nova**, a ring with a safe middle; and **Starfall Meteors** marching across the hall through the hero.
 */
object VisionGuardianFight {
  val TYPES: List<EnemyType> = listOf(EnemyType.BRAMBLEHEART, EnemyType.THALASSOR, EnemyType.MYCELIA, EnemyType.VESPER_IX, EnemyType.PYRRHUS, EnemyType.NYX_VAEL)
  /** From this share of its health down a Guardian at rest shows its wounds. */
  const val HURT_AT = 0.4f
  const val STAND = 3f
  const val BREATHER = 1.35f
  const val LATE_BREATHER = 0.95f

  fun first(t: EnemyType): AttackKind = when (t) {
    EnemyType.BRAMBLEHEART -> AttackKind.THORN_VOLLEY
    EnemyType.THALASSOR -> AttackKind.TIDAL_LASH
    EnemyType.MYCELIA -> AttackKind.SPORE_MORTAR
    EnemyType.VESPER_IX -> AttackKind.BRASS_BEAM
    EnemyType.PYRRHUS -> AttackKind.BLAZING_DASH
    else -> AttackKind.STARFALL_METEORS
  }

  fun second(t: EnemyType): AttackKind = when (t) {
    EnemyType.BRAMBLEHEART -> AttackKind.BRIAR_RING
    EnemyType.THALASSOR -> AttackKind.BRINE_GEYSER
    EnemyType.MYCELIA -> AttackKind.BROOD_CALL
    EnemyType.VESPER_IX -> AttackKind.WINDUP_MINES
    EnemyType.PYRRHUS -> AttackKind.SOLAR_PILLARS
    else -> AttackKind.VOID_NOVA
  }

  val ATTACKS: Set<AttackKind> = TYPES.flatMap { listOf(first(it), second(it)) }.toSet()

  /** The [beat]th attack of [t] since its phase began. Mycelia calls her brood only from half health, at once and then every fourth time, and never over [BROOD_MOST] still up. */
  fun next(t: EnemyType, beat: Int, late: Boolean, brood: Int): AttackKind = when {
    t == EnemyType.MYCELIA -> if (late && beat % 4 == 0 && brood <= BROOD_MOST - BROOD) second(t) else first(t)
    beat % 2 == 0 -> first(t)
    else -> second(t)
  }

  fun windup(k: AttackKind): Float = when (k) {
    AttackKind.THORN_VOLLEY -> 0.8f
    AttackKind.BRIAR_RING -> 0.9f
    AttackKind.TIDAL_LASH -> 1.1f
    AttackKind.BRINE_GEYSER -> 0.7f
    AttackKind.SPORE_MORTAR -> 0.7f
    AttackKind.BROOD_CALL -> 1.4f
    AttackKind.BRASS_BEAM -> 1f
    AttackKind.WINDUP_MINES -> 0.8f
    AttackKind.SOLAR_PILLARS -> 0.8f
    AttackKind.BLAZING_DASH -> 0.85f
    AttackKind.VOID_NOVA -> 1.4f
    else -> 0.8f
  }

  // ---- Brambleheart
  const val VOLLEY = 9
  const val VOLLEY_ARC = 1.5f
  const val VOLLEY_SPEED = 9.5f
  const val VOLLEY_HIT = 0.8f
  const val VOLLEY_SHOWN = 6.5f
  const val RINGS = 3
  const val THORN_RADIUS = 1.1f

  /** One thing about to burst out of the ground: where, and how long after the attack lands. */
  class Burst(val at: Vec2, val fuse: Float)

  /** The Briar-Ring's thorns: three rings, each [THORN_RADIUS] patches side by side, half a second after the one inside it. */
  fun briars(at: Vec2, turn: Float): List<Burst> = (0 until RINGS).flatMap { r ->
    val reach = 2.3f + 2.4f * r
    val n = (2f * PI.toFloat() * reach / (THORN_RADIUS * 2f)).toInt()
    List(n) { i -> Burst(at + Vec2.fromAngle(turn + (i + 0.5f * r) * 2f * PI.toFloat() / n, reach), 0.55f + 0.55f * r) }
  }

  // ---- Thalassor
  const val LASHES = 5
  const val LASH_LENGTH = 13f
  const val LASH_WIDTH = 1.3f
  const val LASH_GAP = 0.52f
  const val SECOND_LASH = 0.7f

  /** The angles of a Tidal Lash off the line to the hero; the [again] ones come down the gaps of the first. */
  fun lashes(again: Boolean): List<Float> = if (again) List(LASHES - 1) { (it - (LASHES - 2) / 2f) * LASH_GAP } else List(LASHES) { (it - (LASHES - 1) / 2f) * LASH_GAP }
  fun lashStrikes(from: Vec2, end: Vec2, p: Vec2, body: Float): Boolean {
    val way = (end - from).normalized()
    val rel = p - from
    val along = rel.x * way.x + rel.y * way.y
    return along in -body..from.dist(end) + body && abs(rel.x * way.y - rel.y * way.x) <= LASH_WIDTH / 2f + body
  }

  const val GEYSER_RADIUS = 1.7f

  /** Brine Geysers: one under the hero, one where they are heading, then the rest of a loose ring round them. */
  fun geysers(hero: Vec2, heading: Vec2, turn: Float, late: Boolean): List<Burst> =
    listOf(Burst(hero, 1f), Burst(hero + heading * 3.4f + Vec2.fromAngle(turn, if (heading == Vec2.ZERO) 3.6f else 0.4f), 1.3f)) +
      List(if (late) 4 else 3) { i -> Burst(hero + Vec2.fromAngle(turn + 1.3f + i * 1.45f, 4.1f), 1.55f + 0.2f * i) }

  // ---- Mycelia
  const val CLOUD_RADIUS = 1.9f
  /** How long a spore pod is in the air, and how long its cloud hangs. */
  const val CLOUD_FUSE = 1.05f
  const val CLOUD_SECONDS = 6f
  /** What a second in a cloud takes, as a share of an on-level hero's Max HP. */
  const val CLOUD_SHARE = 0.16f
  const val BROOD = 3
  const val BROOD_MOST = 6
  /** A Chitin Swarmer's share of a Scarab's health and bite. */
  const val BROOD_HP = 0.35f
  const val BROOD_BLOW = 0.55f

  fun mortars(hero: Vec2, heading: Vec2, turn: Float, late: Boolean): List<Vec2> = List(if (late) 4 else 3) { i -> if (i == 0) hero + heading * 1.2f else hero + Vec2.fromAngle(turn + i * 2.1f, 3.3f + 0.5f * i) }

  // ---- Vesper-IX
  const val BEAM_LENGTH = 12f
  const val BEAM_WIDTH = 0.9f
  const val BEAM_ARC = 4.4f
  const val BEAM_SWEEP = 2.9f
  /** How far off the hero the beam starts: it is never fired onto them. */
  const val BEAM_LEAD = 0.9f
  const val MINES = 6
  const val MINE_RADIUS = 2f

  fun beam(from: Float, way: Float, age: Float): Float = from + way * BEAM_ARC * (age / BEAM_SWEEP).coerceIn(0f, 1f)
  fun beamStrikes(at: Vec2, from: Float, way: Float, was: Float, now: Float, p: Vec2, body: Float): Boolean {
    val d = p.dist(at)
    if (d > BEAM_LENGTH + body) return false
    val a = beam(from, way, was)
    val b = beam(from, way, now)
    val slack = if (d < BEAM_WIDTH) PI.toFloat() / 2f else (BEAM_WIDTH / 2f + body) / d
    return abs(CombatEngine.angleDiff((p - at).angle, (a + b) / 2f)) <= abs(b - a) / 2f + slack
  }

  fun mines(boss: Vec2, hero: Vec2, turn: Float): List<Burst> = List(MINES) { i ->
    if (i == 0) Burst(hero, 1.5f) else Burst(boss + (hero - boss) * 0.5f + Vec2.fromAngle(turn + i * 6.2832f / (MINES - 1), 3f + 2.4f * (i % 2)), 1.7f + 0.22f * i)
  }

  // ---- Pyrrhus
  const val PILLAR_RADIUS = 1.6f
  fun pillars(hero: Vec2, heading: Vec2, turn: Float, late: Boolean): List<Burst> = List(if (late) 7 else 5) { i ->
    if (i == 0) Burst(hero, 0.95f) else Burst(hero + heading * (1.3f * i) + Vec2.fromAngle(turn + i * 2.4f, 1.6f + 0.55f * i), 0.95f + 0.24f * i)
  }
  const val DASH_LENGTH = 9f
  const val DASH_WIDTH = 1.6f
  const val DASH_HIT = 0.55f
  const val FIRE_STEP = 1.1f
  const val FIRE_RADIUS = 0.85f
  const val FIRE_SECONDS = 3.2f
  const val FIRE_SHARE = 0.12f

  // ---- Nyx-Vael
  const val NOVA_INNER = 2.3f
  const val NOVA_OUTER = 7f
  fun novaStrikes(d: Float, body: Float): Boolean = d >= NOVA_INNER - body * 0.5f && d <= NOVA_OUTER + body
  const val METEORS = 7
  const val METEOR_RADIUS = 1.65f

  /** Two files of meteors, crossing on the hero: each lands [0.2 s] after the last, so that the way out is across them. */
  fun meteors(hero: Vec2, turn: Float, late: Boolean): List<Burst> = (0 until if (late) 2 else 1).flatMap { file ->
    val way = Vec2(cos(turn + file * 1.6f), sin(turn + file * 1.6f))
    List(METEORS) { i -> Burst(hero + way * ((i - METEORS / 2) * 2.3f), 0.85f + 0.2f * i + 0.7f * file) }
  }

  fun breather(late: Boolean): Float = if (late) LATE_BREATHER else BREATHER
}

/**
 * Session 99: an Astral Waystone Pad: whoever steps on [at] is standing on [to] a moment later, its partner in the pair [link]. A pad is quiet for [COOLDOWN] seconds
 * after it has carried someone, and until they have stepped off it, or nobody could ever stay where they were taken.
 */
class WaystonePad(val at: Vec2, val to: Vec2, val link: String) {
  companion object {
    const val COOLDOWN = 0.4f
    /** How near its middle a hero must come, and how far off it they must be before it answers again. */
    const val TRIGGER = 0.62f
    const val CLEAR = 1.25f

    /** Both pads of the pair [link] at [a] and [b]. */
    fun pair(a: Vec2, b: Vec2, link: String): List<WaystonePad> = listOf(WaystonePad(a, b, link), WaystonePad(b, a, link))
  }
}
