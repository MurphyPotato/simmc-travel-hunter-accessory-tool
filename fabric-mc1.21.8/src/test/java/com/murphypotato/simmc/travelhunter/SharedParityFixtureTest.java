package com.murphypotato.simmc.travelhunter;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.murphypotato.simmc.travelhunter.domain.AccessoryCalculator;
import com.murphypotato.simmc.travelhunter.domain.AccessoryQuality;
import com.murphypotato.simmc.travelhunter.domain.AccessoryRecord;
import com.murphypotato.simmc.travelhunter.domain.AccessorySlot;
import com.murphypotato.simmc.travelhunter.domain.AccessorySource;
import com.murphypotato.simmc.travelhunter.domain.AffixRecord;
import com.murphypotato.simmc.travelhunter.domain.AffixStat;
import com.murphypotato.simmc.travelhunter.domain.DamageBreakdown;
import com.murphypotato.simmc.travelhunter.domain.LoadoutResult;
import com.murphypotato.simmc.travelhunter.domain.WeaponMode;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class SharedParityFixtureTest {
    private static final Gson GSON = new Gson();

    @Test
    void javaDamageBreakdownsMatchTheSharedWebFixtures() throws IOException {
        JsonObject root = readFixture("parity-fixtures.json");
        double tolerance = root.get("tolerance").getAsDouble();

        for (JsonElement element : root.getAsJsonArray("evaluationCases")) {
            JsonObject testCase = element.getAsJsonObject();
            WeaponMode weapon = GSON.fromJson(testCase.get("weapon"), WeaponMode.class);
            EnumMap<AccessorySlot, AccessoryRecord> set = blanks();
            for (JsonElement accessory : testCase.getAsJsonArray("accessories")) {
                AccessoryRecord parsed = accessory(accessory.getAsJsonObject(), "fixture");
                set.put(parsed.slot(), parsed);
            }

            DamageBreakdown actual = AccessoryCalculator.evaluate(set, weapon);
            JsonObject expected = testCase.getAsJsonObject("expectedBreakdown");
            for (Map.Entry<String, JsonElement> entry : expected.entrySet()) {
                assertEquals(entry.getValue().getAsDouble(), breakdownValue(actual, entry.getKey()), tolerance, testCase.get("id").getAsString() + ": " + entry.getKey());
            }
        }
    }

    @Test
    void javaPoolOptimizerMatchesTheSharedWebFixtures() throws IOException {
        JsonObject root = readFixture("parity-fixtures.json");
        double tolerance = root.get("tolerance").getAsDouble();

        for (JsonElement element : root.getAsJsonArray("poolCases")) {
            JsonObject testCase = element.getAsJsonObject();
            List<AccessoryRecord> pool = new ArrayList<>();
            for (JsonElement accessory : testCase.getAsJsonArray("pool")) {
                pool.add(accessory(accessory.getAsJsonObject(), "fixture"));
            }

            if (testCase.has("expectedSelectedIds")) {
                WeaponMode weapon = GSON.fromJson(testCase.get("weapon"), WeaponMode.class);
                LoadoutResult actual = AccessoryCalculator.optimize(pool, weapon);
                JsonObject expectedIds = testCase.getAsJsonObject("expectedSelectedIds");
                for (AccessorySlot slot : AccessorySlot.values()) {
                    assertEquals(expectedIds.get(slot.id()).getAsString(), actual.accessories().get(slot).id());
                }
                assertEquals(testCase.get("expectedDamage").getAsDouble(), actual.breakdown().expected(), tolerance);
                assertEquals(testCase.get("expectedRealItemCount").getAsInt(), actual.realItemCount());
            }

            if (testCase.has("expected")) {
                JsonObject expected = testCase.getAsJsonObject("expected");
                for (WeaponMode weapon : WeaponMode.values()) {
                    JsonObject weaponExpected = expected.getAsJsonObject(weapon == WeaponMode.BOW ? "bow" : "sword");
                    LoadoutResult actual = AccessoryCalculator.optimize(pool, weapon);
                    assertEquals(weaponExpected.get("mainRing").getAsString(), actual.accessories().get(AccessorySlot.MAIN_RING).id());
                    assertEquals(weaponExpected.get("damage").getAsDouble(), actual.breakdown().expected(), tolerance);
                }
            }
        }
    }

    @Test
    void duplicateAffixesAndOtherWeaponStatsRemainIsolated() throws IOException {
        JsonObject root = readFixture("parity-fixtures.json");
        JsonArray cases = root.getAsJsonArray("evaluationCases");
        assertTrue(cases.size() >= 3);
        JsonObject sword = cases.get(1).getAsJsonObject();
        AccessoryRecord accessory = accessory(sword.getAsJsonArray("accessories").get(0).getAsJsonObject(), "fixture");
        assertEquals(9, accessory.affixes().size());
        assertNotNull(AccessoryCalculator.optimize(List.of(accessory), WeaponMode.SWORD));
    }

    private static JsonObject readFixture(String fileName) throws IOException {
        Path directory = Path.of(System.getProperty("travelHunterFixturesDir"));
        return GSON.fromJson(Files.readString(directory.resolve(fileName), StandardCharsets.UTF_8), JsonObject.class);
    }

    private static AccessoryRecord accessory(JsonObject json, String sourceKind) {
        String id = json.get("id").getAsString();
        AccessorySlot slot = GSON.fromJson(json.get("slot"), AccessorySlot.class);
        AccessoryQuality quality = GSON.fromJson(json.get("quality"), AccessoryQuality.class);
        List<AffixRecord> affixes = new ArrayList<>();
        int index = 0;
        for (JsonElement element : json.getAsJsonArray("affixes")) {
            JsonObject affix = element.getAsJsonObject();
            String statId = affix.get("stat").getAsString();
            AffixStat stat = statId.equals("damageReduction") || statId.equals("sneakSpeed")
                ? AffixStat.OTHER
                : GSON.fromJson(affix.get("stat"), AffixStat.class);
            affixes.add(new AffixRecord(
                id + "-affix-" + index++,
                stat,
                affix.get("value").getAsDouble(),
                com.murphypotato.simmc.travelhunter.domain.AffixUnit.NONE,
                stat.label(),
                "",
                ""
            ));
        }
        AccessoryRecord record = new AccessoryRecord(
            id,
            "",
            id,
            slot,
            quality,
            json.get("level").getAsInt(),
            affixes,
            "minecraft:diamond",
            new AccessorySource(sourceKind, "fixture", 0, "fixture")
        );
        return record.withIdentity(id, com.murphypotato.simmc.travelhunter.domain.AccessoryFingerprint.compute(record));
    }

    private static EnumMap<AccessorySlot, AccessoryRecord> blanks() {
        EnumMap<AccessorySlot, AccessoryRecord> result = new EnumMap<>(AccessorySlot.class);
        for (AccessorySlot slot : AccessorySlot.values()) result.put(slot, AccessoryRecord.blank(slot));
        return result;
    }

    private static double breakdownValue(DamageBreakdown value, String key) {
        return switch (key) {
            case "expected" -> value.expected();
            case "nonCrit" -> value.nonCrit();
            case "crit" -> value.crit();
            case "extraDamage" -> value.extraDamage();
            case "hunterMultiplier" -> value.hunterMultiplier();
            case "masteryMultiplier" -> value.masteryMultiplier();
            case "critChance" -> value.critChance();
            case "critDamage" -> value.critDamage();
            case "finalDamage" -> value.finalDamage();
            case "damageReduction" -> value.damageReduction();
            case "baseBeforeCrit" -> value.baseBeforeCrit();
            default -> throw new IllegalArgumentException("Unknown breakdown field: " + key);
        };
    }
}
