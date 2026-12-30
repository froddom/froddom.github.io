// Session 103: the Celestial Apex in the built web edition, headless: its Sanctum as on the JVM, its node and pane shut and open, the way in by key and offering, the fight in both phases, and the trophy.
// Run it from a directory where `npm i playwright-core` has been done: node <repo>/tools/test_apex.mjs [folder, default docs/]; SHOTS=dir keeps screenshots, ONLY=wasm|js picks an edition, WALK=shut|fight|trophy a walk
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
const here = path.dirname(fileURLToPath(import.meta.url));
const PRINT = /PRINT = "([0-9a-f-]+)"/.exec(fs.readFileSync(path.join(here, '../shared/src/androidHostTest/kotlin/com/example/froddom/Session103Test.kt'), 'utf8'))[1];
const STARS = JSON.parse(fs.readFileSync(path.join(here, 'visions_catalog.json'), 'utf8')).visions.map(v => v.id);
const fifty = h => h.replace(/chart=.*/, `chart=50;${STARS.slice(0, 50).join()}\nofferings=BRAMBLE_WAX:2,GILDED_ACORN:1`);
const mighty = h => fifty(h).replace(strong, ['900000', 0, 0, 9000, ...Array(20).fill(0)].join(','));
const crowned = h => fifty(h) + 'apex=2;1;true\n';
// Places by viewport: the sign at the foot of the sky, the first offering's socket and the pane's button.
const SPOTS = { phone: { sign: [180, 260], offering: [55, 584], face: [180, 755] }, desk: { sign: [420, 500], offering: [376, 597], face: [1040, 658] } };

const shut = (edition, phone) => async ({ p, check, state, tap }) => {
  const tag = `apex_${edition}_${phone ? 'phone' : 'desk'}`, at = SPOTS[phone ? 'phone' : 'desk'];
  check(await p.evaluate(() => froddom.apexPrint()) === PRINT, 'the Sanctum is the one the JVM lays');
  await walkTo({ p, state }, 'ASTROLABE'); await p.waitForTimeout(600); await shot(p, tag + '_1_shut');
  const s = await state();
  check(s.modal === 'STAR_CHART' && !s.apex.unlocked && s.apex.keys === 0 && /^\d\/6 Guardians Defeated$/.test(s.apex.progress), `shut: ${s.apex.progress}`);
  await tap(...at.sign); await shot(p, tag + '_2_shut_pane');
  await tap(...at.face); check((await state()).vision === null, 'and stays shut');
};

const fight = (edition, phone) => async ({ p, check, state, tap }) => {
  const tag = `apex_${edition}_${phone ? 'phone' : 'desk'}`, at = SPOTS[phone ? 'phone' : 'desk'];
  check(await until(p, () => froddom.state().apex.opened && froddom.state().apex.keys === 1, 30000), 'fifty stars: it opens, with a key'); await p.waitForTimeout(500); await shot(p, tag + '_3_banner');
  await walkTo({ p, state }, 'ASTROLABE'); await tap(...at.sign); await shot(p, tag + '_4_open_pane');
  await tap(...at.offering); check((await state()).tray.length === 1, `an offering in the tray: ${(await state()).tray}`); await shot(p, tag + '_5_tray');
  await tap(...at.face, 1500);
  let s = await state(); check(s.vision?.id === 'celestial_apex' && s.vision.tier === 16 && s.apex.keys === 0 && s.burned.length === 1, `in the Sanctum: ${s.vision?.name}, ${s.vision?.foes} foes`);
  if (s.vision?.id !== 'celestial_apex') return;
  await shot(p, tag + '_6_landing');
  // Up the middle by its west side, striking at whatever is near; from the dais' foot, at Aetherion.
  const held = new Set();
  const keys = async want => { for (const k of [...held]) if (!want.includes(k)) { held.delete(k); await p.keyboard.up(k); } for (const k of want) if (!held.has(k)) { held.add(k); await p.keyboard.down(k); } };
  const x0 = s.vision.arena.x, y0 = s.vision.arena.y, way = [[0, 58], [-16, 42], [0, 26], [0, 3]].map(([x, y]) => [x0 + x, y0 + y]);
  const seen = new Set(), t0 = Date.now(); let leg = 0, whole = false, late = false;
  while (Date.now() - t0 < 110000) {
    s = await state(); if (!s.vision || s.vision.slain || s.screen !== 'GAME') break;
    for (const h of s.hazards) if (!seen.has(h.kind)) { seen.add(h.kind); if (/PRISM|CROWN|ECLIPSE/.test(h.kind)) { await p.waitForTimeout(250); await shot(p, `${tag}_7_${h.kind}`); } }
    const boss = s.apex.boss?.dist < 14 ? s.apex.boss : null; if (boss) { if (!whole) { whole = true; await shot(p, tag + '_7_aetherion'); } if (!late && boss.hp < boss.maxHp / 2) { late = true; await p.waitForTimeout(400); await shot(p, tag + '_8_eclipsed'); } }
    const last = leg === way.length - 1, [tx, ty] = last && boss ? [boss.x, boss.y + 1.2] : way[leg], dx = tx - s.hero.x, dy = ty - s.hero.y;
    if (!last && Math.hypot(dx, dy) < 1.5) { leg++; continue; }
    await keys(['Space', ...(dx > 0.6 ? ['ArrowRight'] : dx < -0.6 ? ['ArrowLeft'] : []), ...(dy > 0.6 ? ['ArrowDown'] : dy < -0.6 ? ['ArrowUp'] : [])]); await p.waitForTimeout(80);
  }
  await keys([]); s = await state();
  check(whole && late && seen.has('PRISM_BEAM') && seen.has('CROWN_PILLAR'), `both phases: ${[...seen].join()} in ${Math.round((Date.now() - t0) / 1000)} s`);
  check(s.vision?.slain && s.apex.wins === 1 && s.apex.trophy, `Aetherion falls, and the trophy is won: ${JSON.stringify(s.apex)}`);
  await p.waitForTimeout(900); await shot(p, tag + '_9_spoils');
};

const trophy = (edition, phone) => async ({ p, check, state }) => {
  const tag = `apex_${edition}_${phone ? 'phone' : 'desk'}`;
  const s = await state(); check(s.apex.trophy && s.apex.keys === 2, 'the trophy comes out of the save');
  await p.keyboard.press('i'); await p.waitForTimeout(900); await shot(p, tag + '_10_hero'); await p.keyboard.press('Escape'); await p.waitForTimeout(400);
  await walkTo({ p, state }, 'ASTROLABE'); await p.waitForTimeout(600); await shot(p, tag + '_11_header'); check((await state()).modal === 'STAR_CHART', 'the chart opens');
};

const queue = ['wasm', 'js'].filter(e => e.includes(process.env.ONLY ?? '')).flatMap(e => [true, false].flatMap(phone => [[e, phone, 5000, 'fight', fight(e, phone), true, mighty], [e, phone, 5000, 'shut', shut(e, phone)], [e, phone, 5000, 'trophy', trophy(e, phone), true, crowned]]))
  .filter(q => q[3].includes(process.env.WALK ?? '')).sort((a, b) => (b[3] === 'fight') - (a[3] === 'fight'));
await Promise.all([1, 2, 3, 4].map(async () => { for (let r; (r = queue.shift());) await play(...r); }));
await browser.close(); server.close();
console.log(failed ? `${failed} checks failed` : 'All checks passed');
process.exit(failed ? 1 : 0);
