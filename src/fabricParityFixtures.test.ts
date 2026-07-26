import { describe, expect, it } from "vitest";
import fixturesJson from "../fixtures/fabric-mc1.21.8/parity-fixtures.json";
import {
  Accessory,
  AccessoryQuality,
  AccessorySlot,
  Affix,
  DamageBreakdown,
  DisplayStat,
  WeaponMode,
  evaluateSet,
  findBestSetFromPool,
  makeBlankAccessory,
  slots,
} from "./domain";

interface FixtureAffix {
  stat: DisplayStat | "OTHER";
  value: number;
}

interface FixtureAccessory {
  id: string;
  slot: AccessorySlot;
  quality: AccessoryQuality;
  level: number;
  affixes: FixtureAffix[];
}

interface EvaluationCase {
  id: string;
  weapon: WeaponMode;
  accessories: FixtureAccessory[];
  expectedBreakdown: Partial<Record<keyof DamageBreakdown, number>>;
}

interface PoolCase {
  id: string;
  weapon?: WeaponMode;
  pool: FixtureAccessory[];
  expectedSelectedIds?: Record<AccessorySlot, string>;
  expectedDamage?: number;
  expectedRealItemCount?: number;
  expected?: Partial<Record<WeaponMode, { mainRing: string; damage: number }>>;
}

const fixtures = fixturesJson as {
  tolerance: number;
  evaluationCases: EvaluationCase[];
  poolCases: PoolCase[];
};

function fromFixture(source: FixtureAccessory): Accessory {
  return {
    id: source.id,
    name: source.id,
    slot: source.slot,
    quality: source.quality,
    level: source.level,
    source: "manual",
    affixes: source.affixes.map((affix, index): Affix => ({
      id: `${source.id}-affix-${index}`,
      stat: affix.stat === "OTHER" ? "vanilla" : affix.stat,
      value: affix.value,
    })),
  };
}

describe("Fabric shared parity fixtures", () => {
  for (const testCase of fixtures.evaluationCases) {
    it(`matches damage breakdown: ${testCase.id}`, () => {
      const set = Object.fromEntries(slots.map((slot) => [slot, makeBlankAccessory(slot)])) as Record<AccessorySlot, Accessory>;
      for (const source of testCase.accessories) set[source.slot] = fromFixture(source);
      const actual = evaluateSet(set, testCase.weapon).breakdown;

      for (const [key, expected] of Object.entries(testCase.expectedBreakdown)) {
        expect(actual[key as keyof DamageBreakdown], key).toBeCloseTo(expected, 6);
      }
    });
  }

  for (const testCase of fixtures.poolCases) {
    it(`matches pool selection: ${testCase.id}`, () => {
      const pool = testCase.pool.map(fromFixture);
      const weapons: WeaponMode[] = testCase.expected ? ["bow", "sword"] : [testCase.weapon ?? "bow"];

      for (const weapon of weapons) {
        const actual = findBestSetFromPool(pool, weapon);
        if (testCase.expectedSelectedIds) {
          for (const slot of slots) expect(actual.accessories[slot].id).toBe(testCase.expectedSelectedIds[slot]);
          expect(actual.breakdown.expected).toBeCloseTo(testCase.expectedDamage ?? 0, 6);
          expect(actual.usedUploadedCount).toBe(testCase.expectedRealItemCount);
        }
        const weaponExpected = testCase.expected?.[weapon];
        if (weaponExpected) {
          expect(actual.accessories.mainRing.id).toBe(weaponExpected.mainRing);
          expect(Math.abs(actual.breakdown.expected - weaponExpected.damage)).toBeLessThanOrEqual(fixtures.tolerance);
        }
      }
    });
  }
});
