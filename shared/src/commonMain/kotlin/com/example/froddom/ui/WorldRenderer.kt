package com.example.froddom.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.froddom.domain.Chronicle
import com.example.froddom.domain.HeroClass
import com.example.froddom.domain.HeroState
import com.example.froddom.domain.QuestBadge
import com.example.froddom.domain.QuestBadges
import com.example.froddom.domain.QuestGiver
import com.example.froddom.domain.QuestStage
import com.example.froddom.engine.AiState
import com.example.froddom.engine.Enemy
import com.example.froddom.engine.EnemyType
import com.example.froddom.engine.FloatKind
import com.example.froddom.engine.FxKind
import com.example.froddom.engine.GameEngine
import com.example.froddom.engine.Hazard
import com.example.froddom.engine.HazardKind
import com.example.froddom.engine.Lair
import com.example.froddom.engine.MonsterRank
import com.example.froddom.engine.Npc
import com.example.froddom.engine.NpcKind
import com.example.froddom.engine.Obstacle
import com.example.froddom.engine.ShrineKind
import com.example.froddom.engine.SpriteAnimation
import com.example.froddom.engine.SpriteMotion
import com.example.froddom.engine.SpriteFrame
import com.example.froddom.engine.SpritePose
import com.example.froddom.engine.ObstacleKind
import com.example.froddom.engine.ProjectileKind
import com.example.froddom.engine.ScrapVortex
import com.example.froddom.engine.ScreenShake
import com.example.froddom.engine.Telegraph
import com.example.froddom.engine.Vec2
import com.example.froddom.engine.World
import com.example.froddom.engine.Zone
import com.example.froddom.ui.theme.MedievalFont
import com.example.froddom.ui.theme.Palette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/** Session 24: radians ↔ degrees for Canvas arcs (`java.lang.Math` is JVM-only; the web build has no JVM). */
internal fun degrees(rad: Double): Double = rad * (180.0 / kotlin.math.PI)
internal fun radians(deg: Double): Double = deg * (kotlin.math.PI / 180.0)

/** Smooth-follow camera: world units → screen pixels. About 20 tiles across in landscape. */
class Camera {
  var center = Vec2(0f, 0f)
  var unit = 100f
  var width = 1f
  var height = 1f
  private var lastTime = -1f

  fun follow(target: Vec2, world: World, size: Size, time: Float) {
    width = size.width
    height = size.height
    unit = minOf(size.width / 27f, size.height / 12.5f)
    val dt = if (lastTime < 0f) 1f else (time - lastTime).coerceIn(0f, 0.1f)
    lastTime = time
    val k = if (dt >= 1f) 1f else (dt * 7f).coerceAtMost(1f)
    // Session 18: on screens taller than the 12.5-tile design height (16:9 compact phones), Oakhaven's camera
    // leans north into the spare rows (≤ 1.5 tiles; 1.35 on 16:9), so the top HUD never covers the square's northern plates.
    val spareRows = ((height / unit - 12.5f) / 2f).coerceIn(0f, 1.5f)
    val aim = if (spareRows > 0f && world.zoneAt(target) == com.example.froddom.engine.Zone.OAKHAVEN_WATCH) target - Vec2(0f, spareRows) else target
    var c = center + (aim - center) * k
    if (center.dist(aim) > 12f) c = aim // teleports (respawn)
    val halfW = width / unit / 2f
    val halfH = height / unit / 2f
    // Stay inside the area the hero is in (overworld or crypts), so the other never peeks in.
    val area = world.areaAt(target)
    // Session 25: never an empty range (a lair narrower than a wide phone-browser view used to throw every frame).
    c = area.clampView(c, halfW, halfH)
    center = c
  }

  fun sx(x: Float) = (x - center.x) * unit + width / 2f
  fun sy(y: Float) = (y - center.y) * unit + height / 2f
  fun s(p: Vec2) = Offset(sx(p.x), sy(p.y))
  /** Session 24: the world point under screen pixel ([px], [py]) (desktop click-to-move). */
  fun toWorld(px: Float, py: Float) = Vec2((px - width / 2f) / unit + center.x, (py - height / 2f) / unit + center.y)
  fun visible(p: Vec2, margin: Float = 3f): Boolean {
    val halfW = width / unit / 2f + margin
    val halfH = height / unit / 2f + margin
    return abs(p.x - center.x) < halfW && abs(p.y - center.y) < halfH
  }
}

private val GrassA = Color(0xFF4E7A35)
private val GrassB = Color(0xFF557F39)
private val GrassC = Color(0xFF486F31)
private val YardA = Color(0xFF9C7A4C)
private val YardB = Color(0xFF94724A)
private val Blight = Color(0xFF4A3A4F)
private val Dirt = Color(0xFFA8844E)
private val DirtEdge = Color(0xFF6E5430)
private val Log = Color(0xFF7A5230)
private val LogDark = Color(0xFF4E321B)

private fun hash(x: Int, y: Int): Int {
  var h = x * 374761393 + y * 668265263
  h = (h xor (h ushr 13)) * 1274126177
  return h xor (h ushr 16)
}

/**
 * Draws the whole scene for one frame. Session 25: when the view is wider (or taller) than the hero's area (a 28-tile
 * boss lair on a wide phone browser), the camera centres on the area; the margins beyond it are painted dark and
 * everything else is clipped to the area, so the neighbouring lair never shows through.
 */
fun DrawScope.drawWorld(g: GameEngine, cam: Camera, tm: TextMeasurer, hudRects: Collection<Rect> = emptyList()) {
  // Session 26: the micro screen-shake nudges the camera for this frame's drawing only (follow and taps never see it).
  val still = cam.center
  cam.center = still + ScreenShake.offset(g.time, ScreenShake.strength(g.pos, g.effects, g.floats))
  drawWorldAt(g, cam, tm, hudRects)
  cam.center = still
}

private fun DrawScope.drawWorldAt(g: GameEngine, cam: Camera, tm: TextMeasurer, hudRects: Collection<Rect>) {
  val a = g.world.areaAt(g.pos)
  val left = cam.sx(a.left).coerceAtLeast(0f)
  val top = cam.sy(a.top).coerceAtLeast(0f)
  val right = cam.sx(a.right).coerceAtMost(size.width)
  val bottom = cam.sy(a.bottom).coerceAtMost(size.height)
  if (left <= 0f && top <= 0f && right >= size.width && bottom >= size.height) {
    drawScene(g, cam, tm, hudRects)
  } else {
    drawRect(OutsideArea)
    clipRect(left, top, right, bottom) { drawScene(g, cam, tm, hudRects) }
  }
}

/** Session 25: the margin beyond a narrow area (see [drawWorld]). */
private val OutsideArea = Color(0xFF0B0A0E)

private fun DrawScope.drawScene(g: GameEngine, cam: Camera, tm: TextMeasurer, hudRects: Collection<Rect>) {
  val u = cam.unit
  // Session 25: only the hero's own area's NPCs (and plates, which are kept on screen and could otherwise slide in).
  val heroArea = g.world.areaAt(g.pos)
  val ink = Stroke(width = u * 0.055f)
  val inCrypt = g.zone.underground
  val onOverworld = g.world.areaAt(g.pos) == g.world.overworld
  drawGround(g.world, cam)
  if (inCrypt) drawTorches(g.world, cam, g.time)
  if (onOverworld) {
    drawTrail(g.world, cam)
    drawPalisade(g.world, cam, ink)
    drawLanternPools(g.world.lanterns, cam, g.time)
  }

  // Ground-level effects: hex runes, telegraphs, loot
  for (h in g.hexFields) {
    val c = cam.s(h.pos)
    val pulse = 0.85f + 0.15f * sin(g.time * 6f)
    drawCircle(Color(0x5540A040), h.radius * u * pulse, c)
    drawCircle(Color(0xFF7FD860), h.radius * u * pulse, c, style = Stroke(u * 0.06f))
    for (i in 0 until 6) {
      val a = i / 6f * 2f * PI.toFloat() + g.time
      val p = c + Offset(cos(a), sin(a)) * (h.radius * u * 0.6f)
      drawThorn(p, u * 0.35f, a)
    }
  }
  // Session 21: the Weasel's Smoke & Cloak cloud: drifting plum-grey puffs that thin out as it fades.
  for (sm in g.smokes) {
    val c = cam.s(sm.pos)
    val a = ((sm.total - sm.timeLeft) / 0.25f).coerceIn(0f, 1f) * (sm.timeLeft / 0.8f).coerceIn(0f, 1f)
    drawCircle(Color(0xFF6E5A72).copy(alpha = 0.22f * a), sm.radius * u, c)
    for (i in 0 until 11) {
      val ang = i / 11f * 2f * PI.toFloat() + g.time * (if (i % 2 == 0) 0.35f else -0.25f)
      val d = sm.radius * u * (0.35f + 0.5f * ((i * 37) % 10) / 10f)
      val pr = u * (0.55f + 0.18f * sin(g.time * 1.7f + i))
      drawCircle(Color(if (i % 3 == 0) 0xFF8E7A94 else 0xFFB3A7B8).copy(alpha = 0.33f * a), pr, c + Offset(cos(ang) * d, sin(ang) * d * 0.7f - u * 0.3f))
    }
    drawCircle(Color(0xFF4A2E4E).copy(alpha = 0.5f * a), sm.radius * u, c, style = Stroke(u * 0.04f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(u * 0.3f, u * 0.2f), g.time * u)))
  }
  // Session 6: the Paladin's Sanctuary Ward, a ring of consecrated golden ground.
  for (w in g.wards) {
    val c = cam.s(w.pos)
    val fadeIn = ((w.total - w.timeLeft) / 0.3f).coerceIn(0f, 1f)
    val fadeOut = (w.timeLeft / 0.6f).coerceIn(0f, 1f)
    val a = fadeIn * fadeOut
    drawCircle(Color(0xFFFFD866).copy(alpha = 0.22f * a), w.radius * u, c)
    drawCircle(Palette.Gold.copy(alpha = 0.9f * a), w.radius * u, c, style = Stroke(u * 0.08f))
    drawCircle(Color(0xFFFFF3C0).copy(alpha = 0.5f * a), w.radius * u * 0.7f, c, style = Stroke(u * 0.04f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(u * 0.25f, u * 0.18f), g.time * u)))
    for (i in 0 until 4) {
      val ang = i / 4f * 2f * PI.toFloat() + g.time * 0.6f
      val p = c + Offset(cos(ang), sin(ang)) * (w.radius * u * 0.85f)
      drawLine(Palette.Gold.copy(alpha = a), p - Offset(0f, u * 0.22f), p + Offset(0f, u * 0.22f), u * 0.07f)
      drawLine(Palette.Gold.copy(alpha = a), p - Offset(u * 0.15f, u * 0.06f), p + Offset(u * 0.15f, -u * 0.06f), u * 0.07f)
    }
  }
  for (p in g.world.slagPools) if (cam.visible(p.pos)) drawSlagPool(p, cam.s(p.pos), u, g.time)
  // A Scrap-Vortex is centred on the Foreman but reaches 12 tiles out, so it is drawn whenever it exists.
  for (h in g.hazards) if (h.kind == HazardKind.SCRAP_RING || cam.visible(h.pos)) drawHazard(h, cam, g.time)
  for (e in g.enemies) {
    if (e.veiled) {
      // Session 13: Vane's 0.5 s Shadow-Step arrival: a violet ring closing on the spot he will step out of.
      val c = cam.s(e.veilTarget)
      val p = 1f - e.veilTimer / GameEngine.STEP_VEIL
      drawCircle(Color(0x559B3ACF), u * 1.4f, c)
      drawCircle(Color(0xFFC77DFF), u * (2.4f - 1.2f * p), c, style = Stroke(u * 0.09f))
      continue
    }
    val t = e.telegraph() ?: continue
    drawTelegraph(t, cam)
  }
  for (d in g.drops) {
    if (!cam.visible(d.pos) || !g.lootVisible(d)) continue
    val c = cam.s(d.pos)
    // Session 26: every drop sits on its own contact shadow; Rare, Set and Relic gear sends up a pillar of light.
    shadow(c + Offset(0f, u * 0.12f), u * (if (d.item != null) 0.34f else 0.26f))
    if (d.token != null) {
      drawQuestToken(c, u, d.token, g.time + d.id)
    } else if (d.orb != null) {
      drawOrbDrop(c, u, Color(d.orb.color), g.time + d.id)
    } else if (d.item == null && d.shards > 0) {
      drawShardCrystal(c, u * 0.22f, g.time)
    } else if (d.item == null) {
      for (i in 0 until 3) drawCircle(Palette.Gold, u * 0.12f, c + Offset((i - 1) * u * 0.12f, -i * u * 0.04f))
      drawCircle(Palette.Ink, u * 0.12f, c, style = Stroke(u * 0.03f))
    } else {
      val col = Color(d.item.rarity.color)
      val pillar = lootPillarHeight(d.item.rarity)
      if (pillar > 0f) {
        drawLootPillar(c, u, col, pillar, d.age, g.time + d.id)
      } else {
        val beam = (1f - (d.age / 1.2f).coerceAtMost(1f)) * 0.6f + 0.25f
        drawRect(col.copy(alpha = beam * 0.5f), Offset(c.x - u * 0.08f, c.y - u * 1.6f), Size(u * 0.16f, u * 1.6f))
      }
      drawItemGlyph(d.item.slot.ordinal, c, u * 0.3f, col)
      // Session 14 Loot Filter: the hero's preferred class base wears a pulsing gold star over its beam.
      if (g.lootHighlighted(d)) drawClassBaseStar(c + Offset(0f, -u * 1.85f), u * 0.26f, g.time + d.id)
    }
  }

  // Y-sorted bodies
  // Session 12: every quest-giver wears a gold "?" (something to hand in) or "!" (something on offer),
  // covering their side quests as well as the Elder's main chain and Blighted Hunts.
  val badges = townBadges(g.hero)
  val cryptOpen = g.hero.cryptUnlocked
  val bodies = ArrayList<Pair<Float, DrawScope.() -> Unit>>(128)
  for (o in g.world.obstacles) if (cam.visible(o.pos)) bodies += o.pos.y to { drawObstacle(o, cam, ink, g.time, if (g.heroDead) null else g.pos) }
  for (b in g.world.breakables) if (!b.broken && cam.visible(b.pos)) bodies += b.pos.y to { drawBreakable(b, cam.s(b.pos), u, ink) }
  for ((idx, n) in g.world.npcs.withIndex()) {
    if (!cam.visible(n.pos) || g.world.areaAt(n.pos) != heroArea) continue
    val active = npcActive(g, n)
    val variant = if (n.kind == NpcKind.SHRINE) n.variant else n.id
    val greet = g.npcGreet[idx] ?: 99f
    // Town folk turn to face the hero when they are near.
    val faceRight = if (g.pos.dist(n.pos) < 7f) g.pos.x >= n.pos.x else true
    val near = !g.heroDead && g.pos.dist(n.pos) < PROP_NEAR
    bodies += n.pos.y to { drawNpc(n.kind, cam.s(n.pos), u, ink, g.time, cryptOpen, active, variant, greet, faceRight, near) }
  }
  if (!inCrypt && cam.visible(Vec2(g.world.campfire.x, g.world.hub.top))) {
    bodies += (g.world.hub.top + 0.3f) to { drawNorthGateArch(g.world, cam, ink) }
  }
  for (e in g.enemies) if (e.alive && !e.veiled && cam.visible(e.pos)) bodies += e.pos.y to { drawEnemy(e, cam, ink, g.isHunted(e)) }
  if (!g.heroDead) bodies += g.pos.y to { drawHero(g, cam, ink) }
  bodies.sortBy { it.first }
  bodies.forEach { it.second(this) }
  if (onOverworld) drawLanternHalos(g.world.lanterns, cam, g.time)

  // Session 26: melee swings and the hero's blows landing (a slain creature still shows the blow that felled it).
  for (e in g.enemies) {
    if (!cam.visible(e.pos)) continue
    if (e.alive && !e.veiled) drawEnemySwing(e, g, cam)
    drawImpact(e, g.time, cam)
  }
  for (e in g.enemies) if (e.showsHealthBar && !e.veiled && cam.visible(e.pos)) drawEnemyHealthBar(e, cam)
  // Champion name plates: gold for Named Rares, blue for Magic packs, with their modifiers.
  // Session 8: world-space labels sit under the HUD layer, so any that would overlap a HUD panel are skipped.
  for (e in g.enemies) if (e.alive && !e.veiled && e.isChampion && cam.visible(e.pos)) drawChampionPlate(e, cam, tm, hudRects)

  // NPC name plates. Session 18: badges are placed after every plate (the compact square packs plates close).
  val plateRects = ArrayList<Rect>()
  val pendingBadges = ArrayList<Triple<QuestBadge, Offset, Rect?>>()
  for (n in g.world.npcs) {
    if (!cam.visible(n.pos) || g.world.areaAt(n.pos) != heroArea) continue
    if (n.kind == NpcKind.TREASURE_CHEST && n.id in g.openedChests) continue
    if (n.kind == NpcKind.SHRINE && n.id in g.usedShrines) continue
    val label = when (n.kind) {
      NpcKind.ELDER -> "Elder Aldous"
      NpcKind.QUARTERMASTER -> "Quartermaster"
      NpcKind.CAMPFIRE -> "Healing Campfire"
      NpcKind.STASH -> "Shared Stash"
      NpcKind.BLACKSMITH -> "Blacksmith Garrick"
      NpcKind.CRYPT_ENTRANCE -> if (cryptOpen) "Sunken Abbey Crypts" else "Sunken Abbey (sealed)"
      NpcKind.CRYPT_EXIT -> "To Briar Hollow"
      NpcKind.WAYSTONE -> n.waystone!!.let { if (com.example.froddom.domain.Waystone.attuned(g.hero, it)) "Waystone · ${it.displayName}" else "Ancient Waystone" }
      NpcKind.TREASURE_CHEST -> "Treasure Chest"
      NpcKind.LAIR_PORTAL -> n.lair!!.portalName + (if (npcActive(g, n)) "" else " (sealed)")
      NpcKind.LAIR_EXIT -> "Return Portal · " + n.lair!!.bossType.zone.displayName + (if (npcActive(g, n)) "" else " (dark)")
      NpcKind.TOWN_PORTAL -> "Town Portal · Oakhaven Watch"
      NpcKind.FOUNDRY_GATE -> if (g.hero.foundryUnlocked) "Coppermill Foundry" else "Sluice-Gate (chained)"
      NpcKind.FOUNDRY_EXIT -> "To the Sunken Abbey"
      NpcKind.HIGHROAD_GATE -> if (g.hero.highroadUnlocked) "King's Highroad" else "Highroad Gate (barred)"
      NpcKind.HIGHROAD_EXIT -> "To the Foundry"
      NpcKind.SHRINE -> n.shrine!!.displayName
      NpcKind.CAUSEWAY_EXIT -> "Road to Oakhaven Watch"
      NpcKind.ABBEY_POSTERN -> if (npcActive(g, n)) "Abbey Postern · Sunken Abbey" else "Abbey Postern (barred)"
      NpcKind.RIFT_STONE -> if (npcActive(g, n)) "Rift Stone · Shattered Crown Rifts" else "Rift Stone (dormant)"
      NpcKind.RIFT_EXIT -> if (n.id == 1) "Portal · Oakhaven Watch" else "Rift Portal · Leave"
    }
    val plateColor = when (n.kind) {
      NpcKind.WAYSTONE -> Color(0xFF9FEFFF)
      NpcKind.SHRINE -> Color(n.shrine!!.color)
      NpcKind.TOWN_PORTAL -> Palette.Gold
      else -> Palette.Parchment
    }
    val style = TextStyle(color = plateColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = MedievalFont)
    val layout = tm.measure(label, style, softWrap = false, maxLines = 1)
    val c = cam.s(n.pos)
    val lift = when (n.kind) {
      NpcKind.ELDER -> 2.3f
      NpcKind.CRYPT_ENTRANCE, NpcKind.FOUNDRY_GATE, NpcKind.HIGHROAD_GATE -> 3.6f
      NpcKind.SHRINE -> 2.4f
      NpcKind.CRYPT_EXIT, NpcKind.FOUNDRY_EXIT, NpcKind.HIGHROAD_EXIT -> 2.4f
      NpcKind.BLACKSMITH -> 2.0f
      NpcKind.WAYSTONE -> 2.6f
      NpcKind.LAIR_PORTAL -> 2.6f
      NpcKind.TOWN_PORTAL, NpcKind.RIFT_EXIT -> 2.25f
      NpcKind.LAIR_EXIT -> 2.3f
      NpcKind.TREASURE_CHEST -> 1.3f
      else -> 1.75f
    }
    // Kept fully on screen, so a portal by a lair's edge (where the camera clamps) still shows its whole name.
    // Session 25: kept inside the visible part of the area (a narrow lair on a wide screen has dark margins).
    val minPlateX = maxOf(0f, cam.sx(heroArea.left)) + 10f
    val maxPlateX = (minOf(size.width, cam.sx(heroArea.right)) - layout.size.width - 10f).coerceAtLeast(minPlateX)
    var plateX = (c.x - layout.size.width / 2f).coerceIn(minPlateX, maxPlateX)
    // Session 18: the Rift Stone on the square's south edge hangs its plate below its footing, clear of the
    // fire's and Bramwell's plates above it. (Session 19 moved the Shared Stash west: its plate sits above it.)
    val below = n.kind == NpcKind.RIFT_STONE
    val plateY = if (below) c.y + u * 0.3f else c.y - u * lift - layout.size.height
    // Session 19: plates keep their text size while tiles shrink on compact phones, so a plate that lands on one
    // already drawn (the Waystone's on the Elder's) slides sideways, away from it, until it is clear.
    for (other in plateRects) {
      val mine = Rect(plateX - 6f, plateY - 2f, plateX + layout.size.width + 6f, plateY + layout.size.height + 2f)
      if (!mine.overlaps(other)) continue
      plateX = if (mine.center.x >= other.center.x) other.right + 8f else other.left - mine.width - 2f
      plateX = plateX.coerceIn(minPlateX, maxPlateX)
    }
    val tl = Offset(plateX, plateY)
    val plateShown = !underHud(tl.x - 6f, tl.y - 2f, layout.size.width + 12f, layout.size.height + 4f, hudRects)
    if (plateShown) {
      drawRoundRect(
        Color(0xAA1A1208), tl - Offset(6f, 2f), Size(layout.size.width + 12f, layout.size.height + 4f),
        androidx.compose.ui.geometry.CornerRadius(8f, 8f),
      )
      drawText(layout, topLeft = tl)
    }
    val own = if (plateShown) Rect(tl.x - 6f, tl.y - 2f, tl.x + layout.size.width + 6f, tl.y + layout.size.height + 2f) else null
    own?.let { plateRects += it }
    // Session 12: the quest badge floats just above the giver's name plate, so the plate never hides it.
    // A plate skipped under a HUD panel leaves the badge in its place, if the badge itself is clear of the HUD.
    val badge = badges[n.kind] ?: continue
    val at = Offset(c.x, if (plateShown) tl.y - 2f - u * 0.3f else tl.y + layout.size.height - u * 0.2f)
    if (plateShown || !underHud(at.x - u * 0.2f, at.y - u * 0.5f, u * 0.4f, u * 0.75f, hudRects)) pendingBadges += Triple(badge, at, own)
  }
  // A badge that would sit on another NPC's plate moves to the left of its own plate instead.
  for ((badge, at, own) in pendingBadges) {
    fun box(p: Offset) = Rect(p.x - u * 0.22f, p.y - u * 0.78f, p.x + u * 0.22f, p.y + u * 0.08f)
    val clash = plateRects.any { it != own && it.overlaps(box(at)) }
    val spot = if (clash && own != null) Offset(own.left - u * 0.3f, own.bottom - u * 0.05f) else at
    drawQuestBadge(badge, spot, u, g.time)
  }

  // Projectiles & effects
  for (p in g.projectiles) {
    val c = cam.s(p.pos)
    val src = p.source?.type
    if (src == EnemyType.CINDER_ELEMENTAL) {
      drawGlow(c, p.radius * u * 3.2f, Color(0xFFFF6A1A), 0.55f)
      drawCircle(Color(0xFFFFB03A), p.radius * u, c)
      drawCircle(Color(0xFF3A2620), p.radius * u, c, style = Stroke(u * 0.05f))
    } else if (src == EnemyType.OWL_MAGUS) {
      drawGlow(c, p.radius * u * 3f, Color(0xFFB07CFF), 0.5f)
      rotate(g.time * 300f, pivot = c) {
        drawRect(Color(0xFFD9C2FF), Offset(c.x - p.radius * u * 0.7f, c.y - p.radius * u * 0.7f), Size(p.radius * u * 1.4f, p.radius * u * 1.4f))
      }
      drawCircle(Color(0xFF4A1A6A), p.radius * u * 0.35f, c)
    } else if (src == EnemyType.INQUISITOR_VANE) {
      drawGlow(c, p.radius * u * 2.6f, Palette.Gold, 0.5f)
      drawCircle(Color(0xFFFFF3C0), p.radius * u * 0.8f, c)
      drawCircle(Palette.Gold, p.radius * u * 0.8f, c, style = Stroke(u * 0.04f))
    } else if (src == EnemyType.CANDLE_WRAITH) {
      drawGlow(c, p.radius * u * 3f, Color(0xFFFFB347), 0.5f)
      drawCircle(Color(0xFFFFE9A0), p.radius * u * 0.8f, c)
      drawCircle(Color(0xFFFF8A2A), p.radius * u * 0.8f, c, style = Stroke(u * 0.04f))
    } else if (src == EnemyType.ABBOT_HOLLOWBONE) {
      rotate(degrees(p.vel.angle.toDouble()).toFloat(), pivot = c) {
        drawRoundRect(Color(0xFFEDE6D2), Offset(c.x - p.radius * u * 1.4f, c.y - p.radius * u * 0.35f), Size(p.radius * u * 2.8f, p.radius * u * 0.7f), androidx.compose.ui.geometry.CornerRadius(u * 0.1f))
        drawCircle(Color(0xFFEDE6D2), p.radius * u * 0.45f, c + Offset(p.radius * u * 1.4f, 0f))
        drawCircle(Color(0xFFEDE6D2), p.radius * u * 0.45f, c - Offset(p.radius * u * 1.4f, 0f))
      }
      drawCircle(Color(0x669B5ACF), p.radius * u * 1.6f, c)
    } else if (p.kind == ProjectileKind.SHADOW) {
      // Session 13: a Shadow Clone's bolt: a small violet ember with a smoky tail.
      val tail = c - Offset(p.vel.x, p.vel.y) * (u * 0.03f)
      drawLine(Color(0x889B3ACF), tail, c, u * 0.22f, StrokeCap.Round)
      drawGlow(c, p.radius * u * 2.2f, Color(0xFFB45CFF), 0.45f)
      drawCircle(Color(0xFFE6C8FF), p.radius * u * 0.6f, c)
    } else if (p.kind == ProjectileKind.THORN_KNIFE) {
      // Session 21: a poisoned briar-knife: a thin steel blade with a bramble hilt and a green venom glint.
      rotate(degrees(p.vel.angle.toDouble()).toFloat(), pivot = c) {
        val l = p.radius * u * 2.2f
        drawLine(Color(0x559BE04A), c - Offset(l * 1.6f, 0f), c, u * 0.12f, StrokeCap.Round)
        val blade = Path().apply { moveTo(c.x + l, c.y); lineTo(c.x - l * 0.1f, c.y - u * 0.07f); lineTo(c.x - l * 0.1f, c.y + u * 0.07f); close() }
        drawPath(blade, Color(0xFFDDE6E0))
        drawPath(blade, Color(0xFF2B1E16), style = Stroke(u * 0.025f))
        drawLine(Color(0xFF5A3A1E), c - Offset(l * 0.1f, 0f), c - Offset(l * 0.6f, 0f), u * 0.09f, StrokeCap.Round)
        drawCircle(Color(0xFF9BE04A), u * 0.05f, c + Offset(l * 0.55f, 0f))
      }
    } else if (p.kind == ProjectileKind.CRESCENT) {
      // The Paladin's golden crescent wave: a bright sickle of light, convex side forward.
      val deg = degrees(p.vel.angle.toDouble()).toFloat()
      val rr = p.radius * u * 1.5f
      drawGlow(c, rr * 1.6f, Palette.Gold, 0.45f)
      drawArc(Color(0xFFFFF3C0), deg - 70f, 140f, false, Offset(c.x - rr, c.y - rr), Size(rr * 2, rr * 2), style = Stroke(u * 0.2f, cap = StrokeCap.Round))
      drawArc(Palette.Gold, deg - 60f, 120f, false, Offset(c.x - rr * 0.8f, c.y - rr * 0.8f), Size(rr * 1.6f, rr * 1.6f), style = Stroke(u * 0.09f, cap = StrokeCap.Round))
    } else if (p.fromHero) {
      val tail = c - Offset(p.vel.x, p.vel.y) * (u * 0.025f)
      drawLine(Palette.Void.copy(alpha = 0.5f), tail, c, u * 0.3f, StrokeCap.Round)
      drawCircle(Color(0xFF2A0F4A), p.radius * u * 1.1f, c)
      drawCircle(Palette.Void, p.radius * u * 0.7f, c)
    } else {
      drawCircle(Color(0xFF9BD14A), p.radius * u, c)
      drawCircle(Palette.Ink, p.radius * u, c, style = Stroke(u * 0.03f))
    }
  }
  for (fx in g.effects) drawFx(fx.kind, cam.s(fx.pos), fx.angle, fx.radius * u, fx.progress, u)
  drawAtmosphere(g, cam)

  // The Highroad's blight: a sickly violet haze at the edges of sight.
  if (g.zone == Zone.KINGS_HIGHROAD || g.zone == Zone.INQUISITORS_COURT) {
    val hc = cam.s(g.pos) + Offset(0f, -u * 0.5f)
    drawRect(Brush.radialGradient(0f to Color.Transparent, 0.55f to Color(0x22301040), 1f to Color(0x88200A30), center = hc, radius = u * 13f))
  }
  // Crypt gloom: dark beyond the hero's light, with the torches punching warm holes in it.
  if (inCrypt) {
    val hc = cam.s(g.pos) + Offset(0f, -u * 0.5f)
    drawRect(
      Brush.radialGradient(
        0f to Color.Transparent, 0.45f to Color(0x55000008), 1f to Color(0xCC000008), center = hc, radius = u * 11f,
      ),
    )
    for (t in g.world.torches) {
      if (!cam.visible(t)) continue
      drawGlow(cam.s(t) + Offset(0f, -u * 0.25f), u * 2.6f, Color(0xFFFF9A3A), 0.28f + 0.05f * sin(g.time * 9f + t.x * 3f))
    }
  }

  // Floating damage numbers & labels
  for (f in g.floats) {
    if (!cam.visible(f.pos)) continue
    val alpha = (1f - f.age / f.duration).coerceIn(0f, 1f)
    val (color, size) = when (f.kind) {
      FloatKind.DAMAGE -> Color.White to 15
      FloatKind.CRIT -> Palette.Gold to 20
      FloatKind.HURT -> Color(0xFFFF5A4A) to 16
      FloatKind.HEAL -> Color(0xFF6BFF7A) to 15
      FloatKind.XP -> Color(0xFFB9A2FF) to 13
      FloatKind.GOLD -> Palette.Gold to 13
      FloatKind.INFO -> Palette.Parchment to 13
      FloatKind.SHARDS -> Color(0xFFC89BFF) to 13
      FloatKind.SHIELD -> Color(0xFF9FD8FF) to 14
      FloatKind.ORB -> Color(0xFFFFE9A8) to 13
      FloatKind.VENOM -> Color(0xFF9BE04A) to 13
    }
    val style = TextStyle(color = color.copy(alpha = alpha), fontSize = size.sp, fontWeight = FontWeight.Black, fontFamily = MedievalFont)
    val layout = tm.measure(f.text, style, softWrap = false, maxLines = 1)
    val c = cam.s(f.pos)
    val tl = Offset(c.x - layout.size.width / 2f, c.y - layout.size.height / 2f)
    drawText(tm, f.text, tl + Offset(2f, 2f), style.copy(color = Color.Black.copy(alpha = alpha * 0.8f)), softWrap = false, maxLines = 1)
    drawText(layout, topLeft = tl)
  }
}

