#!/usr/bin/env python3
"""Froddom's save tool (Session 62): look into, clone and edit saves, and move them to and from a debug build. Python 3 standard library only.

It works on the game's portable backup, the file "Export Saves" writes on the web and on Android alike:

  {"format":"froddom-saves","version":1,"exported":"<ISO time>","store":{"hero_slot_1":"<save text>",...,"shared_stash":"...","town_hints_seen":"..."}}

A save text is SaveCodec's `v1` lines (`key=value`); a hero's own stash tabs are its `item=stash:<1-4>;` lines, and `shared_stash` is the Shared tab. The tool only touches the lines it has to and keeps everything else, known to it or not.
Slots are numbered 1 to 6, as on the title screen. A file changed in place leaves the version before it beside it as `<file>.bak`.

  python3 tools/save_tool.py inspect saves.json
  python3 tools/save_tool.py clone saves.json --slot 1 --new-name "Act Two Bear"
  python3 tools/save_tool.py edit saves.json --slot 2 --level 25 --act 2 --gold 50000 --shards 500 --orbs 20
  python3 tools/save_tool.py tui saves.json
  python3 tools/save_tool.py pull-android --out saves.json
  python3 tools/save_tool.py push-android saves.json
"""

import argparse
import datetime
import json
import os
import re
import secrets
import shutil
import subprocess
import sys
import tempfile

FORMAT = "froddom-saves"
SLOTS = 6
STASH_KEY = "shared_stash"
MIGRATED_KEY = "slots_migrated"
LEGACY_KEY = "hero_save_v1"
SAVE_KEYS = ["hero_slot_%d" % (i + 1) for i in range(SLOTS)] + [STASH_KEY]
HINTS_KEY = "town_hints_seen"  # Session 107: the first-time town hints the account has seen; it goes with the saves
DEEDS_KEY = "account_deeds"  # Session 115: what the achievements are made of: "visions=a,b;beasts=...;classes=...;feats=...;unlocked=..."
ACCOUNT_KEYS = [HINTS_KEY, DEEDS_KEY]

PACKAGE = "com.example.froddom"
DATASTORE = "files/datastore/froddom_hero.preferences_pb"

# ---- What the game's rules say. `save_tool.py schema` prints these, and Session62Test compares them with the Kotlin source. ----
MAX_LEVEL = 50
MAX_NAME = 16
MAX_AMOUNT = 1_000_000_000  # the game reads these as 32-bit integers
CLASSES = {
    "PALADIN": "Ginger Cat Paladin", "WARLOCK": "Mole Warlock", "TEDDY_GUARDIAN": "Teddy Bear Guardian", "WEASEL_SKIRMISHER": "Weasel Skirmisher",
}
ORBS = ["TRANSMUTATION", "ALTERATION", "REGAL", "CHAOS", "EXALT", "MOONSTONE", "UNMAKING", "STARFALL"]
# Session 94: the Endgame Masteries, three a class, of eight ranks; the ring's other Capstones have three.
MASTERIES = {c + str(n) for c in ("cat", "mole", "weasel", "bear") for n in (1, 2, 3)}
KEYSTONES = {
    "vk": "Righteous Bulwark", "hk": "Eldritch Overcharge", "sk": "Swift Scavenger", "gk": "Iron Stuffing", "mk1": "Ironclad Bastion",
    "mk2": "Bloodthirsty Vanguard", "pk1": "Deadeye Hawk", "pk2": "Shadow-Step Skirmisher", "lk1": "Lantern Conduit", "lk2": "Overcharged Arcanist",
}
SOCKETS = {"jl": "Lantern Socket", "jm": "Martial Socket", "jp": "Precision Socket"}
SEAL_KEYS = ["ROOT_DEN", "OSSUARY", "WORKS", "COURT"]
STASH_TABS = 4  # a hero's own: one from the start and one for each of the first three Acts finished
STASH_SLOTS = 20  # in each of them, and in the Shared tab
GEAR_SLOTS = ["MAIN_HAND", "OFF_HAND", "HEAD", "CHEST", "BOOTS", "RING", "AMULET"]
HUBS = {1: "OAKHAVEN", 2: "DEEPDELVE", 3: "SUNSTONE_APPROACH", 4: "STARFALL_SANCTUM"}
HUB_NAMES = {"OAKHAVEN": "Oakhaven Watch", "DEEPDELVE": "Deepdelve Lantern-Hold", "SUNSTONE_APPROACH": "The Hearth Outpost", "STARFALL_SANCTUM": "The Astronomer's Lee"}
WAYSTONES = {
    1: ["OAKHAVEN", "BRIAR_CROSSING", "ABBEY_CAUSEWAY", "SUNKEN_ABBEY", "COPPERMILL_FOUNDRY", "KINGS_HIGHROAD"],
    2: ["DEEPDELVE", "FUNGAL_WILDS", "CRYSTAL_GALLERIES", "RUNESAW_HALLS", "SUNKEN_MYCELIUM", "PETRIFIED_VAULTS", "HOLLOW_THRONE"],
    3: ["SUNSTONE_APPROACH", "CLOCKWORK_BELFRY", "GILDED_MEWS", "SPIRE_SUMMIT"],
    4: ["STARFALL_SANCTUM", "ASTRAL_CAUSEWAY", "STAR_CROWN"],
}
ACT_NAMES = {1: "Act I: The Oakhaven March", 2: "Act II: The Glow-Root Depths", 3: "Act III: The Sunstone Spire", 4: "Act IV: The Fallen Star"}
ACT_LEVELS = {1: 1, 2: 21, 3: 31, 4: 41}
# Save key, region, quest title and the finished line, in campaign order.
ACT1_QUESTS = [
    ("quest", "Briar Hollow", "Clear the Briar Hollow", "COMPLETE,10,true"),
    ("causeway", "The Abbey Causeway", "Breach the Causeway", "COMPLETE,10,true"),
    ("quest2", "Sunken Abbey Crypts", "Cleanse the Sunken Abbey", "COMPLETE,12,true"),
    ("quest3", "The Coppermill Foundry", "Stoke Out the Coppermill", "COMPLETE,14,true"),
    ("quest4", "King's Blighted Highroad", "Reclaim the King's Highroad", "COMPLETE,16,true"),
]
# Index into `act2=` / `act3=` / `act4=`, region, title.
ACT2_QUESTS = [
    (2, "The Fungal Wilds", "The Lost Lamplighter"), (4, "The Crystal Galleries", "The Crystal Galleries"),
    (16, "The Runesaw Halls", "The Runesaw Halls"), (7, "The Sunken Mycelium", "The Sunken Mycelium"), (14, "The Petrified Root-Vaults", "The Root-Vault Wardens"),
    (9, "The Hollow Throne", "The Hollow Throne"),
]
ACT3_QUESTS = [(1, "The Sunstone Approach", "The Ascent to Highreach"), (5, "The Clockwork Belfry", "The Resonant Chime"), (11, "The Gilded Mews", "Strike the Colours"), (9, "The Sunstone Spire Summit", "Crown of the Sunstone Spire")]
ACT4_QUESTS = [(1, "The Starfall Sanctum", "Fragments of the Fallen Star"), (4, "The Astral Causeway", "Warden of the Star-Road"), (7, "The Star-Crown Observatory", "Crown of the Fallen Heavens")]
ACT2_DEFAULT = "false,false,NOT_STARTED,0,NOT_STARTED,0,false,NOT_STARTED,0,NOT_STARTED,0,false,false,false,NOT_STARTED,0,NOT_STARTED,0,false".split(",")
ACT2_DONE = "true,true,COMPLETE,3,COMPLETE,3,true,COMPLETE,7,COMPLETE,3,true,true,true,COMPLETE,7,COMPLETE,7,true".split(",")
ACT3_DEFAULT = "false,NOT_STARTED,0,false,false,NOT_STARTED,0,false,false,NOT_STARTED,false,NOT_STARTED,0,false".split(",")
ACT3_DONE = "true,COMPLETE,7,true,true,COMPLETE,7,true,true,COMPLETE,true,COMPLETE,7,true".split(",")
ACT4_DEFAULT = "false,NOT_STARTED,false,false,NOT_STARTED,false,false,NOT_STARTED,false".split(",")


