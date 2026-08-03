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

        assertEquals(AccessoryLibrary.UpsertDisposition.ADDED, library.upsertScanned(first).disposition());
        assertEquals(AccessoryLibrary.UpsertDisposition.UNCHANGED, library.upsertScanned(second).disposition());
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
        assertEquals(AccessoryLibrary.UpsertDisposition.UNCHANGED, library.upsertScanned(transientTitle).disposition());
        assertEquals(1, library.items().size());
        assertEquals("first", library.items().getFirst().id());
    }

    @Test
    void reliablePresetSourceEnrichesAGenericSourceWithoutCreatingANewItem() {
        AccessoryRecord generic = itemWithSource(
            "first",
            new AccessorySource("container", "容器界面", 11, "槽位 11")
        );
        AccessoryLibrary library = new AccessoryLibrary(List.of(generic));
        AccessoryRecord preset = itemWithSource(
            "transient",
            new AccessorySource("container", "服务器预设 3", 11, "槽位 11")
        );

        AccessoryLibrary.UpsertResult result = library.upsertScanned(preset);

        assertEquals(AccessoryLibrary.UpsertDisposition.SOURCE_ENRICHED, result.disposition());
        assertEquals(1, library.items().size());
        assertEquals("first", result.accessory().id());
        assertEquals("服务器预设 3", result.accessory().source().containerTitle());
    }

    @Test
    void anExplicitSourceIsNeverOverwrittenByALaterConflictingSource() {
        AccessoryRecord existing = itemWithSource(
            "first",
            new AccessorySource("container", "木桶", 11, "槽位 11")
        );
        AccessoryLibrary library = new AccessoryLibrary(List.of(existing));
        AccessoryRecord conflicting = itemWithSource(
            "transient",
            new AccessorySource("container", "服务器预设 3", 11, "槽位 11")
        );

        AccessoryLibrary.UpsertResult result = library.upsertScanned(conflicting);

        assertEquals(AccessoryLibrary.UpsertDisposition.UNCHANGED, result.disposition());
        assertEquals("木桶", result.accessory().source().containerTitle());
    }

    @Test
    void editingImmediatelyRefreshesTheFingerprint() {
        AccessoryRecord first = item("first", 3);
        AccessoryLibrary library = new AccessoryLibrary(List.of(first));
        AccessoryRecord edited = first.withEditedFields(first.name(), first.slot(), first.quality(), 2, first.affixes());

        assertTrue(library.update(edited));
        assertNotEquals(first.fingerprint(), library.items().getFirst().fingerprint());
    }

    @Test
    void anExplicitNewDuplicateBypassesStableSourceDeduplication() {
        AccessoryRecord first = itemWithSource("first", new AccessorySource("container", "木桶", 7, "槽位 7"));
        AccessoryLibrary library = new AccessoryLibrary(List.of(first));
        AccessoryRecord duplicate = itemWithSource("second", new AccessorySource("container", "另一个木桶", 7, "槽位 7"));

        AccessoryRecord added = library.addDistinct(duplicate);

        assertEquals(2, library.items().size());
        assertEquals("second", added.id());
        assertEquals(first.fingerprint(), added.fingerprint());
    }

    @Test
    void rc6FingerprintsAreRecomputedWithTheRc7UnitFieldOnLoad() {
        AccessoryRecord stale = itemWithSource("stale", new AccessorySource("inventory", "玩家物品栏", 2, "快捷栏 3"))
            .withIdentity("stale", "old-rc6-fingerprint");

        AccessoryLibrary library = new AccessoryLibrary(List.of(stale));

        assertEquals(AccessoryFingerprint.compute(stale), library.items().getFirst().fingerprint());
    }

    private static AccessoryRecord item(String id, int slotIndex) {
        return itemWithSource(id, new AccessorySource("inventory", "玩家物品栏", slotIndex, "物品栏 " + slotIndex));
    }

    private static AccessoryRecord itemWithSource(String id, AccessorySource source) {
        AccessoryRecord record = new AccessoryRecord(
            id,
            "",
            "精工戒指",
            AccessorySlot.MAIN_RING,
            AccessoryQuality.FINE,
            5,
            List.of(new AffixRecord("affix", AffixStat.HUNTER_CRIT_DAMAGE, 0.2,
                com.murphypotato.simmc.travelhunter.domain.AffixUnit.NONE, "旅猎暴击效果", "", "")),
            "minecraft:diamond",
            source
        );
        return record.withIdentity(id, AccessoryFingerprint.compute(record));
    }
}
