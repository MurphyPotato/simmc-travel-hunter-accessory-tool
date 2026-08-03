package com.murphypotato.simmc.travelhunter;

import com.murphypotato.simmc.travelhunter.client.HighlightMatcher;
import com.murphypotato.simmc.travelhunter.client.GuidanceSession;
import com.murphypotato.simmc.travelhunter.client.ToolSessionGuard;
import com.murphypotato.simmc.travelhunter.client.ToolPreviewSelection;
import com.murphypotato.simmc.travelhunter.client.GuidanceBannerLayout;
import com.murphypotato.simmc.travelhunter.domain.PlanVariant;
import com.murphypotato.simmc.travelhunter.domain.WeaponMode;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class ClientSessionAndHighlightTest {
    @Test
    void sessionOnlyRestoresTheSameLiveHandlerAndSyncId() {
        Object original = new Object();
        assertTrue(ToolSessionGuard.canRestore(true, original, original, 7, 7));
        assertFalse(ToolSessionGuard.canRestore(false, original, original, 7, 7));
        assertFalse(ToolSessionGuard.canRestore(true, new Object(), original, 7, 7));
        assertFalse(ToolSessionGuard.canRestore(true, original, original, 8, 7));
    }

    @Test
    void duplicateEquivalentStacksAreAllHighlightedButCountAsOneRecommendedAccessory() {
        HighlightMatcher.Match match = HighlightMatcher.match(
            Set.of("main-ring", "main-charm"),
            Map.of(2, "main-ring", 5, "main-ring", 9, "unrelated", 12, "main-charm")
        );
        assertEquals(Set.of(2, 5, 12), match.slotIds());
        assertEquals(2, match.foundAccessoryCount());
    }

    @Test
    void previewChoiceSurvivesOpeningAnotherContainerDuringTheSameGameSession() {
        ToolPreviewSelection selection = new ToolPreviewSelection();
        selection.setWeapon(WeaponMode.SWORD);
        selection.setVariant(PlanVariant.STABLE);

        assertEquals(WeaponMode.SWORD, selection.weapon());
        assertEquals(PlanVariant.STABLE, selection.variant());
    }

    @Test
    void guidanceSurvivesCrossContainerNavigationUntilExplicitlyEnded() {
        GuidanceSession guidance = new GuidanceSession();
        guidance.start(
            WeaponMode.BOW,
            PlanVariant.EXPECTED,
            List.of("ring", "amulet", "sub-ring"),
            Map.of("ring", Set.of("木桶 1"), "amulet", Set.of("服务器预设 2"))
        );

        GuidanceSession.PageMatch barrel = guidance.match(Map.of(3, "ring", 4, "ring"));
        assertEquals(Set.of(3, 4), barrel.slotIds());
        assertEquals(1, barrel.foundAccessoryCount());
        assertEquals(3, barrel.requiredAccessoryCount());
        assertTrue(guidance.active());

        GuidanceSession.PageMatch preset = guidance.match(Map.of(11, "amulet"));
        assertEquals(1, preset.foundAccessoryCount());
        assertTrue(guidance.active());

        guidance.end();
        assertFalse(guidance.active());
        assertTrue(guidance.match(Map.of(11, "amulet")).slotIds().isEmpty());
    }

    @Test
    void guidanceOtherSourceCountsOnlyMissingRecommendedAccessories() {
        GuidanceSession guidance = new GuidanceSession();
        guidance.start(
            WeaponMode.SWORD,
            PlanVariant.STABLE,
            List.of("a", "b", "c", "d"),
            Map.of(
                "a", Set.of("木桶 1"),
                "b", Set.of("箱子 1"),
                "c", Set.of("箱子 1"),
                "d", Set.of("服务器预设 1")
            )
        );

        assertEquals(
            Map.of("箱子 1", 2, "服务器预设 1", 1),
            guidance.otherSourceCounts(Set.of("a"), "木桶 1")
        );
    }

    @Test
    void guidanceReplacesAStaleSourceInsteadOfAccumulatingIt() {
        GuidanceSession guidance = new GuidanceSession();
        guidance.start(
            WeaponMode.BOW,
            PlanVariant.EXPECTED,
            List.of("ring"),
            Map.of("ring", Set.of("木桶 1"))
        );

        guidance.replaceSource("ring", "服务器预设 3");

        assertEquals(Map.of("服务器预设 3", 1), guidance.otherSourceCounts(Set.of(), "玩家物品栏"));
        assertFalse(guidance.sourceSnapshot().get("ring").contains("木桶 1"));
    }

    @Test
    void guidanceBannerKeepsMainTextCenteredAndWrapsOnlyTheButton() {
        GuidanceBannerLayout wide = GuidanceBannerLayout.compute(500, 180, 90, true);
        assertEquals(250, wide.mainCenterX());
        assertFalse(wide.wrapped());
        assertEquals(250 - 90 + 180 + 6, wide.buttonLeft());

        GuidanceBannerLayout narrow = GuidanceBannerLayout.compute(220, 180, 90, true);
        assertEquals(110, narrow.mainCenterX());
        assertTrue(narrow.wrapped());
        assertEquals(110 - 45, narrow.buttonLeft());
        assertTrue(narrow.detailsY() > narrow.buttonBottom());
    }
}
