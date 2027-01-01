// Session 112: the built web edition's Graphics Quality: how large the canvas is on a phone (360 x 800 and 800 x 360, three pixels to one) and a fine computer screen under Auto, High and Performance, that taps still land
// where things are drawn, that the choice outlives a reload, and that no pad is asked for each frame while none is connected.
// Run it from a directory where `npm i playwright-core` has been done: node <repo>/tools/test_graphics_quality.mjs [folder, default docs/]   EDITION=js one edition, SIZE=360 one screen, SHOTS=dir keeps screenshots.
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
  executablePath: process.env.CHROME ?? os.homedir() + '/.cache/ms-playwright/chromium-1259/chrome-linux-arm64/chrome', args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--autoplay-policy=no-user-gesture-required'], // a make-believe pad is no gesture to Chromium
});
let failed = 0;
const hero = 'v1\nname=Tester\nclass=PALADIN\nlevel=12\ngold=500\nnextItemId=100\ncampaign=true\nguide=true\nresume=OAKHAVEN\n';
const HINTS = 'UNSPENT_PASSIVES,UNEQUIPPED_BAG_GEAR,AFFORDABLE_MERCHANT_SLOT,WHITE_GEAR_TRANSMUTE,FIRST_RIFT_READY';
const SCREENS = [
  { name: '360x800', w: 360, h: 800, dpr: 3, touch: true, play: [80, 327], AUTO: 1.35, HIGH: 3, PERFORMANCE: 1 },
  { name: '800x360', w: 800, h: 360, dpr: 3, touch: true, play: [118, 172], AUTO: 1.35, HIGH: 3, PERFORMANCE: 1 },
  { name: '1280x720 at 2', w: 1280, h: 720, dpr: 2, touch: false, play: [190, 358], AUTO: 2, HIGH: 2, PERFORMANCE: 1.25 },
];
async function play(edition, m) {
  const label = `${edition} ${m.name}`, check = (ok, what) => { if (!ok) failed++; console.log(`${ok ? 'PASS' : 'FAIL'} ${label}: ${what}`); };
  const ctx = await browser.newContext({ viewport: { width: m.w, height: m.h }, deviceScaleFactor: m.dpr, isMobile: m.touch, hasTouch: m.touch });
  try {
    await ctx.addInitScript(v => {
      if (!localStorage.getItem('froddom_hero')) localStorage.setItem('froddom_hero', v);
      const get = HTMLCanvasElement.prototype.getContext; HTMLCanvasElement.prototype.getContext = function (kind) { if (/webgl/.test(kind)) window.gameCanvas = this; return get.apply(this, arguments); };
      const pads = navigator.getGamepads.bind(navigator); window.padsAsked = 0; navigator.getGamepads = () => { window.padsAsked++; return pads(); };
    }, JSON.stringify({ slots_migrated: '1', town_hints_seen: HINTS, hero_slot_1: hero }));
    const p = await ctx.newPage(), errors = [];
    p.on('console', x => x.type() === 'error' && errors.push(x.text())); p.on('pageerror', e => errors.push(e.message));
    const state = () => p.evaluate(() => froddom.state()), tap = (x, y) => m.touch ? p.touchscreen.tap(x, y) : p.mouse.click(x, y);
    const shot = async what => { if (process.env.SHOTS) { fs.mkdirSync(process.env.SHOTS, { recursive: true }); await p.screenshot({ path: path.join(process.env.SHOTS, `${label.replace(/ /g, '_')}_${what}.png`) }); } };
    const press = async (name, wait = 500) => { const s = (await state()).spots[name]; if (!s) return false; await tap(...s); await p.waitForTimeout(wait); return true; };
    /** The canvas in its own pixels and as it lies on the page. */
    const canvas = () => p.evaluate(() => { const r = gameCanvas.getBoundingClientRect(); return [gameCanvas.width, gameCanvas.height, r.width, r.height]; });
    const sized = async q => {
      const c = await canvas(), want = [m.w * m[q], m.h * m[q], m.w, m.h];
      check(c.every((v, i) => Math.abs(v - want[i]) <= 1), `${q}: ${c[0]} x ${c[1]} pixels over ${c[2]} x ${c[3]}`);
    };
    const open = async () => {
      await p.goto(`http://127.0.0.1:${server.address().port}/?edition=${edition}`); await start();
    };
    const start = async () => {
      await p.waitForFunction(() => { try { return froddom.state().screen === 'TITLE'; } catch { return false; } }, null, { timeout: 60000 }); await p.waitForTimeout(1500);
      const turn = await p.evaluate(() => { const r = document.querySelector('#rotate button')?.getBoundingClientRect(); return r?.width ? [r.x + r.width / 2, r.y + r.height / 2] : null; });
      if (turn) await tap(...turn);
      for (let i = 0; i < 6 && (await state()).screen !== 'GAME'; i++) { await tap(...m.play); await p.waitForTimeout(1200); }
      await p.waitForTimeout(800);
    };
    const pause = async () => { for (let i = 0; i < 5 && !(await state()).paused; i++) { await p.keyboard.press('Escape'); await p.waitForTimeout(700); } };
    await open(); check((await state()).screen === 'GAME', 'a tap on the title plays the hero'); await sized('AUTO');
    const asked = await p.evaluate(() => padsAsked); await p.waitForTimeout(3000); const more = await p.evaluate(() => padsAsked) - asked; check(more <= 3, `${more} looks for a pad in three seconds`);
    await pause(); check((await state()).paused, 'paused'); await shot('AUTO');
    let painted = 'AUTO';
    for (const q of ['HIGH', 'PERFORMANCE']) {
      check(await press(`gfx${q}`) && (await state()).settings.graphics === q, `a tap chooses ${q}`); await sized(painted); await shot(`${q}_chosen`);
      check(!!(await state()).spots.gfxReload === (m[q] !== m[painted]), `${m[q] !== m[painted] ? 'it offers to reload' : 'nothing to reload for'}`);
      check(await press('turnLANDSCAPE') && (await state()).settings.orientation === 'LANDSCAPE', 'taps still land where they are meant to'); await press('turnAUTO');
      if (m[q] !== m[painted]) { await Promise.all([p.waitForEvent('load'), press('gfxReload', 0)]); painted = q; } else await p.reload();
      await start(); await sized(q); check((await state()).settings.graphics === q && (await state()).screen === 'GAME', `${q} is kept, and taps play the hero`); await shot(q);
      await pause(); check(await press('turnLANDSCAPE') && (await state()).settings.orientation === 'LANDSCAPE', 'and land where they are meant to'); await press('turnAUTO');
    }
    await p.keyboard.press('Escape'); await p.waitForFunction(() => !froddom.state().paused); await p.waitForTimeout(500);
    // Session 114: Show FPS, in the corner while it is on, measures play; it outlives a reload and goes again.
    await pause(); check(await press('showFps') && (await state()).settings.showFps, 'Show FPS goes on'); await shot('fps_menu');
    await p.keyboard.press('Escape'); await p.waitForFunction(() => froddom.state().meter, null, { timeout: 8000 }); await p.waitForTimeout(1500);
    const r = (await state()).meter; check(r.fps > 3 && Math.abs(r.fps * r.frame - 1000) < 5 && r.sim > 0 && r.draw > 0, `it reads ${r.fps.toFixed(0)} FPS, ${r.frame.toFixed(1)} ms, sim ${r.sim.toFixed(2)}, draw ${r.draw.toFixed(2)}`); await shot('fps');
    await p.reload(); await start(); await p.waitForTimeout(1500); check((await state()).settings.showFps && !!(await state()).meter, 'and is there again after a reload');
    await pause(); check(await press('showFps') && !(await state()).settings.showFps && !(await state()).meter, 'and goes off'); await p.keyboard.press('Escape'); await p.waitForFunction(() => !froddom.state().paused); await p.waitForTimeout(500);
    if (!m.touch) { // a click on the world is a place in the world
      const a = (await state()), at = a.hero.screen ?? [m.w / 2, m.h / 2]; await tap(at[0] + a.unit * 2, at[1]); await p.waitForTimeout(1500); const b = (await state()).hero;
      check(Math.abs(b.x - a.hero.x - 2) < 0.4 && Math.abs(b.y - a.hero.y) < 0.4, `a click two tiles east walks there: ${(b.x - a.hero.x).toFixed(2)}, ${(b.y - a.hero.y).toFixed(2)}`);
    }
    await shot('world'); check(errors.length === 0, `zero console errors ${errors.join(' | ')}`);
  } catch (e) { check(false, e.message.split('\n')[0]); } finally { await ctx.close(); }
}
await Promise.all((process.env.EDITION ? [process.env.EDITION] : ['wasm', 'js']).map(async e => { for (const m of SCREENS.filter(m => m.name.startsWith(process.env.SIZE ?? ''))) await play(e, m); }));
await browser.close(); server.close(); console.log(failed ? `${failed} FAILED` : 'all passed'); process.exit(failed ? 1 : 0);