class SaveError(Exception):
    """Something the user can put right; printed without a traceback."""


# ---------------------------------------------------------------- one hero

def unescape(s):
    return s.replace("%2C", ",").replace("%0A", "\n").replace("%3B", ";").replace("%25", "%")


def escape(s):
    return s.replace("%", "%25").replace(";", "%3B").replace("\n", "%0A").replace(",", "%2C")


def count(n, noun, plural=None):
    return "%d %s" % (n, noun if n == 1 else plural or noun + "s")


def number(text, default=0):
    try:
        return int(text)
    except (TypeError, ValueError):
        return default


class Item:
    """One `item=` line: where;id;slot;rarity;ilvl;name;implicit;affixes;base;temper;potential[;amplify[;crest or Star-Lens]]."""

    def __init__(self, value):
        self.where, _, rest = value.partition(";")
        p = rest.split(";")
        if len(p) < 6:
            raise ValueError("short item line")
        self.slot, self.rarity, self.level, self.name = p[1], p[2], number(p[3]), unescape(p[4])
        self.base = unescape(p[7]) if len(p) > 7 else ""
        self.temper = number(p[8]) if len(p) > 8 else 0
        self.amplify = number(p[10]) if len(p) > 10 else 0

    def __str__(self):
        extra = " +%d" % self.temper if self.temper else ""
        if self.amplify:
            extra += ", amplifies %d%%" % self.amplify
        base = " (%s)" % self.base if self.base and self.base != self.name else ""
        return "iLvl %-2d %-6s %s%s%s" % (self.level, self.rarity.title(), self.name, extra, base)


