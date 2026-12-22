import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT_DIR = path.resolve(__dirname, '..');

function parseVersionProperties(filePath) {
  const result = {};
  if (!fs.existsSync(filePath)) return result;
  const lines = fs.readFileSync(filePath, 'utf8').split(/\r?\n/);
  for (const rawLine of lines) {
    const line = rawLine.trim();
    if (!line || line.startsWith('#') || !line.includes('=')) continue;
    const eqIndex = line.indexOf('=');
    const key = line.slice(0, eqIndex).trim();
    const value = line.slice(eqIndex + 1).trim();
    result[key] = value;
  }
  return result;
}

function computeSha256(filePath) {
  const hash = crypto.createHash('sha256');
  const stream = fs.readFileSync(filePath);
  hash.update(stream);
  return hash.digest('hex').toLowerCase();
}

function main() {
  const props = parseVersionProperties(path.join(ROOT_DIR, 'version.properties'));

  const apkPath = path.resolve(
    ROOT_DIR,
    process.env.APK_PATH?.trim() || 'app/build/outputs/apk/release/app-release.apk'
  );
  if (!fs.existsSync(apkPath)) {
    throw new Error(`Signed release APK not found at: ${apkPath}`);
  }

  const versionCodeRaw = process.env.VERSION_CODE?.trim() || props.VERSION_CODE || '';
  const versionCode = Number.parseInt(versionCodeRaw, 10);
  if (!Number.isInteger(versionCode) || versionCode <= 0) {
    throw new Error(`Invalid VERSION_CODE: "${versionCodeRaw}"`);
  }

  const versionName = (process.env.VERSION_NAME?.trim() || props.VERSION_NAME || '').trim();
  if (!versionName) {
    throw new Error('VERSION_NAME cannot be empty.');
  }

  const releaseNotes = (
    process.env.RELEASE_NOTES?.trim() ||
    props.RELEASE_NOTES ||
    `İmaChat v${versionName} güncellemesi.`
  ).trim();

  const forceUpdateRaw = (process.env.FORCE_UPDATE?.trim() || props.FORCE_UPDATE || 'false').toLowerCase();
  const forceUpdate = forceUpdateRaw === 'true' || forceUpdateRaw === '1' || forceUpdateRaw === 'yes';

  const repository = (process.env.GITHUB_REPOSITORY?.trim() || '').replace(/^\/+|\/+$/g, '');
  if (!repository || !repository.includes('/')) {
    throw new Error('GITHUB_REPOSITORY must be set in "owner/repo" format.');
  }

  const safeVersionName = versionName.replace(/[^a-zA-Z0-9._-]/g, '_');
  const releaseTag = (process.env.RELEASE_TAG?.trim() || `v${safeVersionName}-${versionCode}`).trim();
  const apkAssetName = (process.env.APK_ASSET_NAME?.trim() || `imachat-v${safeVersionName}-${versionCode}.apk`).trim();

  const sha256 = computeSha256(apkPath);
  const apkUrl = `https://github.com/${repository}/releases/download/${encodeURIComponent(
    releaseTag
  )}/${encodeURIComponent(apkAssetName)}`;

  const manifest = {
    versionCode,
    versionName,
    apkUrl,
    releaseNotes,
    forceUpdate,
    sha256
  };

  const manifestOutPath = path.resolve(
    ROOT_DIR,
    process.env.MANIFEST_OUT_PATH?.trim() || 'pages/updates/version.json'
  );
  fs.mkdirSync(path.dirname(manifestOutPath), { recursive: true });
  fs.writeFileSync(manifestOutPath, `${JSON.stringify(manifest, null, 2)}\n`, 'utf8');

  console.log(`Generated ${manifestOutPath}:`);
  console.log(JSON.stringify(manifest, null, 2));
}

main();
