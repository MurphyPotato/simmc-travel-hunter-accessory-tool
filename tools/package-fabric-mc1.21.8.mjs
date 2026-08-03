import { createHash } from "node:crypto";
import { copyFileSync, existsSync, mkdirSync, readFileSync, readdirSync, writeFileSync } from "node:fs";
import { basename, resolve } from "node:path";
import { fabricProject, repositoryRoot, runFabricGradle } from "./run-fabric-gradle.mjs";
import { verifyFabricJar } from "./verify-fabric-rc.mjs";

const candidateName = "travel-hunter-accessory-tool-v5-fabric-mc1.21.8-rc7.jar";
const releaseDirectory = resolve(repositoryRoot, "release");
const outputJar = resolve(releaseDirectory, candidateName);
const outputChecksum = `${outputJar}.sha256`;

try {
  runFabricGradle(["clean", "test", "build"]);
  const libraries = resolve(fabricProject, "build", "libs");
  const sourceJar = readdirSync(libraries)
    .filter((name) => name.endsWith(".jar"))
    .filter((name) => !name.endsWith("-sources.jar") && !name.endsWith("-dev.jar"))
    .map((name) => resolve(libraries, name))
    .find((path) => existsSync(path));
  if (!sourceJar) throw new Error(`未找到 remap JAR: ${libraries}`);

  const audit = verifyFabricJar(sourceJar);
  mkdirSync(releaseDirectory, { recursive: true });
  copyFileSync(sourceJar, outputJar);
  const sha256 = createHash("sha256").update(readFileSync(outputJar)).digest("hex");
  writeFileSync(outputChecksum, `${sha256}  ${basename(outputJar)}\n`, "utf8");
  process.stdout.write(`Fabric RC7: ${outputJar}\n`);
  process.stdout.write(`SHA-256: ${sha256}\n`);
  process.stdout.write(`Audit: ${JSON.stringify(audit)}\n`);
} finally {
  try {
    runFabricGradle(["--stop"], { timeout: 60_000 });
  } catch {
    // The build always uses --no-daemon; --stop is a final cleanup guard.
  }
}
