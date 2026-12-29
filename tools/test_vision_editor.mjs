// Session 77: tools/vision_editor.html in headless Chromium, opened from the disk as a person would. Half a minute. SHOTS=dir keeps screenshots.
// Run it from a directory where `npm i playwright-core` has been done: node <repo>/tools/test_vision_editor.mjs [where to leave the exported blueprint]
import { createRequire } from 'module'; import fs from 'fs'; import os from 'os'; import path from 'path'; import { fileURLToPath, pathToFileURL } from 'url';
const { chromium } = createRequire(process.cwd() + '/')('playwright-core');
const page = path.join(path.dirname(fileURLToPath(import.meta.url)), 'vision_editor.html');
const browser = await chromium.launch({ executablePath: process.env.CHROME ?? os.homedir() + '/.cache/ms-playwright/chromium-1259/chrome-linux-arm64/chrome'
}); // Session 101: no software GL here: the page draws in 2D, and that made the check over a minute longer
const p = await browser.newPage({ viewport: { width: 1440, height: 900 } }), errors = [];
p.on('console', m => ['error', 'warning'].includes(m.type()) && errors.push(m.text())); p.on('pageerror', e => errors.push(e.message));
let failed = 0;
const check = (ok, what) => { if (!ok) failed++; console.log(`${ok ? 'PASS' : 'FAIL'} ${what}`); };
const state = () => p.evaluate(() => visionEditor.state());
const settle = () => p.waitForFunction(() => window.visionEditor?.state().settled, null, { timeout: 30000 });
const shot = async n => { await settle(); if (process.env.SHOTS) await p.screenshot({ path: path.join(process.env.SHOTS, `editor-${n}.png`) }); };
const on = async (x, y) => p.evaluate(([x, y]) => visionEditor.screenOf(x, y), [x, y]);
const click = async (x, y) => p.mouse.click(...await on(x, y));
const drag = async (...pts) => { await p.mouse.move(...await on(...pts[0])); await p.mouse.down(); for (const q of pts.slice(1)) await p.mouse.move(...await on(...q), { steps: 6 }); await p.mouse.up(); };
const pick = id => p.click(`[data-item="${id}"]`), tool = t => p.click(`[data-tool="${t}"]`);

await p.goto(pathToFileURL(page).href); await settle();
let s = await state();
check(s.lost.length === 0, `every picture is found ${s.lost}`);
const ids = await p.$$eval('#vision option', o => o.map(e => e.value));
check(ids.length === 68, `${ids.length} Visions on the list`);
await shot('first');

// 1. Every Vision, whole and without fog.
let bad = [];
for (const id of ids) { await p.selectOption('#vision', id); s = await state(); if (s.map.id !== id || s.faults.length || !s.map.packs.length) bad.push(`${id}: ${s.faults}`); }
check(!bad.length, `all 68 open, each with packs, and its Guardian within reach ${bad.join(' | ')}`);
await p.selectOption('#vision', ids[40]); await settle(); s = await state();
const [a, b] = [await on(0, 0), await on(146, 128)], box = await p.locator('#map').boundingBox();
check(a[0] >= box.x && a[1] >= box.y && b[0] <= box.x + box.width && b[1] <= box.y + box.height, 'the whole map is in view');
await shot('vision');
for (const l of ['grid', 'path']) await p.check(`[data-layer="${l}"]`);
await shot('overlays');
for (const l of ['grid', 'path']) await p.uncheck(`[data-layer="${l}"]`);

// 2. Zoom, pan and fit.
const fitted = (await state()).view;
await p.mouse.move(...await on(s.map.spawn.x, s.map.spawn.y)); for (let i = 0; i < 8; i++) await p.mouse.wheel(0, -200);
await shot('close'); const near = (await state()).view;
check(near.u > fitted.u * 3, `the wheel zooms: ${fitted.u.toFixed(1)} -> ${near.u.toFixed(1)}`);
await p.mouse.move(700, 450); await p.mouse.down({ button: 'right' }); await p.mouse.move(600, 400, { steps: 4 }); await p.mouse.up({ button: 'right' });
check((await state()).view.x > near.x, 'a right drag pans');
await p.click('#fit'); check(Math.abs((await state()).view.u - fitted.u) < 1e-6, 'Fit Whole Map goes back');

