import { execFileSync } from "node:child_process";
import { mkdtempSync, readFileSync, readdirSync, rmSync } from "node:fs";
import { tmpdir } from "node:os";
import { join, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { repositoryRoot, resolveJavaHome } from "./run-fabric-gradle.mjs";

const forbiddenClassStrings = [
  "java/net/http",
  "java/net/URL",
  "okhttp",
  "telemetry",
  "analytics",
  "ClientPlayNetworking",
  "ServerPlayNetworking",
];

export function verifyFabricJar(jarPath) {
  verifySourceBoundaries();
  const absoluteJar = resolve(jarPath);
  const jarExecutable = resolve(resolveJavaHome(), "bin", process.platform === "win32" ? "jar.exe" : "jar");
  const entries = execFileSync(jarExecutable, ["tf", absoluteJar], { encoding: "utf8" })
    .split(/\r?\n/)
    .filter(Boolean);
  if (!entries.includes("fabric.mod.json")) throw new Error("Fabric JAR 缺少 fabric.mod.json");
  if (entries.some((entry) => entry.endsWith(".mixins.json") || entry.includes("/server/"))) {
    throw new Error("Fabric JAR 包含禁止的 mixin 或服务端实现");
  }

  const temporary = mkdtempSync(join(tmpdir(), "travel-hunter-fabric-audit-"));
  try {
    execFileSync(jarExecutable, ["xf", absoluteJar], { cwd: temporary, stdio: "ignore" });
    const metadata = JSON.parse(readFileSync(join(temporary, "fabric.mod.json"), "utf8"));
    if (metadata.environment !== "client") throw new Error("fabric.mod.json 必须声明 environment=client");
    if (!metadata.entrypoints?.client || Object.keys(metadata.entrypoints).some((key) => key !== "client")) {
      throw new Error("fabric.mod.json 只能包含 client 入口");
    }

    const classRoot = join(temporary, "com", "murphypotato", "simmc", "travelhunter");
    for (const classFile of walk(classRoot).filter((path) => path.endsWith(".class"))) {
      const content = readFileSync(classFile).toString("latin1");
      const match = forbiddenClassStrings.find((value) => content.includes(value));
      if (match) throw new Error(`发现禁止的联网/遥测符号 ${match}: ${classFile}`);
    }
  } finally {
    rmSync(temporary, { recursive: true, force: true });
  }

  return {
    entries: entries.length,
    clientEntrypoint: true,
    mainKeyboardZeroDefault: true,
    forbiddenNetworkSymbols: 0,
  };
}

function verifySourceBoundaries() {
  const sourceRoot = resolve(repositoryRoot, "fabric-mc1.21.8", "src", "main", "java");
  const clientSource = readFileSync(join(sourceRoot, "com", "murphypotato", "simmc", "travelhunter", "client", "TravelHunterClient.java"), "utf8");
  if (!clientSource.includes("GLFW.GLFW_KEY_0") || clientSource.includes("GLFW.GLFW_KEY_KP_0")) {
    throw new Error("默认按键必须是主键盘 GLFW_KEY_0，且不得绑定 GLFW_KEY_KP_0");
  }
  for (const screenName of ["AccessoryToolScreen.java", "AccessoryEditorScreen.java"]) {
    const screenSource = readFileSync(join(sourceRoot, "com", "murphypotato", "simmc", "travelhunter", "client", screenName), "utf8");
    if (screenSource.includes("renderBackground(")) {
      throw new Error(`自有界面不得调用单帧全局模糊: ${screenName}`);
    }
  }
  const forbiddenSourceStrings = [
    "java.net.http",
    "java.net.URL",
    "okhttp",
    "ClientPlayNetworking",
    "ServerPlayNetworking",
    "telemetry",
    "analytics",
  ];
  for (const javaFile of walk(sourceRoot).filter((path) => path.endsWith(".java"))) {
    const source = readFileSync(javaFile, "utf8");
    const match = forbiddenSourceStrings.find((value) => source.includes(value));
    if (match) throw new Error(`Fabric 源码含禁止符号 ${match}: ${javaFile}`);
  }
}

function walk(directory) {
  const result = [];
  for (const entry of readdirSync(directory, { withFileTypes: true })) {
    const path = join(directory, entry.name);
    if (entry.isDirectory()) result.push(...walk(path));
    else result.push(path);
  }
  return result;
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const jarPath = process.argv[2];
  if (!jarPath) throw new Error("Usage: node tools/verify-fabric-rc.mjs <jar>");
  const result = verifyFabricJar(jarPath);
  process.stdout.write(`${JSON.stringify(result)}\n`);
}
