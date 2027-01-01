// Session 104: the two paged guides, the Screen Orientation choice and the Crown-Runes' comparison and swap (Pack, stash, Passive Web) in the built web edition, at 1280 x 720, 800 x 360 and 360 x 800, headless.
// Run it from a directory where `npm i playwright-core` has been done: node <repo>/tools/test_guides.mjs [folder, default docs/]
// EDITION=js one edition, SIZE=360 one screen, ONLY=hints|campaign|endgame|turn|runes|jewel|builds|crown|alt one walk, SHOTS=dir keeps screenshots.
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
const young = 'v1\nname=Sprig\nclass=PALADIN\nlevel=3\ngold=50\nnextItemId=100\nresume=OAKHAVEN\n';
const old = `v1\nname=Tester\nclass=PALADIN\nlevel=50\ngold=5000\nnextItemId=100\ncampaign=true\nstory=255,true,0\nrift=15,3,4,1-4,
act2=true,true,COMPLETE,3,COMPLETE,3,true,NOT_STARTED,0,COMPLETE,0,true,false,false,NOT_STARTED,0\nact3=true,COMPLETE,7,true,true,COMPLETE,7,true,true,COMPLETE,true
act4=true,COMPLETE,true,true,COMPLETE,true,true,COMPLETE,true\nresume=OAKHAVEN\nheralds=RIFTS,VISIONS\n`;
const z = n => Array(n).fill(0).join(), rune = (where, id, rarity, name, base, affixes, amp) => `item=${where};${id};CROWN_RUNE;${rarity};28;${name} Crown-Rune;${base};${affixes};${name} Crown-Rune;0;79;${amp}\n`;
const jeweller = old.replace('level=50\n', 'level=50\npassives=h2,h4,h8,lc1,lc2,lk1,mc2,mk1,v1,v2,v4,v7\n')
  + rune('socket:jm', 201, 'RARE', 'Crimson Valor', `38,0,0,0,8,${z(19)}`, 'LIFE_ON_HIT:3,ATTACK_SPEED:8,MAX_HP:37', 20) + rune('socket:jl', 202, 'MAGIC', 'Crimson Valor', `38,0,0,0,8,${z(19)}`, 'FLAT_DAMAGE:11', 20)
  + rune('bag', 203, 'RARE', 'Emerald Gale', `0,0,0,0,0,0,4,0,4,${z(15)}`, 'LIFE_ON_HIT:4,ATTACK_SPEED:5,CRIT_CHANCE:5', 23) + rune('stash:1', 204, 'RARE', 'Sapphire Lantern', `0,38,${z(20)},3,0`, 'CRIT_CHANCE:4,MAX_HP:44,ARMOUR:23', 20);
