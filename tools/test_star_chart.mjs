// Session 74: the Star Chart, a Vision and the Rift Stone (Session 75: also before Aurelion falls, and a worn Set) in the built web edition, on an upright phone (360 x 800, touch) and a desktop, headless.
// Run it from a directory where `npm i playwright-core` has been done: node <repo>/tools/test_star_chart.mjs [folder, default docs/]; SHOTS=dir keeps screenshots, ONLY=wasm|js picks an edition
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
const hero = (gold, aurelion) => `v1\nname=Tester\nclass=PALADIN\nlevel=50\ngold=${gold}\npassives=v1,v2,v3,v4,v5,v6,v7,v8,h1,h2,h3,h4\nnextItemId=100\nshards=600\nstory=255,true,0\nrift=15,3,4,1-4,
act2=true,true,COMPLETE,3,COMPLETE,3,true,NOT_STARTED,0,COMPLETE,0,true,false,false,NOT_STARTED,0\nact3=true,COMPLETE,7,true,true,COMPLETE,7,true,true,COMPLETE,true
act4=true,COMPLETE,true,true,COMPLETE,true,true,${aurelion ? 'COMPLETE,true' : 'ACTIVE,false'}\nresume=OAKHAVEN\norbs=ALTERATION:9,REGAL:9,CHAOS:9,EXALT:2,TRANSMUTATION:9,UNMAKING:3\nchart=9;moss_vault,drowned_cloister,candlewick_crypt,old_quarry\nitem=bag;50;RIFT_CREST;NORMAL;50;Rift Crest (Tier 15);${zeros};;Rift Crest (Tier 15);0;0;0;15:\nitem=bag;51;STAR_LENS;RARE;27;Tier 1 Moss-Vault Vision Lens;${zeros};;Tier 1 Moss-Vault Vision Lens;0;0;0;moss_vault:MONSTER_LIFE.MONSTER_DAMAGE.MONSTER_SPEED.NO_REGEN\nitem=bag;52;STAR_LENS;NORMAL;50;Tier 13 Astral Drift Vision Lens;${zeros};;Tier 13 Astral Drift Vision Lens;0;0;0;astral_drift:\nitem=worn;53;RING;RARE;50;Proof;${strong};;Gold Signet;0;0;0\n${setPiece(54, 'BOOTS', 'Dawnguard Greaves', 'Ironroot Sabatons')}${setPiece(55, 'HEAD', 'Dawnguard Visor', 'Full Visor')}`;
let failed = 0;

async function play(edition, phone, gold, name, steps, aurelion = true) {
  const label = `${name} ${edition} ${phone ? '360x800 touch' : '1280x720 mouse'}`;
  const check = (ok, what) => { if (!ok) failed++; console.log(`${ok ? 'PASS' : 'FAIL'} ${label}: ${what}`); };
  const ctx = await browser.newContext(phone ? { viewport: { width: 360, height: 800 }, isMobile: true, hasTouch: true, deviceScaleFactor: 2 } : { viewport: { width: 1280, height: 720 } });
  try {
    await ctx.addInitScript(v => { if (!localStorage.getItem('froddom_hero')) localStorage.setItem('froddom_hero', v); }, JSON.stringify({ slots_migrated: '1', hero_slot_1: hero(gold, aurelion) }));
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
    for (let i = 0; i < 6 && (await g.state()).screen !== 'GAME'; i++) await g.tap(...(phone ? [44, 398] : [190, 358]), 2500);
    check((await g.state()).screen === 'GAME', 'in the game');
    await steps(g);
    if (process.env.SHOTS) await p.screenshot({ path: path.join(process.env.SHOTS, label.replace(/ /g, '_') + '.png') });
    check(errors.length === 0, `zero console errors ${errors.join(' | ')}`);
  } catch (e) { check(false, e.message); } finally { await ctx.close(); }
}


