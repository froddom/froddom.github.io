// Session 74: the Star Chart, a Vision and the Rift Stone (Session 75: also before Aurelion falls, and a worn Set) in the built web edition, on an upright phone (360 x 800, touch) and a desktop, headless.
// Run it from a directory where `npm i playwright-core` has been done: node <repo>/tools/test_star_chart.mjs [folder, default docs/]; SHOTS=dir keeps screenshots, ONLY=wasm|js picks an edition, WALK=<part of a walk's name> a walk
import { createRequire } from 'module'; import fs from 'fs'; import http from 'http'; import os from 'os'; import path from 'path'; import { fileURLToPath } from 'url';
const { chromium } = createRequire(process.cwd() + '/')('playwright-core');
const root = path.resolve(process.argv[2] ?? path.join(path.dirname(fileURLToPath(import.meta.url)), '../docs'));
const TYPES = { '.html': 'text/html', '.js': 'text/javascript', '.mjs': 'text/javascript', '.wasm': 'application/wasm', '.png': 'image/png', '.webp': 'image/webp' };
const server = http.createServer((q, r) => {
  const f = path.join(root, decodeURIComponent(q.url.split('?')[0]).replace(/\/$/, '/index.html'));
  if (!f.startsWith(root) || !fs.existsSync(f)) { r.writeHead(404); return r.end(); }
  r.writeHead(200, { 'content-type': TYPES[path.extname(f)] ?? 'application/octet-stream' }); fs.createReadStream(f).pipe(r);
});
await new Promise(ok => server.listen(0, '127.0.0.1', ok));
const browser = await chromium.launch({
  executablePath: process.env.CHROME ?? os.homedir() + '/.cache/ms-playwright/chromium-1259/chrome-linux-arm64/chrome', args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader'],
});

const zeros = Array(24).fill(0).join(',');
const strong = [900000, ...Array(23).fill(0)].join(','); // so that a pack at the door doesn't end the walk
const setPiece = (id, slot, name, base) => `item=worn;${id};${slot};SET;50;${name};${zeros};MAX_HP:150,ARMOUR:70;${base};0;0;0\n`;
const hero = (gold, aurelion) => `v1\nname=Tester\nclass=PALADIN\nlevel=50\ngold=${gold}\npassives=v1,v2,v3,v4,v5,v6,v7,v8,h1,h2,h3,h4\nnextItemId=100\ncampaign=true\nshards=600\nstory=255,true,0\nrift=15,3,4,1-4,
act2=true,true,COMPLETE,3,COMPLETE,3,true,NOT_STARTED,0,COMPLETE,0,true,false,false,NOT_STARTED,0\nact3=true,COMPLETE,7,true,true,COMPLETE,7,true,true,COMPLETE,true
act4=true,COMPLETE,true,true,COMPLETE,true,true,${aurelion ? 'COMPLETE,true' : 'ACTIVE,false'}\nresume=OAKHAVEN\norbs=ALTERATION:9,REGAL:9,CHAOS:9,EXALT:2,TRANSMUTATION:9,UNMAKING:3\nguide=true\nchart=9;moss_vault,drowned_cloister,candlewick_crypt,old_quarry\nitem=bag;50;RIFT_CREST;NORMAL;50;Rift Crest (Tier 15);${zeros};;Rift Crest (Tier 15);0;0;0;15:\nitem=bag;51;STAR_LENS;RARE;27;Tier 1 Moss-Vault Vision Lens;${zeros};;Tier 1 Moss-Vault Vision Lens;0;0;0;moss_vault:MONSTER_LIFE.MONSTER_DAMAGE.MONSTER_SPEED.NO_REGEN\nitem=bag;52;STAR_LENS;NORMAL;50;Tier 13 Astral Drift Vision Lens;${zeros};;Tier 13 Astral Drift Vision Lens;0;0;0;astral_drift:\nitem=worn;53;RING;RARE;50;Proof;${strong};;Gold Signet;0;0;0\n${setPiece(54, 'BOOTS', 'Dawnguard Greaves', 'Ironroot Sabatons')}${setPiece(55, 'HEAD', 'Dawnguard Visor', 'Full Visor')}`;
let failed = 0;

