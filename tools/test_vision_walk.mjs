// Session 101: walks the way to the Guardian's hall in a Vision, in headless Chromium, and records every frame drawn: does the ground move exactly as the camera and the hero do? About a minute.
// Run it from a directory where `npm i playwright-core` has been done: node <repo>/tools/test_vision_walk.mjs [folder, default docs/]
// ONLY=wasm|js picks an edition, SIZE=desk|phone a screen, SECS how long to walk (16), STAR a Tier 1 star (moss_vault), SHOTS=dir keeps a strip of consecutive frames, REPORT=1 only measures.
import { createRequire } from 'module'; import fs from 'fs'; import http from 'http'; import os from 'os'; import path from 'path'; import { fileURLToPath } from 'url';
const { chromium } = createRequire(process.cwd() + '/')('playwright-core');
const here = path.dirname(fileURLToPath(import.meta.url)), root = path.resolve(process.argv[2] ?? path.join(here, '../docs'));
const TYPES = { '.html': 'text/html', '.js': 'text/javascript', '.mjs': 'text/javascript', '.wasm': 'application/wasm', '.png': 'image/png', '.webp': 'image/webp' };
const server = http.createServer((q, r) => {
  const f = path.join(root, decodeURIComponent(q.url.split('?')[0]).replace(/\/$/, '/index.html'));
  if (!f.startsWith(root) || !fs.existsSync(f)) { r.writeHead(404); return r.end(); }
  r.writeHead(200, { 'content-type': TYPES[path.extname(f)] ?? 'application/octet-stream' }); fs.createReadStream(f).pipe(r);
});
await new Promise(ok => server.listen(0, '127.0.0.1', ok));
const { STAR = 'moss_vault', SECS = '16', SHOTS } = process.env;
const catalog = JSON.parse(fs.readFileSync(path.join(root, '../tools/visions_catalog.json').replace(/.*/, m => process.env.CATALOG ?? (fs.existsSync(m) ? m : path.join(here, 'visions_catalog.json'))), 'utf8'));
const star = catalog.visions.find(v => v.id === STAR);
const browser = await chromium.launch({
  executablePath: process.env.CHROME ?? os.homedir() + '/.cache/ms-playwright/chromium-1259/chrome-linux-arm64/chrome', args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader'],
});
const zeros = Array(24).fill(0).join(','), strong = [900000, ...Array(23).fill(0)].join(','), lens = `Tier 1 ${star.name} Vision Lens`;
const hero = `v1\nname=Tester\nclass=PALADIN\nlevel=50\ngold=0\npassives=v1,v2,v3\nnextItemId=100\ncampaign=true\nstory=255,true,0\nrift=15,3,4,1-4,
act2=true,true,COMPLETE,3,COMPLETE,3,true,NOT_STARTED,0,COMPLETE,0,true,false,false,NOT_STARTED,0\nact3=true,COMPLETE,7,true,true,COMPLETE,7,true,true,COMPLETE,true
act4=true,COMPLETE,true,true,COMPLETE,true,true,COMPLETE,true\nresume=OAKHAVEN\nguide=true\nchart=0;\nitem=bag;51;STAR_LENS;NORMAL;45;${lens};${zeros};;${lens};0;0;0;${STAR}:\nitem=worn;53;RING;RARE;50;Proof;${strong};;Gold Signet;0;0;0\n`;

/** The way from the spawn to the hall, a tile at a time, keeping off the walls; over a Waystone Pad where there is one. */
function way() {
  const W = star.width, open = (x, y) => (star.tiles[y]?.[x] ?? '#') !== '#', clear = (x, y) => [-1, 0, 1].every(dy => [-1, 0, 1].every(dx => open(x + dx, y + dy)));
  const id = p => Math.floor(p.y) * W + Math.floor(p.x), hop = {};
  for (const a of star.pads) for (const b of star.pads) if (a !== b && a.link === b.link) hop[id(a)] = id(b);
  const near = (x, y) => star.props.some(p => Math.hypot(p.x - x - .5, p.y - y - .5) < p.radius + .9);
  const from = id(star.spawn), goal = id(star.guardian), prev = { [from]: -1 }, queue = [from];
  while (queue.length && prev[goal] === undefined) {
    const t = queue.shift(), x = t % W, y = Math.floor(t / W);
    for (const n of [hop[t], ...[[1, 0], [-1, 0], [0, 1], [0, -1]].map(([dx, dy]) => clear(x + dx, y + dy) && !near(x + dx, y + dy) ? t + dx + dy * W : undefined)]) if (n !== undefined && prev[n] === undefined) { prev[n] = t; queue.push(n); }
  }
  const out = []; for (let t = goal; t !== undefined && t !== -1; t = prev[t]) out.unshift([t % W + .5, Math.floor(t / W) + .5]);
  return out;
}

