import type { CapacitorConfig } from "@capacitor/cli";

const androidTarget = process.env.TRAVEL_HUNTER_ANDROID_TARGET;
const isV4 = androidTarget === "v4";
const isV5 = androidTarget === "v5";

const config: CapacitorConfig = {
  appId: "com.travelhunter.accessorytool",
  appName: "旅行猎手饰品工具",
  webDir: isV5 ? "dist/android-v5" : isV4 ? "dist/android-v4" : "dist/android-v2",
  android: {
    path: isV5 ? "android-capacitor-v5" : isV4 ? "android-capacitor-v4" : "android",
    allowMixedContent: false,
    captureInput: true,
    webContentsDebuggingEnabled: false,
  },
};

export default config;
