// Session 72: the built web edition on an upright phone (360 x 800, real touch events) and on a desktop, in headless Chromium.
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

async function play(edition, phone, gold, name, steps) {
  const label = `${name} ${edition} ${phone ? '360x800 touch' : '1280x720 mouse'}`;
  const check = (ok, what) => { if (!ok) failed++; console.log(`${ok ? 'PASS' : 'FAIL'} ${label}: ${what}`); };
  const ctx = await browser.newContext(phone ? { viewport: { width: 360, height: 800 }, isMobile: true, hasTouch: true, deviceScaleFactor: 2 } : { viewport: { width: 1280, height: 720 } });
  try {
    await ctx.addInitScript(v => { if (!localStorage.getItem('froddom_hero')) localStorage.setItem('froddom_hero', v); }, JSON.stringify({ slots_migrated: '1', hero_slot_1: hero(gold), rift_atlas: '6,0,0,0,' }));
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

const stone = phone => async ({ p, check, state, tap }) => {
  for (let i = 0; i < 60 && (await state()).modal !== 'RIFT'; i++) {
    const s = await state(), dx = 19.8 - s.hero.x, dy = 18.5 - s.hero.y; // the Rift Stone's near side
    if (Math.hypot(dx, dy) < 0.7) { await p.keyboard.press('e'); await p.waitForTimeout(400); continue; }
    const keys = [Math.abs(dx) > 0.25 && (dx > 0 ? 'd' : 'a'), Math.abs(dy) > 0.25 && (dy > 0 ? 's' : 'w')].filter(Boolean);
    for (const k of keys) await p.keyboard.down(k); await p.waitForTimeout(130); for (const k of keys) await p.keyboard.up(k);
  }
  await p.waitForTimeout(400);
  const a = await state(); check(a.modal === 'RIFT', 'the Rift Stone opens');
  await tap(...(phone ? [124, 168] : [211, 235])); await tap(...(phone ? [288, 220] : [705, 304]));
  const b = await state();
  check(b.rift.tier === 15 && b.crests[0].rolled.length >= 1 && b.crests[0].rolled.length <= 3 && b.web.gold === a.web.gold - 850 && b.web.shards === a.web.shards - 19, `rolled ${b.crests[0].rolled} for 850 gold and 19 shards`);
  await tap(...(phone ? [250, 42] : [1092, 60])); await tap(...(phone ? [306, 275] : [592, 304]));
  const c = (await state()).atlas;
  check(c.points === 5 && c.ranks.uq1 === 1, `an Atlas point spent: ${JSON.stringify(c)}`);
};

const only = process.env.ONLY ?? '';
const runs = [];
for (const edition of ['wasm', 'js']) for (const phone of [true, false]) {
  runs.push([edition, phone, 5000, 'respec', respec(phone, true)], [edition, phone, 9000, 'rift-atlas', stone(phone)]);
  if (phone) runs.push([edition, phone, 100, 'respec-poor', respec(phone, false)]);
}
const queue = runs.filter(r => r[3].includes(only));
await Promise.all([1, 2].map(async () => { for (let r; (r = queue.shift());) await play(...r); })); // two pages at once: more starve each other
await browser.close(); server.close();
console.log(failed ? `${failed} checks failed` : 'All checks passed');
process.exit(failed ? 1 : 0);