private fun DrawScope.drawGround(world: World, cam: Camera) {
  val u = cam.unit
  val halfW = cam.width / u / 2f + 1
  val halfH = cam.height / u / 2f + 1
  val x0 = floor(cam.center.x - halfW).toInt().coerceAtLeast(0)
  val x1 = ceil(cam.center.x + halfW).toInt().coerceAtMost(world.width.toInt())
  val y0 = floor(cam.center.y - halfH).toInt().coerceAtLeast(0)
  val y1 = ceil(cam.center.y + halfH).toInt().coerceAtMost(world.height.toInt())
  drawRect(GrassA)
  for (ix in x0 until x1) for (iy in y0 until y1) {
    val h = hash(ix, iy)
    val p = Vec2(ix + 0.5f, iy + 0.5f)
    if (ix >= World.BRIAR_WIDTH.toInt()) {
      drawCryptTile(world, ix, iy, h, cam)
      continue
    }
    if (p.dist(world.bossArena) < 1.6f) {
      // The Root-Den portal's churned earth.
      drawRect(Color(0xFF3A2A30), Offset(cam.sx(ix.toFloat()), cam.sy(iy.toFloat())), Size(u + 1f, u + 1f))
      continue
    }
    val color = when {
      world.inHubInterior(p) -> if (h and 1 == 0) YardA else YardB
      p.dist(world.bossArena) < world.bossArenaRadius -> Blight
      p.dist(world.cryptDoor) < 3.2f -> if (h and 1 == 0) Color(0xFF5E6A4A) else Color(0xFF586444)
      else -> when ((h ushr 3) % 3) { 0 -> GrassA; 1 -> GrassB; else -> GrassC }
    }
    val tl = Offset(cam.sx(ix.toFloat()), cam.sy(iy.toFloat()))
    drawRect(color, tl, Size(u + 1f, u + 1f))
    if (!world.inHubInterior(p) && (h ushr 6) % 5 == 0) {
      // grass tuft or flower
      val fx = tl.x + ((h ushr 9) % 80) / 100f * u + u * 0.1f
      val fy = tl.y + ((h ushr 14) % 80) / 100f * u + u * 0.1f
      if ((h ushr 20) % 4 == 0) {
        val petal = if ((h ushr 22) % 2 == 0) Color(0xFFF7E27A) else Color(0xFFF4A6C8)
        drawCircle(petal, u * 0.07f, Offset(fx, fy))
      } else {
        val tuft = Color(0xFF34561F)
        drawLine(tuft, Offset(fx, fy), Offset(fx - u * 0.06f, fy - u * 0.16f), u * 0.035f)
        drawLine(tuft, Offset(fx, fy), Offset(fx + u * 0.06f, fy - u * 0.16f), u * 0.035f)
      }
    }
  }
}

private fun polyline(points: List<Vec2>, cam: Camera): Path = Path().apply {
  points.forEachIndexed { i, p -> if (i == 0) moveTo(cam.sx(p.x), cam.sy(p.y)) else lineTo(cam.sx(p.x), cam.sy(p.y)) }
}

private fun DrawScope.drawTrail(world: World, cam: Camera) {
  val u = cam.unit
  val round = androidx.compose.ui.graphics.StrokeJoin.Round
  for (trail in listOf(world.trail, world.northRoad, world.fenTrail)) {
    val path = polyline(trail, cam)
    drawPath(path, DirtEdge, style = Stroke(u * 2.1f, cap = StrokeCap.Round, join = round))
    drawPath(path, Dirt, style = Stroke(u * 1.75f, cap = StrokeCap.Round, join = round))
  }
  // Session 18: Oakhaven's round cobbled plaza around the Healing Campfire, with the street spokes joining it.
  // Every layer is painted for the spokes and the disc together (all kerbs, then all mortar, then all fills),
  // so the plaza has one continuous outer ink border and the spokes melt into it with no seam at the centre.
  drawTownCobbles(world, cam)
  // Campfire ring of warm light inside the hub
  val c = cam.s(world.campfire)
  drawCircle(Color(0x33FFB347), u * (world.plazaRadius - 0.4f), c)
}

/**
 * Session 18: the plaza disc and its spokes, layer by layer. The setts on the disc run in concentric rings
 * (so the centre has no crossing rows); the spokes' setts stop at the plaza's rim.
 */
private fun DrawScope.drawTownCobbles(world: World, cam: Camera) {
  val u = cam.unit
  val center = world.campfire
  val radius = world.plazaRadius
  if (!cam.visible(center, radius + 12f)) return
  val round = androidx.compose.ui.graphics.StrokeJoin.Round
  val c = cam.s(center)
  val streets = world.hubPaths.map { polyline(it, cam) }
  // Each layer: (spoke width, extra disc radius, colour, dashed mortar?)
  val layers = listOf(
    Triple(1.75f, 0.22f, Color(0xFF3A342C)),
    Triple(1.66f, 0.17f, Color(0xFF5E584C)),
    Triple(1.45f, 0.07f, Color(0xFF6E6658)),
    Triple(1.3f, 0.0f, Color(0xFF8E8676)),
  )
  for ((i, layer) in layers.withIndex()) {
    val (w, extra, color) = layer
    val effect = if (i == 1) PathEffect.dashPathEffect(floatArrayOf(u * 0.32f, u * 0.06f)) else null
    for (path in streets) drawPath(path, color, style = Stroke(u * w, cap = StrokeCap.Round, join = round, pathEffect = effect))
    drawCircle(color, (radius + extra) * u, c)
  }
  fun sett(p: Vec2, seed: Int, angle: Float) {
    if (!cam.visible(p, 1f)) return
    val shade = if ((hash(seed, 17) ushr 4) % 3 == 0) Color(0xFFA39A88) else Color(0xFFB3AA96)
    val at = cam.s(p)
    rotate(angle * 180f / PI.toFloat(), at) {
      drawRoundRect(
        shade, at - Offset(u * 0.17f, u * 0.13f), Size(u * 0.34f, u * 0.26f),
        androidx.compose.ui.geometry.CornerRadius(u * 0.08f),
      )
    }
  }
  // Spoke setts, only outside the disc.
  for ((si, street) in world.hubPaths.withIndex()) {
    for (i in 0 until street.size - 1) {
      val a = street[i]
      val b = street[i + 1]
      val len = a.dist(b)
      if (len < 0.01f) continue
      val dir = (b - a).normalized()
      val side = Vec2(-dir.y, dir.x)
      var t = 0.2f
      var row = 0
      while (t < len) {
        for (k in -1..1) {
          val off = k * 0.42f + (if (row % 2 == 0) 0.2f else -0.0f)
          if (abs(off) > 0.6f) continue
          val p = a + dir * t + side * off
          if (p.dist(center) < radius - 0.1f) continue
          sett(p, row * 31 + k + i * 7 + si * 101, 0f)
        }
        t += 0.34f
        row++
      }
    }
  }
  // Disc setts in concentric rings, each turned along its ring; a round hearthstone pad under the fire.
  var ring = 1.15f
  var ri = 0
  while (ring < radius - 0.12f) {
    val n = (2f * PI.toFloat() * ring / 0.4f).toInt()
    val phase = if (ri % 2 == 0) 0f else 0.5f
    for (k in 0 until n) {
      val a = (k + phase) / n * 2f * PI.toFloat()
      sett(center + Vec2(cos(a) * ring, sin(a) * ring), ri * 97 + k, a + PI.toFloat() / 2f)
    }
    ring += 0.32f
    ri++
  }
  drawCircle(Color(0xFF6E6658), u * 1.0f, c)
  drawCircle(Color(0xFF9A9282), u * 0.92f, c)
  drawCircle(Color(0xFF3A342C), u * 1.0f, c, style = Stroke(u * 0.05f))
}

private fun DrawScope.drawPalisade(world: World, cam: Camera, ink: Stroke) {
  val u = cam.unit
  for (w in world.walls) {
    val tl = Offset(cam.sx(w.left), cam.sy(w.top))
    val size = Size((w.right - w.left) * u, (w.bottom - w.top) * u)
    if (tl.x > cam.width || tl.y > cam.height || tl.x + size.width < 0 || tl.y + size.height < 0) continue
    drawRect(Log, tl, size)
    val horizontal = size.width > size.height
    val step = u * 0.45f
    if (horizontal) {
      var x = tl.x
      while (x < tl.x + size.width) {
        drawLine(LogDark, Offset(x, tl.y), Offset(x, tl.y + size.height), u * 0.05f)
        val tip = Path().apply { moveTo(x, tl.y); lineTo(x + step / 2f, tl.y - u * 0.35f); lineTo(x + step, tl.y); close() }
        drawPath(tip, Log)
        drawPath(tip, Palette.Ink, style = Stroke(u * 0.04f))
        x += step
      }
    } else {
      var y = tl.y
      while (y < tl.y + size.height) {
        drawLine(LogDark, Offset(tl.x, y), Offset(tl.x + size.width, y), u * 0.05f)
        y += step
      }
    }
    drawRect(Palette.Ink, tl, size, style = ink)
  }
  // Gate posts + banner
  val gx = world.hub.right
  for (gy in listOf(world.gateTop, world.gateBottom)) {
    val c = cam.s(Vec2(gx, gy))
    drawRect(LogDark, Offset(c.x - u * 0.35f, c.y - u * 1.1f), Size(u * 0.7f, u * 1.3f))
    drawRect(Palette.Ink, Offset(c.x - u * 0.35f, c.y - u * 1.1f), Size(u * 0.7f, u * 1.3f), style = ink)
    drawRect(Color(0xFFB8322A), Offset(c.x - u * 0.25f, c.y - u * 1.0f), Size(u * 0.5f, u * 0.7f))
    drawCircle(Palette.Gold, u * 0.12f, Offset(c.x, c.y - u * 0.7f))
  }
}

private fun DrawScope.drawTelegraph(t: Telegraph, cam: Camera) {
  val u = cam.unit
  val fill = Color(0xFFE0302A).copy(alpha = 0.18f + 0.3f * t.progress)
  val edge = Color(0xFFFF6A4A)
  when (t) {
    is Telegraph.Circle -> {
      val c = cam.s(t.center)
      drawCircle(fill, t.radius * u, c)
      drawCircle(Color(0xFFFF3020).copy(alpha = 0.45f), t.radius * u * t.progress, c)
      drawCircle(edge, t.radius * u, c, style = Stroke(u * 0.06f))
    }
    is Telegraph.Line -> {
      val a = cam.s(t.from)
      val b = cam.s(t.to)
      drawLine(fill, a, b, t.width * u, StrokeCap.Round)
      drawLine(Color(0xFFFF3020).copy(alpha = 0.5f), a, a + (b - a) * t.progress, t.width * u * 0.6f, StrokeCap.Round)
      if (t.charge) {
        // Session 13: Grimfang's charge lane: hard edges and chevrons pointing the way he will run.
        val dir = (b - a).let { v -> val l = v.getDistance(); if (l < 1f) Offset(1f, 0f) else v / l }
        val n = Offset(-dir.y, dir.x) * (t.width * u / 2f)
        drawLine(edge, a + n, b + n, u * 0.06f)
        drawLine(edge, a - n, b - n, u * 0.06f)
        val len = (b - a).getDistance()
        var d = u * 1.2f
        while (d < len) {
          val m = a + dir * d
          val back = m - dir * (u * 0.4f)
          drawLine(Color(0xFFFFE0A0).copy(alpha = 0.7f), back + n * 0.6f, m, u * 0.08f, StrokeCap.Round)
          drawLine(Color(0xFFFFE0A0).copy(alpha = 0.7f), back - n * 0.6f, m, u * 0.08f, StrokeCap.Round)
          d += u * 1.4f
        }
      }
    }
    is Telegraph.Arc -> {
      val c = cam.s(t.center)
      val r = t.radius * u
      val start = degrees((t.facing - t.arc / 2f).toDouble()).toFloat()
      val sweep = degrees(t.arc.toDouble()).toFloat()
      drawArc(fill, start, sweep, true, Offset(c.x - r, c.y - r), Size(r * 2, r * 2))
      drawArc(edge, start, sweep, true, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), style = Stroke(u * 0.05f))
    }
  }
}

private fun DrawScope.drawThorn(p: Offset, len: Float, angle: Float) {
  val tip = p + Offset(cos(angle), sin(angle)) * len
  val side = Offset(-sin(angle), cos(angle)) * (len * 0.25f)
  val path = Path().apply { moveTo(p.x + side.x, p.y + side.y); lineTo(tip.x, tip.y); lineTo(p.x - side.x, p.y - side.y); close() }
  drawPath(path, Color(0xFF3E7A2A))
  drawPath(path, Palette.Ink, style = Stroke(len * 0.08f))
}

private fun DrawScope.drawObstacle(o: Obstacle, cam: Camera, ink: Stroke, time: Float, hero: Vec2?) {
  val u = cam.unit
  val c = cam.s(o.pos)
  val r = o.radius * u
  // Fade a canopy that would hide the hero standing behind (north of) the trunk.
  val canopyAlpha = if (hero != null && hero.y < o.pos.y && hero.y > o.pos.y - 3.4f && abs(hero.x - o.pos.x) < 1.9f) 0.35f else 1f
  when (o.kind) {
    ObstacleKind.TREE -> drawLayeredTree(c, r, u, ink, o.variant, canopyAlpha, time)
    ObstacleKind.PINE -> {
      shadow(c, r * 1.2f)
      drawRect(Color(0xFF5A3A1E), Offset(c.x - r * 0.2f, c.y - r * 0.8f), Size(r * 0.4f, r * 0.8f))
      for (i in 0 until 3) {
        val w = r * (1.6f - i * 0.35f)
        val base = c.y - r * (0.6f + i * 0.9f)
        val tri = Path().apply { moveTo(c.x - w, base); lineTo(c.x, base - r * 1.5f); lineTo(c.x + w, base); close() }
        drawPath(tri, if (i % 2 == 0) Color(0xFF1F4D2B) else Color(0xFF265A31), alpha = canopyAlpha)
        drawPath(tri, Palette.Ink, style = ink, alpha = canopyAlpha)
      }
    }
    ObstacleKind.ROCK -> {
      shadow(c, r * 1.1f)
      val path = Path().apply {
        moveTo(c.x - r, c.y); lineTo(c.x - r * 0.7f, c.y - r * 0.9f); lineTo(c.x + r * 0.2f, c.y - r * 1.1f)
        lineTo(c.x + r, c.y - r * 0.4f); lineTo(c.x + r * 0.9f, c.y + r * 0.2f); close()
      }
      drawPath(path, Color(0xFF8A8F94))
      drawLine(Color(0xFFB4B9BE), Offset(c.x - r * 0.5f, c.y - r * 0.7f), Offset(c.x + r * 0.1f, c.y - r * 0.9f), u * 0.06f)
      drawPath(path, Palette.Ink, style = ink)
    }
    ObstacleKind.BUSH -> {
      shadow(c, r * 1.2f)
      for (b in listOf(Offset(-r * 0.6f, 0f), Offset(r * 0.6f, 0f), Offset(0f, -r * 0.5f))) {
        drawCircle(Palette.Ink, r * 0.8f + u * 0.03f, c + b + Offset(0f, -r * 0.3f))
      }
      for (b in listOf(Offset(-r * 0.6f, 0f), Offset(r * 0.6f, 0f), Offset(0f, -r * 0.5f))) {
        drawCircle(Color(0xFF3F8A34), r * 0.8f, c + b + Offset(0f, -r * 0.3f))
      }
      drawCircle(Color(0xFFC0392B), u * 0.06f, c + Offset(-r * 0.3f, -r * 0.5f))
      drawCircle(Color(0xFFC0392B), u * 0.06f, c + Offset(r * 0.4f, -r * 0.2f))
    }
    ObstacleKind.TENT -> {
      shadow(c, r * 1.3f)
      val colors = listOf(Color(0xFFB8322A), Color(0xFF2B5DA8), Color(0xFF3B7F31))
      val tent = Path().apply { moveTo(c.x - r * 1.2f, c.y + r * 0.4f); lineTo(c.x, c.y - r * 1.4f); lineTo(c.x + r * 1.2f, c.y + r * 0.4f); close() }
      drawPath(tent, Palette.Parchment)
      val stripe = Path().apply { moveTo(c.x - r * 0.4f, c.y + r * 0.4f); lineTo(c.x, c.y - r * 1.4f); lineTo(c.x + r * 0.4f, c.y + r * 0.4f); close() }
      drawPath(stripe, colors[o.variant % 3])
      val door = Path().apply { moveTo(c.x - r * 0.25f, c.y + r * 0.4f); lineTo(c.x, c.y - r * 0.3f); lineTo(c.x + r * 0.25f, c.y + r * 0.4f); close() }
      drawPath(door, Color(0xFF2A1A0C))
      drawPath(tent, Palette.Ink, style = ink)
      drawLine(Palette.Ink, Offset(c.x, c.y - r * 1.4f), Offset(c.x, c.y - r * 1.9f), u * 0.05f)
      drawRect(colors[(o.variant + 1) % 3], Offset(c.x, c.y - r * 1.9f), Size(r * 0.45f, r * 0.28f))
    }
    ObstacleKind.STALL -> drawMarketStall(c, r, u, ink, time)
    ObstacleKind.COTTAGE -> drawCottage(c, r, u, ink, o.variant, canopyAlpha, time)
    ObstacleKind.LANTERN -> drawLanternPost(c, u, ink, time + o.variant)
    ObstacleKind.FORGE -> drawForge(c, r, u, ink, time)
    ObstacleKind.PILLAR -> drawPillar(c, r, u, ink, canopyAlpha)
    ObstacleKind.GRAVESTONE -> drawGravestone(c, r, u, ink, o.variant)
    ObstacleKind.WELL -> drawWell(c, r, u, ink, time)
    ObstacleKind.RUBBLE -> drawRubble(c, r, u, ink, o.variant, highroad = o.pos.x >= World.HIGHROAD_X)
    ObstacleKind.FURNACE -> drawFurnace(c, r, u, ink, time)
    ObstacleKind.BRASS_PILLAR -> drawBrassPillar(c, r, u, ink, canopyAlpha)
    ObstacleKind.COG_HEAP -> drawCogHeap(c, r, u, ink, o.variant)
    ObstacleKind.BROKEN_COLUMN -> drawBrokenColumn(c, r, u, ink, o.variant)
    ObstacleKind.HEDGE -> drawHedgeClump(c, r, u, time)
    ObstacleKind.THORNS -> {
      shadow(c, r * 1.1f)
      drawCircle(Color(0xFF3A2440), r * 0.8f, c + Offset(0f, -r * 0.3f))
      for (i in 0 until 7) {
        val a = -PI.toFloat() / 2f + (i - 3) * 0.45f + sin(time * 1.5f + o.variant + i) * 0.05f
        drawThorn(c + Offset(0f, -r * 0.3f), r * 1.2f, a)
      }
    }
  }
}

/** Is this NPC "lit": an attuned waystone, an unopened chest, an unlocked lair portal. */
private fun npcActive(g: GameEngine, n: Npc): Boolean = when (n.kind) {
  NpcKind.TREASURE_CHEST -> n.id !in g.openedChests
  NpcKind.LAIR_PORTAL -> g.lairOpen(n.lair!!)
  NpcKind.FOUNDRY_GATE -> g.hero.foundryUnlocked
  NpcKind.HIGHROAD_GATE -> g.hero.highroadUnlocked
  NpcKind.SHRINE -> n.id !in g.usedShrines
  NpcKind.LAIR_EXIT -> !g.world.isSealed(n.lair!!)
  NpcKind.WAYSTONE -> com.example.froddom.domain.Waystone.attuned(g.hero, n.waystone!!)
  NpcKind.ABBEY_POSTERN -> g.hero.cryptUnlocked && (g.enemies.none { it.type == EnemyType.GATEKEEPER_VESPER && it.alive } ||
    g.hero.causewayQuest.stage.ordinal >= com.example.froddom.domain.QuestStage.READY_TO_TURN_IN.ordinal)
  NpcKind.RIFT_STONE -> com.example.froddom.domain.Rifts.unlocked(g.hero)
  else -> true
}

fun DrawScope.drawNpc(
  kind: NpcKind, c: Offset, u: Float, ink: Stroke, time: Float, cryptOpen: Boolean = true,
  active: Boolean = true, variant: Int = 0, greet: Float = 99f, faceRight: Boolean = true, near: Boolean = false,
) {
  // Session 8: the hand-inked props, whose two frames are states (fire banked / roaring, chest shut /
  // open on its gold, waystone dormant / awake).
  // Session 26: three tiers of portal art: the Ancient Waystone's monolith (fast travel, below), the carved stone arch
  // (the permanent lair portals, both ends) and the freestanding vortex (temporary: a slain boss's way home, Rift exits).
  val portal = when (kind) {
    NpcKind.LAIR_PORTAL -> drawStonePortal(c, u, time, Lair.entries[variant], active, big = true)
    NpcKind.LAIR_EXIT -> drawStonePortal(c, u, time, Lair.entries[variant], active, big = false)
    NpcKind.TOWN_PORTAL -> drawVortexPortal(c, u, time, Palette.Gold)
    NpcKind.RIFT_EXIT -> drawVortexPortal(c, u, time, if (variant == 1) Palette.Gold else Color(0xFFB45CFF))
    else -> false
  }
  if (portal) return
  val prop = SpriteId.prop(kind)
  if (prop != null && SpriteBank.has(prop) && drawPropSprite(kind, prop, c, u, time, active, near)) return
  // Session 7: the hand-inked town folk (Garrick keeps his vector anvil, see drawGarrick).
  val sprite = SpriteId.of(kind)
  if (sprite != null && kind != NpcKind.BLACKSMITH && SpriteBank.has(sprite)) {
    shadow(c, u * 0.45f)
    val f = SpriteAnimation.frame(SpriteMotion(time, moving = false, facingRight = faceRight, sinceAction = greet, phase = sprite.ordinal * 0.37f))
    drawSprite(sprite, f, c, u)
    return
  }
  when (kind) {
    NpcKind.WAYSTONE -> drawWaystone(c, u, ink, time, active)
    NpcKind.TREASURE_CHEST -> drawTreasureChest(c, u, ink, time, opened = !active)
    NpcKind.LAIR_PORTAL -> drawPortal(c, u, ink, time, Lair.entries[variant], active, big = true)
    NpcKind.LAIR_EXIT -> drawPortal(c, u, ink, time, Lair.entries[variant], active, big = false)
    NpcKind.TOWN_PORTAL -> drawTownPortal(c, u, ink, time)
    NpcKind.STASH -> drawStashChest(c, u, ink, time)
    NpcKind.BLACKSMITH -> drawGarrick(c, u, ink, time, greet)
    NpcKind.CRYPT_ENTRANCE -> drawCryptDoor(c, u, ink, time, cryptOpen)
    NpcKind.CRYPT_EXIT, NpcKind.FOUNDRY_EXIT, NpcKind.HIGHROAD_EXIT, NpcKind.CAUSEWAY_EXIT -> drawCryptStairs(c, u, ink, time)
    NpcKind.ABBEY_POSTERN -> drawCryptDoor(c, u, ink, time, active)
    NpcKind.RIFT_STONE -> drawRiftStone(c, u, ink, time, active)
    NpcKind.RIFT_EXIT -> if (variant == 1) drawTownPortal(c, u, ink, time) else drawRiftPortal(c, u, ink, time)
    NpcKind.FOUNDRY_GATE -> drawRegionGate(c, u, ink, time, foundry = true, open = active)
    NpcKind.HIGHROAD_GATE -> drawRegionGate(c, u, ink, time, foundry = false, open = active)
    NpcKind.SHRINE -> drawShrine(c, u, ink, time, ShrineKind.entries[variant], active)
    NpcKind.CAMPFIRE -> {
      drawCircle(Color(0x44FFB347), u * (1.1f + 0.08f * sin(time * 7f)), c)
      for (i in 0 until 7) {
        val a = i / 7f * 2f * PI.toFloat()
        drawCircle(Color(0xFF7E7E7E), u * 0.13f, c + Offset(cos(a), sin(a) * 0.6f) * (u * 0.55f))
      }
      drawLine(LogDark, c + Offset(-u * 0.4f, u * 0.1f), c + Offset(u * 0.4f, -u * 0.05f), u * 0.16f, StrokeCap.Round)
      drawLine(Log, c + Offset(-u * 0.4f, -u * 0.05f), c + Offset(u * 0.4f, u * 0.1f), u * 0.16f, StrokeCap.Round)
      val flick = sin(time * 11f) * u * 0.06f
      val outer = Path().apply {
        moveTo(c.x - u * 0.35f, c.y); quadraticTo(c.x - u * 0.3f, c.y - u * 0.6f, c.x + flick, c.y - u * 1.0f)
        quadraticTo(c.x + u * 0.3f, c.y - u * 0.6f, c.x + u * 0.35f, c.y); close()
      }
      drawPath(outer, Color(0xFFF0582A))
      val inner = Path().apply {
        moveTo(c.x - u * 0.18f, c.y); quadraticTo(c.x - u * 0.15f, c.y - u * 0.35f, c.x - flick, c.y - u * 0.6f)
        quadraticTo(c.x + u * 0.15f, c.y - u * 0.35f, c.x + u * 0.18f, c.y); close()
      }
      drawPath(inner, Color(0xFFFFD34A))
    }
    NpcKind.ELDER -> {
      shadow(c, u * 0.45f)
      val bob = sin(time * 2f) * u * 0.02f
      val body = c + Offset(0f, -u * 0.45f + bob)
      drawLine(Color(0xFF6B4423), c + Offset(u * 0.45f, 0f), c + Offset(u * 0.55f, -u * 1.3f), u * 0.08f, StrokeCap.Round)
      drawCircle(Color(0xFF7FD860), u * 0.09f, c + Offset(u * 0.55f, -u * 1.35f))
      drawOval(Color(0xFF6E4B2A), Offset(body.x - u * 0.42f, body.y - u * 0.35f), Size(u * 0.84f, u * 0.8f))
      drawOval(Palette.Ink, Offset(body.x - u * 0.42f, body.y - u * 0.35f), Size(u * 0.84f, u * 0.8f), style = ink)
      val head = body + Offset(0f, -u * 0.5f)
      drawCircle(Color(0xFF9AA0A6), u * 0.32f, head)
      drawOval(Color.White, Offset(head.x - u * 0.08f, head.y - u * 0.32f), Size(u * 0.16f, u * 0.5f))
      drawOval(Color(0xFF222222), Offset(head.x - u * 0.24f, head.y - u * 0.25f), Size(u * 0.12f, u * 0.32f))
      drawOval(Color(0xFF222222), Offset(head.x + u * 0.12f, head.y - u * 0.25f), Size(u * 0.12f, u * 0.32f))
      drawCircle(Palette.Ink, u * 0.32f, head, style = ink)
      drawCircle(Color.Black, u * 0.05f, head + Offset(0f, u * 0.2f))
      // spectacles
      drawCircle(Palette.Gold, u * 0.07f, head + Offset(-u * 0.13f, -u * 0.02f), style = Stroke(u * 0.025f))
      drawCircle(Palette.Gold, u * 0.07f, head + Offset(u * 0.13f, -u * 0.02f), style = Stroke(u * 0.025f))
    }
    NpcKind.QUARTERMASTER -> {
      shadow(c, u * 0.45f)
      val body = c + Offset(0f, -u * 0.4f)
      for (i in 0 until 9) {
        val a = PI.toFloat() + i / 8f * PI.toFloat()
        drawThornSpike(body, u * 0.62f, a, Color(0xFF5A3A1E))
      }
      drawCircle(Color(0xFF8A5A30), u * 0.42f, body)
      drawCircle(Palette.Ink, u * 0.42f, body, style = ink)
      drawRect(Color(0xFFE8E2D0), Offset(body.x - u * 0.22f, body.y - u * 0.05f), Size(u * 0.44f, u * 0.42f))
      drawCircle(Color(0xFFF0C9A0), u * 0.22f, body + Offset(u * 0.18f, -u * 0.15f))
      drawCircle(Color.Black, u * 0.04f, body + Offset(u * 0.25f, -u * 0.2f))
      drawCircle(Color.Black, u * 0.05f, body + Offset(u * 0.38f, -u * 0.1f))
      drawCircle(Palette.Gold, u * 0.14f, body + Offset(-u * 0.55f, u * 0.2f))
      drawCircle(Palette.Ink, u * 0.14f, body + Offset(-u * 0.55f, u * 0.2f), style = Stroke(u * 0.03f))
    }
  }
}

internal fun DrawScope.drawThornSpike(center: Offset, len: Float, a: Float, color: Color) {
  val tip = center + Offset(cos(a), sin(a)) * len
  val side = Offset(-sin(a), cos(a)) * (len * 0.18f)
  val base = center + Offset(cos(a), sin(a)) * (len * 0.4f)
  val path = Path().apply { moveTo(base.x + side.x, base.y + side.y); lineTo(tip.x, tip.y); lineTo(base.x - side.x, base.y - side.y); close() }
  drawPath(path, color)
  drawPath(path, Palette.Ink, style = Stroke(len * 0.05f))
}

/** Session 12: which quest badge each town quest-giver wears ("?" beats "!"). */
fun townBadges(hero: HeroState): Map<NpcKind, QuestBadge> = buildMap {
  QuestBadges.of(hero, QuestGiver.ELDER)?.let { put(NpcKind.ELDER, it) }
  QuestBadges.of(hero, QuestGiver.QUARTERMASTER)?.let { put(NpcKind.QUARTERMASTER, it) }
  QuestBadges.of(hero, QuestGiver.BLACKSMITH)?.let { put(NpcKind.BLACKSMITH, it) }
}

/** A bobbing gold "!" or "?" whose bottom sits at [c]. */
private fun DrawScope.drawQuestBadge(badge: QuestBadge, c: Offset, u: Float, time: Float) {
  val at = c + Offset(0f, sin(time * 3f) * u * 0.08f)
  when (badge) {
    QuestBadge.AVAILABLE -> drawQuestMarker(at, u)
    QuestBadge.TURN_IN -> drawTurnInMarker(at, u)
  }
}