class Hero:
    """A save text as its lines, in order. Reading never fails on an unknown key; writing changes one line."""

    def __init__(self, text):
        self.lines = [l for l in text.splitlines() if l.strip()]
        if not self.lines or self.lines[0] != "v1" or self.get("class") not in CLASSES:
            raise SaveError("not a hero this tool can read")

    def get(self, key, default=None):
        for l in self.lines[1:]:
            if l.startswith(key + "="):
                return l[len(key) + 1:]
        return default

    def set(self, key, value):
        line = "%s=%s" % (key, value)
        for i, l in enumerate(self.lines):
            if i and l.startswith(key + "="):
                self.lines[i] = line
                return
        # The item lines come last.
        at = next((i for i, l in enumerate(self.lines) if l.startswith("item=")), len(self.lines))
        self.lines.insert(at, line)

    def drop(self, key):
        self.lines = [l for i, l in enumerate(self.lines) if not i or not l.startswith(key + "=")]

    def text(self):
        return "\n".join(self.lines) + "\n"

    # ---- read ----
    @property
    def name(self):
        return unescape(self.get("name", "")) or CLASSES[self.get("class")]

    @property
    def level(self):
        return max(1, min(MAX_LEVEL, number(self.get("level"), 1)))

    @property
    def items(self):
        out = []
        for l in self.lines:
            if l.startswith("item="):
                try:
                    out.append(Item(l[5:]))
                except ValueError:
                    pass
        return out

    @property
    def stash(self):
        """The hero's own stash tabs: {1: [items], ...}, only those holding something."""
        out = {}
        for i in self.items:
            tab = number(i.where[len("stash:"):]) if i.where.startswith("stash:") else 0
            if 1 <= tab <= STASH_TABS:
                out.setdefault(tab, []).append(i)
        return dict(sorted(out.items()))

    @property
    def stash_tabs(self):
        """How many of them are open, by the game's rule (StashTab.completedActs): an Act counts once its last boss has fallen."""
        two, three, four = self.fields("act2", ACT2_DEFAULT), self.fields("act3", ACT3_DEFAULT), self.fields("act4", ACT4_DEFAULT)
        vane = self.get("quest4", "").split(",")
        if three[10] == "true" or three[9] == "COMPLETE" or four[8] == "true" or four[7] == "COMPLETE":
            return 4
        if two[11] == "true":
            return 3
        return 2 if vane[0] == "COMPLETE" or vane[2:3] == ["true"] else 1

    def ids(self, key):
        return [x for x in self.get(key, "").split(",") if x]

    @property
    def ranks(self):
        return {k: number(v, 1) for k, _, v in (e.partition(":") for e in self.ids("ranks"))}

    @property
    def spent(self):
        ranks = self.ranks
        return sum(ranks.get(p, 1) for p in self.ids("passives"))

    @property
    def orbs(self):
        return {k: number(v) for k, _, v in (e.partition(":") for e in self.ids("orbs"))}

    def fields(self, key, default):
        """An Act's comma-separated state, filled out to its full length."""
        p = self.get(key, "").split(",")
        return p + default[len(p):] if len(p) > 1 else list(default)

    @property
    def act(self):
        hub = self.get("resume", "OAKHAVEN")
        return next((n for n, h in HUBS.items() if h == hub), 1)

    def where(self):
        """(Act name, the region and quest the hero is up to in it)."""
        if self.act == 1:
            open_ = [(region, title, self.get(key, "NOT_STARTED").split(",")[0]) for key, region, title, _ in ACT1_QUESTS]
            if open_[2][2] != "NOT_STARTED":
                del open_[1]  # the Causeway can be passed by
        else:
            key, default, quests = {2: ("act2", ACT2_DEFAULT, ACT2_QUESTS), 3: ("act3", ACT3_DEFAULT, ACT3_QUESTS), 4: ("act4", ACT4_DEFAULT, ACT4_QUESTS)}[self.act]
            f = self.fields(key, default)
            open_ = [(region, title, f[i]) for i, region, title in quests]
        for region, title, stage in open_:
            if stage != "COMPLETE":
                return ACT_NAMES[self.act], '%s, "%s" (%s)' % (region, title, stage.lower().replace("_", " "))
        return ACT_NAMES[self.act], "every quest complete"

    # ---- change ----
    def rename(self, name):
        self.set("name", escape(name))

    def set_level(self, level):
        """Returns a note when the passive web had to be cleared: the game drops a web the level can't pay for."""
        self.set("level", level)
        self.set("xp", 0)
        spent = self.spent
        if spent <= level - 1:
            return None
        self.set("passives", "")
        self.drop("ranks")
        return "Level %d has %d passive points and %d were spent: the web is cleared, every point is free again." % (level, level - 1, spent)

    def set_act(self, act):
        """Wakes the hero in [act]'s hub. What leads up to it is finished; nothing the hero has already done is undone."""
        self.set("resume", HUBS[act])
        stones = self.ids("waystones") or ["OAKHAVEN"]
        want = [HUBS[act]]
        if act >= 2:
            for key, _, _, done in ACT1_QUESTS:
                self.set(key, done)
            self.set("keys", ",".join(SEAL_KEYS))
            want += WAYSTONES[1]
            f = self.fields("act2", ACT2_DEFAULT)
            f[0] = f[1] = "true"
            if act >= 3:
                f = list(ACT2_DONE)
                want += WAYSTONES[2]
                g = self.fields("act3", ACT3_DEFAULT)
                g[0] = "true"
                if act == 4:
                    g = list(ACT3_DONE)
                    want += WAYSTONES[3]
                    s = self.fields("act4", ACT4_DEFAULT)
                    s[0] = "true"
                    self.set("act4", ",".join(s))
                self.set("act3", ",".join(g))
            self.set("act2", ",".join(f))
        self.set("waystones", ",".join(stones + [w for w in want if w not in stones]))

    def set_orbs(self, n):
        self.set("orbs", ",".join("%s:%d" % (o, n) for o in ORBS) if n else "")

    def clone(self, name):
        """A copy with its own name and save ID. A hero's maps are drawn from their name, so the copy starts with the automap uncovered nowhere."""
        copy = Hero(self.text())
        copy.rename(name)
        copy.set("uid", secrets.token_hex(6))
        copy.drop("explored")
        return copy


# ---------------------------------------------------------------- the file

