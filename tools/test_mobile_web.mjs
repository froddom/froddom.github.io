// Session 72: the built web edition on an upright phone (360 x 800, real touch events) and on a desktop, in headless Chromium.
// Session 76: the Hero & Bag drawer and the tabbed stash too. ONLY=stash picks checks by name, EDITION=js one edition, SHOTS=dir keeps screenshots.
// Run it from a directory where `npm i playwright-core` has been done: node <repo>/tools/test_mobile_web.mjs [folder, default docs/]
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
const hero = gold => `v1\nname=Tester\nclass=PALADIN\nlevel=50\ngold=${gold}\npassives=v1,v2,v3,v4,v5,v6,v7,v8,h1,h2,h3,h4\nnextItemId=100\nshards=600\nstory=255,true,0\nrift=15,3,4,1-4,
act2=true,true,COMPLETE,3,COMPLETE,3,true,NOT_STARTED,0,COMPLETE,0,true,false,false,NOT_STARTED,0\nact3=true,COMPLETE,7,true,true,COMPLETE,7,true,true,COMPLETE,true
act4=true,COMPLETE,true,true,COMPLETE,true,true,ACTIVE,false\nresume=OAKHAVEN\nitem=bag;50;RIFT_CREST;NORMAL;50;Rift Crest (Tier 15);${zeros};;Rift Crest (Tier 15);0;0;0;15:\n`;
let failed = 0;

