// Builds the Inno Setup installer and collects the release artifacts.
//
// The first run downloads the official Inno Setup 7 installer (version-pinned
// and SHA-256 checked) plus Microsoft's WebView2 Evergreen bootstrapper, then
// installs Inno Setup per-user under desktop/.tools so the machine stays clean.
import { createHash } from 'node:crypto';
import { spawnSync } from 'node:child_process';
import { Readable } from 'node:stream';
import { pipeline } from 'node:stream/promises';
import {
  copyFileSync,
  createWriteStream,
  existsSync,
  mkdirSync,
  readFileSync,
  readdirSync,
  rmSync,
  statSync,
} from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const tools = join(root, '.tools');
const release = join(root, 'release');
const appExe = join(root, 'src-tauri', 'target', 'release', 'nexus-desktop.exe');
const issFile = join(root, 'installer', 'nexus.iss');
const wizardDark = join(root, 'installer', 'assets', 'wizard.png');
const wizardLight = join(root, 'installer', 'assets', 'wizard-light.png');
const version = JSON.parse(
  readFileSync(join(root, 'src-tauri', 'tauri.conf.json'), 'utf8')
).version;
const version4 = version.split('.').concat(['0', '0', '0']).slice(0, 4).join('.');
const setupExe = join(release, `Nexus_${version}_x64-setup.exe`);
const portableExe = join(release, 'Nexus.exe');

const INNO_VERSION = '7.1.1';
const INNO_URL =
  'https://github.com/jrsoftware/issrc/releases/download/is-7_1_1/innosetup-7.1.1-x64.exe';
const INNO_SHA256 =
  '8a5a6711c3766a6e5fb74f280ba0e3551e719ce94538d901fdbd1f8f9920b3f0';
const INNO_INSTALLER = join(tools, `innosetup-${INNO_VERSION}-x64.exe`);
const INNO_LOCAL = join(tools, 'InnoSetup7');
const WEBVIEW2_URL = 'https://go.microsoft.com/fwlink/p/?LinkId=2124703';
const WEBVIEW2_BOOTSTRAPPER = join(tools, 'MicrosoftEdgeWebview2Setup.exe');

function log(message) {
  console.log(`[Nexus] ${message}`);
}

function sha256(file) {
  return createHash('sha256').update(readFileSync(file)).digest('hex');
}

async function download(url, dest) {
  mkdirSync(dirname(dest), { recursive: true });
  let lastError;
  for (let attempt = 1; attempt <= 3; attempt += 1) {
    try {
      log(`Downloading ${url} (attempt ${attempt}/3)`);
      const response = await fetch(url, { redirect: 'follow' });
      if (!response.ok || !response.body) {
        throw new Error(`${response.status} ${response.statusText}`);
      }
      await pipeline(Readable.fromWeb(response.body), createWriteStream(dest));
      return;
    } catch (error) {
      lastError = error;
      rmSync(dest, { force: true });
      await new Promise((resolve) => setTimeout(resolve, 1500 * attempt));
    }
  }
  throw new Error(`Could not download ${url}: ${lastError?.message ?? lastError}`);
}

function findIscc() {
  const candidates = [
    process.env.INNO_SETUP_ISCC,
    join(INNO_LOCAL, 'ISCC.exe'),
    join(process.env['ProgramFiles(x86)'] ?? 'C:\\Program Files (x86)', 'Inno Setup 7', 'ISCC.exe'),
    join(process.env.ProgramFiles ?? 'C:\\Program Files', 'Inno Setup 7', 'ISCC.exe'),
    join(process.env.LOCALAPPDATA ?? '', 'Programs', 'Inno Setup 7', 'ISCC.exe'),
  ].filter(Boolean);
  return candidates.find((candidate) => existsSync(candidate));
}

