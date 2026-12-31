// Session 110: the Astral Causeway's Void Fissures as a player sees them, in headless Chromium: travels there from the Astronomer's Lee, walks up to the first two and (SHOTS=dir) takes pictures of them at rest and
// opening, at 1280 x 720 and 360 x 800. A minute. Run it from a directory where `npm i playwright-core` has been done: node <repo>/tools/test_fissures.mjs [folder, default docs/]
// EDITION=js one edition, SIZE=360 one screen, NAME=before a word put before the pictures' names.
import { createRequire } from 'module'; import fs from 'fs'; import http from 'http'; import os from 'os'; import path from 'path'; import { fileURLToPath } from 'url';
const { chromium } = createRequire(process.cwd() + '/')('playwright-core');
const root = path.resolve(process.argv[2] ?? path.join(path.dirname(fileURLToPath(import.meta.url)), '../docs')), { SHOTS, NAME = 'fissure' } = process.env;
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
const strong = [900000, 6000, ...Array(22).fill(0)].join(',');
const hero = `v1\nname=Tester\nclass=PALADIN\nlevel=50\ngold=0\npassives=v1,v2,v3\nnextItemId=100\ncampaign=true\nguide=true\nstory=255,true,0\nrift=15,3,4,1-4,
act2=true,true,COMPLETE,3,COMPLETE,3,true,NOT_STARTED,0,COMPLETE,0,true,false,false,NOT_STARTED,0\nact3=true,COMPLETE,7,true,true,COMPLETE,7,true,true,COMPLETE,true
act4=true,COMPLETE,true,true,COMPLETE,true,true,COMPLETE,true\nresume=STARFALL_SANCTUM\nheralds=RIFTS,VISIONS\nwaystones=OAKHAVEN,STARFALL_SANCTUM,ASTRAL_CAUSEWAY\nitem=worn;53;RING;RARE;50;Proof;${strong};;Gold Signet;0;0;0\n`;
const HINTS = 'UNSPENT_PASSIVES,UNEQUIPPED_BAG_GEAR,AFFORDABLE_MERCHANT_SLOT,WHITE_GEAR_TRANSMUTE,FIRST_RIFT_READY';
const PLAY = { '1280x720': [190, 358], '360x800': [80, 327] }, TRAVEL = { '1280x720': [958, 368], '360x800': [298, 405] };
const ROAD_X = 1521; // World.STAR_ROAD_X
let failed = 0;
async function play(edition, size) {
  const [width, height] = size.split('x').map(Number), touch = width < 1000, label = `${edition} ${size}`;
  const check = (ok, what) => { if (!ok) failed++; console.log(`${ok ? 'PASS' : 'FAIL'} ${label}: ${what}`); };
  const ctx = await browser.newContext(touch ? { viewport: { width, height }, isMobile: true, hasTouch: true, deviceScaleFactor: 2 } : { viewport: { width, height } });
  try {
    await ctx.addInitScript(v => localStorage.getItem('froddom_hero') || localStorage.setItem('froddom_hero', v), JSON.stringify({ slots_migrated: '1', town_hints_seen: HINTS, hero_slot_1: hero }));
    const p = await ctx.newPage(), errors = [];
    p.on('console', m => m.type() === 'error' && errors.push(m.text())); p.on('pageerror', e => errors.push(e.message));
    const state = () => p.evaluate(() => froddom.state()), tap = (x, y) => touch ? p.touchscreen.tap(x, y) : p.mouse.click(x, y);
    const shot = async what => { if (SHOTS) await p.screenshot({ path: path.join(SHOTS, `${NAME}_${label.replace(/ /g, '_')}_${what}.png`) }); };
    await p.goto(`http://127.0.0.1:${server.address().port}/?edition=${edition}`);
    await p.waitForFunction(() => { try { return froddom.state().screen === 'TITLE'; } catch { return false; } }, null, { timeout: 60000 }); await p.waitForTimeout(1500);
    const turn = await p.evaluate(() => { const r = document.querySelector('#rotate button').getBoundingClientRect(); return r.width ? [r.x + r.width / 2, r.y + r.height / 2] : null; });
    if (turn) await tap(...turn);
    for (let i = 0; i < 8 && (await state()).screen !== 'GAME'; i++) { await tap(...PLAY[size]); await p.waitForTimeout(1500); } // the first may come before the title listens
    await p.waitForTimeout(3500);
    await p.keyboard.press('e'); await p.waitForFunction(() => froddom.state().modal === 'WAYSTONE', null, { timeout: 20000 }).catch(() => {}); await p.waitForTimeout(500); await shot('menu');
    await tap(...TRAVEL[size]); await p.waitForTimeout(1500);
    let s = await state(); check(s.zone === 'ASTRAL_CAUSEWAY', `on the Causeway: ${s.zone}`); if (s.zone !== 'ASTRAL_CAUSEWAY') return;
    /** Walks to a place of the Causeway's own by the keys, striking all the way. */
    const walk = async (x, y) => {
      const down = new Set(), key = async (k, on) => { if (on === down.has(k)) return; on ? down.add(k) : down.delete(k); await p.keyboard[on ? 'down' : 'up'](k); };
      await key('Space', true);
      for (let i = 0; i < 160; i++) {
        const h = (await state()).hero, dx = x - (h.x - ROAD_X), dy = y - h.y; if (Math.hypot(dx, dy) < 0.4) break;
        await key('d', dx > .25); await key('a', dx < -.25); await key('s', dy > .25); await key('w', dy < -.25); await p.waitForTimeout(50);
      }
      for (const k of [...down]) await key(k, false);
    };
    for (const [n, stops, at] of [['first', [[22, 54], [35.6, 54], [37.6, 53]], [40, 52]], ['second', [[44.6, 55]], [47, 56]]]) {
      for (const w of stops) await walk(...w);
      s = await state(); check(Math.hypot(s.hero.x - ROAD_X - at[0], s.hero.y - at[1]) < 6.5, `at the ${n} fissure: ${(s.hero.x - ROAD_X).toFixed(1)}, ${s.hero.y.toFixed(1)}`);
      if (touch) await tap(180, 300); // the touch HUD again
      const near = `froddom.state().hazards.find(h => h.kind === 'VOID_FISSURE' && Math.hypot(h.x - ${ROAD_X + at[0]}, h.y - ${at[1]}) < .1)`;
      await p.waitForFunction(`!${near}`, null, { timeout: 20000 }); await p.waitForTimeout(120); await shot(`${n}_rest`);
      await p.waitForFunction(`(${near}?.age ?? 0) > .7`, null, { timeout: 20000 }).then(() => shot(`${n}_opening`)); check(true, `the ${n} opens`);
    }
    check(errors.length === 0, `zero console errors ${errors.join(' | ')}`);
  } catch (e) { check(false, e.message.split('\n')[0]); } finally { await ctx.close(); }
}
const runs = (process.env.EDITION ?? 'wasm,js').split(',').flatMap(e => Object.keys(PLAY).filter(s => s.startsWith(process.env.SIZE ?? '')).map(s => [e, s]));
await Promise.all(runs.map(r => play(...r)));
await browser.close(); server.close();
console.log(failed ? `${failed} checks failed` : 'All checks passed');
process.exit(failed ? 1 : 0);
