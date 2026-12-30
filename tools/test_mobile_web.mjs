// Session 72: the built web edition on an upright phone (360 x 800, real touch events) and on a desktop, in headless Chromium.
// Session 76: the Hero & Bag drawer and the tabbed stash too. Session 77: the Quartermaster and Garrick's forge. Session 81: the Bestiary. Session 82: the drawer's own tabs. Session 87: idling in town. Session 94: the Endgame Masteries and the Build Suggestions. Session 95: the towns of Acts III and IV, and the news of Rifts and Visions. ONLY=stash picks checks by name, EDITION=js one edition, SHOTS=dir keeps screenshots.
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
const hero = gold => `v1\nname=Tester\nclass=PALADIN\nlevel=50\ngold=${gold}\npassives=v1,v2,v3,v4,v5,v6,v7,v8,h1,h2,h3,h4\nnextItemId=100\ncampaign=true\nshards=600\nstory=255,true,0\nrift=15,3,4,1-4,
act2=true,true,COMPLETE,3,COMPLETE,3,true,NOT_STARTED,0,COMPLETE,0,true,false,false,NOT_STARTED,0\nact3=true,COMPLETE,7,true,true,COMPLETE,7,true,true,COMPLETE,true
act4=true,COMPLETE,true,true,COMPLETE,true,true,ACTIVE,false\nresume=OAKHAVEN\nheralds=RIFTS,VISIONS\nitem=bag;50;RIFT_CREST;NORMAL;50;Rift Crest (Tier 15);${zeros};;Rift Crest (Tier 15);0;0;0;15:\n`;
let failed = 0;

async function play(edition, phone, gold, name, steps, save = {}) {
  const label = `${name} ${edition} ${phone ? '360x800 touch' : '1280x720 mouse'}`;
  const check = (ok, what) => { if (!ok) failed++; console.log(`${ok ? 'PASS' : 'FAIL'} ${label}: ${what}`); };
  const ctx = await browser.newContext(phone ? { viewport: { width: 360, height: 800 }, isMobile: true, hasTouch: true, deviceScaleFactor: 2 } : { viewport: { width: 1280, height: 720 } });
  try {
    await ctx.addInitScript(v => { if (!localStorage.getItem('froddom_hero')) localStorage.setItem('froddom_hero', v); }, JSON.stringify({ slots_migrated: '1', town_hints_seen: 'UNSPENT_PASSIVES,UNEQUIPPED_BAG_GEAR,AFFORDABLE_MERCHANT_SLOT,WHITE_GEAR_TRANSMUTE,FIRST_RIFT_READY', hero_slot_1: hero(gold), ...save }));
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
    for (let i = 0; i < 6 && (await g.state()).screen !== 'GAME'; i++) await g.tap(...(phone ? [80, 327] : [190, 358]), 2500);
    check((await g.state()).screen === 'GAME', 'in the game');
    await steps(g);
    if (process.env.SHOTS) await p.screenshot({ path: path.join(process.env.SHOTS, label.replace(/ /g, '_') + '.png') });
    check(errors.length === 0, `zero console errors ${errors.join(' | ')}`);
  } catch (e) { check(false, e.message); } finally { await ctx.close(); }
}

const respec = (phone, pays) => async ({ p, check, state, tap }) => {
  await p.keyboard.press('k'); await p.waitForTimeout(900);
  const at = phone ? [245, 614] : [1155, 190]; // the left end of the button, which Confirm used to shrink away from
  const a = (await state()).web; await tap(...at);
  const b = (await state()).web; await tap(...at);
  const c = (await state()).web;
  check(a.spent === 12 && b.spent === 12 && b.gold === a.gold, 'Respec alone changes nothing');
  if (pays) check(c.spent === 0 && c.unspent === 49 && c.gold === a.gold - 120, `Confirm: ${a.spent} -> ${c.spent} points spent, ${a.gold} -> ${c.gold} gold`);
  else check(c.spent === 12 && c.gold === a.gold, 'too poor: nothing taken');
};

