// Session 108: the Sunstone Pendulums in the built web edition, headless: walks up the Sunstone Approach and photographs a blade that swings up and down the screen and one that swings across it, at both ends
// of the swing, at its middle and halfway between, each way. Run it from a directory where `npm i playwright-core` has been done: SHOTS=dir node <repo>/tools/test_pendulums.mjs [folder, default docs/]
// ONLY=wasm|js picks an edition, SIZE=desk|phone a screen. Each strip shows, left to right, the whole swing: from the far (or left) end over the middle to the near (or right) one and back.
import { createRequire } from 'module'; import fs from 'fs'; import http from 'http'; import os from 'os'; import path from 'path'; import { fileURLToPath } from 'url';
const { chromium } = createRequire(process.cwd() + '/')('playwright-core');
const root = path.resolve(process.argv[2] ?? path.join(path.dirname(fileURLToPath(import.meta.url)), '../docs')), { SHOTS, ONLY, SIZE } = process.env;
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
const strong = [900000, ...Array(23).fill(0)].join(',');
const hero = `v1\nname=Tester\nclass=PALADIN\nlevel=50\ngold=0\npassives=v1,v2,v3\nnextItemId=100\ncampaign=true\nstory=255,true,0\nrift=15,3,4,1-4,
act2=true,true,COMPLETE,3,COMPLETE,3,true,NOT_STARTED,0,COMPLETE,0,true,false,false,NOT_STARTED,0\nact3=true,COMPLETE,7,true,true,COMPLETE,7,true,true,COMPLETE,true
act4=true,COMPLETE,true,true,COMPLETE,true,true,COMPLETE,true\nresume=SUNSTONE_APPROACH\nguide=true\nitem=worn;53;RING;RARE;50;Proof;${strong};;Gold Signet;0;0;0\n`;

/** In the page: right after the frame that drew it, a cut-out round the swing of [track] at each of the eight moments. */
function snap([key, w, h]) {
  return new Promise((done, fail) => {
    const find = r => { for (const e of r.querySelectorAll('*')) { if (e.tagName === 'CANVAS') return e; if (e.shadowRoot) { const f = find(e.shadowRoot); if (f) return f; } } };
    const cv = find(document), out = {}, t0 = performance.now(); let last = null, tick = -1;
    const look = () => {
      const s = froddom.state(), t = s.tracks.find(t => t.from.join() === key);
      if (!t || performance.now() - t0 > 30000) return fail(new Error('no swing seen: ' + Object.keys(out)));
      if (s.tick !== tick) {
        tick = s.tick;
        const len = Math.hypot(t.to[0] - t.from[0], t.to[1] - t.from[1]), a = Math.hypot(t.x - t.from[0], t.y - t.from[1]) / len, way = last === null ? 0 : Math.sign(a - last); last = a;
        const k = a < .004 ? 'start' : a > .996 ? 'end' : way ? [.2, .5, .8].filter(m => Math.abs(a - m) < .05).map(m => (way > 0 ? 'out' : 'back') + m)[0] : null;
        if (k && !out[k]) {
          const c = document.createElement('canvas'), r = cv.width / innerWidth, u = s.unit, x = t.screen[0] + ((t.from[0] + t.to[0]) / 2 - t.x) * u, y = t.screen[1] + ((t.from[1] + t.to[1]) / 2 - t.y) * u;
          c.width = 330; c.height = 330 * h / w; c.getContext('2d').drawImage(cv, (x - w / 2 * u) * r, (y - (h - 2) * u) * r, w * u * r, h * u * r, 0, 0, c.width, c.height);
          if (c.getContext('2d').getImageData(c.width >> 1, c.height >> 1, 1, 1).data[3]) out[k] = c.toDataURL(); // else not painted yet: the next swing will do
        }
      }
      if (Object.keys(out).length === 8) done(['start', 'out0.2', 'out0.5', 'out0.8', 'end', 'back0.8', 'back0.5', 'back0.2'].map(k => out[k])); else requestAnimationFrame(look);
    };
    look();
  });
}