async function play(edition, phone, gold, name, steps, aurelion = true, edit = h => h) {
  const label = `${name} ${edition} ${phone ? '360x800 touch' : '1280x720 mouse'}`;
  const check = (ok, what) => { if (!ok) failed++; console.log(`${ok ? 'PASS' : 'FAIL'} ${label}: ${what}`); };
  const ctx = await browser.newContext(phone ? { viewport: { width: 360, height: 800 }, isMobile: true, hasTouch: true, deviceScaleFactor: 2 } : { viewport: { width: 1280, height: 720 } });
  try {
    await ctx.addInitScript(v => { if (!localStorage.getItem('froddom_hero')) localStorage.setItem('froddom_hero', v); }, JSON.stringify({ slots_migrated: '1', town_hints_seen: 'UNSPENT_PASSIVES,UNEQUIPPED_BAG_GEAR,AFFORDABLE_MERCHANT_SLOT,WHITE_GEAR_TRANSMUTE,FIRST_RIFT_READY', hero_slot_1: edit(hero(gold, aurelion)) }));
    const p = await ctx.newPage(), errors = [];
    p.on('console', m => m.type() === 'error' && errors.push(m.text())); p.on('pageerror', e => errors.push(e.message));
    await p.goto(`http://127.0.0.1:${server.address().port}/?edition=${edition}`);
    await p.waitForFunction(() => { try { return froddom.state().screen === 'TITLE'; } catch { return false; } }, null, { timeout: 60000 });
    await p.waitForTimeout(1500);
    const g = {
      p, check, state: () => p.evaluate(() => froddom.state()),
      tap: async (x, y, wait = 700) => { await (phone ? p.touchscreen.tap(x, y) : p.mouse.click(x, y)); await p.waitForTimeout(wait); },
    };
    if (phone) {
      const [x, y] = await p.evaluate(() => { const r = document.querySelector('#rotate button').getBoundingClientRect(); return [r.x + r.width / 2, r.y + r.height / 2]; });
      await g.tap(x, y);
    }
    for (let i = 0; i < 6 && (await g.state()).screen !== 'GAME'; i++) await g.tap(...(phone ? [80, 327] : [190, 358]), 2500);
    check((await g.state()).screen === 'GAME', 'in the game');
    await steps(g);
    if (process.env.SHOTS) await p.screenshot({ path: path.join(process.env.SHOTS, label.replace(/ /g, '_') + '.png') });
    check(errors.length === 0, `zero console errors ${errors.join(' | ')}`);
  } catch (e) { check(false, e.message); } finally { await ctx.close(); }
}


const shot = async (p, name) => { if (process.env.SHOTS) await p.screenshot({ path: path.join(process.env.SHOTS, name + '.png') }); };
const until = async (p, f, ms = 20000) => { try { await p.waitForFunction(f, null, { timeout: ms }); return true; } catch { return false; } };