// Session 94: a Level 50 Cat with 41 points spent, Falcon's Eye held and Hearthlight not: a rank by hand, a locked Mastery, a rank by the Build Suggestion, and the respec.
const webbed = hero(5000).replace(/passives=.*/, 'passives=v1,v3,v4,v2,v5,v7,vk,v8,g1,g3,g4,g8,v6,mc2,g2,g6,pc1,g5,g7,s1,s3,s4,s2,s6,s7,s5,mc1,s8,pc2,cat2\nranks=mc2:3,pc1:3,mc1:3,cat2:6');
const masteries = (phone, edition) => async ({ p, check, state, tap }) => {
  await p.keyboard.press('k'); await p.waitForTimeout(900);
  const at = phone ? { blade: [61, 204], lives: [180, 145], take: [180, 763], builds: [310, 556], first: [180, 660], respec: [245, 614] }
    : { blade: [93, 240], lives: [461, 158], take: [1085, 667], builds: [1211, 111], first: [1085, 262], respec: [1155, 190] };
  const web = async () => (await state()).web, name = `masteries-${edition}-${phone ? 360 : 1280}`, a = await web();
  check(a.spent === 41 && a.ranks.cat2 === 6 && !('bear1' in a.ranks), `the Cat's own three: ${JSON.stringify(a.ranks)}`);
  await tap(...at.blade); await tap(...at.take); await tap(...at.take); await shot(p, name);
  let w = await web(); check(w.ranks.cat1 === 2 && w.unspent === a.unspent - 2, `Dawnblade by hand: rank ${w.ranks.cat1}`);
  await tap(...at.lives); await tap(...at.take); await shot(p, name + '-locked');
  w = await web(); check(w.ranks.cat3 === 0 && w.unspent === a.unspent - 2, 'Nine Lives stays shut without Hearthlight');
  await tap(...at.builds); await shot(p, name + '-builds'); await tap(...at.first);
  w = await web(); check(w.guide === 'cat_bulwark' && w.next === 'cat2', `the guide is chosen: ${w.guide}, next ${w.next}`);
  await tap(...at.take); await tap(...at.take); await tap(...at.take); await shot(p, name + '-guide');
  w = await web(); check(w.ranks.cat2 === 8 && w.ranks.cat1 === 3 && w.next === 'cat1', `three points by the guide: ${JSON.stringify(w.ranks)}`);
  await tap(...at.respec); await tap(...at.respec); await shot(p, name + '-respec');
  const r = await web(); check(r.spent === 0 && r.unspent === 49 && r.gold === w.gold - 460 && Object.values(r.ranks).every(n => n === 0) && r.next === 'v1', `every rank back for ${w.gold - r.gold} gold, next ${r.next}`);
};

// Session 76: the Hero & Bag drawer and the tabbed stash. Eight rings in the bag, three in the Shared tab; this hero has finished Acts I to III, `young` none.
const ring = (where, id, name, lvl = 4) => `item=${where};${id};RING;MAGIC;${lvl};${name};${zeros};;Gold Signet;0;10\n`;
const bagged = Array.from({ length: 8 }, (_, i) => ring('bag', 60 + i, `Bag ${i}`)).join('');
const chest = 'stash1\n' + [1, 2, 3].map(i => ring('stash', i, `Old ${i}`)).join('');
const young = `v1\nname=Sprout\nclass=WARLOCK\nlevel=6\ngold=50\nnextItemId=100\ncampaign=true\nquest=ACTIVE,3,false\nresume=OAKHAVEN\n${bagged}`;
const tabs = s => Object.fromEntries(s.stash.tabs.map(t => [t.name, t]));

