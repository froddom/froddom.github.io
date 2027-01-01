// Session 112: how smoothly the built web edition runs on a phone: 360 x 800 at deviceScaleFactor 3 with the processor held to a quarter. It plays three fixed scenes by touch (Oakhaven's square, the road through
// Briar Hollow and the Astral Causeway, striking all the way) and prints the time between animation frames, the long tasks, the script time a frame, the graphics process's
// processor time a frame (SwiftShader paints there, so it goes by the pixels) and how often `navigator.getGamepads()` was asked.
// Run it from a directory where `npm i playwright-core` has been done, with nothing else running: node <repo>/tools/bench_mobile_web.mjs [folder, default docs/] [--json out.json]
// EDITION=js|wasm one edition, SCENE=town|briar|causeway one scene, SECONDS=8 a scene, RATE=4 the slowdown, QUALITY=high|performance the pause menu's switch, GPU=1 the machine's own graphics instead of SwiftShader,
// GL=1 counts a frame's draw calls, changes of render target and uploads (Session 114), PROFILE=dir keeps a .cpuprofile of each scene (its own times are then no measurement), SHOTS=dir screenshots.
import { createRequire } from 'module'; import fs from 'fs'; import http from 'http'; import os from 'os'; import path from 'path'; import { fileURLToPath } from 'url';
const { chromium } = createRequire(process.cwd() + '/')('playwright-core');
const args = process.argv.slice(2), at = args.indexOf('--json'), out = at >= 0 ? args.splice(at, 2)[1] : null, env = process.env;
const root = path.resolve(args[0] ?? path.join(path.dirname(fileURLToPath(import.meta.url)), '../docs'));
const RATE = Number(env.RATE ?? 4), SECONDS = Number(env.SECONDS ?? 8);
const TYPES = { '.html': 'text/html', '.js': 'text/javascript', '.mjs': 'text/javascript', '.wasm': 'application/wasm', '.png': 'image/png', '.webp': 'image/webp' };
const server = http.createServer((q, r) => {
  const f = path.join(root, decodeURIComponent(q.url.split('?')[0]).replace(/\/$/, '/index.html'));
  if (!f.startsWith(root) || !fs.existsSync(f)) { r.writeHead(404); return r.end(); }
  r.writeHead(200, { 'content-type': TYPES[path.extname(f)] ?? 'application/octet-stream' }); fs.createReadStream(f).pipe(r);
});
await new Promise(ok => server.listen(0, '127.0.0.1', ok));
const strong = [900000, 0, ...Array(22).fill(0)].join(','); // a life that lasts, and no more damage than bare hands: the foes stay
const hero = `v1\nname=Tester\nclass=PALADIN\nlevel=50\ngold=0\npassives=v1,v2,v3\nnextItemId=100\ncampaign=true\nguide=true\nstory=255,true,0\nrift=15,3,4,1-4,
act2=true,true,COMPLETE,3,COMPLETE,3,true,NOT_STARTED,0,COMPLETE,0,true,false,false,NOT_STARTED,0\nact3=true,COMPLETE,7,true,true,COMPLETE,7,true,true,COMPLETE,true
act4=true,COMPLETE,true,true,COMPLETE,true,true,COMPLETE,true\nresume=RESUME\nheralds=RIFTS,VISIONS\nwaystones=OAKHAVEN,STARFALL_SANCTUM,ASTRAL_CAUSEWAY\nitem=worn;53;RING;RARE;50;Proof;${strong};;Gold Signet;0;0;0\n`;
const HINTS = 'UNSPENT_PASSIVES,UNEQUIPPED_BAG_GEAR,AFFORDABLE_MERCHANT_SLOT,WHITE_GEAR_TRANSMUTE,FIRST_RIFT_READY';
const SCENES = { town: 'OAKHAVEN', briar: 'OAKHAVEN', causeway: 'STARFALL_SANCTUM' }, STICK = [75, 640], STRIKE = [312, 742];

