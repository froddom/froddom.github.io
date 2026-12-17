/*
 * Froddom — Web Edition. A self-contained HTML5 port of the Android ARPG's core loop:
 * four heroes, Oakhaven Watch, five regions with their bosses, loot, crafting, Rifts and saves.
 * No build step, no dependencies: open index.html through any static web server.
 * Rules mirror app/src/main/kotlin/com/example/froddom/{domain,engine} (numbers noted where ported).
 */
'use strict';
(() => {
// ============================================================================================
// 1. Utilities
// ============================================================================================
const TAU = Math.PI * 2;
const clamp = (v, a, b) => (v < a ? a : v > b ? b : v);
const lerp = (a, b, t) => a + (b - a) * t;
const hyp = Math.hypot;
function mulberry(seed) {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const R = Math.random;
const ri = (a, b, r = R) => a + Math.floor(r() * (b - a + 1));
const pick = (arr, r = R) => arr[Math.floor(r() * arr.length)];
const chance = (p) => R() < p;
function angDiff(a, b) { let d = (b - a) % TAU; if (d > Math.PI) d -= TAU; if (d < -Math.PI) d += TAU; return d; }
function distToSeg(px, py, ax, ay, bx, by) {
  const abx = bx - ax, aby = by - ay, l2 = abx * abx + aby * aby;
  const t = l2 === 0 ? 0 : clamp(((px - ax) * abx + (py - ay) * aby) / l2, 0, 1);
  return hyp(px - (ax + abx * t), py - (ay + aby * t));
}
function weighted(entries, r = R) {
  let total = 0; for (const e of entries) total += e[1];
  let x = r() * total;
  for (const e of entries) { x -= e[1]; if (x < 0) return e[0]; }
  return entries[entries.length - 1][0];
}
function hash32(a, b) { let h = Math.imul(a ^ 0x9e3779b9, 0x85ebca6b) ^ Math.imul(b + 0x7f4a7c15, 0xc2b2ae35); h ^= h >>> 13; h = Math.imul(h, 0x27d4eb2f); return (h ^ (h >>> 16)) >>> 0; }
const esc = (s) => String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const fmt = (n) => Math.round(n).toLocaleString('en-US');

// ============================================================================================
// 2. Game data (ported from domain/ and engine/)
// ============================================================================================
const STAT_KEYS = ['maxHp', 'maxMana', 'armour', 'flatDamage', 'damagePct', 'spellPowerPct', 'attackSpeedPct', 'castSpeedPct',
  'critChance', 'moveSpeedPct', 'lifeOnHit', 'blockChance', 'damageReductionPct', 'cooldownReductionPct', 'findPct',
  'holyDamagePct', 'shadowDamagePct', 'heavyHitPct', 'evasionPct'];
const STAT_TEXT = {
  maxHp: (v) => `+${v} Max Health`, maxMana: (v) => `+${v} Max Mana`, armour: (v) => `+${v} Armour`,
  flatDamage: (v) => `+${v} Damage`, damagePct: (v) => `+${v}% Damage`, spellPowerPct: (v) => `+${v}% Spell Power`,
  attackSpeedPct: (v) => `+${v}% Attack Speed`, castSpeedPct: (v) => `+${v}% Cast Speed`, critChance: (v) => `+${v}% Critical Chance`,
  moveSpeedPct: (v) => `+${v}% Move Speed`, lifeOnHit: (v) => `+${v} Life on Hit`, blockChance: (v) => `+${v}% Block Chance`,
  damageReductionPct: (v) => `${v}% Damage Reduction`, cooldownReductionPct: (v) => `${v}% Cooldown Reduction`,
  findPct: (v) => `+${v}% Gold & Shard Find`, holyDamagePct: (v) => `+${v}% Holy Damage`, shadowDamagePct: (v) => `+${v}% Shadow Damage`,
  heavyHitPct: (v) => `+${v}% Cleave & Heavy Hit Damage`, evasionPct: (v) => `+${v}% Evasion`,
};
function addStats(a, b, mul = 1) { for (const k in b) a[k] = (a[k] || 0) + b[k] * mul; return a; }
function statLines(s) { return STAT_KEYS.filter((k) => s[k]).map((k) => STAT_TEXT[k](Math.round(s[k]))); }

const AFFIX = {
  FLAT_DAMAGE: { min: 2, per: 1.0, stat: 'flatDamage', pre: 'Keen', suf: 'of Thorns', prefix: true },
  ATTACK_SPEED: { min: 4, per: 0.6, stat: 'attackSpeedPct', pre: 'Swift', suf: 'of the Hare' },
  CAST_SPEED: { min: 4, per: 0.6, stat: 'castSpeedPct', pre: 'Murmuring', suf: 'of Whispers' },
  MAX_HP: { min: 10, per: 4.0, stat: 'maxHp', pre: 'Hale', suf: 'of the Badger', prefix: true },
  MAX_MANA: { min: 8, per: 3.0, stat: 'maxMana', pre: 'Mystic', suf: 'of the Owl', prefix: true },
  ARMOUR: { min: 4, per: 2.0, stat: 'armour', pre: 'Barkskin', suf: 'of the Tortoise', prefix: true },
  CRIT_CHANCE: { min: 2, per: 0.4, stat: 'critChance', pre: 'Sharp', suf: 'of the Hawk' },
  MOVE_SPEED: { min: 3, per: 0.5, stat: 'moveSpeedPct', pre: 'Fleet', suf: 'of the Fox' },
  LIFE_ON_HIT: { min: 1, per: 0.35, stat: 'lifeOnHit', pre: 'Leeching', suf: 'of the Tick', prefix: true },
  SKILL_DAMAGE: { min: 3, per: 0.35, stat: 'damagePct', unique: true, prefix: true },
  DAMAGE_REDUCTION: { min: 2, per: 0.25, stat: 'damageReductionPct', unique: true, prefix: true },
  COOLDOWN_REDUCTION: { min: 3, per: 0.3, stat: 'cooldownReductionPct', unique: true },
  TREASURE_FIND: { min: 8, per: 1.2, stat: 'findPct', unique: true },
};
const ROLLABLE = Object.keys(AFFIX).filter((k) => !AFFIX[k].unique);
const AFFIX_SCALE = 0.62;
function coreScale(t, lvl) { // Session 10: flat damage / HP −30% up to iLvl 12, fading out by 24
  if (t !== 'FLAT_DAMAGE' && t !== 'MAX_HP') return 1;
  if (lvl <= 12) return 0.7;
  if (lvl >= 24) return 1;
  return lerp(0.7, 1, (lvl - 12) / 12);
}
const affixMid = (t, lvl) => (AFFIX[t].min + AFFIX[t].per * lvl) * AFFIX_SCALE * coreScale(t, lvl);
function affixRange(t, lvl, rarity) {
  const mid = affixMid(t, lvl);
  let lo = mid * 0.75, hi = mid * 1.25;
  if (rarity === 'SET') { lo = mid * 1.2 * 0.9; hi = mid * 1.2 * 1.1; }
  if (rarity === 'RELIC') { lo = mid * 0.75 * 1.5; hi = mid * 1.25 * 1.5; }
  if (rarity === 'PARODY') { lo = mid * 0.75 * 1.875; hi = mid * 1.25 * 1.875; }
  const a = Math.max(1, Math.round(lo));
  return [a, Math.max(a, Math.round(hi))];
}
const rollAffix = (t, lvl, rarity) => { const [a, b] = affixRange(t, lvl, rarity); return ri(a, b); };

const RARITY = {
  NORMAL: { name: 'Normal', color: '#e8e2d0', min: 0, max: 0, val: 1, cap: 0, bump: 0 },
  MAGIC: { name: 'Magic', color: '#6fa8ff', min: 1, max: 2, val: 3, cap: 2, bump: 0 },
  RARE: { name: 'Rare', color: '#ffe04a', min: 3, max: 4, val: 7, cap: 5, bump: 1 },
  RELIC: { name: 'Relic', color: '#ff8c1a', min: 5, max: 5, val: 15, cap: 5, bump: 2 },
  SET: { name: 'Set', color: '#4cdb5a', min: 3, max: 3, val: 12, cap: 3, bump: 1 },
};
const RARITY_ORDER = ['NORMAL', 'MAGIC', 'RARE', 'RELIC', 'SET'];
const SLOTS = ['MAIN_HAND', 'OFF_HAND', 'HEAD', 'CHEST', 'BOOTS', 'RING', 'AMULET'];
const SLOT_NAME = { MAIN_HAND: 'Main Hand', OFF_HAND: 'Off Hand', HEAD: 'Head', CHEST: 'Chest', BOOTS: 'Boots', RING: 'Ring', AMULET: 'Amulet' };
const SLOT_ICON = { MAIN_HAND: '🗡', OFF_HAND: '🛡', HEAD: '🎩', CHEST: '🥋', BOOTS: '🥾', RING: '💍', AMULET: '📿' };
const T2 = 6, T3 = 11, SIG = 4;
// [name, slot, tier, minLevel, implicit(iLvl), icon, classes]
const BASES = [
  ['Oak Cudgel', 'MAIN_HAND', 1, 1, (i) => ({ flatDamage: 3 + i }), '🏏'],
  ['Thorn Sword', 'MAIN_HAND', 1, 1, (i) => ({ flatDamage: 2 + i, attackSpeedPct: 5 }), '🗡'],
  ['Willow Wand', 'MAIN_HAND', 1, 1, (i) => ({ flatDamage: 2 + i, castSpeedPct: 5 }), '🪄'],
  ['Ironbark Mace', 'MAIN_HAND', 2, T2, (i) => ({ flatDamage: 6 + i + (i >> 1) }), '🔨'],
  ['Briar Rapier', 'MAIN_HAND', 2, T2, (i) => ({ flatDamage: 4 + i, attackSpeedPct: 10 }), '🗡'],
  ['Hazel Wand', 'MAIN_HAND', 2, T2, (i) => ({ flatDamage: 3 + i, castSpeedPct: 10, spellPowerPct: 5 }), '🪄'],
  ['Heartwood Maul', 'MAIN_HAND', 3, T3, (i) => ({ flatDamage: 10 + 2 * i }), '🔨'],
  ['Moonsteel Sabre', 'MAIN_HAND', 3, T3, (i) => ({ flatDamage: 6 + i + (i >> 1), attackSpeedPct: 15 }), '⚔'],
  ['Elderwood Wand', 'MAIN_HAND', 3, T3, (i) => ({ flatDamage: 4 + i, castSpeedPct: 15, spellPowerPct: 12 }), '🪄'],
  ['Acorn Buckler', 'OFF_HAND', 1, 1, (i) => ({ armour: 6 + 2 * i, blockChance: 5 }), '🛡'],
  ['Toadstool Tome', 'OFF_HAND', 1, 1, (i) => ({ maxMana: 10 + 3 * i }), '📕'],
  ['Oak Kite Shield', 'OFF_HAND', 2, T2, (i) => ({ armour: 10 + 3 * i, blockChance: 10 }), '🛡'],
  ['Mushroom Grimoire', 'OFF_HAND', 2, T2, (i) => ({ maxMana: 15 + 4 * i, spellPowerPct: 8 }), '📗'],
  ['Tower of Bark', 'OFF_HAND', 3, T3, (i) => ({ armour: 16 + 4 * i, blockChance: 15 }), '🛡'],
  ['Starbound Codex', 'OFF_HAND', 3, T3, (i) => ({ maxMana: 20 + 5 * i, spellPowerPct: 15 }), '📘'],
  ['Quilted Gambeson', 'CHEST', 1, 1, (i) => ({ armour: 8 + 2 * i, maxHp: 5 + i }), '🥋'],
  ['Rabbit-Hide Robe', 'CHEST', 1, 1, (i) => ({ maxMana: 12 + 2 * i, armour: 3 + i }), '👘'],
  ['Chainmoss Hauberk', 'CHEST', 2, T2, (i) => ({ armour: 14 + 3 * i, maxHp: 10 + 2 * i }), '🥋'],
  ['Owlfeather Robe', 'CHEST', 2, T2, (i) => ({ maxMana: 20 + 3 * i, armour: 5 + i, castSpeedPct: 5 }), '👘'],
  ['Ironbark Plate', 'CHEST', 3, T3, (i) => ({ armour: 22 + 4 * i, maxHp: 20 + 3 * i }), '🥋'],
  ['Midnight Vestments', 'CHEST', 3, T3, (i) => ({ maxMana: 30 + 4 * i, armour: 8 + i, spellPowerPct: 10 }), '👘'],
  ['Hobnail Boots', 'BOOTS', 1, 1, (i) => ({ armour: 3 + i, moveSpeedPct: 4 }), '🥾'],
  ['Mossy Sandals', 'BOOTS', 1, 1, () => ({ moveSpeedPct: 8 }), '👡'],
  ['Hare-Hide Boots', 'BOOTS', 2, T2, (i) => ({ moveSpeedPct: 12, armour: 2 + (i >> 1) }), '🥾'],
  ['Bramble Greaves', 'BOOTS', 2, T2, (i) => ({ armour: 8 + 2 * i, moveSpeedPct: 6 }), '🥾'],
  ['Windrunner Boots', 'BOOTS', 3, T3, (i) => ({ moveSpeedPct: 16, armour: 4 + (i >> 1) }), '🥾'],
  ['Ironroot Sabatons', 'BOOTS', 3, T3, (i) => ({ armour: 14 + 3 * i, moveSpeedPct: 8 }), '🥾'],
  ['Copper Band', 'RING', 1, 1, (i) => ({ maxHp: 5 + i }), '💍'],
  ['Hazelnut Ring', 'RING', 1, 1, (i) => ({ maxMana: 5 + i }), '💍'],
  ['Silver Acorn Ring', 'RING', 2, T2, (i) => ({ critChance: 4, maxHp: 5 + i }), '💍'],
  ['Amber Ring', 'RING', 2, T2, (i) => ({ lifeOnHit: 2, maxMana: 5 + i }), '💍'],
  ['Moonstone Ring', 'RING', 3, T3, () => ({ critChance: 6, castSpeedPct: 6 }), '💍'],
  ['Gold Signet', 'RING', 3, T3, (i) => ({ damagePct: 10, maxHp: 10 + i }), '💍'],
  ['Bone Charm', 'AMULET', 1, 1, () => ({ critChance: 2 }), '📿'],
  ['Acorn Locket', 'AMULET', 1, 1, () => ({ spellPowerPct: 5 }), '📿'],
  ['Amber Talisman', 'AMULET', 2, T2, () => ({ damagePct: 8 }), '📿'],
  ['Owl Pendant', 'AMULET', 2, T2, () => ({ spellPowerPct: 12 }), '📿'],
  ['Heartwood Torc', 'AMULET', 3, T3, (i) => ({ damagePct: 15, maxHp: 15 + i }), '📿'],
  ['Starlight Pendant', 'AMULET', 3, T3, () => ({ spellPowerPct: 20, critChance: 3 }), '📿'],
  ['Wool Hood', 'HEAD', 1, 1, (i) => ({ maxHp: 4 + i, maxMana: 4 + i }), '🧢'],
  ['Acorn Cap Helm', 'HEAD', 1, 1, (i) => ({ armour: 4 + 2 * i }), '⛑'],
  ['Iron Pot Helm', 'HEAD', 2, T2, (i) => ({ armour: 8 + 3 * i, maxHp: 5 + i }), '⛑'],
  ['Owl-Feather Cowl', 'HEAD', 2, T2, (i) => ({ maxMana: 10 + 2 * i, castSpeedPct: 6 }), '🧢'],
  ['Ironbark Helm', 'HEAD', 3, T3, (i) => ({ armour: 14 + 4 * i, maxHp: 10 + 2 * i }), '⛑'],
  ['Starweave Circlet', 'HEAD', 3, T3, (i) => ({ maxMana: 20 + 3 * i, spellPowerPct: 12, critChance: 3 }), '👑'],
  // Session 14 signature bases
  ['Sun-Scepter', 'MAIN_HAND', 2, SIG, (i) => ({ flatDamage: 4 + i + ((i / 3) | 0), damagePct: 4 + (i >> 2), holyDamagePct: 10 + (i >> 1) }), '🔱', ['PALADIN']],
  ['Bramble-Staff', 'MAIN_HAND', 2, SIG, (i) => ({ flatDamage: 3 + i + (i >> 2), spellPowerPct: 5 + ((i / 3) | 0), shadowDamagePct: 10 + (i >> 1) }), '🦯', ['WARLOCK']],
  ['Oak-Maul', 'MAIN_HAND', 2, SIG, (i) => ({ flatDamage: 6 + i + (i >> 1), heavyHitPct: 12 + (i >> 1) }), '🔨', ['GUARDIAN']],
  ['Fang-Dirk', 'MAIN_HAND', 2, SIG, (i) => ({ flatDamage: 2 + i + (i >> 2), attackSpeedPct: 8 + (i >> 2), critChance: 3 + ((i / 6) | 0) }), '🔪', ['WEASEL']],
  ['Full Visor', 'HEAD', 2, SIG, (i) => ({ armour: 12 + 4 * i + (i >> 1) }), '⛑', ['PALADIN', 'GUARDIAN']],
  ['Runed Circlet', 'HEAD', 2, SIG, (i) => ({ maxHp: 8 + 2 * i, cooldownReductionPct: 3 + ((i / 6) | 0) }), '👑', ['PALADIN', 'WARLOCK']],
  ['Shadow Hood', 'HEAD', 2, SIG, (i) => ({ moveSpeedPct: 4 + (i >> 3), evasionPct: 4 + ((i / 5) | 0) }), '🥷', ['WARLOCK', 'WEASEL']],
].map(([name, slot, tier, minLevel, implicit, icon, classes]) => ({ name, slot, tier, minLevel, implicit, icon, classes: classes || null }));
const BASE_BY_NAME = Object.fromEntries(BASES.map((b) => [b.name, b]));

const PARODY = [
  { name: 'The Stone of Gordon', slot: 'RING', base: 'Gold Signet', affixes: ['SKILL_DAMAGE', 'CRIT_CHANCE', 'TREASURE_FIND', 'MAX_MANA'],
    flavor: '"Not to be confused with a far more famous ring. Gordon was a toad, and he was very proud of this pebble."' },
  { name: "Harlequin's Nightcap", slot: 'HEAD', base: 'Wool Hood', affixes: ['DAMAGE_REDUCTION', 'MAX_HP', 'COOLDOWN_REDUCTION', 'MAX_MANA'],
    flavor: '"Shakes off the blows, the bad dreams and the cooldowns. The bobble jingles only for heroes."' },
  { name: 'Wind-Up Burrito', slot: 'OFF_HAND', base: 'Toadstool Tome', affixes: ['ATTACK_SPEED', 'CAST_SPEED', 'FLAT_DAMAGE'],
    flavor: '"Wind it twice, aim it at the problem. Do not eat the burrito."' },
  { name: 'String of Whiskers', slot: 'AMULET', base: 'Bone Charm', affixes: ['LIFE_ON_HIT', 'DAMAGE_REDUCTION', 'ARMOUR'],
    flavor: '"Every whisker a trophy, every trophy a tickle. The original owners would like them back."' },
];
const RELIC_NAMES = {
  MAIN_HAND: ["Grimfang's Last Tooth", 'The Vesper Bell-Hammer', 'Sunrise on the Anvil', "Hollowbone's Crook"],
  OFF_HAND: ['The Drowned Psalter', 'Aegis of the Old Oak', 'Copper Heart Bulwark'],
  HEAD: ['Crown of Nettles', "The Sexton's Lantern-Helm", 'Brass Thinking-Cap'],
  CHEST: ['Mantle of the Hollow Choir', 'The Root-Den Hide', 'Ironwhisker Apron'],
  BOOTS: ["Hare-King's Stride", 'Slagwalkers', 'Pilgrim of the Highroad'],
  RING: ['Band of the Thousand Acorns', "Vane's Broken Seal"],
  AMULET: ['Heart of the Hollow King', 'The Abbey Reliquary', 'Ember of the Coppermill'],
};
const SETS = [
  { id: 'MARMALADE', name: "Lord Marmalade's Sunday Best", cls: 'PALADIN', minLevel: 1, pieces: [
    ['Tea-Stained Tabard', 'CHEST', 'Quilted Gambeson', ['MAX_HP', 'ARMOUR', 'LIFE_ON_HIT']],
    ['Tin-Lid Buckler', 'OFF_HAND', 'Acorn Buckler', ['ARMOUR', 'MAX_HP', 'CRIT_CHANCE']],
    ['Butter-Knife of Justice', 'MAIN_HAND', 'Thorn Sword', ['FLAT_DAMAGE', 'ATTACK_SPEED', 'CRIT_CHANCE']],
    ['Velvet Slippers', 'BOOTS', 'Mossy Sandals', ['MOVE_SPEED', 'MAX_HP', 'ARMOUR']]],
    bonuses: [[2, { damagePct: 10, maxHp: 30 }], [4, { attackSpeedPct: 15, holyDamagePct: 25, lifeOnHit: 4 }]] },
  { id: 'NIGHTWEAR', name: "Burrow-Master's Nightwear", cls: 'WARLOCK', minLevel: 1, pieces: [
    ['Moth-Eaten Nightcap', 'HEAD', 'Wool Hood', ['MAX_MANA', 'CAST_SPEED', 'MAX_HP']],
    ['Abyssal Trowel', 'MAIN_HAND', 'Willow Wand', ['FLAT_DAMAGE', 'CAST_SPEED', 'CRIT_CHANCE']],
    ['Candle-Wax Robe', 'CHEST', 'Rabbit-Hide Robe', ['MAX_MANA', 'MAX_HP', 'ARMOUR']],
    ['Slipper-Claws', 'BOOTS', 'Hobnail Boots', ['MOVE_SPEED', 'CAST_SPEED', 'LIFE_ON_HIT']]],
    bonuses: [[2, { spellPowerPct: 15, maxMana: 30 }], [4, { castSpeedPct: 15, shadowDamagePct: 25, maxHp: 40 }]] },
  { id: 'PATCHWORK', name: "Bearium's Patchwork Regalia", cls: 'GUARDIAN', minLevel: 1, pieces: [
    ['Spare Button Band', 'RING', 'Copper Band', ['MAX_HP', 'LIFE_ON_HIT', 'ARMOUR']],
    ['Stuffing-Packed Bracers', 'OFF_HAND', 'Acorn Buckler', ['ARMOUR', 'MAX_HP', 'ATTACK_SPEED']],
    ['Woollen Great-Scarf', 'AMULET', 'Bone Charm', ['MAX_HP', 'MOVE_SPEED', 'CRIT_CHANCE']],
    ['Thimble-Studded Mitts', 'MAIN_HAND', 'Oak Cudgel', ['FLAT_DAMAGE', 'ATTACK_SPEED', 'LIFE_ON_HIT']]],
    bonuses: [[2, { armour: 40, maxHp: 40 }], [4, { heavyHitPct: 30, damageReductionPct: 8 }]] },
  { id: 'WHISPER', name: "Night-Weasel's Whisper", cls: 'WEASEL', minLevel: 15, pieces: [
    ["Night-Weasel's Hood", 'HEAD', 'Shadow Hood', ['CRIT_CHANCE', 'MAX_HP', 'ATTACK_SPEED']],
    ["Night-Weasel's Jerkin", 'CHEST', 'Chainmoss Hauberk', ['MAX_HP', 'ARMOUR', 'LIFE_ON_HIT']],
    ["Night-Weasel's Pawboots", 'BOOTS', 'Hare-Hide Boots', ['MOVE_SPEED', 'CRIT_CHANCE', 'FLAT_DAMAGE']]],
    bonuses: [[2, { evasionPct: 8, critChance: 6 }], [3, { attackSpeedPct: 15, damagePct: 25, moveSpeedPct: 8 }]] },
];
const SET_OF_PIECE = {};
for (const s of SETS) for (const p of s.pieces) SET_OF_PIECE[p[0]] = s;

const ORBS = {
  TRANSMUTE: { name: 'Acorn of Transmutation', plural: 'Acorns of Transmutation', icon: '🌰', w: 48, price: 3, heavy: false, desc: 'Normal → Magic' },
  ALTER: { name: 'Bramble of Alteration', plural: 'Brambles of Alteration', icon: '🌿', w: 38, price: 4, heavy: false, desc: 'Reroll a Magic item' },
  REGAL: { name: 'Oak-Gall of Regal', plural: 'Oak-Galls of Regal', icon: '🌰', w: 9, price: 12, heavy: true, desc: 'Magic → Rare, keeping its affixes (+1)' },
  CHAOS: { name: 'Thistle of Chaos', plural: 'Thistles of Chaos', icon: '🌸', w: 4, price: 20, heavy: true, desc: 'Reroll every affix of a Rare' },
  EXALT: { name: 'Starlight Exalt', plural: 'Starlight Exalts', icon: '✨', w: 1, price: 60, heavy: true, desc: 'Add one affix to a Rare (up to 5)' },
  MOONSTONE: { name: 'Moonstone of Refinement', plural: 'Moonstones of Refinement', icon: '🌙', w: 3, price: 30, heavy: true, desc: 'Reroll every affix value within its [min–max]; works on Relics & Sets' },
};
ORBS.REGAL.icon = '🍂';
const ORB_KEYS = Object.keys(ORBS);
const randomOrb = () => weighted(ORB_KEYS.map((k) => [k, ORBS[k].w]));
const RIFT_CHAMPION_ORB = [['TRANSMUTE', 32], ['ALTER', 30], ['REGAL', 28], ['CHAOS', 6], ['MOONSTONE', 3], ['EXALT', 1]];
const BOOSTED_ORB = [['ALTER', 20], ['REGAL', 25], ['CHAOS', 25], ['MOONSTONE', 18], ['EXALT', 12]];

// ---------------- Heroes and skills ----------------
const CLASSES = {
  PALADIN: { name: 'Ginger Cat Paladin', title: 'Paladin', def: 'Sir Marmalade', sprite: 'cat_paladin', h: 1.45,
    blurb: 'Agile holy duelist: a fast three-strike slash combo, a lance of judgment and consecrated sanctuary ground.',
    base: { maxHp: 140, maxMana: 60, armour: 18, critChance: 5 }, hpL: 14, mpL: 4, arL: 2, dmg: 9, move: 4.6,
    skills: ['SUNBEAM_SLASH', 'JUDGMENT_LANCE', 'SANCTUARY_WARD', 'PAW_STEP_DASH'], regen: 1 },
  WARLOCK: { name: 'Mole Warlock', title: 'Warlock', def: 'Pip', sprite: 'mole_warlock', h: 1.45, caster: true,
    blurb: 'Fragile tunneller of the deep dark: piercing void bolts, hexes and life-draining novas.',
    base: { maxHp: 63, maxMana: 78, armour: 6, spellPowerPct: 10, critChance: 5 }, hpL: 6, mpL: 7, arL: 1, dmg: 10, move: 4.2,
    skills: ['VOID_BOLT', 'BRAMBLE_HEX', 'SOUL_SIPHON', 'BURROW_BLINK'], regen: 0.6 },
  GUARDIAN: { name: 'Teddy Bear Guardian', title: 'Guardian', def: 'Bearium', sprite: 'teddy_guardian', h: 1.5, rage: true,
    blurb: 'Stuffing-Rage juggernaut: heavy paw-smashes and blows taken build Rage for a raging cyclone and a thorny roar.',
    base: { maxHp: 165, maxMana: 0, armour: 14, critChance: 4 }, hpL: 16, mpL: 0, arL: 2, dmg: 8, move: 4.3,
    skills: ['HEAVY_PAW_SMASH', 'FLUFF_CYCLONE', 'STUFFING_ROAR', 'BELLY_FLOP_LEAP'], regen: 0 },
  WEASEL: { name: 'Weasel Skirmisher', title: 'Skirmisher', def: 'Whisper', sprite: 'weasel_skirmisher', h: 1.4, frames4: true,
    blurb: 'Evasive twin-dirk duelist in a plum hood: rapid crits, stacking Venom, briar-knife fans and a cloak of woodland smoke.',
    base: { maxHp: 110, maxMana: 50, armour: 9, critChance: 17, attackSpeedPct: 22, evasionPct: 12 }, hpL: 11, mpL: 4, arL: 1, dmg: 8, move: 4.6 * 1.08,
    skills: ['VIPER_SLASH', 'FAN_OF_THORNS', 'SMOKE_AND_CLOAK', 'SHADOW_STEP_LUNGE'], regen: 1 },
};
const CLASS_KEYS = Object.keys(CLASSES);
const SKILLS = {
  SUNBEAM_SLASH: { name: 'Sunbeam Slash', icon: '⚔', cd: 0.42, cost: 0, desc: 'Fast 3-hit combo; every 3rd strike looses a piercing golden crescent.' },
  JUDGMENT_LANCE: { name: 'Judgment Lance', icon: '✷', cd: 4, cost: 18, desc: 'A piercing beam of holy light that lances every foe in a line.' },
  SANCTUARY_WARD: { name: 'Sanctuary Ward', icon: '✙', cd: 12, cost: 28, desc: '6 s consecrated ground: pulses holy damage, heals you inside and smites whoever strikes you.' },
  PAW_STEP_DASH: { name: 'Paw-Step Dash', icon: '»', cd: 2.5, cost: 0, desc: 'Nimble dash through foes; untouchable while moving.' },
  VOID_BOLT: { name: 'Void Bolt', icon: '✦', cd: 0.6, cost: 0, desc: 'Piercing bolt of void that passes through every foe in line.' },
  BRAMBLE_HEX: { name: 'Bramble Hex', icon: '❋', cd: 4, cost: 22, desc: 'Thorny rune: slows foes 50% and deals damage over 4 s.' },
  SOUL_SIPHON: { name: 'Soul Siphon', icon: '◎', cd: 8, cost: 36, desc: 'Draining nova; heals for 35% of the damage dealt.' },
  BURROW_BLINK: { name: 'Burrow Blink', icon: '↯', cd: 3.5, cost: 0, desc: 'Tunnel underground and pop up further ahead.' },
  HEAVY_PAW_SMASH: { name: 'Heavy Paw-Smash', icon: '◉', cd: 0.65, cost: 0, desc: 'Heavy frontal cleave that knocks foes back; every foe hit builds Stuffing Rage.' },
  FLUFF_CYCLONE: { name: 'Fluff Cyclone', icon: '🌀', cd: 6, cost: 0, rage: 30, desc: 'Spends all your Rage (30+) on a 3 s steerable whirlwind: the more Rage, the harder it hits.' },
  STUFFING_ROAR: { name: 'Stuffing Roar', icon: '❂', cd: 12, cost: 0, desc: 'Drags nearby foes in, stitches on a thick Patchwork shield and bristles with Thorns for 6 s.' },
  BELLY_FLOP_LEAP: { name: 'Belly-Flop Leap', icon: '⤼', cd: 4, cost: 0, desc: 'Untouchable leap over foes that lands with a stunning belly-flop.' },
  VIPER_SLASH: { name: 'Viper Slash', icon: '⚚', cd: 0.4, cost: 0, desc: 'Rapid twin-dirk strikes: crits bite harder, and each strike may leave stacking Venom.' },
  FAN_OF_THORNS: { name: 'Fan of Thorns', icon: '⁂', cd: 6, cost: 14, desc: 'A cone of 5 poisoned briar-knives: each applies Venom and slows 30%.' },
  SMOKE_AND_CLOAK: { name: 'Smoke & Cloak', icon: '☁', cd: 11, cost: 20, desc: 'Smoke cloud slows nearby foes; +35% Evasion for 3 s and your next hit is a sure Critical Strike.' },
  SHADOW_STEP_LUNGE: { name: 'Shadow-Step Lunge', icon: '➶', cd: 4.5, cost: 0, desc: 'Untouchable dash that slashes every foe in its line, then +25% Evasion for 2 s.' },
};
const NAME_PARTS = {
  PALADIN: [['Sir ', 'Dame ', 'Lord ', 'Lady '], ['Marmalade', 'Tangerine', 'Butterscotch', 'Saffron', 'Ginger', 'Pumpkin', 'Cinnamon']],
  WARLOCK: [['', 'Old ', 'Grim '], ['Pip', 'Burrowick', 'Molesworth', 'Digby', 'Velvet', 'Tunnelby', 'Nightsoil']],
  GUARDIAN: [['', 'Big ', 'Sir '], ['Bearium', 'Bramblepaw', 'Honeyhide', 'Buttons', 'Fuzzwick', 'Tumble', 'Barnaby']],
  WEASEL: [['', 'Quick ', 'Silent '], ['Whisper', 'Slink', 'Nettle', 'Flick', 'Sable', 'Rue', 'Wisp']],
};
const randomName = (cls) => pick(NAME_PARTS[cls][0]) + pick(NAME_PARTS[cls][1]);

// ---------------- Creatures (engine/Entities.kt EnemyType) ----------------
// [name, hp, dmg, speed, radius, aggro, attackRange, attackCd, windup, xp, loot, level, zone, opts]
const ENEMY = {};
function E(key, name, hp, dmg, speed, radius, aggro, range, cd, windup, xp, loot, level, zone, o = {}) {
  ENEMY[key] = { key, name, hp, dmg, speed, radius, aggro, range, cd, windup, xp, loot, level, zone, ranged: !!o.ranged, boss: !!o.boss,
    armour: o.armour || 0, art: o.art || key, warden: o.warden || null, mini: !!o.mini, h: o.h || 1.2, color: o.color || '#6a5a3a' };
}
E('BRIAR_RAT', 'Briar Thornrat', 34, 5, 3.4, 0.36, 6.5, 0.95, 1.1, 0.3, 12, 0.2, 2, 'briar', { h: 0.78 });
E('BRIAR_TOAD', 'Briar Spittoad', 26, 7, 2.2, 0.42, 8.5, 6.0, 2.1, 0.5, 15, 0.25, 3, 'briar', { ranged: true, h: 0.9, color: '#5f8a3a' });
E('BRIAR_BOAR', 'Briar Bristleboar', 100, 15, 2.1, 0.62, 5.5, 1.35, 2.4, 0.75, 32, 0.45, 4, 'briar', { h: 1.2 });
E('GRIMFANG', 'Grimfang the Blighted Stoat', 700, 11, 2.7, 0.8, 9, 1.5, 1.3, 0.4, 200, 1, 6, 'briar', { boss: true, h: 2.0 });
E('THORNHIDE_WARDEN', 'Old Thornhide, Warden of the Fen', 160, 16, 2.4, 0.78, 6.5, 1.45, 2.1, 0.7, 140, 1, 5, 'briar', { warden: 'briar', art: 'BRIAR_BOAR', h: 1.45 });
E('FEN_LURKER', 'Fen Lurker', 72, 10, 3.5, 0.38, 6.5, 0.95, 1.1, 0.3, 40, 0.22, 5, 'causeway', { art: 'BRIAR_RAT', h: 0.85 });
E('BOG_SPITTER', 'Bog Spitter', 56, 13, 2.3, 0.44, 8.5, 6.0, 2.0, 0.5, 44, 0.25, 5, 'causeway', { ranged: true, art: 'BRIAR_TOAD', h: 0.95, color: '#4a7a6a' });
E('RUIN_TUSKER', 'Ruin Tusker', 190, 21, 2.2, 0.64, 5.5, 1.35, 2.3, 0.75, 78, 0.45, 6, 'causeway', { armour: 10, art: 'BRIAR_BOAR', h: 1.25 });
E('GATEKEEPER_VESPER', 'Gatekeeper Vesper', 250, 16, 2.9, 0.6, 8, 1.2, 1.2, 0.45, 150, 1, 6, 'causeway', { armour: 20, art: 'ABBEY_RAT_KNIGHT', mini: true, h: 1.5 });
E('ABBEY_RAT_KNIGHT', 'Abbey Rat-Knight', 250, 22, 3.1, 0.45, 7, 1.1, 1.25, 0.4, 70, 0.3, 7, 'abbey', { armour: 40, h: 1.25 });
E('CANDLE_WRAITH', 'Candle-Wraith', 170, 25, 2.5, 0.42, 9, 6.5, 2.0, 0.55, 80, 0.3, 9, 'abbey', { ranged: true, armour: 12, h: 1.45 });
E('STONE_GARGOYLE', 'Stone Gargoyle', 500, 40, 1.9, 0.65, 5, 1.5, 2.6, 0.8, 130, 0.5, 11, 'abbey', { armour: 90, h: 1.55 });
E('ABBOT_HOLLOWBONE', 'Abbot Hollowbone', 3600, 27, 2.5, 0.85, 10, 1.6, 1.4, 0.45, 1100, 1, 13, 'abbey', { boss: true, armour: 60, h: 2.3 });
E('GRAVEKNELL_WARDEN', 'Sexton Graveknell, Warden of the Cloister', 300, 26, 3.0, 0.55, 7.5, 1.2, 1.25, 0.4, 420, 1, 11, 'abbey', { armour: 70, warden: 'abbey', art: 'ABBEY_RAT_KNIGHT', h: 1.5 });
E('CLOCKWORK_SAPPER', 'Clockwork Rat-Sapper', 320, 28, 3.7, 0.4, 7.5, 1.0, 1.15, 0.35, 160, 0.3, 11, 'foundry', { armour: 70, h: 1.1 });
E('CINDER_ELEMENTAL', 'Furnace Cinder-Elemental', 260, 34, 2.4, 0.46, 9.5, 6.8, 2.0, 0.5, 180, 0.3, 13, 'foundry', { ranged: true, armour: 25, h: 1.55 });
E('BRASS_AUTOMATON', 'Brass Automaton', 760, 50, 1.8, 0.7, 5.5, 1.6, 2.6, 0.8, 280, 0.5, 15, 'foundry', { armour: 170, h: 1.6, color: '#b8862e' });
E('FOREMAN_IRONWHISKER', 'Foreman Ironwhisker', 5880, 36, 2.6, 0.9, 10, 1.6, 1.3, 0.45, 2600, 1, 16, 'foundry', { boss: true, armour: 120, h: 2.5 });
E('COGSWORTH_WARDEN', 'Overseer Cogsworth, Warden of the Vault', 380, 32, 3.4, 0.5, 7.5, 1.05, 1.15, 0.35, 700, 1, 15, 'foundry', { armour: 110, warden: 'foundry', art: 'CLOCKWORK_SAPPER', h: 1.35 });
E('HEDGE_KNIGHT', 'Blighted Hedge-Knight', 640, 46, 3.0, 0.5, 7.5, 1.2, 1.3, 0.4, 320, 0.3, 15, 'highroad', { armour: 150, h: 1.5, color: '#4c6b34' });
E('OWL_MAGUS', 'Cursed Owl-Magus', 450, 52, 2.6, 0.46, 10, 7.0, 2.0, 0.5, 350, 0.35, 17, 'highroad', { ranged: true, armour: 35, h: 1.4, color: '#7a5a3a' });
E('DREAD_BADGER', 'Dread Badger', 1150, 66, 2.3, 0.72, 6, 1.5, 2.4, 0.75, 480, 0.5, 19, 'highroad', { armour: 220, h: 1.35, color: '#2a2a2a' });
E('INQUISITOR_VANE', 'High Inquisitor Vane', 9975, 48, 2.7, 0.85, 10, 1.7, 1.3, 0.45, 5500, 1, 21, 'highroad', { boss: true, armour: 160, h: 2.5 });
E('BRIARMAW_WARDEN', 'Castellan Briarmaw, Warden of the Keep', 700, 54, 3.0, 0.62, 7.5, 1.3, 1.3, 0.4, 1300, 1, 20, 'highroad', { armour: 200, warden: 'highroad', art: 'HEDGE_KNIGHT', h: 1.7, color: '#4c6b34' });
E('VANE_SHADOW', 'Shadow of Vane', 700, 30, 2.6, 0.8, 14, 7.0, 2.2, 0.5, 300, 0, 19, 'highroad', { ranged: true, armour: 60, art: 'INQUISITOR_VANE', h: 2.3 });

const SPRITE_OF = { BRIAR_RAT: 'thornrat', BRIAR_BOAR: 'bristleboar', GRIMFANG: 'grimfang', ABBEY_RAT_KNIGHT: 'rat_knight', CANDLE_WRAITH: 'candle_wraith',
  STONE_GARGOYLE: 'stone_gargoyle', ABBOT_HOLLOWBONE: 'abbot_hollowbone', CLOCKWORK_SAPPER: 'rat_sapper', CINDER_ELEMENTAL: 'cinder_elemental',
  FOREMAN_IRONWHISKER: 'foreman_ironwhisker', INQUISITOR_VANE: 'inquisitor_vane' };

// ---------------- Regions, Acts and quests ----------------
const REGIONS = {
  briar: { name: 'Briar Hollow', act: 'Act I', actName: 'Shadows in the Briar', levels: [2, 6], theme: 'briar', seed: 1101,
    creatures: ['BRIAR_RAT', 'BRIAR_TOAD', 'BRIAR_BOAR'], boss: 'GRIMFANG', warden: 'THORNHIDE_WARDEN', kills: 10,
    intro: 'Something blighted gnaws at the roots of the Hollow. Elder Aldous fears the stoat has returned.' },
  causeway: { name: 'The Abbey Causeway', act: 'Act I½', actName: 'The Drowned Road', levels: [5, 6], theme: 'causeway', seed: 2202,
    creatures: ['FEN_LURKER', 'BOG_SPITTER', 'RUIN_TUSKER'], boss: 'GATEKEEPER_VESPER', warden: null, kills: 10,
    intro: 'The old pilgrim bridges sink into the fen. Gatekeeper Vesper bars the postern of the Abbey.' },
  abbey: { name: 'Sunken Abbey Crypts', act: 'Act II', actName: 'Whispers Beneath the Nave', levels: [7, 13], theme: 'abbey', seed: 3303,
    creatures: ['ABBEY_RAT_KNIGHT', 'CANDLE_WRAITH', 'STONE_GARGOYLE'], boss: 'ABBOT_HOLLOWBONE', warden: 'GRAVEKNELL_WARDEN', kills: 12,
    intro: 'Candles burn in the drowned nave, and the Abbot sings to bones that answer.' },
  foundry: { name: 'The Coppermill Foundry', act: 'Act III', actName: 'Smoke Over the Coppermill', levels: [11, 16], theme: 'foundry', seed: 4404,
    creatures: ['CLOCKWORK_SAPPER', 'CINDER_ELEMENTAL', 'BRASS_AUTOMATON'], boss: 'FOREMAN_IRONWHISKER', warden: 'COGSWORTH_WARDEN', kills: 14,
    intro: 'The furnaces never cool. Foreman Ironwhisker forges a second Cursed Shard into his engines.' },
  highroad: { name: "King's Blighted Highroad", act: 'Act IV', actName: 'March on the Blighted Highroad', levels: [15, 21], theme: 'highroad', seed: 5505,
    creatures: ['HEDGE_KNIGHT', 'OWL_MAGUS', 'DREAD_BADGER'], boss: 'INQUISITOR_VANE', warden: 'BRIARMAW_WARDEN', kills: 16,
    intro: 'The road to the old court is lined with gibbets. At its end waits High Inquisitor Vane.' },
};
const REGION_ORDER = ['briar', 'causeway', 'abbey', 'foundry', 'highroad'];
const QUESTS = {
  briar: { title: 'Clear the Briar Hollow', gold: 150, shards: 0, xp: 260, reward: { rarity: 'RARE', ilvl: 6, slot: 'AMULET' },
    offer: 'Blight creeps up from the Briar Hollow, hero. Thin out its beasts, ten of them at least, and slay Grimfang the Blighted Stoat in his Root-Den.',
    done: 'Grimfang is no more! The Hollow breathes again. Take this, and my thanks.' },
  causeway: { title: 'Breach the Causeway', gold: 120, shards: 0, xp: 420, reward: { rarity: 'RARE', ilvl: 7 },
    offer: 'Grimfang carried a waystone key, and it woke the stone on the Abbey Causeway. Clear the drowned road and break Gatekeeper Vesper at the postern.',
    done: 'The postern stands open. The Abbey waits below, and I fear what sings in it.' },
  abbey: { title: 'Cleanse the Sunken Abbey', gold: 300, shards: 30, xp: 780, reward: { rarity: 'RELIC', ilvl: 10 },
    offer: 'Vane shattered the Sun-Seed Crown into three Cursed Shards. One feeds the Abbot Hollowbone in the Ossuary. Cull twelve of his crypt-things and put him down.',
    done: 'The first shard! Keep it close. Garrick will know what to do with all three.' },
  foundry: { title: 'Stoke Out the Coppermill', gold: 550, shards: 45, xp: 2600, reward: { rarity: 'RELIC', ilvl: 14 },
    offer: 'The second shard burns in the Coppermill Foundry, in Foreman Ironwhisker\'s engines. Break fourteen of his clockwork crew and the Foreman himself.',
    done: 'Two shards. The smoke over the Coppermill is already thinning.' },
  highroad: { title: "Reclaim the King's Highroad", gold: 900, shards: 70, xp: 5850, reward: { rarity: 'RELIC', ilvl: 18 },
    offer: 'Vane holds the last shard in the Inquisitor\'s Court at the end of the Highroad. Sixteen of his blighted knights stand between you. End this.',
    done: 'Vane is fallen and the three shards are yours. Take them to Garrick: the Sun-Seed Crown can be whole again.' },
};
const CROWN_SHARD = { abbey: 'Shard of the Nave', foundry: 'Shard of the Furnace', highroad: 'Shard of the Highroad' };

// ---------------- Combat maths (engine/CombatEngine.kt) ----------------
const CRIT_MULT = 1.75;
const mitigate = (raw, armour) => raw * (1 - Math.min(0.75, armour / (armour + 6 * Math.max(raw, 1))));
const levelHpScale = (l) => 1 + 0.15 * clamp(l - 2, 0, 4) + 0.04 * Math.max(0, l - 6);
const levelDmgScale = (l) => 1 + 0.12 * clamp(l - 2, 0, 4) + 0.03 * Math.max(0, l - 6);
const refHeroHp = (l) => 140 + 14 * (Math.max(1, l) - 1);
const SLAM_SHARE = { BLIGHT_SLAM: 0.7, BONE_NOVA: 0.72, SHADOW_SLAM: 0.78, SCRAP_VORTEX: 0.76, SLAG: 0.7, RADIANT_NOVA: 0.72, JUDGEMENT: 0.8 };
const bossSlamHit = (kind, lvl) => refHeroHp(lvl) * SLAM_SHARE[kind];
function gapTaken(el, hl) { const g = el - hl; if (g < 2) return 1; return Math.min(3, 1 + 0.15 * (g - 1) + 0.12 * Math.max(0, g - 2)); }
function gapDealt(el, hl) { const g = el - hl; if (g < 2) return 1; return Math.max(0.2, 1 - 0.08 * (g - 1) - 0.12 * Math.max(0, g - 2)); }
const xpScale = (l) => (l <= 6 ? 0.65 : 1);
const MAX_LEVEL = 30;
const xpToNext = (l) => { const b = 40 * l + 20 * l * l; return l <= 7 ? Math.floor(b * 1.2) : b; };

// ============================================================================================
// 3. Items, loot and crafting
// ============================================================================================
function newId(hero) { return hero.nextItemId++; }
function fpRange(ilvl) { return ilvl <= 10 ? [25, 38] : ilvl <= 19 ? [40, 58] : [60, 85]; }
function initialFp(id, ilvl) { const [a, b] = fpRange(ilvl); return a + (hash32(id, ilvl) % (b - a + 1)); }
function itemStats(it) {
  const s = addStats({}, it.implicit);
  for (const a of it.affixes) addStats(s, { [AFFIX[a.t].stat]: a.v });
  if (it.temper) for (const k in s) s[k] = Math.round(s[k] * (1 + 0.06 * it.temper));
  return s;
}
const baseOf = (it) => BASE_BY_NAME[it.base];
function requiredLevel(it) {
  if (it.starter) return 1;
  const tier = baseOf(it) ? baseOf(it).tier : 1;
  if (it.ilvl <= 2 && tier <= 1) return 1;
  let r = Math.max(1, it.ilvl - 3 + RARITY[it.rarity].bump);
  if (tier === 2) r = Math.max(r, 4);
  if (tier === 3) r = Math.max(r, 9);
  return r;
}
const sellPrice = (it) => (4 + it.ilvl * 2) * RARITY[it.rarity].val;
const buyPrice = (it) => sellPrice(it) * 4;
const maxTemper = (it) => (it.ilvl >= 15 ? 5 : 3);
const temperCost = (it) => { const r = it.temper + 1; return { gold: (25 + 10 * it.ilvl) * r, shards: (3 + ((it.ilvl / 3) | 0) + RARITY_ORDER.indexOf(it.rarity)) * r }; };
const SALVAGE_BASE = { NORMAL: 1, MAGIC: 3, RARE: 6, RELIC: 12, SET: 10 };
const salvageValue = (it) => Math.max(1, Math.round((SALVAGE_BASE[it.rarity] + ((it.ilvl / 3) | 0) + 2 * it.temper) * 0.6));
const isHandcrafted = (it) => it.rarity === 'RELIC' || it.rarity === 'SET';
function itemIcon(it) { const b = baseOf(it); return b ? b.icon : SLOT_ICON[it.slot]; }

function pickBase(slot, ilvl, r = R) {
  const pool = BASES.filter((b) => b.slot === slot && b.minLevel <= ilvl);
  const bestTier = Math.max(...pool.filter((b) => !b.classes).map((b) => b.tier));
  const cand = pool.filter((b) => b.classes || b.tier >= bestTier - 1);
  return pick(cand.length ? cand : pool, r);
}
const RARE_A = ['Gloom', 'Bramble', 'Grave', 'Hollow', 'Thorn', 'Dusk', 'Ember', 'Moss', 'Rot', 'Storm', 'Wyrd', 'Briar', 'Bone', 'Ash', 'Fen', 'Owl'];
const RARE_B = { MAIN_HAND: ['Bite', 'Fang', 'Song', 'Edge', 'Sting', 'Reaver'], OFF_HAND: ['Ward', 'Bulwark', 'Tome', 'Aegis'], HEAD: ['Crest', 'Cowl', 'Visage', 'Crown'],
  CHEST: ['Shroud', 'Hide', 'Mantle', 'Coat'], BOOTS: ['Stride', 'Tread', 'Trail', 'Spur'], RING: ['Coil', 'Loop', 'Band', 'Knot'], AMULET: ['Charm', 'Heart', 'Eye', 'Brand'] };
function nameItem(it) {
  if (it.rarity === 'NORMAL') return it.base;
  if (it.rarity === 'MAGIC') {
    const pre = it.affixes.find((a) => AFFIX[a.t].prefix), suf = it.affixes.find((a) => !AFFIX[a.t].prefix);
    return [pre ? AFFIX[pre.t].pre : '', it.base, suf ? AFFIX[suf.t].suf : ''].filter(Boolean).join(' ');
  }
  if (it.rarity === 'RARE') return `${pick(RARE_A)} ${pick(RARE_B[it.slot])}`;
  return it.name;
}
function rollAffixes(n, ilvl, rarity, existing = []) {
  const out = existing.slice();
  const free = ROLLABLE.filter((t) => !out.some((a) => a.t === t));
  while (out.length < n && free.length) {
    const t = free.splice(Math.floor(R() * free.length), 1)[0];
    out.push({ t, v: rollAffix(t, ilvl, rarity) });
  }
  return out;
}
function makeItem(hero, slot, rarity, ilvl, base) {
  base = base || pickBase(slot, ilvl);
  const id = newId(hero);
  const it = { id, base: base.name, slot: base.slot, rarity, ilvl, implicit: base.implicit(ilvl), affixes: [], temper: 0, fp: initialFp(id, ilvl) };
  it.fpMax = it.fp;
  if (rarity !== 'NORMAL') it.affixes = rollAffixes(ri(RARITY[rarity].min, RARITY[rarity].max), ilvl, rarity);
  if (rarity === 'RELIC') it.name = pick(RELIC_NAMES[it.slot]);
  it.name = nameItem(it);
  return it;
}
function makeParody(hero, ilvl, p = pick(PARODY)) {
  const base = BASE_BY_NAME[p.base], id = newId(hero);
  const it = { id, base: base.name, slot: p.slot, rarity: 'RELIC', parody: true, ilvl, implicit: base.implicit(ilvl), temper: 0,
    affixes: p.affixes.map((t) => ({ t, v: rollAffix(t, ilvl, 'PARODY') })), name: p.name, flavor: p.flavor, fp: initialFp(id, ilvl) };
  it.fpMax = it.fp; return it;
}
function makeSetItem(hero, ilvl, cls) {
  const sets = SETS.filter((s) => s.minLevel <= ilvl);
  const set = (cls && chance(0.5) && sets.find((s) => s.cls === cls)) || pick(sets);
  const [name, slot, baseName, affixes] = pick(set.pieces);
  const base = BASE_BY_NAME[baseName], id = newId(hero);
  const it = { id, base: baseName, slot, rarity: 'SET', ilvl, implicit: base.implicit(ilvl), temper: 0, name,
    affixes: affixes.map((t) => ({ t, v: rollAffix(t, ilvl, 'SET') })), fp: initialFp(id, ilvl) };
  it.fpMax = it.fp; return it;
}
const relicPerMille = (mf) => 6 * (1 + mf / 40);
function rollRarity(mf = 0) {
  const roll = Math.floor(R() * 1000);
  if (roll < relicPerMille(mf)) return 'RELIC';
  const r = roll / 10 - mf;
  return r < 12 ? 'RARE' : r < 40 ? 'MAGIC' : 'NORMAL';
}
/** A random drop at [ilvl]: Set at [setChance], else rarity by roll (Relics may be parodies at iLvl 8+). */
function rollLoot(hero, ilvl, { mf = 0, minRarity = 'NORMAL', setChance = 0.003 } = {}) {
  ilvl = clamp(Math.round(ilvl), 1, 40);
  if (chance(setChance)) return makeSetItem(hero, ilvl, hero.cls);
  let rar = rollRarity(mf);
  if (RARITY_ORDER.indexOf(rar) < RARITY_ORDER.indexOf(minRarity)) rar = minRarity;
  if (rar === 'RELIC' && ilvl >= 8 && chance(1 / 6)) return makeParody(hero, ilvl);
  return makeItem(hero, pick(SLOTS), rar, ilvl);
}

/** Forging Potential spend: light orbs 1–3 (20% Critical Craft = free), heavy 3–6 (10%). */
function fpSpend(heavy) { const crit = chance(heavy ? 0.1 : 0.2); return crit ? 0 : heavy ? ri(3, 6) : ri(1, 3); }
function applyOrb(hero, it, orb) {
  const o = ORBS[orb];
  if (!hero.orbs[orb]) return `No ${o.name} in your pouch.`;
  if (it.fp <= 0) return 'Its Forging Potential is spent: the item is locked.';
  if (isHandcrafted(it) && orb !== 'MOONSTONE') return 'Relic and Set items refuse every orb but the Moonstone.';
  const nAff = it.affixes.length;
  switch (orb) {
    case 'TRANSMUTE': if (it.rarity !== 'NORMAL') return 'Only a Normal item can be transmuted.';
      it.rarity = 'MAGIC'; it.affixes = rollAffixes(ri(1, 2), it.ilvl, 'MAGIC'); break;
    case 'ALTER': if (it.rarity !== 'MAGIC') return 'Alteration rerolls a Magic item.';
      it.affixes = rollAffixes(ri(1, 2), it.ilvl, 'MAGIC'); break;
    case 'REGAL': if (it.rarity !== 'MAGIC') return 'The Oak-Gall of Regal upgrades a Magic item.';
      it.rarity = 'RARE'; it.affixes = rollAffixes(nAff + 1, it.ilvl, 'RARE', it.affixes); break;
    case 'CHAOS': if (it.rarity !== 'RARE') return 'Chaos rerolls a Rare item.';
      it.affixes = rollAffixes(ri(3, 4), it.ilvl, 'RARE'); break;
    case 'EXALT': if (it.rarity !== 'RARE') return 'Exalts only take to Rare items.';
      if (nAff >= 5) return 'This Rare already carries 5 affixes.';
      it.affixes = rollAffixes(nAff + 1, it.ilvl, 'RARE', it.affixes); break;
    case 'MOONSTONE': if (it.rarity === 'NORMAL') return 'A Normal item has no affixes to refine.';
      it.affixes = it.affixes.map((a) => ({ t: a.t, v: rollAffix(a.t, it.ilvl, it.parody ? 'PARODY' : it.rarity) })); break;
  }
  hero.orbs[orb]--;
  const spend = fpSpend(o.heavy);
  it.fp = Math.max(0, it.fp - spend);
  if (!isHandcrafted(it)) it.name = nameItem(it);
  return { ok: true, spend };
}
// ============================================================================================
// ============================================================================================
// 4. Hero state (persistent progress) and quests
// ============================================================================================
function newHero(cls, name) {
  const h = {
    v: 1, uid: Date.now().toString(36) + Math.floor(R() * 1e6).toString(36), cls, name, level: 1, xp: 0, gold: 0, shards: 0, nextItemId: 1,
    bag: [], eq: {}, orbs: Object.fromEntries(ORB_KEYS.map((k) => [k, 0])),
    quests: Object.fromEntries(REGION_ORDER.map((r) => [r, 'none'])), qk: {}, qb: {},
    ledger: { kills: {}, boss: {} }, keys: {}, crown: false, intros: {}, flask: 3,
    rift: { highest: 1, last: 0, std: [], emp: [] },
    filter: { rarity: 'ALL', ilvl: 0, slots: Object.fromEntries(SLOTS.map((s) => [s, true])), classHL: true },
    created: Date.now(), played: 0,
  };
  if (cls === 'WEASEL') { // Session 21 starter kit
    const dirk = makeItem(h, 'MAIN_HAND', 'NORMAL', 1, BASE_BY_NAME['Fang-Dirk']); dirk.name = 'Apprentice Fang-Dirk'; dirk.starter = true;
    const tunic = makeItem(h, 'CHEST', 'NORMAL', 1, BASE_BY_NAME['Quilted Gambeson']); tunic.name = 'Plum-Dyed Tunic'; tunic.starter = true;
    h.eq.MAIN_HAND = dirk; h.eq.CHEST = tunic;
  }
  return h;
}
function migrateHero(h) {
  const d = newHero(h.cls || 'PALADIN', h.name || 'Hero');
  for (const k in d) if (h[k] === undefined) h[k] = d[k];
  for (const k of ORB_KEYS) h.orbs[k] = h.orbs[k] || 0;
  for (const r of REGION_ORDER) h.quests[r] = h.quests[r] || 'none';
  h.filter = Object.assign(d.filter, h.filter);
  h.rift = Object.assign(d.rift, h.rift);
  return h;
}
function setBonus(h) {
  const counts = {}, out = {};
  for (const s of SLOTS) { const it = h.eq[s]; if (it && it.rarity === 'SET' && SET_OF_PIECE[it.name]) { const set = SET_OF_PIECE[it.name]; counts[set.id] = (counts[set.id] || 0) + 1; } }
  for (const set of SETS) for (const [n, st] of set.bonuses) if ((counts[set.id] || 0) >= n) addStats(out, st);
  return { stats: out, counts };
}
function heroStats(h) {
  const c = CLASSES[h.cls], l = h.level;
  const s = addStats({}, c.base);
  s.maxHp += c.hpL * (l - 1); s.maxMana = (s.maxMana || 0) + c.mpL * (l - 1); s.armour += c.arL * (l - 1);
  for (const slot of SLOTS) if (h.eq[slot]) addStats(s, itemStats(h.eq[slot]));
  addStats(s, setBonus(h).stats);
  if (c.rage) s.maxMana = 0;
  for (const k of STAT_KEYS) s[k] = Math.round(s[k] || 0);
  s.blockChance = Math.min(60, s.blockChance); s.critChance = Math.min(75, s.critChance);
  s.damageReductionPct = Math.min(50, s.damageReductionPct); s.cooldownReductionPct = Math.min(40, s.cooldownReductionPct);
  return s;
}
const regionDone = (h, r) => h.quests[r] === 'done';
function regionUnlocked(h, r) {
  switch (r) {
    case 'briar': return true;
    case 'causeway': return !!h.ledger.boss.briar;
    case 'abbey': return !!h.ledger.boss.causeway && regionDone(h, 'briar');
    case 'foundry': return regionDone(h, 'abbey');
    case 'highroad': return regionDone(h, 'foundry');
  }
  return false;
}
/** The Elder's next main quest: Briar → Causeway → Abbey → Foundry → Highroad (domain/ElderDesk). */
function elderOffer(h) {
  for (let i = 0; i < REGION_ORDER.length; i++) {
    const r = REGION_ORDER[i], st = h.quests[r];
    if (st === 'ready') return { r, action: 'turnin' };
    if (st === 'active') return { r, action: 'wait' };
    if (st === 'none') return (i === 0 || regionDone(h, REGION_ORDER[i - 1])) ? { r, action: 'accept' } : null;
  }
  return null;
}
function refreshQuest(h, r) {
  if (h.quests[r] === 'active' && (h.qk[r] || 0) >= REGIONS[r].kills && h.qb[r]) h.quests[r] = 'ready';
}
function acceptQuest(h, r) { // Session 12: retroactive credit from the lifetime ledger
  h.quests[r] = 'active';
  h.qk[r] = Math.min(REGIONS[r].kills, h.ledger.kills[r] || 0);
  h.qb[r] = !!h.ledger.boss[r];
  refreshQuest(h, r);
}
const hasShard = (h, r) => !!CROWN_SHARD[r] && !!h.ledger.boss[r];
const canReforge = (h) => !h.crown && ['abbey', 'foundry', 'highroad'].every((r) => hasShard(h, r)) && regionDone(h, 'highroad');
function badgeFor(h, who) {
  if (who === 'elder') {
    if (REGION_ORDER.some((r) => h.quests[r] === 'ready')) return '?';
    const o = elderOffer(h); return o && o.action === 'accept' ? '!' : null;
  }
  if (who === 'garrick') return canReforge(h) ? '?' : null;
  return null;
}
function filterShows(h, it) {
  if (it.rarity === 'SET' || it.rarity === 'RELIC') return true;
  const f = h.filter, b = baseOf(it);
  if (f.classHL && b && b.classes && b.classes.includes(h.cls)) return true;
  if (f.rarity === 'MAGIC' && it.rarity === 'NORMAL') return false;
  if (f.rarity === 'RARE' && (it.rarity === 'NORMAL' || it.rarity === 'MAGIC')) return false;
  if (it.ilvl < f.ilvl) return false;
  return f.slots[it.slot] !== false;
}
const filterActive = (f) => f.rarity !== 'ALL' || f.ilvl > 0 || SLOTS.some((s) => f.slots[s] === false);
const isClassBase = (h, it) => { const b = baseOf(it); return !!(b && b.classes && b.classes.includes(h.cls)); };

// Rifts (domain/Rift.kt)
const riftMaxTier = (h) => Math.max(1, h.rift.highest);
const riftLevel = (t) => Math.min(99, 19 + t);
const riftItemLevel = (t) => Math.min(40, 20 + t - 1);
const masteryPct = (h) => Math.min(100, 2 * h.rift.emp.filter((t) => h.rift.std.includes(t)).length);
const RIFT_MODS = [
  { id: 'LIFE', name: 'Hardy Foes', tag: '+40% Life' }, { id: 'DAMAGE', name: 'Vicious Foes', tag: '+30% Damage' },
  { id: 'SPEED', name: 'Hasted Foes', tag: '+25% Speed' }, { id: 'PACK', name: 'Teeming', tag: '+35% Pack Size' },
  { id: 'EXTRA', name: 'Empowered Champions', tag: 'Extra Champion Modifiers' },
];
const RIFT_BIOMES = [
  { name: 'Thornbriar Rift', theme: 'briar', creatures: ['BRIAR_RAT', 'BRIAR_TOAD', 'BRIAR_BOAR'], boss: 'GRIMFANG' },
  { name: 'Drowned Ossuary Rift', theme: 'abbey', creatures: ['ABBEY_RAT_KNIGHT', 'CANDLE_WRAITH', 'STONE_GARGOYLE'], boss: 'ABBOT_HOLLOWBONE' },
  { name: 'Furnace-Heart Rift', theme: 'foundry', creatures: ['CLOCKWORK_SAPPER', 'CINDER_ELEMENTAL', 'BRASS_AUTOMATON'], boss: 'FOREMAN_IRONWHISKER' },
  { name: 'Gibbet-Road Rift', theme: 'highroad', creatures: ['HEDGE_KNIGHT', 'OWL_MAGUS', 'DREAD_BADGER'], boss: 'INQUISITOR_VANE' },
];
function planRift(tier) {
  const mods = RIFT_MODS.slice().sort(() => R() - 0.5).slice(0, ri(2, 3));
  return { tier, biome: ri(0, RIFT_BIOMES.length - 1), mods: mods.map((m) => m.id), seed: Math.floor(R() * 1e9) };
}

// ============================================================================================
// 5. World: areas, tiles and generation
// ============================================================================================
const WALL = 0, FLOOR = 1, GATE = 2, PROP = 3;
const TALK_RADIUS = 2.0, PICKUP_RADIUS = 1.7, MAGNET = 3.6;
class Area {
  constructor(id, W, H, theme) {
    Object.assign(this, { id, W, H, theme, tiles: new Uint8Array(W * H), npcs: [], enemies: [], drops: [], hazards: [], fields: [],
      projectiles: [], obstacles: [], chests: [], shrines: [], props: [], gateOpen: false, nextEid: 1, cache: null, rooms: [], decor: [] });
  }
  t(x, y) { return x < 0 || y < 0 || x >= this.W || y >= this.H ? WALL : this.tiles[y * this.W + x]; }
  set(x, y, v) { if (x >= 0 && y >= 0 && x < this.W && y < this.H) this.tiles[y * this.W + x] = v; }
  solidTile(x, y) { const t = this.t(x, y); return t === WALL || t === PROP || (t === GATE && !this.gateOpen); }
  solid(x, y) { return this.solidTile(Math.floor(x), Math.floor(y)); }
  /** Does a circle of radius r at (x, y) overlap a solid tile or obstacle? */
  blocked(x, y, r) {
    for (let ty = Math.floor(y - r); ty <= Math.floor(y + r); ty++)
      for (let tx = Math.floor(x - r); tx <= Math.floor(x + r); tx++) {
        if (!this.solidTile(tx, ty)) continue;
        const cx = clamp(x, tx, tx + 1), cy = clamp(y, ty, ty + 1);
        if ((x - cx) ** 2 + (y - cy) ** 2 < r * r) return true;
      }
    for (const o of this.obstacles) if (hyp(x - o.x, y - o.y) < r + o.r) return true;
    return false;
  }
  los(ax, ay, bx, by) {
    const d = hyp(bx - ax, by - ay), n = Math.ceil(d / 0.3);
    for (let i = 1; i < n; i++) { const t = i / n; if (this.solid(lerp(ax, bx, t), lerp(ay, by, t))) return false; }
    return true;
  }
  /** Walk from (x, y) toward angle a for up to len tiles; returns the last open point. */
  travel(x, y, a, len, r = 0.3) {
    const dx = Math.cos(a), dy = Math.sin(a); let px = x, py = y;
    for (let s = 0.2; s <= len; s += 0.2) { const nx = x + dx * s, ny = y + dy * s; if (this.blocked(nx, ny, r)) break; px = nx; py = ny; }
    return [px, py];
  }
  carve(x0, y0, w, h, v = FLOOR) { for (let y = y0; y < y0 + h; y++) for (let x = x0; x < x0 + w; x++) this.set(x, y, v); }
}

// ---------- Oakhaven Watch (Session 19 square, shifted 9 rows north) ----------
const TOWN = { fire: [13, 11], spawn: [14.2, 9.4], waystone: [13.9, 8.1], elder: [10.4, 8.1], stash: [8.4, 10.5], stall: [10.3, 13.4],
  quartermaster: [10.3, 14.75], riftStone: [13.9, 14.6], garrick: [17.0, 12.9], forge: [18.6, 14.2], well: [16.3, 16.2], plaza: 4.6 };
function buildTown() {
  const a = new Area('town', 27, 22, 'town');
  a.name = 'Oakhaven Watch';
  a.carve(4, 4, 18, 14);
  a.carve(22, 9, 5, 5); // the east gate and the Hollow trail
  a.carve(12, 2, 3, 2); // the North Gate nook
  const n = (kind, pos, name, extra = {}) => a.npcs.push(Object.assign({ kind, x: pos[0], y: pos[1], name }, extra));
  n('campfire', TOWN.fire, 'Healing Campfire', { sprite: 'campfire', h: 1.75, r: 0.7 });
  n('waystone', TOWN.waystone, 'Ancient Waystone', { sprite: 'waystone', h: 2.45, r: 0.5 });
  n('elder', TOWN.elder, 'Elder Aldous', { sprite: 'elder_aldous', h: 1.55, r: 0.4, badge: 'elder' });
  n('stash', TOWN.stash, 'Shared Stash', { sprite: 'stash_chest', h: 0.95, r: 0.55 });
  n('quartermaster', TOWN.quartermaster, 'Quartermaster Bramwell', { sprite: 'quartermaster_bramwell', h: 1.6, r: 0.4 });
  n('riftstone', TOWN.riftStone, 'Rift Stone', { r: 0.6 });
  n('garrick', TOWN.garrick, 'Blacksmith Garrick', { sprite: 'garrick', h: 1.65, r: 0.4, badge: 'garrick' });
  n('trail', [25.4, 11.5], 'Trail to Briar Hollow', { r: 0, portal: true });
  for (const k of ['campfire', 'waystone', 'stash', 'riftstone']) { const p = a.npcs.find((q) => q.kind === k); a.obstacles.push({ x: p.x, y: p.y, r: p.r }); }
  a.obstacles.push({ x: TOWN.stall[0], y: TOWN.stall[1] - 0.2, r: 0.9 }, { x: TOWN.forge[0], y: TOWN.forge[1], r: 0.6 }, { x: TOWN.well[0], y: TOWN.well[1], r: 0.7 });
  a.cottages = [[6.8, 6.6], [5.2, 11.6], [19.6, 6.4], [6.2, 15.6]];
  for (const [x, y] of a.cottages) a.obstacles.push({ x, y: y + 0.1, r: 1.0 });
  a.lanterns = [[21.6, 8.6], [21.6, 14.4], [11.5, 4.4], [14.5, 4.4], [5, 17], [20.5, 17]];
  a.spawn = TOWN.spawn.slice();
  a.levels = null;
  return a;
}

// ---------- Region and Rift generation: a random-walk tree of rooms (engine/RiftGen) ----------
function genRooms(seed, cols, rows, cell, count, sizes) {
  const r = mulberry(seed);
  const key = (c, w) => c + ',' + w;
  const start = { c: 0, w: ri(0, rows - 1, r) };
  const cells = new Map([[key(start.c, start.w), { c: start.c, w: start.w, depth: 0, parent: null, kids: [] }]]);
  let cur = cells.get(key(start.c, start.w)), guard = 0;
  while (cells.size < count && guard++ < 5000) {
    const from = r() < 0.65 ? cur : pick([...cells.values()], r);
    const [dc, dw] = pick([[1, 0], [-1, 0], [0, 1], [0, -1], [1, 0]], r);
    const c = from.c + dc, w = from.w + dw;
    if (c < 0 || w < 0 || c >= cols || w >= rows || cells.has(key(c, w))) continue;
    const node = { c, w, depth: from.depth + 1, parent: from, kids: [] };
    from.kids.push(node); cells.set(key(c, w), node); cur = node;
  }
  const list = [...cells.values()];
  for (const n of list) {
    const [mw, xw, mh, xh] = sizes(n === list[0]);
    n.rw = ri(mw, xw, r); n.rh = ri(mh, xh, r);
    n.rx = 2 + n.c * cell + ri(1, Math.max(1, cell - n.rw - 1), r);
    n.ry = 2 + n.w * cell + ri(1, Math.max(1, cell - n.rh - 1), r);
    n.cx = n.rx + n.rw / 2; n.cy = n.ry + n.rh / 2;
  }
  return { list, rand: r };
}
function carveCorridor(a, x0, y0, x1, y1, width, r) {
  const half = Math.floor(width / 2), xa = Math.floor(x0), ya = Math.floor(y0), xb = Math.floor(x1), yb = Math.floor(y1);
  const hFirst = r() < 0.5;
  const hLine = (y, xs, xe) => { for (let x = Math.min(xs, xe) - half; x <= Math.max(xs, xe) + half; x++) for (let k = -half; k < width - half; k++) a.set(x, y + k, FLOOR); };
  const vLine = (x, ys, ye) => { for (let y = Math.min(ys, ye) - half; y <= Math.max(ys, ye) + half; y++) for (let k = -half; k < width - half; k++) a.set(x + k, y, FLOOR); };
  if (hFirst) { hLine(ya, xa, xb); vLine(xb, ya, yb); } else { vLine(xa, ya, yb); hLine(yb, xa, xb); }
}
function leafNodes(list) { return list.filter((n) => n.kids.length === 0 && n.parent); }
function propsInRoom(a, n, r, count) {
  for (let i = 0; i < count; i++) {
    const x = ri(n.rx + 1, n.rx + n.rw - 2, r), y = ri(n.ry + 1, n.ry + n.rh - 2, r);
    if (Math.abs(x + 0.5 - n.cx) < 2 || Math.abs(y + 0.5 - n.cy) < 2) continue;
    if ([[0, 1], [1, 0], [0, -1], [-1, 0], [1, 1], [-1, -1], [1, -1], [-1, 1]].some(([dx, dy]) => a.t(x + dx, y + dy) === PROP)) continue;
    a.set(x, y, PROP);
  }
}
function buildRegion(rid) {
  const def = REGIONS[rid];
  const COLS = 5, ROWS = 4, CELL = 13;
  const a = new Area(rid, COLS * CELL + 4, ROWS * CELL + 4, def.theme);
  a.name = def.name; a.levels = def.levels; a.region = rid;
  const { list, rand } = genRooms(def.seed, COLS, ROWS, CELL, rid === 'causeway' ? 10 : 12, (first) => (first ? [8, 8, 7, 7] : [7, 10, 6, 9]));
  const leaves = leafNodes(list).sort((p, q) => q.depth - p.depth);
  const boss = leaves[0];
  boss.rw = Math.min(11, CELL - 2); boss.rh = Math.min(10, CELL - 2);
  boss.rx = 2 + boss.c * CELL + 1; boss.ry = 2 + boss.w * CELL + 1; boss.cx = boss.rx + boss.rw / 2; boss.cy = boss.ry + boss.rh / 2;
  const warden = def.warden ? (leaves.find((l) => l !== boss && l.depth >= 2) || leaves[1]) : null;
  for (const n of list) a.carve(n.rx, n.ry, n.rw, n.rh);
  for (const n of list) if (n.parent) carveCorridor(a, n.parent.cx, n.parent.cy, n.cx, n.cy, 3, rand);
  // Re-carve the boss room cleanly, then gate every floor tile on its rim (the corridor mouth).
  if (def.warden) {
    for (let x = boss.rx - 1; x <= boss.rx + boss.rw; x++) for (const y of [boss.ry - 1, boss.ry + boss.rh]) if (a.t(x, y) === FLOOR) a.set(x, y, GATE);
    for (let y = boss.ry - 1; y <= boss.ry + boss.rh; y++) for (const x of [boss.rx - 1, boss.rx + boss.rw]) if (a.t(x, y) === FLOOR) a.set(x, y, GATE);
  }
  const start = list[0];
  for (const n of list) if (n !== start && n !== boss) propsInRoom(a, n, rand, ri(0, 3, rand));
  a.rooms = list; a.bossRoom = boss; a.startRoom = start; a.wardenRoom = warden;
  a.spawn = [start.cx - 1.5, start.cy];
  a.npcs.push({ kind: 'exit', x: start.cx - 2.6, y: start.cy - 1.6, name: 'Road to Oakhaven', r: 0, portal: true });
  if (rid !== 'briar') a.npcs.push({ kind: 'waystone', x: start.cx + 1.6, y: start.cy - 1.4, name: 'Ancient Waystone', sprite: 'waystone', h: 2.45, r: 0.5 });
  for (const p of a.npcs) if (p.r) a.obstacles.push({ x: p.x, y: p.y, r: p.r });
  a.maxDepth = Math.max(...list.map((n) => n.depth));
  // One treasure chest and one combat shrine, in rooms that are not the start or the boss room.
  const mids = list.filter((n) => n !== start && n !== boss && n !== warden);
  if (mids.length) { const c = pick(mids, rand); a.chests.push({ x: c.cx + 1.5, y: c.cy + 1.2, open: false }); }
  if (mids.length > 2) { const s = pick(mids, rand); a.shrines.push({ x: s.cx - 1.2, y: s.cy - 1.0, used: false, kind: pick(['Haste', 'Smiting', 'Fortune'], rand) }); }
  populateRegion(a);
  return a;
}
const CHAMP_MODS = ['FAST', 'VAMPIRIC', 'MOLTEN', 'CHILLING', 'ARCANE'];
const MOD_NAME = { FAST: 'Extra Fast', VAMPIRIC: 'Vampiric', MOLTEN: 'Molten', CHILLING: 'Chilling', ARCANE: 'Arcane' };
const RARE_N1 = ['Grim', 'Rot', 'Moss', 'Thorn', 'Bile', 'Gnarl', 'Wither', 'Skulk', 'Mire', 'Hollow', 'Cinder', 'Brass'];
const RARE_N2 = ['snout', 'tooth', 'claw', 'hide', 'whisker', 'back', 'tail', 'gut', 'maw'];
const RARE_N3 = ['the Mangy', 'the Foul', 'the Unbowed', 'the Hungering', 'the Stitched', 'of the Deep Fen', 'the Bitter', 'the Gnawer'];
const rareName = () => `${pick(RARE_N1)}${pick(RARE_N2)} ${pick(RARE_N3)}`;
function makeChampion(e, rank, mods) {
  e.champ = { rank, mods, name: rank === 'RARE' ? (e.T.warden || e.T.mini ? e.T.name : rareName()) : null };
  const mul = rank === 'RARE' ? 3 : 1.7;
  e.maxHp = Math.round(e.maxHp * mul); e.hp = e.maxHp; e.dmg *= rank === 'RARE' ? 1.25 : 1.1;
  if (mods.includes('FAST')) { e.speed *= 1.4; e.cdMul = 0.75; }
}
function spawnEnemy(a, key, x, y, o = {}) {
  const T = ENEMY[key], lvl = o.lvl || T.level;
  const e = { id: a.nextEid++, T, key, lvl, x, y, hx: x, hy: y, r: T.radius, boss: T.boss, armour: Math.round(T.armour * (o.armourMul || 1)),
    maxHp: Math.round(T.hp * levelHpScale(lvl) * (o.hpMul || 1)), dmg: T.dmg * levelDmgScale(lvl) * (o.dmgMul || 1), speed: T.speed * (o.spdMul || 1),
    state: 'idle', atkCd: R(), windT: 0, facing: R() < 0.5 ? 0 : Math.PI, group: o.group || 0, champ: null, cdMul: 1, dead: false, hitFlash: 0,
    sinceAction: 9, slowT: 0, slowF: 1, stunT: 0, venom: 0, venomT: 0, venomTick: 0, venomDmg: 0, calm: 0, wander: R() * 3, minion: !!o.minion,
    rift: !!o.rift, bossT: 2 + R() * 2, chargeT: 4.5 + R() * 4, summonT: 11, phase: 0, ringT: 4.5, vortexT: 5, stepT: 7 + R() * 3, veil: 0,
    thresholds: [0.6, 0.3], clones: [0.65, 0.35], molten: 0, arcaneT: 3, alpha: o.alpha || 1, home: o.home || null };
  e.hp = e.maxHp;
  a.enemies.push(e);
  return e;
}
function rollChampion(e, extra = 0, odds = 1) {
  const roll = R();
  if (roll < 0.025 * odds) makeChampion(e, 'RARE', CHAMP_MODS.slice().sort(() => R() - 0.5).slice(0, ri(2, 3) + extra));
  else if (roll < 0.095 * odds) makeChampion(e, 'MAGIC', [pick(CHAMP_MODS)].concat(extra ? [pick(CHAMP_MODS)] : []));
}
function placePack(a, room, types, size, group, rand, o = {}) {
  const out = [];
  for (let i = 0; i < size; i++) {
    let x = 0, y = 0, tries = 0;
    do { x = room.cx + (rand() - 0.5) * (room.rw - 2); y = room.cy + (rand() - 0.5) * (room.rh - 2); } while (a.blocked(x, y, 0.7) && tries++ < 20);
    if (a.blocked(x, y, 0.5)) { // never leave a creature inside a prop: fall back to the open ring around the centre
      for (let k = 0; k < 16 && a.blocked(x, y, 0.5); k++) { x = room.cx + Math.cos(k * 0.8) * (0.4 + k * 0.12); y = room.cy + Math.sin(k * 0.8) * (0.4 + k * 0.12); }
      if (a.blocked(x, y, 0.5)) { x = room.cx; y = room.cy; }
    }
    out.push(spawnEnemy(a, pick(types, rand), x, y, Object.assign({ group }, o)));
  }
  return out;
}
function populateRegion(a) {
  const def = REGIONS[a.region], rand = mulberry(def.seed * 7 + 1);
  a.enemies = []; a.nextEid = 1;
  let group = 1;
  const eliteRoom = pick(a.rooms.filter((n) => n !== a.startRoom && n !== a.bossRoom && n !== a.wardenRoom && n.depth >= 2), rand);
  for (const n of a.rooms) {
    if (n === a.startRoom || n === a.bossRoom) continue;
    const f = n.depth / a.maxDepth, cr = def.creatures;
    const weights = [[cr[0], 1.2 - f * 0.7], [cr[1], 0.6 + f * 0.2], [cr[2], 0.2 + f * 0.9]];
    if (n === a.wardenRoom) {
      const w = spawnEnemy(a, def.warden, n.cx, n.cy, { group: ++group });
      makeChampion(w, 'RARE', CHAMP_MODS.slice().sort(() => R() - 0.5).slice(0, 2));
      placePack(a, n, [cr[0], cr[1]], 2, group, rand);
      continue;
    }
    const packs = n.rw * n.rh > 60 ? 2 : 1;
    for (let p = 0; p < packs; p++) {
      const t = weighted(weights, rand), size = t === cr[2] ? ri(1, 2, rand) : ri(2, 4, rand);
      const pack = placePack(a, n, [t], size, ++group, rand);
      if (n === eliteRoom && p === 0) {
        const lead = pack[0]; makeChampion(lead, chance(0.45) ? 'RARE' : 'MAGIC', CHAMP_MODS.slice().sort(() => R() - 0.5).slice(0, 2));
        for (const m of pack.slice(1)) makeChampion(m, 'MAGIC', [lead.champ.mods[0]]);
      } else {
        const roll = R();
        if (roll < 0.025) { makeChampion(pack[0], 'RARE', CHAMP_MODS.slice().sort(() => R() - 0.5).slice(0, ri(2, 3))); }
        else if (roll < 0.095) { const m = pick(CHAMP_MODS); for (const e of pack) makeChampion(e, 'MAGIC', [m]); }
      }
    }
  }
  const b = spawnEnemy(a, def.boss, a.bossRoom.cx, a.bossRoom.cy, { group: 999 });
  if (b.T.mini) makeChampion(b, 'RARE', ['FAST', 'VAMPIRIC']);
  a.boss = b;
  a.gateOpen = !def.warden;
}
function buildRift(plan) {
  const biome = RIFT_BIOMES[plan.biome], CELL = 14;
  const a = new Area('rift', 5 * CELL + 4, 5 * CELL + 4, 'rift');
  a.riftTheme = biome.theme; a.name = biome.name; a.plan = plan; a.levels = [riftLevel(plan.tier), riftLevel(plan.tier)];
  const { list, rand } = genRooms(plan.seed, 5, 5, CELL, ri(9, 13, mulberry(plan.seed + 5)), (first) => (first ? [8, 8, 7, 7] : [8, 10, 6, 9]));
  for (const n of list) a.carve(n.rx, n.ry, n.rw, n.rh);
  for (const n of list) if (n.parent) carveCorridor(a, n.parent.cx, n.parent.cy, n.cx, n.cy, rand() < 0.2 ? 3 : ri(4, 5, rand), rand);
  for (const n of list.slice(1)) propsInRoom(a, n, rand, ri(0, 2, rand));
  a.rooms = list; a.startRoom = list[0];
  a.spawn = [list[0].cx, list[0].cy];
  a.npcs.push({ kind: 'riftexit', x: list[0].cx - 2.2, y: list[0].cy - 1.4, name: 'Abandon Rift', r: 0, portal: true });
  const has = (m) => plan.mods.includes(m), lvl = riftLevel(plan.tier);
  const o = { lvl, rift: true, hpMul: (has('LIFE') ? 1.4 : 1), dmgMul: (has('DAMAGE') ? 1.3 : 1), spdMul: has('SPEED') ? 1.25 : 1 };
  let group = 1;
  for (const n of list.slice(1)) {
    const packs = n.rw * n.rh > 70 ? 2 : 1;
    for (let p = 0; p < packs; p++) {
      const size = Math.round(ri(3, 5, rand) * (has('PACK') ? 1.35 : 1));
      const pack = placePack(a, n, biome.creatures, size, ++group, rand, Object.assign({}, o, { hpMul: o.hpMul * riftHpNorm(biome), dmgMul: o.dmgMul * 0.9 }));
      const roll = R(), extra = has('EXTRA') ? 1 : 0;
      if (roll < 0.1) makeChampion(pack[0], 'RARE', CHAMP_MODS.slice().sort(() => R() - 0.5).slice(0, 2 + extra));
      else if (roll < 0.32) { const m = pick(CHAMP_MODS); for (const e of pack) makeChampion(e, 'MAGIC', extra ? [m, pick(CHAMP_MODS)] : [m]); }
    }
  }
  a.riftTotal = a.enemies.reduce((s, e) => s + riftPoints(e), 0);
  a.riftGoal = Math.ceil(a.riftTotal * 0.7);
  a.riftDone = 0; a.guardian = null; a.gateOpen = true;
  return a;
}
const riftHpNorm = (b) => 750 / (b.creatures.reduce((s, k) => s + ENEMY[k].hp, 0) / b.creatures.length);
const riftPoints = (e) => (e.champ ? (e.champ.rank === 'RARE' ? 8 : 3) : 1);
// ============================================================================================
// 6. Engine: per-session state, hero, skills, creatures, bosses, loot
// ============================================================================================
const G = {
  hero: null, slot: -1, area: null, town: null, areas: {}, p: null, stats: null, time: 0, modal: null, paused: false,
  floats: [], fx: [], ward: null, smoke: null, shop: [], shopFor: 0, dirty: false, saveT: 0, riftPlan: null, empowered: false,
  input: { mx: 0, my: 0, attack: false, moveTo: null, target: null, mouseAim: null, mouseAimT: 0 }, deadT: 0, hint: '',
};
function newPlayer() {
  const s = G.stats;
  return { x: 0, y: 0, r: 0.35, facing: 0, hp: s.maxHp, mana: s.maxMana, rage: 0, cds: [0, 0, 0, 0], cdMax: [1, 1, 1, 1], combo: 0, comboT: 0,
    dash: null, cyclone: 0, cycPow: 0, cycPulse: 0, shield: 0, shieldT: 0, thornsT: 0, cloakT: 0, sureCrit: false, lungeEvaT: 0, hurtFlash: 0,
    sinceAction: 9, sinceSmoke: 9, moving: false, walkT: 0, invuln: 0, chillT: 0, buff: null, sinceCombat: 9, kills: 0, dead: false, vx: 0, vy: 0 };
}
function markHero() { G.stats = heroStats(G.hero); G.dirty = true; if (G.p) { G.p.hp = Math.min(G.p.hp, G.stats.maxHp); G.p.mana = Math.min(G.p.mana, G.stats.maxMana); } }
const P = () => G.p;
const H = () => G.hero;

function startGame(slot) {
  G.slot = slot; G.hero = migrateHero(SAVE.slots[slot]); G.stats = heroStats(G.hero); G.p = newPlayer();
  G.town = buildTown(); G.areas = {}; G.floats = []; G.fx = []; G.ward = null; G.smoke = null; restockShop();
  enterArea('town');
  showScreen('game');
  toast(`Welcome to Oakhaven Watch, ${G.hero.name}.`);
}
function enterArea(id, at) {
  const p = P(), h = H();
  if (G.area && G.area.id === 'rift' && id !== 'rift') G.area = null;
  if (id === 'town') G.area = G.town;
  else if (id === 'rift') G.area = buildRift(G.riftPlan);
  else { G.areas[id] = G.areas[id] || buildRegion(id); G.area = G.areas[id]; if (h.keys[id]) G.area.gateOpen = true; }
  const a = G.area, s = at || a.spawn;
  p.x = s[0]; p.y = s[1]; p.dash = null; p.cyclone = 0;
  G.ward = null; G.smoke = null; a.projectiles = []; a.hazards = []; a.fields = [];
  G.input.moveTo = null; G.input.target = null;
  if (id === 'town') { p.rage = 0; }
  if (REGIONS[id] && !h.intros[id]) { h.intros[id] = true; banner(`${REGIONS[id].act}: ${REGIONS[id].actName}`, REGIONS[id].intro); G.dirty = true; }
  else if (id !== 'town' && id !== 'rift') banner(a.name, `Monster Level ${a.levels[0]}–${a.levels[1]}`);
  else if (id === 'rift') banner(`Rift Tier ${a.plan.tier}`, `${a.name} · ${a.plan.mods.map((m) => RIFT_MODS.find((x) => x.id === m).tag).join(' · ')}`);
  RENDER.invalidate();
}
function resetRegions(all = true, only) {
  if (only) delete G.areas[only]; else if (all) G.areas = {};
}

// ---------- hero helpers ----------
const evasionChance = () => { const p = P(); return Math.min(75, Math.min(30, G.stats.evasionPct) + (p.cloakT > 0 ? 35 : 0) + (p.lungeEvaT > 0 ? 25 : 0)); };
function tagBonus(tag) { const s = G.stats; return tag === 'HOLY' ? s.holyDamagePct : tag === 'SHADOW' ? s.shadowDamagePct : tag === 'HEAVY' ? s.heavyHitPct : 0; }
function heroHit(mult, tag, o = {}) {
  const s = G.stats, c = CLASSES[H().cls], p = P();
  const pct = s.damagePct + (c.caster ? s.spellPowerPct : 0) + tagBonus(tag);
  let amt = (c.dmg + s.flatDamage) * (1 + pct / 100) * mult * (0.9 + R() * 0.2);
  if (p.buff && p.buff.kind === 'Smiting') amt *= 1.4;
  const crit = R() * 100 < s.critChance || (o.allowSure !== false && p.sureCrit);
  if (crit) { amt *= o.critMul || CRIT_MULT; p.sureCrit = false; }
  return { amt, crit };
}
function gainXp(n) {
  const h = H(); if (h.level >= MAX_LEVEL) return;
  h.xp += Math.round(n);
  while (h.level < MAX_LEVEL && h.xp >= xpToNext(h.level)) {
    h.xp -= xpToNext(h.level); h.level++;
    markHero(); P().hp = G.stats.maxHp; P().mana = G.stats.maxMana;
    banner(`Level ${h.level}!`, 'Your strength grows. Health and mana restored.');
    addFx('ring', P().x, P().y, { r: 2.5, color: '#ffc53d', max: 0.8 });
  }
  G.dirty = true;
}
function heal(n) { const p = P(); if (n <= 0) return; p.hp = Math.min(G.stats.maxHp, p.hp + n); }
function drinkFlask() {
  const p = P(), h = H();
  if (p.dead || h.flask <= 0) { toast(h.flask <= 0 ? 'Your flask is empty. Kill foes or rest at the campfire.' : ''); return; }
  if (p.hp >= G.stats.maxHp) { toast('Already at full health.'); return; }
  h.flask--; heal(G.stats.maxHp * 0.45); addFloat(p.x, p.y - 1.4, `+${Math.round(G.stats.maxHp * 0.45)}`, '#5fe07a'); G.dirty = true;
}
function hurtHero(raw, o = {}) {
  const p = P(), h = H(), s = G.stats;
  if (p.dead || p.invuln > 0 || (p.dash && p.dash.invuln)) return 0;
  if (!o.boss && !o.hazard && G.stats.evasionPct + (p.cloakT > 0 ? 35 : 0) + (p.lungeEvaT > 0 ? 25 : 0) > 0 && R() * 100 < evasionChance()) {
    addFloat(p.x, p.y - 1.5, 'Evade', '#c9b6ff'); return 0;
  }
  if (!o.hazard && s.blockChance > 0 && R() * 100 < s.blockChance) {
    addFloat(p.x, p.y - 1.5, 'Block', '#ffe9a8');
    if (CLASSES[h.cls].rage) addRage(6);
    return 0;
  }
  let amt = mitigate(raw, s.armour) * gapTaken(o.lvl || 1, h.level) * (1 - s.damageReductionPct / 100);
  if (p.shield > 0) { const ab = Math.min(p.shield, amt); p.shield -= ab; amt -= ab; if (ab > 0) addFloat(p.x + 0.4, p.y - 1.6, `(${Math.round(ab)})`, '#bfe3ff'); }
  p.hp -= amt; p.hurtFlash = 0.18; p.sinceCombat = 0;
  if (amt > 0) addFloat(p.x, p.y - 1.5, Math.round(amt), '#ff6b5c');
  if (CLASSES[h.cls].rage) addRage(6 + Math.min(14, 50 * amt / s.maxHp));
  const src = o.src;
  if (src && !src.dead) {
    if (p.thornsT > 0) damageEnemy(src, { amt: raw * 0.75, crit: false }, { quiet: false });
    if (G.ward && hyp(p.x - G.ward.x, p.y - G.ward.y) < 3) damageEnemy(src, heroHit(0.6, 'HOLY', { allowSure: false }));
    if (src.champ && src.champ.mods.includes('CHILLING')) p.chillT = 1.5;
    if (src.champ && src.champ.mods.includes('VAMPIRIC')) src.hp = Math.min(src.maxHp, src.hp + amt * 0.3);
  }
  if (p.hp <= 0) heroDies();
  return amt;
}
function addRage(n) { const p = P(); p.rage = clamp(p.rage + n, 0, 100); p.sinceCombat = 0; }
function heroDies() {
  const p = P(), h = H();
  p.dead = true; p.hp = 0; G.deadT = 2.8; p.dash = null; p.cyclone = 0;
  const lost = Math.floor(h.gold * 0.1); h.gold -= lost; G.dirty = true;
  banner('You have fallen', lost ? `Lost ${lost} gold. Returning to Oakhaven Watch…` : 'Returning to Oakhaven Watch…');
  G.area.projectiles = []; G.area.hazards = [];
}
function respawnHero() {
  const p = P(), h = H();
  p.dead = false; p.hp = G.stats.maxHp; p.mana = G.stats.maxMana; p.rage = 0; h.flask = 3; p.cds = [0, 0, 0, 0];
  resetRegions(true);
  enterArea('town');
}
function restAtCampfire() {
  const p = P(), h = H();
  p.hp = G.stats.maxHp; p.mana = G.stats.maxMana; h.flask = 3; p.buff = null;
  resetRegions(true); restockShop(); G.dirty = true;
  addFx('ring', p.x, p.y, { r: 3, color: '#ffb347', max: 1 });
  toast('You rest by the fire. Health and flask restored; the wilds stir again and Bramwell restocks.');
}

// ---------- aim ----------
function liveEnemies() { return G.area.enemies.filter((e) => !e.dead && e.veil <= 0); }
function nearestEnemy(range, from = P()) {
  let best = null, bd = range;
  for (const e of G.area.enemies) {
    if (e.dead || e.veil > 0) continue;
    const d = hyp(e.x - from.x, e.y - from.y) - e.r;
    if (d < bd && G.area.los(from.x, from.y, e.x, e.y)) { bd = d; best = e; }
  }
  return best;
}
function aimAngle(range) {
  const p = P(), t = G.input.target && !G.input.target.dead ? G.input.target : nearestEnemy(range);
  if (t) return Math.atan2(t.y - p.y, t.x - p.x);
  if (G.input.mouseAim && G.time - G.input.mouseAimT < 1.5) return Math.atan2(G.input.mouseAim[1] - p.y, G.input.mouseAim[0] - p.x);
  return p.facing;
}

// ---------- skills ----------
const ARC = (deg) => (deg * Math.PI) / 180;
function enemiesInArc(radius, arc, facing) {
  const p = P();
  return liveEnemies().filter((e) => { const d = hyp(e.x - p.x, e.y - p.y); if (d > radius + e.r) return false; return d < e.r + 0.3 || Math.abs(angDiff(facing, Math.atan2(e.y - p.y, e.x - p.x))) <= arc / 2 + Math.atan2(e.r, d); });
}
function enemiesInRadius(x, y, radius) { return liveEnemies().filter((e) => hyp(e.x - x, e.y - y) <= radius + e.r); }
function skillCd(i) {
  const key = CLASSES[H().cls].skills[i], S = SKILLS[key], s = G.stats;
  if (i === 0) return S.cd / (1 + Math.max(-50, CLASSES[H().cls].caster ? s.castSpeedPct : s.attackSpeedPct) / 100) / (P().buff && P().buff.kind === 'Haste' ? 1.3 : 1);
  return S.cd * (1 - s.cooldownReductionPct / 100);
}
function useSkill(i) {
  const p = P(), h = H(), c = CLASSES[h.cls], key = c.skills[i], S = SKILLS[key];
  if (p.dead || G.modal || p.cds[i] > 0 || (p.dash && i !== 0)) return false;
  if (S.cost && p.mana < S.cost) { if (i) toastOnce('Not enough mana.'); return false; }
  if (S.rage && p.rage < S.rage) { toastOnce(`Fluff Cyclone needs ${S.rage} Rage.`); return false; }
  const ok = SKILL_FN[key](i);
  if (ok === false) return false;
  p.mana -= S.cost || 0;
  p.cds[i] = p.cdMax[i] = skillCd(i);
  p.sinceAction = 0;
  return true;
}
function face(range) { const p = P(); p.facing = aimAngle(range); return p.facing; }
function slashFx(arc, radius, color) { const p = P(); addFx('arc', p.x, p.y - 0.45, { a: p.facing, arc, r: radius, color, max: 0.18 }); }
function startDash(dist, dur, o = {}) {
  const p = P(), a = o.angle !== undefined ? o.angle : (P().moving ? Math.atan2(p.vy, p.vx) : face(8));
  p.facing = a;
  p.dash = { vx: Math.cos(a) * dist / dur, vy: Math.sin(a) * dist / dur, t: dur, max: dur, invuln: true, leap: !!o.leap, onEnd: o.onEnd || null };
}
const SKILL_FN = {
  SUNBEAM_SLASH() {
    const p = P(), a = face(2.4);
    if (p.comboT <= 0) p.combo = 0;
    const step = p.combo, mult = [0.85, 0.85, 1.25][step];
    for (const e of enemiesInArc(1.9, ARC(126), a)) damageEnemy(e, heroHit(mult, 'NONE'));
    slashFx(ARC(126), 1.9, step === 2 ? '#ffd75a' : '#fff1c4');
    if (step === 2) shoot({ kind: 'crescent', a, speed: 12, range: 7, r: 0.55, pierce: true, mult: 0.75, tag: 'HOLY' });
    p.combo = (step + 1) % 3; p.comboT = 1.1;
  },
  JUDGMENT_LANCE() {
    const p = P(), a = face(9), [ex, ey] = G.area.travel(p.x, p.y, a, 9, 0.1);
    for (const e of liveEnemies()) if (distToSeg(e.x, e.y, p.x, p.y, ex, ey) <= 0.45 + e.r) damageEnemy(e, heroHit(1.64, 'HOLY'));
    addFx('beam', p.x, p.y - 0.5, { x2: ex, y2: ey - 0.5, color: '#ffe680', w: 0.5, max: 0.35 });
  },
  SANCTUARY_WARD() { const p = P(); G.ward = { x: p.x, y: p.y, t: 6, pulse: 0.5 }; addFx('ring', p.x, p.y, { r: 3, color: '#ffe680', max: 0.5 }); },
  PAW_STEP_DASH() { startDash(5, 0.22); addFx('blink', P().x, P().y, { color: '#ffd28a', max: 0.3 }); },
  VOID_BOLT() { const a = face(10); shoot({ kind: 'void', a, speed: 11, range: 10, r: 0.32, pierce: true, mult: 1.0, tag: 'SHADOW' }); },
  BRAMBLE_HEX() {
    const p = P(), t = nearestEnemy(8); face(8);
    const [x, y] = t ? [t.x, t.y] : G.area.travel(p.x, p.y, p.facing, 4);
    G.area.fields.push({ kind: 'hex', x, y, r: 2.2, t: 4, max: 4, tick: 0.5 });
  },
  SOUL_SIPHON() {
    const p = P(); let total = 0;
    for (const e of enemiesInRadius(p.x, p.y, 3.2)) total += damageEnemy(e, heroHit(1.3, 'SHADOW'));
    heal(total * 0.35); if (total > 0) addFloat(p.x, p.y - 1.6, `+${Math.round(total * 0.35)}`, '#5fe07a');
    addFx('ring', p.x, p.y, { r: 3.2, color: '#a070ff', max: 0.45, fill: true });
  },
  BURROW_BLINK() {
    const p = P(), a = p.moving ? Math.atan2(p.vy, p.vx) : face(8), [x, y] = G.area.travel(p.x, p.y, a, 5.5, p.r);
    addFx('blink', p.x, p.y, { color: '#8a6a4a', max: 0.4 }); p.x = x; p.y = y; p.invuln = 0.25; addFx('blink', x, y, { color: '#8a6a4a', max: 0.4 });
  },
  HEAVY_PAW_SMASH() {
    const p = P(), a = face(2.4), hits = enemiesInArc(2.0, ARC(140), a).sort((u, v) => hyp(u.x - p.x, u.y - p.y) - hyp(v.x - p.x, v.y - p.y)).slice(0, 3);
    for (const e of hits) { damageEnemy(e, heroHit(1.25, 'HEAVY')); if (!e.boss) knock(e, Math.atan2(e.y - p.y, e.x - p.x), 1.2); }
    if (hits.length) addRage(8 + 5 * (hits.length - 1));
    slashFx(ARC(140), 2.0, '#ffb070');
  },
  FLUFF_CYCLONE() { const p = P(); p.cycPow = p.rage; p.rage = 0; p.cyclone = 3; p.cycPulse = 0; },
  STUFFING_ROAR() {
    const p = P(); let n = 0;
    for (const e of enemiesInRadius(p.x, p.y, 5.5)) {
      if (e.boss || !G.area.los(p.x, p.y, e.x, e.y)) continue;
      const a = Math.atan2(p.y - e.y, p.x - e.x), d = hyp(p.x - e.x, p.y - e.y) - (1.3 + e.r);
      if (d > 0) { const [x, y] = G.area.travel(e.x, e.y, a, d, e.r); e.x = x; e.y = y; }
      e.stunT = Math.max(e.stunT, 0.5); aggro(e); n++;
    }
    p.shield = G.stats.maxHp * 0.4; p.shieldT = 6; p.thornsT = 6; addRage(10 + 4 * n);
    addFx('ring', p.x, p.y, { r: 5.5, color: '#e8752a', max: 0.5 });
  },
  BELLY_FLOP_LEAP() {
    startDash(5, 0.45, { leap: true, onEnd: () => {
      const p = P();
      for (const e of enemiesInRadius(p.x, p.y, 2.2)) { damageEnemy(e, heroHit(1.5, 'HEAVY')); if (!e.boss) e.stunT = Math.max(e.stunT, 1); }
      addFx('ring', p.x, p.y, { r: 2.2, color: '#d9a066', max: 0.4, fill: true });
    } });
  },
  VIPER_SLASH() {
    const p = P(), a = face(2.2);
    const hits = enemiesInArc(1.75, ARC(100), a);
    for (let k = 0; k < 2; k++) for (const e of hits) {
      const hit = heroHit(0.55, 'NONE', { critMul: 1.95 });
      damageEnemy(e, hit); if (R() < 0.3) applyVenom(e, hit.amt);
    }
    slashFx(ARC(100), 1.75, '#d6b3ff');
  },
  FAN_OF_THORNS() {
    const a = face(8);
    for (let k = -2; k <= 2; k++) shoot({ kind: 'knife', a: a + k * ARC(15), speed: 13, range: 7.5, r: 0.25, pierce: false, mult: 0.75, venom: true, slow: 0.7 });
  },
  SMOKE_AND_CLOAK() { const p = P(); G.smoke = { x: p.x, y: p.y, t: 4 }; p.cloakT = 3; p.sureCrit = true; p.sinceSmoke = 0; },
  SHADOW_STEP_LUNGE() {
    const p = P(), t = nearestEnemy(6), a = t && !p.moving ? Math.atan2(t.y - p.y, t.x - p.x) : (p.moving ? Math.atan2(p.vy, p.vx) : face(6));
    const [ex, ey] = G.area.travel(p.x, p.y, a, 5, p.r);
    for (const e of liveEnemies()) if (distToSeg(e.x, e.y, p.x, p.y, ex, ey) <= 0.65 + e.r) damageEnemy(e, heroHit(1.4, 'NONE', { critMul: 1.95 }));
    addFx('beam', p.x, p.y - 0.5, { x2: ex, y2: ey - 0.5, color: '#b58cff', w: 0.35, max: 0.25 });
    startDash(hyp(ex - p.x, ey - p.y) || 0.1, 0.22, { angle: a }); p.lungeEvaT = 2.2;
  },
};
function shoot(o) {
  const p = P();
  G.area.projectiles.push({ kind: o.kind, x: p.x + Math.cos(o.a) * 0.4, y: p.y + Math.sin(o.a) * 0.4, vx: Math.cos(o.a) * o.speed, vy: Math.sin(o.a) * o.speed,
    range: o.range, trav: 0, r: o.r, pierce: o.pierce, mult: o.mult, tag: o.tag || 'NONE', hostile: false, hit: new Set(), venom: o.venom, slow: o.slow, a: o.a });
}
function applyVenom(e, hit) { e.venom = Math.min(5, e.venom + 1); e.venomT = 4; e.venomDmg = Math.max(e.venomDmg, hit * 0.18); }
function applySlow(e, f, t) { if (f < e.slowF || e.slowT <= 0) e.slowF = f; e.slowT = Math.max(e.slowT, t); }
function knock(e, a, d) { const [x, y] = G.area.travel(e.x, e.y, a, d, e.r); e.x = x; e.y = y; }

// ---------- creatures ----------
function aggro(e) {
  if (e.dead) return;
  if (e.state === 'idle' || e.state === 'return') e.state = 'chase';
  if (e.group) for (const o of G.area.enemies) if (!o.dead && o.group === e.group && o.state === 'idle') o.state = 'chase';
}
function damageEnemy(e, hit, o = {}) {
  if (!e || e.dead || e.veil > 0) return 0;
  const p = P();
  let amt = mitigate(hit.amt, e.armour) * gapDealt(e.lvl, H().level);
  amt = Math.max(1, amt);
  e.hp -= amt; e.hitFlash = 0.14; e.calm = 0;
  if (e.state !== 'charge' && e.state !== 'chargeWind') { if (e.state === 'idle' || e.state === 'return') aggro(e); }
  if (!o.quiet) addFloat(e.x + (R() - 0.5) * 0.4, e.y - e.T.h - 0.1, Math.round(amt) + (hit.crit ? '!' : ''), hit.crit ? '#ffd23a' : o.color || '#fff', hit.crit ? 1.35 : 1);
  if (G.stats.lifeOnHit && !o.dot) heal(G.stats.lifeOnHit);
  p.sinceCombat = 0;
  if (e.hp <= 0) killEnemy(e);
  return amt;
}
function killEnemy(e) {
  const h = H(), p = P(), a = G.area;
  e.dead = true; e.hp = 0; e.deadT = 0;
  if (e.champ && e.champ.mods.includes('MOLTEN')) a.hazards.push({ kind: 'nova', x: e.x, y: e.y, r: 2.2, fuse: 0.9, max: 0.9, dmg: e.dmg * 4, lvl: e.lvl, color: '#ff7a1a' });
  if (e.minion) return;
  let xp = e.T.xp * xpScale(e.lvl) * (e.champ ? (e.champ.rank === 'RARE' ? 4 : 2) : 1);
  if (e.rift) xp *= Math.pow(e.lvl / e.T.level, 1.4);
  if (h.level - e.lvl > 6) xp *= 0.3;
  if (xp > 0) { gainXp(xp); addFloat(e.x, e.y - e.T.h - 0.5, `+${Math.round(xp)} XP`, '#e8c547', 0.8); }
  p.kills++; if (p.kills % 3 === 0 && h.flask < 3) h.flask++;
  const rg = a.region;
  if (rg && !e.rift) {
    if (e.T.boss || e.T.mini && e === a.boss) {
      h.ledger.boss[rg] = true;
      if (h.quests[rg] === 'active') h.qb[rg] = true;
    } else {
      h.ledger.kills[rg] = (h.ledger.kills[rg] || 0) + 1;
      if (h.quests[rg] === 'active') h.qk[rg] = (h.qk[rg] || 0) + 1;
    }
    const before = h.quests[rg]; refreshQuest(h, rg);
    if (before === 'active' && h.quests[rg] === 'ready') toast(`Quest complete: ${QUESTS[rg].title}. Return to Elder Aldous.`);
    if (e.T.warden && !h.keys[rg]) { h.keys[rg] = true; a.gateOpen = true; banner('Lair Seal Key', `${e.T.name.split(',')[0]} dropped the key: the boss door stands open.`); }
    if (e === a.boss) {
      if (CROWN_SHARD[rg]) banner(CROWN_SHARD[rg], 'A Cursed Shard of the Sun-Seed Crown is yours.');
      else banner(`${e.T.name} falls!`, rg === 'briar' ? 'He carried a waystone key: the Abbey Causeway stone wakes.' : 'The way to the Abbey is open.');
      openTownPortal(e);
      p.hp = G.stats.maxHp; h.flask = 3;
    }
  }
  if (e.rift && a.id === 'rift') riftKill(e);
  dropLoot(e);
  G.dirty = true;
}
function openTownPortal(e) {
  const a = G.area, p = P();
  for (let k = 0; k < 16; k++) {
    const ang = Math.atan2(e.y - p.y, e.x - p.x) + k * TAU / 16;
    for (let d = 4; d <= 6.5; d += 0.5) {
      const x = e.x + Math.cos(ang) * d, y = e.y + Math.sin(ang) * d;
      if (!a.blocked(x, y, 0.6) && a.los(e.x, e.y, x, y)) { a.npcs.push({ kind: 'townportal', x, y, name: 'Golden Town Portal', r: 0, portal: true }); return; }
    }
  }
  a.npcs.push({ kind: 'townportal', x: e.x, y: e.y + 1.5, name: 'Golden Town Portal', r: 0, portal: true });
}
function dropAt(e, d) { const a = R() * TAU, r = 0.4 + R() * 1.2; let x = e.x + Math.cos(a) * r, y = e.y + Math.sin(a) * r; if (G.area.blocked(x, y, 0.2)) { x = e.x; y = e.y; } d.x = x; d.y = y; d.t = 0; G.area.drops.push(d); }
function dropLoot(e) {
  const h = H(), a = G.area, mf = (P().buff && P().buff.kind === 'Fortune' ? 60 : 0) + (e.boss ? 20 : 0);
  const rift = e.rift && a.plan, ilvl = rift ? riftItemLevel(a.plan.tier) : e.lvl, qty = rift ? 1 + masteryPct(h) / 100 : 1;
  const find = 1 + G.stats.findPct / 100 * (P().buff && P().buff.kind === 'Fortune' ? 2 : 1);
  const item = (o) => dropAt(e, { kind: 'item', item: rollLoot(h, ilvl, Object.assign({ mf }, o)) });
  const gold = (n) => dropAt(e, { kind: 'gold', amount: Math.max(1, Math.round(n * find)) });
  const shards = (n) => dropAt(e, { kind: 'shards', amount: Math.max(1, Math.round(n * find * qty)) });
  const orb = (k) => dropAt(e, { kind: 'orb', orb: k });
  const guardian = rift && e === a.guardian;
  if (e.boss || guardian) {
    const n = ri(3, 4) + (guardian && a.plan.empowered ? 1 : 0);
    for (let i = 0; i < n; i++) item({ minRarity: i === 0 ? 'RARE' : i === 1 ? 'MAGIC' : 'NORMAL', setChance: 0.08 });
    gold(40 + e.lvl * 12); shards(4 + e.lvl);
    const orbs = guardian ? Math.round((3 + (a.plan.empowered ? 2 : 0)) * qty) : 2;
    for (let i = 0; i < orbs; i++) orb(guardian ? weighted(BOOSTED_ORB) : randomOrb());
    if (guardian) { const regals = ri(1, 2) + (a.plan.empowered ? 1 : 0) + Math.floor(a.plan.tier / 10); for (let i = 0; i < regals; i++) orb('REGAL'); }
    if (R() < 0.25) orb('EXALT');
    if (guardian && R() < 0.17 + 0.02 * a.plan.tier) dropAt(e, { kind: 'item', item: makeParody(h, ilvl) });
    if (guardian && R() < 0.25) dropAt(e, { kind: 'item', item: makeItem(h, pick(SLOTS), 'RELIC', ilvl) });
    return;
  }
  if (e.champ && e.champ.rank === 'RARE') {
    item({ minRarity: 'MAGIC', setChance: 0.04 }); item({ setChance: 0.04 });
    orb(rift ? weighted(RIFT_CHAMPION_ORB) : randomOrb()); if (R() < 0.06) orb('EXALT');
    gold(10 + e.lvl * 4);
    if (e.T.warden || e.T.mini) item({ minRarity: 'RARE' });
    return;
  }
  if (e.champ) {
    if (R() < 0.5 * qty) item({ setChance: 0.012 });
    if (R() < 0.25) orb(rift ? weighted(RIFT_CHAMPION_ORB) : randomOrb());
    if (R() < 0.5) gold(4 + e.lvl * 2);
    return;
  }
  if (R() < e.T.loot * 0.41 * (rift ? 1.4 : 1) * qty) item({});
  if (R() < 0.4) gold(1 + e.lvl * 1.5 + R() * e.lvl);
  if (R() < 0.04 * 0.65) orb(randomOrb());
  if (R() < 0.05 * qty) shards(1 + (e.lvl / 4) | 0);
}

/** Simple steering: straight at the goal, else the first open detour. */
function stepToward(e, tx, ty, speed, dt) {
  const a0 = Math.atan2(ty - e.y, tx - e.x), step = speed * dt, a = G.area;
  for (const off of [0, 0.6, -0.6, 1.2, -1.2, 1.8, -1.8]) {
    const ang = a0 + off * (e.steer || 1), nx = e.x + Math.cos(ang) * step, ny = e.y + Math.sin(ang) * step;
    if (!a.blocked(nx, ny, e.r * 0.85) && !touchesHero(e, nx, ny)) { e.x = nx; e.y = ny; e.facing = Math.cos(ang) >= 0 ? 0 : Math.PI; if (off) e.steer = off > 0 ? 1 : -1; return true; }
  }
  e.stuck = (e.stuck || 0) + dt; return false;
}
function touchesHero(e, x, y) { const p = P(); return !p.dead && hyp(x - p.x, y - p.y) < e.r + p.r - 0.02; }
function enemyWindup(e) {
  e.state = 'windup'; e.windT = e.T.windup * (e.cdMul || 1); e.sinceAction = 0;
}
function enemyStrike(e) {
  const p = P(), d = hyp(p.x - e.x, p.y - e.y);
  if (e.T.ranged) {
    const a = Math.atan2(p.y - e.y, p.x - e.x);
    G.area.projectiles.push({ kind: e.key === 'VANE_SHADOW' ? 'shadow' : e.key === 'CINDER_ELEMENTAL' ? 'ember' : e.key === 'CANDLE_WRAITH' ? 'wisp' : e.key === 'OWL_MAGUS' ? 'arcane' : 'spit',
      x: e.x + Math.cos(a) * 0.5, y: e.y - 0.1 + Math.sin(a) * 0.5, vx: Math.cos(a) * 7, vy: Math.sin(a) * 7, range: e.T.range + 3, trav: 0, r: 0.28, hostile: true, dmg: e.dmg, lvl: e.lvl, src: e });
  } else if (d <= e.T.range + e.r + p.r + 0.35) {
    hurtHero(e.dmg, { lvl: e.lvl, src: e, boss: e.boss });
  }
  e.sinceAction = 0;
  e.atkCd = e.T.cd * (e.cdMul || 1);
  e.state = 'chase';
}
function updateEnemies(dt) {
  const a = G.area, p = P();
  for (const e of a.enemies) {
    if (e.dead) { e.deadT += dt; continue; }
    e.hitFlash = Math.max(0, e.hitFlash - dt); e.sinceAction += dt; e.atkCd -= dt; e.bossT -= dt;
    if (e.slowT > 0) { e.slowT -= dt; if (e.slowT <= 0) e.slowF = 1; }
    if (e.venom > 0) {
      e.venomT -= dt; e.venomTick -= dt;
      if (e.venomTick <= 0) { e.venomTick = 0.5; damageEnemy(e, { amt: e.venomDmg * e.venom * 0.5 * (1 + e.armour / (e.armour + 6 * e.venomDmg + 1)), crit: false }, { color: '#7be86a', dot: true }); }
      if (e.venomT <= 0) { e.venom = 0; e.venomDmg = 0; }
      if (e.dead) continue;
    }
    if (G.smoke && hyp(e.x - G.smoke.x, e.y - G.smoke.y) < 3 + e.r) applySlow(e, 0.6, 0.3);
    if (e.champ && e.champ.mods.includes('ARCANE') && e.state !== 'idle') {
      e.arcaneT -= dt;
      if (e.arcaneT <= 0) { e.arcaneT = 3.2; a.hazards.push({ kind: 'circle', x: p.x + (R() - 0.5), y: p.y + (R() - 0.5), r: 1.3, fuse: 1.1, max: 1.1, dmg: e.dmg * 1.2, lvl: e.lvl, color: '#6fa8ff' }); }
    }
    if (e.champ && e.champ.mods.includes('MOLTEN') && e.state === 'chase') {
      e.molten -= dt;
      if (e.molten <= 0) { e.molten = 0.35; a.fields.push({ kind: 'fire', x: e.x, y: e.y, r: 0.55, t: 2.2, max: 2.2, dps: e.dmg * 1.2, lvl: e.lvl, hostile: true }); }
    }
    if (e.veil > 0) {
      e.veil -= dt;
      if (e.veil <= 0) { e.x = e.vx2; e.y = e.vy2; addFx('smoke', e.x, e.y, { color: '#8a5ad0', max: 0.6, r: 1.4 }); }
      continue;
    }
    if (e.stunT > 0) { e.stunT -= dt; continue; }
    const spd = e.speed * e.slowF * (e.state === 'return' ? 1.3 : 1);
    const d = hyp(p.x - e.x, p.y - e.y);
    switch (e.state) {
      case 'idle': {
        e.wander -= dt;
        if (e.wander <= 0) { e.wander = 2 + R() * 3; e.wx = e.hx + (R() - 0.5) * 2; e.wy = e.hy + (R() - 0.5) * 2; }
        if (e.wx !== undefined && hyp(e.wx - e.x, e.wy - e.y) > 0.2 && !e.T.boss) stepToward(e, e.wx, e.wy, spd * 0.35, dt);
        if (!p.dead && a.id !== 'town' && d < e.T.aggro && a.los(e.x, e.y, p.x, p.y)) aggro(e);
        break;
      }
      case 'chase': {
        if (p.dead) { e.state = 'return'; break; }
        const leash = e.boss ? 15.4 : 18.2;
        if (!e.minion && hyp(e.x - e.hx, e.y - e.hy) > leash && !e.rift) { e.state = 'return'; e.calm = 0; break; }
        if (e.boss || e.rift && e === a.guardian) { if (bossThink(e, d, dt)) break; }
        const inReach = e.T.ranged ? d <= e.T.range && a.los(e.x, e.y, p.x, p.y) : d <= e.T.range + e.r + p.r + 0.1;
        if (inReach && e.atkCd <= 0) { e.facing = p.x >= e.x ? 0 : Math.PI; enemyWindup(e); break; }
        if (e.T.ranged && d < 3.5 && inReach) { stepToward(e, e.x - (p.x - e.x), e.y - (p.y - e.y), spd * 0.7, dt); e.facing = p.x >= e.x ? 0 : Math.PI; }
        else if (!inReach) stepToward(e, p.x, p.y, spd, dt);
        else e.facing = p.x >= e.x ? 0 : Math.PI;
        break;
      }
      case 'windup': e.windT -= dt; if (e.windT <= 0) enemyStrike(e); break;
      case 'chargeWind': e.windT -= dt; if (e.windT <= 0) { e.state = 'charge'; e.chargeLeft = e.chargeLen; e.chargeHit = false; } break;
      case 'charge': {
        const step = 11 * dt, nx = e.x + Math.cos(e.chargeA) * step, ny = e.y + Math.sin(e.chargeA) * step;
        if (a.blocked(nx, ny, e.r * 0.8) || e.chargeLeft <= 0) { e.state = 'chase'; e.atkCd = 0.8; break; }
        e.x = nx; e.y = ny; e.chargeLeft -= step;
        if (!e.chargeHit && hyp(p.x - e.x, p.y - e.y) < e.r + p.r + 0.3) { e.chargeHit = true; hurtHero(e.dmg * 2.4, { lvl: e.lvl, src: e, boss: true }); }
        break;
      }
      case 'return': {
        e.calm += dt;
        if (e.calm > 2.5) e.hp = Math.min(e.maxHp, e.hp + e.maxHp * 0.08 * dt);
        if (!stepToward(e, e.hx, e.hy, spd, dt) && e.stuck > 6) { e.x = e.hx; e.y = e.hy; }
        if (hyp(e.x - e.hx, e.y - e.hy) < 0.5) { e.state = 'idle'; e.stuck = 0; }
        break;
      }
    }
  }
  // Separation: creatures never overlap one another or the hero (solid bodies).
  const live = a.enemies.filter((e) => !e.dead && e.veil <= 0);
  for (let i = 0; i < live.length; i++) for (let j = i + 1; j < live.length; j++) {
    const u = live[i], v = live[j], dx = v.x - u.x, dy = v.y - u.y, dd = hyp(dx, dy), m = (u.r + v.r) * 0.9;
    if (dd > 0.001 && dd < m) {
      const push = (m - dd) / 2, nx = dx / dd, ny = dy / dd;
      if (!a.blocked(u.x - nx * push, u.y - ny * push, u.r * 0.8)) { u.x -= nx * push; u.y -= ny * push; }
      if (!a.blocked(v.x + nx * push, v.y + ny * push, v.r * 0.8)) { v.x += nx * push; v.y += ny * push; }
    }
  }
}
function liveMinions(key) { return G.area.enemies.filter((m) => !m.dead && m.minion && m.key === key).length; }
function summon(e, key, n, o = {}) {
  for (let i = 0; i < n; i++) {
    if (liveMinions(key) >= (o.cap || 6)) return;
    const ang = R() * TAU, [x, y] = G.area.travel(e.x, e.y, ang, 2 + R() * 1.5, 0.4);
    const m = spawnEnemy(G.area, key, x, y, { minion: true, lvl: o.lvl || ENEMY[key].level, hpMul: o.hpMul || 1, group: 0, alpha: o.alpha });
    m.state = 'chase'; m.rift = e.rift; m.hx = e.hx; m.hy = e.hy;
    addFx('smoke', x, y, { color: o.smoke || '#5a7a3a', max: 0.5, r: 0.9 });
  }
}
function slam(e, kind, x, y, r, fuse, color, o = {}) {
  G.area.hazards.push(Object.assign({ kind: o.nova ? 'nova' : 'circle', x, y, r, fuse, max: fuse, dmg: bossSlamHit(kind, e.lvl) * (o.share || 1), lvl: e.lvl, color, boss: true }, o));
  e.sinceAction = 0;
}
/** Boss signatures; returns true when it consumed the boss's turn. */
function bossThink(e, d, dt) {
  const p = P(), a = G.area, hpf = e.hp / e.maxHp, k = e.key;
  if (k === 'GRIMFANG') {
    e.chargeT -= dt;
    if (e.chargeT <= 0) {
      e.chargeT = 4.5 + R() * 4; e.state = 'chargeWind'; e.windT = 0.65; e.chargeA = Math.atan2(p.y - e.y, p.x - e.x);
      const [ex, ey] = a.travel(e.x, e.y, e.chargeA, 12, e.r * 0.8); e.chargeLen = hyp(ex - e.x, ey - e.y);
      e.tele = { x2: ex, y2: ey, t: 0.65 }; e.sinceAction = 0; return true;
    }
    e.summonT -= dt;
    if (e.summonT <= 0) { e.summonT = 11; summon(e, 'BRIAR_RAT', ri(2, 3), { lvl: e.lvl - 2 }); }
    while (e.thresholds.length && hpf < e.thresholds[0]) { e.thresholds.shift(); summon(e, 'BRIAR_RAT', 3, { lvl: e.lvl - 2 }); }
    if (d < 2.8 && e.bossT <= 0) { e.bossT = 5.5; slam(e, 'BLIGHT_SLAM', e.x, e.y, 2.6, 0.9, '#8fd14f'); }
  } else if (k === 'ABBOT_HOLLOWBONE') {
    if (d < 3.2 && e.bossT <= 0) { e.bossT = 5; slam(e, 'BONE_NOVA', e.x, e.y, 3.4, 1.0, '#e8e0c8', { nova: true }); }
    e.ringT -= dt;
    if (d > 3.2 && e.ringT <= 0) {
      const rate = hpf > 0.5 ? 4.5 : hpf > 0.25 ? 3.4 : 0.9, n = hpf > 0.5 ? 1 : hpf > 0.25 ? 2 : 1;
      e.ringT = rate;
      for (let i = 0; i < n; i++) slam(e, 'SHADOW_SLAM', p.x + (i ? (R() - 0.5) * 2 : 0), p.y + (i ? (R() - 0.5) * 2 : 0), 1.9, 1.3, '#c9c0ff', { share: 0.7 });
    }
  } else if (k === 'FOREMAN_IRONWHISKER') {
    e.vortexT -= dt;
    if (e.vortexT <= 0 && !a.hazards.some((h) => h.kind === 'vortex')) {
      e.vortexT = hpf < 0.3 ? 6.5 : 8.5;
      a.hazards.push({ kind: 'vortex', x: e.x, y: e.y, R0: 12, rad: 12, fuse: 0.8, max: 0.8, life: 2.4, t: 0, rot: R() * TAU, dmg: bossSlamHit('SCRAP_VORTEX', e.lvl), lvl: e.lvl, hit: false, boss: true });
      e.sinceAction = 0;
    }
    if (e.bossT <= 0) {
      e.bossT = 3.6;
      for (let i = 0; i < 3; i++) slam(e, 'SLAG', p.x + (R() - 0.5) * 3, p.y + (R() - 0.5) * 3, 1.25, 1.1, '#ff7a1a', { pool: true, share: 0.45 });
    }
  } else if (k === 'INQUISITOR_VANE') {
    e.stepT -= dt;
    if (e.stepT <= 0) {
      e.stepT = 7 + R() * 3; e.veil = 0.5;
      const ang = R() * TAU, dist = 4 + R() * 5.5; let [x, y] = a.travel(p.x, p.y, ang, dist, e.r);
      e.vx2 = x; e.vy2 = y; addFx('smoke', e.x, e.y, { color: '#8a5ad0', max: 0.6, r: 1.4 }); return true;
    }
    while (e.clones.length && hpf < e.clones[0]) { e.clones.shift(); summon(e, 'VANE_SHADOW', 2, { lvl: e.lvl - 2, cap: 4, alpha: 0.5, smoke: '#8a5ad0', hpMul: e.rift ? 1.5 : 1 }); }
    if (d < 3.2 && e.bossT <= 0) { e.bossT = 5; slam(e, 'RADIANT_NOVA', e.x, e.y, 3.4, 1.0, '#fff0a0', { nova: true }); }
    e.ringT -= dt;
    if (d > 3.5 && e.ringT <= 0) { e.ringT = 3.6; slam(e, 'JUDGEMENT', p.x, p.y, 1.6, 1.1, '#fff6c0'); }
  }
  return false;
}

// ---------- projectiles, hazards, fields ----------
function updateProjectiles(dt) {
  const a = G.area, p = P();
  for (const pr of a.projectiles.slice()) {
    if (pr.dead) continue;
    const sx = pr.vx * dt, sy = pr.vy * dt;
    pr.x += sx; pr.y += sy; pr.trav += hyp(sx, sy);
    if (pr.trav > pr.range || a.solid(pr.x, pr.y)) { pr.dead = true; continue; }
    if (pr.hostile) {
      if (!p.dead && hyp(p.x - pr.x, p.y - 0.4 - pr.y) < p.r + pr.r + 0.1) { pr.dead = true; hurtHero(pr.dmg, { lvl: pr.lvl, src: pr.src }); }
      continue;
    }
    for (const e of a.enemies) {
      if (e.dead || e.veil > 0 || pr.hit.has(e.id)) continue;
      if (hyp(e.x - pr.x, e.y - pr.y) < e.r + pr.r) {
        pr.hit.add(e.id);
        const hit = heroHit(pr.mult, pr.tag); damageEnemy(e, hit);
        if (pr.venom) applyVenom(e, hit.amt);
        if (pr.slow) applySlow(e, pr.slow, 2.5);
        if (!pr.pierce) { pr.dead = true; break; }
      }
    }
  }
  a.projectiles = a.projectiles.filter((q) => !q.dead);
}
function inVortexGap(h, ang) {
  for (let i = 0; i < 3; i++) if (Math.abs(angDiff(h.rot + i * TAU / 3, ang)) < 0.375) return true;
  return false;
}
function updateHazards(dt) {
  const a = G.area, p = P();
  for (const h of a.hazards.slice()) {
    if (h.kind === 'vortex') {
      if (h.fuse > 0) { h.fuse -= dt; continue; }
      const prev = h.rad; h.t += dt; h.rad = lerp(h.R0, 0.9, Math.min(1, h.t / h.life));
      const d = hyp(p.x - h.x, p.y - h.y);
      if (!h.hit && d <= prev + p.r && d >= h.rad - p.r && !inVortexGap(h, Math.atan2(p.y - h.y, p.x - h.x))) { if (hurtHero(h.dmg, { lvl: h.lvl, boss: true, hazard: true }) > 0) h.hit = true; }
      if (h.t >= h.life) h.dead = true;
      continue;
    }
    h.fuse -= dt;
    if (h.fuse <= 0) {
      h.dead = true;
      if (hyp(p.x - h.x, p.y - h.y) <= h.r + p.r * 0.5) hurtHero(h.dmg, { lvl: h.lvl, boss: h.boss, hazard: true });
      addFx(h.kind === 'nova' ? 'ring' : 'burst', h.x, h.y, { r: h.r, color: h.color, max: 0.35, fill: true });
      if (h.pool) a.fields.push({ kind: 'fire', x: h.x, y: h.y, r: h.r * 0.9, t: 4, max: 4, dps: refHeroHp(h.lvl) * 0.12, lvl: h.lvl, hostile: true });
    }
  }
  a.hazards = a.hazards.filter((h) => !h.dead);
}
function updateFields(dt) {
  const a = G.area, p = P();
  for (const f of a.fields) {
    f.t -= dt;
    if (f.hostile) {
      if (hyp(p.x - f.x, p.y - f.y) < f.r && !p.dead && !(p.dash && p.dash.invuln)) {
        f.acc = (f.acc || 0) + f.dps * dt;
        if (f.acc > f.dps * 0.25) { hurtHero(f.acc, { lvl: f.lvl, hazard: true }); f.acc = 0; }
      }
      continue;
    }
    if (f.kind === 'hex') {
      for (const e of enemiesInRadius(f.x, f.y, f.r)) applySlow(e, 0.5, 0.3);
      f.tick -= dt;
      if (f.tick <= 0) { f.tick = 0.5; for (const e of enemiesInRadius(f.x, f.y, f.r)) damageEnemy(e, heroHit(0.32, 'SHADOW', { allowSure: false }), { color: '#c9a0ff', dot: true }); }
    }
  }
  a.fields = a.fields.filter((f) => f.t > 0);
  if (G.ward) {
    const w = G.ward; w.t -= dt; w.pulse -= dt;
    if (w.pulse <= 0) {
      w.pulse = 0.5;
      for (const e of enemiesInRadius(w.x, w.y, 3)) damageEnemy(e, heroHit(0.45, 'HOLY', { allowSure: false }), { color: '#ffe680' });
      if (hyp(p.x - w.x, p.y - w.y) < 3) heal(G.stats.maxHp * 0.009);
    }
    if (w.t <= 0) G.ward = null;
  }
  if (G.smoke) { G.smoke.t -= dt; if (G.smoke.t <= 0) G.smoke = null; }
}

// ---------- the hero's frame ----------
function moveVector() {
  const inp = G.input, k = KEYS;
  let x = (k.right ? 1 : 0) - (k.left ? 1 : 0), y = (k.down ? 1 : 0) - (k.up ? 1 : 0);
  if (STICK.active) { x = STICK.dx; y = STICK.dy; }
  if (x || y) { inp.moveTo = null; inp.target = null; const m = Math.min(1, hyp(x, y)); const l = hyp(x, y) || 1; return [x / l * m, y / l * m]; }
  const p = P();
  if (inp.target && !inp.target.dead) {
    const t = inp.target, d = hyp(t.x - p.x, t.y - p.y);
    const reach = t.npc ? TALK_RADIUS * 0.8 : attackReach();
    if (d > reach + (t.r || 0)) return [(t.x - p.x) / d, (t.y - p.y) / d];
    if (t.npc) { inp.target = null; interactWith(t); return [0, 0]; }
    useSkill(0);
    if (!inp.attackHold) inp.target = null;
    return [0, 0];
  }
  if (inp.moveTo) {
    const [tx, ty] = inp.moveTo, d = hyp(tx - p.x, ty - p.y);
    if (d < 0.15) { inp.moveTo = null; return [0, 0]; }
    return [(tx - p.x) / d, (ty - p.y) / d];
  }
  return [0, 0];
}
function attackReach() { const c = H().cls; return c === 'WARLOCK' ? 8 : c === 'GUARDIAN' ? 1.6 : c === 'WEASEL' ? 1.4 : 1.6; }
function heroBlocked(x, y) {
  const a = G.area, p = P();
  if (a.blocked(x, y, p.r)) return true;
  if (p.dash) return false;
  for (const e of a.enemies) if (!e.dead && e.veil <= 0 && hyp(e.x - x, e.y - y) < e.r + p.r - 0.05 && hyp(e.x - x, e.y - y) < hyp(e.x - p.x, e.y - p.y)) return true;
  return false;
}
function updateHero(dt) {
  const p = P(), h = H(), s = G.stats, c = CLASSES[h.cls];
  if (p.dead) { G.deadT -= dt; if (G.deadT <= 0) respawnHero(); return; }
  for (let i = 0; i < 4; i++) p.cds[i] = Math.max(0, p.cds[i] - dt);
  p.comboT -= dt; p.hurtFlash = Math.max(0, p.hurtFlash - dt); p.sinceAction += dt; p.sinceSmoke += dt; p.sinceCombat += dt;
  p.invuln = Math.max(0, p.invuln - dt); p.chillT -= dt; p.cloakT -= dt; p.lungeEvaT -= dt; p.shieldT -= dt; p.thornsT -= dt;
  if (p.shieldT <= 0) p.shield = 0;
  if (p.buff) { p.buff.t -= dt; if (p.buff.t <= 0) p.buff = null; }
  if (!c.rage) p.mana = Math.min(s.maxMana, p.mana + c.regen * (2.5 + 0.02 * s.maxMana) * dt);
  else if (p.sinceCombat > 3) p.rage = Math.max(0, p.rage - 15 * dt);
  if (G.input.attack || KEYS.attack) useSkill(0);
  // movement
  let [mx, my] = moveVector();
  if (p.dash) {
    const d = p.dash, nx = p.x + d.vx * dt, ny = p.y + d.vy * dt;
    if (!G.area.blocked(nx, p.y, p.r)) p.x = nx;
    if (!G.area.blocked(p.x, ny, p.r)) p.y = ny;
    d.t -= dt; p.moving = true;
    if (d.t <= 0) { p.dash = null; if (d.onEnd) d.onEnd(); }
  } else {
    const speed = c.move * (1 + clamp(s.moveSpeedPct, -50, 100) / 100) * (p.chillT > 0 ? 0.6 : 1) * (p.buff && p.buff.kind === 'Haste' ? 1.3 : 1);
    p.moving = !!(mx || my);
    if (p.moving) {
      p.vx = mx; p.vy = my;
      const nx = p.x + mx * speed * dt, ny = p.y + my * speed * dt;
      if (!heroBlocked(nx, p.y)) p.x = nx;
      if (!heroBlocked(p.x, ny)) p.y = ny;
      if (p.sinceAction > 0.3) p.facing = Math.atan2(my, mx);
      p.walkT += dt;
    }
  }
  if (p.cyclone > 0) {
    p.cyclone -= dt; p.cycPulse -= dt;
    if (p.cycPulse <= 0) {
      p.cycPulse = 0.3;
      for (const e of enemiesInRadius(p.x, p.y, 2.4)) damageEnemy(e, heroHit(0.55 * (0.7 + 0.9 * p.cycPow / 100), 'HEAVY', { allowSure: false }));
    }
    p.sinceAction = 0;
  }
  // currency magnet and auto-pickup
  const a = G.area, rad = MAGNET;
  for (const d of a.drops) {
    d.t += dt;
    if (d.kind === 'item' || d.t < 0.4) continue;
    const dd = hyp(p.x - d.x, p.y - d.y);
    if (dd < rad) { const sp = 9 * dt; d.x += (p.x - d.x) / dd * Math.min(sp, dd); d.y += (p.y - d.y) / dd * Math.min(sp, dd); }
    if (dd < 0.5) collect(d);
  }
  a.drops = a.drops.filter((d) => !d.taken);
  // area triggers
  if (a.id === 'town' && p.x > 25.2) enterArea('briar');
  if (a.region && a.bossRoom && !a.bossSeen) {
    const b = a.bossRoom; if (p.x > b.rx && p.x < b.rx + b.rw && p.y > b.ry && p.y < b.ry + b.rh) { a.bossSeen = true; }
  }
  for (const sh of a.shrines) if (!sh.used && hyp(sh.x - p.x, sh.y - p.y) < 1.1) {
    sh.used = true; p.buff = { kind: sh.kind, t: 30 };
    banner(`Shrine of ${sh.kind}`, sh.kind === 'Haste' ? '+30% speed for 30 s' : sh.kind === 'Smiting' ? '+40% damage for 30 s' : '+60% magic find and double gold for 30 s');
  }
}
function collect(d) {
  const h = H(), p = P();
  d.taken = true;
  if (d.kind === 'gold') { h.gold += d.amount; addFloat(p.x, p.y - 1.7, `+${d.amount} ●`, '#ffc53d', 0.8); }
  else if (d.kind === 'shards') { h.shards += d.amount; addFloat(p.x, p.y - 1.7, `+${d.amount} ◆`, '#9fd3ff', 0.8); }
  else if (d.kind === 'orb') { h.orbs[d.orb]++; toast(`${ORBS[d.orb].icon} ${ORBS[d.orb].name}`); }
  G.dirty = true;
}
function lootNearby() {
  const p = P(), h = H(), a = G.area;
  const near = a.drops.filter((d) => d.kind === 'item' && !d.taken && filterShows(h, d.item) && hyp(d.x - p.x, d.y - p.y) < PICKUP_RADIUS);
  if (!near.length) { toastOnce('Nothing to loot here.'); return 0; }
  let n = 0;
  for (const d of near) {
    if (h.bag.length >= 24) { toast('Your bag is full (24).'); break; }
    h.bag.push(d.item); d.taken = true; n++;
    toast(`<span style="color:${RARITY[d.item.rarity].color}">${esc(d.item.name)}</span>`);
  }
  a.drops = a.drops.filter((d) => !d.taken);
  G.dirty = true; return n;
}
const visibleItemDrops = () => G.area.drops.filter((d) => d.kind === 'item' && filterShows(H(), d.item));
function canLoot() { const p = P(); return visibleItemDrops().some((d) => hyp(d.x - p.x, d.y - p.y) < PICKUP_RADIUS); }

// ---------- interactables ----------
function interactables() {
  const a = G.area, out = [];
  for (const n of a.npcs) out.push(n);
  for (const c of a.chests) if (!c.open) out.push({ kind: 'chest', x: c.x, y: c.y, name: 'Treasure Chest', ref: c });
  return out;
}
function nearestInteract() {
  const p = P(); let best = null, bd = TALK_RADIUS;
  for (const n of interactables()) { const d = hyp(n.x - p.x, n.y - p.y); if (d < bd) { bd = d; best = n; } }
  return best;
}
const INTERACT_LABEL = { campfire: 'Rest', waystone: 'Travel', elder: 'Talk', stash: 'Stash', quartermaster: 'Trade', garrick: 'Forge', riftstone: 'Rift',
  trail: 'Leave', exit: 'Home', townportal: 'Portal', riftexit: 'Leave', riftwin: 'Portal', chest: 'Open' };
function interact() { const n = nearestInteract(); if (n) interactWith(n); else toastOnce('Nobody to talk to here.'); }
function interactWith(n) {
  const h = H(), p = P();
  switch (n.kind) {
    case 'campfire': restAtCampfire(); break;
    case 'trail': enterArea('briar'); break;
    case 'exit': case 'townportal': enterArea('town'); break;
    case 'riftexit': collapseRift(); enterArea('town'); toast('The Rift collapses behind you.'); break;
    case 'riftwin': enterArea('town'); toast('Rift cleared!'); break;
    case 'chest': {
      n.ref.open = true;
      const fake = { x: n.x, y: n.y, lvl: G.area.levels ? G.area.levels[1] - 1 : 2 };
      for (let i = 0; i < ri(1, 2); i++) dropAt(fake, { kind: 'orb', orb: randomOrb() });
      dropAt(fake, { kind: 'gold', amount: 20 + fake.lvl * 8 });
      if (R() < 0.5) dropAt(fake, { kind: 'item', item: rollLoot(h, fake.lvl, { minRarity: 'MAGIC' }) });
      addFx('burst', n.x, n.y, { r: 1, color: '#ffc53d', max: 0.4, fill: true });
      break;
    }
    default: openModal(n.kind);
  }
  p.sinceAction = 0;
}

// ---------- Rifts ----------
function openRift(empowered) {
  const h = H(), plan = G.riftPlan;
  if (!Rifts_unlocked()) return toast('The Rift Stone sleeps until the Sun-Seed Crown is whole.');
  if (empowered) { if (h.shards < 10) return toast('Empowering needs ◆10.'); h.shards -= 10; }
  plan.empowered = !!empowered; h.rift.last = plan.tier; G.dirty = true;
  closeModal(); enterArea('rift');
}
const Rifts_unlocked = () => H().crown;
function riftKill(e) {
  const a = G.area; if (a.guardian === e) return riftVictory(e);
  if (a.guardian) return;
  a.riftDone += riftPoints(e);
  if (a.riftDone >= a.riftGoal) {
    const p = P(), biome = RIFT_BIOMES[a.plan.biome];
    let [x, y] = a.travel(p.x, p.y, R() * TAU, 4.5, 1);
    const g = spawnEnemy(a, biome.boss, x, y, { lvl: riftLevel(a.plan.tier), rift: true, hpMul: 5200 / ENEMY[biome.boss].hp * (1 + 0.08 * (a.plan.tier - 1)), dmgMul: 1.1 });
    g.state = 'chase'; g.hx = x; g.hy = y; a.guardian = g; g.guardian = true;
    banner('The Rift Guardian awakens', ENEMY[biome.boss].name);
    addFx('smoke', x, y, { color: '#a070ff', max: 0.8, r: 2 });
  }
}
function riftVictory(e) {
  const a = G.area, h = H(), t = a.plan.tier;
  if (!h.rift.std.includes(t)) h.rift.std.push(t);
  if (a.plan.empowered && !h.rift.emp.includes(t)) h.rift.emp.push(t);
  h.rift.highest = Math.max(h.rift.highest, t + 1);
  for (const m of a.enemies) if (m.minion && !m.dead) m.dead = true;
  a.hazards = [];
  banner(`Rift Tier ${t} cleared!`, `Tier ${t + 1} is open. Rift Mastery Bonus: +${masteryPct(h)}%`);
  a.npcs.push({ kind: 'riftwin', x: e.x + 4, y: e.y, name: 'Portal Home', r: 0, portal: true });
  const n = a.npcs[a.npcs.length - 1]; if (a.blocked(n.x, n.y, 0.6)) { n.x = e.x; n.y = e.y + 2; }
  G.dirty = true;
}
function collapseRift() { G.riftPlan = null; }
// ============================================================================================
// 7. Rendering
// ============================================================================================
const MANIFEST = {"abbot_hollowbone_idle":[212,234,71.6,228.8,224],"abbot_hollowbone_action":[256,220,71.6,214.5,210],"bristleboar_idle":[156,137,87.6,132.7,129],"bristleboar_action":[192,138,105.7,133.6,130],"campfire_idle":[178,192,89.1,187.5,184],"campfire_action":[178,191,89.1,187.0,183],"candle_wraith_idle":[150,184,56.5,179.3,175],"candle_wraith_action":[192,172,65.1,167.8,163],"cat_paladin_idle":[153,177,74.3,173.0,169],"cat_paladin_action":[192,168,95.4,163.9,160],"cinder_elemental_idle":[155,188,90.8,183.4,179],"cinder_elemental_action":[192,187,121.7,182.3,178],"elder_aldous_idle":[178,191,71.6,186.3,182],"elder_aldous_action":[179,192,71.6,187.4,183],"foreman_ironwhisker_idle":[237,256,108.7,250.8,246],"foreman_ironwhisker_action":[230,256,132.5,250.8,246],"garrick_idle":[155,180,84.2,176.0,172],"garrick_action":[156,192,88.9,187.6,184],"grimfang_idle":[236,243,87.1,237.5,233],"grimfang_action":[256,242,89.5,236.7,232],"inquisitor_vane_idle":[216,256,96.4,250.7,246],"inquisitor_vane_action":[252,255,98.6,249.3,245],"mole_warlock_idle":[165,187,75.3,182.6,179],"mole_warlock_action":[192,188,78.6,183.1,179],"quartermaster_bramwell_idle":[156,191,69.0,187.0,183],"quartermaster_bramwell_action":[142,192,65.8,187.6,184],"rat_knight_idle":[154,126,61.0,122.1,119],"rat_knight_action":[192,123,63.7,118.9,115],"rat_sapper_idle":[186,176,52.4,170.7,166],"rat_sapper_action":[192,180,52.4,175.3,171],"stash_chest_idle":[183,161,91.5,156.5,153],"stash_chest_action":[189,192,91.5,187.5,183],"stone_gargoyle_idle":[165,182,79.7,177.2,173],"stone_gargoyle_action":[192,188,99.4,183.1,179],"teddy_guardian_idle":[168,179,65.0,174.7,171],"teddy_guardian_action":[192,171,81.6,166.9,163],"thornrat_idle":[192,123,132.5,118.3,114],"thornrat_action":[192,117,139.5,112.5,109],"waystone_idle":[152,191,76.0,186.5,183],"waystone_action":[152,192,76.0,187.6,184],"weasel_skirmisher_idle":[172,165,64.4,161.3,158],"weasel_skirmisher_action":[184,162,69.2,157.7,154],"weasel_skirmisher_run":[192,125,68.0,120.9,117],"weasel_skirmisher_hurt":[160,154,60.8,149.7,146]};
const SPR = {};
function loadSprites() {
  const names = Object.keys(MANIFEST);
  return Promise.all(names.map((n) => new Promise((res) => {
    const img = new Image();
    img.onload = () => { SPR[n] = img; res(); };
    img.onerror = () => { console.warn('sprite failed', n); res(); };
    img.src = `sprites/sprite_${n}.webp`;
  })));
}
const flashCanvas = document.createElement('canvas'), flashCtx = flashCanvas.getContext('2d');
/** Draw a sliced sprite with its feet at (x, y) and its idle body [hTiles] tall. Returns false if not loaded. */
function drawSprite(ctx, base, pose, x, y, hTiles, unit, o = {}) {
  const name = `${base}_${pose}`, img = SPR[name] || SPR[`${base}_idle`], m = MANIFEST[name] || MANIFEST[`${base}_idle`];
  if (!img || !m) return false;
  const idle = MANIFEST[`${base}_idle`], s = (hTiles * unit) / idle[4];
  const sx = (o.sx || 1) * s, sy = (o.sy || 1) * s;
  ctx.save();
  ctx.translate(x, y);
  if (o.rot) ctx.rotate(o.rot);
  ctx.scale(o.flip ? -sx : sx, sy);
  ctx.globalAlpha *= o.alpha === undefined ? 1 : o.alpha;
  if (o.flash) {
    flashCanvas.width = m[0]; flashCanvas.height = m[1];
    flashCtx.globalCompositeOperation = 'source-over'; flashCtx.drawImage(img, 0, 0);
    flashCtx.globalCompositeOperation = 'source-atop'; flashCtx.globalAlpha = o.flash; flashCtx.fillStyle = o.flashColor || '#fff';
    flashCtx.fillRect(0, 0, m[0], m[1]); flashCtx.globalAlpha = 1;
    ctx.drawImage(flashCanvas, -m[2], -m[3]);
  } else ctx.drawImage(img, -m[2], -m[3]);
  ctx.restore();
  return true;
}
/** Round portrait (GameScreen.PortraitCrop): the weasel uses its own crop so its face is centred. */
function drawPortrait(cv, base, weasel) {
  const ctx = cv.getContext('2d'), S = cv.width;
  ctx.clearRect(0, 0, S, S);
  const idle = MANIFEST[`${base}_idle`]; if (!idle || !SPR[`${base}_idle`]) return;
  const [fx, fy, bh] = weasel ? [0.09, 1.62, 1.52] : [0.47, 1.5, 1.42];
  const s = (bh * S) / idle[4];
  ctx.save(); ctx.beginPath(); ctx.arc(S / 2, S / 2, S / 2, 0, TAU); ctx.clip();
  ctx.drawImage(SPR[`${base}_idle`], fx * S - idle[2] * s, fy * S - idle[3] * s, idle[0] * s, idle[1] * s);
  ctx.restore();
}
function drawFigure(cv, base, t, pose) { // creation spotlight: full body, gently breathing
  const ctx = cv.getContext('2d'), W = cv.width, Hh = cv.height;
  ctx.clearRect(0, 0, W, Hh);
  const idle = MANIFEST[`${base}_idle`]; if (!idle) return;
  ctx.fillStyle = '#0003'; ctx.beginPath(); ctx.ellipse(W / 2, Hh * 0.9, W * 0.22, Hh * 0.05, 0, 0, TAU); ctx.fill();
  drawSprite(ctx, base, pose || 'idle', W / 2, Hh * 0.9, 1, Hh * 0.78, { sy: 1 + Math.sin(t * 2.4) * 0.025 });
}

const THEMES = {
  town: { floor: ['#5f8a3e', '#66903f', '#588238'], wall: '#1f3a1a', kind: 'forest' },
  briar: { floor: ['#4f7a35', '#567f39', '#49722f'], wall: '#1a3115', kind: 'forest' },
  causeway: { floor: ['#80897a', '#8a927f', '#757f6c'], wall: '#284848', kind: 'water' },
  abbey: { floor: ['#6b6a66', '#74726c', '#62615c'], wall: '#26242c', kind: 'stone' },
  foundry: { floor: ['#6a4e36', '#735538', '#5f4630'], wall: '#241b17', kind: 'iron' },
  highroad: { floor: ['#7d7148', '#857a50', '#71673f'], wall: '#26331a', kind: 'hedge' },
  rift: { floor: ['#3f3252', '#46385c', '#382c4a'], wall: '#100a1a', kind: 'void' },
};
const RENDER = {
  cv: null, ctx: null, dpr: 1, W: 0, H: 0, unit: 48, cam: [0, 0], cache: null, cacheFor: null, mini: null,
  invalidate() { this.cache = null; this.cacheFor = null; this.mini = null; },
};
const CT = 40; // cache pixels per tile
function themeOf(a) { return THEMES[a.id === 'rift' ? 'rift' : a.theme]; }
function buildCache(a) {
  const c = document.createElement('canvas'); c.width = a.W * CT; c.height = a.H * CT;
  const g = c.getContext('2d'), th = themeOf(a), rnd = mulberry(a.W * 131 + a.H * 7 + (a.plan ? a.plan.seed : 0) + a.id.length);
  g.fillStyle = th.wall; g.fillRect(0, 0, c.width, c.height);
  const isFloor = (x, y) => { const t = a.t(x, y); return t === FLOOR || t === GATE; };
  for (let y = 0; y < a.H; y++) for (let x = 0; x < a.W; x++) {
    const t = a.t(x, y); if (t === WALL) continue;
    const px = x * CT, py = y * CT, hv = hash32(x * 977 + y, a.W);
    g.fillStyle = th.floor[hv % 3]; g.fillRect(px, py, CT, CT);
    floorDetail(g, th.kind, px, py, hv, rnd);
  }
  if (a.id === 'town') drawTownGround(g);
  // Walls: edge tiles get the theme's border treatment; deep ones a darker fill with texture.
  for (let y = 0; y < a.H; y++) for (let x = 0; x < a.W; x++) {
    if (a.t(x, y) !== WALL) continue;
    const edge = isFloor(x + 1, y) || isFloor(x - 1, y) || isFloor(x, y + 1) || isFloor(x, y - 1) || isFloor(x + 1, y + 1) || isFloor(x - 1, y - 1) || isFloor(x + 1, y - 1) || isFloor(x - 1, y + 1);
    wallTile(g, a, th.kind, x, y, edge, isFloor(x, y + 1), rnd);
  }
  for (let y = 0; y < a.H; y++) for (let x = 0; x < a.W; x++) if (a.t(x, y) === PROP) propTile(g, th.kind, x * CT, y * CT, rnd);
  if (a.id === 'town') drawPalisade(g, a);
  return c;
}
function floorDetail(g, kind, px, py, hv, rnd) {
  const r = (n) => (hv >>> n) % 1000 / 1000;
  if (kind === 'forest') {
    g.strokeStyle = '#3d6a2a'; g.lineWidth = 1.5;
    for (let i = 0; i < 3; i++) { const x = px + rnd() * CT, y = py + rnd() * CT; g.beginPath(); g.moveTo(x, y); g.lineTo(x + 2, y - 5); g.moveTo(x + 3, y); g.lineTo(x + 5, y - 4); g.stroke(); }
    if (r(3) < 0.08) { g.fillStyle = pick(['#f3e3bc', '#ffd75a', '#e88ab0'], rnd); g.beginPath(); g.arc(px + rnd() * CT, py + rnd() * CT, 2.5, 0, TAU); g.fill(); }
    if (r(7) < 0.05) { g.fillStyle = '#6b5a35a0'; g.beginPath(); g.ellipse(px + CT / 2, py + CT / 2, CT * 0.45, CT * 0.3, rnd(), 0, TAU); g.fill(); }
  } else if (kind === 'water' || kind === 'stone') {
    g.strokeStyle = kind === 'water' ? '#5d6656' : '#4a4944'; g.lineWidth = 1.5;
    const off = (hv & 1) * CT / 2;
    g.strokeRect(px + 1, py + 1, CT - 2, CT / 2 - 1); g.beginPath(); g.moveTo(px + off + 4, py + CT / 2); g.lineTo(px + off + 4, py + CT); g.stroke();
    if (r(4) < 0.15) { g.fillStyle = kind === 'water' ? '#5f7a3ab0' : '#3a3a36'; g.beginPath(); g.arc(px + rnd() * CT, py + rnd() * CT, 4 + rnd() * 5, 0, TAU); g.fill(); }
    if (kind === 'stone' && r(9) < 0.1) { g.strokeStyle = '#2e2d2a'; g.beginPath(); g.moveTo(px + 6, py + 8); g.lineTo(px + 16, py + 18); g.lineTo(px + 14, py + 28); g.stroke(); }
  } else if (kind === 'iron') {
    g.strokeStyle = '#4a3624'; g.lineWidth = 2; g.strokeRect(px + 1, py + 1, CT - 2, CT - 2);
    g.fillStyle = '#9a7a52'; for (const [dx, dy] of [[5, 5], [CT - 5, 5], [5, CT - 5], [CT - 5, CT - 5]]) { g.beginPath(); g.arc(px + dx, py + dy, 2, 0, TAU); g.fill(); }
    if (r(5) < 0.06) { g.fillStyle = '#2a1d14'; for (let i = 0; i < 4; i++) g.fillRect(px + 8, py + 8 + i * 7, CT - 16, 3); }
  } else if (kind === 'hedge') {
    g.fillStyle = '#6a6040'; for (let i = 0; i < 4; i++) { g.beginPath(); g.arc(px + rnd() * CT, py + rnd() * CT, 1.5, 0, TAU); g.fill(); }
    if (r(4) < 0.07) { g.fillStyle = '#6b3a7a70'; g.beginPath(); g.arc(px + CT / 2, py + CT / 2, 8 + rnd() * 8, 0, TAU); g.fill(); }
  } else if (kind === 'void') {
    g.strokeStyle = '#2a2038'; g.lineWidth = 1.5; g.strokeRect(px + 1, py + 1, CT - 2, CT - 2);
    if (r(4) < 0.12) { g.strokeStyle = '#a070ff90'; g.lineWidth = 2; g.beginPath(); g.moveTo(px + 6, py + 10); g.lineTo(px + 18, py + 20); g.lineTo(px + 30, py + 16); g.stroke(); }
  }
}
function wallTile(g, a, kind, x, y, edge, faceBelow, rnd) {
  const px = x * CT, py = y * CT;
  if (kind === 'forest' || kind === 'hedge') {
    if (!edge) { g.fillStyle = kind === 'forest' ? '#16290f' : '#1d2913'; g.fillRect(px, py, CT, CT); if (rnd() < 0.5) { g.fillStyle = '#21391a'; g.beginPath(); g.arc(px + rnd() * CT, py + rnd() * CT, CT * 0.4, 0, TAU); g.fill(); } return; }
    for (let i = 0; i < 2; i++) {
      const cx = px + CT * (0.3 + rnd() * 0.4), cy = py + CT * (0.3 + rnd() * 0.4), rr = CT * (0.55 + rnd() * 0.3);
      g.fillStyle = '#0d1a0a80'; g.beginPath(); g.arc(cx + 3, cy + 5, rr, 0, TAU); g.fill();
      g.fillStyle = kind === 'forest' ? pick(['#2c5222', '#335c27', '#274a1e'], rnd) : pick(['#2f4a22', '#36522a', '#3a4a26'], rnd);
      g.strokeStyle = '#0d1a0a'; g.lineWidth = 2; g.beginPath(); g.arc(cx, cy, rr, 0, TAU); g.fill(); g.stroke();
      g.fillStyle = kind === 'forest' ? '#4a7a36' : '#55703a'; g.beginPath(); g.arc(cx - rr * 0.3, cy - rr * 0.3, rr * 0.35, 0, TAU); g.fill();
      if (kind === 'hedge' && rnd() < 0.3) { g.fillStyle = '#c03050'; g.beginPath(); g.arc(cx + rr * 0.2, cy, 2.5, 0, TAU); g.fill(); }
    }
  } else if (kind === 'water') {
    g.fillStyle = '#2d5250'; g.fillRect(px, py, CT, CT);
    g.strokeStyle = '#4f7f7a'; g.lineWidth = 1.5; g.beginPath(); const yy = py + rnd() * CT; g.moveTo(px + 4, yy); g.quadraticCurveTo(px + CT / 2, yy - 4, px + CT - 4, yy); g.stroke();
    if (rnd() < 0.15) { g.fillStyle = '#4f8a3a'; g.beginPath(); g.arc(px + CT / 2, py + CT / 2, 7, 0.4, TAU - 0.2); g.lineTo(px + CT / 2, py + CT / 2); g.fill(); }
    if (edge && rnd() < 0.4) { g.strokeStyle = '#6a8a4a'; g.lineWidth = 2; for (let i = 0; i < 3; i++) { const rx = px + rnd() * CT; g.beginPath(); g.moveTo(rx, py + CT); g.lineTo(rx + 2, py + CT - 12); g.stroke(); } }
  } else if (kind === 'stone' || kind === 'iron' || kind === 'void') {
    const top = kind === 'stone' ? '#3a3742' : kind === 'iron' ? '#3a2d24' : '#1a1228', face = kind === 'stone' ? '#1c1a22' : kind === 'iron' ? '#1a1410' : '#0a0612';
    g.fillStyle = edge ? top : face; g.fillRect(px, py, CT, CT);
    if (edge) {
      g.strokeStyle = '#00000060'; g.lineWidth = 1.5; g.strokeRect(px + 1, py + 1, CT - 2, CT - 2);
      if (faceBelow) { g.fillStyle = face; g.fillRect(px, py + CT * 0.55, CT, CT * 0.45); g.strokeStyle = kind === 'void' ? '#a070ff60' : '#00000080'; g.beginPath(); g.moveTo(px, py + CT * 0.55); g.lineTo(px + CT, py + CT * 0.55); g.stroke(); }
      if (kind === 'iron' && rnd() < 0.2) { g.strokeStyle = '#b87a3a'; g.lineWidth = 4; g.beginPath(); g.moveTo(px, py + 10); g.lineTo(px + CT, py + 10); g.stroke(); }
      if (kind === 'void' && rnd() < 0.3) { g.fillStyle = '#a070ff'; g.beginPath(); g.arc(px + rnd() * CT, py + rnd() * CT * 0.5, 1.5, 0, TAU); g.fill(); }
    }
  }
}
function propTile(g, kind, px, py, rnd) {
  const cx = px + CT / 2, cy = py + CT / 2;
  g.fillStyle = '#0005'; g.beginPath(); g.ellipse(cx + 3, cy + 10, CT * 0.42, CT * 0.2, 0, 0, TAU); g.fill();
  g.strokeStyle = '#1a1208'; g.lineWidth = 2;
  if (kind === 'forest' || kind === 'hedge') { // stump
    g.fillStyle = '#6b4a2a'; g.beginPath(); g.ellipse(cx, cy + 4, 14, 10, 0, 0, TAU); g.fill(); g.stroke();
    g.fillStyle = '#c9a26a'; g.beginPath(); g.ellipse(cx, cy, 12, 8, 0, 0, TAU); g.fill(); g.stroke();
    g.strokeStyle = '#8a6a3a'; g.beginPath(); g.ellipse(cx, cy, 6, 4, 0, 0, TAU); g.stroke();
  } else if (kind === 'iron') { // crate
    g.fillStyle = '#8a6236'; g.fillRect(cx - 14, cy - 14, 28, 28); g.strokeRect(cx - 14, cy - 14, 28, 28);
    g.beginPath(); g.moveTo(cx - 14, cy - 14); g.lineTo(cx + 14, cy + 14); g.moveTo(cx + 14, cy - 14); g.lineTo(cx - 14, cy + 14); g.stroke();
  } else if (kind === 'void') {
    g.fillStyle = '#7a4ad0'; g.beginPath(); g.moveTo(cx, cy - 18); g.lineTo(cx + 9, cy + 6); g.lineTo(cx, cy + 12); g.lineTo(cx - 9, cy + 6); g.closePath(); g.fill(); g.stroke();
    g.fillStyle = '#d0b8ff'; g.beginPath(); g.moveTo(cx, cy - 14); g.lineTo(cx + 3, cy); g.lineTo(cx - 2, cy + 4); g.fill();
  } else { // broken pillar
    g.fillStyle = '#8a877e'; g.beginPath(); g.arc(cx, cy, 13, 0, TAU); g.fill(); g.stroke();
    g.fillStyle = '#a8a598'; g.beginPath(); g.arc(cx - 3, cy - 3, 8, 0, TAU); g.fill();
    if (kind === 'water') { g.fillStyle = '#5f7a3a'; g.beginPath(); g.arc(cx + 6, cy + 5, 5, 0, TAU); g.fill(); }
  }
}
function drawTownGround(g) {
  const [fx, fy] = TOWN.fire, R0 = TOWN.plaza;
  const path = (w) => {
    g.beginPath(); g.arc(fx * CT, fy * CT, R0 * CT + w, 0, TAU);
    g.moveTo(fx * CT, (fy - 1.4) * CT - w); g.rect(fx * CT - 1.4 * CT - w, 2 * CT, 2.8 * CT + 2 * w, (fy - 2) * CT);
    g.rect(fx * CT, (fy - 1.5) * CT - w, (27 - fx) * CT, 3 * CT + 2 * w);
  };
  g.fillStyle = '#1a1208'; path(3); g.fill();
  g.fillStyle = '#9a8a6a'; path(0); g.fill();
  const rnd = mulberry(77);
  g.strokeStyle = '#6e604a'; g.lineWidth = 1.5;
  for (let r = 0.6; r < R0; r += 0.55) {
    g.beginPath(); g.arc(fx * CT, fy * CT, r * CT, 0, TAU); g.stroke();
    const n = Math.floor(r * 9);
    for (let i = 0; i < n; i++) { const a = (i + (r * 3 % 1)) * TAU / n; g.beginPath(); g.moveTo(fx * CT + Math.cos(a) * r * CT, fy * CT + Math.sin(a) * r * CT); g.lineTo(fx * CT + Math.cos(a) * (r + 0.55) * CT, fy * CT + Math.sin(a) * (r + 0.55) * CT); g.stroke(); }
  }
  for (let x = fx + R0; x < 27; x += 0.6) for (let y = fy - 1.5; y < fy + 1.5; y += 0.5) { g.strokeRect(x * CT, y * CT, 0.6 * CT, 0.5 * CT); }
  for (let y = 2; y < fy - R0 + 0.3; y += 0.5) for (let x = fx - 1.4; x < fx + 1.4; x += 0.7) g.strokeRect(x * CT, y * CT, 0.7 * CT, 0.5 * CT);
  g.fillStyle = '#7a6a50'; g.beginPath(); g.arc(fx * CT, fy * CT, 0.9 * CT, 0, TAU); g.fill();
  for (let i = 0; i < 40; i++) { g.fillStyle = '#ffffff12'; g.beginPath(); g.arc(rnd() * 27 * CT, rnd() * 22 * CT, 6, 0, TAU); g.fill(); }
}
function drawPalisade(g, a) {
  g.strokeStyle = '#1a1208'; g.lineWidth = 2;
  for (let y = 0; y < a.H; y++) for (let x = 0; x < a.W; x++) {
    if (a.t(x, y) !== WALL) continue;
    const nb = [[1, 0], [-1, 0], [0, 1], [0, -1]].some(([dx, dy]) => a.t(x + dx, y + dy) === FLOOR);
    if (!nb || x > 22 || y < 3 && x > 11 && x < 15) continue;
    for (let i = 0; i < 3; i++) {
      const sx = x * CT + 4 + i * 12, sy = y * CT + 6;
      g.fillStyle = i % 2 ? '#7a5530' : '#8a6238'; g.beginPath(); g.moveTo(sx, sy + 30); g.lineTo(sx, sy + 6); g.lineTo(sx + 5, sy); g.lineTo(sx + 10, sy + 6); g.lineTo(sx + 10, sy + 30); g.closePath(); g.fill(); g.stroke();
    }
  }
}
function buildMinimap(a) {
  const c = document.createElement('canvas'); c.width = a.W * 2; c.height = a.H * 2;
  const g = c.getContext('2d');
  for (let y = 0; y < a.H; y++) for (let x = 0; x < a.W; x++) { const t = a.t(x, y); if (t === WALL) continue; g.fillStyle = t === GATE ? '#c0392b' : t === PROP ? '#8a7a5a' : '#e0c98fcc'; g.fillRect(x * 2, y * 2, 2, 2); }
  return c;
}

function resize() {
  const cv = RENDER.cv, dpr = Math.min(window.devicePixelRatio || 1, 2.5);
  const W = window.innerWidth, Hh = window.innerHeight;
  cv.width = Math.round(W * dpr); cv.height = Math.round(Hh * dpr);
  RENDER.dpr = dpr; RENDER.W = W; RENDER.H = Hh;
  RENDER.unit = clamp(Math.min(Hh / 12.5, W / 16), 30, 84);
}
const w2s = (x, y) => [(x - RENDER.cam[0]) * RENDER.unit + RENDER.W / 2, (y - RENDER.cam[1]) * RENDER.unit + RENDER.H / 2];
const s2w = (sx, sy) => [(sx - RENDER.W / 2) / RENDER.unit + RENDER.cam[0], (sy - RENDER.H / 2) / RENDER.unit + RENDER.cam[1]];

function render() {
  const ctx = RENDER.ctx, a = G.area, p = P(), U = RENDER.unit, W = RENDER.W, Hh = RENDER.H;
  ctx.setTransform(RENDER.dpr, 0, 0, RENDER.dpr, 0, 0);
  ctx.fillStyle = '#0d150a'; ctx.fillRect(0, 0, W, Hh);
  if (!a || !p) return;
  if (RENDER.cacheFor !== a) { RENDER.cache = buildCache(a); RENDER.cacheFor = a; RENDER.mini = buildMinimap(a); }
  // camera: follow the hero, clamped to the area
  const vw = W / U, vh = Hh / U;
  let cx = p.x, cy = p.y - 0.4;
  cx = a.W <= vw ? a.W / 2 : clamp(cx, vw / 2, a.W - vw / 2);
  cy = a.H <= vh ? a.H / 2 : clamp(cy, vh / 2, a.H - vh / 2);
  RENDER.cam[0] = cx; RENDER.cam[1] = cy;
  const [ox, oy] = w2s(0, 0);
  ctx.imageSmoothingEnabled = true;
  ctx.drawImage(RENDER.cache, ox, oy, a.W * U, a.H * U);
  const t = G.time;
  // gates
  if (!a.gateOpen) for (let y = 0; y < a.H; y++) for (let x = 0; x < a.W; x++) if (a.t(x, y) === GATE) drawGate(ctx, x, y, U, a.theme);
  // floor layer: fields, ward, smoke, hazards, telegraphs, drops
  for (const f of a.fields) drawField(ctx, f, U, t);
  if (G.ward) { const [sx, sy] = w2s(G.ward.x, G.ward.y); ring(ctx, sx, sy, 3 * U, '#ffe680', 0.25 + 0.1 * Math.sin(t * 8), true); ring(ctx, sx, sy, 3 * U, '#fff3b0', 0.9); }
  if (G.smoke) { const [sx, sy] = w2s(G.smoke.x, G.smoke.y); for (let i = 0; i < 9; i++) { const ang = i * 0.7 + t * 0.6; ctx.fillStyle = '#b8b0c860'; ctx.beginPath(); ctx.arc(sx + Math.cos(ang) * U * 1.8, sy + Math.sin(ang) * U * 1.1, U * (0.9 + 0.2 * Math.sin(t * 2 + i)), 0, TAU); ctx.fill(); } }
  for (const h of a.hazards) drawHazard(ctx, h, U, t);
  for (const e of a.enemies) if (!e.dead && e.state === 'chargeWind' && e.tele) drawChargeLane(ctx, e, U, t);
  for (const sh of a.shrines) drawShrine(ctx, sh, U, t);
  for (const d of a.drops) drawDrop(ctx, d, U, t);
  // y-sorted bodies
  const list = [];
  for (const n of a.npcs) list.push({ y: n.y, f: () => drawNpc(ctx, n, U, t) });
  for (const c of a.chests) list.push({ y: c.y, f: () => drawChest(ctx, c, U) });
  if (a.id === 'town') townProps(list, ctx, U, t);
  for (const e of a.enemies) if (!e.dead || e.deadT < 0.6) list.push({ y: e.y, f: () => drawEnemy(ctx, e, U, t) });
  if (!p.dead || G.deadT > 2) list.push({ y: p.y, f: () => drawHero(ctx, p, U, t) });
  list.sort((u, v) => u.y - v.y);
  for (const it of list) it.f();
  for (const pr of a.projectiles) drawProjectile(ctx, pr, U, t);
  for (const f of G.fx) drawFx(ctx, f, U);
  // overhead bars and plates
  for (const e of a.enemies) if (!e.dead && e.veil <= 0) drawEnemyBar(ctx, e, U);
  for (const n of a.npcs) drawPlate(ctx, n, U);
  for (const d of a.drops) if (d.kind === 'item' && filterShows(H(), d.item)) drawItemLabel(ctx, d, U);
  for (const fl of G.floats) {
    const [sx, sy] = w2s(fl.x, fl.y);
    ctx.globalAlpha = clamp(fl.t / 0.4, 0, 1);
    ctx.font = `bold ${Math.round(U * 0.32 * fl.size)}px Georgia, serif`; ctx.textAlign = 'center';
    ctx.lineWidth = 3; ctx.strokeStyle = '#1a1208'; ctx.strokeText(fl.text, sx, sy); ctx.fillStyle = fl.color; ctx.fillText(fl.text, sx, sy);
    ctx.globalAlpha = 1;
  }
  if (G.input.moveTo) { const [sx, sy] = w2s(G.input.moveTo[0], G.input.moveTo[1]); ring(ctx, sx, sy, U * 0.25, '#ffe9a8', 0.8); }
  drawMinimap(ctx, a, p);
  if (p.dead) { ctx.fillStyle = `rgba(80,0,0,${0.35 * clamp(1 - G.deadT / 2.8, 0, 1) + 0.15})`; ctx.fillRect(0, 0, W, Hh); }
  if (p.hurtFlash > 0) { ctx.fillStyle = `rgba(200,20,10,${p.hurtFlash})`; ctx.fillRect(0, 0, W, Hh); }
}
function ring(ctx, x, y, r, color, alpha = 1, fill = false, width = 2) {
  ctx.globalAlpha = alpha; ctx.beginPath(); ctx.arc(x, y, Math.max(0.1, r), 0, TAU);
  if (fill) { ctx.fillStyle = color; ctx.fill(); } else { ctx.strokeStyle = color; ctx.lineWidth = width; ctx.stroke(); }
  ctx.globalAlpha = 1;
}
function shadow(ctx, sx, sy, rx, ry) { ctx.fillStyle = '#0006'; ctx.beginPath(); ctx.ellipse(sx, sy, rx, ry, 0, 0, TAU); ctx.fill(); }
function drawGate(ctx, x, y, U, theme) {
  const [sx, sy] = w2s(x, y);
  ctx.fillStyle = '#3a1a10'; ctx.fillRect(sx, sy, U, U);
  ctx.strokeStyle = theme === 'briar' || theme === 'causeway' || theme === 'highroad' ? '#7a5a2a' : '#8a8a90'; ctx.lineWidth = Math.max(2, U * 0.08);
  for (let i = 1; i < 4; i++) { ctx.beginPath(); ctx.moveTo(sx + i * U / 4, sy); ctx.lineTo(sx + i * U / 4, sy + U); ctx.stroke(); }
  ctx.strokeStyle = '#c0392b'; ctx.lineWidth = 2; ctx.strokeRect(sx + 1, sy + 1, U - 2, U - 2);
}
function drawField(ctx, f, U, t) {
  const [sx, sy] = w2s(f.x, f.y), k = clamp(f.t / 0.4, 0, 1);
  if (f.kind === 'hex') {
    ring(ctx, sx, sy, f.r * U, '#5a2a8a', 0.28 * k, true); ring(ctx, sx, sy, f.r * U, '#c9a0ff', 0.8 * k, false, 3);
    ctx.globalAlpha = 0.8 * k; ctx.strokeStyle = '#7ac24a'; ctx.lineWidth = 2;
    for (let i = 0; i < 6; i++) { const a = i * TAU / 6 + t; ctx.beginPath(); ctx.moveTo(sx, sy); ctx.lineTo(sx + Math.cos(a) * f.r * U * 0.9, sy + Math.sin(a) * f.r * U * 0.9); ctx.stroke(); }
    ctx.globalAlpha = 1;
  } else if (f.kind === 'fire') {
    const g = ctx.createRadialGradient(sx, sy, 0, sx, sy, f.r * U);
    g.addColorStop(0, `rgba(255,200,60,${0.7 * k})`); g.addColorStop(0.6, `rgba(240,100,20,${0.5 * k})`); g.addColorStop(1, 'rgba(120,20,0,0)');
    ctx.fillStyle = g; ctx.beginPath(); ctx.arc(sx, sy, f.r * U * (1 + 0.05 * Math.sin(t * 9 + f.x)), 0, TAU); ctx.fill();
  }
}
function drawHazard(ctx, h, U, t) {
  const [sx, sy] = w2s(h.x, h.y);
  if (h.kind === 'vortex') {
    const r = h.rad * U, pre = h.fuse > 0;
    for (let i = 0; i < 3; i++) {
      const g0 = h.rot + i * TAU / 3;
      ctx.globalAlpha = pre ? 0.5 : 0.9; ctx.strokeStyle = '#d0451a'; ctx.lineWidth = U * 0.45; ctx.setLineDash(pre ? [U * 0.3, U * 0.2] : []);
      ctx.beginPath(); ctx.arc(sx, sy, r, g0 + 0.375, g0 + TAU / 3 - 0.375); ctx.stroke();
      ctx.setLineDash([]); ctx.strokeStyle = '#c9a050'; ctx.lineWidth = 2; ctx.beginPath(); ctx.arc(sx, sy, r + U * 0.25, g0 + 0.375, g0 + TAU / 3 - 0.375); ctx.stroke();
      ctx.fillStyle = '#9fe8d080'; ctx.beginPath(); ctx.moveTo(sx, sy); ctx.arc(sx, sy, r + U * 0.3, g0 - 0.375, g0 + 0.375); ctx.closePath(); ctx.globalAlpha = 0.25; ctx.fill();
    }
    ctx.globalAlpha = 1; return;
  }
  const k = 1 - h.fuse / h.max;
  ring(ctx, sx, sy, h.r * U, h.color, 0.18 + 0.12 * k, true);
  ring(ctx, sx, sy, h.r * U * k, h.color, 0.35, true);
  ring(ctx, sx, sy, h.r * U, h.boss ? '#ff3020' : h.color, 0.9, false, 3);
}
function drawChargeLane(ctx, e, U, t) {
  const [ax, ay] = w2s(e.x, e.y), [bx, by] = w2s(e.tele.x2, e.tele.y2), a = Math.atan2(by - ay, bx - ax), len = hyp(bx - ax, by - ay);
  ctx.save(); ctx.translate(ax, ay); ctx.rotate(a);
  ctx.fillStyle = '#ff302038'; ctx.fillRect(0, -e.r * U, len, e.r * 2 * U);
  ctx.strokeStyle = '#ff3020'; ctx.lineWidth = 2; ctx.strokeRect(0, -e.r * U, len, e.r * 2 * U);
  ctx.strokeStyle = '#ffd0c0'; ctx.lineWidth = 3;
  for (let d = ((t * 4) % 1) * U; d < len; d += U) { ctx.beginPath(); ctx.moveTo(d, -e.r * U * 0.6); ctx.lineTo(d + U * 0.35, 0); ctx.lineTo(d, e.r * U * 0.6); ctx.stroke(); }
  ctx.restore();
}
function drawShrine(ctx, sh, U, t) {
  const [sx, sy] = w2s(sh.x, sh.y), col = sh.kind === 'Haste' ? '#6fe0ff' : sh.kind === 'Smiting' ? '#ff7050' : '#ffd23a';
  shadow(ctx, sx, sy, U * 0.45, U * 0.16);
  ctx.fillStyle = '#8a877e'; ctx.strokeStyle = '#1a1208'; ctx.lineWidth = 2;
  ctx.beginPath(); ctx.moveTo(sx - U * 0.3, sy); ctx.lineTo(sx - U * 0.2, sy - U * 1.1); ctx.lineTo(sx + U * 0.2, sy - U * 1.1); ctx.lineTo(sx + U * 0.3, sy); ctx.closePath(); ctx.fill(); ctx.stroke();
  if (!sh.used) { ring(ctx, sx, sy - U * 1.35, U * (0.22 + 0.04 * Math.sin(t * 4)), col, 0.9, true); ring(ctx, sx, sy, U * 0.9, col, 0.3 + 0.2 * Math.sin(t * 3)); }
}
function drawDrop(ctx, d, U, t) {
  const [sx, sy] = w2s(d.x, d.y), bob = Math.sin(t * 4 + d.x * 3) * U * 0.05;
  if (d.kind === 'gold') { ctx.fillStyle = '#ffc53d'; ctx.strokeStyle = '#7a5a10'; ctx.lineWidth = 1.5; for (let i = 0; i < 3; i++) { ctx.beginPath(); ctx.ellipse(sx + (i - 1) * U * 0.1, sy - i * U * 0.05, U * 0.1, U * 0.07, 0, 0, TAU); ctx.fill(); ctx.stroke(); } }
  else if (d.kind === 'shards') { ctx.fillStyle = '#9fd3ff'; ctx.strokeStyle = '#1a3a6a'; ctx.beginPath(); ctx.moveTo(sx, sy - U * 0.2 + bob); ctx.lineTo(sx + U * 0.12, sy + bob); ctx.lineTo(sx, sy + U * 0.15 + bob); ctx.lineTo(sx - U * 0.12, sy + bob); ctx.closePath(); ctx.fill(); ctx.stroke(); }
  else if (d.kind === 'orb') { ring(ctx, sx, sy + bob, U * 0.25, '#fff2b0', 0.35 + 0.2 * Math.sin(t * 5), true); ctx.font = `${Math.round(U * 0.36)}px serif`; ctx.textAlign = 'center'; ctx.fillText(ORBS[d.orb].icon, sx, sy + U * 0.12 + bob); }
  else if (d.kind === 'item') {
    if (!filterShows(H(), d.item)) return;
    const col = RARITY[d.item.rarity].color;
    ring(ctx, sx, sy, U * 0.32, col, d.item.rarity === 'NORMAL' ? 0.15 : 0.3 + 0.15 * Math.sin(t * 4), true);
    if (d.item.rarity === 'RELIC' || d.item.rarity === 'SET') { ctx.globalAlpha = 0.35; ctx.fillStyle = col; ctx.fillRect(sx - U * 0.04, sy - U * 2.2, U * 0.08, U * 2.2); ctx.globalAlpha = 1; }
    ctx.font = `${Math.round(U * 0.38)}px serif`; ctx.textAlign = 'center'; ctx.fillText(itemIcon(d.item), sx, sy + U * 0.13 + bob);
    if (H().filter.classHL && isClassBase(H(), d.item)) { ctx.fillStyle = '#ffd23a'; ctx.font = `bold ${Math.round(U * 0.3)}px serif`; ctx.fillText('★', sx + U * 0.3, sy - U * 0.25 + Math.sin(t * 6) * 2); }
  }
}
function drawItemLabel(ctx, d, U) {
  const [sx, sy] = w2s(d.x, d.y), txt = d.item.name, col = RARITY[d.item.rarity].color;
  ctx.font = `bold ${Math.round(clamp(U * 0.24, 10, 15))}px Georgia, serif`; ctx.textAlign = 'center';
  const w = ctx.measureText(txt).width + 10;
  ctx.fillStyle = '#1a1208d0'; ctx.fillRect(sx - w / 2, sy - U * 0.78, w, U * 0.32);
  ctx.fillStyle = col; ctx.fillText(txt, sx, sy - U * 0.54);
}
function drawChest(ctx, c, U) {
  const [sx, sy] = w2s(c.x, c.y);
  shadow(ctx, sx, sy, U * 0.42, U * 0.14);
  if (!drawSprite(ctx, 'stash_chest', c.open ? 'action' : 'idle', sx, sy, 0.8, U)) { ctx.fillStyle = '#8a5a2a'; ctx.fillRect(sx - U * 0.35, sy - U * 0.5, U * 0.7, U * 0.5); }
  if (!c.open) ring(ctx, sx, sy - U * 0.35, U * 0.55, '#ffc53d', 0.15 + 0.1 * Math.sin(G.time * 4), true);
}
function drawPortal(ctx, sx, sy, U, t, col) {
  ctx.save(); ctx.translate(sx, sy - U * 0.9);
  const g = ctx.createRadialGradient(0, 0, 0, 0, 0, U * 0.75);
  g.addColorStop(0, '#ffffffe0'); g.addColorStop(0.4, col); g.addColorStop(1, '#00000000');
  ctx.fillStyle = g; ctx.beginPath(); ctx.ellipse(0, 0, U * 0.5, U * 0.85, 0, 0, TAU); ctx.fill();
  ctx.strokeStyle = col; ctx.lineWidth = 3;
  for (let i = 0; i < 3; i++) { ctx.beginPath(); ctx.ellipse(0, 0, U * (0.25 + i * 0.12), U * (0.45 + i * 0.2), 0, t * 2 + i, t * 2 + i + 4); ctx.stroke(); }
  ctx.restore();
}
function drawRiftStone(ctx, sx, sy, U, t, awake) {
  shadow(ctx, sx, sy, U * 0.7, U * 0.22);
  ctx.strokeStyle = '#1a1208'; ctx.lineWidth = 2;
  ctx.fillStyle = '#6a6a5a'; ctx.fillRect(sx - U * 0.6, sy - U * 0.25, U * 1.2, U * 0.3); ctx.strokeRect(sx - U * 0.6, sy - U * 0.25, U * 1.2, U * 0.3);
  ctx.fillStyle = '#5a7a3a'; ctx.fillRect(sx - U * 0.6, sy - U * 0.25, U * 1.2, U * 0.06);
  ctx.fillStyle = '#4a4458'; ctx.beginPath(); ctx.moveTo(sx - U * 0.34, sy - U * 0.25); ctx.lineTo(sx - U * 0.24, sy - U * 2.1); ctx.lineTo(sx, sy - U * 2.4); ctx.lineTo(sx + U * 0.26, sy - U * 2.05); ctx.lineTo(sx + U * 0.34, sy - U * 0.25); ctx.closePath(); ctx.fill(); ctx.stroke();
  ctx.fillStyle = '#6a6280'; ctx.beginPath(); ctx.moveTo(sx - U * 0.24, sy - U * 2.1); ctx.lineTo(sx, sy - U * 2.4); ctx.lineTo(sx, sy - U * 0.25); ctx.lineTo(sx - U * 0.34, sy - U * 0.25); ctx.closePath(); ctx.fill();
  ctx.strokeStyle = awake ? `rgba(190,140,255,${0.7 + 0.3 * Math.sin(t * 3)})` : '#2a2238'; ctx.lineWidth = 3;
  ctx.beginPath(); ctx.moveTo(sx - U * 0.05, sy - U * 2.1); ctx.lineTo(sx + U * 0.08, sy - U * 1.6); ctx.lineTo(sx - U * 0.06, sy - U * 1.1); ctx.lineTo(sx + U * 0.05, sy - U * 0.6); ctx.stroke();
  if (awake) for (let i = 0; i < 6; i++) { const a = t * 1.3 + i * TAU / 6; ring(ctx, sx + Math.cos(a) * U * 0.7, sy - U * 1.3 + Math.sin(a) * U * 0.25, U * 0.06, '#c9a0ff', 0.8, true); }
}
function townProps(list, ctx, U, t) {
  const a = G.area;
  for (const [x, y] of a.cottages) list.push({ y: y + 0.6, f: () => drawCottage(ctx, x, y, U) });
  list.push({ y: TOWN.well[1], f: () => drawWell(ctx, TOWN.well[0], TOWN.well[1], U, t) });
  list.push({ y: TOWN.stall[1] + 0.3, f: () => drawStall(ctx, TOWN.stall[0], TOWN.stall[1], U, t) });
  list.push({ y: TOWN.forge[1], f: () => drawForge(ctx, TOWN.forge[0], TOWN.forge[1], U, t) });
  for (const [x, y] of a.lanterns) list.push({ y, f: () => drawLantern(ctx, x, y, U, t) });
  // the trail sign at the east gate
  list.push({ y: 9, f: () => { const [sx, sy] = w2s(23.4, 9.0); ctx.fillStyle = '#6b4a2a'; ctx.fillRect(sx - 2, sy - U * 1.2, 4, U * 1.2); ctx.fillStyle = '#c9a26a'; ctx.strokeStyle = '#1a1208'; ctx.lineWidth = 2; ctx.fillRect(sx - U * 0.6, sy - U * 1.25, U * 1.3, U * 0.34); ctx.strokeRect(sx - U * 0.6, sy - U * 1.25, U * 1.3, U * 0.34); ctx.fillStyle = '#1a1208'; ctx.font = `bold ${Math.round(U * 0.18)}px Georgia`; ctx.textAlign = 'center'; ctx.fillText('Briar Hollow →', sx + U * 0.05, sy - U * 1.02); } });
}
function drawCottage(ctx, x, y, U) {
  const [sx, sy] = w2s(x, y);
  shadow(ctx, sx + U * 0.2, sy + U * 0.6, U * 1.3, U * 0.35);
  ctx.strokeStyle = '#1a1208'; ctx.lineWidth = 2;
  ctx.fillStyle = '#d9c49a'; ctx.fillRect(sx - U * 1.0, sy - U * 0.6, U * 2.0, U * 1.2); ctx.strokeRect(sx - U * 1.0, sy - U * 0.6, U * 2.0, U * 1.2);
  ctx.fillStyle = '#6b4a2a'; for (const dx of [-1.0, -0.05, 0.92]) ctx.fillRect(sx + dx * U, sy - U * 0.6, U * 0.08, U * 1.2);
  ctx.fillStyle = '#5a3a1e'; ctx.fillRect(sx - U * 0.2, sy - U * 0.05, U * 0.4, U * 0.65); ctx.strokeRect(sx - U * 0.2, sy - U * 0.05, U * 0.4, U * 0.65);
  ctx.fillStyle = '#ffd77a'; ctx.fillRect(sx + U * 0.4, sy - U * 0.35, U * 0.3, U * 0.25); ctx.strokeRect(sx + U * 0.4, sy - U * 0.35, U * 0.3, U * 0.25);
  ctx.fillStyle = '#8a3a22'; ctx.beginPath(); ctx.moveTo(sx - U * 1.25, sy - U * 0.5); ctx.lineTo(sx, sy - U * 1.65); ctx.lineTo(sx + U * 1.25, sy - U * 0.5); ctx.closePath(); ctx.fill(); ctx.stroke();
  ctx.strokeStyle = '#5a2a16'; for (let i = 1; i < 4; i++) { ctx.beginPath(); ctx.moveTo(sx - U * 1.25 + i * U * 0.3, sy - U * 0.5 - i * U * 0.27); ctx.lineTo(sx + U * 1.25 - i * U * 0.3, sy - U * 0.5 - i * U * 0.27); ctx.stroke(); }
  ctx.fillStyle = '#4a7a36'; ctx.beginPath(); ctx.arc(sx - U * 0.9, sy + U * 0.45, U * 0.2, 0, TAU); ctx.fill();
}
function drawWell(ctx, x, y, U, t) {
  const [sx, sy] = w2s(x, y);
  shadow(ctx, sx, sy + U * 0.2, U * 0.7, U * 0.25);
  ctx.strokeStyle = '#1a1208'; ctx.lineWidth = 2;
  ctx.fillStyle = '#8a877e'; ctx.beginPath(); ctx.ellipse(sx, sy, U * 0.6, U * 0.3, 0, 0, TAU); ctx.fill(); ctx.stroke();
  ctx.fillStyle = '#2d5a7a'; ctx.beginPath(); ctx.ellipse(sx, sy - U * 0.02, U * 0.42, U * 0.18, 0, 0, TAU); ctx.fill();
  ctx.fillStyle = '#ffffff50'; ctx.beginPath(); ctx.ellipse(sx + Math.sin(t) * U * 0.1, sy - U * 0.02, U * 0.12, U * 0.04, 0, 0, TAU); ctx.fill();
  ctx.fillStyle = '#6b4a2a'; ctx.fillRect(sx - U * 0.55, sy - U * 1.3, U * 0.08, U * 1.3); ctx.fillRect(sx + U * 0.47, sy - U * 1.3, U * 0.08, U * 1.3);
  ctx.fillStyle = '#8a3a22'; ctx.beginPath(); ctx.moveTo(sx - U * 0.8, sy - U * 1.2); ctx.lineTo(sx, sy - U * 1.7); ctx.lineTo(sx + U * 0.8, sy - U * 1.2); ctx.closePath(); ctx.fill(); ctx.stroke();
}
function drawStall(ctx, x, y, U, t) {
  const [sx, sy] = w2s(x, y);
  shadow(ctx, sx, sy + U * 0.3, U * 1.1, U * 0.3);
  ctx.strokeStyle = '#1a1208'; ctx.lineWidth = 2;
  ctx.fillStyle = '#6b4a2a'; ctx.fillRect(sx - U * 0.95, sy - U * 1.6, U * 0.1, U * 1.9); ctx.fillRect(sx + U * 0.85, sy - U * 1.6, U * 0.1, U * 1.9);
  ctx.fillStyle = '#8a6238'; ctx.fillRect(sx - U * 0.95, sy - U * 0.2, U * 1.9, U * 0.5); ctx.strokeRect(sx - U * 0.95, sy - U * 0.2, U * 1.9, U * 0.5);
  for (let i = 0; i < 6; i++) { ctx.fillStyle = i % 2 ? '#f3e3bc' : '#c0392b'; ctx.beginPath(); ctx.moveTo(sx - U * 1.1 + i * U * 0.37, sy - U * 1.55); ctx.lineTo(sx - U * 1.1 + (i + 1) * U * 0.37, sy - U * 1.55); ctx.lineTo(sx - U * 1.1 + (i + 1) * U * 0.37, sy - U * 1.25); ctx.quadraticCurveTo(sx - U * 1.1 + (i + 0.5) * U * 0.37, sy - U * 1.1, sx - U * 1.1 + i * U * 0.37, sy - U * 1.25); ctx.closePath(); ctx.fill(); ctx.stroke(); }
  ctx.font = `${Math.round(U * 0.3)}px serif`; ctx.textAlign = 'center'; ctx.fillText('🗡 🛡 ⚗', sx, sy - U * 0.3);
  ring(ctx, sx - U * 0.9, sy - U * 1.15, U * (0.09 + 0.02 * Math.sin(t * 7)), '#ffd77a', 0.9, true);
}
function drawForge(ctx, x, y, U, t) {
  const [sx, sy] = w2s(x, y);
  shadow(ctx, sx, sy + U * 0.1, U * 0.7, U * 0.2);
  ctx.strokeStyle = '#1a1208'; ctx.lineWidth = 2;
  ctx.fillStyle = '#5a5a60'; ctx.fillRect(sx - U * 0.55, sy - U * 0.8, U * 1.1, U * 0.85); ctx.strokeRect(sx - U * 0.55, sy - U * 0.8, U * 1.1, U * 0.85);
  const g = ctx.createRadialGradient(sx, sy - U * 0.4, 0, sx, sy - U * 0.4, U * 0.4); g.addColorStop(0, '#ffe08a'); g.addColorStop(1, '#d0451a');
  ctx.fillStyle = g; ctx.fillRect(sx - U * 0.3, sy - U * 0.6, U * 0.6, U * 0.35);
  ctx.fillStyle = '#3a3a40'; ctx.beginPath(); ctx.moveTo(sx - U * 0.7, sy - U * 1.05); ctx.lineTo(sx + U * 0.3, sy - U * 1.05); ctx.lineTo(sx + U * 0.5, sy - U * 0.9); ctx.lineTo(sx - U * 0.5, sy - U * 0.9); ctx.closePath(); ctx.fill(); ctx.stroke();
  for (let i = 0; i < 3; i++) { const k = (t * 0.8 + i / 3) % 1; ring(ctx, sx + Math.sin(t + i) * U * 0.2, sy - U * (1.1 + k * 1.2), U * 0.04, '#ffb347', 1 - k, true); }
}
function drawLantern(ctx, x, y, U, t) {
  const [sx, sy] = w2s(x, y);
  ctx.fillStyle = '#3a2410'; ctx.fillRect(sx - 2, sy - U * 1.3, 4, U * 1.3);
  ring(ctx, sx, sy - U * 1.35, U * (0.4 + 0.03 * Math.sin(t * 6 + x)), '#ffcf6a', 0.18, true);
  ctx.fillStyle = '#ffd77a'; ctx.strokeStyle = '#1a1208'; ctx.lineWidth = 2; ctx.fillRect(sx - U * 0.1, sy - U * 1.5, U * 0.2, U * 0.25); ctx.strokeRect(sx - U * 0.1, sy - U * 1.5, U * 0.2, U * 0.25);
}
function drawNpc(ctx, n, U, t) {
  const [sx, sy] = w2s(n.x, n.y), p = P(), near = hyp(p.x - n.x, p.y - n.y);
  if (n.portal) {
    const col = n.kind === 'townportal' || n.kind === 'riftwin' ? '#ffcf4a' : n.kind === 'riftexit' ? '#a070ff' : n.kind === 'trail' ? '#00000000' : '#6fc0ff';
    if (n.kind !== 'trail') drawPortal(ctx, sx, sy, U, t, col);
    return;
  }
  if (n.kind === 'riftstone') { drawRiftStone(ctx, sx, sy, U, t, H().crown); return; }
  if (n.kind === 'campfire') {
    const g = ctx.createRadialGradient(sx, sy - U * 0.3, 0, sx, sy - U * 0.3, U * (TOWN.plaza - 0.4));
    g.addColorStop(0, 'rgba(255,180,80,0.28)'); g.addColorStop(1, 'rgba(255,140,40,0)'); ctx.fillStyle = g; ctx.beginPath(); ctx.arc(sx, sy - U * 0.3, U * (TOWN.plaza - 0.4), 0, TAU); ctx.fill();
    drawSprite(ctx, 'campfire', Math.floor(t * 5) % 2 ? 'action' : 'idle', sx, sy + U * 0.25, n.h * (near < 3 ? 1.08 : 1), U, { sy: 1 + 0.04 * Math.sin(t * 9) });
    return;
  }
  shadow(ctx, sx, sy, U * 0.42, U * 0.14);
  let pose = 'idle', flip = false;
  if (n.kind === 'waystone') pose = 'action';
  else if (n.kind === 'stash') pose = near < 2.6 ? 'action' : 'idle';
  else { flip = p.x < n.x; if (near < 2.6 && (t * 1.2) % 3 < 0.5) pose = 'action'; }
  const breathe = n.kind === 'waystone' || n.kind === 'stash' ? 1 : 1 + Math.sin(t * 2.2 + n.x) * 0.025;
  drawSprite(ctx, n.sprite, pose, sx, sy, n.h, U, { flip, sy: breathe });
  if (n.kind === 'waystone') ring(ctx, sx, sy - U * 1.3, U * (0.5 + 0.05 * Math.sin(t * 3)), '#6fc0ff', 0.15, true);
}
function drawPlate(ctx, n, U) {
  if (n.kind === 'trail') return;
  const [sx, sy] = w2s(n.x, n.y), top = n.portal ? 1.9 : n.kind === 'riftstone' ? -0.1 : (n.h || 1.2) + 0.35;
  const y = n.kind === 'riftstone' ? sy + U * 0.55 : sy - U * top;
  ctx.font = `bold ${Math.round(clamp(U * 0.24, 10, 15))}px Georgia, serif`; ctx.textAlign = 'center';
  const w = ctx.measureText(n.name).width + 12;
  ctx.fillStyle = '#1a1208c8'; ctx.beginPath(); ctx.roundRect ? ctx.roundRect(sx - w / 2, y - U * 0.22, w, U * 0.32, 6) : ctx.rect(sx - w / 2, y - U * 0.22, w, U * 0.32); ctx.fill();
  ctx.fillStyle = n.portal ? '#bfe3ff' : '#f3e3bc'; ctx.fillText(n.name, sx, y);
  const b = n.badge ? badgeFor(H(), n.badge) : null;
  if (b) {
    const by = y - U * 0.55 + Math.sin(G.time * 4) * 3;
    ctx.font = `bold ${Math.round(U * 0.5)}px Georgia, serif`; ctx.lineWidth = 4; ctx.strokeStyle = '#1a1208'; ctx.strokeText(b, sx, by); ctx.fillStyle = '#ffc53d'; ctx.fillText(b, sx, by);
  }
}
function vectorCreature(ctx, e, sx, sy, U, t) {
  const h = e.T.h * U, w = h * 0.55, col = e.T.color, art = ENEMY[e.T.art] ? e.T.art : e.key;
  ctx.save(); ctx.translate(sx, sy); if (e.facing === Math.PI) ctx.scale(-1, 1);
  ctx.strokeStyle = '#1a1208'; ctx.lineWidth = 2.5; ctx.fillStyle = col;
  const lunge = e.sinceAction < 0.22 ? U * 0.12 : 0;
  if (art === 'BRIAR_TOAD' || art === 'BOG_SPITTER') {
    ctx.beginPath(); ctx.ellipse(lunge, -h * 0.4, w * 0.9, h * 0.4, 0, 0, TAU); ctx.fill(); ctx.stroke();
    ctx.fillStyle = '#c8d890'; ctx.beginPath(); ctx.ellipse(lunge + w * 0.2, -h * 0.25, w * 0.5, h * 0.2, 0, 0, TAU); ctx.fill();
    for (const dx of [0.2, 0.6]) { ctx.fillStyle = '#ffe9a8'; ctx.beginPath(); ctx.arc(lunge + w * dx, -h * 0.78, w * 0.17, 0, TAU); ctx.fill(); ctx.stroke(); ctx.fillStyle = '#1a1208'; ctx.beginPath(); ctx.arc(lunge + w * dx + 2, -h * 0.78, w * 0.07, 0, TAU); ctx.fill(); }
    ctx.fillStyle = '#7a9a4a'; for (const dx of [-0.4, 0.1, 0.5]) { ctx.beginPath(); ctx.arc(lunge + w * dx, -h * 0.5, 3, 0, TAU); ctx.fill(); }
  } else if (art === 'BRASS_AUTOMATON') {
    ctx.fillRect(-w * 0.6, -h * 0.85, w * 1.2, h * 0.7); ctx.strokeRect(-w * 0.6, -h * 0.85, w * 1.2, h * 0.7);
    ctx.fillStyle = '#8a6a2a'; ctx.fillRect(-w * 0.45, -h * 1.1, w * 0.9, h * 0.28); ctx.strokeRect(-w * 0.45, -h * 1.1, w * 0.9, h * 0.28);
    ctx.fillStyle = e.state === 'idle' ? '#553' : '#ff6a2a'; ctx.fillRect(w * 0.05, -h * 1.02, w * 0.25, h * 0.08);
    ctx.fillStyle = col; ctx.fillRect(-w * 0.5, -h * 0.15, w * 0.3, h * 0.15); ctx.fillRect(w * 0.2, -h * 0.15, w * 0.3, h * 0.15);
    ctx.fillStyle = '#d9a84a'; ctx.beginPath(); ctx.arc(0, -h * 0.5, w * 0.22, 0, TAU); ctx.fill(); ctx.stroke();
    ctx.save(); ctx.translate(0, -h * 0.5); ctx.rotate(t * 2); ctx.strokeStyle = '#6a4a1a'; for (let i = 0; i < 6; i++) { ctx.rotate(TAU / 6); ctx.beginPath(); ctx.moveTo(w * 0.22, 0); ctx.lineTo(w * 0.3, 0); ctx.stroke(); } ctx.restore();
    ctx.fillStyle = col; ctx.fillRect(w * 0.6 + lunge, -h * 0.75, w * 0.3, h * 0.45); ctx.strokeRect(w * 0.6 + lunge, -h * 0.75, w * 0.3, h * 0.45);
  } else if (art === 'HEDGE_KNIGHT') {
    ctx.beginPath(); ctx.ellipse(0, -h * 0.45, w * 0.6, h * 0.42, 0, 0, TAU); ctx.fill(); ctx.stroke();
    ctx.fillStyle = '#6a8a4a'; for (let i = 0; i < 7; i++) { const a = i * TAU / 7; ctx.beginPath(); ctx.arc(Math.cos(a) * w * 0.5, -h * 0.45 + Math.sin(a) * h * 0.35, w * 0.16, 0, TAU); ctx.fill(); }
    ctx.fillStyle = '#7a7a80'; ctx.beginPath(); ctx.arc(0, -h * 0.9, w * 0.32, 0, TAU); ctx.fill(); ctx.stroke();
    ctx.fillStyle = '#c03050'; ctx.fillRect(-w * 0.15, -h * 0.93, w * 0.4, h * 0.04);
    ctx.strokeStyle = '#c9c9d0'; ctx.lineWidth = 4; ctx.beginPath(); ctx.moveTo(w * 0.5 + lunge, -h * 0.4); ctx.lineTo(w * 1.1 + lunge, -h * 1.0); ctx.stroke();
  } else if (art === 'OWL_MAGUS') {
    ctx.beginPath(); ctx.ellipse(0, -h * 0.45, w * 0.6, h * 0.45, 0, 0, TAU); ctx.fill(); ctx.stroke();
    ctx.fillStyle = '#4a2a5a'; ctx.beginPath(); ctx.moveTo(-w * 0.6, -h * 0.3); ctx.lineTo(0, -h * 0.05); ctx.lineTo(w * 0.6, -h * 0.3); ctx.lineTo(w * 0.5, 0); ctx.lineTo(-w * 0.5, 0); ctx.fill(); ctx.stroke();
    for (const dx of [-0.22, 0.22]) { ctx.fillStyle = '#ffe14a'; ctx.beginPath(); ctx.arc(w * dx, -h * 0.68, w * 0.2, 0, TAU); ctx.fill(); ctx.stroke(); ctx.fillStyle = '#1a1208'; ctx.beginPath(); ctx.arc(w * dx, -h * 0.68, w * 0.08, 0, TAU); ctx.fill(); }
    ctx.fillStyle = '#d9a84a'; ctx.beginPath(); ctx.moveTo(-w * 0.07, -h * 0.58); ctx.lineTo(w * 0.07, -h * 0.58); ctx.lineTo(0, -h * 0.48); ctx.fill();
    ring(ctx, w * 0.7, -h * 0.6, w * 0.15, '#9fb6ff', 0.5 + 0.4 * Math.sin(t * 5), true);
  } else { // Dread Badger and anything else
    ctx.beginPath(); ctx.ellipse(lunge * 0.5, -h * 0.4, w * 0.9, h * 0.4, 0, 0, TAU); ctx.fill(); ctx.stroke();
    ctx.fillStyle = '#e8e2d0'; ctx.beginPath(); ctx.ellipse(w * 0.55 + lunge, -h * 0.55, w * 0.4, h * 0.25, 0, 0, TAU); ctx.fill(); ctx.stroke();
    ctx.fillStyle = '#1a1208'; ctx.fillRect(w * 0.35 + lunge, -h * 0.62, w * 0.5, h * 0.06);
    ctx.fillStyle = '#ff3a2a'; ctx.beginPath(); ctx.arc(w * 0.7 + lunge, -h * 0.6, 2.5, 0, TAU); ctx.fill();
  }
  ctx.restore();
}
function drawEnemy(ctx, e, U, t) {
  const [sx, sy] = w2s(e.x, e.y);
  if (e.veil > 0) { ring(ctx, sx, sy - U, U * (0.4 + e.veil), '#a070ff', 0.6); return; }
  const fade = e.dead ? 1 - e.deadT / 0.6 : 1;
  ctx.globalAlpha = fade * (e.alpha || 1);
  shadow(ctx, sx, sy, U * e.r * 1.1, U * e.r * 0.4);
  if (e.champ) ring(ctx, sx, sy, U * (e.r + 0.25), e.champ.rank === 'RARE' ? '#ffc53d' : '#6fa8ff', 0.35 + 0.15 * Math.sin(t * 4), true);
  if (e.boss && !e.dead) ring(ctx, sx, sy, U * (e.r + 0.3), '#d6362b', 0.25, true);
  if (e.venom > 0) ring(ctx, sx, sy - U * 0.2, U * (e.r + 0.1), '#7be86a', 0.25, true);
  const spr = SPRITE_OF[e.T.art] || SPRITE_OF[e.key];
  const acting = e.state === 'windup' || e.state === 'chargeWind' || e.state === 'charge' || e.sinceAction < 0.22;
  const walking = e.state === 'chase' || e.state === 'return';
  const pose = acting ? 'action' : walking && Math.floor(t * 6 + e.id) % 2 ? 'action' : 'idle';
  const flip = e.facing === Math.PI, hop = walking ? Math.abs(Math.sin(t * 9 + e.id)) * U * 0.05 : 0;
  const breathe = e.key === 'BRASS_AUTOMATON' && e.state === 'idle' ? 1 : 1 + Math.sin(t * 2.4 + e.id) * 0.025;
  const flash = e.hitFlash > 0 ? e.hitFlash / 0.14 * 0.8 : 0;
  const ok = spr && drawSprite(ctx, spr, pose, sx, sy - hop, e.T.h, U, { flip, sy: breathe, flash, flashColor: e.boss || e.champ ? '#ffd75a' : '#fff', alpha: e.key === 'VANE_SHADOW' ? 0.55 : 1 });
  if (!ok) vectorCreature(ctx, e, sx, sy - hop, U, t);
  if (e.key === 'VANE_SHADOW') ring(ctx, sx, sy - U * 1.1, U * 0.9, '#8a5ad0', 0.2, true);
  if (e.stunT > 0) { ctx.fillStyle = '#ffe14a'; ctx.font = `${Math.round(U * 0.3)}px serif`; ctx.textAlign = 'center'; ctx.fillText('✦ ✦', sx, sy - U * (e.T.h + 0.15)); }
  if (e.state === 'windup' && !e.T.ranged) ring(ctx, sx, sy, U * (e.T.range + e.r) * (1 - e.windT / e.T.windup), '#ff5030', 0.25, true);
  ctx.globalAlpha = 1;
}
function drawEnemyBar(ctx, e, U) {
  if (e.boss || e.guardian) return;
  const show = e.champ || e.hp < e.maxHp; if (!show) return;
  const [sx, sy] = w2s(e.x, e.y), w = U * Math.max(0.9, e.r * 2), y = sy - U * (e.T.h + 0.25);
  ctx.fillStyle = '#000b'; ctx.fillRect(sx - w / 2 - 1, y - 1, w + 2, 7);
  ctx.fillStyle = e.champ ? (e.champ.rank === 'RARE' ? '#ffc53d' : '#6fa8ff') : '#d6362b'; ctx.fillRect(sx - w / 2, y, w * e.hp / e.maxHp, 5);
  if (e.champ && e.champ.rank === 'RARE') {
    ctx.font = `bold ${Math.round(clamp(U * 0.22, 10, 14))}px Georgia, serif`; ctx.textAlign = 'center';
    const txt = e.champ.name, sub = e.champ.mods.map((m) => MOD_NAME[m]).join(' · ');
    ctx.lineWidth = 3; ctx.strokeStyle = '#1a1208'; ctx.strokeText(txt, sx, y - 16); ctx.fillStyle = '#ffd75a'; ctx.fillText(txt, sx, y - 16);
    ctx.font = `${Math.round(clamp(U * 0.18, 9, 12))}px Georgia, serif`; ctx.strokeText(sub, sx, y - 4); ctx.fillStyle = '#f3e3bc'; ctx.fillText(sub, sx, y - 4);
  }
}
function drawHero(ctx, p, U, t) {
  const h = H(), c = CLASSES[h.cls], [sx, sy0] = w2s(p.x, p.y);
  let sy = sy0;
  if (p.dash && p.dash.leap) sy -= Math.sin(Math.PI * (1 - p.dash.t / p.dash.max)) * U * 0.9;
  shadow(ctx, sx, sy0, U * 0.38, U * 0.13);
  if (p.shield > 0) ring(ctx, sx, sy - U * 0.7, U * 0.85, '#bfe3ff', 0.18 + 0.05 * Math.sin(t * 6), true);
  if (p.thornsT > 0) ring(ctx, sx, sy - U * 0.6, U * 0.95, '#a87a3a', 0.6, false, 2);
  if (p.buff) ring(ctx, sx, sy0, U * 0.55, p.buff.kind === 'Haste' ? '#6fe0ff' : p.buff.kind === 'Smiting' ? '#ff7050' : '#ffd23a', 0.35, true);
  let pose = 'idle';
  const acting = p.sinceAction < 0.22;
  if (c.frames4) {
    if (p.hurtFlash > 0 || p.sinceSmoke < 0.35) pose = 'hurt';
    else if (acting && !p.dash) pose = 'action';
    else if (p.dash) pose = 'run';
    else if (p.moving) pose = Math.floor(p.walkT * 6) % 2 ? 'run' : 'idle';
  } else if (acting || (p.moving && Math.floor(p.walkT * 6) % 2)) pose = 'action';
  let flip = Math.cos(p.facing) < 0;
  if (p.cyclone > 0) flip = Math.floor(t * 12) % 2 === 0;
  const hop = p.moving && !p.dash ? Math.abs(Math.sin(p.walkT * 9)) * U * 0.06 : 0;
  const tilt = p.moving && !p.dash ? (flip ? -1 : 1) * 0.087 : 0;
  const stretch = acting ? 1.05 : 1, breathe = 1 + Math.sin(t * 2.4) * 0.025;
  const flash = p.hurtFlash > 0 ? 0.7 : 0;
  const alpha = (p.cloakT > 0 ? 0.62 : 1) * (p.dash && h.cls === 'WARLOCK' ? 0.4 : 1);
  if (!drawSprite(ctx, c.sprite, pose, sx, sy - hop, c.h, U, { flip, rot: tilt, sx: stretch, sy: breathe / stretch, flash, flashColor: h.cls === 'PALADIN' ? '#ffd75a' : '#fff', alpha })) {
    ctx.fillStyle = '#e8a040'; ctx.beginPath(); ctx.arc(sx, sy - U * 0.6, U * 0.4, 0, TAU); ctx.fill();
  }
  if (p.cyclone > 0) for (let i = 0; i < 3; i++) { ctx.strokeStyle = '#f3e3bcb0'; ctx.lineWidth = 3; ctx.beginPath(); ctx.arc(sx, sy - U * 0.5, U * (1.6 + i * 0.35), t * 14 + i * 2, t * 14 + i * 2 + 2); ctx.stroke(); }
}
function drawProjectile(ctx, pr, U, t) {
  const [sx, sy] = w2s(pr.x, pr.y), ang = Math.atan2(pr.vy, pr.vx), yo = -U * 0.5;
  ctx.save(); ctx.translate(sx, sy + yo); ctx.rotate(ang);
  switch (pr.kind) {
    case 'crescent': ctx.strokeStyle = '#ffd75a'; ctx.lineWidth = U * 0.14; ctx.beginPath(); ctx.arc(-U * 0.2, 0, U * 0.55, -1.1, 1.1); ctx.stroke(); ctx.strokeStyle = '#fff6c0'; ctx.lineWidth = U * 0.05; ctx.stroke(); break;
    case 'void': { const g = ctx.createRadialGradient(0, 0, 0, 0, 0, U * 0.4); g.addColorStop(0, '#f0e0ff'); g.addColorStop(0.4, '#a070ff'); g.addColorStop(1, '#40206000'); ctx.fillStyle = g; ctx.beginPath(); ctx.arc(0, 0, U * 0.4, 0, TAU); ctx.fill(); ctx.fillStyle = '#a070ff60'; ctx.fillRect(-U * 0.9, -U * 0.08, U * 0.8, U * 0.16); break; }
    case 'knife': ctx.strokeStyle = '#d0d0d8'; ctx.lineWidth = 3; ctx.beginPath(); ctx.moveTo(-U * 0.25, 0); ctx.lineTo(U * 0.2, 0); ctx.stroke(); ctx.fillStyle = '#7be86a'; ctx.beginPath(); ctx.arc(U * 0.2, 0, 2.5, 0, TAU); ctx.fill(); break;
    default: {
      const col = { spit: '#8fd14f', ember: '#ff8a2a', wisp: '#bfe3ff', arcane: '#6f9aff', shadow: '#a070ff' }[pr.kind] || '#fff';
      ring(ctx, 0, 0, U * 0.22, col, 0.9, true); ring(ctx, -U * 0.18, 0, U * 0.14, col, 0.4, true);
    }
  }
  ctx.restore();
}
function drawFx(ctx, f, U) {
  const k = f.t / f.max, [sx, sy] = w2s(f.x, f.y);
  if (f.kind === 'arc') {
    ctx.globalAlpha = k; ctx.strokeStyle = f.color; ctx.lineWidth = U * 0.18 * k + 2;
    ctx.beginPath(); ctx.arc(sx, sy, f.r * U * (1.05 - 0.2 * k), f.a - f.arc / 2, f.a + f.arc / 2); ctx.stroke(); ctx.globalAlpha = 1;
  } else if (f.kind === 'beam') {
    const [bx, by] = w2s(f.x2, f.y2); ctx.globalAlpha = k; ctx.strokeStyle = f.color; ctx.lineWidth = f.w * U * k + 2; ctx.lineCap = 'round';
    ctx.beginPath(); ctx.moveTo(sx, sy); ctx.lineTo(bx, by); ctx.stroke(); ctx.strokeStyle = '#ffffff'; ctx.lineWidth = f.w * U * 0.3 * k; ctx.stroke(); ctx.lineCap = 'butt'; ctx.globalAlpha = 1;
  } else if (f.kind === 'ring') { ring(ctx, sx, sy, f.r * U * (1.1 - 0.4 * k), f.color, k * 0.9, false, 4); if (f.fill) ring(ctx, sx, sy, f.r * U, f.color, k * 0.25, true); }
  else if (f.kind === 'burst') ring(ctx, sx, sy, f.r * U * (1.2 - 0.3 * k), f.color, k * 0.6, true);
  else if (f.kind === 'blink' || f.kind === 'smoke') for (let i = 0; i < 7; i++) { const a = i * TAU / 7; ring(ctx, sx + Math.cos(a) * U * (f.r || 0.6) * (1.3 - k), sy - U * 0.4 + Math.sin(a) * U * 0.3 * (1.3 - k), U * 0.25 * k + 2, f.color, k * 0.7, true); }
}
function drawMinimap(ctx, a, p) {
  if (a.id === 'town' || !RENDER.mini) return;
  const mw = Math.min(150, RENDER.W * 0.18), sc = mw / RENDER.mini.width, mh = RENDER.mini.height * sc;
  const x0 = RENDER.W - mw - 12 - SAFE.r, y0 = 62 + SAFE.t;
  ctx.globalAlpha = 0.75; ctx.fillStyle = '#1a1208'; ctx.fillRect(x0 - 3, y0 - 3, mw + 6, mh + 6);
  ctx.drawImage(RENDER.mini, x0, y0, mw, mh); ctx.globalAlpha = 1;
  const dot = (x, y, col, r) => { ctx.fillStyle = col; ctx.beginPath(); ctx.arc(x0 + x * 2 * sc, y0 + y * 2 * sc, r, 0, TAU); ctx.fill(); };
  if (a.boss && !a.boss.dead) dot(a.boss.x, a.boss.y, '#d6362b', 3.5);
  if (a.guardian && !a.guardian.dead) dot(a.guardian.x, a.guardian.y, '#d6362b', 3.5);
  for (const n of a.npcs) if (n.portal) dot(n.x, n.y, n.kind === 'townportal' || n.kind === 'riftwin' ? '#ffc53d' : '#6fc0ff', 3);
  for (const n of a.npcs) if (n.kind === 'waystone') dot(n.x, n.y, '#9fd3ff', 3);
  dot(p.x, p.y, '#fff', 3);
}
// ============================================================================================
// 8. Input: keyboard + mouse (desktop) and a floating thumbstick + buttons (touch)
// ============================================================================================
const KEYS = { up: false, down: false, left: false, right: false, attack: false };
const STICK = { active: false, id: null, ox: 0, oy: 0, dx: 0, dy: 0 };
const SAFE = { t: 0, r: 0, b: 0, l: 0 };
const $ = (id) => document.getElementById(id);
function readSafe() {
  const probe = document.createElement('div');
  probe.style.cssText = 'position:fixed;padding:env(safe-area-inset-top) env(safe-area-inset-right) env(safe-area-inset-bottom) env(safe-area-inset-left);visibility:hidden';
  document.body.appendChild(probe);
  const cs = getComputedStyle(probe);
  SAFE.t = parseFloat(cs.paddingTop) || 0; SAFE.r = parseFloat(cs.paddingRight) || 0; SAFE.b = parseFloat(cs.paddingBottom) || 0; SAFE.l = parseFloat(cs.paddingLeft) || 0;
  probe.remove();
}
const KEYMAP = { KeyW: 'up', ArrowUp: 'up', KeyS: 'down', ArrowDown: 'down', KeyA: 'left', ArrowLeft: 'left', KeyD: 'right', ArrowRight: 'right' };
function inGame() { return SCREEN === 'game' && G.hero && G.area; }
function onKey(ev, down) {
  if (ev.target && (ev.target.tagName === 'INPUT' || ev.target.tagName === 'TEXTAREA')) return;
  if (!inGame()) return;
  const k = ev.code;
  if (KEYMAP[k]) { KEYS[KEYMAP[k]] = down; ev.preventDefault(); return; }
  if (k === 'Space' || k === 'Digit1' || k === 'Numpad1') { KEYS.attack = down && !G.modal; ev.preventDefault(); return; }
  if (!down) return;
  if (k === 'Escape') { if (G.modal) closeModal(); else openModal('menu'); return; }
  if (k === 'KeyI' || k === 'KeyB' || k === 'KeyC') { if (G.modal === 'bag') closeModal(); else openModal('bag'); return; }
  if (k === 'KeyL') { if (G.modal === 'filter') closeModal(); else openModal('filter'); return; }
  if (G.modal || ev.repeat) return;
  if (k === 'Digit2' || k === 'Numpad2') useSkill(1);
  else if (k === 'Digit3' || k === 'Numpad3') useSkill(2);
  else if (k === 'Digit4' || k === 'Numpad4' || k === 'ShiftLeft' && false) useSkill(3);
  else if (k === 'KeyE') interact();
  else if (k === 'KeyF') lootNearby();
  else if (k === 'KeyQ' || k === 'KeyR') drinkFlask();
}
function pickAt(wx, wy) {
  const a = G.area;
  for (const d of a.drops) if (d.kind === 'item' && filterShows(H(), d.item) && hyp(d.x - wx, d.y - wy) < 0.6) return { loot: d };
  let best = null, bd = 9;
  for (const e of a.enemies) {
    if (e.dead || e.veil > 0) continue;
    if (wx > e.x - e.r - 0.25 && wx < e.x + e.r + 0.25 && wy < e.y + 0.3 && wy > e.y - e.T.h - 0.1) { const d = Math.abs(wx - e.x); if (d < bd) { bd = d; best = e; } }
  }
  if (best) return { enemy: best };
  for (const n of interactables()) if (hyp(n.x - wx, (n.y - 0.6) - wy) < 1.0) return { npc: n };
  return null;
}
function setupInput() {
  window.addEventListener('keydown', (e) => onKey(e, true));
  window.addEventListener('keyup', (e) => onKey(e, false));
  window.addEventListener('blur', () => { for (const k in KEYS) KEYS[k] = false; G.input.attack = false; });
  const cv = RENDER.cv;
  cv.addEventListener('contextmenu', (e) => e.preventDefault());
  let mouseDown = false;
  cv.addEventListener('pointerdown', (ev) => {
    if (!inGame() || G.modal) return;
    if (ev.pointerType === 'touch') document.body.classList.add('touch');
    const [wx, wy] = s2w(ev.clientX, ev.clientY), inp = G.input;
    inp.mouseAim = [wx, wy]; inp.mouseAimT = G.time;
    if (ev.button === 2) { useSkill(1); return; }
    const hit = pickAt(wx, wy);
    if (ev.pointerType === 'touch') { // touch: tap an NPC / item to walk to it; the stick does the rest
      if (hit && hit.npc) inp.target = { npc: true, x: hit.npc.x, y: hit.npc.y, r: 0, ref: hit.npc, dead: false };
      else if (hit && hit.loot) inp.moveTo = [hit.loot.x, hit.loot.y], inp.lootOnArrive = true;
      return;
    }
    mouseDown = true; cv.setPointerCapture(ev.pointerId);
    if (ev.shiftKey) { inp.attackHold = true; inp.attack = true; return; }
    if (hit && hit.enemy) { inp.target = hit.enemy; inp.attackHold = true; inp.moveTo = null; }
    else if (hit && hit.npc) { inp.target = { npc: true, x: hit.npc.x, y: hit.npc.y, r: 0, ref: hit.npc, dead: false }; }
    else if (hit && hit.loot) { inp.moveTo = [hit.loot.x, hit.loot.y]; inp.lootOnArrive = true; inp.target = null; }
    else { inp.moveTo = [wx, wy]; inp.target = null; inp.lootOnArrive = false; }
  });
  cv.addEventListener('pointermove', (ev) => {
    if (!inGame() || ev.pointerType === 'touch') return;
    const [wx, wy] = s2w(ev.clientX, ev.clientY), inp = G.input;
    inp.mouseAim = [wx, wy]; inp.mouseAimT = G.time;
    if (mouseDown && !inp.target && !inp.attack && !inp.lootOnArrive) inp.moveTo = [wx, wy];
    const hit = pickAt(wx, wy); cv.style.cursor = hit ? (hit.enemy ? 'crosshair' : 'pointer') : 'default';
  });
  const up = () => { mouseDown = false; G.input.attackHold = false; if (G.input.attack && !STICK.attackBtn) G.input.attack = false; };
  cv.addEventListener('pointerup', up); cv.addEventListener('pointercancel', up);
  // floating thumbstick
  const zone = $('stickZone'), base = $('stickBase'), knob = $('stickKnob'), RAD = 50;
  zone.addEventListener('pointerdown', (ev) => {
    if (STICK.active) return;
    document.body.classList.add('touch');
    STICK.active = true; STICK.id = ev.pointerId; STICK.ox = ev.clientX; STICK.oy = ev.clientY; STICK.dx = STICK.dy = 0;
    zone.setPointerCapture(ev.pointerId);
    base.classList.remove('hidden'); base.style.left = ev.clientX + 'px'; base.style.top = (ev.clientY - (window.innerHeight * 0.3)) + 'px';
    const r = zone.getBoundingClientRect(); base.style.left = (ev.clientX - r.left) + 'px'; base.style.top = (ev.clientY - r.top) + 'px';
    knob.style.transform = 'translate(0,0)';
    ev.preventDefault();
  });
  zone.addEventListener('pointermove', (ev) => {
    if (!STICK.active || ev.pointerId !== STICK.id) return;
    let dx = ev.clientX - STICK.ox, dy = ev.clientY - STICK.oy; const d = hyp(dx, dy);
    if (d > RAD) { dx = dx / d * RAD; dy = dy / d * RAD; }
    knob.style.transform = `translate(${dx}px,${dy}px)`;
    const m = Math.min(1, d / RAD); STICK.dx = m < 0.15 ? 0 : dx / RAD; STICK.dy = m < 0.15 ? 0 : dy / RAD;
  });
  const stickEnd = (ev) => { if (ev.pointerId !== STICK.id) return; STICK.active = false; STICK.dx = STICK.dy = 0; base.classList.add('hidden'); };
  zone.addEventListener('pointerup', stickEnd); zone.addEventListener('pointercancel', stickEnd);
  // action buttons fire on touch-down
  const btn = (id, down, upFn) => {
    const el = $(id);
    el.addEventListener('pointerdown', (ev) => { ev.preventDefault(); ev.stopPropagation(); el.classList.add('pressed'); try { el.setPointerCapture(ev.pointerId); } catch (_) {} down(); });
    const release = () => { el.classList.remove('pressed'); if (upFn) upFn(); };
    el.addEventListener('pointerup', release); el.addEventListener('pointercancel', release); el.addEventListener('lostpointercapture', release);
    el.addEventListener('contextmenu', (e) => e.preventDefault());
  };
  btn('sk0', () => { STICK.attackBtn = true; G.input.attack = true; useSkill(0); }, () => { STICK.attackBtn = false; G.input.attack = false; });
  btn('sk1', () => useSkill(1)); btn('sk2', () => useSkill(2)); btn('sk3', () => useSkill(3));
  btn('btnFlask', drinkFlask); btn('btnLoot', lootNearby); btn('btnInteract', interact);
  $('btnBag').onclick = () => openModal('bag');
  $('btnFilter').onclick = () => openModal('filter');
  $('btnMenu').onclick = () => openModal('menu');
  $('modal').addEventListener('pointerdown', (ev) => { if (ev.target.id === 'modal') closeModal(); });
  window.addEventListener('resize', () => { resize(); readSafe(); });
  document.addEventListener('visibilitychange', () => { if (document.hidden) { saveNow(); for (const k in KEYS) KEYS[k] = false; G.input.attack = false; } });
  window.addEventListener('pagehide', saveNow);
  if ('ontouchstart' in window || navigator.maxTouchPoints > 0) document.body.classList.add('touch');
}

// ============================================================================================
// 9. HUD, toasts and banners
// ============================================================================================
let lastToast = '', lastToastT = -9;
function toast(html) {
  if (!html) return;
  const box = $('toasts'), d = document.createElement('div');
  d.className = 'toast'; d.innerHTML = html; box.appendChild(d);
  while (box.children.length > 4) box.firstChild.remove();
  setTimeout(() => d.remove(), 2600);
}
function toastOnce(msg) { if (msg === lastToast && G.time - lastToastT < 1.5) return; lastToast = msg; lastToastT = G.time; toast(esc(msg)); }
function banner(title, sub) {
  const b = $('banner'), c = b.cloneNode(true);
  c.classList.remove('hidden'); c.querySelector('#bannerTitle').textContent = title; c.querySelector('#bannerSub').textContent = sub || '';
  b.replaceWith(c);
  clearTimeout(banner.t); banner.t = setTimeout(() => $('banner').classList.add('hidden'), 4000);
}
function addFloat(x, y, text, color, size = 1) { G.floats.push({ x, y, text: String(text), color, t: 1.0, size }); if (G.floats.length > 80) G.floats.shift(); }
function addFx(kind, x, y, o) { G.fx.push(Object.assign({ kind, x, y, t: o.max || 0.4, max: o.max || 0.4 }, o)); }
function questLine() {
  const h = H(), a = G.area;
  const prog = (r) => { const q = QUESTS[r], st = h.quests[r]; if (st === 'ready') return `<b>${esc(q.title)}</b>: return to Aldous`; if (st !== 'active') return ''; return `${esc(q.title)}: ${Math.min(h.qk[r] || 0, REGIONS[r].kills)}/${REGIONS[r].kills} · ${esc(ENEMY[REGIONS[r].boss].name.split(' the ')[0])} ${h.qb[r] ? '✓' : '✗'}`; };
  if (a.region) return prog(a.region) || (h.quests[a.region] === 'done' ? 'Region cleansed' : 'No quest taken here');
  for (const r of REGION_ORDER) { const s = prog(r); if (s) return s; }
  const o = elderOffer(h);
  if (o && o.action === 'accept') return 'Speak with <b>Elder Aldous</b>';
  if (canReforge(h)) return 'Bring the three shards to <b>Garrick</b>';
  if (h.crown) return `Rift Tier ${riftMaxTier(h)} awaits at the Rift Stone`;
  return '';
}
let hudT = 0;
const hudCache = {};
function setText(id, v) { if (hudCache[id] !== v) { hudCache[id] = v; $(id).innerHTML = v; } }
function setupHudSkills() {
  const c = CLASSES[H().cls];
  c.skills.forEach((k, i) => { const el = $('sk' + i); el.querySelector('span').textContent = SKILLS[k].icon; el.title = `${SKILLS[k].name} (${i === 0 ? 'Space/1' : i + 1})`; });
  $('btnFlask').title = 'Flask (Q)'; $('btnLoot').title = 'Loot (F)'; $('btnInteract').title = 'Interact (E)';
  $('mpFill').parentElement.classList.toggle('rage', !!c.rage);
  drawPortrait($('portrait'), c.sprite, H().cls === 'WEASEL');
  for (const k in hudCache) delete hudCache[k];
}
function updateHud(dt) {
  hudT -= dt; if (hudT > 0) return; hudT = 1 / 20;
  const h = H(), p = P(), s = G.stats, c = CLASSES[h.cls], a = G.area;
  $('hpFill').style.width = `${clamp(p.hp / s.maxHp, 0, 1) * 100}%`;
  setText('hpText', `${Math.ceil(p.hp)} / ${s.maxHp}${p.shield > 0 ? ` (+${Math.round(p.shield)})` : ''}`);
  if (c.rage) { $('mpFill').style.width = `${p.rage}%`; setText('mpText', `Rage ${Math.round(p.rage)}`); }
  else { $('mpFill').style.width = `${clamp(p.mana / Math.max(1, s.maxMana), 0, 1) * 100}%`; setText('mpText', `${Math.floor(p.mana)} / ${s.maxMana}`); }
  $('xpFill').style.width = `${h.level >= MAX_LEVEL ? 100 : h.xp / xpToNext(h.level) * 100}%`;
  setText('heroName', `${esc(h.name)} · Lv ${h.level}`);
  setText('purse', `● ${fmt(h.gold)} · ◆ ${fmt(h.shards)}${p.buff ? ` · ✦ ${p.buff.kind} ${Math.ceil(p.buff.t)}s` : ''}`);
  setText('flaskCount', String(h.flask));
  for (let i = 0; i < 4; i++) {
    const el = $('sk' + i), key = c.skills[i], S = SKILLS[key];
    el.style.setProperty('--cd', (p.cds[i] / (p.cdMax[i] || 1)).toFixed(3));
    el.classList.toggle('nores', !!((S.cost && p.mana < S.cost) || (S.rage && p.rage < S.rage)));
  }
  const n = nearestInteract();
  setText('interactLabel', n ? INTERACT_LABEL[n.kind] || 'Talk' : 'Talk');
  $('btnInteract').classList.toggle('dim', !n);
  $('btnLoot').classList.toggle('dim', !canLoot());
  $('filterOn').classList.toggle('hidden', !filterActive(h.filter));
  // tracker
  let tr;
  if (a.id === 'rift') {
    const pct = Math.min(100, Math.floor(a.riftDone / a.riftGoal * 100));
    tr = `<b>Rift T${a.plan.tier}</b> · ${esc(a.name)} · ${a.plan.mods.map((m) => RIFT_MODS.find((x) => x.id === m).tag).join(' · ')}<span class="riftProg"><i style="width:${pct}%;${pct >= 100 ? 'background:#ffc53d' : ''}"></i></span>`;
  } else tr = `<b>${esc(a.name)}</b>${a.levels ? ` · Lv ${a.levels[0]}–${a.levels[1]}` : ''}${questLine() ? ' · ' + questLine() : ''}`;
  setText('tracker', tr);
  // boss bar
  let boss = null;
  for (const e of a.enemies) if (!e.dead && (e.boss || e.guardian || (e.champ && e.champ.rank === 'RARE')) && e.state !== 'idle' && hyp(e.x - p.x, e.y - p.y) < 16) { if (!boss || e.boss) boss = e; }
  $('bossBar').classList.toggle('hidden', !boss);
  if (boss) { setText('bossName', esc(boss.champ && boss.champ.name ? boss.champ.name : boss.T.name) + ` · Lv ${boss.lvl}`); $('bossFill').style.width = `${boss.hp / boss.maxHp * 100}%`; }
  const gap = a.levels ? a.levels[0] - h.level : 0;
  $('danger').classList.toggle('hidden', gap < 2);
  if (gap >= 2) setText('danger', `⚠ Danger: Under-leveled (+${gap})`);
}

// ============================================================================================
// 10. Dialogs
// ============================================================================================
const UI = { tab: null, sel: null, src: null, smithTab: 'anvil', riftSel: 1, confirmReset: null };
function openModal(kind) {
  if (!inGame()) return;
  G.modal = kind; G.input.attack = false; KEYS.attack = false; G.input.moveTo = null; G.input.target = null;
  UI.sel = null; UI.src = null; UI.confirmReset = null;
  if (kind === 'riftstone') { const h = H(); UI.riftSel = h.rift.last && h.rift.last <= riftMaxTier(h) ? h.rift.last : riftMaxTier(h); if (!G.riftPlan || G.riftPlan.tier !== UI.riftSel) G.riftPlan = planRift(UI.riftSel); }
  if (kind === 'garrick') UI.smithTab = 'anvil';
  $('modal').classList.remove('hidden');
  renderModal();
}
function closeModal() { G.modal = null; $('modal').classList.add('hidden'); $('modalCard').innerHTML = ''; saveSoon(); }
function head(title, sub, portrait) {
  return `<div class="mHead">${portrait ? `<canvas width="96" height="96" data-portrait="${portrait}"></canvas>` : ''}<div class="one"><h2 class="one">${title}</h2>${sub ? `<div class="sub one">${sub}</div>` : ''}</div><button class="dark x" data-act="close">✕</button></div>`;
}
function renderModal() {
  const card = $('modalCard'), k = G.modal; if (!k) return;
  const scroll = card.querySelector('.mBody') ? card.querySelector('.mBody').scrollTop : 0;
  card.className = ['elder', 'waystone', 'menu', 'riftstone', 'filter'].includes(k) ? 'narrow' : '';
  if (k === 'riftstone' && H().crown) card.className = '';
  card.innerHTML = (MODALS[k] || (() => ''))();
  card.querySelectorAll('canvas[data-portrait]').forEach((cv) => drawPortrait(cv, cv.dataset.portrait, cv.dataset.portrait === 'weasel_skirmisher'));
  const b = card.querySelector('.mBody'); if (b) b.scrollTop = scroll;
}
document.addEventListener('click', (ev) => {
  const el = ev.target.closest('[data-act]'); if (!el || !$('modalCard').contains(el)) return;
  const fn = ACTIONS[el.dataset.act]; if (!fn) return;
  fn(el.dataset);
  if (!G.hero) return; // "Save & return to title" has already left the game
  markHero(); if (G.modal) renderModal(); updateHudNow();
});
function updateHudNow() { hudT = 0; if (inGame()) updateHud(0); }

// ---------- item views ----------
function findItem(src, id) {
  const h = H(); id = Number(id);
  if (src === 'bag') return h.bag.find((i) => i.id === id);
  if (src === 'eq') return SLOTS.map((s) => h.eq[s]).find((i) => i && i.id === id);
  if (src === 'stash') return SAVE.stash.find((i) => i.id === id);
  if (src === 'shop') return G.shop.find((i) => i.id === id);
  return null;
}
function cell(it, src, extra = '') {
  if (!it) return `<div class="cell" style="opacity:.35"></div>`;
  const sel = UI.sel === it.id && UI.src === src ? ' sel' : '';
  const locked = requiredLevel(it) > H().level ? ' locked' : '';
  return `<div class="cell r-${it.rarity}${sel}${locked}" data-act="select" data-src="${src}" data-id="${it.id}" title="${esc(it.name)}">${itemIcon(it)}${it.temper ? `<sup>+${it.temper}</sup>` : ''}<sub>${it.ilvl}</sub>${extra}</div>`;
}
function bagGrid(src = 'bag', cap = 24) {
  const list = src === 'stash' ? SAVE.stash : H().bag, n = src === 'stash' ? 20 : cap;
  let html = `<div class="grid${src === 'stash' ? ' g5' : ''}">`;
  for (let i = 0; i < n; i++) html += cell(list[i], src);
  return html + '</div>';
}
function equipGrid() {
  const h = H();
  return `<div class="equip">${SLOTS.map((s) => (h.eq[s] ? cell(h.eq[s], 'eq', `<small>${SLOT_NAME[s]}</small>`) : `<div class="cell"><small>${SLOT_NAME[s]}</small><span style="opacity:.3">${SLOT_ICON[s]}</span></div>`)).join('')}</div>`;
}
function fpMeter(it) {
  if (it.fp <= 0) return `<div class="sec">FORGING POTENTIAL</div><div class="bad">Locked: no Forging Potential left (still wearable)</div>`;
  return `<div class="sec">FORGING POTENTIAL · ${it.fp}/${it.fpMax || it.fp}</div><div class="fp"><i style="width:${it.fp / (it.fpMax || it.fp) * 100}%"></i></div>`;
}
function itemDetail(it, o = {}) {
  if (!it) return `<div class="muted">Tap an item to inspect it.</div>`;
  const h = H(), b = baseOf(it), req = requiredLevel(it), rar = it.parody ? 'PARODY' : it.rarity;
  let html = `<div class="itemD"><div class="nm r-${it.rarity}">${esc(it.name)}${it.temper ? ` <span class="gtxt">+${it.temper}</span>` : ''}</div>`;
  html += `<div>${RARITY[it.rarity].name}${it.parody ? ' (Parody)' : ''} · ${SLOT_NAME[it.slot]} · iLvl ${it.ilvl} · <span class="${req > h.level ? 'bad' : ''}">Req Lv ${req}</span></div>`;
  if (b && b.classes) html += `<div>Signature base · ${esc(b.name)}</div>${b.classes.includes(h.cls) ? `<div class="gtxt">★ ${CLASSES[h.cls].title} base</div>` : ''}`;
  else if (it.base !== it.name) html += `<div class="muted">${esc(it.base)}</div>`;
  const imp = statLines(it.implicit);
  if (imp.length) html += `<div class="sec">IMPLICIT</div>${imp.map((l) => `<div class="ln">${l}</div>`).join('')}`;
  const pre = it.affixes.filter((a) => AFFIX[a.t].prefix), suf = it.affixes.filter((a) => !AFFIX[a.t].prefix);
  const line = (a) => { const [lo, hi] = affixRange(a.t, it.ilvl, rar); return `<div class="ln">${STAT_TEXT[AFFIX[a.t].stat](a.v)} <span class="rng">[${lo}–${hi}]</span></div>`; };
  if (pre.length) html += `<div class="sec">PREFIXES</div>${pre.map(line).join('')}`;
  if (suf.length) html += `<div class="sec">SUFFIXES</div>${suf.map(line).join('')}`;
  if (it.temper) html += `<div class="sec">TEMPERED</div><div class="gtxt">+${it.temper} of ${maxTemper(it)} (+${6 * it.temper}% to every line)</div>`;
  const set = it.rarity === 'SET' ? SET_OF_PIECE[it.name] : null;
  if (set) { const worn = setBonus(h).counts[set.id] || 0; html += `<div class="sec">${esc(set.name.toUpperCase())} (${worn}/${set.pieces.length})</div>` + set.bonuses.map(([n, st]) => `<div class="ln ${worn >= n ? 'good' : 'muted'}">${n}-Piece: ${statLines(st).join(', ')}</div>`).join(''); }
  if (!o.noFp) html += fpMeter(it);
  if (it.flavor) html += `<div class="flav">${esc(it.flavor)}</div>`;
  if (it.rarity !== 'NORMAL' && isHandcrafted(it)) html += `<div class="muted">Handcrafted: refuses every orb but the Moonstone; Tempering still works.</div>`;
  const eqd = h.eq[it.slot];
  if (o.compare && eqd && eqd.id !== it.id) html += `<div class="sec">CURRENTLY WORN</div><div class="nm r-${eqd.rarity}" style="font-size:13px">${esc(eqd.name)}</div>${statLines(itemStats(eqd)).map((l) => `<div class="ln muted">${l}</div>`).join('')}`;
  return html + '</div>';
}
function selected() { return UI.sel ? findItem(UI.src, UI.sel) : null; }
function equipItem(it) {
  const h = H();
  if (requiredLevel(it) > h.level) return toast(`Requires Lv ${requiredLevel(it)}.`);
  const old = h.eq[it.slot];
  h.bag = h.bag.filter((i) => i.id !== it.id);
  h.eq[it.slot] = it; if (old) h.bag.push(old);
  UI.src = 'eq'; G.dirty = true; markHero();
}
function nextSelection(list, idx) { const n = list[idx] || list[idx - 1]; UI.sel = n ? n.id : null; }

// ---------- dialog bodies ----------
const MODALS = {
  elder() {
    const h = H(), o = elderOffer(h);
    let say, btn = '';
    if (!o) say = h.crown ? 'The Crown is whole and the King sleeps again, yet the Rifts it tore still bleed. Brave the Rift Stone, hero: every tier deeper is a tale for the fireside.'
      : regionDone(h, 'highroad') ? 'All three shards are in your keeping. Garrick by the forge can reforge the Sun-Seed Crown.' : 'Rest by the fire a while.';
    else if (o.action === 'accept') { say = QUESTS[o.r].offer; btn = `<button class="gold" data-act="acceptQuest" data-r="${o.r}">Accept: ${esc(QUESTS[o.r].title)}</button>`; }
    else if (o.action === 'turnin') { say = QUESTS[o.r].done; btn = `<button class="gold" data-act="turnIn" data-r="${o.r}">Turn In: ${esc(QUESTS[o.r].title)}</button>`; }
    else { const r = o.r; say = `${QUESTS[r].offer}<br><br><b>Progress:</b> ${Math.min(h.qk[r] || 0, REGIONS[r].kills)}/${REGIONS[r].kills} creatures · ${esc(ENEMY[REGIONS[r].boss].name)} ${h.qb[r] ? 'slain' : 'still lives'}.`; }
    const act = o ? `${REGIONS[o.r].act}: ${REGIONS[o.r].actName}` : h.crown ? 'Epilogue: The Shattered Crown' : 'Act IV complete';
    return head('Elder Aldous', act, 'elder_aldous') + `<div class="mBody"><div class="say">${say}</div><div class="row" style="margin:10px 0">${btn}<button class="parch" data-act="close">Farewell</button></div>` +
      `<div class="sec" style="font-weight:bold;margin-top:6px">The Crown of the Hollow King</div>${questList()}</div>`;
  },
  quartermaster() {
    const h = H(), it = selected();
    let actions = '';
    if (it && UI.src === 'shop') actions = `<button class="gold" data-act="buy" ${h.gold < buyPrice(it) || h.bag.length >= 24 ? 'disabled' : ''}>Buy for ● ${buyPrice(it)}</button>`;
    if (it && UI.src === 'bag') actions = `<button class="gold" data-act="sell">Sell for ● ${sellPrice(it)}</button>`;
    return head('Quartermaster Bramwell', `"Fair prices for fair folk." · ● ${fmt(h.gold)}`, 'quartermaster_bramwell') + `<div class="mBody"><div class="cols3">
      <div class="card"><h4>Wares (restock on rest)</h4><div class="grid g5" style="grid-template-columns:repeat(4,1fr)">${G.shop.map((i) => cell(i, 'shop')).join('')}</div></div>
      <div class="card"><h4>Your Bag (${h.bag.length}/24)</h4>${bagGrid()}<div class="row" style="margin-top:6px"><button class="parch" data-act="sellNormals">Sell all Normal</button></div></div>
      <div class="card">${itemDetail(it, { compare: true })}<div class="row" style="margin-top:8px">${actions}</div></div></div></div>`;
  },
  garrick() {
    const h = H(), it = selected();
    let crown = '';
    if (canReforge(h)) crown = `<div class="quest ready"><div class="t">Quest complete: Reforge the Sun-Seed Crown</div><div class="p">${Object.values(CROWN_SHARD).map((s) => `◈ ${s}`).join(' · ')}</div><button class="gold" data-act="reforge">Reforge the Crown</button></div>`;
    else if (UI.crownJust) crown = `<div class="quest ready"><div class="t">The Sun-Seed Crown is whole again!</div><div class="p">Shattered Crown Rifts unlocked at the Rift Stone.</div></div>`;
    const tabs = `<div class="tabs"><button class="tab ${UI.smithTab === 'anvil' ? 'on' : ''}" data-act="smithTab" data-t="anvil">🔨 Anvil</button><button class="tab ${UI.smithTab === 'orbs' ? 'on' : ''}" data-act="smithTab" data-t="orbs">✦ Orbs</button></div>`;
    let right = '';
    if (UI.smithTab === 'anvil') {
      if (it) {
        const c = temperCost(it), maxed = it.temper >= maxTemper(it), lockd = it.fp <= 0;
        right = `<div class="card"><h4>Temper</h4><div class="muted">Each rank: +6% to every stat line (max +${maxTemper(it)}${it.ilvl >= 15 ? ', iLvl 15+' : ''}).</div>
          <div class="row" style="margin-top:6px"><button class="gold" data-act="temper" ${maxed || lockd || h.gold < c.gold || h.shards < c.shards ? 'disabled' : ''}>${maxed ? 'Fully tempered' : lockd ? 'Locked' : `Temper +${it.temper + 1} · ● ${c.gold} ◆ ${c.shards}`}</button>
          ${UI.src === 'bag' ? `<button class="dark" data-act="salvage">Salvage → ◆ ${salvageValue(it)}</button>` : ''}</div></div>`;
      } else right = `<div class="card muted">Select gear to temper, or bag items to salvage into Forge Shards.</div>`;
    } else {
      right = `<div class="card"><h4>Woodland Crafting Orbs</h4>${ORB_KEYS.map((k) => { const o = ORBS[k]; return `<div class="wrow"><span style="font-size:22px">${o.icon}</span><div class="f"><b>${o.name}</b> ×${h.orbs[k]}<br><small>${o.desc}</small></div>
        <button class="gold" data-act="orb" data-o="${k}" ${!it || !h.orbs[k] ? 'disabled' : ''}>Use</button><button class="parch" data-act="buyOrb" data-o="${k}" ${h.shards < o.price ? 'disabled' : ''}>◆${o.price}</button></div>`; }).join('')}</div>
        <div class="card" style="margin-top:8px"><h4>Orb Exchange</h4>
        <div class="wrow"><div class="f">5 ${ORBS.TRANSMUTE.plural} → 1 ${ORBS.ALTER.name}</div><button class="parch" data-act="exchange" data-x="1" ${h.orbs.TRANSMUTE < 5 ? 'disabled' : ''}>Trade</button></div>
        <div class="wrow"><div class="f">5 ${ORBS.ALTER.plural} + ◆5 → 1 ${ORBS.REGAL.name}</div><button class="parch" data-act="exchange" data-x="2" ${h.orbs.ALTER < 5 || h.shards < 5 ? 'disabled' : ''}>Trade</button></div></div>`;
    }
    return head('Blacksmith Garrick', `"Bring me iron, I'll bring you edges." · ● ${fmt(h.gold)} · ◆ ${fmt(h.shards)}`, 'garrick') + tabs + `<div class="mBody">${crown}<div class="cols3">
      <div class="card"><h4>Worn</h4>${equipGrid()}</div><div class="card"><h4>Bag</h4>${bagGrid()}<div style="margin-top:8px">${itemDetail(it)}</div></div><div>${right}</div></div></div>`;
  },
  stash() {
    const it = selected();
    return head('Shared Stash', 'Shared by every hero in this browser · tap an item, then move it', 'stash_chest') + `<div class="mBody"><div class="cols3">
      <div class="card"><h4>Stash (${SAVE.stash.length}/20)</h4>${bagGrid('stash')}</div><div class="card"><h4>Bag (${H().bag.length}/24)</h4>${bagGrid()}</div>
      <div class="card">${itemDetail(it, { noFp: false })}<div class="row" style="margin-top:8px">${it ? `<button class="gold" data-act="stashMove">${UI.src === 'stash' ? 'Withdraw to Bag' : 'Deposit to Stash'}</button>` : ''}</div></div></div></div>`;
  },
  waystone() {
    const h = H();
    const row = (id, name, lv, ok, why) => `<div class="wrow" style="${ok ? '' : 'opacity:.55'}"><div class="f"><b>${name}</b>${lv ? ` <small>Lv ${lv[0]}–${lv[1]}</small>` : ''}${ok ? '' : `<br><small>${why}</small>`}</div>
      ${ok && G.area.id !== id ? `<button class="gold" data-act="travel" data-r="${id}">Travel</button>` : ok ? '<small>You are here</small>' : ''}
      ${ok && id !== 'town' ? `<button class="parch" data-act="resetRegion" data-r="${id}" title="Reset Region">${UI.confirmReset === id ? 'Confirm?' : '↺'}</button>` : ''}</div>`;
    const why = { causeway: 'Slay Grimfang to wake this stone.', abbey: 'Turn in Briar Hollow and break Gatekeeper Vesper.', foundry: 'Cleanse the Sunken Abbey.', highroad: 'Stoke out the Coppermill.' };
    return head('Ancient Waystone', 'Warp between attuned stones · ↺ resets a region', 'waystone') + `<div class="mBody"><div class="list">${row('town', 'Oakhaven Watch', null, true)}${REGION_ORDER.map((r) => row(r, REGIONS[r].name, REGIONS[r].levels, regionUnlocked(h, r), why[r])).join('')}</div></div>`;
  },
  riftstone() {
    const h = H();
    if (!h.crown) return head('Rift Stone', 'Dormant', null) + `<div class="mBody"><div class="say">The obelisk is cold. Its cracks remember a crown. (Reforge the Sun-Seed Crown at Garrick to awaken the Shattered Crown Rifts.)</div></div>`;
    const plan = G.riftPlan, max = riftMaxTier(h), b = RIFT_BIOMES[plan.biome];
    let ledger = '';
    for (let t = max; t >= 1; t--) ledger += `<div class="lrow ${t === UI.riftSel ? 'sel' : ''}" data-act="riftPick" data-t="${t}"><span class="f" style="flex:1">T${t} · Lv ${riftLevel(t)}</span><span class="tick std">${h.rift.std.includes(t) ? '✓' : '·'}</span><span class="tick emp">${h.rift.emp.includes(t) ? '✓' : '·'}</span></div>`;
    ledger += `<div class="lrow muted">T${max + 1} sealed</div>`;
    return head('Rift Stone', 'Shattered Crown Rifts', null) + `<div class="mBody"><div class="mastery">Rift Mastery Bonus: +${masteryPct(h)}% item &amp; shard quantity in Rifts</div><div class="cols">
      <div class="card"><h4>Tier ${plan.tier} · Monster Lv ${riftLevel(plan.tier)} · iLvl ${riftItemLevel(plan.tier)}</h4>
        <div class="row"><button class="parch" data-act="riftTier" data-d="-1" ${plan.tier <= 1 ? 'disabled' : ''}>−</button><b style="font-size:20px">T${plan.tier}</b><button class="parch" data-act="riftTier" data-d="1" ${plan.tier >= max ? 'disabled' : ''}>+</button><button class="parch" data-act="riftReroll">🎲 Reroll</button></div>
        <p><b>${esc(b.name)}</b> · Guardian: ${esc(ENEMY[b.boss].name)}</p>${plan.mods.map((m) => { const x = RIFT_MODS.find((q) => q.id === m); return `<div>• ${x.name}: <i>${x.tag}</i></div>`; }).join('')}
        <div class="row" style="margin-top:10px"><button class="gold" data-act="riftOpen">Open Rift</button><button class="dark" data-act="riftEmpower" ${h.shards < 10 ? 'disabled' : ''}>Empower ◆10 &amp; Open</button></div>
        <p class="muted">Clear 70% of the Rift to summon its Guardian. Empowered Rifts drop more orbs and tick both Ledger boxes.</p></div>
      <div class="card"><h4>Rift Ledger <small>(✓ Standard · <span style="color:#7a40d0">✓ Empowered</span>)</small></h4><div class="ledger">${ledger}</div></div></div></div>`;
  },
  bag() {
    const tabs = ['gear', 'sheet', 'quests'], names = { gear: '🎒 Gear & Bag', sheet: '📜 Hero Sheet', quests: '👑 Quests' };
    UI.tab = UI.tab || 'gear';
    const h = H(), it = selected(), town = G.area.id === 'town';
    let body = '';
    if (UI.tab === 'gear') {
      let actions = '';
      if (it && UI.src === 'bag') actions = `<button class="gold" data-act="equip" ${requiredLevel(it) > h.level ? 'disabled' : ''}>${requiredLevel(it) > h.level ? `Requires Lv ${requiredLevel(it)}` : 'Equip'}</button><button class="dark" data-act="salvage">Salvage ◆${salvageValue(it)}</button>${town ? `<button class="parch" data-act="sell">Sell ●${sellPrice(it)}</button>` : ''}<button class="parch" data-act="drop">Drop</button>`;
      if (it && UI.src === 'eq') actions = `<button class="parch" data-act="unequip" ${h.bag.length >= 24 ? 'disabled' : ''}>Unequip</button>`;
      body = `<div class="cols3"><div class="card"><h4>Worn</h4>${equipGrid()}</div><div class="card"><h4>Bag (${h.bag.length}/24) <button class="chip" data-act="openFilter">🔍 Loot Filter</button></h4>${bagGrid()}
        <div class="muted" style="margin-top:6px">⚗ Flask ${h.flask}/3 · Orbs: ${ORB_KEYS.filter((k) => h.orbs[k]).map((k) => `${ORBS[k].icon}${h.orbs[k]}`).join(' ') || 'none'}</div></div>
        <div class="card">${itemDetail(it, { compare: UI.src === 'bag' })}<div class="row" style="margin-top:8px">${actions}</div></div></div>`;
    } else if (UI.tab === 'sheet') {
      const s = G.stats, c = CLASSES[h.cls], sb = setBonus(h);
      body = `<div class="cols"><div class="card"><h4>${esc(h.name)} · Level ${h.level} ${c.title}</h4><div class="muted">${c.blurb}</div>
        <div style="margin-top:6px">XP ${fmt(h.xp)} / ${fmt(xpToNext(h.level))}</div>${STAT_KEYS.map((k) => `<div class="stat"><span>${STAT_TEXT[k]('').replace(/^\+?%?\s?/, '').replace(/^% /, '')}</span><b>${s[k] || 0}${/Pct|Chance/.test(k) ? '%' : ''}</b></div>`).join('')}
        <div class="stat"><span>Evasion (cap 30, skills to 75)</span><b>${Math.min(30, s.evasionPct)}%</b></div></div>
        <div class="card"><h4>Skills</h4>${c.skills.map((k, i) => `<div class="skillLine"><div class="ic">${SKILLS[k].icon}</div><div><b>${SKILLS[k].name}</b> <small>${i === 0 ? 'Attack' : SKILLS[k].rage ? `${SKILLS[k].rage}+ Rage · ${SKILLS[k].cd} s` : `${SKILLS[k].cost ? SKILLS[k].cost + ' MP · ' : ''}${SKILLS[k].cd} s`} · key ${i === 0 ? 'Space/1' : i + 1}</small><small>${SKILLS[k].desc}</small></div></div>`).join('')}
        <h4 style="margin-top:8px">Sets</h4>${SETS.filter((st) => sb.counts[st.id]).map((st) => `<div>${esc(st.name)}: ${sb.counts[st.id]}/${st.pieces.length}</div>`).join('') || '<div class="muted">No set pieces worn.</div>'}</div></div>`;
    } else body = questList();
    return head(`${esc(h.name)}'s Pack`, `Lv ${h.level} ${CLASSES[h.cls].title} · ● ${fmt(h.gold)} · ◆ ${fmt(h.shards)}`, CLASSES[h.cls].sprite) +
      `<div class="tabs">${tabs.map((t) => `<button class="tab ${UI.tab === t ? 'on' : ''}" data-act="tab" data-t="${t}">${names[t]}</button>`).join('')}</div><div class="mBody">${body}</div>`;
  },
  filter() {
    const h = H(), f = h.filter, ground = G.area.drops.filter((d) => d.kind === 'item'), shown = ground.filter((d) => filterShows(h, d.item)).length;
    const chip = (act, on, label, data = '') => `<button class="chip ${on ? 'on' : ''}" data-act="${act}" ${data}>${label}</button>`;
    return head('Loot Filter', `On the ground: ${shown} shown · ${ground.length - shown} hidden`, null) + `<div class="mBody">
      <div class="card"><h4>Minimum rarity</h4><div class="row">${['ALL', 'MAGIC', 'RARE'].map((r) => chip('fRarity', f.rarity === r, r === 'ALL' ? 'Show all' : r === 'MAGIC' ? 'Magic+' : 'Rare+', `data-r="${r}"`)).join('')}</div></div>
      <div class="card" style="margin-top:6px"><h4>Minimum item level</h4><div class="row"><button class="parch" data-act="fIlvl" data-d="-5">−5</button><button class="parch" data-act="fIlvl" data-d="-1">−1</button><b style="font-size:18px;min-width:40px;text-align:center">${f.ilvl}</b><button class="parch" data-act="fIlvl" data-d="1">+1</button><button class="parch" data-act="fIlvl" data-d="5">+5</button></div></div>
      <div class="card" style="margin-top:6px"><h4>Slots</h4><div class="row">${SLOTS.map((s) => chip('fSlot', f.slots[s] !== false, `${SLOT_ICON[s]} ${SLOT_NAME[s]}`, `data-s="${s}"`)).join('')}</div></div>
      <div class="card" style="margin-top:6px"><h4>Class bases</h4><div class="row">${chip('fClass', f.classHL, `★ Always show &amp; highlight ${CLASSES[h.cls].title} signature bases`)}</div>
      <div class="muted" style="margin-top:4px">Always shown: Set and Relic items. Gold, shards and orbs are never filtered.</div></div>
      <div class="row" style="margin-top:8px"><button class="parch" data-act="fReset">Reset</button><button class="gold" data-act="close">Done</button></div></div>`;
  },
  menu() {
    return head('Paused', esc(H().name), CLASSES[H().cls].sprite) + `<div class="mBody"><div class="list">
      <button class="gold" data-act="close">▶ Resume</button><button class="parch" data-act="exportSave">⬇ Export Saves (JSON)</button><button class="dark" data-act="toTitle">Save &amp; return to title</button></div>
      <div class="card" style="margin-top:10px;font-size:13px"><h4>Controls</h4>
      <b>Desktop:</b> WASD / arrows to move, or click the ground to walk · click a foe to attack it · Space or 1 attack (hold) · 2 / 3 / 4 skills · right-click casts skill 2 · E talk / use · F loot · Q flask · I bag · L loot filter · Esc menu.<br>
      <b>Touch:</b> drag anywhere on the left side for the thumbstick · tap the round buttons for attack (hold), skills, flask, loot and talk · tap an NPC to walk to it.</div></div>`;
  },
};
function questList() {
  const h = H();
  let html = '';
  for (const r of REGION_ORDER) {
    const q = QUESTS[r], st = h.quests[r], R0 = REGIONS[r];
    const prog = st === 'active' || st === 'ready' ? `${Math.min(h.qk[r] || 0, R0.kills)}/${R0.kills} creatures · ${esc(ENEMY[R0.boss].name)} ${h.qb[r] ? '✓' : '✗'}${R0.warden ? ` · Seal Key ${h.keys[r] ? '✓' : '✗'} (${esc(ENEMY[R0.warden].name.split(',')[0])})` : ''}` : st === 'done' ? 'Complete' : 'Not yet offered';
    html += `<div class="quest ${st === 'done' ? 'done' : st === 'ready' ? 'ready' : ''}"><div class="t">${R0.act} · ${esc(q.title)}</div><div class="p">${R0.name} (Lv ${R0.levels[0]}–${R0.levels[1]}) · ${prog}</div><div class="p muted">Reward: ● ${q.gold}${q.shards ? ` · ◆ ${q.shards}` : ''} · ${q.xp} XP · ${RARITY[q.reward.rarity].name} item</div></div>`;
  }
  html += `<div class="quest ${h.crown ? 'done' : canReforge(h) ? 'ready' : ''}"><div class="t">Reforge the Sun-Seed Crown (Garrick)</div><div class="p">${Object.entries(CROWN_SHARD).map(([r, s]) => `${hasShard(h, r) ? '◈' : '◇'} ${s}`).join(' · ')}${h.crown ? ' · Reforged' : ''}</div></div>`;
  return html;
}
function restockShop() {
  const h = G.hero; if (!h) return;
  const ilvl = Math.max(1, h.level);
  G.shop = [];
  for (let i = 0; i < 8; i++) {
    const r = R(), rar = r < 0.03 ? 'RARE' : r < 0.32 ? 'MAGIC' : 'NORMAL';
    let base = null;
    if (i === 0 && ilvl >= SIG) { const sig = BASES.filter((b) => b.classes && b.classes.includes(h.cls)); base = pick(sig); }
    G.shop.push(makeItem(h, base ? base.slot : pick(SLOTS), rar, ilvl, base));
  }
}
const ACTIONS = {
  close() { closeModal(); },
  select(d) { if (UI.sel === Number(d.id) && UI.src === d.src && G.modal === 'bag' && d.src === 'bag') { const it = selected(); if (it && requiredLevel(it) <= H().level) equipItem(it); return; } UI.sel = Number(d.id); UI.src = d.src; },
  tab(d) { UI.tab = d.t; UI.sel = null; },
  acceptQuest(d) { acceptQuest(H(), d.r); toast(`Quest accepted: ${QUESTS[d.r].title}`); if (H().quests[d.r] === 'ready') toast('Already done! Your past deeds count.'); G.dirty = true; },
  turnIn(d) {
    const h = H(), q = QUESTS[d.r];
    h.quests[d.r] = 'done'; h.gold += q.gold; h.shards += q.shards;
    const it = q.reward.slot ? makeItem(h, q.reward.slot, q.reward.rarity, q.reward.ilvl) : (q.reward.rarity === 'RELIC' ? makeItem(h, pick(SLOTS), 'RELIC', q.reward.ilvl) : makeItem(h, pick(SLOTS), q.reward.rarity, q.reward.ilvl));
    if (h.bag.length < 24) h.bag.push(it); else SAVE.stash.length < 20 ? SAVE.stash.push(it) : null;
    gainXp(q.xp);
    toast(`Quest complete! ● ${q.gold}${q.shards ? ` ◆ ${q.shards}` : ''} · ${q.xp} XP · <span style="color:${RARITY[it.rarity].color}">${esc(it.name)}</span>`);
    if (d.r === 'briar') toast('The Waystone now reaches the Abbey Causeway.');
    G.dirty = true;
  },
  buy() { const h = H(), it = selected(); if (!it || h.gold < buyPrice(it) || h.bag.length >= 24) return; h.gold -= buyPrice(it); G.shop = G.shop.filter((i) => i !== it); h.bag.push(it); UI.sel = null; G.dirty = true; },
  sell() { const h = H(), it = selected(); if (!it || G.area.id !== 'town') return; const idx = h.bag.indexOf(it); h.gold += sellPrice(it); h.bag.splice(idx, 1); nextSelection(h.bag, idx); G.dirty = true; },
  sellNormals() { const h = H(); let g = 0; h.bag = h.bag.filter((i) => { if (i.rarity === 'NORMAL' && !i.starter) { g += sellPrice(i); return false; } return true; }); h.gold += g; UI.sel = null; toast(`Sold for ● ${g}`); G.dirty = true; },
  salvage() { const h = H(), it = selected(); if (!it || UI.src !== 'bag') return; const idx = h.bag.indexOf(it); const v = salvageValue(it); h.shards += v; h.bag.splice(idx, 1); nextSelection(h.bag, idx); toast(`Salvaged into ◆ ${v}`); G.dirty = true; },
  drop() { const h = H(), it = selected(); if (!it) return; h.bag = h.bag.filter((i) => i !== it); G.area.drops.push({ kind: 'item', item: it, x: P().x + 0.6, y: P().y + 0.3, t: 0 }); UI.sel = null; G.dirty = true; },
  equip() { const it = selected(); if (it) equipItem(it); },
  unequip() { const h = H(), it = selected(); if (!it || h.bag.length >= 24) return; delete h.eq[it.slot]; h.bag.push(it); UI.src = 'bag'; G.dirty = true; },
  smithTab(d) { UI.smithTab = d.t; },
  temper() {
    const h = H(), it = selected(); if (!it) return; const c = temperCost(it);
    if (it.temper >= maxTemper(it) || it.fp <= 0 || h.gold < c.gold || h.shards < c.shards) return;
    h.gold -= c.gold; h.shards -= c.shards; it.temper++; const sp = fpSpend(true); it.fp = Math.max(0, it.fp - sp);
    toast(sp === 0 ? '✦ Critical Craft! No Forging Potential spent.' : `Tempered to +${it.temper} (−${sp} Forging Potential)`); G.dirty = true;
  },
  orb(d) { const it = selected(); if (!it) return; const r = applyOrb(H(), it, d.o); if (typeof r === 'string') toast(esc(r)); else toast(r.spend === 0 ? '✦ Critical Craft! No Forging Potential spent.' : `${ORBS[d.o].name} used (−${r.spend} Forging Potential)`); G.dirty = true; },
  buyOrb(d) { const h = H(), o = ORBS[d.o]; if (h.shards < o.price) return; h.shards -= o.price; h.orbs[d.o]++; G.dirty = true; },
  exchange(d) { const h = H(); if (d.x === '1' && h.orbs.TRANSMUTE >= 5) { h.orbs.TRANSMUTE -= 5; h.orbs.ALTER++; } else if (d.x === '2' && h.orbs.ALTER >= 5 && h.shards >= 5) { h.orbs.ALTER -= 5; h.shards -= 5; h.orbs.REGAL++; } G.dirty = true; },
  reforge() {
    const h = H(); if (!canReforge(h)) return;
    h.crown = true; const crown = makeItem(h, 'HEAD', 'RELIC', 25, BASE_BY_NAME['Starweave Circlet']); crown.name = 'The Sun-Seed Crown';
    if (h.bag.length < 24) h.bag.push(crown); else SAVE.stash.push(crown);
    UI.crownJust = true; banner('The Sun-Seed Crown is whole!', 'The Rift Stone in Oakhaven awakens.'); G.dirty = true;
  },
  stashMove() {
    const h = H(), it = selected(); if (!it) return;
    if (UI.src === 'stash') { if (h.bag.length >= 24) return toast('Your bag is full.'); SAVE.stash = SAVE.stash.filter((i) => i !== it); it.id = h.nextItemId++; h.bag.push(it); }
    else { if (SAVE.stash.length >= 20) return toast('The stash is full.'); h.bag = h.bag.filter((i) => i !== it); SAVE.stash.push(it); }
    UI.sel = null; G.dirty = true; saveNow();
  },
  travel(d) { closeModal(); if (d.r === 'town') enterArea('town'); else enterArea(d.r); },
  resetRegion(d) { if (UI.confirmReset !== d.r) { UI.confirmReset = d.r; return; } resetRegions(false, d.r); UI.confirmReset = null; toast(`${d.r === 'town' ? '' : REGIONS[d.r].name} reset: its creatures and boss stir again.`); if (G.area.region === d.r) { closeModal(); enterArea(d.r); } },
  riftTier(d) { const t = clamp(G.riftPlan.tier + Number(d.d), 1, riftMaxTier(H())); G.riftPlan = planRift(t); UI.riftSel = t; H().rift.last = t; },
  riftPick(d) { const t = Number(d.t); G.riftPlan = planRift(t); UI.riftSel = t; H().rift.last = t; },
  riftReroll() { G.riftPlan = planRift(G.riftPlan.tier); },
  riftOpen() { openRift(false); },
  riftEmpower() { openRift(true); },
  openFilter() { openModal('filter'); },
  fRarity(d) { H().filter.rarity = d.r; G.dirty = true; },
  fIlvl(d) { const f = H().filter; f.ilvl = clamp(f.ilvl + Number(d.d), 0, 40); G.dirty = true; },
  fSlot(d) { const f = H().filter; f.slots[d.s] = f.slots[d.s] === false; G.dirty = true; },
  fClass() { const f = H().filter; f.classHL = !f.classHL; G.dirty = true; },
  fReset() { H().filter = newHero(H().cls, '').filter; G.dirty = true; },
  exportSave() { saveNow(); exportSaves(); },
  toTitle() { closeModal(); exitToTitle(); },
};

// ============================================================================================
// 11. Saves (localStorage + JSON export / import)
// ============================================================================================
const SAVE_KEY = 'froddom_web_v1';
let SAVE = { slots: [null, null, null, null, null, null], stash: [] };
function loadSaves() {
  try { const raw = localStorage.getItem(SAVE_KEY); if (raw) { const s = JSON.parse(raw); if (validSave(s)) SAVE = normalizeSave(s); } }
  catch (e) { console.warn('save unreadable, starting fresh', e); }
}
function validSave(s) { return s && Array.isArray(s.slots) && Array.isArray(s.stash || []); }
function normalizeSave(s) { const slots = s.slots.slice(0, 6); while (slots.length < 6) slots.push(null); return { slots: slots.map((h) => (h && h.cls && CLASSES[h.cls] ? migrateHero(h) : null)), stash: (s.stash || []).slice(0, 20) }; }
function saveNow() {
  if (G.hero && G.slot >= 0) { G.hero.played = (G.hero.played || 0); SAVE.slots[G.slot] = G.hero; }
  try { localStorage.setItem(SAVE_KEY, JSON.stringify(SAVE)); } catch (e) { console.warn('save failed', e); }
  G.dirty = false; G.saveT = 0;
}
function saveSoon() { G.dirty = true; }
function exportSaves() {
  const blob = new Blob([JSON.stringify({ app: 'froddom-web', version: 1, exported: new Date().toISOString(), data: SAVE }, null, 1)], { type: 'application/json' });
  const a = document.createElement('a'); a.href = URL.createObjectURL(blob); a.download = `froddom-saves-${new Date().toISOString().slice(0, 10)}.json`;
  document.body.appendChild(a); a.click(); setTimeout(() => { URL.revokeObjectURL(a.href); a.remove(); }, 500);
  toast('Saves exported.');
}
function importSaves(file) {
  const fr = new FileReader();
  fr.onload = () => {
    try {
      const j = JSON.parse(fr.result), data = j && j.data ? j.data : j;
      if (!validSave(data)) throw new Error('not a Froddom save');
      if (!confirm('Replace every hero and the Shared Stash in this browser with the imported saves?')) return;
      SAVE = normalizeSave(data); saveNow(); renderTitle(); toast('Saves imported.');
    } catch (e) { alert('That file is not a Froddom save: ' + e.message); }
  };
  fr.readAsText(file);
}

// ============================================================================================
// 12. Title, hero creation and the main loop
// ============================================================================================
let SCREEN = 'title';
function showScreen(s) {
  SCREEN = s;
  $('title').classList.toggle('hidden', s !== 'title'); $('create').classList.toggle('hidden', s !== 'create'); $('hud').classList.toggle('hidden', s !== 'game');
  if (s === 'game') setupHudSkills();
}
function heroProgress(h) {
  if (h.crown) return `Rift Tier ${riftMaxTier(h)} · Crown reforged`;
  const o = elderOffer(h); const r = o ? o.r : 'highroad';
  return `${REGIONS[r].act}: ${REGIONS[r].name}`;
}
function renderTitle() {
  const g = $('slotGrid'); g.innerHTML = '';
  SAVE.slots.forEach((h, i) => {
    const d = document.createElement('div');
    if (!h) { d.className = 'slot empty'; d.textContent = '＋ New Hero'; d.onclick = () => openCreate(i); }
    else {
      d.className = 'slot';
      d.innerHTML = `<canvas width="144" height="144"></canvas><div class="one"><div class="nm one">${esc(h.name)}</div><div class="cl">Level ${h.level} ${CLASSES[h.cls].title}</div><div class="act2 one">${esc(heroProgress(h))}</div><div class="act2">● ${fmt(h.gold)} · ◆ ${fmt(h.shards)}</div></div><button class="del" title="Delete hero">✕</button>`;
      d.onclick = (ev) => { if (ev.target.classList.contains('del')) { if (confirm(`Delete ${h.name} forever?`)) { SAVE.slots[i] = null; saveNow(); renderTitle(); } return; } startGame(i); };
      drawPortrait(d.querySelector('canvas'), CLASSES[h.cls].sprite, h.cls === 'WEASEL');
    }
    g.appendChild(d);
  });
}
const CREATE = { slot: 0, cls: 'PALADIN' };
function openCreate(slot) { CREATE.slot = slot; CREATE.cls = 'PALADIN'; $('heroNameInput').value = randomName('PALADIN'); renderCreate(); showScreen('create'); }
function renderCreate() {
  const list = $('classList'); list.innerHTML = '';
  for (const k of CLASS_KEYS) {
    const c = CLASSES[k], row = document.createElement('div');
    row.className = 'classRow' + (k === CREATE.cls ? ' sel' : '');
    row.innerHTML = `<canvas width="108" height="108"></canvas><div class="one"><b class="one">${c.name}</b><small>HP ${c.base.maxHp} • ${c.rage ? 'Rage' : 'MP ' + c.base.maxMana} • Armour ${c.base.armour}</small></div>`;
    row.onclick = () => { const old = CREATE.cls; CREATE.cls = k; const inp = $('heroNameInput'); if (!inp.value || NAME_PARTS[old][1].some((n) => inp.value.endsWith(n))) inp.value = randomName(k); renderCreate(); };
    drawPortrait(row.querySelector('canvas'), c.sprite, k === 'WEASEL');
    list.appendChild(row);
  }
  const c = CLASSES[CREATE.cls];
  $('spotlight').innerHTML = `<canvas id="spotCv" width="240" height="240"></canvas><h3>${c.name}</h3><div style="text-align:center;font-size:13px">HP ${c.base.maxHp} (+${c.hpL}/lvl) • ${c.rage ? 'Stuffing Rage' : `MP ${c.base.maxMana}`} • Armour ${c.base.armour} • Move ${c.move.toFixed(2)}</div><div class="blurb">${c.blurb}</div>` +
    c.skills.map((k, i) => { const S = SKILLS[k]; return `<div class="skillLine"><div class="ic">${S.icon}</div><div><b>${S.name}</b> <small>${i === 0 ? 'Attack' : S.rage ? `${S.rage}+ Rage · ${S.cd} s` : i === 3 ? `Dash · ${S.cd} s` : `${S.cost} MP · ${S.cd} s`}</small><small>${S.desc}</small></div></div>`; }).join('');
}
function exitToTitle() { saveNow(); G.hero = null; G.area = null; G.p = null; G.slot = -1; renderTitle(); showScreen('title'); }

let lastT = 0;
function frame(now) {
  const dt = Math.min(0.05, (now - lastT) / 1000 || 0); lastT = now;
  if (SCREEN === 'create') { const cv = $('spotCv'); if (cv) drawFigure(cv, CLASSES[CREATE.cls].sprite, now / 1000, Math.floor(now / 700) % 4 === 3 ? 'action' : 'idle'); }
  if (inGame()) {
    if (!G.modal) {
      G.time += dt;
      updateHero(dt);
      if (G.area) { updateEnemies(dt); updateProjectiles(dt); updateHazards(dt); updateFields(dt); }
      if (G.input.lootOnArrive && !G.input.moveTo) { G.input.lootOnArrive = false; lootNearby(); }
      for (const f of G.floats) { f.t -= dt; f.y -= dt * 0.9; }
      G.floats = G.floats.filter((f) => f.t > 0);
      for (const f of G.fx) f.t -= dt;
      G.fx = G.fx.filter((f) => f.t > 0);
      if (G.hero) G.hero.played += dt;
    }
    if (G.area) { render(); updateHud(dt); }
    G.saveT += dt;
    if (G.dirty && G.saveT > 3) saveNow();
  }
  requestAnimationFrame(frame);
}
function boot() {
  RENDER.cv = $('world'); RENDER.ctx = RENDER.cv.getContext('2d');
  resize(); readSafe(); loadSaves(); setupInput();
  $('btnBackTitle').onclick = () => { renderTitle(); showScreen('title'); };
  $('btnRandomName').onclick = () => { $('heroNameInput').value = randomName(CREATE.cls); };
  $('btnEnter').onclick = () => {
    const name = ($('heroNameInput').value || CLASSES[CREATE.cls].def).trim().slice(0, 18) || CLASSES[CREATE.cls].def;
    SAVE.slots[CREATE.slot] = newHero(CREATE.cls, name); saveNow(); startGame(CREATE.slot);
  };
  $('heroNameInput').addEventListener('keydown', (e) => { if (e.key === 'Enter') $('btnEnter').click(); });
  $('btnExport').onclick = exportSaves;
  $('fileImport').onchange = (e) => { if (e.target.files[0]) importSaves(e.target.files[0]); e.target.value = ''; };
  loadSprites().then(() => { $('loading').classList.add('hidden'); renderTitle(); showScreen('title'); requestAnimationFrame(frame); });
}
// A small handle for testers and automated checks (e.g. FRODDOM.G.hero in the console).
window.FRODDOM = { G, enterArea, gainXp, useSkill, openModal, closeModal, saveNow, get SAVE() { return SAVE; }, interact, lootNearby, ENEMY, REGIONS };
boot();
})();
