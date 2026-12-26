package com.example.froddom

import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroProfile
import com.example.froddom.domain.Keystone
import com.example.froddom.domain.SealKey
import com.example.froddom.domain.Skill
import com.example.froddom.domain.SkillSlot
import com.example.froddom.domain.StarterKit
import com.example.froddom.engine.Blow
import com.example.froddom.engine.BlowEnd
import com.example.froddom.engine.Lair
import com.example.froddom.engine.Vec2
import com.example.froddom.sim.BalanceSim
import com.example.froddom.sim.BalanceTelemetry
import com.example.froddom.sim.BalanceTelemetry.Cause
import com.example.froddom.sim.BuildPreset
import com.example.froddom.sim.CampaignBot
import com.example.froddom.sim.CampaignResult
import com.example.froddom.sim.FightLog
import com.example.froddom.sim.Playstyles
import com.example.froddom.sim.SimBoss
import com.example.froddom.sim.SkillFlag
import com.example.froddom.sim.SkillUse
import com.example.froddom.sim.StatSheet
import com.example.froddom.sim.Tally
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Session 63: the balance bot's telemetry (stat sheets, the skill audit, why fights were lost) and the report made of it. */
class Session63Test {
  private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "tools/generate_balance_report.py").exists() }

  private fun duelist(p: BuildPreset, seed: Int = 4) =
    CampaignBot(p, seed, start = StarterKit.newHero(HeroProfile.create("Duel", p.heroClass)).copy(level = 20, sealKeys = SealKey.entries.toSet()))

  /** Listening must not change a single number: the same duel with the log torn out. */
  @Test
  fun theLogOnlyListens() {
    for (p in BuildPreset.ALL) {
      val (a, b) = List(2) { duelist(p) }
      b.g.combatLog = null
      val fights = listOf(a, b).map { bot -> val boss = bot.g.bossOf(Lair.INQUISITORS_COURT); bot.duel(boss, limit = 25f) to listOf(boss.hp, bot.g.hp, bot.g.mana, bot.g.pos.x, bot.g.pos.y, bot.g.time) }
      assertEquals(p.id, fights[0], fights[1])
    }
  }

  /** What the log says Siphon did is what the creatures lost and the Mole gained. */
  @Test
  fun siphonIsCountedToTheLastPoint() {
    val bot = duelist(BuildPreset.matching("mole_arcanist").single())
    val g = bot.g
    val boss = g.bossOf(Lair.INQUISITORS_COURT)
    g.placeHero(boss.pos + Vec2(2f, 0f))
    g.hp = 10f
    val (life, mana, health) = Triple(g.hp, g.mana, g.enemies.sumOf { it.hp.toDouble() })
    assertTrue(g.useSkill(SkillSlot.SKILL_2))
    val u = bot.log.packs.of(Skill.SOUL_SIPHON)
    assertEquals(1, u.casts)
    assertEquals(mana - g.mana, u.mana, 0.01f)
    assertEquals(Skill.SOUL_SIPHON.manaCost.toFloat(), u.mana, 0f)
    assertTrue(u.damage > 0f)
    assertEquals(health - g.enemies.sumOf { it.hp.toDouble() }, u.damage.toDouble(), 0.5)
    assertEquals(g.hp - life, u.healed + u.onHit - u.hpCost, 0.01f)
  }

  private val blank = BalanceTelemetry(emptyList(), emptyList(), 1)

  private fun fight(maxHp: Float = 1000f, seconds: Float = 60f, starved: Float = 0f, vararg blows: Pair<Float, Blow>) = FightLog(SimBoss.ABBOT, 1, 10, 13, maxHp).also {
    it.seconds = seconds; it.starved = starved
    for ((at, b) in blows) it.hit(b, at)
  }

  private fun hit(cause: String, taken: Float) = Blow(cause, null, BlowEnd.LANDED, taken * 2f, taken)

  @Test
  fun lostFightsAreToldApart() {
    val steady = Array(10) { it * 5f to hit("BITE", 100f) }
    assertEquals(Cause.ATTRITION, blank.causeOf(fight(blows = steady)))
    assertEquals(Cause.OUT_OF_MANA, blank.causeOf(fight(starved = 40f, blows = steady)))
    assertEquals(Cause.MECHANIC, blank.causeOf(fight(blows = Array(10) { it * 5f to hit("BONE_RING", 100f) })))
    assertEquals(Cause.BURST, blank.causeOf(fight(blows = arrayOf(1f to hit("BITE", 300f), 10f to hit("BONE_RING", 350f), 11f to hit("BITE", 350f)))))
    assertEquals(Cause.TOO_SLOW, blank.causeOf(fight(blows = steady).also { it.timedOut = true }))
    assertEquals(Cause.ON_THE_WAY, blank.causeOf(fight().also { it.onTheWay = true }))
  }

  /** The audit's rules on made-up skills: a drain, a dud and a good one. */
  @Test
  fun theAuditFlagsWhatDeservesIt() {
    fun flags(skill: Skill, use: SkillUse.() -> Unit): Set<SkillFlag.Kind> {
      val t = Tally().apply { seconds = 100f }
      t.of(Skill.VOID_BOLT).apply { casts = 160; damage = 16_000f; onCooldown = 100f }
      t.of(Skill.BRAMBLE_HEX).apply { casts = 25; mana = 550f; damage = 12_000f; maxHpSum = 25 * 300f; regenSum = 25 * 5f; onCooldown = 100f }
      t.of(skill).apply { casts = 40; maxHpSum = 40 * 300f; regenSum = 40 * 5f }.use()
      val all = blank.lines(t)
      val line = all.first { it.skill == skill }
      return blank.flags(line, all - line).map { it.kind }.toSet()
    }
    assertEquals(setOf(SkillFlag.Kind.BROKEN), flags(Skill.SOUL_SIPHON) { casts = 0; held = 100f })
    assertTrue(SkillFlag.Kind.BROKEN in flags(Skill.SOUL_SIPHON) { mana = 1440f; onCooldown = 100f })
    assertTrue(SkillFlag.Kind.MANA_NEGATIVE in flags(Skill.SOUL_SIPHON) { mana = 40 * 54f; damage = 20_000f; onCooldown = 60f; starved = 40f })
    assertTrue(SkillFlag.Kind.LIFE_NEGATIVE in flags(Skill.SOUL_SIPHON) { mana = 1440f; damage = 20_000f; healed = 100f; hpCost = 400f; onCooldown = 100f })
    assertEquals(setOf(SkillFlag.Kind.POOR_TRADE, SkillFlag.Kind.LOW_IMPACT, SkillFlag.Kind.OVERHEALS), flags(Skill.SOUL_SIPHON) { mana = 1440f; damage = 4_000f; healed = 200f; overheal = 900f; onCooldown = 100f })
    assertEquals(emptySet<SkillFlag.Kind>(), flags(Skill.SOUL_SIPHON) { mana = 1000f; damage = 20_000f; healed = 3_000f; onCooldown = 100f })
  }

  /** One campaign of every build, all the way into the report. */
  @Test(timeout = 180_000)
  fun everyBuildIsWrittenUpInFull() {
    val played = BalanceSim.play(BuildPreset.ALL, 1, farm = false)
    played.forEach { assertNull(it.second) }
    val good = played.map { it.first!! }
    assertTrue(good.any { it.preset.id == "bear_bulwark_vanguard_hybrid" })
    for (r in good) check(r)
    val t = BalanceTelemetry(BuildPreset.ALL, good, 1)
    for (p in BuildPreset.ALL) for (b in SimBoss.entries) {
      val rec = good.single { it.preset == p }.bosses.single { it.boss == b }
      val d = t.diagnose(p, b)
      val struggled = 100f / rec.attempts * (if (rec.won) 1 else 0) < BalanceTelemetry.STRUGGLE_WIN || rec.bossDeaths >= BalanceTelemetry.STRUGGLE_DEATHS
      if (!struggled) assertNull("${p.id} ${b.title}", d) else {
        assertNotNull("${p.id} ${b.title}", d)
        assertEquals(rec.attempts - (if (rec.won) 1 else 0), d!!.causes.values.sum())
        assertTrue(d.text, d.text.startsWith("Won ") && !d.text.contains("NaN") && !d.text.contains("null"))
      }
    }
    val json = BalanceSim.json(BuildPreset.ALL, played, 1)
    assertFalse(json.contains("NaN") || json.contains("Infinity"))
    val dir = File.createTempFile("froddom", "").apply { delete(); mkdirs() }
    try {
      File(dir, "sim.json").writeText(json)
      val run = ProcessBuilder("python3", "-B", File(root, "tools/generate_balance_report.py").path, "$dir/sim.json", "--html", "$dir/page.html", "--no-pdf").redirectErrorStream(true).start()
      val said = run.inputStream.bufferedReader().readText()
      assertTrue(run.waitFor(60, TimeUnit.SECONDS))
      assertEquals(said, 0, run.exitValue())
      val page = File(dir, "page.html").readText()
      for (p in BuildPreset.ALL) assertTrue(p.id, page.contains("<h2 id=\"${p.id}\">"))
      assertEquals(BuildPreset.ALL.size, Regex("Playstyle &amp; Combat Rhythm").findAll(page).count())
      assertEquals(BuildPreset.ALL.size, Regex("Bot against player\\.</b>").findAll(page).count())
      assertTrue(page.contains("Soul Siphon in detail") && page.contains("+25 % damage window up"))
    } finally {
      dir.deleteRecursively()
    }
  }

  private fun check(r: CampaignResult) {
    val id = r.preset.id
    assertEquals(id, SimBoss.entries, r.log.sheets.map { it.boss })
    for (s in r.log.sheets) {
      assertEquals(StatSheet.KEYS, s.values.keys.toList())
      assertTrue("$id ${s.boss}: ${s.values}", s.values.values.all { it.isFinite() } && s.values.getValue("maxHp") > 0f && s.values.getValue("attacksPerSecond") > 0f)
    }
    assertEquals("the sheet is the hero who arrived", r.bosses.map { it.arrivalLevel.toFloat() }, r.log.sheets.map { it.values.getValue("level") })
    for (b in r.bosses) assertEquals("$id ${b.boss}", b.attempts, r.log.fights.count { it.boss == b.boss })
    val all = Tally().also { sum -> r.log.bosses.values.forEach(sum::add) }
    assertTrue(id, all.seconds > 0f && all.damage > 0f)
    for (s in r.preset.heroClass.skills) {
      val u = all.of(s)
      assertTrue("$id never used ${s.displayName}", u.casts + r.log.packs.of(s).casts > 0)
      assertTrue("$id ${s.displayName}", listOf(u.mana, u.damage, u.healed, u.overheal, u.onHit, u.absorbed, u.prevented, u.hpCost).all { it >= -0.01f && it.isFinite() })
      assertEquals("$id ${s.displayName}: the button is always doing something", all.seconds, u.seconds, all.seconds * 0.01f + 0.1f)
    }
    if (r.preset.heroClass == HeroClass.TEDDY_GUARDIAN) assertTrue(all.of(Skill.STUFFING_ROAR).absorbed > 0f)
    for (k in r.preset.keystones) if (k in Playstyles.WINDOWS) assertTrue("$id ${k.displayName}", all.windows.getValue(k) in 0f..all.seconds)
  }

  @Test
  fun everyBuildHasAPlaystyle() {
    assertEquals(BuildPreset.ALL.map { it.id }.toSet(), Playstyles.ALL.keys)
    for ((id, s) in Playstyles.ALL) assertTrue(id, listOf(s.roaming, s.bosses, s.botDiffers).all { it.length in 40..420 })
    // The advice for Shadow-Step quotes these.
    assertEquals(4.5f, Skill.SHADOW_STEP_LUNGE.cooldown, 0f)
    assertEquals(3f, Keystone.STEP_SECONDS, 0f)
  }
}
