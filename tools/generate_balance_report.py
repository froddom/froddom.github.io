#!/usr/bin/env python3
"""Session 63: turns build/reports/balance_sim.json (`./gradlew balanceSim`) into balance_report.pdf.

    python3 tools/generate_balance_report.py [balance_sim.json] [-o balance_report.pdf] [--html page.html]

Standard library only: the page is plain HTML with print styles, and a headless Chromium prints it. The browser is $CHROME, one on the PATH, or
Playwright's under ~/.cache/ms-playwright. `./gradlew balanceReport` runs the simulation and then this.
"""
import argparse
import glob
import html
import json
import os
import shutil
import statistics
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
FONTS = ROOT / "shared/src/webMain/composeResources/files/fonts"

STATS = [  # key, label, digits, unit
    ("level", "Hero level", 0, ""), ("maxHp", "Max HP", 0, ""), ("maxMana", "Max Mana", 0, ""), ("manaRegen", "Mana regen / s", 1, ""),
    ("weaponDamage", "Base weapon damage", 0, ""), ("flatDamage", "Flat damage bonus", 0, ""), ("damagePct", "% Damage", 0, "%"), ("spellPowerPct", "% Spell Power", 0, "%"),
    ("schoolPct", "% Holy / Shadow / Heavy", 0, "%"), ("attackSpeedPct", "Attack Speed", 0, "%"), ("castSpeedPct", "Cast Speed", 0, "%"), ("attacksPerSecond", "Basic attacks / s", 2, ""),
    ("critChance", "Crit Chance", 0, "%"), ("critMultiplier", "Crit Multiplier", 2, "x"), ("armour", "Armour", 0, ""), ("armourReductionPct", "Armour cuts a typical hit by", 0, "%"),
    ("damageReductionPct", "Damage Reduction", 0, "%"), ("blockChance", "Block Chance", 0, "%"), ("evasion", "Evasion", 0, "%"), ("lifeOnHit", "Life on Hit", 0, ""), ("lifeRegen", "Life Regen / s", 1, ""),
    ("moveSpeedPct", "Move Speed bonus", 0, "%"), ("tilesPerSecond", "Move Speed, tiles / s", 1, ""), ("cooldownReductionPct", "Cooldown Reduction", 0, "%"),
]
SHORT = {"GRIMFANG": "Grimfang", "ABBOT": "Abbot", "FOREMAN": "Foreman", "VANE": "Vane", "KRAG": "Krag", "HRUNGAR": "Hrungar", "VESPERA": "Vespera", "CORVUS": "Corvus", "YSOLDE": "Ysolde", "SOLARIUS": "Solarius", "AELIRA": "Aelira", "MALAKOR": "Malakor", "AURELION": "Aurelion"}
FLAGS = {
    "BROKEN": ("Broken", "never went off, or 20+ casts that did nothing measurable"),
    "MANA_NEGATIVE": ("Mana-negative", "costs more mana than comes back over its cooldown, and is ready but unaffordable for 20 %+ of the fight"),
    "LIFE_NEGATIVE": ("Life-negative", "a healing skill that costs more life than it gives back"),
    "POOR_TRADE": ("Poor mana trade", "under half the damage per point of mana of the build's best skill, and protects less than 10 % of Max HP a cast"),
    "LOW_IMPACT": ("Low impact", "a cast is worth less than 1 s of the basic attack and less than 5 % of Max HP"),
    "OVERHEALS": ("Overheals", "over half of its healing lands on a full life bar"),
}
# What the rules in GameEngine.kt say, where it explains a number in the tables.
NOTES = {
    "SOUL_SIPHON": "Hits everything within 3.4 tiles and heals 35 % of the hit before armour. Healing past a full bar becomes a 4 s Blood-Ward of up to 25 % of Max HP: what it stops is in the soaked column, and only what the "
                   "Ward can't hold counts as overhealing. The bot casts it only with a foe within 3.2 tiles, and then when below 80 % life or with two or more foes near, "
                   "so a good deal of its idle time and overhealing is the bot's choice.",
    "SMOKE_AND_CLOAK": "Its +35 % Evasion counts against a boss's own blows since v0.64 (gear and class Evasion still don't), but not against ground hazards. The slow is not priced here.",
    "STUFFING_ROAR": "Its worth is the 40 % Max HP Patchwork Shield (the soaked column), not its damage.",
    "BRAMBLE_HEX": "Also slows by 50 % while a foe stands in it, which is not priced here.",
    "FAN_OF_THORNS": "Damage includes the Venom its knives leave. The 30 % slow is not priced.",
    "SANCTUARY_WARD": "Both the healing and the pulses need the hero (and the foes) to stay on the ground it was cast on.",
    "JUDGMENT_LANCE": "One hit on each foe in its line. Attack Speed shortens its cooldown since v0.64, as it does the basic attack's.",
}


DASHES = ("PAW_STEP_DASH", "BURROW_BLINK", "BELLY_FLOP_LEAP", "SHADOW_STEP_LUNGE")


def esc(s):
    return html.escape(str(s))


def num(v, digits=0):
    return "–" if v is None else f"{v:,.{digits}f}"


def pct(v, digits=0):
    return f"{100 * v:.{digits}f}%"


def clock(seconds):
    """"75:09": minutes and seconds, never hours."""
    s = int(seconds + 0.5)
    return f"{s // 60}:{s % 60:02d}"


def win_class(w):
    return "w5" if w >= 95 else "w4" if w >= 80 else "w3" if w >= 60 else "w2" if w >= 40 else "w1"


def table(head, rows, cls="", foot=""):
    return f'<table class="{cls}"><thead><tr>{"".join(head)}</tr></thead><tbody>{"".join(rows)}</tbody>{foot}</table>'


