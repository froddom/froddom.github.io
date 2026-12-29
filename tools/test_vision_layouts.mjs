// Session 100: all 68 Visions grown in both web editions must be the ones the JVM grew (the "prints" of tools/visions_catalog.json, which Session100Test holds the game to). Half a minute, headless.
// Run it from a directory where `npm i playwright-core` has been done: node <repo>/tools/test_vision_layouts.mjs [folder, default docs/]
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
const want = JSON.parse(fs.readFileSync(path.join(here, 'visions_catalog.json'), 'utf8')).prints, PARTS = ['floor', 'ways', 'packs', 'props', 'dressing'];
const browser = await chromium.launch({
  executablePath: process.env.CHROME ?? os.homedir() + '/.cache/ms-playwright/chromium-1259/chrome-linux-arm64/chrome', args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader'],
});
let failed = 0;
await Promise.all(['js', 'wasm'].map(async edition => {
  const p = await browser.newPage(), errors = [];
  p.on('console', m => m.type() === 'error' && errors.push(m.text())); p.on('pageerror', e => errors.push(e.message));
  await p.goto(`http://127.0.0.1:${server.address().port}/?edition=${edition}`);
  await p.waitForFunction(() => { try { return froddom.state().screen === 'TITLE'; } catch { return false; } }, null, { timeout: 60000 });
  const [ran, got] = await p.evaluate(() => [froddomBoot.edition, froddom.visions()]);
  const off = Object.keys(want).filter(id => got[id] !== want[id]);
  for (const id of off) console.log(`  ${edition} ${id}: ${PARTS.filter((_, i) => got[id]?.split('-')[i] !== want[id].split('-')[i]).join(', ')}`);
  const ok = ran === edition && Object.keys(got).length === 68 && off.length === 0 && errors.length === 0;
  if (!ok) failed++;
  console.log(`${ok ? 'PASS' : 'FAIL'} ${edition} (ran ${ran}): ${Object.keys(got).length - off.length} of ${Object.keys(want).length} Visions as on the JVM; console errors: ${errors.join(' | ') || 'none'}`);
}));
await browser.close(); server.close();
process.exit(failed ? 1 : 0);
