package com.example.froddom.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Session 71: Celestial Sovereign Aurelion, the Star-Forged Weaver, the last boss of Act IV. A fight in the Dominus mould: a duel, broken twice by a storm in which nothing
 * counts but staying alive.
 *
 *  1. (100–50%) the **Touch of the Heavens**: he lifts both hands, and [TOUCH_WINDUP] later the heavens come down on the spot he marked, which is the one a hero stands
 *     on who won't stop hitting him; the **Star-Lance**, a beam swept across the half-moon he has shown; and every [MINION_EVERY] seconds [MINIONS_CALLED] **Astral Minions**,
 *     each of which gives back a Flask charge.
 *  2. (≤ 50%) the same, with less rest between; and at [TEMPESTS] of his health the **Astral Tempest** ([Tempest]).
 *
 * He fights in his Throne only, and is whole again when the hero leaves it.
 */
object AurelionFight {
  const val TOUCH_WINDUP = 1.5f
  const val TOUCH_RADIUS = 3.3f

  const val LANCE_WINDUP = 1f
  const val LANCE_LENGTH = 12f
  /** The half-moon the beam crosses, how long it takes, and how wide it is. */
  const val LANCE_ARC = 2f
  const val LANCE_SWEEP = 1.25f
  const val LANCE_WIDTH = 0.9f

  /** Astral Minions: the first call, the time between calls, how many come, and the most there are. */
  const val MINION_FIRST = 7f
  const val MINION_EVERY = 13f
  const val MINIONS_CALLED = 2
  const val MINIONS = 4

  const val PHASE_TWO = 0.5f
  /** The most of a hero's Max HP that one blow in his Throne takes, however slight or under-levelled they are: he kills by the second mistake. */
  const val WORST_BLOW = 0.85f
  /** His health (%) as each Astral Tempest begins. No blow takes him past one before it has come. */
  val TEMPESTS = listOf(45, 20)
  /** The share of a blow that reaches him while one rages. */
  const val TEMPEST_WARD = 0.2f

  const val BREATHER = 1.15f
  const val LATE_BREATHER = 0.8f
  /** How near he likes to stand. */
  const val STAND = 3.2f

  /** His next attack: the [beat]th since this phase began. */
  fun next(beat: Int, phaseTwo: Boolean): AttackKind = if (beat % (if (phaseTwo) 2 else 3) == 1) AttackKind.STAR_LANCE else AttackKind.HEAVEN_TOUCH

  fun breather(phaseTwo: Boolean): Float = if (phaseTwo) LATE_BREATHER else BREATHER

  /** Where the beam points [age] seconds into its sweep, having begun at [from] and turning [LANCE_ARC] towards [way] (+1 or −1). */
  fun beam(from: Float, way: Float, age: Float): Float = from + way * LANCE_ARC * (age / LANCE_SWEEP).coerceIn(0f, 1f)

  /** Did the beam from [at] pass over a body of [body] at [p] between [was] and [now] seconds of its sweep? */
  fun beamStrikes(at: Vec2, from: Float, way: Float, was: Float, now: Float, p: Vec2, body: Float): Boolean {
    val d = p.dist(at)
    if (d > LANCE_LENGTH + body) return false
    val a = beam(from, way, was)
    val b = beam(from, way, now)
    // The beam's own width and the body's, as an angle seen from him.
    val slack = if (d < LANCE_WIDTH) PI.toFloat() / 2f else (LANCE_WIDTH / 2f + body) / d
    return abs(CombatEngine.angleDiff((p - at).angle, (a + b) / 2f)) <= abs(b - a) / 2f + slack
  }
}

/**
 * Session 71: the Astral Tempest: the whole Throne drowned in falling starlight for [SECONDS], but for one golden **Sanctuary Dome** adrift over the marble. It gathers for
 * [GATHER] seconds first, harmless, the dome already standing within a few steps of the hero, and moves off only as the storm breaks. Outside it a hero burns away in little over two
 * seconds; inside, **Heaven's Fists** come down on wherever they stand, each told [FIST_FUSE] ahead and small enough to be walked out of without leaving the dome.
 */