class Report:
    def __init__(self, data):
        self.d = data
        self.builds = data["builds"]
        self.bosses = [b for b in data["bosses"] if any(self.boss(x, b["id"]) for x in self.builds)]
        self.skills = {s["id"]: s for s in data["skills"]}
        self.t = data["thresholds"]

    @staticmethod
    def boss(build, boss_id):
        return next((b for b in build["bosses"] if b["boss"] == boss_id), None)

    def overall(self, build):
        tries = sum(b["attempts"] for b in build["bosses"])
        won = sum(build["campaigns"] - b["neverBeaten"] for b in build["bosses"])
        return 100 * won / tries, sum(b["deaths"] for b in build["bosses"])

    # ---- 1. summary ----

    def summary(self):
        d = self.d
        packs = sum(a["all"]["packs"] for x in self.builds for a in x["packs"].values())
        attempts = sum(b["attempts"] for x in self.builds for b in x["bosses"])
        ranked = sorted(self.builds, key=lambda b: -self.overall(b)[0])
        best, worst = ranked[0], ranked[-1]
        by_boss = {b["id"]: statistics.median(self.boss(x, b["id"])["win"] for x in self.builds if self.boss(x, b["id"])) for b in self.bosses}
        hard = min(self.bosses, key=lambda b: by_boss[b["id"]])
        easy = [b["name"] for b in self.bosses if all(self.boss(x, b["id"])["win"] >= 95 for x in self.builds if self.boss(x, b["id"]))]
        trouble = [(x, b) for x in self.builds for b in x["bosses"] if b["diagnosis"]]
        worst_pair = min(trouble, key=lambda p: p[1]["win"]) if trouble else None
        points = [
            f'<b>{esc(hard["name"])} is the wall.</b> The middle build wins {by_boss[hard["id"]]:.0f} % of its attempts, and '
            f'{sum(1 for x, b in trouble if b["boss"] == hard["id"])} of {len(self.builds)} builds struggle there. They arrive at about Lv '
            f'{statistics.mean(self.boss(x, hard["id"])["arrivalLevel"] for x in self.builds if self.boss(x, hard["id"])):.0f} against Lv {hard["level"]}.',
        ]
        if len(ranked) > 1:
            points.append(f'<b>Strongest and weakest.</b> {esc(best["name"])} wins {self.overall(best)[0]:.0f} % of all its boss attempts; {esc(worst["name"])} wins {self.overall(worst)[0]:.0f} %, '
                          f'with {self.overall(worst)[1]:.1f} boss deaths a campaign.')
        if easy:
            points.append(f'<b>No threat to anyone:</b> {esc(", ".join(easy))}. Every build wins at least 95 % of its attempts.')
        if worst_pair:
            points.append(f'<b>Worst match-up:</b> {esc(worst_pair[0]["name"])} against {esc(self.name(worst_pair[1]["boss"]))}, {worst_pair[1]["win"]:.0f} % won.')
        causes = {}
        for _, b in trouble:
            for k, v in b["diagnosis"]["causes"].items():
                causes[k] = causes.get(k, 0) + v
        if causes:
            total = sum(causes.values())
            points.append("<b>How those fights were lost:</b> " + "; ".join(f"{esc(k)} {100 * v / total:.0f} %" for k, v in sorted(causes.items(), key=lambda kv: -kv[1])) + ".")
        dry = max(((s["starvedShare"], x, s) for x in self.builds for s in x["skills"]["bosses"] if s["mana"]), key=lambda t: t[0], default=(1, None, None))
        if dry[0] < self.t["starved"]:
            points.append(f'<b>Mana is not a bottleneck for the bot.</b> The most any skill sat ready but unaffordable was {pct(dry[0])} of boss-fight time ({esc(self.skills[dry[2]["skill"]]["name"])}, {esc(dry[1]["name"])}).')
        low = {}
        for x in self.builds:
            for s in x["skills"]["bosses"]:
                for f in s["flags"]:
                    low.setdefault((s["skill"], f["kind"]), []).append(x)
        if low:
            points.append("<b>Skills flagged:</b> " + "; ".join(f'{esc(self.skills[s]["name"])} ({FLAGS[k][0].lower()}, {len(v)} build{"s" if len(v) > 1 else ""})' for (s, k), v in sorted(low.items(), key=lambda kv: -len(kv[1]))) + ".")
        return f'''
<header><p class="kicker">Balance bot, v{esc(d["version"])}</p><h1>Froddom balance report</h1>
<p class="lead">{len(self.builds)} builds, {d["runs"]} full campaigns each, {attempts:,} boss attempts, {packs:,} packs.</p></header>
<section><h2 id="summary">1. Executive summary</h2><ul class="points">{"".join(f"<li>{p}</li>" for p in points)}</ul>
<h3>Boss matrix</h3>{self.matrix()}
<p class="note">Large: attempts won. Small: deaths to that boss per campaign, and average seconds a fight, won or lost. A build gets {d["maxAttempts"]} attempts at a boss, levelling up again after every second loss;
a fight over {d["fightLimit"]:.0f} s counts as lost. Colour runs from red (under 40 %) to green (95 % and up).</p>
<h3>How to read these numbers</h3><ul class="small">
<li><b>It is a bot.</b> It reacts in 0.25 s, misses 15 % of telegraphs and follows a fixed rotation (printed in each build's section). A good player will do better, and may use a skill quite differently.</li>
<li><b>It skips side quests, shopping and orb crafting,</b> so it reaches the Act I bosses at a lower level and in plainer gear than a thorough player would. Read Act I results as the harsh end of what players see.</li>
<li><b>Playstyle advice is not simulated.</b> Each build's "Playstyle" box says how a person should play it, from the game's rules. "Bot against player" says where the bot does otherwise. Rifts and Visions are played only for sections 4 to 6; every other table is the campaign alone.</li>
<li><b>Few losses mean weak diagnoses.</b> Where a build lost only a handful of fights, the count is given so you can weigh it.</li></ul></section>'''

    def name(self, boss_id):
        return next(b["name"] for b in self.d["bosses"] if b["id"] == boss_id)

    def matrix(self):
        head = ["<th class='l'>Build</th>"] + [f'<th>{SHORT[b["id"]]}<br><small>Lv {b["level"]}</small></th>' for b in self.bosses] + ["<th>All</th>"]
        rows = []
        for x in self.builds:
            cells = []
            for b in self.bosses:
                r = self.boss(x, b["id"])
                cells.append("<td>–</td>" if not r else f'<td class="{win_class(r["win"])}"><b>{r["win"]:.0f}%</b><small>{r["deaths"]:.1f} d · {r["seconds"]:.0f} s</small></td>')
            w, deaths = self.overall(x)
            rows.append(f'<tr><th class="l"><a href="#{x["id"]}">{esc(x["name"])}</a></th>{"".join(cells)}<td class="{win_class(w)}"><b>{w:.0f}%</b><small>{deaths:.1f} d</small></td></tr>')
        return table(head, rows, "matrix")

    # ---- 2. skills ----

    def audit(self):
        flagged = []
        for x in self.builds:
            for s in x["skills"]["bosses"]:
                for f in s["flags"]:
                    flagged.append((f["kind"], s["skill"], x["name"], f["why"]))
        order = list(FLAGS)
        flagged.sort(key=lambda f: (order.index(f[0]), f[1]))
        rows = []
        for kind, skill, build, why in flagged:
            rows.append(f'<tr><td class="l"><span class="flag {kind}">{FLAGS[kind][0]}</span></td><td class="l"><b>{esc(self.skills[skill]["name"])}</b></td><td class="l">{esc(build)}</td><td class="l">{esc(why)}</td></tr>')
        missing = [FLAGS[k][0].lower() for k in order if not any(f[0] == k for f in flagged)]
        out = ['<section><h2 id="skills">2. Skill effectiveness audit</h2>',
               "<p>Boss fights only, except where a table says packs. Fights in which the bot was given help are left out. Every flag is set by a fixed rule, not by judgement:</p>",
               '<ul class="small">' + "".join(f"<li><b>{n}</b>: {w}.</li>" for n, w in FLAGS.values()) + "</ul>",
               table(["<th class='l'>Flag</th>", "<th class='l'>Skill</th>", "<th class='l'>Build</th>", "<th class='l'>Evidence</th>"], rows, "flags") if rows else "<p>No skill was flagged.</p>",
               f'<p class="note">No skill was flagged: {esc(", ".join(missing))}. Movement skills are only checked for being broken: their worth is where they put the hero, which no tally shows.</p>' if missing else ""]
        siphon = [x for x in self.builds if any(s["skill"] == "SOUL_SIPHON" for s in x["skills"]["bosses"])]
        if siphon:
            out.append(self.siphon(siphon))
        for cls in dict.fromkeys(x["class"] for x in self.builds):
            mine = [x for x in self.builds if x["class"] == cls]
            out.append(f'<h3>{esc(cls)}: every skill, boss fights</h3>')
            rows = []
            for skill in (s for s in self.d["skills"] if s["class"] == cls):
                for i, x in enumerate(mine):
                    s = next((s for s in x["skills"]["bosses"] if s["skill"] == skill["id"]), None)
                    if s:
                        lead = f'<th class="l skill" rowspan="{len(mine)}">{esc(skill["name"])}<small>{self.cost(skill)}</small></th>' if i == 0 else ""
                        rows.append(f'<tr class="{"first" if i == 0 else ""}">{lead}<td class="l">{esc(x["name"].split(" ", 1)[1])}</td>{self.cells(s, x)}</tr>')
            rage = mine[0]["usesRage"]
            out.append(table(self.head(["Skill", "Build"], rage), rows, "skills"))
            notes = [f'<b>{esc(s["name"])}.</b> {esc(NOTES[s["id"]])}' for s in self.d["skills"] if s["class"] == cls and s["id"] in NOTES]
            if notes:
                out.append('<p class="note">' + " ".join(notes) + "</p>")
        out.append('<p class="note"><b>Columns.</b> Casts: all campaigns together. Healed: life really restored, Life on Hit included, overhealing not. Soaked and dodged: damage a shield absorbed, or that a dodge or skill-given '
                   'Evasion avoided, after armour. Cooldown / dry / idle: share of the fight spent cooling down, ready but unaffordable, and ready but not pressed. A basic attack\'s idle time is time out of reach.</p></section>')
        return "".join(out)

    @staticmethod
    def cost(s):
        price = f'{s["mana"]} mana' if s["mana"] else f'{s["rage"]}+ Rage' if s["rage"] else "free"
        return f'{price}, {s["cooldown"]:g} s'

    @staticmethod
    def head(first, rage):
        return [f"<th class='l'>{c}</th>" for c in first] + [f"<th>{c}</th>" for c in (
            "Casts", "Rage<br>spent" if rage else "Mana<br>spent", "Total<br>damage", "% of<br>damage", "Damage<br>/ cast", "Total<br>healed", "Healed<br>/ cast", "Over-<br>heal", "Soaked +<br>dodged", "Cooldown /<br>dry / idle")]

    @staticmethod
    def cells(s, build):
        spent = s["rage"] if build["usesRage"] else s["mana"]
        heal = s["healed"] + s["onHit"]
        guard = s["absorbed"] + s["prevented"]
        return "".join(f"<td>{c}</td>" for c in (
            num(s["casts"]), num(spent) if spent else "–", num(s["damage"]) if s["damage"] else "–", pct(s["damageShare"]) if s["damage"] else "–", num(s["damagePerCast"]) if s["damage"] else "–",
            num(heal) if heal else "–", num(s["healPerCast"], 1) if heal else "–", pct(s["overhealShare"]) if s["healed"] else "–", num(guard) if guard else "–",
            f'{100 * s["cooldownShare"]:.0f} / {100 * s["starvedShare"]:.0f} / {100 * s["heldShare"]:.0f}'))

    def siphon(self, builds):
        rows = []
        for x in builds:
            for where, label in (("bosses", "bosses"), ("packs", "packs")):
                s = next((s for s in x["skills"][where] if s["skill"] == "SOUL_SIPHON"), None)
                h = next((s for s in x["skills"][where] if s["skill"] == "BRAMBLE_HEX"), None)
                if s and h:
                    rows.append(f'<tr><th class="l">{esc(x["name"])}</th><td class="l">{label}</td>' + "".join(f"<td>{c}</td>" for c in (
                        num(s["casts"]), num(s["castsPerMinute"], 1), num(s["mana"]), num(s["manaPerCast"]), num(s["damage"]), num(s["damagePerCast"]), num(s["damagePerMana"], 1), num(h["damagePerMana"], 1),
                        num(s["healed"] + s["onHit"]), num(s["healPerCast"]), pct(s["overhealShare"]), num(s["hpCost"] / max(1, s["casts"])), num(s["upkeep"], 1) + "x")) + "</tr>")
        per_boss = []
        for x in builds:
            cells = []
            for b in self.bosses:
                r = self.boss(x, b["id"])
                s = next((s for s in r["skills"] if s["skill"] == "SOUL_SIPHON"), None) if r else None
                cells.append(f'<td>{s["casts"]} · {s["healPerCast"]:.0f} · {pct(s["starvedShare"])}</td>' if s else "<td>–</td>")
            per_boss.append(f'<tr><th class="l">{esc(x["name"])}</th>{"".join(cells)}</tr>')
        head = ["<th class='l'>Build</th>", "<th class='l'>Against</th>"] + [f"<th>{c}</th>" for c in (
            "Casts", "Casts<br>/ min", "Mana<br>spent", "Mana<br>/ cast", "Total<br>damage", "Damage<br>/ cast", "Damage<br>/ mana", "Hex dmg<br>/ mana", "HP<br>healed", "HP<br>/ cast", "Over-<br>heal", "HP cost<br>/ cast", "Upkeep")]
        return ('<h3>Soul Siphon in detail</h3>' + table(head, rows, "skills") +
                '<p class="note">Upkeep: mana needed to cast it on cooldown, over what regenerates in that time. Above 1x it can\'t be sustained even with no other skill in use. HP cost is Overcharged Arcanist\'s burn.</p>' +
                table(["<th class='l'>Casts · HP a cast · dry time</th>"] + [f'<th>{SHORT[b["id"]]}</th>' for b in self.bosses], per_boss, "skills tight"))

    # ---- 3. packs ----

    def packs(self):
        """Session 64: the fights between the bosses, by Act."""
        out = ['<section><h2 id="packs">3. Normal packs</h2><p>Everything fought outside the boss fights: the bot is set down about 6 tiles from a creature and fights until it and whoever joined in are dead. Packs it had help with are left out.</p>']
        for act, label in (("ACT_I", "Act I"), ("ACT_II", "Act II"), ("ACT_III", "Act III"), ("ACT_IV", "Act IV")):
            rows = []
            for x in self.builds:
                a, plain, elite = (x["packs"][act][k] for k in ("all", "normal", "elite"))
                if not a["packs"]:
                    continue
                rows.append(f'<tr><th class="l">{esc(x["name"])}</th>' + "".join(f"<td>{c}</td>" for c in (
                    num(a["packs"] / x["campaigns"]), num(a["foes"], 1), num(plain["seconds"], 1), num(elite["seconds"], 1) if elite["packs"] else "–", num(a["casts"], 1), num(a["attacks"], 1),
                    pct(plain["taken"]), pct(elite["taken"]) if elite["packs"] else "–", pct(a["soaked"]) if a["soaked"] else "–", pct(a["hurt"]), pct(a["deathRisk"], 1), pct(a["oneShot"], 1), pct(a["wiped"], 1))) + "</tr>")
            head = ["<th class='l'>Build</th>"] + [f"<th>{c}</th>" for c in (
                "Packs /<br>campaign", "Foes", "Clear s,<br>plain", "Clear s,<br>elite", "Skill<br>casts", "Basic<br>attacks", "HP lost,<br>plain", "HP lost,<br>elite", "Soaked", "Cost 25 %+<br>of HP", "Death<br>risk", "One-cast<br>kills", "Wiped by<br>one cast")]
            out.append(f"<h3>{label}</h3>" + table(head, rows, "skills"))
        out.append('<p class="note"><b>Columns.</b> All are averages a pack. Elite: a champion or named creature was in it. HP lost: share of Max HP, healing not deducted. Death risk: packs that killed the hero. '
                   'One-cast kills: creatures that one cast of Fan of Thorns, Judgment Lance or Soul Siphon felled from full health (Venom not counted), out of all slain. Wiped by one cast: packs of three or more that one such cast killed whole.</p></section>')
        return "".join(out)

    # ---- 4. builds ----

    @staticmethod
    def worth(guide, attribute):
        """An attribute's worth to a build, its best one being 100."""
        top = max((a["worth"] for a in guide["affixWorth"]), default=0) or 1
        return max(0, 100 * attribute["worth"] / top)

    @staticmethod
    def points(w):
        return "&lt;1" if 0 < w < 1 else f"{w:.0f}"

    def detour(self):
        """Session 75: Act IV with and without Rift Tiers 1-4 first, how the Crest tiers after it went, and how long an endgame set takes to find."""
        d = self.d.get("detour")
        if not d:
            return ""
        def pair(k, digits=0, unit="", win=False):
            return lambda a, b: "".join(f'<td{f" class={win_class(v[k])}" if win else ""}>{num(v[k], digits)}{unit}</td>' for v in (a, b))
        columns = [("Level", pair("level", 1)), ("Attempts won", pair("win", unit="%", win=True)), ("Damage / s", pair("dps")), ("Seconds a fight", pair("seconds")), ("Boss deaths", pair("deaths", 1)), ("Set pieces worn", pair("worn", 1))]
        def row(name, x, cls=""):
            return f'<tr class="{cls}"><th class="l">{esc(name)}</th>{"".join(f(x["straight"], x["detour"]) for _, f in columns)}</tr>'
        head = ("<table class='skills tight duel'><thead><tr><th class='l' rowspan='2'></th>" + "".join(f"<th colspan='2'>{n}</th>" for n, _ in columns) + "</tr><tr>" + "<th>straight</th><th>Rifts</th>" * len(columns) + "</tr></thead><tbody>")
        rows = [row(self.name(x["boss"]), x) for x in d["bosses"]] + [row("Aurelion: " + x["name"], x, "first" if i == 0 else "") for i, x in enumerate(d["builds"])]
        tiers = [f'<tr><th class="l">Tier {t["tier"]}</th><td>{t["monsterLevel"]}</td><td>{t["itemLevel"]}</td><td>{num(t["heroLevel"], 1)}</td><td class="{win_class(t["win"])}">{t["win"]:.0f}%</td><td>{num(t["deaths"], 2)}</td>'
                 f'<td>{num(t["seconds"])}</td><td>{num(t["sets"], 2)}</td><td>{t["runs"]}</td></tr>' for t in d["tiers"]]
        a, b = d["bosses"][-1]["straight"], d["bosses"][-1]["detour"]
        h = d["hunts"]
        found = (f'<p>A closed Rift pays {d["setsARift"]:.2f} Set pieces, half of them of the hero\'s own class. At that rate a hero hunting their endgame set wears 2 of its pieces after {h["2"]:.0f} Rifts, '
                 f'3 after {h["3"]:.0f}, and has all 4 after {h["4"]:.0f} (medians of 2,000 simulated hunts).</p>') if h else ""
        return f'''<section class="page"><h2 id="detour">4. Post-Act III Rift detour</h2>
<p>Rift Tiers 1 to 4 open when Archon Solarius falls. Every campaign here was played on from that moment twice, by the same hero in the same gear: <b>straight</b> into Act IV, and after one Rift of each free tier first (<b>Rifts</b>).
The detour itself leaves heroes at Lv {d["levelAfter"]:.1f}, as its creatures are at or under their level; what it gives is gear. Against Aurelion it is worth {b["win"] - a["win"]:+.0f} points of win rate, {100 * (b["dps"] / a["dps"] - 1) if a["dps"] else 0:+.0f} % damage a second and {b["level"] - a["level"]:+.1f} levels.</p>
{head}{"".join(rows)}</tbody></table>
<h3>The Rifts themselves</h3>{table(["<th class='l'>Rift</th>", "<th>Creatures Lv</th>", "<th>Best iLvl</th>", "<th>Hero Lv</th>", "<th>Closed</th>", "<th>Deaths</th>", "<th>Seconds</th>", "<th>Set pieces</th>", "<th>Rifts run</th>"], tiers, "tight")}
<p class="note">Tiers 1 to 4: the detour, up to three tries each. The higher ones: one try each after Aurelion, with a plain Crest, in what the campaign left on. The bot is set down beside each pack, so the walking is left out, and a plain Crest is the
mildest there is: read "closed" as "the level gap can be beaten", not as "the tier is easy".</p>{found}</section>'''

    def pacing(self):
        """Session 78: how long each Act takes, for all builds together and for each."""
        d = self.d.get("pacing")
        if not d:
            return ""
        parts = {p["part"]: p for p in d["overall"]}
        def title(p):
            return f'<b>{esc(p["label"])}</b> <small class="dim">{"" if p["whole"] or p["part"] == "RIFTS" else "to "}{esc(p["upTo"])}</small>'
        rows = [f'<tr class="{"first" if p["whole"] or p["part"] == "RIFTS" else ""}"><td class="l">{title(p)}</td>' + "".join(f"<td>{c}</td>" for c in (
            f'<b>{clock(p["seconds"])}</b>', clock(p["median"]), f'{clock(p["shortest"])}–{clock(p["longest"])}', pct(p["share"], 1), f'{p["startLevel"]:.1f} → {p["endLevel"]:.1f}', f'{p["startMedian"]:g} → {p["endMedian"]:g}',
            num(p["deaths"], 1), num(p["deathsMedian"], 1), num(p["flasks"], 1), num(p["flasksMedian"], 1))) + "</tr>" for p in d["overall"]]
        head = ["<th class='l'>Stretch</th>"] + [f"<th>{c}</th>" for c in (
            "Mean<br>time", "Median<br>time", "Shortest–<br>longest", "Share of<br>campaign", "Level,<br>mean", "Level,<br>median", "Deaths,<br>mean", "Deaths,<br>median", "Flasks,<br>mean", "Flasks,<br>median")]
        def cell(p):
            return (f'<td><b>{clock(p["seconds"])}</b><small>median {clock(p["median"])}{"" if p["whole"] else f" · {pct(p["share"])}"}</small><small>Lv {p["startLevel"]:.1f} → {p["endLevel"]:.1f}</small>'
                    f'<small>{p["deaths"]:.1f} d · {p["flasks"]:.1f} fl</small></td>')
        def by_build(ids, heads):
            body = [f'<tr><th class="l"><a href="#{x["id"]}">{esc(x["name"])}</a></th>{"".join(cell(p) for i in ids for p in x["parts"] if p["part"] == i)}</tr>' for x in d["builds"]]
            body.append(f'<tr class="all"><th class="l">All builds</th>{"".join(cell(parts[i]) for i in ids)}</tr>')
            return table(["<th class='l'>Build</th>"] + [f"<th>{h}</th>" for h in heads], body, "matrix pace")
        acts = [parts[f"ACT_{n}"] for n in ("I", "II", "III", "IV")]
        longest, shortest = max(acts, key=lambda p: p["seconds"]), min(acts, key=lambda p: p["seconds"])
        straight, detour, rifts = parts["CAMPAIGN"], parts["CAMPAIGN_RIFTS"], parts["RIFTS"]
        change = parts["ACT_IV_RIFTS"]["seconds"] - parts["ACT_IV"]["seconds"]
        speed = sorted(d["builds"], key=lambda x: next(p["seconds"] for p in x["parts"] if p["part"] == "CAMPAIGN"))
        total = lambda x: clock(next(p["seconds"] for p in x["parts"] if p["part"] == "CAMPAIGN"))
        between = f' {esc(speed[0]["name"])} is the quickest build ({total(speed[0])}) and {esc(speed[-1]["name"])} the slowest ({total(speed[-1])}).' if len(speed) > 1 else ""
        return f'''<section class="page"><h2 id="pacing">5. Per-Act Pacing &amp; Clear Time Breakdown</h2>
<p>A campaign straight through takes the bot {clock(straight["seconds"])} (minutes:seconds) on average. {esc(longest["label"])} is the longest Act ({clock(longest["seconds"])}, {pct(longest["share"])} of it) and {esc(shortest["label"])} the shortest ({clock(shortest["seconds"])}, {pct(shortest["share"])}).{between}
Rift Tiers 1 to 4 after Act III take {clock(rifts["seconds"])}, and Act IV is then {clock(abs(change))} {"shorter" if change < 0 else "longer"}: the campaign as a whole comes to {clock(detour["seconds"])}.</p>
<h3>All {d["campaigns"]} campaigns together</h3>{table(head, rows, "skills tight")}
<p class="note"><b>This is simulated time, not a player's.</b> The clock runs through packs, bosses, lost attempts, levelling up again after them, looting, waking and warming up at the fire. It leaves out all walking (the bot is set down beside each pack), towns, talk, side quests and shopping,
so compare the Acts with each other rather than reading them as play time. An Act runs to its last quest's reward, just after its final boss; levels, deaths and flasks count everything on the way, also fights the bot was given help with.
The means add up; the medians need not. Shares below the second line are of the campaign with the detour in it.</p>
<h3 class="break">Build by build, straight to Act IV</h3>{by_build(("ACT_I", "ACT_II", "ACT_III", "ACT_IV", "CAMPAIGN"), ("Act I", "Act II", "Act III", "Act IV", "Whole campaign"))}
<p class="note">Large: mean time. Under it: median time and share of the campaign, mean level at the start and the end, deaths (d) and flasks drunk (fl) per campaign.</p>
<h3 class="break">Build by build, with Rift Tiers 1 to 4 after Act III</h3>{by_build(("RIFTS", "ACT_IV_RIFTS", "CAMPAIGN_RIFTS"), ("Rift Tiers 1–4", "Act IV after them", "Whole campaign"))}
<p class="note">The same heroes as above from the end of Act III on, so Acts I to III are the same. A lost Rift is tried up to three times.</p></section>'''

    def farming(self):
        """Session 84: Tier 15 before any farming, after 15 maps of it and after 40, for every build."""
        d = self.d.get("farming")
        if not d:
            return ""
        marks = [s["after"] for s in d["all"]]
        def cell(t):
            return f'<td class="{win_class(t["win"])}"><b>{t["win"]:.0f}%</b><small>{clock(t["seconds"]) if t["seconds"] is not None else "–"}</small><small>{t["deaths"]:.2f} d</small></td>'
        def rows(line):
            return [line(f'<a href="#{x["id"]}">{esc(x["name"])}</a>', x["stops"], "") for x in d["builds"]] + [line("All builds", d["all"], "all")]
        def grid(ladder):
            head = [f'<th class="l" rowspan="2">Build</th><th colspan="{len(marks)}">Plain, after farming</th><th colspan="{len(marks)}">Crafted Rare, after farming</th></tr><tr>{"".join(f"<th>{m} maps</th>" for m in marks) * 2}']
            return table(head, rows(lambda name, s, cls: f'<tr class="{cls}"><th class="l">{name}</th>{"".join(cell(x["trials"][ladder][k]) for k in ("PLAIN", "RARE") for x in s)}</tr>'), "matrix pace climb")
        columns = [("Level", "level", 1), ("Item level", "itemLevel", 1), ("Temper", "temper", 1), ("Uniques worn", "uniques", 1), ("Set pieces worn", "sets", 1), ("Power", "power", 0)]
        gear = table([f'<th class="l" rowspan="2">Build</th>{"".join(f"<th colspan={len(marks)}>{c[0]}</th>" for c in columns)}<th rowspan="2">Farmed<br>maps won</th></tr><tr>{"".join(f"<th>{m}</th>" for m in marks) * len(columns)}'],
                     rows(lambda name, s, cls: f'<tr class="{cls}"><th class="l">{name}</th>{"".join(f"<td>{num(x[key], digits)}</td>" for _, key, digits in columns for x in s)}<td>{num(s[-1]["farmWin"])}%</td></tr>'), "tight climb")
        def went(ladder, kind):
            return ", ".join(f'{s["trials"][ladder][kind]["win"]:.0f} %' for s in d["all"])
        last = d["all"][-1]
        return f'''<section class="page"><h2 id="farming">7. Farming benchmark: Tier {d["top"]} after {", ".join(map(str, marks[:-1]))} and {marks[-1]} farmed maps</h2>
<p>From the moment Aurelion's quest is paid, the same hero farms Tiers {d["tiers"][0]} to {d["tiers"][1]}, Rifts and Visions by turns. With {", ".join(map(str, marks[:-1]))} and {marks[-1]} maps behind them they win {went("VISIONS", "PLAIN")} of plain Tier {d["top"]} Visions and {went("VISIONS", "RARE")} of crafted Rare ones; in Rifts, {went("RIFTS", "PLAIN")} and {went("RIFTS", "RARE")}.</p>
<p class="note"><b>How it is played.</b> No gear is made up: the hero wears, tempers and crafts with what drops on the farmed maps and nothing else, {num(last["orbs"])} orbs by the end, with {num(last["foundUniques"], 1)} Uniques and {num(last["foundSets"], 1)} Set pieces found. The campaign's unspent orbs are left out. Farmed maps are handed over with the modifiers they would have off the ground, a lost one is spent, and every star of the chart is lit so that any Vision can be entered.
At each stop {d["tries"]} Tier {d["top"]} maps of each kind are tried a campaign, each by a fresh copy of the hero, so nothing found in one helps in the next; the stars and modifiers are the same at every stop. A crafted Rare map has {d["rareMods"]} modifiers. <b>Cells</b>: tries won; mean time of a cleared map (walking left out); deaths a try (d).
<b>Power</b>: the sheet's damage and staying power together, 100 being the same hero before farming (the median hero). Uniques' powers, skills and level gaps are not in it.</p>
<h3>Tier {d["top"]} Visions</h3>{grid("VISIONS")}
<h3 class="break">Tier {d["top"]} Rifts</h3>{grid("RIFTS")}
<h3 class="break">The hero at each stop</h3>{gear}</section>'''

    def climbs(self):
        """Session 82: straight up each endgame ladder after Act IV, a map a tier, for every build. Session 83: on plain maps and on crafted Rare ones, side by side."""
        d = self.d.get("climbs")
        if not d:
            return ""
        bands = range(len(d["bands"]))
        def cell(b):
            if not b["attempts"]:
                return '<td class="dim">not reached</td>'
            return f'<td class="{win_class(b["win"])}"><b>{b["win"]:.0f}%</b><small>{clock(b["seconds"]) if b["seconds"] is not None else "–"}</small><small>{b["deaths"]:.2f} d</small></td>'
        def highest(w):
            span = f'{w["worst"]}' if w["worst"] == w["best"] else f'{w["worst"]}–{w["best"]}'
            return f'<td><b>{num(w["mean"], 1)}</b><small>range {span}</small><small>T15: {w["topped"]} of {w["climbs"]}</small></td>'
        def wall(w):
            return f'<td>{"Tier " + str(w["wall"]) if w["wall"] else "never"}</td>'
        def row(name, a, b, cls=""):
            cells = "".join(cell(w["bands"][n]) for n in bands for w in (a, b))
            return f'<tr class="{cls}"><th class="l">{name}</th>{highest(a)}{highest(b)}{wall(a)}{wall(b)}{cells}</tr>'
        def tier(n, level, a, b):
            def half(t):
                if not t["attempts"]:
                    return '<td class="dim" colspan="6">not reached</td>'
                return (f'<td>{num(t["level"], 1)}</td><td>{t["attempts"]}</td><td class="{win_class(t["win"])}">{num(t["win"], 1)}%</td><td>{clock(t["seconds"]) if t["seconds"] is not None else "–"}</td>'
                        f'<td>{num(t["deaths"], 2)}</td><td>{t["ended"]}</td>')
            return f'<tr><th class="l">Tier {n}</th><td>{level}</td>{half(a)}{half(b)}</tr>'
        pair = "<th>Plain</th><th>Rare</th>"
        head = [f'<th class="l" rowspan="2">Build</th><th colspan="2">Highest tier cleared</th><th colspan="2">Wall</th>{"".join(f"<th colspan=2>{b}</th>" for b in d["bands"])}</tr><tr>{pair * (2 + len(d["bands"]))}']
        cols = "".join(f"<th>{c}</th>" for c in ("Hero Lv", "Tries", "Won", "Clear time", "Deaths", "Ended"))
        out = []
        for i, l in enumerate(d["ladders"]):
            rare = {x["id"]: x for x in l["rare"]["builds"]}
            rows = [row(f'<a href="#{x["id"]}">{esc(x["name"])}</a>', x, rare[x["id"]]) for x in l["builds"]] + [row("All builds", l["all"], l["rare"]["all"], "all")]
            tiers = [tier(n, level, a, b) for n, (level, a, b) in enumerate(zip(l["monsterLevels"], l["all"]["tiers"], l["rare"]["all"]["tiers"]), 1) if a["attempts"] or b["attempts"]]
            out.append(f'<h3 class="break">{esc(l["label"])}, build by build</h3>{table(head, rows, "matrix pace climb")}'
                       f'<h3>{esc(l["label"])}, tier by tier, all builds</h3>'
                       + table([f'<th class="l" rowspan="2">Tier</th><th rowspan="2">Creatures Lv</th><th colspan="6">Plain</th><th colspan="6">Crafted Rare</th></tr><tr>{cols}{cols}'], tiers, "tight climb"))
        def verdict(l):
            def side(w, kind):
                short = [f'{esc(x["name"])} (Tier {x["wall"]})' for x in w["builds"] if x["wall"]]
                return f'{w["all"]["topped"]} of {w["all"]["climbs"]} {kind} climbs cleared Tier 15 ' + (f'with a wall for {", ".join(short)}' if short else "with no wall for any build")
            return f'On the {esc(l["label"])}, {side(l, "plain")}, and {side(l["rare"], "crafted Rare")}.'
        def toll(m):
            return "".join(f'<td>{m[k]["lost"]:.1f}%<small class="dim"> of {m[k]["tries"]}</small></td>' for k in ("both", "RIFTS", "VISIONS"))
        mods = [f'<tr><th class="l">{esc(m["label"])}{" (brutal)" if m["brutal"] else ""}</th>{toll(m)}</tr>' for m in d["modifiers"]]
        return f'''<section class="page"><h2 id="climbs">6. Straight endgame ladder climb, Tier 1 to 15: plain against crafted Rare maps</h2>
<p>From the moment Aurelion's quest is paid, the same hero climbs each ladder once with plain (white) maps and once with crafted Rare ones: one cleared map a tier, then the next tier, with no going back for more. {verdict(d["ladders"][0])} {verdict(d["ladders"][1])}</p>
<p class="note"><b>How it is played.</b> The four climbs are separate and all begin with the campaign's gear. The bot wears what drops, tempers, and uses the Transmutation, Regal, Chaos, Moonstone and Exalt orbs it finds on the climb; the campaign's unspent orbs are left out. A tier may be tried {d["tries"]} times; after that the climb is over.
Crests and Star-Lenses are handed over. A crafted Rare one has {d["rareMods"]} modifiers, rolled as the Thistle of Chaos rolls them (any of the {len(d["modifiers"])}, the brutal ones too) and afresh for every try. <b>Rift Tiers 1 to 4 take no Crest</b>: they roll two or three mild modifiers of their own on both climbs, so there the two are the same runs.
In a Vision the bot clears 85 % of the creatures before the Guardian. Rare maps also pay more loot and hold more creatures, so a Rare climber is a little better equipped and higher in level further up.
<b>Wall</b>: the first tier with under {d["struggle"]:.0f} % of tries won, or {d["repeated"]:.0f} or more deaths a climb. <b>Cells</b>: tries won; mean time of a cleared map (walking left out) and deaths a climb (d). <b>Ended</b>: climbs that ended at that tier.
The bot reads telegraphs better than most people do, so take a high win rate as the most a tier allows, not as what players will see.</p>
<h3>Lost tries by modifier, crafted Rare maps</h3>{table(["<th class='l'>Modifier on the map</th><th>Both ladders</th><th>Rifts</th><th>Visions</th>"], mods, "tight")}
<p class="note">The share of the tries with that modifier that were lost. Every map has three others as well, so this ranks the modifiers; it does not price one on its own.</p>
{"".join(out)}</section>'''

    def attributes(self):
        """Session 72: every item attribute there is against every build."""
        by_build = [{a["affix"]: a for a in x["guide"]["affixWorth"]} for x in self.builds]
        def cell(x, a):
            if a["role"] == "NONE":
                return '<td class="dim">–</td>'
            w = self.worth(x["guide"], a)
            return f'<td style="background:rgba(93,138,104,{0.75 * w / 100:.2f})">{self.points(w)}</td>'
        def mean(name):
            return statistics.mean(self.worth(x["guide"], b[name]) for x, b in zip(self.builds, by_build))
        rows = [f'<tr><th class="l">{esc(n)}</th>{"".join(cell(x, b[n]) for x, b in zip(self.builds, by_build))}</tr>' for n in sorted(by_build[0], key=lambda n: -mean(n))]
        heads = ["<th class='l'>Attribute</th>"] + [f'<th>{esc(x["name"])}</th>' for x in self.builds]
        return f'''<section class="page"><h2 id="attributes">8. Item attributes</h2>
<p>All {len(by_build[0])} attributes an item can carry, and what the bot's gear score makes of each for every build: what one middling Rare affix's worth adds late in the campaign, the build's best attribute being 100.</p>
{table(heads, rows, "attrs")}
<p class="note">– does nothing for that class. A low figure can mean the build is at or near the cap (Crit Chance 75 %, Block Chance 60 %, Damage Reduction 50 %, Cooldown Reduction 40 %, Evasion 30 %).
Attributes no random affix rolls (Block, Evasion, Cooldown Reduction, Life Regen, % Armour, the finds and more) come on bases, sets and Uniques, and are sized by the nearest affix.
Mana regeneration is no attribute of its own: it is a flat rate plus 2 % of Max Mana a second. Leech is Life on Hit. Evasion counts for half, as it doesn't work on bosses' blows. The finds, pickup radius and shrine duration win no fights, so they only settle ties (but the Swift Scavenger is after the finds).
Cooldown Reduction is weighed by the share of a build's boss damage that waits on a cooldown, and never speeds up the basic attack. The Moles gear by a set order instead.</p></section>'''

    def build(self, x):
        g = x["guide"]
        w, deaths = self.overall(x)
        nodes = []
        for n in g["path"]:
            rank = f' {n["rank"]}/{n["ranks"]}' if n["ranks"] > 1 else ""
            nodes.append(f'<li class="{"key" if n["keystone"] else ""}"><i>{n["level"]}</i><span><b>{esc(n["name"])}{rank}</b><small>{esc(", ".join(n["bonus"]))}</small></span></li>')
        keys = "".join(f'<p><b>{esc(k["name"])}</b> (Lv {k["level"]}). {esc(k["description"])} <span class="dim">{esc(", ".join(k["bonus"]))}</span></p>' for k in g["keystones"])
        used = [(a["affix"], self.worth(g, a)) for a in g["affixWorth"] if a["role"] != "NONE"]
        bars = "".join(f'<tr><td class="l">{esc(n)}</td><td class="bar"><i style="width:{w:.1f}%"></i></td><td>{self.points(w)}</td></tr>' for n, w in used)
        unused = ", ".join(a["affix"] for a in g["affixWorth"] if a["role"] == "NONE")
        weights = g["weights"]
        extras = ", ".join(f'{esc(k)} +{v:g} a point' for k, v in weights["extras"].items()) or "none"
        # Session 67: the Moles gear by a set order of stats instead of by what each does for damage and staying power.
        if g.get("priorities"):
            basis = ("Ranked by a set order for casters, not by the damage formula. Spell Power is never a random affix: it comes on wands, staves, tomes, robes, circlets and amulets, and is sized here as if it were one. "
                     f"Flat Damage adds to spells as well, but is ranked low on purpose, as most of it comes on mauls. Crit Chance counts up to its cap. Attack Speed does nothing for a caster. Extra liking: {extras}.")
        else:
            basis = f"Weights: damage x{weights['offense']:g}, staying power x{weights['defense']:g}. {100 * weights['cooldownShare']:.0f} % of its damage is taken to wait on cooldowns. Extra liking: {extras}."
        points = {c["boss"]: c for c in x["checkpoints"]}
        shown = [b for b in self.bosses if b["id"] in points]
        rows = [f'<tr><th class="l">Usual weapon</th>{"".join("<td class=\"tiny\">" + esc(points[b["id"]]["weapon"]) + "</td>" for b in shown)}</tr>']
        for key, label, digits, unit in STATS:
            if x["usesRage"] and key in ("maxMana", "manaRegen"):
                rows += [f'<tr><th class="l">{label}</th><td colspan="{len(shown)}" class="dim">{"not used: its skills run on Stuffing Rage, 0 to 100" if key == "maxMana" else "–"}</td></tr>']
                continue
            rows.append(f'<tr><th class="l">{label}</th>' + "".join(f'<td>{num(points[b["id"]]["stats"][key], digits)}{unit}</td>' for b in shown) + "</tr>")
        rows.append('<tr class="first"><th class="l">Damage / s in the fight</th>' + "".join(f'<td>{num(self.boss(x, b["id"])["damagePerSecond"])}</td>' for b in shown) + "</tr>")
        rows.append('<tr><th class="l">Attempts won</th>' + "".join(f'<td class="{win_class(self.boss(x, b["id"])["win"])}">{self.boss(x, b["id"])["win"]:.0f}%</td>' for b in shown) + "</tr>")
        skills = [f'<tr><th class="l">{esc(self.skills[s["skill"]]["name"])}</th>{self.cells(s, x)}</tr>' for s in x["skills"]["bosses"]]
        flags = "".join(f'<li><span class="flag {f["kind"]}">{FLAGS[f["kind"]][0]}</span> <b>{esc(self.skills[s["skill"]]["name"])}</b>: {esc(f["why"])}.</li>' for s in x["skills"]["bosses"] for f in s["flags"])
        trouble = [b for b in x["bosses"] if b["diagnosis"]]
        fine = [self.name(b["boss"]) for b in x["bosses"] if not b["diagnosis"]]
        diag = "".join(self.diagnosis(b) for b in trouble)
        notes = "".join(f"<li>{esc(k)} in {v} of {x['campaigns']} campaigns.</li>" for k, v in x["notes"].items())
        return f'''<section class="page"><h2 id="{x["id"]}">{esc(x["name"])}</h2>
<p class="lead">{esc(x["class"])} · <b>{w:.0f} %</b> of boss attempts won · {deaths:.1f} boss deaths a campaign · ends at Lv {x["endLevel"]:.0f} · <code>{x["id"]}</code></p>
{self.playstyle(x)}
<h3>Passive path, by the level each point is spent</h3><ol class="path">{"".join(nodes)}</ol>
<div class="cols"><div><h3>Keystones</h3>{keys}<h3>Rotation, first things first</h3><ol class="rot">{"".join(f"<li>{esc(r)}</li>" for r in g["rotation"])}</ol></div>
<div><h3>Gear priorities</h3><table class="bars">{bars}</table>
<p class="note">Worth of one middling Rare affix's size of each attribute at {esc(SHORT[g["affixWorthAt"]])}, best = 100. {basis}{" Prefers " + esc(g["taste"]) + "." if g["taste"] else ""} No use to it: {esc(unused)}.</p></div></div>
<h3 class="break">Stat sheet before each boss</h3>{table(["<th class='l'>Average on arrival</th>"] + [f'<th>{SHORT[b["id"]]}<br><small>Lv {b["level"]}</small></th>' for b in shown], rows, "sheet")}
<h3>Skills in boss fights</h3>{table(self.head(["Skill"], x["usesRage"]), skills, "skills")}{f'<ul class="small">{flags}</ul>' if flags else ""}
<h3>Where it struggled</h3>{self.bot_note(x)}{f'<p class="note">No trouble with {esc(", ".join(fine))}.</p>' if fine and trouble else ""}{diag or "<p>Nowhere: at least 80 % of attempts won and under one death a campaign against every boss.</p>"}
{f'<ul class="small">{notes}</ul>' if notes else ""}</section>'''

    @staticmethod
    def playstyle(x):
        p = x["playstyle"]
        return (f'<div class="play"><h4>Playstyle &amp; Combat Rhythm (Questing/Rifts vs. Bosses)</h4><p><b>Questing and Rifts.</b> {esc(p["roaming"])}</p><p><b>Bosses.</b> {esc(p["bosses"])}</p></div>')

    @staticmethod
    def bot_note(x):
        """Where the bot's hands differ from the advice, with what its log measured."""
        dash = next(s for s in x["skills"]["bosses"] if s["skill"] in DASHES)
        measured = "".join(f" Measured in boss fights, once it has the Keystone: {esc(k)} {pct(v)} of the time." for k, v in x["windows"].items())
        return (f'<p class="bot"><b>Bot against player.</b> {esc(x["playstyle"]["botDiffers"])}{measured} Its movement skill sat ready but unused for {pct(dash["heldShare"])} of the time.</p>')

    def diagnosis(self, b):
        d = b["diagnosis"]
        total = sum(d["causes"].values())
        causes = " · ".join(f"{esc(k)}: {v} of {total}" for k, v in d["causes"].items())
        return f'''<div class="diag"><h4>{esc(self.name(b["boss"]))}<span class="pill {win_class(b["win"])}">{b["win"]:.0f} % won</span></h4>
<p>{esc(d["text"])}</p><p class="note">Lost fights by cause: {causes}.</p></div>'''

    def page(self):
        toc = "".join(f'<li><a href="#{x["id"]}">{esc(x["name"])}</a></li>' for x in self.builds)
        fonts = "".join(f"@font-face{{font-family:{fam};font-weight:{wt};src:url('{(FONTS / f).as_uri()}')}}" for fam, wt, f in (
            ("Body", 400, "roboto-400.ttf"), ("Body", 700, "roboto-700.ttf"), ("Head", 700, "notoserif-700.ttf")) if (FONTS / f).exists())
        return f'''<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><title>Froddom balance report v{esc(self.d["version"])}</title><style>{fonts}{CSS}</style></head><body>
{self.summary()}{self.audit()}{self.packs()}{self.detour()}{self.pacing()}{self.climbs()}{self.farming()}{self.attributes()}
<section><h2 id="builds">9. Builds</h2><p>One section each: how the bot builds it, its average stat sheet as it first meets each boss, what its skills did, and why it lost where it lost.</p><ol class="toc">{toc}</ol></section>
{"".join(self.build(x) for x in self.builds)}</body></html>'''