/** The gold "?": an inked hook over a dot, the same size as the "!" marker. */
private fun DrawScope.drawTurnInMarker(c: Offset, u: Float) {
  val hook = Path().apply {
    moveTo(c.x - u * 0.13f, c.y - u * 0.25f)
    cubicTo(c.x - u * 0.13f, c.y - u * 0.44f, c.x + u * 0.15f, c.y - u * 0.44f, c.x + u * 0.14f, c.y - u * 0.26f)
    cubicTo(c.x + u * 0.13f, c.y - u * 0.13f, c.x, c.y - u * 0.13f, c.x, c.y - u * 0.01f)
  }
  drawPath(hook, Palette.Ink, style = Stroke(u * 0.15f, cap = StrokeCap.Round))
  drawPath(hook, Palette.Gold, style = Stroke(u * 0.09f, cap = StrokeCap.Round))
  drawCircle(Palette.Gold, u * 0.07f, c + Offset(0f, u * 0.13f))
  drawCircle(Palette.Ink, u * 0.07f, c + Offset(0f, u * 0.13f), style = Stroke(u * 0.03f))
}

private fun DrawScope.drawQuestMarker(c: Offset, u: Float) {
  val path = Path().apply {
    moveTo(c.x - u * 0.12f, c.y - u * 0.35f); lineTo(c.x + u * 0.12f, c.y - u * 0.35f); lineTo(c.x + u * 0.06f, c.y); lineTo(c.x - u * 0.06f, c.y); close()
  }
  drawPath(path, Palette.Gold)
  drawPath(path, Palette.Ink, style = Stroke(u * 0.03f))
  drawCircle(Palette.Gold, u * 0.07f, c + Offset(0f, u * 0.13f))
  drawCircle(Palette.Ink, u * 0.07f, c + Offset(0f, u * 0.13f), style = Stroke(u * 0.03f))
}

private fun DrawScope.drawEnemy(e: Enemy, cam: Camera, ink: Stroke, hunted: Boolean = false) {
  val u = cam.unit
  val c = cam.s(e.pos)
  val r = e.type.radius * u
  val right = cos(e.facing) >= 0f
  val moving = e.state == AiState.CHASE || e.state == AiState.RETURN || e.state == AiState.LUNGING
  val bob = if (moving) abs(sin(e.animTime * 12f)) * u * 0.06f else 0f
  val squash = if (e.state == AiState.WINDUP) 1f - 0.12f * sin(e.animTime * 30f) else 1f
  shadow(c, r * 1.25f * enemySizeMul(e))
  // Session 7 Blighted Hunt: the hunted region's creatures seep violet blight.
  if (hunted) drawOval(Color(0x559B3ACF), Offset(c.x - r * 1.5f, c.y - r * 0.6f), Size(r * 3f, r * 1.2f))
  if (e.type == EnemyType.GRIMFANG) drawCircle(Color(0x449BD14A), r * (1.8f + 0.1f * sin(e.animTime * 4f)), c + Offset(0f, -r * 0.3f))
  if (e.type == EnemyType.ABBOT_HOLLOWBONE) drawCircle(Color(0x449B5ACF), r * (1.9f + 0.12f * sin(e.animTime * 3f)), c + Offset(0f, -r * 0.6f))
  if (e.type == EnemyType.FOREMAN_IRONWHISKER) drawCircle(Color(0x44FF8A2A), r * (1.9f + 0.12f * sin(e.animTime * 3f)), c + Offset(0f, -r * 0.6f))
  if (e.type == EnemyType.INQUISITOR_VANE) drawCircle(Color(0x44FFE08A), r * (2.0f + 0.12f * sin(e.animTime * 3f)), c + Offset(0f, -r * 0.8f))
  // Session 8: a Wing Warden carries its Lair Seal Key, glinting over a dark crimson aura.
  if (e.type.isWarden) drawCircle(Color(0x44C0303A), r * (1.9f + 0.12f * sin(e.animTime * 3f)), c + Offset(0f, -r * 0.6f))
  val clone = e.type == EnemyType.VANE_SHADOW
  if (e.minion && !clone) drawOval(Color(0x449BD14A), Offset(c.x - r * 1.2f, c.y - r * 0.45f), Size(r * 2.4f, r * 0.9f))
  // Session 13: Vane's Shadow Clones: a translucent violet double wreathed in smoke.
  if (clone) drawGlow(c + Offset(0f, -r * 0.8f), r * 2.4f, Color(0xFF9B3ACF), 0.55f)
  if (e.riftGuardian) drawCircle(Color(0x55C77DFF), r * (2.2f + 0.15f * sin(e.animTime * 4f)), c + Offset(0f, -r * 0.6f))
  if (e.isChampion) {
    val aura = Color(e.rank.color)
    val pulse = 1f + 0.08f * sin(e.animTime * 5f)
    drawOval(aura.copy(alpha = 0.28f), Offset(c.x - r * 1.6f * pulse, c.y - r * 0.7f * pulse), Size(r * 3.2f * pulse, r * 1.4f * pulse))
    drawOval(aura, Offset(c.x - r * 1.6f * pulse, c.y - r * 0.7f * pulse), Size(r * 3.2f * pulse, r * 1.4f * pulse), style = Stroke(u * 0.05f))
    drawCircle(aura.copy(alpha = 0.16f), r * 1.7f, c + Offset(0f, -r * 0.7f))
  }
  val sprite = SpriteId.of(e.type.art)
  // Dormant gargoyles hold still as statues: no breathing until something wakes them.
  val dormant = e.type == EnemyType.STONE_GARGOYLE && e.state == AiState.IDLE
  val motion = SpriteMotion(
    time = if (dormant) 0f else e.animTime, moving = e.moving, facingRight = right, sinceAction = e.sinceAction,
    telegraphing = e.state == AiState.WINDUP, hitFlash = e.hitFlash, phase = (e.id % 7) * 0.23f,
  )
  val sizeMul = enemySizeMul(e)
  val flashColor = if (e.type.isBoss || e.isChampion) Palette.Gold else if (clone) Color(0xFFC77DFF) else Color.White
  if (sprite != null && drawSprite(sprite, SpriteAnimation.frame(motion), c, u, sizeMul, flashColor, alpha = if (clone) 0.5f else 1f)) {
    if (clone) drawOval(Color(0x449B3ACF), Offset(c.x - r * 1.1f, c.y - u * sprite.heightTiles * sizeMul), Size(r * 2.2f, u * sprite.heightTiles * sizeMul))
  } else translate(c.x, c.y - bob) {
    // Session 26: the vector creatures lean into their stride like the sprites do.
    val lean = if (e.moving) SpriteAnimation.strideLean(e.animTime) else 0f
    rotate(if (right) lean else -lean, pivot = Offset.Zero) { scale(if (right) 1f else -1f, squash, pivot = Offset.Zero) {
      when (e.type.art) {
        EnemyType.BRIAR_RAT -> drawRat(r, ink, e.animTime)
        EnemyType.BRIAR_TOAD -> drawToad(r, ink)
        EnemyType.BRIAR_BOAR -> drawBoar(r, ink)
        EnemyType.GRIMFANG -> drawStoat(r, ink, e.enraged)
        EnemyType.ABBEY_RAT_KNIGHT -> drawRatKnight(r, ink, e.animTime)
        EnemyType.CANDLE_WRAITH -> drawCandleWraith(r, ink, e.animTime)
        EnemyType.STONE_GARGOYLE -> drawGargoyle(r, ink, awake = e.state != AiState.IDLE)
        EnemyType.ABBOT_HOLLOWBONE -> drawAbbot(r, ink, e.animTime, e.enraged)
        EnemyType.CLOCKWORK_SAPPER -> drawSapper(r, ink, e.animTime)
        EnemyType.CINDER_ELEMENTAL -> drawCinder(r, ink, e.animTime)
        EnemyType.BRASS_AUTOMATON -> drawAutomaton(r, ink, awake = e.state != AiState.IDLE, t = e.animTime)
        EnemyType.FOREMAN_IRONWHISKER -> drawForeman(r, ink, e.animTime, e.enraged)
        EnemyType.HEDGE_KNIGHT -> drawHedgeKnight(r, ink, e.animTime)
        EnemyType.OWL_MAGUS -> drawOwlMagus(r, ink, e.animTime)
        EnemyType.DREAD_BADGER -> drawDreadBadger(r, ink)
        EnemyType.INQUISITOR_VANE -> drawVane(r, ink, e.animTime, e.enraged)
        else -> drawBoar(r, ink) // wardens borrow another creature's art (EnemyType.art), so never reached
      }
    } }
  }
  if (e.type.isWarden) {
    val key = e.type.wardenKey!!
    val kp = c + Offset(u * 0.55f, -u * (if (sprite != null && SpriteBank.has(sprite)) sprite.heightTiles * sizeMul else 2.2f) + sin(e.animTime * 3f) * u * 0.06f)
    drawSealKeyGlyph(kp, u * 0.22f, key)
  }
  if (e.hitFlash > 0f && (sprite == null || !SpriteBank.has(sprite))) drawCircle(Color.White.copy(alpha = 0.5f), r * 1.1f, c + Offset(0f, -r * 0.5f))
  val top = if (sprite != null && SpriteBank.has(sprite)) u * sprite.heightTiles * sizeMul else r * 2.3f
  if (e.stunTimer > 0f) {
    for (i in 0 until 3) {
      val a = e.animTime * 5f + i * 2.1f
      drawCircle(Palette.Gold, u * 0.07f, c + Offset(cos(a) * r * 0.8f, -top + sin(a) * r * 0.25f))
    }
  }
  if (e.slowTimer > 0f) drawCircle(Color(0x6640A040), r * 1.2f, c, style = Stroke(u * 0.05f))
  if (e.venomStacks > 0) {
    // Session 21: Venom: one dripping green drop per stack, bobbing above the creature.
    for (i in 0 until e.venomStacks) {
      val x = (i - (e.venomStacks - 1) / 2f) * u * 0.2f
      val y = -top - u * 0.22f + sin(e.animTime * 4f + i) * u * 0.04f
      drawCircle(Color(0xFF9BE04A), u * 0.065f, c + Offset(x, y))
      drawCircle(Color(0xFF2B4A12), u * 0.065f, c + Offset(x, y), style = Stroke(u * 0.02f))
    }
  }
}

/** Session 11: the creature's size multiplier and the screen height (px) of its drawn top above its feet. */
private fun enemySizeMul(e: Enemy): Float = when {
  e.riftGuardian -> 1.25f
  e.type.alwaysNamed -> 1.35f
  e.type == EnemyType.VANE_SHADOW -> 0.9f
  e.minion -> 0.85f
  e.rank == MonsterRank.RARE -> 1.18f
  e.rank == MonsterRank.MAGIC -> 1.08f
  else -> 1f
}

private fun enemyTop(e: Enemy, u: Float): Float {
  val sprite = SpriteId.of(e.type.art)
  val sizeMul = enemySizeMul(e)
  val r = e.type.radius * u
  val top = if (sprite != null && SpriteBank.has(sprite)) u * sprite.heightTiles * sizeMul else r * 2.3f
  return maxOf(top, r * 2.4f)
}

/** Screen y of the top edge of [e]'s overhead health bar. */
private fun healthBarY(e: Enemy, cam: Camera): Float = cam.s(e.pos).y - enemyTop(e, cam.unit) - cam.unit * 0.1f

/**
 * Session 11: overhead health bars are drawn in their own pass after every body, so a packmate's sprite
 * or a wall drawn later in the y-sort can't hide them, and the champion name plate sits above the bar
 * (it used to be placed from the creature's radius, over the top of a tall sprite's bar).
 */
private fun DrawScope.drawEnemyHealthBar(e: Enemy, cam: Camera) {
  val u = cam.unit
  val c = cam.s(e.pos)
  val w = u * (if (e.rank == MonsterRank.RARE || e.type.isWarden) 1.3f else if (e.isChampion) 1.1f else 0.9f)
  val h = u * (if (e.isChampion) 0.15f else 0.12f)
  val bar = Offset(c.x - w / 2f, healthBarY(e, cam))
  drawRect(Palette.Ink, bar - Offset(2f, 2f), Size(w + 4f, h + 4f))
  drawRect(Color(0xFF5A1010), bar, Size(w, h))
  drawRect(if (e.isChampion) Color(e.rank.color) else Palette.Blood, bar, Size(w * (e.hp / e.maxHp).coerceIn(0f, 1f), h))
}

private fun DrawScope.drawRat(r: Float, ink: Stroke, t: Float) {
  val tail = Path().apply { moveTo(-r * 0.8f, -r * 0.4f); quadraticTo(-r * 1.8f, -r * (0.2f + 0.3f * sin(t * 8f)), -r * 2.0f, -r * 1.0f) }
  drawPath(tail, Color(0xFFE8A0A0), style = Stroke(r * 0.14f, cap = StrokeCap.Round))
  drawOval(Color(0xFF7C7469), Offset(-r, -r * 1.3f), Size(r * 2f, r * 1.3f))
  drawOval(Palette.Ink, Offset(-r, -r * 1.3f), Size(r * 2f, r * 1.3f), style = ink)
  for (i in 0 until 4) drawThornSpike(Offset(-r * 0.4f + i * r * 0.3f, -r * 1.0f), r * 0.9f, -PI.toFloat() / 2f - 0.3f + i * 0.15f, Color(0xFF4F8A35))
  drawCircle(Color(0xFF8C8478), r * 0.55f, Offset(r * 0.85f, -r * 0.85f))
  drawCircle(Palette.Ink, r * 0.55f, Offset(r * 0.85f, -r * 0.85f), style = ink)
  drawCircle(Color(0xFFE8A0A0), r * 0.25f, Offset(r * 0.6f, -r * 1.35f))
  drawCircle(Color(0xFFE02020), r * 0.12f, Offset(r * 1.05f, -r * 0.95f))
  drawCircle(Color(0xFF301010), r * 0.1f, Offset(r * 1.4f, -r * 0.75f))
}

private fun DrawScope.drawToad(r: Float, ink: Stroke) {
  drawOval(Color(0xFF5E8F3A), Offset(-r * 1.1f, -r * 1.3f), Size(r * 2.2f, r * 1.5f))
  drawOval(Palette.Ink, Offset(-r * 1.1f, -r * 1.3f), Size(r * 2.2f, r * 1.5f), style = ink)
  drawOval(Color(0xFFD8D890), Offset(-r * 0.6f, -r * 0.55f), Size(r * 1.4f, r * 0.55f))
  for (b in listOf(Offset(-r * 0.5f, -r * 1.0f), Offset(r * 0.1f, -r * 1.1f), Offset(-r * 0.1f, -r * 0.75f))) drawCircle(Color(0xFF3F6B25), r * 0.13f, b)
  for (x in listOf(r * 0.2f, r * 0.75f)) {
    drawCircle(Color(0xFFF2D43A), r * 0.24f, Offset(x, -r * 1.3f))
    drawCircle(Palette.Ink, r * 0.24f, Offset(x, -r * 1.3f), style = Stroke(r * 0.07f))
    drawCircle(Color.Black, r * 0.1f, Offset(x + r * 0.05f, -r * 1.3f))
  }
  drawArc(Palette.Ink, 10f, 120f, false, Offset(r * 0.1f, -r * 1.0f), Size(r * 1.0f, r * 0.4f), style = Stroke(r * 0.08f))
}

private fun DrawScope.drawBoar(r: Float, ink: Stroke) {
  drawOval(Color(0xFF6B4A32), Offset(-r * 1.1f, -r * 1.5f), Size(r * 2.1f, r * 1.4f))
  drawOval(Palette.Ink, Offset(-r * 1.1f, -r * 1.5f), Size(r * 2.1f, r * 1.4f), style = ink)
  for (i in 0 until 6) drawThornSpike(Offset(-r * 0.7f + i * r * 0.25f, -r * 1.35f), r * 0.6f, -PI.toFloat() / 2f - 0.4f + i * 0.08f, Color(0xFF3A2414))
  drawOval(Color(0xFF7A5640), Offset(r * 0.4f, -r * 1.3f), Size(r * 0.9f, r * 0.8f))
  drawOval(Palette.Ink, Offset(r * 0.4f, -r * 1.3f), Size(r * 0.9f, r * 0.8f), style = ink)
  drawOval(Color(0xFFD99A8A), Offset(r * 1.05f, -r * 1.05f), Size(r * 0.4f, r * 0.35f))
  val tusk = Path().apply { moveTo(r * 0.95f, -r * 0.65f); quadraticTo(r * 1.35f, -r * 0.55f, r * 1.4f, -r * 1.05f); lineTo(r * 1.2f, -r * 0.7f); close() }
  drawPath(tusk, Color(0xFFF7F0DC))
  drawPath(tusk, Palette.Ink, style = Stroke(r * 0.05f))
  drawCircle(Color(0xFFFF3A2A), r * 0.09f, Offset(r * 0.85f, -r * 1.1f))
  for (x in listOf(-r * 0.7f, -r * 0.2f, r * 0.3f, r * 0.7f)) drawRect(Color(0xFF3A2414), Offset(x - r * 0.1f, -r * 0.2f), Size(r * 0.2f, r * 0.25f))
}

private fun DrawScope.drawStoat(r: Float, ink: Stroke, enraged: Boolean) {
  val fur = if (enraged) Color(0xFF7A3A5A) else Color(0xFF6A5A70)
  val body = Path().apply {
    moveTo(-r * 1.6f, -r * 0.4f); quadraticTo(-r * 0.4f, -r * 1.8f, r * 0.9f, -r * 1.3f)
    quadraticTo(r * 1.3f, -r * 0.6f, r * 0.6f, -r * 0.1f); quadraticTo(-r * 0.4f, r * 0.1f, -r * 1.6f, -r * 0.4f); close()
  }
  drawPath(body, fur)
  drawPath(body, Palette.Ink, style = ink)
  drawLine(Color(0xFF2A1A2A), Offset(-r * 1.5f, -r * 0.4f), Offset(-r * 2.1f, -r * 0.9f), r * 0.28f, StrokeCap.Round)
  drawOval(Color(0xFFE8E0D0), Offset(r * 0.1f, -r * 0.9f), Size(r * 0.8f, r * 0.6f))
  drawCircle(fur, r * 0.55f, Offset(r * 0.95f, -r * 1.45f))
  drawCircle(Palette.Ink, r * 0.55f, Offset(r * 0.95f, -r * 1.45f), style = ink)
  drawCircle(Color(0xFFFF2020), r * 0.12f, Offset(r * 1.15f, -r * 1.55f))
  drawCircle(Color(0xFF9BD14A), r * 0.07f, Offset(r * 0.8f, -r * 1.55f))
  // crown of thorns
  for (i in 0 until 5) drawThornSpike(Offset(r * 0.95f, -r * 1.75f), r * 0.75f, -PI.toFloat() / 2f + (i - 2) * 0.35f, Color(0xFF4A2A4A))
  // fangs
  drawLine(Color.White, Offset(r * 1.25f, -r * 1.15f), Offset(r * 1.3f, -r * 0.95f), r * 0.07f)
  drawLine(Color.White, Offset(r * 1.4f, -r * 1.2f), Offset(r * 1.45f, -r * 1.0f), r * 0.07f)
}

/** What the hero is doing this frame, for the sprite (Session 26: shared with the web edition's read-only test hook). */
internal fun heroMotion(g: GameEngine): SpriteMotion {
  val spinning = g.cycloneTimer > 0f
  val leaping = g.leapProgress != null
  // Session 21: a 4-frame sheet runs in its Run frame (and dashes in it) and flinches into Hurt. Session 26: all four heroes
  // have one; the bear's leap and Cyclone keep his hammer-swing frame, whatever hits him meanwhile.
  val fourFrame = SpriteId.of(g.hero.heroClass).hasRunAndHurt
  return SpriteMotion(
    time = g.time, moving = g.walking && !leaping,
    // Fluff Cyclone: the bear whirls, flipping side to side 12 times a second in his swing pose.
    facingRight = if (spinning) floor(g.time * 12f).toInt() % 2 == 0 else cos(g.facing) >= 0f,
    sinceAction = if (spinning || leaping || (g.dashTimer > 0f && !fourFrame)) 0.06f else g.sinceAction, hitFlash = g.hurtFlash,
    runFrames = fourFrame, dashing = g.dashTimer > 0f && !leaping,
    hurt = fourFrame && !spinning && !leaping && (
      g.hurtFlash > 0f || g.sinceSmoke < SMOKE_POSE_HOLD || (g.sinceHurt < HURT_POSE_HOLD && g.sinceAction > SpriteAnimation.ACTION_HOLD)
    ),
  )
}

private fun DrawScope.drawHero(g: GameEngine, cam: Camera, ink: Stroke) {
  val u = cam.unit
  val c = cam.s(g.pos)
  val r = GameEngine.HERO_RADIUS * u
  val right = cos(g.facing) >= 0f
  val leap = g.leapProgress
  val bob = when {
    leap != null -> sin(leap * PI.toFloat()) * u * 1.3f
    g.walking && !SpriteBank.has(SpriteId.of(g.hero.heroClass)) -> abs(sin(g.time * 13f)) * u * 0.07f
    else -> 0f
  }
  shadow(c, r * (if (leap != null) 0.9f else 1.35f), alpha = if (leap != null) 0.7f else 1f)
  if (g.cycloneTimer > 0f) {
    for (i in 0 until 3) {
      val a = g.time * 14f + i * 2.1f
      drawArc(
        Color(0xFFF3E3BC).copy(alpha = 0.55f), degrees(a.toDouble()).toFloat(), 110f, false,
        Offset(c.x - u * GameEngine.CYCLONE_RADIUS * 0.85f, c.y - r - u * GameEngine.CYCLONE_RADIUS * 0.55f),
        Size(u * GameEngine.CYCLONE_RADIUS * 1.7f, u * GameEngine.CYCLONE_RADIUS * 1.1f), style = Stroke(u * 0.09f, cap = StrokeCap.Round),
      )
    }
  }
  if (g.shield > 0f) {
    drawCircle(Color(0x339FD8FF), r * 2.3f, c + Offset(0f, -r - bob))
    drawCircle(Color(0xFF9FD8FF), r * 2.3f, c + Offset(0f, -r - bob), style = Stroke(u * 0.045f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(u * 0.16f, u * 0.1f))))
  }
  if (g.inWard()) {
    drawCircle(Palette.Gold.copy(alpha = 0.18f), r * 2.4f, c + Offset(0f, -r))
    drawCircle(Palette.Gold, r * 2.4f, c + Offset(0f, -r), style = Stroke(u * 0.05f))
  }
  if (g.thornsTimer > 0f) {
    // Stuffing Roar's Thorns: a ring of bristling stitched spikes around the bear.
    val tc = c + Offset(0f, -r - bob)
    for (i in 0 until 12) {
      val a = i / 12f * 2f * PI.toFloat() + g.time * 0.8f
      val dir = Offset(cos(a), sin(a) * 0.75f)
      drawLine(Color(0xFFE8752A), tc + dir * (r * 1.9f), tc + dir * (r * 2.6f), u * 0.06f, StrokeCap.Round)
    }
  }
  val heroSprite = SpriteId.of(g.hero.heroClass)
  val motion = heroMotion(g)
  if (g.cloakTimer > 0f || g.lungeEvasionTimer > 0f) {
    // Session 21: cloaked: a soft plum shimmer round the weasel while an Evasion buff runs.
    drawCircle(Color(0xFF8E5A9A).copy(alpha = 0.18f + 0.06f * sin(g.time * 8f)), r * 2.1f, c + Offset(0f, -r - bob))
  }
  if (g.sureCrit) drawCircle(Palette.Gold.copy(alpha = 0.55f), r * 0.32f, c + Offset(r * 1.3f, -r * 3.2f - bob))
  val heroFlash = if (g.hero.heroClass == HeroClass.PALADIN) Palette.Gold else Color.White
  if (drawSprite(heroSprite, SpriteAnimation.frame(motion), c + Offset(0f, -bob), u, flashColor = heroFlash, alpha = if (g.cloakTimer > 0f) 0.62f else 1f)) {
    // drawn as a sprite
  } else translate(c.x, c.y - bob) {
    scale(if (right) 1f else -1f, 1f, pivot = Offset.Zero) {
      when (g.hero.heroClass) {
        HeroClass.PALADIN -> drawCatPaladin(r, ink)
        HeroClass.WARLOCK -> drawMoleWarlock(r, ink, g.time)
        HeroClass.TEDDY_GUARDIAN -> {
          if (g.cycloneTimer > 0f) rotate(sin(g.time * 30f) * 20f, pivot = Offset(0f, -r)) { drawTeddyGuardian(r, ink, g.time) }
          else drawTeddyGuardian(r, ink, g.time)
        }
        HeroClass.WEASEL_SKIRMISHER -> drawWeaselSkirmisher(r, ink, g.time)
      }
    }
  }
  if (g.chilled) {
    drawCircle(Color(0x558FDCFF), r * 1.5f, c + Offset(0f, -r))
    for (i in 0 until 4) {
      val a = g.time * 2f + i * 1.57f
      drawLine(Color(0xFFCFF4FF), c + Offset(cos(a) * r * 1.3f, -r + sin(a) * r * 1.3f), c + Offset(cos(a) * r * 1.7f, -r + sin(a) * r * 1.7f), u * 0.04f)
    }
  }
  // Facing pointer, so aim is readable.
  val tip = c + Offset(cos(g.facing), sin(g.facing)) * (u * 0.85f)
  drawCircle(Palette.Gold.copy(alpha = 0.7f), u * 0.06f, tip)
}

/** Portrait/body of the Ginger Cat Paladin, centred on the feet at (0,0), facing right. */
fun DrawScope.drawCatPaladin(r: Float, ink: Stroke) {
  // cape
  val cape = Path().apply { moveTo(-r * 0.5f, -r * 1.9f); lineTo(-r * 1.15f, -r * 0.1f); lineTo(r * 0.1f, -r * 0.2f); close() }
  drawPath(cape, Color(0xFFB8322A))
  drawPath(cape, Palette.Ink, style = ink)
  // body w/ armour
  drawOval(Color(0xFFF08A24), Offset(-r * 0.8f, -r * 1.8f), Size(r * 1.6f, r * 1.8f))
  drawOval(Color(0xFFC9D1D9), Offset(-r * 0.6f, -r * 1.55f), Size(r * 1.2f, r * 1.1f))
  drawOval(Palette.Ink, Offset(-r * 0.8f, -r * 1.8f), Size(r * 1.6f, r * 1.8f), style = ink)
  drawLine(Palette.Gold, Offset(0f, -r * 1.45f), Offset(0f, -r * 0.6f), r * 0.12f)
  drawLine(Palette.Gold, Offset(-r * 0.3f, -r * 1.1f), Offset(r * 0.3f, -r * 1.1f), r * 0.12f)
  // head
  val head = Offset(r * 0.15f, -r * 2.35f)
  for (dx in listOf(-r * 0.45f, r * 0.35f)) {
    val ear = Path().apply { moveTo(head.x + dx - r * 0.2f, head.y - r * 0.4f); lineTo(head.x + dx, head.y - r * 1.0f); lineTo(head.x + dx + r * 0.25f, head.y - r * 0.35f); close() }
    drawPath(ear, Color(0xFFF08A24))
    drawPath(ear, Palette.Ink, style = ink)
  }
  drawCircle(Color(0xFFF08A24), r * 0.7f, head)
  drawLine(Color(0xFFC0601A), head + Offset(-r * 0.2f, -r * 0.65f), head + Offset(-r * 0.1f, -r * 0.35f), r * 0.1f)
  drawLine(Color(0xFFC0601A), head + Offset(r * 0.1f, -r * 0.68f), head + Offset(r * 0.1f, -r * 0.38f), r * 0.1f)
  drawOval(Color(0xFFFFF1DC), Offset(head.x - r * 0.05f, head.y - r * 0.05f), Size(r * 0.75f, r * 0.55f))
  drawCircle(Palette.Ink, r * 0.7f, head, style = ink)
  drawCircle(Color(0xFF2A7A2A), r * 0.13f, head + Offset(r * 0.32f, -r * 0.15f))
  drawCircle(Color.Black, r * 0.07f, head + Offset(r * 0.36f, -r * 0.15f))
  drawCircle(Color(0xFFE87A9A), r * 0.08f, head + Offset(r * 0.62f, r * 0.08f))
  drawLine(Palette.Ink, head + Offset(r * 0.6f, r * 0.15f), head + Offset(r * 1.0f, r * 0.05f), r * 0.03f)
  drawLine(Palette.Ink, head + Offset(r * 0.6f, r * 0.2f), head + Offset(r * 1.0f, r * 0.3f), r * 0.03f)
  // sword
  rotate(-35f, pivot = Offset(r * 0.8f, -r * 0.9f)) {
    drawRect(Color(0xFFE6EBF0), Offset(r * 0.72f, -r * 2.9f), Size(r * 0.18f, r * 2.0f))
    drawRect(Palette.Ink, Offset(r * 0.72f, -r * 2.9f), Size(r * 0.18f, r * 2.0f), style = Stroke(r * 0.06f))
    drawRect(Palette.Gold, Offset(r * 0.45f, -r * 0.95f), Size(r * 0.72f, r * 0.14f))
    drawRect(Color(0xFF6B4423), Offset(r * 0.73f, -r * 0.82f), Size(r * 0.16f, r * 0.35f))
  }
}

/** Portrait/body of the Mole Warlock, centred on the feet at (0,0), facing right. */
fun DrawScope.drawMoleWarlock(r: Float, ink: Stroke, time: Float) {
  // staff
  drawLine(Color(0xFF5A3A1E), Offset(r * 0.95f, -r * 0.1f), Offset(r * 1.15f, -r * 3.1f), r * 0.16f, StrokeCap.Round)
  drawCircle(Palette.Void.copy(alpha = 0.35f), r * (0.55f + 0.08f * sin(time * 5f)), Offset(r * 1.15f, -r * 3.25f))
  drawCircle(Palette.Void, r * 0.28f, Offset(r * 1.15f, -r * 3.25f))
  drawCircle(Palette.Ink, r * 0.28f, Offset(r * 1.15f, -r * 3.25f), style = Stroke(r * 0.06f))
  // robe
  val robe = Path().apply { moveTo(-r * 0.9f, 0f); lineTo(-r * 0.55f, -r * 1.9f); lineTo(r * 0.6f, -r * 1.9f); lineTo(r * 0.9f, 0f); close() }
  drawPath(robe, Color(0xFF4B2C7A))
  drawPath(robe, Palette.Ink, style = ink)
  drawLine(Palette.Gold, Offset(-r * 0.75f, -r * 0.15f), Offset(r * 0.75f, -r * 0.15f), r * 0.1f)
  for (i in 0 until 3) drawCircle(Palette.Gold, r * 0.07f, Offset(-r * 0.3f + i * r * 0.3f, -r * 0.9f))
  // head (mole)
  val head = Offset(r * 0.1f, -r * 2.3f)
  drawCircle(Color(0xFF3B3236), r * 0.68f, head)
  drawCircle(Palette.Ink, r * 0.68f, head, style = ink)
  // hood
  drawArc(Color(0xFF3A2160), 180f, 180f, true, Offset(head.x - r * 0.8f, head.y - r * 0.85f), Size(r * 1.6f, r * 1.3f))
  val tip = Path().apply { moveTo(head.x - r * 0.6f, head.y - r * 0.5f); lineTo(head.x - r * 1.2f, head.y - r * 1.3f); lineTo(head.x - r * 0.1f, head.y - r * 0.8f); close() }
  drawPath(tip, Color(0xFF3A2160))
  drawPath(tip, Palette.Ink, style = Stroke(r * 0.06f))
  drawArc(Palette.Ink, 180f, 180f, true, Offset(head.x - r * 0.8f, head.y - r * 0.85f), Size(r * 1.6f, r * 1.3f), style = ink)
  // pink star nose + tiny eye + claws
  drawCircle(Color(0xFFF49AB0), r * 0.2f, head + Offset(r * 0.72f, r * 0.12f))
  for (i in 0 until 5) {
    val a = i / 5f * 2f * PI.toFloat()
    drawCircle(Color(0xFFF49AB0), r * 0.08f, head + Offset(r * 0.72f, r * 0.12f) + Offset(cos(a), sin(a)) * (r * 0.2f))
  }
  drawCircle(Color.Black, r * 0.06f, head + Offset(r * 0.35f, -r * 0.1f))
  drawOval(Color(0xFFF2C6CF), Offset(r * 0.6f, -r * 1.35f), Size(r * 0.42f, r * 0.3f))
}

