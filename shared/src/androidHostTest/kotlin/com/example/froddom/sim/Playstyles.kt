package com.example.froddom.sim

import com.example.froddom.domain.Keystone

/**
 * Session 63: how a person should fly a build, for the balance report: in quests and Rifts ([roaming]), against [bosses], and where the bot plays it
 * otherwise ([botDiffers]), so its results can be read for what they are. Advice from the rules of the game, not from the simulation.
 */
class Playstyle(val roaming: String, val bosses: String, val botDiffers: String)

object Playstyles {
  /** Keystones whose worth hangs on a moment the player makes. The bot's log keeps the share of the fight each is on. */
  val WINDOWS: Map<Keystone, String> = mapOf(
    Keystone.SHADOW_STEP_SKIRMISHER to "+25 % damage window up",
    Keystone.ELDRITCH_OVERCHARGE to "above half mana (+15 % damage)",
    Keystone.BLOODTHIRSTY_VANGUARD to "below half HP (+30 % damage instead of +12 %)",
  )

  val ALL: Map<String, Playstyle> = mapOf(
    "bear_ironclad_bastion" to Playstyle(
      "Walk in, Stuffing Roar to drag the pack onto you, then Fluff Cyclone once the Rage is there. Iron Stuffing makes you slow, so use Belly-Flop Leap freely to cross ground between packs.",
      "You are too slow to walk out of a big telegraph: hold Leap as the emergency exit and never spend it to close a gap. Take ordinary blows on the armour, and time Roar's shield for a hit you can't avoid.",
      "The bot also leaps to close a gap when nothing is coming, so the escape is sometimes on cooldown when a slam starts.",
    ),
    "bear_bloodthirsty_berserker" to Playstyle(
      "Leap in, Roar, Cyclone, and let Life on Hit from the crowd carry you. Hovering below half life is where the damage is, so save the flask for a real emergency.",
      "Ride below half life only while the boss's big slam is on cooldown: you take 12 % more from every hit. Roar's shield first, then trade; keep Leap for the slam.",
      "The bot drinks at 45 % life and never plans around the half-life bonus: it gets the +30 % only by accident.",
    ),
    "bear_righteous_bulwark" to Playstyle(
      "Stand in the thick of it: every block heals 4 % of Max HP and throws the blow back, so more attackers means more healing. Roar to gather them, Cyclone when full of Rage.",
      "Stay toe to toe and let ordinary swings come: blocks pay you for them. Hold Leap for telegraphed slams, because Block is a chance and the slam that gets through is the one that kills.",
      "The bot dodges anything telegraphed that it notices, as it should, but doesn't seek out extra attackers to block.",
    ),
    "bear_bulwark_vanguard_hybrid" to Playstyle(
      "Play it as the Bulwark until you are hurt, then as the Berserker: block and reflect through the pack, and use the space below half life to finish it with a Cyclone.",
      "Vanguard's 12 % extra damage taken eats part of what the shield saves, so don't face-tank slams. Leap is for escapes, Roar's shield for the stretch below half life.",
      "The bot drinks at 45 % life and doesn't hold a Cyclone for the +30 % stretch below half, where a person would aim it.",
    ),
    "cat_bulwark" to Playstyle(
      "Drop Sanctuary Ward in the middle of a pack and fight inside it: it heals, burns and strikes back while blocks do the same. Paw-Step Dash is on a 2.5 s cooldown, so use it to move from pack to pack.",
      "Lay the Ward where you can stay, not where a slam is about to land. Keep Lance on cooldown, step out on foot when there is time, and dash when there isn't.",
      "The bot casts the Ward as soon as it is ready, even just before it has to leave the spot, so its healing is lower than a careful player's.",
    ),
    "cat_hawk" to Playstyle(
      "Line foes up for the crescent and Lance, which pierce. You kill fast but are lightly built: strike, dash through, turn, repeat.",
      "Stay on the boss to keep the three-hit combo running. The Hawk costs 6 % move speed, so start walking out of telegraphs early and keep the dash in reserve.",
      "The bot also uses the dash to close gaps, and doesn't hold a Lance until foes line up for it.",
    ),
    "mole_arcanist" to Playstyle(
      "Hex the pack, pierce it with bolts from range, and Siphon only when several foes are close enough to pay back its 3 % life burn. Don't Blink just to travel: that burns 3 % too.",
      "Fight at bolt range with Hex always down. Every skill costs life, so Blink only to escape and Siphon when hurt, or just before a hit you can't avoid: what a full bar can't hold shields you for 4 s.",
      "The bot Siphons whenever two foes are close, even near full life, so it pays the burn for healing that is wasted.",
    ),
    "mole_conduit" to Playstyle(
      "Every skill heals 2 % of Max HP and costs 35 % less mana, so keep all three moving: Hex, Siphon and Blink on cooldown. Blink is free, which makes it a heal as well.",
      "Cycle Hex and Siphon steadily. Use spare Blinks for the heal while no slam is due, and hold it when one is.",
      "The bot keeps Blink for escapes and Siphon for close quarters, so it gives up much of the healing this Keystone is built on.",
    ),
    "mole_overcharge" to Playstyle(
      "Open with Hex on a full bar, then live off Void Bolts, which are free and get the +15 % too while mana is above half. Siphon costs 54 mana here, which early on drops you below the line by itself.",
      "Treat half mana as empty. Recast Hex only when the bar is comfortably above half afterwards, and keep the big Siphon for when it saves you.",
      "The bot casts by cooldown and never looks at the half-mana line.",
    ),
    "weasel_shadow" to Playstyle(
      "Lunge through every pack as soon as it is ready: it cuts everything in line and opens 3 s of +25 % damage. Your feet are quick enough to do the dodging. The lunge's 4.5 s cooldown caps the bonus at about two thirds " +
        "of the time; around 33 % Cooldown Reduction makes it permanent.",
      "Lunge on cooldown for the damage window, back and forth through the boss, and walk out of telegraphs. Hold it only for the few attacks you can't outrun. Open the window before Fan of Thorns.",
      "The bot lunges only to escape or to close a gap of 2.5 to 5.5 tiles, never for the damage window, so it understates this build's damage.",
    ),
    "weasel_hawk" to Playstyle(
      "Smoke & Cloak makes the next hit a sure crit, so cloak, then strike. Fan of Thorns into the pack, then finish the poisoned ones.",
      "Stay close for Viper Slash's double hits and keep the lunge for slams: you have little life and the Hawk makes you a little slower. Against a boss only Smoke & Cloak's own 35 % Evasion counts, so cloak just before you trade blows.",
      "The bot often spends the sure crit on whatever hit comes next instead of a Fan or a lunge, and also lunges to close gaps.",
    ),
    "weasel_scavenger" to Playstyle(
      "Chain kills: each gives 2 s of +20 % move speed, so run straight to the next pack and let the loot fly to you. This is the farming build, at its best where packs are dense.",
      "A boss gives no kill haste, so it plays as a plain Weasel with 20 less life: poison, walk out of slams, and keep the lunge for escapes.",
      "The bot is set down beside each pack, so the speed and pickup range this Keystone pays for are never measured. Judge it on more than its boss table.",
    ),
    "bear_threefold_crown" to Playstyle(
      "Plays like the Righteous Bulwark: Roar to gather, block to heal, Cyclone when full of Rage. Overcharged Arcanist makes the Cyclone hit 25 % harder and every skill burn 3 % life, so don't leap just to travel.",
      "Put the Cyclone where all of it lands: it is most of your damage and the only thing the Arcanist lifts. Crimson Valor runes suit all three sockets once gear alone has Crit Chance at its 75 % cap.",
      "The bot sets whichever rune amplifies most, whatever its colour, and leaps to close gaps, paying the 3 % burn each time.",
    ),
    "cat_threefold_crown" to Playstyle(
      "Lay the Ward in the pack and fight inside it, Lance on cooldown. Blocks pay back the 3 % life that each skill burns; the dash burns it too, so walk when nothing is chasing you.",
      "Keep the three-hit combo running, and hold the dash for slams. Crimson Valor runes suit all three sockets once gear alone has Crit Chance at its 75 % cap.",
      "The bot sets whichever rune amplifies most, whatever its colour, and dashes to close gaps, paying the 3 % burn each time.",
    ),
    "mole_threefold_crown" to Playstyle(
      "Hex on a full bar, then Void Bolts from above half mana. Skills cost 50 % more mana and burn 3 % life, so cast few of them and let the bolts do the work.",
      "Fight at bolt range and treat half mana as empty. Amethyst Void-Heart runes first, for Spell Power and Cast Speed; a Sapphire Lantern in the Martial Socket if you want life and mana.",
      "The bot casts by cooldown, never looks at the half-mana line, and sets whichever rune amplifies most.",
    ),
    "weasel_threefold_crown" to Playstyle(
      "The Hawk with room for a mistake: cloak, strike, Fan the pack. Ironclad Bastion takes 18 % off every hit for 10 % of your damage. Every skill burns 3 % life, the lunge too.",
      "Stay close for Viper Slash and let Life on Hit cover the burn. Keep the lunge for slams. For speed over safety, take Bloodthirsty Vanguard in place of the Bastion.",
      "The bot lunges to close gaps, paying the 3 % burn each time, and sets whichever rune amplifies most.",
    ),
  )
}