async function play(edition, phone, gold, name, steps, save = {}) {
  const label = `${name} ${edition} ${phone ? '360x800 touch' : '1280x720 mouse'}`;
  const check = (ok, what) => { if (!ok) failed++; console.log(`${ok ? 'PASS' : 'FAIL'} ${label}: ${what}`); };
  const ctx = await browser.newContext(phone ? { viewport: { width: 360, height: 800 }, isMobile: true, hasTouch: true, deviceScaleFactor: 2 } : { viewport: { width: 1280, height: 720 } });
  try {
    await ctx.addInitScript(v => { if (!localStorage.getItem('froddom_hero')) localStorage.setItem('froddom_hero', v); }, JSON.stringify({ slots_migrated: '1', hero_slot_1: hero(gold), ...save }));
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

const respec = (phone, pays) => async ({ p, check, state, tap }) => {
  await p.keyboard.press('k'); await p.waitForTimeout(900);
  const at = phone ? [245, 626] : [1155, 177]; // the left end of the button, which Confirm used to shrink away from
  const a = (await state()).web; await tap(...at);
  const b = (await state()).web; await tap(...at);
  const c = (await state()).web;
  check(a.spent === 12 && b.spent === 12 && b.gold === a.gold, 'Respec alone changes nothing');
  if (pays) check(c.spent === 0 && c.unspent === 49 && c.gold === a.gold - 120, `Confirm: ${a.spent} -> ${c.spent} points spent, ${a.gold} -> ${c.gold} gold`);
  else check(c.spent === 12 && c.gold === a.gold, 'too poor: nothing taken');
};

// Session 76: the Hero & Bag drawer and the tabbed stash. Eight rings in the bag, three in the Shared tab; this hero has finished Acts I to III, `young` none.
const ring = (where, id, name, lvl = 4) => `item=${where};${id};RING;MAGIC;${lvl};${name};${zeros};;Gold Signet;0;10\n`;
const bagged = Array.from({ length: 8 }, (_, i) => ring('bag', 60 + i, `Bag ${i}`)).join('');
const chest = 'stash1\n' + [1, 2, 3].map(i => ring('stash', i, `Old ${i}`)).join('');
const young = `v1\nname=Sprout\nclass=WARLOCK\nlevel=6\ngold=50\nnextItemId=100\nquest=ACTIVE,3,false\nresume=OAKHAVEN\n${bagged}`;
const tabs = s => Object.fromEntries(s.stash.tabs.map(t => [t.name, t]));

const shot = async (p, name) => process.env.SHOTS && p.screenshot({ path: path.join(process.env.SHOTS, name + '.png') });
const pack = (phone, edition) => async ({ p, check, state, tap }) => {
  await p.keyboard.press('i'); await p.waitForTimeout(900);
  check((await state()).modal === 'DRAWER', 'the drawer is open');
  await shot(p, `pack-${edition}-${phone ? 360 : 1280}`);
  if (!phone) return;
  // The bag's second tile, then its Salvage button: the item is gone, so both could be seen and tapped.
  const before = (await state()).hero.bag;
  await tap(94, 241); await shot(p, `pack-picked-${edition}-360`); await tap(90, 765);
  check((await state()).hero.bag === before - 1, `an item in the grid can be tapped and salvaged: ${before} -> ${(await state()).hero.bag}`);
};
const stash = (phone, edition, finished) => async ({ p, check, state, tap }) => {
  for (let i = 0; i < 12 && (await state()).modal !== 'STASH'; i++) {
    const c = (await state()).npcs.find(n => n.kind === 'STASH');
    await p.mouse.click(...c.screen); await p.waitForTimeout(1500);
  }
  check((await state()).modal === 'STASH', 'the stash is open');
  const name = `stash-${finished ? 'all' : 'young'}-${edition}-${phone ? 360 : 1280}`;
  const tabAt = i => phone ? [16 + 66 * i + 32, 80] : [140 + 250 * i, 107];
  let t = tabs(await state());
  check([1, 2, 3, 4].every(n => t[`PERSONAL_${n}`].open === (finished || n === 1)), 'each finished Act has its tab');
  check(t.SHARED.items.join() === 'Old 1,Old 2,Old 3', 'the v0.75 chest is the Shared tab');
  if (!phone && !finished) { await p.mouse.move(...tabAt(3)); await p.waitForTimeout(500); await shot(p, name + '-hover'); }
  await tap(...tabAt(2)); await shot(p, name + '-tab3');
  check((await state()).stash.tab === (finished ? 'PERSONAL_3' : 'PERSONAL_1'), finished ? 'Tab 3 opens' : 'Tab 3 stays shut');
  const bagTile = phone ? [40, 380] : [501, 236], chestTile = phone ? [40, 170] : [67, 238];
  const tab = (await state()).stash.tab, n = (await state()).hero.bag;
  if (phone) { await tap(...bagTile); await shot(p, name + '-picked'); await tap(180, 768); await tap(180, 768); }
  else { await p.keyboard.down('Shift'); await tap(...bagTile); await tap(...bagTile); await p.keyboard.up('Shift'); }
  check(tabs(await state())[tab].items.length === 2 && (await state()).hero.bag === n - 2, `two quick moves into ${tab}`);
  await shot(p, name + '-moved');
  await tap(...tabAt(4)); await shot(p, name + '-shared');
  if (phone) { await tap(...chestTile); await tap(180, 768); }
  else { await p.keyboard.down('Shift'); await tap(...chestTile); await p.keyboard.up('Shift'); }
  t = tabs(await state());
  check(t.SHARED.items.join() === 'Old 2,Old 3' && (await state()).hero.bag === n - 1, `one taken from the Shared tab: ${t.SHARED.items}`);
  await p.waitForTimeout(1000);
  const saved = await p.evaluate(() => JSON.parse(localStorage.getItem('froddom_hero')));
  check(saved.hero_slot_1.split('\n').filter(l => l.startsWith(`item=stash:${tab.slice(-1)};`)).length === 2 && saved.shared_stash.split('item=').length === 3, 'both are saved');
};

const only = process.env.ONLY ?? '';
const runs = [];
for (const edition of (process.env.EDITION ?? 'wasm,js').split(',')) for (const phone of [true, false]) {
  runs.push([edition, phone, 5000, 'respec', respec(phone, true)]);
  if (phone) runs.push([edition, phone, 100, 'respec-poor', respec(phone, false)]);
  runs.push([edition, phone, 100, 'pack', pack(phone, edition), { hero_slot_1: hero(100) + bagged }]);
  runs.push([edition, phone, 100, 'stash', stash(phone, edition, true), { hero_slot_1: hero(100).replace('act2=', 'quest4=COMPLETE,16,true\nact2=') + bagged, shared_stash: chest }]);
  runs.push([edition, phone, 100, 'stash-young', stash(phone, edition, false), { hero_slot_1: young, shared_stash: chest }]);
}
const queue = runs.filter(r => r[3].includes(only));
await Promise.all([1, 2].map(async () => { for (let r; (r = queue.shift());) await play(...r); })); // two pages at once: more starve each other
await browser.close(); server.close();
console.log(failed ? `${failed} checks failed` : 'All checks passed');
process.exit(failed ? 1 : 0);