const shot = async (p, name) => process.env.SHOTS && p.screenshot({ path: path.join(process.env.SHOTS, name + '.png') });
const pack = (phone, edition) => async ({ p, check, state, tap }) => {
  await p.keyboard.press('i'); await p.waitForTimeout(900);
  check((await state()).modal === 'DRAWER', 'the drawer is open');
  await shot(p, `pack-${edition}-${phone ? 360 : 1280}`);
  if (!phone) return;
  // The bag's second tile, then its Salvage button: the item is gone, so both could be seen and tapped.
  const before = (await state()).hero.bag;
  await tap(94, 241); await shot(p, `pack-picked-${edition}-360`); await tap(90, 765);
  check((await state()).hero.bag === before - 1, `an item in the grid can be tapped and salvaged: ${before} -> ${(await state()).hero.bag}`);
};
/** Walks to the townsperson or thing of [kind] until its dialog is up. */
const visit = async ({ p, check, state }, kind, modal = kind) => {
  // Session 91: a click walks in a straight line, so a hero caught on the campfire first goes three tiles aside, to one hand and then the other.
  // Someone behind the hotkey bar is walked towards by a click short of it.
  let last = null, side = 1;
  for (let i = 0; i < 16 && (await state()).modal !== modal; i++) {
    const s = await state(), to = s.npcs.find(n => n.kind === kind).screen, at = s.hero.screen, dx = to[0] - at[0], dy = to[1] - at[1], far = Math.hypot(dx, dy);
    if (last && Math.hypot(s.hero.x - last.x, s.hero.y - last.y) < 0.1 && far > 0) {
      await p.mouse.click(at[0] - side * dy / far * 3 * s.unit, at[1] + side * dx / far * 3 * s.unit); side = -side;
      await p.waitForTimeout(900); last = null; continue;
    }
    const wide = p.viewportSize().width, part = Math.min(1, (p.viewportSize().height - 160 - at[1]) / Math.max(dy, 1), (dx < 0 ? at[0] - 12 : wide - 12 - at[0]) / Math.max(Math.abs(dx), 1));
    last = s.hero; await p.mouse.click(at[0] + dx * part, at[1] + dy * part); await p.waitForTimeout(1200);
  }
  check((await state()).modal === modal, `the ${modal} dialog is open`);
};
const stash = (phone, edition, finished) => async g => {
  const { p, check, state, tap } = g;
  await visit(g, 'STASH');
  const name = `stash-${finished ? 'all' : 'young'}-${edition}-${phone ? 360 : 1280}`;
  const tabAt = i => phone ? [16 + 66 * i + 32, 80] : [140 + 250 * i, 107];
  let t = tabs(await state());
  check([1, 2, 3, 4].every(n => t[`PERSONAL_${n}`].open === (finished || n === 1)), 'each finished Act has its tab');
  check(t.SHARED.items.join() === 'Old 1,Old 2,Old 3', 'the v0.75 chest is the Shared tab');
  if (!phone && !finished) { await p.mouse.move(...tabAt(3)); await p.waitForTimeout(500); await shot(p, name + '-hover'); }
  await tap(...tabAt(2)); await shot(p, name + '-tab3');
  check((await state()).stash.tab === (finished ? 'PERSONAL_3' : 'PERSONAL_1'), finished ? 'Tab 3 opens' : 'Tab 3 stays shut');
  const bagTile = phone ? [40, 380] : [501, 236], chestTile = phone ? [40, 170] : [67, 238];
  const tab = (await state()).stash.tab, n = (await state()).hero.bag;
  if (phone) { await tap(...bagTile); await shot(p, name + '-picked'); await tap(180, 768); await tap(180, 768); }
  else { await p.keyboard.down('Shift'); await tap(...bagTile); await tap(...bagTile); await p.keyboard.up('Shift'); }
  check(tabs(await state())[tab].items.length === 2 && (await state()).hero.bag === n - 2, `two quick moves into ${tab}`);
  await shot(p, name + '-moved');
  await tap(...tabAt(4)); await shot(p, name + '-shared');
  if (phone) { await tap(...chestTile); await tap(180, 768); }
  else { await p.keyboard.down('Shift'); await tap(...chestTile); await p.keyboard.up('Shift'); }
  t = tabs(await state());
  check(t.SHARED.items.join() === 'Old 2,Old 3' && (await state()).hero.bag === n - 1, `one taken from the Shared tab: ${t.SHARED.items}`);
  await p.waitForTimeout(1000);
  const saved = await p.evaluate(() => JSON.parse(localStorage.getItem('froddom_hero')));
  check(saved.hero_slot_1.split('\n').filter(l => l.startsWith(`item=stash:${tab.slice(-1)};`)).length === 2 && saved.shared_stash.split('item=').length === 3, 'both are saved');
};