const shot = async (p, name) => { if (process.env.SHOTS) await p.screenshot({ path: path.join(process.env.SHOTS, name + '.png') }); };
const until = async (p, f, ms = 20000) => { try { await p.waitForFunction(f, null, { timeout: ms }); return true; } catch { return false; } };

const walk = (edition, phone) => async ({ p, check, state, tap }) => {
  const tag = `${edition}_${phone ? 'phone' : 'desk'}`;
  const use = async kind => {
    for (let i = 0; i < 5 && (await state()).modal === 'NONE'; i++) {
      const n = (await state()).npcs.find(n => n.kind === kind);
      await tap(n.screen[0], n.screen[1] - 6, 2500);
      if (phone && (await state()).modal === 'NONE') await p.keyboard.press('e');
      await p.waitForTimeout(400);
    }
    return (await state()).modal;
  };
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
const SPOTS = { phone: { lens: [94, 548], open: [180, 758], rift: [131, 292] }, desk: { lens: [933, 267], open: [1040, 661], rift: [220, 409] } };

const rift = (edition, phone, name = '_8_riftstone') => async ({ p, check, state, tap }) => {
  const tag = `${edition}_${phone ? 'phone' : 'desk'}`;
  for (let i = 0; i < 6 && (await state()).modal === 'NONE'; i++) {
    const n = (await state()).npcs.find(n => n.kind === 'RIFT_STONE');
    await tap(Math.min(n.screen[0], (phone ? 360 : 1280) - 8), n.screen[1] - 10, 2500);
    if ((await state()).modal === 'NONE') await p.keyboard.press('e');
    await p.waitForTimeout(400);
  }
  check((await state()).modal === 'RIFT', 'the Rift Stone opens');
  await p.waitForTimeout(500);
  await shot(p, tag + name);
};

// Session 75: Solarius has fallen, Aurelion has not: Tiers 1-4 open, the rest and the Star Chart are shut.
const gates = (edition, phone) => async g => {
  const { p, check, state, tap } = g, tag = `${edition}_${phone ? 'phone' : 'desk'}`;
  await rift(edition, phone, '_9_gates')(g);
  await tap(...(phone ? SPOTS.phone.rift : SPOTS.desk.rift), 1500);
  const s = await state();
  check(s.zone === 'SHATTERED_RIFT', `in a free Rift: ${s.zone}`);
  check(s.foes.length > 0 && s.foes.every(f => f.level === 42), `its creatures are Lv ${[...new Set(s.foes.map(f => f.level))]}`);
  await shot(p, tag + '_10_free_rift');
};
const shut = (edition, phone) => async ({ p, check, state, tap }) => {
  for (let i = 0; i < 3; i++) { const n = (await state()).npcs.find(n => n.kind === 'ASTROLABE'); await tap(n.screen[0], n.screen[1] - 6, 2500); await p.keyboard.press('e'); await p.waitForTimeout(300); }
  await shot(p, `${edition}_${phone ? 'phone' : 'desk'}_11_dark_astrolabe`);
  check((await state()).modal === 'NONE', 'the Astrolabe is dark');
  await p.keyboard.press('i'); await p.waitForTimeout(900);
  await shot(p, `${edition}_${phone ? 'phone' : 'desk'}_12_bag`);
  await tap(...(phone ? [47, 200] : [69, 253]));
  await shot(p, `${edition}_${phone ? 'phone' : 'desk'}_13_set`);
};

const queue = ['wasm', 'js'].filter(e => e.includes(process.env.ONLY ?? '')).flatMap(e => [true, false].flatMap(phone => [[e, phone, 5000, 'chart', walk(e, phone)], [e, phone, 5000, 'rift', rift(e, phone)], [e, phone, 5000, 'gates', gates(e, phone), false], [e, phone, 5000, 'shut', shut(e, phone), false]]));
await Promise.all([1, 2].map(async () => { for (let r; (r = queue.shift());) await play(...r); })); // two pages at once: more starve each other
await browser.close(); server.close();
console.log(failed ? `${failed} checks failed` : 'All checks passed');
process.exit(failed ? 1 : 0);
