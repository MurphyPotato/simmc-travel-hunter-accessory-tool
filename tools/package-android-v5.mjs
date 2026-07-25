import { copyFileSync, existsSync, mkdirSync } from "node:fs";
import { execFileSync } from "node:child_process";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const platformDir = join(root, "android-capacitor-v5");
const releaseDir = join(root, "release");
const apkTarget = join(releaseDir, "travel-hunter-accessory-tool-v5-android.apk");
const capacitorCli = join(root, "node_modules", "@capacitor", "cli", "bin", "capacitor");
const signingPropertiesPath = resolve(
  process.env.TRAVEL_HUNTER_SIGNING_PROPERTIES
    ?? join(dirname(root), ".release-keys", "travel-hunter-v5-signing.properties"),
);
const buildEnv = {
  TRAVEL_HUNTER_ANDROID_TARGET: "v5",
  TRAVEL_HUNTER_SIGNING_PROPERTIES: signingPropertiesPath,
};

if (process.argv.length > 2) {
  throw new Error("Android v5 only supports a production release build. Usage: node tools/package-android-v5.mjs");
}
if (!existsSync(signingPropertiesPath)) {
  throw new Error(`Android v5 signing properties are required: ${signingPropertiesPath}`);
}
if (!existsSync(platformDir)) {
  throw new Error("Android v5 project is missing: android-capacitor-v5");
}
if (existsSync(apkTarget)) {
  throw new Error(`Release output already exists: ${apkTarget}`);
}

run(process.execPath, [join(root, "tools", "build-version.mjs"), "android-v5"]);
run(process.execPath, [capacitorCli, "sync", "android"], buildEnv);
const androidBuildEnv = await loadAndroidEnv();
runGradle({ ...androidBuildEnv, ...buildEnv });

mkdirSync(releaseDir, { recursive: true });
const apkSource = join(platformDir, "app", "build", "outputs", "apk", "release", "app-release.apk");
if (!existsSync(apkSource)) {
  throw new Error(`Android release build finished but APK was not found at ${apkSource}`);
}
copyFileSync(apkSource, apkTarget);
console.log(`Android production APK created: ${apkTarget}`);

function run(command, args, env = {}, cwd = root) {
  execFileSync(command, args, {
    cwd,
    env: { ...process.env, ...env },
    stdio: "inherit",
  });
}

async function loadAndroidEnv() {
  const setupModule = await import(pathToFileURL(join(root, "tools", "android-env-v4.mjs")).href);
  return setupModule.ensureAndroidEnv(platformDir);
}

function runGradle(env) {
  run(
    "cmd.exe",
    ["/d", "/s", "/c", "gradlew.bat", ":app:assembleRelease", "--no-daemon", "--max-workers=2"],
    { ...env, CAPACITOR_ANDROID_STUDIO_PATH: "" },
    platformDir,
  );
}