class SaveFile:
    def __init__(self, store, path=None):
        self.store, self.path = store, path

    @classmethod
    def load(cls, path):
        try:
            with open(path, encoding="utf-8-sig") as f:
                root = json.load(f)
        except OSError as e:
            raise SaveError("Can't read %s: %s" % (path, e.strerror))
        except ValueError:
            raise SaveError("%s is not JSON." % path)
        store = root.get("store") if isinstance(root, dict) and root.get("format") == FORMAT else root
        if not isinstance(store, dict) or not any(isinstance(store.get(k), str) for k in SAVE_KEYS):
            raise SaveError("%s is not a Froddom save backup (no heroes or stash in it)." % path)
        return cls({k: store[k] for k in SAVE_KEYS + ACCOUNT_KEYS if isinstance(store.get(k), str)}, path)

    def json(self):
        now = datetime.datetime.now(datetime.timezone.utc).isoformat(timespec="milliseconds").replace("+00:00", "Z")
        store = {k: self.store[k] for k in SAVE_KEYS + ACCOUNT_KEYS if k in self.store}
        return json.dumps({"format": FORMAT, "version": 1, "exported": now, "store": store}, ensure_ascii=False, separators=(",", ":"))

    def write(self, path):
        """All or nothing; whatever was there before is kept as `<path>.bak`."""
        folder = os.path.dirname(os.path.abspath(path))
        try:
            fd, tmp = tempfile.mkstemp(dir=folder, prefix=".save_tool-")
            try:
                with os.fdopen(fd, "w", encoding="utf-8") as f:
                    f.write(self.json())
                os.chmod(tmp, 0o644)
                if os.path.exists(path):
                    shutil.copy2(path, path + ".bak")
                os.replace(tmp, path)
            except BaseException:
                os.unlink(tmp)
                raise
        except OSError as e:
            raise SaveError("Can't write %s: %s" % (path, e.strerror))
        self.path = path

    def hero(self, slot):
        """The hero in slot 1..6, or None when it is empty."""
        text = self.store.get("hero_slot_%d" % slot)
        if text is None:
            return None
        try:
            return Hero(text)
        except SaveError as e:
            raise SaveError("Slot %d is damaged: %s." % (slot, e))

    def need(self, slot):
        if not 1 <= slot <= SLOTS:
            raise SaveError("Slots run from 1 to %d." % SLOTS)
        hero = self.hero(slot)
        if hero is None:
            raise SaveError("Slot %d is empty." % slot)
        return hero

    def put(self, slot, hero):
        self.store["hero_slot_%d" % slot] = hero.text()

    def names(self):
        out = []
        for slot in range(1, SLOTS + 1):
            try:
                hero = self.hero(slot)
            except SaveError:
                continue
            if hero:
                out.append(hero.name.lower())
        return out

    def clone(self, slot, name):
        """Copies [slot]'s hero into the first empty slot; returns that slot."""
        copy = self.need(slot).clone(clean_name(name, self.names()))
        free = next((s for s in range(1, SLOTS + 1) if "hero_slot_%d" % s not in self.store), None)
        if free is None:
            raise SaveError("All %d slots are taken. Use --out with --standalone to write the copy to a file of its own." % SLOTS)
        self.put(free, copy)
        return free

    @property
    def stash(self):
        out = []
        for l in self.store.get(STASH_KEY, "").splitlines():
            if l.startswith("item="):
                try:
                    out.append(Item(l[5:]))
                except ValueError:
                    pass
        return out


def clean_name(raw, taken=()):
    """The game's own rule (HeroProfile.sanitizeName), except that a name it would shorten or alter is refused."""
    name = re.sub(" {2,}", " ", raw.strip())
    if not name or any(not (c.isalpha() or c.isdecimal() or c in " '-") for c in name):
        raise SaveError("A name is made of letters, digits, spaces, apostrophes and hyphens.")
    if len(name) > MAX_NAME:
        raise SaveError('"%s" is %d characters long; the most is %d.' % (name, len(name), MAX_NAME))
    if name.lower() in taken:
        raise SaveError('There is a hero called "%s" in this file already.' % name)
    return name


def edit(hero, level=None, act=None, gold=None, shards=None, orbs=None):
    """Applies what is given; returns lines saying what changed."""
    notes = []
    for label, v in (("gold", gold), ("shards", shards), ("orbs", orbs)):
        if v is not None and not 0 <= v <= MAX_AMOUNT:
            raise SaveError("--%s must be from 0 to %d." % (label, MAX_AMOUNT))
    if level is not None:
        if not 1 <= level <= MAX_LEVEL:
            raise SaveError("Levels run from 1 to %d." % MAX_LEVEL)
        note = hero.set_level(level)
        notes.append("Level %d, with %d unspent passive points." % (level, level - 1 - hero.spent))
        if note:
            notes.append(note)
    if act is not None:
        if act not in HUBS:
            raise SaveError("Acts are 1, 2 and 3.")
        hero.set_act(act)
        notes.append("Wakes in %s (%s)." % (HUB_NAMES[HUBS[act]], ACT_NAMES[act]))
        if hero.level < ACT_LEVELS[act]:
            notes.append("Careful: that Act starts at Level %d and this hero is Level %d." % (ACT_LEVELS[act], hero.level))
    if gold is not None:
        hero.set("gold", gold)
        notes.append("Gold: %d." % gold)
    if shards is not None:
        hero.set("shards", shards)
        notes.append("Forge Shards: %d." % shards)
    if orbs is not None:
        hero.set_orbs(orbs)
        notes.append("%d of each Crafting Orb." % orbs)
    return notes


# ---------------------------------------------------------------- printing

