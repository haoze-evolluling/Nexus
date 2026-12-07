import { readFileSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const { version } = JSON.parse(readFileSync(join(root, 'package.json'), 'utf8'));

const cargoToml = join(root, 'src-tauri', 'Cargo.toml');
const source = readFileSync(cargoToml, 'utf8');
const packageSection = /(\[package\][\s\S]*?)(?=\n\[|$)/;
const updated = source.replace(packageSection, (section) =>
  section.replace(/^version = ".*"$/m, `version = "${version}"`)
);

if (updated === source) {
  console.log(`[Nexus] Cargo.toml version already ${version}`);
} else {
  writeFileSync(cargoToml, updated);
  console.log(`[Nexus] Synced Cargo.toml version to ${version}`);
}