async function run(edition, scene) {
  const browser = await chromium.launch({
    executablePath: env.CHROME ?? os.homedir() + '/.cache/ms-playwright/chromium-1259/chrome-linux-arm64/chrome', args: env.GPU ? [] : ['--use-angle=swiftshader', '--enable-unsafe-swiftshader'],
  });
  try {
    const ctx = await browser.newContext({ viewport: { width: 360, height: 800 }, isMobile: true, hasTouch: true, deviceScaleFactor: 3, userAgent: 'Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Mobile Safari/537.36' });
    await ctx.addInitScript(([v, quality, counting]) => {
      if (quality) localStorage.setItem('froddom_graphics', quality); // read before the game starts
      if (!localStorage.getItem('froddom_hero')) localStorage.setItem('froddom_hero', v);
      const b = window.bench = { on: false, frames: [], long: [], pads: 0, last: 0 };
      const step = t => { if (b.on) { if (b.last) b.frames.push(t - b.last); b.last = t; } requestAnimationFrame(step); }; requestAnimationFrame(step);
      new PerformanceObserver(l => { if (b.on) for (const e of l.getEntries()) b.long.push(e.duration); }).observe({ entryTypes: ['longtask'] });
      const pads = navigator.getGamepads?.bind(navigator); if (pads) navigator.getGamepads = () => { if (b.on) b.pads++; return pads(); };
      const get = HTMLCanvasElement.prototype.getContext; HTMLCanvasElement.prototype.getContext = function (kind) {
        const gl = get.apply(this, arguments); if (!/webgl/.test(kind)) return gl; window.benchCanvas = this;
        if (counting && gl && !gl.counted) { // Session 114: what a frame asks of the graphics card. On a phone's tiled one every change of target in the middle of a frame is a store and a load of the whole picture.
          gl.counted = true; const c = b.gl = { draws: 0, targets: 0, offscreen: 0, clears: 0, uploads: 0, uploadKB: 0, bufferKB: 0, programs: 0 }; let target = null;
          const on = (name, f) => { const was = gl[name]; gl[name] = function () { if (b.on) f(arguments); return was.apply(this, arguments); }; };
          for (const n of ['drawArrays', 'drawElements', 'drawArraysInstanced', 'drawElementsInstanced', 'drawRangeElements']) on(n, () => c.draws++);
          const bind = gl.bindFramebuffer; gl.bindFramebuffer = function (to, f) { if (b.on && to !== gl.READ_FRAMEBUFFER && f !== target) { c.targets++; if (f) c.offscreen++; } if (to !== gl.READ_FRAMEBUFFER) target = f; return bind.apply(this, arguments); };
          on('clear', () => c.clears++); on('linkProgram', () => c.programs++); on('bufferData', a => { c.bufferKB += (a[1]?.byteLength ?? 0) / 1024; }); on('bufferSubData', a => { c.bufferKB += (a[4] ?? a[2]?.byteLength ?? 0) / 1024; });
          on('texSubImage2D', a => { c.uploads++; c.uploadKB += a.length >= 9 ? a[4] * a[5] * 4 / 1024 : 0; }); on('texImage2D', a => { if (a.length >= 9 && a[8]) { c.uploads++; c.uploadKB += a[3] * a[4] * 4 / 1024; } });
        }
        return gl;
      };
    }, [JSON.stringify({ slots_migrated: '1', town_hints_seen: HINTS, ...(env.QUALITY && { settings: `sfx:on,shake:on,vol:80,gfx:${env.QUALITY}` }), hero_slot_1: hero.replace('RESUME', SCENES[scene]) }), env.QUALITY, !!env.GL]);
    const p = await ctx.newPage(), errors = [], cdp = await ctx.newCDPSession(p);
    p.on('console', m => m.type() === 'error' && errors.push(m.text())); p.on('pageerror', e => errors.push(e.message));
    const state = () => p.evaluate(() => froddom.state());
    await p.goto(`http://127.0.0.1:${server.address().port}/?edition=${edition}`);
    await p.waitForFunction(() => { try { return froddom.state().screen === 'TITLE'; } catch { return false; } }, null, { timeout: 60000 }); await p.waitForTimeout(1500);
    const turn = await p.evaluate(() => { const r = document.querySelector('#rotate button').getBoundingClientRect(); return r.width ? [r.x + r.width / 2, r.y + r.height / 2] : null; });
    if (turn) await p.touchscreen.tap(...turn);
    for (let i = 0; i < 8 && (await state()).screen !== 'GAME'; i++) { await p.touchscreen.tap(80, 327); await p.waitForTimeout(1500); }
    await p.waitForTimeout(3000);
    if (scene === 'causeway') {
      await p.keyboard.press('e'); await p.waitForFunction(() => froddom.state().modal === 'WAYSTONE', null, { timeout: 20000 }); await p.waitForTimeout(500);
      await p.touchscreen.tap(298, 405); await p.waitForTimeout(1500);
      if ((await state()).zone !== 'ASTRAL_CAUSEWAY') throw new Error('not on the Causeway');
    }
    // Two fingers: one on the thumbstick, one on the basic attack.
    let fingers = [];
    const touch = async next => {
      const type = next.length > fingers.length ? 'touchStart' : next.length < fingers.length ? 'touchEnd' : 'touchMove'; fingers = next;
      await cdp.send('Input.dispatchTouchEvent', { type, touchPoints: next.map(([x, y], id) => ({ x, y, id })) });
    };
    const lean = (dx, dy) => { const d = Math.hypot(dx, dy) || 1; return touch([[STICK[0] + dx / d * 55, STICK[1] + dy / d * 55], STRIKE]); };
    const roads = { town: [[14, 22], [19, 22], [19, 18], [14, 18]], briar: [[22, 20], [29, 20.5], [36, 17], [43, 20], [50, 23], [56, 20], [61, 20]], causeway: [[22, 54], [35.6, 54], [44.6, 55], [35.6, 54]] };
    const road = roads[scene].map(([x, y]) => [x + (scene === 'causeway' ? 1521 : 0), y]); let leg = 0;
    const play = async until => {
      while (until()) {
        const h = await p.evaluate(() => { const c = froddom.state().hero; return [c.x, c.y]; }), [x, y] = road[leg % road.length];
        if (Math.hypot(x - h[0], y - h[1]) < 1.2) { leg++; continue; }
        await lean(x - h[0], y - h[1]); await p.waitForTimeout(250);
      }
    };
    await touch([STICK]); await touch([STICK, STRIKE]);
    const warm = Date.now() + 5000; await play(() => Date.now() < warm); // the sprites' first uploads and the compilers' first passes
    await cdp.send('Performance.enable'); if (RATE > 1) await cdp.send('Emulation.setCPUThrottlingRate', { rate: RATE });
    if (env.PROFILE) { await cdp.send('Profiler.enable'); await cdp.send('Profiler.setSamplingInterval', { interval: 500 }); await cdp.send('Profiler.start'); }
    const system = await browser.newBrowserCDPSession(), graphics = async () => (await system.send('SystemInfo.getProcessInfo')).processInfo.filter(x => x.type === 'GPU').reduce((x, y) => x + y.cpuTime, 0);
    const metrics = async () => Object.fromEntries((await cdp.send('Performance.getMetrics')).metrics.map(m => [m.name, m.value]));
    const from = await metrics(), gpu0 = await graphics(), t0 = (await state()).tick; await p.evaluate(() => { bench.on = true; });
    const end = Date.now() + SECONDS * 1000; await play(() => Date.now() < end);
    const b = await p.evaluate(() => { bench.on = false; return { ...bench, canvas: window.benchCanvas && [benchCanvas.width, benchCanvas.height] }; }), to = await metrics(), gpu1 = await graphics(), s = await state();
    if (env.PROFILE) { const { profile } = await cdp.send('Profiler.stop'); fs.mkdirSync(env.PROFILE, { recursive: true }); fs.writeFileSync(path.join(env.PROFILE, `${edition}_${scene}.cpuprofile`), JSON.stringify(profile)); }
    if (env.SHOTS) { fs.mkdirSync(env.SHOTS, { recursive: true }); await p.screenshot({ path: path.join(env.SHOTS, `${edition}_${scene}.png`) }); }
    const f = [...b.frames].sort((x, y) => x - y), sum = f.reduce((x, y) => x + y, 0), q = n => f[Math.min(f.length - 1, Math.floor(f.length * n))], n = f.length;
    return {
      edition, scene, canvas: b.canvas?.join(' x '), mean: sum / n, fps: 1000 * n / sum, p50: q(.5), p95: q(.95), p99: q(.99), over33: 100 * f.filter(v => v > 34).length / n, played: (s.tick - t0) / (sum / 1000),
      long: b.long.length, longMs: b.long.reduce((x, y) => x + y, 0), script: 1000 * (to.ScriptDuration - from.ScriptDuration) / n, task: 1000 * (to.TaskDuration - from.TaskDuration) / n, graphics: 1000 * (gpu1 - gpu0) / n, pads: b.pads, heapMB: to.JSHeapUsedSize / 1e6, errors, zone: s.zone, gl: b.gl && Object.fromEntries(Object.entries(b.gl).map(([k, v]) => [k, v / n])),
    };
  } finally { await browser.close(); }
}