CSS = """
@page { size: A4; margin: 14mm 13mm 15mm; @bottom-left { content: 'Froddom balance report'; font: 7.5pt Body, sans-serif; color: #6d6a62; } @bottom-right { content: counter(page); font: 7.5pt Body, sans-serif; color: #6d6a62; } }
* { box-sizing: border-box; -webkit-print-color-adjust: exact; print-color-adjust: exact; }
body { font: 9pt/1.42 Body, 'DejaVu Sans', sans-serif; color: #23251f; margin: 0; }
h1, h2, h3, h4 { font-family: Head, 'DejaVu Serif', serif; line-height: 1.2; break-after: avoid; color: #24402f; }
h1 { font-size: 25pt; margin: 0 0 4pt; } h2 { font-size: 16pt; margin: 0 0 6pt; } h3 { font-size: 10.5pt; margin: 12pt 0 4pt; } h4 { font-size: 10pt; margin: 0 0 3pt; }
p { margin: 0 0 6pt; } a { color: inherit; text-decoration: none; } small { font-size: 6.8pt; }
header { border-bottom: 2pt solid #24402f; margin-bottom: 10pt; } .kicker { color: #85602a; margin: 0 0 2pt; } .lead { font-size: 9.6pt; } .dim { color: #6d6a62; } .note { font-size: 7.6pt; color: #56544d; margin: 4pt 0 6pt; }
.page { break-before: page; } .points li { margin-bottom: 3pt; } ul, ol { margin: 0 0 6pt; padding-left: 14pt; } .small { font-size: 8pt; }
table { border-collapse: collapse; width: 100%; font-variant-numeric: tabular-nums; } thead { display: table-header-group; } tr { break-inside: avoid; }
th, td { padding: 2.4pt 4pt; text-align: right; border-bottom: .4pt solid #dcd8cc; font-weight: 400; vertical-align: middle; } thead th { font-weight: 700; font-size: 7.4pt; line-height: 1.2; vertical-align: bottom; border-bottom: .8pt solid #24402f; }
.l { text-align: left; } .first > * { border-top: .8pt solid #a9a594; }
.matrix td { text-align: center; border: 1pt solid #fff; padding: 2pt; } .matrix th:not(.l) { text-align: center; } .matrix td b { display: block; font-size: 9.6pt; line-height: 1.15; } .matrix td small { white-space: nowrap; } .matrix th.l { white-space: nowrap; font-weight: 700; font-size: 8pt; }
.w5 { background: #c3dfc4; } .w4 { background: #e0edcd; } .w3 { background: #f8e9b8; } .w2 { background: #f5cfa5; } .w1 { background: #eeb0a2; }
.skills { font-size: 7.6pt; } .skills th.l { font-weight: 700; } .skill small { display: block; font-weight: 400; color: #6d6a62; } .skill { vertical-align: top; } .tight td, .tight th { white-space: nowrap; } .flags { font-size: 7.8pt; } section + section:not(.page) { margin-top: 16pt; } .flags td { vertical-align: top; }
.flag { display: inline-block; font-size: 6.8pt; font-weight: 700; padding: .5pt 4pt; border-radius: 3pt; background: #f8e9b8; white-space: nowrap; } .BROKEN, .MANA_NEGATIVE, .LIFE_NEGATIVE { background: #eeb0a2; } .POOR_TRADE { background: #f5cfa5; } .OVERHEALS { background: #d5e3ee; }
.path { list-style: none; padding: 0; display: grid; grid-template-columns: repeat(5, 1fr); gap: 2.5pt; } .path li { display: flex; gap: 4pt; border: .5pt solid #dcd8cc; border-radius: 3pt; padding: 2pt 3pt; font-size: 7.4pt; line-height: 1.2; break-inside: avoid; }
.path i { font-style: normal; color: #85602a; font-weight: 700; min-width: 10pt; } .path b { display: block; } .path small { color: #56544d; } .path .key { background: #24402f; color: #fff; border-color: #24402f; } .path .key i, .path .key small { color: #f0dba8; }
.cols { display: grid; grid-template-columns: 1.25fr 1fr; gap: 14pt; } .cols p { font-size: 8.2pt; } .cols .note { font-size: 7.4pt; } .rot { font-size: 8.2pt; } .bars td { border: 0; padding: 1.2pt 4pt; font-size: 7.8pt; } .bar { width: 55%; } .bar i { display: block; height: 6pt; background: #5d8a68; border-radius: 1pt; }
.break { break-before: page; margin-top: 0; } .sheet { font-size: 7.9pt; } .sheet td, .sheet th { padding: 1.1pt 4pt; } .sheet + h3, .skills + h3 { margin-top: 9pt; } .tiny { font-size: 6.8pt; }
.diag { border: .6pt solid #dcd8cc; border-radius: 4pt; padding: 5pt 7pt; margin-bottom: 6pt; break-inside: avoid; } .diag p { font-size: 8.4pt; margin-bottom: 3pt; } .diag .note { font-size: 7.4pt; margin: 0; } .pill { font: 700 7.4pt Body, sans-serif; color: #23251f; margin-left: 6pt; padding: 1pt 5pt; border-radius: 6pt; }
.play { background: #f1efe4; border-radius: 4pt; padding: 6pt 8pt 3pt; margin: 6pt 0; break-inside: avoid; } .play p { font-size: 8.4pt; margin-bottom: 4pt; } .bot { background: #e6edf2; border-radius: 4pt; padding: 5pt 7pt; font-size: 8.2pt; break-inside: avoid; }
.pace td small { display: block; line-height: 1.25; } .pace .all > * { border-top: .8pt solid #24402f; } .pace tbody tr:nth-child(odd) td:not([class]) { background: #f6f4ec; }
.climb td { white-space: nowrap; } .climb thead th[colspan] { text-align: center; } .climb th, .climb td { padding-left: 2pt; padding-right: 2pt; } .climb td small { font-size: 6.2pt; } .climb.matrix td b { font-size: 8.4pt; } .climb.matrix th.l { font-size: 7pt; }
.toc { columns: 2; } .duel th, .duel td { padding-left: 3pt; padding-right: 3pt; }
.attrs { font-size: 7.6pt; } .attrs th, .attrs td { text-align: center; padding: 2pt 3pt; } .attrs thead th { font-size: 6.6pt; } .attrs th.l { text-align: left; white-space: nowrap; }
"""