async function ensureInnoSetup() {
  const installed = join(INNO_LOCAL, 'ISCC.exe');
  if (existsSync(installed)) return installed;

  const existing = findIscc();
  if (existing) {
    log(`Using Inno Setup compiler: ${existing}`);
    return existing;
  }

  if (!existsSync(INNO_INSTALLER) || sha256(INNO_INSTALLER) !== INNO_SHA256) {
    await download(INNO_URL, INNO_INSTALLER);
    const actual = sha256(INNO_INSTALLER);
    if (actual !== INNO_SHA256) {
      throw new Error(
        `Inno Setup checksum mismatch.\n  expected ${INNO_SHA256}\n  actual   ${actual}`
      );
    }
  }

  log(`Installing Inno Setup ${INNO_VERSION} into ${INNO_LOCAL}`);
  const result = spawnSync(
    INNO_INSTALLER,
    [
      '/VERYSILENT',
      '/SUPPRESSMSGBOXES',
      '/NORESTART',
      '/SP-',
      '/CURRENTUSER',
      '/NOICONS',
      `/DIR=${INNO_LOCAL}`,
    ],
    { stdio: 'inherit' }
  );
  if (result.status !== 0 && result.status !== 3010) {
    throw new Error(`Inno Setup installer exited with code ${result.status}`);
  }
  if (!existsSync(installed)) {
    throw new Error('Inno Setup compiler was not installed');
  }
  return installed;
}

async function ensureWebView2Bootstrapper() {
  if (existsSync(WEBVIEW2_BOOTSTRAPPER) && statSync(WEBVIEW2_BOOTSTRAPPER).size > 1024 * 1024) {
    return;
  }
  await download(WEBVIEW2_URL, WEBVIEW2_BOOTSTRAPPER);
  if (statSync(WEBVIEW2_BOOTSTRAPPER).size < 1024 * 1024) {
    throw new Error('WebView2 bootstrapper download looks invalid');
  }
}

function ensureWizardAssets() {
  if (existsSync(wizardDark) && existsSync(wizardLight)) return;
  log('Generating installer artwork');
  const result = spawnSync(
    'powershell',
    [
      '-NoProfile',
      '-ExecutionPolicy',
      'Bypass',
      '-File',
      join(root, 'scripts', 'generate-installer-assets.ps1'),
    ],
    { stdio: 'inherit' }
  );
  if (result.status !== 0) {
    throw new Error('Could not generate installer artwork');
  }
}

function collectArtifacts() {
  if (!existsSync(setupExe)) {
    throw new Error(`Installer was not produced: ${setupExe}`);
  }

  mkdirSync(release, { recursive: true });
  copyFileSync(appExe, portableExe);

  // Keep only this build's artifacts in release/.
  const keep = new Set([portableExe, setupExe]);
  for (const name of readdirSync(release)) {
    const file = join(release, name);
    if ((name.endsWith('.exe') || name.endsWith('.dll')) && !keep.has(file)) {
      rmSync(file, { force: true });
    }
  }

  for (const file of [portableExe, setupExe]) {
    log(`${file} (${(statSync(file).size / 1024 / 1024).toFixed(1)} MB)`);
  }
}

async function main() {
  if (!existsSync(appExe)) {
    throw new Error(
      `App binary not found: ${appExe}\nRun "npm run build:app" (or "npm run package") first.`
    );
  }

  ensureWizardAssets();
  const iscc = await ensureInnoSetup();
  await ensureWebView2Bootstrapper();

  log(`Building Nexus ${version} installer`);
  const result = spawnSync(
    iscc,
    [
      '--quiet-progress',
      `--define=AppVersion=${version}`,
      `--define=AppVersion4=${version4}`,
      issFile,
    ],
    { stdio: 'inherit' }
  );
  if (result.status !== 0) {
    throw new Error(`Inno Setup compiler exited with code ${result.status}`);
  }

  collectArtifacts();
  log('Done.');
}

main().catch((error) => {
  console.error(`[Nexus] ${error.message}`);
  process.exit(1);
});