const chest = 'stash1\n' + rune('stash', 205, 'RARE', 'Amethyst Void-Heart', `0,0,0,0,0,11,0,3,${z(16)}`, 'CRIT_CHANCE:5,FLAT_DAMAGE:8,MAX_MANA:22', 23);
// Session 107: the town hints in their order. Only the `hints` walk starts without having seen them.
const HINTS = ['UNSPENT_PASSIVES', 'UNEQUIPPED_BAG_GEAR', 'AFFORDABLE_MERCHANT_SLOT', 'WHITE_GEAR_TRANSMUTE', 'FIRST_RIFT_READY'];
let failed = 0;
// The first save slot, by screen. Every other button is found by its name in `state().spots`.
const SLOT = { '1280x720': [190, 358], '800x360': [118, 170], '360x800': [80, 327] };
const SLOT2 = { '1280x720': [640, 358], '360x800': [265, 327], '800x360': [400, 170] };
async function play(edition, size, name, hero, steps, hero2, shared = chest) {
  const [width, height] = size.split('x').map(Number), touch = width < 1000, label = `${name} ${edition} ${size}`;
  const check = (ok, what) => { if (!ok) failed++; console.log(`${ok ? 'PASS' : 'FAIL'} ${label}: ${what}`); };
  const ctx = await browser.newContext(touch ? { viewport: { width, height }, isMobile: true, hasTouch: true, deviceScaleFactor: 2 } : { viewport: { width, height } });
  try {
    await ctx.addInitScript(v => { if (!localStorage.getItem('froddom_hero')) localStorage.setItem('froddom_hero', v); }, JSON.stringify({ slots_migrated: '1', ...(!name.startsWith('hints') && { town_hints_seen: HINTS.join() }), hero_slot_1: hero, ...(hero2 && { hero_slot_2: hero2 }), shared_stash: shared }));
    const p = await ctx.newPage(), errors = [];
    p.on('console', m => m.type() === 'error' && errors.push(m.text())); p.on('pageerror', e => errors.push(e.message));
    const g = {
      p, check, size, state: () => p.evaluate(() => froddom.state()),
      tap: async (x, y, wait = 600) => { await (touch ? p.touchscreen.tap(x, y) : p.mouse.click(x, y)); await p.waitForTimeout(wait); },
      /** Taps the button called [name], the page's frame allowed for; false if it isn't in sight. */
      press: async (name, wait = 500) => {
        const at = (await g.state()).spots[name]; if (!at) return false;
        const [x, y] = await frame(p); await g.tap(x + at[0], y + at[1], wait); return true;
      },
      shot: async what => { if (process.env.SHOTS) await p.screenshot({ path: path.join(process.env.SHOTS, `${label.replace(/ /g, '_')}_${what}.png`) }); },
      load: async (framed, slot = SLOT[size]) => {
        await p.goto(`http://127.0.0.1:${server.address().port}/?edition=${edition}`);
        await p.waitForFunction(() => { try { return froddom.state().screen === 'TITLE'; } catch { return false; } }, null, { timeout: 60000 }); await p.waitForTimeout(1500); if (framed) await g.shot('title');
        const r = await p.evaluate(() => { const r = document.querySelector('#rotate button').getBoundingClientRect(); return r.width ? [r.x + r.width / 2, r.y + r.height / 2] : null; });
        if (r) await g.tap(...r);
        for (let i = 0; i < 6 && (await g.state()).screen !== 'GAME'; i++) { const r = await frame(p); await g.tap(...(framed && r[2] < 500 && width > 1000 ? [r[0] + 83, 287] : slot), 2500); };
        check((await g.state()).screen === 'GAME', 'in the game');
      },
    };
    await g.load(); await steps(g);
    check(errors.length === 0, `zero console errors ${errors.join(' | ')}`);
  } catch (e) { check(false, e.message.split('\n')[0]); } finally { await ctx.close(); }
}