// 3. A map from nothing.
await p.selectOption('#blankset', 'COPPERMILL'); await p.click('#blank'); s = await state();
check(s.map.tileset === 'COPPERMILL' && s.map.tiles.every(r => /^#+$/.test(r)) && s.faults.length === 2, `a blank canvas: ${s.faults}`);
await p.locator('#size').fill('7'); await pick('tile:.'); await drag([20, 20], [60, 20], [60, 60]);
s = await state(); check(s.map.tiles[20][40] === '.' && s.map.tiles[60][60] === '.' && s.map.tiles[40][20] === '#', 'floor is painted along the stroke');
check(/[qezc]/.test(s.map.tiles.join('')), 'its corners are bevelled');
const steps = s.undo;
await p.keyboard.press('Control+z'); check((await state()).map.tiles[20][40] === '#', 'undo takes the whole stroke back');
await p.keyboard.press('Control+Shift+Z'); s = await state(); check(s.map.tiles[20][40] === '.' && s.undo === steps, 'and redo lays it again');
await pick('spawn:SPAWN'); await click(20.5, 20.5); await pick('guardian:GUARDIAN'); await p.selectOption('#left select', 'IRONWHISKER'); await click(60.5, 58.5);
await pick('pack:RARE'); await click(35.5, 20.5); await pick('pack:ANY'); await click(50.5, 20.5); await pick('prop:FURNACE'); await click(30.5, 18.5); await pick('hazard:SLAG_POOL'); await click(60.5, 40.5);
await pick('shrine:HASTE'); await click(44.5, 20.5); await pick('chest:CHEST'); await click(60.5, 31.5); await pick('scatter:CRACK'); await drag([25, 20], [30, 21]);
s = await state();
check(s.faults.length === 0, `spawn, Guardian, packs, shrine and chest are down and all within reach ${s.faults}`);
check(s.map.packs[0].rank === 'RARE' && s.map.guardian.type === 'IRONWHISKER' && s.map.props.length === 1 && s.map.hazards.length === 1 && s.map.scatter.length > 0, 'each as it was picked');
await shot('blank');
// A wall across the way, by the fill tool's rock, is noticed.
await p.locator('#size').fill('9'); await pick('tile:#'); await click(60.5, 48.5); s = await state();
check(s.faults.some(f => /guardian can't be reached/.test(f)), `a wall across the way is noticed: ${s.faults}`);
await tool('fill'); await pick('tile:#'); await click(60.5, 60.5); s = await state();
check(s.map.tiles[59][60] === '#' && s.map.tiles[20][40] === '.', 'Fill covers the cut-off end and nothing else');
await p.keyboard.press('Control+z'); await p.keyboard.press('Control+z');
await tool('select'); await drag([35.5, 20.5], [38.5, 21.5]); s = await state();
check(s.map.packs[0].x === 38.5 && s.map.packs[0].y === 21.5, `a pack is moved by dragging it: ${s.map.packs[0].x}, ${s.map.packs[0].y}`);
await tool('erase'); await p.locator('#size').fill('1'); await click(30.5, 18.5); check((await state()).map.props.length === 0, 'and a prop erased');
await p.keyboard.press('Control+z');

// 4. Out and in again.
await p.selectOption('#target', 'moss_vault');
const [file] = await Promise.all([p.waitForEvent('download'), p.click('#export')]);
const dir = process.argv[2] ?? fs.mkdtempSync(path.join(os.tmpdir(), 'vision-')), out = path.join(dir, file.suggestedFilename());
await file.saveAs(out); const json = JSON.parse(fs.readFileSync(out, 'utf8'));
check(file.suggestedFilename() === 'moss_vault.json' && json.format === 'froddom-vision-blueprint' && json.tiles.length === 128 && json.packs.length === 2, `it exports ${out}`);
const before = (await state()).map;
await p.selectOption('#vision', 'old_quarry'); await p.setInputFiles('#file', out);
await p.waitForFunction(() => visionEditor.state().map.id === 'moss_vault');
const text = fs.readFileSync(out, 'utf8'); check(await p.evaluate(() => visionEditor.exportText()) === text, 'imported, it is the same blueprint');
const packs = m => m.packs.map(k => [k.x, k.y, k.rank, k.size, k.creatures].join()).join(' ');
check(packs((await state()).map) === packs(before), 'with the same packs');
fs.writeFileSync(path.join(dir, 'broken.txt'), '{"format": "something else"}'); await p.setInputFiles('#file', path.join(dir, 'broken.txt')); await p.waitForTimeout(200);
check(/not a Vision blueprint/.test(await p.textContent('#toast')) && (await state()).map.id === 'moss_vault', 'something else is refused, and says so'); fs.rmSync(path.join(dir, 'broken.txt'));
// 5. Session 99: realms, Waystone Pads, the new creatures and Guardians; and a file from before there were any.
await p.selectOption('#vision', 'moss_vault'); s = await state();
check(s.map.realm && s.map.pads.length === 0, `a grown Vision shows its realm, and has no pads: ${s.map.realm}, ${s.map.pads.length}`);
// Session 101: the Twin-Isles: two islands, one pair of pads, and sound; without the pads the Guardian is out of reach.
const twins = await p.$$eval('#vision option', o => o.filter(e => /Twin-Isle/.test(e.textContent)).map(e => e.value)), odd = [];
for (const id of twins) { await p.selectOption('#vision', id); s = await state(); if (s.map.pads.length !== 2 || s.map.pads[0].link !== s.map.pads[1].link || s.faults.length) odd.push(id); }
check(twins.length === 12 && !odd.length, `${twins.length} Twin-Isles, each two islands joined by one pair of pads, and each can be played ${odd}`);
await tool('erase'); await p.locator('#size').fill('1'); await click(s.map.pads[1].x, s.map.pads[1].y); s = await state();
check(s.map.pads.length === 1 && s.faults.some(f => /guardian can't be reached/.test(f)), 'with a pad erased the second island is out of reach');
await p.click('#undo'); await shot('twin-isle');
await p.click('#blank');
const realms = (await p.$$eval('#realm option', o => o.map(e => e.value))).filter(Boolean); check(realms.length === 6, `${realms.length} realms on the list`);
await p.locator('#size').fill('9'); await pick('tile:.'); await drag([20, 20], [50, 20]); await drag([90, 90], [120, 90]);
await pick('spawn:SPAWN'); await click(20.5, 20.5); await pick('guardian:GUARDIAN'); await click(110.5, 90.5);
check((await state()).faults.some(f => /guardian can't be reached/.test(f)), 'an island with no way to it is a fault');
await pick('pad:PAD'); await click(45.5, 20.5); s = await state();
check(s.map.pads.length === 1 && s.faults.some(f => /a link is a pair/.test(f)), 'so is a pad alone');
await click(92.5, 90.5); s = await state();
check(s.map.pads.length === 2 && s.map.pads[0].link === s.map.pads[1].link && !s.faults.length, `its partner is linked, and the island is in reach ${s.faults}`);
check(/Leads to the pad at 45.5, 20.5/.test(await p.textContent('#mate')), 'the inspector names the partner');
await p.fill('#inspector input[aria-label=link]', 'Z'); await p.keyboard.press('Tab'); s = await state(); check(s.faults.some(f => /"Z": 1 of them/.test(f)), 'a link changed is a pair broken');
await p.click('#undo'); check(!(await state()).faults.length, 'and undone');
for (const r of realms) { await p.selectOption('#realm', r); s = await state(); if (s.map.realm !== r) check(false, `${r} is not set`); await shot(`realm-${r}`); }
await tool('select'); await click(110.5, 90.5);
const who = p.locator('#inspector select').first(), all = await who.locator('option').evaluateAll(o => o.map(e => e.value)), six = ['BRAMBLEHEART', 'THALASSOR', 'MYCELIA', 'VESPER_IX', 'PYRRHUS', 'NYX_VAEL'];
check(six.every(b => all.includes(b)), 'the six realm Guardians can be chosen');
for (const b of six) { await p.locator('#inspector select').first().selectOption(b); if (await p.locator('#inspector .pic').count() !== 4) check(false, `${b} shows no four poses`); }
await shot('guardian');
// Session 103: Aetherion, his Vanguard and the Apex's ground.
await p.locator('#inspector select').first().selectOption('AETHERION'); check(await p.locator('#inspector .pic').count() === 4, 'Aetherion shows his four poses');
await p.selectOption('#realm', ''); await p.selectOption('#tileset', 'CELESTIAL_APEX'); s = await state(); check(s.map.tileset === 'CELESTIAL_APEX' && s.map.guardian.type === 'AETHERION', `Aetherion on ${s.map.tileset}`);
await pick('pack:ANY'); const apex = await p.$$eval('#left .checks label', l => l.map(e => e.textContent)); check(['Astral Seraph-Hound', 'Zenith Star-Weaver', 'Apex Sun-Warden', 'Eclipse Herald'].every(n => apex.some(a => a.includes(n))), 'the four of the Vanguard can be camped');
await shot('apex'); for (let i = 0; i < 2; i++) await p.click('#undo'); await tool('select'); await click(110.5, 90.5);
await pick('pack:ANY'); const kinds = await p.$$eval('#left .checks label', l => l.map(e => e.textContent)); check(kinds.length >= 48, `${kinds.length} creatures to tick`);
for (const c of ['Tide-Gunner', 'Astral Titan']) await p.locator('#left .checks label', { hasText: c }).locator('input').check();
await click(30.5, 20.5); s = await state(); check(s.map.packs[0].creatures.join() === 'TIDE_GUNNER,ASTRAL_TITAN', `a pack of the new creatures: ${s.map.packs[0].creatures}`);
await p.selectOption('#target', 'old_quarry');
const [f2] = await Promise.all([p.waitForEvent('download'), p.click('#export')]); const out2 = path.join(dir, f2.suggestedFilename()); await f2.saveAs(out2);
const j2 = JSON.parse(fs.readFileSync(out2, 'utf8')); check(j2.realm === realms.at(-1) && j2.pads.length === 2 && j2.pads[0].link === j2.pads[1].link, 'realm and pads are in the file');
await p.selectOption('#vision', 'moss_vault'); await p.setInputFiles('#file', out2); await p.waitForFunction(() => visionEditor.state().map.id === 'old_quarry');
check(await p.evaluate(() => visionEditor.exportText()) === fs.readFileSync(out2, 'utf8'), 'and come back as they were');
const old = { format: 'froddom-vision-blueprint', version: 1, id: 'moss_vault', tileset: 'COPPERMILL', width: 104, height: 92, tiles: Array.from({ length: 92 }, (_, y) => y > 5 && y < 15 ? '#' + '.'.repeat(102) + '#' : '#'.repeat(104)), spawn: { x: 5.5, y: 10.5 }, guardian: { type: 'KRAG', x: 90.5, y: 10.5 }, packs: [{ x: 40.5, y: 10.5 }] };
const oldFile = path.join(dir, 'old.json'); fs.writeFileSync(oldFile, JSON.stringify(old)); await p.setInputFiles('#file', oldFile); await p.waitForFunction(() => visionEditor.state().map.tileset === 'COPPERMILL'); s = await state();
const again = JSON.parse(await p.evaluate(() => visionEditor.exportText())); fs.rmSync(oldFile);
check(s.map.realm === null && !s.map.pads.length && !s.faults.length && !('realm' in again) && !('pads' in again), 'a 104 x 92 file without realm or pads opens sound, and is saved without them');
await shot('old');
check(errors.length === 0, `zero console errors ${errors.join(' | ')}`);
await browser.close();
console.log(failed ? `${failed} checks failed` : 'All checks passed');
process.exit(failed ? 1 : 0);
