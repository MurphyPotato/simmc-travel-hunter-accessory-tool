package com.murphypotato.simmc.travelhunter;

import com.murphypotato.simmc.travelhunter.client.ServerScopeHasher;
import com.murphypotato.simmc.travelhunter.client.IconSnapshotCodec;
import com.murphypotato.simmc.travelhunter.domain.ContainerLocation;
import com.murphypotato.simmc.travelhunter.domain.IconSnapshot;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class Rc7MetadataTest {
    @Test
    void serverScopeIsDeterministicSaltedAndDoesNotContainTheAddress() {
        String first = ServerScopeHasher.hash("local-salt", "play.example.test:25565");
        String second = ServerScopeHasher.hash("local-salt", "play.example.test:25565");
        String otherSalt = ServerScopeHasher.hash("different-salt", "play.example.test:25565");

        assertEquals(first, second);
        assertNotEquals(first, otherSalt);
        assertTrue(first.matches("[0-9a-f]{64}"));
        assertFalse(first.contains("example"));
    }

    @Test
    void physicalLocationKeysAreStableAndVirtualSourcesStayDistinct() {
        String scope = "a".repeat(64);
        ContainerLocation first = new ContainerLocation(
            "block", scope, "minecraft:overworld", 1, 64, -2, "木桶", 0, "木桶 (1, 64, -2)"
        );
        ContainerLocation reopened = new ContainerLocation(
            "block", scope, "minecraft:overworld", 1, 64, -2, "木桶", 0, "另一个显示名"
        );

        assertEquals(first.key(), reopened.key());
        assertNotEquals(first.key(), ContainerLocation.preset(scope, 1).key());
        assertNotEquals(ContainerLocation.preset(scope, 1).key(), ContainerLocation.preset(scope, 2).key());
    }

    @Test
    void iconSnapshotRejectsOversizedOrNonFiniteCustomModelData() {
        IconSnapshot valid = new IconSnapshot(
            "minecraft:diamond", "simmc:item/accessory", List.of(1.0F), List.of(true),
            List.of("variant"), List.of(0xFFFFFF), 0x123456, true
        );
        assertTrue(valid.valid());

        IconSnapshot oversized = new IconSnapshot(
            "minecraft:diamond", "", List.of(), List.of(), List.of("x".repeat(17000)), List.of(), null, null
        );
        assertFalse(oversized.valid());

        IconSnapshot oversizedUtf8 = new IconSnapshot(
            "minecraft:diamond", "", List.of(), List.of(),
            java.util.Collections.nCopies(16, "汉".repeat(400)), List.of(), null, null
        );
        assertFalse(oversizedUtf8.valid());

        IconSnapshot nonFinite = new IconSnapshot(
            "minecraft:diamond", "", List.of(Float.NaN), List.of(), List.of(), List.of(), null, null
        );
        assertFalse(nonFinite.valid());
    }

    @Test
    void passiveIconRefreshCannotReplaceARichSnapshotWithABaseItem() {
        IconSnapshot rich = new IconSnapshot(
            "minecraft:flow_banner_pattern", "simmc:item/accessory", List.of(1.0F), List.of(),
            List.of(), List.of(), null, null
        );
        IconSnapshot baseOnly = IconSnapshot.empty("minecraft:flow_banner_pattern");
        IconSnapshot otherRich = new IconSnapshot(
            "minecraft:flow_banner_pattern", "minecraft:item/vortex_banner_pattern", List.of(), List.of(),
            List.of(), List.of(), null, null
        );

        assertEquals(rich, IconSnapshotCodec.preferSnapshot(rich, baseOnly, false));
        assertEquals(rich, IconSnapshotCodec.preferSnapshot(rich, otherRich, false));
        assertEquals(baseOnly, IconSnapshotCodec.preferSnapshot(rich, baseOnly, true));
        assertEquals(otherRich, IconSnapshotCodec.preferSnapshot(rich, otherRich, true));
    }
}