/** Every page of the open guide, forward, one back and on to the end. */
const read = async ({ p, state, press, shot, check }, pages, name) => {
  await p.waitForTimeout(2500); // the pictures
  const page = async () => (await state()).page[0];
  await press('guideNext'); check(await page() === 2, 'Next turns the page');
  await press('guideBack'); check(await page() === 1, 'Back turns it back');
  for (let i = 1; i <= pages; i++) {
    const s = await state(); await shot(`${name}${i}`);
    check(s.page.join() === `${i},${pages}` && s.guideOverflow === 0, `page ${s.page.join(' of ')} fits${s.guideOverflow ? `, but for ${s.guideOverflow} px` : ''}`);
    await press('guideNext');
  }
};
const campaign = async g => {
  const { p, state, check } = g;
  await p.waitForTimeout(600); check((await state()).campaign.open && !(await state()).campaign.seen, 'a new hero is shown the guide');
  const tick = (await state()).hero; await read(g, 4, 'campaign');
  let s = await state(); check(!s.campaign.open && s.campaign.seen && s.modal === 'NONE' && !s.paused && s.hero.x === tick.x, 'Got It closes it, and the hero has seen it');
  await p.waitForTimeout(800);
  // Again in the same browser: the save remembers.
  await g.load(); await p.waitForTimeout(800); s = await state(); check(!s.campaign.open && s.campaign.seen, 'it does not come back');
};
/** Round the waystone and to the townsperson or station of [kind], until [modal] is up. */
const walkTo = async ({ p, state, size }, kind, modal) => {
  const [w, h] = size.split('x').map(Number);
  for (const k of ['ArrowDown', 'ArrowRight']) await p.keyboard.down(k); await p.waitForTimeout(900); for (const k of ['ArrowDown', 'ArrowRight']) await p.keyboard.up(k);
  for (let i = 0, last, side = 1; i < 18 && (await state()).modal !== modal; i++) {
    const s = await state(), to = s.npcs.find(n => n.kind === kind).screen, at = s.hero.screen, dx = to[0] - at[0], dy = to[1] - at[1], far = Math.hypot(dx, dy);
    if (last && Math.hypot(s.hero.x - last.x, s.hero.y - last.y) < .1) { await p.mouse.click(at[0] - side * dy / far * 3 * s.unit, at[1] + side * dx / far * 3 * s.unit); side = -side; last = null; await p.waitForTimeout(900); continue; }
    const part = Math.min(1, (dx < 0 ? at[0] - 12 : w - 12 - at[0]) / Math.max(Math.abs(dx), 1), (dy < 0 ? at[1] - 12 : h - 90 - at[1]) / Math.max(Math.abs(dy), 1));
    last = s.hero; await p.mouse.click(at[0] + dx * part, at[1] + dy * part); await p.waitForTimeout(1200);
  }
};
const endgame = async g => {
  const { state, check } = g;
  await walkTo(g, 'RIFT_STONE', 'RIFT');
  check((await state()).guide.open, 'the endgame guide opens by itself'); await read(g, 3, 'endgame');
  const s = await state(); check(!s.guide.open && s.modal === 'RIFT', 'Got It leaves the Rift Stone open');
};
const turn = async g => {
  const { p, state, check, shot, press, size } = g, [w, h] = size.split('x').map(Number), wide = w > 1000;
  const is = (r, x, y, wd, ht) => [r[0] - x, r[1] - y, r[2] - wd, r[3] - ht].every(d => Math.abs(d) < 2);
  await p.keyboard.press('Escape'); await p.waitForTimeout(700); check((await state()).paused, 'paused'); await shot('pause');
  for (const [want, name] of [['PORTRAIT', 'portrait'], ['LANDSCAPE', 'landscape'], ['PORTRAIT', 'portrait again'], ['AUTO', 'auto'], ['PORTRAIT', 'portrait, to stay']]) {
    await press('turn' + want, 1200); const r = await frame(p), tall = wide && want === 'PORTRAIT', f = Math.round(h * 9 / 16);
    check((await state()).settings.orientation === want && (tall ? is(r, (w - f) / 2, 0, f, h) : is(r, 0, 0, w, h)), `${name}: the game's frame is ${r}`);
    if (name === 'portrait') await shot('portrait');
  }
  await press('playerGuide'); check((await state()).campaign.open, 'the pause menu opens the Player Guide'); await p.waitForTimeout(1500); await shot('guide');
  await press('guideSkip'); check(!(await state()).campaign.open && (await state()).paused, 'Skip goes back to the menu');
  await p.waitForTimeout(500); await g.load(true); await p.waitForTimeout(500); check((await state()).settings.orientation === 'PORTRAIT' && (!wide || (await frame(p))[2] < 500), 'kept after a reload');
};
const FIRST = { '1280x720': { chest: [67, 238], drawer: [352, 168], socket: [695, 622], pane: [1086, 500] }, '360x800': { chest: [44, 165], drawer: [40, 226], socket: [256, 471], pane: [180, 700] } };
const runes = async g => {
  const { p, state, check, shot, press, tap, size } = g, at = FIRST[size], names = s => [...Object.values(s.runes.set), ...s.runes.loose.map(l => l[1])].sort().join();
  if (!at) return;
  const all = names(await state()); check((await state()).runes.loose.map(l => l[0]).join() === 'Bag,Tab 1,Shared', 'three loose runes');
  await p.keyboard.press('i'); await p.waitForTimeout(900); await tap(...at.drawer); await shot('pack');
  await press('socketNext'); await shot('pack_next'); await press('socketBefore');
  await press('swapRune'); let s = await state();
  check(s.runes.set.jl === 'Emerald Gale Crown-Rune' && s.runes.loose[0].join() === 'Bag,Crimson Valor Crown-Rune' && names(s) === all, `the bag's rune for the weakest set: ${JSON.stringify(s.runes.set)}`);
  await shot('pack_swapped');
  await press('swapRune'); s = await state(); check(s.runes.set.jl === 'Crimson Valor Crown-Rune' && s.runes.loose[0][1] === 'Emerald Gale Crown-Rune', 'a second tap undoes it');
  // From the Passive Web, one tap a rune, wherever it lies.
  await p.keyboard.press('k'); await p.waitForTimeout(900); await tap(...at.socket); await shot('socket');
  const seek = async name => { for (let i = 0; i < 12 && !(await state()).spots[name]; i++) { await p.mouse.move(...at.pane); await p.mouse.wheel(0, 60); await p.waitForTimeout(150); } return !!(await state()).spots[name]; };
  check(await seek('equip203Bag'), 'the picker lists the bag');
  check(await seek('equip205Shared'), 'and the stash');
  await shot('socket_stash'); await press('equip205Shared'); s = await state();
  check(s.runes.set.jm === 'Amethyst Void-Heart Crown-Rune' && s.runes.loose.some(l => l.join() === 'Shared,Crimson Valor Crown-Rune') && names(s) === all, `the Shared tab's rune for the Martial Socket's: ${JSON.stringify(s.runes.loose)}`);
  await p.keyboard.press('Escape'); await p.waitForTimeout(500);
  await walkTo(g, 'STASH', 'STASH'); check((await state()).modal === 'STASH', 'at the stash'); await p.waitForTimeout(500);
  await tap(...at.chest); await shot('stash'); await press('swapRune'); s = await state();
  check(s.runes.set.jl === 'Sapphire Lantern Crown-Rune' && s.runes.loose.some(l => l.join() === 'Tab 1,Crimson Valor Crown-Rune') && names(s) === all, `the chest's rune for the weakest set: ${JSON.stringify(s.runes.loose)}`);
  await shot('stash_swapped');
  const was = JSON.stringify((await state()).runes); await p.waitForTimeout(400); await g.load(); check(JSON.stringify((await state()).runes) === was, 'all of it as it was after a reload');
};
// Session 106: the socket's panel from the top: the set rune's lore, the comparison's title, then the loose runes, or the line that there are none.
const jewel = loose => async g => {
  const { p, state, check, shot, tap, size } = g, at = FIRST[size]; if (!at) return;
  await p.keyboard.press('k'); await p.waitForTimeout(900); await tap(...at.socket);
  // Where each part stands in the panel: its place in sight and how far the panel was scrolled to see it.
  const seen = {}; let last = null, moved = 0;
  for (let i = 0; i < 14; i++) {
    const spots = (await state()).spots; if (i === 0) await shot('top');
    if (last) { const both = Object.keys(spots).find(k => /^(socket(Lore|Compare|None)|equip)/.test(k) && last[k]); if (both) moved += last[both][1] - spots[both][1]; }
    for (const k in spots) if (/^(socket(Lore|Compare|None)|equip)/.test(k)) seen[k] ??= spots[k][1] + moved;
    last = spots; await p.mouse.move(...at.pane); await p.mouse.wheel(0, 40); await p.waitForTimeout(200);
  }
  await shot('foot');
  const order = Object.keys(seen).sort((a, b) => seen[a] - seen[b]).join();
  check(order === (loose ? 'socketLore,socketCompare,equip203Bag,equip204Tab 1,equip205Shared' : 'socketLore,socketCompare,socketNone'), `the panel reads ${order}`);
};
// The Paladin of the complaint: Falcon's Eye at 3/3, and Deadeye Hawk next, which joins it past the Mastery between them.
const barnaby = old.replace('name=Tester', 'name=Barnaby').replace('level=50\n', 'level=20\npassives=v1,v3,v4,v8,pc1\nranks=pc1:3\n');
const builds = async ({ p, state, check, shot, press }) => {
  await p.keyboard.press('k'); await p.waitForTimeout(900); await press('builds'); await press('build_cat_hawk'); await shot('next');
  let w = (await state()).web; check(w.guide === 'cat_hawk' && w.next === 'pk1', `after Falcon's Eye 3/3, next is ${w.next}`);
  const took = []; while ((w = (await state()).web).unspent > 0 && took.length < 20) { took.push(w.next); await press('takeNext', 250); if (!(await state()).web.nodes.includes(w.next)) break; }
  w = (await state()).web; check(w.unspent === 0 && took[0] === 'pk1' && took.length === 12, `every point went where it said: ${took}`);
};
// Session 113: a class's Threefold Crown, found in its list, read to the foot and taken from the first point to the last: all three Jewel Sockets open.
const crown = (id, sockets = 3) => async ({ p, state, check, shot, press, size }) => {
  const touch = size !== '1280x720', cdp = touch && await p.context().newCDPSession(p);
  const scroll = async (x, y, by) => {
    if (!touch) { await p.mouse.move(x, y); await p.mouse.wheel(0, by); return p.waitForTimeout(500); }
    const at = dy => [{ x, y: y - dy }];
    await cdp.send('Input.dispatchTouchEvent', { type: 'touchStart', touchPoints: at(0) });
    for (let i = 1; i <= 8; i++) { await cdp.send('Input.dispatchTouchEvent', { type: 'touchMove', touchPoints: at(by * i / 8) }); await p.waitForTimeout(30); }
    await cdp.send('Input.dispatchTouchEvent', { type: 'touchEnd', touchPoints: [] }); await p.waitForTimeout(700);
  };
  const f = await frame(p), spots = async () => (await state()).spots;
  await p.keyboard.press('k'); await p.waitForTimeout(900); await press('builds'); await shot('list');
  for (let i = 0; i < 12 && !(await spots())[`build_${id}`]; i++) { const at = Object.entries(await spots()).filter(([n]) => n.startsWith('build_')).pop()[1]; await scroll(f[0] + at[0], f[1] + at[1], 60); }
  await shot('found'); check(await press(`build_${id}`), 'it is in the list');
  let w = (await state()).web; check(w.guide === id && w.unspent === 49, `its page opens with ${w.unspent} points to spend`); await shot('page');
  const take = (await spots()).takeNext; for (let i = 0; i < 12; i++) await scroll(f[0] + take[0], f[1] + take[1] - 45, 60); await shot('foot');
  for (let i = 0; i < 60 && (w = (await state()).web).unspent > 0; i++) await press('takeNext', 120);
  w = (await state()).web; check(w.unspent === 0 && w.next === null, `all its points are taken, ${w.unspent} left, next ${w.next}`);
  check(w.sockets.filter(s => s.open).length === sockets, `${w.sockets.filter(s => s.open).length} Jewel Sockets open, Keystones ${w.keystones.join(', ')}`); await shot('taken');
};
// Session 105: what one hero has seen, the account has: Sprig dismisses the guide, Tester (never shown it) isn't met by it, nor by the endgame's once Sprig's save says that was seen.
const alt = async g => {
  const { p, state, check, press, tap, size } = g, store = () => p.evaluate(() => JSON.parse(localStorage.getItem('froddom_hero')));
  await p.waitForTimeout(600); check((await state()).campaign.open, 'the first hero of a new account is shown the guide'); check((await store()).guides_seen === undefined, 'nothing is noted yet');
  await press('guideSkip'); await p.waitForTimeout(500); check((await store()).guides_seen === 'campaign', 'Skip is noted for the account');
  await g.load(false, SLOT2[size]); await p.waitForTimeout(1200); let s = await state();
  check(s.hero.level === 50 && !s.campaign.open && s.campaign.seen, 'the second hero is not'); await g.shot('second');
  await p.keyboard.press('Escape'); await p.waitForTimeout(600); await press('playerGuide'); check((await state()).campaign.open, 'the pause menu still opens it');
  await press('guideSkip'); await p.keyboard.press('Escape'); await p.waitForTimeout(500);
  await walkTo(g, 'RIFT_STONE', 'RIFT'); s = await state(); check(s.guide.open, "the endgame's has not been seen: it opens");
  await p.keyboard.press('Escape'); await p.waitForTimeout(600); check((await store()).guides_seen === 'campaign,endgame', 'and is noted');
};
// Session 107: a hero whom all five town hints fit is told them one at a time, in order; no other hero is, until they are reset.
const hints = async g => {
  const { p, state, check, shot, press, size } = g, store = () => p.evaluate(() => JSON.parse(localStorage.getItem('froddom_hero')).town_hints_seen ?? '');
  const shown = async () => { for (let i = 0; i < 25; i++) { const s = (await state()).hint.shown; if (s) return s; await p.waitForTimeout(200); } return null; };
  const places = ['DRAWER', 'DRAWER', 'MERCHANT', 'BLACKSMITH'];
  for (const [i, h] of HINTS.entries()) {
    const now = await shown(), at = (await state()).hero; check(now === h, `hint ${i + 1} is ${now}`); await p.waitForTimeout(i ? 100 : 2500); await shot(`hint${i + 1}`);
    if (!i) { const got = (await state()).spots.hintGotIt, f = await frame(p); await (size === '1280x720' ? p.mouse : p.touchscreen)[size === '1280x720' ? 'click' : 'tap'](f[0] + got[0], f[1] + got[1] - 26); await p.waitForTimeout(500); check(Math.hypot((await state()).hero.x - at.x, (await state()).hero.y - at.y) < .01 && (await state()).hint.shown === h, 'a touch beside its buttons does nothing'); }
    await press(places[i] ? 'hintAction' : 'hintGotIt');
    const s = await state(); check(s.modal === (places[i] ?? 'NONE') && s.hint.shown === null, `its button leads to ${s.modal}`); await p.waitForTimeout(300); await shot(`place${i + 1}`);
    if (places[i]) await p.keyboard.press('Escape');
  }
  check((await store()) === [...HINTS].sort().join(), 'all five are saved for the account');
  await g.load(); await p.waitForTimeout(3000); check((await state()).hint.shown === null, 'none comes back after a reload');
  await p.keyboard.press('Escape'); await p.waitForTimeout(500); await shot('pause'); await press('resetHints'); check((await store()) === '', 'the pause menu resets them'); await shot('reset');
  await p.keyboard.press('Escape'); check(await shown() === HINTS[0], 'and the first shows again'); await press('hintGotIt'); check(await shown() === HINTS[1], 'Got It, and the next one follows');
  await g.load(false, SLOT2[size]); check((await state()).hero.name !== 'Tester' && await shown() === HINTS[1], `another hero starts at the second too`);
};
const frame = p => p.evaluate(() => { const r = document.getElementById('froddom').getBoundingClientRect(); return [r.x, r.y, r.width, r.height].map(Math.round); });
const item = (where, id, slot, rarity, level, name, base, end = '') => `item=${where};${id};${slot};${rarity};${level};${name};${z(24)};;${base};0;${end ? 0 : 20}${end}\n`;
const untaught = old.replace('level=50\n', 'level=50\norbs=TRANSMUTATION:2\n').replace('campaign=true\n', 'campaign=true\nguide=true\n').replace('rift=15,3,4,1-4,', 'rift=15,0,4,,')
  + item('worn', 11, 'CHEST', 'NORMAL', 1, 'Quilted Gambeson', 'Quilted Gambeson') + item('bag', 12, 'RING', 'MAGIC', 4, 'Gold Signet', 'Gold Signet') + item('bag', 50, 'RIFT_CREST', 'NORMAL', 50, 'Rift Crest (Tier 15)', 'Rift Crest (Tier 15)', ';0;15:');
