package com.murphypotato.simmc.travelhunter;

import com.murphypotato.simmc.travelhunter.domain.AccessoryFingerprint;
import com.murphypotato.simmc.travelhunter.domain.AccessoryQuality;
import com.murphypotato.simmc.travelhunter.domain.AccessoryRecord;
import com.murphypotato.simmc.travelhunter.domain.AccessorySlot;
import com.murphypotato.simmc.travelhunter.domain.AccessorySource;
import com.murphypotato.simmc.travelhunter.domain.AffixRecord;
import com.murphypotato.simmc.travelhunter.domain.AffixStat;
import com.murphypotato.simmc.travelhunter.storage.AccessoryStorage;
import com.murphypotato.simmc.travelhunter.storage.AccessoryStore;
import com.murphypotato.simmc.travelhunter.storage.StorageLoadResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

    private static AccessoryRecord item() {
        AccessoryRecord record = new AccessoryRecord(
            "item",
            "",
            "神铸护符",
            AccessorySlot.MAIN_AMULET,
            AccessoryQuality.DIVINE,
            8,
            List.of(new AffixRecord("affix", AffixStat.BOW_FINAL_DAMAGE, 1.58, "弓专精最终伤害", "", "")),
            "minecraft:diamond",
            new AccessorySource("inventory", "玩家物品栏", 2, "物品栏 2")
        );
        return record.withIdentity(record.id(), AccessoryFingerprint.compute(record));
    }
}