/** Session 96: walks to the nearest [kind] (there is one in Oakhaven and one in the Astronomer's Lee), round what stands in between, until its dialog is up (or, with [near], until it can be used). */
const walkTo = async ({ p, state }, kind, near = false) => {
  let last = null, side = 1;
  for (let i = 0; i < 18 && (await state()).modal === 'NONE'; i++) {
    const s = await state(), at = s.hero.screen, { width, height } = p.viewportSize();
    const to = s.npcs.filter(n => n.kind === kind).map(n => n.screen).sort((a, b) => Math.hypot(a[0] - at[0], a[1] - at[1]) - Math.hypot(b[0] - at[0], b[1] - at[1]))[0];
    const dx = to[0] - at[0], dy = to[1] - at[1], far = Math.hypot(dx, dy);
    if (near && far < 1.8 * s.unit) return;
    if (last && Math.hypot(s.hero.x - last.x, s.hero.y - last.y) < 0.1) {
      await p.mouse.click(at[0] - side * dy / far * 3 * s.unit, at[1] + side * dx / far * 3 * s.unit); side = -side; last = null; await p.waitForTimeout(900); continue;
    }
    const part = Math.min(1, (height - 160 - at[1]) / Math.max(dy, 1), (dx < 0 ? at[0] - 12 : width - 12 - at[0]) / Math.max(Math.abs(dx), 1));
    last = s.hero; await p.mouse.click(at[0] + dx * part, at[1] + dy * part); await p.waitForTimeout(1200);
  }
};
const walk = (edition, phone) => async ({ p, check, state, tap }) => {
  const tag = `${edition}_${phone ? 'phone' : 'desk'}`;
  const use = async kind => { await walkTo({ p, state }, kind); return (await state()).modal; };
  await shot(p, tag + '_1_town');
  check(await use('ASTROLABE') === 'STAR_CHART', 'the Astrolabe opens the Star Chart');
  await p.waitForTimeout(500);
  const s = await state();
  check(s.chart.stars === 68 && s.chart.lit.length === 4 && s.lenses.length === 2, `${s.chart.stars} stars, ${s.chart.lit.length} lit, ${s.lenses.length} lenses`);
  await shot(p, tag + '_2_chart');
  const [cx, cy] = phone ? [180, 250] : [450, 380];
  await p.mouse.move(cx, cy); for (let i = 0; i < 14; i++) await p.mouse.wheel(0, 120); await p.waitForTimeout(400);
  await shot(p, tag + '_3_whole');
  for (let i = 0; i < 8; i++) await p.mouse.wheel(0, -120);
  await p.mouse.down(); await p.mouse.move(cx + 60, cy + 90, { steps: 6 }); await p.mouse.up(); await p.waitForTimeout(400);
  await shot(p, tag + '_4_slid');
  // The lens of the Moss-Vault: second in the shelf, which runs from the highest tier down.
  await tap(...(phone ? SPOTS.phone.lens : SPOTS.desk.lens));
  await shot(p, tag + '_5_lens');
  await tap(...(phone ? SPOTS.phone.open : SPOTS.desk.open), 1500);
  const v = (await state()).vision;
  check(v?.id === 'moss_vault' && v.foes > 30, `in the Vision: ${v?.name}, ${v?.foes} foes, kept by ${v?.guardian}`);
  check((await state()).lenses.length === 1, 'the lens is used up');
  await p.waitForTimeout(1500);
  await shot(p, tag + '_6_vision');
  for (const key of ['d', 'd', 'w', 'd', 's', 'd']) { await p.keyboard.down(key); await p.waitForTimeout(1100); await p.keyboard.up(key); }
  await shot(p, tag + '_7_further');
  const h = (await state()).hero;
  check(h.hp > 0, `walked to ${h.x.toFixed(1)}, ${h.y.toFixed(1)}`);
};
const SPOTS = {
  phone: { lens: [98, 438], open: [180, 755], regal: [296, 659], help: [281, 36], lens3: [98, 438], offering: i => [55 + i * 60, 552], synth: [206, 413], combine: [119, 210], attune: [300, 341], starfall: [180, 692], shelf: [140, 170] },
  desk: { lens: [939, 306], open: [1040, 658], regal: [1176, 523], help: [1165, 55], lens3: [939, 306], offering: i => [376 + i * 96, 597], synth: [1089, 300], combine: [205, 293], attune: [1200, 168], starfall: [1040, 560], shelf: [205, 250] },
};

const rift = (edition, phone, name = '_8_riftstone') => async ({ p, check, state, tap }) => {
  const tag = `${edition}_${phone ? 'phone' : 'desk'}`;
  for (const k of ['ArrowDown', 'ArrowRight']) await p.keyboard.down(k); // round the waystone
  await p.waitForTimeout(900); for (const k of ['ArrowDown', 'ArrowRight']) await p.keyboard.up(k);
  await walkTo({ p, state }, 'RIFT_STONE');
  check((await state()).modal === 'RIFT', 'the Rift Stone opens');
  await p.waitForTimeout(500);
  await shot(p, tag + name);
};