class Tempest(val from: Vec2, private val bounds: Area, random: Random) {
  var age = 0f
    private set
  var dome: Vec2 = from
    private set
  private var heading = random.nextFloat() * 2f * PI.toFloat()
  /** How sharply it curves, and which way: it turns over as it goes, so that nobody can walk ahead of it blind. */
  private val bend = (0.35f + 0.35f * random.nextFloat()) * (if (random.nextBoolean()) 1f else -1f)
  private var fistIn = FIST_FIRST
  var fists = 0
    private set

  val raging: Boolean get() = age >= GATHER && !over
  val over: Boolean get() = age >= GATHER + SECONDS
  /** Seconds of it left once it rages. */
  val left: Float get() = (GATHER + SECONDS - age).coerceIn(0f, SECONDS)

  fun shelters(p: Vec2): Boolean = p.dist(dome) <= DOME_RADIUS

  /** Moves the storm on; true when a fist is due. */
  fun step(dt: Float): Boolean {
    age += dt
    if (!raging) return false
    heading += bend * dt * cos(age * 0.9f).let { 0.6f + it }
    var to = dome + Vec2.fromAngle(heading, DRIFT * dt)
    if (to.x < bounds.left || to.x > bounds.right) { heading = PI.toFloat() - heading; to = dome + Vec2.fromAngle(heading, DRIFT * dt) }
    if (to.y < bounds.top || to.y > bounds.bottom) { heading = -heading; to = dome + Vec2.fromAngle(heading, DRIFT * dt) }
    dome = Vec2(to.x.coerceIn(bounds.left, bounds.right), to.y.coerceIn(bounds.top, bounds.bottom))
    fistIn -= dt
    if (fistIn > 0f || left < FIST_FUSE) return false
    fistIn += FIST_EVERY
    fists++
    return true
  }

  companion object {
    const val GATHER = 1.8f
    const val SECONDS = 7f
    const val DOME_RADIUS = 3.4f
    /** Tiles a second: a third of a hero's walk. */
    const val DRIFT = 1.15f
    /** How far from the hero it may stand as it gathers: a walk of less than a second and a half. */
    const val DOME_REACH = 3.6f
    /** The share of Max HP the storm takes each second, whatever armour says. */
    const val BURN = 0.45f

    const val FIST_FIRST = 0.5f
    const val FIST_EVERY = 1.5f
    const val FIST_FUSE = 1.3f
    const val FIST_RADIUS = 1.6f

    /** Where a dome stands that is raised for a hero at [hero]: a few steps off towards the middle of the [arena], and clear of its walls. */
    fun raise(hero: Vec2, arena: Area, random: Random): Tempest {
      val inner = Area(arena.left + DOME_RADIUS + 1.5f, arena.top + DOME_RADIUS + 2.5f, arena.right - DOME_RADIUS - 1.5f, arena.bottom - DOME_RADIUS - 1.5f)
      val middle = Vec2((arena.left + arena.right) / 2f, (arena.top + arena.bottom) / 2f)
      val way = (middle - hero).let { if (it.length < 3f) random.nextFloat() * 2f * PI.toFloat() else it.angle + (random.nextFloat() - 0.5f) }
      val at = hero + Vec2(cos(way), sin(way)) * DOME_REACH
      return Tempest(Vec2(at.x.coerceIn(inner.left, inner.right), at.y.coerceIn(inner.top, inner.bottom)), inner, random)
    }
  }
}

/**
 * Session 71: the late bosses' own hands (Solarius, Aelira, Malakor and Aurelion). Until now every blow of theirs was told on the ground, so that a hero who read them all was never touched.
 * Between their great attacks they now strike whoever stands within [REACH], every [EVERY] seconds at most, for their plain damage ([EnemyType.damage]): light, untold, to be
 * outlasted with armour, a Flask and the defensive skills and not to be danced round.
 */
object CloseBlow {
  const val REACH = 3.9f
  const val EVERY = 1.6f
}