const walks = { hints: [untaught, hints, untaught.replace('name=Tester', 'name=Moss')],  campaign: [young, campaign], endgame: [old, endgame], turn: [old, turn], runes: [jeweller, runes], jewel: [jeweller, jewel(true)], jewelAlone: [jeweller.replace(/item=(bag|stash:1);.*\n/g, ''), jewel(false), null, 'stash1\n'], builds: [barnaby, builds],
  ...Object.fromEntries([['bear', 'TEDDY_GUARDIAN'], ['cat', 'PALADIN'], ['mole', 'WARLOCK'], ['weasel', 'WEASEL_SKIRMISHER']].map(([n, c]) => [`crown${n}`, [old.replace('class=PALADIN', `class=${c}`).replace('campaign=true\n', 'campaign=true\nguide=true\n'), crown(`${n}_threefold_crown`)]])), alt: [young, alt, old.replace('campaign=true\n', '')] };
const queue = (process.env.EDITION ?? 'wasm,js').split(',').flatMap(e => Object.keys(SLOT).filter(s => s.startsWith(process.env.SIZE ?? '')).flatMap(s => Object.keys(walks).filter(n => n.includes(process.env.ONLY ?? '')).map(n => [e, s, n, ...walks[n]])));
await Promise.all([1, 2].map(async () => { for (let q; (q = queue.shift());) await play(...q); }));
await browser.close(); server.close();
console.log(failed ? `${failed} checks failed` : 'All checks passed');
process.exit(failed ? 1 : 0);
