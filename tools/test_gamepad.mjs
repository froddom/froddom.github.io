// Session 109: the built web edition played with a gamepad alone, a make-believe DualSense behind `navigator.getGamepads()`: the title, walking, the HUD's badges, the pause menu, the drawer, the Passive Web's
// Jewel Socket, the jewels' comparison in the Pack and the stash, the Star Chart; then the hints of touch, mouse and keyboard again. At 1280 x 720 and 360 x 800, headless.
// Run it from a directory where `npm i playwright-core` has been done: node <repo>/tools/test_gamepad.mjs [folder, default docs/]
// Session 110: a second walk (ONLY=hints) answers the first town hints with the Cross and the Circle, and listens for the pad's first press opening the sound.
// EDITION=js one edition, SIZE=360 one screen, ONLY=play|hints one walk, SHOTS=dir keeps screenshots.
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
const z = n => Array(n).fill(0).join(), rune = (where, id, rarity, name, base, affixes, amp) => `item=${where};${id};CROWN_RUNE;${rarity};28;${name} Crown-Rune;${base};${affixes};${name} Crown-Rune;0;79;${amp}\n`;
const hero = `v1\nname=Tester\nclass=PALADIN\nlevel=50\npassives=h2,h4,h8,lc1,lc2,lk1,mc2,mk1,v1,v2,v4,v7\ngold=5000\nnextItemId=300\ncampaign=true\nguide=true\nstory=255,true,0\nrift=15,3,4,1-4,
act2=true,true,COMPLETE,3,COMPLETE,3,true,NOT_STARTED,0,COMPLETE,0,true,false,false,NOT_STARTED,0\nact3=true,COMPLETE,7,true,true,COMPLETE,7,true,true,COMPLETE,true
act4=true,COMPLETE,true,true,COMPLETE,true,true,COMPLETE,true\nresume=OAKHAVEN\nheralds=RIFTS,VISIONS\n`
  + rune('socket:jm', 201, 'RARE', 'Crimson Valor', `38,0,0,0,8,${z(19)}`, 'LIFE_ON_HIT:3,ATTACK_SPEED:8,MAX_HP:37', 20) + rune('socket:jl', 202, 'MAGIC', 'Crimson Valor', `38,0,0,0,8,${z(19)}`, 'FLAT_DAMAGE:11', 20)
  + rune('bag', 203, 'RARE', 'Emerald Gale', `0,0,0,0,0,0,4,0,4,${z(15)}`, 'LIFE_ON_HIT:4,ATTACK_SPEED:5,CRIT_CHANCE:5', 23) + rune('stash:1', 204, 'RARE', 'Sapphire Lantern', `0,38,${z(20)},3,0`, 'CRIT_CHANCE:4,MAX_HP:44,ARMOUR:23', 20);
