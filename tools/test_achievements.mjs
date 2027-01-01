// Session 115: the Achievements and the Hero Sheet's Crit Overflow line, in headless Chromium: an old account's heroes are given what they have earned, the popup, the page from the drawer and from the pause menu, its chips, and
// that a second visit tells nothing twice. Run it from a directory with `playwright-core`: node <repo>/tools/test_achievements.mjs [folder, default docs/]. EDITION=js one edition, SHOTS=dir keeps screenshots.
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
// Crit Chance is the ninth stat: a signet of +150%, far past the cap.
const crit = Array.from({ length: 24 }, (_, i) => i === 8 ? 150 : 0).join(',');
const hero = (name, cls) => `v1\nname=${name}\nclass=${cls}\nlevel=50\ngold=123456\nnextItemId=100\ncampaign=true\nguide=true\nact3=true,COMPLETE,7,true,true,COMPLETE,7,true,true,COMPLETE,true\nheralds=RIFTS,VISIONS\n` +
  `chart=3;moss_vault,old_quarry\nitem=worn;9;RING;NORMAL;22;Gold Signet;${crit};;Gold Signet;0;0;0;\n`;
const store = { slots_migrated: '1', town_hints_seen: 'UNSPENT_PASSIVES,UNEQUIPPED_BAG_GEAR,AFFORDABLE_MERCHANT_SLOT,WHITE_GEAR_TRANSMUTE,FIRST_RIFT_READY',
  hero_slot_1: hero('Marmalade', 'PALADIN'), hero_slot_2: hero('Moldwin', 'WARLOCK'), hero_slot_3: hero('Bearium', 'TEDDY_GUARDIAN'), hero_slot_4: hero('Slink', 'WEASEL_SKIRMISHER') };
const SCREENS = { 1280: [{ width: 1280, height: 720 }, false], 360: [{ width: 360, height: 800 }, true], 640: [{ width: 640, height: 360 }, true] };
const PLAY = { 1280: [190, 358], 360: [80, 327], 640: [95, 163] };
let failed = 0;

async function play(edition, size) {
  const [viewport, touch] = SCREENS[size], label = `${edition} ${viewport.width}x${viewport.height}`;
  const check = (ok, what) => { if (!ok) failed++; console.log(`${ok ? 'PASS' : 'FAIL'} ${label}: ${what}`); };
  const ctx = await browser.newContext(touch ? { viewport, isMobile: true, hasTouch: true, deviceScaleFactor: 2 } : { viewport });
  try {
    await ctx.addInitScript(v => { if (!localStorage.getItem('froddom_hero')) localStorage.setItem('froddom_hero', v); }, JSON.stringify(store));
    const p = await ctx.newPage(), errors = [];
    p.on('console', m => m.type() === 'error' && errors.push(m.text())); p.on('pageerror', e => errors.push(e.message));
    const state = () => p.evaluate(() => froddom.state());
    const tap = async ([x, y], wait = 700) => { await (touch ? p.touchscreen.tap(x, y) : p.mouse.click(x, y)); await p.waitForTimeout(wait); };
    const press = async name => { const at = (await state()).spots[name]; if (!at) { check(false, `no button ${name}`); return; } await tap(at); };
    const shot = async name => { if (process.env.SHOTS) await p.screenshot({ path: path.join(process.env.SHOTS, `ach-${edition}-${size}-${name}.png`) }); };
    const start = async () => {
      await p.goto(`http://127.0.0.1:${server.address().port}/?edition=${edition}`);
      await p.waitForFunction(() => { try { return froddom.state().screen === 'TITLE'; } catch { return false; } }, null, { timeout: 60000 });
      await p.waitForTimeout(1500);
      if (size === 360) { const at = await p.evaluate(() => { const r = document.querySelector('#rotate button').getBoundingClientRect(); return r.width ? [r.x + r.width / 2, r.y + r.height / 2] : null; }); if (at) await tap(at); }
      for (let i = 0; i < 6 && (await state()).screen !== 'GAME'; i++) await tap(PLAY[size], 1200);
      check((await state()).screen === 'GAME', 'in the game');
    };
    await start();
    let s = await state();
    check(s.toasts.includes('Four Paths to the Sun'), `the popup: ${s.toasts.join(' / ')}`); await shot('popup');
    check(s.achievements.earned === 1 && s.achievements.progress.STAR_CARTOGRAPHER.join('/') === '2/68' && s.achievements.progress.FOUR_CROWNS.join('/') === '4/4', `given for old saves: ${s.achievements.unlocked}`);
    await p.keyboard.press('i'); await p.waitForTimeout(900); await shot('sheet');
    await press('achievements');
    s = await state(); check(s.achievements.open && s.modal === 'ACHIEVEMENTS', 'the page opens from the drawer'); await shot('page');
    for (const k of ['VISIONS', 'BESTIARY', 'UNTOUCHED', 'JUICED', 'MILESTONES']) {
      const at = (await state()).spots['kind' + k]; check(at && at[0] > 0 && at[0] < viewport.width, `the ${k} chip is on the screen`);
      await press('kind' + k); await shot(k.toLowerCase());
    }
    await p.keyboard.press('Escape'); await p.waitForTimeout(500);
    check((await state()).modal === 'DRAWER', 'closing it goes back to the drawer');
    await p.keyboard.press('Escape'); await p.waitForTimeout(400); await p.keyboard.press('Escape'); await p.waitForTimeout(700); await shot('pause');
    check((await state()).paused, 'paused'); await press('pauseAchievements');
    s = await state(); check(s.achievements.open && !s.paused, 'the page opens from the pause menu');
    await p.keyboard.press('Escape'); await p.waitForTimeout(500); check((await state()).modal === 'NONE', 'and closes to the game');
    const kept = JSON.parse(await p.evaluate(() => localStorage.getItem('froddom_hero'))).account_deeds ?? '';
    check(/unlocked=FOUR_CROWNS/.test(kept), 'kept beside the stash');
    await start(); await p.waitForTimeout(600); s = await state();
    check(!s.toasts.includes('Four Paths to the Sun') && s.achievements.earned === 1, 'told once an account, and still there');
    check(errors.length === 0, `zero console errors ${errors.join(' | ')}`);
  } catch (e) { check(false, e.message); } finally { await ctx.close(); }
}

const runs = (process.env.EDITION ?? 'wasm,js').split(',').flatMap(e => Object.keys(SCREENS).map(s => [e, Number(s)]));
await Promise.all([1, 2, 3].map(async () => { for (let r; (r = runs.shift());) await play(...r); }));
await browser.close(); server.close();
console.log(failed ? `${failed} FAILED` : 'all passed'); process.exit(failed ? 1 : 0);