// Session 75: Solarius has fallen, Aurelion has not: Tiers 1-4 open, the rest and the Star Chart are shut.
const gates = (edition, phone) => async g => {
  const { p, check, state, tap } = g, tag = `${edition}_${phone ? 'phone' : 'desk'}`;
  await rift(edition, phone, '_9_gates')(g);
  // Three modifiers push the button under the fold of an upright phone's dialog: scroll until it is in sight.
  let open; for (let i = 0; i < 20 && !(open = (await state()).spots.openRift); i++) { await p.mouse.move(...(phone ? [180, 420] : [640, 360])); await p.mouse.wheel(0, 60); await p.waitForTimeout(150); }
  check(!!open, `Open Rift is in view under ${(await state()).rift?.mods.length} modifiers`);
  await tap(...open, 1500);
  const s = await state();
  check(s.zone === 'SHATTERED_RIFT', `in a free Rift: ${s.zone}`);
  // `foes` lists only those within 14 tiles, and a Rift's first camp may lie farther off; `rift.foes` counts them all.
  check(s.rift?.foes > 0 && s.foes.every(f => f.level === 42), `${s.rift?.foes} creatures, those near Lv ${[...new Set(s.foes.map(f => f.level))]}`);
  await shot(p, tag + '_10_free_rift');
};
const shut = (edition, phone) => async ({ p, check, state, tap }) => {
  await walkTo({ p, state }, 'ASTROLABE', true); await p.waitForTimeout(500);
  await p.keyboard.press('e'); await p.waitForTimeout(500);
  await shot(p, `${edition}_${phone ? 'phone' : 'desk'}_11_dark_astrolabe`);
  check((await state()).modal !== 'STAR_CHART', 'the Astrolabe is dark');
  if ((await state()).modal !== 'NONE') { await p.keyboard.press('Escape'); await p.waitForTimeout(700); } // the Elder stands close by and may have answered
  await p.keyboard.press('i'); await p.waitForTimeout(900);
  await shot(p, `${edition}_${phone ? 'phone' : 'desk'}_12_bag`);
  await tap(...(phone ? [47, 200] : [69, 253]));
  await shot(p, `${edition}_${phone ? 'phone' : 'desk'}_13_set`);
};

// Session 96: in the Astronomer's Lee, a Magic lens of one modifier: the Regal makes it Rare and keeps the modifier; the star's completions are shown; the portal opens from there.
const regal = (edition, phone) => async ({ p, check, state, tap }) => {
  const tag = `${edition}_${phone ? 'phone' : 'desk'}`;
  const s = await state(); check(['RIFT_STONE', 'ASTROLABE'].every(k => s.npcs.some(n => n.kind === k)), 'both stations stand in the Lee');
  await walkTo({ p, state }, 'ASTROLABE'); await p.waitForTimeout(500);
  const a = await state(); check(a.modal === 'STAR_CHART' && a.chart.magic[0] === 'old_quarry' && a.chart.bonus.startsWith('+0.1%'), `the chart is open in the Lee; ${a.chart.bonus}`);
  await tap(...(phone ? SPOTS.phone.lens : SPOTS.desk.lens)); await shot(p, tag + '_14_magic');
  await tap(...(phone ? SPOTS.phone.regal : SPOTS.desk.regal)); await shot(p, tag + '_15_regal');
  const l = (await state()).lenses.find(l => l.vision === 'moss_vault');
  check(l.rarity === 'RARE' && l.mods.length === 2 && l.mods.includes('MONSTER_LIFE'), `one modifier and a Regal: ${l.rarity} ${l.mods}`);
  await tap(...(phone ? SPOTS.phone.open : SPOTS.desk.open), 1500);
  check((await state()).vision?.id === 'moss_vault', 'in the Vision');
};

