import { readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const v4Manifest = read("android-capacitor-v4/app/src/main/AndroidManifest.xml");
const v5Manifest = read("android-capacitor-v5/app/src/main/AndroidManifest.xml");
const v5Gradle = read("android-capacitor-v5/app/build.gradle");
const packageJson = JSON.parse(read("package.json"));
const packageScript = read("tools/package-android-v5.mjs");

assert(applicationAttribute(v5Manifest, "allowBackup") === applicationAttribute(v4Manifest, "allowBackup"),
  "Android backup setting changed between v4 and v5");
assert(applicationAttribute(v5Manifest, "usesCleartextTraffic") === "false",
  "Android v5 must reject cleartext traffic");
assert(!/<uses-permission\b/i.test(v5Manifest), "Android v5 must not request permissions");
assert(/versionCode\s+50000\b/.test(v5Gradle), "Android v5 versionCode must be 50000");
assert(/versionName\s+"5\.0"/.test(v5Gradle), "Android v5 versionName must be 5.0");
assert(/signingConfig\s+signingConfigs\.release/.test(v5Gradle), "Android v5 release signing is not configured");
assert(v5Gradle.includes("TRAVEL_HUNTER_SIGNING_PROPERTIES"), "Android v5 signing must fail closed");
assert(packageJson.scripts["package:android:v5:release"] === "node tools/package-android-v5.mjs",
  "Android v5 release package command is missing");
assert(!Object.keys(packageJson.scripts).some((name) => name.includes("android:v5:debug")),
  "Android v5 must not expose a debug package command");
assert(packageScript.includes(":app:assembleRelease"), "Android v5 package script must assemble release");
assert(!packageScript.includes("assembleDebug"), "Android v5 package script must never assemble debug");

console.log("Android v5 source isolation and release-signing checks passed.");

function read(relativePath) {
  return readFileSync(join(root, relativePath), "utf8");
}

function applicationAttribute(manifest, name) {
  return manifest.match(new RegExp(`android:${name}="([^"]+)"`))?.[1] ?? null;
}

function assert(condition, message) {
  if (!condition) throw new Error(message);
}