const chest = 'stash1\n' + rune('stash', 205, 'RARE', 'Amethyst Void-Heart', `0,0,0,0,0,11,0,3,${z(16)}`, 'CRIT_CHANCE:5,FLAT_DAMAGE:8,MAX_MANA:22', 23);
const HINTS = 'UNSPENT_PASSIVES,UNEQUIPPED_BAG_GEAR,AFFORDABLE_MERCHANT_SLOT,WHITE_GEAR_TRANSMUTE,FIRST_RIFT_READY';
const B = { cross: 0, circle: 1, square: 2, triangle: 3, l1: 4, r1: 5, l2: 6, r2: 7, create: 8, options: 9, l3: 10, r3: 11, up: 12, down: 13, left: 14, right: 15, touchpad: 17 };
// The first item of the bag and of the chest, and the web's Martial Socket.
const AT = { '1280x720': { play: [190, 358], bag: [352, 168], socket: [695, 622], chest: [67, 238] }, '360x800': { play: [80, 327], bag: [40, 226], socket: [256, 471], chest: [44, 165] } };
let failed = 0;
// Session 110: nothing learnt and boots in the bag, so that the first two hints fit.
const untaught = hero.replace(/passives=.*\n/, '').replace(/item=.*\n/g, '') + `item=bag;51;BOOTS;RARE;1;Moss Boots;${z(24)};;Old Boots;0;20\n`;
async function play(edition, size, walkName) {
  const [width, height] = size.split('x').map(Number), touch = width < 1000, hinted = walkName === 'hints', label = `${hinted ? 'hints ' : ''}${edition} ${size}`, at = AT[size];
  const check = (ok, what) => { if (!ok) failed++; console.log(`${ok ? 'PASS' : 'FAIL'} ${label}: ${what}`); };
  const ctx = await browser.newContext(touch ? { viewport: { width, height }, isMobile: true, hasTouch: true, deviceScaleFactor: 2 } : { viewport: { width, height } });
  try {
    await ctx.addInitScript(v => {
      if (!localStorage.getItem('froddom_hero')) localStorage.setItem('froddom_hero', v);
      const pad = window.testPad = { id: 'DualSense Wireless Controller (Vendor: 054c Product: 0ce6)', index: 0, connected: true, mapping: 'standard', axes: [0, 0, 0, 0], buttons: Array.from({ length: 18 }, () => ({ pressed: false, value: 0 })) };
      navigator.getGamepads = () => [window.testPadIn ? pad : null, null, null, null];
    }, JSON.stringify({ slots_migrated: '1', ...(!hinted && { town_hints_seen: HINTS }), hero_slot_1: hinted ? untaught : hero, shared_stash: chest }));
    const p = await ctx.newPage(), errors = [];
    p.on('console', m => m.type() === 'error' && errors.push(m.text())); p.on('pageerror', e => errors.push(e.message));
    const state = () => p.evaluate(() => froddom.state());
    const shot = async what => { if (process.env.SHOTS) await p.screenshot({ path: path.join(process.env.SHOTS, `${label.replace(/ /g, '_')}_${what}.png`) }); };
    const hold = (name, on) => p.evaluate(([i, on]) => { testPad.buttons[i] = { pressed: on, value: on ? 1 : 0 }; }, [B[name], on]);
    const stick = (...axes) => p.evaluate(a => { testPad.axes = [...a, 0, 0, 0, 0].slice(0, 4); }, axes);
    /** Pressed for three of the page's own frames: four browsers side by side can take longer over one than a quick thumb does. */
    const tap = async (name, wait = 90) => {
      await p.evaluate(async i => {
        const frames = async n => { while (n--) await new Promise(requestAnimationFrame); };
        testPad.buttons[i] = { pressed: true, value: 1 }; await frames(3); testPad.buttons[i] = { pressed: false, value: 0 }; await frames(2);
      }, B[name]);
      await p.waitForTimeout(wait);
    };
    /** Walks the mark on to the point ([x], [y]) with the D-pad. */
    const mark = async (x, y) => {
      const on = m => m && x >= m[0] - 2 && x <= m[0] + m[2] + 2 && y >= m[1] - 2 && y <= m[1] + m[3] + 2;
      let last = '', stuck = 0;
      for (let i = 0; i < 45; i++) {
        const m = (await state()).padMark; if (on(m)) return true; if (!m) { await tap('down'); continue; }
        const dx = x - Math.max(m[0], Math.min(x, m[0] + m[2])), dy = y - Math.max(m[1], Math.min(y, m[1] + m[3]));
        stuck = String(m) === last ? stuck + 1 : 0; last = String(m);
        const wide = Math.abs(dx) > Math.abs(dy) !== (stuck % 2 === 1);
        await tap(wide ? (dx > 0 ? 'right' : 'left') : (dy > 0 ? 'down' : 'up'), 60);
      }
      return false;
    };
    const spot = async (name, wait = 350) => { const s = (await state()).spots[name]; if (!s) return false; const ok = await mark(...s); if (ok) await tap('cross', wait); return ok; };

    await p.goto(`http://127.0.0.1:${server.address().port}/?edition=${edition}`);
    await p.waitForFunction(() => { try { return froddom.state().screen === 'TITLE'; } catch { return false; } }, null, { timeout: 60000 }); await p.waitForTimeout(1500);
    const turn = await p.evaluate(() => { const r = document.querySelector('#rotate button').getBoundingClientRect(); return r.width ? [r.x + r.width / 2, r.y + r.height / 2] : null; });
    if (turn) await p.touchscreen.tap(...turn);
    check((await state()).input === (touch ? 'TOUCH' : 'MOUSE') && !(await state()).padMark, 'no pad yet'); if (!turn) check((await state()).audio.context === 'none', 'and no sound');
    await p.evaluate(() => { window.testPadIn = true; window.dispatchEvent(new Event('gamepadconnected')); });
    for (let i = 0; i < 8 && (await state()).input !== 'GAMEPAD'; i++) await tap('down', 300);
    await p.waitForTimeout(400); await shot('title');
    check((await state()).input === 'GAMEPAD' && await mark(...at.play), 'the D-pad reaches Play on the title'); check((await state()).audio.context === 'running', `the pad's press opens the sound: ${(await state()).audio.context}`);
    await tap('cross', 2500); let s = await state(); check(s.screen === 'GAME', 'the Cross plays the hero');

    if (hinted) {
      const shown = async () => { for (let i = 0; i < 25; i++) { const h = (await state()).hint.shown; if (h) return h; await p.waitForTimeout(200); } return null; };
      const store = () => p.evaluate(() => JSON.parse(localStorage.getItem('froddom_hero')).town_hints_seen ?? '');
      check(await shown() === 'UNSPENT_PASSIVES', 'the first hint'); await p.waitForTimeout(2500); await shot('hint'); const at = (await state()).hero;
      await tap('circle', 400); s = await state(); check(s.hint.shown === null && s.modal === 'NONE' && Math.hypot(s.hero.x - at.x, s.hero.y - at.y) < .01 && await store() === 'UNSPENT_PASSIVES', 'the Circle is Got It, and no dash');
      check(await shown() === 'UNEQUIPPED_BAG_GEAR', 'the second'); await tap('cross', 600); s = await state(); check(s.modal === 'DRAWER' && s.drawer === 'GEAR' && (await store()).includes('UNEQUIPPED_BAG_GEAR'), 'the Cross opens the Bag'); await shot('hint_followed');
      await tap('circle', 400); check((await state()).modal === 'NONE', 'the Circle closes it');
      check(errors.length === 0, `zero console errors ${errors.join(' | ')}`); return;
    }

    // Walking: the deadzone, a slight push, a full one and the D-pad.
    const walk = async (go, stop, ms = 500) => { const a = (await state()).hero; await go(); await p.waitForTimeout(ms); await stop(); await p.waitForTimeout(80); const b = (await state()).hero; return [b.x - a.x, b.y - a.y]; };
    /** Tiles a frame of the game's, over a short way: the campfire's square is small. */
    const pace = async y => { await stick(0, y); await p.waitForTimeout(80); const a = await state(); await p.waitForFunction(t => froddom.state().tick >= t, a.tick + 10); const b = await state(); await stick(0, 0); await p.waitForTimeout(80); return (b.hero.y - a.hero.y) / (b.tick - a.tick); };
    const push = (...v) => walk(() => stick(...v), () => stick(0, 0));
    check(Math.hypot(...await push(0.15, 0.05)) === 0, 'nothing moves inside the deadzone');
    const slow = await pace(0.5), full = await pace(1), pad = await walk(async () => { const t = (await state()).tick; await hold('up', true); await p.waitForFunction(t => froddom.state().tick >= t, t + 20); }, () => hold('up', false), 0);
    check(slow > 0.005 && full > slow * 1.3, `a slight push is slower: ${slow.toFixed(3)} and ${full.toFixed(3)} tiles a frame`); check(pad[1] < -0.3, `the D-pad walks: ${pad[1].toFixed(2)}`);
    await shot('hud');
    await stick(0, 1); await p.waitForTimeout(90); await stick(0, 0); await p.waitForTimeout(90); const dash = await walk(() => tap('circle', 0), () => {}); check(Math.hypot(...dash) > 0.8, `the Circle dashes: ${Math.hypot(...dash).toFixed(2)}`);
    // Session 111: the map's three states, by R3 and by Create, and the Circle out of the big one.
    const view = async () => (await state()).map.view; check(await view() === 'CORNER', 'the minimap is in its corner'); await shot('map_corner');
    for (const b of ['r3', 'create']) for (const v of ['FULL', 'HIDDEN', 'CORNER']) { await tap(b, 250); check(await view() === v, `${b} turns the map to ${v}`); if (b === 'r3') await shot(`map_${v.toLowerCase()}`); }
    await tap('r3', 200); const still = (await state()).hero; await tap('circle', 400); s = await state(); check(s.map.view === 'CORNER' && !s.paused && Math.hypot(s.hero.x - still.x, s.hero.y - still.y) < 0.01, 'the Circle closes the big map, with no dash and no pause');
    // Sessions 111, 112: L3 is Hero & Bag too, whatever lies about, and so is the pause menu's button.
    await tap('l3', 600); s = await state(); check(s.modal === 'DRAWER' && s.drawer === 'GEAR', 'L3 opens Hero & Bag'); await tap('l3', 400); check((await state()).modal === 'NONE', 'and closes it');
    await tap('options', 500); check(await spot('pauseBag', 600), "the pause menu's Hero & Bag"); s = await state(); check(s.modal === 'DRAWER' && s.drawer === 'GEAR' && !s.paused, 'opens it'); await tap('circle', 400); s = await state(); check(s.modal === 'NONE' && !s.paused, 'and the game plays on');

    // The pause menu.
    await tap('options', 500); await shot('pause'); s = await state(); check(s.paused && s.padMark, 'Options pauses, with a mark on the menu');
    const vol = s.settings.volume; check(await mark(...s.spots.volume), 'the mark reaches the volume'); await tap('left', 200); check((await state()).settings.volume === vol - 5, 'left turns it a notch down');
    await tap('options', 400); check(!(await state()).paused, 'Options again plays on');
    await tap('options', 400); await tap('circle', 400); check(!(await state()).paused, 'and so does the Circle');

    // Hero & Bag: the jewels' comparison.
    await tap('touchpad', 700); s = await state(); check(s.modal === 'DRAWER' && s.drawer === 'GEAR', 'the touchpad opens Hero & Bag');
    check(await mark(...at.bag), 'the mark reaches the bag'); await tap('cross', 500); await shot('pack'); s = await state(); check(!!s.spots.swapRune && !!s.spots.socketNext, 'the Cross picks the jewel');
    check(await spot('socketNext'), 'the next socket'); await shot('pack_next'); check(await spot('socketBefore'), 'and back');
    check(await spot('swapRune'), 'Swap into Socket'); s = await state(); check(s.runes.set.jl === 'Emerald Gale Crown-Rune', `the jewel is set: ${JSON.stringify(s.runes.set)}`);
    await spot('swapRune'); check((await state()).runes.set.jl === 'Crimson Valor Crown-Rune', 'and out again');

    // The Passive Web by R1, its socket, its panel by the right stick.
    await tap('r1', 900); check((await state()).drawer === 'PASSIVES', 'R1 turns to the Passive Web');
    check(await mark(...at.socket), 'the mark reaches the Martial Socket'); await tap('cross', 500); await shot('socket'); s = await state(); check(!!s.spots.socketReach, 'the Cross shows what is in it');
    await stick(0, 0, 0, 1); await p.waitForTimeout(500); await stick(0, 0, 0, 0); await p.waitForTimeout(150); await shot('socket_scrolled'); const y = (await state()).spots.socketCompare?.[1]; check(y === undefined || y < s.spots.socketCompare?.[1] || !s.spots.socketCompare, 'the right stick scrolls the panel');
    for (const t of ['QUEST', 'CHRONICLE', 'BESTIARY', 'GEAR']) { await tap('r1', 350); check((await state()).drawer === t, `R1 to ${t}`); if (t === 'BESTIARY') { for (let i = 0; i < 14; i++) await tap('down', 40); await shot('bestiary'); } }
    await tap('l1', 350); check((await state()).drawer === 'BESTIARY', 'L1 back'); await tap('circle', 400); check((await state()).modal === 'NONE', 'the Circle closes the drawer');

    // To the stash with the stick, steering by what is on screen.
    const go = async (kind, modal) => {
      for (let i = 0, last, side = 1; i < 60 && (await state()).modal !== modal; i++) {
        const s = await state(), to = s.npcs.find(n => n.kind === kind)?.screen, me = s.hero.screen; if (!to) break;
        let dx = to[0] - me[0], dy = to[1] - me[1]; const far = Math.hypot(dx, dy) || 1; dx /= far; dy /= far;
        if (last && Math.hypot(s.hero.x - last.x, s.hero.y - last.y) < .12) { await stick(-dy * side, dx * side); await p.waitForTimeout(650); if (i % 3 === 2) side = -side; last = null; } else last = s.hero;
        if (far < 1.6 * s.unit) { await stick(0, 0); await tap('cross', 500); if ((await state()).modal === modal) break; if ((await state()).modal !== 'NONE') await tap('circle', 400); last = null; }
        await stick(dx, dy); await p.waitForTimeout(260);
      }
      await stick(0, 0); return (await state()).modal === modal;
    };
    await stick(0, 1); await p.waitForTimeout(700); await stick(1, 0); await p.waitForTimeout(500);
    check(await go('STASH', 'STASH'), 'the Cross opens the stash'); await p.waitForTimeout(400);
    check(await mark(...at.chest), 'the mark reaches the chest'); await tap('cross', 500); await shot('stash'); check(await spot('swapRune'), 'Swap into Socket from the chest'); await shot('stash_swapped');
    s = await state(); check(s.runes.set.jl === 'Sapphire Lantern Crown-Rune', `the chest's jewel is set: ${JSON.stringify(s.runes.set)}`); await tap('circle', 400);

    // The other three stations: the Cross opens them, the mark goes about in them (and never off the screen), the Circle closes them.
    for (const [kind, modal] of [['QUARTERMASTER', 'MERCHANT'], ['BLACKSMITH', 'BLACKSMITH'], ['ASTROLABE', 'STAR_CHART']]) {
      check(await go(kind, modal), `the Cross opens ${modal}`); await p.waitForTimeout(400);
      const seen = new Set(); let off = 0;
      for (const way of ['down', 'right', 'down', 'right', 'down', 'left', 'up', 'right', 'down', 'down']) {
        await tap(way, 60); const m = (await state()).padMark; if (!m) continue;
        seen.add(String(m)); if (m[0] + m[2] / 2 < 0 || m[0] + m[2] / 2 > width || m[1] + m[3] / 2 < 0 || m[1] + m[3] / 2 > height) off++;
      }
      check(seen.size >= 4 && !off, `the mark goes about in ${modal}: ${seen.size} places, ${off} off the screen`); await tap('cross', 400); await shot(modal.toLowerCase());
      for (let i = 0; i < 3 && (await state()).modal !== 'NONE'; i++) await tap('circle', 400);
      check((await state()).modal === 'NONE', `the Circle closes ${modal}`);
    }

    // The hints of whatever is used last.
    if (touch) await p.touchscreen.tap(180, 420); else { await p.mouse.move(500, 300); await p.mouse.move(560, 340); }
    await p.waitForTimeout(250); s = await state(); check(s.input === (touch ? 'TOUCH' : 'MOUSE') && !s.padMark, `${touch ? 'a touch' : 'the mouse'} brings its own hints back`); await shot('hud_back');
    await tap('l1', 200); check((await state()).input === 'GAMEPAD', 'the pad again'); await p.keyboard.press('m'); await p.waitForTimeout(200); check((await state()).input !== 'GAMEPAD', 'a key puts it down'); await p.keyboard.press('m');
    await p.evaluate(() => { testPad.axes = [0, 1, 0, 0]; }); await p.waitForTimeout(150); await p.evaluate(() => { window.testPadIn = false; }); await p.waitForTimeout(200);
    const a = (await state()).hero; await p.waitForTimeout(300); const b = (await state()).hero; check(a.x === b.x && a.y === b.y, 'a pad unplugged mid-step lets the hero stand');
    check(errors.length === 0, `zero console errors ${errors.join(' | ')}`);
  } catch (e) { check(false, e.message.split('\n')[0]); } finally { await ctx.close(); }
}
const runs = (process.env.EDITION ?? 'wasm,js').split(',').flatMap(e => Object.keys(AT).filter(s => s.startsWith(process.env.SIZE ?? '')).flatMap(s => ['play', 'hints'].filter(w => w === (process.env.ONLY ?? w)).map(w => [e, s, w])));
await Promise.all(runs.map(r => play(...r)));
await browser.close(); server.close();
console.log(failed ? `${failed} checks failed` : 'All checks passed');
process.exit(failed ? 1 : 0);