def describe(slot, hero):
    act, region = hero.where()
    passives = hero.ids("passives")
    ranks = hero.ranks
    keystones = [KEYSTONES[p] for p in passives if p in KEYSTONES]
    nodes = ["%s (%d/%d)" % (p, ranks[p], 8 if p in MASTERIES else 3) if p in ranks else p for p in passives if p not in KEYSTONES]
    orbs = hero.orbs
    items = hero.items
    worn = {i.slot: i for i in items if i.where == "worn"}
    socketed = {i.where[len("socket:"):]: i for i in items if i.where.startswith("socket:")}
    bag = [i for i in items if i.where == "bag"]
    runes = [i for i in bag if i.slot == "CROWN_RUNE"]
    crests = [i for i in bag if i.slot == "RIFT_CREST"]
    lenses = [i for i in bag if i.slot == "STAR_LENS"]
    maps = [n for n in (len(crests) and "%d of them Rift Crests" % len(crests), len(lenses) and "%d of them Star-Lenses" % len(lenses)) if n]
    out = [
        "Slot %d: %s, Level %d %s" % (slot, hero.name, hero.level, CLASSES[hero.get("class")]),
        "  Save ID      %s" % (hero.get("uid") or "none (made before v0.62)"),
        "  Act          %s" % act,
        "  Region       %s" % region,
        "  Wakes in     %s" % HUB_NAMES.get(hero.get("resume", "OAKHAVEN"), "Oakhaven Watch"),
        "  XP           %s" % hero.get("xp", "0"),
        "  Gold         %s" % hero.get("gold", "0"),
        "  Forge Shards %s" % hero.get("shards", "0"),
        "  Orbs         %s" % (", ".join("%s %d" % (o.title(), orbs[o]) for o in ORBS if orbs.get(o)) or "none"),
        "  Passives     %d of %d points spent" % (hero.spent, hero.level - 1),
        "  Nodes        %s" % (", ".join(nodes) or "none"),
        "  Keystones    %s" % (", ".join(keystones) or "none"),
        "  Equipped",
    ]
    for s in GEAR_SLOTS:
        out.append("    %-10s %s" % (s.replace("_", " ").title(), worn.get(s, "empty")))
    out.append("  Crown-Runes  %s" % ("" if socketed or runes else "none"))
    out += ["    %-16s %s" % (SOCKETS.get(k, k), v) for k, v in socketed.items()]
    out += ["    %-16s %s" % ("In the bag", r) for r in runes]
    out.append("  Bag          %s%s" % (count(len(bag), "item"), "".join(", " + m for m in maps)))
    stash = hero.stash
    out.append("  Stash        %d of %d personal tabs open, %s" % (hero.stash_tabs, STASH_TABS, count(sum(map(len, stash.values())), "item")))
    for tab, held in stash.items():
        out += ["    %-16s %s" % ("Tab %d" % tab, i) for i in held]
    chart = (hero.get("chart", "") + ";;").split(";")
    lit = [s for s in chart[1].split(",") if s]
    # Session 96: "star:M" or "star:R", the best lens a star was completed with (a Rare one counts as Magic too).
    best = [s.rpartition(":")[2] for s in chart[2].split(",") if s]
    out.append("  Star Chart   %s" % (count(len(lit), "star") + " lit" if lit else "none lit") + (", %d Magic and %d Rare completions" % (len(best), best.count("R")) if best else ""))
    # Session 98: the Attuned Stars, by id.
    attuned = hero.ids("attuned")
    if attuned:
        out.append("  Attuned      %s" % ", ".join(s.replace("_", " ").title() for s in attuned))
    # Session 103: the Celestial Apex, "keys;wins;opened".
    keys, wins, opened = (hero.get("apex", "") + ";;").split(";")[:3]
    if keys or wins:
        out.append("  Apex         %s, Aetherion felled %s%s" % (
            count(int(keys or 0), "Star-Key"), count(int(wins or 0), "time"), " (Apex Conqueror)" if int(wins or 0) else "" if opened == "true" else ", not yet open"))
    # Session 97: the pouch of Star-Offerings, "BRAMBLE_WAX:2,OWL_INCENSE:1".
    held = [e.partition(":") for e in hero.ids("offerings")]
    out.append("  Offerings    %s" % (", ".join("%s %s" % (k.replace("_", " ").title(), n) for k, _, n in held) or "none"))
    return out


def inspect(save):
    out = []
    for slot in range(1, SLOTS + 1):
        try:
            hero = save.hero(slot)
            out += describe(slot, hero) if hero else ["Slot %d: empty" % slot]
        except SaveError as e:
            out.append(str(e))
        out.append("")
    out.append("Shared Stash: %s" % count(len(save.stash), "item"))
    out += ["    %s" % i for i in save.stash]
    return out


# ---------------------------------------------------------------- Android: the Preferences DataStore file

def varint(n):
    out = bytearray()
    while n > 0x7F:
        out.append(n & 0x7F | 0x80)
        n >>= 7
    out.append(n)
    return bytes(out)


def read_varint(b, i):
    n = shift = 0
    while True:
        if i >= len(b) or shift > 63:
            raise SaveError("The device's save file is damaged.")
        n |= (b[i] & 0x7F) << shift
        shift += 7
        i += 1
        if not b[i - 1] & 0x80:
            return n, i


def proto_fields(b):
    """(field number, wire type, value) of one protobuf message; a length-delimited value is its bytes."""
    i = 0
    while i < len(b):
        tag, i = read_varint(b, i)
        wire = tag & 7
        if wire == 0:
            v, i = read_varint(b, i)
        else:
            if wire == 2:
                n, i = read_varint(b, i)
            elif wire in (1, 5):
                n = 8 if wire == 1 else 4
            else:
                raise SaveError("The device's save file is damaged.")
            v, i = b[i:i + n], i + n
            if i > len(b):
                raise SaveError("The device's save file is damaged.")
        yield tag >> 3, wire, v


def chunk(field, data):
    return varint(field << 3 | 2) + varint(len(data)) + data


def read_preferences(b):
    """`PreferenceMap { map<string, Value> = 1 }` as {key: raw Value bytes}; a later entry for a key wins."""
    out = {}
    for f, wire, entry in proto_fields(b):
        if f == 1 and wire == 2:
            parts = {n: v for n, w, v in proto_fields(entry) if w == 2}
            out[parts.get(1, b"").decode("utf-8")] = parts.get(2, b"")
    return out


def write_preferences(prefs):
    return b"".join(chunk(1, chunk(1, k.encode("utf-8")) + chunk(2, v)) for k, v in prefs.items())


