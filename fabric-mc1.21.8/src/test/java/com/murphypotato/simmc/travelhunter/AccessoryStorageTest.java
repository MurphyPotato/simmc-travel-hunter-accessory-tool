package com.murphypotato.simmc.travelhunter;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.murphypotato.simmc.travelhunter.domain.AccessoryMetadata;
import com.murphypotato.simmc.travelhunter.domain.AccessoryFingerprint;
import com.murphypotato.simmc.travelhunter.domain.AccessoryQuality;
import com.murphypotato.simmc.travelhunter.domain.AccessoryRecord;
import com.murphypotato.simmc.travelhunter.domain.AccessorySlot;
import com.murphypotato.simmc.travelhunter.domain.AccessorySource;
import com.murphypotato.simmc.travelhunter.domain.AffixRecord;
import com.murphypotato.simmc.travelhunter.domain.AffixStat;
import com.murphypotato.simmc.travelhunter.domain.AffixUnit;
import com.murphypotato.simmc.travelhunter.domain.ContainerLocation;
import com.murphypotato.simmc.travelhunter.domain.IconSnapshot;
import com.murphypotato.simmc.travelhunter.domain.LocationState;
import com.murphypotato.simmc.travelhunter.storage.AccessoryStorage;
import com.murphypotato.simmc.travelhunter.storage.AccessoryStore;
import com.murphypotato.simmc.travelhunter.storage.StorageLoadResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class AccessoryStorageTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void settingsAndAccessoriesRoundTripWithoutPrivateGameData() throws IOException {
        Path file = temporaryDirectory.resolve("config/accessories-v5-fabric.json");
        AccessoryStorage storage = new AccessoryStorage(file);
        storage.save(new AccessoryStore.Settings(true), List.of(item()));

        StorageLoadResult loaded = new AccessoryStorage(file).load();
        assertFalse(loaded.corrupted());
        assertTrue(loaded.store().settings().alwaysReview());
        assertEquals(1, loaded.store().accessories().size());
        String json = Files.readString(file, StandardCharsets.UTF_8);
        assertFalse(json.contains("serverAddress"));
        assertFalse(json.contains("uuid"));
        assertFalse(json.contains("nbt"));
        assertFalse(json.contains("tooltip"));
    }

    @Test
    void rawContainerTitlesAndSlotLabelsAreNotPersisted() throws IOException {
        Path file = temporaryDirectory.resolve("config/accessories-v5-fabric.json");
        AccessoryRecord source = item();
        AccessoryRecord privateTitle = new AccessoryRecord(
            source.id(),
            source.fingerprint(),
            source.name(),
            source.slot(),
            source.quality(),
            source.level(),
            source.affixes(),
            source.itemId(),
            new AccessorySource("container", "MurphyPotato 的仓库 @ server.example", 7, "MurphyPotato 的槽位")
        );
        AccessoryStorage storage = new AccessoryStorage(file);

        storage.save(new AccessoryStore.Settings(false), List.of(privateTitle));

        String json = Files.readString(file, StandardCharsets.UTF_8);
        assertFalse(json.contains("MurphyPotato"));
        assertFalse(json.contains("server.example"));
        StorageLoadResult loaded = new AccessoryStorage(file).load();
        assertEquals("容器界面", loaded.store().accessories().getFirst().source().containerTitle());
        assertEquals("容器槽位 7", loaded.store().accessories().getFirst().source().slotLabel());
    }

    @Test
    void corruptFileRemainsUntouchedAndBlocksAutomaticWrites() throws IOException {
        Path file = temporaryDirectory.resolve("accessories-v5-fabric.json");
        byte[] corrupt = "{ definitely not json".getBytes(StandardCharsets.UTF_8);
        Files.write(file, corrupt);
        AccessoryStorage storage = new AccessoryStorage(file);

        StorageLoadResult loaded = storage.load();
        assertTrue(loaded.corrupted());
        assertTrue(storage.writesBlocked());
        assertThrows(IOException.class, () -> storage.save(new AccessoryStore.Settings(false), List.of(item())));
        assertArrayEquals(corrupt, Files.readAllBytes(file));

        Path backup = storage.backupCorruptAndReset();
        assertArrayEquals(corrupt, Files.readAllBytes(backup));
        assertFalse(storage.load().corrupted());
        assertFalse(storage.writesBlocked());
    }

    @Test
    void wrongSchemaIsTreatedAsCorruptionInsteadOfBeingOverwritten() throws IOException {
        Path file = temporaryDirectory.resolve("accessories-v5-fabric.json");
        Files.writeString(file, "{\"schema\":\"other\",\"version\":1,\"settings\":{},\"accessories\":[]}");
        AccessoryStorage storage = new AccessoryStorage(file);
        assertTrue(storage.load().corrupted());
        assertTrue(storage.writesBlocked());
    }

    @Test
    void missingAccessoryFieldsCannotBeSilentlyDefaulted() throws IOException {
        Path file = temporaryDirectory.resolve("accessories-v5-fabric.json");
        String json = """
            {
              "schema": "travel-hunter-accessory-tool:v5-fabric-mc1.21.8/accessories",
              "version": 1,
              "savedAt": "2026-07-26T00:00:00Z",
              "settings": { "alwaysReview": false },
              "accessories": [{ "id": "incomplete" }]
            }
            """;
        Files.writeString(file, json);
        AccessoryStorage storage = new AccessoryStorage(file);

        assertTrue(storage.load().corrupted());
        assertTrue(storage.writesBlocked());
        assertEquals(json, Files.readString(file));
    }

    @Test
    void rc7MetadataRoundTripsOnlyWhitelistedIconAndSaltedLocationFields() throws IOException {
        Path file = temporaryDirectory.resolve("config/accessories-v5-fabric.json");
        String scope = "a".repeat(64);
        IconSnapshot icon = new IconSnapshot(
            "minecraft:flow_banner_pattern",
            "simmc:item/divine_amulet",
            List.of(1.0F),
            List.of(true),
            List.of("variant"),
            List.of(0x112233),
            0x445566,
            true
        );
        ContainerLocation location = new ContainerLocation(
            "block", scope, "minecraft:overworld", 12, 65, -7, "木桶", 0, "木桶 (12, 65, -7)"
        );
        AccessoryMetadata metadata = new AccessoryMetadata(icon, location, LocationState.VERIFIED, "2026-08-03T00:00:00Z");
        AccessoryStorage storage = new AccessoryStorage(file);

        storage.save(
            new AccessoryStore.Settings(false, true, "local-only-salt"),
            List.of(item()),
            Map.of(item().id(), metadata)
        );

        StorageLoadResult loaded = new AccessoryStorage(file).load();
        assertFalse(loaded.corrupted());
        assertEquals(icon, loaded.store().extensions().metadata().get(item().id()).icon());
        assertEquals(location.key(), loaded.store().extensions().metadata().get(item().id()).location().key());
        String json = Files.readString(file, StandardCharsets.UTF_8);
        for (String forbidden : List.of("serverAddress", "play.example", "uuid", "custom_data", "lore", "profile", "nbt")) {
            assertFalse(json.toLowerCase().contains(forbidden.toLowerCase()), forbidden);
        }
    }

    @Test
    void disablingCoordinatesDropsBlockLocationsButKeepsIconsAndVirtualSources() throws IOException {
        Path file = temporaryDirectory.resolve("config/accessories-v5-fabric.json");
        AccessoryRecord first = item();
        AccessoryRecord second = new AccessoryRecord(
            "second", first.fingerprint(), first.name(), first.slot(), first.quality(), first.level(),
            first.affixes(), first.itemId(), new AccessorySource("container", "服务器预设 2", 3, "槽位 3")
        );
        IconSnapshot icon = IconSnapshot.empty("minecraft:diamond");
        String scope = "b".repeat(64);
        AccessoryStorage storage = new AccessoryStorage(file);
        storage.save(
            new AccessoryStore.Settings(false, false, "salt"),
            List.of(first, second),
            Map.of(
                first.id(), new AccessoryMetadata(icon, new ContainerLocation(
                    "block", scope, "minecraft:overworld", 1, 2, 3, "木桶", 0, "木桶"
                ), LocationState.VERIFIED, ""),
                second.id(), new AccessoryMetadata(icon, ContainerLocation.preset(scope, 2), LocationState.VERIFIED, "")
            )
        );

        StorageLoadResult loaded = new AccessoryStorage(file).load();
        assertNull(loaded.store().extensions().metadata().get(first.id()).location());
        assertEquals("preset", loaded.store().extensions().metadata().get(second.id()).location().kind());
        assertEquals(icon, loaded.store().extensions().metadata().get(first.id()).icon());
    }

    @Test
    void firstRc7WriteBacksUpAndMigratesAnRc6Library() throws IOException {
        Path file = temporaryDirectory.resolve("config/accessories-v5-fabric.json");
        AccessoryStorage seed = new AccessoryStorage(file);
        seed.save(new AccessoryStore.Settings(false), List.of(item()));
        JsonObject legacy = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        legacy.remove("extensions");
        legacy.getAsJsonObject("settings").remove("saveContainerLocations");
        legacy.getAsJsonObject("settings").remove("locationSalt");
        JsonObject affix = legacy.getAsJsonArray("accessories").get(0).getAsJsonObject()
            .getAsJsonArray("affixes").get(0).getAsJsonObject();
        affix.addProperty("stat", "damageReduction");
        affix.addProperty("label", "百分比伤害减免");
        affix.addProperty("rawText", "百分比伤害减免 +1.00%");
        affix.remove("unit");
        String legacyJson = legacy.toString();
        Files.writeString(file, legacyJson, StandardCharsets.UTF_8);

        AccessoryStorage rc7 = new AccessoryStorage(file);
        StorageLoadResult loaded = rc7.load();
        assertFalse(loaded.corrupted());
        assertTrue(loaded.store().settings().saveContainerLocations());
        AccessoryRecord migrated = loaded.store().accessories().getFirst();
        assertEquals(AffixStat.OTHER, migrated.affixes().getFirst().stat());
        assertEquals(AffixUnit.PERCENT, migrated.affixes().getFirst().unit());
        assertEquals(rc6Fingerprint(migrated, "damageReduction"), AccessoryFingerprint.computeLegacy(migrated));

        rc7.save(loaded.store().settings(), loaded.store().accessories(), loaded.store().extensions().metadata());
        Path backup = file.resolveSibling(file.getFileName() + ".pre-rc7.bak");
        assertTrue(Files.exists(backup));
        assertEquals(legacyJson, Files.readString(backup, StandardCharsets.UTF_8));
    }

    @Test
    void rc6DataShapeIgnoresRc7ExtensionsSettingsAndAffixUnit() throws IOException {
        Path file = temporaryDirectory.resolve("config/accessories-v5-fabric.json");
        AccessoryRecord item = item();
        AccessoryStorage storage = new AccessoryStorage(file);
        storage.save(
            new AccessoryStore.Settings(true, true, "local-only-salt"),
            List.of(item),
            Map.of(item.id(), new AccessoryMetadata(
                IconSnapshot.empty("minecraft:diamond"),
                ContainerLocation.inventory("a".repeat(64)),
                LocationState.VERIFIED,
                "2026-08-03T00:00:00Z"
            ))
        );

        Rc6Store rc6 = new Gson().fromJson(Files.readString(file, StandardCharsets.UTF_8), Rc6Store.class);
        assertEquals(AccessoryStore.SCHEMA, rc6.schema());
        assertTrue(rc6.settings().alwaysReview());
        assertEquals(1, rc6.accessories().size());
        assertEquals(item.name(), rc6.accessories().getFirst().name());
        assertEquals(item.affixes().getFirst().value(), rc6.accessories().getFirst().affixes().getFirst().value());
        assertEquals(AccessoryFingerprint.computeLegacy(item), rc6.accessories().getFirst().fingerprint());
    }

    @Test
    void aLaterRc6RewriteGetsItsOwnRc7MigrationBackup() throws IOException {
        Path file = temporaryDirectory.resolve("config/accessories-v5-fabric.json");
        AccessoryStorage firstUpgrade = new AccessoryStorage(file);
        firstUpgrade.save(new AccessoryStore.Settings(false), List.of(item()));
        JsonObject firstLegacy = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        firstLegacy.remove("extensions");
        Files.writeString(file, firstLegacy.toString(), StandardCharsets.UTF_8);
        firstUpgrade = new AccessoryStorage(file);
        StorageLoadResult firstLoaded = firstUpgrade.load();
        firstUpgrade.save(firstLoaded.store().settings(), firstLoaded.store().accessories());

        JsonObject laterLegacy = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        laterLegacy.remove("extensions");
        laterLegacy.addProperty("savedAt", "later-rc6-write");
        String laterJson = laterLegacy.toString();
        Files.writeString(file, laterJson, StandardCharsets.UTF_8);

        AccessoryStorage secondUpgrade = new AccessoryStorage(file);
        StorageLoadResult secondLoaded = secondUpgrade.load();
        secondUpgrade.save(secondLoaded.store().settings(), secondLoaded.store().accessories());

        List<Path> repeated;
        try (var paths = Files.list(file.getParent())) {
            repeated = paths
                .filter(path -> path.getFileName().toString().matches("accessories-v5-fabric\\.json\\.pre-rc7-[0-9]+\\.bak"))
                .toList();
        }
        assertEquals(1, repeated.size());
        assertEquals(laterJson, Files.readString(repeated.getFirst(), StandardCharsets.UTF_8));
    }

    private static AccessoryRecord item() {
        AccessoryRecord record = new AccessoryRecord(
            "item",
            "",
            "神铸护符",
            AccessorySlot.MAIN_AMULET,
            AccessoryQuality.DIVINE,
            8,
            List.of(new AffixRecord("affix", AffixStat.BOW_FINAL_DAMAGE, 1.58,
                com.murphypotato.simmc.travelhunter.domain.AffixUnit.NONE, "弓专精最终伤害", "", "")),
            "minecraft:diamond",
            new AccessorySource("inventory", "玩家物品栏", 2, "物品栏 2")
        );
        return record.withIdentity(record.id(), AccessoryFingerprint.compute(record));
    }

    private record Rc6Store(
        String schema,
        int version,
        String savedAt,
        Rc6Settings settings,
        List<Rc6Accessory> accessories
    ) {
    }

    private record Rc6Settings(boolean alwaysReview) {
    }

    private record Rc6Accessory(
        String id,
        String fingerprint,
        String name,
        AccessorySlot slot,
        AccessoryQuality quality,
        int level,
        List<Rc6Affix> affixes,
        String itemId,
        AccessorySource source
    ) {
    }

    private record Rc6Affix(
        String id,
        AffixStat stat,
        double value,
        String label,
        String rawText,
        String warning
    ) {
    }

    private static String rc6Fingerprint(AccessoryRecord accessory, String firstAffixStatId) {
        StringBuilder canonical = new StringBuilder()
            .append(accessory.name()).append('\u001f')
            .append(accessory.slot().id()).append('\u001f')
            .append(accessory.quality().id()).append('\u001f')
            .append(accessory.level()).append('\u001f')
            .append(accessory.itemId());
        for (int index = 0; index < accessory.affixes().size(); index++) {
            AffixRecord affix = accessory.affixes().get(index);
            canonical.append('\u001e')
                .append(index == 0 ? firstAffixStatId : affix.stat().id()).append('\u001f')
                .append(Double.toString(affix.value())).append('\u001f')
                .append(affix.label());
        }
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException(error);
        }
    }
}