// Session 97: the guide opens by itself once, at either station, and from its "?" after that; three lenses into one; four sockets, of which three take offerings; they burn with the Vision.
const tray = (edition, phone) => async ({ p, check, state, tap }) => {
  const tag = `${edition}_${phone ? 'phone' : 'desk'}`, at = SPOTS[phone ? 'phone' : 'desk'];
  await walkTo({ p, state }, 'ASTROLABE'); await p.waitForTimeout(600);
  check((await state()).guide.open && (await state()).guide.seen, 'the guide opens by itself');
  await shot(p, tag + '_16_guide');
  for (let i = 0; i < 3; i++) await tap(...(await state()).spots.guideNext, 400); // three pages, the last button of them Got It
  let s = await state(); check(s.modal === 'STAR_CHART' && !s.guide.open, 'Got It leaves the chart open');
  await tap(...at.help); check((await state()).guide.open, 'the ? opens it again');
  await p.keyboard.press('Escape'); await p.waitForTimeout(500);
  s = await state(); check(s.modal === 'STAR_CHART' && !s.guide.open, 'Esc closes the guide alone');
  check(s.chart.maps === '+3.2% Map Drops', `the header's bonus: ${s.chart.maps}`);
  await tap(...at.lens3); await shot(p, tag + '_17_tray');
  for (const i of [0, 1, 2, 4]) await tap(...at.offering(i), 350);
  s = await state(); check(s.tray.join() === 'BRAMBLE_WAX,GILDED_ACORN,SUNSTONE_PRISM', `three sockets: ${s.tray}`);
  await tap(...at.offering(1), 350); await tap(...at.offering(4), 350);
  s = await state(); check(s.tray.join() === 'BRAMBLE_WAX,SUNSTONE_PRISM,STARLIGHT_COMPASS' && s.offerings.BRAMBLE_WAX === 2, `one out, one in, none spent: ${s.tray}`);
  await shot(p, tag + '_18_set');
  await tap(...at.open, 1500);
  s = await state(); check(s.vision?.id === 'moss_vault' && s.burned.length === 3, `in the Vision with ${s.burned}`);
  check(s.offerings.BRAMBLE_WAX === 1 && s.offerings.STARLIGHT_COMPASS === 0 && s.offerings.GILDED_ACORN === 1 && s.tray.length === 0, `spent as it opened: ${JSON.stringify(s.offerings)}`);
  await shot(p, tag + '_19_vision');
};
const three = (edition, phone) => async g => {
  const { p, check, state, tap } = g, tag = `${edition}_${phone ? 'phone' : 'desk'}`, at = SPOTS[phone ? 'phone' : 'desk'];
  await walkTo({ p, state }, 'ASTROLABE'); await p.waitForTimeout(500);
  await tap(...at.synth); check((await state()).lenses.length === 4, 'a Rare lens asks first');
  await tap(...at.synth);
  let s = await state(); check(s.lenses.filter(l => l.tier === 1).length === 0 && s.lenses.filter(l => l.tier === 2).length === 1, `three Tier 1 lenses are one of Tier 2: ${s.lenses.map(l => l.vision)}`);
  await shot(p, tag + '_20_synthesis');
  await p.keyboard.press('Escape'); await p.waitForTimeout(500);
  await rift(edition, phone, '_21_combine')(g);
  await tap(...at.combine); check((await state()).crests.length === 4, 'a Rare one asks first');
  await tap(...at.combine);
  s = await state(); check(s.crests.map(c => c.tier).sort().join() === '15,8' && s.crests.find(c => c.tier === 8).rarity === 'NORMAL', `three Tier 7 Crests are one of Tier 8: ${s.crests.map(c => c.tier)}`);
  await shot(p, tag + '_22_combined');
};
// Session 98: a star attuned and let go, the bar's medal, a Starfall on the lens and another on the Crest in the altar. Positions come from SPOTS; what happened, from the hook.
const starfall = (edition, phone) => async g => {
  const { p, check, state, tap } = g, tag = `${edition}_${phone ? 'phone' : 'desk'}`, at = SPOTS[phone ? 'phone' : 'desk'];
  await walkTo({ p, state }, 'ASTROLABE'); await p.waitForTimeout(500);
  let s = await state(); check(s.chart.slots === 2 && s.chart.attuned.join() === 'old_quarry', `two slots, one taken: ${s.chart.attuned}`);
  await tap(...at.lens); await shot(p, tag + '_23_attune');
  await tap(...at.attune);
  s = await state(); check(s.chart.attuned.join() === 'old_quarry,moss_vault', `attuned: ${s.chart.attuned}`);
  await shot(p, tag + '_24_attuned');
  await tap(...at.attune); s = await state(); check(s.chart.attuned.join() === 'old_quarry', 'let go again');
  await tap(...at.attune); await tap(...at.offering(1), 350); await tap(...at.offering(3), 350); await tap(...at.offering(4), 350);
  await tap(...at.starfall); s = await state(); check(s.lenses.every(l => l.fate === null), 'the Starfall asks first'); await shot(p, tag + '_25_sure');
  await tap(...at.starfall); s = await state();
  const l = s.lenses.find(l => l.fate); check(l && s.orbs.STARFALL === 2, `sealed: ${l?.fate}, Tier ${l?.tier}, ${l?.mods.length} modifiers`);
  await shot(p, tag + '_26_sealed');
  await p.keyboard.press('Escape'); await p.waitForTimeout(500);
  await rift(edition, phone, '_27_sealed_crest')(g);
  await tap(...at.shelf); await shot(p, tag + '_28_altar');
  await p.keyboard.press('Escape'); await p.waitForTimeout(500);
  await p.keyboard.press('i'); await p.waitForTimeout(900); await shot(p, tag + '_29_pack');
};
const starry = (stars => h => h.replace(/chart=.*/, `chart=45;${stars.join()};old_quarry:M\nattuned=old_quarry\nofferings=BRAMBLE_WAX:2,GILDED_ACORN:1,SUNSTONE_PRISM:3,OWL_INCENSE:1,STARLIGHT_COMPASS:1`)
  .replace('UNMAKING:3', 'UNMAKING:3,STARFALL:3')
  + `item=bag;66;RIFT_CREST;RARE;50;Rift Crest (Tier 15);${zeros};;Rift Crest (Tier 15);0;0;0;15:REFLECT_PHYSICAL.NO_REGEN.LESS_RESISTANCE.SPORE_MINES.MONSTER_CRIT.TEMPORAL_CHAINS.PACK_SIZE.MONSTER_SPEED:SUPERNOVA\n`)(
  ['moss_vault', 'old_quarry', 'pilgrims_ossuary', 'thornwood_dell', 'hedge_knights_rest', 'drowned_cloister', 'cinder_sluice', 'briar_labyrinth', 'milestone_barrows', 'candlewick_crypt', 'slagworks_sump', 'sporelight_grotto',
    'grimfangs_run', 'gallows_crossroads', 'abbots_undercroft', 'broken_millrace', 'toadstool_warren', 'inquisitors_approach', 'weeping_catacomb', 'boilermans_folly', 'glowcap_warrens', 'amethyst_hollow', 'rootbound_stair',
    'blighted_toll_road', 'lantern_moth_cavern', 'shardfall_gallery', 'petrified_arbor', 'black_thorn_court', 'mycelium_deeps', 'geode_cathedral', 'resin_vault', 'colossus_burrow', 'sunken_spore_canal', 'singing_crystal_mine',
    'hollow_root_maze', 'dawnlit_terrace', 'violet_abyss', 'amber_root_hall', 'sunstone_steps', 'falconers_ledge']);
