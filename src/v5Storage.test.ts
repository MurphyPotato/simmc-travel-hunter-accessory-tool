import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

const nativeState = vi.hoisted(() => ({ enabled: false }));
const filesystem = vi.hoisted(() => ({
  readFile: vi.fn(),
  writeFile: vi.fn(),
}));

vi.mock("@capacitor/core", () => ({
  Capacitor: {
    isNativePlatform: () => nativeState.enabled,
  },
}));

vi.mock("@capacitor/filesystem", () => ({
  Directory: { Data: "DATA" },
  Encoding: { UTF8: "utf8" },
  Filesystem: filesystem,
}));
import {
  accessoryStorageLocationV5,
  isSafeTooltipPngDataUrl,
  loadAccessoryPoolV5,
  sanitizeAccessoriesV5,
  saveAccessoryPoolV5,
} from "./v5Storage";

const png = "data:image/png;base64,iVBORw0KGgo=";

afterEach(() => {
  vi.unstubAllGlobals();
});

beforeEach(() => {
  nativeState.enabled = false;
  filesystem.readFile.mockReset();
  filesystem.writeFile.mockReset();
});

describe("v5 accessory storage", () => {
  it("accepts only base64 PNG tooltip crops", () => {
    expect(isSafeTooltipPngDataUrl(png)).toBe(true);
    expect(isSafeTooltipPngDataUrl("https://example.com/a.png")).toBe(false);
    expect(isSafeTooltipPngDataUrl("file:///C:/secret.png")).toBe(false);
    expect(isSafeTooltipPngDataUrl("javascript:alert(1)")).toBe(false);
    expect(isSafeTooltipPngDataUrl("data:image/jpeg;base64,AAAA")).toBe(false);
  });

  it("strips full or external screenshots and preserves an explicit tooltip crop", () => {
    const base = {
      id: "item",
      slot: "mainRing" as const,
      quality: "divine" as const,
      level: 8,
      affixes: [],
      source: "ocr" as const,
    };
    const sanitized = sanitizeAccessoriesV5([
      { ...base, id: "crop", imageUrl: png, imageKind: "tooltip-crop" },
      { ...base, id: "legacy-full", imageUrl: png },
      { ...base, id: "remote", imageUrl: "https://example.com/a.png", imageKind: "tooltip-crop" },
    ]);

    expect(sanitized[0]).toMatchObject({ id: "crop", imageUrl: png, imageKind: "tooltip-crop" });
    expect(sanitized[1].imageUrl).toBeUndefined();
    expect(sanitized[1].imageKind).toBeUndefined();
    expect(sanitized[2].imageUrl).toBeUndefined();
  });

  it("loads through only the v5 API and sanitizes persisted data", async () => {
    const fetchMock = vi.fn().mockResolvedValue({
      ok: true,
      json: async () => ({
        schema: "travel-hunter-accessory-tool:v5/accessories",
        version: 1,
        accessories: [{
          id: "remote",
          slot: "subRing",
          quality: "fine",
          level: 5,
          affixes: [],
          source: "ocr",
          imageUrl: "https://example.com/private.png",
          imageKind: "tooltip-crop",
        }],
      }),
    });
    vi.stubGlobal("fetch", fetchMock);

    const result = await loadAccessoryPoolV5();

    expect(fetchMock).toHaveBeenCalledWith("/api/v5/accessories", expect.any(Object));
    expect(result.accessories?.[0].imageUrl).toBeUndefined();
  });

  it("writes an empty v5 file immediately when asked to save an empty pool", async () => {
    const fetchMock = vi.fn().mockResolvedValue({ ok: true });
    vi.stubGlobal("fetch", fetchMock);

    await expect(saveAccessoryPoolV5([])).resolves.toMatchObject({ ok: true, accessories: [] });

    const request = fetchMock.mock.calls[0];
    expect(request[0]).toBe("/api/v5/accessories");
    const body = JSON.parse(request[1].body);
    expect(body.schema).toBe("travel-hunter-accessory-tool:v5/accessories");
    expect(body.accessories).toEqual([]);
  });

  it("treats a missing native v5 file as an empty pool", async () => {
    nativeState.enabled = true;
    filesystem.readFile.mockRejectedValue({ code: "OS-PLUG-FILE-0008", message: "File does not exist" });

    await expect(loadAccessoryPoolV5()).resolves.toEqual({ ok: true, accessories: [] });
    expect(accessoryStorageLocationV5()).toBe("手机应用数据目录 accessories-v5.json");
  });

  it("writes only sanitized tooltip crops to the native v5 file", async () => {
    nativeState.enabled = true;
    filesystem.writeFile.mockResolvedValue({ uri: "file:///data/accessories-v5.json" });

    const result = await saveAccessoryPoolV5([{
      id: "native-crop",
      slot: "mainRing",
      quality: "divine",
      level: 8,
      affixes: [],
      source: "ocr",
      imageUrl: png,
      imageKind: "tooltip-crop",
    }, {
      id: "native-remote",
      slot: "subRing",
      quality: "fine",
      level: 5,
      affixes: [],
      source: "ocr",
      imageUrl: "https://example.com/private.png",
      imageKind: "tooltip-crop",
    }]);

    expect(result.ok).toBe(true);
    expect(filesystem.writeFile).toHaveBeenCalledWith(expect.objectContaining({
      path: "accessories-v5.json",
      directory: "DATA",
      encoding: "utf8",
    }));
    const payload = JSON.parse(filesystem.writeFile.mock.calls[0][0].data);
    expect(payload.schema).toBe("travel-hunter-accessory-tool:v5/accessories");
    expect(payload.accessories[0]).toMatchObject({ imageUrl: png, imageKind: "tooltip-crop" });
    expect(payload.accessories[1].imageUrl).toBeUndefined();
  });
});