let failed = 0;
async function play(edition, phone) {
  const label = `${edition} ${phone ? '360x800' : '1280x720'}`, check = (ok, what) => { if (!ok) failed++; console.log(`${ok ? 'PASS' : 'FAIL'} ${label}: ${what}`); };
  const ctx = await browser.newContext({ viewport: phone ? { width: 360, height: 800 } : { width: 1280, height: 720 }, deviceScaleFactor: 2 });
  try {
    await ctx.addInitScript(v => { if (!localStorage.getItem('froddom_hero')) localStorage.setItem('froddom_hero', v); }, JSON.stringify({ slots_migrated: '1', town_hints_seen: 'UNSPENT_PASSIVES,UNEQUIPPED_BAG_GEAR,AFFORDABLE_MERCHANT_SLOT,WHITE_GEAR_TRANSMUTE,FIRST_RIFT_READY', hero_slot_1: hero }));
    const p = await ctx.newPage(), errors = []; p.on('console', m => m.type() === 'error' && errors.push(m.text())); p.on('pageerror', e => errors.push(e.message));
    const state = () => p.evaluate(() => froddom.state());
    await p.goto(`http://127.0.0.1:${server.address().port}/?edition=${edition}`);
    await p.waitForFunction(() => { try { return froddom.state().screen === 'TITLE'; } catch { return false; } }, null, { timeout: 90000 }); await p.waitForTimeout(1500);
    if (phone) { const r = await p.evaluate(() => { const r = document.querySelector('#rotate button')?.getBoundingClientRect(); return r?.width ? [r.x + r.width / 2, r.y + r.height / 2] : null; }); if (r) await p.mouse.click(...r); }
    for (let i = 0; i < 6 && (await state()).screen !== 'GAME'; i++) { await p.mouse.click(...(phone ? [80, 327] : [190, 358])); await p.waitForTimeout(2500); }
    const first = await state(), blades = first.tracks.filter(t => t.kind === 'SUN_PENDULUM'); check(blades.length > 0, `${blades.length} pendulums near ${first.zone}`);
    const x0 = Math.min(...blades.map(t => (t.from[0] + t.to[0]) / 2)) - 21.6, held = new Set();
    const keys = async want => { for (const k of [...held]) if (!want.includes(k)) { held.delete(k); await p.keyboard.up(k); } for (const k of want) if (!held.has(k)) { held.add(k); await p.keyboard.down(k); } };
    const walk = async (x, y) => {
      for (let i = 0; i < 400; i++) {
        const h = (await state()).hero, dx = x + x0 - h.x, dy = y - h.y; if (Math.hypot(dx, dy) < .5) { await keys([]); return true; }
        await keys([dx > .25 ? 'd' : dx < -.25 ? 'a' : null, dy > .25 ? 's' : dy < -.25 ? 'w' : null].filter(Boolean)); await p.waitForTimeout(50);
      }
      await keys([]); return false;
    };
    const strip = async (name, vertical, near) => {
      const t = (await state()).tracks.filter(t => t.kind === 'SUN_PENDULUM' && (Math.abs(t.from[0] - t.to[0]) < Math.abs(t.from[1] - t.to[1])) === vertical).sort((a, b) => Math.abs(a.from[0] - x0 - near) - Math.abs(b.from[0] - x0 - near))[0];
      const shots = await p.evaluate(snap, [t.from.join(), 3.8, 5.6]); check(shots.length === 8, `${name}: the whole swing, there and back`);
      if (!SHOTS) return;
      const q = await ctx.newPage(); await q.setViewportSize({ width: 2680, height: 500 });
      await q.setContent(`<body style="margin:4px;background:#111;display:flex;gap:4px">${shots.map(s => `<img src="${s}">`).join('')}`); await q.screenshot({ path: path.join(SHOTS, `${label.replace(' ', '_')}_${name}.png`) }); await q.close();
      await p.bringToFront(); await p.screenshot({ path: path.join(SHOTS, `${label.replace(' ', '_')}_${name}_view.png`) });
    };
    check(await walk(16.5, 26) && await walk(19.2, 26), 'at the first bridge'); await p.waitForTimeout(6000); // the quest's banner
    await strip('updown', true, 21.6);
    check(await walk(31.5, 26) && await walk(39, 26) && await walk(39, 17.4), 'at the walkway north');
    await strip('across', false, 37.75);
    check(errors.length === 0, `zero console errors ${errors.join(' | ')}`);
  } catch (e) { check(false, e.message); } finally { await ctx.close(); }
}
for (const e of ['wasm', 'js']) for (const s of ['desk', 'phone']) if ((ONLY ?? e) === e && (SIZE ?? s) === s) await play(e, s === 'phone');
await browser.close(); server.close(); console.log(failed ? `${failed} failed` : 'all passed'); process.exit(failed ? 1 : 0);