const unread = h => h.replace('guide=true\n', 'offerings=BRAMBLE_WAX:2,GILDED_ACORN:1,SUNSTONE_PRISM:3,STARLIGHT_COMPASS:1\n');
const lensLine = (id, star, name) => `item=bag;${id};STAR_LENS;NORMAL;45;Tier 1 ${name} Vision Lens;${zeros};;Tier 1 ${name} Vision Lens;0;0;0;${star}:\n`;
const crestLine = (id, mods) => `item=bag;${id};RIFT_CREST;${mods ? 'RARE' : 'NORMAL'};45;Rift Crest (Tier 7);${zeros};;Rift Crest (Tier 7);0;0;0;7:${mods}\n`;
const spares = h => h + lensLine(60, 'old_quarry', 'Old Quarry') + lensLine(61, 'old_quarry', 'Old Quarry') + crestLine(62, '') + crestLine(63, '') + crestLine(64, 'MONSTER_LIFE.MONSTER_DAMAGE.MONSTER_SPEED.NO_REGEN');

const inLee = h => h.replace('resume=OAKHAVEN', 'resume=STARFALL_SANCTUM').replace(/chart=.*/, '$&;old_quarry:M').replace('STAR_LENS;RARE', 'STAR_LENS;MAGIC').replace('moss_vault:MONSTER_LIFE.MONSTER_DAMAGE.MONSTER_SPEED.NO_REGEN', 'moss_vault:MONSTER_LIFE');
const queue = ['wasm', 'js'].filter(e => e.includes(process.env.ONLY ?? '')).flatMap(e => [true, false].flatMap(phone => [[e, phone, 5000, 'chart', walk(e, phone)], [e, phone, 5000, 'rift', rift(e, phone)], [e, phone, 5000, 'gates', gates(e, phone), false], [e, phone, 5000, 'shut', shut(e, phone), false], [e, phone, 5000, 'regal', regal(e, phone), true, inLee], [e, phone, 5000, 'tray', tray(e, phone), true, unread], [e, phone, 5000, 'three', three(e, phone), true, spares], [e, phone, 5000, 'starfall', starfall(e, phone), true, starry]]))
  .filter(q => q[3].includes(process.env.WALK ?? ''));
await Promise.all([1, 2].map(async () => { for (let r; (r = queue.shift());) await play(...r); })); // two pages at once: more starve each other
await browser.close(); server.close();
console.log(failed ? `${failed} checks failed` : 'All checks passed');
process.exit(failed ? 1 : 0);