private fun DrawScope.drawItemGlyph(slot: Int, c: Offset, s: Float, col: Color) {
  val path = Path().apply { moveTo(c.x, c.y - s); lineTo(c.x + s * 0.8f, c.y); lineTo(c.x, c.y + s * 0.6f); lineTo(c.x - s * 0.8f, c.y); close() }
  drawPath(path, col)
  drawPath(path, Palette.Ink, style = Stroke(s * 0.15f))
  drawCircle(Color.White.copy(alpha = 0.7f), s * 0.18f, c + Offset(-s * 0.2f, -s * 0.3f))
}

private fun DrawScope.drawFx(kind: FxKind, c: Offset, angle: Float, r: Float, p: Float, u: Float) {
  val fade = 1f - p
  when (kind) {
    FxKind.SHADOW_STEP -> {
      // Session 13: Vane's violet smoke: a puff of soot-violet blobs swelling and thinning out.
      for (i in 0 until 7) {
        val a = i / 7f * 2f * PI.toFloat() + p * 1.5f
        val d = r * (0.3f + 0.7f * p)
        drawCircle(Color(0xFF5A2A7A).copy(alpha = 0.55f * fade), r * (0.35f + 0.25f * p), c + Offset(cos(a) * d, sin(a) * d * 0.6f - r * 0.4f))
      }
      drawCircle(Color(0xFFC77DFF).copy(alpha = 0.5f * fade), r * (0.4f + 0.8f * p), c + Offset(0f, -r * 0.4f), style = Stroke(u * 0.08f))
    }
    FxKind.VIPER -> {
      // Session 21: two crossing dirk slashes in a narrow arc (steel-white over a plum smear).
      val deg = degrees(angle.toDouble()).toFloat()
      drawArc(Color(0xFF7A3E6E).copy(alpha = 0.35f * fade), deg - 50f, 100f, true, Offset(c.x - r, c.y - r), Size(r * 2, r * 2))
      for (k in 0 until 2) {
        val rr = r * (0.75f + 0.25f * k)
        val sweep = 84f * (0.5f + 0.5f * p)
        drawCrescent(c, rr, radians((deg - 48f + 14f * k + sweep / 2f).toDouble()).toFloat(), sweep, 0.2f, Color.White, fade)
      }
    }
    FxKind.LUNGE -> {
      // Session 21: a violet-black streak along the lunge's lane, with trailing smoke wisps.
      val dir = Offset(cos(angle), sin(angle))
      val end = c + dir * r
      drawLine(Color(0xFF3A1E3E).copy(alpha = 0.6f * fade), c, end, u * 0.55f * fade + 1f, StrokeCap.Round)
      drawLine(Color(0xFFE8D8F0).copy(alpha = fade), c, end, u * 0.1f, StrokeCap.Round)
      for (i in 0 until 4) drawCircle(Color(0xFF8E7A94).copy(alpha = 0.4f * fade), u * (0.25f + 0.2f * p), c + dir * (r * i / 4f) + Offset(0f, -u * 0.2f))
    }
    FxKind.SMOKE -> {
      for (i in 0 until 8) {
        val a = i / 8f * 2f * PI.toFloat()
        val d = r * (0.2f + 0.8f * p)
        drawCircle(Color(0xFF9A8CA0).copy(alpha = 0.5f * fade), u * (0.4f + 0.4f * p), c + Offset(cos(a) * d, sin(a) * d * 0.7f - u * 0.4f))
      }
    }
    FxKind.RIFT_BURST -> {
      drawGlow(c, r * (0.6f + p), Color(0xFFB45CFF), 0.6f * fade)
      for (i in 0 until 8) {
        val a = i / 8f * 2f * PI.toFloat() + 0.3f
        drawLine(Color(0xFFFFE6A0).copy(alpha = fade), c + Offset(cos(a), sin(a)) * (r * 0.3f * p), c + Offset(cos(a), sin(a)) * (r * (0.5f + 0.7f * p)), u * 0.07f, StrokeCap.Round)
      }
    }
    FxKind.CLEAVE -> {
      val start = degrees(angle.toDouble()).toFloat() - 72f
      // Session 26: a faint wedge under a tapered golden sickle that follows the blade round.
      val sweep = 144f * (0.4f + 0.6f * p)
      val mid = radians((start + sweep / 2f).toDouble()).toFloat()
      drawArc(Palette.Gold.copy(alpha = 0.28f * fade), start, sweep, true, Offset(c.x - r, c.y - r), Size(r * 2, r * 2))
      drawCrescent(c, r, mid, sweep, 0.34f, Palette.Gold, 0.75f * fade)
      drawCrescent(c, r, mid, sweep * 0.9f, 0.16f, Color.White, fade)
    }
    FxKind.SLAM -> {
      drawCircle(Palette.Gold.copy(alpha = 0.35f * fade), r * p, c)
      drawCircle(Color.White.copy(alpha = fade), r * p, c, style = Stroke(u * 0.15f * fade + 1f))
      for (i in 0 until 8) {
        val a = i / 8f * 2f * PI.toFloat()
        drawLine(Palette.Gold.copy(alpha = fade), c + Offset(cos(a), sin(a)) * (r * p * 0.5f), c + Offset(cos(a), sin(a)) * (r * p), u * 0.08f)
      }
    }
    FxKind.NOVA -> {
      drawCircle(Palette.Void.copy(alpha = 0.35f * fade), r * p, c)
      drawCircle(Color(0xFFE0B0FF).copy(alpha = fade), r * p, c, style = Stroke(u * 0.12f))
    }
    FxKind.DASH -> {
      for (i in 0 until 3) {
        val back = c - Offset(cos(angle), sin(angle)) * (u * (0.4f + i * 0.4f))
        drawLine(Color.White.copy(alpha = fade * 0.6f), back + Offset(0f, -u * (0.3f + i * 0.2f)), back + Offset(-cos(angle) * u * 0.6f, -u * (0.3f + i * 0.2f)), u * 0.06f)
      }
    }
    FxKind.BLINK -> {
      drawOval(Color(0xFF5A3A1E).copy(alpha = fade), Offset(c.x - u * 0.7f, c.y - u * 0.25f), Size(u * 1.4f, u * 0.5f))
      for (i in 0 until 6) {
        val a = i / 6f * 2f * PI.toFloat()
        drawCircle(Color(0xFF8A6A40).copy(alpha = fade), u * 0.1f, c + Offset(cos(a) * u * 0.8f * p, -abs(sin(a)) * u * 0.8f * p))
      }
    }
    FxKind.LEVEL_UP -> {
      drawCircle(Palette.Gold.copy(alpha = 0.3f * fade), r * (0.5f + p), c + Offset(0f, -u * 0.5f))
      drawRect(Palette.Gold.copy(alpha = 0.35f * fade), Offset(c.x - u * 0.5f, c.y - u * 4f * p - u), Size(u, u * 4f * p + u))
    }
    FxKind.HEAL -> {
      for (i in 0 until 5) {
        val a = i / 5f * 2f * PI.toFloat()
        val pt = c + Offset(cos(a) * r * 0.6f, -u * 1.5f * p - u * 0.3f)
        drawLine(Color(0xFF6BFF7A).copy(alpha = fade), pt - Offset(u * 0.1f, 0f), pt + Offset(u * 0.1f, 0f), u * 0.05f)
        drawLine(Color(0xFF6BFF7A).copy(alpha = fade), pt - Offset(0f, u * 0.1f), pt + Offset(0f, u * 0.1f), u * 0.05f)
      }
    }
    FxKind.BOSS_SLAM -> {
      drawCircle(Color(0xFF9BD14A).copy(alpha = 0.45f * fade), r * (0.6f + 0.4f * p), c)
      drawCircle(Color(0xFF4A2A4A).copy(alpha = fade), r * (0.6f + 0.4f * p), c, style = Stroke(u * 0.15f))
    }
    FxKind.BASH -> {
      val start = degrees(angle.toDouble()).toFloat() - 56f
      drawArc(Color(0xFFFFB05A).copy(alpha = 0.22f * fade), start, 112f, true, Offset(c.x - r, c.y - r), Size(r * 2, r * 2))
      drawCrescent(c, r, angle, 112f * (0.5f + 0.5f * p), 0.36f, Color(0xFFFFB05A), 0.7f * fade)
      drawCrescent(c, r, angle, 100f * (0.5f + 0.5f * p), 0.16f, Color(0xFFFFF1D8), fade)
      val tip = c + Offset(cos(angle), sin(angle)) * (r * (0.5f + 0.4f * p))
      drawButton(tip, u * 0.32f * (1f + 0.3f * p), Color(0xFFD9534F).copy(alpha = fade))
    }
    FxKind.CYCLONE -> {
      for (i in 0 until 4) {
        val a = angle + i * PI.toFloat() / 2f
        drawArc(
          Color.White.copy(alpha = 0.5f * fade), degrees(a.toDouble()).toFloat(), 70f, false,
          Offset(c.x - r, c.y - r * 0.7f), Size(r * 2, r * 1.4f), style = Stroke(u * 0.1f, cap = StrokeCap.Round),
        )
      }
      for (i in 0 until 6) {
        val a = angle * 1.3f + i
        drawCircle(Color(0xFFF3E3BC).copy(alpha = fade), u * 0.07f, c + Offset(cos(a) * r * 0.9f, sin(a) * r * 0.6f - u * 0.4f))
      }
    }
    FxKind.STITCH -> {
      drawCircle(Color(0xFF9FD8FF).copy(alpha = 0.35f * fade), r * (0.6f + 0.5f * p), c + Offset(0f, -u * 0.5f))
      for (i in 0 until 8) {
        val a = i / 8f * 2f * PI.toFloat() + p * 2f
        val q = c + Offset(cos(a) * r * 0.8f, sin(a) * r * 0.5f - u * 0.5f)
        drawLine(Color.White.copy(alpha = fade), q - Offset(u * 0.08f, u * 0.08f), q + Offset(u * 0.08f, u * 0.08f), u * 0.04f)
        drawLine(Color.White.copy(alpha = fade), q - Offset(u * 0.08f, -u * 0.08f), q + Offset(u * 0.08f, -u * 0.08f), u * 0.04f)
      }
    }
    FxKind.BELLY_FLOP -> {
      drawCircle(Color(0xFFC9A27A).copy(alpha = 0.4f * fade), r * (0.4f + 0.6f * p), c)
      drawCircle(Color.White.copy(alpha = fade), r * (0.4f + 0.6f * p), c, style = Stroke(u * 0.12f * fade + 1f))
      for (i in 0 until 10) {
        val a = i / 10f * 2f * PI.toFloat()
        drawCircle(Color(0xFFF3E3BC).copy(alpha = fade), u * 0.09f, c + Offset(cos(a) * r * p, sin(a) * r * p * 0.6f - u * 0.6f * sin(p * PI.toFloat())))
      }
    }
    FxKind.BONE_NOVA -> {
      drawCircle(Color(0xFF9B5ACF).copy(alpha = 0.4f * fade), r * (0.5f + 0.5f * p), c)
      drawCircle(Color(0xFFEDE6D2).copy(alpha = fade), r * (0.5f + 0.5f * p), c, style = Stroke(u * 0.14f))
    }
    FxKind.SHADOW_SLAM -> {
      drawCircle(Color(0xFF1A0A2A).copy(alpha = 0.6f * fade), r * (0.7f + 0.3f * p), c)
      for (i in 0 until 7) {
        val a = i / 7f * 2f * PI.toFloat()
        drawLine(Color(0xFF9B5ACF).copy(alpha = fade), c, c + Offset(cos(a), sin(a)) * (r * (0.4f + 0.7f * p)), u * 0.08f)
      }
    }
    FxKind.STEAM -> {
      for (i in 0 until 10) {
        val a = i / 10f * 2f * PI.toFloat() + p
        drawCircle(Color(0xFFE8E8E8).copy(alpha = 0.55f * fade), u * (0.3f + 0.4f * p), c + Offset(cos(a), sin(a) * 0.6f) * (r * p))
      }
      drawCircle(Color(0xFFFFB03A).copy(alpha = 0.3f * fade), r * p, c)
    }
    FxKind.JUDGEMENT -> {
      drawCircle(Palette.Gold.copy(alpha = 0.35f * fade), r * (0.4f + 0.6f * p), c)
      drawCircle(Color.White.copy(alpha = fade), r * (0.4f + 0.6f * p), c, style = Stroke(u * 0.12f * fade + 1f))
      drawRect(Color(0xFFFFF3C0).copy(alpha = 0.6f * fade), Offset(c.x - u * 0.3f, c.y - u * 6f), Size(u * 0.6f, u * 6f))
    }
    FxKind.SHRINE -> {
      drawCircle(Color.White.copy(alpha = 0.4f * fade), r * p, c)
      drawCircle(Palette.Gold.copy(alpha = fade), r * p, c, style = Stroke(u * 0.1f))
      drawRect(Color(0xFFFFF3C0).copy(alpha = 0.4f * fade), Offset(c.x - u * 0.4f, c.y - u * 4f * p), Size(u * 0.8f, u * 4f * p))
    }
    FxKind.SMASH -> {
      for (i in 0 until 7) {
        val a = i / 7f * 2f * PI.toFloat()
        val q = c + Offset(cos(a), sin(a) * 0.7f) * (r * (0.3f + p)) + Offset(0f, -u * 0.4f * (1f - (2f * p - 1f) * (2f * p - 1f)))
        drawRect(Color(0xFF9A6A38).copy(alpha = fade), q, Size(u * 0.14f, u * 0.08f))
      }
    }
    FxKind.LANCE -> {
      // r is the beam's length on screen: a white-hot core in a golden sheath, thinning as it fades.
      val dir = Offset(cos(angle), sin(angle))
      val from = c + Offset(0f, -u * 0.45f) + dir * (u * 0.4f)
      val to = c + Offset(0f, -u * 0.45f) + dir * r
      drawLine(Palette.Gold.copy(alpha = 0.45f * fade), from, to, u * (0.9f * fade + 0.2f), StrokeCap.Round)
      drawLine(Color(0xFFFFF3C0).copy(alpha = fade), from, to, u * (0.35f * fade + 0.08f), StrokeCap.Round)
      drawCircle(Color.White.copy(alpha = fade), u * 0.35f * (1f + p), to)
    }
    FxKind.WARD_PULSE -> {
      drawCircle(Palette.Gold.copy(alpha = 0.5f * fade), r * (0.3f + 0.7f * p), c, style = Stroke(u * 0.1f * fade + 1f))
    }
    FxKind.ROAR -> {
      for (k in 0 until 3) {
        val q = ((p + k * 0.22f) % 1f)
        drawCircle(Color(0xFFE8752A).copy(alpha = 0.7f * (1f - q) * fade), r * (1f - q * 0.8f), c + Offset(0f, -u * 0.4f), style = Stroke(u * 0.12f))
      }
      drawCircle(Color(0xFF9FD8FF).copy(alpha = 0.3f * fade), u * 1.1f, c + Offset(0f, -u * 0.5f))
    }
    FxKind.DEATH_PUFF -> {
      for (i in 0 until 6) {
        val a = i / 6f * 2f * PI.toFloat()
        drawCircle(Color(0xFFCCCCCC).copy(alpha = fade * 0.8f), u * 0.2f * (1f + p), c + Offset(cos(a), sin(a)) * (r * p))
      }
    }
  }
}

// =====================================================================================
// Light
// =====================================================================================

internal fun DrawScope.drawFlame(base: Offset, h: Float, time: Float) {
  val flick = sin(time * 13f) * h * 0.08f
  val outer = Path().apply {
    moveTo(base.x - h * 0.32f, base.y); quadraticTo(base.x - h * 0.3f, base.y - h * 0.6f, base.x + flick, base.y - h)
    quadraticTo(base.x + h * 0.3f, base.y - h * 0.6f, base.x + h * 0.32f, base.y); close()
  }
  drawPath(outer, Color(0xFFF0582A))
  val inner = Path().apply {
    moveTo(base.x - h * 0.15f, base.y); quadraticTo(base.x - h * 0.13f, base.y - h * 0.35f, base.x - flick, base.y - h * 0.6f)
    quadraticTo(base.x + h * 0.13f, base.y - h * 0.35f, base.x + h * 0.15f, base.y); close()
  }
  drawPath(inner, Color(0xFFFFD34A))
}

// =====================================================================================
// Sunken Abbey Crypts
// =====================================================================================

private val Flag1 = Color(0xFF5C5762)
private val Flag2 = Color(0xFF65606B)
private val Mortar = Color(0xFF3E3A44)
private val WallFace = Color(0xFF4C4553)
private val WallFaceDark = Color(0xFF3A3440)
private val Rock = Color(0xFF17141B)

/** One crypt tile: flagstone floor, a brick wall face (rock with floor below it), or bare dark rock. */
/** Floor / wall colours for each underground area: the crypt's grey flags, the Den's earth, the Sanctum's bone. */
private class DungeonPalette(val flag1: Color, val flag2: Color, val mortar: Color, val face: Color, val faceDark: Color, val cap: Color)

private val CryptPalette = DungeonPalette(Flag1, Flag2, Mortar, WallFace, WallFaceDark, Color(0xFF6A6272))
private val DenPalette = DungeonPalette(
  Color(0xFF5A4232), Color(0xFF634A38), Color(0xFF3E2C20), Color(0xFF4A3424), Color(0xFF34241A), Color(0xFF5E7A3A),
)
private val FoundryPalette = DungeonPalette(
  Color(0xFF5E4A40), Color(0xFF66524A), Color(0xFF3A2C26), Color(0xFF6A3A2A), Color(0xFF4A2418), Color(0xFFC9963A),
)
private val HighroadPalette = DungeonPalette(
  Color(0xFF8E8A7E), Color(0xFF969284), Color(0xFF5E5A50), Color(0xFF2E4A26), Color(0xFF1E3318), Color(0xFF4A6A3A),
)
// Session 13: the Shattered Crown Rift biomes (a violet-capped, shard-cracked twin of each region's stone).
private val RiftThornPalette = DungeonPalette(
  Color(0xFF4A3E34), Color(0xFF52463A), Color(0xFF2E2620), Color(0xFF3A2A40), Color(0xFF24182A), Color(0xFF9B5ACF),
)
private val RiftBonePalette = DungeonPalette(
  Color(0xFF5A5468), Color(0xFF625C70), Color(0xFF3A3448), Color(0xFF3E3050), Color(0xFF281E36), Color(0xFFC7B8E8),
)
private val RiftCogPalette = DungeonPalette(
  Color(0xFF574448), Color(0xFF5F4C50), Color(0xFF34262A), Color(0xFF5A2E40), Color(0xFF3A1A2A), Color(0xFFE0A04A),
)
private val RiftBlightPalette = DungeonPalette(
  Color(0xFF6A6474), Color(0xFF726C7C), Color(0xFF44404E), Color(0xFF2E2A44), Color(0xFF1C1A2E), Color(0xFFB45CFF),
)
private val RiftVoidPalette = DungeonPalette(
  Color(0xFF221A2E), Color(0xFF261E32), Color(0xFF16101E), Color(0xFF1A1224), Color(0xFF100A18), Color(0xFF3A2A4A),
)

/**
 * Session 13: the Abbey Causeway: mossy pilgrim flagstones over a dark fen. Every tile off the causeway is
 * murky water with reeds and lily pads (not brick), so the bridges read as bridges.
 */
private fun DrawScope.drawCausewayTile(world: World, ix: Int, iy: Int, h: Int, tl: Offset, sz: Size, u: Float) {
  if (world.isCryptFloor(ix, iy)) {
    drawRect(if ((ix + iy) % 2 == 0) Color(0xFF8A8670) else Color(0xFF928D76), tl, sz)
    drawRect(Color(0xFF5E5A48), tl, Size(u, u), style = Stroke(u * 0.04f))
    if ((h ushr 4) % 5 == 0) drawCircle(Color(0xFF5E7A3A), u * 0.16f, tl + Offset(u * 0.3f, u * 0.7f)) // moss
    if ((h ushr 7) % 9 == 0) drawLine(Color(0xFF4A6A2A), tl + Offset(u * 0.6f, u * 0.9f), tl + Offset(u * 0.7f, u * 0.4f), u * 0.05f) // weed
    // A drowned edge where the stone meets the water.
    if (world.isSolidTile(ix, iy + 1)) drawRect(Color(0x66203020), Offset(tl.x, tl.y + u * 0.8f), Size(u + 1f, u * 0.2f))
    if (world.isSolidTile(ix, iy - 1)) drawRect(Color(0x55000000), tl, Size(u + 1f, u * 0.2f))
    return
  }
  drawRect(if ((h ushr 2) % 3 == 0) Color(0xFF233A30) else Color(0xFF1E342A), tl, sz)
  if ((h ushr 5) % 7 == 0) drawOval(Color(0xFF3E6A34), tl + Offset(u * 0.2f, u * 0.4f), Size(u * 0.4f, u * 0.25f)) // lily pad
  if ((h ushr 8) % 6 == 0) {
    for (k in 0 until 3) drawLine(Color(0xFF5A7A3A), tl + Offset(u * (0.5f + k * 0.12f), u * 0.95f), tl + Offset(u * (0.45f + k * 0.15f), u * 0.35f), u * 0.04f) // reeds
  }
  if ((h ushr 11) % 13 == 0) drawLine(Color(0x334A8A7A), tl + Offset(u * 0.1f, u * 0.5f), tl + Offset(u * 0.6f, u * 0.5f), u * 0.04f) // ripple
}

/**
 * Session 13 / 15: Oakhaven's Rift Stone, an ink-and-watercolor obelisk to match the Ancient Waystone: a carved,
 * mossy two-step plinth, a bevelled monolith (lit left facet, shadowed right) split by a shard-crack, carved runes
 * on its face, and, once the Crown is reforged, violet rune glyphs floating round it and arcane embers orbiting
 * through (behind, then in front of) the stone.
 */