def browser():
    found = [os.environ.get("CHROME")] + [shutil.which(n) for n in ("chromium", "chromium-browser", "google-chrome", "google-chrome-stable", "chrome")]
    found += sorted(glob.glob(str(Path.home() / ".cache/ms-playwright/chromium-*/chrome-linux*/chrome")), reverse=True)
    found += ["/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"]
    for f in found:
        if f and os.access(f, os.X_OK):
            return f
    sys.exit("generate_balance_report: no Chromium found. Set CHROME to one, or run `npx playwright install chromium`.")


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("json", nargs="?", default=str(ROOT / "build/reports/balance_sim.json"))
    ap.add_argument("-o", "--out", default=str(ROOT / "balance_report.pdf"))
    ap.add_argument("--html", help="also keep the page here (or, with --no-pdf, only the page)")
    ap.add_argument("--no-pdf", action="store_true")
    a = ap.parse_args()
    data = json.loads(Path(a.json).read_text(encoding="utf-8"))
    if data.get("format") != "froddom-balance" or not data["builds"]:
        sys.exit(f"generate_balance_report: {a.json} is not balanceSim's telemetry")
    page = Report(data).page()
    if a.html:
        Path(a.html).write_text(page, encoding="utf-8")
    if a.no_pdf:
        return
    with tempfile.TemporaryDirectory() as tmp:
        src, pdf = Path(tmp, "report.html"), Path(tmp, "report.pdf")
        src.write_text(page, encoding="utf-8")
        run = subprocess.run([browser(), "--headless=new", "--disable-gpu", "--no-sandbox", f"--user-data-dir={tmp}/profile", "--no-pdf-header-footer", "--generate-pdf-document-outline",
                              f"--print-to-pdf={pdf}", src.as_uri()], capture_output=True, text=True, timeout=120)
        if not pdf.exists() or pdf.read_bytes()[:5] != b"%PDF-":
            sys.exit(f"generate_balance_report: the browser printed nothing\n{run.stderr[-2000:]}")
        shutil.copyfile(pdf, a.out)
    print(f"Report written to {a.out} ({Path(a.out).stat().st_size // 1024} KB)")


if __name__ == "__main__":
    main()