const rows = [], r1 = v => v.toFixed(1);
console.log(`${root}: 360 x 800, deviceScaleFactor 3, ${RATE}x slowdown, ${SECONDS} s a scene${env.QUALITY ? `, ${env.QUALITY}` : ''}\n`);
console.log('| edition | scene | canvas | frame ms (mean) | fps | p50 | p95 | p99 | over 33 ms | long tasks | of ms | script ms a frame | graphics ms a frame | getGamepads |\n|---|---|---|---|---|---|---|---|---|---|---|---|---|---|');
for (const edition of env.EDITION ? [env.EDITION] : ['wasm', 'js']) for (const scene of env.SCENE ? [env.SCENE] : Object.keys(SCENES)) {
  const r = await run(edition, scene); rows.push(r);
  console.log(`| ${edition} | ${scene} | ${r.canvas} | ${r1(r.mean)} | ${r1(r.fps)} | ${r1(r.p50)} | ${r1(r.p95)} | ${r1(r.p99)} | ${r1(r.over33)} % | ${r.long} | ${Math.round(r.longMs)} | ${r1(r.script)} | ${r1(r.graphics)} | ${r.pads} |${r.errors.length ? ` ERRORS ${r.errors.join(' | ')}` : ''}`);
  if (r.gl) console.log(`  a frame: ${Object.entries(r.gl).map(([k, v]) => `${k} ${v.toFixed(v < 10 ? 2 : 0)}`).join(', ')}`);
}
if (out) fs.writeFileSync(out, JSON.stringify(rows, null, 1));
server.close(); process.exit(rows.some(r => r.errors.length) ? 1 : 0);