def preference_strings(prefs):
    """The entries that hold a string (`Value.string` = 5)."""
    out = {}
    for k, v in prefs.items():
        for f, wire, data in proto_fields(v):
            if f == 5 and wire == 2:
                out[k] = data.decode("utf-8")
    return out


class Device:
    def __init__(self, serial=None):
        self.serial = serial
        self.adb = shutil.which("adb") or os.path.join(os.environ.get("ANDROID_HOME") or os.path.expanduser("~/android-sdk"), "platform-tools", "adb")

    def run(self, *args, data=None, ok=False):
        cmd = [self.adb] + (["-s", self.serial] if self.serial else []) + list(args)
        try:
            p = subprocess.run(cmd, input=data, stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=60)
        except FileNotFoundError:
            raise SaveError("adb not found: put it on PATH or set ANDROID_HOME.")
        except subprocess.TimeoutExpired:
            raise SaveError("adb did not answer within a minute.")
        if p.returncode and not ok:
            raise SaveError("adb: " + ((p.stderr or p.stdout).decode("utf-8", "replace").strip() or "exit code %d" % p.returncode))
        return p.stdout

    def check(self):
        """Fails with a plain reason unless the debug app is there and can be read."""
        said = self.run("shell", "run-as %s echo ok 2>&1" % PACKAGE, ok=False).decode("utf-8", "replace").strip()
        if said != "ok":
            raise SaveError("Can't open %s's data (%s). It has to be the debug build: a release APK keeps its saves to itself." % (PACKAGE, said))

    def preferences(self):
        self.check()
        there = self.run("shell", "run-as %s ls %s 2>/dev/null" % (PACKAGE, DATASTORE), ok=True).strip()
        return read_preferences(self.run("exec-out", "run-as", PACKAGE, "cat", DATASTORE)) if there else {}

    def store(self, prefs):
        """Writes the file whole, beside the old one and then over it, with the app stopped so it can't write its own back."""
        data = write_preferences(prefs)
        self.run("shell", "am force-stop %s" % PACKAGE)
        self.run("shell", "run-as %s mkdir -p %s" % (PACKAGE, os.path.dirname(DATASTORE)))
        there = "/data/local/tmp/froddom_save_tool.pb"
        with tempfile.NamedTemporaryFile(suffix=".pb") as f:
            f.write(data)
            f.flush()
            self.run("push", f.name, there)
        try:
            self.run("shell", "chmod 644 {0} && run-as {1} cp {0} {2}.new && run-as {1} mv {2}.new {2}".format(there, PACKAGE, DATASTORE))
        finally:
            self.run("shell", "rm -f " + there, ok=True)
        if self.run("exec-out", "run-as", PACKAGE, "cat", DATASTORE) != data:
            raise SaveError("The device's save file does not read back as it was written.")


def device_saves(prefs):
    """The save entries of a device's preferences; a single-hero save from before the slots stands in Slot 1, as the game would put it."""
    strings = preference_strings(prefs)
    if MIGRATED_KEY not in strings and LEGACY_KEY in strings:
        strings.setdefault("hero_slot_1", strings[LEGACY_KEY])
    return {k: strings[k] for k in SAVE_KEYS + ACCOUNT_KEYS if k in strings}


def pull(device, out):
    store = device_saves(device.preferences())
    if not any(k in store for k in SAVE_KEYS):
        raise SaveError("There are no saves on the device yet.")
    save = SaveFile(store)
    save.write(out)
    return save


def merge_deeds(*texts):
    """Every name in any of them, field by field, in the game's own order."""
    sets = {k: set() for k in ("visions", "beasts", "classes", "feats", "unlocked")}
    for part in ";".join(texts).split(";"):
        key, _, names = part.partition("=")
        if key.strip() in sets:
            sets[key.strip()].update(n.strip() for n in names.split(",") if n.strip())
    return ";".join("%s=%s" % (k, ",".join(sorted(v))) for k, v in sets.items())


def push(device, save, backup):
    """Replaces the device's six slots and stash, like Import Saves; its settings stay. What was there is written to [backup] first."""
    for slot in range(1, SLOTS + 1):
        save.hero(slot)  # refuse a damaged one before touching the device
    prefs = device.preferences()
    old = device_saves(prefs)
    if old:
        SaveFile(old).write(backup)
    for k in SAVE_KEYS:
        prefs.pop(k, None)
        if k in save.store:
            prefs[k] = chunk(5, save.store[k].encode("utf-8"))
    if HINTS_KEY in save.store:  # like the game's import: seen here or there is seen
        seen = {n for s in (save.store[HINTS_KEY], old.get(HINTS_KEY, "")) for n in s.split(",") if n}
        prefs[HINTS_KEY] = chunk(5, ",".join(sorted(seen)).encode("utf-8"))
    if DEEDS_KEY in save.store:  # and a deed done here or there is done
        prefs[DEEDS_KEY] = chunk(5, merge_deeds(old.get(DEEDS_KEY, ""), save.store[DEEDS_KEY]).encode("utf-8"))
    prefs[MIGRATED_KEY] = chunk(5, b"1")
    device.store(prefs)
    return backup if old else None


# ---------------------------------------------------------------- the terminal UI

HELP = "Up/Down slot  c clone  l level  a act  g gold  s shards  o orbs  w save  q quit"
EDITS = {"l": ("level", "Level (1-%d): " % MAX_LEVEL), "a": ("act", "Wake in Act (1 to 4): "), "g": ("gold", "Gold: "), "s": ("shards", "Forge Shards: "),
         "o": ("orbs", "How many of each Crafting Orb: ")}
