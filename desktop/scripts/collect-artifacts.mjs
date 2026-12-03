// Copies the built app and installer into desktop/release, so the final
// artifacts sit one level below desktop instead of deep inside the Rust target.
import { copyFileSync, existsSync, mkdirSync, readdirSync, rmSync, statSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const release = join(root, 'src-tauri', 'target', 'release');
const out = join(root, 'release');

if (!existsSync(release)) {
  console.error('[Nexus] Nothing to collect: run a Tauri build first.');
  process.exit(1);
}

const copies = [];
const portable = join(release, 'nexus-desktop.exe');
if (existsSync(portable)) {
  copies.push([portable, join(out, 'Nexus.exe')]);

  // The Windows GNU build loads WebView2Loader.dll at runtime, so the portable
  // exe only starts when the DLL sits next to it.
  for (const name of readdirSync(release)) {
    if (name.toLowerCase().endsWith('.dll')) {
      copies.push([join(release, name), join(out, name)]);
    }
  }
}

const nsis = join(release, 'bundle', 'nsis');
if (existsSync(nsis)) {
  for (const name of readdirSync(nsis)) {
    if (name.endsWith('.exe')) copies.push([join(nsis, name), join(out, name)]);
  }
}

if (!copies.length) {
  console.error('[Nexus] Nothing to collect: no executables in the release target.');
  process.exit(1);
}

mkdirSync(out, { recursive: true });

// Drop artifacts from earlier builds so release/ only shows this build.
const keep = new Set(copies.map(([, dest]) => dest));
for (const name of readdirSync(out)) {
  const artifact = name.endsWith('.exe') || name.endsWith('.dll');
  if (artifact && !keep.has(join(out, name))) {
    rmSync(join(out, name), { force: true });
  }
}

for (const [src, dest] of copies) {
  copyFileSync(src, dest);
  const mb = (statSync(dest).size / 1024 / 1024).toFixed(1);
  console.log(`[Nexus] ${dest} (${mb} MB)`);
}