// Session 77: a full bag of 24, sold and salvaged from its first tile and its last, and every tab. Upright, the panels stand one above another.
const merchant = (phone, edition) => async g => {
  const { p, check, state, tap } = g, name = `merchant-${edition}-${phone ? 360 : 1280}`, hero = async () => (await state()).hero, gold = async () => (await state()).web.gold;
  await visit(g, 'QUARTERMASTER', 'MERCHANT'); await shot(p, name);
  const at = phone ? { first: [46, 210], last: [313, 371], ware: [42, 111], sell: [95, 768], buy: [180, 768], board: [225, 36], close: [326, 36] }
    : { first: [427, 161], last: [852, 416], ware: [60, 153], sell: [1070, 625], buy: [1070, 672], board: [976, 47], close: [1232, 49] };
  let coins = await gold();
  await tap(...at.ware); await shot(p, name + '-full'); await tap(...at.buy); check((await hero()).bag === 24 && await gold() === coins, 'nothing is bought into a full bag');
  await tap(...at.last); await shot(p, name + '-bag'); await tap(...at.sell);
  check((await hero()).bag === 23 && await gold() > coins, `the 24th item is sold: ${coins} -> ${await gold()} gold`);
  await tap(...at.first); await tap(...at.sell); await tap(...at.sell);
  check((await hero()).bag === 21, `the first, and the one after it: ${(await hero()).bag} left`);
  coins = await gold(); await tap(...at.ware); await shot(p, name + '-ware'); await tap(...at.buy);
  check((await hero()).bag === 22 && await gold() < coins, `a ware is bought: ${coins} -> ${await gold()} gold`);
  await tap(...at.board); await shot(p, name + '-board'); await tap(...at.board);
  await tap(...at.close); check((await state()).modal === 'NONE', 'the ✕ closes it');
};
const forge = (phone, edition) => async g => {
  const { p, check, state, tap } = g, name = `forge-${edition}-${phone ? 360 : 1280}`, hero = async () => (await state()).hero, web = async () => (await state()).web;
  await visit(g, 'BLACKSMITH'); await shot(p, name);
  const at = phone ? { tabs: [[53, 78], [137, 78], [221, 78], [305, 78]], first: [40, 195], last: [320, 310], work: [180, 768], close: [326, 36] }
    : { tabs: [[1001, 115], [1168, 115], [1001, 161], [1168, 161]], first: [72, 302], last: [527, 575], work: [1085, 674], close: [1232, 49] };
  await tap(...at.tabs[0]); await shot(p, name + '-anvil');
  await tap(...at.last); await shot(p, name + '-picked');
  await tap(...at.tabs[1]); await shot(p, name + '-orbs'); await tap(...at.tabs[2]); await shot(p, name + '-runes'); await tap(...at.tabs[0]);
  const shards = (await web()).shards; await tap(...at.work);
  check((await hero()).bag === 23 && (await web()).shards > shards, `the 24th item is salvaged: ${shards} -> ${(await web()).shards} shards`);
  await tap(...at.first); await tap(...at.work); await tap(...at.work);
  check((await hero()).bag === 21, `the first, and the one after it: ${(await hero()).bag} left`);
  await tap(...at.close); check((await state()).modal === 'NONE', 'the ✕ closes it');
};
// Session 81: the page stands under the list on a phone and beside it on a desktop. Each tap on a card must change the page's panel, and nothing else may be there to do it.
const bestiary = (phone, edition) => async ({ p, check, state, tap }) => {
  const name = `bestiary-${edition}-${phone ? 360 : 1280}`, clip = phone ? { x: 20, y: 470, width: 320, height: 310 } : { x: 875, y: 90, width: 370, height: 600 };
  await p.keyboard.press('n'); await p.waitForTimeout(1200);
  check((await state()).modal === 'DRAWER', 'the Bestiary is open');
  const page = async () => (await p.screenshot({ clip })).toString('base64');
  await shot(p, name); let was = await page(); check(was === await page(), 'the page holds still');
  for (const [what, x, y] of phone ? [['second', 135, 185], ['fourth', 300, 185]] : [['second', 232, 180], ['fourth', 508, 180]]) {
    await tap(x, y); await shot(p, `${name}-${what}`); const now = await page(); check(now !== was, `the ${what} card opens its page`); was = now;
  }
};
// Session 82: all five of the drawer's tabs are on the screen at once, the unspent points in brackets too, and each opens where it stands, whichever is open.
const drawerTabs = (phone, edition) => async ({ p, check, state, tap }) => {
  const name = `tabs-${edition}-${phone ? 360 : 1280}`, names = ['GEAR', 'PASSIVES', 'QUEST', 'CHRONICLE', 'BESTIARY'];
  const xs = phone ? [33, 101, 175, 242, 314] : [610, 776, 915, 1020, 1138], y = phone ? 73 : 47;
  await p.keyboard.press('n'); await p.waitForTimeout(900); await shot(p, name);
  check((await state()).drawer === 'BESTIARY', 'the drawer opens on the Bestiary');
  for (const i of [0, 4, 1, 3, 2, 4]) { await tap(xs[i], y); check((await state()).drawer === names[i], `the ${names[i]} tab is in reach`); }
  if (!phone) return;
  // Nothing of the row runs off its end: the frame beside the last tab is bare, and dragging the row moves nothing.
  const row = async () => (await p.screenshot({ clip: { x: 0, y: 56, width: 360, height: 32 } })).toString('base64');
  const before = await row(), touch = (await p.context().newCDPSession(p));
  for (const [type, x] of [['touchStart', 300], ['touchMove', 200], ['touchMove', 60], ['touchEnd']]) await touch.send('Input.dispatchTouchEvent', { type, touchPoints: x ? [{ x, y }] : [] });
  await p.waitForTimeout(500); check(before === await row(), 'the row has nothing to scroll to');
};
const full = Array.from({ length: 24 }, (_, i) => ring('bag', 60 + i, `Bag ${i}`)).join('');

