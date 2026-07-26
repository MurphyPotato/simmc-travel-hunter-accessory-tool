package com.murphypotato.simmc.travelhunter;

import com.murphypotato.simmc.travelhunter.domain.AccessoryFingerprint;
import com.murphypotato.simmc.travelhunter.domain.AccessoryLibrary;
import com.murphypotato.simmc.travelhunter.domain.AccessoryQuality;
import com.murphypotato.simmc.travelhunter.domain.AccessoryRecord;
import com.murphypotato.simmc.travelhunter.domain.AccessorySlot;
import com.murphypotato.simmc.travelhunter.domain.AccessorySource;
import com.murphypotato.simmc.travelhunter.domain.AffixRecord;
import com.murphypotato.simmc.travelhunter.domain.AffixStat;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class AccessoryLibraryTest {
    @Test
    void identicalFingerprintAndSourceRefreshInsteadOfDuplicating() {
        AccessoryLibrary library = new AccessoryLibrary(List.of());
        AccessoryRecord first = item("first", 3);
        AccessoryRecord second = first.withIdentity("new-transient-id", first.fingerprint());

        assertTrue(library.upsertScanned(first).added());
        assertFalse(library.upsertScanned(second).added());
        assertEquals(1, library.items().size());
        assertEquals("first", library.items().getFirst().id());
    }

    @Test
    void sameFieldsInDifferentSourceSlotsRemainDistinct() {
        AccessoryLibrary library = new AccessoryLibrary(List.of());
        AccessoryRecord first = item("first", 3);
        AccessoryRecord moved = new AccessoryRecord(
            "second",
            first.fingerprint(),
            first.name(),
            first.slot(),
            first.quality(),
            first.level(),
            first.affixes(),
            first.itemId(),
            new AccessorySource("inventory", "玩家物品栏", 9, "物品栏 9")
        );

        library.upsertScanned(first);
        library.upsertScanned(moved);
        assertEquals(2, library.items().size());
    }

    @Test
    void transientAndPersistedContainerTitlesStillReferToTheSameSourceSlot() {
        AccessoryLibrary library = new AccessoryLibrary(List.of());
        AccessoryRecord first = item("first", 3);
        AccessoryRecord transientTitle = new AccessoryRecord(
            "second",
            first.fingerprint(),
            first.name(),
            first.slot(),
            first.quality(),
            first.level(),
            first.affixes(),
            first.itemId(),
            new AccessorySource("inventory", "不会持久化的标题", 3, "临时槽位标签")
        );

        library.upsertScanned(first);
        assertFalse(library.upsertScanned(transientTitle).added());
        assertEquals(1, library.items().size());
        assertEquals("first", library.items().getFirst().id());
    }

    @Test
    void editingImmediatelyRefreshesTheFingerprint() {
        AccessoryRecord first = item("first", 3);
        AccessoryLibrary library = new AccessoryLibrary(List.of(first));
        AccessoryRecord edited = first.withEditedFields(first.name(), first.slot(), first.quality(), 2, first.affixes());

        assertTrue(library.update(edited));
        assertNotEquals(first.fingerprint(), library.items().getFirst().fingerprint());
    }

    private static AccessoryRecord item(String id, int slotIndex) {
        AccessoryRecord record = new AccessoryRecord(
            id,
            "",
            "精工戒指",
            AccessorySlot.MAIN_RING,
            AccessoryQuality.FINE,
            5,
            List.of(new AffixRecord("affix", AffixStat.HUNTER_CRIT_DAMAGE, 0.2, "旅猎暴击效果", "", "")),
            "minecraft:diamond",
            new AccessorySource("inventory", "玩家物品栏", slotIndex, "物品栏 " + slotIndex)
        );
        return record.withIdentity(id, AccessoryFingerprint.compute(record));
    }
}