MIN_ROWS, MIN_COLS = 14, 60


class Session:
    """What both terminal UIs do: a file, a chosen slot, and whether anything is unsaved."""

    def __init__(self, save):
        self.save, self.slot, self.changed, self.message = save, 1, False, ""

    def lines(self):
        try:
            hero = self.save.hero(self.slot)
        except SaveError as e:
            return [str(e)]
        return describe(self.slot, hero) if hero else ["Slot %d: empty" % self.slot]

    def row(self, slot):
        try:
            hero = self.save.hero(slot)
        except SaveError:
            return "%d  (damaged)" % slot
        return "%d  %s" % (slot, "%s, Lv %d" % (hero.name, hero.level) if hero else "(empty)")

    def act(self, key, ask):
        """One command. [ask] reads a line of text (empty = never mind). The outcome is left in [message]."""
        try:
            if key == "w":
                self.save.write(self.save.path)
                self.changed = False
                self.message = "Saved %s (the version before is %s.bak)." % ((os.path.basename(self.save.path),) * 2)
            elif key == "c":
                self.save.need(self.slot)
                name = ask("Name for the copy: ")
                if name:
                    self.slot = self.save.clone(self.slot, name)
                    self.changed = True
                    self.message = "Copied into Slot %d." % self.slot
            elif key in EDITS:
                hero = self.save.need(self.slot)
                field, prompt = EDITS[key]
                text = ask(prompt)
                if text:
                    if not re.fullmatch(r"[0-9]+", text):
                        raise SaveError("That is not a whole number.")
                    self.message = " ".join(edit(hero, **{field: int(text)}))
                    self.save.put(self.slot, hero)
                    self.changed = True
        except SaveError as e:
            self.message = str(e)


def curses_ui(session):
    import curses

    def put(win, y, x, text, attr=0):
        rows, cols = win.getmaxyx()
        if 0 <= y < rows and x < cols - 1:
            try:
                win.addnstr(y, x, text, cols - 1 - x, attr)
            except curses.error:
                pass

    def main(win):
        curses.curs_set(0)
        top = 0

        def ask(prompt):
            y = win.getmaxyx()[0] - 2
            win.move(y, 0)
            win.clrtoeol()
            put(win, y, 0, prompt, curses.A_BOLD)
            curses.echo()
            curses.curs_set(1)
            try:
                return win.getstr(y, min(len(prompt), win.getmaxyx()[1] - 2), 40).decode("utf-8", "replace").strip()
            finally:
                curses.noecho()
                curses.curs_set(0)

        while True:
            rows, cols = win.getmaxyx()
            if rows < MIN_ROWS or cols < MIN_COLS:
                return False
            win.erase()
            put(win, 0, 0, " Froddom saves: %s%s " % (session.save.path, " (unsaved changes)" if session.changed else ""), curses.A_REVERSE)
            for s in range(1, SLOTS + 1):
                put(win, 1 + s, 1, session.row(s)[:25], curses.A_REVERSE if s == session.slot else 0)
            detail = session.lines()
            room = rows - 5
            top = max(0, min(top, len(detail) - room))
            for i, l in enumerate(detail[top:top + room]):
                put(win, 2 + i, 28, l)
            if len(detail) > room:
                put(win, rows - 3, 1, "PgUp/PgDn more", curses.A_DIM)
            put(win, rows - 2, 0, session.message)
            put(win, rows - 1, 0, HELP, curses.A_REVERSE)
            win.refresh()
            key = win.getch()
            if key in (curses.KEY_UP, ord("k")):
                session.slot, top = max(1, session.slot - 1), 0
            elif key in (curses.KEY_DOWN, ord("j")):
                session.slot, top = min(SLOTS, session.slot + 1), 0
            elif key == curses.KEY_NPAGE:
                top += room
            elif key == curses.KEY_PPAGE:
                top -= room
            elif ord("1") <= key <= ord("0") + SLOTS:
                session.slot, top = key - ord("0"), 0
            elif key == ord("q"):
                if not session.changed or ask("Quit without saving? (y/n) ").lower().startswith("y"):
                    return True
                session.message = "Still here: w saves."
            elif 0 < key < 256:
                session.message = ""
                session.act(chr(key), ask)

    return curses.wrapper(main)


def plain_ui(session):
    """The same commands, a line at a time: for a small window, a dumb terminal or a pipe."""

    def ask(prompt):
        try:
            return input(prompt).strip()
        except EOFError:
            return ""

    print("Froddom saves: %s" % session.save.path)
    show = True
    while True:
        if show:
            print()
            for s in range(1, SLOTS + 1):
                print("%s %s" % (">" if s == session.slot else " ", session.row(s)))
        try:
            word = input("\n1-6 slot  i inspect  c clone  l level  a act  g gold  s shards  o orbs  w save  q quit\n> ").strip().lower()
        except EOFError:
            if session.changed:
                print("\nInput ended: the unsaved changes are dropped.")
            return
        show = True
        session.message = ""
        if re.fullmatch("[1-%d]" % SLOTS, word):
            session.slot = int(word)
        elif word == "i":
            print("\n".join(session.lines()))
            show = False
        elif word == "q":
            if not session.changed or ask("Quit without saving? (y/n) ").lower().startswith("y"):
                return
        elif word == "w" or word == "c" or word in EDITS:
            session.act(word, ask)
        elif word:
            session.message = 'No such command: "%s".' % word
        if session.message:
            print(session.message)