/** In the page: after the frame in which the world was drawn, what the hook says of it and a grey patch of its pixels. */
function recorder([bx, by, bw, bh, strip]) {
  const raf = window.requestAnimationFrame.bind(window), c = document.createElement('canvas'); c.width = bw; c.height = bh;
  const x = c.getContext('2d', { willReadFrequently: true }); let last = -1, was = 0;
  window.rec = { on: false, frames: [], strip: [] };
  const find = r => { for (const e of r.querySelectorAll('*')) { if (e.tagName === 'CANVAS') return e; if (e.shadowRoot) { const f = find(e.shadowRoot); if (f) return f; } } };
  let cv;
  window.requestAnimationFrame = f => raf(t => {
    f(t);
    if (!rec.on) return;
    const s = froddom.state(); if (s.tick === last || !s.cam) return; last = s.tick;
    cv ??= find(document);
    x.drawImage(cv, bx, by, bw, bh, 0, 0, bw, bh);
    const d = x.getImageData(0, 0, bw, bh).data, g = new Uint8Array(bw * bh); for (let i = 0; i < g.length; i++) g[i] = (d[i * 4] * 3 + d[i * 4 + 1] * 6 + d[i * 4 + 2]) / 10;
    rec.frames.push({ t, dt: t - was, cam: s.cam, hero: [s.hero.x, s.hero.y], shake: s.shakeOffset, g }); was = t;
    if (strip.n && rec.frames.length % 90 >= 80 && rec.strip.length < strip.n) { const k = document.createElement('canvas'); [k.width, k.height] = [strip.w, strip.h]; k.getContext('2d').drawImage(cv, strip.x, strip.y, strip.w, strip.h, 0, 0, strip.w, strip.h); rec.strip.push(k.toDataURL()); }
  });
}

/** How far the ground slid from [a] to [b], in pixels to a fraction of one, looked for round ([ex], [ey]): the middle one of twelve cells, so that a foe running through one or two tells nothing. */
function slid(a, b, w, h, ex, ey) {
  const R = 2, M = 14, cx = Math.round(ex), cy = Math.round(ey), xs = [], ys = [], cw = Math.floor((w - 2 * M) / 4), ch = Math.floor((h - 2 * M) / 3);
  if (Math.abs(cx) > M - R - 1 || Math.abs(cy) > M - R - 1) return null;
  for (let j = 0; j < 3; j++) for (let i = 0; i < 4; i++) {
    const x0 = M + i * cw, y0 = M + j * ch;
    const cost = (dx, dy) => { let n = 0; for (let y = y0; y < y0 + ch; y += 2) for (let x = x0; x < x0 + cw; x += 2) { const e = a[y * w + x] - b[(y + dy) * w + x + dx]; n += e * e; } return n; };
    let best = [Infinity], all = 0; for (let dy = -R; dy <= R; dy++) for (let dx = -R; dx <= R; dx++) { const n = cost(cx + dx, cy + dy); all += n / 25; if (n < best[0]) best = [n, cx + dx, cy + dy]; }
    const [n, x, y] = best; if (all < cw * ch * 4 || n > all * .5) continue; // bare void, or nothing that matches
    const fit = (l, r) => l + r - 2 * n > 0 ? (l - r) / (2 * (l + r - 2 * n)) : 0;
    xs.push(x + fit(cost(x - 1, y), cost(x + 1, y))); ys.push(y + fit(cost(x, y - 1), cost(x, y + 1)));
  }
  const mid = l => l.sort((p, q) => p - q)[l.length >> 1];
  return xs.length < 5 ? null : [mid(xs), mid(ys)];
}