// Session 87: an upright phone's HUD buttons are all on the screen, and a hero standing about in town is drawn 30 times a second until something is touched.
const idle = (phone, edition) => async ({ p, check, state, tap }) => {
  const rate = () => p.evaluate(async () => { const a = froddom.state().tick, t = performance.now(); await new Promise(r => setTimeout(r, 2000)); return (froddom.state().tick - a) / (performance.now() - t) * 1000; });
  await p.waitForTimeout(3600); await shot(p, `idle-${edition}-${phone ? 360 : 1280}`);
  check((await state()).idling, 'idling after three quiet seconds in town');
  const slow = await rate(); check(slow > 22 && slow < 32, `drawn ${slow.toFixed(1)} times a second`);
  await p.keyboard.down('ArrowUp'); const woke = (await state()).idling; const fast = await rate(); await p.keyboard.up('ArrowUp');
  check(!woke && !(await state()).idling, 'a key ends it at once'); check(fast > 34, `walking: ${fast.toFixed(1)} a second`);
  if (phone) { await tap(328, 28); check((await state()).paused, 'the pause button is on the screen'); await shot(p, `paused-${edition}-360`); }
};
// Session 95: the Hearth Outpost and the Astronomer's Lee: a sale from the Pack, then the trader, the forge and the hearth of the town itself. The dialogs lie as in Oakhaven.
const town = (phone, edition, place, inner) => async g => {
  const { p, check, state, tap } = g, name = `${place.includes('Lee') ? 'lee' : 'outpost'}-${edition}-${phone ? 360 : 1280}`, gold = async () => (await state()).web.gold;
  await p.waitForTimeout(3500); await shot(p, name);
  let s = await state(); check(s.town && s.place === place, `a town: ${s.place}`);
  for (const k of ['QUARTERMASTER', 'BLACKSMITH', 'STASH', 'CAMPFIRE', 'WAYSTONE']) check(s.npcs.filter(n => n.kind === k).length === 1, `one ${k}`);
  if (inner) return inner(g);
  await p.keyboard.press('i'); await p.waitForTimeout(900);
  const [bag, coins] = [s.hero.bag, await gold()];
  await tap(...(phone ? [40, 241] : [456, 131])); await shot(p, name + '-pack'); await tap(...(phone ? [270, 765] : [1163, 681]));
  check((await state()).hero.bag === bag - 1 && await gold() > coins, `sold from the Pack: ${coins} -> ${await gold()} gold`);
  await p.keyboard.press('Escape'); await p.waitForTimeout(500);
  check((await state()).modal === 'NONE', 'the Pack is shut');
};
/** A hero past an Act's end who hasn't been told: the banner and the toast come by themselves, and the Rift Stone and the Astrolabe answer. */
const news = (phone, edition, title, kind, modal, label, round = ['ArrowDown', 'ArrowRight']) => async g => {
  const { p, check, state } = g, name = `news-${modal}-${edition}-${phone ? 360 : 1280}`;
  const seen = await p.waitForFunction(t => { const s = froddom.state(); return s.banner === t && s.toasts.length ? [s.banner, s.bannerSub, ...s.toasts] : false; }, title, { timeout: 20000 }).then(h => h.jsonValue());
  await p.waitForTimeout(900); await shot(p, name); check(seen.some(x => x.includes('Oakhaven')), seen.join(' / '));
  // Round the waystone, which stands in the straight line from where a hero wakes.
  for (const k of round) await p.keyboard.down(k);
  await p.waitForTimeout(900); for (const k of round) await p.keyboard.up(k);
  await visit(g, kind, modal); await shot(p, name + '-open');
  await p.keyboard.press('Escape'); await p.waitForTimeout(700); check((await state()).interact?.label === label, `the button reads ${(await state()).interact?.label}`);
};
const only = process.env.ONLY ?? '';
const runs = [];
for (const edition of (process.env.EDITION ?? 'wasm,js').split(',')) for (const phone of [true, false]) {
  runs.push([edition, phone, 5000, 'respec', respec(phone, true)]);
  if (phone) runs.push([edition, phone, 100, 'respec-poor', respec(phone, false)]);
  runs.push([edition, phone, 5000, 'masteries', masteries(phone, edition), { hero_slot_1: webbed }]);
  runs.push([edition, phone, 100, 'pack', pack(phone, edition), { hero_slot_1: hero(100) + bagged }]);
  runs.push([edition, phone, 100, 'stash', stash(phone, edition, true), { hero_slot_1: hero(100).replace('act2=', 'quest4=COMPLETE,16,true\nact2=') + bagged, shared_stash: chest }]);
  runs.push([edition, phone, 9000, 'merchant', merchant(phone, edition), { hero_slot_1: hero(9000).replace(/item=.*\n/, '') + full }]);
  runs.push([edition, phone, 100, 'idle', idle(phone, edition)]);
  runs.push([edition, phone, 100, 'tabs', drawerTabs(phone, edition)]);
  runs.push([edition, phone, 100, 'bestiary', bestiary(phone, edition)]);
  runs.push([edition, phone, 9000, 'forge', forge(phone, edition), { hero_slot_1: hero(9000).replace(/item=.*\n/, '') + full }]);
  for (const [resume, place, id] of [['SUNSTONE_APPROACH', 'The Hearth Outpost', 'town-outpost'], ['STARFALL_SANCTUM', "The Astronomer's Lee", 'town-lee']]) {
    const there = { hero_slot_1: (hero(9000).replace(/item=.*\n/, '') + full).replace('resume=OAKHAVEN', 'resume=' + resume) };
    runs.push([edition, phone, 9000, id + '-pack', town(phone, edition, place), there]);
    runs.push([edition, phone, 9000, id + '-trade', town(phone, edition, place, merchant(phone, edition)), there]);
    runs.push([edition, phone, 9000, id + '-forge', town(phone, edition, place, forge(phone, edition)), there]);
  }
  runs.push([edition, phone, 100, 'news-rifts', news(phone, edition, 'Rifts are open!', 'RIFT_STONE', 'RIFT', 'Open Rifts'), { hero_slot_1: hero(100).replace('heralds=RIFTS,VISIONS', 'heralds=') }]);
  runs.push([edition, phone, 100, 'news-visions', news(phone, edition, 'Visions and Rift Tiers 5–15 are open!', 'ASTROLABE', 'STAR_CHART', 'Open Visions', ['ArrowUp']), { hero_slot_1: hero(100).replace('heralds=RIFTS,VISIONS', 'heralds=RIFTS').replace('ACTIVE,false', 'ACTIVE,true') }]);
  runs.push([edition, phone, 100, 'stash-young', stash(phone, edition, false), { hero_slot_1: young, shared_stash: chest }]);
}
const chosen = runs.filter(r => r[3].includes(only)), queue = chosen.filter(r => r[3] !== 'idle');
for (const r of chosen) if (r[3] === 'idle') await play(...r); // it measures frame rates, so it has the machine to itself
await Promise.all([1, 2].map(async () => { for (let r; (r = queue.shift());) await play(...r); })); // two pages at once: more starve each other
await browser.close(); server.close();
console.log(failed ? `${failed} checks failed` : 'All checks passed');
process.exit(failed ? 1 : 0);
