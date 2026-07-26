import { existsSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { spawnSync } from "node:child_process";

const scriptDirectory = dirname(fileURLToPath(import.meta.url));
export const repositoryRoot = resolve(scriptDirectory, "..");
export const fabricProject = resolve(repositoryRoot, "fabric-mc1.21.8");

export function resolveJavaHome() {
  const candidates = [
    process.env.JAVA_HOME,
    resolve(repositoryRoot, "..", "..", "tools", "android-env", "jdk-21"),
    resolve(repositoryRoot, "tools", "android-env", "jdk-21"),
  ].filter(Boolean);
  const executable = process.platform === "win32" ? "java.exe" : "java";
  const found = candidates.find((candidate) => existsSync(resolve(candidate, "bin", executable)));
  if (!found) {
    throw new Error("未找到 Java 21。请设置 JAVA_HOME，或先准备 tools/android-env/jdk-21。 ");
  }
  return found;
}

export function runFabricGradle(argumentsList, options = {}) {
  const wrapper = resolve(fabricProject, process.platform === "win32" ? "gradlew.bat" : "gradlew");
  if (!existsSync(wrapper)) throw new Error(`缺少 Gradle Wrapper: ${wrapper}`);
  const wrapperJar = resolve(fabricProject, "gradle", "wrapper", "gradle-wrapper.jar");
  if (!existsSync(wrapperJar)) throw new Error(`缺少 Gradle Wrapper JAR: ${wrapperJar}`);
  const args = [...argumentsList];
  if (!args.includes("--no-daemon") && !args.includes("--stop")) args.push("--no-daemon");
  if (!args.some((value) => value.startsWith("--console")) && !args.includes("--stop")) args.push("--console=plain");

  const javaHome = resolveJavaHome();
  const javaExecutable = resolve(javaHome, "bin", process.platform === "win32" ? "java.exe" : "java");
  const result = spawnSync(javaExecutable, ["-Dorg.gradle.appname=gradlew", "-jar", wrapperJar, ...args], {
    cwd: fabricProject,
    env: { ...process.env, JAVA_HOME: javaHome },
    stdio: "inherit",
    shell: false,
    timeout: options.timeout ?? 15 * 60 * 1000,
  });
  if (result.error) throw result.error;
  if (result.status !== 0) throw new Error(`Fabric Gradle 失败，退出码 ${result.status ?? "unknown"}`);
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const tasks = process.argv.slice(2);
  runFabricGradle(tasks.length > 0 ? tasks : ["test"]);
}