let failed = 0;
async function play(edition, phone) {
  const label = `${edition} ${phone ? '360x800' : '1280x720'}`, check = (ok, what) => { if (!ok && !process.env.REPORT) failed++; console.log(`${ok ? 'PASS' : process.env.REPORT ? 'NOTE' : 'FAIL'} ${label}: ${what}`); };
  const [vw, vh] = phone ? [360, 800] : [1280, 720], box = phone ? [60, 440, 240, 180] : [420, 380, 440, 220];
  const ctx = await browser.newContext({ viewport: { width: vw, height: vh } });
  try {
    await ctx.addInitScript(v => { if (!localStorage.getItem('froddom_hero')) localStorage.setItem('froddom_hero', v); }, JSON.stringify({ slots_migrated: '1', town_hints_seen: 'UNSPENT_PASSIVES,UNEQUIPPED_BAG_GEAR,AFFORDABLE_MERCHANT_SLOT,WHITE_GEAR_TRANSMUTE,FIRST_RIFT_READY', hero_slot_1: hero }));
    await ctx.addInitScript(recorder, [...box, { g: true, n: SHOTS ? 8 : 0, x: vw / 2 - 150, y: vh / 2 - 110, w: 300, h: 220 }]);
    const p = await ctx.newPage(), errors = []; p.on('console', m => m.type() === 'error' && errors.push(m.text())); p.on('pageerror', e => errors.push(e.message));
    const state = () => p.evaluate(() => froddom.state());
    await p.goto(`http://127.0.0.1:${server.address().port}/?edition=${edition}`);
    await p.waitForFunction(() => { try { return froddom.state().screen === 'TITLE'; } catch { return false; } }, null, { timeout: 60000 }); await p.waitForTimeout(1200);
    if (phone) { const r = await p.evaluate(() => { const r = document.querySelector('#rotate button')?.getBoundingClientRect(); return r?.width ? [r.x + r.width / 2, r.y + r.height / 2] : null; }); if (r) await p.mouse.click(...r); }
    for (let i = 0; i < 6 && (await state()).screen !== 'GAME'; i++) { await p.mouse.click(...(phone ? [80, 327] : [190, 358])); await p.waitForTimeout(2000); }
    for (let i = 0, side = 1, last; i < 18 && (await state()).modal !== 'STAR_CHART'; i++) { // to the Astrolabe
      const s = await state(), at = s.hero.screen, to = s.npcs.find(n => n.kind === 'ASTROLABE').screen, dx = to[0] - at[0], dy = to[1] - at[1], far = Math.hypot(dx, dy);
      if (last && Math.hypot(s.hero.x - last.x, s.hero.y - last.y) < .1) { await p.mouse.click(at[0] - side * dy / far * 3 * s.unit, at[1] + side * dx / far * 3 * s.unit); side = -side; last = null; await p.waitForTimeout(900); continue; }
      const part = Math.min(1, (vh - 160 - at[1]) / Math.max(dy, 1), (dx < 0 ? at[0] - 12 : vw - 12 - at[0]) / Math.max(Math.abs(dx), 1)); last = s.hero; await p.mouse.click(at[0] + dx * part, at[1] + dy * part); await p.waitForTimeout(1200);
    }
    await p.waitForTimeout(500); await p.mouse.click(...(phone ? [38, 438] : [868, 306])); await p.waitForTimeout(700);
    if (SHOTS) await p.screenshot({ path: path.join(SHOTS, `${label.replace(' ', '_')}_chart.png`) });
    await p.mouse.click(...(phone ? [180, 755] : [1040, 658])); await p.waitForTimeout(3000);
    const v = (await state()).vision; check(v?.id === STAR, `in the Vision: ${v?.name}, ${v?.pads?.length} pads`); if (!v) return;
    const route = way(), ox = catalog.originX, held = new Set(); let i = 0, stuck = 0, last;
    const keys = async want => { for (const k of [...held]) if (!want.includes(k)) { held.delete(k); await p.keyboard.up(k); } for (const k of want) if (!held.has(k)) { held.add(k); await p.keyboard.down(k); } };
    await p.waitForTimeout(3000); // the zone's name lies over the ground until then, and stands still
    await p.evaluate(() => { rec.on = true; });
    const until = Date.now() + SECS * 1000;
    while (Date.now() < until && i < route.length - 8) {
      const s = await p.evaluate(() => froddom.state().hero), x = s.x - ox, y = s.y;
      let d; [d, i] = route.slice(i, i + 14).map(([a, b], k) => [Math.hypot(a - x, b - y), i + k]).sort((a, b) => a[0] - b[0])[0];
      const [tx, ty] = route[Math.min(i + 3, route.length - 1)], a = Math.round(Math.atan2(ty - y, tx - x) / (Math.PI / 4)), dx = Math.round(Math.cos(a * Math.PI / 4)), dy = Math.round(Math.sin(a * Math.PI / 4));
      stuck = last && Math.hypot(x - last[0], y - last[1]) < .05 ? stuck + 1 : 0; last = [x, y];
      const want = [dx > 0 ? 'd' : dx < 0 ? 'a' : null, dy > 0 ? 's' : dy < 0 ? 'w' : null].filter(Boolean); if (stuck > 4) want.push('Space');
      await keys(want); await p.waitForTimeout(70);
    }
    await keys([]);
    const r = await p.evaluate(([w, h, src]) => { // measured in the page: the patches are too much to send
      rec.on = false; const slid = eval(`(${src})`), F = rec.frames;
      for (let k = 1; k < F.length; k++) { const a = F[k - 1], b = F[k], want = [b.cam[3] - a.cam[3], b.cam[4] - a.cam[4]]; b.got = Math.hypot(...want) > .3 ? slid(a.g, b.g, w, h, ...want) : null; }
      return { frames: F.map(({ g, ...f }) => f), strip: rec.strip };
    }, [box[2], box[3], slid.toString()]);
    if (SHOTS) { await p.screenshot({ path: path.join(SHOTS, `${label.replace(' ', '_')}_end.png`) }); r.strip.forEach((u, k) => fs.writeFileSync(path.join(SHOTS, `${label.replace(' ', '_')}_f${k}.png`), Buffer.from(u.split(',')[1], 'base64'))); }
    // Ground against camera and hero, pair by pair.
    const off = [], lag = [], dts = r.frames.slice(1).map(f => f.dt); let walked = 0;
    for (let k = 1; k < r.frames.length; k++) {
      const a = r.frames[k - 1], b = r.frames[k], u = b.cam[2], hx = (b.hero[0] - a.hero[0]) * u, hy = (b.hero[1] - a.hero[1]) * u; walked += Math.hypot(hx, hy) / u;
      if (Math.hypot(...a.shake) + Math.hypot(...b.shake) > 0 || Math.hypot(hx, hy) > 60) continue;
      const at = f => [f.cam[3] + Math.round(f.hero[0] * u), f.cam[4] + Math.round(f.hero[1] * u)], [ax, ay] = at(a), [bxx, byy] = at(b), want = [b.cam[3] - a.cam[3], b.cam[4] - a.cam[4]], got = b.got;
      if (got) off.push(Math.max(Math.abs(got[0] - want[0]), Math.abs(got[1] - want[1])));
      if (Math.hypot(hx, hy) > 1) lag.push([bxx - ax, byy - ay, b.dt]);
    }
    const q = (l, p) => [...l].sort((a, b) => a - b)[Math.floor((l.length - 1) * p)] ?? 0, jumps = lag.map(([x, y]) => Math.hypot(x, y));
    const back = lag.filter((l, k) => k > 0 && l[2] < 40 && ['0', '1'].some(c => l[c] * lag[k - 1][c] < 0 && Math.min(Math.abs(l[c]), Math.abs(lag[k - 1][c])) > .75)).length;
    console.log(`  ${label}: ${r.frames.length} frames, ${walked.toFixed(0)} tiles; frame ms p50 ${q(dts, .5).toFixed(1)} p95 ${q(dts, .95).toFixed(1)} max ${q(dts, 1).toFixed(0)}; ground against the camera, px a frame: p50 ${q(off, .5).toFixed(2)} p95 ${q(off, .95).toFixed(2)} max ${q(off, 1).toFixed(2)} (${off.length} pairs); hero over the screen, px a frame: p50 ${q(jumps, .5).toFixed(2)} p95 ${q(jumps, .95).toFixed(2)} max ${q(jumps, 1).toFixed(2)}, ${back} of ${lag.length} reversals`);
    if (process.env.RAW) fs.writeFileSync(`${process.env.RAW}_${edition}_${phone ? 'phone' : 'desk'}.json`, JSON.stringify(r.frames));
    check(walked > 15, `walked ${walked.toFixed(0)} tiles`);
    check(off.length > 60 && q(off, .95) < .35, `the ground keeps with the camera and the hero: ${q(off, .95).toFixed(2)} px off at the 95th percentile`);
    check(errors.length === 0, `zero console errors ${errors.join(' | ')}`);
  } catch (e) { check(false, e.message.split('\n')[0]); } finally { await ctx.close(); }
}
const queue = ['wasm', 'js'].filter(e => e.includes(process.env.ONLY ?? '')).flatMap(e => [false, true].filter(ph => !process.env.SIZE || ph === (process.env.SIZE === 'phone')).map(ph => [e, ph]));
await Promise.all([1, 2].map(async () => { for (let q; (q = queue.shift());) await play(...q); })); // two at once: more starve each other
await browser.close(); server.close();
process.exit(failed ? 1 : 0);
