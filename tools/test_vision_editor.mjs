// Session 77: tools/vision_editor.html in headless Chromium, opened from the disk as a person would. Half a minute. SHOTS=dir keeps screenshots.
// Run it from a directory where `npm i playwright-core` has been done: node <repo>/tools/test_vision_editor.mjs [where to leave the exported blueprint]
import { createRequire } from 'module'; import fs from 'fs'; import os from 'os'; import path from 'path'; import { fileURLToPath, pathToFileURL } from 'url';
const { chromium } = createRequire(process.cwd() + '/')('playwright-core');
const page = path.join(path.dirname(fileURLToPath(import.meta.url)), 'vision_editor.html');
const browser = await chromium.launch({ executablePath: process.env.CHROME ?? os.homedir() + '/.cache/ms-playwright/chromium-1259/chrome-linux-arm64/chrome', args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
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
const [a, b] = [await on(0, 0), await on(104, 92)], box = await p.locator('#map').boundingBox();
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
check(file.suggestedFilename() === 'moss_vault.json' && json.format === 'froddom-vision-blueprint' && json.tiles.length === 92 && json.packs.length === 2, `it exports ${out}`);
const before = (await state()).map;
await p.selectOption('#vision', 'old_quarry'); await p.setInputFiles('#file', out);
await p.waitForFunction(() => visionEditor.state().map.id === 'moss_vault');
const text = fs.readFileSync(out, 'utf8'); check(await p.evaluate(() => visionEditor.exportText()) === text, 'imported, it is the same blueprint');
const packs = m => m.packs.map(k => [k.x, k.y, k.rank, k.size, k.creatures].join()).join(' ');
check(packs((await state()).map) === packs(before), 'with the same packs');
fs.writeFileSync(path.join(dir, 'broken.txt'), '{"format": "something else"}'); await p.setInputFiles('#file', path.join(dir, 'broken.txt')); await p.waitForTimeout(200);
check(/not a Vision blueprint/.test(await p.textContent('#toast')) && (await state()).map.id === 'moss_vault', 'something else is refused, and says so'); fs.rmSync(path.join(dir, 'broken.txt'));
check(errors.length === 0, `zero console errors ${errors.join(' | ')}`);
await browser.close();
console.log(failed ? `${failed} checks failed` : 'All checks passed');
process.exit(failed ? 1 : 0);