private fun DrawScope.drawRiftStone(c: Offset, u: Float, ink: Stroke, time: Float, awake: Boolean) {
  val violet = Color(0xFFB45CFF)
  val pale = Color(0xFFE6C8FF)
  val pulse = 0.5f + 0.5f * sin(time * 2.2f)
  // Watercolor ground wash and shadow.
  drawOval(Color(0x2E5A4A70), Offset(c.x - u * 1.15f, c.y - u * 0.42f), Size(u * 2.3f, u * 0.84f))
  shadow(c, u * 0.9f, u * 0.3f)
  if (awake) {
    drawGlow(c + Offset(0f, -u * 1.45f), u * (2.1f + 0.2f * sin(time * 3f)), violet, 0.34f)
    drawGlow(c + Offset(0f, -u * 0.2f), u * 1.2f, violet, 0.22f + 0.08f * pulse)
  }
  // Arcane embers: an ellipse round the stone; the far half is drawn before the stone, the near half after.
  val emberCount = 7
  fun emberAt(i: Int): Pair<Offset, Boolean> {
    val a = time * 1.25f + i * (2f * PI.toFloat() / emberCount)
    val lift = u * (0.95f + 0.6f * ((i % 3) / 2f)) + sin(time * 1.7f + i) * u * 0.08f
    return Offset(c.x + cos(a) * u * 0.98f, c.y - lift + sin(a) * u * 0.3f) to (sin(a) < 0f)
  }
  fun drawEmber(i: Int, far: Boolean) {
    val (p, _) = emberAt(i)
    val a = time * 1.25f + i * (2f * PI.toFloat() / emberCount)
    val tail = Offset(-sin(a) * u * 0.98f, cos(a) * u * 0.3f) * -0.16f
    val k = if (far) 0.45f else 1f
    drawLine(violet.copy(alpha = 0.45f * k), p, p + tail, u * 0.05f, StrokeCap.Round)
    drawGlow(p, u * 0.22f, violet, 0.6f * k)
    drawCircle(pale.copy(alpha = k), u * (if (far) 0.04f else 0.055f), p)
  }
  if (awake) for (i in 0 until emberCount) if (emberAt(i).second) drawEmber(i, far = true)

  // ---- The carved plinth: a broad lower slab and a narrower upper step, block-jointed and mossy.
  val stoneTop = Color(0xFFA29D93)
  val stoneSide = Color(0xFF7C776F)
  val lowTl = Offset(c.x - u * 0.82f, c.y - u * 0.34f)
  drawRoundRect(stoneSide, lowTl, Size(u * 1.64f, u * 0.4f), androidx.compose.ui.geometry.CornerRadius(u * 0.05f))
  drawRect(stoneTop, lowTl, Size(u * 1.64f, u * 0.11f))
  for (k in 1..3) {
    val x = lowTl.x + u * 1.64f * k / 4f + (if (k == 2) u * 0.06f else 0f)
    drawLine(Color(0xFF5E5A54), Offset(x, lowTl.y + u * 0.11f), Offset(x, lowTl.y + u * 0.4f), u * 0.025f)
  }
  drawRoundRect(Palette.Ink, lowTl, Size(u * 1.64f, u * 0.4f), androidx.compose.ui.geometry.CornerRadius(u * 0.05f), style = ink)
  val upTl = Offset(c.x - u * 0.62f, c.y - u * 0.64f)
  drawRoundRect(Color(0xFF878279), upTl, Size(u * 1.24f, u * 0.32f), androidx.compose.ui.geometry.CornerRadius(u * 0.04f))
  drawRect(Color(0xFFB0ABA0), upTl, Size(u * 1.24f, u * 0.09f))
  // A carved ring rune on the step's face.
  val ringC = Offset(c.x, upTl.y + u * 0.2f)
  drawCircle(if (awake) violet.copy(alpha = 0.55f + 0.35f * pulse) else Color(0xFF5A5650), u * 0.08f, ringC, style = Stroke(u * 0.03f))
  drawLine(if (awake) pale.copy(alpha = 0.7f) else Color(0xFF5A5650), ringC + Offset(-u * 0.2f, 0f), ringC + Offset(-u * 0.11f, 0f), u * 0.025f)
  drawLine(if (awake) pale.copy(alpha = 0.7f) else Color(0xFF5A5650), ringC + Offset(u * 0.11f, 0f), ringC + Offset(u * 0.2f, 0f), u * 0.025f)
  drawRoundRect(Palette.Ink, upTl, Size(u * 1.24f, u * 0.32f), androidx.compose.ui.geometry.CornerRadius(u * 0.04f), style = ink)
  // Moss cushions on the step edges, with a few drips.
  val moss = Color(0xFF4E7A34)
  val mossLit = Color(0xFF7AA84C)
  for ((dx, dy, rr) in listOf(Triple(-0.7f, -0.33f, 0.11f), Triple(-0.52f, -0.35f, 0.08f), Triple(0.62f, -0.32f, 0.1f), Triple(0.45f, -0.63f, 0.08f), Triple(-0.5f, -0.63f, 0.07f))) {
    val p = c + Offset(u * dx, u * dy)
    drawOval(moss, Offset(p.x - u * rr * 1.4f, p.y - u * rr * 0.7f), Size(u * rr * 2.8f, u * rr * 1.4f))
    drawOval(mossLit, Offset(p.x - u * rr * 0.9f, p.y - u * rr * 0.6f), Size(u * rr * 1.4f, u * rr * 0.6f))
  }
  drawLine(moss, c + Offset(-u * 0.7f, -u * 0.3f), c + Offset(-u * 0.69f, -u * 0.16f), u * 0.04f, StrokeCap.Round)
  drawLine(moss, c + Offset(u * 0.6f, -u * 0.3f), c + Offset(u * 0.61f, -u * 0.2f), u * 0.035f, StrokeCap.Round)

  // ---- The bevelled monolith.
  val baseY = c.y - u * 0.6f
  val shoulderY = c.y - u * 2.1f
  val tipY = c.y - u * 2.62f
  val body = Path().apply {
    moveTo(c.x - u * 0.42f, baseY); lineTo(c.x - u * 0.32f, shoulderY); lineTo(c.x - u * 0.16f, tipY + u * 0.16f)
    lineTo(c.x, tipY); lineTo(c.x + u * 0.16f, tipY + u * 0.16f); lineTo(c.x + u * 0.32f, shoulderY); lineTo(c.x + u * 0.42f, baseY); close()
  }
  drawPath(body, Color(0xFF575168))
  // Lit left facet, shadowed right facet and a pale bevelled cap.
  drawPath(Path().apply {
    moveTo(c.x - u * 0.42f, baseY); lineTo(c.x - u * 0.32f, shoulderY); lineTo(c.x - u * 0.16f, tipY + u * 0.16f)
    lineTo(c.x - u * 0.08f, shoulderY + u * 0.06f); lineTo(c.x - u * 0.2f, baseY); close()
  }, Color(0xFF7A7390))
  drawPath(Path().apply {
    moveTo(c.x + u * 0.42f, baseY); lineTo(c.x + u * 0.32f, shoulderY); lineTo(c.x + u * 0.16f, tipY + u * 0.16f)
    lineTo(c.x + u * 0.14f, shoulderY + u * 0.06f); lineTo(c.x + u * 0.22f, baseY); close()
  }, Color(0xFF3A3548))
  drawPath(Path().apply {
    moveTo(c.x - u * 0.16f, tipY + u * 0.16f); lineTo(c.x, tipY); lineTo(c.x + u * 0.16f, tipY + u * 0.16f)
    lineTo(c.x + u * 0.03f, tipY + u * 0.3f); lineTo(c.x - u * 0.08f, tipY + u * 0.26f); close()
  }, Color(0xFF9890AE))
  // Watercolor bloom down the lit facet and speckled stone grain.
  drawOval(Color(0x22FFFFFF), Offset(c.x - u * 0.36f, shoulderY + u * 0.2f), Size(u * 0.16f, u * 0.9f))
  for (k in 0 until 9) {
    val gx = c.x + u * (((k * 37) % 60) / 100f - 0.3f)
    val gy = baseY - u * (0.15f + ((k * 53) % 130) / 100f)
    drawCircle(Color(0x332A2434), u * 0.02f, Offset(gx, gy))
  }
  // Bevel edges (thin ink) and the outer silhouette.
  drawLine(Palette.Ink.copy(alpha = 0.45f), Offset(c.x - u * 0.2f, baseY), Offset(c.x - u * 0.08f, shoulderY + u * 0.06f), u * 0.02f)
  drawLine(Palette.Ink.copy(alpha = 0.45f), Offset(c.x + u * 0.22f, baseY), Offset(c.x + u * 0.14f, shoulderY + u * 0.06f), u * 0.02f)
  // The shard-crack: a violet glow under a pale core when awake, a dark seam when dormant.
  val crack = Path().apply {
    moveTo(c.x - u * 0.03f, tipY + u * 0.22f); lineTo(c.x + u * 0.08f, c.y - u * 2.0f); lineTo(c.x - u * 0.06f, c.y - u * 1.6f)
    lineTo(c.x + u * 0.07f, c.y - u * 1.15f); lineTo(c.x - u * 0.04f, c.y - u * 0.82f); lineTo(c.x + u * 0.03f, baseY)
  }
  if (awake) {
    drawPath(crack, violet.copy(alpha = 0.35f + 0.25f * pulse), style = Stroke(u * 0.18f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    drawPath(crack, pale, style = Stroke(u * 0.055f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
  } else {
    drawPath(crack, Color(0xFF221E2C), style = Stroke(u * 0.05f, cap = StrokeCap.Round))
  }
  // Carved face runes either side of the crack.
  val faceRune = if (awake) pale.copy(alpha = 0.55f + 0.35f * sin(time * 2.6f + 1f)) else Color(0xFF3E3950)
  for ((k, y) in listOf(-1.85f, -1.35f, -0.95f).withIndex()) {
    val x = c.x + (if (k % 2 == 0) -u * 0.22f else u * 0.2f)
    val ry = c.y + u * y
    drawPath(Path().apply {
      moveTo(x - u * 0.06f, ry + u * 0.07f); lineTo(x, ry - u * 0.08f); lineTo(x + u * 0.06f, ry + u * 0.07f)
      moveTo(x - u * 0.04f, ry + u * 0.01f); lineTo(x + u * 0.04f, ry + u * 0.01f)
    }, faceRune, style = Stroke(u * 0.03f, cap = StrokeCap.Round))
  }
  drawPath(body, Palette.Ink, style = ink)
  // Moss creeping up the monolith's foot.
  drawOval(moss, Offset(c.x - u * 0.46f, baseY - u * 0.12f), Size(u * 0.34f, u * 0.17f))
  drawOval(mossLit, Offset(c.x - u * 0.4f, baseY - u * 0.12f), Size(u * 0.18f, u * 0.07f))
  drawOval(moss, Offset(c.x + u * 0.18f, baseY - u * 0.08f), Size(u * 0.26f, u * 0.12f))

  if (!awake) return
  // ---- Floating rune glyphs: four violet sigils drifting round the stone, bobbing and pulsing.
  for (i in 0 until 4) {
    val a = time * 0.55f + i * (PI.toFloat() / 2f)
    val gc = Offset(c.x + cos(a) * u * 0.78f, c.y - u * (1.2f + 0.32f * i) + sin(time * 1.3f + i * 1.9f) * u * 0.1f)
    val near = sin(a) >= 0f
    val alpha = (0.55f + 0.4f * sin(time * 2.4f + i * 1.3f)) * (if (near) 1f else 0.5f)
    val s = u * (if (near) 0.13f else 0.1f)
    drawGlow(gc, s * 2.6f, violet, 0.45f * alpha)
    val glyph = Path().apply {
      when (i) {
        0 -> { moveTo(gc.x, gc.y - s); lineTo(gc.x + s * 0.7f, gc.y); lineTo(gc.x, gc.y + s); lineTo(gc.x - s * 0.7f, gc.y); close(); moveTo(gc.x, gc.y - s * 1.3f); lineTo(gc.x, gc.y + s * 1.3f) }
        1 -> { moveTo(gc.x - s * 0.7f, gc.y - s); lineTo(gc.x, gc.y); lineTo(gc.x + s * 0.7f, gc.y - s); moveTo(gc.x, gc.y); lineTo(gc.x, gc.y + s) }
        2 -> { moveTo(gc.x - s * 0.8f, gc.y + s * 0.7f); lineTo(gc.x, gc.y - s); lineTo(gc.x + s * 0.8f, gc.y + s * 0.7f); close() }
        else -> { moveTo(gc.x - s * 0.7f, gc.y - s * 0.3f); lineTo(gc.x, gc.y - s); lineTo(gc.x + s * 0.7f, gc.y - s * 0.3f); moveTo(gc.x - s * 0.7f, gc.y + s * 0.6f); lineTo(gc.x + s * 0.7f, gc.y + s * 0.6f); moveTo(gc.x, gc.y - s); lineTo(gc.x, gc.y + s) }
      }
    }
    drawPath(glyph, pale.copy(alpha = alpha), style = Stroke(u * 0.035f, cap = StrokeCap.Round))
    if (i == 2) drawCircle(pale.copy(alpha = alpha), u * 0.025f, gc + Offset(0f, s * 0.2f))
  }
  // Near embers pass in front of the stone; sparks drift up off its tip.
  for (i in 0 until emberCount) if (!emberAt(i).second) drawEmber(i, far = false)
  for (k in 0 until 5) {
    val t = (time * 0.45f + k / 5f) % 1f
    val p = Offset(c.x + sin(t * 6f + k * 2.1f) * u * 0.25f, tipY - t * u * 1.3f)
    drawCircle(pale.copy(alpha = (1f - t) * 0.85f), u * (0.035f + 0.02f * (1f - t)), p)
  }
}

/** Session 13: a Rift's way out: a violet swirl ringed with shard-gold. */
private fun DrawScope.drawRiftPortal(c: Offset, u: Float, ink: Stroke, time: Float) {
  val center = c + Offset(0f, -u * 0.9f)
  drawGlow(center, u * 1.5f, Color(0xFFB45CFF), 0.5f)
  drawOval(Color(0xFF2A1040), Offset(center.x - u * 0.6f, center.y - u * 0.9f), Size(u * 1.2f, u * 1.8f))
  for (k in 0 until 3) {
    val start = time * 160f + k * 120f
    drawArc(Color(0xFFC77DFF), start, 80f, false, Offset(center.x - u * (0.5f - k * 0.12f), center.y - u * (0.75f - k * 0.18f)),
      Size(u * (1.0f - k * 0.24f), u * (1.5f - k * 0.36f)), style = Stroke(u * 0.07f, cap = StrokeCap.Round))
  }
  drawOval(Palette.Gold, Offset(center.x - u * 0.6f, center.y - u * 0.9f), Size(u * 1.2f, u * 1.8f), style = Stroke(u * 0.08f))
}

private val SanctumPalette = DungeonPalette(
  Color(0xFF6E6658), Color(0xFF776F60), Color(0xFF4A4438), Color(0xFF574E5E), Color(0xFF433A4A), Color(0xFFD8D0BC),
)

private fun DrawScope.drawCryptTile(world: World, ix: Int, iy: Int, h: Int, cam: Camera) {
  val u = cam.unit
  val tl = Offset(cam.sx(ix.toFloat()), cam.sy(iy.toFloat()))
  val sz = Size(u + 1f, u + 1f)
  val zone = world.zoneAt(Vec2(ix + 0.5f, iy + 0.5f))
  val gate = world.gateAt(ix, iy)
  if (zone == Zone.ABBEY_CAUSEWAY) {
    drawCausewayTile(world, ix, iy, h, tl, sz, u)
    return
  }
  val pal = when (zone) {
    Zone.SHATTERED_RIFT -> when (world.riftBiome) {
      com.example.froddom.domain.RiftBiome.THORNWILD -> RiftThornPalette
      com.example.froddom.domain.RiftBiome.BONECRYPT -> RiftBonePalette
      com.example.froddom.domain.RiftBiome.COGFORGE -> RiftCogPalette
      com.example.froddom.domain.RiftBiome.BLIGHTROAD -> RiftBlightPalette
      null -> RiftVoidPalette
    }
    Zone.ROOT_DEN -> DenPalette
    Zone.OSSUARY_SANCTUM -> SanctumPalette
    Zone.COPPERMILL_FOUNDRY, Zone.FOREMANS_WORKS -> FoundryPalette
    Zone.KINGS_HIGHROAD, Zone.INQUISITORS_COURT -> HighroadPalette
    else -> CryptPalette
  }
  if (pal === HighroadPalette && !(gate != null && world.isSealed(gate))) {
    drawHighroadTile(world, ix, iy, h, tl, sz, u)
    return
  }
  if (gate != null && world.isSealed(gate)) {
    drawRect(pal.flag1, tl, sz)
    if (gate == Lair.ROOT_DEN || gate == Lair.INQUISITORS_COURT) {
      // Knotted roots (or blighted briars) across the corridor.
      for (k in 0 until 4) {
        val y = tl.y + u * (0.15f + k * 0.24f)
        drawLine(Color(0xFF4A2A1A), Offset(tl.x - u * 0.05f, y), Offset(tl.x + u * 1.05f, y + u * 0.08f * (if (k % 2 == 0) 1 else -1)), u * 0.16f, StrokeCap.Round)
        drawThornSpike(Offset(tl.x + u * 0.5f, y), u * 0.3f, -PI.toFloat() / 2f + (k - 1.5f) * 0.5f, Color(0xFF6A3A6A))
      }
    } else {
      // Bone portcullis.
      for (k in 0 until 4) {
        val x = tl.x + u * (0.14f + k * 0.24f)
        drawLine(Color(0xFFEDE6D2), Offset(x, tl.y), Offset(x, tl.y + u), u * 0.1f, StrokeCap.Round)
      }
      drawLine(Color(0xFFCFC6AE), Offset(tl.x, tl.y + u * 0.3f), Offset(tl.x + u, tl.y + u * 0.3f), u * 0.08f)
    }
    val glow = when (gate) {
      Lair.ROOT_DEN -> Color(0xFF9BD14A)
      Lair.OSSUARY_SANCTUM -> Color(0xFF9B5ACF)
      Lair.FOREMANS_WORKS -> Color(0xFFFF8A2A)
      Lair.INQUISITORS_COURT -> Color(0xFFFFE08A)
    }
    drawGlow(tl + Offset(u * 0.5f, u * 0.5f), u * 0.9f, glow, 0.25f)
    return
  }
  if (world.isCryptFloor(ix, iy)) {
    drawRect(if ((ix + iy) % 2 == 0) pal.flag1 else pal.flag2, tl, sz)
    // Two flagstones per tile, offset every other row, with mortar seams.
    drawRect(pal.mortar, tl, Size(u, u), style = Stroke(u * 0.04f))
    val mid = if (iy % 2 == 0) 0.5f else 0.25f
    drawLine(pal.mortar, Offset(tl.x + u * mid, tl.y), Offset(tl.x + u * mid, tl.y + u), u * 0.035f)
    if (zone == Zone.OSSUARY_SANCTUM && (h ushr 4) % 9 == 0) {
      drawCircle(Color(0xFFDCD4C0), u * 0.12f, tl + Offset(u * 0.35f, u * 0.6f)) // scattered skull
      drawCircle(Color(0xFF3A3430), u * 0.03f, tl + Offset(u * 0.31f, u * 0.59f))
      drawCircle(Color(0xFF3A3430), u * 0.03f, tl + Offset(u * 0.39f, u * 0.59f))
    }
    if ((zone == Zone.COPPERMILL_FOUNDRY || zone == Zone.FOREMANS_WORKS) && (h ushr 4) % 8 == 0) {
      drawCircle(Color(0xFFB0703A), u * 0.1f, tl + Offset(u * 0.6f, u * 0.4f)) // stray rivet / copper slag bead
      drawLine(Color(0xFF8A6224), tl + Offset(u * 0.1f, u * 0.8f), tl + Offset(u * 0.5f, u * 0.75f), u * 0.05f)
    }
    if (zone == Zone.ROOT_DEN && (h ushr 4) % 7 == 0) {
      drawLine(Color(0xFF3A2416), tl + Offset(u * 0.1f, u * 0.7f), tl + Offset(u * 0.8f, u * 0.5f), u * 0.07f, StrokeCap.Round) // root
    }
    if ((h ushr 5) % 7 == 0) {
      drawLine(Color(0xFF34303A), tl + Offset(u * 0.2f, u * 0.3f), tl + Offset(u * 0.45f, u * 0.55f), u * 0.025f)
      drawLine(Color(0xFF34303A), tl + Offset(u * 0.45f, u * 0.55f), tl + Offset(u * 0.4f, u * 0.8f), u * 0.025f)
    }
    if ((h ushr 9) % 11 == 0) drawCircle(Color(0xFF4F6A3E), u * 0.1f, tl + Offset(u * 0.7f, u * 0.25f)) // moss
    if (zone == Zone.SHATTERED_RIFT && (h ushr 3) % 6 == 0) {
      // Session 13: shard-light leaking through the Rift's cracked floor.
      drawLine(Color(0xAAC77DFF), tl + Offset(u * 0.15f, u * 0.2f), tl + Offset(u * 0.55f, u * 0.5f), u * 0.05f)
      drawLine(Color(0xAAFFE6A0), tl + Offset(u * 0.55f, u * 0.5f), tl + Offset(u * 0.8f, u * 0.85f), u * 0.04f)
    }
    // Shade the floor just under a wall.
    if (world.isSolidTile(ix, iy - 1)) drawRect(Color(0x55000000), tl, Size(u + 1f, u * 0.3f))
    return
  }
  if (!world.isSolidTile(ix, iy + 1)) {
    // Wall face looking south onto the floor: courses of bricks with a lit capstone.
    drawRect(pal.face, tl, sz)
    for (row in 0 until 3) {
      val y = tl.y + u * (0.18f + row * 0.28f)
      drawLine(pal.faceDark, Offset(tl.x, y), Offset(tl.x + u, y), u * 0.04f)
      val off = if ((row + ix) % 2 == 0) 0.25f else 0.75f
      drawLine(pal.faceDark, Offset(tl.x + u * off, y), Offset(tl.x + u * off, y + u * 0.28f), u * 0.035f)
    }
    drawRect(pal.cap, tl, Size(u + 1f, u * 0.16f))
    drawLine(Palette.Ink, Offset(tl.x, tl.y + u), Offset(tl.x + u, tl.y + u), u * 0.05f)
  } else {
    drawRect(Rock, tl, sz)
    if ((h ushr 7) % 6 == 0) drawCircle(Color(0xFF221E27), u * 0.18f, tl + Offset(u * 0.5f, u * 0.5f))
  }
}

/**
 * King's Highroad tiles (outdoor): a cobbled causeway band through blighted grass, with the hedge
 * walls drawn as a dark, thorny thicket.
 */
private fun DrawScope.drawHighroadTile(world: World, ix: Int, iy: Int, h: Int, tl: Offset, sz: Size, u: Float) {
  if (world.isCryptFloor(ix, iy)) {
    val causeway = iy in 17..22
    if (causeway) {
      drawRect(if ((ix + iy) % 2 == 0) Color(0xFF8E8A7E) else Color(0xFF969284), tl, sz)
      drawRect(Color(0xFF5E5A50), tl, Size(u, u), style = Stroke(u * 0.04f))
      if ((h ushr 5) % 6 == 0) drawCircle(Color(0xFF4A6A3A), u * 0.12f, tl + Offset(u * 0.3f, u * 0.7f)) // weeds between stones
    } else {
      drawRect(when ((h ushr 3) % 3) { 0 -> Color(0xFF55603E); 1 -> Color(0xFF5C6644); else -> Color(0xFF4E5838) }, tl, sz)
      if ((h ushr 6) % 6 == 0) {
        val fx = tl.x + ((h ushr 9) % 70) / 100f * u + u * 0.15f
        val fy = tl.y + ((h ushr 14) % 70) / 100f * u + u * 0.15f
        if ((h ushr 20) % 3 == 0) drawCircle(Color(0xFFB07CFF), u * 0.06f, Offset(fx, fy))
        else drawLine(Color(0xFF3A4428), Offset(fx, fy), Offset(fx + u * 0.05f, fy - u * 0.16f), u * 0.035f)
      }
    }
    if (world.isSolidTile(ix, iy - 1)) drawRect(Color(0x55000000), tl, Size(u + 1f, u * 0.3f))
    return
  }
  drawRect(Color(0xFF1A2A16), tl, sz)
  val b = (h ushr 4) % 3
  drawCircle(if (b == 0) Color(0xFF2E4A26) else Color(0xFF26401F), u * 0.55f, tl + Offset(u * 0.5f, u * 0.45f))
  if ((h ushr 8) % 5 == 0) drawCircle(Color(0xFF8A5AAA), u * 0.07f, tl + Offset(u * 0.3f, u * 0.3f))
  if (!world.isSolidTile(ix, iy + 1)) drawLine(Palette.Ink, Offset(tl.x, tl.y + u), Offset(tl.x + u, tl.y + u), u * 0.05f)
}

/** Iron brackets and flames on the torch-lit wall faces. */
private fun DrawScope.drawTorches(world: World, cam: Camera, time: Float) {
  val u = cam.unit
  for (t in world.torches) {
    if (!cam.visible(t)) continue
    val c = cam.s(t)
    drawLine(Color(0xFF2A2420), c + Offset(-u * 0.12f, u * 0.05f), c + Offset(u * 0.12f, u * 0.05f), u * 0.06f)
    drawLine(Color(0xFF5A4030), c + Offset(0f, u * 0.08f), c + Offset(0f, -u * 0.22f), u * 0.09f)
    drawFlame(c + Offset(0f, -u * 0.2f), u * 0.42f, time + t.x)
  }
}

internal fun DrawScope.drawPillar(c: Offset, r: Float, u: Float, ink: Stroke, alpha: Float) {
  shadow(c, r * 1.3f)
  val w = r * 1.4f
  val hgt = u * 2.6f
  drawRect(Color(0xFF6E6876), Offset(c.x - r * 1.0f, c.y - r * 0.55f), Size(r * 2f, r * 0.7f), alpha = alpha)
  drawRect(Palette.Ink, Offset(c.x - r * 1.0f, c.y - r * 0.55f), Size(r * 2f, r * 0.7f), style = ink, alpha = alpha)
  drawRect(Color(0xFF857E8C), Offset(c.x - w / 2f, c.y - hgt), Size(w, hgt - r * 0.5f), alpha = alpha)
  for (k in 0 until 3) {
    val x = c.x - w / 2f + w * (0.25f + k * 0.25f)
    drawLine(Color(0xFF6A6472), Offset(x, c.y - hgt + r * 0.4f), Offset(x, c.y - r * 0.6f), u * 0.04f, alpha = alpha)
  }
  drawRect(Color(0xFFA49CAA), Offset(c.x - w / 2f + u * 0.05f, c.y - hgt), Size(u * 0.08f, hgt - r * 0.5f), alpha = alpha)
  drawRect(Palette.Ink, Offset(c.x - w / 2f, c.y - hgt), Size(w, hgt - r * 0.5f), style = ink, alpha = alpha)
  drawRect(Color(0xFF7A7482), Offset(c.x - r * 1.0f, c.y - hgt - r * 0.45f), Size(r * 2f, r * 0.5f), alpha = alpha)
  drawRect(Palette.Ink, Offset(c.x - r * 1.0f, c.y - hgt - r * 0.45f), Size(r * 2f, r * 0.5f), style = ink, alpha = alpha)
}

private fun DrawScope.drawGravestone(c: Offset, r: Float, u: Float, ink: Stroke, variant: Int) {
  shadow(c, r * 1.4f)
  val w = r * 1.6f
  val h = r * 2.4f
  val tilt = (variant % 3 - 1) * 6f
  rotate(tilt, pivot = c) {
    val stone = Path().apply {
      moveTo(c.x - w / 2f, c.y); lineTo(c.x - w / 2f, c.y - h + w / 2f)
      arcTo(androidx.compose.ui.geometry.Rect(c.x - w / 2f, c.y - h, c.x + w / 2f, c.y - h + w), 180f, 180f, false)
      lineTo(c.x + w / 2f, c.y); close()
    }
    drawPath(stone, Color(0xFF8C8A86))
    drawPath(stone, Palette.Ink, style = ink)
    drawLine(Color(0xFF5E5C58), Offset(c.x, c.y - h * 0.8f), Offset(c.x, c.y - h * 0.35f), u * 0.05f)
    drawLine(Color(0xFF5E5C58), Offset(c.x - w * 0.22f, c.y - h * 0.65f), Offset(c.x + w * 0.22f, c.y - h * 0.65f), u * 0.05f)
    drawCircle(Color(0xFF5E7A44), u * 0.08f, Offset(c.x - w * 0.3f, c.y - u * 0.08f))
  }
}

/** The carved stone door of the Sunken Abbey, set in the hillside; thorn-sealed until the Hollow is cleared. */
private fun DrawScope.drawCryptDoor(c: Offset, u: Float, ink: Stroke, time: Float, open: Boolean) {
  val base = c + Offset(0f, u * 0.3f)
  shadow(base, u * 2.6f, u * 0.5f)
  // Hillside mound behind
  drawOval(Color(0xFF3F5A30), Offset(base.x - u * 3.0f, base.y - u * 3.6f), Size(u * 6f, u * 4.2f))
  drawOval(Palette.Ink, Offset(base.x - u * 3.0f, base.y - u * 3.6f), Size(u * 6f, u * 4.2f), style = ink)
  // Steps
  for (i in 0 until 3) {
    val w = u * (2.4f - i * 0.3f)
    drawRect(Color(0xFF7E7A74), Offset(base.x - w / 2f, base.y - u * 0.18f * (i + 1)), Size(w, u * 0.2f))
    drawRect(Palette.Ink, Offset(base.x - w / 2f, base.y - u * 0.18f * (i + 1)), Size(w, u * 0.2f), style = Stroke(u * 0.03f))
  }
  // Facade with a pointed arch
  val top = base.y - u * 3.1f
  val facade = Path().apply {
    moveTo(base.x - u * 1.5f, base.y - u * 0.5f); lineTo(base.x - u * 1.5f, top + u * 1.0f); lineTo(base.x, top)
    lineTo(base.x + u * 1.5f, top + u * 1.0f); lineTo(base.x + u * 1.5f, base.y - u * 0.5f); close()
  }
  drawPath(facade, Color(0xFF8D8880))
  for (k in 1..4) drawLine(Color(0xFF6E6A62), Offset(base.x - u * 1.5f, base.y - u * 0.5f - k * u * 0.5f), Offset(base.x + u * 1.5f, base.y - u * 0.5f - k * u * 0.5f), u * 0.035f)
  drawPath(facade, Palette.Ink, style = ink)
  val door = Path().apply {
    moveTo(base.x - u * 0.7f, base.y - u * 0.5f); lineTo(base.x - u * 0.7f, top + u * 1.6f)
    quadraticTo(base.x, top + u * 0.7f, base.x + u * 0.7f, top + u * 1.6f); lineTo(base.x + u * 0.7f, base.y - u * 0.5f); close()
  }
  drawPath(door, Color(0xFF120E16))
  if (open) drawGlow(Offset(base.x, base.y - u * 1.2f), u * 1.1f, Color(0xFF9B5ACF), 0.35f + 0.1f * sin(time * 2.5f))
  drawPath(door, Palette.Ink, style = ink)
  // Carved skull keystone
  val k = Offset(base.x, top + u * 0.85f)
  drawCircle(Color(0xFFD8D2C2), u * 0.22f, k)
  drawCircle(Palette.Ink, u * 0.06f, k + Offset(-u * 0.08f, -u * 0.02f))
  drawCircle(Palette.Ink, u * 0.06f, k + Offset(u * 0.08f, -u * 0.02f))
  drawCircle(Palette.Ink, u * 0.22f, k, style = Stroke(u * 0.03f))
  if (!open) {
    // Blighted thorn vines barring the way
    for (i in 0 until 5) {
      val y = base.y - u * (0.8f + i * 0.45f)
      drawLine(Color(0xFF4A2A4A), Offset(base.x - u * 0.75f, y), Offset(base.x + u * 0.75f, y - u * 0.25f * (if (i % 2 == 0) 1 else -1)), u * 0.09f)
      drawThornSpike(Offset(base.x - u * 0.3f + i * u * 0.12f, y - u * 0.05f), u * 0.35f, -PI.toFloat() / 2f + (i - 2) * 0.4f, Color(0xFF6A3A6A))
    }
  }
}

/** Worn stairs up to the Briar Hollow, lit by daylight from above. */
internal fun DrawScope.drawCryptStairs(c: Offset, u: Float, ink: Stroke, time: Float) {
  drawGlow(c + Offset(0f, -u * 0.3f), u * 2.4f, Color(0xFFFFF1C0), 0.28f + 0.04f * sin(time * 1.5f))
  for (i in 0 until 5) {
    val w = u * (1.6f - i * 0.18f)
    val y = c.y + u * 0.4f - i * u * 0.3f
    drawRect(Color(0xFF8A8478).copy(alpha = 1f - i * 0.1f), Offset(c.x - w / 2f, y - u * 0.3f), Size(w, u * 0.3f))
    drawRect(Palette.Ink, Offset(c.x - w / 2f, y - u * 0.3f), Size(w, u * 0.3f), style = Stroke(u * 0.03f))
  }
  val beam = Path().apply {
    moveTo(c.x - u * 0.5f, c.y - u * 1.1f); lineTo(c.x + u * 0.5f, c.y - u * 1.1f); lineTo(c.x + u * 0.9f, c.y + u * 0.4f); lineTo(c.x - u * 0.9f, c.y + u * 0.4f); close()
  }
  drawPath(beam, Color(0x22FFF1C0))
}

// =====================================================================================
// Oakhaven Watch
// =====================================================================================

/** A timber-framed plaster cottage under a blue-grey slate roof, with a lit window. */
/**
 * Session 8 hand-inked tree: a dark back canopy, a mid layer and lit crown blobs, inked only on the
 * outer silhouette, over a flared trunk with bark strokes, so woods read as layered depth like the sprites.
 */
private fun DrawScope.drawLayeredTree(c: Offset, r: Float, u: Float, ink: Stroke, variant: Int, alpha: Float, time: Float) {
  shadow(c, r * 1.5f)
  // Trunk with a root flare and bark strokes.
  val bark = Color(0xFF6B4423)
  val trunk = Path().apply {
    moveTo(c.x - r * 0.55f, c.y + r * 0.05f); quadraticTo(c.x - r * 0.25f, c.y - r * 0.2f, c.x - r * 0.24f, c.y - r * 1.5f)
    lineTo(c.x + r * 0.24f, c.y - r * 1.5f); quadraticTo(c.x + r * 0.25f, c.y - r * 0.2f, c.x + r * 0.55f, c.y + r * 0.05f); close()
  }
  drawPath(trunk, bark)
  drawLine(Color(0xFF4A2E18), Offset(c.x - r * 0.08f, c.y - r * 0.2f), Offset(c.x - r * 0.05f, c.y - r * 1.3f), u * 0.035f)
  drawLine(Color(0xFF8A5A30), Offset(c.x + r * 0.1f, c.y - r * 0.4f), Offset(c.x + r * 0.12f, c.y - r * 1.2f), u * 0.03f)
  drawPath(trunk, Palette.Ink, style = ink)
  val sway = sin(time * 0.9f + variant) * r * 0.04f
  val top = c + Offset(sway, -r * 2.35f)
  val back = listOf(Offset(-r * 0.95f, r * 0.15f), Offset(r * 0.95f, r * 0.15f), Offset(-r * 0.45f, -r * 0.75f), Offset(r * 0.5f, -r * 0.7f), Offset(0f, r * 0.45f))
  val mid = listOf(Offset(-r * 0.55f, r * 0.05f), Offset(r * 0.55f, r * 0.1f), Offset(0f, -r * 0.45f))
  val crown = listOf(Offset(-r * 0.35f, -r * 0.55f), Offset(r * 0.25f, -r * 0.2f))
  val tone = variant % 3
  val dark = listOf(Color(0xFF1E4A1E), Color(0xFF24502A), Color(0xFF1C4424))[tone]
  val midC = listOf(Color(0xFF2F6B2A), Color(0xFF3A7A34), Color(0xFF2C6430))[tone]
  val lit = listOf(Color(0xFF4E9A3C), Color(0xFF5AA646), Color(0xFF489240))[tone]
  // Ink silhouette first, then the fills on top, so only the outer edge carries a line.
  for (b in back) drawCircle(Palette.Ink, r * 0.95f + u * 0.05f, top + b, alpha = alpha)
  for (b in back) drawCircle(dark, r * 0.95f, top + b, alpha = alpha)
  for (b in mid) drawCircle(midC, r * 0.78f, top + b + Offset(0f, -r * 0.05f), alpha = alpha)
  for (b in crown) drawCircle(lit, r * 0.48f, top + b, alpha = alpha)
  // Inked leaf-clump hooks and dappled light.
  for (k in 0 until 4) {
    val a = k * 1.7f + variant
    val p = top + Offset(cos(a) * r * 0.75f, sin(a) * r * 0.45f)
    drawArc(Color(0xFF173A17), 200f, 120f, false, p - Offset(r * 0.22f, r * 0.15f), Size(r * 0.44f, r * 0.3f), alpha = alpha, style = Stroke(u * 0.03f))
  }
  drawCircle(Color(0x40FFF6C0), r * 0.16f, top + Offset(-r * 0.45f, -r * 0.7f), alpha = alpha)
  drawCircle(Color(0x30FFF6C0), r * 0.1f, top + Offset(r * 0.1f, -r * 0.45f), alpha = alpha)
}

private fun DrawScope.drawCottage(c: Offset, r: Float, u: Float, ink: Stroke, variant: Int, alpha: Float, time: Float) {
  // Session 15: a soft watercolor wash pooled round the footing.
  drawOval(Color(0x24403A20), Offset(c.x - r * 2.0f, c.y - r * 0.55f), Size(r * 4.0f, r * 1.0f))
  shadow(c, r * 1.6f, r * 0.55f)
  val left = c.x - r * 1.35f
  val w = r * 2.7f
  val wallTop = c.y - r * 1.25f
  val wallH = r * 1.35f
  val plaster = listOf(Color(0xFFEADFC4), Color(0xFFE4D3B0), Color(0xFFEFE4CC), Color(0xFFE0D6BE))[variant % 4]
  val timber = Color(0xFF5A3A22)
  drawRect(plaster, Offset(left, wallTop), Size(w, wallH))
  // Session 8: a fieldstone footing and weathered plaster flecks.
  val foot = wallH * 0.16f
  drawRect(Color(0xFF8E887C), Offset(left, wallTop + wallH - foot), Size(w, foot))
  var sx = left + r * 0.08f
  var k = 0
  while (sx < left + w - r * 0.1f) {
    val sw = r * (0.28f + 0.08f * ((k * 7 + variant) % 3))
    drawRoundRect(Color(0xFFA8A296), Offset(sx, wallTop + wallH - foot * 0.9f), Size(sw - r * 0.04f, foot * 0.8f), androidx.compose.ui.geometry.CornerRadius(u * 0.05f))
    sx += sw
    k++
  }
  drawLine(Palette.Ink, Offset(left, wallTop + wallH - foot), Offset(left + w, wallTop + wallH - foot), u * 0.025f)
  for (f in 0 until 5) drawCircle(Color(0x22604020), u * 0.03f, Offset(left + w * (0.15f + 0.17f * f), wallTop + wallH * (0.2f + 0.13f * ((f + variant) % 3))))
  // Timber frame: posts, a rail, and diagonal braces.
  for (fx in listOf(0f, 0.5f, 1f)) drawLine(timber, Offset(left + w * fx, wallTop), Offset(left + w * fx, wallTop + wallH), u * 0.1f)
  drawLine(timber, Offset(left, wallTop + wallH * 0.45f), Offset(left + w, wallTop + wallH * 0.45f), u * 0.08f)
  drawLine(timber, Offset(left, wallTop + wallH * 0.45f), Offset(left + w * 0.22f, wallTop), u * 0.07f)
  drawLine(timber, Offset(left + w, wallTop + wallH * 0.45f), Offset(left + w * 0.78f, wallTop), u * 0.07f)
  // Door and a warm window.
  val door = Offset(left + w * 0.62f, wallTop + wallH * 0.42f)
  drawRoundRect(Color(0xFF6B4423), door, Size(w * 0.22f, wallH * 0.58f), androidx.compose.ui.geometry.CornerRadius(u * 0.12f))
  drawRoundRect(Palette.Ink, door, Size(w * 0.22f, wallH * 0.58f), androidx.compose.ui.geometry.CornerRadius(u * 0.12f), style = Stroke(u * 0.035f))
  drawCircle(Palette.Gold, u * 0.04f, door + Offset(w * 0.17f, wallH * 0.3f))
  val win = Offset(left + w * 0.12f, wallTop + wallH * 0.55f)
  drawRect(Color(0xFFFFD57A), win, Size(w * 0.24f, wallH * 0.3f))
  drawLine(timber, win + Offset(w * 0.12f, 0f), win + Offset(w * 0.12f, wallH * 0.3f), u * 0.04f)
  drawLine(timber, win + Offset(0f, wallH * 0.15f), win + Offset(w * 0.24f, wallH * 0.15f), u * 0.04f)
  drawRect(Palette.Ink, win, Size(w * 0.24f, wallH * 0.3f), style = Stroke(u * 0.035f))
  // Shutters and a flower box under the lit window.
  val shutter = listOf(Color(0xFF2F5A3A), Color(0xFF6A2E2A), Color(0xFF2E4A6E), Color(0xFF5A4A2A))[variant % 4]
  drawRect(shutter, win - Offset(w * 0.07f, 0f), Size(w * 0.065f, wallH * 0.3f))
  drawRect(shutter, win + Offset(w * 0.245f, 0f), Size(w * 0.065f, wallH * 0.3f))
  drawRect(Color(0xFF6B4423), win + Offset(-w * 0.02f, wallH * 0.3f), Size(w * 0.28f, wallH * 0.07f))
  for (fl in 0 until 4) drawCircle(if ((fl + variant) % 2 == 0) Color(0xFFE05A6A) else Color(0xFFF2C94C), u * 0.05f, win + Offset(w * (0.03f + 0.07f * fl), wallH * 0.29f))
  // Session 15 watercolor: a cool wash of shade under the eaves and down the east end.
  drawRect(Color(0x2A2A2440), Offset(left, wallTop), Size(w, wallH * 0.14f))
  drawRect(Color(0x1E2A2440), Offset(left + w * 0.86f, wallTop), Size(w * 0.14f, wallH))
  // A worn stone step at the door.
  drawRoundRect(Color(0xFF9A958C), Offset(door.x - w * 0.03f, wallTop + wallH - u * 0.02f), Size(w * 0.28f, u * 0.12f), androidx.compose.ui.geometry.CornerRadius(u * 0.04f))
  drawRoundRect(Palette.Ink, Offset(door.x - w * 0.03f, wallTop + wallH - u * 0.02f), Size(w * 0.28f, u * 0.12f), androidx.compose.ui.geometry.CornerRadius(u * 0.04f), style = Stroke(u * 0.025f))
  drawRect(Palette.Ink, Offset(left, wallTop), Size(w, wallH), style = ink)
  // Ivy climbing the west corner post (alternate cottages): an inked vine with leaf pairs.
  if (variant % 2 == 1 || variant == 0) {
    val vine = Path().apply {
      moveTo(left + u * 0.05f, wallTop + wallH)
      quadraticTo(left + u * 0.22f, wallTop + wallH * 0.7f, left + u * 0.06f, wallTop + wallH * 0.45f)
      quadraticTo(left - u * 0.06f, wallTop + wallH * 0.2f, left + u * 0.14f, wallTop + u * 0.04f)
    }
    drawPath(vine, Color(0xFF2E5A24), style = Stroke(u * 0.035f, cap = StrokeCap.Round))
    for (k in 0 until 7) {
      val t = k / 6f
      val lp = Offset(left + u * (0.06f + 0.1f * sin(t * 5f + variant)), wallTop + wallH * (1f - t) + u * 0.02f)
      val side = if (k % 2 == 0) -1f else 1f
      drawOval(if (k % 3 == 0) Color(0xFF6A9A44) else Color(0xFF3F7A30), Offset(lp.x + side * u * 0.04f - u * 0.07f, lp.y - u * 0.05f), Size(u * 0.14f, u * 0.1f))
    }
  }
  // Slate roof (fades when the hero walks behind it).
  val ridge = wallTop - r * 1.25f
  val roof = Path().apply {
    moveTo(left - r * 0.25f, wallTop + r * 0.1f); lineTo(left + r * 0.35f, ridge); lineTo(left + w - r * 0.35f, ridge)
    lineTo(left + w + r * 0.25f, wallTop + r * 0.1f); close()
  }
  if (variant % 2 == 0) {
    val ch = Offset(left + w * 0.72f, ridge - r * 0.35f)
    drawRect(Color(0xFF8A6A5A), ch, Size(r * 0.35f, r * 0.6f), alpha = alpha)
    drawRect(Palette.Ink, ch, Size(r * 0.35f, r * 0.6f), style = Stroke(u * 0.035f), alpha = alpha)
    // Lazy chimney smoke: three puffs drifting up and fading.
    for (p in 0 until 3) {
      val t = ((time * 0.35f + p / 3f + variant * 0.13f) % 1f)
      val pc = ch + Offset(r * 0.18f + sin(t * 5f + p) * r * 0.15f + t * r * 0.4f, -t * r * 1.6f)
      drawCircle(Color(0xFFD8D4CC), r * (0.12f + 0.18f * t), pc, alpha = alpha * 0.45f * (1f - t))
    }
  }
  drawPath(roof, Color(0xFF56606E), alpha = alpha)
  for (row in 1..3) {
    val y = ridge + (wallTop - ridge) * row / 4f
    drawLine(Color(0xFF3E4652), Offset(left - r * 0.1f + (3 - row) * r * 0.08f, y), Offset(left + w + r * 0.1f - (3 - row) * r * 0.08f, y), u * 0.04f, alpha = alpha)
    var x = left + (row % 2) * r * 0.25f
    while (x < left + w) {
      drawLine(Color(0xFF3E4652), Offset(x, y - (wallTop - ridge) / 4f), Offset(x, y), u * 0.025f, alpha = alpha)
      x += r * 0.5f
    }
  }
  // Ridge beam and a lit eave edge.
  drawLine(Color(0xFF3A2A1E), Offset(left + r * 0.3f, ridge), Offset(left + w - r * 0.3f, ridge), u * 0.08f, alpha = alpha)
  drawLine(Color(0x55FFFFFF), Offset(left - r * 0.15f, wallTop + r * 0.02f), Offset(left + w + r * 0.15f, wallTop + r * 0.02f), u * 0.03f, alpha = alpha)
  drawPath(roof, Palette.Ink, style = ink, alpha = alpha)
}

/** Session 8 lantern post: a stone plinth, an inked iron post with a scrolled bracket and a caged lantern. */
private fun DrawScope.drawLanternPost(c: Offset, u: Float, ink: Stroke, time: Float) {
  shadow(c, u * 0.3f)
  val iron = Color(0xFF2E2620)
  drawRoundRect(Color(0xFF8E887C), c - Offset(u * 0.17f, u * 0.16f), Size(u * 0.34f, u * 0.2f), androidx.compose.ui.geometry.CornerRadius(u * 0.04f))
  drawRoundRect(Palette.Ink, c - Offset(u * 0.17f, u * 0.16f), Size(u * 0.34f, u * 0.2f), androidx.compose.ui.geometry.CornerRadius(u * 0.04f), style = Stroke(u * 0.03f))
  drawLine(Palette.Ink, c + Offset(0f, -u * 0.12f), c + Offset(0f, -u * 1.42f), u * 0.13f)
  drawLine(iron, c + Offset(0f, -u * 0.12f), c + Offset(0f, -u * 1.42f), u * 0.08f)
  drawCircle(iron, u * 0.07f, c + Offset(0f, -u * 1.45f))
  // Scrolled bracket.
  val arm = Path().apply {
    moveTo(c.x, c.y - u * 1.3f); quadraticTo(c.x + u * 0.2f, c.y - u * 1.42f, c.x + u * 0.32f, c.y - u * 1.3f)
    moveTo(c.x, c.y - u * 1.08f); quadraticTo(c.x + u * 0.16f, c.y - u * 1.12f, c.x + u * 0.12f, c.y - u * 1.26f)
  }
  drawPath(arm, iron, style = Stroke(u * 0.05f, cap = StrokeCap.Round))
  val lamp = c + Offset(u * 0.32f, -u * 1.1f)
  val flick = 0.55f + 0.08f * sin(time * 4f) + 0.05f * sin(time * 11.3f)
  drawGlow(lamp, u * 0.85f, Color(0xFFFFD57A), flick)
  drawLine(iron, lamp + Offset(0f, -u * 0.2f), lamp + Offset(0f, -u * 0.13f), u * 0.03f)
  val cage = Path().apply {
    moveTo(lamp.x - u * 0.12f, lamp.y - u * 0.1f); lineTo(lamp.x + u * 0.12f, lamp.y - u * 0.1f)
    lineTo(lamp.x + u * 0.09f, lamp.y + u * 0.14f); lineTo(lamp.x - u * 0.09f, lamp.y + u * 0.14f); close()
  }
  drawPath(cage, Color(0xFFFFE08A))
  drawCircle(Color(0xFFFFFFFF).copy(alpha = 0.7f), u * 0.04f, lamp + Offset(0f, u * 0.02f))
  drawLine(iron, lamp + Offset(0f, -u * 0.1f), lamp + Offset(0f, u * 0.14f), u * 0.025f)
  drawPath(cage, Palette.Ink, style = Stroke(u * 0.035f))
  val hood = Path().apply { moveTo(lamp.x - u * 0.16f, lamp.y - u * 0.1f); lineTo(lamp.x, lamp.y - u * 0.22f); lineTo(lamp.x + u * 0.16f, lamp.y - u * 0.1f); close() }
  drawPath(hood, iron)
  drawPath(hood, Palette.Ink, style = Stroke(u * 0.03f))
}

/**
 * Session 15: Bramwell's Supply Stall: bark-lined timber posts under a crossbeam and striped scalloped awning, two
 * hanging lanterns that flicker, a plank counter of wares, a weapon rack (sword, spear, axe) on the left and
 * stacked crates and a hooped barrel on the right, washed with soft watercolor shade.
 */
private fun DrawScope.drawMarketStall(c: Offset, r: Float, u: Float, ink: Stroke, time: Float) {
  drawOval(Color(0x264A3A20), Offset(c.x - r * 2.5f, c.y - r * 0.55f), Size(r * 5.0f, r * 1.1f))
  shadow(c, r * 1.9f, r * 0.5f)
  val beamY = c.y - r * 2.45f
  // Timber posts with bark strokes and a shaded side.
  for (px in listOf(-1.35f, 1.35f)) {
    val tl = Offset(c.x + r * px - u * 0.08f, beamY)
    val h = c.y - r * 0.1f - beamY
    drawRect(Log, tl, Size(u * 0.16f, h))
    drawRect(LogDark, tl + Offset(u * 0.1f, 0f), Size(u * 0.06f, h))
    for (k in 0 until 3) drawLine(LogDark, tl + Offset(u * 0.04f, h * (0.2f + 0.27f * k)), tl + Offset(u * 0.05f, h * (0.32f + 0.27f * k)), u * 0.02f)
    drawRect(Palette.Ink, tl, Size(u * 0.16f, h), style = Stroke(u * 0.03f))
  }
  // Crossbeam.
  drawRect(Log, Offset(c.x - r * 1.7f, beamY - u * 0.05f), Size(r * 3.4f, u * 0.14f))
  drawRect(Palette.Ink, Offset(c.x - r * 1.7f, beamY - u * 0.05f), Size(r * 3.4f, u * 0.14f), style = Stroke(u * 0.03f))
  // Weapon rack: an A-frame behind the counter's west end holding a sword, a spear and an axe.
  val rack = Offset(c.x - r * 0.85f, c.y - r * 0.6f)
  drawLine(Palette.Ink, rack + Offset(-r * 0.32f, 0f), rack + Offset(-r * 0.2f, -r * 1.25f), u * 0.09f)
  drawLine(Palette.Ink, rack + Offset(r * 0.32f, 0f), rack + Offset(r * 0.2f, -r * 1.25f), u * 0.09f)
  drawLine(LogDark, rack + Offset(-r * 0.32f, 0f), rack + Offset(-r * 0.2f, -r * 1.25f), u * 0.055f)
  drawLine(LogDark, rack + Offset(r * 0.32f, 0f), rack + Offset(r * 0.2f, -r * 1.25f), u * 0.055f)
  // Spear (behind), sword and axe leaning on the crossbar.
  drawLine(Palette.Ink, rack + Offset(-r * 0.05f, -r * 0.02f), rack + Offset(-r * 0.12f, -r * 1.9f), u * 0.07f)
  drawLine(Color(0xFF8A5A30), rack + Offset(-r * 0.05f, -r * 0.02f), rack + Offset(-r * 0.12f, -r * 1.9f), u * 0.04f)
  val tip = rack + Offset(-r * 0.12f, -r * 1.9f)
  val spearHead = Path().apply { moveTo(tip.x - u * 0.06f, tip.y + u * 0.02f); lineTo(tip.x - u * 0.01f, tip.y - u * 0.22f); lineTo(tip.x + u * 0.05f, tip.y + u * 0.02f); close() }
  drawPath(spearHead, Color(0xFFC8CDD2))
  drawPath(spearHead, Palette.Ink, style = Stroke(u * 0.025f))
  val swordBase = rack + Offset(r * 0.15f, -r * 0.08f)
  drawLine(Palette.Ink, swordBase, swordBase + Offset(-r * 0.05f, -r * 1.35f), u * 0.09f)
  drawLine(Color(0xFFD4D9DE), swordBase + Offset(0f, -r * 0.3f), swordBase + Offset(-r * 0.05f, -r * 1.35f), u * 0.05f)
  drawLine(Color(0xFF6B4423), swordBase, swordBase + Offset(-r * 0.01f, -r * 0.3f), u * 0.05f)
  drawLine(Palette.Gold, swordBase + Offset(-r * 0.14f, -r * 0.3f), swordBase + Offset(r * 0.13f, -r * 0.3f), u * 0.05f, StrokeCap.Round)
  val axeHaft = rack + Offset(-r * 0.25f, -r * 0.05f)
  drawLine(Palette.Ink, axeHaft, axeHaft + Offset(-r * 0.3f, -r * 1.1f), u * 0.07f)
  drawLine(Color(0xFF8A5A30), axeHaft, axeHaft + Offset(-r * 0.3f, -r * 1.1f), u * 0.04f)
  val axeTop = axeHaft + Offset(-r * 0.3f, -r * 1.1f)
  val axe = Path().apply {
    moveTo(axeTop.x, axeTop.y); quadraticTo(axeTop.x - r * 0.42f, axeTop.y - r * 0.05f, axeTop.x - r * 0.36f, axeTop.y + r * 0.3f)
    lineTo(axeTop.x + r * 0.03f, axeTop.y + r * 0.2f); close()
  }
  drawPath(axe, Color(0xFFB4B9BE))
  drawPath(axe, Palette.Ink, style = Stroke(u * 0.03f))
  drawLine(Palette.Ink, rack + Offset(-r * 0.42f, -r * 0.75f), rack + Offset(r * 0.42f, -r * 0.75f), u * 0.08f)
  drawLine(Log, rack + Offset(-r * 0.42f, -r * 0.75f), rack + Offset(r * 0.42f, -r * 0.75f), u * 0.045f)
  // Counter with planks, a cloth runner and wares: apples, a blue potion, a loaf, a dagger.
  val counter = Offset(c.x - r * 1.4f, c.y - r * 0.75f)
  drawRect(Log, counter, Size(r * 2.8f, r * 0.9f))
  for (k in 1..3) drawLine(LogDark, counter + Offset(k * r * 0.7f, 0f), counter + Offset(k * r * 0.7f, r * 0.9f), u * 0.04f)
  drawRect(Color(0x33000000), counter + Offset(0f, r * 0.65f), Size(r * 2.8f, r * 0.25f))
  drawRect(Color(0xFF3B6A8A), counter + Offset(r * 0.25f, -u * 0.02f), Size(r * 2.3f, u * 0.09f))
  drawRect(Palette.Ink, counter, Size(r * 2.8f, r * 0.9f), style = ink)
  drawCircle(Color(0xFFC0392B), u * 0.1f, Offset(c.x - r * 0.9f, c.y - r * 0.85f))
  drawCircle(Color(0xFFD9503F), u * 0.1f, Offset(c.x - r * 0.65f, c.y - r * 0.85f))
  drawCircle(Color(0xFF8DB43A), u * 0.09f, Offset(c.x - r * 0.78f, c.y - r * 1.0f))
  drawRoundRect(Color(0xFF3D7BFF), Offset(c.x - r * 0.3f, c.y - r * 1.15f), Size(u * 0.18f, u * 0.3f), androidx.compose.ui.geometry.CornerRadius(u * 0.06f))
  drawRect(Color(0xFFE8E2D0), Offset(c.x - r * 0.3f + u * 0.05f, c.y - r * 1.15f - u * 0.06f), Size(u * 0.08f, u * 0.07f))
  drawOval(Color(0xFFD8A048), Offset(c.x + r * 0.05f, c.y - r * 1.0f), Size(u * 0.42f, u * 0.2f))
  drawRect(Color(0xFFB0B6BC), Offset(c.x + r * 0.6f, c.y - r * 0.95f), Size(u * 0.45f, u * 0.07f))
  // Striped scalloped awning on the crossbeam.
  val top = c.y - r * 2.55f
  for (i in 0 until 6) {
    val x = c.x - r * 1.55f + i * r * 0.52f
    val col = if (i % 2 == 0) Color(0xFFC8322A) else Color(0xFFF3E3BC)
    drawRect(col, Offset(x, top), Size(r * 0.52f, r * 0.55f))
    drawArc(col, 0f, 180f, true, Offset(x, top + r * 0.3f), Size(r * 0.52f, r * 0.5f))
    drawArc(Palette.Ink, 0f, 180f, false, Offset(x, top + r * 0.3f), Size(r * 0.52f, r * 0.5f), style = Stroke(u * 0.02f))
  }
  drawRect(Color(0x22000000), Offset(c.x - r * 1.55f, top + r * 0.38f), Size(r * 3.12f, r * 0.17f))
  drawRect(Palette.Ink, Offset(c.x - r * 1.55f, top), Size(r * 3.12f, r * 0.55f), style = ink)
  // Two hanging lanterns under the awning.
  for ((k, lx) in listOf(-0.95f, 0.95f).withIndex()) {
    val hook = Offset(c.x + r * lx, top + r * 0.8f)
    val lamp = hook + Offset(0f, r * 0.42f)
    val flick = 0.5f + 0.08f * sin(time * 4f + k * 2f) + 0.05f * sin(time * 11.3f + k)
    drawGlow(lamp, u * 0.75f, Color(0xFFFFD57A), flick)
    drawLine(Color(0xFF2E2620), hook, lamp - Offset(0f, u * 0.13f), u * 0.025f)
    val cage = Path().apply {
      moveTo(lamp.x - u * 0.1f, lamp.y - u * 0.09f); lineTo(lamp.x + u * 0.1f, lamp.y - u * 0.09f)
      lineTo(lamp.x + u * 0.08f, lamp.y + u * 0.12f); lineTo(lamp.x - u * 0.08f, lamp.y + u * 0.12f); close()
    }
    drawPath(cage, Color(0xFFFFE08A))
    drawLine(Color(0xFF2E2620), lamp + Offset(0f, -u * 0.09f), lamp + Offset(0f, u * 0.12f), u * 0.02f)
    drawPath(cage, Palette.Ink, style = Stroke(u * 0.03f))
    drawPath(Path().apply { moveTo(lamp.x - u * 0.13f, lamp.y - u * 0.09f); lineTo(lamp.x, lamp.y - u * 0.19f); lineTo(lamp.x + u * 0.13f, lamp.y - u * 0.09f); close() }, Color(0xFF2E2620))
  }
  // Hanging sign with a gold coin.
  val sign = Offset(c.x + r * 1.75f, beamY + u * 0.15f)
  drawLine(Palette.Ink, Offset(c.x + r * 1.45f, beamY + u * 0.02f), Offset(c.x + r * 2.1f, beamY + u * 0.02f), u * 0.05f)
  drawLine(Palette.Ink, sign + Offset(-r * 0.2f, -u * 0.12f), sign + Offset(-r * 0.2f, 0f), u * 0.02f)
  drawLine(Palette.Ink, sign + Offset(r * 0.2f, -u * 0.12f), sign + Offset(r * 0.2f, 0f), u * 0.02f)
  drawRoundRect(Color(0xFF9A6A3A), sign + Offset(-r * 0.3f, 0f), Size(r * 0.6f, r * 0.4f), androidx.compose.ui.geometry.CornerRadius(u * 0.04f))
  drawCircle(Palette.Gold, r * 0.1f, sign + Offset(0f, r * 0.2f))
  drawRoundRect(Palette.Ink, sign + Offset(-r * 0.3f, 0f), Size(r * 0.6f, r * 0.4f), androidx.compose.ui.geometry.CornerRadius(u * 0.04f), style = Stroke(u * 0.03f))
  // Stacked crates and a hooped barrel beside the counter.
  fun crate(tl: Offset, w: Float, h: Float) {
    drawRect(Color(0xFF9A6A3A), tl, Size(w, h))
    drawRect(Color(0x22000000), tl + Offset(w * 0.75f, 0f), Size(w * 0.25f, h))
    drawLine(LogDark, tl, tl + Offset(w, h), u * 0.04f)
    drawLine(LogDark, tl + Offset(0f, h * 0.15f), tl + Offset(w, h * 0.15f), u * 0.03f)
    drawRect(Palette.Ink, tl, Size(w, h), style = Stroke(u * 0.035f))
  }
  crate(Offset(c.x + r * 1.5f, c.y - r * 0.62f), r * 0.68f, r * 0.62f)
  crate(Offset(c.x + r * 1.6f, c.y - r * 1.17f), r * 0.52f, r * 0.55f)
  val barrel = Offset(c.x + r * 2.45f, c.y - r * 0.68f)
  drawRoundRect(Color(0xFF8A5A30), barrel, Size(r * 0.55f, r * 0.72f), androidx.compose.ui.geometry.CornerRadius(r * 0.18f))
  drawRect(Color(0x26000000), barrel + Offset(r * 0.38f, r * 0.05f), Size(r * 0.12f, r * 0.62f))
  for (hy in listOf(0.16f, 0.56f)) drawLine(Color(0xFF3A3028), barrel + Offset(0f, r * hy), barrel + Offset(r * 0.55f, r * hy), u * 0.045f)
  drawRoundRect(Palette.Ink, barrel, Size(r * 0.55f, r * 0.72f), androidx.compose.ui.geometry.CornerRadius(r * 0.18f), style = Stroke(u * 0.035f))
}


/** The town forge: a stone hearth with a glowing mouth, a hood and rising embers. */
private fun DrawScope.drawForge(c: Offset, r: Float, u: Float, ink: Stroke, time: Float) {
  shadow(c, r * 1.4f)
  drawGlow(c + Offset(0f, -r * 0.5f), u * 2.2f, Color(0xFFFF7A2A), 0.3f + 0.06f * sin(time * 7f))
  // Chimney hood
  val hood = Path().apply {
    moveTo(c.x - r * 1.1f, c.y - r * 1.4f); lineTo(c.x - r * 0.4f, c.y - r * 2.6f); lineTo(c.x + r * 0.4f, c.y - r * 2.6f)
    lineTo(c.x + r * 1.1f, c.y - r * 1.4f); close()
  }
  drawPath(hood, Color(0xFF5A5450))
  drawPath(hood, Palette.Ink, style = ink)
  drawRect(Color(0xFF6E6862), Offset(c.x - r * 0.35f, c.y - r * 3.4f), Size(r * 0.7f, r * 0.85f))
  drawRect(Palette.Ink, Offset(c.x - r * 0.35f, c.y - r * 3.4f), Size(r * 0.7f, r * 0.85f), style = ink)
  // Stone hearth
  drawRoundRect(Color(0xFF7E7670), Offset(c.x - r * 1.2f, c.y - r * 1.45f), Size(r * 2.4f, r * 1.55f), androidx.compose.ui.geometry.CornerRadius(u * 0.15f))
  for (row in 0 until 3) for (col in 0 until 4) {
    val off = if (row % 2 == 0) 0f else r * 0.3f
    drawRoundRect(
      Color(0xFF948C84), Offset(c.x - r * 1.15f + col * r * 0.6f + off, c.y - r * 1.4f + row * r * 0.5f), Size(r * 0.5f, r * 0.42f),
      androidx.compose.ui.geometry.CornerRadius(u * 0.06f),
    )
  }
  // Glowing mouth
  val mouth = Offset(c.x - r * 0.55f, c.y - r * 1.0f)
  drawRoundRect(Color(0xFF2A0E06), mouth, Size(r * 1.1f, r * 0.7f), androidx.compose.ui.geometry.CornerRadius(u * 0.2f))
  drawRoundRect(Color(0xFFFF8A2A).copy(alpha = 0.75f + 0.25f * sin(time * 9f)), mouth + Offset(r * 0.1f, r * 0.25f), Size(r * 0.9f, r * 0.4f), androidx.compose.ui.geometry.CornerRadius(u * 0.15f))
  drawCircle(Color(0xFFFFD34A), u * 0.08f, mouth + Offset(r * 0.4f, r * 0.45f))
  drawRoundRect(Palette.Ink, Offset(c.x - r * 1.2f, c.y - r * 1.45f), Size(r * 2.4f, r * 1.55f), androidx.compose.ui.geometry.CornerRadius(u * 0.15f), style = ink)
  // Embers drifting up out of the chimney
  for (i in 0 until 9) {
    val phase = ((time * 0.55f + i / 9f) % 1f)
    val x = c.x + sin(phase * 7f + i * 1.7f) * r * 0.6f
    val y = c.y - r * 3.3f - phase * u * 2.2f
    drawCircle(Color(0xFFFFB347).copy(alpha = (1f - phase) * 0.9f), u * (0.05f + 0.03f * (1f - phase)), Offset(x, y))
  }
}

/** Session 15: the stone wishing well: a coursed, mossy drum, dark rippling water with a glinting coin, timber posts, a winch with rope and bucket, under a shingled roof. */
private fun DrawScope.drawWell(c: Offset, r: Float, u: Float, ink: Stroke, time: Float) {
  drawOval(Color(0x2A3A5A4A), Offset(c.x - r * 1.9f, c.y - r * 0.6f), Size(r * 3.8f, r * 1.2f))
  shadow(c, r * 1.5f, r * 0.55f)
  val rx = r * 1.15f
  val ry = r * 0.42f
  val topY = c.y - r * 1.05f
  val botY = c.y - r * 0.15f
  // Posts first (the back of the roof frame), then the drum in front of them.
  for (px in listOf(-0.98f, 0.98f)) {
    val tl = Offset(c.x + r * px - u * 0.045f, c.y - r * 2.75f)
    drawRect(Log, tl, Size(u * 0.09f, topY - tl.y + ry * 0.4f))
    drawRect(Palette.Ink, tl, Size(u * 0.09f, topY - tl.y + ry * 0.4f), style = Stroke(u * 0.025f))
  }
  // Winch log with a crank, the rope and a bucket.
  val winchY = c.y - r * 2.25f
  drawLine(Palette.Ink, Offset(c.x - r * 1.0f, winchY), Offset(c.x + r * 1.0f, winchY), u * 0.11f, StrokeCap.Round)
  drawLine(Color(0xFF8A5A30), Offset(c.x - r * 1.0f, winchY), Offset(c.x + r * 1.0f, winchY), u * 0.07f, StrokeCap.Round)
  val crankA = time * 0.8f
  val crank = Offset(c.x + r * 1.1f, winchY)
  drawLine(Color(0xFF3A3028), crank, crank + Offset(cos(crankA) * r * 0.32f, sin(crankA) * r * 0.32f), u * 0.035f, StrokeCap.Round)
  val bucketY = c.y - r * 1.55f + sin(time * 1.1f) * r * 0.04f
  drawLine(Color(0xFFD8C8A0), Offset(c.x, winchY), Offset(c.x, bucketY), u * 0.02f)
  val bucket = Path().apply {
    moveTo(c.x - r * 0.2f, bucketY); lineTo(c.x + r * 0.2f, bucketY); lineTo(c.x + r * 0.16f, bucketY + r * 0.34f); lineTo(c.x - r * 0.16f, bucketY + r * 0.34f); close()
  }
  drawPath(bucket, Color(0xFF8A5A30))
  drawLine(Color(0xFF3A3028), Offset(c.x - r * 0.19f, bucketY + r * 0.1f), Offset(c.x + r * 0.19f, bucketY + r * 0.1f), u * 0.025f)
  drawPath(bucket, Palette.Ink, style = Stroke(u * 0.025f))
  // The drum: body, coursed stones, then the rim and the water.
  val drum = Path().apply {
    moveTo(c.x - rx, topY); lineTo(c.x - rx, botY)
    arcTo(Rect(c.x - rx, botY - ry, c.x + rx, botY + ry), 180f, -180f, false)
    lineTo(c.x + rx, topY); close()
  }
  drawPath(drum, Color(0xFF8D8880))
  for (row in 0 until 2) {
    val y = topY + (botY - topY) * (0.38f + 0.36f * row) + ry * 0.55f
    drawArc(Color(0xFF6A6660), 15f, 150f, false, Offset(c.x - rx, y - ry), Size(rx * 2f, ry * 2f), style = Stroke(u * 0.025f))
    for (k in 0 until 5) {
      val f = -0.8f + k * 0.4f + (if (row == 1) 0.2f else 0f)
      if (f > 0.85f) continue
      val bx = c.x + rx * f
      val by = y + ry * sqrt((1f - f * f).coerceAtLeast(0f))
      drawLine(Color(0xFF6A6660), Offset(bx, by - (botY - topY) * 0.36f), Offset(bx, by), u * 0.022f)
    }
  }
  drawRect(Color(0x22FFFFFF), Offset(c.x - rx * 0.85f, topY + ry * 0.4f), Size(rx * 0.25f, (botY - topY) * 0.8f))
  drawPath(drum, Palette.Ink, style = ink)
  drawOval(Color(0xFFA8A398), Offset(c.x - rx, topY - ry), Size(rx * 2f, ry * 2f))
  drawOval(Color(0xFF1E2A36), Offset(c.x - rx * 0.76f, topY - ry * 0.68f), Size(rx * 1.52f, ry * 1.36f))
  val shimmer = (time * 0.6f) % 1f
  drawArc(Color(0x557FB8D8), 200f, 70f, false, Offset(c.x - rx * 0.5f * (0.4f + shimmer), topY - ry * 0.45f * (0.4f + shimmer)),
    Size(rx * (0.4f + shimmer), ry * 0.9f * (0.4f + shimmer)), style = Stroke(u * 0.025f), alpha = 1f - shimmer)
  val glint = 0.5f + 0.5f * sin(time * 3.2f)
  drawCircle(Palette.Gold.copy(alpha = 0.6f + 0.4f * glint), u * 0.035f, Offset(c.x + rx * 0.25f, topY + ry * 0.1f))
  drawOval(Palette.Ink, Offset(c.x - rx, topY - ry), Size(rx * 2f, ry * 2f), style = Stroke(u * 0.035f))
  // Moss on the rim and at the foot.
  val moss = Color(0xFF4E7A34)
  drawOval(moss, Offset(c.x - rx * 1.02f, topY - ry * 0.2f), Size(rx * 0.45f, ry * 0.5f))
  drawOval(Color(0xFF7AA84C), Offset(c.x - rx * 0.95f, topY - ry * 0.15f), Size(rx * 0.22f, ry * 0.22f))
  drawOval(moss, Offset(c.x + rx * 0.45f, botY + ry * 0.35f), Size(rx * 0.5f, ry * 0.5f))
  // Shingled gable roof over the winch.
  val roof = Path().apply { moveTo(c.x - r * 1.5f, c.y - r * 2.55f); lineTo(c.x, c.y - r * 3.45f); lineTo(c.x + r * 1.5f, c.y - r * 2.55f); close() }
  drawPath(roof, Color(0xFF6A4A32))
  for (k in 1..2) {
    val t = k / 3f
    val y = c.y - r * 3.45f + (r * 0.9f) * t
    drawLine(Color(0xFF4A3222), Offset(c.x - r * 1.5f * t, y), Offset(c.x + r * 1.5f * t, y), u * 0.025f)
  }
  drawLine(Color(0x33FFFFFF), Offset(c.x - r * 1.4f, c.y - r * 2.58f), Offset(c.x, c.y - r * 3.4f), u * 0.03f)
  drawPath(roof, Palette.Ink, style = ink)
}

/** The carved stone North Gate: posts and lintel, y-sorted so the hero passes through it. */
private fun DrawScope.drawNorthGateArch(world: World, cam: Camera, ink: Stroke) {
  val u = cam.unit
  // Carved stone posts, y-sorted with the arch so a hero north of the gate passes behind them.
  for (gx in listOf(world.northGateLeft, world.northGateRight)) {
    val c = cam.s(Vec2(gx, world.hub.top))
    val tl = Offset(c.x - u * 0.42f, c.y - u * 1.9f)
    drawRect(Color(0xFF8D8A84), tl, Size(u * 0.84f, u * 2.3f))
    for (k in 1..3) drawLine(Color(0xFF6A6660), Offset(tl.x, tl.y + k * u * 0.55f), Offset(tl.x + u * 0.84f, tl.y + k * u * 0.55f), u * 0.04f)
    drawRect(Color(0xFFA8A49C), Offset(tl.x + u * 0.08f, tl.y + u * 0.08f), Size(u * 0.12f, u * 2.1f))
    drawRect(Palette.Ink, tl, Size(u * 0.84f, u * 2.3f), style = ink)
  }
  val l = cam.s(Vec2(world.northGateLeft - 0.42f, world.hub.top))
  val r = cam.s(Vec2(world.northGateRight + 0.42f, world.hub.top))
  val top = l.y - u * 2.6f
  val arch = Path().apply {
    moveTo(l.x, top + u * 0.7f); quadraticTo((l.x + r.x) / 2f, top - u * 0.45f, r.x, top + u * 0.7f)
    lineTo(r.x, top + u * 0.15f); quadraticTo((l.x + r.x) / 2f, top - u * 1.0f, l.x, top + u * 0.15f); close()
  }
  drawPath(arch, Color(0xFF9A968E))
  drawPath(arch, Palette.Ink, style = ink)
  // Keystone with a carved acorn
  val k = Offset((l.x + r.x) / 2f, top - u * 0.25f)
  drawRect(Color(0xFFB4AFA6), k - Offset(u * 0.25f, u * 0.28f), Size(u * 0.5f, u * 0.6f))
  drawRect(Palette.Ink, k - Offset(u * 0.25f, u * 0.28f), Size(u * 0.5f, u * 0.6f), style = Stroke(u * 0.035f))
  drawOval(Color(0xFF8A6A3A), Offset(k.x - u * 0.1f, k.y - u * 0.08f), Size(u * 0.2f, u * 0.26f))
  drawArc(Color(0xFF5A4022), 180f, 180f, true, Offset(k.x - u * 0.13f, k.y - u * 0.16f), Size(u * 0.26f, u * 0.18f))
  // Hanging banners
  for (x in listOf(l.x + u * 0.42f, r.x - u * 0.42f)) {
    val banner = Path().apply {
      moveTo(x - u * 0.2f, top + u * 0.4f); lineTo(x + u * 0.2f, top + u * 0.4f); lineTo(x + u * 0.2f, top + u * 1.2f)
      lineTo(x, top + u * 1.0f); lineTo(x - u * 0.2f, top + u * 1.2f); close()
    }
    drawPath(banner, Color(0xFF2E5426))
    drawPath(banner, Palette.Ink, style = Stroke(u * 0.03f))
    drawCircle(Palette.Gold, u * 0.06f, Offset(x, top + u * 0.7f))
  }
}

/** The iron-banded Shared Stash Chest, lid ajar with a gleam of gold. */
private fun DrawScope.drawStashChest(c: Offset, u: Float, ink: Stroke, time: Float) {
  shadow(c, u * 0.6f)
  val w = u * 1.1f
  val h = u * 0.6f
  val tl = Offset(c.x - w / 2f, c.y - h)
  drawGlow(c + Offset(0f, -h * 1.2f), u * 0.8f, Palette.Gold, 0.3f + 0.1f * sin(time * 3f))
  drawRect(Color(0xFF8A5A2E), tl, Size(w, h))
  drawRect(Color(0xFF5A5A62), Offset(tl.x + w * 0.15f, tl.y), Size(w * 0.1f, h))
  drawRect(Color(0xFF5A5A62), Offset(tl.x + w * 0.75f, tl.y), Size(w * 0.1f, h))
  drawRect(Palette.Ink, tl, Size(w, h), style = ink)
  val lid = Path().apply {
    moveTo(tl.x, tl.y); lineTo(tl.x + u * 0.05f, tl.y - h * 0.75f)
    quadraticTo(c.x, tl.y - h * 1.25f, tl.x + w - u * 0.05f, tl.y - h * 0.75f); lineTo(tl.x + w, tl.y); close()
  }
  drawPath(lid, Color(0xFF9A6A38))
  drawPath(lid, Palette.Ink, style = ink)
  drawLine(Palette.Gold, Offset(tl.x + u * 0.1f, tl.y - u * 0.03f), Offset(tl.x + w - u * 0.1f, tl.y - u * 0.03f), u * 0.05f)
  drawRect(Palette.Gold, Offset(c.x - u * 0.09f, tl.y + h * 0.15f), Size(u * 0.18f, u * 0.2f))
  drawRect(Palette.Ink, Offset(c.x - u * 0.09f, tl.y + h * 0.15f), Size(u * 0.18f, u * 0.2f), style = Stroke(u * 0.03f))
  val tw = (sin(time * 4f) + 1f) / 2f
  drawCircle(Color.White.copy(alpha = tw), u * 0.05f, Offset(c.x + u * 0.25f, tl.y - h * 0.9f))
}

/** Master Forge-Badger Garrick: a burly badger in a leather apron, hammering at his anvil. */
private fun DrawScope.drawGarrick(c: Offset, u: Float, ink: Stroke, time: Float, greet: Float = 99f) {
  // Anvil on his left
  val a = c + Offset(-u * 0.95f, 0f)
  shadow(a, u * 0.45f)
  drawRect(Color(0xFF5A4030), Offset(a.x - u * 0.18f, a.y - u * 0.45f), Size(u * 0.36f, u * 0.45f))
  val anvil = Path().apply {
    moveTo(a.x - u * 0.45f, a.y - u * 0.45f); lineTo(a.x + u * 0.35f, a.y - u * 0.45f); lineTo(a.x + u * 0.55f, a.y - u * 0.62f)
    lineTo(a.x + u * 0.35f, a.y - u * 0.75f); lineTo(a.x - u * 0.45f, a.y - u * 0.75f); lineTo(a.x - u * 0.6f, a.y - u * 0.62f); close()
  }
  drawPath(anvil, Color(0xFF4A4E56))
  drawPath(anvil, Palette.Ink, style = ink)
  // Glowing blade on the anvil
  drawLine(Color(0xFFFF9A3A), Offset(a.x - u * 0.3f, a.y - u * 0.78f), Offset(a.x + u * 0.3f, a.y - u * 0.8f), u * 0.07f)
  // Strike: hammer swings down every 1.2 s, with sparks on impact.
  val cycle = (time % 1.2f) / 1.2f
  val swing = if (cycle < 0.75f) -70f * (cycle / 0.75f) else -70f + 70f * ((cycle - 0.75f) / 0.25f)
  if (cycle < 0.15f) {
    for (i in 0 until 6) {
      val ang = -PI.toFloat() / 2f + (i - 2.5f) * 0.4f
      val d = u * (0.2f + cycle * 2.5f)
      drawCircle(Color(0xFFFFD34A).copy(alpha = 1f - cycle / 0.15f), u * 0.04f, Offset(a.x, a.y - u * 0.8f) + Offset(cos(ang), sin(ang)) * d)
    }
  }
  if (SpriteBank.has(SpriteId.GARRICK)) {
    // Session 7 sprite: the hammer comes down on the anvil once per 1.2 s cycle (action frame through the strike).
    shadow(c, u * 0.5f)
    val striking = cycle > 0.82f || cycle < 0.08f
    val f = SpriteAnimation.frame(SpriteMotion(time, moving = false, facingRight = true, sinceAction = if (striking) 0.08f else greet))
    drawSprite(SpriteId.GARRICK, if (striking) f.copy(pose = SpritePose.ACTION) else f, c, u)
    return
  }
  shadow(c, u * 0.5f)
  val body = c + Offset(0f, -u * 0.5f)
  // Body + leather apron
  drawOval(Color(0xFF6E6E74), Offset(body.x - u * 0.48f, body.y - u * 0.42f), Size(u * 0.96f, u * 0.9f))
  drawRoundRect(Color(0xFF7A4A28), Offset(body.x - u * 0.3f, body.y - u * 0.2f), Size(u * 0.6f, u * 0.62f), androidx.compose.ui.geometry.CornerRadius(u * 0.1f))
  drawLine(Color(0xFFC9A27A), Offset(body.x - u * 0.3f, body.y - u * 0.05f), Offset(body.x + u * 0.3f, body.y - u * 0.05f), u * 0.03f)
  drawOval(Palette.Ink, Offset(body.x - u * 0.48f, body.y - u * 0.42f), Size(u * 0.96f, u * 0.9f), style = ink)
  // Head: badger stripes
  val head = body + Offset(-u * 0.05f, -u * 0.55f)
  drawCircle(Color(0xFF2A2A2E), u * 0.34f, head)
  drawOval(Color.White, Offset(head.x - u * 0.09f, head.y - u * 0.34f), Size(u * 0.18f, u * 0.56f))
  drawOval(Color(0xFFE8E8EA), Offset(head.x - u * 0.33f, head.y - u * 0.05f), Size(u * 0.18f, u * 0.2f))
  drawOval(Color(0xFFE8E8EA), Offset(head.x + u * 0.15f, head.y - u * 0.05f), Size(u * 0.18f, u * 0.2f))
  drawCircle(Palette.Ink, u * 0.34f, head, style = ink)
  drawCircle(Color.Black, u * 0.05f, head + Offset(0f, u * 0.22f))
  drawCircle(Color(0xFFFFD34A), u * 0.035f, head + Offset(-u * 0.16f, -u * 0.02f))
  drawCircle(Color(0xFFFFD34A), u * 0.035f, head + Offset(u * 0.16f, -u * 0.02f))
  // Hammer arm
  val shoulder = body + Offset(-u * 0.35f, -u * 0.15f)
  rotate(swing, pivot = shoulder) {
    drawLine(Color(0xFF6E6E74), shoulder, shoulder + Offset(-u * 0.45f, -u * 0.2f), u * 0.16f, StrokeCap.Round)
    drawLine(Color(0xFF6B4423), shoulder + Offset(-u * 0.45f, -u * 0.2f), shoulder + Offset(-u * 0.45f, -u * 0.75f), u * 0.07f)
    drawRect(Color(0xFF8A8E96), shoulder + Offset(-u * 0.62f, -u * 0.95f), Size(u * 0.34f, u * 0.22f))
    drawRect(Palette.Ink, shoulder + Offset(-u * 0.62f, -u * 0.95f), Size(u * 0.34f, u * 0.22f), style = Stroke(u * 0.03f))
  }
}

// =====================================================================================
// Crypt creatures
// =====================================================================================

private fun DrawScope.drawRatKnight(r: Float, ink: Stroke, t: Float) {
  val tail = Path().apply { moveTo(-r * 0.8f, -r * 0.4f); quadraticTo(-r * 1.7f, -r * (0.2f + 0.25f * sin(t * 7f)), -r * 1.9f, -r * 0.9f) }
  drawPath(tail, Color(0xFFD89A9A), style = Stroke(r * 0.13f, cap = StrokeCap.Round))
  // Body in rusted mail
  drawOval(Color(0xFF7A7068), Offset(-r * 0.85f, -r * 1.6f), Size(r * 1.7f, r * 1.6f))
  drawOval(Color(0xFF8E8A84), Offset(-r * 0.6f, -r * 1.4f), Size(r * 1.2f, r * 1.1f))
  for (i in 0 until 3) drawArc(Color(0xFF6A6660), 0f, 180f, false, Offset(-r * 0.5f, -r * (1.3f - i * 0.3f)), Size(r * 1.0f, r * 0.3f), style = Stroke(r * 0.05f))
  drawOval(Palette.Ink, Offset(-r * 0.85f, -r * 1.6f), Size(r * 1.7f, r * 1.6f), style = ink)
  // Shield on the back arm
  drawOval(Color(0xFF7A2A2A), Offset(-r * 1.25f, -r * 1.35f), Size(r * 0.7f, r * 0.95f))
  drawLine(Palette.Gold, Offset(-r * 0.9f, -r * 1.3f), Offset(-r * 0.9f, -r * 0.45f), r * 0.08f)
  drawOval(Palette.Ink, Offset(-r * 1.25f, -r * 1.35f), Size(r * 0.7f, r * 0.95f), style = ink)
  // Head with a pot helm
  val head = Offset(r * 0.45f, -r * 1.85f)
  drawCircle(Color(0xFF8C8478), r * 0.5f, head)
  drawCircle(Color(0xFFE8A0A0), r * 0.1f, head + Offset(r * 0.5f, r * 0.12f))
  drawArc(Color(0xFF6E737A), 180f, 180f, true, Offset(head.x - r * 0.55f, head.y - r * 0.6f), Size(r * 1.1f, r * 0.9f))
  drawRect(Color(0xFF6E737A), Offset(head.x - r * 0.58f, head.y - r * 0.18f), Size(r * 1.16f, r * 0.14f))
  drawArc(Palette.Ink, 180f, 180f, true, Offset(head.x - r * 0.55f, head.y - r * 0.6f), Size(r * 1.1f, r * 0.9f), style = ink)
  drawCircle(Color(0xFFFF4A2A), r * 0.08f, head + Offset(r * 0.25f, -r * 0.0f))
  // Sword
  drawLine(Color(0xFFB8BCC2), Offset(r * 0.85f, -r * 1.0f), Offset(r * 1.7f, -r * 1.9f), r * 0.12f)
  drawLine(Palette.Ink, Offset(r * 0.85f, -r * 1.0f), Offset(r * 1.7f, -r * 1.9f), r * 0.03f)
  drawLine(Color(0xFF6B4423), Offset(r * 0.7f, -r * 1.25f), Offset(r * 1.0f, -r * 0.8f), r * 0.1f)
}

private fun DrawScope.drawCandleWraith(r: Float, ink: Stroke, t: Float) {
  val bob = sin(t * 3f) * r * 0.15f
  translate(0f, -r * 0.4f + bob) {
    drawGlow(Offset(0f, -r * 1.5f), r * 2.2f, Color(0xFFFFE9A0), 0.25f)
    val body = Path().apply {
      moveTo(-r * 0.7f, -r * 1.4f); quadraticTo(-r * 0.75f, -r * 2.5f, 0f, -r * 2.55f); quadraticTo(r * 0.75f, -r * 2.5f, r * 0.7f, -r * 1.4f)
      lineTo(r * 0.8f, -r * 0.2f)
      for (i in 0 until 4) {
        val x0 = r * 0.8f - i * r * 0.4f
        quadraticTo(x0 - r * 0.2f, -r * (0.55f + 0.15f * sin(t * 6f + i)), x0 - r * 0.4f, -r * 0.2f)
      }
      close()
    }
    drawPath(body, Color(0xDDEDE8F2))
    drawPath(body, Palette.Ink, style = ink)
    // Wax drips
    for (x in listOf(-r * 0.4f, r * 0.15f, r * 0.45f)) drawLine(Color(0xFFF8F2E0), Offset(x, -r * 2.3f), Offset(x, -r * (1.8f - abs(x) / r * 0.3f)), r * 0.12f, StrokeCap.Round)
    // Eyes
    drawOval(Color(0xFF2A2440), Offset(-r * 0.05f, -r * 2.0f), Size(r * 0.22f, r * 0.3f))
    drawOval(Color(0xFF2A2440), Offset(r * 0.3f, -r * 2.0f), Size(r * 0.22f, r * 0.3f))
    drawCircle(Color(0xFFFFB347), r * 0.05f, Offset(r * 0.06f, -r * 1.86f))
    drawCircle(Color(0xFFFFB347), r * 0.05f, Offset(r * 0.41f, -r * 1.86f))
    // Candle on the head
    drawRect(Color(0xFFF8F2E0), Offset(-r * 0.12f, -r * 3.1f), Size(r * 0.24f, r * 0.6f))
    drawRect(Palette.Ink, Offset(-r * 0.12f, -r * 3.1f), Size(r * 0.24f, r * 0.6f), style = Stroke(r * 0.04f))
    drawFlame(Offset(0f, -r * 3.1f), r * 0.6f, t)
  }
}

private fun DrawScope.drawGargoyle(r: Float, ink: Stroke, awake: Boolean) {
  val stone = if (awake) Color(0xFF7E7886) else Color(0xFF8E8A90)
  val dark = Color(0xFF5A5662)
  // Wings
  for (dir in listOf(-1f, 1f)) {
    val wing = Path().apply {
      moveTo(-r * 0.2f, -r * 1.5f); lineTo(-r * 0.2f + dir * r * 1.4f, -r * 2.5f); lineTo(-r * 0.2f + dir * r * 1.2f, -r * 1.9f)
      lineTo(-r * 0.2f + dir * r * 1.5f, -r * 1.6f); lineTo(-r * 0.2f + dir * r * 0.9f, -r * 1.2f); close()
    }
    drawPath(wing, dark)
    drawPath(wing, Palette.Ink, style = ink)
  }
  // Pedestal-hunched body
  drawRoundRect(dark, Offset(-r * 0.9f, -r * 0.35f), Size(r * 1.8f, r * 0.35f), androidx.compose.ui.geometry.CornerRadius(r * 0.1f))
  drawOval(stone, Offset(-r * 0.8f, -r * 1.8f), Size(r * 1.6f, r * 1.6f))
  drawLine(dark, Offset(-r * 0.3f, -r * 1.4f), Offset(-r * 0.1f, -r * 0.9f), r * 0.05f)
  drawOval(Palette.Ink, Offset(-r * 0.8f, -r * 1.8f), Size(r * 1.6f, r * 1.6f), style = ink)
  // Head with horns
  val head = Offset(r * 0.5f, -r * 1.9f)
  for (dx in listOf(-r * 0.25f, r * 0.2f)) {
    val horn = Path().apply { moveTo(head.x + dx - r * 0.1f, head.y - r * 0.3f); lineTo(head.x + dx - r * 0.25f, head.y - r * 0.9f); lineTo(head.x + dx + r * 0.12f, head.y - r * 0.35f); close() }
    drawPath(horn, dark)
    drawPath(horn, Palette.Ink, style = Stroke(r * 0.05f))
  }
  drawCircle(stone, r * 0.5f, head)
  drawCircle(Palette.Ink, r * 0.5f, head, style = ink)
  drawLine(Palette.Ink, head + Offset(r * 0.1f, r * 0.25f), head + Offset(r * 0.5f, r * 0.2f), r * 0.06f)
  val eye = if (awake) Color(0xFFFF3A2A) else Color(0xFF4A4650)
  drawCircle(eye, r * 0.09f, head + Offset(r * 0.1f, -r * 0.08f))
  drawCircle(eye, r * 0.09f, head + Offset(r * 0.35f, -r * 0.08f))
  // Claws
  for (i in 0 until 3) drawLine(Palette.Ink, Offset(r * 0.3f + i * r * 0.15f, -r * 0.4f), Offset(r * 0.35f + i * r * 0.15f, -r * 0.2f), r * 0.06f)
}

private fun DrawScope.drawAbbot(r: Float, ink: Stroke, t: Float, enraged: Boolean) {
  val robe = if (enraged) Color(0xFF4A1830) else Color(0xFF2E2238)
  // Bone staff with a hanging bell
  drawLine(Color(0xFFEDE6D2), Offset(r * 0.95f, 0f), Offset(r * 1.15f, -r * 3.4f), r * 0.12f, StrokeCap.Round)
  drawCircle(Color(0xFFEDE6D2), r * 0.18f, Offset(r * 1.15f, -r * 3.5f))
  drawLine(Palette.Ink, Offset(r * 1.15f, -r * 3.35f), Offset(r * 1.4f, -r * 3.0f + sin(t * 4f) * r * 0.05f), r * 0.03f)
  drawArc(Color(0xFFB08A3A), 180f, 180f, true, Offset(r * 1.25f, -r * 3.05f), Size(r * 0.3f, r * 0.4f))
  // Tattered robe
  val body = Path().apply {
    moveTo(-r * 0.9f, 0f); lineTo(-r * 0.55f, -r * 2.2f); lineTo(r * 0.55f, -r * 2.2f); lineTo(r * 0.9f, 0f)
    for (i in 0 until 5) lineTo(r * 0.9f - (i + 0.5f) * r * 0.36f, -r * (0.25f + 0.1f * ((i + 1) % 2)))
    close()
  }
  drawPath(body, robe)
  drawPath(body, Palette.Ink, style = ink)
  // Rope belt and a prayer-bead chain of tiny skulls
  drawLine(Color(0xFFB08A5A), Offset(-r * 0.7f, -r * 1.1f), Offset(r * 0.7f, -r * 1.1f), r * 0.1f)
  for (i in 0 until 4) drawCircle(Color(0xFFEDE6D2), r * 0.09f, Offset(-r * 0.35f + i * r * 0.22f, -r * (1.55f - abs(i - 1.5f) * 0.08f)))
  // Hood and skull face
  val head = Offset(r * 0.1f, -r * 2.55f)
  drawCircle(robe, r * 0.72f, head)
  drawCircle(Palette.Ink, r * 0.72f, head, style = ink)
  drawOval(Color(0xFF0E0A12), Offset(head.x - r * 0.48f, head.y - r * 0.45f), Size(r * 0.96f, r * 1.0f))
  drawOval(Color(0xFFEDE6D2), Offset(head.x - r * 0.33f, head.y - r * 0.3f), Size(r * 0.66f, r * 0.72f))
  val eyeGlow = if (enraged) Color(0xFFFF4A4A) else Color(0xFFB57AFF)
  drawCircle(Color(0xFF1A1220), r * 0.12f, head + Offset(-r * 0.12f, -r * 0.02f))
  drawCircle(Color(0xFF1A1220), r * 0.12f, head + Offset(r * 0.16f, -r * 0.02f))
  drawCircle(eyeGlow, r * 0.06f, head + Offset(-r * 0.12f, -r * 0.02f))
  drawCircle(eyeGlow, r * 0.06f, head + Offset(r * 0.16f, -r * 0.02f))
  for (i in 0 until 4) drawLine(Palette.Ink, head + Offset(-r * 0.12f + i * r * 0.09f, r * 0.25f), head + Offset(-r * 0.12f + i * r * 0.09f, r * 0.36f), r * 0.03f)
}

// =====================================================================================
// Hero #3 and pickups
// =====================================================================================

/** A row of little cross-stitches along a seam from [a] to [b]. */
private fun DrawScope.stitches(a: Offset, b: Offset, count: Int, size: Float, color: Color = Color(0xFF3A2418)) {
  val d = b - a
  val len = d.getDistance().coerceAtLeast(0.001f)
  val n = Offset(-d.y / len, d.x / len) * size
  for (i in 0..count) {
    val p = a + d * (i.toFloat() / count)
    drawLine(color, p - n, p + n, size * 0.45f)
  }
  drawLine(color.copy(alpha = 0.6f), a, b, size * 0.25f)
}

/** A sewing button with four holes. */
private fun DrawScope.drawButton(c: Offset, radius: Float, color: Color) {
  drawCircle(color, radius, c)
  drawCircle(Palette.Ink.copy(alpha = color.alpha), radius, c, style = Stroke(radius * 0.14f))
  drawCircle(Color.Black.copy(alpha = 0.25f * color.alpha), radius * 0.72f, c, style = Stroke(radius * 0.08f))
  for ((dx, dy) in listOf(-1 to -1, 1 to -1, -1 to 1, 1 to 1)) {
    drawCircle(Palette.Ink.copy(alpha = color.alpha), radius * 0.12f, c + Offset(dx * radius * 0.25f, dy * radius * 0.25f))
  }
}

/**
 * Portrait/body of the Teddy Bear Guardian, centred on the feet at (0,0), facing right: a
 * stitched-together patchwork bear with button eyes and a giant button for a shield.
 */
fun DrawScope.drawTeddyGuardian(r: Float, ink: Stroke, time: Float) {
  val fur = Color(0xFFB07A44)
  val furDark = Color(0xFF8A5A30)
  val belly = Color(0xFFEACB98)
  // Feet
  drawOval(furDark, Offset(-r * 0.7f, -r * 0.3f), Size(r * 0.6f, r * 0.35f))
  drawOval(furDark, Offset(r * 0.1f, -r * 0.3f), Size(r * 0.6f, r * 0.35f))
  // Round body
  drawOval(fur, Offset(-r * 0.85f, -r * 1.85f), Size(r * 1.7f, r * 1.75f))
  drawOval(belly, Offset(-r * 0.5f, -r * 1.45f), Size(r * 1.0f, r * 1.1f))
  stitches(Offset(-r * 0.35f, -r * 1.35f), Offset(-r * 0.35f, -r * 0.5f), 4, r * 0.06f)
  // Patchwork: a blue square patch and a red heart, both stitched on.
  rotate(-12f, pivot = Offset(-r * 0.55f, -r * 1.25f)) {
    drawRect(Color(0xFF4A7AB0), Offset(-r * 0.8f, -r * 1.5f), Size(r * 0.45f, r * 0.45f))
    drawRect(Palette.Ink, Offset(-r * 0.8f, -r * 1.5f), Size(r * 0.45f, r * 0.45f), style = Stroke(r * 0.04f))
    stitches(Offset(-r * 0.78f, -r * 1.06f), Offset(-r * 0.37f, -r * 1.06f), 3, r * 0.045f, Color(0xFFF3E3BC))
  }
  val heart = Path().apply {
    val hc = Offset(r * 0.12f, -r * 1.05f)
    moveTo(hc.x, hc.y + r * 0.16f)
    cubicTo(hc.x - r * 0.32f, hc.y - r * 0.05f, hc.x - r * 0.14f, hc.y - r * 0.3f, hc.x, hc.y - r * 0.12f)
    cubicTo(hc.x + r * 0.14f, hc.y - r * 0.3f, hc.x + r * 0.32f, hc.y - r * 0.05f, hc.x, hc.y + r * 0.16f)
    close()
  }
  drawPath(heart, Color(0xFFD9534F))
  drawPath(heart, Palette.Ink, style = Stroke(r * 0.04f))
  drawOval(Palette.Ink, Offset(-r * 0.85f, -r * 1.85f), Size(r * 1.7f, r * 1.75f), style = ink)
  // Head: ears, button eyes, stitched snout, a green forehead patch.
  val head = Offset(r * 0.15f, -r * 2.45f)
  for (dx in listOf(-r * 0.5f, r * 0.5f)) {
    drawCircle(fur, r * 0.26f, head + Offset(dx, -r * 0.5f))
    drawCircle(Color(0xFFF0B0A8), r * 0.13f, head + Offset(dx, -r * 0.5f))
    drawCircle(Palette.Ink, r * 0.26f, head + Offset(dx, -r * 0.5f), style = ink)
  }
  drawCircle(fur, r * 0.7f, head)
  drawRect(Color(0xFF6A9A4A), Offset(head.x - r * 0.42f, head.y - r * 0.62f), Size(r * 0.38f, r * 0.3f))
  stitches(Offset(head.x - r * 0.42f, head.y - r * 0.32f), Offset(head.x - r * 0.04f, head.y - r * 0.32f), 3, r * 0.04f, Color(0xFFF3E3BC))
  drawOval(belly, Offset(head.x + r * 0.05f, head.y - r * 0.02f), Size(r * 0.62f, r * 0.45f))
  drawCircle(Palette.Ink, r * 0.7f, head, style = ink)
  drawCircle(Color(0xFF2A1A10), r * 0.1f, head + Offset(r * 0.6f, r * 0.12f))
  drawLine(Palette.Ink, head + Offset(r * 0.6f, r * 0.2f), head + Offset(r * 0.5f, r * 0.33f), r * 0.04f)
  drawLine(Palette.Ink, head + Offset(r * 0.5f, r * 0.33f), head + Offset(r * 0.3f, r * 0.3f), r * 0.04f)
  drawButton(head + Offset(r * 0.32f, -r * 0.15f), r * 0.14f, Color(0xFF2A2A3A))
  drawButton(head + Offset(-r * 0.05f, -r * 0.12f), r * 0.12f, Color(0xFF7A3A2A))
  // Giant button shield, held out front.
  val shieldC = Offset(r * 0.95f, -r * 1.2f + sin(time * 2f) * r * 0.03f)
  drawButton(shieldC, r * 0.58f, Color(0xFFD9534F))
  drawCircle(Color.White.copy(alpha = 0.35f), r * 0.14f, shieldC + Offset(-r * 0.25f, -r * 0.3f))
}

/** A Forge Shard crystal lying on the ground. */
private fun DrawScope.drawShardCrystal(c: Offset, s: Float, time: Float) {
  drawGlow(c - Offset(0f, s * 0.6f), s * 2.6f, Color(0xFFC89BFF), 0.35f + 0.1f * sin(time * 4f))
  val gem = Path().apply { moveTo(c.x, c.y - s * 1.6f); lineTo(c.x + s * 0.6f, c.y - s * 0.6f); lineTo(c.x, c.y); lineTo(c.x - s * 0.6f, c.y - s * 0.6f); close() }
  drawPath(gem, Color(0xFFB07CFF))
  drawLine(Color(0xFFE6D4FF), Offset(c.x, c.y - s * 1.6f), Offset(c.x, c.y), s * 0.1f)
  drawPath(gem, Palette.Ink, style = Stroke(s * 0.15f))
}


// =====================================================================================
// Session 3: champions, hazards, orbs, waystones, chests, lair portals
// =====================================================================================

/** Name and modifiers floating over a champion: "Snotwhisker the Molten" / "Molten · Vampiric". */
private fun DrawScope.drawChampionPlate(e: com.example.froddom.engine.Enemy, cam: Camera, tm: TextMeasurer, hudRects: Collection<Rect>) {
  val u = cam.unit
  val c = cam.s(e.pos)
  val r = e.type.radius * u
  val color = Color(e.rank.color)
  val nameStyle = TextStyle(color = color, fontSize = (if (e.rank == MonsterRank.RARE) 12 else 10).sp, fontWeight = FontWeight.Black, fontFamily = MedievalFont)
  val name = tm.measure(e.displayName, nameStyle, softWrap = false, maxLines = 1)
  val modsText = if (e.rank == MonsterRank.RARE) e.mods.joinToString(" · ") { it.displayName } else ""
  val modsLayout = if (modsText.isEmpty()) null else tm.measure(modsText, TextStyle(color = Color(0xFFE8DCC0), fontSize = 9.sp, fontWeight = FontWeight.Bold), softWrap = false, maxLines = 1)
  val barTop = healthBarY(e, cam) - 2f
  val h = name.size.height + (modsLayout?.size?.height ?: 0)
  val w = maxOf(name.size.width, modsLayout?.size?.width ?: 0)
  val tl = Offset(c.x - w / 2f, barTop - h - u * 0.08f)
  if (underHud(tl.x - 5f, tl.y - 2f, w + 10f, h + 4f, hudRects)) return
  drawRoundRect(Color(0xCC120C06), tl - Offset(5f, 2f), Size(w + 10f, h + 4f), androidx.compose.ui.geometry.CornerRadius(6f, 6f))
  drawRoundRect(color.copy(alpha = 0.7f), tl - Offset(5f, 2f), Size(w + 10f, h + 4f), androidx.compose.ui.geometry.CornerRadius(6f, 6f), style = Stroke(1.5f))
  drawText(name, topLeft = Offset(c.x - name.size.width / 2f, tl.y))
  if (modsLayout != null) drawText(modsLayout, topLeft = Offset(c.x - modsLayout.size.width / 2f, tl.y + name.size.height))
}

private fun DrawScope.drawHazard(h: Hazard, cam: Camera, time: Float) {
  val u = cam.unit
  val c = cam.s(h.pos)
  val r = h.radius * u
  when (h.kind) {
    HazardKind.SCRAP_RING -> drawScrapVortex(h, cam, time)
    HazardKind.BONE_RING -> {
      // Session 8 Ossuary ring: a violet circle swells for the fuse, bursts white-hot, then fades.
      val age = h.total - h.timeLeft
      val fuse = GameEngine.RING_FUSE
      if (age < fuse) {
        val p = (age / fuse).coerceIn(0f, 1f)
        drawCircle(Color(0xFF6A2A9A).copy(alpha = 0.16f + 0.22f * p), r, c)
        drawCircle(Color(0xFFD8B8FF).copy(alpha = 0.55f), r * p, c, style = Stroke(u * 0.07f))
        drawCircle(Color(0xFF9B5ACF), r, c, style = Stroke(u * (0.05f + 0.05f * p), pathEffect = PathEffect.dashPathEffect(floatArrayOf(u * 0.3f, u * 0.18f), time * u * 2f)))
        for (i in 0 until 6) {
          val a = i / 6f * 2f * PI.toFloat() + time * 0.8f
          drawCircle(Color(0xFFEDE3FF).copy(alpha = 0.5f + 0.5f * p), u * 0.08f, c + Offset(cos(a), sin(a) * 0.9f) * (r * 0.92f))
        }
      } else {
        val f = (h.timeLeft / (h.total - fuse)).coerceIn(0f, 1f)
        drawCircle(Color(0xFFEDE3FF).copy(alpha = 0.55f * f), r * (1f + 0.12f * (1f - f)), c)
        drawCircle(Color(0xFF9B5ACF).copy(alpha = f), r * (1f + 0.12f * (1f - f)), c, style = Stroke(u * 0.12f * f + 1f))
      }
    }
    HazardKind.SLAG_POOL -> {
      val fade = (h.timeLeft / h.total).coerceIn(0f, 1f)
      drawCircle(Color(0xFF3A2218).copy(alpha = 0.8f * fade), r * 1.1f, c)
      drawCircle(Color(0xFFFF6A1A).copy(alpha = 0.8f * fade), r * 0.85f, c)
      drawCircle(Color(0xFFFFD06A).copy(alpha = 0.7f * fade), r * 0.45f * (0.9f + 0.1f * sin(time * 6f)), c)
    }
    HazardKind.FLAME_TRAIL -> {
      val fade = (h.timeLeft / h.total).coerceIn(0f, 1f)
      drawCircle(Color(0xFFFF5A1A).copy(alpha = 0.35f * fade), r, c)
      drawFlame(c + Offset(0f, r * 0.3f), r * 1.2f * (0.5f + 0.5f * fade), time + h.pos.x)
    }
    HazardKind.MOLTEN_NOVA -> {
      val p = h.progress
      drawCircle(Color(0xFFFF6A1A).copy(alpha = 0.18f + 0.3f * p), r, c)
      drawCircle(Color(0xFFFFB03A).copy(alpha = 0.5f), r * p, c)
      drawCircle(Color(0xFFFF8A2A), r, c, style = Stroke(u * 0.07f))
    }
    HazardKind.ARCANE_ORB -> {
      val pulse = 1f + 0.15f * sin(time * 9f)
      drawGlow(c + Offset(0f, -u * 0.4f), r * 1.6f, Color(0xFF9C7BFF), 0.5f)
      drawCircle(Color(0xFF9C7BFF).copy(alpha = 0.22f), r, c, style = Stroke(u * 0.04f))
      drawCircle(Color(0xFFE6DCFF), u * 0.2f * pulse, c + Offset(0f, -u * 0.4f))
      drawCircle(Color(0xFF6A48D8), u * 0.2f * pulse, c + Offset(0f, -u * 0.4f), style = Stroke(u * 0.05f))
    }
  }
}

/**
 * Session 11: Foreman Ironwhisker's Collapsing Scrap-Vortex. Three solid arcs of glowing slag and
 * clockwork teeth (a crisp orange-red telegraph), and between them the three safe gaps, each marked by
 * a pale-teal wedge running from the ring to the Foreman with bright chevrons at its mouth. During the
 * fuse the ring flickers dashed at full size; then it contracts, solid, onto the Foreman.
 */
private fun DrawScope.drawScrapVortex(h: Hazard, cam: Camera, time: Float) {
  val u = cam.unit
  val c = cam.s(h.pos)
  val age = h.age
  val r = ScrapVortex.radiusAt(age) * u
  val band = ScrapVortex.BAND * u
  val live = ScrapVortex.live(age)
  val fuseP = (age / ScrapVortex.FUSE).coerceIn(0f, 1f)
  val struck = h.tick > 0f
  val gapDeg = degrees(ScrapVortex.GAP_WIDTH.toDouble()).toFloat()
  val segDeg = 360f / ScrapVortex.GAP_COUNT - gapDeg
  val tl = Offset(c.x - r, c.y - r)
  val sz = Size(2f * r, 2f * r)
  // Safe lanes: faint teal wedges from the ring's mouth to the centre.
  for (g in ScrapVortex.gapCentres(h.angle)) {
    val startDeg = degrees(g.toDouble()).toFloat() - gapDeg / 2f
    drawArc(Color(0xFF7FF5E0).copy(alpha = if (live) 0.16f else 0.10f + 0.08f * fuseP), startDeg, gapDeg, useCenter = true, topLeft = tl, size = sz)
    drawArc(Color(0xFFB8FFF2).copy(alpha = 0.55f), startDeg, gapDeg, useCenter = false, topLeft = tl, size = sz, style = Stroke(u * 0.05f))
    // Chevrons at the gap mouth, pointing inward.
    val mouth = c + Offset(cos(g), sin(g)) * r
    val inward = Offset(-cos(g), -sin(g))
    val side = Offset(-sin(g), cos(g))
    for (k in 0 until 2) {
      val tip = mouth + inward * (u * (0.35f + 0.35f * k + 0.12f * sin(time * 8f)))
      val a1 = tip - inward * (u * 0.28f) + side * (u * 0.26f)
      val a2 = tip - inward * (u * 0.28f) - side * (u * 0.26f)
      drawLine(Color(0xFFE8FFFA), a1, tip, u * 0.07f, cap = StrokeCap.Round)
      drawLine(Color(0xFFE8FFFA), a2, tip, u * 0.07f, cap = StrokeCap.Round)
    }
  }
  // The solid segments.
  for (g in ScrapVortex.gapCentres(h.angle)) {
    val startDeg = degrees(g.toDouble()).toFloat() + gapDeg / 2f
    if (!live) {
      val flick = 0.45f + 0.35f * fuseP + 0.2f * sin(time * 18f)
      drawArc(Color(0xFFFF5A1A).copy(alpha = flick.coerceIn(0f, 1f)), startDeg, segDeg, useCenter = false, topLeft = tl, size = sz,
        style = Stroke(band * (0.35f + 0.65f * fuseP), pathEffect = PathEffect.dashPathEffect(floatArrayOf(u * 0.5f, u * 0.25f), time * u * 3f)))
      continue
    }
    val alpha = if (struck) 0.75f else 1f
    drawArc(Color(0xFF2A1810).copy(alpha = 0.85f * alpha), startDeg, segDeg, useCenter = false, topLeft = tl, size = sz, style = Stroke(band * 1.25f, cap = StrokeCap.Butt))
    drawArc(Color(0xFFFF5A1A).copy(alpha = alpha), startDeg, segDeg, useCenter = false, topLeft = tl, size = sz, style = Stroke(band, cap = StrokeCap.Butt))
    drawArc(Color(0xFFFFD06A).copy(alpha = alpha), startDeg, segDeg, useCenter = false, topLeft = tl, size = sz, style = Stroke(band * 0.28f, cap = StrokeCap.Butt))
    // Clockwork teeth riding the ring.
    val teeth = maxOf(3, (r * radians(segDeg.toDouble()).toFloat() / (u * 0.9f)).toInt())
    for (i in 0 until teeth) {
      val a = radians((startDeg + segDeg * (i + 0.5f) / teeth).toDouble()).toFloat()
      val p = c + Offset(cos(a), sin(a)) * r
      drawCircle(Color(0xFFC9963A), band * 0.42f, p)
      drawCircle(Color(0xFF3A2620), band * 0.42f, p, style = Stroke(u * 0.035f))
      drawCircle(Color(0xFF3A2620), band * 0.12f, p)
    }
  }
  if (live) drawCircle(Color(0xFFFF8A2A).copy(alpha = 0.10f), r, c)
}

/** How near (tiles) the hero must be for a prop to show its "lit" frame: the fire roars, the stash opens. */
private const val PROP_NEAR = 3.2f

/** Session 21: how long the Weasel holds its Smoke/Hurt frame after casting Smoke & Cloak. */
private const val SMOKE_POSE_HOLD = 0.35f
/** Session 26: how long a wounded hero holds the Hurt frame when not mid-attack (the white flash covers its first 0.12 s). */
private const val HURT_POSE_HOLD = 0.24f

/**
 * Session 21: vector fallback for the Weasel Skirmisher (until the sprite loads), centred on the feet at (0,0),
 * facing right: a long cream-bellied weasel in a hooded forest-plum cloak, a curved Fang-Dirk in each paw.
 */
fun DrawScope.drawWeaselSkirmisher(r: Float, ink: Stroke, time: Float) {
  val fur = Color(0xFF9A5E34)
  val plum = Color(0xFF5E2F58)
  // tail
  val tail = Path().apply { moveTo(-r * 0.4f, -r * 0.5f); quadraticTo(-r * 1.6f, -r * 0.4f, -r * 1.5f, -r * 1.3f + r * 0.08f * sin(time * 3f)) }
  drawPath(tail, fur, style = Stroke(r * 0.32f, cap = StrokeCap.Round))
  drawPath(tail, Color(0xFF3A2416), style = Stroke(r * 0.12f, cap = StrokeCap.Round))
  // cloak
  val cloak = Path().apply {
    moveTo(-r * 0.15f, -r * 2.2f); quadraticTo(-r * 1.0f, -r * 1.3f, -r * 0.8f, -r * 0.15f); lineTo(r * 0.55f, -r * 0.2f)
    quadraticTo(r * 0.7f, -r * 1.3f, r * 0.3f, -r * 2.15f); close()
  }
  drawPath(cloak, plum)
  drawPath(cloak, Palette.Ink, style = ink)
  // belly
  drawOval(Color(0xFFF1E2C4), Offset(-r * 0.05f, -r * 1.55f), Size(r * 0.5f, r * 1.1f))
  // head + hood
  val head = Offset(r * 0.35f, -r * 2.35f)
  drawOval(fur, Offset(head.x - r * 0.35f, head.y - r * 0.4f), Size(r * 1.0f, r * 0.75f))
  drawOval(Color(0xFFF1E2C4), Offset(head.x + r * 0.15f, head.y - r * 0.05f), Size(r * 0.5f, r * 0.3f))
  drawOval(Palette.Ink, Offset(head.x - r * 0.35f, head.y - r * 0.4f), Size(r * 1.0f, r * 0.75f), style = ink)
  val hood = Path().apply { moveTo(head.x - r * 0.55f, head.y + r * 0.25f); quadraticTo(head.x - r * 0.3f, head.y - r * 0.85f, head.x + r * 0.45f, head.y - r * 0.45f); lineTo(head.x - r * 0.05f, head.y - r * 0.1f); close() }
  drawPath(hood, plum)
  drawPath(hood, Palette.Ink, style = ink)
  drawCircle(Color.Black, r * 0.07f, head + Offset(r * 0.32f, -r * 0.08f))
  drawCircle(Color(0xFF2B1E16), r * 0.08f, head + Offset(r * 0.68f, r * 0.02f))
  // twin curved Fang-Dirks
  for ((dx, rot) in listOf(r * 0.65f to -30f, r * 0.2f to 20f)) {
    rotate(rot, pivot = Offset(dx, -r * 1.05f)) {
      val blade = Path().apply { moveTo(dx, -r * 1.05f); quadraticTo(dx + r * 0.25f, -r * 1.55f, dx + r * 0.05f, -r * 1.95f); quadraticTo(dx + r * 0.08f, -r * 1.5f, dx - r * 0.08f, -r * 1.05f); close() }
      drawPath(blade, Color(0xFFDDE6E0))
      drawPath(blade, Palette.Ink, style = Stroke(r * 0.05f))
      drawLine(Color(0xFF5A3A1E), Offset(dx - r * 0.02f, -r * 1.05f), Offset(dx - r * 0.05f, -r * 0.8f), r * 0.11f, StrokeCap.Round)
    }
  }
}

/** Is this screen rectangle under any HUD panel? */
private fun underHud(x: Float, y: Float, w: Float, h: Float, hud: Collection<Rect>): Boolean =
  hud.any { x < it.right && x + w > it.left && y < it.bottom && y + h > it.top }

/**
 * Session 8 hand-inked props. The campfire flickers between its banked and roaring frames and roars
 * when the hero comes close; the stash chest swings open on its gold for a hero at hand (a wild treasure
 * chest glows shut until looted, then falls back to the plain vector open chest); the waystone's runes
 * wake once attuned, in a pulsing golden-azure aura. Returns false to fall back to the vector art.
 */
private fun DrawScope.drawPropSprite(kind: NpcKind, id: SpriteId, c: Offset, u: Float, time: Float, active: Boolean, near: Boolean): Boolean {
  val lit = when (kind) {
    NpcKind.CAMPFIRE -> near || (sin(time * 5.3f) + sin(time * 8.9f + 1.3f)) > 0.9f
    NpcKind.STASH -> near
    NpcKind.TREASURE_CHEST -> if (!active) return false else false
    NpcKind.WAYSTONE -> active
    else -> false
  }
  when (kind) {
    NpcKind.CAMPFIRE -> {
      drawCircle(Color(0x44FFB347), u * (1.5f + 0.1f * sin(time * 7f)) * (if (lit) 1.15f else 1f), c + Offset(0f, -u * 0.35f))
      shadow(c, u * 0.9f)
    }
    NpcKind.STASH -> shadow(c, u * 0.6f)
    NpcKind.TREASURE_CHEST -> {
      shadow(c, u * 0.5f)
      drawGlow(c + Offset(0f, -u * 0.5f), u * 0.9f, Palette.Gold, 0.25f + 0.1f * sin(time * 3.5f))
    }
    NpcKind.WAYSTONE -> {
      shadow(c, u * 0.8f)
      if (active) drawRuneAura(c + Offset(0f, -u * 1.15f), u * 2.45f, time)
    }
    else -> Unit
  }
  val breathe = if (kind == NpcKind.CAMPFIRE) 1f + 0.015f * sin(time * 9f) else 1f
  val f = SpriteFrame(if (lit) SpritePose.ACTION else SpritePose.IDLE, facingRight = true, scaleY = breathe)
  val sizeMul = if (kind == NpcKind.TREASURE_CHEST) 0.8f else 1f
  return drawSprite(id, f, c, u, sizeMul)
}

/** A side quest's token on the ground (scout tag, cursed censer, ember core, toll ledger). */
private fun DrawScope.drawQuestToken(c: Offset, u: Float, q: com.example.froddom.domain.SideQuest, time: Float) {
  val bob = sin(time * 3f) * u * 0.06f
  val p = c + Offset(0f, -u * 0.25f + bob)
  val col = when (q) {
    com.example.froddom.domain.SideQuest.CURSED_CENSERS -> Color(0xFFB07CFF)
    com.example.froddom.domain.SideQuest.EMBER_CORES -> Color(0xFFFF8A2A)
    com.example.froddom.domain.SideQuest.TOLL_LEDGERS -> Color(0xFFE8D9A8)
    else -> Color(0xFF8FD16A)
  }
  drawGlow(p, u * 0.6f, col, 0.5f)
  val tag = Path().apply {
    moveTo(p.x - u * 0.16f, p.y - u * 0.12f); lineTo(p.x + u * 0.1f, p.y - u * 0.12f); lineTo(p.x + u * 0.2f, p.y)
    lineTo(p.x + u * 0.1f, p.y + u * 0.12f); lineTo(p.x - u * 0.16f, p.y + u * 0.12f); close()
  }
  drawPath(tag, col)
  drawPath(tag, Palette.Ink, style = Stroke(u * 0.035f))
  drawCircle(Palette.Ink, u * 0.035f, p + Offset(u * 0.1f, 0f))
}

/** A Lair Seal Key glyph: a gold key (the Brass Sluice Lever reads as a key too, at this size). */
internal fun DrawScope.drawSealKeyGlyph(p: Offset, s: Float, key: com.example.froddom.domain.SealKey) {
  drawGlow(p, s * 2.6f, Palette.Gold, 0.4f)
  val col = if (key == com.example.froddom.domain.SealKey.WORKS) Color(0xFFD9A441) else Palette.Gold
  drawCircle(col, s * 0.5f, p + Offset(-s * 0.55f, 0f))
  drawCircle(Palette.Ink, s * 0.5f, p + Offset(-s * 0.55f, 0f), style = Stroke(s * 0.14f))
  drawCircle(Palette.Ink, s * 0.16f, p + Offset(-s * 0.55f, 0f))
  drawLine(col, p, p + Offset(s * 0.9f, 0f), s * 0.24f)
  drawLine(col, p + Offset(s * 0.6f, 0f), p + Offset(s * 0.6f, s * 0.35f), s * 0.18f)
  drawLine(col, p + Offset(s * 0.85f, 0f), p + Offset(s * 0.85f, s * 0.3f), s * 0.18f)
}

/** A crafting orb lying on the ground: a glowing bauble in the orb's colour. */
private fun DrawScope.drawOrbDrop(c: Offset, u: Float, color: Color, time: Float) {
  val bob = sin(time * 3f) * u * 0.05f
  val p = c + Offset(0f, -u * 0.2f + bob)
  drawGlow(p, u * 0.55f, color, 0.45f)
  drawCircle(color, u * 0.16f, p)
  drawCircle(Palette.Ink, u * 0.16f, p, style = Stroke(u * 0.035f))
  drawCircle(Color.White.copy(alpha = 0.75f), u * 0.05f, p + Offset(-u * 0.05f, -u * 0.06f))
}

/** An Ancient Waystone: a tall carved monolith whose runes glow cyan once attuned. */
private fun DrawScope.drawWaystone(c: Offset, u: Float, ink: Stroke, time: Float, attuned: Boolean) {
  shadow(c, u * 0.7f)
  val glow = if (attuned) Color(0xFF5FE8FF) else Color(0xFF7A8A90)
  if (attuned) drawGlow(c + Offset(0f, -u * 1.1f), u * 1.6f, glow, 0.25f + 0.08f * sin(time * 2.5f))
  // Base slab
  drawRect(Color(0xFF6E6A66), Offset(c.x - u * 0.6f, c.y - u * 0.25f), Size(u * 1.2f, u * 0.3f))
  drawRect(Palette.Ink, Offset(c.x - u * 0.6f, c.y - u * 0.25f), Size(u * 1.2f, u * 0.3f), style = ink)
  val stone = Path().apply {
    moveTo(c.x - u * 0.38f, c.y - u * 0.2f); lineTo(c.x - u * 0.3f, c.y - u * 2.0f); lineTo(c.x, c.y - u * 2.35f)
    lineTo(c.x + u * 0.3f, c.y - u * 2.0f); lineTo(c.x + u * 0.38f, c.y - u * 0.2f); close()
  }
  drawPath(stone, Color(0xFF8E8A84))
  drawPath(Path().apply {
    moveTo(c.x - u * 0.38f, c.y - u * 0.2f); lineTo(c.x - u * 0.3f, c.y - u * 2.0f); lineTo(c.x - u * 0.12f, c.y - u * 2.2f); lineTo(c.x - u * 0.16f, c.y - u * 0.2f); close()
  }, Color(0xFFA6A29C))
  drawPath(stone, Palette.Ink, style = ink)
  // Runes
  val runeA = if (attuned) 0.75f + 0.25f * sin(time * 3f) else 0.6f
  for (k in 0 until 4) {
    val y = c.y - u * (0.55f + k * 0.38f)
    val rune = Path().apply {
      moveTo(c.x - u * 0.1f, y); lineTo(c.x, y - u * 0.18f); lineTo(c.x + u * 0.1f, y)
      if (k % 2 == 0) { moveTo(c.x, y - u * 0.18f); lineTo(c.x, y + u * 0.05f) }
    }
    drawPath(rune, glow.copy(alpha = runeA), style = Stroke(u * 0.05f, cap = StrokeCap.Round))
  }
  if (attuned) {
    val a = time * 1.8f
    drawCircle(glow, u * 0.06f, c + Offset(cos(a) * u * 0.7f, -u * 1.3f + sin(a) * u * 0.25f))
    drawCircle(glow, u * 0.05f, c + Offset(cos(a + 3.1f) * u * 0.7f, -u * 1.0f + sin(a + 3.1f) * u * 0.25f))
  }
}

/** A banded treasure chest; once opened its lid hangs back and it sits dark. */
private fun DrawScope.drawTreasureChest(c: Offset, u: Float, ink: Stroke, time: Float, opened: Boolean) {
  shadow(c, u * 0.5f)
  val w = u * 0.9f
  val h = u * 0.5f
  val tl = Offset(c.x - w / 2f, c.y - h)
  if (!opened) drawGlow(c + Offset(0f, -h), u * 0.8f, Palette.Gold, 0.25f + 0.1f * sin(time * 3.5f))
  drawRect(Color(0xFF7A4A24), tl, Size(w, h))
  drawRect(Color(0xFF4A4A52), Offset(tl.x + w * 0.12f, tl.y), Size(w * 0.1f, h))
  drawRect(Color(0xFF4A4A52), Offset(tl.x + w * 0.78f, tl.y), Size(w * 0.1f, h))
  drawRect(Palette.Ink, tl, Size(w, h), style = ink)
  if (opened) {
    drawRect(Color(0xFF1A100A), Offset(tl.x + u * 0.05f, tl.y - u * 0.06f), Size(w - u * 0.1f, u * 0.1f))
    val lid = Path().apply { moveTo(tl.x, tl.y); lineTo(tl.x + u * 0.1f, tl.y - h * 0.9f); lineTo(tl.x + w - u * 0.1f, tl.y - h * 0.9f); lineTo(tl.x + w, tl.y); close() }
    drawPath(lid, Color(0xFF5A3A1E))
    drawPath(lid, Palette.Ink, style = ink)
  } else {
    val lid = Path().apply {
      moveTo(tl.x, tl.y); lineTo(tl.x + u * 0.04f, tl.y - h * 0.6f)
      quadraticTo(c.x, tl.y - h * 1.15f, tl.x + w - u * 0.04f, tl.y - h * 0.6f); lineTo(tl.x + w, tl.y); close()
    }
    drawPath(lid, Color(0xFF8E5A2C))
    drawPath(lid, Palette.Ink, style = ink)
    drawRect(Palette.Gold, Offset(c.x - u * 0.08f, tl.y + h * 0.1f), Size(u * 0.16f, u * 0.18f))
    drawRect(Palette.Ink, Offset(c.x - u * 0.08f, tl.y + h * 0.1f), Size(u * 0.16f, u * 0.18f), style = Stroke(u * 0.03f))
  }
}

/** A swirling lair portal: sickly green for Grimfang's Root-Den, violet for the Ossuary Sanctum. */
private fun DrawScope.drawPortal(c: Offset, u: Float, ink: Stroke, time: Float, lair: Lair, open: Boolean, big: Boolean) {
  val s = if (big) 1f else 0.8f
  val col = when (lair) {
    Lair.ROOT_DEN -> Color(0xFF9BD14A)
    Lair.OSSUARY_SANCTUM -> Color(0xFFB07CFF)
    Lair.FOREMANS_WORKS -> Color(0xFFFF8A2A)
    Lair.INQUISITORS_COURT -> Color(0xFFFFE08A)
  }
  val center = c + Offset(0f, -u * 1.0f * s)
  shadow(c, u * 0.8f * s)
  // Standing frame: roots or bone
  val frameCol = when (lair) {
    Lair.ROOT_DEN -> Color(0xFF4A2E1C)
    Lair.OSSUARY_SANCTUM -> Color(0xFFDCD4C0)
    Lair.FOREMANS_WORKS -> Color(0xFFC9963A)
    Lair.INQUISITORS_COURT -> Color(0xFFE8E0CC)
  }
  drawOval(frameCol, Offset(center.x - u * 0.75f * s, center.y - u * 1.0f * s), Size(u * 1.5f * s, u * 2.0f * s))
  drawOval(Palette.Ink, Offset(center.x - u * 0.75f * s, center.y - u * 1.0f * s), Size(u * 1.5f * s, u * 2.0f * s), style = ink)
  val inner = if (open) col else Color(0xFF3A3A3A)
  drawOval(Color(0xFF120A18), Offset(center.x - u * 0.58f * s, center.y - u * 0.82f * s), Size(u * 1.16f * s, u * 1.64f * s))
  if (open) {
    drawGlow(center, u * 1.4f * s, col, 0.3f + 0.1f * sin(time * 3f))
    for (k in 0 until 3) {
      val a = degrees((time * (2.2f + k * 0.6f) + k * 2.1f).toDouble()).toFloat()
      val rr = u * (0.5f - k * 0.13f) * s
      drawArc(inner.copy(alpha = 0.85f - k * 0.2f), a, 220f, false, Offset(center.x - rr, center.y - rr * 1.35f), Size(rr * 2f, rr * 2.7f), style = Stroke(u * 0.08f, cap = StrokeCap.Round))
    }
  } else {
    // Sealed: thorny roots or a bone ward across it.
    for (k in 0 until 3) {
      val y = center.y - u * 0.4f * s + k * u * 0.4f * s
      drawLine(if (lair == Lair.ROOT_DEN) Color(0xFF6A3A6A) else Color(0xFFEDE6D2), Offset(center.x - u * 0.6f * s, y), Offset(center.x + u * 0.6f * s, y - u * 0.15f * s), u * 0.09f, StrokeCap.Round)
    }
  }
}

/** Session 6: the Golden Town Portal that opens in a boss arena on victory (home to Oakhaven Watch). */
private fun DrawScope.drawTownPortal(c: Offset, u: Float, ink: Stroke, time: Float) {
  val center = c + Offset(0f, -u * 1.05f)
  shadow(c, u * 0.8f)
  drawGlow(center, u * 1.8f, Palette.Gold, 0.35f + 0.1f * sin(time * 3f))
  drawOval(Color(0xFFFFF3C0), Offset(center.x - u * 0.7f, center.y - u * 1.0f), Size(u * 1.4f, u * 2.0f))
  for (k in 0 until 4) {
    val a = degrees((time * (2.6f + k * 0.5f) + k * 1.7f).toDouble()).toFloat()
    val rr = u * (0.62f - k * 0.12f)
    drawArc(Palette.Gold.copy(alpha = 0.95f - k * 0.18f), a, 230f, false, Offset(center.x - rr, center.y - rr * 1.4f), Size(rr * 2f, rr * 2.8f), style = Stroke(u * 0.09f, cap = StrokeCap.Round))
  }
  drawOval(Palette.Ink, Offset(center.x - u * 0.7f, center.y - u * 1.0f), Size(u * 1.4f, u * 2.0f), style = ink)
  // A little town banner: a roof peak above the oval.
  val roof = Path().apply {
    moveTo(center.x - u * 0.35f, center.y - u * 1.0f)
    lineTo(center.x, center.y - u * 1.35f)
    lineTo(center.x + u * 0.35f, center.y - u * 1.0f)
  }
  drawPath(roof, Palette.Gold, style = Stroke(u * 0.09f, cap = StrokeCap.Round))
}

/** Session 14: the Loot Filter's class-base marker, a gold five-point star with a soft pulsing halo. */
private fun DrawScope.drawClassBaseStar(c: Offset, r: Float, t: Float) {
  val pulse = 0.75f + 0.25f * kotlin.math.sin(t * 4f)
  drawCircle(Color(0x66FFC53D), r * 1.9f * pulse, c)
  val path = Path()
  for (i in 0 until 10) {
    val rad = if (i % 2 == 0) r else r * 0.45f
    val ang = -kotlin.math.PI.toFloat() / 2f + i * kotlin.math.PI.toFloat() / 5f
    val p = Offset(c.x + rad * kotlin.math.cos(ang), c.y + rad * kotlin.math.sin(ang))
    if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
  }
  path.close()
  drawPath(path, Palette.Gold)
  drawPath(path, Palette.Ink, style = Stroke(r * 0.16f))
}
