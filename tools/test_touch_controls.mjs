// Session 116: the touch controls in headless Chromium: on an upright phone nothing overlaps and the buttons keep to the right half; Move Controls drags, saves, resets and calls off, each way up for itself, and the moved
// stick and buttons still work. Run it from a directory with `playwright-core`: node <repo>/tools/test_touch_controls.mjs [folder, default docs/]. EDITION=js one edition, SHOTS=dir keeps screenshots.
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
const store = { slots_migrated: '1', town_hints_seen: 'UNSPENT_PASSIVES,UNEQUIPPED_BAG_GEAR,AFFORDABLE_MERCHANT_SLOT,WHITE_GEAR_TRANSMUTE,FIRST_RIFT_READY',
  hero_slot_1: 'v1\nname=Slink\nclass=WEASEL_SKIRMISHER\nlevel=5\ngold=100\nnextItemId=100\ncampaign=true\nguide=true\n' };
const UP = { width: 360, height: 800 }, SIDE = { width: 800, height: 360 }, BUTTONS = ['attack', 'skill1', 'skill2', 'dash', 'flask', 'portal'];
let failed = 0;

async function play(edition) {
  const check = (ok, what) => { if (!ok) failed++; console.log(`${ok ? 'PASS' : 'FAIL'} ${edition}: ${what}`); };
  const ctx = await browser.newContext({ viewport: UP, isMobile: true, hasTouch: true, deviceScaleFactor: 2 });
  try {
    await ctx.addInitScript(v => { if (!localStorage.getItem('froddom_hero')) localStorage.setItem('froddom_hero', v); }, JSON.stringify(store));
    const p = await ctx.newPage(), errors = [], cdp = await ctx.newCDPSession(p);
    p.on('console', m => m.type() === 'error' && errors.push(m.text())); p.on('pageerror', e => errors.push(e.message));
    const state = () => p.evaluate(() => froddom.state());
    const tap = async ([x, y], wait = 700) => { await p.touchscreen.tap(x, y); await p.waitForTimeout(wait); };
    const press = async name => { const at = (await state()).spots[name]; if (!at) return check(false, `no button ${name}`); await tap(at); };
    const shot = async name => { if (process.env.SHOTS) await p.screenshot({ path: path.join(process.env.SHOTS, `touch-${edition}-${name}.png`) }); };
    const touch = (type, x, y) => cdp.send('Input.dispatchTouchEvent', { type, touchPoints: type === 'touchEnd' ? [] : [{ x, y }] });
    const drag = async ([x, y], dx, dy, hold = 0) => {
      await touch('touchStart', x, y);
      for (let i = 1; i <= 10; i++) { await touch('touchMove', x + dx * i / 10, y + dy * i / 10); await p.waitForTimeout(25); }
      await p.waitForTimeout(hold); await touch('touchEnd'); await p.waitForTimeout(400);
    };
    const mid = b => [(b[0] + b[2]) / 2, (b[1] + b[3]) / 2];
    const boxes = async () => (await state()).touch.boxes;
    const clear = async (what, names) => {
      const b = await boxes(), { width, height } = p.viewportSize(), all = ['stick', ...names];
      for (const n of all) if (!b[n] || b[n][0] < 0 || b[n][1] < 0 || b[n][2] > width || b[n][3] > height) check(false, `${what}: ${n} off the screen ${b[n]}`);
      const over = all.flatMap((m, i) => all.slice(i + 1).filter(n => b[m] && b[n] && b[m][0] < b[n][2] && b[n][0] < b[m][2] && b[m][1] < b[n][3] && b[n][1] < b[m][3]).map(n => `${m}/${n}`));
      check(!over.length, `${what}: no overlap among ${all.length} ${over}`);
      return b;
    };
    const turn = async to => { await p.setViewportSize(to); await p.waitForTimeout(1500); };
    const pause = async () => { if (!(await state()).paused) { await p.keyboard.press('Escape'); await p.waitForTimeout(600); } };
    const near = (a, b) => a.every((v, i) => Math.abs(v - b[i]) < 1.5);

    await p.goto(`http://127.0.0.1:${server.address().port}/?edition=${edition}`);
    await p.waitForFunction(() => { try { return froddom.state().screen === 'TITLE'; } catch { return false; } }, null, { timeout: 60000 });
    await p.waitForTimeout(1500);
    const keep = await p.evaluate(() => { const r = document.querySelector('#rotate button').getBoundingClientRect(); return r.width ? [r.x + r.width / 2, r.y + r.height / 2] : null; }); if (keep) await tap(keep);
    for (let i = 0; i < 6 && (await state()).screen !== 'GAME'; i++) await tap([80, 327], 1200);
    check((await state()).screen === 'GAME', 'in the game');
    const town = BUTTONS.slice(0, 5); // no Portal in a town
    const first = await clear('upright', town); await shot('portrait-town');
    check(town.every(n => first[n][0] >= 180), 'the buttons keep to the right half'); check(first.flask[0] - first.stick[2] >= 20, `gap beside the stick: ${first.flask[0] - first.stick[2]}`);

    await pause(); await shot('pause'); await press('moveControls');
    check((await state()).touch.moving, 'Move Controls opens');
    await clear('the editor shows all six', BUTTONS); await shot('editor');
    await drag(mid(first.stick), 30, -90); await drag(mid(first.skill1), -20, -150); await shot('editor-moved');
    const moved = await boxes();
    check(near(moved.stick, [first.stick[0] + 30, first.stick[1] - 90, first.stick[2] + 30, first.stick[3] - 90]), `the stick is dragged: ${moved.stick}`);
    check(near(moved.attack, [first.attack[0] - 20, first.attack[1] - 150, first.attack[2] - 20, first.attack[3] - 150]), `the buttons are dragged together: ${moved.attack}`);
    await press('controlsSave');
    let s = await state(); check(!s.touch.moving && s.paused && s.touch.portrait === '30/-90/-20/-150' && s.touch.landscape === '0/0/0/0', `saved for portrait alone: ${s.touch.portrait} ${s.touch.landscape}`);
    await p.keyboard.press('Escape'); await p.waitForTimeout(500);
    const at = (await state()).hero; await drag(mid((await boxes()).stick), 45, 0, 700); s = await state();
    check(Math.hypot(s.hero.x - at.x, s.hero.y - at.y) > 0.5, 'the moved stick steers'); await shot('portrait-moved');
    await turn(SIDE);
    const side = await boxes(); await shot('landscape');
    check(near(side.attack, [710, 272, 794, 356]) && near(side.stick, [34, 216, 146, 328]), `landscape is where it always was: ${side.attack} ${side.stick}`);
    await pause(); await shot('pause-landscape'); await press('moveControls'); await shot('editor-landscape'); await drag(mid(side.attack), -40, -30); await press('controlsSave');
    s = await state(); check(s.touch.landscape === '0/0/-40/-30' && s.touch.portrait === '30/-90/-20/-150', `and saved apart: ${s.touch.landscape}`);
    await turn(UP); await press('moveControls'); await press('controlsReset'); await press('controlsCancel');
    s = await state(); check(s.touch.portrait === '30/-90/-20/-150' && s.paused, 'Cancel keeps what was saved');
    await press('moveControls'); await press('controlsReset'); await press('controlsSave');
    s = await state(); check(s.touch.portrait === '0/0/0/0' && s.touch.landscape === '0/0/-40/-30', 'Reset Default is for one way up');
    check(near((await boxes()).attack, first.attack), 'and the buttons are back');
    check(/padL:0\/0\/-40\/-30/.test(JSON.parse(await p.evaluate(() => localStorage.getItem('froddom_hero'))).settings), 'kept with the settings');
    // Out of the town's gate the Portal joins them.
    await p.keyboard.press('Escape'); await p.waitForTimeout(400);
    for (let i = 0; i < 12 && !(await boxes()).portal; i++) await drag([70, 690], 50, 0, 1500);
    if ((await boxes()).portal) { const b = await clear('out in the wilds, with the Portal', BUTTONS); check(b.portal[0] >= 180, 'the Portal keeps to the right half too'); } else check(false, 'never got out of the town');
    await p.waitForTimeout(6000); await shot('portrait'); // once the place's name has faded
    check(errors.length === 0, `zero console errors ${errors.join(' | ')}`);
  } catch (e) { check(false, e.message); } finally { await ctx.close(); }
}

await Promise.all((process.env.EDITION ?? 'wasm,js').split(',').map(play));
await browser.close(); server.close();
console.log(failed ? `${failed} FAILED` : 'all passed'); process.exit(failed ? 1 : 0);
