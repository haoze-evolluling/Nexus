// Regenerates the desktop icon set from the brand source SVG via the Tauri CLI,
// then keeps only the files the app and Windows bundler reference.
import { execSync } from 'node:child_process';
import { copyFileSync, mkdtempSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const icons = join(root, 'src-tauri', 'icons');
const source = join(icons, 'icon-source.svg');
const tauri = join(
  root,
  'node_modules',
  '.bin',
  process.platform === 'win32' ? 'tauri.cmd' : 'tauri'
);

const keep = ['32x32.png', '128x128.png', '128x128@2x.png', 'icon.ico', 'icon.png'];
const tmp = mkdtempSync(join(tmpdir(), 'nexus-icons-'));

try {
  execSync(`"${tauri}" icon "${source}" -o "${tmp}"`, { stdio: 'inherit' });
  for (const name of keep) {
    copyFileSync(join(tmp, name), join(icons, name));
    console.log(`[Nexus] ${join(icons, name)}`);
  }
} finally {
  rmSync(tmp, { recursive: true, force: true });
}