def tui(path):
    session = Session(SaveFile.load(path))
    size = shutil.get_terminal_size((0, 0))
    dumb = os.environ.get("TERM", "dumb") in ("", "dumb", "unknown")
    if sys.stdin.isatty() and sys.stdout.isatty() and not dumb and size.lines >= MIN_ROWS and size.columns >= MIN_COLS:
        try:
            import curses
            try:
                if curses_ui(session):
                    return
                print("The window got too small for the full screen: carrying on line by line.")
            except curses.error:
                print("This terminal can't do full screen: carrying on line by line.")
        except ImportError:
            pass
    plain_ui(session)


# ---------------------------------------------------------------- the command line

def schema():
    return {
        "maxLevel": MAX_LEVEL, "maxName": MAX_NAME, "slots": SLOTS, "saveKeys": ",".join(SAVE_KEYS), "accountKeys": ",".join(ACCOUNT_KEYS), "classes": CLASSES, "orbs": ",".join(ORBS),
        "keystones": KEYSTONES, "sockets": SOCKETS, "stashTabs": STASH_TABS, "stashSlots": STASH_SLOTS, "sealKeys": ",".join(SEAL_KEYS), "gear": ",".join(sorted(GEAR_SLOTS)),
        "hubs": {str(k): v for k, v in HUBS.items()}, "waystones": {str(k): ",".join(v) for k, v in WAYSTONES.items()},
    }


def parser():
    p = argparse.ArgumentParser(prog="save_tool.py", description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = p.add_subparsers(dest="command", required=True, metavar="<command>")

    c = sub.add_parser("inspect", help="print every slot: hero, Act, gear, passives, runes, gold and materials")
    c.add_argument("save")

    c = sub.add_parser("clone", help="copy a hero into the first empty slot, under a new name and save ID")
    c.add_argument("save")
    c.add_argument("--slot", type=int, required=True, help="whom to copy (1-6)")
    c.add_argument("--new-name", required=True)
    c.add_argument("--out", help="write here and leave the file itself alone")
    c.add_argument("--standalone", action="store_true",
                   help="with --out: a file holding only the copy, in Slot 1 (importing it would empty the other slots)")

    c = sub.add_parser("edit", help="set a hero's level, Act, gold and crafting materials")
    c.add_argument("save")
    c.add_argument("--slot", type=int, required=True, help="whom to change (1-6)")
    c.add_argument("--level", type=int, help="1-%d; its passive points come with it" % MAX_LEVEL)
    c.add_argument("--act", type=int, choices=(1, 2, 3, 4), help="the hub to wake in (Oakhaven, the Lantern-Hold, the Hearth Outpost, the Astronomer's Lee), with the way there finished")
    c.add_argument("--gold", type=int)
    c.add_argument("--shards", type=int, help="Forge Shards")
    c.add_argument("--orbs", type=int, help="how many of each Crafting Orb")
    c.add_argument("--out", help="write here and leave the file itself alone")

    c = sub.add_parser("tui", help="all of that in the terminal")
    c.add_argument("save")

    c = sub.add_parser("pull-android", help="save the debug app's heroes to a file")
    c.add_argument("--device", help="adb serial, when there are several")
    c.add_argument("--out", default="froddom-saves-android.json")

    c = sub.add_parser("push-android", help="replace the debug app's heroes with a file's (theirs are backed up first)")
    c.add_argument("save")
    c.add_argument("--device", help="adb serial, when there are several")

    sub.add_parser("schema", help="print the game constants this tool relies on, as JSON (for the tests)")
    return p


def run(args):
    if args.command == "schema":
        print(json.dumps(schema()))
    elif args.command == "inspect":
        print("\n".join(inspect(SaveFile.load(args.save))))
    elif args.command == "tui":
        tui(args.save)
    elif args.command == "clone":
        save = SaveFile.load(args.save)
        if args.standalone:
            if not args.out:
                raise SaveError("--standalone needs --out: it would drop every other hero from the file.")
            save, slot = SaveFile({"hero_slot_1": save.need(args.slot).clone(clean_name(args.new_name, save.names())).text()}), 1
        else:
            slot = save.clone(args.slot, args.new_name)
        save.write(args.out or args.save)
        hero = save.hero(slot)
        print("%s (save ID %s) is in Slot %d of %s." % (hero.name, hero.get("uid"), slot, save.path))
    elif args.command == "edit":
        save = SaveFile.load(args.save)
        hero = save.need(args.slot)
        notes = edit(hero, args.level, args.act, args.gold, args.shards, args.orbs)
        if not notes:
            raise SaveError("Nothing to change: give --level, --act, --gold, --shards or --orbs.")
        save.put(args.slot, hero)
        save.write(args.out or args.save)
        print("\n".join(["%s, Slot %d of %s:" % (hero.name, args.slot, save.path)] + ["  " + n for n in notes]))
    elif args.command == "pull-android":
        save = pull(Device(args.device), args.out)
        print("Saved to %s: %s and %s from the stash." % (args.out, count(len(save.names()), "hero", "heroes"), count(len(save.stash), "item")))
    elif args.command == "push-android":
        save = SaveFile.load(args.save)
        stamp = datetime.datetime.now().strftime("%Y%m%d-%H%M%S")
        kept = push(Device(args.device), save, "froddom-saves-android-before-%s.json" % stamp)
        print("On the device now: %s and %s in the stash. The game was stopped: open it again." % (count(len(save.names()), "hero", "heroes"), count(len(save.stash), "item")))
        if kept:
            print("What was there before is in %s." % kept)


def main(argv=None):
    args = parser().parse_args(argv)
    try:
        run(args)
    except SaveError as e:
        print("save_tool: %s" % e, file=sys.stderr)
        return 1
    except KeyboardInterrupt:
        return 130
    except BrokenPipeError:
        os.dup2(os.open(os.devnull, os.O_WRONLY), 1)
    return 0


if __name__ == "__main__":
    sys.exit(main())
